@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.Book
import app.librum.reader.Library
import app.librum.reader.data.Face
import app.librum.reader.data.Palette
import app.librum.reader.data.ReaderColors
import app.librum.reader.data.ReaderSettings
import app.librum.reader.data.Spacing
import app.librum.reader.data.readerColors
import app.librum.reader.ui.LibrumIcons
import kotlin.math.roundToInt

private const val Sample = "Every morning at six, Ina lowered a white enamel mug down the side of the quay. " +
    "When its bottom struck water, she pinched the string against the coping stone."

/** Reading choices, applied the moment they change. The preview shows the real type. */
@Composable
fun ReaderSettingsSheet(
    settings: ReaderSettings,
    pdf: Boolean,
    colors: ReaderColors,
    onChange: (ReaderSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val paper by animateColorAsState(colors.background, tween(320), label = "paper")
    val ink by animateColorAsState(colors.ink, tween(320), label = "ink")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text("Reading settings", style = MaterialTheme.typography.headlineSmall)
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                shape = MaterialTheme.shapes.medium,
                color = paper,
                border = BorderStroke(1.dp, colors.line),
            ) {
                BasicText(
                    text = if (pdf) "PDF pages keep their printed type and colors." else Sample,
                    style = readerTextStyle(settings, colors).copy(color = ink),
                    modifier = Modifier.padding(16.dp),
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pdf) {
                Choice("Zoom", listOf("Fit width", "Double width"), settings.zoom) { onChange(settings.copy(zoom = it)) }
            } else {
                Choice("Reading flow", listOf("Scroll", "Pages"), settings.flow) { onChange(settings.copy(flow = it)) }
                Choice("Typeface", Face.ALL.map(Face::label), settings.face) { onChange(settings.copy(face = Face.ALL[it])) }
                Choice("Line spacing", Spacing.ALL.map(Spacing::label), settings.spacing) { onChange(settings.copy(spacing = Spacing.ALL[it])) }
                Text(
                    "Text size",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = settings.size.toFloat(),
                        onValueChange = { onChange(settings.copy(size = it.roundToInt())) },
                        valueRange = 14f..36f,
                        steps = 21,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${settings.size}",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(32.dp),
                    )
                }
            }
            Text(
                "Page color",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Palette.ALL.forEach { palette ->
                    FilterChip(
                        selected = settings.palette == palette,
                        onClick = { onChange(settings.copy(palette = palette)) },
                        label = { Text(Palette.label(palette)) },
                        leadingIcon = { Swatch(palette) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Choice(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = index == selected,
                onClick = { onSelect(index) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(option, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun Swatch(palette: Int) {
    Canvas(Modifier.size(16.dp).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clip(CircleShape)) {
        when (palette) {
            Palette.PAPER -> drawCircle(readerColors(Palette.PAPER, false).background)
            Palette.SEPIA -> drawCircle(readerColors(Palette.SEPIA, false).background)
            Palette.NIGHT -> drawCircle(readerColors(Palette.NIGHT, false).background)
            else -> {
                drawRect(readerColors(Palette.PAPER, false).background)
                drawRect(
                    readerColors(Palette.NIGHT, false).background,
                    topLeft = Offset(size.width / 2, 0f),
                    size = Size(size.width / 2, size.height),
                )
            }
        }
    }
}

/** The reading order. Choosing an entry jumps straight to it. */
@Composable
fun ContentsSheet(
    book: Book,
    chapters: List<String>,
    current: Int,
    onPick: (Int) -> Unit,
    onPlaces: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (book.pdf()) "${book.count} pages" else "${book.count} chapters",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onPlaces) {
                    Icon(LibrumIcons.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Saved places")
                }
            }
            if (book.pdf()) {
                var page by rememberSaveable(book.id) { mutableStateOf((current + 1).toString()) }
                val number = page.toIntOrNull()
                Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                    OutlinedTextField(
                        value = page,
                        onValueChange = { page = it }, singleLine = true,
                        label = { Text("Page (1–${book.count})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    TextButton(enabled = number != null && number in 1..book.count,
                        onClick = { number?.let { onPick(it - 1) } }) { Text("Go to page") }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(bottom = 16.dp)) {
                    items(chapters.size) { index ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(if (index == current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .clickable { onPick(index) }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(36.dp),
                            )
                            Text(chapters[index], style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlacesSheet(
    book: Book,
    places: List<Library.Mark>,
    chapters: List<String>,
    onPick: (Library.Mark) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text("Saved places", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp))
            if (places.isEmpty()) {
                Text(
                    "Bookmark a page or select a passage in the reader. Your saved places will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(top = 8.dp, bottom = 16.dp)) {
                items(places.size) { index ->
                    val mark = places[index]
                    val (kind, glyph) = when {
                        mark.bookmark() -> "Bookmark" to LibrumIcons.Bookmark
                        mark.note.isNotEmpty() -> "Note" to LibrumIcons.Note
                        else -> "Highlight" to LibrumIcons.Pen
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(mark) }.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(glyph, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            val words = mark.note.ifEmpty { mark.quote }
                            if (words.isNotEmpty()) {
                                Text(words, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                kind + ", " + if (book.pdf()) "page ${mark.section + 1}" else "chapter ${mark.section + 1}" +
                                    chapters.getOrNull(mark.section)?.let { ", $it" }.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteDialog(quote: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add note") },
        text = {
            Column {
                if (quote.isNotBlank()) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                        BasicText(
                            text = quote,
                            style = TextStyle(
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                fontFamily = FontFamily.Serif,
                            ),
                            modifier = Modifier.padding(12.dp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(4000) },
                    label = { Text("Your note") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().padding(top = if (quote.isBlank()) 0.dp else 16.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(note.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun FinishDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finish “$title”?") },
        text = { Text("This moves the book to Finished and returns to the library.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Finish book") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep reading") } },
    )
}

@Composable
fun ReaderErrorDialog(message: String, onRetry: () -> Unit, onLibrary: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLibrary,
        title = { Text("Cannot open this part of the book") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onRetry) { Text("Retry") } },
        dismissButton = { TextButton(onClick = onLibrary) { Text("Library") } },
    )
}
