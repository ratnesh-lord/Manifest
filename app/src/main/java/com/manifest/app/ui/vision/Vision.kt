package com.manifest.app.ui.vision

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.manifest.app.data.*
import com.manifest.app.domain.Catalog
import com.manifest.app.system.BOARD_TEXT_SIZE
import com.manifest.app.system.BoardExporter
import com.manifest.app.ui.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin

private data class Slot(val text: String, val x: Float, val y: Float, val width: Float, val rotation: Float = 0f)

private val templates: Map<String, List<Slot>> = mapOf(
    "Blank" to emptyList(),
    "Centered intention" to listOf(Slot("This year I choose…", 0.5f, 0.45f, 0.8f)),
    "Three pillars" to listOf(Slot("I create", 0.5f, 0.2f, 0.7f), Slot("I nurture", 0.5f, 0.5f, 0.7f), Slot("I explore", 0.5f, 0.8f, 0.7f)),
    "Scrapbook" to listOf(Slot("Dream", 0.3f, 0.15f, 0.45f, -8f), Slot("Plan", 0.7f, 0.45f, 0.45f, 7f), Slot("Do", 0.35f, 0.75f, 0.45f, -4f)),
)

@HiltViewModel
class VisionViewModel @Inject constructor(private val db: ManifestDb) : ViewModel() {
    val boards = db.vision().boards().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun create(title: String, category: String, template: String, open: (Long) -> Unit) = viewModelScope.launch {
        val id = db.vision().insertBoard(VisionBoard(title = title, category = category))
        templates[template].orEmpty().forEachIndexed { i, s ->
            db.vision().insertElement(VisionBoardElement(boardId = id, type = "TEXT", content = s.text, x = s.x, y = s.y, width = s.width, rotation = s.rotation, z = i))
        }
        open(id)
    }

    fun delete(board: VisionBoard) = viewModelScope.launch { db.vision().deleteBoard(board) }
}

@Composable
fun VisionScreen(go: (String) -> Unit, vm: VisionViewModel = hiltViewModel()) {
    val boards by vm.boards.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("All") }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<VisionBoard?>(null) }
    val shown = boards.filter { filter == "All" || it.category == filter }

    Screen("Vision studio", subtitle = "Picture what you are working toward") {
        item { Button({ creating = true }, Modifier.fillMaxWidth()) { Text("New vision board") } }
        item { Chips(listOf("All") + Catalog.boardCategories, setOf(filter)) { filter = it } }
        if (shown.isEmpty()) item { GlassCard { Text("No boards here yet. Start with a photo or a sentence.") } }
        items(shown.size, key = { shown[it].id }) { i ->
            val board = shown[i]
            val (a, b) = Catalog.boardBackgrounds[board.background.coerceIn(Catalog.boardBackgrounds.indices)]
            Row(
                Modifier.fillMaxWidth().height(110.dp)
                    .background(Brush.horizontalGradient(listOf(Color(a), Color(b))), MaterialTheme.shapes.medium)
                    .clickable { go("board/${board.id}") }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).background(Color(0x99090A12), MaterialTheme.shapes.medium).padding(10.dp)) {
                    Text(board.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(board.category, color = Color.White)
                }
                IconButton({ deleting = board }) { Icon(Icons.Default.Delete, "Delete ${board.title}", tint = Color.White) }
            }
        }
    }

    if (creating) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(Catalog.boardCategories.first()) }
        var template by remember { mutableStateOf("Blank") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New board") },
            text = {
                Column {
                    Field(title, { title = it }, "Title")
                    Label("Category")
                    Chips(Catalog.boardCategories, setOf(category)) { category = it }
                    Label("Template")
                    Chips(templates.keys.toList(), setOf(template)) { template = it }
                }
            },
            confirmButton = {
                TextButton({ creating = false; vm.create(title.trim(), category, template) { go("board/$it") } }, enabled = title.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton({ creating = false }) { Text("Cancel") } },
        )
    }
    deleting?.let { board ->
        ConfirmDialog("Delete board?", "\"${board.title}\" will be removed.", "Delete", { deleting = null }) { vm.delete(board) }
    }
}

