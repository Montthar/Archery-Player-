package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TargetFaceType
import com.example.ui.theme.ArcheryCobalt
import com.example.ui.theme.ArcheryCrimson
import com.example.ui.theme.RingBlack
import com.example.ui.theme.RingBlue
import com.example.ui.theme.RingBorderDark
import com.example.ui.theme.RingBorderLight
import com.example.ui.theme.RingGold
import com.example.ui.theme.RingGoldInner
import com.example.ui.theme.RingRed
import com.example.ui.theme.RingWhite
import com.example.ui.theme.ScoreNumericStyle
import com.example.ui.theme.arrowRingColor
import com.example.ui.theme.arrowRingContentColor
import kotlin.math.hypot

data class TargetPlotDot(
    val normX: Float,
    val normY: Float,
    val token: String,
    val isCurrentEnd: Boolean = false
)

fun scoreForNormalizedRadius(dist: Float, faceType: TargetFaceType): String {
    return when (faceType) {
        TargetFaceType.FULL_10_RING -> when {
            dist <= 0.06f -> "X"
            dist <= 0.12f -> "10"
            dist <= 0.21f -> "9"
            dist <= 0.31f -> "8"
            dist <= 0.41f -> "7"
            dist <= 0.51f -> "6"
            dist <= 0.61f -> "5"
            dist <= 0.71f -> "4"
            dist <= 0.81f -> "3"
            dist <= 0.91f -> "2"
            dist <= 1.00f -> "1"
            else -> "M"
        }
        TargetFaceType.INNER_5_RING, TargetFaceType.THREE_SPOT -> when {
            dist <= 0.10f -> "X"
            dist <= 0.22f -> "10"
            dist <= 0.40f -> "9"
            dist <= 0.60f -> "8"
            dist <= 0.80f -> "7"
            dist <= 1.00f -> "6"
            else -> "M"
        }
    }
}

