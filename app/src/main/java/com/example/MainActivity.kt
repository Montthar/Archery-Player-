package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ArcheryDatabase
import com.example.data.ArcheryRepository
import com.example.data.CaptainCueItem
import com.example.data.LocalAppLanguage
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.tr
import com.example.ui.screens.EquipmentScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PlayersHomeScreen
import com.example.ui.screens.ScopeScreen
import com.example.ui.screens.ScoreScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.ArcheryPlayerTheme
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.util.FirebaseScopeTargetAnalyzer
import com.example.util.ScorePdfExporter
import com.example.util.WhistleSoundPlayer.WhistleType
import com.example.util.configureAppCheck
import com.example.viewmodel.ArcheryViewModel
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    PLAYERS(R.string.tab_players, "اللاعبون", "Players", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_players"),
    SCORE(R.string.tab_score, "التسجيل", "Score", Icons.Rounded.GpsFixed, Icons.Rounded.GpsFixed, "nav_score"),
    SCOPE(R.string.tab_scope, "الناظور", "Scope", Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt, "nav_scope"),
    HISTORY(R.string.tab_history, "السجل", "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    STATS(R.string.tab_stats, "الإحصاء", "Stats", Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_stats"),
    EQUIPMENT(R.string.tab_equipment, "معداتي", "Gear", Icons.Rounded.SportsMartialArts, Icons.Outlined.SportsMartialArts, "nav_equipment")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { ThemePreferences(applicationContext) }
            val appSettings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val scope = rememberCoroutineScope()

            val isDark = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val layoutDir = if (appSettings.appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalAppLanguage provides appSettings.appLanguage,
                LocalLayoutDirection provides layoutDir
            ) {
                ArcheryPlayerTheme(
                    darkTheme = isDark,
                    dynamicColor = appSettings.dynamicColorEnabled
                ) {
                    ArcheryAppShell(
                        appSettings = appSettings,
                        onAppLanguageChange = { scope.launch { prefs.setAppLanguage(it) } },
                        onThemeModeChange = { scope.launch { prefs.setThemeMode(it) } },
                        onDynamicColorToggle = { scope.launch { prefs.setDynamicColorEnabled(it) } },
                        onSoundToggle = { scope.launch { prefs.setTimerSoundEnabled(it) } },
                        onWhistleTypeChange = { scope.launch { prefs.setWhistleType(it) } },
                        onVibrateToggle = { scope.launch { prefs.setTimerVibrateEnabled(it) } },
                        onWarningToggle = { scope.launch { prefs.setTimerWarningEnabled(it) } },
                        onDefaultPrepChange = { scope.launch { prefs.setDefaultPrepSec(it) } },
                        onDefaultShootChange = { scope.launch { prefs.setDefaultShootSec(it) } },
                        onDefaultWarningChange = { scope.launch { prefs.setDefaultWarningSec(it) } },
                        onCaptainCueToggle = { scope.launch { prefs.setCaptainCueEnabled(it) } },
                        onCaptainCueAfterChange = { scope.launch { prefs.setCaptainCueAfterSec(it) } },
                        onCaptainCueMessageChange = { scope.launch { prefs.setCaptainCueMessage(it) } },
                        onCaptainCuesChange = { scope.launch { prefs.setCaptainCues(it) } },
                        onAutoSharePdfToggle = { scope.launch { prefs.setAutoSharePdfEnabled(it) } },
                        onIncludePhotoInPdfToggle = { scope.launch { prefs.setIncludePhotoInPdfDefault(it) } },
                        onScoringHapticsToggle = { scope.launch { prefs.setScoringHapticsEnabled(it) } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArcheryAppShell(
    appSettings: AppSettings,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorToggle: (Boolean) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onWhistleTypeChange: (WhistleType) -> Unit,
    onVibrateToggle: (Boolean) -> Unit,
    onWarningToggle: (Boolean) -> Unit,
    onDefaultPrepChange: (Int) -> Unit,
    onDefaultShootChange: (Int) -> Unit,
    onDefaultWarningChange: (Int) -> Unit,
    onCaptainCueToggle: (Boolean) -> Unit,
    onCaptainCueAfterChange: (Int) -> Unit,
    onCaptainCueMessageChange: (String) -> Unit,
    onCaptainCuesChange: (List<CaptainCueItem>) -> Unit,
    onAutoSharePdfToggle: (Boolean) -> Unit,
    onIncludePhotoInPdfToggle: (Boolean) -> Unit,
    onScoringHapticsToggle: (Boolean) -> Unit
) {
    val viewModel: ArcheryViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val db = ArcheryDatabase.getInstance(app)
                ArcheryViewModel(ArcheryRepository(db.archeryDao()))
            }
        }
    )

    val playersState by viewModel.playersState.collectAsStateWithLifecycle()
    val selectedPlayerId by viewModel.selectedPlayerId.collectAsStateWithLifecycle()
    val roundsState by viewModel.roundsState.collectAsStateWithLifecycle()
    val bowsState by viewModel.bowsState.collectAsStateWithLifecycle()
    val sightMarksState by viewModel.sightMarksState.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val activeSessionPlayerIds by viewModel.activeSessionPlayerIds.collectAsStateWithLifecycle()
    val scoringMode by viewModel.scoringMode.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.PLAYERS) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val playersList = (playersState as? UiState.Success)?.data ?: emptyList()
    val selectedPlayer = remember(playersList, selectedPlayerId) {
        playersList.firstOrNull { it.id == selectedPlayerId } ?: playersList.firstOrNull()
    }
    val allRoundsList = (roundsState as? UiState.Success)?.data ?: emptyList()
    val bowsList = (bowsState as? UiState.Success)?.data ?: emptyList()
    val totalArrowsCount = remember(allRoundsList) { allRoundsList.sumOf { it.arrowsCount.toLong() } }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel, appSettings.includePhotoInPdfDefault, playersList) {
        viewModel.autoShareRequests.collect { report ->
            val enrichedReport = if (report.playerPhotoPath.isBlank()) {
                val matched = playersList.firstOrNull { it.name == report.playerName }
                if (matched != null) {
                    report.copy(
                        playerPhotoPath = matched.photoPath,
                        playerDescription = report.playerDescription.ifBlank { matched.description }
                    )
                } else report
            } else report
            val result = ScorePdfExporter.exportAndShare(
                context = context,
                report = enrichedReport,
                includePlayerPhoto = appSettings.includePhotoInPdfDefault
            )
            if (result.isFailure) {
                Toast.makeText(
                    context,
                    context.getString(R.string.pdf_export_error),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    BackHandler(enabled = currentTab != AppTab.PLAYERS) {
        currentTab = AppTab.PLAYERS
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_icon_bullseye_1798041050526),
                                    contentDescription = null
                                )
                            }
                            Text(
                                text = "ARCHERY PLAYER",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { showTimerSheet = true },
                            modifier = Modifier.testTag("open_timer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = tr("المؤقت", "Timer")
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = tr("الإعدادات", "Settings")
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tr(tab.labelAr, tab.labelEn)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tr(tab.labelAr, tab.labelEn)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        AppTab.PLAYERS -> PlayersHomeScreen(
                            playersState = playersState,
                            roundsState = roundsState,
                            selectedPlayerId = selectedPlayer?.id,
                            activeSessionPlayerIds = activeSessionPlayerIds,
                            includePhotoInPdfDefault = appSettings.includePhotoInPdfDefault,
                            onSelectAndScore = { player ->
                                viewModel.selectPlayer(player)
                                currentTab = AppTab.SCORE
                            },
                            onSavePlayer = { name, bowType, club, desc, photoPath, isPinned, prefDist, prefArrows, existingId ->
                                viewModel.savePlayer(
                                    name = name,
                                    bowType = bowType,
                                    clubOrNote = club,
                                    description = desc,
                                    photoPath = photoPath,
                                    isPinned = isPinned,
                                    preferredDistance = prefDist,
                                    preferredArrowsPerEnd = prefArrows,
                                    existingId = existingId
                                )
                            },
                            onTogglePin = viewModel::togglePlayerPinned,
                            onDeletePlayer = viewModel::deletePlayer
                        )
                        AppTab.SCORE -> ScoreScreen(
                            selectedPlayer = selectedPlayer,
                            activeSession = activeSession,
                            scoringMode = scoringMode,
                            isSaving = isSaving,
                            bows = bowsList,
                            allPlayers = playersList,
                            allRounds = allRoundsList,
                            autoSharePdfEnabled = appSettings.autoSharePdfEnabled,
                            includePhotoInPdfDefault = appSettings.includePhotoInPdfDefault,
                            scoringHapticsEnabled = appSettings.scoringHapticsEnabled,
                            onAutoSharePdfToggle = onAutoSharePdfToggle,
                            onSwitchPlayer = { currentTab = AppTab.PLAYERS },
                            onStartTemplate = viewModel::startFromTemplate,
                            onStartCustom = viewModel::startCustomSession,
                            onModeChange = viewModel::setScoringMode,
                            onRecordArrow = viewModel::recordArrow,
                            onUndo = viewModel::undoLastArrow,
                            onDeleteEnd = viewModel::deleteEndFromActiveSession,
                            onDeleteArrow = viewModel::deleteArrowFromActiveSession,
                            onSetEndNote = viewModel::setActiveSessionEndNote,
                            onNextEnd = viewModel::advanceEndManually,
                            onSaveSession = { notes, weather, bowName, autoShare ->
                                viewModel.saveActiveSession(notes, weather, bowName, autoShare)
                            },
                            onDiscardSession = viewModel::discardActiveSession
                        )
                        AppTab.SCOPE -> {
                            val scopeAnalyzer = remember(appSettings.appLanguage) {
                                FirebaseScopeTargetAnalyzer { appSettings.appLanguage }
                            }
                            ScopeScreen(
                                players = playersList,
                                selectedPlayer = selectedPlayer,
                                activeSession = activeSession,
                                activeBowName = bowsList.firstOrNull { it.active }?.name ?: bowsList.firstOrNull()?.name.orEmpty(),
                                analyzer = scopeAnalyzer,
                                onSelectPlayer = { viewModel.selectPlayer(it) },
                                onAddEndConfirmed = { arrows, note, player, face, bowName ->
                                    viewModel.appendEndFromScope(arrows, note, player, face, bowName)
                                    currentTab = AppTab.SCORE
                                }
                            )
                        }
                        AppTab.HISTORY -> HistoryScreen(
                            selectedPlayer = selectedPlayer,
                            roundsState = roundsState,
                            allPlayers = playersList,
                            includePhotoInPdfDefault = appSettings.includePhotoInPdfDefault,
                            onUpdateNotes = viewModel::updateRoundNotes,
                            onUpdateRoundEnds = viewModel::updateRoundEnds,
                            onUpdateRoundEndNotes = viewModel::updateRoundEndNotes,
                            onDeleteRound = viewModel::deleteRound
                        )
                        AppTab.STATS -> StatsScreen(
                            selectedPlayer = selectedPlayer,
                            roundsState = roundsState,
                            allPlayers = playersList,
                            includePhotoInPdfDefault = appSettings.includePhotoInPdfDefault
                        )
                        AppTab.EQUIPMENT -> EquipmentScreen(
                            bowsState = bowsState,
                            sightMarksState = sightMarksState,
                            onSaveBow = viewModel::saveBow,
                            onSetActiveBow = viewModel::setActiveBow,
                            onDeleteBow = viewModel::deleteBow,
                            onSaveSightMark = viewModel::saveSightMark,
                            onDeleteSightMark = viewModel::deleteSightMark
                        )
                    }
                }
            }
        }
    }

    if (showTimerSheet) {
        val timerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTimerSheet = false },
            sheetState = timerSheetState
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        tr("مؤقت البطولات والصفارات", "Tournament Timer & Whistles"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = { showTimerSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("إغلاق المؤقت", "Close timer"))
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    TimerScreen(
                        soundEnabled = appSettings.timerSoundEnabled,
                        whistleType = appSettings.whistleType,
                        vibrateEnabled = appSettings.timerVibrateEnabled,
                        warningEnabled = appSettings.timerWarningEnabled,
                        defaultPrepSec = appSettings.defaultPrepSec,
                        defaultShootSec = appSettings.defaultShootSec,
                        defaultWarningSec = appSettings.defaultWarningSec,
                        captainCueEnabled = appSettings.captainCueEnabled,
                        captainCues = appSettings.captainCues,
                        onWhistleTypeChange = onWhistleTypeChange,
                        onUpdateDefaults = { prep, shoot, warn ->
                            onDefaultPrepChange(prep)
                            onDefaultShootChange(shoot)
                            onDefaultWarningChange(warn)
                        },
                        onCaptainCueEnabledChange = onCaptainCueToggle,
                        onCaptainCuesChange = onCaptainCuesChange
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            appSettings = appSettings,
            playersCount = playersList.size,
            roundsCount = allRoundsList.size,
            totalArrows = totalArrowsCount,
            onAppLanguageChange = onAppLanguageChange,
            onThemeModeChange = onThemeModeChange,
            onDynamicColorToggle = onDynamicColorToggle,
            onSoundToggle = onSoundToggle,
            onWhistleTypeChange = onWhistleTypeChange,
            onVibrateToggle = onVibrateToggle,
            onWarningToggle = onWarningToggle,
            onDefaultPrepChange = onDefaultPrepChange,
            onDefaultShootChange = onDefaultShootChange,
            onDefaultWarningChange = onDefaultWarningChange,
            onCaptainCueToggle = onCaptainCueToggle,
            onCaptainCueAfterChange = onCaptainCueAfterChange,
            onCaptainCueMessageChange = onCaptainCueMessageChange,
            onAutoSharePdfToggle = onAutoSharePdfToggle,
            onIncludePhotoInPdfToggle = onIncludePhotoInPdfToggle,
            onScoringHapticsToggle = onScoringHapticsToggle,
            onDismiss = { showSettingsSheet = false }
        )
    }
}
