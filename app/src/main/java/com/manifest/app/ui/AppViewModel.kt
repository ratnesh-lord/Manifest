package com.manifest.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manifest.app.data.*
import com.manifest.app.domain.Catalog
import com.manifest.app.system.ReminderType
import com.manifest.app.system.Reminders
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * App-wide state for the simple list-and-save screens. Screens with their own working state
 * (vision editor, goal detail, coach) have dedicated view models.
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: ManifestDb,
    private val settingsRepo: SettingsRepository,
    private val backup: BackupRepository,
    private val seeder: Seeder,
    val images: ImageStore,
    private val scope: CoroutineScope,
) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val settings = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val profile = db.profile().profile().state(null)
    val goals = db.goals().goals().state(emptyList())
    val affirmations = db.affirmations().all().state(emptyList())
    val playlists = db.affirmations().playlists().state(emptyList())
    val playlistItems = db.affirmations().playlistItems().state(emptyList())
    val journal = db.journal().entries().state(emptyList())
    val gratitude = db.journal().gratitude().state(emptyList())
    val habits = db.practice().habits().state(emptyList())
    val habitLogs = db.practice().habitLogs().state(emptyList())
    val sheets = db.practice().sheets().state(emptyList())
    val practiceLog = db.practice().practiceLog().state(emptyList())
    val scripts = db.practice().scripts().state(emptyList())
    val sessions = db.practice().sessions().state(emptyList())
    val reminders = db.profile().reminders().state(emptyList())
    // Follows the date, so an app left open past midnight does not show yesterday's intention.
    val intention = flow { while (true) { emit(today()); delay(60_000) } }
        .distinctUntilChanged()
        .flatMapLatest { db.practice().intention(it) }
        .state(null)

    private fun write(block: suspend () -> Unit) { scope.launch { block() } }
    private suspend fun log(type: String) = db.practice().logPractice(DailyPractice(today(), type))

    fun finishOnboarding(profile: UserProfile, goalTitle: String, reminderMinutes: Int) = write {
        seeder.seed()
        db.profile().upsert(profile)
        if (goalTitle.isNotBlank()) {
            val id = db.goals().insert(ManifestationGoal(title = goalTitle.trim(), description = profile.idealLife, category = profile.areas.substringBefore(',')))
            db.goals().addEvent(GoalEvent(goalId = id, text = "Goal created"))
        }
        ReminderType.entries.forEach {
            // Only the morning reminder starts on; the rest are opt-in to avoid notification overload.
            val on = it == ReminderType.AFFIRMATION
            val preference = NotificationPreference(it.name, on, if (on) reminderMinutes else it.defaultMinutes, it.weekday)
            db.profile().upsertReminder(preference)
            Reminders.apply(context, preference)
        }
        settingsRepo.change { s -> s.copy(onboarded = true) }
    }

    fun saveProfile(profile: UserProfile) = write { db.profile().upsert(profile) }
    fun updateSettings(block: (Settings) -> Settings) = write { settingsRepo.change(block) }
    fun setReminder(preference: NotificationPreference) = write {
        db.profile().upsertReminder(preference)
        Reminders.apply(context, preference)
    }

    fun setIntention(text: String, done: Boolean) = write {
        db.practice().upsertIntention(DailyIntention(today(), text, done))
        if (done) log("INTENTION")
    }

    fun addAffirmation(text: String, category: String = Catalog.affirmationCategories.first()) = write {
        db.affirmations().insert(listOf(Affirmation(text = text, category = category, custom = true)))
    }
    fun updateAffirmation(item: Affirmation) = write { db.affirmations().update(item) }
    fun deleteAffirmation(item: Affirmation) = write { db.affirmations().delete(item) }
    fun listened() = write { log("AFFIRMATION") }
    fun addPlaylist(name: String) = write { db.affirmations().insertPlaylist(Playlist(name = name)) }
    fun deletePlaylist(playlist: Playlist) = write { db.affirmations().deletePlaylist(playlist) }
    fun togglePlaylistItem(item: PlaylistItem, present: Boolean) = write {
        if (present) db.affirmations().removeItem(item) else db.affirmations().addItem(item)
    }

    fun saveSheet(sheet: Practice369) = write {
        db.practice().upsertSheet(sheet)
        if (sheet.done > 0) log("369")
    }

    fun saveEntry(entry: JournalEntry) = write {
        db.journal().upsert(entry)
        log("JOURNAL")
    }
    fun updateEntry(entry: JournalEntry) = write { db.journal().upsert(entry) }
    fun deleteEntry(entry: JournalEntry) = write { db.journal().delete(entry) }
    fun saveGratitude(entry: GratitudeEntry) = write {
        db.journal().upsertGratitude(entry)
        log("GRATITUDE")
    }

    fun addHabit(title: String) = write { db.practice().insertHabit(Habit(title = title)) }
    fun deleteHabit(habit: Habit) = write { db.practice().deleteHabit(habit) }
    fun toggleHabit(habitId: Long, done: Boolean) = write {
        val entry = HabitLog(habitId, today())
        if (done) db.practice().unlogHabit(entry) else { db.practice().logHabit(entry); log("HABIT") }
    }

    fun addScript(title: String, script: String) = write { db.practice().insertScript(VisualizationScript(title = title, script = script)) }
    fun deleteScript(script: VisualizationScript) = write { db.practice().deleteScript(script) }
    fun recordSession(title: String, seconds: Int) = write {
        db.practice().insertSession(VisualizationSession(title = title, seconds = seconds))
        log("VISUALIZATION")
    }

    fun export(uri: Uri, done: (String) -> Unit) = viewModelScope.launch {
        done(runCatching { backup.export(uri) }.fold({ "Backup saved." }, { "Backup failed: ${it.message}" }))
    }

    fun restore(uri: Uri, done: (String) -> Unit) = viewModelScope.launch {
        val result = runCatching {
            backup.restore(uri)
            Reminders.cancelAll(context)
            db.profile().remindersNow().forEach { Reminders.apply(context, it) }
            val hasProfile = db.profile().profile().first() != null
            settingsRepo.change { it.copy(appBackground = "", onboarded = hasProfile) }
        }
        done(result.fold({ "Backup restored." }, { "Restore failed: ${it.message}" }))
    }

    fun deleteEverything() = write {
        Reminders.cancelAll(context)
        backup.wipe()
        settingsRepo.clear()
        seeder.seed()
    }
}
