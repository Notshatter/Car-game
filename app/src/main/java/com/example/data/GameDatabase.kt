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

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val cash: Int = 45000,
    val xp: Int = 0,
    val level: Int = 1,
    val selectedCarId: String = "kuro_supra",
    val totalDistanceKm: Float = 0f,
    val totalDriftScore: Long = 0L,
    val bestSpeedKmh: Float = 0f,
    val lastDailyRewardDay: Long = 0L,
    val unlockedGaragesCsv: String = "garage_downtown",
    val discoveredPoisCsv: String = "",
    val completedEventsCsv: String = "",
    val graphicsPreset: String = GraphicsPreset.HIGH.name,
    val resolutionScale: Float = 0.95f,
    val textureQuality: Int = 2,
    val shadowQuality: Int = 2,
    val reflectionQuality: Int = 2,
    val antiAliasing: Boolean = true,
    val fpsLimit: Int = 60,
    val motionBlur: Boolean = true,
    val environmentDetail: Int = 2,
    val performanceMode: Boolean = false,
    val controlScheme: String = ControlScheme.BUTTONS.name,
    val controlSensitivity: Float = 0.72f,
    val buttonVerticalOffset: Float = 0f,
    val trafficDensity: Float = 0.70f,
    val cameraSensitivity: Float = 0.75f,
    val soundVolume: Float = 0.80f,
    val musicVolume: Float = 0.45f,
    val drivingAssist: Float = 0.55f,
    val autoDayNightCycle: Boolean = true,
    val timeOfDayHours: Float = 16.8f,
    val weather: String = WeatherType.CLEAR.name,
)

@Entity(tableName = "owned_cars")
data class OwnedCarEntity(
    @PrimaryKey val carId: String,
    val paintIndex: Int = 0,
    val rimStyle: String = RimStyle.MULTI_SPOKE.name,
    val spoilerStyle: String = SpoilerStyle.NONE.name,
    val bodyKitStyle: String = BodyKitStyle.STOCK.name,
    val engineLv: Int = 1,
    val turboLv: Int = 1,
    val brakeLv: Int = 1,
    val handlingLv: Int = 1,
)

@Entity(tableName = "leaderboard")
data class LeaderboardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventId: String,
    val racerName: String,
    val carName: String,
    val timeMs: Long,
    val driftScore: Int,
    val isPlayer: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
)

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM owned_cars")
    fun observeOwnedCars(): Flow<List<OwnedCarEntity>>

    @Query("SELECT * FROM owned_cars")
    suspend fun getOwnedCarsOnce(): List<OwnedCarEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCar(car: OwnedCarEntity)

    @Query("SELECT * FROM leaderboard ORDER BY timeMs ASC")
    fun observeLeaderboard(): Flow<List<LeaderboardEntity>>

    @Query("SELECT COUNT(*) FROM leaderboard")
    suspend fun getLeaderboardCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboardEntries(entries: List<LeaderboardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboardEntry(entry: LeaderboardEntity)
}

@Database(
    entities = [PlayerProfileEntity::class, OwnedCarEntity::class, LeaderboardEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "street_legends.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
