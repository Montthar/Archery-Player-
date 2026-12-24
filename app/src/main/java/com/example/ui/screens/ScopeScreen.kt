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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ALL_SCORE_TOKENS
import com.example.data.ActiveSession
import com.example.data.ArrowShot
import com.example.data.LocalAppLanguage
import com.example.data.PlayerProfile
import com.example.data.TargetFaceType
import com.example.data.UiState
import com.example.data.endNotePresetsFor
import com.example.data.tr
import com.example.ui.components.ArcheryTargetCanvas
import com.example.ui.components.ScoreBadgeChip
import com.example.ui.components.TargetPlotDot
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.ScoreNumericStyle
import com.example.util.ScopeMediaHelper
import com.example.util.ScopeTargetAnalyzer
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
    val notePresets = remember(language) { endNotePresetsFor(language) }

    var targetPlayer by remember(selectedPlayer?.id, players) {
        mutableStateOf(selectedPlayer ?: players.firstOrNull())
    }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var isVideoMedia by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }

    var selectedFace by remember(activeSession?.targetFace) {
        mutableStateOf(activeSession?.targetFace ?: TargetFaceType.FULL_10_RING)
    }
    var expectedArrows by remember(activeSession?.arrowsPerEnd) {
        mutableStateOf<Int?>(activeSession?.arrowsPerEnd ?: 6)
    }
    var showReticle by remember { mutableStateOf(true) }

    var analysisState by remember { mutableStateOf<UiState<String>?>(null) }
    var draftArrows by remember { mutableStateOf<List<ArrowShot>>(emptyList()) }
    var draftNote by remember { mutableStateOf("") }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    fun resetZoom() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    fun clearDraftAndMedia(keepMedia: Boolean = false) {
        draftArrows = emptyList()
        draftNote = ""
        analysisState = null
        if (!keepMedia) {
            capturedUri = null
            previewBitmap = null
            isVideoMedia = false
            resetZoom()
        }
    }

    LaunchedEffect(capturedUri, isVideoMedia) {
        val uri = capturedUri ?: return@LaunchedEffect
        previewBitmap = ScopeMediaHelper.loadPreviewBitmap(context, uri, isVideoMedia)
        resetZoom()
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            isVideoMedia = false
            capturedUri = uri
            analysisState = null
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingVideoUri
        if (success && uri != null) {
            isVideoMedia = true
            capturedUri = uri
            analysisState = null
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isVideoMedia = ScopeMediaHelper.isVideoUri(context, uri)
            capturedUri = uri
            analysisState = null
        }
    }

    val runAnalysis: () -> Unit = {
        val uri = capturedUri
        if (uri != null) {
            analysisState = UiState.Loading
            scope.launch {
                val result = analyzer.analyze(
                    context = context,
                    uri = uri,
                    isVideo = isVideoMedia,
                    targetFace = selectedFace,
                    expectedArrowCount = expectedArrows
                )
                result.onSuccess { detected ->
                    draftArrows = detected.arrows
                    if (detected.summaryNote.isNotBlank() && draftNote.isBlank()) {
                        draftNote = detected.summaryNote
                    }
                    analysisState = UiState.Success("تمت قراءة ${detected.arrows.size} سهم من الهدف")
                }.onFailure { err ->
                    analysisState = UiState.Error(
                        err.localizedMessage ?: "تعذر تحليل الصورة حالياً"
                    )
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
        // Header Hero Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp),
                color = LightHeroCard
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ArcheryGold.copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = ArcheryGold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("الناظور الذكي للهدف", "Smart Spotting Scope"),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = tr(
                                    "صوّر الهدف أو الفيديو، كبّر لتدقيق السهام، ثم اختر إضافة الإرسال أو تجاهله.",
                                    "Capture a target photo or video, zoom to inspect arrows, then add or discard the end."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    if (players.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(players, key = { it.id }) { player ->
                                val isSel = targetPlayer?.id == player.id
                                FilterChip(
                                    selected = isSel,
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

        // Capture / Import Buttons
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    val uri = ScopeMediaHelper.createTempCaptureUri(context, isVideo = false)
                                    pendingPhotoUri = uri
                                    takePhotoLauncher.launch(uri)
                                }.onFailure {
                                    Toast.makeText(context, "تعذر فتح الكاميرا", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scope_take_photo_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("صورة", "Photo"), maxLines = 1)
                        }

                        Button(
                            onClick = {
                                runCatching {
                                    val uri = ScopeMediaHelper.createTempCaptureUri(context, isVideo = true)
                                    pendingVideoUri = uri
                                    captureVideoLauncher.launch(uri)
                                }.onFailure {
                                    Toast.makeText(context, "تعذر فتح تصوير الفيديو", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scope_take_video_button")
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("فيديو", "Video"), maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                pickMediaLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scope_pick_media_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("المعرض", "Gallery"), maxLines = 1)
                        }
                    }

                    // Target Face + Expected Arrows hint
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TargetFaceType.entries) { face ->
                            FilterChip(
                                selected = selectedFace == face,
                                onClick = { selectedFace = face },
                                label = { Text(tr(face.labelAr, face.labelEn), maxLines = 1) }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("عدد السهام:", "Arrows:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(3 to "3", 6 to "6", null to tr("الكل", "All")).forEach { (count, label) ->
                            FilterChip(
                                selected = expectedArrows == count,
                                onClick = { expectedArrows = count },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Zoomable Spotting Scope Preview
        if (previewBitmap != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isVideoMedia) Icons.Rounded.PlayCircle else Icons.Rounded.ZoomIn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isVideoMedia) {
                                        tr("لقطة من الفيديو (تكبير ${"%.1f".format(scale)}×)", "Video frame (${"%.1f".format(scale)}× zoom)")
                                    } else {
                                        tr("عرض الناظور (تكبير ${"%.1f".format(scale)}×)", "Scope view (${"%.1f".format(scale)}× zoom)")
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Row {
                                IconButton(onClick = { showReticle = !showReticle }) {
                                    Icon(
                                        imageVector = Icons.Rounded.CenterFocusStrong,
                                        contentDescription = tr("إظهار أو إخفاء علامة الناظور", "Toggle reticle"),
                                        tint = if (showReticle) ArcheryGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { clearDraftAndMedia(keepMedia = false) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("إزالة الصورة", "Clear media")
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clipToBounds()
                                .background(Color(0xFF0F172A))
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                                        scale = newScale
                                        if (newScale > 1f) {
                                            val maxPan = (newScale - 1f) * 260f
                                            offsetX = (offsetX + pan.x).coerceIn(-maxPan, maxPan)
                                            offsetY = (offsetY + pan.y).coerceIn(-maxPan, maxPan)
                                        } else {
                                            offsetX = 0f
                                            offsetY = 0f
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = tr("معاينة الهدف في الناظور", "Target preview"),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offsetX,
                                        translationY = offsetY
                                    )
                            )
                            if (showReticle) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val r = minOf(size.width, size.height) * 0.18f
                                    drawCircle(
                                        color = ArcheryGold.copy(alpha = 0.65f),
                                        radius = r,
                                        center = Offset(cx, cy),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                                    )
                                    drawLine(
                                        color = ArcheryGold.copy(alpha = 0.7f),
                                        start = Offset(cx - r * 1.4f, cy),
                                        end = Offset(cx + r * 1.4f, cy),
                                        strokeWidth = 1.6f
                                    )
                                    drawLine(
                                        color = ArcheryGold.copy(alpha = 0.7f),
                                        start = Offset(cx, cy - r * 1.4f),
                                        end = Offset(cx, cy + r * 1.4f),
                                        strokeWidth = 1.6f
                                    )
                                }
                            }
                        }

                        // Quick Zoom Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1f, 2f, 4f).forEach { z ->
                                    FilterChip(
                                        selected = kotlin.math.abs(scale - z) < 0.25f,
                                        onClick = {
                                            scale = z
                                            if (z == 1f) {
                                                offsetX = 0f
                                                offsetY = 0f
                                            }
                                        },
                                        label = { Text("${z.toInt()}×") }
                                    )
                                }
                            }
                            IconButton(onClick = { resetZoom() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = tr("إعادة ضبط التكبير", "Reset zoom"))
                            }
                        }

                        Button(
                            onClick = runAnalysis,
                            enabled = analysisState !is UiState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcheryGold,
                                contentColor = Color(0xFF0F172A)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("scope_analyze_button")
                        ) {
                            if (analysisState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF0F172A),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(tr("جاري قراءة السهام من الهدف...", "Reading arrows from target..."))
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(tr("قراءة الإرسال تلقائياً", "Auto-Read End"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Honest Analysis Status Banner
        when (val state = analysisState) {
            is UiState.Error -> item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            is UiState.Success -> item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFDCFCE7)
                ) {
                    Text(
                        text = state.data,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF166534),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            else -> Unit
        }

        // Manual / Detected End Builder & Review Confirmation Card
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("سهام الإرسال المقروء", "Detected End Arrows"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (draftArrows.isEmpty()) {
                                    tr(
                                        "سجّل النقاط بالنقر على الهدف أو الأزرار ثم اختر إضافة أو تجاهل",
                                        "Tap the target or score badges below, then choose Add or Discard"
                                    )
                                } else {
                                    tr(
                                        "العدد: ${draftArrows.size} سهم  •  المجموع: ${draftArrows.sumOf { it.points }}",
                                        "Count: ${draftArrows.size} arrows  •  Total: ${draftArrows.sumOf { it.points }}"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (draftArrows.isNotEmpty()) {
                            IconButton(onClick = { draftArrows = draftArrows.dropLast(1) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = tr("حذف آخر سهم", "Remove last arrow"),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Draft Arrow Chips
                    if (draftArrows.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(draftArrows) { idx, shot ->
                                Box(
                                    modifier = Modifier.clickable {
                                        draftArrows = draftArrows.toMutableList().apply { removeAt(idx) }
                                    }
                                ) {
                                    ScoreBadgeChip(token = shot.token, sizeDp = 36)
                                }
                            }
                        }
                    }

                    // Quick Score Chips Row
                    val allowedTokens = if (selectedFace == TargetFaceType.FULL_10_RING) {
                        ALL_SCORE_TOKENS
                    } else {
                        listOf("X", "10", "9", "8", "7", "6", "M")
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedTokens) { token ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (draftArrows.size < 12) {
                                            draftArrows = draftArrows + ArrowShot(token = token)
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ScoreBadgeChip(token = token, sizeDp = 36)
                                }
                            }
                        }
                    }

                    // Mini Interactive Target for Spotting Scope Entry / Preview
                    val previewDots = remember(draftArrows) {
                        draftArrows.mapNotNull { s ->
                            val x = s.normX
                            val y = s.normY
                            if (x != null && y != null) TargetPlotDot(x, y, s.token, isCurrentEnd = true) else null
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ArcheryTargetCanvas(
                            faceType = selectedFace,
                            dots = previewDots,
                            interactive = true,
                            modifier = Modifier.size(210.dp),
                            onArrowPlaced = { token, nx, ny ->
                                if (draftArrows.size < 12) {
                                    draftArrows = draftArrows + ArrowShot(token = token, normX = nx, normY = ny)
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Optional End Note before adding
                    Text(
                        text = tr("ملاحظة لهذا الإرسال (اختياري):", "End note (optional):"),
                        style = MaterialTheme.typography.labelMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(notePresets) { preset ->
                            FilterChip(
                                selected = draftNote.trim() == preset,
                                onClick = { draftNote = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = { if (it.length <= 200) draftNote = it },
                        placeholder = { Text(tr("مثال: كمل لعب، إصابة، رياح...", "e.g. continued, injury, wind...")) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Explicit User Confirmation: Add vs Discard
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clearDraftAndMedia(keepMedia = true)
                                Toast.makeText(context, "تم تجاهل الإرسال", Toast.LENGTH_SHORT).show()
                            },
                            enabled = draftArrows.isNotEmpty() || draftNote.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("scope_discard_end_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("تجاهل", "Discard"))
                        }

                        Button(
                            onClick = {
                                onAddEndConfirmed(
                                    draftArrows,
                                    draftNote,
                                    targetPlayer,
                                    selectedFace,
                                    activeBowName
                                )
                                clearDraftAndMedia(keepMedia = false)
                            },
                            enabled = draftArrows.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcheryGold,
                                contentColor = Color(0xFF0F172A)
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("scope_confirm_add_end_button")
                        ) {
                            Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tr("إضافة الإرسال للتسجيل", "Add End to Scorecard"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = if (activeSession != null && targetPlayer?.id == activeSession.playerId) {
                            tr(
                                "سيُضاف الإرسال إلى الجلسة الحالية: ${activeSession.title}",
                                "Will be added to active session: ${activeSession.title}"
                            )
                        } else {
                            tr(
                                "سيُنشأ سجل تدريب تلقائياً للاعب ${targetPlayer?.name ?: "الحالي"} عند الإضافة",
                                "Creates a quick training session for ${targetPlayer?.name ?: "active player"} on add"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
