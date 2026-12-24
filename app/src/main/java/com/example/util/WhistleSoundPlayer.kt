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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Physically modeled multi-profile competition whistle synthesizer built in pure PCM AudioTrack
 * (zero external audio files or network permissions):
 *  - MUTED:       Silent (blocks whistle sound, optional vibration still works)
 *  - PEA_WHISTLE: Classic metallic pea-whistle (Acme Thunderer style with cork-pea flutter)
 *  - PEALESS_PRO: Clean dual-chamber pealess stadium whistle (Fox 40 style, high crisp projection)
 *  - BRASS_HORN:  Deep warm brass/air-horn competition tone (extra audible in outdoor wind)
 */
object WhistleSoundPlayer {
    private const val SAMPLE_RATE = 44100

    enum class WhistleType(
        val labelAr: String,
        val descAr: String,
        val labelEn: String,
        val descEn: String
    ) {
        PEA_WHISTLE("معدنية", "صافرة تقليدية بكرة داخلية", "Pea Whistle", "Classic cork-pea metallic whistle"),
        PEALESS_PRO("بطولات حادة", "صافرة بدون كرة عالية النقاء", "Pealess Pro", "Crisp dual-chamber tournament whistle"),
        BRASS_HORN("عميقة (بوق)", "نغمة رياضية قوية للهواء الطلق", "Brass Horn", "Deep resonant outdoor air-horn tone"),
        MUTED("صامت", "منع صوت الصفارة بالكامل", "Muted", "Silences all whistle sounds");

        companion object {
            fun safeFrom(name: String?): WhistleType =
                entries.firstOrNull { it.name == name } ?: PEA_WHISTLE
        }
    }

    enum class SignalType(val count: Int, val burstMs: Int, val gapMs: Int, val baseFreq: Double) {
        PREP_TWO(count = 2, burstMs = 330, gapMs = 185, baseFreq = 2780.0),
        START_ONE(count = 1, burstMs = 720, gapMs = 0, baseFreq = 2890.0),
        WARNING_ONE(count = 1, burstMs = 300, gapMs = 0, baseFreq = 2560.0),
        CAPTAIN_CUE(count = 2, burstMs = 190, gapMs = 115, baseFreq = 3060.0),
        STOP_THREE(count = 3, burstMs = 300, gapMs = 165, baseFreq = 2940.0)
    }

