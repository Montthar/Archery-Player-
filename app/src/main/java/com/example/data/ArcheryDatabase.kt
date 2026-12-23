package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bowType: String,
    val clubOrNote: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "rounds")
data class RoundEntity(
    @PrimaryKey val id: String,
    val playerId: String,
    val playerName: String,
    val title: String,
    val roundType: String,
    val distanceMeters: Long,
    val targetFace: String,
    val arrowsPerEnd: Long,
    val totalEnds: Long,
    val endsCount: Long,
    val arrowsCount: Long,
    val totalScore: Long,
    val xCount: Long,
    val tenCount: Long,
    val missCount: Long,
    val averageArrow: Double,
    val weather: String,
    val bowName: String,
    val notes: String,
    val endsScoresEncoded: String, // lines separated by '\n'
    val arrowHitsEncoded: String,  // entries separated by ';'
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "bows")
data class BowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bowType: String,
    val drawWeightLbs: Double,
    val drawLengthIn: Double,
    val arrowSpec: String,
    val braceHeight: String,
    val tillerNote: String,
    val notes: String,
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "sight_marks")
data class SightMarkEntity(
    @PrimaryKey val id: String,
    val bowId: String,
    val bowName: String,
    val distanceMeters: Long,
    val elevation: String,
    val windage: String,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface ArcheryDao {
    // Players
    @Query("SELECT * FROM players ORDER BY createdAtMillis ASC")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Query("UPDATE players SET name = :name, bowType = :bowType, clubOrNote = :clubOrNote, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updatePlayer(id: String, name: String, bowType: String, clubOrNote: String, updatedAt: Long)

    @Query("DELETE FROM players WHERE id = :id")
    suspend fun deletePlayer(id: String)

    // Rounds
    @Query("SELECT * FROM rounds ORDER BY createdAtMillis DESC")
    fun observeRounds(): Flow<List<RoundEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRound(round: RoundEntity)

    @Query("UPDATE rounds SET notes = :notes, weather = :weather, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateRoundNotes(id: String, notes: String, weather: String, updatedAt: Long)

    @Query("DELETE FROM rounds WHERE id = :id")
    suspend fun deleteRound(id: String)

    @Query("DELETE FROM rounds WHERE playerId = :playerId")
    suspend fun deleteRoundsForPlayer(playerId: String)

    // Bows
    @Query("SELECT * FROM bows ORDER BY createdAtMillis DESC")
    fun observeBows(): Flow<List<BowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBow(bow: BowEntity)

    @Query("UPDATE bows SET active = CASE WHEN id = :activeId THEN 1 ELSE 0 END, updatedAtMillis = :updatedAt")
    suspend fun setActiveBow(activeId: String, updatedAt: Long)

    @Query("DELETE FROM bows WHERE id = :id")
    suspend fun deleteBow(id: String)

    // Sight marks
    @Query("SELECT * FROM sight_marks ORDER BY distanceMeters ASC")
    fun observeSightMarks(): Flow<List<SightMarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSightMark(mark: SightMarkEntity)

    @Query("DELETE FROM sight_marks WHERE id = :id")
    suspend fun deleteSightMark(id: String)
}

@Database(
    entities = [
        PlayerEntity::class,
        RoundEntity::class,
        BowEntity::class,
        SightMarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ArcheryDatabase : RoomDatabase() {
    abstract fun archeryDao(): ArcheryDao

    companion object {
        @Volatile
        private var INSTANCE: ArcheryDatabase? = null

        fun getInstance(context: Context): ArcheryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArcheryDatabase::class.java,
                    "archery_player.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
