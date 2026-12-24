package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ArcheryRepository(private val dao: ArcheryDao) {

    fun observePlayers(): Flow<List<PlayerProfile>> =
        dao.observePlayers().map { rows ->
            rows.map {
                PlayerProfile(
                    id = it.id,
                    name = it.name,
                    bowType = it.bowType,
                    clubOrNote = it.clubOrNote,
                    description = it.description,
                    photoPath = it.photoPath,
                    isPinned = it.isPinned,
                    preferredDistance = it.preferredDistance,
                    preferredArrowsPerEnd = it.preferredArrowsPerEnd,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun savePlayer(
        name: String,
        bowType: BowType,
        clubOrNote: String,
        description: String = "",
        photoPath: String = "",
        isPinned: Boolean = false,
        preferredDistance: Int = 18,
        preferredArrowsPerEnd: Int = 6,
        existingId: String? = null
    ): Result<String> = try {
        val safeName = name.trim().take(60)
        require(safeName.isNotEmpty()) { "يرجى إدخال اسم اللاعب" }
        val safeNote = clubOrNote.trim().take(120)
        val safeDesc = description.trim().take(300)
        val safeDist = preferredDistance.coerceIn(1, 150)
        val safeArrows = preferredArrowsPerEnd.coerceIn(1, 12)
        val now = System.currentTimeMillis()
        if (existingId.isNullOrBlank()) {
            val newId = UUID.randomUUID().toString()
            dao.upsertPlayer(
                PlayerEntity(
                    id = newId,
                    name = safeName,
                    bowType = bowType.name,
                    clubOrNote = safeNote,
                    description = safeDesc,
                    photoPath = photoPath,
                    isPinned = isPinned,
                    preferredDistance = safeDist,
                    preferredArrowsPerEnd = safeArrows,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(newId)
        } else {
            dao.updatePlayerFull(
                id = existingId,
                name = safeName,
                bowType = bowType.name,
                clubOrNote = safeNote,
                description = safeDesc,
                photoPath = photoPath,
                isPinned = isPinned,
                preferredDistance = safeDist,
                preferredArrowsPerEnd = safeArrows,
                updatedAt = now
            )
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setPlayerPinned(playerId: String, isPinned: Boolean): Result<Unit> = try {
        dao.setPlayerPinned(playerId, isPinned, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deletePlayer(playerId: String): Result<Unit> = try {
        dao.deleteRoundsForPlayer(playerId)
        dao.deletePlayer(playerId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeRounds(): Flow<List<ArcheryRound>> =
        dao.observeRounds().map { rows ->
            rows.map {
                ArcheryRound(
                    id = it.id,
                    playerId = it.playerId,
                    playerName = it.playerName,
                    title = it.title,
                    roundType = it.roundType,
                    distanceMeters = it.distanceMeters,
                    targetFace = it.targetFace,
                    arrowsPerEnd = it.arrowsPerEnd,
                    totalEnds = it.totalEnds,
                    endsCount = it.endsCount,
                    arrowsCount = it.arrowsCount,
                    totalScore = it.totalScore,
                    xCount = it.xCount,
                    tenCount = it.tenCount,
                    missCount = it.missCount,
                    averageArrow = it.averageArrow,
                    weather = it.weather,
                    bowName = it.bowName,
                    notes = it.notes,
                    endsScores = if (it.endsScoresEncoded.isBlank()) emptyList() else it.endsScoresEncoded.split("\n"),
                    arrowHits = if (it.arrowHitsEncoded.isBlank()) emptyList() else it.arrowHitsEncoded.split(";"),
                    endNotes = decodeEndNotes(it.endNotesEncoded),
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun saveRound(session: ActiveSession): Result<Unit> = try {
        val endsToSave = session.allEndsForDisplay.take(36)
        val endsScores = endsToSave.joinToString("\n") { end -> end.joinToString(",") { it.token } }
        val arrowHits = endsToSave.flatten().mapNotNull { it.toHitStringOrNull() }.take(432).joinToString(";")
        val endNotesList = endsToSave.indices.map { idx -> session.endNotes[idx].orEmpty() }
        val now = System.currentTimeMillis()
        dao.upsertRound(
            RoundEntity(
                id = UUID.randomUUID().toString(),
                playerId = session.playerId.trim().take(128),
                playerName = session.playerName.trim().take(60),
                title = session.title.trim().ifBlank { session.roundType.labelAr }.take(80),
                roundType = session.roundType.name,
                distanceMeters = session.distanceMeters.toLong().coerceIn(1L, 150L),
                targetFace = session.targetFace.name,
                arrowsPerEnd = session.arrowsPerEnd.toLong().coerceIn(1L, 12L),
                totalEnds = session.totalEnds.toLong().coerceIn(1L, 36L),
                endsCount = endsToSave.size.toLong().coerceIn(0L, 36L),
                arrowsCount = session.totalArrowsRecorded.toLong().coerceIn(0L, 432L),
                totalScore = session.totalScore.toLong().coerceIn(0L, 4320L),
                xCount = session.xCount.toLong().coerceIn(0L, 432L),
                tenCount = session.tenPlusXCount.toLong().coerceIn(0L, 432L),
                missCount = session.missCount.toLong().coerceIn(0L, 432L),
                averageArrow = session.averageArrow.coerceIn(0.0, 10.0),
                weather = session.weather.name,
                bowName = session.bowName.trim().take(60),
                notes = session.notes.trim().take(300),
                endsScoresEncoded = endsScores,
                arrowHitsEncoded = arrowHits,
                endNotesEncoded = encodeEndNotes(endNotesList),
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateRoundNotes(
        roundId: String,
        notes: String,
        weather: WeatherCondition
    ): Result<Unit> = try {
        dao.updateRoundNotes(roundId, notes.trim().take(300), weather.name, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateRoundEnds(
        roundId: String,
        endsTokens: List<List<String>>
    ): Result<Unit> = try {
        val cleaned = endsTokens.map { end -> end.filter { it.isNotBlank() } }.filter { it.isNotEmpty() }
        val allTokens = cleaned.flatten()
        val totalScore = allTokens.sumOf { tokenToPoints(it).toLong() }
        val arrowsCount = allTokens.size.toLong()
        val xCount = allTokens.count { it.equals("X", ignoreCase = true) }.toLong()
        val tenCount = allTokens.count { it.equals("X", ignoreCase = true) || it == "10" }.toLong()
        val missCount = allTokens.count { it.equals("M", ignoreCase = true) }.toLong()
        val avg = if (arrowsCount > 0L) (totalScore.toDouble() / arrowsCount.toDouble()).coerceIn(0.0, 10.0) else 0.0
        val encoded = cleaned.joinToString("\n") { it.joinToString(",") }
        dao.updateRoundScores(
            id = roundId,
            endsCount = cleaned.size.toLong(),
            arrowsCount = arrowsCount,
            totalScore = totalScore,
            xCount = xCount,
            tenCount = tenCount,
            missCount = missCount,
            averageArrow = avg,
            endsScoresEncoded = encoded,
            updatedAt = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateRoundEndNotes(
        roundId: String,
        endNotes: List<String>
    ): Result<Unit> = try {
        dao.updateRoundEndNotes(roundId, encodeEndNotes(endNotes), System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteRound(roundId: String): Result<Unit> = try {
        dao.deleteRound(roundId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeBows(): Flow<List<BowProfile>> =
        dao.observeBows().map { rows ->
            rows.map {
                BowProfile(
                    id = it.id,
                    name = it.name,
                    bowType = it.bowType,
                    drawWeightLbs = it.drawWeightLbs,
                    drawLengthIn = it.drawLengthIn,
                    arrowSpec = it.arrowSpec,
                    braceHeight = it.braceHeight,
                    tillerNote = it.tillerNote,
                    notes = it.notes,
                    active = it.active,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun saveBow(bow: BowProfile, existingId: String? = null): Result<Unit> = try {
        val safeName = bow.name.trim().take(60)
        require(safeName.isNotEmpty()) { "يرجى إدخال اسم القوس" }
        val now = System.currentTimeMillis()
        val id = if (existingId.isNullOrBlank()) UUID.randomUUID().toString() else existingId
        dao.upsertBow(
            BowEntity(
                id = id,
                name = safeName,
                bowType = BowType.safeFrom(bow.bowType).name,
                drawWeightLbs = bow.drawWeightLbs.coerceIn(0.0, 120.0),
                drawLengthIn = bow.drawLengthIn.coerceIn(0.0, 40.0),
                arrowSpec = bow.arrowSpec.trim().take(80),
                braceHeight = bow.braceHeight.trim().take(30),
                tillerNote = bow.tillerNote.trim().take(100),
                notes = bow.notes.trim().take(250),
                active = bow.active,
                createdAtMillis = if (existingId.isNullOrBlank()) now else bow.createdAtMillis.takeIf { it > 0L } ?: now,
                updatedAtMillis = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setActiveBow(bowId: String): Result<Unit> = try {
        dao.setActiveBow(bowId, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteBow(bowId: String): Result<Unit> = try {
        dao.deleteBow(bowId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeSightMarks(): Flow<List<SightMark>> =
        dao.observeSightMarks().map { rows ->
            rows.map {
                SightMark(
                    id = it.id,
                    bowId = it.bowId,
                    bowName = it.bowName,
                    distanceMeters = it.distanceMeters,
                    elevation = it.elevation,
                    windage = it.windage,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun saveSightMark(mark: SightMark, existingId: String? = null): Result<Unit> = try {
        val safeElev = mark.elevation.trim().take(30)
        require(safeElev.isNotEmpty()) { "يرجى إدخال قراءة ارتفاع النيشان" }
        val now = System.currentTimeMillis()
        val id = if (existingId.isNullOrBlank()) UUID.randomUUID().toString() else existingId
        dao.upsertSightMark(
            SightMarkEntity(
                id = id,
                bowId = mark.bowId.trim().take(128),
                bowName = mark.bowName.trim().take(60),
                distanceMeters = mark.distanceMeters.coerceIn(1L, 150L),
                elevation = safeElev,
                windage = mark.windage.trim().take(30),
                notes = mark.notes.trim().take(150),
                createdAtMillis = if (existingId.isNullOrBlank()) now else mark.createdAtMillis.takeIf { it > 0L } ?: now,
                updatedAtMillis = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteSightMark(markId: String): Result<Unit> = try {
        dao.deleteSightMark(markId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
