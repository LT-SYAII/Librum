@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package app.librum.reader.ui.library

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.librum.reader.Book
import app.librum.reader.data.AppSettings
import app.librum.reader.data.LibraryStore
import app.librum.reader.data.SmartFavorites
import app.librum.reader.data.SmartFinished
import app.librum.reader.data.SmartReading
import app.librum.reader.data.SmartUnopened
import app.librum.reader.data.AutoBackup
import app.librum.reader.data.backupJson
import app.librum.reader.data.favorite
import app.librum.reader.data.folderDocuments
import app.librum.reader.data.genre
import app.librum.reader.data.pinned
import app.librum.reader.data.series
import app.librum.reader.data.seriesIndex
import app.librum.reader.ui.EmptyArtwork
import app.librum.reader.ui.PillTag
import app.librum.reader.ui.PinPromptDialog
import app.librum.reader.ui.LibrumChip
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.LibrumSearchField
import app.librum.reader.ui.ProgressLine
import app.librum.reader.ui.SectionHeading
import app.librum.reader.ui.estimatedMinutesLeft
import app.librum.reader.ui.location
import app.librum.reader.ui.motionMillis
import app.librum.reader.ui.sharedJacket
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import app.librum.reader.ui.theme.LocalReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

private val StatusNames = listOf("All", "Unread", "Reading", "Finished")

