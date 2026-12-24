package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.data.AppLanguage
import com.example.data.ArrowShot
import com.example.data.TargetFaceType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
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
                    description = "Detected arrow hits on the target face, ordered highest score first."
                ),
                "summaryNote" to Schema.string(
                    description = "Very short coaching/observation note about grouping or visibility."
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

    override suspend fun analyze(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        targetFace: TargetFaceType,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd> = withContext(Dispatchers.IO) {
        try {
            val frames = extractTargetFrames(context, uri, isVideo)
            if (frames.isEmpty()) {
                val msg = if (languageProvider() == AppLanguage.ENGLISH) {
                    "Could not read the selected photo or video. Please try another shot."
                } else {
                    "تعذر قراءة الصورة أو الفيديو المحدد، يرجى المحاولة بلقطة أوضح."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val lang = languageProvider()
            val prompt = buildPrompt(targetFace, expectedArrowCount, isVideo, frames.size, lang)
            val inputContent = content {
                frames.forEach { bitmap ->
                    image(bitmap)
                }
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

            val parsed = parseResponseJson(rawJson, targetFace)
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Target analysis failed", e)
            val msg = if (languageProvider() == AppLanguage.ENGLISH) {
                "Could not analyze the target right now (${e.localizedMessage ?: "network/AI error"}). Check internet connection and try again."
            } else {
                "تعذر تحليل الهدف حالياً. تأكد من الاتصال بالإنترنت أو حاول بصورة أقرب وأوضح للهدف."
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    private suspend fun streamModelResponse(
        model: com.google.firebase.ai.GenerativeModel,
        inputContent: com.google.firebase.ai.type.Content,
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

    private fun parseResponseJson(rawJson: String, targetFace: TargetFaceType): ScopeDetectedEnd {
        val root = JSONObject(rawJson)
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

        val summary = root.optString("summaryNote").trim().take(180)
        return ScopeDetectedEnd(
            arrows = shots,
            targetFace = targetFace,
            summaryNote = summary
        )
    }

    private fun buildPrompt(
        targetFace: TargetFaceType,
        expectedArrowCount: Int?,
        isVideo: Boolean,
        frameCount: Int,
        language: AppLanguage
    ): String {
        val faceDesc = when (targetFace) {
            TargetFaceType.FULL_10_RING -> "Standard World Archery 10-ring full target face (Gold X/10/9, Red 8/7, Blue 6/5, Black 4/3, White 2/1)."
            TargetFaceType.INNER_5_RING -> "Inner 5-ring target face (Gold X/10/9, Red 8/7, Blue 6 only; outside blue is M)."
            TargetFaceType.THREE_SPOT -> "Vegas / Triple 3-spot target face (Gold X/10/9, Red 8/7, Blue 6 only; outside blue is M)."
        }
        val expectedHint = if (expectedArrowCount != null) {
            "Expected arrows in this end: around $expectedArrowCount arrows (only report arrows you can actually see sticking into the target face)."
        } else {
            "Count all arrows visibly embedded in the target face."
        }
        val mediaHint = if (isVideo) {
            "These $frameCount images are key frames from the user's spotting-scope video. Cross-check across frames to avoid double-counting the same arrow."
        } else {
            "This is a spotting-scope photo of the target face."
        }
        val noteLang = if (language == AppLanguage.ENGLISH) {
            "Write summaryNote in short, natural English (max 15 words)."
        } else {
            "اكتب summaryNote باللغة العربية المختصرة والواضحة (بحد أقصى 15 كلمة)."
        }
        return """
            You are an expert Olympic archery judge acting as a spotting scope.
            $mediaHint
            Target face: $faceDesc
            $expectedHint
            Identify every arrow hit carefully, score line-cutters generously to the higher ring value, and estimate each arrow's normalized position (normX, normY in [-1.0, 1.0] relative to target center and outer ring radius).
            If no arrows or target face are clearly visible, return an empty arrows array and explain briefly in summaryNote.
            $noteLang
        """.trimIndent()
    }

    private suspend fun extractTargetFrames(
        context: Context,
        uri: Uri,
        isVideo: Boolean
    ): List<Bitmap> {
        if (!isVideo) {
            return ScopeMediaHelper.loadPreviewBitmap(context, uri, isVideo = false, maxDimension = 1280)
                ?.let { listOf(it) }
                ?: emptyList()
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 3_000L
                val sampleFractions = listOf(0.20, 0.50, 0.80)
                val frames = sampleFractions.mapNotNull { frac ->
                    val timeUs = (durationMs * frac * 1000.0).toLong().coerceAtLeast(0L)
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { scaleBitmap(it, 1024) }
                }
                if (frames.isNotEmpty()) frames
                else listOfNotNull(retriever.frameAtTime?.let { scaleBitmap(it, 1024) })
            } finally {
                retriever.release()
            }
        }.getOrElse {
            ScopeMediaHelper.loadPreviewBitmap(context, uri, isVideo = true, maxDimension = 1024)
                ?.let { listOf(it) }
                ?: emptyList()
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private companion object {
        const val TAG = "ScopeTargetAnalyzer"
        val VALID_TOKENS = setOf("X", "10", "9", "8", "7", "6", "5", "4", "3", "2", "1", "M")
    }
}