@Composable
fun ArcheryTargetCanvas(
    faceType: TargetFaceType,
    dots: List<TargetPlotDot>,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    showGroupCenter: Boolean = true,
    onArrowPlaced: ((token: String, normX: Float, normY: Float) -> Unit)? = null
) {
    val targetCd = stringResource(R.string.cd_target_face)
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var previewToken by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = targetCd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (interactive && onArrowPlaced != null) {
                        Modifier
                            .pointerInput(faceType) {
                                detectTapGestures { offset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val maxR = (minOf(size.width, size.height) / 2f) * 0.88f
                                    val nx = ((offset.x - center.x) / maxR).coerceIn(-1.12f, 1.12f)
                                    val ny = ((offset.y - center.y) / maxR).coerceIn(-1.12f, 1.12f)
                                    val token = scoreForNormalizedRadius(hypot(nx, ny), faceType)
                                    onArrowPlaced(token, nx, ny)
                                }
                            }
                            .pointerInput(faceType) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val maxR = (minOf(size.width, size.height) / 2f) * 0.88f
                                        val aim = Offset(start.x, (start.y - 36f).coerceAtLeast(8f))
                                        val nx = ((aim.x - center.x) / maxR).coerceIn(-1.12f, 1.12f)
                                        val ny = ((aim.y - center.y) / maxR).coerceIn(-1.12f, 1.12f)
                                        dragPos = Offset(nx, ny)
                                        previewToken = scoreForNormalizedRadius(hypot(nx, ny), faceType)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val maxR = (minOf(size.width, size.height) / 2f) * 0.88f
                                        val aim = Offset(
                                            change.position.x,
                                            (change.position.y - 36f).coerceAtLeast(8f)
                                        )
                                        val nx = ((aim.x - center.x) / maxR).coerceIn(-1.12f, 1.12f)
                                        val ny = ((aim.y - center.y) / maxR).coerceIn(-1.12f, 1.12f)
                                        dragPos = Offset(nx, ny)
                                        previewToken = scoreForNormalizedRadius(hypot(nx, ny), faceType)
                                    },
                                    onDragEnd = {
                                        val p = dragPos
                                        val tok = previewToken
                                        dragPos = null
                                        previewToken = null
                                        if (p != null && tok != null) {
                                            onArrowPlaced(tok, p.x, p.y)
                                        }
                                    },
                                    onDragCancel = {
                                        dragPos = null
                                        previewToken = null
                                    }
                                )
                            }
                    } else Modifier
                )
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = (minOf(size.width, size.height) / 2f) * 0.88f

            // Outer bale rim
            drawCircle(color = Color(0xFFCBD5E1).copy(alpha = 0.25f), radius = maxR * 1.11f, center = center)

            if (faceType == TargetFaceType.FULL_10_RING) {
                val rings = listOf(
                    Triple(1.00f, RingWhite, RingBorderLight),
                    Triple(0.91f, RingWhite, RingBorderLight),
                    Triple(0.81f, RingBlack, Color.White.copy(alpha = 0.28f)),
                    Triple(0.71f, RingBlack, Color.White.copy(alpha = 0.28f)),
                    Triple(0.61f, RingBlue, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.51f, RingBlue, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.41f, RingRed, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.31f, RingRed, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.21f, RingGold, RingBorderDark.copy(alpha = 0.55f)),
                    Triple(0.12f, RingGoldInner, RingBorderDark.copy(alpha = 0.55f)),
                    Triple(0.06f, RingGoldInner, RingBorderDark.copy(alpha = 0.7f))
                )
                rings.forEach { (factor, fill, stroke) ->
                    val r = maxR * factor
                    drawCircle(color = fill, radius = r, center = center)
                    drawCircle(color = stroke, radius = r, center = center, style = Stroke(width = 1.6f))
                }
            } else {
                val rings = listOf(
                    Triple(1.00f, RingBlue, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.80f, RingRed, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.60f, RingRed, RingBorderDark.copy(alpha = 0.45f)),
                    Triple(0.40f, RingGold, RingBorderDark.copy(alpha = 0.55f)),
                    Triple(0.22f, RingGoldInner, RingBorderDark.copy(alpha = 0.55f)),
                    Triple(0.10f, RingGoldInner, RingBorderDark.copy(alpha = 0.7f))
                )
                rings.forEach { (factor, fill, stroke) ->
                    val r = maxR * factor
                    drawCircle(color = fill, radius = r, center = center)
                    drawCircle(color = stroke, radius = r, center = center, style = Stroke(width = 2.0f))
                }
            }

            // Center X crosshair
            val cross = 7f
            drawLine(RingBorderDark, Offset(center.x - cross, center.y), Offset(center.x + cross, center.y), 2f)
            drawLine(RingBorderDark, Offset(center.x, center.y - cross), Offset(center.x, center.y + cross), 2f)

            // Group center of impact marker
            if (showGroupCenter && dots.size >= 2) {
                val avgX = dots.map { it.normX }.average().toFloat()
                val avgY = dots.map { it.normY }.average().toFloat()
                val gPos = Offset(center.x + avgX * maxR, center.y + avgY * maxR)
                drawCircle(
                    color = ArcheryCobalt.copy(alpha = 0.20f),
                    radius = 20f,
                    center = gPos
                )
                drawCircle(
                    color = ArcheryCobalt,
                    radius = 12f,
                    center = gPos,
                    style = Stroke(width = 2.5f)
                )
            }

            // Placed arrow dots
            dots.forEach { dot ->
                val p = Offset(center.x + dot.normX * maxR, center.y + dot.normY * maxR)
                val r = if (dot.isCurrentEnd) 11f else 7.5f
                drawCircle(
                    color = if (dot.isCurrentEnd) Color.White else Color.White.copy(alpha = 0.85f),
                    radius = r + 2.5f,
                    center = p
                )
                drawCircle(
                    color = if (dot.isCurrentEnd) Color(0xFF0F172A) else ArcheryCrimson,
                    radius = r,
                    center = p
                )
            }

            // Drag aiming crosshair
            dragPos?.let { p ->
                val screenP = Offset(center.x + p.x * maxR, center.y + p.y * maxR)
                drawLine(Color(0xFF0F172A), Offset(screenP.x - 28f, screenP.y), Offset(screenP.x + 28f, screenP.y), 3f)
                drawLine(Color(0xFF0F172A), Offset(screenP.x, screenP.y - 28f), Offset(screenP.x, screenP.y + 28f), 3f)
                drawCircle(Color.White, radius = 14f, center = screenP, style = Stroke(width = 4f))
                drawCircle(ArcheryCrimson, radius = 5f, center = screenP)
            }
        }

        // Live floating badge while aiming
        previewToken?.let { tok ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = arrowRingColor(tok),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .border(1.5.dp, Color(0xFF0F172A).copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tok,
                        style = ScoreNumericStyle,
                        color = arrowRingContentColor(tok),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اترك للتسجيل",
                        style = MaterialTheme.typography.labelSmall,
                        color = arrowRingContentColor(tok)
                    )
                }
            }
        }
    }
}

@Composable
fun ScoreBadgeChip(
    token: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 34
) {
    val bg = arrowRingColor(token)
    val fg = arrowRingContentColor(token)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .background(bg, CircleShape)
            .border(
                width = 1.dp,
                color = if (token in listOf("2", "1")) Color(0xFF94A3B8) else Color(0xFF0F172A).copy(alpha = 0.18f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = token,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = fg
        )
    }
}