@Composable
fun LibraryScreen(
    store: LibraryStore,
    settings: AppSettings,
    onImport: () -> Unit,
    travelKey: String,
    onTravel: (key: String, book: String, section: Int, anchor: Int) -> Unit,
    visibility: AnimatedVisibilityScope?,
) {
    val loadedBooks = store.books.collectAsStateWithLifecycle().value
    val books = loadedBooks.orEmpty()
    val shelves by store.shelves.collectAsStateWithLifecycle()
    val marks by store.marks.collectAsStateWithLifecycle()
    val byBook by store.byBook.collectAsStateWithLifecycle()
    val daily by store.daily.collectAsStateWithLifecycle()
    val importing by store.importProgress.collectAsStateWithLifecycle()
    val sort by settings.sort.collectAsStateWithLifecycle()
    val listView by settings.listView.collectAsStateWithLifecycle()
    val wallpaper by settings.wallpaper.collectAsStateWithLifecycle()
    val coverWidth by settings.coverWidth.collectAsStateWithLifecycle()
    val showAuthors by settings.showAuthors.collectAsStateWithLifecycle()
    val showProgress by settings.showProgress.collectAsStateWithLifecycle()
    val folderUri by settings.folderUri.collectAsStateWithLifecycle()

    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var appearance by remember { mutableStateOf(false) }
    var deleted by remember { mutableStateOf(false) }
    var folderSync by remember { mutableStateOf(false) }
    var backupSync by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(false) }
    var unlockPrivate by remember { mutableStateOf(false) }
    val privateOpen by store.privateShelf.collectAsStateWithLifecycle()
    var shelfName by rememberSaveable { mutableStateOf<String?>(null) }
    var seriesFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableIntStateOf(-1) }
    var statusFiltering by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Book?>(null) }
    var removing by remember { mutableStateOf<Book?>(null) }
    var newShelf by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Book?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val chosen = remember { mutableStateListOf<String>() }
    var bulkShelf by remember { mutableStateOf(false) }
    var bulkStatus by remember { mutableStateOf(false) }
    var bulkRemove by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val compact = LocalConfiguration.current.screenWidthDp < 360
    val reducedMotion = LocalReducedMotion.current
    val fadeInMillis = if (reducedMotion) 0 else 160
    val fadeOutMillis = if (reducedMotion) 0 else 120
    val today = LocalDate.now()
    val todayMillis = daily[today.toString()] ?: 0L

    LaunchedEffect(Unit) { store.refreshStats() }

    fun toggle(id: String) {
        if (!chosen.remove(id)) chosen += id
    }

    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) store.backup(uri)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) store.restore(uri) { ok -> if (ok) clearJacketCache() }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            settings.setFolderUri(uri.toString())
            scope.launch {
                val found = withContext(Dispatchers.IO) { folderDocuments(context, uri) }
                if (found.isEmpty()) store.notify("No EPUB, PDF, or TXT books found in that folder.")
                else store.import(found)
            }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val json = backupJson(books, marks, store.daily.value)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                }
            }.isSuccess
            store.notify(if (ok) "Catalog exported as JSON" else "The library catalog could not be exported")
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = editing
        if (uri != null && target != null) scope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val saved = File(store.directory(target.id), "cover-import")
                        saved.outputStream().use(input::copyTo)
                        saved.name
                    }
                }.getOrNull()
            }
            if (name != null) {
                store.setCover(target.id, name)
                clearJacketCache()
            }
        }
    }

    val shelf = shelves.indexOf(shelfName)
    val needle = query.trim()
    val shown = remember(books, shelfName, seriesFilter, status, needle, sort, favoritesOnly) {
        val smart: (Book) -> Boolean = when (shelfName) {
            null -> { _ -> true }
            SmartReading -> { book -> book.status == Book.READING }
            SmartFinished -> { book -> book.status == Book.FINISHED }
            SmartUnopened -> { book -> book.status == Book.UNREAD }
            SmartFavorites -> { book -> book.favorite() }
            else -> { book -> book.shelf == shelfName }
        }
        val matching = books.filter { book ->
            smart(book) && (seriesFilter == null || book.series() == seriesFilter) &&
                (status < 0 || book.status == status) && (!favoritesOnly || book.favorite()) &&
                (needle.isEmpty() || book.title.contains(needle, true) || book.author.contains(needle, true) ||
                    book.series().contains(needle, true) || book.genre().contains(needle, true))
        }
        val ordered = when (sort) {
            AppSettings.Sort.TITLE -> matching.sortedWith(compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.title })
            AppSettings.Sort.AUTHOR -> matching.sortedWith(
                compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.author }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
            )
            AppSettings.Sort.PROGRESS -> matching.sortedByDescending { if (it.status == Book.FINISHED) 100 else it.percent }
            AppSettings.Sort.SERIES -> matching.sortedWith(
                compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.series().ifBlank { "\uFFFF" } }
                    .thenBy { it.seriesIndex() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
            )
            else -> matching
        }
        ordered.sortedByDescending { it.pinned() }
    }
    val featured = remember(books) {
        books.filter { it.status == Book.READING }.maxByOrNull { it.opened }
            ?: books.firstOrNull { it.status == Book.UNREAD }
            ?: books.firstOrNull()
    }
    val recent = remember(books, featured) {
        books.filter { it.opened > 0 && it.id != featured?.id }.sortedByDescending { it.opened }.take(8)
    }
    val browsing = !selecting && !searching && needle.isEmpty() && shelfName == null && seriesFilter == null &&
        status < 0 && !favoritesOnly && !privateOpen

    fun togglePrivate() {
        if (store.privateShelf.value) {
            store.setPrivate(false)
        } else {
            val pin = settings.pin.value
            if (pin.isBlank()) store.setPrivate(true) else unlockPrivate = true
        }
    }

    BackHandler(enabled = searching) {
        searching = false
        query = ""
    }
    BackHandler(enabled = privateOpen) { store.setPrivate(false) }
    fun cancelSelection() {
        selecting = false
        chosen.clear()
    }
    BackHandler(enabled = selecting, onBack = ::cancelSelection)

    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun read(book: Book, key: String, restart: Boolean = false) {
        if (restart) store.setStatus(book.id, Book.READING)
        val start = if (restart) 0 else -1
        onTravel(key, book.id, start, start)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AnimatedContent(
                targetState = searching,
                transitionSpec = { fadeIn(tween(fadeInMillis)) togetherWith fadeOut(tween(fadeOutMillis)) },
                label = "library bar",
            ) { isSearching ->
                if (isSearching) {
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    TopAppBar(
                        title = {
                            LibrumSearchField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = "Search title or author",
                                modifier = Modifier.focusRequester(focus),
                                onSearch = { focusManager.clearFocus() },
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                searching = false
                                query = ""
                            }) { Icon(LibrumIcons.ArrowLeft, contentDescription = "Close search") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                } else {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!privateOpen) {
                                    Box(
                                        Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            LibrumIcons.OpenBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }
                                Text(if (privateOpen) "Private shelf" else "Library", style = MaterialTheme.typography.displaySmall)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                        actions = {
                            IconButton(onClick = { searching = true }) {
                                Icon(LibrumIcons.Search, contentDescription = "Search books", modifier = Modifier.size(22.dp))
                            }
                            Box {
                                IconButton(onClick = { sortMenu = true }) {
                                    Icon(LibrumIcons.Sliders, contentDescription = "Library options", modifier = Modifier.size(22.dp))
                                }
                                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                    Text(
                                        "Sort",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                                    )
                                    AppSettings.Sort.ALL.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(AppSettings.Sort.label(option)) },
                                            onClick = {
                                                sortMenu = false
                                                settings.setSort(option)
                                            },
                                            trailingIcon = if (option == sort) {
                                                { Icon(LibrumIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Text(
                                        "Organise",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Reading status") },
                                        leadingIcon = { Icon(LibrumIcons.CheckSquare, contentDescription = null) },
                                        onClick = { sortMenu = false; statusFiltering = true },
                                    )
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        DropdownMenuItem(text = { Text("Use wallpaper colors") },
                                            trailingIcon = { Checkbox(checked = wallpaper, onCheckedChange = null) },
                                            onClick = { settings.setWallpaper(!wallpaper); sortMenu = false })
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Select books") },
                                        leadingIcon = { Icon(LibrumIcons.CheckSquare, contentDescription = null) },
                                        onClick = { sortMenu = false; selecting = true },
                                    )
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Text(
                                        "Backup and sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Back up library") },
                                        leadingIcon = { Icon(LibrumIcons.Download, contentDescription = null) },
                                        onClick = { sortMenu = false; backupPicker.launch("Librum library backup.zip") },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Restore library") },
                                        leadingIcon = { Icon(LibrumIcons.Upload, contentDescription = null) },
                                        onClick = { sortMenu = false; restoring = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export catalog as JSON") },
                                        leadingIcon = { Icon(LibrumIcons.Download, contentDescription = null) },
                                        onClick = { sortMenu = false; exportPicker.launch("Librum catalog.json") },
                                    )
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Text(
                                        "Appearance and privacy",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Library appearance") },
                                        leadingIcon = { Icon(LibrumIcons.Palette, contentDescription = null) },
                                        onClick = { sortMenu = false; appearance = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sync a folder") },
                                        leadingIcon = { Icon(LibrumIcons.Folder, contentDescription = null) },
                                        onClick = { sortMenu = false; folderSync = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Backup and WebDAV sync") },
                                        leadingIcon = { Icon(LibrumIcons.Upload, contentDescription = null) },
                                        onClick = { sortMenu = false; backupSync = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Recently deleted") },
                                        leadingIcon = { Icon(LibrumIcons.Trash, contentDescription = null) },
                                        onClick = { sortMenu = false; deleted = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (privateOpen) "Lock private shelf" else "Private shelf") },
                                        leadingIcon = { Icon(LibrumIcons.Pin, contentDescription = null) },
                                        onClick = { sortMenu = false; togglePrivate() },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Privacy and personalisation") },
                                        leadingIcon = { Icon(LibrumIcons.Sliders, contentDescription = null) },
                                        onClick = { sortMenu = false; privacy = true },
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selecting,
                enter = slideInVertically(tween(motionMillis(LibrumMotion.Standard))) { if (reducedMotion) 0 else it } + fadeIn(tween(motionMillis(LibrumMotion.Standard))),
                exit = slideOutVertically(tween(motionMillis(LibrumMotion.Quick))) { it } + fadeOut(tween(motionMillis(LibrumMotion.Quick))),
            ) {
                SelectionBar(
                    count = chosen.size,
                    onShelf = { if (chosen.isNotEmpty()) bulkShelf = true },
                    onStatus = { if (chosen.isNotEmpty()) bulkStatus = true },
                    onRemove = { if (chosen.isNotEmpty()) bulkRemove = true },
                    onCancel = ::cancelSelection,
                )
            }
        },
    ) { padding ->
        if (loadedBooks == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val coverDp = coverWidth.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
            LazyVerticalGrid(
                columns = if (listView) GridCells.Fixed(1) else GridCells.Adaptive(coverDp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(if (listView) 6.dp else 16.dp),
            ) {
                if (importing != null) item(key = "import", span = { GridItemSpan(maxLineSpan) }) { ImportBanner(importing) }
                if (browsing && featured != null) {
                    item(key = "desk", span = { GridItemSpan(maxLineSpan) }) {
                        ReadingDesk(
                            book = featured,
                            byBook = byBook[featured.id] ?: 0L,
                            onOpen = { read(featured, "hero-${featured.id}", restart = featured.status == Book.FINISHED) },
                            visibility = visibility,
                            jacketKey = "hero-${featured.id}".takeIf { travelKey == it },
                        )
                    }
                }
                if (browsing && !compact && books.isNotEmpty()) {
                    item(key = "quick", span = { GridItemSpan(maxLineSpan) }) {
                        QuickStats(
                            books = books.size,
                            reading = books.count { it.status == Book.READING },
                            todayMillis = todayMillis,
                        )
                    }
                    item(key = "smart", span = { GridItemSpan(maxLineSpan) }) {
                        SmartShelves(
                            books = books,
                            onSmart = { shelfName = it; favoritesOnly = false; seriesFilter = null },
                            onFavorites = { favoritesOnly = true; shelfName = null; seriesFilter = null },
                        )
                    }
                    if (books.any { it.series().isNotBlank() }) {
                        item(key = "series", span = { GridItemSpan(maxLineSpan) }) {
                            SeriesStrip(books, seriesFilter) { seriesFilter = it }
                        }
                    }
                }
                if (browsing && books.size > 9 && recent.isNotEmpty()) {
                    item(key = "recent", span = { GridItemSpan(maxLineSpan) }) { RecentlyOpened(recent) { read(it, "tile-${it.id}") } }
                }
                item(key = "shelves", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (browsing) "Your books" else if (shown.size == 1) "1 book" else "${shown.size} books",
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                )
                                if (browsing && books.isNotEmpty()) {
                                    Text(
                                        "${books.size} ${if (books.size == 1) "book" else "books"} on your shelves",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LocalBrandColors.current.muted,
                                    )
                                }
                            }
                            IconButton(onClick = { settings.setListView(!listView) }) {
                                Icon(
                                    if (listView) LibrumIcons.Grid else LibrumIcons.List,
                                    contentDescription = if (listView) "Use cover grid" else "Use list view",
                                )
                            }
                            if (!selecting && !searching && books.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = onImport,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(LibrumIcons.Import, contentDescription = "Import books", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("Import")
                                }
                            }
                        }
                        if (!searching) {
                            ShelfChips(shelves, shelf, shelfName, seriesFilter, status, favoritesOnly,
                                onClearStatus = { status = -1 },
                                onClearSeries = { seriesFilter = null },
                                onFavorite = { favoritesOnly = !favoritesOnly },
                                onSelect = { shelfName = shelves.getOrNull(it); favoritesOnly = false },
                                onSmart = { shelfName = if (shelfName == it) null else it },
                                onNew = { newShelf = true })
                        }
                    }
                }
                items(shown, key = { it.id }) { book ->
                    val key = "tile-${book.id}"
                    val onRead = { read(book, key) }
                    val onDetails = { detail = book }
                    val onSelect = { toggle(book.id) }
                    Box(Modifier.animateItem()) {
                        if (listView) BookRow(
                            book,
                            onRead = onRead,
                            onMore = onDetails,
                            jacket = if (travelKey == key) Modifier.sharedJacket(key, visibility) else Modifier,
                            selecting = selecting,
                            selected = book.id in chosen,
                            onSelect = onSelect,
                        ) else BookTile(
                            book = book,
                            onDetails = onDetails,
                            onRead = onRead,
                            visibility = visibility,
                            jacketKey = key.takeIf { travelKey == it },
                            selecting = selecting,
                            selected = book.id in chosen,
                            onSelect = onSelect,
                            showAuthors = showAuthors,
                            showProgress = showProgress,
                        )
                    }
                }
                if (shown.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibrary(books.isEmpty(), onImport) {
                            status = -1
                            shelfName = null
                            query = ""
                            favoritesOnly = false
                            seriesFilter = null
                        }
                    }
                }
            }
        }
    }

    detail?.let { snapshot ->
        val book = books.firstOrNull { it.id == snapshot.id } ?: snapshot
        BookSheet(
            book = book,
            shelves = shelves,
            savedPlaces = marks.count { it.book == book.id },
            onDismiss = { detail = null },
            onRead = {
                detail = null
                read(book, "tile-${book.id}", restart = book.status == Book.FINISHED)
            },
            onMove = { shelfName -> store.move(book.id, shelfName) },
            onStatus = { store.setStatus(book.id, it) },
            onRemove = { removing = book },
            onNewShelf = { newShelf = true },
            onEdit = { editing = book },
            onFavorite = { store.editMeta(book.id) { data -> data.put("favorite", !book.favorite()) } },
            onPin = { store.editMeta(book.id) { data -> data.put("pinned", !book.pinned()) } },
            onPrivate = {
                detail = null
                store.setHidden(book.id, !book.hidden)
                store.notify(if (book.hidden) "Moved back to the library" else "Moved to the private shelf")
            },
        )
    }
    if (appearance) LibraryAppearanceDialog(settings) { appearance = false }
    if (deleted) RecentlyDeletedDialog(store) { deleted = false }
    if (folderSync) FolderSyncDialog(settings, store, { folderPicker.launch(null) }, {
        folderUri.takeIf { it.isNotBlank() }?.let { uri ->
            scope.launch {
                val found = withContext(Dispatchers.IO) { folderDocuments(context, android.net.Uri.parse(uri)) }
                if (found.isEmpty()) store.notify("No new books found in that folder.") else store.import(found)
            }
        }
    }) { folderSync = false }
    if (backupSync) BackupSyncDialog(store, settings) { backupSync = false }
    if (privacy) PrivacyPanel(store, settings, onPrivateShelf = {
        privacy = false
        togglePrivate()
    }) { privacy = false }
    if (unlockPrivate) {
        val stored = settings.pin.collectAsStateWithLifecycle().value
        PinPromptDialog(stored, onUnlock = { store.setPrivate(true) }) { unlockPrivate = false }
    }
    removing?.let { book ->
        RemoveDialog(book, onDismiss = { removing = null }) {
            store.remove(book.id)
            removing = null
            detail = null
        }
    }
    if (newShelf) {
        NewShelfDialog(onDismiss = { newShelf = false }) { name ->
            newShelf = false
            val book = detail
            store.createShelf(name) { created ->
                if (created) {
                    if (book == null) shelfName = name.trim() else store.move(book.id, name.trim())
                }
            }
        }
    }
    editing?.let { book ->
        EditBookDialog(
            book = books.firstOrNull { it.id == book.id } ?: book,
            onChangeCover = { coverPicker.launch(arrayOf("image/*")) },
            onSave = { title, author ->
                store.editDetails(book.id, title, author)
                editing = null
            },
            onSaveExtra = { series, number, genre, synopsis, rating ->
                store.editMeta(book.id) { data ->
                    data.put("series", series).put("seriesIndex", number).put("genre", genre)
                        .put("synopsis", synopsis).put("rating", rating)
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
    if (restoring) {
        AlertDialog(
            onDismissRequest = { restoring = false },
            title = { Text("Restore a library backup?") },
            text = { Text("This replaces every book, saved place, and reading history with the contents of the backup. The current library is only kept if you back it up first.") },
            confirmButton = {
                TextButton(onClick = {
                    restoring = false
                    restorePicker.launch(arrayOf("application/zip"))
                }) { Text("Choose backup") }
            },
            dismissButton = { TextButton(onClick = { restoring = false }) { Text("Cancel") } },
        )
    }
    if (statusFiltering) {
        AlertDialog(
            onDismissRequest = { statusFiltering = false },
            title = { Text("Reading status") },
            text = {
                Column {
                    StatusNames.forEachIndexed { index, name ->
                        val value = index - 1
                        FilterChip(
                            selected = status == value,
                            onClick = {
                                status = value
                                statusFiltering = false
                            },
                            label = { Text(name) },
                            leadingIcon = if (status == value) {
                                { Icon(LibrumIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { statusFiltering = false }) { Text("Close") } },
        )
    }
    if (bulkShelf) {
        AlertDialog(
            onDismissRequest = { bulkShelf = false },
            title = { Text("Move ${chosen.size} ${if (chosen.size == 1) "book" else "books"}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            chosen.forEach { store.move(it, null) }
                            chosen.clear()
                            selecting = false
                            bulkShelf = false
                        },
                        label = { Text("No shelf") },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    )
                    shelves.forEach { name ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                chosen.forEach { store.move(it, name) }
                                chosen.clear()
                                selecting = false
                                bulkShelf = false
                            },
                            label = { Text(name) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { bulkShelf = false }) { Text("Cancel") } },
        )
    }
    if (bulkStatus) {
        AlertDialog(
            onDismissRequest = { bulkStatus = false },
            title = { Text("Reading status") },
            text = {
                Column {
                    Book.STATUSES.forEachIndexed { index, label ->
                        TextButton(
                            onClick = {
                                chosen.forEach { store.setStatus(it, index) }
                                chosen.clear()
                                selecting = false
                                bulkStatus = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { bulkStatus = false }) { Text("Cancel") } },
        )
    }
    if (bulkRemove) {
        AlertDialog(
            onDismissRequest = { bulkRemove = false },
            title = { Text("Remove ${chosen.size} ${if (chosen.size == 1) "book" else "books"}?") },
            text = { Text("This moves the books to Recently deleted with their saved places and reading history. You can restore them later. The original files stay where they are.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        chosen.toList().forEach { store.remove(it) }
                        chosen.clear()
                        selecting = false
                        bulkRemove = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { bulkRemove = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun ImportBanner(importing: Pair<Int, Int>?) {
    if (importing == null) return
    val brand = LocalBrandColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(brand.cardSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val (done, total) = importing
        val shown by animateFloatAsState(
            targetValue = done.toFloat() / total,
            animationSpec = tween(motionMillis(LibrumMotion.Standard)),
            label = "import progress",
        )
        LinearProgressIndicator(
            progress = { shown },
            modifier = Modifier.width(72.dp).height(4.dp),
            drawStopIndicator = {},
        )
        Text(
            if (total == 1) "Importing book…" else "Importing book $done of $total…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The book waiting on the desk, with its progress and a way straight back into it. */
@Composable
private fun ReadingDesk(
    book: Book,
    byBook: Long,
    onOpen: () -> Unit,
    visibility: AnimatedVisibilityScope?,
    jacketKey: String?,
) {
    val brand = LocalBrandColors.current
    val left = estimatedMinutesLeft(book.percent, byBook)
    val place = if (book.pdf()) "Page ${book.section + 1}" else "Chapter ${book.section + 1}"
    val eyebrow = when (book.status) {
        Book.READING -> if (book.percent > 0) "$place · ${book.percent}% read" else place
        Book.FINISHED -> "Finished"
        else -> "Up next"
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(brand.desk)
            .clickable(onClickLabel = "Open book", onClick = onOpen)
            .padding(18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = brand.deskAccent.copy(alpha = 0.07f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.92f, size.height * 0.04f),
            )
            drawCircle(
                color = brand.deskAccent.copy(alpha = 0.05f),
                radius = size.minDimension * 0.32f,
                center = Offset(size.width * 0.72f, size.height),
            )
        }
        val width = (maxWidth * 0.32f).coerceIn(76.dp, 118.dp)
        val travelling = if (jacketKey != null) Modifier.sharedJacket(jacketKey, visibility) else Modifier
        Box(Modifier.align(Alignment.CenterStart)) {
            Box(
                Modifier
                    .width(width)
                    .aspectRatio(144f / 206f)
                    .offset(x = 6.dp, y = 5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(brand.deskAccent.copy(alpha = 0.2f)),
            )
            Jacket(
                book,
                Modifier
                    .width(width)
                    .shadow(6.dp, RoundedCornerShape(5.dp))
                    .then(travelling),
            )
        }
        Column(Modifier.fillMaxWidth().padding(start = width + 18.dp).align(Alignment.CenterStart)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(brand.deskAccent))
                Spacer(Modifier.width(6.dp))
                Text(
                    eyebrow,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.3.sp),
                    color = brand.deskLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                book.title,
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 29.sp),
                color = brand.onDesk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.author.isNotBlank()) Text(
                book.author,
                style = MaterialTheme.typography.bodyMedium,
                color = brand.deskMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (book.status == Book.READING) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DeskProgress(
                        progress = book.percent / 100f,
                        color = brand.deskAccent,
                        track = brand.goalTrack,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${book.percent}%",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                        color = brand.deskAccent,
                    )
                }
                if (left != null) Text(
                    "About $left min left",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.deskMeta,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = brand.deskAccent, contentColor = brand.onDeskAccent),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Icon(LibrumIcons.OpenBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when (book.status) {
                        Book.READING -> "Continue"
                        Book.FINISHED -> "Read again"
                        else -> "Read"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun DeskProgress(progress: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(motionMillis(LibrumMotion.Standard)),
        label = "desk progress",
    )
    Canvas(modifier.height(5.dp)) {
        val radius = size.height / 2f
        drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius))
        if (shown > 0f) {
            drawRoundRect(
                color,
                size = androidx.compose.ui.geometry.Size((size.width * shown).coerceAtLeast(size.height), size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            )
        }
    }
}

private fun shortReadTime(millis: Long): String {
    val minutes = millis / 60_000
    return when {
        millis <= 0 -> "0 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

@Composable
private fun QuickStats(books: Int, reading: Int, todayMillis: Long) {
    val brand = LocalBrandColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("Books", books.toString(), LibrumIcons.Library, brand.accentSoft, brand.onAccentSoft, Modifier.weight(1f))
        StatTile("Reading", reading.toString(), LibrumIcons.OpenBook, brand.claySoft, brand.onClaySoft, Modifier.weight(1f))
        StatTile("Today", shortReadTime(todayMillis), LibrumIcons.Clock, brand.goldSoft, brand.onGoldSoft, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, background: Color, content: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(17.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = app.librum.reader.ui.theme.Literata, fontSize = 21.sp, lineHeight = 26.sp),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = content.copy(alpha = 0.78f),
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun SmartShelves(books: List<Book>, onSmart: (String) -> Unit, onFavorites: () -> Unit) {
    val reading = books.count { it.status == Book.READING }
    val finished = books.count { it.status == Book.FINISHED }
    val unread = books.count { it.status == Book.UNREAD }
    val favorites = books.count { it.favorite() }
    Column {
        SectionHeading("Smart shelves", modifier = Modifier.padding(bottom = 10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SmartShelfCard("Reading now", "$reading ${if (reading == 1) "book" else "books"}", LibrumIcons.OpenBook, 1) { onSmart(SmartReading) }
            }
            item {
                SmartShelfCard("Finished", "$finished ${if (finished == 1) "book" else "books"}", LibrumIcons.CheckSquare, 2) { onSmart(SmartFinished) }
            }
            item {
                SmartShelfCard("Unopened", "$unread ${if (unread == 1) "book" else "books"}", LibrumIcons.Bookmark, 3) { onSmart(SmartUnopened) }
            }
            item {
                SmartShelfCard("Favorites", "$favorites ${if (favorites == 1) "book" else "books"}", LibrumIcons.Star, 4) { onFavorites() }
            }
        }
    }
}

@Composable
private fun SmartShelfCard(title: String, meta: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Int, onClick: () -> Unit) {
    val brand = LocalBrandColors.current
    val (background, content) = when (tone) {
        1 -> brand.accentSoft to brand.onAccentSoft
        2 -> brand.claySoft to brand.onClaySoft
        3 -> brand.goldSoft to brand.onGoldSoft
        else -> brand.moonSoft to brand.onMoonSoft
    }
    Column(
        Modifier
            .width(150.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(content.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.weight(1f))
            Icon(LibrumIcons.ArrowRight, contentDescription = null, tint = content.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            meta,
            style = MaterialTheme.typography.bodySmall,
            color = content.copy(alpha = 0.78f),
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun SeriesStrip(books: List<Book>, active: String?, onPick: (String?) -> Unit) {
    val brand = LocalBrandColors.current
    val groups = remember(books) {
        books.filter { it.series().isNotBlank() }
            .groupBy { it.series() }
            .toList()
            .sortedBy { it.first.lowercase() }
    }
    Column {
        SectionHeading("Series", modifier = Modifier.padding(bottom = 10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(groups, key = { it.first }) { group ->
                val name = group.first
                val list = group.second
                val first = list.minByOrNull { it.seriesIndex() } ?: list.first()
                Row(
                    Modifier
                        .width(196.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (active == name) brand.accentSoft else brand.cardSurface)
                        .clickable(role = Role.Button) { onPick(if (active == name) null else name) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Jacket(first, Modifier.width(36.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = if (active == name) brand.onAccentSoft else brand.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${list.size} ${if (list.size == 1) "book" else "books"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active == name) brand.onAccentSoft.copy(alpha = 0.8f) else brand.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfChips(
    shelves: List<String>, selected: Int, shelfName: String?, seriesFilter: String?, status: Int, favoritesOnly: Boolean,
    onClearStatus: () -> Unit, onClearSeries: () -> Unit, onFavorite: () -> Unit, onSelect: (Int) -> Unit,
    onSmart: (String) -> Unit, onNew: () -> Unit,
) {
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (status >= 0) FilterChip(
                selected = true,
                onClick = onClearStatus,
                label = { Text(StatusNames[status + 1]) },
                trailingIcon = { Icon(LibrumIcons.Close, "Clear status filter", Modifier.size(16.dp)) },
                shape = RoundedCornerShape(12.dp),
            )
            if (seriesFilter != null) FilterChip(
                selected = true,
                onClick = onClearSeries,
                label = { Text(seriesFilter, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { Icon(LibrumIcons.Close, "Clear series filter", Modifier.size(16.dp)) },
                shape = RoundedCornerShape(12.dp),
            )
            LibrumChip("All", selected < 0 && shelfName == null && !favoritesOnly && seriesFilter == null) { onSelect(-1) }
            shelves.forEachIndexed { index, name ->
                LibrumChip(name, index == selected) { onSelect(index) }
            }
            FilterChip(
                favoritesOnly,
                onFavorite,
                { Text("Favorites") },
                leadingIcon = { Icon(LibrumIcons.Star, null, Modifier.size(16.dp)) },
                shape = RoundedCornerShape(12.dp),
            )
            LibrumChip("Reading", shelfName == SmartReading) { onSmart(SmartReading) }
            LibrumChip("Finished", shelfName == SmartFinished) { onSmart(SmartFinished) }
            LibrumChip("Unopened", shelfName == SmartUnopened) { onSmart(SmartUnopened) }
        }
        IconButton(onClick = onNew) {
            Icon(LibrumIcons.Plus, contentDescription = "New shelf", modifier = Modifier.size(22.dp))
        }
    }
}

/** A cover on the shelf. Pressing lifts it off the shelf. */
@Composable
private fun BookTile(
    book: Book,
    onDetails: () -> Unit,
    onRead: () -> Unit,
    visibility: AnimatedVisibilityScope?,
    jacketKey: String?,
    selecting: Boolean = false,
    selected: Boolean = false,
    onSelect: () -> Unit = {},
    showAuthors: Boolean = true,
    showProgress: Boolean = true,
) {
    val brand = LocalBrandColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(
        if (pressed) 5.dp else 2.dp,
        tween(motionMillis(LibrumMotion.Quick)),
        label = "lift",
    )
    val scale by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        tween(motionMillis(LibrumMotion.Quick)),
        label = "scale",
    )
    val travelling = if (jacketKey != null) Modifier.sharedJacket(jacketKey, visibility) else Modifier

    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = if (selecting) onSelect else onRead,
                onLongClick = if (selecting) onSelect else onDetails,
                onClickLabel = if (selecting) "Select book" else "Read book",
                onLongClickLabel = if (selecting) "Select book" else "Book details",
            )
            .semantics(mergeDescendants = true) {
                if (selecting) this.selected = selected else contentDescription = "Open ${book.title}"
            },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Jacket(book, Modifier.fillMaxWidth().then(travelling).shadow(lift, RoundedCornerShape(6.dp)))
            if (showProgress && (book.percent > 0 || book.status != Book.UNREAD)) {
                ProgressLine(
                    progress = if (book.status == Book.FINISHED) 1f else book.percent / 100f,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)),
                    height = 4.dp,
                    color = brand.deskAccent,
                    track = Color.Black.copy(alpha = 0.28f),
                )
            }
            if (book.status == Book.FINISHED && !selecting) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(brand.deskAccent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LibrumIcons.Check, contentDescription = null, tint = brand.onDeskAccent, modifier = Modifier.size(13.dp))
                }
            }
            if (selecting) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.extraSmall).padding(4.dp),
                )
            }
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = app.librum.reader.ui.theme.Literata,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 19.sp,
            ),
            color = brand.ink,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 9.dp),
        )
        if (showAuthors && book.author.isNotBlank()) Text(
            book.author,
            style = MaterialTheme.typography.bodySmall,
            color = brand.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun BookRow(
    book: Book,
    onRead: () -> Unit,
    onMore: () -> Unit,
    jacket: Modifier,
    selecting: Boolean = false,
    selected: Boolean = false,
    onSelect: () -> Unit = {},
) {
    val brand = LocalBrandColors.current
    val shape = MaterialTheme.shapes.medium
    val (pillBackground, pillContent) = when (book.status) {
        Book.READING -> brand.accentSoft to brand.onAccentSoft
        Book.FINISHED -> brand.claySoft to brand.onClaySoft
        else -> brand.goldSoft to brand.onGoldSoft
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) brand.accentSoft else brand.cardSurface)
            .combinedClickable(
                onClick = if (selecting) onSelect else onRead,
                onLongClick = if (selecting) onSelect else onMore,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(book, Modifier.width(52.dp).then(jacket))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = app.librum.reader.ui.theme.Literata,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                ),
                color = brand.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.author.isNotBlank()) Text(
                book.author,
                style = MaterialTheme.typography.bodySmall,
                color = brand.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
            if (book.status == Book.READING) {
                ProgressLine(
                    progress = book.percent / 100f,
                    modifier = Modifier.padding(top = 8.dp),
                    height = 4.dp,
                )
            }
            Row(
                Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTag(book.statusLabel(), background = pillBackground, content = pillContent)
                Spacer(Modifier.width(8.dp))
                Text(
                    book.location(),
                    style = MaterialTheme.typography.labelSmall,
                    color = brand.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = { onSelect() })
        } else {
            IconButton(onClick = onMore) { Icon(LibrumIcons.More, contentDescription = "Actions for ${book.title}") }
        }
    }
}

/** Books touched recently, so a half-read book is one tap away. */
@Composable
private fun RecentlyOpened(books: List<Book>, onOpen: (Book) -> Unit) {
    val brand = LocalBrandColors.current
    Column(Modifier.fillMaxWidth()) {
        SectionHeading("Recently opened", meta = "${books.size} books", modifier = Modifier.padding(bottom = 10.dp))
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(books, key = { it.id }) { book ->
                Column(
                    Modifier
                        .width(82.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onOpen(book) },
                ) {
                    Jacket(book, Modifier.fillMaxWidth())
                    if (book.status != Book.UNREAD || book.percent > 0) {
                        ProgressLine(
                            progress = if (book.status == Book.FINISHED) 1f else book.percent / 100f,
                            modifier = Modifier.padding(top = 5.dp),
                            height = 3.dp,
                        )
                    }
                    Text(
                        book.title,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = app.librum.reader.ui.theme.Literata, letterSpacing = 0.sp),
                        color = brand.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** Actions for a set of books picked in the library. */
@Composable
private fun SelectionBar(
    count: Int,
    onShelf: () -> Unit,
    onStatus: () -> Unit,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) { Icon(LibrumIcons.Close, "Cancel selection") }
            Text(
                "$count selected",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onShelf, enabled = count > 0) { Icon(LibrumIcons.Library, "Move to shelf") }
            IconButton(onClick = onStatus, enabled = count > 0) { Icon(LibrumIcons.CheckSquare, "Reading status") }
            IconButton(onClick = onRemove, enabled = count > 0) {
                Icon(LibrumIcons.Trash, "Remove selected books", tint = if (count > 0) MaterialTheme.colorScheme.error else LocalBrandColors.current.muted)
            }
        }
    }
}

@Composable
private fun EmptyLibrary(noBooks: Boolean, onImport: () -> Unit, onClear: () -> Unit) {
    val brand = LocalBrandColors.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyArtwork("books")
        Text(
            if (noBooks) "Your first shelf is ready" else "No books match",
            style = MaterialTheme.typography.headlineSmall,
            color = brand.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            if (noBooks) "Import an EPUB, PDF, or text file to start reading." else "Try another shelf, status, or search.",
            style = MaterialTheme.typography.bodyMedium,
            color = brand.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (noBooks) {
            Button(
                onClick = onImport,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) { Text("Import books") }
        } else {
            TextButton(onClick = onClear, modifier = Modifier.padding(top = 12.dp)) { Text("Show all books") }
        }
    }
}
