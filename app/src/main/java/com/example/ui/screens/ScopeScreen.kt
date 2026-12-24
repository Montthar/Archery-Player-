package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSession
import com.example.data.ArrowShot
import com.example.data.LocalAppLanguage
import com.example.data.PlayerProfile
import com.example.data.TargetFaceType
import com.example.data.UiState
import com.example.data.tr
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.LightHeroCard
import com.example.util.ScopeArrowOverlay
import com.example.util.ScopeMediaHelper
import com.example.util.ScopeTargetAnalyzer
import com.example.util.ScopeTargetOverlay
import com.example.util.UnconfiguredScopeTargetAnalyzer
import kotlinx.coroutines.launch

@Composable
fun ScopeScreen(
    players: List<PlayerProfile>,
    selectedPlayer: PlayerProfile?,
    activeSession: ActiveSession?,
    activeBowName: String,
    analyzer: ScopeTargetAnalyzer = remember { UnconfiguredScopeTargetAnalyzer() },
    onSelectPlayer: (PlayerProfile) -> Unit,
    onAddEndConfirmed: (List<ArrowShot>, String, PlayerProfile?, TargetFaceType, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current

    var targetPlayer by remember(selectedPlayer?.id, players) {
        mutableStateOf(selectedPlayer ?: players.firstOrNull())
    }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var expectedArrows by remember(activeSession?.arrowsPerEnd) {
        mutableStateOf<Int?>(activeSession?.arrowsPerEnd ?: 6)
    }
    var detectedFaceLabel by remember { mutableStateOf<TargetFaceType?>(null) }
    var detectedTargetOverlays by remember { mutableStateOf<List<ScopeTargetOverlay>>(emptyList()) }
    var detectedArrowOverlays by remember { mutableStateOf<List<ScopeArrowOverlay>>(emptyList()) }
    var analysisState by remember { mutableStateOf<UiState<String>?>(null) }

    fun processPhotoImmediately(uri: Uri) {
        capturedUri = uri
        detectedFaceLabel = null
        detectedTargetOverlays = emptyList()
        detectedArrowOverlays = emptyList()
        analysisState = UiState.Loading
        scope.launch {
            previewBitmap = ScopeMediaHelper.loadPhotoBitmap(context, uri, maxDimension = 1280)
            val result = analyzer.analyzePhoto(
                context = context,
                uri = uri,
                expectedArrowCount = expectedArrows
            )
            result.onSuccess { detected ->
                detectedFaceLabel = detected.targetFace
                detectedTargetOverlays = detected.targetOverlays
                detectedArrowOverlays = detected.arrowOverlays
                if (detected.arrows.isEmpty()) {
                    val emptyMsg = if (language.isRtl) {
                        detected.summaryNote.ifBlank { "لم يتم العثور على أسهم واضحة في الصورة. صوّر الهدف بشكل أقرب وأوضح." }
                    } else {
                        detected.summaryNote.ifBlank { "No clear arrows detected. Please take a closer, sharper photo of the target." }
                    }
                    analysisState = UiState.Error(emptyMsg)
                } else {
                    val faceName = if (language.isRtl) detected.targetFace.labelAr else detected.targetFace.labelEn
                    val autoNote = buildString {
                        append(faceName)
                        if (detected.summaryNote.isNotBlank()) {
                            append(" • ")
                            append(detected.summaryNote)
                        }
                    }
                    analysisState = UiState.Success(
                        if (language.isRtl) {
                            "تم التعرف على $faceName وإرسال ${detected.arrows.size} أسهم للتسجيل"
                        } else {
                            "Detected $faceName and sent ${detected.arrows.size} arrows to scorecard"
                        }
                    )
                    // Send directly into the player's end and jump straight to ScoreScreen
                    onAddEndConfirmed(
                        detected.arrows,
                        autoNote,
                        targetPlayer,
                        detected.targetFace,
                        activeBowName
                    )
                }
            }.onFailure { err ->
                analysisState = UiState.Error(
                    err.localizedMessage ?: if (language.isRtl) {
                        "تعذر تحليل صورة الهدف، حاول مرة أخرى."
                    } else {
                        "Could not analyze target photo. Please try again."
                    }
                )
            }
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            processPhotoImmediately(uri)
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processPhotoImmediately(uri)
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val uri = ScopeMediaHelper.createTempPhotoUri(context)
            pendingPhotoUri = uri
            takePhotoLauncher.launch(uri)
        }.onFailure {
            Toast.makeText(
                context,
                if (language.isRtl) "تعذر فتح الكاميرا" else "Could not open camera",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(24.dp),
                color = LightHeroCard
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ArcheryGold.copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = ArcheryGold,
                                modifier = Modifier.padding(11.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("تصوير الهدف مباشرة (بدون نت)", "Snap & Send Target (Offline)"),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = tr(
                                    "يعمل بالكامل بدون إنترنت — صوّر الهدف وسيتعرف على نوعه ويضيف الأسهم مباشرة للإرسال.",
                                    "Works 100% offline — snap the target to auto-detect its type and send arrows straight to your end."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    if (players.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(players, key = { it.id }) { player ->
                                FilterChip(
                                    selected = targetPlayer?.id == player.id,
                                    onClick = {
                                        targetPlayer = player
                                        onSelectPlayer(player)
                                    },
                                    label = {
                                        Text(
                                            text = player.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Snap & Send Action Card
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Optional Arrow Count Hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr("عدد الأسهم المتوقع:", "Expected arrows:"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(3 to "3", 6 to "6", null to tr("تلقائي", "Auto")).forEach { (count, label) ->
                                FilterChip(
                                    selected = expectedArrows == count,
                                    onClick = { expectedArrows = count },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = launchCamera,
                        enabled = analysisState !is UiState.Loading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcheryGold,
                            contentColor = Color(0xFF0F172A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("scope_snap_and_send_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = tr("تصوير وإرسال مباشر للإرسال", "Take Photo & Send to End"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = analysisState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("scope_pick_photo_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr("اختيار صورة من المعرض وإرسالها", "Pick Photo & Send"),
                            maxLines = 1
                        )
                    }

                    Text(
                        text = if (activeSession != null && targetPlayer?.id == activeSession.playerId) {
                            tr(
                                "سيُضاف الإرسال مباشرة إلى: ${activeSession.title}",
                                "Sends directly to: ${activeSession.title}"
                            )
                        } else {
                            tr(
                                "سيتم إنشاء جولة تلقائياً للاعب ${targetPlayer?.name ?: "الحالي"} عند الإرسال",
                                "Automatically starts a round for ${targetPlayer?.name ?: "current player"}"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Photo Preview & Live Auto-Analysis Status
        if (previewBitmap != null || analysisState != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        previewBitmap?.let { bmp ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0F172A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = tr("صورة الهدف", "Target photo"),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (detectedTargetOverlays.isNotEmpty() && analysisState !is UiState.Loading) {
                                    ScopeCalibrationOverlay(
                                        bitmapWidth = bmp.width,
                                        bitmapHeight = bmp.height,
                                        targetOverlays = detectedTargetOverlays,
                                        arrowOverlays = detectedArrowOverlays,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xCC0F172A),
                                        border = BorderStroke(1.dp, ArcheryGold.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = if (detectedArrowOverlays.isEmpty()) {
                                                tr("تمت المعايرة • 0 أسهم", "Calibrated • 0 hits")
                                            } else {
                                                tr(
                                                    "تمت المعايرة • ${detectedArrowOverlays.size} أسهم",
                                                    "Calibrated • ${detectedArrowOverlays.size} hits"
                                                )
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = ArcheryGold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (analysisState is UiState.Loading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xAA0F172A)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(color = ArcheryGold)
                                            Text(
                                                text = tr(
                                                    "جاري التحليل بدون نت وتحديد نوع الهدف والأسهم...",
                                                    "Analyzing offline: detecting target & arrows..."
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        detectedFaceLabel?.let { face ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr(
                                            "نوع الهدف: ${face.labelAr}",
                                            "Target: ${face.labelEn}"
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        when (val state = analysisState) {
                            is UiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    capturedUri?.let { uri ->
                                        OutlinedButton(
                                            onClick = { processPhotoImmediately(uri) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(tr("إعادة التحليل", "Retry"), maxLines = 1)
                                        }
                                    }
                                    Button(
                                        onClick = launchCamera,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("تصوير مجدداً", "Retake"), maxLines = 1)
                                    }
                                }
                            }
                            is UiState.Success -> {
                                Text(
                                    text = state.data,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF16A34A),
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeCalibrationOverlay(
    bitmapWidth: Int,
    bitmapHeight: Int,
    targetOverlays: List<ScopeTargetOverlay>,
    arrowOverlays: List<ScopeArrowOverlay>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || size.width <= 0f || size.height <= 0f) return@Canvas

        // Compute the exact drawn rectangle for ContentScale.Fit
        val imgAspect = bitmapWidth.toFloat() / bitmapHeight.toFloat()
        val boxAspect = size.width / size.height
        val drawWidth: Float
        val drawHeight: Float
        val offsetX: Float
        val offsetY: Float

        if (imgAspect > boxAspect) {
            drawWidth = size.width
            drawHeight = size.width / imgAspect
            offsetX = 0f
            offsetY = (size.height - drawHeight) / 2f
        } else {
            drawHeight = size.height
            drawWidth = size.height * imgAspect
            offsetX = (size.width - drawWidth) / 2f
            offsetY = 0f
        }

        val ringFractions = listOf(1.0f, 0.8f, 0.6f, 0.4f, 0.2f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        val outerHalo = Stroke(width = 3.5.dp.toPx())
        val outerStroke = Stroke(width = 1.8.dp.toPx(), pathEffect = dashEffect)
        val guideStroke = Stroke(width = 1.1.dp.toPx())

        targetOverlays.forEach { t ->
            val cx = offsetX + t.cxNorm * drawWidth
            val cy = offsetY + t.cyNorm * drawHeight
            val rx = t.rxNorm * drawWidth
            val ry = t.ryNorm * drawHeight

            // Outer calibrated perimeter with dark contrast halo
            val outerTL = Offset(cx - rx, cy - ry)
            val outerSz = Size(rx * 2f, ry * 2f)
            drawOval(color = Color(0x990F172A), topLeft = outerTL, size = outerSz, style = outerHalo)
            drawOval(color = ArcheryGold, topLeft = outerTL, size = outerSz, style = outerStroke)

            // Inner ring calibration guides
            ringFractions.drop(1).forEach { frac ->
                val gx = rx * frac
                val gy = ry * frac
                val ringColor = when {
                    t.isInnerFace && frac <= 0.4f -> ArcheryGold.copy(alpha = 0.72f)
                    !t.isInnerFace && frac <= 0.2f -> ArcheryGold.copy(alpha = 0.78f)
                    else -> Color(0xB338BDF8)
                }
                drawOval(
                    color = ringColor,
                    topLeft = Offset(cx - gx, cy - gy),
                    size = Size(gx * 2f, gy * 2f),
                    style = guideStroke
                )
            }

            // Center calibration crosshair
            val crossX = rx * 0.14f
            val crossY = ry * 0.14f
            drawLine(
                color = Color(0xCC0F172A),
                start = Offset(cx - crossX, cy),
                end = Offset(cx + crossX, cy),
                strokeWidth = 3.dp.toPx()
            )
            drawLine(
                color = Color(0xCC0F172A),
                start = Offset(cx, cy - crossY),
                end = Offset(cx, cy + crossY),
                strokeWidth = 3.dp.toPx()
            )
            drawLine(
                color = Color.White,
                start = Offset(cx - crossX, cy),
                end = Offset(cx + crossX, cy),
                strokeWidth = 1.4.dp.toPx()
            )
            drawLine(
                color = Color.White,
                start = Offset(cx, cy - crossY),
                end = Offset(cx, cy + crossY),
                strokeWidth = 1.4.dp.toPx()
            )
        }

        // Detected arrow hit markers
        arrowOverlays.forEach { arrow ->
            val target = targetOverlays.getOrNull(arrow.targetIndex) ?: targetOverlays.firstOrNull() ?: return@forEach
            val hx = offsetX + (target.cxNorm + arrow.normX * target.rxNorm) * drawWidth
            val hy = offsetY + (target.cyNorm + arrow.normY * target.ryNorm) * drawHeight
            val center = Offset(hx, hy)

            val markerColor = when (arrow.token) {
                "X", "10", "9" -> ArcheryGold
                "8", "7" -> Color(0xFFEF4444)
                "6", "5" -> Color(0xFF38BDF8)
                else -> Color.White
            }

            drawCircle(color = Color(0xDD0F172A), radius = 7.dp.toPx(), center = center)
            drawCircle(color = markerColor, radius = 5.dp.toPx(), center = center)
            drawCircle(color = Color(0xFF0F172A), radius = 2.dp.toPx(), center = center)
        }
    }
}