@HiltViewModel
class BoardViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val db: ManifestDb,
    private val images: ImageStore,
    private val exporter: BoardExporter,
    private val settings: SettingsRepository,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val id: Long = checkNotNull(handle["id"])
    val board = db.vision().board(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val elements = MutableStateFlow<List<VisionBoardElement>>(emptyList())
    val message = MutableStateFlow<String?>(null)
    val affirmations = db.affirmations().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val goals = db.goals().goals().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val saves = mutableMapOf<Long, Job>()

    init { viewModelScope.launch { elements.value = db.vision().elements(id) } }

    fun file(name: String) = images.file(name)

    /** Updates the screen at once and writes to disk shortly after the gesture settles. */
    fun change(elementId: Long, transform: (VisionBoardElement) -> VisionBoardElement) {
        elements.update { list -> list.map { if (it.id == elementId) transform(it) else it } }
        saves[elementId]?.cancel()
        saves[elementId] = appScope.launch {
            delay(300)
            elements.value.firstOrNull { it.id == elementId }?.let { db.vision().updateElement(it) }
        }
    }

    private fun nextZ() = (elements.value.maxOfOrNull { it.z } ?: 0) + 1

    private suspend fun add(element: VisionBoardElement) {
        val newId = db.vision().insertElement(element)
        elements.update { it + element.copy(id = newId) }
    }

    fun addText(text: String) = viewModelScope.launch { add(VisionBoardElement(boardId = id, type = "TEXT", content = text, width = 0.8f, z = nextZ())) }

    fun addImages(uris: List<android.net.Uri>) = viewModelScope.launch {
        uris.forEachIndexed { i, uri ->
            val stored = images.import(uri)
            if (stored == null) message.value = "One image could not be read."
            else add(VisionBoardElement(boardId = id, type = "IMAGE", content = stored.first, aspect = stored.second, y = 0.4f + 0.05f * i, z = nextZ()))
        }
    }

    fun remove(element: VisionBoardElement) = viewModelScope.launch {
        saves[element.id]?.cancel()
        db.vision().deleteElement(element)
        elements.update { list -> list.filterNot { it.id == element.id } }
    }

    fun front(elementId: Long) { val z = nextZ(); change(elementId) { it.copy(z = z) } }
    fun back(elementId: Long) { val z = (elements.value.minOfOrNull { it.z } ?: 0) - 1; change(elementId) { it.copy(z = z) } }

    fun updateBoard(board: VisionBoard) = viewModelScope.launch { db.vision().updateBoard(board) }
    fun setBackgroundImage(uri: android.net.Uri) = viewModelScope.launch {
        val stored = images.import(uri) ?: run { message.value = "That image could not be read."; return@launch }
        board.value?.let { db.vision().updateBoard(it.copy(backgroundImage = stored.first)) }
    }

    fun export() = viewModelScope.launch {
        val b = board.value ?: return@launch
        val result = runCatching { exporter.toGallery(b, elements.value) }.getOrNull()
        message.value = if (result != null) "Saved to Pictures/MANIFEST" else "Export failed"
    }

    fun useAsAppBackground() = viewModelScope.launch {
        val b = board.value ?: return@launch
        runCatching { exporter.toBackground(b, elements.value) }
            .onSuccess { name -> settings.change { it.copy(appBackground = name) }; message.value = "Set as app background" }
            .onFailure { message.value = "Could not set background" }
    }
}

