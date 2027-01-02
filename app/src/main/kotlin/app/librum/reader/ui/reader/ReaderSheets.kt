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
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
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
import app.librum.reader.ui.PillTag
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.theme.Literata
import app.librum.reader.ui.theme.LocalBrandColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val Sample = "Every morning at six, Ina lowered a white enamel mug down the side of the quay. " +
    "When its bottom struck water, she pinched the string against the coping stone."

/** Reading choices, applied the moment they change. The preview shows the real type. */
@OptIn(ExperimentalLayoutApi::class)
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
    val brand = LocalBrandColors.current
    val paper by animateColorAsState(colors.background, tween(320), label = "paper")
    val ink by animateColorAsState(colors.ink, tween(320), label = "ink")
    val sectionLabel = MaterialTheme.typography.labelMedium.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.2.sp,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(brand.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LibrumIcons.Type, contentDescription = null, tint = brand.onAccentSoft, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("Reading settings", style = MaterialTheme.typography.headlineSmall)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetAction("Reading tools", LibrumIcons.Sliders) { onTools("tools") }
                if (!pdf) SheetAction("Translate", LibrumIcons.Sparkle) { onTools("translate") }
                SheetAction("Book journal", LibrumIcons.Notebook) { onTools("journal") }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                shape = MaterialTheme.shapes.large,
                color = paper,
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Preview", style = MaterialTheme.typography.labelSmall, color = colors.quiet, modifier = Modifier.weight(1f))
                        Text("${settings.size} sp", style = MaterialTheme.typography.labelSmall, color = colors.quiet)
                    }
                    BasicText(
                        text = if (pdf) "PDF pages keep their printed type and colors." else Sample,
                        style = readerTextStyle(settings, colors).copy(color = ink),
                        modifier = Modifier.padding(top = 8.dp),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = onPickFont) { Text("Choose font") }
                }
                Choice("Line spacing", Spacing.ALL.map(Spacing::label), settings.spacing) { onChange(settings.copy(spacing = Spacing.ALL[it])) }
                Choice("Margins", Margin.ALL.map(Margin::label), settings.margin) { onChange(settings.copy(margin = Margin.ALL[it])) }
                Text("Text size", style = sectionLabel, modifier = Modifier.padding(top = 20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = settings.size.toFloat(),
                        onValueChange = { onChange(settings.copy(size = it.roundToInt())) },
                        valueRange = 14f..36f,
                        steps = 21,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = brand.accentSoft,
                        modifier = Modifier.width(44.dp),
                    ) {
                        Text(
                            "${settings.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = brand.onAccentSoft,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                }
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.spread,
                    onClick = { onChange(settings.copy(spread = !settings.spread)) },
                    label = { Text("Two pages side by side") },
                )
            }
            Text("Brightness", style = sectionLabel, modifier = Modifier.padding(top = 20.dp))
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
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                style = sectionLabel,
                modifier = Modifier.padding(top = 20.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Palette.ALL.forEach { palette ->
                    PaletteChoice(palette, settings.palette == palette) { onChange(settings.copy(palette = palette)) }
                }
            }
        }
    }
}

