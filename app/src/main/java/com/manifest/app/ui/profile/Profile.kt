package com.manifest.app.ui.profile

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manifest.app.data.DAILY_AI_LIMIT
import com.manifest.app.data.NotificationPreference
import com.manifest.app.data.UserProfile
import com.manifest.app.data.today
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.Rules
import com.manifest.app.system.ReminderType
import com.manifest.app.ui.*

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    var editName by remember { mutableStateOf(false) }
    var editUrl by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var timing by remember { mutableStateOf<NotificationPreference?>(null) }
    val context = LocalContext.current
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> uri?.let { vm.export(it, toast) } }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("Notifications are off. You can allow them in system settings.")
    }
    val s = settings ?: return
    val p = profile ?: UserProfile()

    Screen("Profile") {
        item {
            GlassCard(onClick = { editName = true }) {
                Label("You")
                Text(p.name.ifBlank { "Add your name" }, style = MaterialTheme.typography.headlineSmall)
                if (p.idealLife.isNotBlank()) Text(p.idealLife)
            }
        }
        item {
            GlassCard {
                Label("Manifestation preferences")
                val areas = p.areas.split(',').filter { it.isNotEmpty() }.toSet()
                Chips(Catalog.areas, areas) { vm.saveProfile(p.copy(areas = (if (it in areas) areas - it else areas + it).joinToString(","))) }
                val practices = p.practices.split(',').filter { it.isNotEmpty() }.toSet()
                Chips(Catalog.practices, practices) { vm.saveProfile(p.copy(practices = (if (it in practices) practices - it else practices + it).joinToString(","))) }
            }
        }
        item {
            GlassCard {
                Label("Theme")
                Chips(listOf("Dark", "Light", "System"), setOf(s.theme)) { theme -> vm.updateSettings { it.copy(theme = theme) } }
                if (s.appBackground.isNotEmpty()) TextButton({ vm.updateSettings { it.copy(appBackground = "") } }) { Text("Remove vision board background") }
            }
        }
        item {
            GlassCard {
                Label("Reminders")
                Text("Times are approximate; Android may delay them to save battery.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReminderType.entries.forEach { type ->
                    val pref = reminders.firstOrNull { it.type == type.name }
                        ?: NotificationPreference(type.name, false, type.defaultMinutes, type.weekday)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(type.title)
                            TextButton({ timing = pref }) { Text(Rules.formatTime(pref.minutes) + if (type.weekday != 0) " · Sundays" else "") }
                        }
                        Switch(pref.enabled, { on ->
                            if (on && Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                            vm.setReminder(pref.copy(enabled = on))
                        })
                    }
                }
            }
        }
        item {
            GlassCard {
                Label("AI preferences")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use online AI coach", Modifier.weight(1f))
                    Switch(s.remoteCoach, { on -> vm.updateSettings { it.copy(remoteCoach = on) } })
                }
                Text("When on, your coach messages and goal titles and progress are sent to the server below. Journal and gratitude entries are never sent.")
                TextButton({ editUrl = true }) { Text(s.coachUrl.ifEmpty { "Set server address (https)" }) }
                Text("Used today: ${if (s.coachDay == today()) s.coachCount else 0} / $DAILY_AI_LIMIT")
            }
        }
        item {
            GlassCard {
                Label("Privacy and data")
                Text("Your data stays in this app's private storage. There are no ads or analytics, and Android cloud backup is turned off. Exported backups are not encrypted, so store them safely.")
                OutlinedButton({ export.launch("manifest-backup.zip") }) { Text("Export backup") }
                OutlinedButton({ restorePicker.launch(arrayOf("application/zip")) }) { Text("Restore backup") }
                TextButton({ confirmDelete = true }) { Text("Delete all my data", color = MaterialTheme.colorScheme.error) }
            }
        }
        item {
            GlassCard {
                Label("About")
                Text("MANIFEST 1.0.0 — Think it. Feel it. Become it.")
                Text("A tool for reflection and motivation. It does not promise wealth, relationships, health or supernatural results, and is not medical, mental health or financial advice.")
            }
        }
    }

    if (editName) TextDialog("Your name", "Name", p.name, { editName = false }) { vm.saveProfile(p.copy(name = it)) }
    if (editUrl) TextDialog("Coach server", "https://…", s.coachUrl, { editUrl = false }) { url -> vm.updateSettings { it.copy(coachUrl = url) } }
    timing?.let { pref -> TimeDialog(pref.minutes, { timing = null }) { vm.setReminder(pref.copy(minutes = it)) } }
    restoreUri?.let { uri ->
        ConfirmDialog("Restore backup?", "This replaces everything currently in the app.", "Restore", { restoreUri = null }) { vm.restore(uri, toast) }
    }
    if (confirmDelete) {
        ConfirmDialog("Delete everything?", "All goals, boards, journals and photos in the app are removed. This cannot be undone.", "Delete", { confirmDelete = false }) {
            vm.deleteEverything()
        }
    }
}
