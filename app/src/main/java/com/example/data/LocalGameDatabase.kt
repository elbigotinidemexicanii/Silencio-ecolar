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
import kotlinx.coroutines.flow.map

@Entity(tableName = "game_settings")
data class GameSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val fpsCap: Int = 60,
    val graphicsQuality: String = GraphicsQuality.MEDIUM.name,
    val micEnabled: Boolean = true,
    val micSensitivity: Float = 0.62f,
    val lookSensitivity: Float = 0.72f,
    val atmosphereVolume: Float = 0.75f,
    val monsterVolume: Float = 0.85f,
    val voiceVolume: Float = 0.90f,
    val invertY: Boolean = false
)

@Entity(tableName = "game_progress")
data class GameProgressEntity(
    @PrimaryKey val id: Int = 1,
    val chapter1Completed: Boolean = false,
    val bestSurvivalSeconds: Int = 0,
    val totalEscapes: Int = 0,
    val totalScares: Int = 0,
    val hasSavedRun: Boolean = false,
    val savedX: Float = 4.2f,
    val savedZ: Float = 6.2f,
    val savedYaw: Float = 0f,
    val savedGameMinutes: Float = 14 * 60 + 30f,
    val savedHasKey: Boolean = false,
    val savedStage: String = ObjectiveStage.HIDE_AND_SURVIVE.name,
    val savedClueIds: String = ""
)

@Entity(tableName = "story_logs")
data class StoryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val speakerName: String,
    val content: String,
    val isTrap: Boolean,
    val timestampLabel: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface GameSettingsDao {
    @Query("SELECT * FROM game_settings WHERE id = 1")
    fun observeSettings(): Flow<GameSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GameSettingsEntity)
}

@Dao
interface GameProgressDao {
    @Query("SELECT * FROM game_progress WHERE id = 1")
    fun observeProgress(): Flow<GameProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GameProgressEntity)
}

@Dao
interface StoryLogDao {
    @Query("SELECT * FROM story_logs ORDER BY createdAt DESC LIMIT 60")
    fun observeLogs(): Flow<List<StoryLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: StoryLogEntity)

    @Query("DELETE FROM story_logs")
    suspend fun clearAll()
}

@Database(
    entities = [GameSettingsEntity::class, GameProgressEntity::class, StoryLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun settingsDao(): GameSettingsDao
    abstract fun progressDao(): GameProgressDao
    abstract fun storyLogDao(): StoryLogDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "silencio_escolar.db"
                ).build().also { instance = it }
            }
    }
}

class GameRepository(private val db: AppDatabase) {
    val settings: Flow<PlayerSettings> = db.settingsDao().observeSettings().map { entity ->
        if (entity == null) {
            PlayerSettings()
        } else {
            PlayerSettings(
                fpsCap = entity.fpsCap,
                graphicsQuality = GraphicsQuality.fromName(entity.graphicsQuality),
                micEnabled = entity.micEnabled,
                micSensitivity = entity.micSensitivity,
                lookSensitivity = entity.lookSensitivity,
                atmosphereVolume = entity.atmosphereVolume,
                monsterVolume = entity.monsterVolume,
                voiceVolume = entity.voiceVolume,
                invertY = entity.invertY
            )
        }
    }

    val progress: Flow<ChapterProgress> = db.progressDao().observeProgress().map { entity ->
        if (entity == null) {
            ChapterProgress()
        } else {
            ChapterProgress(
                chapter1Completed = entity.chapter1Completed,
                bestSurvivalSeconds = entity.bestSurvivalSeconds,
                totalEscapes = entity.totalEscapes,
                totalScares = entity.totalScares,
                hasSavedRun = entity.hasSavedRun,
                savedX = entity.savedX,
                savedZ = entity.savedZ,
                savedYaw = entity.savedYaw,
                savedGameMinutes = entity.savedGameMinutes,
                savedHasKey = entity.savedHasKey,
                savedStage = ObjectiveStage.entries.firstOrNull { it.name == entity.savedStage }
                    ?: ObjectiveStage.HIDE_AND_SURVIVE,
                savedClueIds = entity.savedClueIds
            )
        }
    }

    val storyLogs: Flow<List<StoryLogEntity>> = db.storyLogDao().observeLogs()

    suspend fun saveSettings(settings: PlayerSettings) {
        db.settingsDao().upsert(
            GameSettingsEntity(
                id = 1,
                fpsCap = settings.fpsCap,
                graphicsQuality = settings.graphicsQuality.name,
                micEnabled = settings.micEnabled,
                micSensitivity = settings.micSensitivity,
                lookSensitivity = settings.lookSensitivity,
                atmosphereVolume = settings.atmosphereVolume,
                monsterVolume = settings.monsterVolume,
                voiceVolume = settings.voiceVolume,
                invertY = settings.invertY
            )
        )
    }

    suspend fun saveProgress(progress: ChapterProgress) {
        db.progressDao().upsert(
            GameProgressEntity(
                id = 1,
                chapter1Completed = progress.chapter1Completed,
                bestSurvivalSeconds = progress.bestSurvivalSeconds,
                totalEscapes = progress.totalEscapes,
                totalScares = progress.totalScares,
                hasSavedRun = progress.hasSavedRun,
                savedX = progress.savedX,
                savedZ = progress.savedZ,
                savedYaw = progress.savedYaw,
                savedGameMinutes = progress.savedGameMinutes,
                savedHasKey = progress.savedHasKey,
                savedStage = progress.savedStage.name,
                savedClueIds = progress.savedClueIds
            )
        )
    }

    suspend fun addStoryLog(speaker: SpeakerRole, text: String, isTrap: Boolean, timestampLabel: String) {
        db.storyLogDao().insert(
            StoryLogEntity(
                speakerName = speaker.displayName,
                content = text,
                isTrap = isTrap,
                timestampLabel = timestampLabel
            )
        )
    }

    suspend fun clearLogs() {
        db.storyLogDao().clearAll()
    }
}