@Composable
private fun SheetAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val brand = LocalBrandColors.current
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(brand.cardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = brand.ink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = brand.ink)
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
                label = { Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun PaletteChoice(palette: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = readerColors(palette, isSystemInDarkTheme())
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(colors.background)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) scheme.primary else colors.line,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                "Aa",
                style = TextStyle(
                    color = colors.ink,
                    fontFamily = app.librum.reader.ui.theme.Literata,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
            )
        }
        Text(
            Palette.label(palette),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(top = 5.dp),
        )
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
    val brand = LocalBrandColors.current
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Jacket(book, Modifier.width(42.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        book.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        (if (book.pdf()) "${book.count} pages" else "${book.count} chapters") +
                            " · " + (if (book.pdf()) "Page" else "Chapter") + " ${current + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onPlaces,
                    shape = RoundedCornerShape(14.dp),
                    color = brand.accentSoft,
                    contentColor = brand.onAccentSoft,
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(LibrumIcons.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Saved places", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (book.pdf()) {
                var page by rememberSaveable(book.id) { mutableStateOf((current + 1).toString()) }
                val number = page.toIntOrNull()
                Column(Modifier.padding(horizontal = 22.dp).padding(top = 14.dp, bottom = 32.dp)) {
                    OutlinedTextField(
                        value = page,
                        onValueChange = { page = it },
                        singleLine = true,
                        label = { Text("Page (1–${book.count})") },
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        enabled = number != null && number in 1..book.count,
                        onClick = { number?.let { onPick(it - 1) } },
                    ) { Text("Go to page") }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 20.dp),
                ) {
                    items(chapters.size) { index ->
                        val hidden = spoiler && index > current
                        val active = index == current
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) brand.accentSoft else Color.Transparent)
                                .clickable { onPick(index) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (active) brand.onAccentSoft.copy(alpha = 0.12f) else brand.cardSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) brand.onAccentSoft else brand.muted,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (hidden) "Later chapter" else chapters[index],
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = Literata,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                ),
                                color = when {
                                    hidden -> colors.onSurfaceVariant
                                    active -> brand.onAccentSoft
                                    else -> colors.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (hidden) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    LibrumIcons.Clock,
                                    contentDescription = "Hidden by spoiler protection",
                                    modifier = Modifier.size(16.dp),
                                    tint = colors.onSurfaceVariant,
                                )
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
    val brand = LocalBrandColors.current
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Saved places", style = MaterialTheme.typography.headlineSmall)
                    if (places.isNotEmpty()) {
                        Text(
                            "${places.size} in ${book.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (places.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = brand.accentSoft,
                    ) {
                        Text(
                            places.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = brand.onAccentSoft,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (places.isEmpty()) {
                Text(
                    "Bookmark a page or select a passage in the reader. Your saved places will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(22.dp),
                )
            }
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 520.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(places, key = { it.id }) { mark ->
                    val place = when {
                        mark.bookmark() -> PlaceKind("Bookmark", LibrumIcons.Bookmark, brand.accentSoft, brand.onAccentSoft)
                        mark.note.isNotEmpty() -> PlaceKind("Note", LibrumIcons.Note, brand.claySoft, brand.onClaySoft)
                        else -> PlaceKind("Highlight", LibrumIcons.Pen, brand.goldSoft, brand.onGoldSoft)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = brand.surfaceRaised,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(mark) },
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(place.background),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(place.glyph, contentDescription = null, tint = place.content, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                val words = mark.note.ifEmpty { mark.quote }
                                if (words.isNotEmpty()) {
                                    Text(
                                        words,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = Literata,
                                            fontSize = 15.sp,
                                            lineHeight = 21.sp,
                                        ),
                                        color = brand.ink,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text(
                                    place.label + ", " + if (book.pdf()) "page ${mark.section + 1}" else "chapter ${mark.section + 1}" +
                                        chapters.getOrNull(mark.section)?.let { ", $it" }.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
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
}

private data class PlaceKind(val label: String, val glyph: androidx.compose.ui.graphics.vector.ImageVector, val background: Color, val content: Color)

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
    val brand = LocalBrandColors.current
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "Search in “${book.title}”",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                singleLine = true,
                label = { Text("Word or phrase") },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
            )
            when {
                searching -> Row(
                    Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Searching…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                else -> {
                    Text(
                        "${results!!.size} ${if (results!!.size == 1) "match" else "matches"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = brand.muted,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp),
                    )
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 480.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
                    ) {
                        items(results!!.size) { index ->
                            val hit = results!![index]
                            Row(
                                Modifier.fillMaxWidth().clickable { onPick(hit) }.padding(horizontal = 22.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    LibrumIcons.Search,
                                    contentDescription = null,
                                    tint = brand.progressFill,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        highlightMatch(hit.snippet, query.trim(), brand),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = brand.ink,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${hit.section + 1}. ${hit.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = brand.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
}

private fun highlightMatch(text: String, needle: String, brand: app.librum.reader.ui.theme.BrandColors): androidx.compose.ui.text.AnnotatedString {
    if (needle.isEmpty()) return androidx.compose.ui.text.AnnotatedString(text)
    return androidx.compose.ui.text.buildAnnotatedString {
        var from = 0
        while (from <= text.length) {
            val at = text.indexOf(needle, from, ignoreCase = true)
            if (at < 0) {
                append(text.substring(from))
                break
            }
            append(text.substring(from, at))
            withStyle(
                androidx.compose.ui.text.SpanStyle(
                    background = brand.goldSoft,
                    color = brand.onGoldSoft,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(at, at + needle.length))
            }
            from = at + needle.length
        }
    }
}

/** Translates the page on screen with DeepL. */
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val brand = LocalBrandColors.current
    val deviceLanguage = remember { java.util.Locale.getDefault().language }
    var from by rememberSaveable { mutableStateOf("auto") }
    var to by rememberSaveable {
        mutableStateOf(if (TranslateLanguages.any { it.tag == deviceLanguage }) deviceLanguage else "en")
    }
    var apiKey by rememberSaveable { mutableStateOf(TranslationTools.deepLApiKey(context)) }
    var keyDraft by rememberSaveable { mutableStateOf(apiKey) }
    var editingKey by rememberSaveable { mutableStateOf(false) }
    var keyMessage by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    var continueNext by rememberSaveable { mutableStateOf(false) }
    var savedVocabulary by remember { mutableStateOf(false) }
    var showGlossary by rememberSaveable { mutableStateOf(false) }
    val cacheKey = "deepl|$from|$to|${sourceText.hashCode()}"

    LaunchedEffect(apiKey, from, to, sourceText, attempt) {
        working = true
        result = null
        error = null
        try {
            val remembered = TranslationMemory.get(cacheKey) ?: TranslationTools.cached(context, cacheKey)
            result = if (remembered != null) remembered else {
                val fresh = deepLTranslate(sourceText, from, to, apiKey)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(brand.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        LibrumIcons.Sparkle,
                        contentDescription = null,
                        tint = brand.onAccentSoft,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Translate ${if (sourceText == pageText) "page" else "selection"}",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        "${sourceText.length} characters · ${if (from == "auto") "detected language" else languageName(from)} to ${languageName(to)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (editingKey) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = brand.cardSurface,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "DeepL API key (optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = brand.ink,
                        )
                        Text(
                            "Without a key Librum uses DeepL's free web translation. A key from deepl.com/pro-api (free keys end with :fx) uses the official DeepL API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = brand.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it.trim().take(120) },
                            placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx:fx") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    apiKey = keyDraft.trim()
                                    TranslationTools.setDeepLApiKey(context, apiKey)
                                    keyMessage = if (apiKey.isBlank()) {
                                        "Key removed. Using DeepL's free web translation."
                                    } else {
                                        "Key saved. Using the official DeepL API."
                                    }
                                    editingKey = false
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text("Save key") }
                            if (apiKey.isNotBlank()) {
                                TextButton(onClick = {
                                    keyDraft = ""
                                    apiKey = ""
                                    TranslationTools.setDeepLApiKey(context, "")
                                    keyMessage = "Key removed. Using DeepL's free web translation."
                                    editingKey = false
                                }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTag("DeepL", background = brand.accentSoft, content = brand.onAccentSoft)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (apiKey.isBlank()) "Free web translation" else "Official DeepL API",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.muted,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    keyDraft = apiKey
                    editingKey = !editingKey
                }) { Text(if (apiKey.isBlank()) "Add API key" else "Change key") }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LanguagePicker("From", from, auto = true) { from = it } }
                Text("to", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    LanguagePicker("To", to, alignEnd = true) { to = it }
                }
            }
            if (keyMessage.isNotBlank()) {
                Text(
                    keyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.progressFill,
                    modifier = Modifier.padding(top = 4.dp),
                )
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
                        Row(Modifier.padding(top = 4.dp)) {
                            TextButton(onClick = { attempt++ }) { Text("Try again") }
                            TextButton(onClick = {
                                keyDraft = apiKey
                                editingKey = true
                            }) { Text("Check API key") }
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
                    Text(
                        "Translated by DeepL",
                        style = MaterialTheme.typography.labelSmall,
                        color = brand.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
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
                            Button({ onImmersive(1, "deepl|$from|$to", continueNext) }) { Text("Read bilingual") }
                            OutlinedButton({ onImmersive(2, "deepl|$from|$to", continueNext) }) { Text("Read translated") }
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
