package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArcheryRound
import com.example.data.PlayerProfile
import com.example.data.tokenToPoints
import com.example.ui.theme.ArcheryGold
import com.example.util.PdfContentMode
import com.example.util.PdfRoundReport
import com.example.util.ScorePdfExporter
import kotlinx.coroutines.launch
import java.io.File

sealed interface PdfReportRequest {
    val fileNameHint: String
    val displayTitle: String
    val subtitle: String
    val hasAnyPlayerPhoto: Boolean
    fun toShareText(): String

    data class SingleRound(
        val report: PdfRoundReport
    ) : PdfReportRequest {
        override val fileNameHint: String = "archery_round_${report.distanceMeters}m.pdf"
        override val displayTitle: String = report.title
        override val hasAnyPlayerPhoto: Boolean = report.playerPhotoPath.isNotBlank()
        override val subtitle: String = buildString {
            if (report.playerName.isNotBlank()) append("اللاعب: ${report.playerName} • ")
            append("المجموع: ${report.totalScore}/${report.maxPossibleScore} • ${report.arrowsCount} سهم")
        }

        override fun toShareText(): String = buildString {
            appendLine("Archery Player - ${report.title}")
            if (report.playerName.isNotBlank()) appendLine("اللاعب: ${report.playerName}")
            if (report.playerDescription.isNotBlank()) appendLine("الوصف: ${report.playerDescription}")
            appendLine("المسافة: ${report.distanceMeters}م | ${report.weatherLabel}")
            appendLine("المجموع: ${report.totalScore} / ${report.maxPossibleScore}")
            appendLine("الإرسالات: ${report.endsCount} | السهام: ${report.arrowsCount} | المعدل: ${"%.2f".format(report.averageArrow)}")
            appendLine("X: ${report.xCount} | 10+: ${report.tenPlusXCount} | M: ${report.missCount}")
            report.ends.forEachIndexed { idx, tokens ->
                val endSum = tokens.sumOf { tokenToPoints(it) }
                val note = report.endNotes.getOrNull(idx).orEmpty().trim()
                appendLine("E${idx + 1}: ${tokens.joinToString(" ")} = $endSum${if (note.isNotBlank()) " — ملاحظة: $note" else ""}")
            }
        }.trim()
    }

