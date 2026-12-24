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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bowType: String,
    val clubOrNote: String,
    val description: String = "",
    val photoPath: String = "",
    val isPinned: Boolean = false,
    val preferredDistance: Int = 18,
    val preferredArrowsPerEnd: Int = 6,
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
    val endNotesEncoded: String = "", // entries separated by '\u001E'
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
    // Players (pinned first, then creation order)
    @Query("SELECT * FROM players ORDER BY isPinned DESC, createdAtMillis ASC")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Query(
        """UPDATE players SET
            name = :name,
            bowType = :bowType,
            clubOrNote = :clubOrNote,
            description = :description,
            photoPath = :photoPath,
            isPinned = :isPinned,
            preferredDistance = :preferredDistance,
            preferredArrowsPerEnd = :preferredArrowsPerEnd,
            updatedAtMillis = :updatedAt
        WHERE id = :id"""
    )
    suspend fun updatePlayerFull(
        id: String,
        name: String,
        bowType: String,
        clubOrNote: String,
        description: String,
        photoPath: String,
        isPinned: Boolean,
        preferredDistance: Int,
        preferredArrowsPerEnd: Int,
        updatedAt: Long
    )

    @Query("UPDATE players SET isPinned = :isPinned, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setPlayerPinned(id: String, isPinned: Boolean, updatedAt: Long)

    @Query("DELETE FROM players WHERE id = :id")
    suspend fun deletePlayer(id: String)

    // Rounds
    @Query("SELECT * FROM rounds ORDER BY createdAtMillis DESC")
    fun observeRounds(): Flow<List<RoundEntity>>

    @Query("SELECT * FROM rounds WHERE id = :id LIMIT 1")
    suspend fun getRoundById(id: String): RoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRound(round: RoundEntity)

    @Query("UPDATE rounds SET notes = :notes, weather = :weather, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateRoundNotes(id: String, notes: String, weather: String, updatedAt: Long)

    @Query(
        """UPDATE rounds SET
            endsCount = :endsCount,
            arrowsCount = :arrowsCount,
            totalScore = :totalScore,
            xCount = :xCount,
            tenCount = :tenCount,
            missCount = :missCount,
            averageArrow = :averageArrow,
            endsScoresEncoded = :endsScoresEncoded,
            updatedAtMillis = :updatedAt
        WHERE id = :id"""
    )
    suspend fun updateRoundScores(
        id: String,
        endsCount: Long,
        arrowsCount: Long,
        totalScore: Long,
        xCount: Long,
        tenCount: Long,
        missCount: Long,
        averageArrow: Double,
        endsScoresEncoded: String,
        updatedAt: Long
    )

    @Query("UPDATE rounds SET endNotesEncoded = :endNotesEncoded, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateRoundEndNotes(id: String, endNotesEncoded: String, updatedAt: Long)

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
    version = 3,
    exportSchema = false
)
abstract class ArcheryDatabase : RoomDatabase() {
    abstract fun archeryDao(): ArcheryDao

    companion object {
        @Volatile
        private var INSTANCE: ArcheryDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE players ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE players ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE players ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE players ADD COLUMN preferredDistance INTEGER NOT NULL DEFAULT 18")
                db.execSQL("ALTER TABLE players ADD COLUMN preferredArrowsPerEnd INTEGER NOT NULL DEFAULT 6")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rounds ADD COLUMN endNotesEncoded TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): ArcheryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArcheryDatabase::class.java,
                    "archery_player.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
