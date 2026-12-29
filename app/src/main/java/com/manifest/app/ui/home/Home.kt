package com.manifest.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manifest.app.data.today
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.Rules
import com.manifest.app.ui.*
import java.time.LocalTime

@Composable
fun HomeScreen(vm: AppViewModel, go: (String) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val log by vm.practiceLog.collectAsStateWithLifecycle()
    val affirmations by vm.affirmations.collectAsStateWithLifecycle()
    val intention by vm.intention.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }

    val day = today()
    val streak = Rules.streak(log.map { it.day }.toSet(), day)
    val doneToday = log.filter { it.day == day }.map { it.type }.toSet()
    val daily = listOf("AFFIRMATION", "INTENTION", "369", "JOURNAL", "GRATITUDE", "VISUALIZATION")
    val done = daily.count { it in doneToday }
    val favorites = affirmations.filter { it.favorite }.ifEmpty { affirmations }
    val affirmation = Rules.dailyPick(favorites, day)
    val active = goals.filter { it.state == "Active" || it.state == "In progress" }

    Screen(Rules.greeting(LocalTime.now().hour, profile?.name.orEmpty()), subtitle = Rules.dailyMessage(day)) {
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ProgressRing(Rules.fraction(done, daily.size), "$done/${daily.size}")
                    Column {
                        Text("$streak", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                        Text(if (streak == 1) "day streak" else "days streak")
                        Text("Today's practice", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            GlassCard(onClick = { go("affirmations") }) {
                Label("Daily affirmation")
                Text(affirmation?.text ?: "Add your first affirmation", style = MaterialTheme.typography.headlineSmall)
            }
        }
        item {
            GlassCard(onClick = { editing = true }) {
                Label("Today's intention")
                Text(intention?.text ?: "Tap to set an intention", style = MaterialTheme.typography.titleMedium)
                intention?.let { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(i.done, { vm.setIntention(i.text, it) })
                        Text("Done")
                    }
                }
            }
        }
        item {
            GlassCard(onClick = { go("goals") }) {
                Label("Active goals")
                if (active.isEmpty()) Text("Name something you want to work toward.")
                active.take(3).forEach { g ->
                    Text(g.title)
                    LinearProgressIndicator(progress = { g.progress / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            GlassCard(onClick = { go("gratitude") }) {
                Label("Gratitude")
                Text("What is one small thing that made today easier?")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ go("visualize") }, Modifier.weight(1f)) { Text("Visualize") }
                OutlinedButton({ go("entry/0") }, Modifier.weight(1f)) { Text("Journal") }
            }
        }
    }
    if (editing) TextDialog("Today's intention", "Today I will…", intention?.text.orEmpty(), { editing = false }) {
        vm.setIntention(it, false)
    }
}

@Composable
fun CreateScreen(go: (String) -> Unit) {
    val items = listOf(
        Triple("AI coach", "Turn a wish into a plan", "coach"),
        Triple("Goals", "Define, act and track", "goals"),
        Triple("Affirmations", "Listen, save and build playlists", "affirmations"),
        Triple("369 practice", "Write your words with intention", "369"),
        Triple("Scripting", "Write from your desired future", "entry/0"),
        Triple("Gratitude", "Notice what is good", "gratitude"),
        Triple("Visualization", "Breathe and picture it", "visualize"),
        Triple("Habits", "Small actions, repeated", "habits"),
    )
    Screen("Create", subtitle = "Choose a practice") {
        items(items.size) { i ->
            val (title, text, route) = items[i]
            GlassCard(onClick = { go(route) }) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
