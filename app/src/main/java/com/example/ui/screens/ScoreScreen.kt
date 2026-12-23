package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ALL_SCORE_TOKENS
import com.example.data.ActiveSession
import com.example.data.BowProfile
import com.example.data.PlayerProfile
import com.example.data.RoundTemplate
import com.example.data.RoundType
import com.example.data.TargetFaceType
import com.example.data.WeatherCondition
import com.example.data.defaultRoundTemplates
import com.example.ui.components.ArcheryTargetCanvas
import com.example.ui.components.ScoreBadgeChip
import com.example.ui.components.TargetPlotDot
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.LightHeroCardSurface
import com.example.ui.theme.ScoreNumericStyle
import com.example.ui.theme.arrowRingColor
import com.example.ui.theme.arrowRingContentColor
import com.example.util.ScorePdfExporter
import com.example.util.toPdfReport
import com.example.viewmodel.ScoringInputMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreScreen(
    selectedPlayer: PlayerProfile?,
    activeSession: ActiveSession?,
    scoringMode: ScoringInputMode,
    isSaving: Boolean,
    bows: List<BowProfile>,
    onSwitchPlayer: () -> Unit,
    onStartTemplate: (RoundTemplate, String, PlayerProfile?) -> Unit,
    onStartCustom: (String, RoundType, Int, TargetFaceType, Int, Int, WeatherCondition, String, PlayerProfile?) -> Unit,
    onModeChange: (ScoringInputMode) -> Unit,
    onRecordArrow: (String, Float?, Float?) -> Unit,
    onUndo: () -> Unit,
    onNextEnd: () -> Unit,
    onSaveSession: (String, WeatherCondition, String) -> Unit,
    onDiscardSession: () -> Unit
) {
    val activeBow = remember(bows) { bows.firstOrNull { it.active } ?: bows.firstOrNull() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showNewRoundSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    if (activeSession == null) {
        EmptyScoreStartView(
            selectedPlayerName = selectedPlayer?.name ?: "",
            activeBowName = activeBow?.name ?: "",
            onSwitchPlayer = onSwitchPlayer,
            onQuickStart = { template -> onStartTemplate(template, activeBow?.name ?: "", selectedPlayer) },
            onOpenCustom = { showNewRoundSheet = true }
        )
    } else {
        ActiveScoringView(
            session = activeSession,
            scoringMode = scoringMode,
            isSaving = isSaving,
            onSwitchPlayer = onSwitchPlayer,
            onModeChange = onModeChange,
            onRecordArrow = onRecordArrow,
            onUndo = onUndo,
            onNextEnd = onNextEnd,
            onRequestSave = { showSaveDialog = true },
            onRequestDiscard = { showDiscardDialog = true }
        )
    }

    if (showNewRoundSheet) {
        NewRoundBottomSheet(
            defaultBowName = activeBow?.name ?: "",
            onDismiss = { showNewRoundSheet = false },
            onCreate = { title, type, dist, face, arrowsPerEnd, totalEnds, weather, bowName ->
                onStartCustom(title, type, dist, face, arrowsPerEnd, totalEnds, weather, bowName, selectedPlayer)
                showNewRoundSheet = false
            }
        )
    }

    if (showSaveDialog && activeSession != null) {
        SaveRoundDialog(
            session = activeSession,
            defaultBowName = activeSession.bowName.ifBlank { activeBow?.name ?: "" },
            isSaving = isSaving,
            onDismiss = { showSaveDialog = false },
            onConfirmSave = { notes, weather, bowName, shareReport ->
                if (shareReport) {
                    val reportSession = activeSession.copy(
                        notes = notes.trim().take(300),
                        weather = weather,
                        bowName = bowName.trim().take(60)
                    )
                    scope.launch {
                        val result = ScorePdfExporter.exportAndShare(context, reportSession.toPdfReport())
                        if (result.isFailure) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.pdf_export_error),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                onSaveSession(notes, weather, bowName)
                showSaveDialog = false
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("إلغاء الجولة الحالية؟") },
            text = { Text("سيتم مسح السهام المسجلة في هذه الجلسة ولن تُحفظ في السجل.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDiscardSession()
                        showDiscardDialog = false
                    },
                    modifier = Modifier.testTag("confirm_discard_button")
                ) {
                    Text("إلغاء الجولة", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("تراجع")
                }
            }
        )
    }
}

@Composable
private fun EmptyScoreStartView(
    selectedPlayerName: String,
    activeBowName: String,
    onSwitchPlayer: () -> Unit,
    onQuickStart: (RoundTemplate) -> Unit,
    onOpenCustom: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_range_1798041038861),
                            contentDescription = stringResource(R.string.cd_empty_range),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            LightHeroCard.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Text(
                                text = if (selectedPlayerName.isNotBlank()) "اللاعب: $selectedPlayerName" else "جاهز لرمي أول سهم؟",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (activeBowName.isNotBlank()) "القوس النشط: $activeBowName" else "اختر جولة جاهزة أو خصص مسافتك وعدد الإرسالات",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ArcheryGold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenCustom,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("new_custom_round_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_new_round),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedButton(
                            onClick = onSwitchPlayer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (selectedPlayerName.isNotBlank()) "تغيير اللاعب ($selectedPlayerName)" else "اختيار / إضافة لاعب"
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "قوالب الجولات السريعة",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 4.dp)
            )
        }

        items(defaultRoundTemplates) { template ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clickable { onQuickStart(template) }
                    .testTag("template_${template.roundType.name.lowercase()}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LightHeroCard,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${template.distanceMeters}م",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ArcheryGold
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${template.subtitle} • ${template.targetFace.labelAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveScoringView(
    session: ActiveSession,
    scoringMode: ScoringInputMode,
    isSaving: Boolean,
    onSwitchPlayer: () -> Unit,
    onModeChange: (ScoringInputMode) -> Unit,
    onRecordArrow: (String, Float?, Float?) -> Unit,
    onUndo: () -> Unit,
    onNextEnd: () -> Unit,
    onRequestSave: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var isExportingPdf by remember { mutableStateOf(false) }

    val exportCurrentPdf: () -> Unit = {
        if (!isExportingPdf && session.totalArrowsRecorded > 0) {
            isExportingPdf = true
            scope.launch {
                val result = ScorePdfExporter.exportAndShare(context, session.toPdfReport())
                isExportingPdf = false
                if (result.isFailure) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.pdf_export_error),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Olympic Telemetry Board
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(24.dp),
                color = LightHeroCard,
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (session.playerName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ArcheryGold.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .clickable(onClick = onSwitchPlayer)
                                        .padding(bottom = 4.dp)
                                ) {
                                    Text(
                                        text = "اللاعب: ${session.playerName}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ArcheryGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${session.distanceMeters}م • ${session.weather.labelAr} • ${session.arrowsPerEnd} أسهم/إرسال",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (session.totalArrowsRecorded > 0) {
                                IconButton(
                                    onClick = exportCurrentPdf,
                                    enabled = !isExportingPdf,
                                    modifier = Modifier.testTag("export_active_pdf_icon_button")
                                ) {
                                    if (isExportingPdf) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = ArcheryGold,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.PictureAsPdf,
                                            contentDescription = stringResource(R.string.cd_share_pdf),
                                            tint = ArcheryGold
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onRequestDiscard,
                                modifier = Modifier.testTag("discard_session_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "إلغاء الجولة",
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Big Score + Core Metrics Grid (Total / Ends / Arrows / Average)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.hero_total),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${session.totalScore}",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = BarlowCondensedFontFamily
                                    ),
                                    color = ArcheryGold
                                )
                                Text(
                                    text = "/ ${session.maxPossibleScore}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF94A3B8),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TelemetryTile(
                                label = stringResource(R.string.hero_ends),
                                value = "${session.completedEndsCount}/${session.totalEnds}",
                                accent = Color(0xFF38BDF8)
                            )
                            TelemetryTile(
                                label = stringResource(R.string.hero_arrows),
                                value = "${session.totalArrowsRecorded}/${session.plannedArrowsTotal}",
                                accent = Color(0xFF4ADE80)
                            )
                            TelemetryTile(
                                label = stringResource(R.string.hero_average),
                                value = "%.2f".format(session.averageArrow),
                                accent = ArcheryGold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = LightHeroCardSurface)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "X: ${session.xCount}   •   10+X: ${session.tenPlusXCount}   •   M: ${session.missCount}",
                            style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                            color = Color(0xFFE2E8F0)
                        )
                        if (session.totalArrowsRecorded > 0) {
                            Text(
                                text = "المتوقع: ${session.projectedFinalTotal}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ArcheryGold
                            )
                        }
                    }
                }
            }
        }

        // Current End Strip + Live End Sum
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "الإرسال الحالي #${session.currentEndNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "مجموع الإرسال: ${session.currentEndScore}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (slot in 0 until session.arrowsPerEnd.coerceAtMost(6)) {
                            val shot = session.currentEnd.getOrNull(slot)
                            if (shot != null) {
                                ScoreBadgeChip(token = shot.token, sizeDp = 34)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${slot + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scoring Input Mode Switcher (Keypad vs Interactive Target)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModeSegmentButton(
                    selected = scoringMode == ScoringInputMode.KEYPAD,
                    icon = Icons.Rounded.Dialpad,
                    label = "لوحة النقاط",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_keypad_button"),
                    onClick = { onModeChange(ScoringInputMode.KEYPAD) }
                )
                ModeSegmentButton(
                    selected = scoringMode == ScoringInputMode.TARGET,
                    icon = Icons.Rounded.GpsFixed,
                    label = "الهدف التفاعلي",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_target_button"),
                    onClick = { onModeChange(ScoringInputMode.TARGET) }
                )
            }
        }

        // Dual Scoring Surface
        item {
            AnimatedContent(
                targetState = scoringMode,
                label = "scoring_mode_switch",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) { mode ->
                if (mode == ScoringInputMode.KEYPAD) {
                    ArcheryScoreKeypad(
                        faceType = session.targetFace,
                        onKeyTap = { token ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRecordArrow(token, null, null)
                        }
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "اضغط أو اسحب على الحلقة لتحديد مكان السهم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            val dots = remember(session.ends, session.currentEnd) {
                                buildList {
                                    session.ends.flatten().forEach { shot ->
                                        if (shot.normX != null && shot.normY != null) {
                                            add(TargetPlotDot(shot.normX, shot.normY, shot.token, isCurrentEnd = false))
                                        }
                                    }
                                    session.currentEnd.forEach { shot ->
                                        if (shot.normX != null && shot.normY != null) {
                                            add(TargetPlotDot(shot.normX, shot.normY, shot.token, isCurrentEnd = true))
                                        }
                                    }
                                }
                            }
                            ArcheryTargetCanvas(
                                faceType = session.targetFace,
                                dots = dots,
                                interactive = true,
                                modifier = Modifier.widthIn(max = 360.dp),
                                onArrowPlaced = { token, nx, ny ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRecordArrow(token, nx, ny)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Action Controls Row (Undo / Next End / Save Round)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUndo,
                    enabled = session.totalArrowsRecorded > 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("undo_arrow_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_undo), maxLines = 1)
                }

                if (session.currentEnd.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onNextEnd,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("next_end_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إرسال جديد", maxLines = 1)
                    }
                }

                Button(
                    onClick = onRequestSave,
                    enabled = session.totalArrowsRecorded > 0 && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcheryGold,
                        contentColor = Color(0xFF0F172A)
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("finish_save_round_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color(0xFF0F172A), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_finish_save), maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Cumulative End-by-End Scorecard
        val endsList = session.allEndsForDisplay
        if (endsList.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "جدول الإرسالات والمجموع التراكمي",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = exportCurrentPdf,
                        enabled = !isExportingPdf,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_scorecard_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_share_pdf))
                    }
                }
            }

            itemsIndexed(endsList) { index, endArrows ->
                val endSum = endArrows.sumOf { it.points }
                val runningTotal = endsList.take(index + 1).flatten().sumOf { it.points }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.width(38.dp)
                        ) {
                            Text(
                                text = "E${index + 1}",
                                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(endArrows) { arrow ->
                                ScoreBadgeChip(token = arrow.token, sizeDp = 28)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$endSum",
                                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تراكمي $runningTotal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LightHeroCardSurface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8)
            )
            Text(
                text = value,
                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                color = accent
            )
        }
    }
}

@Composable
private fun ModeSegmentButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ArcheryScoreKeypad(
    faceType: TargetFaceType,
    onKeyTap: (String) -> Unit
) {
    val allowedTokens = if (faceType == TargetFaceType.FULL_10_RING) {
        ALL_SCORE_TOKENS
    } else {
        listOf("X", "10", "9", "8", "7", "6", "M")
    }
    val rows = allowedTokens.chunked(3)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowTokens ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowTokens.forEach { token ->
                        val bg = arrowRingColor(token)
                        val fg = arrowRingContentColor(token)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (token in listOf("2", "1")) Color(0xFF94A3B8) else Color.Black.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onKeyTap(token) }
                                .testTag("keypad_score_${token.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            shadowElevation = 2.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = token,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = BarlowCondensedFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = fg
                                )
                            }
                        }
                    }
                    repeat(3 - rowTokens.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewRoundBottomSheet(
    defaultBowName: String,
    onDismiss: () -> Unit,
    onCreate: (String, RoundType, Int, TargetFaceType, Int, Int, WeatherCondition, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("جولة تدريبية") }
    var roundType by remember { mutableStateOf(RoundType.TRAINING) }
    var distanceText by remember { mutableStateOf("18") }
    var targetFace by remember { mutableStateOf(TargetFaceType.FULL_10_RING) }
    var arrowsPerEnd by remember { mutableIntStateOf(6) }
    var totalEnds by remember { mutableIntStateOf(10) }
    var weather by remember { mutableStateOf(WeatherCondition.INDOOR) }
    var bowName by remember { mutableStateOf(defaultBowName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("إعداد جولة جديدة", style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("اسم الجولة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("round_title_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { if (it.length <= 3) distanceText = it.filter(Char::isDigit) },
                    label = { Text("المسافة (متر)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bowName,
                    onValueChange = { if (it.length <= 60) bowName = it },
                    label = { Text("القوس") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
            }

            Text("نوع الجولة", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RoundType.entries) { type ->
                    FilterChip(
                        selected = roundType == type,
                        onClick = { roundType = type },
                        label = { Text(type.labelAr) }
                    )
                }
            }

            Text("عدد السهام في كل إرسال: $arrowsPerEnd", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 4, 6).forEach { count ->
                    FilterChip(
                        selected = arrowsPerEnd == count,
                        onClick = { arrowsPerEnd = count },
                        label = { Text("$count أسهم") }
                    )
                }
            }

            Text("عدد الإرسالات: $totalEnds (المجموع ${arrowsPerEnd * totalEnds} سهم)", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(6, 10, 12, 20)) { endsCount ->
                    FilterChip(
                        selected = totalEnds == endsCount,
                        onClick = { totalEnds = endsCount },
                        label = { Text("$endsCount إرسال") }
                    )
                }
            }

            Text("وجه الهدف", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TargetFaceType.entries) { face ->
                    FilterChip(
                        selected = targetFace == face,
                        onClick = { targetFace = face },
                        label = { Text(face.labelAr) }
                    )
                }
            }

            Text("حالة الطقس / الصالة", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WeatherCondition.entries) { w ->
                    FilterChip(
                        selected = weather == w,
                        onClick = { weather = w },
                        label = { Text(w.labelAr) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val dist = distanceText.toIntOrNull()?.coerceIn(1, 150) ?: 18
                    onCreate(title, roundType, dist, targetFace, arrowsPerEnd, totalEnds, weather, bowName)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_round_confirm_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ابدأ التسجيل الآن", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SaveRoundDialog(
    session: ActiveSession,
    defaultBowName: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirmSave: (String, WeatherCondition, String, Boolean) -> Unit
) {
    var notes by remember { mutableStateOf(session.notes) }
    var bowName by remember { mutableStateOf(defaultBowName) }
    var weather by remember { mutableStateOf(session.weather) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حفظ الجولة في السجل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "المجموع: ${session.totalScore} • الإرسالات: ${session.allEndsForDisplay.size} • السهام: ${session.totalArrowsRecorded} • المعدل: %.2f".format(session.averageArrow),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedTextField(
                    value = bowName,
                    onValueChange = { if (it.length <= 60) bowName = it },
                    label = { Text("اسم القوس المستخدم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 300) notes = it },
                    label = { Text("ملاحظات عن الأداء أو الوقفة") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WeatherCondition.entries) { w ->
                        FilterChip(
                            selected = weather == w,
                            onClick = { weather = w },
                            label = { Text(w.labelAr) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onConfirmSave(notes, weather, bowName, true) },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_save_and_share_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ وإرسال التقرير")
                }
                OutlinedButton(
                    onClick = { onConfirmSave(notes, weather, bowName, false) },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_save_round_button")
                ) {
                    Text("حفظ فقط")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("رجوع") }
        }
    )
}
