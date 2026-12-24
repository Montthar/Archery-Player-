package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArcheryRound
import com.example.data.BowType
import com.example.data.LocalAppLanguage
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.data.tr
import com.example.ui.components.PdfReportRequest
import com.example.ui.components.PdfReportSheet
import com.example.ui.theme.ArcheryCobalt
import com.example.ui.theme.ArcheryCrimson
import com.example.ui.theme.ArcheryEmerald
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.LightHeroCardSurface
import com.example.ui.theme.ScoreNumericStyle
import com.example.util.PlayerPhotoHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val avatarColors = listOf(
    ArcheryGold,
    ArcheryCobalt,
    ArcheryCrimson,
    ArcheryEmerald
)

@Composable
fun PlayersHomeScreen(
    playersState: UiState<List<PlayerProfile>>,
    roundsState: UiState<List<ArcheryRound>>,
    selectedPlayerId: String?,
    activeSessionPlayerIds: Set<String> = emptySet(),
    includePhotoInPdfDefault: Boolean = true,
    onSelectAndScore: (PlayerProfile) -> Unit,
    onSavePlayer: (
        name: String,
        bowType: BowType,
        clubOrNote: String,
        description: String,
        photoPath: String,
        isPinned: Boolean,
        preferredDistance: Int,
        preferredArrowsPerEnd: Int,
        existingId: String?
    ) -> Unit,
    onTogglePin: (playerId: String, isPinned: Boolean) -> Unit,
    onDeletePlayer: (String) -> Unit
) {
    var showPlayerDialog by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<PlayerProfile?>(null) }
    var playerToDelete by remember { mutableStateOf<PlayerProfile?>(null) }
    var pdfRequest by remember { mutableStateOf<PdfReportRequest?>(null) }

    val allRounds = (roundsState as? UiState.Success)?.data ?: emptyList()

    when (playersState) {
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
                    text = playersState.message,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }
        is UiState.Success -> {
            val players = playersState.data
            val totalArrows = remember(allRounds) { allRounds.sumOf { it.arrowsCount.toInt() } }
            val totalEnds = remember(allRounds) { allRounds.sumOf { it.endsCount.toInt() } }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Welcome & Quick Summary Banner
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = LightHeroCard,
                        shadowElevation = 5.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr("اختر اللاعب وابدأ الرماية", "Pick a Player & Shoot"),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = tr(
                                            "ثبّت اللاعبين، أضف صورهم ووصفهم، وشارك كل الإرسالات",
                                            "Pin players, add photos & notes, and share every end"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = LightHeroCardSurface,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.GpsFixed,
                                            contentDescription = null,
                                            tint = ArcheryGold,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HomeSummaryPill(tr("اللاعبون", "Players"), "${players.size}", ArcheryGold, Modifier.weight(1f))
                                HomeSummaryPill(tr("الإرسالات", "Ends"), "$totalEnds", Color(0xFF38BDF8), Modifier.weight(1f))
                                HomeSummaryPill(tr("السهام", "Arrows"), "$totalArrows", Color(0xFF4ADE80), Modifier.weight(1f))
                            }

                            Button(
                                onClick = {
                                    editingPlayer = null
                                    showPlayerDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcheryGold,
                                    contentColor = Color(0xFF0F172A)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("add_player_button")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tr("إضافة لاعب جديد", "Add New Player"),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            if (allRounds.isNotEmpty()) {
                                val allReportTitle = tr(
                                    "تقرير الإرسالات الكامل (جميع اللاعبين)",
                                    "Full Ends Report (All Players)"
                                )
                                OutlinedButton(
                                    onClick = {
                                        pdfRequest = PdfReportRequest.SummaryReport(
                                            title = allReportTitle,
                                            playerName = "",
                                            rounds = allRounds,
                                            players = players
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ArcheryGold.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ArcheryGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("home_share_all_scores_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tr(
                                            "مشاركة جميع السكورات والإرسالات (${allRounds.size})",
                                            "Share All Scores & Ends (${allRounds.size})"
                                        ),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (players.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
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
                                                    listOf(Color.Transparent, MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                                )
                                            )
                                    )
                                }
                                Column(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tr("لا يوجد لاعبون بعد", "No players yet"),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = tr(
                                            "اضغط «إضافة لاعب جديد» بالأعلى لإدخال اسم اللاعب وصورته ووصفه وبدء التسجيل.",
                                            "Tap \"Add New Player\" above to enter player details, photo, and start scoring."
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Text(
                            text = tr("قائمة اللاعبين (${players.size})", "Players (${players.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .padding(horizontal = 4.dp)
                        )
                    }

                    itemsIndexed(players, key = { _, p -> p.id }) { index, player ->
                        val playerRounds = remember(allRounds, player.id) {
                            allRounds.filter { it.playerId == player.id }
                        }
                        val isSelected = player.id == selectedPlayerId
                        val avatarColor = avatarColors[index % avatarColors.size]
                        val playerReportTitle = tr(
                            "تقرير إرسالات اللاعب ${player.name}",
                            "Ends Report for ${player.name}"
                        )

                        PlayerCard(
                            player = player,
                            rounds = playerRounds,
                            isSelected = isSelected,
                            hasActiveRound = player.id in activeSessionPlayerIds,
                            avatarColor = avatarColor,
                            onSelectAndScore = { onSelectAndScore(player) },
                            onTogglePin = { onTogglePin(player.id, !player.isPinned) },
                            onExportPdf = {
                                pdfRequest = PdfReportRequest.SummaryReport(
                                    title = playerReportTitle,
                                    playerName = player.name,
                                    rounds = playerRounds,
                                    players = listOf(player)
                                )
                            },
                            onEdit = {
                                editingPlayer = player
                                showPlayerDialog = true
                            },
                            onDelete = { playerToDelete = player }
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

    if (showPlayerDialog) {
        PlayerSettingsDialog(
            initial = editingPlayer,
            onDismiss = { showPlayerDialog = false },
            onSave = { name, bowType, clubOrNote, description, photoPath, isPinned, prefDist, prefArrows ->
                onSavePlayer(
                    name,
                    bowType,
                    clubOrNote,
                    description,
                    photoPath,
                    isPinned,
                    prefDist,
                    prefArrows,
                    editingPlayer?.id
                )
                showPlayerDialog = false
            }
        )
    }

    playerToDelete?.let { player ->
        AlertDialog(
            onDismissRequest = { playerToDelete = null },
            title = { Text(tr("حذف اللاعب؟", "Delete Player?")) },
            text = {
                Text(
                    tr(
                        "سيتم حذف ملف \"${player.name}\" وجميع الجولات والسجلات المسجلة باسمه نهائياً.",
                        "\"${player.name}\" and all saved rounds for this player will be permanently deleted."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        PlayerPhotoHelper.deletePhotoFile(player.photoPath)
                        onDeletePlayer(player.id)
                        playerToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_player_button")
                ) {
                    Text(tr("حذف", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { playerToDelete = null }) {
                    Text(tr("إلغاء", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun HomeSummaryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = LightHeroCardSurface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = BarlowCondensedFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
private fun PlayerAvatar(
    photoPath: String,
    name: String,
    avatarColor: Color,
    sizeDp: Int
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = photoPath) {
        value = if (photoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                PlayerPhotoHelper.loadCircularBitmap(photoPath, 192)
            }
        } else null
    }
    val initial = name.trim().firstOrNull()?.uppercase() ?: "؟"
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = tr("صورة اللاعب $name", "Photo of $name"),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .border(1.5.dp, avatarColor, CircleShape)
        )
    } else {
        Surface(
            shape = CircleShape,
            color = avatarColor.copy(alpha = 0.2f),
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (avatarColor == ArcheryGold) Color(0xFFB45309) else avatarColor
                )
            }
        }
    }
}

@Composable
private fun PlayerCard(
    player: PlayerProfile,
    rounds: List<ArcheryRound>,
    isSelected: Boolean,
    hasActiveRound: Boolean,
    avatarColor: Color,
    onSelectAndScore: () -> Unit,
    onTogglePin: () -> Unit,
    onExportPdf: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val totalEnds = remember(rounds) { rounds.sumOf { it.endsCount.toInt() } }
    val totalArrows = remember(rounds) { rounds.sumOf { it.arrowsCount.toInt() } }
    val bestScore = remember(rounds) { rounds.maxOfOrNull { it.totalScore.toInt() } ?: 0 }
    val avgArrow = remember(rounds) {
        val sum = rounds.sumOf { it.totalScore }
        if (totalArrows == 0) 0.0 else sum.toDouble() / totalArrows.toDouble()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .then(
                if (isSelected) Modifier.border(2.dp, ArcheryGold, RoundedCornerShape(20.dp))
                else if (player.isPinned) Modifier.border(1.dp, ArcheryGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                else Modifier
            )
            .clickable(onClick = onSelectAndScore)
            .testTag("player_card_${player.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected || player.isPinned) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlayerAvatar(
                    photoPath = player.photoPath,
                    name = player.name,
                    avatarColor = avatarColor,
                    sizeDp = 54
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = tr("اللاعب المختار", "Selected player"),
                                tint = ArcheryGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (hasActiveRound) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ArcheryEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = tr("جولة جارية", "Active Round"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ArcheryEmerald,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val bowLabel = BowType.safeFrom(player.bowType).label()
                    Text(
                        text = buildString {
                            append(bowLabel)
                            if (player.clubOrNote.isNotBlank()) {
                                append(" • ")
                                append(player.clubOrNote)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (player.description.isNotBlank()) {
                        Text(
                            text = player.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_player_button_${player.id}")
                ) {
                    Icon(
                        imageVector = if (player.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (player.isPinned) {
                            tr("إلغاء تثبيت اللاعب", "Unpin player")
                        } else {
                            tr("تثبيت اللاعب بالأعلى", "Pin player to top")
                        },
                        tint = if (player.isPinned) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Secondary actions row (PDF / Player Settings / Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PlayerStatMini(tr("الجولات", "Rounds"), "${rounds.size}")
                        PlayerStatMini(tr("الإرسال", "Ends"), "$totalEnds")
                        PlayerStatMini(tr("السهام", "Arrows"), "$totalArrows")
                        PlayerStatMini(tr("أعلى", "Best"), "$bestScore")
                        PlayerStatMini(tr("المعدل", "Avg"), "%.1f".format(avgArrow))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSelectAndScore,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_score_player_${player.id}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            hasActiveRound -> tr("متابعة جولة ${player.name}", "Resume ${player.name}")
                            isSelected -> tr("تسجيل ${player.name}", "Score ${player.name}")
                            else -> tr("اختيار وتسجيل", "Select & Score")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (rounds.isNotEmpty()) {
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("player_pdf_button_${player.id}")
                    ) {
                        Icon(
                            Icons.Rounded.PictureAsPdf,
                            contentDescription = stringResource(R.string.cd_share_pdf),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_player_settings_${player.id}")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = tr("إعدادات اللاعب", "Player settings"))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = tr("حذف اللاعب", "Delete player"),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerStatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlayerSettingsDialog(
    initial: PlayerProfile?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        bowType: BowType,
        clubOrNote: String,
        description: String,
        photoPath: String,
        isPinned: Boolean,
        preferredDistance: Int,
        preferredArrowsPerEnd: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bowType by remember { mutableStateOf(BowType.safeFrom(initial?.bowType)) }
    var clubOrNote by remember { mutableStateOf(initial?.clubOrNote ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var photoPath by remember { mutableStateOf(initial?.photoPath ?: "") }
    var isPinned by remember { mutableStateOf(initial?.isPinned ?: false) }
    var preferredDistanceText by remember { mutableStateOf((initial?.preferredDistance ?: 18).toString()) }
    var preferredArrows by remember { mutableIntStateOf(initial?.preferredArrowsPerEnd ?: 6) }
    var isPickingPhoto by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isPickingPhoto = true
            scope.launch {
                val res = PlayerPhotoHelper.savePickedPhoto(context, uri)
                isPickingPhoto = false
                res.onSuccess { newPath ->
                    photoPath = newPath
                }.onFailure {
                    Toast.makeText(
                        context,
                        if (language.isRtl) "تعذر قراءة الصورة المختارة" else "Could not load selected photo",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) tr("إضافة لاعب جديد", "Add New Player")
                else tr("إعدادات اللاعب", "Player Settings")
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Player Photo Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayerAvatar(
                        photoPath = photoPath,
                        name = name.ifBlank { "?" },
                        avatarColor = ArcheryGold,
                        sizeDp = 64
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isPickingPhoto,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_player_photo_button")
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (photoPath.isBlank()) tr("إضافة صورة", "Add Photo")
                                else tr("تغيير الصورة", "Change Photo")
                            )
                        }
                        if (photoPath.isNotBlank()) {
                            TextButton(
                                onClick = { photoPath = "" },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("إزالة الصورة", "Remove Photo"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(tr("اسم اللاعب", "Player Name")) },
                    placeholder = { Text(tr("مثال: علي محمد", "e.g. Ali Mohammed")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text(tr("وصف اللاعب (اختياري)", "Description (optional)")) },
                    placeholder = { Text(tr("مثال: رامي فئة الشباب • العين المهيمنة يمنى", "e.g. Junior archer • Right eye dominant")) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_description_input")
                )

                Text(tr("نوع القوس", "Bow Type"), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(BowType.entries) { _, type ->
                        FilterChip(
                            selected = bowType == type,
                            onClick = { bowType = type },
                            label = { Text(type.label()) }
                        )
                    }
                }

                OutlinedTextField(
                    value = clubOrNote,
                    onValueChange = { if (it.length <= 120) clubOrNote = it },
                    label = { Text(tr("النادي أو الفريق (اختياري)", "Club or Team (optional)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = preferredDistanceText,
                    onValueChange = { if (it.length <= 3) preferredDistanceText = it.filter(Char::isDigit) },
                    label = { Text(tr("المسافة المفضلة للاعب (متر)", "Preferred Distance (m)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    tr("عدد السهام الافتراضي لكل إرسال: $preferredArrows", "Default arrows per end: $preferredArrows"),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 4, 6).forEach { count ->
                        FilterChip(
                            selected = preferredArrows == count,
                            onClick = { preferredArrows = count },
                            label = { Text(tr("$count أسهم", "$count arrows")) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("تثبيت اللاعب أعلى القائمة", "Pin player to top"), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isPinned,
                        onCheckedChange = { isPinned = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dist = preferredDistanceText.toIntOrNull()?.coerceIn(1, 150) ?: 18
                    onSave(
                        name.trim(),
                        bowType,
                        clubOrNote.trim(),
                        description.trim(),
                        photoPath,
                        isPinned,
                        dist,
                        preferredArrows
                    )
                },
                enabled = name.trim().isNotEmpty() && !isPickingPhoto,
                modifier = Modifier.testTag("save_player_confirm_button")
            ) {
                Text(tr("حفظ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
    )
}
