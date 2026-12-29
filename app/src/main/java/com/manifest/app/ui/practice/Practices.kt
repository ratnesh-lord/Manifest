package com.manifest.app.ui.practice

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manifest.app.data.Practice369
import com.manifest.app.data.today
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.Rules
import com.manifest.app.system.Ambient
import com.manifest.app.system.Speaker
import com.manifest.app.ui.*
import com.manifest.app.ui.theme.Lavender
import com.manifest.app.ui.theme.Royal
import kotlinx.coroutines.delay

@Composable
fun Method369Screen(vm: AppViewModel, back: () -> Unit) {
    val sheets by vm.sheets.collectAsStateWithLifecycle()
    val affirmations by vm.affirmations.collectAsStateWithLifecycle()
    val day = today()
    val sheet = sheets.firstOrNull { it.day == day }
    var line by rememberSaveable { mutableStateOf("") }
    var choosing by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Long?>(null) }

    // A new day starts from the most recent sheet's words and targets.
    val template = sheet ?: sheets.firstOrNull()?.let {
        Practice369(day, it.text, morningTarget = it.morningTarget, daytimeTarget = it.daytimeTarget, eveningTarget = it.eveningTarget)
    }

    fun choose(text: String) {
        vm.saveSheet(template?.copy(day = day, text = text) ?: Practice369(day, text))
    }

    val complete = sheets.filter { it.complete }.map { it.day }.toSet()

    Screen("369 practice", back, "Streak: ${Rules.streak(complete, day)} days") {
        item {
            GlassCard {
                Label("Your words")
                Text(template?.text ?: "Choose or write an affirmation", style = MaterialTheme.typography.headlineSmall)
                Row {
                    TextButton({ choosing = true }) { Text("Choose") }
                    TextButton({ custom = true }) { Text("Write new") }
                }
            }
        }
        if (template != null) {
            item {
                GlassCard {
                    ProgressRing(Rules.fraction(template.done, template.target), "${template.done}/${template.target}", Modifier.align(Alignment.CenterHorizontally))
                    listOf(
                        Triple("Morning", template.morning, template.morningTarget),
                        Triple("Daytime", template.daytime, template.daytimeTarget),
                        Triple("Evening", template.evening, template.eveningTarget),
                    ).forEachIndexed { slot, (name, done, target) ->
                        Text("$name  $done / $target")
                        LinearProgressIndicator(progress = { Rules.fraction(done, target) }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            fun retarget(delta: Int) {
                                val t = (target + delta).coerceIn(1, 30)
                                vm.saveSheet(
                                    when (slot) {
                                        0 -> template.copy(morningTarget = t)
                                        1 -> template.copy(daytimeTarget = t)
                                        else -> template.copy(eveningTarget = t)
                                    },
                                )
                            }
                            TextButton({ retarget(-1) }) { Text("Fewer") }
                            TextButton({ retarget(1) }) { Text("More") }
                            Spacer(Modifier.weight(1f))
                            Button({
                                val written = listOf(template.written, line.trim()).filter { it.isNotEmpty() }.joinToString("\n")
                                val next = when (slot) {
                                    0 -> template.copy(morning = done + 1, written = written)
                                    1 -> template.copy(daytime = done + 1, written = written)
                                    else -> template.copy(evening = done + 1, written = written)
                                }
                                vm.saveSheet(next)
                                line = ""
                            }, enabled = line.isNotBlank() && done < target) { Text("Add line") }
                        }
                    }
                    Field(line, { line = it }, "Write your affirmation here", lines = 2)
                    Text("Write the line, then tap Add line for the part of day you are in.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { MonthCalendar(complete, selected) { selected = it } }
        sheets.firstOrNull { it.day == selected }?.let { old ->
            item {
                GlassCard {
                    Label("${Rules.formatDay(old.day)} · ${old.done}/${old.target}")
                    Text(old.written.ifEmpty { "No lines written." })
                }
            }
        }
    }
    if (custom) TextDialog("369 affirmation", "I…", onDismiss = { custom = false }) { choose(it) }
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Choose") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(affirmations.size) { i -> TextButton({ choose(affirmations[i].text); choosing = false }) { Text(affirmations[i].text) } }
                }
            },
            confirmButton = { TextButton({ choosing = false }) { Text("Close") } },
        )
    }
}

