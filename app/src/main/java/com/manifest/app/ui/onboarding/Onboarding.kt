package com.manifest.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.manifest.app.data.UserProfile
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.Rules
import com.manifest.app.ui.*

@Composable
fun Onboarding(vm: AppViewModel) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var areas by rememberSaveable { mutableStateOf("") }
    var ideal by rememberSaveable { mutableStateOf("") }
    var practices by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf(8 * 60) }
    var picking by remember { mutableStateOf(false) }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun toggle(current: String, item: String): String {
        val set = current.split('|').filter { it.isNotEmpty() }.toMutableSet()
        if (!set.add(item)) set.remove(item)
        return set.joinToString("|")
    }

    BackHandler(step > 0) { step-- }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        LinearProgressIndicator(progress = { (step + 1) / 6f }, modifier = Modifier.fillMaxWidth())
        Crossfade(step, Modifier.weight(1f), label = "step") { current ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val title = MaterialTheme.typography.headlineMedium
                when (current) {
                    0 -> {
                        Text("MANIFEST", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                        Text("Think it. Feel it. Become it.", style = title)
                        Text("A private space to picture what you want, practise how you want to be, and take real steps toward it. Thoughts alone do not guarantee results; what you do matters.")
                        Field(name, { name = it }, "What should we call you?")
                    }
                    1 -> {
                        Text("What would you like to grow?", style = title)
                        Chips(Catalog.areas, areas.split('|').toSet()) { areas = toggle(areas, it) }
                    }
                    2 -> {
                        Text("Describe your ideal life", style = title)
                        Field(ideal, { ideal = it }, "An ordinary day, a few years from now", lines = 6)
                        Field(goal, { goal = it }, "One goal to start with (optional)")
                    }
                    3 -> {
                        Text("Which practices appeal to you?", style = title)
                        Chips(Catalog.practices, practices.split('|').toSet()) { practices = toggle(practices, it) }
                    }
                    4 -> {
                        Text("When should we remind you?", style = title)
                        Text("One gentle reminder a day. You can add others later.")
                        OutlinedButton({ picking = true }) { Text(Rules.formatTime(minutes)) }
                        if (Build.VERSION.SDK_INT >= 33) {
                            TextButton({ notify.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
                        }
                    }
                    else -> {
                        Text("Your space is ready", style = title)
                        GlassCard {
                            Label("Focus")
                            Text(areas.split('|').filter { it.isNotEmpty() }.joinToString("\n").ifEmpty { "Open exploration" })
                            Label("Practices")
                            Text(practices.replace("|", ", ").ifEmpty { "Try them all" })
                            Label("Reminder")
                            Text(Rules.formatTime(minutes))
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                if (step < 5) step++
                else vm.finishOnboarding(
                    UserProfile(name = name.trim(), areas = areas.replace('|', ','), idealLife = ideal.trim(), practices = practices.replace('|', ',')),
                    goal, minutes,
                )
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (step == 0) "Begin" else if (step < 5) "Continue" else "Create my dashboard") }
        if (step > 0) TextButton({ step-- }) { Text("Back") }
    }
    if (picking) TimeDialog(minutes, { picking = false }) { minutes = it }
}
