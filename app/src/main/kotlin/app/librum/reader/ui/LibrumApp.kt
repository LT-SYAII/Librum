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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.librum.reader.ui.theme.LocalBrandColors
import app.librum.reader.ui.theme.LibrumTheme
import kotlinx.coroutines.launch

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab("library", "Library", LibrumIcons.Library),
    Tab("notebook", "Notebook", LibrumIcons.Notebook),
    Tab("stats", "Activity", LibrumIcons.Activity),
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
    val marks by store.marks.collectAsStateWithLifecycle()

    LibrumTheme(wallpaperColors = wallpaper) {
        val brand = LocalBrandColors.current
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
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut(),
                    ) {
                        NavigationRail(containerColor = brand.navContainer) {
                            Spacer(Modifier.weight(1f))
                            Tabs.forEach { tab ->
                                val selected = route == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navController.openTab(tab.route) },
                                    icon = {
                                        Box(
                                            Modifier
                                                .size(56.dp, 32.dp)
                                                .background(if (selected) brand.lime else Color.Transparent, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                                        }
                                    },
                                    label = {
                                        Text(
                                            tab.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        indicatorColor = Color.Transparent,
                                        selectedIconColor = brand.onLime,
                                        unselectedIconColor = brand.muted,
                                        selectedTextColor = brand.ink,
                                        unselectedTextColor = brand.muted,
                                    ),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        snackbarHost = { SnackbarHost(snackbar) },
                        contentWindowInsets = if (reading) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
                        bottomBar = {
                            AnimatedVisibility(
                                visible = !rail && !reading,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                            ) {
                                Column(Modifier.background(brand.navContainer)) {
                                    HorizontalDivider(thickness = 1.dp, color = brand.navLine)
                                    NavigationBar(
                                        containerColor = brand.navContainer,
                                        tonalElevation = 0.dp,
                                        modifier = Modifier.height(76.dp),
                                    ) {
                                        Tabs.forEach { tab ->
                                            val selected = route == tab.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { navController.openTab(tab.route) },
                                                icon = {
                                                    val count = if (tab.route == "notebook") marks.size else 0
                                                    Box(
                                                        Modifier
                                                            .size(56.dp, 32.dp)
                                                            .background(if (selected) brand.lime else Color.Transparent, CircleShape),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (count > 0) {
                                                            BadgedBox(badge = { Badge { Text(count.coerceAtMost(99).toString()) } }) {
                                                                Icon(tab.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                                                            }
                                                        } else {
                                                            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                                                        }
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        tab.label,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    indicatorColor = Color.Transparent,
                                                    selectedIconColor = brand.onLime,
                                                    unselectedIconColor = brand.muted,
                                                    selectedTextColor = brand.ink,
                                                    unselectedTextColor = brand.muted,
                                                ),
                                            )
                                        }
                                    }
                                }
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
                                            fadeIn(tween(280)) + scaleIn(initialScale = 0.96f, animationSpec = tween(280))
                                        } else {
                                            fadeIn(tween(220))
                                        }
                                    },
                                    exitTransition = {
                                        if (initialState.isReader()) {
                                            fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200))
                                        } else {
                                            fadeOut(tween(90))
                                        }
                                    },
                                    popEnterTransition = { fadeIn(tween(240)) },
                                    popExitTransition = {
                                        if (initialState.isReader()) {
                                            fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200))
                                        } else {
                                            fadeOut(tween(90))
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
