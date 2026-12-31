package app.librum.reader.data

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.librum.reader.Book
import app.librum.reader.Library

fun notesText(books: Map<String, Book>, marks: List<Library.Mark>): String = buildString {
    appendLine("Librum notes")
    appendLine()
    marks.groupBy { it.book }.forEach { (id, saved) ->
        val book = books[id] ?: return@forEach
        appendLine(book.title + if (book.author.isNotBlank()) " - ${book.author}" else "")
        saved.forEach { mark ->
            val kind = if (mark.bookmark()) "Bookmark" else if (mark.note.isNotBlank()) "Note" else "Highlight"
            appendLine("[$kind, chapter ${mark.section + 1}]")
            if (mark.quote.isNotBlank()) appendLine(mark.quote.trim())
            if (mark.note.isNotBlank()) appendLine("Note: ${mark.note.trim()}")
            appendLine()
        }
    }
}

fun writeNotesPdf(context: Context, uri: Uri, books: Map<String, Book>, marks: List<Library.Mark>): Boolean {
    val document = PdfDocument()
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16473F.toInt(); textSize = 20f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val heading = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1C302B.toInt(); textSize = 13f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF26332F.toInt(); textSize = 11f; typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    val meta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF576960.toInt(); textSize = 9f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val width = 595 - 96
    var pageNumber = 1
    var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
    var canvas = page.canvas
    var y = 52f
    fun newPage() {
        document.finishPage(page)
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        canvas = page.canvas
        y = 52f
    }
    fun draw(text: String, paint: TextPaint, after: Float) {
        if (text.isBlank()) return
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.18f)
            .setIncludePad(false)
            .build()
        var line = 0
        while (line < layout.lineCount) {
            if (y >= 790f) newPage()
            val top = layout.getLineTop(line)
            val room = 790f - y
            var end = line
            while (end < layout.lineCount && layout.getLineBottom(end) - top <= room) end++
            if (end == line) end++
            val bottom = layout.getLineBottom(end - 1)
            canvas.save()
            canvas.translate(48f, y - top)
            canvas.clipRect(0f, top.toFloat(), width.toFloat(), bottom.toFloat())
            layout.draw(canvas)
            canvas.restore()
            y += bottom - top
            line = end
            if (line < layout.lineCount) newPage()
        }
        y += after
    }
    draw("Librum notes", titlePaint, 8f)
    marks.groupBy { it.book }.forEach { (id, saved) ->
        val book = books[id] ?: return@forEach
        y += 8f
        draw(book.title + if (book.author.isNotBlank()) " - ${book.author}" else "", heading, 2f)
        saved.forEach { mark ->
            val kind = if (mark.bookmark()) "Bookmark" else if (mark.note.isNotBlank()) "Note" else "Highlight"
            val quote = mark.quote.trim()
            if (quote.isNotBlank()) draw("\u201C$quote\u201D", body, 2f)
            if (mark.note.isNotBlank()) draw(mark.note.trim(), body, 2f)
            draw("$kind - chapter ${mark.section + 1}", meta, 10f)
        }
    }
    document.finishPage(page)
    return runCatching {
        val stream = context.contentResolver.openOutputStream(uri) ?: error("No output stream")
        stream.use { document.writeTo(it) }
        true
    }.getOrDefault(false).also { document.close() }
}
