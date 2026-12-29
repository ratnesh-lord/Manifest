package com.manifest.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

/* ---------- Entities ---------- */

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val areas: String = "",
    val idealLife: String = "",
    val practices: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "goals", indices = [Index("state")])
data class ManifestationGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val targetDay: Long? = null,
    val outcome: String = "",
    val why: String = "",
    val affirmations: String = "",
    val reflection: String = "",
    val state: String = "Active",
    val progress: Int = 0,
    val imageNames: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "goal_actions",
    foreignKeys = [ForeignKey(ManifestationGoal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")],
)
data class GoalAction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val title: String,
    val doneDay: Long? = null,
)

@Entity(
    tableName = "goal_events",
    foreignKeys = [ForeignKey(ManifestationGoal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")],
)
data class GoalEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val text: String,
    val at: Long = System.currentTimeMillis(),
)

@Entity(tableName = "vision_boards")
data class VisionBoard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val background: Int = 0,
    val backgroundImage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** x/y are the element centre and width its size, all as fractions of the board. */
@Entity(
    tableName = "vision_elements",
    foreignKeys = [ForeignKey(VisionBoard::class, ["id"], ["boardId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("boardId")],
)
data class VisionBoardElement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val boardId: Long,
    val type: String,
    val content: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val width: Float = 0.6f,
    val aspect: Float = 1f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val z: Int = 0,
    val color: Int = 0,
)

@Entity(tableName = "affirmations", indices = [Index("category")])
data class Affirmation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val category: String,
    val favorite: Boolean = false,
    val custom: Boolean = false,
)

@Entity(tableName = "playlists")
data class Playlist(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "affirmationId"],
    foreignKeys = [
        ForeignKey(Playlist::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Affirmation::class, ["id"], ["affirmationId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("affirmationId")],
)
data class PlaylistItem(val playlistId: Long, val affirmationId: Long)

@Entity(
    tableName = "journal_entries",
    foreignKeys = [ForeignKey(ManifestationGoal::class, ["id"], ["goalId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("day"), Index("goalId")],
)
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val title: String = "",
    val body: String = "",
    val mood: String = "",
    val goalId: Long? = null,
    val favorite: Boolean = false,
    val isPrivate: Boolean = false,
)

@Entity(tableName = "gratitude_entries")
data class GratitudeEntry(
    @PrimaryKey val day: Long,
    val first: String = "",
    val second: String = "",
    val third: String = "",
    val experiences: String = "",
    val achievements: String = "",
    val wins: String = "",
)

@Entity(tableName = "habits")
data class Habit(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val createdAt: Long = System.currentTimeMillis())

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("day")],
)
data class HabitLog(val habitId: Long, val day: Long)

@Entity(tableName = "daily_intentions")
data class DailyIntention(@PrimaryKey val day: Long, val text: String, val done: Boolean = false)

/** One 369 sheet per day. Written lines are kept as newline-separated text. */
@Entity(tableName = "practice_369")
data class Practice369(
    @PrimaryKey val day: Long,
    val text: String,
    val morning: Int = 0,
    val daytime: Int = 0,
    val evening: Int = 0,
    val morningTarget: Int = 3,
    val daytimeTarget: Int = 6,
    val eveningTarget: Int = 9,
    val written: String = "",
) {
    val complete get() = morning >= morningTarget && daytime >= daytimeTarget && evening >= eveningTarget
    val done get() = minOf(morning, morningTarget) + minOf(daytime, daytimeTarget) + minOf(evening, eveningTarget)
    val target get() = morningTarget + daytimeTarget + eveningTarget
}

/** Which practices happened on a day; drives the manifestation streak. */
@Entity(tableName = "daily_practice", primaryKeys = ["day", "type"])
data class DailyPractice(val day: Long, val type: String)

@Entity(tableName = "visualization_scripts")
data class VisualizationScript(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val script: String)

@Entity(tableName = "visualization_sessions", indices = [Index("startedAt")])
data class VisualizationSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val seconds: Int,
    val startedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notification_preferences")
data class NotificationPreference(
    @PrimaryKey val type: String,
    val enabled: Boolean,
    val minutes: Int,
    val weekday: Int = 0,
)

@Entity(tableName = "coach_messages")
data class CoachMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromUser: Boolean,
    val text: String,
    val at: Long = System.currentTimeMillis(),
)

/* ---------- DAOs ---------- */

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY createdAt DESC") fun goals(): Flow<List<ManifestationGoal>>
    @Query("SELECT * FROM goals WHERE id = :id") suspend fun get(id: Long): ManifestationGoal?
    @Insert suspend fun insert(goal: ManifestationGoal): Long
    @androidx.room.Update suspend fun update(goal: ManifestationGoal)
    @Delete suspend fun delete(goal: ManifestationGoal)
    @Query("SELECT * FROM goal_actions WHERE goalId = :goalId ORDER BY id") fun actions(goalId: Long): Flow<List<GoalAction>>
    @Upsert suspend fun upsertAction(action: GoalAction)
    @Delete suspend fun deleteAction(action: GoalAction)
    @Query("SELECT * FROM goal_events WHERE goalId = :goalId ORDER BY at DESC") fun events(goalId: Long): Flow<List<GoalEvent>>
    @Insert suspend fun addEvent(event: GoalEvent)
}

@Dao
interface VisionDao {
    @Query("SELECT * FROM vision_boards ORDER BY createdAt DESC") fun boards(): Flow<List<VisionBoard>>
    @Query("SELECT * FROM vision_boards WHERE id = :id") fun board(id: Long): Flow<VisionBoard?>
    @Insert suspend fun insertBoard(board: VisionBoard): Long
    @androidx.room.Update suspend fun updateBoard(board: VisionBoard)
    @Delete suspend fun deleteBoard(board: VisionBoard)
    @Query("SELECT * FROM vision_elements WHERE boardId = :boardId ORDER BY z, id") suspend fun elements(boardId: Long): List<VisionBoardElement>
    @Insert suspend fun insertElement(element: VisionBoardElement): Long
    @androidx.room.Update suspend fun updateElement(element: VisionBoardElement)
    @Delete suspend fun deleteElement(element: VisionBoardElement)
}

@Dao
interface AffirmationDao {
    @Query("SELECT * FROM affirmations ORDER BY category, id") fun all(): Flow<List<Affirmation>>
    @Query("SELECT COUNT(*) FROM affirmations") suspend fun count(): Int
    @Insert suspend fun insert(items: List<Affirmation>)
    @androidx.room.Update suspend fun update(item: Affirmation)
    @Delete suspend fun delete(item: Affirmation)
    @Query("SELECT * FROM playlists ORDER BY name") fun playlists(): Flow<List<Playlist>>
    @Query("SELECT * FROM playlist_items") fun playlistItems(): Flow<List<PlaylistItem>>
    @Insert suspend fun insertPlaylist(playlist: Playlist): Long
    @Delete suspend fun deletePlaylist(playlist: Playlist)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addItem(item: PlaylistItem)
    @Delete suspend fun removeItem(item: PlaylistItem)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries ORDER BY createdAt DESC") fun entries(): Flow<List<JournalEntry>>
    @Query("SELECT * FROM journal_entries WHERE id = :id") suspend fun get(id: Long): JournalEntry?
    @Upsert suspend fun upsert(entry: JournalEntry): Long
    @Delete suspend fun delete(entry: JournalEntry)
    @Query("SELECT * FROM gratitude_entries ORDER BY day DESC") fun gratitude(): Flow<List<GratitudeEntry>>
    @Upsert suspend fun upsertGratitude(entry: GratitudeEntry)
}

@Dao
interface PracticeDao {
    @Query("SELECT * FROM habits ORDER BY id") fun habits(): Flow<List<Habit>>
    @Insert suspend fun insertHabit(habit: Habit)
    @Delete suspend fun deleteHabit(habit: Habit)
    @Query("SELECT * FROM habit_logs") fun habitLogs(): Flow<List<HabitLog>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun logHabit(log: HabitLog)
    @Delete suspend fun unlogHabit(log: HabitLog)
    @Query("SELECT * FROM daily_intentions WHERE day = :day") fun intention(day: Long): Flow<DailyIntention?>
    @Upsert suspend fun upsertIntention(intention: DailyIntention)
    @Query("SELECT * FROM practice_369 ORDER BY day DESC") fun sheets(): Flow<List<Practice369>>
    @Upsert suspend fun upsertSheet(sheet: Practice369)
    @Query("SELECT * FROM daily_practice") fun practiceLog(): Flow<List<DailyPractice>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun logPractice(practice: DailyPractice)
    @Query("SELECT * FROM visualization_scripts ORDER BY id DESC") fun scripts(): Flow<List<VisualizationScript>>
    @Insert suspend fun insertScript(script: VisualizationScript)
    @Delete suspend fun deleteScript(script: VisualizationScript)
    @Query("SELECT * FROM visualization_sessions ORDER BY startedAt DESC") fun sessions(): Flow<List<VisualizationSession>>
    @Insert suspend fun insertSession(session: VisualizationSession)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1") fun profile(): Flow<UserProfile?>
    @Upsert suspend fun upsert(profile: UserProfile)
    @Query("SELECT * FROM notification_preferences") fun reminders(): Flow<List<NotificationPreference>>
    @Query("SELECT * FROM notification_preferences WHERE type = :type") suspend fun reminder(type: String): NotificationPreference?
    @Query("SELECT * FROM notification_preferences") suspend fun remindersNow(): List<NotificationPreference>
    @Upsert suspend fun upsertReminder(preference: NotificationPreference)
    @Query("SELECT * FROM coach_messages ORDER BY id") fun messages(): Flow<List<CoachMessage>>
    @Insert suspend fun insertMessage(message: CoachMessage)
    @Query("DELETE FROM coach_messages") suspend fun clearMessages()
}

@Database(
    entities = [
        UserProfile::class, ManifestationGoal::class, GoalAction::class, GoalEvent::class, VisionBoard::class,
        VisionBoardElement::class, Affirmation::class, Playlist::class, PlaylistItem::class, JournalEntry::class,
        GratitudeEntry::class, Habit::class, HabitLog::class, DailyIntention::class, Practice369::class,
        DailyPractice::class, VisualizationScript::class, VisualizationSession::class,
        NotificationPreference::class, CoachMessage::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class ManifestDb : RoomDatabase() {
    abstract fun goals(): GoalDao
    abstract fun vision(): VisionDao
    abstract fun affirmations(): AffirmationDao
    abstract fun journal(): JournalDao
    abstract fun practice(): PracticeDao
    abstract fun profile(): ProfileDao

    companion object {
        /** Schema is at version 1. Add each future Migration here; never use destructive fallback. */
        val MIGRATIONS = emptyArray<Migration>()

        /** Parent tables come before the tables that reference them (used by backup/restore). */
        val TABLES = listOf(
            "user_profile", "goals", "goal_actions", "goal_events", "vision_boards", "vision_elements",
            "affirmations", "playlists", "playlist_items", "journal_entries", "gratitude_entries", "habits",
            "habit_logs", "daily_intentions", "practice_369", "daily_practice", "visualization_scripts",
            "visualization_sessions", "notification_preferences", "coach_messages",
        )
    }
}
