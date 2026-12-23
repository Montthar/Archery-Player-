package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcheryAmber
import com.example.ui.theme.ArcheryCrimson
import com.example.ui.theme.ArcheryEmerald
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.ScoreNumericStyle
import com.example.ui.theme.TimerDisplayStyle
import kotlinx.coroutines.delay

enum class TimerPhase(val labelAr: String) {
    READY("جاهز للخط"),
    PREP("استعد (10ث)"),
    SHOOT("ارمِ الآن"),
    WARNING("آخر 30 ثانية"),
    FINISHED("انتهى الوقت")
}

private fun playTimerSignal(context: Context, sound: Boolean, vibrate: Boolean, beeps: Int = 1) {
    if (vibrate) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(if (beeps >= 3) 450L else 200L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(220L)
            }
        } catch (_: Exception) {
        }
    }
    if (sound) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tg.startTone(if (beeps >= 3) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 220)
            tg.release()
        } catch (_: Exception) {
        }
    }
}

@Composable
fun TimerScreen(
    soundEnabled: Boolean,
    vibrateEnabled: Boolean
) {
    val context = LocalContext.current
    val presets = remember { listOf(90 to "90ث (3 أسهم)", 120 to "120ث (داخلي)", 180 to "180ث (6 أسهم)", 240 to "240ث (تدريب)") }
    var shootDurationSec by remember { mutableIntStateOf(120) }
    var remainingSec by remember { mutableIntStateOf(120) }
    var phase by remember { mutableStateOf(TimerPhase.READY) }
    var isRunning by remember { mutableStateOf(false) }

    // Unit converter state
    var lbsInput by remember { mutableStateOf("36") }
    var metersInput by remember { mutableStateOf("70") }
    var inchesInput by remember { mutableStateOf("28") }

    LaunchedEffect(isRunning, phase) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (phase == TimerPhase.PREP && remainingSec == 0) {
                playTimerSignal(context, soundEnabled, vibrateEnabled, beeps = 1)
                phase = TimerPhase.SHOOT
                remainingSec = shootDurationSec
            } else if (phase == TimerPhase.SHOOT && remainingSec == 30 && shootDurationSec > 35) {
                phase = TimerPhase.WARNING
                playTimerSignal(context, soundEnabled, vibrateEnabled, beeps = 1)
            } else if ((phase == TimerPhase.SHOOT || phase == TimerPhase.WARNING) && remainingSec == 0) {
                phase = TimerPhase.FINISHED
                isRunning = false
                playTimerSignal(context, soundEnabled, vibrateEnabled, beeps = 3)
            }
        }
    }

    val ringColor = when (phase) {
        TimerPhase.READY -> MaterialTheme.colorScheme.primary
        TimerPhase.PREP -> ArcheryAmber
        TimerPhase.SHOOT -> ArcheryEmerald
        TimerPhase.WARNING -> ArcheryAmber
        TimerPhase.FINISHED -> ArcheryCrimson
    }
    val totalPhaseSec = when (phase) {
        TimerPhase.PREP -> 10f
        TimerPhase.READY -> shootDurationSec.toFloat()
        else -> shootDurationSec.toFloat().coerceAtLeast(1f)
    }
    val progress = (remainingSec.toFloat() / totalPhaseSec).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(presets) { (sec, label) ->
                    FilterChip(
                        selected = shootDurationSec == sec,
                        onClick = {
                            isRunning = false
                            shootDurationSec = sec
                            phase = TimerPhase.READY
                            remainingSec = sec
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(28.dp),
                color = LightHeroCard,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ringColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = phase.labelAr,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ringColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Box(
                        modifier = Modifier.size(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 20f
                            val inset = stroke / 2f + 6f
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            drawArc(
                                color = Color.White.copy(alpha = 0.12f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        val min = remainingSec / 60
                        val sec = remainingSec % 60
                        Text(
                            text = "%d:%02d".format(min, sec),
                            style = TimerDisplayStyle,
                            color = Color.White
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!isRunning && (phase == TimerPhase.READY || phase == TimerPhase.FINISHED)) {
                                    phase = TimerPhase.PREP
                                    remainingSec = 10
                                    playTimerSignal(context, soundEnabled, vibrateEnabled, beeps = 2)
                                    isRunning = true
                                } else {
                                    isRunning = !isRunning
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRunning) ArcheryAmber else ArcheryEmerald,
                                contentColor = Color(0xFF0F172A)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(52.dp)
                                .testTag("timer_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isRunning) "إيقاف مؤقت" else "ابدأ",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        if (phase == TimerPhase.PREP) {
                            OutlinedButton(
                                onClick = {
                                    phase = TimerPhase.SHOOT
                                    remainingSec = shootDurationSec
                                    playTimerSignal(context, soundEnabled, vibrateEnabled, beeps = 1)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "تخطي الاستعداد", tint = Color.White)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                phase = TimerPhase.READY
                                remainingSec = shootDurationSec
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("timer_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "إعادة ضبط المؤقت", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Practical Archery Unit Converter
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("محوّل وحدات الرماية", style = MaterialTheme.typography.titleMedium)

                    ConverterRow(
                        label = "قوة السحب (lbs)",
                        value = lbsInput,
                        onValueChange = { lbsInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = "كيلوغرام (kg)",
                        resultValue = "%.2f".format((lbsInput.toDoubleOrNull() ?: 0.0) * 0.453592)
                    )
                    ConverterRow(
                        label = "المسافة (متر)",
                        value = metersInput,
                        onValueChange = { metersInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = "ياردة (yd)",
                        resultValue = "%.1f".format((metersInput.toDoubleOrNull() ?: 0.0) * 1.09361)
                    )
                    ConverterRow(
                        label = "طول السحب (إنش)",
                        value = inchesInput,
                        onValueChange = { inchesInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = "سنتيمتر (cm)",
                        resultValue = "%.1f".format((inchesInput.toDoubleOrNull() ?: 0.0) * 2.54)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConverterRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    resultLabel: String,
    resultValue: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(resultLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(resultValue, style = ScoreNumericStyle, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
