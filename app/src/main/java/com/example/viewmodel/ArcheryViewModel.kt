package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSession
import com.example.data.ArcheryRepository
import com.example.data.ArcheryRound
import com.example.data.ArrowShot
import com.example.data.BowProfile
import com.example.data.BowType
import com.example.data.PlayerProfile
import com.example.data.RoundTemplate
import com.example.data.RoundType
import com.example.data.SightMark
import com.example.data.TargetFaceType
import com.example.data.UiState
import com.example.data.WeatherCondition
import com.example.data.parseHitTriple
import com.example.util.PdfRoundReport
import com.example.util.toPdfReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScoringInputMode { KEYPAD, TARGET }

data class ArcheryStatsSummary(
    val totalRounds: Int = 0,
    val totalArrows: Int = 0,
    val totalEnds: Int = 0,
    val totalScoreSum: Long = 0L,
    val totalXs: Int = 0,
    val totalTensAndXs: Int = 0,
    val bestTotalScore: Int = 0,
    val bestAverageArrow: Double = 0.0,
    val overallAverageArrow: Double = 0.0,
    val ringCounts: Map<String, Int> = emptyMap(),
    val recentAverages: List<Pair<String, Float>> = emptyList(),
    val allTargetHits: List<Triple<Float, Float, String>> = emptyList()
)

