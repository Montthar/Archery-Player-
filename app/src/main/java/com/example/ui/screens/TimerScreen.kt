package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeOff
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
import com.example.data.CaptainCueItem
import com.example.data.LocalAppLanguage
import com.example.data.tr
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
import com.example.util.WhistleSoundPlayer.WhistleType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

enum class TimerPhase(val labelAr: String, val labelEn: String) {
    READY("جاهز على خط الانتظار", "Ready on Waiting Line"),
    PREP("التجهيز (صفارتان)", "Prepare (2 Whistles)"),
    SHOOT("ارمِ الآن (صفارة واحدة)", "Shoot Now (1 Whistle)"),
    WARNING("وقت الإنذار المتبقي", "Warning Time Remaining"),
    FINISHED("انتهى الوقت (3 صفارات)", "Time Up (3 Whistles)")
}

private const val MAX_CAPTAIN_CUES = 8

@Composable
fun TimerScreen(
    soundEnabled: Boolean,
    whistleType: WhistleType = WhistleType.PEA_WHISTLE,
    vibrateEnabled: Boolean,
    warningEnabled: Boolean = true,
    defaultPrepSec: Int = 10,
    defaultShootSec: Int = 120,
    defaultWarningSec: Int = 30,
    captainCueEnabled: Boolean = true,
    captainCues: List<CaptainCueItem> = listOf(CaptainCueItem(id = "default_1", afterSec = 60)),
    onWhistleTypeChange: (WhistleType) -> Unit = {},
    onUpdateDefaults: (prepSec: Int, shootSec: Int, warningSec: Int) -> Unit = { _, _, _ -> },
    onCaptainCueEnabledChange: (Boolean) -> Unit = {},
    onCaptainCuesChange: (List<CaptainCueItem>) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val useEn = !language.isRtl
    val shootPresets = remember(useEn) {
        val unit = if (useEn) "s" else "ث"
        listOf(90 to "90$unit", 120 to "120$unit", 180 to "180$unit", 240 to "240$unit")
    }
    val prepPresets = remember { listOf(10, 15, 20, 30) }
    val warnPresets = remember { listOf(15, 20, 30, 45) }
    val cuePresets = remember(useEn) {
        val secU = if (useEn) "s" else "ث"
        val minU = if (useEn) "m" else " د"
        listOf(30 to "30$secU", 60 to "1$minU", 90 to "1:30", 120 to "2$minU", 180 to "3$minU")
    }

    var selectedWhistle by remember(whistleType) { mutableStateOf(whistleType) }
    var prepDurationSec by remember(defaultPrepSec) { mutableIntStateOf(defaultPrepSec) }
    var shootDurationSec by remember(defaultShootSec) { mutableIntStateOf(defaultShootSec) }
    var warningSec by remember(defaultWarningSec) { mutableIntStateOf(defaultWarningSec) }
    var cueEnabled by remember(captainCueEnabled) { mutableStateOf(captainCueEnabled) }
    var cuesList by remember(captainCues) { mutableStateOf(captainCues) }

    var warningTriggered by remember { mutableStateOf(false) }
    var triggeredCueIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var remainingSec by remember { mutableIntStateOf(defaultShootSec) }
    var phase by remember { mutableStateOf(TimerPhase.READY) }
    var isRunning by remember { mutableStateOf(false) }

    val effectiveSoundOn = soundEnabled && selectedWhistle != WhistleType.MUTED
    val activeCuesSorted = remember(cuesList, shootDurationSec) {
        cuesList.filter { it.enabled && it.afterSec in 1 until shootDurationSec }.sortedBy { it.afterSec }
    }

    // Unit converter state
    var lbsInput by remember { mutableStateOf("36") }
    var metersInput by remember { mutableStateOf("70") }
    var inchesInput by remember { mutableStateOf("28") }

    LaunchedEffect(Unit) {
        CaptainVoiceSpeaker.warmUp(context)
    }

    LaunchedEffect(
        isRunning,
        phase,
        prepDurationSec,
        shootDurationSec,
        warningSec,
        warningEnabled,
        cueEnabled,
        cuesList,
        selectedWhistle,
        effectiveSoundOn,
        vibrateEnabled
    ) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (phase == TimerPhase.PREP && remainingSec == 0) {
                phase = TimerPhase.SHOOT
                remainingSec = shootDurationSec
                warningTriggered = false
                triggeredCueIds = emptySet()
                scope.launch {
                    WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, effectiveSoundOn, vibrateEnabled, selectedWhistle)
                }
            } else if (phase == TimerPhase.SHOOT || phase == TimerPhase.WARNING) {
                val elapsedShootSec = shootDurationSec - remainingSec
                val dueCues = if (cueEnabled) {
                    cuesList.filter { cue ->
                        cue.enabled &&
                            cue.afterSec in 1 until shootDurationSec &&
                            cue.afterSec == elapsedShootSec &&
                            cue.id !in triggeredCueIds
                    }
                } else emptyList()

                if (dueCues.isNotEmpty()) {
                    triggeredCueIds = triggeredCueIds + dueCues.map { it.id }
                    val sep = if (useEn) ", " else "، "
                    val combinedSpeech = dueCues.joinToString(sep) { cue ->
                        cue.message.trim().ifBlank { CaptainVoiceSpeaker.defaultSpokenMessage(cue.afterSec, useEnglish = useEn) }
                    }
                    CaptainVoiceSpeaker.speak(context, combinedSpeech, soundEnabled = true, vibrateEnabled = vibrateEnabled, useEnglish = useEn)
                }

                val shouldFireWarning = warningEnabled &&
                    !warningTriggered &&
                    phase == TimerPhase.SHOOT &&
                    remainingSec == warningSec &&
                    shootDurationSec > warningSec + 3

                if (shouldFireWarning) {
                    warningTriggered = true
                    phase = TimerPhase.WARNING
                    if (dueCues.isEmpty()) {
                        scope.launch {
                            WhistleSoundPlayer.playSignal(context, SignalType.WARNING_ONE, effectiveSoundOn, vibrateEnabled, selectedWhistle)
                        }
                    }
                }

                if (remainingSec == 0) {
                    phase = TimerPhase.FINISHED
                    isRunning = false
                    scope.launch {
                        WhistleSoundPlayer.playSignal(context, SignalType.STOP_THREE, effectiveSoundOn, vibrateEnabled, selectedWhistle)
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
                            text = if (phase == TimerPhase.WARNING) {
                                tr("تنبيه! متبقي $warningSec ثانية", "Warning! ${warningSec}s left")
                            } else {
                                tr(phase.labelAr, phase.labelEn)
                            },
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
                                    TimerPhase.READY -> tr("تجهيز ${prepDurationSec}ث • رمي ${shootDurationSec}ث", "Prep ${prepDurationSec}s • Shoot ${shootDurationSec}s")
                                    TimerPhase.PREP -> tr("متبقي للتجهيز ${remainingSec}ث", "Prep left: ${remainingSec}s")
                                    TimerPhase.SHOOT, TimerPhase.WARNING -> tr("متبقي للرمي ${remainingSec}ث", "Shoot left: ${remainingSec}s")
                                    TimerPhase.FINISHED -> tr("توقف واسحب السهام", "Stop & retrieve arrows")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    if (cueEnabled && activeCuesSorted.isNotEmpty()) {
                        val elapsed = (shootDurationSec - remainingSec).coerceAtLeast(0)
                        val doneCount = activeCuesSorted.count { it.id in triggeredCueIds }
                        val nextCue = activeCuesSorted.firstOrNull { it.id !in triggeredCueIds }
                        val cueBadgeText = when {
                            nextCue == null -> tr(
                                "✓ اكتملت تنبيهات الكابتن (${activeCuesSorted.size}/${activeCuesSorted.size})",
                                "✓ Captain cues completed (${activeCuesSorted.size}/${activeCuesSorted.size})"
                            )
                            phase == TimerPhase.SHOOT || phase == TimerPhase.WARNING -> {
                                val secUntil = (nextCue.afterSec - elapsed).coerceAtLeast(0)
                                val msgPreview = nextCue.message.trim().ifBlank { CaptainVoiceSpeaker.defaultSpokenMessage(nextCue.afterSec, useEnglish = useEn) }
                                tr(
                                    "التنبيه القادم (${doneCount + 1}/${activeCuesSorted.size}) خلال %d:%02d — \"$msgPreview\"",
                                    "Next cue (${doneCount + 1}/${activeCuesSorted.size}) in %d:%02d — \"$msgPreview\""
                                ).format(secUntil / 60, secUntil % 60)
                            }
                            else -> tr(
                                "مجدول ${activeCuesSorted.size} تنبيهات صوتية للكابتن (أولها بعد ${formatDuration(nextCue.afterSec, false)})",
                                "${activeCuesSorted.size} captain voice cues scheduled (first at ${formatDuration(nextCue.afterSec, true)})"
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (nextCue == null) ArcheryEmerald.copy(alpha = 0.22f) else ArcheryGold.copy(alpha = 0.18f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cueBadgeText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (nextCue == null) ArcheryEmerald else ArcheryGold,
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
                                    triggeredCueIds = emptySet()
                                    isRunning = true
                                    scope.launch {
                                        WhistleSoundPlayer.playSignal(context, SignalType.PREP_TWO, effectiveSoundOn, vibrateEnabled, selectedWhistle)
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
                                text = if (isRunning) tr("إيقاف مؤقت", "Pause") else tr("ابدأ (صافرتان)", "Start (2 Whistles)"),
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
                                    triggeredCueIds = emptySet()
                                    scope.launch {
                                        WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, effectiveSoundOn, vibrateEnabled, selectedWhistle)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = tr("بدء الرماية الآن", "Skip to shoot"), tint = Color.White)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                phase = TimerPhase.READY
                                remainingSec = shootDurationSec
                                warningTriggered = false
                                triggeredCueIds = emptySet()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("timer_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = tr("إعادة ضبط المؤقت", "Reset timer"), tint = Color.White)
                        }
                    }

                    // Whistle Type Selector + Quick Test Bar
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
                                Icon(
                                    imageVector = if (selectedWhistle == WhistleType.MUTED) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = if (selectedWhistle == WhistleType.MUTED) ArcheryCrimson else ArcheryGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr("نوع الصفارة والاختبار", "Whistle Type & Test"),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(WhistleType.entries) { type ->
                                    val selected = selectedWhistle == type
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedWhistle = type
                                            onWhistleTypeChange(type)
                                            if (type != WhistleType.MUTED) {
                                                scope.launch {
                                                    WhistleSoundPlayer.playSignal(context, SignalType.WARNING_ONE, true, false, type)
                                                }
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tr(type.labelAr, type.labelEn),
                                                color = if (selected) Color(0xFF0F172A) else Color.White
                                            )
                                        },
                                        modifier = Modifier.testTag("whistle_type_${type.name.lowercase()}")
                                    )
                                }
                            }

                            if (selectedWhistle == WhistleType.MUTED) {
                                Text(
                                    text = tr(
                                        "تم منع صوت الصفارة — سيعمل الاهتزاز فقط إن كان مفعّلاً.",
                                        "Whistle sound muted — vibration still works if enabled."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcheryAmber
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WhistleTestButton(
                                    label = tr("تجهيز (2)", "Prep (2)"),
                                    color = ArcheryAmber,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val testType = if (selectedWhistle == WhistleType.MUTED) WhistleType.MUTED else selectedWhistle
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.PREP_TWO, testType != WhistleType.MUTED, vibrateEnabled, testType) }
                                    }
                                )
                                WhistleTestButton(
                                    label = tr("بداية (1)", "Start (1)"),
                                    color = ArcheryEmerald,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val testType = if (selectedWhistle == WhistleType.MUTED) WhistleType.MUTED else selectedWhistle
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.START_ONE, testType != WhistleType.MUTED, vibrateEnabled, testType) }
                                    }
                                )
                                WhistleTestButton(
                                    label = tr("الكابتن", "Captain"),
                                    color = ArcheryGold,
                                    modifier = Modifier.weight(1.1f),
                                    onClick = {
                                        val firstCue = activeCuesSorted.firstOrNull() ?: cuesList.firstOrNull()
                                        val phrase = firstCue?.message?.trim()?.ifBlank {
                                            CaptainVoiceSpeaker.defaultSpokenMessage(firstCue.afterSec, useEnglish = useEn)
                                        } ?: CaptainVoiceSpeaker.defaultSpokenMessage(60, useEnglish = useEn)
                                        CaptainVoiceSpeaker.speak(context, phrase, soundEnabled = true, vibrateEnabled = vibrateEnabled, useEnglish = useEn)
                                    }
                                )
                                WhistleTestButton(
                                    label = tr("انتهى (3)", "Stop (3)"),
                                    color = ArcheryCrimson,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val testType = if (selectedWhistle == WhistleType.MUTED) WhistleType.MUTED else selectedWhistle
                                        scope.launch { WhistleSoundPlayer.playSignal(context, SignalType.STOP_THREE, testType != WhistleType.MUTED, vibrateEnabled, testType) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Coach Timer & Multi-Cue Captain Voice Panel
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
                    Text(tr("إعدادات المدرب وكلام الكابتن", "Coach Settings & Captain Voice"), style = MaterialTheme.typography.titleMedium)

                    // Multi-Cue Captain Voice Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        text = tr(
                                            "تنبيهات الكابتن الصوتية (${cuesList.count { it.enabled }}/${cuesList.size})",
                                            "Captain Voice Cues (${cuesList.count { it.enabled }}/${cuesList.size})"
                                        ),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = tr(
                                            "أضف صوت الكابتن مرة أو 3 أو 4 مرات بأوقات وكلمات مختلفة.",
                                            "Add multiple spoken captain cues at different times and phrases."
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = cueEnabled,
                                    onCheckedChange = { enabled ->
                                        cueEnabled = enabled
                                        triggeredCueIds = emptySet()
                                        onCaptainCueEnabledChange(enabled)
                                    },
                                    modifier = Modifier.testTag("captain_cue_switch")
                                )
                            }

                            if (cueEnabled) {
                                cuesList.forEachIndexed { idx, cue ->
                                    CaptainCueEditorCard(
                                        index = idx,
                                        cue = cue,
                                        maxSec = (shootDurationSec - 5).coerceAtLeast(10),
                                        presets = cuePresets,
                                        onUpdate = { updated ->
                                            val newList = cuesList.toMutableList().apply { set(idx, updated) }
                                            cuesList = newList
                                            triggeredCueIds = triggeredCueIds - updated.id
                                            onCaptainCuesChange(newList)
                                        },
                                        onDelete = {
                                            val newList = cuesList.filterIndexed { i, _ -> i != idx }
                                            cuesList = newList
                                            onCaptainCuesChange(newList)
                                        },
                                        onTestSpeak = {
                                            val text = cue.message.trim().ifBlank {
                                                CaptainVoiceSpeaker.defaultSpokenMessage(cue.afterSec, useEnglish = useEn)
                                            }
                                            CaptainVoiceSpeaker.speak(context, text, soundEnabled = true, vibrateEnabled = vibrateEnabled, useEnglish = useEn)
                                        }
                                    )
                                }

                                if (cuesList.size < MAX_CAPTAIN_CUES) {
                                    Button(
                                        onClick = {
                                            val lastSec = cuesList.maxOfOrNull { it.afterSec } ?: 0
                                            val maxAllowed = (shootDurationSec - 5).coerceAtLeast(15)
                                            val nextSec = (lastSec + 30).coerceIn(15, maxAllowed)
                                            val newCue = CaptainCueItem(
                                                id = UUID.randomUUID().toString().take(8),
                                                afterSec = nextSec,
                                                message = "",
                                                enabled = true
                                            )
                                            val updatedList = cuesList + newCue
                                            cuesList = updatedList
                                            onCaptainCuesChange(updatedList)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("add_captain_cue_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            tr(
                                                "إضافة تنبيه صوتي جديد للكابتن (${cuesList.size}/$MAX_CAPTAIN_CUES)",
                                                "Add Captain Voice Cue (${cuesList.size}/$MAX_CAPTAIN_CUES)"
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CoachTimeStepper(
                        label = tr("وقت التجهيز (قبل صفارة البداية)", "Prep Time (before start whistle)"),
                        seconds = prepDurationSec,
                        step = 5,
                        min = 5,
                        max = 60,
                        displayFormatter = { if (useEn) "${it}s" else "${it}ث" },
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
                                label = { Text(if (useEn) "${s}s" else "${s}ث") }
                            )
                        }
                    }

                    CoachTimeStepper(
                        label = tr("مدة الرماية (كم ثانية لكل إرسال)", "Shooting Duration (per end)"),
                        seconds = shootDurationSec,
                        step = 10,
                        min = 10,
                        max = 600,
                        displayFormatter = { if (useEn) "${it}s" else "${it}ث" },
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
                                    triggeredCueIds = emptySet()
                                    onUpdateDefaults(prepDurationSec, sec, warningSec)
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    CoachTimeStepper(
                        label = tr("صافرة تنبيه قبل الانتهاء بـ", "Warning Whistle Before End"),
                        seconds = warningSec,
                        step = 5,
                        min = 5,
                        max = 120,
                        displayFormatter = { if (useEn) "${it}s" else "${it}ث" },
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
                                label = { Text(if (useEn) "${s}s" else "${s}ث") }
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
                    Text(tr("محوّل وحدات الرماية", "Archery Unit Converter"), style = MaterialTheme.typography.titleMedium)

                    ConverterRow(
                        label = tr("قوة السحب (lbs)", "Draw Weight (lbs)"),
                        value = lbsInput,
                        onValueChange = { lbsInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = tr("كيلوغرام (kg)", "Kilograms (kg)"),
                        resultValue = "%.2f".format((lbsInput.toDoubleOrNull() ?: 0.0) * 0.453592)
                    )
                    ConverterRow(
                        label = tr("المسافة (متر)", "Distance (m)"),
                        value = metersInput,
                        onValueChange = { metersInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = tr("ياردة (yd)", "Yards (yd)"),
                        resultValue = "%.1f".format((metersInput.toDoubleOrNull() ?: 0.0) * 1.09361)
                    )
                    ConverterRow(
                        label = tr("طول السحب (إنش)", "Draw Length (in)"),
                        value = inchesInput,
                        onValueChange = { inchesInput = it.filter { c -> c.isDigit() || c == '.' } },
                        resultLabel = tr("سنتيمتر (cm)", "Centimeters (cm)"),
                        resultValue = "%.1f".format((inchesInput.toDoubleOrNull() ?: 0.0) * 2.54)
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptainCueEditorCard(
    index: Int,
    cue: CaptainCueItem,
    maxSec: Int,
    presets: List<Pair<Int, String>>,
    onUpdate: (CaptainCueItem) -> Unit,
    onDelete: () -> Unit,
    onTestSpeak: () -> Unit
) {
    val useEn = !LocalAppLanguage.current.isRtl
    val presetsList = if (useEn) CaptainVoiceSpeaker.quickPhrasePresetsEn else CaptainVoiceSpeaker.quickPhrasePresets
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (cue.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "#${index + 1}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = tr("بعد ${formatDuration(cue.afterSec, false)}", "After ${formatDuration(cue.afterSec, true)}"),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onTestSpeak) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = tr("تجربة الكلام", "Test voice"), tint = MaterialTheme.colorScheme.primary)
                }
                Switch(
                    checked = cue.enabled,
                    onCheckedChange = { onUpdate(cue.copy(enabled = it)) }
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = tr("حذف التنبيه", "Delete cue"), tint = MaterialTheme.colorScheme.error)
                }
            }

            if (cue.enabled) {
                CoachTimeStepper(
                    label = tr("الوقت بعد البداية", "Time after start"),
                    seconds = cue.afterSec,
                    step = 10,
                    min = 5,
                    max = maxSec,
                    displayFormatter = { formatDuration(it, useEn) },
                    onValueChange = { onUpdate(cue.copy(afterSec = it)) }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { (sec, label) ->
                        FilterChip(
                            selected = cue.afterSec == sec,
                            onClick = { onUpdate(cue.copy(afterSec = sec)) },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = cue.message,
                    onValueChange = { onUpdate(cue.copy(message = it.take(120))) },
                    label = { Text(tr("كلام الكابتن لهذا التنبيه", "Captain phrase for this cue")) },
                    placeholder = { Text(CaptainVoiceSpeaker.defaultSpokenMessage(cue.afterSec, useEnglish = useEn)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presetsList) { preset ->
                        FilterChip(
                            selected = cue.message.trim() == preset,
                            onClick = { onUpdate(cue.copy(message = preset)) },
                            label = { Text(preset) }
                        )
                    }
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
                Icon(Icons.Rounded.Remove, contentDescription = tr("إنقاص", "Decrease"))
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
                Icon(Icons.Rounded.Add, contentDescription = tr("زيادة", "Increase"))
            }
        }
    }
}

private fun formatDuration(seconds: Int, useEnglish: Boolean): String {
    val mins = seconds / 60
    val rem = seconds % 60
    return if (useEnglish) {
        when {
            mins == 0 -> "${rem}s"
            rem == 0 -> "${mins}m"
            else -> "%d:%02dm".format(mins, rem)
        }
    } else {
        when {
            mins == 0 -> "${rem}ث"
            rem == 0 -> "$mins د"
            else -> "%d:%02d د".format(mins, rem)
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
