@file:OptIn(ExperimentalTextApi::class)

package app.librum.reader.ui.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.librum.reader.BookFiles
import app.librum.reader.data.Face
import app.librum.reader.data.ReaderColors
import app.librum.reader.data.ReaderSettings
import app.librum.reader.data.Spacing
import app.librum.reader.ui.theme.Literata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** The object-replacement character that marks an illustration in a chapter's text. */
const val Picture = '\uFFFC'

/** Highlight inks offered in the reader, in the order saved in the database. */
val HighlightInks = listOf(Color(0xFFE8D88D), Color(0xFFCFE3AE), Color(0xFFF2C9AE))
val HighlightNames = listOf("Ochre", "Sage", "Clay")

/** A saved passage and the colour it was marked with. */
class Passage(val range: IntRange, val color: Color)

/** Font files imported by the reader, decoded once per process. */
private val CustomFonts = ConcurrentHashMap<String, FontFamily>()

fun customFontFamily(path: String): FontFamily? {
    if (path.isEmpty() || !File(path).isFile) return null
    return CustomFonts.getOrPut(path) { FontFamily(Font(File(path))) }
}

/**
 * The reader's type. Every attribute is spelled out so that layout in the composable and layout in
 * [paginate] come from exactly the same style.
 */
fun readerTextStyle(settings: ReaderSettings, colors: ReaderColors): TextStyle = TextStyle(
    color = colors.ink,
    fontSize = settings.size.sp,
    lineHeight = (settings.size * Spacing.leading(settings.spacing)).sp,
    fontFamily = customFontFamily(settings.customFont) ?: when (settings.face) {
        Face.SANS -> FontFamily.SansSerif
        Face.MONO -> FontFamily.Monospace
        else -> Literata
    },
    fontWeight = FontWeight(settings.weight),
    fontStyle = FontStyle.Normal,
    letterSpacing = 0.sp,
    textAlign = if (settings.justify) TextAlign.Justify else TextAlign.Start,
    hyphens = if (settings.hyphenate) Hyphens.Auto else Hyphens.None,
)

/** One chapter as the reader consumes it: plain text, its pictures, and their decoded images. */
class ChapterBody(val plain: String, val pictures: Map<Int, String>, val images: Map<String, ImageBitmap>)

suspend fun decodeImages(directory: File, pictures: Collection<String>, maxEdge: Int): Map<String, ImageBitmap> =
    withContext(Dispatchers.IO) {
        pictures.distinct().mapNotNull { name ->
            runCatching { BookFiles.image(File(directory, name), maxEdge)?.asImageBitmap() }
                .getOrNull()?.let { name to it }
        }.toMap()
    }

/** A page or a whole scroll section, ready for layout. */
class ReadingText(
    val annotated: AnnotatedString,
    val placeholders: List<AnnotatedString.Range<Placeholder>>,
    val inline: Map<String, InlineTextContent>,
)

/**
 * Builds the text for [range] of [body]. Illustrations never exceed [maxHeightPx], so each one
 * fits on a page of its own. [indent] indents the first line of every paragraph without moving
 * any character, so anchors and highlights keep their offsets.
 */
fun readingText(
    body: ChapterBody,
    range: IntRange,
    highlights: List<Passage>,
    density: Density,
    maxWidthPx: Int,
    maxHeightPx: Float,
    colors: ReaderColors,
    indent: TextUnit = 0.sp,
    gap: Int = 0,
): ReadingText {
    val base = range.first
    val text = body.plain.substring(base, range.last + 1)
    val inline = LinkedHashMap<String, InlineTextContent>()
    val placeholders = ArrayList<AnnotatedString.Range<Placeholder>>()
    val annotated = buildAnnotatedString {
        for (index in text.indices) {
            val picture = body.pictures[base + index]
            val image = picture?.let { body.images[it] }
            if (text[index] == Picture && picture != null && image != null) {
                val fit = minOf(1f, maxWidthPx.toFloat() / image.width, (maxHeightPx - 16f).coerceAtLeast(1f) / image.height)
                val width = with(density) { (image.width * fit).roundToInt().coerceAtLeast(1).toDp() }
                val height = with(density) { (image.height * fit).roundToInt().coerceAtLeast(1).toDp() }
                val placeholder = with(density) { Placeholder(width.toSp(), height.toSp(), PlaceholderVerticalAlign.TextCenter) }
                val start = length
                appendInlineContent(picture, Picture.toString())
                placeholders += AnnotatedString.Range(placeholder, start, length, picture)
                inline.putIfAbsent(
                    picture,
                    InlineTextContent(placeholder) {
                        Image(image, contentDescription = "Illustration", modifier = Modifier.size(width, height))
                    },
                )
            } else {
                append(text[index])
            }
        }
        if (indent.value > 0f || gap > 0) {
            var start = 0
            while (start < text.length) {
                var end = text.indexOf('\n', start)
                if (end < 0) end = text.length
                val beginsParagraph = start > 0 || base == 0 || body.plain[base - 1] == '\n'
                if (beginsParagraph && text.substring(start, end).any { !it.isWhitespace() }) {
                    addStyle(ParagraphStyle(textIndent = TextIndent(firstLine = indent)), start, end)
                } else if (gap > 0 && start == end) {
                    addStyle(ParagraphStyle(lineHeight = gap.sp), start, end + 1)
                }
                start = end + 1
            }
        }
        highlights.forEach { saved ->
            val start = (saved.range.first - base).coerceAtLeast(0)
            val end = (saved.range.last + 1 - base).coerceAtMost(length)
            if (end > start) addStyle(SpanStyle(background = saved.color.copy(alpha = if (colors.dark) 0.42f else 0.55f)), start, end)
        }
    }
    return ReadingText(annotated, placeholders, inline)
}

/**
 * Cuts laid-out text into ranges that each fit one page. Line breaks come from the same layout
 * engine the page composable uses, so a page never holds more than it can show.
 */
suspend fun paginate(
    text: ReadingText,
    style: TextStyle,
    width: Int,
    height: Int,
    resolver: FontFamily.Resolver,
    density: Density,
    layoutDirection: LayoutDirection,
): List<IntRange> = withContext(Dispatchers.Default) {
    val plain = text.annotated.text
    if (plain.isEmpty()) return@withContext listOf(plain.indices)
    val layout: TextLayoutResult = TextMeasurer(resolver, density, layoutDirection).measure(
        text = text.annotated,
        style = style,
        constraints = Constraints(minWidth = width, maxWidth = width),
        placeholders = text.placeholders,
        skipCache = true,
    )
    val pages = mutableListOf<IntRange>()
    var start = 0
    var top = 0f
    for (line in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(line)
        if (line > 0 && lineStart > start && layout.getLineBottom(line) - top > height) {
            pages += start until trimEnd(plain, start, lineStart)
            start = skipSpace(plain, lineStart)
            top = layout.getLineTop(line)
        }
    }
    if (start < plain.length) pages += start until trimEnd(plain, start, plain.length)
    pages.filter { !it.isEmpty() }.ifEmpty { listOf(0 until plain.length) }
}

private fun trimEnd(text: String, start: Int, end: Int): Int {
    var at = end
    while (at > start && text[at - 1].isWhitespace()) at--
    return at
}

private fun skipSpace(text: String, from: Int): Int {
    var at = from
    while (at < text.length && text[at].isWhitespace()) at++
    return at
}
