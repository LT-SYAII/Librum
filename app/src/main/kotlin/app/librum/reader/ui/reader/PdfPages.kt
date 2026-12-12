package app.librum.reader.ui.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import app.librum.reader.Book
import app.librum.reader.BookFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/** PdfRenderer opens the file for every page, so renders take turns and recent pages are reused. */
@OptIn(ExperimentalCoroutinesApi::class)
private val PdfIO = Dispatchers.IO.limitedParallelism(1)

private object RenderedPages {
    private val pages = object : LinkedHashMap<String, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>) = size > 4
    }

    @Synchronized fun get(key: String): ImageBitmap? = pages[key]

    @Synchronized fun put(key: String, bitmap: ImageBitmap) {
        pages[key] = bitmap
    }
}

/** A PDF read as one continuous column of pages that keeps its printed layout. */
@Composable
fun PdfBook(
    book: Book,
    directory: File,
    zoom: Int,
    spread: Boolean,
    pageWidth: Int,
    viewportHeight: Int,
    state: LazyListState,
    onTap: (Float, Float) -> Unit,
    onMeasured: (Int, Int) -> Unit,
    onError: (String) -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val columns = if (spread) 2 else 1
    val width = (pageWidth / columns) * (zoom + 1)
    val rows = (book.count + columns - 1) / columns
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().pointerInput(book.id) {
        detectTapGestures { tap(it.x, size.width.toFloat()) }
    }) {
        items(count = rows, key = { "${book.id}:$it:$width:$columns" }) { row ->
            Row(Modifier.fillMaxWidth()) {
                for (column in 0 until columns) {
                    val index = row * columns + column
                    if (index < book.count) {
                        Box(Modifier.weight(1f)) {
                            PdfPage(book, directory, index, width, viewportHeight, zoom, onMeasured, onError)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(
    book: Book, directory: File, index: Int, renderWidth: Int, viewportHeight: Int, zoom: Int,
    onMeasured: (Int, Int) -> Unit, onError: (String) -> Unit,
) {
    val key = "${book.id}:$index:$renderWidth"
    val bitmap by produceState<ImageBitmap?>(RenderedPages.get(key), key) {
        if (value == null) {
            try {
                value = withContext(PdfIO) {
                    BookFiles.pdfPage(File(directory, "source"), index, renderWidth).asImageBitmap().also { RenderedPages.put(key, it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError("Could not read page ${index + 1}: ${e.message ?: "PDF rendering failed."}")
            }
        }
    }
    val ratio = bitmap?.let { it.height.toFloat() / it.width } ?: 1.4142f
    val height = (renderWidth * ratio).roundToInt().coerceAtLeast(viewportHeight)
    LaunchedEffect(bitmap, renderWidth, viewportHeight) { if (bitmap != null) onMeasured(index, height) }
    val width = with(LocalDensity.current) { renderWidth.toDp() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(with(LocalDensity.current) { height.toDp() })
            .horizontalScroll(rememberScrollState(), enabled = zoom > 0),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Page ${index + 1}",
                modifier = Modifier.width(width),
                contentScale = ContentScale.FillWidth,
            )
        } else {
            Box(Modifier.width(width).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0x14000000)))
        }
    }
}
