package app.librum.reader.ui.library

import android.util.LruCache
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.librum.reader.Book
import app.librum.reader.BookFiles
import app.librum.reader.Library
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

private val Inks = arrayOf(
    arrayOf(Color(0xFF244B57), Color(0xFFF7E6AC), Color(0xFF72ABAC)),
    arrayOf(Color(0xFF47395B), Color(0xFFF4DAB3), Color(0xFFB39496)),
    arrayOf(Color(0xFF36523D), Color(0xFFF8EAB8), Color(0xFFD69167)),
)

/** Cover images decoded once and shared by every place a book appears. */
private val ArtCache = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/** Drops decoded covers after a restore or a cover change. */
fun clearJacketCache() = ArtCache.evictAll()

/**
 * An original jacket for a book without cover art, or the cover the publisher supplied. The
 * artwork is drawn in a 144 x 206 design space; text is measured at its real size to stay sharp.
 */
@Composable
fun Jacket(book: Book, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val art by key(book.id, book.cover) {
        val cacheKey = "${book.id}:${book.cover}"
        produceState<ImageBitmap?>(ArtCache.get(cacheKey)) {
            if (book.cover.isNotEmpty() && value == null) {
                val loaded = withContext(Dispatchers.IO) {
                    BookFiles.image(File(Library.get(context).directory(book.id), book.cover), 480)?.asImageBitmap()
                }
                if (loaded != null) {
                    ArtCache.put(cacheKey, loaded)
                    value = loaded
                }
            }
        }
    }
    val measurer = rememberTextMeasurer()
    val ink = Inks[book.design.coerceIn(0, Inks.lastIndex)]

    androidx.compose.foundation.layout.Spacer(
        modifier
            .aspectRatio(144f / 206f)
            .graphicsLayer {
                shape = RoundedCornerShape(size.width * 0.035f)
                clip = true
            }
            .drawWithCache {
                val s = size.width / 144f
                val brand = measurer.measure(
                    AnnotatedString("L I B R U M"),
                    TextStyle(color = ink[1], fontSize = (5.5f * s).toSp(), fontWeight = FontWeight.Medium),
                )
                val title = measurer.measure(
                    AnnotatedString(book.title),
                    TextStyle(
                        color = ink[1],
                        fontSize = ((if (book.title.length > 28) 13 else 16) * s).toSp(),
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                    ),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 3,
                    constraints = Constraints(maxWidth = (118 * s).roundToInt()),
                )
                val author = if (book.author.length > 29) book.author.substring(0, 28) + "…" else book.author
                val by = measurer.measure(AnnotatedString(author), TextStyle(color = ink[1], fontSize = (6.5f * s).toSp()))

                onDrawBehind {
                    drawRect(ink[0])
                    val image = art
                    if (image != null) {
                        val fit = min(size.width / image.width, size.height / image.height)
                        val w = (image.width * fit).roundToInt()
                        val h = (image.height * fit).roundToInt()
                        drawImage(
                            image,
                            dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                            dstSize = IntSize(w, h),
                        )
                    } else {
                        scale(s, s, pivot = Offset.Zero) { illustrate(book.design, ink) }
                        drawText(brand, topLeft = Offset(73 * s - brand.size.width / 2f, 15 * s - brand.firstBaseline))
                        drawText(title, topLeft = Offset(14 * s, 24 * s))
                        drawText(by, topLeft = Offset(73 * s - by.size.width / 2f, 195 * s - by.firstBaseline))
                        drawRect(ink[2], Offset(7 * s, 5 * s), Size(132 * s, 196 * s), style = Stroke(0.6f * s))
                        drawRect(Color(0x2A000000), Offset.Zero, Size(5 * s, 206 * s))
                    }
                }
            },
    )
}

private fun DrawScope.poly(vararg xy: Float, color: Color) {
    val path = Path()
    path.moveTo(xy[0], xy[1])
    var i = 2
    while (i < xy.size) {
        path.lineTo(xy[i], xy[i + 1])
        i += 2
    }
    path.close()
    drawPath(path, color)
}

/** The three jacket illustrations, in design units. */
private fun DrawScope.illustrate(design: Int, ink: Array<Color>) {
    val (ground, light, accent) = ink
    when (design) {
        0 -> {
            drawCircle(light, 15f, Offset(95f, 90f))
            poly(11f, 153f, 41f, 140f, 55f, 146f, 85f, 128f, 134f, 140f, 134f, 172f, 11f, 172f, color = accent)
            poly(40f, 142f, 46f, 102f, 53f, 102f, 58f, 144f, color = light)
            drawRect(light, Offset(44f, 96f), Size(11f, 6f))
            poly(42f, 96f, 49.5f, 89f, 57f, 96f, color = light)
            drawRect(ground, Offset(48f, 97f), Size(3f, 4f))
            drawRect(ground, Offset(48f, 116f), Size(2f, 5f))
            for (i in 0 until 8) {
                val wave = Path()
                wave.moveTo(10f, 145f + i * 4f)
                repeat(5) { wave.relativeQuadraticTo(11f, -5f + i * 0.3f, 25f, 0f) }
                drawPath(wave, if (i % 3 == 0) light else ground, style = Stroke(0.9f))
            }
            for (i in 0 until 3) {
                val x = 68f + i * 8f
                val y = 85f - i * 3f
                val bird = Path()
                bird.moveTo(x - 3f, y)
                bird.quadraticTo(x, y - 2f, x + 2f, y + 1f)
                bird.quadraticTo(x + 4f, y - 2f, x + 7f, y - 1f)
                drawPath(bird, accent, style = Stroke(1f, cap = StrokeCap.Round))
            }
        }

        1 -> {
            drawCircle(light, 14f, Offset(100f, 94f))
            drawCircle(ground, 14f, Offset(94f, 90f))
            for (i in 0 until 6) {
                val x = 12f + i * 20f
                val top = 110f + (i * 17) % 33f
                poly(x, 176f, x, top, x + 8f, top - 9f, x + 18f, top, x + 18f, 176f, color = if (i % 2 == 0) accent else light)
                for (row in 0 until 3) for (col in 0 until 2) {
                    drawRect(
                        if ((i + col + row) % 4 == 0) light else ground,
                        Offset(x + 3f + 8f * col, top + 5f + row * 11f),
                        Size(3f, 6f),
                    )
                }
            }
            repeat(3) { drawLine(accent, Offset(12f, 179f + it * 2f), Offset(132f, 179f + it * 2f), 0.8f) }
        }

        else -> {
            for (tree in 0 until 3) {
                val x = 36f + tree * 36f
                val y = if (tree == 1) 84f else 98f
                drawLine(light, Offset(x, y + 7f), Offset(x, 170f), 2f)
                for (i in 0 until 4) {
                    val yy = y + 13f * i
                    drawLine(light, Offset(x, yy + 17f), Offset(x - 13f, yy), 1.1f)
                    drawLine(light, Offset(x, yy + 13f), Offset(x + 11f, yy - 2f), 1.1f)
                    drawCircle(accent, 4f, Offset(x - 13f, yy + 2f))
                    drawCircle(accent, 3.4f, Offset(x + 11f, yy))
                }
            }
            for (i in 0 until 4) {
                drawArc(light, 184f, 168f, false, Offset(12f, 164f + i * 3f), Size(120f, 14f), style = Stroke(1f))
            }
        }
    }
}
