package com.manifest.app.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manifest.app.data.GratitudeEntry
import com.manifest.app.data.JournalEntry
import com.manifest.app.data.today
import com.manifest.app.domain.Catalog
import com.manifest.app.domain.RichText
import com.manifest.app.domain.Rules
import com.manifest.app.ui.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun styled(source: String): AnnotatedString = buildAnnotatedString {
    RichText.parse(source).forEach { span ->
        withStyle(
            SpanStyle(
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
            ),
        ) { append(span.text) }
    }
}

private fun stamp(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))

@Composable
fun JournalScreen(vm: AppViewModel, go: (String) -> Unit) {
    val entries by vm.journal.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var mood by rememberSaveable { mutableStateOf("") }
    var calendar by rememberSaveable { mutableStateOf(false) }
    var day by remember { mutableStateOf<Long?>(null) }
    val shown = entries.filter {
        (!favorites || it.favorite) && (mood.isEmpty() || it.mood == mood) && (!calendar || day == null || it.day == day) &&
            (query.isBlank() || it.title.contains(query, true) || (!it.isPrivate && it.body.contains(query, true)))
    }
    Screen("Journal", subtitle = "Write toward your future") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ go("entry/0") }) { Text("New entry") }
                OutlinedButton({ go("gratitude") }) { Text("Gratitude") }
            }
        }
        item {
            Field(query, { query = it }, "Search")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(favorites, { favorites = !favorites }, label = { Text("Favorites") })
                FilterChip(calendar, { calendar = !calendar; day = null }, label = { Text("Calendar") })
            }
            Chips(Catalog.moods, setOf(mood)) { mood = if (mood == it) "" else it }
        }
        if (calendar) item { MonthCalendar(entries.map { it.day }.toSet(), day) { day = it } }
        if (shown.isEmpty()) item { GlassCard { Text("No entries to show.") } }
        items(shown.size, key = { shown[it].id }) { i ->
            val e = shown[i]
            GlassCard(onClick = { go("entry/${e.id}") }) {
                Label(stamp(e.createdAt) + if (e.mood.isNotEmpty()) " · ${e.mood}" else "")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.title.ifBlank { "Untitled" }, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton({ vm.updateEntry(e.copy(favorite = !e.favorite)) }) {
                        Icon(if (e.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite")
                    }
                }
                if (e.isPrivate) Text("Private entry", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Text(styled(e.body), maxLines = 3)
            }
        }
    }
}

