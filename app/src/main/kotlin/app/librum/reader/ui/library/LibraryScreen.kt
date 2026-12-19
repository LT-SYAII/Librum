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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import app.librum.reader.ui.LibrumChip
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.estimatedMinutesLeft
import app.librum.reader.ui.location
import app.librum.reader.ui.sharedJacket
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    val importing by store.importProgress.collectAsStateWithLifecycle()
    val sort by settings.sort.collectAsStateWithLifecycle()
    val listView by settings.listView.collectAsStateWithLifecycle()
    val wallpaper by settings.wallpaper.collectAsStateWithLifecycle()

    var shelfName by rememberSaveable { mutableStateOf<String?>(null) }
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

    fun toggle(id: String) {
        if (!chosen.remove(id)) chosen += id
    }

    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) store.backup(uri)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) store.restore(uri) { ok -> if (ok) clearJacketCache() }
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
    val shown = remember(books, shelfName, status, needle, sort) {
        val matching = books.filter { book ->
            (shelfName == null || book.shelf == shelfName) &&
                (status < 0 || book.status == status) &&
                (needle.isEmpty() || book.title.contains(needle, true) || book.author.contains(needle, true))
        }
        when (sort) {
            AppSettings.Sort.TITLE -> matching.sortedWith(compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.title })
            AppSettings.Sort.AUTHOR -> matching.sortedWith(
                compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.author }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
            )
            AppSettings.Sort.PROGRESS -> matching.sortedByDescending { if (it.status == Book.FINISHED) 100 else it.percent }
            else -> matching
        }
    }
    val featured = remember(books) {
        books.filter { it.status == Book.READING }.maxByOrNull { it.opened }
            ?: books.firstOrNull { it.status == Book.UNREAD }
            ?: books.firstOrNull()
    }
    val recent = remember(books, featured) {
        books.filter { it.opened > 0 && it.id != featured?.id }.sortedByDescending { it.opened }.take(8)
    }
    val browsing = !searching && needle.isEmpty() && shelfName == null && status < 0

    BackHandler(enabled = searching) {
        searching = false
        query = ""
    }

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
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "library bar",
            ) { isSearching ->
                if (isSearching) {
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    TopAppBar(
                        title = {
                            TextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                                placeholder = { Text("Search title or author") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                searching = false
                                query = ""
                            }) { Icon(LibrumIcons.ArrowLeft, contentDescription = "Close search") }
                        },
                    )
                } else {
                    TopAppBar(
                        title = { Text("Library", style = MaterialTheme.typography.displaySmall) },
                        actions = {
                            IconButton(onClick = { searching = true }, modifier = Modifier.size(44.dp)) {
                                Icon(LibrumIcons.Search, contentDescription = "Search books", modifier = Modifier.size(22.dp))
                            }
                            Box {
                                IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(44.dp)) {
                                    Icon(LibrumIcons.Sliders, contentDescription = "Library options", modifier = Modifier.size(22.dp))
                                }
                                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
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
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Reading status") },
                                        leadingIcon = { Icon(LibrumIcons.CheckSquare, contentDescription = null) },
                                        onClick = { sortMenu = false; statusFiltering = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (listView) "Use cover grid" else "Use list view") },
                                        leadingIcon = { Icon(if (listView) LibrumIcons.Grid else LibrumIcons.List, contentDescription = null) },
                                        onClick = { sortMenu = false; settings.setListView(!listView) },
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
                                }
                            }
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            if (!selecting) {
                val brand = LocalBrandColors.current
                ExtendedFloatingActionButton(
                    onClick = onImport,
                    containerColor = brand.lime,
                    contentColor = brand.onLime,
                    shape = CircleShape,
                    icon = { Icon(LibrumIcons.Plus, contentDescription = "Import books", modifier = Modifier.size(20.dp)) },
                    text = { Text("Import", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.height(48.dp),
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selecting,
                enter = slideInVertically(tween(LibrumMotion.Standard)) { it } + fadeIn(tween(LibrumMotion.Standard)),
                exit = slideOutVertically(tween(LibrumMotion.Quick)) { it } + fadeOut(tween(LibrumMotion.Quick)),
            ) {
                SelectionBar(
                    count = chosen.size,
                    onShelf = { if (chosen.isNotEmpty()) bulkShelf = true },
                    onStatus = { if (chosen.isNotEmpty()) bulkStatus = true },
                    onRemove = { if (chosen.isNotEmpty()) bulkRemove = true },
                    onCancel = {
                        selecting = false
                        chosen.clear()
                    },
                )
            }
        },
    ) { padding ->
        val open: (Book) -> Unit = { detail = it }
        if (loadedBooks == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (listView) {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            ) {
                if (importing != null) item(key = "import") { ImportBanner(importing) }
                if (browsing && featured != null) {
                    item(key = "desk") {
                        ReadingDesk(
                            book = featured,
                            byBook = byBook[featured.id] ?: 0L,
                            onOpen = { read(featured, "hero-${featured.id}", restart = featured.status == Book.FINISHED) },
                            visibility = visibility,
                            jacketKey = "hero-${featured.id}".takeIf { travelKey == it },
                            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
                        )
                    }
                }
                if (browsing && books.size > 9 && recent.isNotEmpty()) {
                    item(key = "recent") { RecentlyOpened(recent) { read(it, "tile-${it.id}") } }
                }
                if (!searching) {
                    item(key = "shelves") {
                        ShelfChips(shelves, shelf, onSelect = { shelfName = shelves.getOrNull(it) }, onNew = { newShelf = true })
                    }
                }
                items(shown, key = { it.id }) { book ->
                    val key = "tile-${book.id}"
                    Box(Modifier.animateItem()) {
                        BookRow(
                            book,
                            onRead = { if (selecting) toggle(book.id) else read(book, key) },
                            onMore = { if (selecting) toggle(book.id) else open(book) },
                            jacket = if (travelKey == key) Modifier.sharedJacket(key, visibility) else Modifier,
                            selecting = selecting,
                            selected = book.id in chosen,
                            onSelect = { toggle(book.id) },
                        )
                    }
                }
                if (shown.isEmpty()) item(key = "empty") { EmptyLibrary(books.isEmpty(), onImport) { status = -1; shelfName = null; query = "" } }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
                        )
                    }
                }
                if (browsing && books.size > 9 && recent.isNotEmpty()) {
                    item(key = "recent", span = { GridItemSpan(maxLineSpan) }) { RecentlyOpened(recent) { read(it, "tile-${it.id}") } }
                }
                if (!searching) {
                    item(key = "shelves", span = { GridItemSpan(maxLineSpan) }) {
                        ShelfChips(shelves, shelf, onSelect = { shelfName = shelves.getOrNull(it) }, onNew = { newShelf = true })
                    }
                }
                items(shown, key = { it.id }, span = { GridItemSpan(1) }) { book ->
                    Box(Modifier.animateItem()) {
                        BookTile(
                            book = book,
                            onDetails = { if (selecting) toggle(book.id) else open(book) },
                            onRead = { if (selecting) toggle(book.id) else read(book, "tile-${book.id}") },
                            visibility = visibility,
                            jacketKey = "tile-${book.id}".takeIf { travelKey == it },
                            selecting = selecting,
                            selected = book.id in chosen,
                            onSelect = { toggle(book.id) },
                        )
                    }
                }
                if (shown.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibrary(books.isEmpty(), onImport) { status = -1; shelfName = null; query = "" }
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
        )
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
            text = { Text("This removes the library copies with their saved places and reading history. The original files stay where they are.") },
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
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val (done, total) = importing
        val shown by animateFloatAsState(
            targetValue = done.toFloat() / total,
            animationSpec = tween(LibrumMotion.Standard),
            label = "import progress",
        )
        LinearProgressIndicator(
            progress = { shown },
            modifier = Modifier.width(72.dp).height(4.dp),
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
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandColors.current
    val shape = RoundedCornerShape(28.dp)
    // One orchestrated entrance for the first thing on the screen.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    val left = estimatedMinutesLeft(book.percent, byBook)
    val place = if (book.pdf()) "Page ${book.section + 1}" else "Chapter ${book.section + 1}"
    val meta = listOfNotNull(place, "${book.percent}%", left?.let { "about $it min left" }).joinToString(" · ")

    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = 0.4f + 0.6f * entrance.value
                translationY = (1f - entrance.value) * 28.dp.toPx()
            }
            .clip(shape)
            .background(brand.desk)
            .clickable(onClick = onOpen)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val travelling = if (jacketKey != null) Modifier.sharedJacket(jacketKey, visibility) else Modifier
        Jacket(book, Modifier.width(84.dp).shadow(6.dp, RoundedCornerShape(6.dp)).then(travelling))
        Spacer(Modifier.width(16.dp))
        Column(
            Modifier.weight(1f).height(120.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (book.status == Book.READING) "CONTINUE READING" else "UP NEXT",
                style = MaterialTheme.typography.labelSmall,
                color = brand.deskLabel,
                maxLines = 1,
            )
            Text(
                book.title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp),
                color = brand.onDesk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = brand.deskMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onOpen,
                colors = ButtonDefaults.buttonColors(containerColor = brand.deskAccent, contentColor = brand.onLime),
                contentPadding = PaddingValues(horizontal = 20.dp),
                shape = CircleShape,
                modifier = Modifier.height(44.dp),
            ) {
                Text(
                    when (book.status) {
                        Book.READING -> "Continue"
                        Book.FINISHED -> "Read again"
                        else -> "Read"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The shelf row: one pill per shelf, plus a round button for a new one. */
@Composable
private fun ShelfChips(shelves: List<String>, selected: Int, onSelect: (Int) -> Unit, onNew: () -> Unit) {
    val brand = LocalBrandColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LibrumChip("All", selected < 0) { onSelect(-1) }
        shelves.forEachIndexed { index, name ->
            LibrumChip(name, index == selected) { onSelect(index) }
        }
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onNew)
                .semantics { contentDescription = "New shelf" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(LibrumIcons.Plus, contentDescription = null, tint = brand.ink, modifier = Modifier.size(18.dp))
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
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed) 16.dp else 2.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "lift")
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.6f), label = "scale")
    val travelling = if (jacketKey != null) Modifier.sharedJacket(jacketKey, visibility) else Modifier

    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = if (pressed) -6.dp.toPx() else 0f
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = if (selecting) onSelect else onRead,
                onLongClick = if (selecting) onSelect else onDetails,
                onClickLabel = if (selecting) "Select book" else "Read book",
                onLongClickLabel = if (selecting) "Select book" else "Book details",
            )
            .semantics(mergeDescendants = true) { contentDescription = "Open ${book.title}" },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Jacket(book, Modifier.fillMaxWidth().then(travelling).shadow(lift, RoundedCornerShape(4.dp)))
            if (book.percent > 0 || book.status != Book.UNREAD) {
                LinearProgressIndicator(
                    progress = { if (book.status == Book.FINISHED) 1f else book.percent / 100f },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)),
                    color = LocalBrandColors.current.lime,
                    trackColor = Color.Black.copy(alpha = 0.28f),
                    drawStopIndicator = {},
                )
            }
            if (selecting) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onSelect() },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                )
            }
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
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
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = if (selecting) onSelect else onRead,
                onLongClick = if (selecting) onSelect else onMore,
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(book, Modifier.width(54.dp).then(jacket))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                book.author,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.status == Book.READING) {
                LinearProgressIndicator(
                    progress = { book.percent / 100f },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp),
                    color = LocalBrandColors.current.progressFill,
                    trackColor = LocalBrandColors.current.progressTrack,
                    drawStopIndicator = {},
                )
            }
            Text(
                if (book.status == Book.READING) "${book.location()}, ${book.percent}% read" else book.statusLabel(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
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
    Column(Modifier.fillMaxWidth()) {
        Text("Recently opened", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
        LazyRow(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(books, key = { it.id }) { book ->
                Column(
                    Modifier
                        .width(76.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onOpen(book) },
                ) {
                    Jacket(book, Modifier.fillMaxWidth())
                    Text(
                        book.title,
                        style = MaterialTheme.typography.labelSmall,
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
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Text(
                "$count selected",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
            TextButton(onClick = onShelf, enabled = count > 0) { Text("Shelf") }
            TextButton(onClick = onStatus, enabled = count > 0) { Text("Status") }
            TextButton(
                onClick = onRemove,
                enabled = count > 0,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Remove") }
        }
    }
}

@Composable
private fun EmptyLibrary(noBooks: Boolean, onImport: () -> Unit, onClear: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                LibrumIcons.OpenBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Text(
            if (noBooks) "Your first shelf is ready" else "No books match",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            if (noBooks) "Import an EPUB, PDF, or text file to start reading." else "Try another shelf, status, or search.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (noBooks) {
            Button(onClick = onImport, modifier = Modifier.padding(top = 20.dp)) { Text("Import books") }
        } else {
            TextButton(onClick = onClear, modifier = Modifier.padding(top = 12.dp)) { Text("Show all books") }
        }
    }
}