class ArcheryViewModel(
    private val repository: ArcheryRepository
) : ViewModel() {

    val playersState: StateFlow<UiState<List<PlayerProfile>>> = repository.observePlayers()
        .map<List<PlayerProfile>, UiState<List<PlayerProfile>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل قائمة اللاعبين"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedPlayerId = MutableStateFlow<String?>(null)
    val selectedPlayerId: StateFlow<String?> = _selectedPlayerId.asStateFlow()

    val roundsState: StateFlow<UiState<List<ArcheryRound>>> = repository.observeRounds()
        .map<List<ArcheryRound>, UiState<List<ArcheryRound>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل سجل الجولات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val bowsState: StateFlow<UiState<List<BowProfile>>> = repository.observeBows()
        .map<List<BowProfile>, UiState<List<BowProfile>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل قائمة الأقواس"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val sightMarksState: StateFlow<UiState<List<SightMark>>> = repository.observeSightMarks()
        .map<List<SightMark>, UiState<List<SightMark>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل علامات النيشان"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _sessionsByPlayer = MutableStateFlow<Map<String, ActiveSession>>(emptyMap())

    val activeSessionPlayerIds: StateFlow<Set<String>> = _sessionsByPlayer
        .map { it.keys }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val activeSession: StateFlow<ActiveSession?> = combine(
        _sessionsByPlayer,
        _selectedPlayerId,
        playersState
    ) { sessions, selectedId, playersUi ->
        val players = (playersUi as? UiState.Success)?.data.orEmpty()
        val effectiveId = selectedId ?: players.firstOrNull()?.id ?: ""
        sessions[effectiveId]
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    private val _scoringMode = MutableStateFlow(ScoringInputMode.KEYPAD)
    val scoringMode: StateFlow<ScoringInputMode> = _scoringMode.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _autoShareRequests = MutableSharedFlow<PdfRoundReport>(extraBufferCapacity = 2)
    val autoShareRequests = _autoShareRequests.asSharedFlow()

    private fun resolveEffectivePlayerId(): String {
        val selected = _selectedPlayerId.value
        if (selected != null) return selected
        val players = (playersState.value as? UiState.Success)?.data.orEmpty()
        return players.firstOrNull()?.id ?: ""
    }

    private fun updateSessionForKey(key: String, transform: (ActiveSession?) -> ActiveSession?) {
        _sessionsByPlayer.update { map ->
            val updated = transform(map[key])
            if (updated == null) map - key else map + (key to updated)
        }
    }

    fun selectPlayer(player: PlayerProfile?) {
        _selectedPlayerId.value = player?.id
    }

    fun savePlayer(
        name: String,
        bowType: BowType,
        clubOrNote: String,
        description: String = "",
        photoPath: String = "",
        isPinned: Boolean = false,
        preferredDistance: Int = 18,
        preferredArrowsPerEnd: Int = 6,
        existingId: String? = null,
        selectAfterSave: Boolean = true
    ) {
        viewModelScope.launch {
            val result = repository.savePlayer(
                name = name,
                bowType = bowType,
                clubOrNote = clubOrNote,
                description = description,
                photoPath = photoPath,
                isPinned = isPinned,
                preferredDistance = preferredDistance,
                preferredArrowsPerEnd = preferredArrowsPerEnd,
                existingId = existingId
            )
            result.onSuccess { savedId ->
                if (existingId != null) {
                    updateSessionForKey(savedId) { session ->
                        session?.copy(playerName = name.trim().take(60))
                    }
                }
                if (selectAfterSave) _selectedPlayerId.value = savedId
                _snackbarMessages.tryEmit(
                    if (existingId == null) "تمت إضافة اللاعب \"$name\"" else "تم حفظ إعدادات اللاعب"
                )
            }.onFailure {
                _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حفظ اللاعب")
            }
        }
    }

    fun togglePlayerPinned(playerId: String, isPinned: Boolean) {
        viewModelScope.launch {
            repository.setPlayerPinned(playerId, isPinned)
                .onSuccess {
                    _snackbarMessages.tryEmit(if (isPinned) "تم تثبيت اللاعب في الأعلى" else "تم إلغاء تثبيت اللاعب")
                }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر التحديث") }
        }
    }

    fun deletePlayer(playerId: String) {
        viewModelScope.launch {
            val result = repository.deletePlayer(playerId)
            result.onSuccess {
                updateSessionForKey(playerId) { null }
                if (_selectedPlayerId.value == playerId) _selectedPlayerId.value = null
                _snackbarMessages.tryEmit("تم حذف اللاعب")
            }.onFailure {
                _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حذف اللاعب")
            }
        }
    }

    fun setScoringMode(mode: ScoringInputMode) {
        _scoringMode.value = mode
    }

    fun startFromTemplate(
        template: RoundTemplate,
        activeBowName: String,
        player: PlayerProfile? = null
    ) {
        val key = player?.id ?: resolveEffectivePlayerId()
        if (key.isNotEmpty()) _selectedPlayerId.value = key
        val session = ActiveSession(
            playerId = key,
            playerName = player?.name ?: "",
            title = template.title,
            roundType = template.roundType,
            distanceMeters = template.distanceMeters,
            targetFace = template.targetFace,
            arrowsPerEnd = template.arrowsPerEnd,
            totalEnds = template.totalEnds,
            weather = template.weather,
            bowName = activeBowName
        )
        updateSessionForKey(key) { session }
    }

    fun startCustomSession(
        title: String,
        roundType: RoundType,
        distanceMeters: Int,
        targetFace: TargetFaceType,
        arrowsPerEnd: Int,
        totalEnds: Int,
        weather: WeatherCondition,
        bowName: String,
        player: PlayerProfile? = null
    ) {
        val key = player?.id ?: resolveEffectivePlayerId()
        if (key.isNotEmpty()) _selectedPlayerId.value = key
        val session = ActiveSession(
            playerId = key,
            playerName = player?.name ?: "",
            title = title.trim().ifBlank { roundType.labelAr }.take(80),
            roundType = roundType,
            distanceMeters = distanceMeters.coerceIn(1, 150),
            targetFace = targetFace,
            arrowsPerEnd = arrowsPerEnd.coerceIn(1, 12),
            totalEnds = totalEnds.coerceIn(1, 36),
            weather = weather,
            bowName = bowName.trim().take(60)
        )
        updateSessionForKey(key) { session }
    }

    fun recordArrow(token: String, normX: Float? = null, normY: Float? = null) {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        if (current.totalArrowsRecorded >= current.plannedArrowsTotal && current.ends.size >= current.totalEnds) {
            _snackbarMessages.tryEmit("اكتملت جميع الإرسالات المخططة! يمكنك حفظ الجولة الآن.")
            return
        }
        val shot = ArrowShot(token = token.uppercase(), normX = normX, normY = normY)
        val updatedCurrentEnd = current.currentEnd + shot
        if (updatedCurrentEnd.size >= current.arrowsPerEnd && current.ends.size < current.totalEnds) {
            updateSessionForKey(key) {
                current.copy(
                    ends = current.ends + listOf(updatedCurrentEnd),
                    currentEnd = emptyList()
                )
            }
            if (current.ends.size + 1 >= current.totalEnds) {
                _snackbarMessages.tryEmit("أتممت الجولة كاملة! اضغط حفظ الجولة لتسجيلها.")
            }
        } else {
            updateSessionForKey(key) { current.copy(currentEnd = updatedCurrentEnd) }
        }
    }

    fun advanceEndManually() {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        if (current.currentEnd.isEmpty()) return
        if (current.ends.size >= 36) return
        updateSessionForKey(key) {
            current.copy(
                ends = current.ends + listOf(current.currentEnd),
                currentEnd = emptyList()
            )
        }
    }

    fun undoLastArrow() {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        if (current.currentEnd.isNotEmpty()) {
            updateSessionForKey(key) { current.copy(currentEnd = current.currentEnd.dropLast(1)) }
        } else if (current.ends.isNotEmpty()) {
            val prevEnd = current.ends.last()
            updateSessionForKey(key) {
                current.copy(
                    ends = current.ends.dropLast(1),
                    currentEnd = prevEnd.dropLast(1)
                )
            }
        }
    }

    fun deleteEndFromActiveSession(endIndex: Int) {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        if (endIndex < current.ends.size) {
            val updatedEnds = current.ends.toMutableList().apply { removeAt(endIndex) }
            val shiftedNotes = buildMap {
                current.endNotes.forEach { (idx, note) ->
                    if (note.isNotBlank()) {
                        when {
                            idx < endIndex -> put(idx, note)
                            idx > endIndex -> put(idx - 1, note)
                        }
                    }
                }
            }
            updateSessionForKey(key) { current.copy(ends = updatedEnds, endNotes = shiftedNotes) }
        } else if (endIndex == current.ends.size && current.currentEnd.isNotEmpty()) {
            updateSessionForKey(key) {
                current.copy(
                    currentEnd = emptyList(),
                    endNotes = current.endNotes - endIndex
                )
            }
        }
    }

    fun setActiveSessionEndNote(endIndex: Int, note: String) {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        val cleaned = note.trim().take(200)
        val updatedNotes = if (cleaned.isEmpty()) {
            current.endNotes - endIndex
        } else {
            current.endNotes + (endIndex to cleaned)
        }
        updateSessionForKey(key) { current.copy(endNotes = updatedNotes) }
        _snackbarMessages.tryEmit(
            if (cleaned.isEmpty()) "تم مسح ملاحظة الإرسال E${endIndex + 1}"
            else "تم حفظ ملاحظة الإرسال E${endIndex + 1}"
        )
    }

    fun appendEndFromScope(
        arrows: List<ArrowShot>,
        note: String,
        player: PlayerProfile?,
        targetFace: TargetFaceType,
        activeBowName: String
    ) {
        if (arrows.isEmpty()) {
            _snackbarMessages.tryEmit("لا توجد أسهم لإضافتها")
            return
        }
        val key = player?.id ?: resolveEffectivePlayerId()
        if (key.isNotEmpty()) _selectedPlayerId.value = key

        val existing = _sessionsByPlayer.value[key]
        val baseSession = existing ?: ActiveSession(
            playerId = key,
            playerName = player?.name.orEmpty(),
            title = "جولة بالناظور (${player?.preferredDistance ?: 18}م)",
            roundType = RoundType.TRAINING,
            distanceMeters = player?.preferredDistance ?: 18,
            targetFace = targetFace,
            arrowsPerEnd = arrows.size.coerceIn(1, 12),
            totalEnds = 12,
            weather = WeatherCondition.CALM,
            bowName = activeBowName
        )

        val flushedEnds = if (baseSession.currentEnd.isNotEmpty()) {
            baseSession.ends + listOf(baseSession.currentEnd)
        } else {
            baseSession.ends
        }
        val newEndIndex = flushedEnds.size
        val updatedEnds = (flushedEnds + listOf(arrows)).take(36)
        val cleanedNote = note.trim().take(200)
        val updatedNotes = if (cleanedNote.isNotEmpty()) {
            baseSession.endNotes + (newEndIndex to cleanedNote)
        } else {
            baseSession.endNotes
        }
        val updatedTotalEnds = maxOf(baseSession.totalEnds, updatedEnds.size).coerceAtMost(36)
        val updatedArrowsPerEnd = maxOf(baseSession.arrowsPerEnd, arrows.size).coerceAtMost(12)

        updateSessionForKey(key) {
            baseSession.copy(
                ends = updatedEnds,
                currentEnd = emptyList(),
                endNotes = updatedNotes,
                totalEnds = updatedTotalEnds,
                arrowsPerEnd = updatedArrowsPerEnd,
                targetFace = if (existing == null) targetFace else baseSession.targetFace
            )
        }
        val endPoints = arrows.sumOf { it.points }
        _snackbarMessages.tryEmit(
            "تمت إضافة الإرسال E${newEndIndex + 1} (${arrows.size} أسهم • $endPoints نقطة) • ${targetFace.labelAr}"
        )
    }

    fun deleteArrowFromActiveSession(endIndex: Int, arrowIndex: Int) {
        val key = resolveEffectivePlayerId()
        val current = _sessionsByPlayer.value[key] ?: return
        if (endIndex < current.ends.size) {
            val targetEnd = current.ends[endIndex]
            if (arrowIndex !in targetEnd.indices) return
            val updatedEnd = targetEnd.toMutableList().apply { removeAt(arrowIndex) }
            val updatedEnds = current.ends.toMutableList().apply {
                if (updatedEnd.isEmpty()) removeAt(endIndex) else set(endIndex, updatedEnd)
            }
            updateSessionForKey(key) { current.copy(ends = updatedEnds) }
        } else if (endIndex == current.ends.size && arrowIndex in current.currentEnd.indices) {
            val updatedCurrent = current.currentEnd.toMutableList().apply { removeAt(arrowIndex) }
            updateSessionForKey(key) { current.copy(currentEnd = updatedCurrent) }
        }
    }

    fun discardActiveSession() {
        val key = resolveEffectivePlayerId()
        updateSessionForKey(key) { null }
    }

    fun saveActiveSession(
        notes: String,
        weather: WeatherCondition,
        bowName: String,
        autoSharePdf: Boolean = false
    ) {
        val key = resolveEffectivePlayerId()
        val session = _sessionsByPlayer.value[key] ?: return
        if (session.totalArrowsRecorded == 0) {
            _snackbarMessages.tryEmit("سجّل سهماً واحداً على الأقل قبل الحفظ")
            return
        }
        val toSave = session.copy(
            notes = notes.trim().take(300),
            weather = weather,
            bowName = bowName.trim().take(60)
        )
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveRound(toSave)
            _isSaving.value = false
            result.onSuccess {
                updateSessionForKey(key) { null }
                _snackbarMessages.tryEmit("تم حفظ الجولة بنجاح على الجهاز")
                if (autoSharePdf) {
                    _autoShareRequests.tryEmit(toSave.toPdfReport())
                }
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "تعذر حفظ الجولة")
            }
        }
    }

    fun updateRoundNotes(roundId: String, notes: String, weather: WeatherCondition) {
        viewModelScope.launch {
            repository.updateRoundNotes(roundId, notes, weather)
                .onSuccess { _snackbarMessages.tryEmit("تم تحديث ملاحظات الجولة") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر تحديث الجولة") }
        }
    }

    fun updateRoundEnds(
        roundId: String,
        updatedEnds: List<List<String>>,
        updatedEndNotes: List<String>? = null
    ) {
        viewModelScope.launch {
            if (updatedEnds.flatten().isEmpty()) {
                repository.deleteRound(roundId)
                    .onSuccess { _snackbarMessages.tryEmit("تم حذف الجولة بعد حذف جميع السكورات") }
                    .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر الحذف") }
            } else {
                repository.updateRoundEnds(roundId, updatedEnds)
                    .onSuccess {
                        if (updatedEndNotes != null) {
                            repository.updateRoundEndNotes(roundId, updatedEndNotes)
                        }
                        _snackbarMessages.tryEmit("تم حذف السكور وتحديث المجموع")
                    }
                    .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر التحديث") }
            }
        }
    }

    fun updateRoundEndNotes(roundId: String, endNotes: List<String>) {
        viewModelScope.launch {
            repository.updateRoundEndNotes(roundId, endNotes)
                .onSuccess { _snackbarMessages.tryEmit("تم حفظ ملاحظة الإرسال") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حفظ الملاحظة") }
        }
    }

    fun deleteRound(roundId: String) {
        viewModelScope.launch {
            repository.deleteRound(roundId)
                .onSuccess { _snackbarMessages.tryEmit("تم حذف الجولة") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حذف الجولة") }
        }
    }

    fun saveBow(bow: BowProfile, existingId: String? = null) {
        viewModelScope.launch {
            repository.saveBow(bow, existingId)
                .onSuccess {
                    _snackbarMessages.tryEmit(if (existingId == null) "تمت إضافة القوس" else "تم تحديث القوس")
                }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حفظ القوس") }
        }
    }

    fun setActiveBow(bowId: String, allBows: List<BowProfile>) {
        viewModelScope.launch {
            repository.setActiveBow(bowId)
                .onSuccess { _snackbarMessages.tryEmit("تم تعيين القوس الأساسي") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر التحديث") }
        }
    }

    fun deleteBow(bowId: String) {
        viewModelScope.launch {
            repository.deleteBow(bowId)
                .onSuccess { _snackbarMessages.tryEmit("تم حذف القوس") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر الحذف") }
        }
    }

    fun saveSightMark(mark: SightMark, existingId: String? = null) {
        viewModelScope.launch {
            repository.saveSightMark(mark, existingId)
                .onSuccess {
                    _snackbarMessages.tryEmit(if (existingId == null) "تم حفظ علامة النيشان" else "تم تحديث العلامة")
                }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر حفظ العلامة") }
        }
    }

    fun deleteSightMark(markId: String) {
        viewModelScope.launch {
            repository.deleteSightMark(markId)
                .onSuccess { _snackbarMessages.tryEmit("تم حذف العلامة") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "تعذر الحذف") }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

fun computeStats(rounds: List<ArcheryRound>): ArcheryStatsSummary {
    if (rounds.isEmpty()) return ArcheryStatsSummary()
    var totalArrows = 0
    var totalEnds = 0
    var totalScoreSum = 0L
    var totalXs = 0
    var totalTensAndXs = 0
    var bestTotal = 0
    var bestAvg = 0.0
    val ringCounts = mutableMapOf(
        "X" to 0, "10" to 0, "9" to 0, "8" to 0, "7" to 0,
        "6-5" to 0, "4-1" to 0, "M" to 0
    )
    val hits = mutableListOf<Triple<Float, Float, String>>()

    rounds.forEach { round ->
        totalArrows += round.arrowsCount.toInt()
        totalEnds += round.endsCount.toInt()
        totalScoreSum += round.totalScore
        totalXs += round.xCount.toInt()
        totalTensAndXs += round.tenCount.toInt()
        if (round.totalScore.toInt() > bestTotal) bestTotal = round.totalScore.toInt()
        if (round.averageArrow > bestAvg) bestAvg = round.averageArrow

        round.parsedEnds.flatten().forEach { token ->
            val key = when (token.uppercase()) {
                "X" -> "X"
                "10" -> "10"
                "9" -> "9"
                "8" -> "8"
                "7" -> "7"
                "6", "5" -> "6-5"
                "4", "3", "2", "1" -> "4-1"
                else -> "M"
            }
            ringCounts[key] = (ringCounts[key] ?: 0) + 1
        }
        round.arrowHits.forEach { raw ->
            parseHitTriple(raw)?.let { hits.add(it) }
        }
    }

    val overallAvg = if (totalArrows == 0) 0.0 else totalScoreSum.toDouble() / totalArrows.toDouble()
    val recent = rounds.take(10).reversed().mapIndexed { idx, r ->
        "${r.distanceMeters}م#${idx + 1}" to r.averageArrow.toFloat()
    }

    return ArcheryStatsSummary(
        totalRounds = rounds.size,
        totalArrows = totalArrows,
        totalEnds = totalEnds,
        totalScoreSum = totalScoreSum,
        totalXs = totalXs,
        totalTensAndXs = totalTensAndXs,
        bestTotalScore = bestTotal,
        bestAverageArrow = bestAvg,
        overallAverageArrow = overallAvg,
        ringCounts = ringCounts,
        recentAverages = recent,
        allTargetHits = hits.takeLast(120)
    )
}
