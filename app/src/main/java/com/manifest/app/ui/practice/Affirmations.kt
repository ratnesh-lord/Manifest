package com.manifest.app.ui.practice

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manifest.app.data.Affirmation
import com.manifest.app.data.PlaylistItem
import com.manifest.app.domain.Catalog
import com.manifest.app.system.Ambient
import com.manifest.app.system.Speaker
import com.manifest.app.ui.*

@Composable
fun AffirmationsScreen(vm: AppViewModel, back: () -> Unit) {
    val all by vm.affirmations.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val items by vm.playlistItems.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("All") }
    var adding by remember { mutableStateOf(false) }
    var newList by remember { mutableStateOf(false) }
    var assigning by remember { mutableStateOf<Affirmation?>(null) }
    var queue by remember { mutableStateOf<List<String>>(emptyList()) }
    var index by remember { mutableStateOf(0) }
    var repeat by remember { mutableStateOf(false) }
    var spoken by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val speaker = remember { Speaker(context) { spoken++ } }
    val ambient = remember { Ambient() }

    fun stop() { queue = emptyList(); speaker.stop(); ambient.stop() }
    fun play(list: List<String>) {
        if (list.isEmpty()) return
        index = 0
        queue = list
        ambient.play(settings?.ambient ?: "Off")
        speaker.speak(list[0], settings?.speechRate ?: 0.9f)
    }

    // Advance when the voice finishes a line.
    LaunchedEffect(spoken) {
        if (spoken > 0 && queue.isNotEmpty()) {
            kotlinx.coroutines.delay(1500)
            if (queue.isEmpty()) return@LaunchedEffect
            val next = index + 1
            if (next < queue.size) index = next
            else if (repeat) index = 0
            else { vm.listened(); stop(); return@LaunchedEffect }
            speaker.speak(queue[index], settings?.speechRate ?: 0.9f)
        }
    }
    DisposableEffect(Unit) { onDispose { speaker.release(); ambient.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stop() }

    val listId = playlists.firstOrNull { "♪ ${it.name}" == filter }?.id
    val shown = when {
        listId != null -> all.filter { a -> items.any { it.playlistId == listId && it.affirmationId == a.id } }
        filter == "All" -> all
        filter == "Favorites" -> all.filter { it.favorite }
        else -> all.filter { it.category == filter }
    }

    Screen("Affirmations", back) {
        item {
            GlassCard {
                Label("Player")
                if (queue.isNotEmpty()) Text(queue.getOrElse(index) { "" }, style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ if (queue.isEmpty()) play(shown.map { it.text }) else stop() }) { Text(if (queue.isEmpty()) "Play list" else "Stop") }
                    FilterChip(repeat, { repeat = !repeat }, label = { Text("Repeat") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Routines: a short set from the categories that suit the time of day.
                    OutlinedButton({ play(all.filter { it.category in listOf("Confidence", "Discipline", "Success") }.map { it.text }) }) { Text("Morning") }
                    OutlinedButton({ play(all.filter { it.category in listOf("Inner peace", "Self-worth", "Abundance") }.map { it.text }) }) { Text("Evening") }
                }
                val rate = settings?.speechRate ?: 0.9f
                Text("Speed ${"%.1f".format(rate)}×")
                Slider(rate, { v -> vm.updateSettings { it.copy(speechRate = v) } }, valueRange = 0.5f..1.5f)
                Label("Background sound")
                Chips(Ambient.kinds, setOf(settings?.ambient ?: "Off")) { kind ->
                    vm.updateSettings { it.copy(ambient = kind) }
                    if (queue.isNotEmpty()) ambient.play(kind)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ adding = true }) { Text("Write my own") }
                OutlinedButton({ newList = true }) { Text("New playlist") }
            }
        }
        item {
            Chips(listOf("All", "Favorites") + playlists.map { "♪ ${it.name}" } + Catalog.affirmationCategories, setOf(filter)) { filter = it }
            playlists.firstOrNull { it.id == listId }?.let { p -> TextButton({ vm.deletePlaylist(p); filter = "All" }) { Text("Delete this playlist") } }
        }
        if (shown.isEmpty()) item { Text("No affirmations here yet.") }
        items(shown.size, key = { shown[it].id }) { i ->
            val a = shown[i]
            GlassCard {
                Label(a.category)
                Text(a.text, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ play(listOf(a.text)) }) { Icon(Icons.Default.PlayArrow, "Play") }
                    IconButton({ vm.updateAffirmation(a.copy(favorite = !a.favorite)) }) {
                        Icon(if (a.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (a.favorite) "Remove favorite" else "Add favorite")
                    }
                    IconButton({ assigning = a }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to playlist") }
                    if (a.custom) IconButton({ vm.deleteAffirmation(a) }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        }
    }

    if (adding) {
        val category = filter.takeIf { it in Catalog.affirmationCategories } ?: "Confidence"
        TextDialog("Your affirmation", "In your own words ($category)", onDismiss = { adding = false }) { vm.addAffirmation(it, category) }
    }
    if (newList) TextDialog("New playlist", "Name", onDismiss = { newList = false }) { vm.addPlaylist(it) }
    assigning?.let { a ->
        AlertDialog(
            onDismissRequest = { assigning = null },
            title = { Text("Playlists") },
            text = {
                Column {
                    if (playlists.isEmpty()) Text("Create a playlist first.")
                    playlists.forEach { p ->
                        val item = PlaylistItem(p.id, a.id)
                        val present = item in items
                        FilterChip(present, { vm.togglePlaylistItem(item, present) }, label = { Text(p.name) })
                    }
                }
            },
            confirmButton = { TextButton({ assigning = null }) { Text("Done") } },
        )
    }
}
