@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.reader

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.Book
import app.librum.reader.Library
import app.librum.reader.data.Face
import app.librum.reader.data.Margin
import app.librum.reader.data.Palette
import app.librum.reader.data.LibraryStore
import app.librum.reader.data.ReaderColors
import app.librum.reader.data.TranslationTools
import app.librum.reader.data.ReaderSettings
import app.librum.reader.data.Spacing
import app.librum.reader.data.readerColors
import app.librum.reader.ui.LibrumIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    onPickFont: () -> Unit,
    onTools: (String) -> Unit,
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
            FlowRow {
                TextButton({onTools("tools")}) { Text("Reading tools") }
                if(!pdf) TextButton({onTools("translate")}) { Text("Translate") }
                TextButton({onTools("journal")}) { Text("Book journal") }
            }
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
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (settings.customFont.isEmpty()) "Use your own font file" else "Using ${settings.customFont.substringAfterLast('/')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    TextButton(onClick = onPickFont) { Text("Choose font") }
                }
                Choice("Line spacing", Spacing.ALL.map(Spacing::label), settings.spacing) { onChange(settings.copy(spacing = Spacing.ALL[it])) }
                Choice("Margins", Margin.ALL.map(Margin::label), settings.margin) { onChange(settings.copy(margin = Margin.ALL[it])) }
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
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.justify,
                        onClick = { onChange(settings.copy(justify = !settings.justify)) },
                        label = { Text("Justify") },
                    )
                    FilterChip(
                        selected = settings.hyphenate,
                        onClick = { onChange(settings.copy(hyphenate = !settings.hyphenate)) },
                        label = { Text("Hyphenate") },
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.spread,
                    onClick = { onChange(settings.copy(spread = !settings.spread)) },
                    label = { Text("Two pages side by side") },
                )
            }
            Text(
                "Brightness",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 20.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = if (settings.brightness < 0f) 0.5f else settings.brightness,
                    onValueChange = { onChange(settings.copy(brightness = it.coerceIn(0.05f, 1f))) },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onChange(settings.copy(brightness = -1f)) }, enabled = settings.brightness >= 0f) {
                    Text("System")
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.keepAwake,
                    onClick = { onChange(settings.copy(keepAwake = !settings.keepAwake)) },
                    label = { Text("Keep screen on") },
                )
                FilterChip(
                    selected = settings.volumeTurn,
                    onClick = { onChange(settings.copy(volumeTurn = !settings.volumeTurn)) },
                    label = { Text("Volume keys turn pages") },
                )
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
            Palette.BLACK -> drawCircle(readerColors(Palette.BLACK, false).background)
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
    spoiler: Boolean = false,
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
                            val hidden = spoiler && index > current
                            Text(
                                if (hidden) "Later chapter" else chapters[index],
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            if (hidden) {
                                Spacer(Modifier.width(8.dp))
                                Icon(LibrumIcons.Clock, contentDescription = "Hidden by spoiler protection", modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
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

/** One occurrence of a search term, with enough surrounding words to recognize it. */
data class SearchHit(val section: Int, val title: String, val start: Int, val snippet: String)

/** Finds a word or phrase in every chapter of a text book and jumps to a match. */
@Composable
fun SearchSheet(
    book: Book,
    onSearch: suspend (String) -> List<SearchHit>,
    onPick: (SearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable(book.id) { mutableStateOf("") }
    var results by remember(book.id) { mutableStateOf<List<SearchHit>?>(null) }
    var searching by remember(book.id) { mutableStateOf(false) }

    LaunchedEffect(query) {
        val needle = query.trim()
        if (needle.length < 2) {
            results = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(250)
        val found = onSearch(needle)
        if (query.trim() == needle) {
            results = found
            searching = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text("Search in “${book.title}”", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                singleLine = true,
                label = { Text("Word or phrase") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            )
            when {
                searching -> Text(
                    "Searching…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                results == null -> Text(
                    "Type at least two letters to search every chapter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                results!!.isEmpty() -> Text(
                    "No matches for “${query.trim()}”.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).padding(bottom = 24.dp)) {
                    items(results!!.size) { index ->
                        val hit = results!![index]
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(hit) }.padding(horizontal = 24.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(LibrumIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(hit.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${hit.section + 1}. ${hit.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Translates the page on screen with either Google's web translation or ML Kit on device. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslateSheet(
    sourceText: String,
    onDismiss: () -> Unit,
    pageText: String = sourceText,
    onImmersive: ((Int, String, Boolean) -> Unit)? = null,
    store: LibraryStore? = null,
    bookId: String = "",
    section: Int = 0,
) {
    var engine by rememberSaveable { mutableIntStateOf(0) }
    val deviceLanguage = remember { java.util.Locale.getDefault().language }
    var from by rememberSaveable { mutableStateOf("auto") }
    var to by rememberSaveable {
        mutableStateOf(if (TranslateLanguages.any { it.tag == deviceLanguage }) deviceLanguage else "en")
    }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    var continueNext by rememberSaveable { mutableStateOf(false) }
    var savedVocabulary by remember { mutableStateOf(false) }
    var showGlossary by rememberSaveable { mutableStateOf(false) }
    var showOffline by remember { mutableStateOf(false) }
    val cacheKey = "${engine}|${from}|${to}|${sourceText.hashCode()}"
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(engine, from, to, sourceText, attempt) {
        working = true
        result = null
        error = null
        try {
            val remembered = TranslationMemory.get(cacheKey) ?: TranslationTools.cached(context, cacheKey)
            result = if (remembered != null) remembered else {
                val fresh = if (engine == 0) googleTranslate(sourceText, from, to) else mlkitTranslate(sourceText, from, to)
                val shaped = TranslationTools.applyGlossary(fresh, TranslationTools.glossary(context))
                TranslationMemory.put(cacheKey, shaped)
                TranslationTools.cache(context, cacheKey, shaped)
                shaped
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not translate this page."
        } finally {
            working = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Translate ${if (sourceText == pageText) "page" else "selection"}", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${sourceText.length} characters · ${if (from == "auto") "detected language" else languageName(from)} to ${languageName(to)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                listOf("Google online", "ML Kit on device").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = engine == index,
                        onClick = { engine = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        icon = {},
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LanguagePicker("From", from, auto = true) { from = it } }
                Text("to", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    LanguagePicker("To", to, alignEnd = true) { to = it }
                }
            }
            if (engine == 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "The first use of a language pair downloads its model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(top = 4.dp),
                    )
                    TextButton({ showOffline = true }) { Text("Offline languages") }
                }
            }

            when {
                working -> Row(
                    Modifier.padding(vertical = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Translating the page…", style = MaterialTheme.typography.bodyLarge)
                }
                error != null -> Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Translation did not finish",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            error!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        TextButton(onClick = { attempt++ }, modifier = Modifier.padding(top = 4.dp)) {
                            Text("Try again")
                        }
                    }
                }
                result != null -> {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    ) {
                        SelectionContainer {
                            BasicText(
                                result!!,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 17.sp,
                                    lineHeight = 27.sp,
                                    letterSpacing = 0.2.sp,
                                ),
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            )
                        }
                    }
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(onClick = {
                            val translation = result ?: return@TextButton
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Translation", translation)))
                            }
                        }) {
                            Icon(LibrumIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        TextButton(onClick = {
                            val translation = result ?: return@TextButton
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, translation)
                            context.startActivity(Intent.createChooser(send, "Share translation"))
                        }) {
                            Icon(LibrumIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                        TextButton(onClick = { showOriginal = !showOriginal }) {
                            Text(if (showOriginal) "Hide original" else "Show original")
                        }
                        TextButton(onClick = { showGlossary = !showGlossary }) { Text("Glossary") }
                        if (store != null && bookId.isNotBlank()) {
                            TextButton(onClick = {
                                val translation = result ?: return@TextButton
                                store.entry(bookId, section, "vocab", sourceText.take(240), translation.take(600))
                                savedVocabulary = true
                            }, enabled = !savedVocabulary) {
                                Text(if (savedVocabulary) "Saved to vocabulary" else "Save to vocabulary")
                            }
                        }
                    }
                    AnimatedVisibility(visible = showGlossary) { GlossarySection(context) }
                    if (onImmersive != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(continueNext, { continueNext = it })
                            Text("Continue chapter by chapter", Modifier.weight(1f))
                        }
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({ onImmersive(1, "$engine|$from|$to", continueNext) }) { Text("Read bilingual") }
                            OutlinedButton({ onImmersive(2, "$engine|$from|$to", continueNext) }) { Text("Read translated") }
                        }
                    }
                    AnimatedVisibility(visible = showOriginal) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            BasicText(
                                sourceText,
                                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    if (showOffline) OfflineModelsPanel { showOffline = false }
}

@Composable
private fun LanguagePicker(
    label: String,
    chosen: String,
    auto: Boolean = false,
    alignEnd: Boolean = false,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
        TextButton(onClick = { open = true }) {
            Text(
                "$label: ${if (chosen == "auto") "Detect" else languageName(chosen)}",
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Icon(LibrumIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (auto) {
                DropdownMenuItem(
                    text = { Text("Detect language") },
                    onClick = {
                        open = false
                        onPick("auto")
                    },
                )
            }
            TranslateLanguages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.label) },
                    onClick = {
                        open = false
                        onPick(language.tag)
                    },
                )
            }
        }
    }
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