    data class SummaryReport(
        val title: String,
        val playerName: String,
        val rounds: List<ArcheryRound>,
        val players: List<PlayerProfile> = emptyList()
    ) : PdfReportRequest {
        override val fileNameHint: String = "archery_full_report.pdf"
        override val displayTitle: String = title
        override val hasAnyPlayerPhoto: Boolean = players.any { p ->
            p.photoPath.isNotBlank() && rounds.any { r -> r.playerId == p.id }
        }
        override val subtitle: String = buildString {
            if (playerName.isNotBlank()) append("اللاعب: $playerName • ")
            append("${rounds.size} جولة • ${rounds.sumOf { it.endsCount }} إرسال • ${rounds.sumOf { it.arrowsCount }} سهم")
        }

        override fun toShareText(): String = buildString {
            appendLine("Archery Player - $title")
            if (playerName.isNotBlank()) appendLine("اللاعب: $playerName")
            val totalArrows = rounds.sumOf { it.arrowsCount }
            val totalEnds = rounds.sumOf { it.endsCount }
            val totalScore = rounds.sumOf { it.totalScore }
            val avg = if (totalArrows > 0) totalScore.toDouble() / totalArrows.toDouble() else 0.0
            appendLine("إجمالي الجولات: ${rounds.size} | الإرسالات: $totalEnds | السهام: $totalArrows")
            appendLine("مجموع النقاط: $totalScore | المعدل العام: ${"%.2f".format(avg)}")
            appendLine("══════════════════")
            val playersMap = players.associateBy { it.id }
            rounds.groupBy { it.playerId.ifBlank { "__none__" } }.forEach { (pid, pRounds) ->
                val profile = playersMap[pid]
                val name = profile?.name ?: pRounds.firstOrNull { it.playerName.isNotBlank() }?.playerName ?: "بدون لاعب"
                appendLine("■ اللاعب: $name")
                if (!profile?.description.isNullOrBlank()) {
                    appendLine("  الوصف: ${profile!!.description}")
                }
                pRounds.forEach { r ->
                    appendLine("  • ${r.title} (${r.distanceMeters}م) — المجموع: ${r.totalScore} | المعدل: ${"%.2f".format(r.averageArrow)}")
                    var running = 0
                    r.parsedEnds.filter { it.isNotEmpty() }.forEachIndexed { idx, tokens ->
                        val sum = tokens.sumOf { tokenToPoints(it) }
                        running += sum
                        val note = r.noteForEnd(idx).trim()
                        appendLine("     E${idx + 1}: ${tokens.joinToString(" ")} = $sum ($running)${if (note.isNotBlank()) " — ملاحظة: $note" else ""}")
                    }
                }
                appendLine("————————————")
            }
        }.trim()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReportSheet(
    request: PdfReportRequest,
    defaultIncludePhoto: Boolean = true,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isWorking by remember { mutableStateOf(false) }
    var includePhoto by remember(defaultIncludePhoto, request) { mutableStateOf(defaultIncludePhoto) }
    var selectedMode by remember(request) { mutableStateOf(PdfContentMode.BOTH) }

    suspend fun generateTempFile(): File {
        return when (request) {
            is PdfReportRequest.SingleRound ->
                ScorePdfExporter.createSingleRoundPdf(
                    context = context,
                    report = request.report,
                    includePlayerPhoto = includePhoto,
                    contentMode = selectedMode
                )
            is PdfReportRequest.SummaryReport ->
                ScorePdfExporter.createSummaryReportPdf(
                    context = context,
                    title = request.title,
                    playerName = request.playerName,
                    rounds = request.rounds,
                    players = request.players,
                    includePlayerPhoto = includePhoto,
                    contentMode = selectedMode
                )
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            isWorking = true
            scope.launch {
                val result = runCatching {
                    val file = generateTempFile()
                    ScorePdfExporter.copyPdfToUri(context, file, uri)
                }
                isWorking = false
                if (result.isSuccess) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.pdf_saved_success),
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismiss()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.pdf_export_error),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArcheryGold.copy(alpha = 0.2f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFFB45309),
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_create_pdf_report),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = request.displayTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = request.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "طريقة عرض السكورات داخل PDF",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PdfContentMode.entries.forEach { mode ->
                    val isSelected = selectedMode == mode
                    val icon = when (mode) {
                        PdfContentMode.SCORES_ONLY -> Icons.Rounded.TableRows
                        PdfContentMode.TARGET_ONLY -> Icons.Rounded.GpsFixed
                        PdfContentMode.BOTH -> Icons.Rounded.Layers
                    }
                    Surface(
                        onClick = { selectedMode = mode },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.75.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.labelAr,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.descAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "مختار",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (request.hasAnyPlayerPhoto) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تضمين صورة اللاعب في ملف PDF",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "أوقف الخيار لمشاركة التقرير بدون صور",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includePhoto,
                        onCheckedChange = { includePhoto = it },
                        modifier = Modifier.testTag("pdf_sheet_include_photo_switch")
                    )
                }
            }

            if (isWorking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.pdf_generating))
                }
            } else {
                Button(
                    onClick = {
                        isWorking = true
                        scope.launch {
                            val result = runCatching {
                                val file = generateTempFile()
                                ScorePdfExporter.sharePdfFile(
                                    context = context,
                                    pdfFile = file,
                                    subject = "Archery Player - ${request.displayTitle}",
                                    message = "${request.displayTitle} | ${request.subtitle}"
                                )
                            }
                            isWorking = false
                            if (result.isSuccess) {
                                onDismiss()
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.pdf_export_error),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcheryGold,
                        contentColor = Color(0xFF0F172A)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pdf_sheet_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "إرسال ومشاركة ملف PDF",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = { saveLauncher.launch(request.fileNameHint) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pdf_sheet_save_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "حفظ ملف PDF على الجهاز",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Archery Player - ${request.displayTitle}")
                            putExtra(Intent.EXTRA_TEXT, request.toShareText())
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة ملخص الإرسالات"))
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pdf_sheet_share_text_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة كل الإرسالات كنص")
                }
            }
        }
    }
}