    suspend fun playSignal(
        context: Context,
        signal: SignalType,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean,
        whistleType: WhistleType = WhistleType.PEA_WHISTLE
    ) {
        if (vibrateEnabled) {
            triggerVibration(context, signal)
        }
        if (soundEnabled && whistleType != WhistleType.MUTED) {
            withContext(Dispatchers.IO) {
                playWhistlePcm(signal, whistleType)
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

    private fun playWhistlePcm(signal: SignalType, whistleType: WhistleType) {
        val pcm = buildWhistleSequence(signal, whistleType)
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
            val totalMs = (pcm.size * 1000L) / SAMPLE_RATE + 120L
            Thread.sleep(totalMs)
        } catch (_: Exception) {
            // Safely ignore on devices without audio output
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    private fun buildWhistleSequence(signal: SignalType, whistleType: WhistleType): ShortArray {
        val burstSamples = (SAMPLE_RATE * signal.burstMs) / 1000
        val gapSamples = (SAMPLE_RATE * signal.gapMs) / 1000
        val tailSamples = (SAMPLE_RATE * 230) / 1000
        val totalSamples = signal.count * burstSamples + (signal.count - 1) * gapSamples + tailSamples
        val dry = DoubleArray(totalSamples)
        val rng = Random(System.nanoTime().toInt() xor signal.ordinal xor (whistleType.ordinal shl 4))

        val baseFreqForType = when (whistleType) {
            WhistleType.PEA_WHISTLE -> signal.baseFreq
            WhistleType.PEALESS_PRO -> signal.baseFreq * 1.18 // crisp ~3.3–3.5 kHz dual-chamber
            WhistleType.BRASS_HORN -> signal.baseFreq * 0.24  // rich ~660–720 Hz horn root
            WhistleType.MUTED -> return ShortArray(0)
        }

        // Bandpass biquad coefficients for breath air rush
        val bpFreq = if (whistleType == WhistleType.BRASS_HORN) baseFreqForType * 2.1 else baseFreqForType * 1.04
        val bpQ = if (whistleType == WhistleType.PEALESS_PRO) 3.4 else 2.5
        val omega = 2.0 * PI * bpFreq / SAMPLE_RATE
        val alpha = sin(omega) / (2.0 * bpQ)
        val a0 = 1.0 + alpha
        val b0 = alpha / a0
        val b2 = -alpha / a0
        val a1 = (-2.0 * cos(omega)) / a0
        val a2 = (1.0 - alpha) / a0

        val attackSamples = (SAMPLE_RATE * (if (whistleType == WhistleType.BRASS_HORN) 0.032 else 0.020)).toInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * 0.068).toInt().coerceAtLeast(1)

        var cursor = 0
        for (b in 0 until signal.count) {
            val blastFreq = baseFreqForType * (1.0 + (rng.nextDouble() - 0.5) * 0.014)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var phase4 = 0.0
            var trillPhase = rng.nextDouble() * 2.0 * PI
            var trillRateSmooth = 35.0 + rng.nextDouble() * 6.0

            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0

            for (i in 0 until burstSamples) {
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val progress = i.toDouble() / burstSamples.toDouble()

                val attackEnv = if (i < attackSamples) {
                    val u = i.toDouble() / attackSamples
                    u * u * (3.0 - 2.0 * u)
                } else 1.0

                val releaseEnv = if (i > burstSamples - releaseSamples) {
                    val u = ((burstSamples - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                    u * u
                } else 1.0

                val swell = 0.90 + 0.10 * sin(PI * progress)
                val env = attackEnv * releaseEnv * swell

                val white = rng.nextDouble() * 2.0 - 1.0
                val bp = b0 * white + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1
                x1 = white
                y2 = y1
                y1 = bp

                val sample = when (whistleType) {
                    WhistleType.PEA_WHISTLE -> {
                        val attackGlide = -125.0 * exp(-t * 58.0)
                        val releaseDrop = if (i > burstSamples - releaseSamples) {
                            val u = 1.0 - ((burstSamples - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                            -105.0 * u * u
                        } else 0.0
                        val targetRate = 36.5 + 5.5 * sin(2.0 * PI * 3.1 * t) + (rng.nextDouble() - 0.5) * 3.0
                        trillRateSmooth += (targetRate - trillRateSmooth) * 0.004
                        trillPhase += (2.0 * PI * trillRateSmooth) / SAMPLE_RATE
                        val trillRaw = sin(trillPhase)
                        val peaAmp = 0.62 + 0.38 * (0.5 + 0.5 * trillRaw)
                        val peaPitch = 48.0 * trillRaw + 16.0 * sin(trillPhase * 2.0 + 0.6)
                        val instFreq = (blastFreq + attackGlide + releaseDrop + peaPitch).coerceAtLeast(1200.0)
                        phase1 += (2.0 * PI * instFreq) / SAMPLE_RATE
                        phase2 += (2.0 * PI * (instFreq * 1.036)) / SAMPLE_RATE
                        phase3 += (2.0 * PI * (instFreq * 2.006)) / SAMPLE_RATE
                        phase4 += (2.0 * PI * (instFreq * 2.97)) / SAMPLE_RATE
                        val tone = sin(phase1) * 0.62 + sin(phase2) * 0.24 + sin(phase3) * 0.11 + sin(phase4) * 0.045
                        val puff = 0.42 * exp(-t * 28.0) + 0.14
                        tone * peaAmp + bp * puff * (0.7 + 0.3 * (1.0 - peaAmp))
                    }

                    WhistleType.PEALESS_PRO -> {
                        // Fox 40 style: ultra-clean dual harmonic chambers, rapid crisp lock-in, no cork pea wobble
                        val attackGlide = -85.0 * exp(-t * 82.0)
                        val releaseDrop = if (i > burstSamples - releaseSamples) {
                            val u = 1.0 - ((burstSamples - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                            -65.0 * u * u
                        } else 0.0
                        val instFreq = (blastFreq + attackGlide + releaseDrop).coerceAtLeast(1500.0)
                        phase1 += (2.0 * PI * instFreq) / SAMPLE_RATE
                        phase2 += (2.0 * PI * (instFreq * 1.092)) / SAMPLE_RATE // strong second chamber resonance
                        phase3 += (2.0 * PI * (instFreq * 1.186)) / SAMPLE_RATE // third chamber shimmer
                        phase4 += (2.0 * PI * (instFreq * 2.01)) / SAMPLE_RATE
                        val tone = sin(phase1) * 0.56 + sin(phase2) * 0.30 + sin(phase3) * 0.16 + sin(phase4) * 0.08
                        val puff = 0.34 * exp(-t * 42.0) + 0.09
                        tone + bp * puff
                    }

                    WhistleType.BRASS_HORN -> {
                        // Deep stadium brass/air horn (dual detuned chord fifth for commanding presence)
                        val glide = -24.0 * exp(-t * 40.0)
                        val instFreq = (blastFreq + glide).coerceAtLeast(180.0)
                        phase1 += (2.0 * PI * instFreq) / SAMPLE_RATE
                        phase2 += (2.0 * PI * (instFreq * 1.25)) / SAMPLE_RATE // warm major third/fifth layer
                        phase3 += (2.0 * PI * (instFreq * 2.0)) / SAMPLE_RATE
                        phase4 += (2.0 * PI * (instFreq * 3.0)) / SAMPLE_RATE
                        val brassCore = sin(phase1) * 0.50 +
                            sin(phase2) * 0.28 +
                            sin(phase3) * 0.22 +
                            sin(phase4) * 0.13
                        val airLayer = bp * (0.22 * exp(-t * 18.0) + 0.06)
                        brassCore + airLayer
                    }

                    WhistleType.MUTED -> 0.0
                }
                dry[cursor + i] = sample * env
            }
            cursor += burstSamples + gapSamples
        }

        // Subtle outdoor/hall slapback tail reverb
        val wet = DoubleArray(totalSamples)
        val taps = listOf(
            (SAMPLE_RATE * 0.027).toInt() to 0.20,
            (SAMPLE_RATE * 0.061).toInt() to 0.13,
            (SAMPLE_RATE * 0.107).toInt() to 0.08,
            (SAMPLE_RATE * 0.163).toInt() to 0.045
        )
        var peak = 0.0
        for (i in 0 until totalSamples) {
            var s = dry[i]
            for ((delaySamp, gain) in taps) {
                val srcIdx = i - delaySamp
                if (srcIdx >= 0) s += dry[srcIdx] * gain
            }
            val shaped = tanh(s * if (whistleType == WhistleType.BRASS_HORN) 1.65 else 1.45)
            wet[i] = shaped
            val absV = abs(shaped)
            if (absV > peak) peak = absV
        }

        val scale = if (peak > 0.0001) 0.92 / peak else 1.0
        return ShortArray(totalSamples) { i ->
            (wet[i] * scale * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }
}
