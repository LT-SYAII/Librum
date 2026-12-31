package app.librum.reader.ui.reader

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.librum.reader.Book
import app.librum.reader.data.LibraryStore
import app.librum.reader.data.ReaderColors
import app.librum.reader.data.ReaderSettings
import app.librum.reader.data.TranslationTools
import app.librum.reader.ui.formatDuration
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.Panel
import app.librum.reader.ui.Field
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.util.Date

/** Bounded in-memory translation memory; pages are cheap to reuse while the app is open. */
object TranslationMemory {
    private val entries = object : LinkedHashMap<String, String>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 24
    }
    @Synchronized fun get(key: String) = entries[key]
    @Synchronized fun put(key: String, value: String) { entries[key] = value }
    @Synchronized fun clear() = entries.clear()
    @Synchronized fun size() = entries.size
}

fun paragraphRanges(text: String): List<IntRange> {
    val result = mutableListOf<IntRange>()
    var start = 0
    for (line in text.split('\n')) {
        val end = start + line.length
        if (line.isNotBlank()) {
            val first = start + line.indexOfFirst { !it.isWhitespace() }
            val last = end - line.reversed().indexOfFirst { !it.isWhitespace() }
            result += first until last
        }
        start = end + 1
    }
    return result
}

@Composable
fun ResumePanel(plain: String, anchor: Int, dismiss: () -> Unit) {
    val at = anchor.coerceIn(0, plain.length)
    val excerpt = remember(plain, at) {
        val before = plain.lastIndexOf('\n', (at - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val start = plain.lastIndexOf("\n\n", before - 1).let { if (it < 0) 0 else it + 2 }.coerceAtMost(before)
        val end = plain.indexOf("\n\n", at).let { if (it < 0) plain.length else it }
        plain.substring(start, (end.coerceAtMost(start + 900)).coerceAtLeast(start)).trim()
    }
    Panel("Pick up where you stopped", dismiss) {
        Text(
            "Last time you stopped around this passage.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(excerpt, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        }
        Button(dismiss, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Continue reading") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParallelReader(
    store: LibraryStore, book: Book, section: Int, source: String, anchor: Int, choice: String, mode: Int,
    settings: ReaderSettings, colors: ReaderColors,
    onAnchor: (Int) -> Unit, onClose: () -> Unit, onNext: () -> Unit,
) {
    val parts = choice.split('|')
    val engine = parts.getOrElse(0) { "" }
    val from = parts.getOrElse(1) { "auto" }
    val to = parts.getOrElse(2) { "en" }
    val context = LocalContext.current
    val cacheKey = "$choice|${source.hashCode()}"
    var translation by remember(choice, source) { mutableStateOf(TranslationMemory.get(cacheKey) ?: TranslationTools.cached(context, cacheKey)) }
    var error by remember(choice, source) { mutableStateOf<String?>(null) }
    var attempt by remember(choice, source) { mutableIntStateOf(0) }
    LaunchedEffect(choice, source, attempt) {
        if (translation != null) return@LaunchedEffect
        error = null
        try {
            val raw = if (engine == "ml") mlkitTranslate(source, from, to) else googleTranslate(source, from, to)
            val translated = TranslationTools.applyGlossary(raw, TranslationTools.glossary(context))
            TranslationMemory.put(cacheKey, translated)
            TranslationTools.cache(context, cacheKey, translated)
            translation = translated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Translation did not finish."
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(state.firstVisibleItemIndex) {
        if (state.firstVisibleItemIndex > 0) onAnchor((source.length * state.firstVisibleItemIndex / 4).coerceIn(0, source.length))
    }
    val original = remember(source) { paragraphRanges(source) }
    val translatedRanges = remember(translation) { translation?.let(::paragraphRanges).orEmpty() }
    val bilingual = mode == 1 && original.size == translatedRanges.size && translation != null
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
        contentColor = colors.ink,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (mode == 2) "Translated reading" else "Bilingual reading", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${languageName(to)} - ${if (engine == "ml") "ML Kit on device" else "Google online"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.quiet,
                    )
                }
                IconButton(onClose) { Icon(LibrumIcons.Close, "Close translation") }
            }
            when {
                error != null -> Column(Modifier.padding(top = 16.dp)) {
                    Text("Translation did not finish", style = MaterialTheme.typography.titleMedium)
                    Text(error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    Button({ attempt++ }, Modifier.padding(top = 12.dp)) { Text("Try again") }
                }
                translation == null -> Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Translating this chapter...")
                }
                else -> LazyColumn(
                    Modifier.weight(1f).padding(top = 12.dp),
                    state = state,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    if (bilingual) {
                        itemsIndexed(original) { index, range ->
                            Column {
                                Text(
                                    source.substring(range.first, range.last + 1),
                                    style = readerTextStyle(settings, colors),
                                )
                                val t = translatedRanges[index]
                                Text(
                                    translation!!.substring(t.first, t.last + 1),
                                    Modifier.padding(top = 8.dp),
                                    style = readerTextStyle(settings, colors).copy(color = colors.accent),
                                )
                            }
                        }
                    } else {
                        item {
                            Text(translation!!, style = readerTextStyle(settings, colors))
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClose, Modifier.weight(1f)) { Text("Original only") }
                            if (section + 1 < book.count) Button(onNext, Modifier.weight(1f)) { Text("Next chapter") }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
fun BookJournal(store: LibraryStore, book: Book, section: Int, newTerm: String, spoiler: Boolean = false, dismiss: () -> Unit) {
    val entries by store.journal.collectAsState()
    val sessions by store.sessions.collectAsState()
    val marks by store.marks.collectAsState()
    val initialTab = if (newTerm.isBlank()) 0 else 1
    var tab by remember { mutableIntStateOf(initialTab) }
    var term by remember(newTerm) { mutableStateOf(newTerm.trim()) }
    var detail by remember { mutableStateOf("") }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    Panel("${book.title} journal", dismiss) {
        TabRow(tab) {
            listOf("Notes", "Characters", "Vocabulary", "Timeline").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        if (tab == 1) {
            Text(
                "Keep names, roles, and your own notes. They stay with this book.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Field("Character or term", term) { term = it.take(80) }
            Field("Notes", detail) { detail = it.take(500) }
            Button(
                {
                    if (term.isNotBlank()) {
                        store.entry(book.id, section, "character", term.trim(), detail.trim())
                        term = ""
                        detail = ""
                    }
                },
                enabled = term.isNotBlank(),
            ) { Text("Add character") }
        }
        if (tab == 0) {
            Text(
                "A place for thoughts that are not tied to one passage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Field("Note title", noteTitle) { noteTitle = it.take(80) }
            Field("Note", noteBody) { noteBody = it.take(1200) }
            Button({
                if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                    store.entry(book.id, section, "note", noteTitle.trim().ifBlank { "Reading note" }, noteBody.trim())
                    noteTitle = ""
                    noteBody = ""
                }
            }, enabled = noteTitle.isNotBlank() || noteBody.isNotBlank()) { Text("Add note") }
        }
        if (tab == 3) {
            val list = sessions.filter { it.book == book.id && (!spoiler || it.section <= section) }
            if (list.isEmpty()) Text(
                "Reading sessions will appear here after you read this book.",
                Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            list.take(40).forEach { session ->
                ListItem(
                    headlineContent = { Text("Chapter ${session.section + 1}") },
                    supportingContent = {
                        Text("${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(session.started))} - ${formatDuration(session.duration)}")
                    },
                )
            }
            val count = marks.count { it.book == book.id && (!spoiler || it.section <= section) }
            Text(
                "$count saved place${if (count == 1) "" else "s"} in this book",
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val shown = entries.filter { entry ->
                entry.book == book.id && (!spoiler || entry.section <= section) &&
                    when (tab) {
                        1 -> entry.kind == "character"
                        2 -> entry.kind == "vocab"
                        else -> entry.kind != "character" && entry.kind != "vocab"
                    }
            }
            if (shown.isEmpty()) Text(
                when (tab) {
                    1 -> "No characters saved for this book yet."
                    2 -> "Translate a passage and choose Save to vocabulary to collect words here."
                    else -> "No journal notes saved yet."
                },
                Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            shown.forEach { entry ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(entry.term.ifBlank { "Saved term" }, style = MaterialTheme.typography.titleMedium)
                        if (entry.detail.isNotBlank()) Text(entry.detail, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Chapter ${entry.section + 1} - ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.stamp))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton({ store.change { it.writableDatabase.execSQL("DELETE FROM journal WHERE id=?", arrayOf(entry.id)) } }) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}
