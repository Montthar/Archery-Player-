package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArcheryRound
import com.example.data.LocalAppLanguage
import com.example.data.PlayerProfile
import com.example.data.RoundType
import com.example.data.TargetFaceType
import com.example.data.UiState
import com.example.data.WeatherCondition
import com.example.data.parseHitTriple
import com.example.data.tokenToPoints
import com.example.data.tr
import com.example.ui.components.ArcheryTargetCanvas
import com.example.ui.components.PdfReportRequest
import com.example.ui.components.PdfReportSheet
import com.example.ui.components.ScoreBadgeChip
import com.example.ui.components.TargetPlotDot
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.ScoreNumericStyle
import com.example.util.toPdfReport
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryScreen(
    selectedPlayer: PlayerProfile?,
    roundsState: UiState<List<ArcheryRound>>,
    allPlayers: List<PlayerProfile> = emptyList(),
    includePhotoInPdfDefault: Boolean = true,
    onUpdateNotes: (String, String, WeatherCondition) -> Unit,
    onUpdateRoundEnds: (String, List<List<String>>, List<String>?) -> Unit = { _, _, _ -> },
    onUpdateRoundEndNotes: (String, List<String>) -> Unit = { _, _ -> },
    onDeleteRound: (String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<RoundType?>(null) }
    var filterByPlayerOnly by remember(selectedPlayer?.id) { mutableStateOf(selectedPlayer != null) }
    var selectedRound by remember { mutableStateOf<ArcheryRound?>(null) }
    var roundToDelete by remember { mutableStateOf<ArcheryRound?>(null) }
    var pdfRequest by remember { mutableStateOf<PdfReportRequest?>(null) }

    when (roundsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = roundsState.message,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }
        is UiState.Success -> {
            val allRounds = roundsState.data
            val filtered = remember(allRounds, selectedFilter, filterByPlayerOnly, selectedPlayer?.id) {
                allRounds.filter { round ->
                    val matchType = selectedFilter == null || RoundType.safeFrom(round.roundType) == selectedFilter
                    val matchPlayer = !filterByPlayerOnly || selectedPlayer == null || round.playerId == selectedPlayer.id
                    matchType && matchPlayer
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (selectedPlayer != null) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = filterByPlayerOnly,
                                onClick = { filterByPlayerOnly = true },
                                label = { Text(tr("اللاعب: ${selectedPlayer.name}", "Player: ${selectedPlayer.name}")) }
                            )
                            FilterChip(
                                selected = !filterByPlayerOnly,
                                onClick = { filterByPlayerOnly = false },
                                label = { Text(tr("كل اللاعبين (${allRounds.size})", "All Players (${allRounds.size})")) }
                            )
                        }
                    }
                }

                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFilter == null,
                                onClick = { selectedFilter = null },
                                label = { Text(tr("الكل (${filtered.size})", "All (${filtered.size})")) }
                            )
                        }
                        items(RoundType.entries) { type ->
                            FilterChip(
                                selected = selectedFilter == type,
                                onClick = { selectedFilter = type },
                                label = { Text(type.shortLabel()) }
                            )
                        }
                    }
                }

                if (filtered.isNotEmpty()) {
                    item {
                        val reportTitle = if (filterByPlayerOnly && selectedPlayer != null) {
                            tr("تقرير سجل ${selectedPlayer.name}", "History Report - ${selectedPlayer.name}")
                        } else {
                            tr("تقرير سجل الجولات", "Rounds History Report")
                        }
                        Button(
                            onClick = {
                                pdfRequest = PdfReportRequest.SummaryReport(
                                    title = reportTitle,
                                    playerName = if (filterByPlayerOnly) selectedPlayer?.name.orEmpty() else "",
                                    rounds = filtered,
                                    players = allPlayers
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = LightHeroCard,
                                contentColor = ArcheryGold
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .height(48.dp)
                                .testTag("export_history_summary_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.action_export_history_pdf)} (${filtered.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = tr("لا توجد جولات محفوظة بعد", "No saved rounds yet"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tr(
                                    "سجّل جولتك الأولى من تبويب التسجيل لتظهر هنا مع كامل تفاصيل الإرسالات والسهام.",
                                    "Record your first round from the Score tab to view all ends and details here."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { round ->
                        HistoryRoundCard(
                            round = round,
                            onClick = { selectedRound = round },
                            onExportPdfClick = {
                                val owner = allPlayers.firstOrNull { it.id == round.playerId }
                                pdfRequest = PdfReportRequest.SingleRound(round.toPdfReport(owner))
                            },
                            onDeleteClick = { roundToDelete = round }
                        )
                    }
                }
            }
        }
    }

    selectedRound?.let { round ->
        val owner = allPlayers.firstOrNull { it.id == round.playerId }
        RoundDetailBottomSheet(
            round = round,
            onDismiss = { selectedRound = null },
            onExportPdf = {
                pdfRequest = PdfReportRequest.SingleRound(round.toPdfReport(owner))
            },
            onDeleteEnd = { endIdx ->
                val remainingEnds = round.parsedEnds.toMutableList().apply {
                    if (endIdx in indices) removeAt(endIdx)
                }
                val remainingNotes = round.parsedEnds.indices
                    .filter { it != endIdx }
                    .map { round.noteForEnd(it) }
                onUpdateRoundEnds(round.id, remainingEnds, remainingNotes)
                selectedRound = null
            },
            onUpdateEndNote = { endIdx, newNote ->
                val updatedNotes = MutableList(round.parsedEnds.size) { i -> round.noteForEnd(i) }
                if (endIdx in updatedNotes.indices) {
                    updatedNotes[endIdx] = newNote.trim().take(200)
                }
                onUpdateRoundEndNotes(round.id, updatedNotes)
                selectedRound = round.copy(endNotes = updatedNotes)
            },
            onUpdateNotes = { notes, weather ->
                onUpdateNotes(round.id, notes, weather)
                selectedRound = null
            },
            onDelete = {
                selectedRound = null
                roundToDelete = round
            }
        )
    }

    pdfRequest?.let { req ->
        PdfReportSheet(
            request = req,
            defaultIncludePhoto = includePhotoInPdfDefault,
            onDismiss = { pdfRequest = null }
        )
    }

    roundToDelete?.let { round ->
        AlertDialog(
            onDismissRequest = { roundToDelete = null },
            title = { Text(tr("حذف الجولة؟", "Delete Round?")) },
            text = {
                Text(
                    tr(
                        "هل تريد حذف جولة \"${round.title}\" نهائياً من سجلك؟",
                        "Permanently delete \"${round.title}\" from your history?"
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRound(round.id)
                        roundToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_round_button")
                ) {
                    Text(tr("حذف", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { roundToDelete = null }) {
                    Text(tr("إلغاء", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun HistoryRoundCard(
    round: ArcheryRound,
    onClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val nowLabel = tr("الآن", "Now")
    val dateText = remember(round.createdAtMillis, nowLabel) {
        if (round.createdAtMillis <= 0L) nowLabel
        else SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()).format(java.util.Date(round.createdAtMillis))
    }
    val maxScore = (round.arrowsPerEnd * round.totalEnds * 10L).coerceAtLeast(10L)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightHeroCard,
                modifier = Modifier.size(66.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${round.totalScore}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = BarlowCondensedFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ArcheryGold
                    )
                    Text(
                        text = "/$maxScore",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = round.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (round.playerName.isNotBlank()) {
                    Text(
                        text = tr("اللاعب: ${round.playerName}", "Player: ${round.playerName}"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = tr(
                        "${round.distanceMeters}م • ${round.endsCount} إرسال • ${round.arrowsCount} سهم",
                        "${round.distanceMeters}m • ${round.endsCount} ends • ${round.arrowsCount} arrows"
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr(
                        "معدل: %.2f • X: ${round.xCount} • 10+: ${round.tenCount}".format(round.averageArrow),
                        "Avg: %.2f • X: ${round.xCount} • 10+: ${round.tenCount}".format(round.averageArrow)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onExportPdfClick,
                    modifier = Modifier.testTag("card_pdf_button_${round.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = stringResource(R.string.cd_share_pdf),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = tr("حذف الجولة", "Delete round"),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoundDetailBottomSheet(
    round: ArcheryRound,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onDeleteEnd: (Int) -> Unit,
    onUpdateEndNote: (Int, String) -> Unit,
    onUpdateNotes: (String, WeatherCondition) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var notes by remember(round.id) { mutableStateOf(round.notes) }
    var weather by remember(round.id) { mutableStateOf(WeatherCondition.safeFrom(round.weather)) }
    var editingEndNoteIdx by remember(round.id) { mutableStateOf<Int?>(null) }

    val targetDots = remember(round.arrowHits) {
        round.arrowHits.mapNotNull { raw ->
            parseHitTriple(raw)?.let { (x, y, tok) -> TargetPlotDot(x, y, tok, false) }
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(round.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        tr(
                            "${round.distanceMeters}م • ${round.bowName.ifBlank { "بدون قوس محدد" }}",
                            "${round.distanceMeters}m • ${round.bowName.ifBlank { "No bow selected" }}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        val isAr = language.isRtl
                        val summary = buildString {
                            appendLine("🏹 Archery Player - ${round.title}")
                            appendLine(if (isAr) "المسافة: ${round.distanceMeters}م" else "Distance: ${round.distanceMeters}m")
                            appendLine(if (isAr) "المجموع: ${round.totalScore}" else "Total: ${round.totalScore}")
                            appendLine(
                                if (isAr) "الإرسالات: ${round.endsCount} | السهام: ${round.arrowsCount}"
                                else "Ends: ${round.endsCount} | Arrows: ${round.arrowsCount}"
                            )
                            appendLine(
                                if (isAr) "المعدل: ${"%.2f".format(round.averageArrow)} | X: ${round.xCount} | 10+: ${round.tenCount}"
                                else "Avg: ${"%.2f".format(round.averageArrow)} | X: ${round.xCount} | 10+: ${round.tenCount}"
                            )
                            round.endsScores.forEachIndexed { i, line ->
                                val note = round.noteForEnd(i)
                                val noteLabel = if (isAr) "ملاحظة" else "Note"
                                appendLine("E${i + 1}: $line${if (note.isNotBlank()) " — $noteLabel: $note" else ""}")
                            }
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, if (isAr) "مشاركة نتيجة الجولة" else "Share round score")
                        )
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = tr("مشاركة النتيجة", "Share score"))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = tr("حذف الجولة", "Delete round"), tint = MaterialTheme.colorScheme.error)
                }
            }

            // Stats Strip
            Surface(shape = RoundedCornerShape(16.dp), color = LightHeroCard) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    DetailMetric(tr("المجموع", "Total"), "${round.totalScore}", ArcheryGold)
                    DetailMetric(tr("الإرسال", "Ends"), "${round.endsCount}", Color(0xFF38BDF8))
                    DetailMetric(tr("السهام", "Arrows"), "${round.arrowsCount}", Color(0xFF4ADE80))
                    DetailMetric(tr("المعدل", "Avg"), "%.2f".format(round.averageArrow), Color.White)
                }
            }

            OutlinedButton(
                onClick = onExportPdf,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_history_pdf_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_create_pdf_report),
                    style = MaterialTheme.typography.titleSmall
                )
            }

            if (targetDots.isNotEmpty()) {
                Text(tr("توزيع السهام على الهدف", "Arrow Distribution on Target"), style = MaterialTheme.typography.titleSmall)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    ArcheryTargetCanvas(
                        faceType = TargetFaceType.safeFrom(round.targetFace),
                        dots = targetDots,
                        interactive = false,
                        modifier = Modifier.size(220.dp)
                    )
                }
            }

            Text(tr("تفاصيل الإرسالات", "End Details"), style = MaterialTheme.typography.titleSmall)
            var running = 0
            round.parsedEnds.forEachIndexed { idx, tokens ->
                val endSum = tokens.sumOf { tokenToPoints(it) }
                val endNote = round.noteForEnd(idx)
                running += endSum
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "E${idx + 1}",
                            style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                            modifier = Modifier.width(34.dp)
                        )
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(tokens) { tok ->
                                ScoreBadgeChip(token = tok, sizeDp = 28)
                            }
                        }
                        Text(
                            text = "$endSum ($running)",
                            style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = { editingEndNoteIdx = idx },
                            modifier = Modifier.testTag("edit_saved_end_note_$idx")
                        ) {
                            Icon(
                                imageVector = if (endNote.isNotBlank()) Icons.Rounded.StickyNote2 else Icons.Rounded.EditNote,
                                contentDescription = tr("ملاحظة الإرسال E${idx + 1}", "End note E${idx + 1}"),
                                tint = if (endNote.isNotBlank()) ArcheryGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEnd(idx) },
                            modifier = Modifier.testTag("delete_saved_end_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = tr("حذف هذا الإرسال", "Delete this end"),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (endNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ArcheryGold.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingEndNoteIdx = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.StickyNote2,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = endNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text(tr("ملاحظات الجلسة", "Session Notes")) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(WeatherCondition.entries) { w ->
                    FilterChip(
                        selected = weather == w,
                        onClick = { weather = w },
                        label = { Text(w.label()) }
                    )
                }
            }
            Button(
                onClick = { onUpdateNotes(notes, weather) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(tr("حفظ التعديلات", "Save Changes"))
            }
        }
    }

    editingEndNoteIdx?.let { endIdx ->
        EndNoteEditorDialog(
            endNumber = endIdx + 1,
            initialNote = round.noteForEnd(endIdx),
            onDismiss = { editingEndNoteIdx = null },
            onSave = { newNote ->
                onUpdateEndNote(endIdx, newNote)
                editingEndNoteIdx = null
            }
        )
    }
}

@Composable
private fun DetailMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
        Text(value, style = ScoreNumericStyle, color = color)
    }
}
