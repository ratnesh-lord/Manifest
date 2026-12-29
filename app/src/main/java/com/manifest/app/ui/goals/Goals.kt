package com.manifest.app.ui.goals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.manifest.app.data.*
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.Rules
import com.manifest.app.ui.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class GoalViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val db: ManifestDb,
    private val images: ImageStore,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val id: Long = checkNotNull(handle["id"])
    val draft = MutableStateFlow<ManifestationGoal?>(null)
    private var saved: ManifestationGoal? = null
    val actions = db.goals().actions(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val events = db.goals().events(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init { viewModelScope.launch { saved = db.goals().get(id); draft.value = saved } }

    fun file(name: String) = images.file(name)
    fun edit(goal: ManifestationGoal) { draft.value = goal }

    fun save() {
        val goal = draft.value ?: return
        val old = saved ?: return
        if (goal == old || goal.title.isBlank()) return
        saved = goal
        appScope.launch {
            db.goals().update(goal)
            if (goal.state != old.state) db.goals().addEvent(GoalEvent(goalId = id, text = "Marked ${goal.state}"))
            if (goal.progress != old.progress) db.goals().addEvent(GoalEvent(goalId = id, text = "Progress ${goal.progress}%"))
            if (goal.reflection != old.reflection) db.goals().addEvent(GoalEvent(goalId = id, text = "Reflection updated"))
        }
    }

    fun addAction(title: String) = viewModelScope.launch { db.goals().upsertAction(GoalAction(goalId = id, title = title)) }
    fun removeAction(action: GoalAction) = viewModelScope.launch { db.goals().deleteAction(action) }
    fun toggle(action: GoalAction) = viewModelScope.launch {
        val done = action.doneDay == today()
        db.goals().upsertAction(action.copy(doneDay = if (done) null else today()))
        if (!done) {
            db.goals().addEvent(GoalEvent(goalId = id, text = "Done: ${action.title}"))
            db.practice().logPractice(DailyPractice(today(), "ACTION"))
        }
    }

    fun addImage(uri: android.net.Uri) = viewModelScope.launch {
        val stored = images.import(uri) ?: return@launch
        draft.value?.let { edit(it.copy(imageNames = (it.imageNames.lines() + stored.first).filter(String::isNotBlank).joinToString("\n"))) }
        save()
    }

    fun delete(then: () -> Unit) = viewModelScope.launch {
        val goal = saved ?: return@launch
        saved = null
        db.goals().delete(goal)
        then()
    }

    override fun onCleared() = save()
}

@Composable
fun GoalsScreen(vm: AppViewModel, go: (String) -> Unit, back: () -> Unit, creator: GoalCreator = hiltViewModel()) {
    val goals by vm.goals.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("All") }
    var adding by remember { mutableStateOf(false) }
    val shown = goals.filter { filter == "All" || it.state == filter }
    Screen("Goals", back) {
        item { Button({ adding = true }, Modifier.fillMaxWidth()) { Text("New goal") } }
        item { Chips(listOf("All") + Catalog.goalStates, setOf(filter)) { filter = it } }
        if (shown.isEmpty()) item { GlassCard { Text("Nothing here yet.") } }
        items(shown.size, key = { shown[it].id }) { i ->
            val g = shown[i]
            GlassCard(onClick = { go("goal/${g.id}") }) {
                Label("${g.state} · ${g.category}")
                Text(g.title, style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(progress = { g.progress / 100f }, modifier = Modifier.fillMaxWidth())
                g.targetDay?.let { Text("Target ${Rules.formatDay(it)}") }
            }
        }
    }
    if (adding) TextDialog("New goal", "What do you want?", onDismiss = { adding = false }) { title ->
        creator.create(title) { go("goal/$it") }
    }
}

@HiltViewModel
class GoalCreator @Inject constructor(private val db: ManifestDb) : ViewModel() {
    fun create(title: String, open: (Long) -> Unit) = viewModelScope.launch {
        val id = db.goals().insert(ManifestationGoal(title = title, category = Catalog.areas.first()))
        db.goals().addEvent(GoalEvent(goalId = id, text = "Goal created"))
        open(id)
    }
}

@Composable
fun GoalDetail(back: () -> Unit, vm: GoalViewModel = hiltViewModel()) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    val actions by vm.actions.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    var addingAction by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.addImage(it) } }
    val g = draft ?: return Loading()

    Screen("Your goal", back, "Changes save when you tap Save or leave") {
        item {
            Field(g.title, { vm.edit(g.copy(title = it)) }, "Title")
            Field(g.description, { vm.edit(g.copy(description = it)) }, "Description", lines = 3)
            Field(g.outcome, { vm.edit(g.copy(outcome = it)) }, "Desired outcome", lines = 2)
            Field(g.why, { vm.edit(g.copy(why = it)) }, "Why this matters", lines = 2)
            Field(g.affirmations, { vm.edit(g.copy(affirmations = it)) }, "Personal affirmations", lines = 2)
        }
        item { Label("Category"); Chips(Catalog.areas, setOf(g.category)) { vm.edit(g.copy(category = it)) } }
        item { Label("State"); Chips(Catalog.goalStates, setOf(g.state)) { vm.edit(g.copy(state = it)) } }
        item {
            Label("Progress ${g.progress}%")
            Slider(g.progress.toFloat(), { vm.edit(g.copy(progress = it.toInt())) }, valueRange = 0f..100f, onValueChangeFinished = { vm.save() })
            OutlinedButton({ pickingDate = true }) { Text(g.targetDay?.let { "Target ${Rules.formatDay(it)}" } ?: "Set target date") }
        }
        item {
            GlassCard {
                Label("Daily actions")
                actions.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(a.doneDay == today(), { vm.toggle(a) })
                        Text(a.title, Modifier.weight(1f))
                        IconButton({ vm.removeAction(a) }) { Icon(Icons.Default.Delete, "Remove ${a.title}") }
                    }
                }
                TextButton({ addingAction = true }) { Text("Add action") }
            }
        }
        item {
            val names = g.imageNames.lines().filter { it.isNotBlank() }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(names.size) { AsyncImage(vm.file(names[it]), "Goal image", Modifier.size(120.dp), contentScale = ContentScale.Crop) }
            }
            TextButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Add image") }
        }
        item {
            Field(g.reflection, { vm.edit(g.copy(reflection = it)) }, "Reflection notes", lines = 3)
            Button({ vm.save() }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Save") }
        }
        item {
            GlassCard {
                Label("Your journey")
                events.forEach {
                    val day = Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                    Text("${Rules.formatDay(day)} · ${it.text}")
                }
            }
        }
        item { TextButton({ confirmDelete = true }) { Text("Delete goal", color = MaterialTheme.colorScheme.error) } }
    }

    if (addingAction) TextDialog("Daily action", "A small step", onDismiss = { addingAction = false }) { vm.addAction(it) }
    if (confirmDelete) ConfirmDialog("Delete goal?", "Its actions and history are removed too.", "Delete", { confirmDelete = false }) { vm.delete(back) }
    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = g.targetDay?.let { it * 86_400_000L })
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton({
                    vm.edit(g.copy(targetDay = state.selectedDateMillis?.let { it / 86_400_000L }))
                    vm.save()
                    pickingDate = false
                }) { Text("Set") }
            },
        ) { DatePicker(state) }
    }
}
