package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcheryCobalt
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.RingBlack
import com.example.ui.theme.RingBlue
import com.example.ui.theme.RingGold
import com.example.ui.theme.RingGoldInner
import com.example.ui.theme.RingMiss
import com.example.ui.theme.RingRed
import com.example.ui.theme.RingWhite
import com.example.ui.theme.ScoreNumericStyle

@Composable
fun ScoreProgressionLineChart(
    points: List<Pair<String, Float>>,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotAccent = ArcheryGold

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            val minY = (points.minOf { it.second } - 1f).coerceAtLeast(0f)
            val maxY = (points.maxOf { it.second } + 0.5f).coerceAtMost(10.2f).coerceAtLeast(minY + 1f)
            val rangeY = (maxY - minY).coerceAtLeast(1f)

            // Horizontal reference grid lines
            for (step in 0..4) {
                val y = size.height * (step / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f
                )
            }

            if (points.size == 1) {
                val cy = size.height * (1f - ((points[0].second - minY) / rangeY))
                val cx = size.width / 2f
                drawCircle(lineColor.copy(alpha = 0.25f), radius = 18f, center = Offset(cx, cy))
                drawCircle(dotAccent, radius = 8f, center = Offset(cx, cy))
                return@Canvas
            }

            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val coords = points.mapIndexed { i, p ->
                Offset(
                    x = i * stepX,
                    y = size.height * (1f - ((p.second - minY) / rangeY))
                )
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val cx = (prev.x + curr.x) / 2f
                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            coords.forEach { pt ->
                drawCircle(Color.White, radius = 9f, center = pt)
                drawCircle(dotAccent, radius = 5.5f, center = pt)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "المعدل: %.2f".format(points.last().second),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ArcheryCobalt
            )
            Text(
                text = points.last().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RingDistributionBars(
    ringCounts: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val entries = listOf(
        Triple("X", ringCounts["X"] ?: 0, RingGoldInner),
        Triple("10", ringCounts["10"] ?: 0, RingGold),
        Triple("9", ringCounts["9"] ?: 0, RingGold.copy(alpha = 0.85f)),
        Triple("8", ringCounts["8"] ?: 0, RingRed),
        Triple("7", ringCounts["7"] ?: 0, RingRed.copy(alpha = 0.8f)),
        Triple("6-5", ringCounts["6-5"] ?: 0, RingBlue),
        Triple("4-1", ringCounts["4-1"] ?: 0, RingBlack),
        Triple("M", ringCounts["M"] ?: 0, RingMiss)
    )
    val maxCount = entries.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val total = entries.sumOf { it.second }.coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        entries.forEach { (label, count, color) ->
            val pct = (count * 100f / total).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .background(
                            color = color,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (label in listOf("X", "10", "9")) Color(0xFF0F172A) else RingWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(7.dp)
                        )
                ) {
                    val frac = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(14.dp)
                                .background(color, RoundedCornerShape(7.dp))
                        )
                    }
                }

                Text(
                    text = "$count ($pct%)",
                    style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(66.dp)
                )
            }
        }
    }
}
