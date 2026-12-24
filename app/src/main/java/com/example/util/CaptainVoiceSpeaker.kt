package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

/**
 * On-device Arabic voice speaker for the coach/captain callouts using Android's built-in
 * TextToSpeech engine (works offline, no API key or network permission needed).
 */
object CaptainVoiceSpeaker {
    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isReady: Boolean = false

    @Volatile
    private var initializing: Boolean = false

    @Volatile
    private var pendingText: String? = null

    fun warmUp(context: Context) {
        if (tts != null || initializing) return
        ensureInitialized(context.applicationContext)
    }

    fun speak(
        context: Context,
        message: String,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean
    ) {
        val cleanText = message.trim()
        if (vibrateEnabled) {
            triggerShortPulse(context.applicationContext)
        }
        if (!soundEnabled || cleanText.isEmpty()) return

        val appCtx = context.applicationContext
        val currentTts = tts
        if (currentTts != null && isReady) {
            speakInternal(currentTts, cleanText)
        } else {
            pendingText = cleanText
            ensureInitialized(appCtx)
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
        initializing = false
        pendingText = null
    }

    private fun ensureInitialized(appContext: Context) {
        if (initializing || tts != null) return
        initializing = true
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                initializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        configureVoice(engine)
                        isReady = true
                        val queued = pendingText
                        pendingText = null
                        if (!queued.isNullOrBlank()) {
                            speakInternal(engine, queued)
                        }
                    }
                } else {
                    isReady = false
                    pendingText = null
                }
            }
        }.onFailure {
            initializing = false
            isReady = false
        }
    }

    private fun configureVoice(engine: TextToSpeech) {
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val candidates = listOf(
                Locale.forLanguageTag("ar-IQ"),
                Locale.forLanguageTag("ar-SA"),
                Locale.forLanguageTag("ar-EG"),
                Locale.forLanguageTag("ar")
            )
            for (locale in candidates) {
                val res = engine.isLanguageAvailable(locale)
                if (res >= TextToSpeech.LANG_AVAILABLE) {
                    engine.language = locale
                    break
                }
            }
            engine.setSpeechRate(0.95f)
            engine.setPitch(0.95f)
        }
    }

    private fun speakInternal(engine: TextToSpeech, text: String) {
        runCatching {
            engine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "captain_${UUID.randomUUID()}"
            )
        }
    }

    private fun triggerShortPulse(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(180L)
            }
        }
    }

    fun defaultSpokenMessage(afterSec: Int): String {
        val mins = afterSec / 60
        val rem = afterSec % 60
        val elapsedPhrase = when {
            mins == 0 -> "$rem ثانية"
            mins == 1 && rem == 0 -> "دقيقة واحدة"
            mins == 2 && rem == 0 -> "دقيقتان"
            rem == 0 -> "$mins دقائق"
            mins == 1 -> "دقيقة و$rem ثانية"
            else -> "$mins دقائق و$rem ثانية"
        }
        return "مضت $elapsedPhrase، ركّز وتنفس"
    }

    val quickPhrasePresets: List<String> = listOf(
        "انتبه، ركّز في الرمية",
        "نصف الوقت، استعد",
        "تنفس وخذ وقتك",
        "أسرع، الوقت يمضي"
    )
}
