package app.librum.reader.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.librum.reader.Book
import app.librum.reader.Library
import org.json.JSONObject

fun Book.meta(): JSONObject = runCatching { JSONObject(metadata) }.getOrElse { JSONObject() }
fun Book.favorite(): Boolean = meta().optBoolean("favorite")
fun Book.pinned(): Boolean = meta().optBoolean("pinned")
fun Book.series(): String = meta().optString("series")
fun Book.genre(): String = meta().optString("genre")
fun Book.synopsis(): String = meta().optString("synopsis")
fun Book.rating(): Int = meta().optInt("rating")
fun Book.seriesIndex(): Int = meta().optInt("seriesIndex")

const val SmartReading = "\u0000Reading"
const val SmartFinished = "\u0000Finished"
const val SmartUnopened = "\u0000Unopened"
const val SmartFavorites = "\u0000Favorites"

/** Metadata saved as JSON in the book row, so the original file stays untouched. */
fun Library.editMetadata(id: String, change: (JSONObject) -> Unit) {
    val book = book(id) ?: return
    val data = runCatching { JSONObject(book.metadata) }.getOrElse { JSONObject() }
    change(data)
    writableDatabase.execSQL("UPDATE books SET metadata=?,changed=? WHERE id=?", arrayOf(data.toString(), System.currentTimeMillis(), id))
}

fun Library.purgeRemoved() {
    val ids = mutableListOf<String>()
    readableDatabase.rawQuery("SELECT id FROM books WHERE removed!=0", null).use { c -> while (c.moveToNext()) ids += c.getString(0) }
    ids.forEach(::remove)
}

/** Lists readable documents inside a folder the user granted access to. */
fun folderDocuments(context: Context, tree: Uri): List<Uri> {
    val resolver = context.contentResolver
    val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(root))
    val result = mutableListOf<Uri>()
    resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { cursor ->
        while (cursor.moveToNext() && result.size < 100) {
            val name = cursor.getString(1).orEmpty().lowercase()
            if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) continue
            if (name.endsWith(".epub") || name.endsWith(".pdf") || name.endsWith(".txt")) {
                result += DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
            }
        }
    }
    return result
}

fun backupJson(books: List<Book>, marks: List<Library.Mark>, daily: Map<String, Long>): String {
    val root = JSONObject()
    val list = org.json.JSONArray()
    books.forEach { b ->
        list.put(JSONObject().put("id", b.id).put("title", b.title).put("author", b.author).put("status", b.status)
            .put("percent", b.percent).put("section", b.section).put("anchor", b.anchor).put("shelf", b.shelf ?: JSONObject.NULL)
            .put("metadata", b.meta()).put("added", b.added).put("changed", b.changed))
    }
    val m = org.json.JSONArray()
    marks.forEach { x -> m.put(JSONObject().put("book", x.book).put("section", x.section).put("start", x.start).put("end", x.end)
        .put("quote", x.quote).put("note", x.note).put("color", x.color)) }
    root.put("format", "librum-export-1").put("exported", System.currentTimeMillis()).put("books", list).put("marks", m)
    val d = JSONObject(); daily.forEach { (k, v) -> d.put(k, v) }
    root.put("activity", d)
    return root.toString(2)
}

fun notesJson(books: Map<String, Book>, marks: List<Library.Mark>): String {
    val root = JSONObject().put("format", "librum-notes-1").put("exported", System.currentTimeMillis())
    val list = org.json.JSONArray()
    marks.forEach { x -> list.put(JSONObject().put("book", books[x.book]?.title ?: x.book).put("quote", x.quote).put("note", x.note)
        .put("chapter", x.section + 1).put("start", x.start).put("end", x.end).put("color", x.color)) }
    return root.put("marks", list).toString(2)
}
