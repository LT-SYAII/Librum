package app.librum.reader.data

import android.content.Context
import android.net.Uri
import app.librum.reader.Book
import app.librum.reader.BookFiles
import app.librum.reader.ContinueWidget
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
    val trash = MutableStateFlow<List<Book>>(emptyList())
    val privateShelf = MutableStateFlow(false)
    val activity = MutableStateFlow<List<ReadingDay>>(emptyList())
    val sessions = MutableStateFlow<List<Session>>(emptyList())
    val completions = MutableStateFlow<List<Pair<String,Long>>>(emptyList())
    val journal = MutableStateFlow<List<Entry>>(emptyList())
    val options = app.getSharedPreferences("library", 0)
    private val preferencesRevision = MutableStateFlow(0)
    val revision = preferencesRevision.asStateFlow()
    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> preferencesRevision.value++ }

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
        options.registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    fun refresh() {
        scope.launch(io) { reload() }
    }

    private fun reload() {
        val all = db.books()
        trash.value = all.filter { it.removed != 0L && (!it.hidden || privateShelf.value) }.sortedByDescending { it.removed }
        val visible = if (privateShelf.value) all.filter { it.removed == 0L && it.hidden }
            else all.filter { it.removed == 0L && !it.hidden }
        val ids = visible.map { it.id }.toSet()
        _shelves.value = db.shelves()
        _marks.value = db.marks(null, null).filter { it.book in ids }
        journal.value = db.rows("SELECT * FROM journal ORDER BY stamp DESC") {
            Entry(getLong(0), getString(1), getInt(2), getString(3), getString(4), getString(5), getLong(6))
        }.filter { it.book in ids }
        _books.value = visible
        loadStats(ids)
        ContinueWidget.refresh(app)
    }

    /** Runs [change] on the write sequence, then republishes the library. */
    fun change(change: (Library) -> Unit) {
        scope.launch(io) {
            change(db)
            reload()
        }
    }

    fun refreshStats() {
        scope.launch(io) { loadStats(_books.value.orEmpty().map { it.id }.toSet()) }
    }

    private fun loadStats(ids: Set<String>) {
        val days = db.rows("SELECT book,day,millis FROM activity ORDER BY day DESC") {
            ReadingDay(getString(0),getString(1),getLong(2))
        }.filter { it.book in ids }
        activity.value = days
        _daily.value = days.groupBy { it.day }.mapValues { it.value.sumOf(ReadingDay::millis) }
        _byBook.value = days.groupBy { it.book }.mapValues { it.value.sumOf(ReadingDay::millis) }
        sessions.value = db.rows("SELECT * FROM sessions ORDER BY started DESC") {
            Session(getString(0),getLong(1),getLong(2),getInt(3),getInt(4))
        }.filter { it.book in ids }
        completions.value = db.rows("SELECT * FROM completions ORDER BY stamp DESC") { getString(0) to getLong(1) }.filter { it.first in ids }
    }

    fun setPrivate(open: Boolean) {
        privateShelf.value = open
        if (!open) {
            _books.value = _books.value?.filterNot { it.hidden }
            trash.value = emptyList()
            journal.value = emptyList()
            _marks.value = emptyList()
            sessions.value = emptyList()
            activity.value = emptyList()
        }
        refresh()
    }

    fun entry(book: String, section: Int, kind: String, term: String, detail: String) = change {
        it.writableDatabase.execSQL("INSERT INTO journal(book,section,kind,term,detail,stamp) VALUES(?,?,?,?,?,?)",
            arrayOf(book,section,kind,term,detail,System.currentTimeMillis()))
    }

    fun notify(message: String) { scope.launch { _notices.send(Notice(message)) } }
    suspend fun <T> exclusive(block: (Library) -> T): T = withContext(io) { block(db) }

    fun import(files: List<Uri>, announceUnchanged: Boolean = true) {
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
            val shown = if (announceUnchanged) lines else lines.filterNot { it.endsWith("is already in your library.") }
            if (shown.isNotEmpty()) _notices.send(Notice(shown.joinToString("\n")))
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

    fun remove(book: String) = change { it.writableDatabase.execSQL("UPDATE books SET removed=? WHERE id=?", arrayOf(System.currentTimeMillis(),book)) }
    fun restoreBook(book: Book) = change { it.writableDatabase.execSQL("UPDATE books SET removed=0 WHERE id=?", arrayOf(book.id)) }
    fun purgeBook(book: Book) = change { it.remove(book.id) }
    fun editMeta(book: String, change: (org.json.JSONObject) -> Unit) = change { it.editMetadata(book, change) }
    fun setHidden(book: String, hidden: Boolean) = change {
        it.writableDatabase.execSQL("UPDATE books SET hidden=?,changed=? WHERE id=?", arrayOf(if (hidden) 1 else 0, System.currentTimeMillis(), book))
    }

    fun opened(book: String) = change { it.opened(book) }

    fun saveMark(mark: Library.Mark) =
        change { it.mark(mark.book, mark.section, mark.start, mark.end, mark.quote, mark.note, mark.color) }

    fun deleteMark(mark: Library.Mark) {
        change { it.removeMark(mark.id) }
        scope.launch { _notices.send(Notice("Saved place removed", "Undo") { saveMark(mark) }) }
    }

    fun setNote(mark: Library.Mark, note: String) = change { it.editMark(mark.id, note) }

    fun editDetails(book: String, title: String, author: String) = change { it.details(book, title, author) }

    fun setCover(book: String, cover: String) = change { it.cover(book, cover) }

    /** Writes the whole library into [target] as a zip the user chose. */
    fun backup(target: Uri, then: (Boolean) -> Unit = {}) {
        scope.launch(io) {
            val ok = runCatching {
                app.contentResolver.openOutputStream(target)?.use { db.backup(it) } ?: error("The destination could not be opened")
            }.isSuccess
            _notices.send(Notice(if (ok) "Library backed up" else "The library could not be backed up"))
            withContext(Dispatchers.Main) { then(ok) }
        }
    }

    /** Replaces the library with the zip at [source]. The caller confirms before this runs. */
    fun restore(source: Uri, then: (Boolean) -> Unit = {}) {
        scope.launch(io) {
            val ok = runCatching {
                app.contentResolver.openInputStream(source)?.use { db.restore(it) } ?: error("The backup could not be opened")
            }.isSuccess
            if (ok) reload()
            _notices.send(Notice(if (ok) "Library restored" else "The library could not be restored"))
            withContext(Dispatchers.Main) { then(ok) }
        }
    }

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

    fun recordTime(book: String, elapsedMillis: Long, started: Long, section: Int, words: Int) {
        if (elapsedMillis <= 0) return
        val end = System.currentTimeMillis()
        scope.launch(io) {
            db.recordTime(book, elapsedMillis, end)
            db.writableDatabase.execSQL("INSERT OR IGNORE INTO sessions VALUES(?,?,0,?,0)", arrayOf(book,started,section))
            db.writableDatabase.execSQL("UPDATE sessions SET duration=duration+?,section=?,words=words+? WHERE book=? AND started=?",
                arrayOf(elapsedMillis,section,words,book,started))
        }
    }

    fun directory(book: String): File = db.directory(book)

    /** Reads one section of a text book. Must be called from a coroutine. */
    suspend fun chapter(book: String, section: Int): Edition.Chapter = withContext(io) { db.chapter(book, section) }

    suspend fun contents(book: String): List<String> = withContext(io) { db.contents(book) }
}

data class ReadingDay(val book:String,val day:String,val millis:Long)
data class Session(val book:String,val started:Long,val duration:Long,val section:Int,val words:Int)
data class Entry(val id:Long,val book:String,val section:Int,val kind:String,val term:String,val detail:String,val stamp:Long)

private fun <T> Library.rows(sql:String, read:android.database.Cursor.()->T):List<T> =
    readableDatabase.rawQuery(sql,null).use { cursor -> buildList { while(cursor.moveToNext()) add(cursor.read()) } }
