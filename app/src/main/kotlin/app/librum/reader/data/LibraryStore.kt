package app.librum.reader.data

import android.content.Context
import android.net.Uri
import app.librum.reader.Book
import app.librum.reader.BookFiles
import app.librum.reader.Edition
import app.librum.reader.Library
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A message for the snackbar, with an optional action such as undoing a removal. */
class Notice(val text: String, val action: String? = null, val act: (() -> Unit)? = null)

/**
 * The library as observable state on top of the SQLite core. Every write runs on one background
 * sequence and ends by republishing, so screens only ever read flows.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryStore(context: Context) {
    private val app = context.applicationContext
    private val db = Library.get(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val io = Dispatchers.IO.limitedParallelism(1)

    /** Null until the first database read; an empty list means a loaded, empty library. */
    private val _books = MutableStateFlow<List<Book>?>(null)
    val books: StateFlow<List<Book>?> = _books.asStateFlow()

    private val _shelves = MutableStateFlow<List<String>>(emptyList())
    val shelves: StateFlow<List<String>> = _shelves.asStateFlow()

    private val _marks = MutableStateFlow<List<Library.Mark>>(emptyList())
    val marks: StateFlow<List<Library.Mark>> = _marks.asStateFlow()

    /** Files done and files total for the import running now; idle when null. */
    private val _importProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val importProgress: StateFlow<Pair<Int, Int>?> = _importProgress.asStateFlow()

    /** Milliseconds read per ISO day, and per book. Refreshed when a screen asks for them. */
    private val _daily = MutableStateFlow<Map<String, Long>>(emptyMap())
    val daily: StateFlow<Map<String, Long>> = _daily.asStateFlow()
    private val _byBook = MutableStateFlow<Map<String, Long>>(emptyMap())
    val byBook: StateFlow<Map<String, Long>> = _byBook.asStateFlow()

    private val _notices = Channel<Notice>(Channel.BUFFERED)
    val notices: ReceiveChannel<Notice> = _notices

    init {
        refresh()
    }

    fun refresh() {
        scope.launch(io) { reload() }
    }

    private fun reload() {
        _shelves.value = db.shelves()
        _marks.value = db.marks(null, null)
        _books.value = db.books()
    }

    /** Runs [change] on the write sequence, then republishes the library. */
    fun change(change: (Library) -> Unit) {
        scope.launch(io) {
            change(db)
            reload()
        }
    }

    fun refreshStats() {
        scope.launch(io) {
            _daily.value = db.dailyTotals()
            _byBook.value = db.bookTotals()
        }
    }

    fun import(files: List<Uri>) {
        if (files.isEmpty() || !_importProgress.compareAndSet(null, 0 to files.size)) return
        scope.launch(io) {
            val lines = mutableListOf<String>()
            files.forEachIndexed { index, uri ->
                lines += try {
                    BookFiles.importUri(app, uri)
                } catch (e: Exception) {
                    "Could not import book: ${e.message ?: "Cannot read this file."}"
                }
                _importProgress.value = index + 1 to files.size
            }
            reload()
            _importProgress.value = null
            _notices.send(Notice(lines.joinToString("\n")))
        }
    }

    fun createShelf(name: String, then: (Boolean) -> Unit = {}) {
        scope.launch(io) {
            val created = name.isNotBlank() && db.createShelf(name.trim())
            reload()
            if (!created) _notices.send(Notice("A shelf needs a name that is not already in use."))
            withContext(Dispatchers.Main) { then(created) }
        }
    }

    fun move(book: String, shelf: String?) = change { it.move(book, shelf) }

    fun setStatus(book: String, status: Int) = change { it.status(book, status) }

    fun remove(book: String) = change { it.remove(book) }

    fun opened(book: String) = change { it.opened(book) }

    fun saveMark(mark: Library.Mark) =
        change { it.mark(mark.book, mark.section, mark.start, mark.end, mark.quote, mark.note) }

    fun deleteMark(mark: Library.Mark) {
        change { it.removeMark(mark.id) }
        scope.launch { _notices.send(Notice("Saved place removed", "Undo") { saveMark(mark) }) }
    }

    fun setNote(mark: Library.Mark, note: String) = change { it.editMark(mark.id, note) }

    /** [anchor] is a character offset in text books and a 0–10000 scroll position in PDFs. */
    fun savePosition(book: Book, section: Int, anchor: Int, percent: Int) {
        scope.launch(io) {
            val books = _books.value ?: return@launch
            val previous = books.firstOrNull { it.id == book.id } ?: return@launch
            if (previous.section == section && previous.anchor == anchor && previous.percent == percent) return@launch
            db.position(book.id, section, anchor, percent)
            val updated = db.book(book.id) ?: return@launch
            _books.value = books.map { if (it.id == book.id) updated else it }
        }
    }

    fun recordTime(book: String, elapsedMillis: Long) {
        if (elapsedMillis <= 0) return
        val end = System.currentTimeMillis()
        scope.launch(io) { db.recordTime(book, elapsedMillis, end) }
    }

    fun directory(book: String): File = db.directory(book)

    /** Reads one section of a text book. Must be called from a coroutine. */
    suspend fun chapter(book: String, section: Int): Edition.Chapter = withContext(io) { db.chapter(book, section) }

    suspend fun contents(book: String): List<String> = withContext(io) { db.contents(book) }
}
