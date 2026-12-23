package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.ui.theme.ArcheryGold
import com.example.util.ScorePdfExporter
import kotlinx.coroutines.launch
import java.io.File

sealed interface PdfReportRequest {
    val fileNameHint: String
    val displayTitle: String
    val subtitle: String
    fun toShareText(): String

    data class SingleRound(
        val report: com.example.util.PdfRoundReport
    ) : PdfReportRequest {
        override val fileNameHint: String = "archery_round_${report.distanceMeters}m.pdf"
        override val displayTitle: String = report.title
        override val subtitle: String = buildString {
            if (report.playerName.isNotBlank()) {
                append("اللاعب: ${report.playerName} • ")
            }
            append("المجموع: ${report.totalScore}/${report.maxPossibleScore} • ${report.arrowsCount} سهم")
        }

        override fun toShareText(): String = buildString {
            appendLine("Archery Player - ${report.title}")
            if (report.playerName.isNotBlank()) appendLine("اللاعب: ${report.playerName}")
            appendLine("المسافة: ${report.distanceMeters}م | ${report.weatherLabel}")
            appendLine("المجموع: ${report.totalScore} / ${report.maxPossibleScore}")
            appendLine("الإرسالات: ${report.endsCount} | السهام: ${report.arrowsCount} | المعدل: ${"%.2f".format(report.averageArrow)}")
            appendLine("X: ${report.xCount} | 10+: ${report.tenPlusXCount} | M: ${report.missCount}")
            report.ends.forEachIndexed { idx, tokens ->
                val endSum = tokens.sumOf { com.example.data.tokenToPoints(it) }
                appendLine("E${idx + 1}: ${tokens.joinToString(" ")} = $endSum")
            }
        }.trim()
    }

    data class SummaryReport(
        val title: String,
        val playerName: String,
        val rounds: List<com.example.data.ArcheryRound>
    ) : PdfReportRequest {
        override val fileNameHint: String = "archery_summary_report.pdf"
        override val displayTitle: String = title
        override val subtitle: String = buildString {
            if (playerName.isNotBlank()) {
                append("اللاعب: $playerName • ")
            }
            append("${rounds.size} جولة • ${rounds.sumOf { it.arrowsCount }} سهم")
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
            appendLine("————————————")
            rounds.forEach { r ->
                val who = if (r.playerName.isNotBlank() && playerName.isBlank()) " (${r.playerName})" else ""
                appendLine("• ${r.title}$who — ${r.distanceMeters}م: ${r.totalScore} نقطة (${r.endsCount} إرسال • ${r.arrowsCount} سهم • معدل ${"%.2f".format(r.averageArrow)})")
            }
        }.trim()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReportSheet(
    request: PdfReportRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isWorking by remember { mutableStateOf(false) }

    suspend fun generateTempFile(): File {
        return when (request) {
            is PdfReportRequest.SingleRound ->
                ScorePdfExporter.createSingleRoundPdf(context, request.report)
            is PdfReportRequest.SummaryReport ->
                ScorePdfExporter.createSummaryReportPdf(
                    context = context,
                    title = request.title,
                    playerName = request.playerName,
                    rounds = request.rounds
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        context.startActivity(Intent.createChooser(intent, "مشاركة ملخص السكورات"))
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pdf_sheet_share_text_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة كنص ملخص سريع")
                }
            }
        }
    }
}
