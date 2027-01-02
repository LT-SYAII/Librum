@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)

package app.librum.reader.ui

import android.content.ActivityNotFoundException
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.librum.reader.data.AppSettings
import app.librum.reader.data.LibraryStore
import app.librum.reader.data.ReaderPreferences
import app.librum.reader.ui.library.LibraryScreen
import app.librum.reader.ui.notebook.NotebookScreen
import app.librum.reader.ui.reader.ReaderScreen
import app.librum.reader.ui.stats.StatsScreen
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LibrumTheme
import app.librum.reader.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

private val Destinations = listOf(
    NavDestination("library", "Library", LibrumIcons.Library),
    NavDestination("notebook", "Notebook", LibrumIcons.Notebook),
    NavDestination("stats", "Activity", LibrumIcons.Activity),
)

private const val ReaderRoute = "reader/{book}?section={section}&anchor={anchor}"

private val ImportTypes = arrayOf(
    "application/epub+zip", "application/pdf", "text/plain", "application/zip", "application/octet-stream",
)

private fun readerRoute(book: String, section: Int, anchor: Int) = "reader/$book?section=$section&anchor=$anchor"

private fun NavBackStackEntry.isReader() = destination.route?.startsWith("reader/") == true

private fun NavHostController.openTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * One activity, one navigation host. The three tabs share a navigation bar, or a rail on wide
 * screens. The reader takes the whole window and receives the jacket from the library.
 */
