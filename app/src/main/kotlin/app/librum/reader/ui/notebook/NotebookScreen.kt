@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.notebook

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.FileProvider
import app.librum.reader.Book
import app.librum.reader.Library
import app.librum.reader.data.LibraryStore
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.reader.HighlightInks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Bookmarks, highlights and notes, kept in the order they were last touched and grouped by book.
 * Swipe a card to remove it; open the menu to rewrite its note.
 */
@Composable
fun NotebookScreen(store: LibraryStore, onOpen: (Library.Mark) -> Unit) {
    val marks by store.marks.collectAsStateWithLifecycle()
    val books by store.books.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Library.Mark?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf("recent") }
    var sortMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val known = remember(books) { books.orEmpty().associateBy { it.id } }
    val grouped = remember(marks, known, query, filter, sort) {
        marks
            .filter { known.containsKey(it.book) }
            .filter {
                when (filter) {
                    1 -> it.bookmark()
                    2 -> !it.bookmark() && it.note.isEmpty()
                    3 -> it.note.isNotEmpty() && !it.bookmark()
                    else -> true
                }
            }
            .filter {
                val needle = query.trim()
                needle.isEmpty() || it.quote.contains(needle, true) || it.note.contains(needle, true) ||
                    known[it.book]?.title?.contains(needle, true) == true
            }
            .let { list ->
                when (sort) {
                    "book" -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { known[it.book]?.title ?: it.book })
                    "type" -> list.sortedWith(
                        compareBy<Library.Mark> { if (it.bookmark()) 0 else if (it.note.isNotEmpty()) 2 else 1 }
                            .thenByDescending { it.id },
                    )
                    else -> list
                }
            }
            .groupBy { it.book }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(notesMarkdown(marks, known)) }
            }
        }
    }
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text("Notebook", style = MaterialTheme.typography.displaySmall) },
                actions = {
                    IconButton(onClick = {
                        searching = !searching
                        if (!searching) query = ""
                    }) {
                        Icon(
                            if (searching) LibrumIcons.Close else LibrumIcons.Search,
                            contentDescription = if (searching) "Close search" else "Search saved places",
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(LibrumIcons.Sliders, contentDescription = "Sort saved places")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf("recent" to "Recent first", "book" to "By book", "type" to "By type").forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(if (sort == value) "$label ✓" else label) },
                                    onClick = {
                                        sort = value
                                        sortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = { export.launch("Librum notes.md") }, enabled = marks.isNotEmpty()) {
                        Icon(LibrumIcons.Share, contentDescription = "Export notes")
                    }
                },
                scrollBehavior = behavior,
            )
        },
    ) { padding ->
        if (marks.isEmpty()) {
            EmptyNotebook(Modifier.fillMaxSize().padding(padding))
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            ) {
                item(key = "controls") {
                    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                        if (searching) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Search quotes, notes, books") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            )
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("All", "Bookmarks", "Highlights", "Notes").forEachIndexed { index, label ->
                                FilterChip(
                                    selected = filter == index,
                                    onClick = { filter = index },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
                if (grouped.isEmpty()) {
                    item(key = "none") {
                        Text(
                            "Nothing matches this search or filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                grouped.forEach { (bookId, saved) ->
                    val book = known.getValue(bookId)
                    item(key = "book-$bookId") { BookHeading(book, saved.size) }
                    items(saved, key = { it.id }) { mark ->
                        SavedPlace(
                            mark = mark,
                            book = book,
                            onOpen = { onOpen(mark) },
                            onEdit = { editing = mark },
                            onRemove = { store.deleteMark(mark) },
                        )
                    }
                }
            }
        }
    }

    editing?.let { mark ->
        NoteEditorSheet(
            title = "Edit note",
            quote = mark.quote,
            note = mark.note,
            onSave = {
                store.setNote(mark, it)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

/** A plain Markdown copy of every saved place, ready for another app or a backup folder. */
private fun notesMarkdown(marks: List<Library.Mark>, books: Map<String, Book>): String = buildString {
    appendLine("# Librum notes")
    appendLine()
    marks.groupBy { it.book }.forEach { (id, saved) ->
        val book = books[id] ?: return@forEach
        appendLine("## ${book.title}${if (book.author.isNotBlank()) " — ${book.author}" else ""}")
        appendLine()
        saved.forEach { mark ->
            val kind = if (mark.bookmark()) "Bookmark" else if (mark.note.isNotEmpty()) "Note" else "Highlight"
            appendLine("- **$kind** · chapter ${mark.section + 1}")
            if (mark.quote.isNotBlank()) mark.quote.trim().lines().forEach { appendLine("  > $it") }
            if (mark.note.isNotBlank()) appendLine("  - ${mark.note.trim()}")
        }
        appendLine()
    }
}

@Composable
private fun EmptyNotebook(modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                LibrumIcons.Notebook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Text(
            "Nothing saved yet",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            "Long-press a passage while reading to keep a highlight, or tap the bookmark to save your place. Notes and highlights gather here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun BookHeading(book: Book, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(book, Modifier.width(28.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                book.title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "$count saved ${if (count == 1) "place" else "places"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One saved passage. Swipe it away to remove, or open its menu to rewrite the note. */
@Composable
private fun SavedPlace(mark: Library.Mark, book: Book, onOpen: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val state = rememberSwipeToDismissBoxState()
    val shape = MaterialTheme.shapes.medium
    val context = LocalContext.current

    SwipeToDismissBox(
        state = state,
        modifier = Modifier.padding(bottom = 10.dp),
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onRemove() },
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    LibrumIcons.Trash,
                    contentDescription = "Remove saved place",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        Surface(
            onClick = onOpen,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 4.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when {
                            mark.bookmark() -> LibrumIcons.BookmarkFilled
                            mark.note.isNotEmpty() -> LibrumIcons.Note
                            else -> LibrumIcons.Pen
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    if (!mark.bookmark() && mark.quote.isNotBlank()) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(HighlightInks[mark.color.coerceIn(0, HighlightInks.lastIndex)]),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        when {
                            mark.bookmark() -> if (book.pdf()) "Page bookmark" else "Bookmark"
                            mark.note.isNotEmpty() -> "Note"
                            else -> "Highlight"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(LibrumIcons.More, contentDescription = "More actions", modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit note") },
                                leadingIcon = { Icon(LibrumIcons.Pen, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onEdit()
                                },
                            )
                            if (mark.quote.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Share quote") },
                                    leadingIcon = { Icon(LibrumIcons.Quote, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        shareQuote(context, mark, book)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Remove") },
                                leadingIcon = { Icon(LibrumIcons.Trash, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onRemove()
                                },
                            )
                        }
                    }
                }
                if (mark.quote.isNotBlank()) {
                    BasicText(
                        text = mark.quote.trim(),
                        style = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            lineHeight = 25.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                        ),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 12.dp, top = 2.dp),
                    )
                }
                if (mark.note.isNotBlank()) {
                    Row(Modifier.padding(top = 10.dp, end = 12.dp)) {
                        Icon(
                            LibrumIcons.Note,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 2.dp).size(15.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            mark.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    mark.location + if (book.pdf()) "" else " · chapter ${mark.section + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp, end = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun NoteEditorSheet(title: String, quote: String, note: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(note) { mutableStateOf(note) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (quote.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) {
                    BasicText(
                        text = quote,
                        style = TextStyle(
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(4000) },
                label = { Text("Your note") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = { onSave(text.trim()) }) { Text("Save note") }
            }
        }
    }
}

/** Draws a passage as a square card and hands it to the share sheet. */
private fun shareQuote(context: Context, mark: Library.Mark, book: Book) {
    val side = 1080
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFF16473F.toInt())
    val pad = 120f
    val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF7E6AC.toInt()
        textSize = 46f
        typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    }
    val quote = "“${mark.quote.trim()}”"
    val layout = StaticLayout.Builder.obtain(quote, 0, quote.length, quotePaint, (side - pad * 2).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(0f, 1.2f)
        .setIncludePad(false)
        .build()
    canvas.save()
    canvas.translate(pad, (side - layout.height) / 2f - 40f)
    layout.draw(canvas)
    canvas.restore()
    val caption = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD7E9BB.toInt()
        textSize = 34f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(book.title, side / 2f, side - 190f, caption)
    caption.textSize = 26f
    caption.color = 0x99D7E9BB.toInt()
    canvas.drawText(book.author, side / 2f, side - 140f, caption)
    canvas.drawText("Librum", side / 2f, side - 80f, caption)
    val file = File(context.cacheDir, "quote.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Share quote"))
}
