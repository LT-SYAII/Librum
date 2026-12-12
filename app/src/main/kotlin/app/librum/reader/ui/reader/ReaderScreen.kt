@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package app.librum.reader.ui.reader

import android.app.Activity
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
import app.librum.reader.data.ReaderPreferences
import app.librum.reader.data.readerColors
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.notebook.NoteEditorSheet
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.location
import app.librum.reader.ui.sharedJacket
import app.librum.reader.ui.theme.LocalBrandColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    val settings by preferences.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val colors = remember(settings.palette, systemDark) { readerColors(settings.palette, systemDark) }
    val paper by animateColorAsState(colors.background, tween(320), label = "paper")
    val ink by animateColorAsState(colors.ink, tween(320), label = "ink")
    val accent by animateColorAsState(colors.accent, tween(320), label = "accent")
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val resolver = LocalFontFamilyResolver.current
    val layoutDirection = LocalLayoutDirection.current
    val brand = LocalBrandColors.current

    val book = books?.firstOrNull { it.id == bookId }
    val pdf = book?.pdf() == true
    val paged = book != null && !pdf && settings.flow == Flow.PAGED

    var section by rememberSaveable { mutableIntStateOf(startSection) }
    var anchor by rememberSaveable { mutableIntStateOf(startAnchor) }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf("") }
    var finish by rememberSaveable { mutableStateOf(false) }
    var pendingNote by remember { mutableStateOf<IntRange?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var titles by remember { mutableStateOf<List<String>>(emptyList()) }
    var body by remember { mutableStateOf<ChapterBody?>(null) }
    var chapterTitle by remember { mutableStateOf("") }
    var loadedSection by remember { mutableIntStateOf(-1) }
    var jumpRequest by remember { mutableIntStateOf(0) }
    var areaWidth by remember { mutableIntStateOf(0) }
    var areaHeight by remember { mutableIntStateOf(0) }
    var scrub by remember { mutableStateOf<Float?>(null) }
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
        store.opened(current.id)
        titles = store.contents(current.id)
    }

    // Reading time counts only while this screen is resumed; it is flushed every 20 seconds.
    if (book != null && error == null && (if (pdf) pdfHeights.isNotEmpty() else loadedSection == section && body != null)) {
        LifecycleResumeEffect(bookId) {
            var since = SystemClock.elapsedRealtime()
            fun flush() {
                val now = SystemClock.elapsedRealtime()
                store.recordTime(bookId, now - since)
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
    val highlights = remember(allMarks, section) {
        allMarks.filter { it.book == bookId && it.section == section && !it.bookmark() }.map { it.start until it.end }
    }
    val chapter = body.takeIf { loadedSection == section && areaWidth > 0 && areaHeight > 0 }
    val scrollText = remember(chapter, highlights, areaWidth, areaHeight, density, colors) {
        chapter?.let { readingText(it, it.plain.indices, highlights, density, areaWidth, areaHeight.toFloat(), colors) }
    }
    var scrollLayout by remember(scrollText, style, paged) { mutableStateOf<TextLayoutResult?>(null) }
    var pages by remember(scrollText, style, paged, layoutDirection) { mutableStateOf<List<IntRange>>(emptyList()) }
    val pager = rememberPagerState { pages.size }
    LaunchedEffect(scrollText, style, paged, layoutDirection) {
        if (paged && scrollText != null) pages = paginate(scrollText, style, areaWidth, areaHeight, resolver, density, layoutDirection)
    }

    fun savePosition(index: Int, offset: Int) {
        val current = book ?: return
        section = index
        anchor = offset
        val extent = if (pdf) 10_000 else chapter?.plain?.length ?: 0
        val percent = (100 * bookProgress(index, offset, extent, current.count)).toInt().coerceAtMost(99)
        store.savePosition(current, index, offset, percent)
    }

    fun jump(target: Int, at: Int) {
        val current = book ?: return
        val index = target.coerceIn(0, max(0, current.count - 1))
        selection.clear()
        section = index
        anchor = at
        jumpRequest++
        // Persist at once so leaving straight after a jump still remembers the new place.
        if (at != Int.MAX_VALUE) store.savePosition(current, index, at, index * 100 / current.count.coerceAtLeast(1))
    }

    fun act(action: String, base: Int) {
        val current = book ?: return
        val text = chapter?.plain ?: return
        val index = section
        val range = selection.range ?: return
        val start = (base + range.first).coerceIn(0, text.length)
        val end = (base + range.last + 1).coerceIn(0, text.length)
        when (action) {
            "highlight" -> store.change { it.mark(current.id, index, start, end, text.substring(start, end), null) }
            "note" -> pendingNote = start until end
        }
        selection.clear()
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
                        target in pages.indices -> pager.animateScrollToPage(target)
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
            x < width * 0.28f -> turn(-1)
            x > width * 0.72f -> turn(1)
            else -> chrome = !chrome
        }
    }

    fun bookmarkHere(): Library.Mark? {
        val marks = allMarks.filter { it.book == bookId && it.bookmark() }
        return when {
            pdf -> marks.firstOrNull { it.section == section && it.start == anchor }
            paged -> pages.getOrNull(pager.settledPage)?.let { page ->
                val next = pages.getOrNull(pager.settledPage + 1)?.first ?: Int.MAX_VALUE
                marks.firstOrNull { it.section == section && it.start in page.first until next }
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
            paged -> pages.getOrNull(pager.settledPage)?.first ?: return
            else -> anchor.coerceIn(0, text.length)
        }
        val quote = if (pdf || text.isEmpty()) "" else text.substring(at, min(at + 100, text.length)).lineSequence().firstOrNull()?.trim().orEmpty()
        val index = section
        store.change { it.mark(current.id, index, at, at, quote, null) }
    }

    // Restore first, then observe movement. An initially idle viewport must not erase a saved place.
    LaunchedEffect(pages, section, jumpRequest) {
        if (!paged || pages.isEmpty() || chapter == null) return@LaunchedEffect
        val index = pages.indexOfLast { it.first <= anchor }.coerceAtLeast(0)
        pager.scrollToPage(index)
        // Repagination can move the start of the page even though the reader hasn't turned it.
        val restored = if (anchor == Int.MAX_VALUE) pages[index].first else anchor.coerceIn(0, chapter.plain.length)
        savePosition(section, restored)
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            pages.getOrNull(page)?.let { savePosition(section, it.first) }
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
    LaunchedEffect(pdf, book?.id, section >= 0, areaWidth, areaHeight, settings.zoom, jumpRequest, attempt) {
        if (!pdf || section < 0 || areaWidth == 0 || areaHeight == 0) return@LaunchedEffect
        val target = section.coerceIn(0, book.count - 1)
        val restored = anchor.coerceIn(0, 10_000)
        list.scrollToItem(target)
        val height = snapshotFlow { pdfHeights[target] }.filterNotNull().first()
        list.scrollToItem(target, ((height - areaHeight).coerceAtLeast(0) * (restored / 10_000f)).roundToInt())
        savePosition(target, restored)
        snapshotFlow { list.isScrollInProgress }.drop(1).collectLatest { moving ->
            if (moving) return@collectLatest
            val first = list.firstVisibleItemIndex
            val pageHeight = snapshotFlow { pdfHeights[first] }.filterNotNull().first()
            val range = (pageHeight - areaHeight).coerceAtLeast(1)
            val offset = (10_000f * list.firstVisibleItemScrollOffset / range).roundToInt().coerceIn(0, 10_000)
            savePosition(first, offset)
        }
    }

    // The reader goes immersive once the controls are hidden; any dialog brings the bars back.
    val view = LocalView.current
    val overlay = sheet.isNotEmpty() || finish || pendingNote != null || error != null
    DisposableEffect(view) { onDispose { setSystemBars(view, shown = true, darkIcons = !systemDark) } }
    LaunchedEffect(view, chrome, overlay, colors.dark) { setSystemBars(view, chrome || overlay, darkIcons = !colors.dark) }

    BackHandler(enabled = sheet.isNotEmpty() || selection.active) {
        if (sheet.isNotEmpty()) sheet = "" else selection.clear()
    }

    Box(Modifier.fillMaxSize().background(paper)) {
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
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val column = minOf(maxWidth, 640.dp)
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .width(column)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 20.dp, end = 20.dp, top = if (chrome) 64.dp else 12.dp, bottom = if (chrome) 80.dp else 12.dp)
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
                        pageWidth = areaWidth,
                        viewportHeight = areaHeight,
                        state = list,
                        onTap = { x, width -> tap(x, width) },
                        onMeasured = { page, height -> pdfHeights[page] = height },
                        onError = { error = it },
                    ) }
                    paged && text != null && loaded != null -> HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !selection.active,
                        key = { it },
                    ) { page ->
                        val range = pages.getOrNull(page)
                        if (range != null) {
                            val pageText = remember(loaded, range, highlights, areaWidth, areaHeight, density, colors) {
                                readingText(loaded, range, highlights, density, areaWidth, areaHeight.toFloat(), colors)
                            }
                            SelectableText(
                                text = pageText,
                                style = style,
                                selection = if (page == pager.currentPage) selection else remember { SelectionState() },
                                accent = accent,
                                ink = ink,
                                paper = paper,
                                onTap = { x, width -> tap(x, width) },
                                onAction = { act(it, range.first) },
                            )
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
                            onTap = { x, width -> tap(x, width) },
                            onAction = { act(it, 0) },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            ReaderTopBar(
                book = current,
                chapter = if (pdf) current.location(index) else chapterTitle.ifEmpty { "Opening…" },
                progress = progress,
                saved = saved,
                paper = paper,
                ink = ink,
                quiet = colors.quiet,
                accent = accent,
                mark = brand.terracotta,
                travelKey = travelKey,
                visibility = visibility,
                onBack = onBack,
                onBookmark = { toggleBookmark() },
                onContents = { sheet = "contents" },
                onSettings = { sheet = "settings" },
            )
        }
        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val target = scrub?.let { (it * count).toInt().coerceIn(0, last) }
            val preview = target?.let { at ->
                if (pdf) "Page ${at + 1}" else "Chapter ${at + 1}" + titles.getOrNull(at)?.let { ": $it" }.orEmpty()
            }
            ReaderBottomBar(
                progress = scrub ?: progress,
                label = preview ?: when {
                    pdf -> "Page ${index + 1} of $count"
                    paged && pages.isEmpty() -> "Laying out pages…"
                    paged -> "Page ${pager.settledPage + 1} of ${pages.size}, chapter ${index + 1} of $count"
                    else -> current.location(index)
                },
                percent = (progress * 100).toInt().coerceAtMost(99),
                canPrevious = when {
                    pdf -> index > 0
                    paged -> pager.settledPage > 0 || section > 0
                    else -> scroll.value > 2 || section > 0
                },
                canNext = if (pdf) section >= 0 else if (paged) pages.isNotEmpty() else scrollLayout != null,
                paper = paper,
                ink = ink,
                quiet = colors.quiet,
                accent = accent,
                onScrub = { scrub = it },
                onScrubDone = {
                    val value = scrub
                    scrub = null
                    if (value != null) {
                        val at = (value * count).toInt().coerceIn(0, last)
                        if (at != index) jump(at, 0)
                    }
                },
                onPrevious = { turn(-1) },
                onNext = { turn(1) },
            )
        }

        when (sheet) {
            "settings" -> ReaderSettingsSheet(
                settings = settings,
                pdf = pdf,
                colors = colors,
                onChange = { next -> preferences.update { next } },
                onDismiss = { sheet = "" },
            )
            "contents" -> ContentsSheet(
                book = current,
                chapters = titles,
                current = section,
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
    chapter: String,
    progress: Float,
    saved: Boolean,
    paper: Color,
    ink: Color,
    quiet: Color,
    accent: Color,
    mark: Color,
    travelKey: String,
    visibility: AnimatedVisibilityScope?,
    onBack: () -> Unit,
    onBookmark: () -> Unit,
    onContents: () -> Unit,
    onSettings: () -> Unit,
) {
    // The bookmark lands with a bounce whenever this page becomes a saved place.
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(saved) {
        if (saved) {
            bounce.snapTo(0.5f)
            bounce.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium))
        }
    }
    val travelling = if (travelKey.isNotEmpty()) Modifier.sharedJacket(travelKey, visibility) else Modifier
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).background(paper.copy(alpha = 0.96f))) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(LibrumIcons.ArrowLeft, contentDescription = "Back to library", tint = ink) }
            Jacket(book, Modifier.width(26.dp).then(travelling))
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Open table of contents", onClick = onContents)
                    .padding(vertical = 6.dp),
            ) {
                BasicText(
                    text = book.title,
                    style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 20.sp, fontFamily = FontFamily.Serif),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = chapter,
                    style = TextStyle(color = quiet, fontSize = 12.sp, lineHeight = 16.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onBookmark,
                modifier = Modifier.graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                },
            ) {
                Icon(
                    if (saved) LibrumIcons.BookmarkFilled else LibrumIcons.Bookmark,
                    contentDescription = if (saved) "Remove bookmark" else "Bookmark this place",
                    tint = if (saved) mark else ink,
                )
            }
            IconButton(onClick = onSettings) { Icon(LibrumIcons.Type, contentDescription = "Reading settings", tint = ink) }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = accent,
            trackColor = quiet.copy(alpha = 0.2f),
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun ReaderBottomBar(
    progress: Float,
    label: String,
    percent: Int,
    canPrevious: Boolean,
    canNext: Boolean,
    paper: Color,
    ink: Color,
    quiet: Color,
    accent: Color,
    onScrub: (Float) -> Unit,
    onScrubDone: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val caption = TextStyle(color = quiet, fontSize = 12.sp, lineHeight = 16.sp)
    val sliderColors = SliderDefaults.colors(
        thumbColor = accent,
        activeTrackColor = accent,
        inactiveTrackColor = quiet.copy(alpha = 0.25f),
    )
    Column(Modifier.fillMaxWidth().background(paper.copy(alpha = 0.96f))) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious, enabled = canPrevious) {
                Icon(LibrumIcons.ChevronLeft, contentDescription = "Previous page", tint = if (canPrevious) ink else quiet)
            }
            Column(Modifier.weight(1f)) {
                Slider(
                    value = progress,
                    onValueChange = onScrub,
                    onValueChangeFinished = onScrubDone,
                    colors = sliderColors,
                    thumb = {
                        Box(
                            Modifier
                                .size(16.dp)
                                .background(paper, CircleShape)
                                .padding(3.dp)
                                .background(accent, CircleShape),
                        )
                    },
                    track = { state ->
                        SliderDefaults.Track(
                            sliderState = state,
                            enabled = true,
                            colors = sliderColors,
                            drawStopIndicator = {},
                        )
                    },
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText(text = label, style = caption, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    BasicText(text = "$percent%", style = caption.copy(textAlign = TextAlign.End))
                }
            }
            IconButton(onClick = onNext, enabled = canNext) {
                Icon(LibrumIcons.ChevronRight, contentDescription = "Next page", tint = if (canNext) ink else quiet)
            }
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