@Composable
fun LibrumApp(store: LibraryStore, settings: AppSettings, reader: ReaderPreferences) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val reading = route?.startsWith("reader/") == true
    val wallpaper by settings.wallpaper.collectAsStateWithLifecycle()
    val accent by settings.accent.collectAsStateWithLifecycle()
    val minimalNav by settings.minimalNav.collectAsStateWithLifecycle()
    val marks by store.marks.collectAsStateWithLifecycle()

    LibrumTheme(wallpaperColors = wallpaper, accent = accent) {
        AppLockGate(settings) {
        val reduced = LocalReducedMotion.current
        fun duration(ms: Int) = if (reduced) 0 else ms
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        LaunchedEffect(store) {
            for (notice in store.notices) {
                val result = snackbar.showSnackbar(notice.text, actionLabel = notice.action, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) notice.act?.invoke()
            }
        }

        // Which jacket travels into the reader: "hero-<id>" from the reading desk or "tile-<id>" from the grid.
        var travelKey by rememberSaveable { mutableStateOf("") }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rail = maxWidth >= 640.dp
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { store.import(it) }
            val openBook: (String, Int, Int) -> Unit = { book, section, anchor ->
                navController.navigate(readerRoute(book, section, anchor)) { launchSingleTop = true }
            }

            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = rail && !reading,
                        enter = expandHorizontally(tween(duration(LibrumMotion.Standard))) + fadeIn(tween(duration(LibrumMotion.Standard))),
                        exit = shrinkHorizontally(tween(duration(LibrumMotion.Quick))) + fadeOut(tween(duration(LibrumMotion.Quick))),
                    ) {
                        LibrumNavigationRail(
                            destinations = Destinations,
                            current = route,
                            badges = remember(marks) { mapOf("notebook" to marks.size) },
                            minimal = minimalNav,
                            onSelect = { navController.openTab(it) },
                        )
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        snackbarHost = {
                            SnackbarHost(snackbar) { data ->
                                Snackbar(snackbarData = data, shape = MaterialTheme.shapes.medium)
                            }
                        },
                        contentWindowInsets = if (reading) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
                        bottomBar = {
                            AnimatedVisibility(
                                visible = !rail && !reading,
                                enter = slideInVertically(tween(duration(LibrumMotion.Standard))) { it } + fadeIn(tween(duration(LibrumMotion.Standard))),
                                exit = slideOutVertically(tween(duration(LibrumMotion.Quick))) { it } + fadeOut(tween(duration(LibrumMotion.Quick))),
                            ) {
                                LibrumNavigationBar(
                                    destinations = Destinations,
                                    current = route,
                                    badges = remember(marks) { mapOf("notebook" to marks.size) },
                                    minimal = minimalNav,
                                    onSelect = { navController.openTab(it) },
                                )
                            }
                        },
                    ) { padding ->
                        SharedTransitionLayout(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                            CompositionLocalProvider(LocalSharedTransition provides this) {
                                NavHost(
                                    navController = navController,
                                    startDestination = "library",
                                    enterTransition = {
                                        if (targetState.isReader()) {
                                            fadeIn(tween(duration(LibrumMotion.Slow))) +
                                                scaleIn(initialScale = if (reduced) 1f else 0.94f, animationSpec = tween(duration(LibrumMotion.Slow)))
                                        } else {
                                            fadeIn(tween(duration(LibrumMotion.Standard))) +
                                                slideInVertically(tween(duration(LibrumMotion.Standard))) { if (reduced) 0 else it / 28 }
                                        }
                                    },
                                    exitTransition = {
                                        if (initialState.isReader()) {
                                            fadeOut(tween(duration(LibrumMotion.Quick))) +
                                                scaleOut(targetScale = if (reduced) 1f else 0.96f, animationSpec = tween(duration(LibrumMotion.Quick)))
                                        } else {
                                            fadeOut(tween(duration(LibrumMotion.Quick)))
                                        }
                                    },
                                    popEnterTransition = {
                                        fadeIn(tween(duration(LibrumMotion.Standard))) +
                                            slideInVertically(tween(duration(LibrumMotion.Standard))) { if (reduced) 0 else -it / 28 }
                                    },
                                    popExitTransition = {
                                        if (initialState.isReader()) {
                                            fadeOut(tween(duration(LibrumMotion.Quick))) +
                                                scaleOut(targetScale = if (reduced) 1f else 0.96f, animationSpec = tween(duration(LibrumMotion.Quick)))
                                        } else {
                                            fadeOut(tween(duration(LibrumMotion.Quick)))
                                        }
                                    },
                                ) {
                                    composable("library") {
                                        LibraryScreen(
                                            store = store,
                                            settings = settings,
                                            onImport = {
                                                if (store.importProgress.value != null) {
                                                    scope.launch { snackbar.showSnackbar("An import is already in progress.") }
                                                } else try {
                                                    picker.launch(ImportTypes)
                                                } catch (_: ActivityNotFoundException) {
                                                    scope.launch { snackbar.showSnackbar("No document picker is available on this device.") }
                                                }
                                            },
                                            travelKey = travelKey,
                                            onTravel = { key, book, section, anchor ->
                                                travelKey = key
                                                openBook(book, section, anchor)
                                            },
                                            visibility = this,
                                        )
                                    }
                                    composable("notebook") {
                                        NotebookScreen(
                                            store = store,
                                            onOpen = { mark -> openBook(mark.book, mark.section, mark.start) },
                                            onLibrary = { navController.openTab("library") },
                                        )
                                    }
                                    composable("stats") {
                                        StatsScreen(
                                            store = store,
                                            settings = settings,
                                            onLibrary = { navController.openTab("library") },
                                            onOpen = { openBook(it, -1, -1) },
                                        )
                                    }
                                    composable(
                                        ReaderRoute,
                                        arguments = listOf(
                                            navArgument("book") { type = NavType.StringType },
                                            navArgument("section") { type = NavType.IntType; defaultValue = -1 },
                                            navArgument("anchor") { type = NavType.IntType; defaultValue = -1 },
                                        ),
                                    ) { backStack ->
                                        ReaderScreen(
                                            bookId = backStack.arguments?.getString("book").orEmpty(),
                                            startSection = backStack.arguments?.getInt("section") ?: -1,
                                            startAnchor = backStack.arguments?.getInt("anchor") ?: -1,
                                            travelKey = travelKey,
                                            store = store,
                                            preferences = reader,
                                            onBack = { navController.popBackStack() },
                                            visibility = this,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
