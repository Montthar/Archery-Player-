package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArcheryRound
import com.example.data.BowType
import com.example.data.PlayerProfile
import com.example.data.UiState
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
    onSelectAndScore: (PlayerProfile) -> Unit,
    onSavePlayer: (name: String, bowType: BowType, clubOrNote: String, existingId: String?) -> Unit,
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
                                        text = "اختر اللاعب وابدأ الرماية",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "سجّل سكورات كل رامي باسمه مع متابعة الإرسالات والمجاميع",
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
                                HomeSummaryPill("اللاعبون", "${players.size}", ArcheryGold, Modifier.weight(1f))
                                HomeSummaryPill("الإرسالات", "$totalEnds", Color(0xFF38BDF8), Modifier.weight(1f))
                                HomeSummaryPill("السهام", "$totalArrows", Color(0xFF4ADE80), Modifier.weight(1f))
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
                                    text = "إضافة لاعب جديد",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            if (allRounds.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        pdfRequest = PdfReportRequest.SummaryReport(
                                            title = "تقرير السكورات الكامل (جميع اللاعبين)",
                                            playerName = "",
                                            rounds = allRounds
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
                                        text = "مشاركة جميع السكورات (${allRounds.size} جولة)",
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
                                        text = "لا يوجد لاعبون بعد",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "اضغط «إضافة لاعب جديد» بالأعلى لإدخال اسم اللاعب وبدء تسجيل سكوراته مباشرةً.",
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
                            text = "قائمة اللاعبين (${players.size})",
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

                        PlayerCard(
                            player = player,
                            rounds = playerRounds,
                            isSelected = isSelected,
                            hasActiveRound = player.id in activeSessionPlayerIds,
                            avatarColor = avatarColor,
                            onSelectAndScore = { onSelectAndScore(player) },
                            onExportPdf = {
                                pdfRequest = PdfReportRequest.SummaryReport(
                                    title = "تقرير اللاعب ${player.name}",
                                    playerName = player.name,
                                    rounds = playerRounds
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
            onDismiss = { pdfRequest = null }
        )
    }

    if (showPlayerDialog) {
        AddEditPlayerDialog(
            initial = editingPlayer,
            onDismiss = { showPlayerDialog = false },
            onSave = { name, bowType, clubOrNote ->
                onSavePlayer(name, bowType, clubOrNote, editingPlayer?.id)
                showPlayerDialog = false
            }
        )
    }

    playerToDelete?.let { player ->
        AlertDialog(
            onDismissRequest = { playerToDelete = null },
            title = { Text("حذف اللاعب؟") },
            text = { Text("سيتم حذف ملف \"${player.name}\" من قائمة اللاعبين مع بقاء الجولات السابقة في السجل العام.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlayer(player.id)
                        playerToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_player_button")
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { playerToDelete = null }) {
                    Text("إلغاء")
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
private fun PlayerCard(
    player: PlayerProfile,
    rounds: List<ArcheryRound>,
    isSelected: Boolean,
    hasActiveRound: Boolean,
    avatarColor: Color,
    onSelectAndScore: () -> Unit,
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
    val initial = player.name.trim().firstOrNull()?.uppercase() ?: "؟"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .then(
                if (isSelected) Modifier.border(2.dp, ArcheryGold, RoundedCornerShape(20.dp))
                else Modifier
            )
            .clickable(onClick = onSelectAndScore)
            .testTag("player_card_${player.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = avatarColor.copy(alpha = 0.2f),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (avatarColor == ArcheryGold) Color(0xFFB45309) else avatarColor
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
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
                                contentDescription = "اللاعب المختار",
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
                                    text = "جولة جارية",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ArcheryEmerald,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(BowType.safeFrom(player.bowType).labelAr)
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
                }

                Row {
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
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل اسم اللاعب")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "حذف اللاعب",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Player stats bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerStatMini("الجولات", "${rounds.size}")
                PlayerStatMini("الإرسال", "$totalEnds")
                PlayerStatMini("السهام", "$totalArrows")
                PlayerStatMini("أعلى", "$bestScore")
                PlayerStatMini("المعدل", "%.1f".format(avgArrow))
            }

            Button(
                onClick = onSelectAndScore,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_score_player_${player.id}")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        hasActiveRound -> "متابعة جولة ${player.name}"
                        isSelected -> "متابعة تسجيل سكور ${player.name}"
                        else -> "اختيار وتسجيل سكور"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
private fun AddEditPlayerDialog(
    initial: PlayerProfile?,
    onDismiss: () -> Unit,
    onSave: (name: String, bowType: BowType, clubOrNote: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bowType by remember { mutableStateOf(BowType.safeFrom(initial?.bowType)) }
    var clubOrNote by remember { mutableStateOf(initial?.clubOrNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة لاعب جديد" else "تعديل بيانات اللاعب") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("اسم اللاعب") },
                    placeholder = { Text("مثال: علي محمد") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_name_input")
                )

                Text("نوع القوس", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(BowType.entries) { _, type ->
                        FilterChip(
                            selected = bowType == type,
                            onClick = { bowType = type },
                            label = { Text(type.labelAr) }
                        )
                    }
                }

                OutlinedTextField(
                    value = clubOrNote,
                    onValueChange = { if (it.length <= 120) clubOrNote = it },
                    label = { Text("النادي أو ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), bowType, clubOrNote.trim()) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_player_confirm_button")
            ) {
                Text("حفظ اللاعب")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
