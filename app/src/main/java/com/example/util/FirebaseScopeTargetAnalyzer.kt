package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.AppLanguage
import com.example.data.ArrowShot
import com.example.data.TargetFaceType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class FirebaseScopeTargetAnalyzer(
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ScopeTargetAnalyzer {

    override val isAiConfigured: Boolean = true

    private val responseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "targetFace" to Schema.enumeration(
                    values = listOf("FULL_10_RING", "INNER_5_RING", "THREE_SPOT"),
                    description = "Detected archery target face type visible in the photo."
                ),
                "arrows" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "token" to Schema.enumeration(
                                values = listOf("X", "10", "9", "8", "7", "6", "5", "4", "3", "2", "1", "M"),
                                description = "Archery score token for this arrow."
                            ),
                            "normX" to Schema.double(
                                description = "Normalized X coordinate from -1.0 (left edge) to +1.0 (right edge)."
                            ),
                            "normY" to Schema.double(
                                description = "Normalized Y coordinate from -1.0 (top edge) to +1.0 (bottom edge)."
                            ),
                            "confidence" to Schema.double(
                                description = "Detection confidence between 0.0 and 1.0."
                            )
                        )
                    ),
                    description = "All arrow hits visible on the target face, ordered highest score first."
                ),
                "summaryNote" to Schema.string(
                    description = "Very short observation note about the detected target and arrows."
                )
            )
        )
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@FirebaseScopeTargetAnalyzer.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            requestOptions = RequestOptions(timeoutInMillis = 25_000L)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@FirebaseScopeTargetAnalyzer.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            requestOptions = RequestOptions(timeoutInMillis = 35_000L)
        )
    }

    override suspend fun analyzePhoto(
        context: Context,
        uri: Uri,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd> = withContext(Dispatchers.IO) {
        try {
            val bitmap = ScopeMediaHelper.loadPhotoBitmap(context, uri, maxDimension = 1280)
            if (bitmap == null) {
                val msg = if (languageProvider() == AppLanguage.ENGLISH) {
                    "Could not read the photo. Please take another clear picture."
                } else {
                    "تعذر قراءة الصورة، يرجى التقاط صورة أوضح للهدف."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val lang = languageProvider()
            val prompt = buildPrompt(expectedArrowCount, lang)
            val inputContent = content {
                image(bitmap)
                text(prompt)
            }

            val rawJson = try {
                streamModelResponse(primaryModel, inputContent, timeoutMs = 26_000L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Primary model failed, trying fallback", e)
                streamModelResponse(fallbackModel, inputContent, timeoutMs = 36_000L)
            }

            val parsed = parseResponseJson(rawJson)
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Target photo analysis failed", e)
            val msg = if (languageProvider() == AppLanguage.ENGLISH) {
                "Could not analyze the target photo right now. Check your internet connection and try again."
            } else {
                "تعذر تحليل صورة الهدف حالياً. تأكد من الاتصال بالإنترنت وحاول بصورة أقرب وأوضح."
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    private suspend fun streamModelResponse(
        model: GenerativeModel,
        inputContent: Content,
        timeoutMs: Long
    ): String = withTimeout(timeoutMs) {
        val buffer = StringBuilder()
        model.generateContentStream(inputContent).collect { chunk ->
            chunk.text?.let { buffer.append(it) }
        }
        val text = buffer.toString().trim()
        require(text.isNotEmpty()) { "Empty AI response" }
        text
    }

    private fun parseResponseJson(rawJson: String): ScopeDetectedEnd {
        val root = JSONObject(rawJson)
        val face = TargetFaceType.safeFrom(root.optString("targetFace"))
        val arrowsArr = root.optJSONArray("arrows")
        val shots = buildList {
            if (arrowsArr != null) {
                for (i in 0 until arrowsArr.length()) {
                    val obj = arrowsArr.optJSONObject(i) ?: continue
                    val rawToken = obj.optString("token").trim().uppercase()
                    val validToken = if (rawToken in VALID_TOKENS) rawToken else continue
                    val nx = obj.optDouble("normX", Double.NaN)
                    val ny = obj.optDouble("normY", Double.NaN)
                    add(
                        ArrowShot(
                            token = validToken,
                            normX = if (nx.isFinite()) nx.toFloat().coerceIn(-1.1f, 1.1f) else null,
                            normY = if (ny.isFinite()) ny.toFloat().coerceIn(-1.1f, 1.1f) else null
                        )
                    )
                }
            }
        }.take(12)

        val summary = root.optString("summaryNote").trim().take(160)
        return ScopeDetectedEnd(
            arrows = shots,
            targetFace = face,
            summaryNote = summary
        )
    }

    private fun buildPrompt(
        expectedArrowCount: Int?,
        language: AppLanguage
    ): String {
        val expectedHint = if (expectedArrowCount != null) {
            "Expected arrows in this end: around $expectedArrowCount arrows (only include arrows visibly stuck in the target)."
        } else {
            "Count all arrows visibly embedded in the target face."
        }
        val noteLang = if (language == AppLanguage.ENGLISH) {
            "Write summaryNote in very short natural English (max 12 words)."
        } else {
            "اكتب summaryNote باللغة العربية المختصرة (بحد أقصى 12 كلمة)."
        }
        return """
            You are an expert Olympic archery judge reading a photo of a target face.
            Step 1: Automatically identify the exact targetFace type visible in the photo:
            - FULL_10_RING: full target with white (1-2), black (3-4), blue (5-6), red (7-8), gold (9-10-X).
            - INNER_5_RING: single reduced face showing only blue (6), red (7-8), gold (9-10-X).
            - THREE_SPOT: triple/Vegas target with 3 separate mini faces (each blue/red/gold).
            Step 2: Score every arrow hit accurately (line-cutters score the higher ring value).
            $expectedHint
            Step 3: Estimate each arrow's normalized position (normX, normY in [-1.0, 1.0] relative to target center and outer ring radius).
            If the image does not clearly show a target or arrows, return an empty arrows array and briefly explain in summaryNote.
            $noteLang
        """.trimIndent()
    }

    private companion object {
        const val TAG = "ScopeTargetAnalyzer"
        val VALID_TOKENS = setOf("X", "10", "9", "8", "7", "6", "5", "4", "3", "2", "1", "M")
    }
}
