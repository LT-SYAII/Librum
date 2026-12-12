@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.stats

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.librum.reader.Book
import app.librum.reader.ReadingReminder
import app.librum.reader.data.AppSettings
import app.librum.reader.data.LibraryStore
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.formatDuration
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.theme.LocalBrandColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.math.roundToInt

private val DayInitials = arrayOf("M", "T", "W", "T", "F", "S", "S")
private val DayNames = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** A dashboard for the hours spent reading: today, the last seven days, and every book. */
@Composable
fun StatsScreen(store: LibraryStore, settings: AppSettings, onLibrary: () -> Unit, onOpen: (String) -> Unit) {
    val daily by store.daily.collectAsStateWithLifecycle()
    val byBook by store.byBook.collectAsStateWithLifecycle()
    val books by store.books.collectAsStateWithLifecycle()
    val goal by settings.goalMinutes.collectAsStateWithLifecycle()
    val reminder by settings.reminder.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            settings.setReminder(true)
            ReadingReminder.schedule(context)
        }
    }
    fun setReminder(enabled: Boolean) {
        if (!enabled) {
            settings.setReminder(false)
            ReadingReminder.cancel(context)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            settings.setReminder(true)
            ReadingReminder.schedule(context)
        }
    }
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val today = LocalDate.now()
    val dayNames = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val week = remember(daily, today) { dayNames.map { daily[it.toString()] ?: 0L } }
    val weekTotal = remember(week) { week.sum() }
    val todayMillis = week.lastOrNull() ?: 0L
    val total = remember(daily) { daily.values.sum() }
    val streak = remember(daily, today) { readingStreak(daily, today) }
    val rows = remember(byBook, books) {
        byBook.entries
            .mapNotNull { entry -> books?.firstOrNull { it.id == entry.key }?.let { it to entry.value } }
            .sortedByDescending { it.second }
    }

    LaunchedEffect(Unit) { store.refreshStats() }

    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text("Activity", style = MaterialTheme.typography.displaySmall) },
                scrollBehavior = behavior,
            )
        },
    ) { padding ->
        if (total <= 0L) {
            EmptyActivity(Modifier.fillMaxSize().padding(padding), onLibrary)
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "today") { TodayCard(todayMillis, weekTotal, total, streak) }
                item(key = "goal") { GoalCard(todayMillis, goal, reminder, onGoal = settings::setGoalMinutes, onReminder = ::setReminder) }
                item(key = "week") { WeekCard(dayNames, week, today) }
                item(key = "calendar") { ReadingCalendar(today, daily) }
                item(key = "heatmap") { ReadingHeatmap(today, daily) }
                item(key = "heading") {
                    Text(
                        "By book",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(rows, key = { it.first.id }) { (book, millis) ->
                    BookTime(book, millis, onOpen = { onOpen(book.id) })
                }
            }
        }
    }
}

