package com.manifest.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.manifest.app.ui.theme.Gold
import com.manifest.app.ui.theme.Lavender
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/** A quiet, slowly twinkling star field. */
@Composable
fun StarField(modifier: Modifier = Modifier) {
    val stars = remember { List(60) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    val phase by rememberInfiniteTransition(label = "stars").animateFloat(
        0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse), label = "twinkle",
    )
    Canvas(modifier.fillMaxSize()) {
        stars.forEach { (x, y, s) ->
            val alpha = 0.15f + 0.45f * kotlin.math.abs(((s + phase) % 1f) - 0.5f) * 2
            drawCircle(Lavender.copy(alpha = alpha), (0.6f + s * 1.4f) * density, Offset(x * size.width, y * size.height))
        }
    }
}

/** Standard page: title, optional back button, and a lazy list. */
@Composable
fun Screen(title: String, onBack: (() -> Unit)? = null, subtitle: String? = null, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Column {
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                    if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        content()
        item { Box(Modifier.size(24.dp)) }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Label(text: String) = Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 1) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = lines == 1, minLines = lines,
    )
}

@Composable
fun Chips(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it in selected, { onToggle(it) }, label = { Text(it) }) }
    }
}

@Composable
fun ProgressRing(fraction: Float, label: String, modifier: Modifier = Modifier) {
    val value by animateFloatAsState(fraction, tween(900), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier.size(120.dp).semantics { contentDescription = "Progress $label" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            drawArc(track, -90f, 360f, false, style = Stroke(10.dp.toPx()))
            drawArc(Gold, -90f, 360f * value, false, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
        }
        Text(label, style = MaterialTheme.typography.titleLarge)
    }
}

/** Month grid; marked days are highlighted and any day can be tapped. */
@Composable
fun MonthCalendar(marked: Set<Long>, selected: Long?, onSelect: (Long) -> Unit) {
    var offset by rememberSaveable { mutableStateOf(0) }
    val month = YearMonth.now().plusMonths(offset.toLong())
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ offset-- }) { Icon(Icons.Default.ChevronLeft, "Previous month") }
            Text(
                "${month.month.name.lowercase().replaceFirstChar(Char::uppercase)} ${month.year}",
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            )
            IconButton({ offset++ }) { Icon(Icons.Default.ChevronRight, "Next month") }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells: List<Int?> = List(lead) { null } + (1..month.lengthOfMonth()).toList()
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val number = week.getOrNull(i)
                    val day = number?.let { month.atDay(it).toEpochDay() }
                    val color = when {
                        day == null -> Color.Transparent
                        day == selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        day in marked -> MaterialTheme.colorScheme.primaryContainer
                        else -> Color.Transparent
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape).background(color)
                            .then(if (day != null) Modifier.clickable { onSelect(day) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (number != null) Text(
                            "$number",
                            color = if (day == LocalDate.now().toEpochDay()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TextDialog(title: String, label: String, initial: String = "", onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(text, { text = it }, label, lines = 2) },
        confirmButton = { TextButton({ onSave(text.trim()); onDismiss() }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, message: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60, minutes % 60, true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onPick(state.hour * 60 + state.minute); onDismiss() }) { Text("Set") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun Loading() = Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
