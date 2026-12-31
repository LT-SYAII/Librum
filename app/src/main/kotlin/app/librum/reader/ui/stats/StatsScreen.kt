@file:OptIn(ExperimentalMaterial3Api::class)

package app.librum.reader.ui.stats

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import app.librum.reader.data.ReadingDay
import app.librum.reader.data.Session
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.estimatedMinutesLeft
import app.librum.reader.ui.formatDuration
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.YearMonth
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
    val sessions by store.sessions.collectAsStateWithLifecycle()
    val completions by store.completions.collectAsStateWithLifecycle()
    val activity by store.activity.collectAsStateWithLifecycle()
    val goal by settings.goalMinutes.collectAsStateWithLifecycle()
    val monthlyGoal by settings.monthlyGoal.collectAsStateWithLifecycle()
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
    val today = LocalDate.now()
    val dayNames = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val week = remember(daily, today) { dayNames.map { daily[it.toString()] ?: 0L } }
    val todayMillis = week.lastOrNull() ?: 0L
    val total = remember(daily) { daily.values.sum() }
    val streak = remember(daily, today) { readingStreak(daily, today) }
    val rows = remember(byBook, books) {
        byBook.entries
            .mapNotNull { entry -> books?.firstOrNull { it.id == entry.key }?.let { it to entry.value } }
            .sortedByDescending { it.second }
    }
    var detail by rememberSaveable { mutableStateOf(false) }
    var goalDialog by rememberSaveable { mutableStateOf(false) }
    var monthlyDialog by rememberSaveable { mutableStateOf(false) }
    var wrapped by rememberSaveable { mutableStateOf(false) }
    var selectedBook by remember { mutableStateOf<Book?>(null) }

    LaunchedEffect(Unit) { store.refreshStats() }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text("Activity", style = MaterialTheme.typography.displaySmall) })
        },
    ) { padding ->
        if (total <= 0L) {
            EmptyActivity(Modifier.fillMaxSize().padding(padding), onLibrary)
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "today") { GoalRingCard(todayMillis, goal, streak) { goalDialog = true } }
                item(key = "monthly") {
                    MonthlyChallengeCard(monthMillis(daily, YearMonth.from(today)), monthlyGoal) { monthlyDialog = true }
                }
                item(key = "week") { WeekCard(dayNames, week, today) }
                item(key = "records") {
                    RecordsCard(daily, sessions, books.orEmpty().count { it.status == Book.FINISHED })
                }
                item(key = "insights") { InsightsCard(daily, sessions, books) }
                item(key = "left-heading") { SectionTitle("Time left") }
                if (rows.isEmpty()) {
                    item(key = "left-empty") {
                        Text(
                            "Open a book to see how much time is left in it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(rows, key = { it.first.id }) { (book, millis) ->
                        Box(Modifier.animateItem()) {
                            TimeLeftRow(book, millis, onOpen = { onOpen(book.id) }, onDetails = { selectedBook = book })
                        }
                    }
                }
                item(key = "wrapped") { WrappedCard { wrapped = true } }
                item(key = "year") { SeeTheFullYear { detail = true } }
            }
        }
    }

    if (detail) {
        ModalBottomSheet(onDismissRequest = { detail = false }) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ReadingHeatmap(today, daily)
                ReadingCalendar(today, daily)
            }
        }
    }
    if (monthlyDialog) {
        MonthlyGoalDialog(monthlyGoal, settings::setMonthlyGoal) { monthlyDialog = false }
    }
    if (wrapped) {
        WrappedSheet(today, daily ?: emptyMap(), byBook ?: emptyMap(), sessions, completions, books, { wrapped = false })
    }
    selectedBook?.let { book ->
        BookStatsSheet(book, activity, sessions, daily ?: emptyMap(), today, onOpen = {
            selectedBook = null
            onOpen(book.id)
        }) { selectedBook = null }
    }
    if (goalDialog) {
        GoalDialog(
            goal = goal,
            reminder = reminder,
            onGoal = settings::setGoalMinutes,
            onReminder = ::setReminder,
            onDismiss = { goalDialog = false },
        )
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
                        val background by animateColorAsState(
                            targetValue = when {
                                selected == day -> colors.primary
                                time >= 600_000 -> colors.secondaryContainer
                                time > 0 -> colors.surfaceContainerHighest
                                else -> colors.surface
                            },
                            animationSpec = tween(LibrumMotion.Quick),
                            label = "calendar day",
                        )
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
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val reveal by animateFloatAsState(if (shown) 1f else 0f, tween(900), label = "year reveal")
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
                        color = if (millis == 0L) colors.surfaceVariant.copy(alpha = 0.5f * reveal)
                        else colors.primary.copy(alpha = (0.18f + 0.82f * fraction) * reveal),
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
private fun GoalRingCard(todayMillis: Long, goal: Int, streak: Int, onGoal: () -> Unit) {
    val brand = LocalBrandColors.current
    val minutes = (todayMillis / 60_000).toInt()
    val fraction by animateFloatAsState(
        targetValue = if (goal > 0) (minutes.toFloat() / goal).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(LibrumMotion.Slow),
        label = "goal ring",
    )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = brand.desk,
        contentColor = brand.onDesk,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Set daily goal", onClick = onGoal),
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    val inset = stroke / 2
                    val arc = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = brand.goalTrack,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arc,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                    if (fraction > 0f) {
                        drawArc(
                            color = brand.deskAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arc,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$minutes",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 34.sp),
                        color = brand.onDesk,
                    )
                    Text("min", style = MaterialTheme.typography.labelSmall, color = brand.onDesk.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text("Today", style = MaterialTheme.typography.labelMedium, color = brand.deskLabel)
                Text(
                    when {
                        goal <= 0 -> "Set a daily reading goal"
                        minutes >= goal -> "Goal reached today"
                        minutes == 0 -> "${goal} min is waiting for you"
                        else -> "${goal - minutes} min to reach your $goal min goal"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
                    color = brand.onDesk,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (streak > 0) {
                    Row(
                        Modifier
                            .padding(top = 12.dp)
                            .clip(CircleShape)
                            .background(brand.deskAccent)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "$streak-day streak",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = brand.onDeskAccent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun WeekCard(days: List<LocalDate>, values: List<Long>, today: LocalDate) {
    val brand = LocalBrandColors.current
    val top = max(1L, values.maxOrNull() ?: 1L)
    val weekTotal = values.sum()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = brand.cardSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "This week",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    modifier = Modifier.weight(1f),
                )
                Text(formatDuration(weekTotal), style = MaterialTheme.typography.bodySmall, color = brand.muted)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .height(130.dp)
                    .semantics {
                        contentDescription = "This week: " + days.indices.joinToString(", ") {
                            "${DayNames[days[it].dayOfWeek.value - 1]} ${values[it] / 60_000} minutes"
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEachIndexed { index, date ->
                    val fraction = (values[index].toFloat() / top).coerceIn(0f, 1f)
                    val isToday = date == today
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(maxOf(4.dp, 100.dp * fraction))
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(if (isToday) brand.pine else brand.weekBar),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            DayInitials[date.dayOfWeek.value - 1],
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isToday) brand.ink else brand.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeLeftRow(book: Book, millis: Long, onOpen: () -> Unit, onDetails: () -> Unit = {}) {
    val brand = LocalBrandColors.current
    val left = estimatedMinutesLeft(book.percent, millis)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(book, Modifier.width(34.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    left?.let { "$it min left" } ?: "${book.percent}% read",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.muted,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }
            LinearProgressIndicator(
                progress = { book.percent / 100f },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp),
                color = brand.progressFill,
                trackColor = brand.progressTrack,
                drawStopIndicator = {},
            )
        }
        IconButton(onClick = onDetails) {
            Icon(LibrumIcons.Clock, contentDescription = "Reading details for ${book.title}", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SeeTheFullYear(onClick: () -> Unit) {
    val brand = LocalBrandColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "See the full year",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            color = brand.progressFill,
            modifier = Modifier.weight(1f),
        )
        Icon(LibrumIcons.ChevronRight, contentDescription = null, tint = brand.progressFill, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun GoalDialog(goal: Int, reminder: Boolean, onGoal: (Int) -> Unit, onReminder: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily goal") },
        text = {
            Column {
                Text(
                    "Set how long you want to read each day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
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
