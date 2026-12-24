package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcheryAmber
import com.example.ui.theme.ArcheryCrimson
import com.example.ui.theme.ArcheryEmerald
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.LightHeroCardSurface
import com.example.ui.theme.ScoreNumericStyle
import com.example.ui.theme.TimerDisplayStyle
import com.example.util.CaptainVoiceSpeaker
import com.example.util.WhistleSoundPlayer
import com.example.util.WhistleSoundPlayer.SignalType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TimerPhase(val labelAr: String) {
    READY("جاهز على خط الانتظار"),
    PREP("التجهيز (صفارتان)"),
    SHOOT("ارمِ الآن (صفارة واحدة)"),
    WARNING("وقت الإنذار المتبقي"),
    FINISHED("انتهى الوقت (3 صفارات)")
}

@Composable
fun TimerScreen(
    soundEnabled: Boolean,
    vibrateEnabled: Boolean,
    warningEnabled: Boolean = true,
    defaultPrepSec: Int = 10,
    defaultShootSec: Int = 120,
    defaultWarningSec: Int = 30,
    captainCueEnabled: Boolean = true,
    captainCueAfterSec: Int = 60,
    captainCueMessage: String = "",
    onUpdateDefaults: (prepSec: Int, shootSec: Int, warningSec: Int) -> Unit = { _, _, _ -> },
    onCaptainCueChange: (enabled: Boolean, afterSec: Int) -> Unit = { _, _ -> },
    onCaptainCueMessageChange: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shootPresets = remember { listOf(90 to "90ث", 120 to "120ث", 180 to "180ث", 240 to "240ث") }
    val prepPresets = remember { listOf(10, 15, 20, 30) }
    val warnPresets = remember { listOf(15, 20, 30, 45) }
    val captainCuePresets = remember {
        listOf(30 to "30ث", 60 to "1 د", 90 to "1:30", 120 to "2 د", 180 to "3 د")
    }

    var prepDurationSec by remember(defaultPrepSec) { mutableIntStateOf(defaultPrepSec) }
    var shootDurationSec by remember(defaultShootSec) { mutableIntStateOf(defaultShootSec) }
    var warningSec by remember(defaultWarningSec) { mutableIntStateOf(defaultWarningSec) }
    var cueEnabled by remember(captainCueEnabled) { mutableStateOf(captainCueEnabled) }
    var cueAfterSec by remember(captainCueAfterSec) { mutableIntStateOf(captainCueAfterSec) }
    var cueMessage by remember(captainCueMessage) { mutableStateOf(captainCueMessage) }
    var warningTriggered by remember { mutableStateOf(false) }
    var captainCueTriggered by remember { mutableStateOf(false) }

    val resolvedCaptainPhrase = cueMessage.trim().ifBlank {
        CaptainVoiceSpeaker.defaultSpokenMessage(cueAfterSec)
    }

    LaunchedEffect(Unit) {
        CaptainVoiceSpeaker.warmUp(context)
    }

    var remainingSec by remember { mutableIntStateOf(defaultShootSec) }
    var phase by remember { mutableStateOf(TimerPhase.READY) }
    var isRunning by remember { mutableStateOf(false) }

    // Unit converter state
    var lbsInput by remember { mutableStateOf("36") }
    var metersInput by remember { mutableStateOf("70") }
    var inchesInput by remember { mutableStateOf("28") }

    LaunchedEffect(
        isRunning,
        phase,
        prepDurationSec,
        shootDurationSec,
        warningSec,
        warningEnabled,
        cueEnabled,
        cueAfterSec,
        cueMessage
    ) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (phase == TimerPhase.PREP && remainingSec == 0) {
                phase = TimerPhase.SHOOT
                remainingSec = shootDurationSec
                warningTriggered = false
                captainCueTriggered = false
                scope.launch {
                    WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, soundEnabled, vibrateEnabled)
                }
            } else if (phase == TimerPhase.SHOOT || phase == TimerPhase.WARNING) {
                val elapsedShootSec = shootDurationSec - remainingSec
                val shouldFireCaptainCue = cueEnabled &&
                    !captainCueTriggered &&
                    cueAfterSec in 1 until shootDurationSec &&
                    elapsedShootSec == cueAfterSec
                val shouldFireWarning = warningEnabled &&
                    !warningTriggered &&
                    phase == TimerPhase.SHOOT &&
                    remainingSec == warningSec &&
                    shootDurationSec > warningSec + 3

                if (shouldFireCaptainCue) {
                    captainCueTriggered = true
                    val spokenText = cueMessage.trim().ifBlank {
                        CaptainVoiceSpeaker.defaultSpokenMessage(cueAfterSec)
                    }
                    CaptainVoiceSpeaker.speak(context, spokenText, soundEnabled, vibrateEnabled)
                }
                if (shouldFireWarning) {
                    warningTriggered = true
                    phase = TimerPhase.WARNING
                    if (!shouldFireCaptainCue) {
                        scope.launch {
                            WhistleSoundPlayer.playSignal(context, SignalType.WARNING_ONE, soundEnabled, vibrateEnabled)
                        }
                    }
                }
                if (remainingSec == 0) {
                    phase = TimerPhase.FINISHED
                    isRunning = false
                    scope.launch {
                        WhistleSoundPlayer.playSignal(context, SignalType.STOP_THREE, soundEnabled, vibrateEnabled)
                    }
                }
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
        TimerPhase.PREP -> prepDurationSec.toFloat().coerceAtLeast(1f)
        TimerPhase.READY -> shootDurationSec.toFloat().coerceAtLeast(1f)
        else -> shootDurationSec.toFloat().coerceAtLeast(1f)
    }
    val progress = (remainingSec.toFloat() / totalPhaseSec).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Main Tournament Timer Display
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
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ringColor.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (phase == TimerPhase.WARNING) "تنبيه! متبقي $warningSec ثانية" else phase.labelAr,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ringColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Box(
                        modifier = Modifier.size(210.dp),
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val min = remainingSec / 60
                            val sec = remainingSec % 60
                            Text(
                                text = "%d:%02d".format(min, sec),
                                style = TimerDisplayStyle,
                                color = Color.White
                            )
                            Text(
                                text = when (phase) {
                                    TimerPhase.READY -> "تجهيز ${prepDurationSec}ث • رمي ${shootDurationSec}ث"
                                    TimerPhase.PREP -> "متبقي للتجهيز ${remainingSec}ث"
                                    TimerPhase.SHOOT, TimerPhase.WARNING -> "متبقي للرمي ${remainingSec}ث"
                                    TimerPhase.FINISHED -> "توقف واسحب السهام"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    if (cueEnabled && cueAfterSec in 1 until shootDurationSec) {
                        val elapsed = (shootDurationSec - remainingSec).coerceAtLeast(0)
                        val cueBadgeText = when {
                            captainCueTriggered -> "✓ تحدث الكابتن: \"$resolvedCaptainPhrase\""
                            phase == TimerPhase.SHOOT || phase == TimerPhase.WARNING -> {
                                val secUntilCue = (cueAfterSec - elapsed).coerceAtLeast(0)
                                "كلام الكابتن خلال %d:%02d: \"$resolvedCaptainPhrase\"".format(secUntilCue / 60, secUntilCue % 60)
                            }
                            else -> "كلام الكابتن بعد ${formatDurationAr(cueAfterSec)}: \"$resolvedCaptainPhrase\""
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (captainCueTriggered) ArcheryEmerald.copy(alpha = 0.22f) else ArcheryGold.copy(alpha = 0.18f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cueBadgeText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (captainCueTriggered) ArcheryEmerald else ArcheryGold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!isRunning && (phase == TimerPhase.READY || phase == TimerPhase.FINISHED)) {
                                    phase = TimerPhase.PREP
                                    remainingSec = prepDurationSec
                                    warningTriggered = false
                                    captainCueTriggered = false
                                    isRunning = true
                                    scope.launch {
                                        WhistleSoundPlayer.playSignal(context, SignalType.PREP_TWO, soundEnabled, vibrateEnabled)
                                    }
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
                                text = if (isRunning) "إيقاف مؤقت" else "ابدأ (صافرتان)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }

                        if (phase == TimerPhase.PREP) {
                            OutlinedButton(
                                onClick = {
                                    phase = TimerPhase.SHOOT
                                    remainingSec = shootDurationSec
                                    warningTriggered = false
                                    captainCueTriggered = false
                                    scope.launch {
                                        WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, soundEnabled, vibrateEnabled)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "بدء الرماية الآن", tint = Color.White)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                phase = TimerPhase.READY
                                remainingSec = shootDurationSec
                                warningTriggered = false
                                captainCueTriggered = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("timer_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "إعادة ضبط المؤقت", tint = Color.White)
                        }
                    }

                    // Quick Whistle Sound Test Bar (Tournament signals)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LightHeroCardSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ArcheryGold, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "اختبار صافرة البطولات",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WhistleTestButton(
                                    label = "تجهيز (2)",
                                    color = ArcheryAmber,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.PREP_TWO, true, vibrateEnabled) }
                                    }
                                )
                                WhistleTestButton(
                                    label = "بداية (1)",
                                    color = ArcheryEmerald,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, true, vibrateEnabled) }
                                    }
                                )
                                WhistleTestButton(
                                    label = "كلام الكابتن",
                                    color = ArcheryGold,
                                    modifier = Modifier.weight(1.2f),
                                    onClick = {
                                        CaptainVoiceSpeaker.speak(
                                            context = context,
                                            message = resolvedCaptainPhrase,
                                            soundEnabled = true,
                                            vibrateEnabled = vibrateEnabled
                                        )
                                    }
                                )
                                WhistleTestButton(
                                    label = "انتهى (3)",
                                    color = ArcheryCrimson,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.STOP_THREE, true, vibrateEnabled) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Coach Timer Adjustment Panel
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("إعدادات المدرب للأوقات", style = MaterialTheme.typography.titleMedium)

                    // Captain automatic elapsed-time sound cue panel
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "كلام الكابتن التلقائي (صوت ناطق)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "يتكلم الكابتن بالعربية بعد الوقت المحدد بدلاً من الصفارة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = cueEnabled,
                                    onCheckedChange = { enabled ->
                                        cueEnabled = enabled
                                        captainCueTriggered = false
                                        onCaptainCueChange(enabled, cueAfterSec)
                                    },
                                    modifier = Modifier.testTag("captain_cue_switch")
                                )
                            }

                            if (cueEnabled) {
                                CoachTimeStepper(
                                    label = "يتكلم الكابتن بعد مرور",
                                    seconds = cueAfterSec,
                                    step = 10,
                                    min = 5,
                                    max = (shootDurationSec - 5).coerceAtLeast(5),
                                    displayFormatter = ::formatDurationAr,
                                    onValueChange = { newVal ->
                                        cueAfterSec = newVal
                                        captainCueTriggered = false
                                        onCaptainCueChange(cueEnabled, newVal)
                                    }
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(captainCuePresets) { (sec, label) ->
                                        FilterChip(
                                            selected = cueAfterSec == sec,
                                            onClick = {
                                                cueAfterSec = sec
                                                captainCueTriggered = false
                                                onCaptainCueChange(cueEnabled, sec)
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("captain_cue_preset_$sec")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = cueMessage,
                                    onValueChange = { newText ->
                                        val trimmed = newText.take(120)
                                        cueMessage = trimmed
                                        onCaptainCueMessageChange(trimmed)
                                    },
                                    label = { Text("ماذا يقول الكابتن؟") },
                                    placeholder = { Text(CaptainVoiceSpeaker.defaultSpokenMessage(cueAfterSec)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("captain_cue_message_input")
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CaptainVoiceSpeaker.quickPhrasePresets) { preset ->
                                        FilterChip(
                                            selected = cueMessage.trim() == preset,
                                            onClick = {
                                                cueMessage = preset
                                                onCaptainCueMessageChange(preset)
                                            },
                                            label = { Text(preset) }
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        CaptainVoiceSpeaker.speak(
                                            context = context,
                                            message = resolvedCaptainPhrase,
                                            soundEnabled = true,
                                            vibrateEnabled = vibrateEnabled
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("test_captain_voice_button")
                                ) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("سماع كلام الكابتن الآن")
                                }

                                if (cueAfterSec >= shootDurationSec) {
                                    Text(
                                        text = "اختر وقتاً أقل من مدة الرماية (${shootDurationSec}ث) حتى يتكلم الكابتن تلقائياً.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    CoachTimeStepper(
                        label = "وقت التجهيز (قبل صفارة البداية)",
                        seconds = prepDurationSec,
                        step = 5,
                        min = 5,
                        max = 60,
                        onValueChange = { newVal ->
                            prepDurationSec = newVal
                            if (phase == TimerPhase.PREP && !isRunning) remainingSec = newVal
                            onUpdateDefaults(newVal, shootDurationSec, warningSec)
                        }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(prepPresets) { s ->
                            FilterChip(
                                selected = prepDurationSec == s,
                                onClick = {
                                    prepDurationSec = s
                                    if (phase == TimerPhase.PREP && !isRunning) remainingSec = s
                                    onUpdateDefaults(s, shootDurationSec, warningSec)
                                },
                                label = { Text("${s}ث") }
                            )
                        }
                    }

                    CoachTimeStepper(
                        label = "مدة الرماية (كم ثانية لكل إرسال)",
                        seconds = shootDurationSec,
                        step = 10,
                        min = 10,
                        max = 600,
                        onValueChange = { newVal ->
                            shootDurationSec = newVal
                            if (!isRunning && phase == TimerPhase.READY) remainingSec = newVal
                            onUpdateDefaults(prepDurationSec, newVal, warningSec)
                        }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(shootPresets) { (sec, label) ->
                            FilterChip(
                                selected = shootDurationSec == sec,
                                onClick = {
                                    isRunning = false
                                    shootDurationSec = sec
                                    phase = TimerPhase.READY
                                    remainingSec = sec
                                    warningTriggered = false
                                    captainCueTriggered = false
                                    onUpdateDefaults(prepDurationSec, sec, warningSec)
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    CoachTimeStepper(
                        label = "صافرة تنبيه قبل الانتهاء بـ",
                        seconds = warningSec,
                        step = 5,
                        min = 5,
                        max = 120,
                        onValueChange = { newVal ->
                            warningSec = newVal
                            onUpdateDefaults(prepDurationSec, shootDurationSec, newVal)
                        }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(warnPresets) { s ->
                            FilterChip(
                                selected = warningSec == s,
                                onClick = {
                                    warningSec = s
                                    onUpdateDefaults(prepDurationSec, shootDurationSec, s)
                                },
                                label = { Text("${s}ث") }
                            )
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
                    modifier = Modifier.padding(16.dp),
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
private fun WhistleTestButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.2f),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = color,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CoachTimeStepper(
    label: String,
    seconds: Int,
    step: Int,
    min: Int,
    max: Int,
    displayFormatter: (Int) -> String = { "${it}ث" },
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onValueChange((seconds - step).coerceAtLeast(min)) },
                enabled = seconds > min
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "إنقاص")
            }
            Text(
                text = displayFormatter(seconds),
                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(68.dp),
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = { onValueChange((seconds + step).coerceAtMost(max)) },
                enabled = seconds < max
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "زيادة")
            }
        }
    }
}

private fun formatDurationAr(seconds: Int): String {
    val mins = seconds / 60
    val rem = seconds % 60
    return when {
        mins == 0 -> "${rem}ث"
        rem == 0 -> "$mins د"
        else -> "%d:%02d د".format(mins, rem)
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
