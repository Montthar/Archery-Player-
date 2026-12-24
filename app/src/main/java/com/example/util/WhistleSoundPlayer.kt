package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthesizes authentic World Archery competition pea-whistle bursts using PCM AudioTrack
 * (no external audio assets or permissions needed).
 *  - 2 short whistles: Preparation (approach shooting line)
 *  - 1 long whistle:   Start shooting
 *  - 1 short whistle:  Warning (remaining time alert)
 *  - 3 whistles:       Stop / time up / retrieve arrows
 */
object WhistleSoundPlayer {
    private const val SAMPLE_RATE = 44100

    enum class SignalType(val count: Int, val burstMs: Int, val gapMs: Int) {
        PREP_TWO(count = 2, burstMs = 290, gapMs = 170),
        START_ONE(count = 1, burstMs = 520, gapMs = 0),
        WARNING_ONE(count = 1, burstMs = 260, gapMs = 0),
        CAPTAIN_CUE(count = 2, burstMs = 180, gapMs = 110),
        STOP_THREE(count = 3, burstMs = 270, gapMs = 150)
    }

    suspend fun playSignal(
        context: Context,
        signal: SignalType,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean
    ) {
        if (vibrateEnabled) {
            triggerVibration(context, signal)
        }
        if (soundEnabled) {
            withContext(Dispatchers.IO) {
                playWhistlePcm(signal)
            }
        }
    }

    private fun triggerVibration(context: Context, signal: SignalType) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val pattern = buildList {
                    add(0L)
                    repeat(signal.count) { i ->
                        add(signal.burstMs.toLong())
                        if (i < signal.count - 1) add(signal.gapMs.toLong())
                    }
                }.toLongArray()
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(signal.burstMs.toLong())
            }
        }
    }

    private fun playWhistlePcm(signal: SignalType) {
        val pcm = buildWhistleSequence(signal)
        if (pcm.isEmpty()) return
        val byteSize = pcm.size * 2
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val totalMs = signal.count * signal.burstMs + (signal.count - 1) * signal.gapMs + 120
            Thread.sleep(totalMs.toLong())
        } catch (_: Exception) {
            // Safely ignore on devices without audio output
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    private fun buildWhistleSequence(signal: SignalType): ShortArray {
        val burstSamples = (SAMPLE_RATE * signal.burstMs) / 1000
        val gapSamples = (SAMPLE_RATE * signal.gapMs) / 1000
        val totalSamples = signal.count * burstSamples + (signal.count - 1) * gapSamples
        val out = ShortArray(totalSamples)
        val rng = Random(42)

        val attackSamples = (SAMPLE_RATE * 0.018).toInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * 0.045).toInt().coerceAtLeast(1)

        var cursor = 0
        for (b in 0 until signal.count) {
            val baseFreq = when (signal) {
                SignalType.PREP_TWO -> 2760.0
                SignalType.START_ONE -> 2880.0
                SignalType.WARNING_ONE -> 2480.0
                SignalType.CAPTAIN_CUE -> 3120.0
                SignalType.STOP_THREE -> 2960.0
            }
            for (i in 0 until burstSamples) {
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                // Smooth attack/release envelope
                val env = when {
                    i < attackSamples -> i.toDouble() / attackSamples
                    i > burstSamples - releaseSamples -> ((burstSamples - i).toDouble() / releaseSamples).coerceAtLeast(0.0)
                    else -> 1.0
                }
                // Sports pea-whistle trill (36 Hz AM + slight pitch wobble)
                val trill = 0.72 + 0.28 * sin(2.0 * PI * 36.0 * t)
                val vibrato = 42.0 * sin(2.0 * PI * 36.0 * t)
                val phase1 = 2.0 * PI * (baseFreq + vibrato) * t
                val phase2 = 2.0 * PI * (baseFreq * 1.06 + vibrato * 0.7) * t
                val breathNoise = (rng.nextDouble() * 2.0 - 1.0) * 0.06
                val sample = (sin(phase1) * 0.62 + sin(phase2) * 0.26 + breathNoise) * trill * env * 0.85
                out[cursor + i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            cursor += burstSamples + gapSamples
        }
        return out
    }
}
