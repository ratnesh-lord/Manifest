package com.manifest.app.ui.coach

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.manifest.app.data.*
import com.manifest.app.domain.GoalSummary
import com.manifest.app.domain.LocalCoach
import com.manifest.app.ui.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CoachViewModel @Inject constructor(private val db: ManifestDb, private val coach: CoachService) : ViewModel() {
    val messages = db.profile().messages().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loading = MutableStateFlow(false)
    val notice = MutableStateFlow<String?>(null)

    fun send(text: String) {
        if (loading.value || text.isBlank()) return
        loading.value = true
        viewModelScope.launch {
            try {
                val history = db.profile().messages().first()
                val goals = db.goals().goals().first().map { GoalSummary(it.title, it.progress, it.state) }
                db.profile().insertMessage(CoachMessage(fromUser = true, text = text.trim()))
                val reply = coach.reply(history, text.trim(), goals)
                db.profile().insertMessage(CoachMessage(fromUser = false, text = reply.text))
                notice.value = reply.notice
            } finally {
                loading.value = false
            }
        }
    }

    fun clear() = viewModelScope.launch { db.profile().clearMessages() }

    fun makeGoal(text: String) = viewModelScope.launch {
        val id = db.goals().insert(ManifestationGoal(title = text.take(80), description = text))
        db.goals().addEvent(GoalEvent(goalId = id, text = "Created from coach"))
        notice.value = "Saved to Goals."
    }

    fun saveAffirmations(lines: List<String>) = viewModelScope.launch {
        db.affirmations().insert(lines.map { Affirmation(text = it, category = "Confidence", custom = true) })
        notice.value = "Saved to Affirmations."
    }
}

@Composable
fun CoachScreen(back: () -> Unit, vm: CoachViewModel = hiltViewModel()) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }

    Screen("Coach", back, "Reflection support, not therapy or financial advice") {
        if (messages.isEmpty()) item {
            GlassCard {
                Text("Tell me something you want. For example: \"I want to become financially independent.\"")
            }
        }
        items(messages.size, key = { messages[it].id }) { i ->
            val m = messages[i]
            GlassCard {
                Label(if (m.fromUser) "You" else "Coach")
                Text(m.text)
                if (m.fromUser) TextButton({ vm.makeGoal(m.text) }) { Text("Make this a goal") }
                val lines = if (m.fromUser) emptyList() else LocalCoach.affirmationsIn(m.text)
                if (lines.isNotEmpty()) TextButton({ vm.saveAffirmations(lines) }) { Text("Save affirmations") }
            }
        }
        item {
            if (loading) Loading()
            notice?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
            Chips(listOf("Review my progress", "Weekly reflection", "Help with self-doubt"), emptySet()) { vm.send(it) }
            Field(text, { text = it }, "Your message", lines = 2)
            Button({ vm.send(text); text = "" }, Modifier.fillMaxWidth(), enabled = !loading && text.isNotBlank()) { Text("Send") }
            if (messages.isNotEmpty()) TextButton({ vm.clear() }) { Text("Clear conversation") }
        }
    }
}