@Composable
fun BoardEditor(onBack: () -> Unit, vm: BoardViewModel = hiltViewModel()) {
    val board by vm.board.collectAsStateWithLifecycle()
    val elements by vm.elements.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val affirmations by vm.affirmations.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { if (it.isNotEmpty()) vm.addImages(it) }
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.setBackgroundImage(it) } }
    val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    LaunchedEffect(message) {
        message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    val b = board ?: return Loading()
    val selected = elements.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(b.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton({ vm.export() }) { Icon(Icons.Default.Download, "Export image") }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "More options") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Use as app background") }, { menu = false; vm.useAsAppBackground() })
                    DropdownMenuItem({ Text("Photo background") }, { menu = false; backgroundPicker.launch(imagesOnly) })
                    DropdownMenuItem({ Text("Remove photo background") }, { menu = false; vm.updateBoard(b.copy(backgroundImage = "")) })
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.aspectRatio(9f / 16f)) {
                val (top, bottom) = Catalog.boardBackgrounds[b.background.coerceIn(Catalog.boardBackgrounds.indices)]
                val boardWidth = constraints.maxWidth
                val boardHeight = constraints.maxHeight
                Box(
                    Modifier.fillMaxSize().clipToBounds()
                        .background(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
                        .pointerInput(Unit) { detectTapGestures { selectedId = null } },
                ) {
                    if (b.backgroundImage.isNotEmpty()) {
                        AsyncImage(vm.file(b.backgroundImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    elements.sortedBy { it.z }.forEach { element ->
                        key(element.id) {
                            ElementView(element, boardWidth, boardHeight, element.id == selectedId, vm) { selectedId = element.id }
                        }
                    }
                }
            }
        }

        if (selected != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton({ vm.change(selected.id) { it.copy(scale = (it.scale * 1.1f).coerceAtMost(4f)) } }) { Icon(Icons.Default.ZoomIn, "Larger") }
                IconButton({ vm.change(selected.id) { it.copy(scale = (it.scale / 1.1f).coerceAtLeast(0.2f)) } }) { Icon(Icons.Default.ZoomOut, "Smaller") }
                IconButton({ vm.change(selected.id) { it.copy(rotation = it.rotation + 15f) } }) { Icon(Icons.Default.RotateRight, "Rotate") }
                IconButton({ vm.front(selected.id) }) { Icon(Icons.Default.FlipToFront, "Bring to front") }
                IconButton({ vm.back(selected.id) }) { Icon(Icons.Default.FlipToBack, "Send to back") }
                if (selected.type == "TEXT") {
                    IconButton({ vm.change(selected.id) { it.copy(color = (it.color + 1) % Catalog.textColors.size) } }) { Icon(Icons.Default.Palette, "Text color") }
                }
                IconButton({ vm.remove(selected); selectedId = null }) { Icon(Icons.Default.Delete, "Remove") }
            }
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ picker.launch(imagesOnly) }) { Text("Photos") }
                OutlinedButton({ adding = true }) { Text("Text") }
                OutlinedButton({ choosing = true }) { Text("Affirmation or goal") }
                OutlinedButton({ vm.updateBoard(b.copy(background = (b.background + 1) % Catalog.boardBackgrounds.size, backgroundImage = "")) }) { Text("Background") }
            }
        }
    }

    if (adding) TextDialog("Add text", "Words for your board", onDismiss = { adding = false }) { vm.addText(it) }
    if (choosing) {
        val options = goals.map { it.title + if (it.outcome.isNotBlank()) "\n" + it.outcome else "" } + affirmations.map { it.text }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Add to board") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(options.size) { i ->
                        TextButton({ vm.addText(options[i]); choosing = false }) { Text(options[i]) }
                    }
                }
            },
            confirmButton = { TextButton({ choosing = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun ElementView(element: VisionBoardElement, boardWidth: Int, boardHeight: Int, selected: Boolean, vm: BoardViewModel, select: () -> Unit) {
    val latest by rememberUpdatedState(element)
    val density = LocalDensity.current
    val widthPx = (element.width * boardWidth).toInt().coerceAtLeast(1)
    val modifier = Modifier
        .layout { measurable, _ ->
            val placeable = measurable.measure(Constraints(minWidth = widthPx, maxWidth = widthPx))
            layout(placeable.width, placeable.height) {
                placeable.place(
                    (latest.x * boardWidth).toInt() - placeable.width / 2,
                    (latest.y * boardHeight).toInt() - placeable.height / 2,
                )
            }
        }
        .graphicsLayer { rotationZ = latest.rotation; scaleX = latest.scale; scaleY = latest.scale }
        .pointerInput(element.id) { detectTapGestures { select() } }
        .pointerInput(element.id, boardWidth, boardHeight) {
            detectTransformGestures { _, pan, zoom, rotation ->
                select()
                val e = latest
                // Pan arrives in the element's rotated, scaled frame; convert it to board coordinates.
                val angle = Math.toRadians(e.rotation.toDouble())
                val dx = (pan.x * cos(angle) - pan.y * sin(angle)).toFloat() * e.scale
                val dy = (pan.x * sin(angle) + pan.y * cos(angle)).toFloat() * e.scale
                vm.change(e.id) {
                    it.copy(
                        x = (it.x + dx / boardWidth).coerceIn(0f, 1f),
                        y = (it.y + dy / boardHeight).coerceIn(0f, 1f),
                        scale = (it.scale * zoom).coerceIn(0.2f, 4f),
                        rotation = it.rotation + rotation,
                    )
                }
            }
        }
        .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)

    if (element.type == "IMAGE") {
        AsyncImage(vm.file(element.content), "Board photo", modifier.aspectRatio(element.aspect), contentScale = ContentScale.Crop)
    } else {
        val size = with(density) { (BOARD_TEXT_SIZE * boardWidth).toSp() }
        Text(
            element.content, modifier,
            color = Color(Catalog.textColors[element.color.coerceIn(Catalog.textColors.indices)]),
            fontSize = size, lineHeight = size * 1.2f, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
        )
    }
}