@Composable
fun EntryEditor(vm: AppViewModel, id: Long, back: () -> Unit) {
    val entries by vm.journal.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val existing = entries.firstOrNull { it.id == id }
    if (id != 0L && existing == null) return Loading()

    var title by rememberSaveable(id) { mutableStateOf(existing?.title.orEmpty()) }
    var body by rememberSaveable(id) { mutableStateOf(existing?.body.orEmpty()) }
    var mood by rememberSaveable(id) { mutableStateOf(existing?.mood.orEmpty()) }
    var goalId by rememberSaveable(id) { mutableStateOf(existing?.goalId ?: 0L) }
    var hidden by rememberSaveable(id) { mutableStateOf(existing?.isPrivate ?: false) }
    var preview by remember { mutableStateOf(false) }
    var guided by rememberSaveable { mutableStateOf(-1) }
    var answer by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val prompt = Rules.dailyPick(Catalog.journalPrompts, today()).orEmpty()

    Screen(if (id == 0L) "New entry" else "Entry", back, existing?.let { stamp(it.createdAt) }) {
        item {
            GlassCard {
                Label("Prompt")
                Text(prompt)
                Row {
                    TextButton({ body = if (body.isBlank()) "$prompt\n\n" else "$body\n\n$prompt\n" }) { Text("Use prompt") }
                    TextButton({ guided = if (guided < 0) 0 else -1 }) { Text(if (guided < 0) "Guided mode" else "Close guide") }
                }
            }
        }
        if (guided >= 0) item {
            GlassCard {
                Label("Step ${guided + 1} of ${Catalog.guidedSteps.size}")
                Text(Catalog.guidedSteps[guided])
                Field(answer, { answer = it }, "Your answer", lines = 3)
                Button({
                    if (answer.isNotBlank()) body = listOf(body, answer.trim()).filter { it.isNotBlank() }.joinToString("\n\n")
                    answer = ""
                    guided = if (guided + 1 < Catalog.guidedSteps.size) guided + 1 else -1
                }) { Text("Next") }
            }
        }
        if (id == 0L && body.isBlank()) item {
            Label("Templates")
            Chips(Catalog.journalTemplates.map { it.first }, emptySet()) { name ->
                title = name
                body = Catalog.journalTemplates.first { it.first == name }.second
            }
        }
        item {
            Field(title, { title = it }, "Title")
            Row {
                TextButton({ body += " **bold**" }) { Text("Bold") }
                TextButton({ body += " *italic*" }) { Text("Italic") }
                TextButton({ body += "\n- " }) { Text("Bullet") }
                TextButton({ preview = !preview }) { Text(if (preview) "Edit" else "Preview") }
            }
            if (preview) GlassCard { Text(styled(body)) } else Field(body, { body = it }, "Write as if it is already part of your life", lines = 10)
        }
        item { Label("Mood"); Chips(Catalog.moods, setOf(mood)) { mood = it } }
        if (goals.isNotEmpty()) item {
            Label("Linked goal")
            Column {
                goals.forEach { g -> FilterChip(goalId == g.id, { goalId = if (goalId == g.id) 0L else g.id }, label = { Text(g.title) }) }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(hidden, { hidden = it })
                Text("  Private (hide preview in lists)")
            }
            Button({
                val base = existing ?: JournalEntry(day = today())
                vm.saveEntry(base.copy(title = title.trim(), body = body, mood = mood, goalId = goalId.takeIf { it != 0L }, isPrivate = hidden))
                back()
            }, Modifier.fillMaxWidth(), enabled = title.isNotBlank() || body.isNotBlank()) { Text("Save entry") }
            if (existing != null) TextButton({ confirm = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm && existing != null) {
        ConfirmDialog("Delete entry?", "This cannot be undone.", "Delete", { confirm = false }) { back(); vm.deleteEntry(existing) }
    }
}

@Composable
fun GratitudeScreen(vm: AppViewModel, back: () -> Unit) {
    val all by vm.gratitude.collectAsStateWithLifecycle()
    var day by rememberSaveable { mutableStateOf(today()) }
    val saved = all.firstOrNull { it.day == day }
    val days = all.map { it.day }.toSet()
    // Re-keyed on the stored row, so fields refill when the day or saved data changes.
    var first by remember(day, saved) { mutableStateOf(saved?.first.orEmpty()) }
    var second by remember(day, saved) { mutableStateOf(saved?.second.orEmpty()) }
    var third by remember(day, saved) { mutableStateOf(saved?.third.orEmpty()) }
    var experiences by remember(day, saved) { mutableStateOf(saved?.experiences.orEmpty()) }
    var achievements by remember(day, saved) { mutableStateOf(saved?.achievements.orEmpty()) }
    var wins by remember(day, saved) { mutableStateOf(saved?.wins.orEmpty()) }

    val month = LocalDate.ofEpochDay(day).withDayOfMonth(1)
    val inMonth = all.filter { it.day >= month.toEpochDay() && it.day < month.plusMonths(1).toEpochDay() }

    Screen("Gratitude", back, "Streak: ${Rules.streak(days, today())} days") {
        item {
            Label(Rules.formatDay(day))
            Field(first, { first = it }, "I am grateful for…")
            Field(second, { second = it }, "And for…")
            Field(third, { third = it }, "And for…")
            Field(experiences, { experiences = it }, "Positive experiences", lines = 2)
            Field(achievements, { achievements = it }, "Personal achievements", lines = 2)
            Field(wins, { wins = it }, "Small daily wins", lines = 2)
            Button(
                { vm.saveGratitude(GratitudeEntry(day, first, second, third, experiences, achievements, wins)) },
                Modifier.fillMaxWidth().padding(top = 8.dp),
                enabled = listOf(first, second, third, experiences, achievements, wins).any { it.isNotBlank() },
            ) { Text(if (saved == null) "Save" else "Update") }
        }
        item { MonthCalendar(days, day) { day = it } }
        item {
            GlassCard {
                Label("Monthly reflection")
                Text("${inMonth.size} days of gratitude this month.")
                val wonAt = inMonth.flatMap { listOf(it.wins, it.achievements) }.filter { it.isNotBlank() }
                wonAt.take(8).forEach { Text("• $it") }
                Text("What pattern do you notice? What would you like more of next month?")
            }
        }
    }
}