@Composable
private fun ReadingCalendar(today: LocalDate, daily: Map<String, Long>) {
    val colors = MaterialTheme.colorScheme
    val dates = remember(today) { (27 downTo 0).map { today.minusDays(it.toLong()) } }
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    var selected by rememberSaveable(today.toEpochDay()) { mutableStateOf(today.toString()) }
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Last four weeks", style = MaterialTheme.typography.titleLarge)
            Text("${LocalDate.parse(selected).format(formatter)} · ${formatDuration(daily[selected] ?: 0)}",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
            dates.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { date ->
                        val day = date.toString()
                        val time = daily[day] ?: 0
                        val background = when {
                            selected == day -> colors.primary
                            time >= 600_000 -> colors.secondaryContainer
                            time > 0 -> colors.surfaceContainerHighest
                            else -> colors.surface
                        }
                        Box(Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.small)
                            .background(background).clickable { selected = day }
                            .semantics { contentDescription = "${date.format(formatter)}: ${formatDuration(time)}" },
                            contentAlignment = Alignment.Center) {
                            Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                                color = if (selected == day) colors.onPrimary else colors.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingHeatmap(today: LocalDate, daily: Map<String, Long>) {
    val colors = MaterialTheme.colorScheme
    val days = remember(today) { (363 downTo 0).map { today.minusDays(it.toLong()) } }
    val peak = remember(daily) { max(1L, daily.values.maxOrNull() ?: 1L) }
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("The reading year", style = MaterialTheme.typography.titleLarge)
            Text(
                "52 weeks, darkest for the longest days",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Canvas(Modifier.fillMaxWidth().padding(top = 14.dp).height(92.dp)) {
                val cell = minOf(size.width / 52f, size.height / 7f)
                val gap = (cell * 0.18f).coerceAtLeast(1f)
                days.forEachIndexed { index, date ->
                    val millis = daily[date.toString()] ?: 0L
                    val fraction = (millis.toFloat() / peak).coerceIn(0f, 1f)
                    drawRoundRect(
                        color = if (millis == 0L) colors.surfaceVariant.copy(alpha = 0.5f)
                        else colors.primary.copy(alpha = 0.18f + 0.82f * fraction),
                        topLeft = Offset((index / 7) * cell, (index % 7) * cell),
                        size = Size(cell - gap, cell - gap),
                        cornerRadius = CornerRadius(gap),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCard(todayMillis: Long, weekMillis: Long, totalMillis: Long, streak: Int) {
    val colors = MaterialTheme.colorScheme
    val brand = LocalBrandColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box {
            // Two soft rings echo the page ornament without competing with the numbers.
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    color = colors.onPrimaryContainer.copy(alpha = 0.055f),
                    radius = size.minDimension * 0.85f,
                    center = Offset(size.width * 0.98f, size.height * 0.02f),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = 0.10f),
                    radius = size.minDimension * 0.5f,
                    center = Offset(size.width * 1.02f, size.height * 0.10f),
                )
            }
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TODAY",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimaryContainer.copy(alpha = 0.7f),
                        )
                        Text(
                            formatDuration(todayMillis),
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp, lineHeight = 44.sp),
                            color = colors.onPrimaryContainer,
                        )
                        Text(
                            if (todayMillis > 0) "of reading, page by page" else "No pages turned yet today",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer.copy(alpha = 0.72f),
                        )
                    }
                    Box(
                        Modifier.size(58.dp).background(colors.onPrimaryContainer.copy(alpha = 0.10f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            LibrumIcons.Flame,
                            contentDescription = null,
                            tint = if (streak > 0) brand.terracotta else colors.onPrimaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Metric("This week", formatDuration(weekMillis))
                    Metric("All time", formatDuration(totalMillis))
                    Metric("Streak", "$streak ${if (streak == 1) "day" else "days"}")
                }
            }
        }
    }
}

@Composable
private fun GoalCard(todayMillis: Long, goal: Int, reminder: Boolean, onGoal: (Int) -> Unit, onReminder: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    if (goal > 0) "${formatDuration(todayMillis)} / $goal min" else "Off",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
            }
            if (goal > 0) {
                LinearProgressIndicator(
                    progress = { (todayMillis / (goal * 60_000f)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(6.dp),
                )
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min").forEach { (value, label) ->
                    FilterChip(selected = goal == value, onClick = { onGoal(value) }, label = { Text(label) })
                }
            }
            FilterChip(
                selected = reminder,
                onClick = { onReminder(!reminder) },
                label = { Text("Remind me at 20:00") },
                leadingIcon = { Icon(LibrumIcons.Clock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onPrimaryContainer.copy(alpha = 0.66f),
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun WeekCard(days: List<LocalDate>, values: List<Long>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val top = max(1L, values.maxOrNull() ?: 1L)
    val weekTotal = values.sum()
    val best = values.indices.maxByOrNull { values[it] }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Last seven days", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${formatDuration(weekTotal / 7)} on an average day",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    formatDuration(weekTotal),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primary,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                days.forEachIndexed { index, date ->
                    val millis = values[index]
                    val fraction = (millis.toFloat() / top).coerceIn(0f, 1f)
                    val target = if (shown) maxOf(4.dp, 112.dp * fraction) else 4.dp
                    val height by animateDpAsState(
                        targetValue = target,
                        animationSpec = tween(700, delayMillis = index * 55, easing = FastOutSlowInEasing),
                        label = "day $index",
                    )
                    val isToday = date == today
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (millis > 0) shortDuration(millis) else "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (millis > 0) colors.onSurfaceVariant else colors.outlineVariant,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.fillMaxWidth().height(112.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(112.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.surfaceVariant.copy(alpha = 0.45f)),
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(height)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isToday) {
                                            Brush.verticalGradient(listOf(colors.primary, colors.tertiary))
                                        } else {
                                            Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.5f), colors.primary.copy(alpha = 0.32f)))
                                        },
                                    ),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            DayInitials[date.dayOfWeek.value - 1],
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isToday) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                }
            }
            if (best != null && values[best] > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        LibrumIcons.Clock,
                        contentDescription = null,
                        tint = colors.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Best day: ${DayNames[days[best].dayOfWeek.value - 1]}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookTime(book: Book, millis: Long, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Jacket(book, Modifier.width(40.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinearProgressIndicator(
                        progress = { book.percent / 100f },
                        modifier = Modifier.weight(1f).height(3.dp),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${book.percent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                val left = if (book.percent in 1..99 && millis > 0) {
                    (millis.toDouble() * (100 - book.percent) / book.percent / 60_000).roundToInt()
                } else {
                    null
                }
                if (left != null) {
                    Text(
                        "About $left min to finish",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                formatDuration(millis),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyActivity(modifier: Modifier, onLibrary: () -> Unit) {
    Column(
        modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(104.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                LibrumIcons.Clock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Text(
            "The first minutes",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            "Time spent in the reader adds up here. Open a book, turn a few pages, and come back to see the shape of your week.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(onClick = onLibrary, modifier = Modifier.padding(top = 20.dp)) { Text("Browse the library") }
    }
}

private fun shortDuration(millis: Long): String =
    if (millis >= 3_600_000) "${millis / 3_600_000}h" else "${max(1, millis / 60_000)}m"

/** Days read in a row, counting back from today (or yesterday when today is still blank). */
private fun readingStreak(daily: Map<String, Long>, today: LocalDate): Int {
    var day = if ((daily[today.toString()] ?: 0L) > 0L) today else today.minusDays(1)
    var streak = 0
    while ((daily[day.toString()] ?: 0L) > 0L) {
        streak++
        day = day.minusDays(1)
    }
    return streak
}
