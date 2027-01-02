package app.librum.reader.ui.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.librum.reader.ui.motionMillis
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The run of letters, digits and joining apostrophes around [offset]. */
fun wordAround(text: CharSequence, offset: Int): IntRange {
    if (text.isEmpty()) return 0..0
    val at = offset.coerceIn(0, text.length - 1)
    fun part(c: Char) = c.isLetterOrDigit() || c == '\'' || c == '’'
    if (!part(text[at])) return at..at
    var start = at
    while (start > 0 && part(text[start - 1])) start--
    var end = at
    while (end < text.length - 1 && part(text[end + 1])) end++
    return start..end
}

/** A passage in the text the reader is showing, inclusive on both ends. */
@Stable
class SelectionState {
    var range: IntRange? by mutableStateOf(null)
        private set

    var dragging: Boolean by mutableStateOf(false)
        private set

    val active: Boolean get() = range != null

    fun start(text: CharSequence, offset: Int) {
        range = if (text.isEmpty()) null else wordAround(text, offset)
    }

    fun moveStart(to: Int) {
        val current = range ?: return
        range = to.coerceIn(0, current.last)..current.last
    }

    fun moveEnd(to: Int) {
        val current = range ?: return
        range = current.first..(to - 1).coerceAtLeast(current.first)
    }

    fun drag(value: Boolean) {
        dragging = value
    }

    fun clear() {
        range = null
        dragging = false
    }
}

/**
 * Reader text with a selection built for passages rather than for editing: long-press picks a
 * word, two handles extend it, and a small toolbar offers highlight, note and copy.
 */
@Composable
fun SelectableText(
    text: ReadingText,
    style: TextStyle,
    selection: SelectionState,
    accent: Color,
    ink: Color,
    paper: Color,
    modifier: Modifier = Modifier,
    onTap: (x: Float, width: Float) -> Unit = { _, _ -> },
    onAction: (action: String) -> Unit = {},
    onLayout: (TextLayoutResult) -> Unit = {},
    focusY: Float? = null,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val selected = selection.range
    val tap by rememberUpdatedState(onTap)
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val barHeight = with(density) { 44.dp.toPx() }
    val gap = with(density) { 10.dp.toPx() }

    fun act(action: String) {
        val current = selected ?: return
        if (action == "copy") {
            val passage = text.annotated.text.substring(current)
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Selected passage", passage))) }
        }
        onAction(action)
    }

    BoxWithConstraints(modifier) {
        BasicText(
            text = text.annotated,
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    val result = layout
                    val current = selected
                    if (result != null && current != null) {
                        drawPath(result.getPathForRange(current.first, current.last + 1), accent.copy(alpha = 0.28f))
                    }
                    drawContent()
                    if (focusY != null && result != null && current == null) {
                        val raw = text.annotated.text
                        val offset = result.getLineStart(result.getLineForVerticalPosition(focusY))
                        val at = (offset until raw.length).firstOrNull { !raw[it].isWhitespace() } ?: offset
                        val first = raw.lastIndexOf('\n',at-1)+1
                        val last = raw.indexOf('\n',at).let { if(it<0) raw.length else it }
                        val top = result.getLineTop(result.getLineForOffset(first))
                        val bottom = result.getLineBottom(result.getLineForOffset(last))
                        val tint = paper.copy(alpha=0.22f)
                        drawRect(tint,size=androidx.compose.ui.geometry.Size(size.width,top))
                        drawRect(tint,Offset(0f,bottom),androidx.compose.ui.geometry.Size(size.width,(size.height-bottom).coerceAtLeast(0f)))
                    }
                }
                .pointerInput(text, selection) {
                    detectTapGestures(
                        onTap = { tap(it.x, size.width.toFloat()) },
                        onLongPress = { position ->
                            val result = layout
                            if (result != null) {
                                selection.start(text.annotated.text, result.getOffsetForPosition(position))
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                    )
                },
            style = style,
            onTextLayout = {
                layout = it
                onLayout(it)
            },
            overflow = TextOverflow.Clip,
            inlineContent = text.inline,
        )

        val result = layout
        if (selected != null && result != null) {
            val head = result.getCursorRect(selected.first)
            val tail = result.getCursorRect((selected.last + 1).coerceAtMost(text.annotated.length))
            val lineHeight = head.height.coerceAtLeast(1f)
            Handle(accent, paper, Offset(head.left, head.bottom), Offset(head.left, head.top + lineHeight / 2), "Selection start handle", selection) { probe ->
                selection.moveStart(result.getOffsetForPosition(probe))
            }
            Handle(accent, paper, Offset(tail.right, tail.bottom), Offset(tail.right, tail.top + lineHeight / 2), "Selection end handle", selection) { probe ->
                selection.moveEnd(result.getOffsetForPosition(probe))
            }
            AnimatedVisibility(
                visible = !selection.dragging,
                enter = fadeIn(tween(motionMillis(LibrumMotion.Quick))) +
                    scaleIn(initialScale = if (LocalReducedMotion.current) 1f else 0.92f),
                exit = fadeOut(tween(motionMillis(LibrumMotion.Quick))) +
                    scaleOut(targetScale = if (LocalReducedMotion.current) 1f else 0.96f),
            ) {
                val top = min(head.top, tail.top)
                val bottom = max(head.bottom, tail.bottom)
                val above = top >= barHeight + gap
                val middle = (head.center.x + tail.center.x) / 2f
                val third = constraints.maxWidth / 3f
                Row(
                    Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, (if (above) top - barHeight - gap else bottom + gap).roundToInt()) }
                        .zIndex(2f),
                    horizontalArrangement = when {
                        middle < third -> Arrangement.Start
                        middle > third * 2f -> Arrangement.End
                        else -> Arrangement.Center
                    },
                ) {
                    Row(
                        Modifier
                            .shadow(6.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(ink).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HighlightInks.forEachIndexed { index, color ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { act("highlight:$index") }
                                    .semantics { contentDescription = "Highlight in ${HighlightNames[index]}" }
                                    .padding(horizontal = 8.dp, vertical = 14.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                        }
                        listOf("Note", "Copy", "Translate", "Character").forEach { label ->
                            BasicText(
                                text = label,
                                style = TextStyle(color = paper, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { act(label.lowercase()) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val HandleWidth = 28.dp
private val HandleHeight = 32.dp

/** A teardrop under the text at [anchor]; dragging resolves the position against the line. */
@Composable
private fun Handle(
    color: Color,
    halo: Color,
    anchor: Offset,
    lineMiddle: Offset,
    description: String,
    selection: SelectionState,
    onDrag: (Offset) -> Unit,
) {
    val start by rememberUpdatedState(lineMiddle)
    val move by rememberUpdatedState(onDrag)
    val reach = with(LocalDensity.current) { (HandleWidth / 2).roundToPx() }
    Canvas(
        Modifier
            .offset { IntOffset(anchor.x.roundToInt() - reach, anchor.y.roundToInt()) }
            .size(HandleWidth, HandleHeight)
            .semantics { contentDescription = description }
            .pointerInput(selection) {
                var probe = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        probe = start
                        selection.drag(true)
                    },
                    onDragEnd = { selection.drag(false) },
                    onDragCancel = { selection.drag(false) },
                ) { change, amount ->
                    change.consume()
                    probe += amount
                    move(probe)
                }
            },
    ) {
        val middle = size.width / 2f
        val ball = size.height - 7.dp.toPx()
        drawLine(color, Offset(middle, 0f), Offset(middle, ball), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(halo, 8.5.dp.toPx(), Offset(middle, ball))
        drawCircle(color, 6.dp.toPx(), Offset(middle, ball))
    }
}
