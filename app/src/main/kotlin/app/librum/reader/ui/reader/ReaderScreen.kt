@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package app.librum.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.librum.reader.Book
import app.librum.reader.Library
import app.librum.reader.data.Flow
import app.librum.reader.data.LibraryStore
import app.librum.reader.data.Margin
import app.librum.reader.data.Palette
import app.librum.reader.data.ReaderPreferences
import app.librum.reader.data.readerColors
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.notebook.NoteEditorSheet
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.estimatedMinutesLeft
import app.librum.reader.ui.location
import app.librum.reader.ui.sharedJacket
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import app.librum.reader.ui.theme.LocalReducedMotion
import app.librum.reader.ui.theme.Literata
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The reading surface. Paper fills the window; the controls slide over it and get out of the
 * way with a tap in the middle of the page.
 */
@Composable
fun ReaderScreen(
    bookId: String,
    startSection: Int,
    startAnchor: Int,
    travelKey: String,
    store: LibraryStore,
    preferences: ReaderPreferences,
    onBack: () -> Unit,
    visibility: AnimatedVisibilityScope?,
) {
    val books = store.books.collectAsStateWithLifecycle().value
    val allMarks by store.marks.collectAsStateWithLifecycle()
    val prefs = remember(bookId) { preferences.forBook(bookId) }
    val settings by prefs.settings.collectAsStateWithLifecycle()
    val revision by store.revision.collectAsStateWithLifecycle()
    val incognito = remember(revision) { store.options.getBoolean("incognito",false) }
    var auto by remember { mutableStateOf(false) }
    var timer by rememberSaveable { mutableStateOf(0L) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(timer) { if(timer>0) { delay((timer-System.currentTimeMillis()).coerceAtLeast(0)); onBack() } }
    val systemDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotion.current
    val colors = remember(settings.palette, systemDark) { readerColors(settings.palette, systemDark) }
    val paper by animateColorAsState(colors.background, tween(if (reducedMotion) 0 else 320), label = "paper")
    val ink by animateColorAsState(colors.ink, tween(if (reducedMotion) 0 else 320), label = "ink")
    val accent by animateColorAsState(colors.accent, tween(if (reducedMotion) 0 else 320), label = "accent")
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val resolver = LocalFontFamilyResolver.current
    val layoutDirection = LocalLayoutDirection.current
    val brand = LocalBrandColors.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val focus = remember { FocusRequester() }
    val byBook by store.byBook.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { store.refreshStats() }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val saved = File.createTempFile("reader", ".ttf",File(context.filesDir,"fonts").apply { mkdirs() })
                        saved.outputStream().use(input::copyTo)
                        saved
                    }
                }.getOrNull()
            }
            if (file != null) prefs.update { it.copy(customFont = file.absolutePath) }
        }
    }

    val book = books?.firstOrNull { it.id == bookId }
    val pdf = book?.pdf() == true
    val paged = book != null && !pdf && settings.flow == Flow.PAGED

    var section by rememberSaveable { mutableIntStateOf(startSection) }
    var anchor by rememberSaveable { mutableIntStateOf(startAnchor) }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf("") }
    var finish by rememberSaveable { mutableStateOf(false) }
    var pendingNote by remember { mutableStateOf<IntRange?>(null) }
    var translating by remember { mutableStateOf<String?>(null) }
    var character by remember { mutableStateOf("") }
    var resume by rememberSaveable { mutableStateOf(false) }
    var immersive by rememberSaveable { mutableIntStateOf(0) }
    var pair by rememberSaveable { mutableStateOf("") }
    var autoOpened by rememberSaveable { mutableStateOf("") }
    var continuous by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var titles by remember { mutableStateOf<List<String>>(emptyList()) }
    var body by remember { mutableStateOf<ChapterBody?>(null) }
    var chapterTitle by remember { mutableStateOf("") }
    var loadedSection by remember { mutableIntStateOf(-1) }
    var jumpRequest by remember { mutableIntStateOf(0) }
    var areaWidth by remember { mutableIntStateOf(0) }
    var areaHeight by remember { mutableIntStateOf(0) }
    val selection = remember(section, paged, areaWidth, areaHeight, settings) { SelectionState() }
    val scroll = rememberScrollState()
    val list = rememberLazyListState()
    val pdfHeights = remember(bookId, areaWidth, areaHeight, settings.zoom) { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(book?.id) {
        val current = book ?: return@LaunchedEffect
        if (section < 0) {
            section = current.section.coerceIn(0, max(0, current.count - 1))
            anchor = if (startAnchor >= 0) startAnchor else current.anchor
        }
        resume = !incognito && startSection<0 && current.opened>0 && System.currentTimeMillis()-current.opened>=172800000L && !pdf
        if(!incognito) store.opened(current.id)
        titles = store.contents(current.id)
    }

    // Reading time counts only while this screen is resumed; it is flushed every 20 seconds.
    var words by remember { mutableIntStateOf(0) }
    if (!incognito && book != null && error == null && (if (pdf) pdfHeights.isNotEmpty() else loadedSection == section && body != null)) {
        LifecycleResumeEffect(bookId) {
            var since = SystemClock.elapsedRealtime()
            val started = System.currentTimeMillis()
            fun flush() {
                val now = SystemClock.elapsedRealtime()
                store.recordTime(bookId, now - since, started, section, words)
                words=0
                since = now
            }
            val heartbeat = scope.launch {
                while (true) {
                    delay(20_000)
                    flush()
                }
            }
            onPauseOrDispose { heartbeat.cancel(); flush() }
        }
    }

    LaunchedEffect(book?.id, section, attempt) {
        val current = book ?: return@LaunchedEffect
        if (current.pdf() || section < 0 || loadedSection == section) return@LaunchedEffect
        error = null
        try {
            val content = store.chapter(current.id, section)
            val perPicture = sqrt(2_400_000.0 / max(1, content.pictures.size)).toInt()
            val images = decodeImages(store.directory(current.id), content.pictures.values, min(1080, perPicture))
            body = ChapterBody(content.text, content.pictures, images)
            chapterTitle = content.title
            loadedSection = section
            selection.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "This part of the book could not be read."
        }
    }

    val style = readerTextStyle(settings, colors)
    val paragraphIndent = (settings.size * settings.indent).sp
    val highlights = remember(allMarks, section) {
        allMarks.filter { it.book == bookId && it.section == section && !it.bookmark() }
            .map { Passage(it.start until it.end, HighlightInks[it.color.coerceIn(0, HighlightInks.lastIndex)]) }
    }
    val chapter = body.takeIf { loadedSection == section && areaWidth > 0 && areaHeight > 0 }
    LaunchedEffect(section, loadedSection, settings.autoTranslate, settings.pair, chapter != null) {
        if (settings.autoTranslate && !pdf && chapter != null && loadedSection == section && immersive == 0 &&
            autoOpened != "$bookId:$section") {
            val storedPair = settings.pair.ifBlank { "deepl|auto|en" }
            if (storedPair != settings.pair) prefs.update { it.copy(pair = storedPair) }
            pair = storedPair
            immersive = 2
            autoOpened = "$bookId:$section"
        }
    }
    val scrollText = remember(chapter, highlights, areaWidth, areaHeight, density, colors,paragraphIndent,settings.gap) {
        chapter?.let { readingText(it, it.plain.indices, highlights, density, areaWidth, areaHeight.toFloat(), colors, indent = paragraphIndent,gap=settings.gap) }
    }
    var scrollLayout by remember(scrollText, style, paged) { mutableStateOf<TextLayoutResult?>(null) }
    var pages by remember(scrollText, style, paged, layoutDirection) { mutableStateOf<List<IntRange>>(emptyList()) }
    // A spread lays two half-width pages side by side. It only makes sense on a wide window.
    val twoUp = paged && settings.spread && areaWidth >= with(density) { 560.dp.roundToPx() }
    val pageWidth = if (twoUp) ((areaWidth - 16).coerceAtLeast(1)) / 2 else areaWidth
    val leaves = remember(pages, twoUp) { if (twoUp) pages.chunked(2) else pages.map { listOf(it) } }
    val pager = rememberPagerState { leaves.size }
    LaunchedEffect(scrollText, style, paged, layoutDirection, twoUp, pageWidth, areaHeight) {
        if (paged && scrollText != null) pages = paginate(scrollText, style, pageWidth, areaHeight, resolver, density, layoutDirection)
    }

    fun savePosition(index: Int, offset: Int) {
        val current = book ?: return
        if(!pdf && index==section && offset>anchor && anchor>=0 && offset<= (chapter?.plain?.length ?: 0)) {
            words += Regex("\\S+").findAll(chapter!!.plain.substring(anchor,offset)).count()
        }
        section = index
        anchor = offset
        val extent = if (pdf) 10_000 else chapter?.plain?.length ?: 0
        val percent = (100 * bookProgress(index, offset, extent, current.count)).toInt().coerceAtMost(99)
        if(!incognito) store.savePosition(current, index, offset, percent)
    }

    fun jump(target: Int, at: Int) {
        val current = book ?: return
        val index = target.coerceIn(0, max(0, current.count - 1))
        selection.clear()
        section = index
        anchor = at
        jumpRequest++
        // Persist at once so leaving straight after a jump still remembers the new place.
        if (!incognito && at != Int.MAX_VALUE) store.savePosition(current, index, at, index * 100 / current.count.coerceAtLeast(1))
    }

    fun pageTextForTranslation(): String {
        val plain = chapter?.plain ?: return ""
        if (plain.isEmpty()) return ""
        val text = if (paged) {
            val leaf = leaves.getOrNull(pager.settledPage) ?: return ""
            val first = leaf.first().first
            val last = leaf.last().last
            plain.substring(first.coerceIn(0, plain.length), (last + 1).coerceIn(0, plain.length))
        } else {
            plain.substring(anchor.coerceIn(0, plain.length)).take(4000)
        }
        return text.replace(Picture.toString(), " ").trim()
    }

    fun act(action: String, base: Int) {
        val current = book ?: return
        val text = chapter?.plain ?: return
        val index = section
        val range = selection.range ?: return
        val start = (base + range.first).coerceIn(0, text.length)
        val end = (base + range.last + 1).coerceIn(0, text.length)
        val command = action.substringBefore(':')
        val color = action.substringAfter(':', "0").toIntOrNull()?.coerceIn(0, HighlightInks.lastIndex) ?: 0
        when (command) {
            "highlight" -> store.change { it.mark(current.id, index, start, end, text.substring(start, end), null, color) }
            "note" -> pendingNote = start until end
            "translate" -> translating = text.substring(start,end)
            "character" -> { character=text.substring(start,end); sheet="journal" }
        }
        selection.clear()
    }

    suspend fun searchBook(current: Book, query: String): List<SearchHit> {
        if (query.length < 2) return emptyList()
        val hits = ArrayList<SearchHit>()
        for (index in 0 until current.count) {
            val content = runCatching { store.chapter(current.id, index) }.getOrNull() ?: continue
            var from = 0
            while (hits.size < 80) {
                val at = content.text.indexOf(query, from, ignoreCase = true)
                if (at < 0) break
                val end = at + query.length
                val snippet = content.text
                    .substring((at - 40).coerceAtLeast(0), (end + 60).coerceAtMost(content.text.length))
                    .replace('\n', ' ')
                    .trim()
                hits += SearchHit(index, content.title, at, snippet)
                from = end.coerceAtLeast(at + 1)
            }
            if (hits.size >= 80) break
        }
        return hits
    }

    fun turn(direction: Int) {
        val current = book ?: return
        if (!pdf && chapter == null) return
        val last = current.count - 1
        selection.clear()
        scope.launch {
            when {
                pdf -> {
                    val target = section + direction
                    when {
                        target in 0..last -> jump(target, 0)
                        direction > 0 -> finish = true
                    }
                }
                paged -> {
                    val target = pager.settledPage + direction
                    when {
                        target in leaves.indices -> when(settings.motion) {
                            0 -> pager.animateScrollToPage(target)
                            1 -> try { fade.animateTo(0f,tween(110)); pager.scrollToPage(target); fade.animateTo(1f,tween(130)) } finally { fade.snapTo(1f) }
                            else -> pager.scrollToPage(target)
                        }
                        direction > 0 && section < last -> jump(section + 1, 0)
                        direction > 0 -> finish = true
                        section > 0 -> jump(section - 1, Int.MAX_VALUE)
                    }
                }
                else -> {
                    val step = scroll.viewportSize * 0.9f
                    val end = scroll.value >= scroll.maxValue - 2
                    when {
                        direction > 0 && !end -> scroll.animateScrollBy(step)
                        direction > 0 && section < last -> jump(section + 1, 0)
                        direction > 0 -> finish = true
                        direction < 0 && scroll.value > 2 -> scroll.animateScrollBy(-step)
                        direction < 0 && section > 0 -> jump(section - 1, Int.MAX_VALUE)
                    }
                }
            }
        }
    }

    fun tap(x: Float, width: Float) {
        when {
            selection.active -> selection.clear()
            width <= 0f -> chrome = !chrome
            auto -> auto=false
            else -> when(settings.taps[if(x<width*0.28f) 0 else if(x>width*0.72f) 2 else 1]) {
                'P' -> turn(-1)
                'N' -> turn(1)
                else -> chrome=!chrome
            }
        }
    }

    fun bookmarkHere(): Library.Mark? {
        val marks = allMarks.filter { it.book == bookId && it.bookmark() }
        return when {
            pdf -> marks.firstOrNull { it.section == section && it.start == anchor }
            paged -> leaves.getOrNull(pager.settledPage)?.let { leaf ->
                val next = leaves.getOrNull(pager.settledPage + 1)?.firstOrNull()?.first ?: Int.MAX_VALUE
                marks.firstOrNull { it.section == section && it.start in leaf.first().first until next }
            }
            else -> marks.firstOrNull { it.section == section && it.start == anchor }
        }
    }

    fun toggleBookmark() {
        val current = book ?: return
        if (section < 0 || (!pdf && chapter == null)) return
        val existing = bookmarkHere()
        if (existing != null) {
            store.change { it.removeMark(existing.id) }
            return
        }
        val text = chapter?.plain.orEmpty()
        val at = when {
            pdf -> anchor.coerceIn(0, 10_000)
            paged -> leaves.getOrNull(pager.settledPage)?.firstOrNull()?.first ?: return
            else -> anchor.coerceIn(0, text.length)
        }
        val quote = if (pdf || text.isEmpty()) "" else text.substring(at, min(at + 100, text.length)).lineSequence().firstOrNull()?.trim().orEmpty()
        val index = section
        store.change { it.mark(current.id, index, at, at, quote, null) }
    }

    // Restore first, then observe movement. An initially idle viewport must not erase a saved place.
    LaunchedEffect(leaves, section, jumpRequest) {
        if (!paged || leaves.isEmpty() || chapter == null) return@LaunchedEffect
        val index = leaves.indexOfLast { it.first().first <= anchor }.coerceAtLeast(0)
        pager.scrollToPage(index)
        // Repagination can move the start of the page even though the reader hasn't turned it.
        val restored = if (anchor == Int.MAX_VALUE) leaves[index].first().first else anchor.coerceIn(0, chapter.plain.length)
        savePosition(section, restored)
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            leaves.getOrNull(page)?.firstOrNull()?.let { savePosition(section, it.first) }
        }
    }
    LaunchedEffect(scrollLayout, section, jumpRequest, paged) {
        if (paged || pdf || chapter == null) return@LaunchedEffect
        val layout = scrollLayout ?: return@LaunchedEffect
        val offset = anchor.coerceIn(0, (chapter.plain.length - 1).coerceAtLeast(0))
        scroll.scrollTo(layout.getLineTop(layout.getLineForOffset(offset)).roundToInt())
        savePosition(section, offset)
        // Changing the viewport can clamp its pixel offset without the reader moving at all.
        snapshotFlow { scroll.isScrollInProgress }.drop(1).filter { !it }.collect {
            val line = layout.getLineForVerticalPosition(scroll.value.toFloat())
            savePosition(section, layout.getLineStart(line))
        }
    }
    LaunchedEffect(pdf, book?.id, section >= 0, areaWidth, areaHeight, settings.zoom, settings.spread, jumpRequest, attempt) {
        if (!pdf || section < 0 || areaWidth == 0 || areaHeight == 0) return@LaunchedEffect
        val current = book ?: return@LaunchedEffect
        val columns = if (settings.spread && areaWidth >= with(density) { 560.dp.roundToPx() }) 2 else 1
        val target = section.coerceIn(0, current.count - 1)
        val row = target / columns
        val restored = anchor.coerceIn(0, 10_000)
        fun rowHeight(at: Int): Int = (0 until columns).mapNotNull { pdfHeights[at * columns + it] }.maxOrNull() ?: 0
        list.scrollToItem(row)
        val height = snapshotFlow { rowHeight(row) }.filter { it > 0 }.first()
        list.scrollToItem(row, ((height - areaHeight).coerceAtLeast(0) * (restored / 10_000f)).roundToInt())
        savePosition(target, restored)
        snapshotFlow { list.isScrollInProgress }.drop(1).collectLatest { moving ->
            if (moving) return@collectLatest
            val firstRow = list.firstVisibleItemIndex
            val page = (firstRow * columns).coerceIn(0, current.count - 1)
            val pageHeight = snapshotFlow { rowHeight(firstRow) }.filter { it > 0 }.first()
            val range = (pageHeight - areaHeight).coerceAtLeast(1)
            val offset = (10_000f * list.firstVisibleItemScrollOffset / range).roundToInt().coerceIn(0, 10_000)
            savePosition(page, offset)
        }
    }

    // The reader goes immersive once the controls are hidden; any dialog brings the bars back.
    val view = LocalView.current
    val overlay = sheet.isNotEmpty() || finish || pendingNote != null || translating != null || error != null || resume || immersive!=0
    var foreground by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { foreground=true; onPauseOrDispose { foreground=false } }
    LaunchedEffect(auto,foreground,overlay,selection.active,scrollLayout,settings.speed,paged) {
        if(!auto || !foreground || overlay || selection.active || scrollLayout==null || paged) return@LaunchedEffect
        val layout=scrollLayout ?: return@LaunchedEffect
        var ticks=0
        while(scroll.canScrollForward) {
            delay(32)
            if(!scroll.isScrollInProgress) scroll.scrollBy(settings.speed*density.density*0.032f)
            if(++ticks%30==0) savePosition(section,layout.getLineStart(layout.getLineForVerticalPosition(scroll.value.toFloat())))
        }
        if(section+1<(book?.count ?: 0)) jump(section+1,0) else auto=false
    }
    DisposableEffect(view) { onDispose { setSystemBars(view, shown = true, darkIcons = !systemDark) } }
    LaunchedEffect(view, chrome, overlay, colors.dark) { setSystemBars(view, chrome || overlay, darkIcons = !colors.dark) }
    DisposableEffect(view, settings.keepAwake) {
        view.keepScreenOn = settings.keepAwake
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(activity) {
        val original = activity?.window?.attributes?.screenBrightness ?: -1f
        onDispose {
            activity?.window?.let { window -> window.attributes = window.attributes.apply { screenBrightness = original } }
        }
    }
    LaunchedEffect(activity, settings.brightness) {
        val window = activity?.window ?: return@LaunchedEffect
        window.attributes = window.attributes.apply { screenBrightness = settings.brightness }
    }
    LaunchedEffect(sheet, overlay) { if (sheet.isEmpty() && !overlay) runCatching { focus.requestFocus() } }

    BackHandler(enabled = sheet.isNotEmpty() || selection.active) {
        if (sheet.isNotEmpty()) sheet = "" else selection.clear()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(paper)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (settings.volumeTurn && sheet.isEmpty() && !overlay && event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.VolumeDown -> {
                            turn(1)
                            true
                        }
                        Key.VolumeUp -> {
                            turn(-1)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        val current = book
        if (current == null) {
            if (books != null) {
                ReaderErrorDialog("This book is no longer in your library.", onRetry = store::refresh, onLibrary = onBack)
            }
            return@Box
        }

        val count = current.count.coerceAtLeast(1)
        val last = count - 1
        val index = section.coerceIn(0, last)
        val progress = bookProgress(index, anchor, if (pdf) 10_000 else chapter?.plain?.length ?: 0, count)
        val saved = bookmarkHere() != null
        if(!pdf) PageTexture(settings)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val column = minOf(maxWidth, 640.dp)
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .width(column)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(
                        start = Margin.dp(settings.margin).dp,
                        end = Margin.dp(settings.margin).dp,
                        top = if (chrome) 60.dp else 12.dp,
                        bottom = if (chrome) 132.dp else 44.dp,
                    ),
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (!pdf && loadedSection == section && chapterTitle.isNotEmpty()) {
                        AnimatedContent(
                            targetState = chapterTitle,
                            transitionSpec = {
                                fadeIn(tween(if (reducedMotion) 0 else LibrumMotion.Standard)) togetherWith
                                    fadeOut(tween(if (reducedMotion) 0 else LibrumMotion.Quick))
                            },
                            label = "chapter heading",
                        ) { title ->
                            BasicText(
                                text = title.uppercase(),
                                style = TextStyle(
                                    color = colors.quiet,
                                    fontFamily = Literata,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.2.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .onSizeChanged {
                                areaWidth = it.width
                                areaHeight = it.height
                            },
                    ) {
                        val text = scrollText
                        val loaded = chapter
                        when {
                            pdf && areaWidth > 0 && areaHeight > 0 -> key(attempt) { PdfBook(
                                book = current,
                                directory = store.directory(current.id),
                                zoom = settings.zoom,
                                spread = settings.spread && areaWidth >= with(density) { 560.dp.roundToPx() },
                                pageWidth = areaWidth,
                                viewportHeight = areaHeight,
                                state = list,
                                onTap = { x, width -> tap(x, width) },
                                onMeasured = { page, height -> pdfHeights[page] = height },
                                onError = { error = it },
                            ) }
                            paged && text != null && loaded != null -> HorizontalPager(
                                state = pager,
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha=fade.value },
                                beyondViewportPageCount = 1,
                                userScrollEnabled = !selection.active,
                                key = { it },
                            ) { page ->
                                val leaf = leaves.getOrNull(page) ?: return@HorizontalPager
                                Row(Modifier.fillMaxSize()) {
                                    leaf.forEach { range ->
                                        val pageText = remember(loaded, range, highlights, pageWidth, areaHeight, density, colors,paragraphIndent,settings.gap) {
                                            readingText(loaded, range, highlights, density, pageWidth, areaHeight.toFloat(), colors, indent = paragraphIndent,gap=settings.gap)
                                        }
                                        Box(Modifier.weight(1f)) {
                                            SelectableText(
                                                text = pageText,
                                                style = style,
                                                selection = if (leaf.size == 1 && page == pager.currentPage) selection else remember(range) { SelectionState() },
                                                accent = accent,
                                                ink = ink,
                                                paper = paper,
                                                onTap = { x, width -> tap(x, width) },
                                                onAction = { act(it, range.first) },
                                                focusY = if(settings.focus) areaHeight*0.4f else null,
                                            )
                                        }
                                    }
                                }
                            }
                            text != null && loaded != null -> Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                                SelectableText(
                                    text = text,
                                    style = style,
                                    selection = selection,
                                    accent = accent,
                                    ink = ink,
                                    paper = paper,
                                    onLayout = { scrollLayout = it },
                                    focusY = if(settings.focus) scroll.value+areaHeight*0.4f else null,
                                    onTap = { x, width -> tap(x, width) },
                                    onAction = { act(it, 0) },
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically(tween(if (reducedMotion) 0 else LibrumMotion.Standard)) { if (reducedMotion) 0 else -it } +
                fadeIn(tween(if (reducedMotion) 0 else LibrumMotion.Standard)),
            exit = slideOutVertically(tween(if (reducedMotion) 0 else LibrumMotion.Quick)) { if (reducedMotion) 0 else -it } +
                fadeOut(tween(if (reducedMotion) 0 else LibrumMotion.Quick)),
        ) {
            ReaderTopBar(
                book = current,
                section = index,
                pdf = pdf,
                saved = saved,
                paper = paper,
                ink = ink,
                quiet = colors.quiet,
                mark = brand.terracotta,
                travelKey = travelKey,
                visibility = visibility,
                onBack = onBack,
                onBookmark = { toggleBookmark() },
                onContents = { sheet = "contents" },
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            AnimatedVisibility(
                visible = chrome,
                enter = slideInVertically(tween(if (reducedMotion) 0 else LibrumMotion.Standard)) { if (reducedMotion) 0 else it } +
                    fadeIn(tween(if (reducedMotion) 0 else LibrumMotion.Standard)) +
                    scaleIn(initialScale = if (reducedMotion) 1f else 0.96f),
                exit = slideOutVertically(tween(if (reducedMotion) 0 else LibrumMotion.Quick)) { if (reducedMotion) 0 else it } +
                    fadeOut(tween(if (reducedMotion) 0 else LibrumMotion.Quick)),
            ) {
                ReaderControls(
                    container = if (colors.dark) Color(0xFF1F2724) else brand.cardSurface,
                    content = if (colors.dark) colors.ink else brand.ink,
                    onContents = { sheet = "contents" },
                    onSettings = { sheet = "settings" },
                    onSearch = if (pdf) null else ({ sheet = "search" }),
                    onPlaces = { sheet = "places" },
                )
            }
            ReaderFooter(
                progress = progress,
                percent = (progress * 100).toInt().coerceAtMost(99),
                left = buildString {
                    append((progress * 100).toInt().coerceAtMost(99)).append('%')
                    if (incognito) append(" · Incognito")
                    if(auto) append(" · Tap to pause") else if(!pdf && chapter!=null) {
                        val remaining = remember(chapter,anchor) { Regex("\\S+").findAll(chapter.plain.drop(anchor.coerceAtLeast(0))).count() }
                        append(" · ~${(remaining+199)/200} min in chapter")
                    } else estimatedMinutesLeft(current.percent, byBook[current.id] ?: 0L)?.let { append(" · ").append(it).append(" min left") }
                },
                right = if (pdf) "Page ${index + 1} of $count" else "Chapter ${index + 1} of $count",
                paper = paper,
                quiet = colors.quiet,
                accent = accent,
                track = colors.line,
            )
        }

        when (sheet) {
            "settings" -> ReaderSettingsSheet(
                settings = settings,
                pdf = pdf,
                colors = colors,
                onChange = { next -> if(next.flow==Flow.PAGED) auto=false; prefs.update { next } },
                onTools = { if(it=="translate") translating=pageTextForTranslation() else sheet=it; if(it=="translate") sheet="" },
                onPickFont = {
                    fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream"))
                },
                onDismiss = { sheet = "" },
            )
            "tools" -> ReadingTools(prefs, settings, pdf, auto, timer, { enabled ->
                if (enabled) prefs.update { it.copy(flow = Flow.SCROLL) }
                auto = enabled
            }, { timer = if (it == 0) 0L else System.currentTimeMillis() + it * 60_000L }) { sheet = "" }
            "journal" -> BookJournal(store,current,index,character,settings.spoiler) { character=""; sheet="" }
            "contents" -> ContentsSheet(
                book = current,
                chapters = titles,
                current = section,
                spoiler = settings.spoiler,
                onPick = { page ->
                    sheet = ""
                    jump(page, 0)
                },
                onPlaces = { sheet = "places" },
                onDismiss = { sheet = "" },
            )
            "places" -> {
                PlacesSheet(
                    book = current,
                    places = allMarks.filter { it.book == bookId },
                    chapters = titles,
                    onPick = { mark ->
                        sheet = ""
                        jump(mark.section, mark.start)
                    },
                    onDismiss = { sheet = "" },
                )
            }
            "search" -> SearchSheet(
                book = current,
                onSearch = { query -> searchBook(current, query) },
                onPick = { hit ->
                    sheet = ""
                    jump(hit.section, hit.start)
                },
                onDismiss = { sheet = "" },
            )
        }
        if(resume && chapter!=null) ResumePanel(chapter.plain,anchor) { resume=false }
        translating?.let { source ->
            TranslateSheet(
                sourceText = source,
                onDismiss = { translating = null },
                pageText = pageTextForTranslation(),
                onImmersive = { mode, choice, next ->
                    pair = choice
                    prefs.update { it.copy(pair = choice) }
                    immersive = mode
                    continuous = next
                    translating = null
                },
                store = store,
                bookId = bookId,
                section = index,
            )
        }
        if(immersive!=0 && chapter!=null) key(section) {
            ParallelReader(store,current,index,chapter.plain,anchor,pair,immersive,settings,colors,
                { savePosition(index,it) },{ immersive=0; autoOpened="$bookId:$section"; jumpRequest++ },{
                    if(!continuous) immersive=0
                    jump(index+1,0)
                })
        }
        pendingNote?.let { range ->
            val quote = body?.plain?.substring(range.first.coerceAtLeast(0), (range.last + 1).coerceAtMost(body?.plain?.length ?: 0)).orEmpty()
            NoteEditorSheet(
                title = "Add note",
                quote = quote,
                note = "",
                onSave = { note ->
                    val index = section
                    pendingNote = null
                    store.change { it.mark(current.id, index, range.first, range.last + 1, quote, note) }
                },
                onDismiss = { pendingNote = null },
            )
        }
        if (finish) {
            FinishDialog(
                title = current.title,
                onConfirm = {
                    finish = false
                    store.setStatus(current.id, Book.FINISHED)
                    onBack()
                },
                onDismiss = { finish = false },
            )
        }
        error?.let { message ->
            ReaderErrorDialog(
                message = message,
                onRetry = {
                    error = null
                    loadedSection = -1
                    attempt++
                },
                onLibrary = onBack,
            )
        }
    }
}

/** Text anchors are character offsets. PDF anchors are ten-thousandths of a page's scroll range. */
internal fun bookProgress(section: Int, anchor: Int, extent: Int, sections: Int): Float {
    val fraction = if (extent > 0) anchor.coerceIn(0, extent).toFloat() / extent else 0f
    return ((section + fraction) / sections.coerceAtLeast(1)).coerceIn(0f, 1f)
}

@Composable
private fun ReaderTopBar(
    book: Book,
    section: Int,
    pdf: Boolean,
    saved: Boolean,
    paper: Color,
    ink: Color,
    quiet: Color,
    mark: Color,
    travelKey: String,
    visibility: AnimatedVisibilityScope?,
    onBack: () -> Unit,
    onBookmark: () -> Unit,
    onContents: () -> Unit,
) {
    // The bookmark lands with a bounce whenever this page becomes a saved place.
    val bounce = remember { Animatable(1f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(saved) {
        if (saved) {
            if (reduced) {
                bounce.snapTo(1f)
            } else {
                bounce.snapTo(0.5f)
                bounce.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium))
            }
        }
    }
    val travelling = if (travelKey.isNotEmpty()) Modifier.sharedJacket(travelKey, visibility) else Modifier
    Column(Modifier.fillMaxWidth().background(paper.copy(alpha = 0.97f))) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(LibrumIcons.ArrowLeft, contentDescription = "Back to library", tint = ink, modifier = Modifier.size(22.dp))
            }
            Jacket(
                book,
                Modifier
                    .width(26.dp)
                    .shadow(2.dp, RoundedCornerShape(2.dp))
                    .then(travelling),
            )
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = book.title + " · " + if (pdf) "Page ${section + 1}" else "Chapter ${section + 1}",
                style = TextStyle(color = quiet, fontFamily = Literata, fontSize = 14.sp, lineHeight = 19.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = "Open table of contents", onClick = onContents)
                    .padding(vertical = 6.dp),
            )
            IconButton(
                onClick = onBookmark,
                modifier = Modifier.size(44.dp).graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                },
            ) {
                Icon(
                    if (saved) LibrumIcons.BookmarkFilled else LibrumIcons.Bookmark,
                    contentDescription = if (saved) "Remove bookmark" else "Bookmark this place",
                    tint = if (saved) mark else ink,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(quiet.copy(alpha = 0.12f)))
    }
}

/** The floating pill of reading tools, shown with the rest of the chrome. */
@Composable
private fun ReaderControls(
    container: Color,
    content: Color,
    onContents: () -> Unit,
    onSettings: () -> Unit,
    onSearch: (() -> Unit)?,
    onPlaces: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .height(64.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, content.copy(alpha = 0.08f), CircleShape),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ControlButton(LibrumIcons.Contents, "Table of contents", content, onContents)
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(content.copy(alpha = 0.10f))
                .clickable(onClick = onSettings)
                .semantics { contentDescription = "Reading settings" },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                "Aa",
                style = TextStyle(color = content, fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
            )
        }
        if (onSearch != null) {
            ControlButton(LibrumIcons.Search, "Search in book", content, onSearch)
        }
        ControlButton(LibrumIcons.Bookmark, "Saved places", content, onPlaces)
    }
}

@Composable
private fun ControlButton(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** The quiet progress line that stays under the text even when the chrome is gone. */
@Composable
private fun ReaderFooter(
    progress: Float,
    percent: Int,
    left: String,
    right: String,
    paper: Color,
    quiet: Color,
    accent: Color,
    track: Color,
) {
    val caption = TextStyle(color = quiet, fontSize = 12.sp, lineHeight = 16.sp)
    val reduced = LocalReducedMotion.current
    val shown by animateFloatAsState(
        progress,
        tween(if (reduced) 0 else LibrumMotion.Standard),
        label = "reading progress",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(paper.copy(alpha = 0.97f)),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(quiet.copy(alpha = 0.12f)))
        Canvas(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                .height(4.dp),
        ) {
            val y = size.height / 2f
            val stroke = size.height
            drawLine(track, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, cap = StrokeCap.Round)
            if (shown > 0f) {
                drawLine(
                    accent,
                    Offset(0f, y),
                    Offset((size.width * shown).coerceAtLeast(stroke), y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(text = left, style = caption, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            BasicText(text = right, style = caption, maxLines = 1)
        }
    }
}

private fun setSystemBars(view: View, shown: Boolean, darkIcons: Boolean? = null) {
    var context = view.context
    while (context is ContextWrapper && context !is Activity) context = context.baseContext
    val window = (context as? Activity)?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view) ?: return
    if (shown) {
        controller.show(WindowInsetsCompat.Type.systemBars())
        if (darkIcons != null) {
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
    } else {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

private fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
