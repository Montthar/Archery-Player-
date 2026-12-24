package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArcheryRound
import com.example.data.PlayerProfile
import com.example.data.TargetFaceType
import com.example.data.UiState
import com.example.data.tr
import com.example.ui.components.ArcheryTargetCanvas
import com.example.ui.components.PdfReportRequest
import com.example.ui.components.PdfReportSheet
import com.example.ui.components.RingDistributionBars
import com.example.ui.components.ScoreProgressionLineChart
import com.example.ui.components.TargetPlotDot
import com.example.ui.theme.ArcheryCobalt
import com.example.ui.theme.ArcheryEmerald
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LightHeroCard
import com.example.viewmodel.computeStats

@Composable
fun StatsScreen(
    selectedPlayer: PlayerProfile?,
    roundsState: UiState<List<ArcheryRound>>,
    allPlayers: List<PlayerProfile> = emptyList(),
    includePhotoInPdfDefault: Boolean = true
) {
    var filterByPlayerOnly by remember(selectedPlayer?.id) { mutableStateOf(selectedPlayer != null) }
    var pdfRequest by remember { mutableStateOf<PdfReportRequest?>(null) }

    when (roundsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(roundsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        }
        is UiState.Success -> {
            val filteredRounds = remember(roundsState.data, filterByPlayerOnly, selectedPlayer?.id) {
                if (!filterByPlayerOnly || selectedPlayer == null) roundsState.data
                else roundsState.data.filter { it.playerId == selectedPlayer.id }
            }
            val stats = remember(filteredRounds) { computeStats(filteredRounds) }

            if (stats.totalRounds == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(tr("الإحصائيات بانتظار أول جولة", "Stats Are Waiting for Your First Round"), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr(
                            "بعد حفظ جولاتك ستظهر لك الرسوم البيانية لتطور معدلك وتوزيع الحلقات وخريطة تجميع السهام.",
                            "Save rounds to unlock your score trend chart, ring distribution, and arrow grouping map."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                return
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                                label = { Text(tr("كل اللاعبين", "All Players")) }
                            )
                        }
                    }
                }
                item {
                    val reportTitle = if (filterByPlayerOnly && selectedPlayer != null) {
                        tr("تقرير إحصائيات ${selectedPlayer.name}", "Stats Report - ${selectedPlayer.name}")
                    } else {
                        tr("تقرير الإحصائيات العام", "Overall Stats Report")
                    }
                    Button(
                        onClick = {
                            pdfRequest = PdfReportRequest.SummaryReport(
                                title = reportTitle,
                                playerName = if (filterByPlayerOnly) selectedPlayer?.name.orEmpty() else "",
                                rounds = filteredRounds,
                                players = allPlayers
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LightHeroCard,
                            contentColor = ArcheryGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(48.dp)
                            .testTag("export_stats_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_export_stats_pdf),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(tr("أعلى مجموع", "Best Total"), "${stats.bestTotalScore}", Icons.Rounded.EmojiEvents, ArcheryGold, Modifier.weight(1f))
                            StatTile(tr("أعلى معدل", "Best Avg"), "%.2f".format(stats.bestAverageArrow), Icons.Rounded.TrendingUp, ArcheryEmerald, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(tr("إجمالي السهام", "Total Arrows"), "${stats.totalArrows}", Icons.Rounded.GpsFixed, ArcheryCobalt, Modifier.weight(1f))
                            StatTile(tr("إجمالي الإرسالات", "Total Ends"), "${stats.totalEnds}", Icons.Rounded.Layers, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(tr("معدل عام", "Overall Avg"), "%.2f".format(stats.overallAverageArrow), Icons.Rounded.Assessment, ArcheryCobalt, Modifier.weight(1f))
                            StatTile("X / 10+", "${stats.totalXs} / ${stats.totalTensAndXs}", Icons.Rounded.Star, ArcheryGold, Modifier.weight(1f))
                        }
                    }
                }

                // Progression Trend Chart
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(tr("تطور معدل السهم (آخر 10 جولات)", "Arrow Average Trend (Last 10 Rounds)"), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            ScoreProgressionLineChart(points = stats.recentAverages)
                        }
                    }
                }

                // Ring Distribution Bars
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(tr("توزيع الحلقات", "Ring Distribution"), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            RingDistributionBars(ringCounts = stats.ringCounts)
                        }
                    }
                }

                // Target Grouping Heatmap
                if (stats.allTargetHits.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tr("خريطة تجميع السهام (${stats.allTargetHits.size} ضربة)", "Arrow Grouping Map (${stats.allTargetHits.size} shots)"),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = tr("الدائرة الزرقاء تمثل مركز التجميع المتوسط لرمايتك", "Blue marker indicates your mean group center"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                ArcheryTargetCanvas(
                                    faceType = TargetFaceType.FULL_10_RING,
                                    dots = stats.allTargetHits.map { (x, y, tok) ->
                                        TargetPlotDot(x, y, tok, isCurrentEnd = false)
                                    },
                                    interactive = false,
                                    showGroupCenter = true,
                                    modifier = Modifier.size(250.dp)
                                )
                            }
                        }
                    }
                }
            }

            pdfRequest?.let { req ->
                PdfReportSheet(
                    request = req,
                    defaultIncludePhoto = includePhotoInPdfDefault,
                    onDismiss = { pdfRequest = null }
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = BarlowCondensedFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