@Composable
fun HabitsScreen(vm: AppViewModel, back: () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val logs by vm.habitLogs.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val day = today()
    Screen("Habits", back, "Mindset helps; action moves things") {
        item { Button({ adding = true }, Modifier.fillMaxWidth()) { Text("Add habit") } }
        items(habits.size, key = { habits[it].id }) { i ->
            val habit = habits[i]
            val days = logs.filter { it.habitId == habit.id }.map { it.day }.toSet()
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(day in days, { vm.toggleHabit(habit.id, day in days) })
                    Text(habit.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton({ vm.deleteHabit(habit) }) { Icon(Icons.Default.Delete, "Delete ${habit.title}") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (6 downTo 0).forEach { ago ->
                        Box(Modifier.size(20.dp).background(if (day - ago in days) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
                    }
                }
                Text("${(0..6).count { day - it in days }} of the last 7 days · streak ${Rules.streak(days, day)}")
            }
        }
    }
    if (adding) TextDialog("New habit", "For example: walk 10 minutes", onDismiss = { adding = false }) { vm.addHabit(it) }
}

private data class Running(val title: String, val steps: List<String>)

@Composable
fun VisualizeScreen(vm: AppViewModel, back: () -> Unit) {
    val scripts by vm.scripts.collectAsStateWithLifecycle()
    val history by vm.sessions.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableStateOf(5) }
    var running by remember { mutableStateOf<Running?>(null) }
    var creating by remember { mutableStateOf(false) }

    val session = running
    if (session != null) {
        Player(session, minutes * 60, settings?.speechRate ?: 0.9f, settings?.ambient ?: "Off") { seconds ->
            if (seconds >= 30) vm.recordSession(session.title, seconds)
            running = null
        }
        return
    }

    Screen("Visualize", back) {
        item {
            Label("Length: $minutes minutes")
            Slider(minutes.toFloat(), { minutes = it.toInt() }, valueRange = 1f..20f)
            Label("Background sound")
            Chips(Ambient.kinds, setOf(settings?.ambient ?: "Off")) { kind -> vm.updateSettings { it.copy(ambient = kind) } }
        }
        items(Catalog.visualizations.size) { i ->
            val (title, steps) = Catalog.visualizations[i]
            GlassCard(onClick = { running = Running(title, steps) }) { Text(title, style = MaterialTheme.typography.titleLarge) }
        }
        item { OutlinedButton({ creating = true }) { Text("Create my own session") } }
        items(scripts.size) { i ->
            val s = scripts[i]
            GlassCard(onClick = { running = Running(s.title, s.script.lines().filter { it.isNotBlank() }) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton({ vm.deleteScript(s) }) { Icon(Icons.Default.Delete, "Delete ${s.title}") }
                }
            }
        }
        if (history.isNotEmpty()) item {
            GlassCard {
                Label("Recent sessions")
                history.take(10).forEach { Text("${it.title} · ${it.seconds / 60}m ${it.seconds % 60}s") }
            }
        }
    }
    if (creating) {
        var title by remember { mutableStateOf("") }
        var script by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Your session") },
            text = { Column { Field(title, { title = it }, "Title"); Field(script, { script = it }, "One step per line", lines = 5) } },
            confirmButton = {
                TextButton({ vm.addScript(title.trim(), script.trim()); creating = false }, enabled = title.isNotBlank() && script.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton({ creating = false }) { Text("Cancel") } },
        )
    }
}

/** Steps are spread evenly over the chosen duration while a circle paces the breath. */
@Composable
private fun Player(session: Running, total: Int, rate: Float, sound: String, onEnd: (Int) -> Unit) {
    var elapsed by remember { mutableStateOf(0) }
    var voice by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    val ambient = remember { Ambient() }
    val view = LocalView.current
    val step = (elapsed * session.steps.size / total).coerceIn(0, session.steps.lastIndex)

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; speaker.release(); ambient.stop() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { paused = true }
    LaunchedEffect(paused) {
        if (paused) { ambient.stop(); speaker.stop(); return@LaunchedEffect }
        ambient.play(sound)
        while (elapsed < total) { delay(1000); elapsed++ }
        onEnd(elapsed)
    }
    LaunchedEffect(step, voice, paused) {
        if (voice && !paused) speaker.speak(session.steps[step], rate) else speaker.stop()
    }
    androidx.activity.compose.BackHandler { onEnd(elapsed) }

    val breath by rememberInfiniteTransition(label = "breath").animateFloat(
        0.6f, 1f, infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scale",
    )
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(session.title, style = MaterialTheme.typography.headlineMedium)
        Box(Modifier.size(240.dp).scale(breath).background(Brush.radialGradient(listOf(Lavender, Royal, Color.Transparent)), CircleShape))
        Text(session.steps[step], style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val left = total - elapsed
            Text("%d:%02d".format(left / 60, left % 60))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ paused = !paused }) { Text(if (paused) "Resume" else "Pause") }
                OutlinedButton({ voice = !voice }) { Text(if (voice) "Text only" else "Voice on") }
                TextButton({ onEnd(elapsed) }) { Text("Finish") }
            }
        }
    }
}
