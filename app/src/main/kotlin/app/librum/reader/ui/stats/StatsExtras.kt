@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.librum.reader.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.librum.reader.Book
import app.librum.reader.data.ReadingDay
import app.librum.reader.data.Session
import app.librum.reader.data.genre
import app.librum.reader.ui.LibrumIcons
import app.librum.reader.ui.Panel
import app.librum.reader.ui.PillTag
import app.librum.reader.ui.ProgressLine
import app.librum.reader.ui.formatDuration
import app.librum.reader.ui.library.Jacket
import app.librum.reader.ui.motionMillis
import app.librum.reader.ui.theme.LibrumMotion
import app.librum.reader.ui.theme.LocalBrandColors
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

fun readingSpeedWpm(sessions: List<Session>): Int? {
    val millis = sessions.sumOf { it.duration.coerceAtLeast(0) }
    val words = sessions.sumOf { it.words.coerceAtLeast(0) }
    if (millis < 60_000L || words <= 0) return null
    return (words * 60_000.0 / millis).roundToInt().takeIf { it > 0 }
}

fun longestStreak(daily: Map<String, Long>): Int {
    val days = daily.filterValues { it > 0 }.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
    if (days.isEmpty()) return 0
    var best = 1
    var current = 1
    for (i in 1 until days.size) {
        if (days[i] == days[i - 1].plusDays(1)) current++ else current = 1
        if (current > best) best = current
    }
    return best
}

fun monthMillis(daily: Map<String, Long>, month: YearMonth): Long =
    daily.filterKeys { it.startsWith(month.toString()) }.values.sum()

fun predictedDaysLeft(percent: Int, totalMillis: Long, recentDaysMillis: Long, windowDays: Int = 14): Int? {
    if (percent !in 1..99 || totalMillis <= 0L || recentDaysMillis <= 0L || windowDays <= 0) return null
    val spentSoFar = totalMillis
    val remaining = spentSoFar * (100 - percent) / percent
    val perDay = recentDaysMillis.toDouble() / windowDays
    if (perDay <= 0.0) return null
    return max(1, ceil(remaining / perDay).toInt())
}

@Composable
fun MonthlyChallengeCard(monthMillis: Long, goalMinutes: Int, onSetGoal: () -> Unit) {
    val brand = LocalBrandColors.current
    val month = remember { YearMonth.now() }
    val minutes = (monthMillis / 60_000).toInt()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = brand.cardSurface,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Set monthly challenge", onClick = onSetGoal),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(brand.claySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        LibrumIcons.Target,
                        contentDescription = null,
                        tint = brand.onClaySoft,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Monthly challenge", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        style = MaterialTheme.typography.bodySmall,
                        color = brand.muted,
                    )
                }
                PillTag(
                    if (goalMinutes > 0) "$minutes / $goalMinutes min" else "$minutes min",
                    background = brand.surfaceRaised,
                    content = brand.ink,
                )
            }
            if (goalMinutes > 0) {
                ProgressLine(
                    progress = minutes.toFloat() / goalMinutes,
                    modifier = Modifier.padding(top = 14.dp),
                    height = 6.dp,
                )
                val left = goalMinutes - minutes
                Text(
                    if (left <= 0) "Challenge complete. Well read." else "$left minutes left to finish the challenge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Text(
                    "Set a monthly reading challenge and watch it fill in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.muted,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
fun MonthlyGoalDialog(goalMinutes: Int, onGoal: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly reading challenge") },
        text = {
            Column {
                Text("Choose how many minutes to read this month.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 300 to "5 h", 600 to "10 h", 900 to "15 h", 1200 to "20 h", 1800 to "30 h").forEach { (value, label) ->
                        FilterChip(value == goalMinutes, { onGoal(value) }, { Text(label) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Done") } },
    )
}

@Composable
fun RecordsCard(daily: Map<String, Long>, sessions: List<Session>, finished: Int) {
    val brand = LocalBrandColors.current
    val longestSession = remember(sessions) { sessions.maxOfOrNull { it.duration } ?: 0L }
    val bestDay = remember(daily) { daily.values.maxOrNull() ?: 0L }
    val streak = remember(daily) { longestStreak(daily) }
    val speed = remember(sessions) { readingSpeedWpm(sessions) }
    Surface(shape = MaterialTheme.shapes.large, color = brand.cardSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    LibrumIcons.Trophy,
                    contentDescription = null,
                    tint = brand.progressFill,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Personal records", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordTile("Best day", if (bestDay > 0) formatDuration(bestDay) else "-", LibrumIcons.Flame, Modifier.weight(1f))
                RecordTile("Longest streak", if (streak > 0) "$streak days" else "-", LibrumIcons.Calendar, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordTile("Longest session", if (longestSession > 0) formatDuration(longestSession) else "-", LibrumIcons.Clock, Modifier.weight(1f))
                RecordTile("Reading speed", speed?.let { "$it wpm" } ?: "-", LibrumIcons.Sparkle, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordTile("Books finished", finished.toString(), LibrumIcons.CheckSquare, Modifier.weight(1f))
                RecordTile("Reading days", daily.count { it.value > 0 }.toString(), LibrumIcons.OpenBook, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RecordTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(brand.surfaceRaised)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = brand.muted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.1.sp),
                color = brand.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = app.librum.reader.ui.theme.Literata,
                fontWeight = FontWeight.Medium,
                fontSize = 17.sp,
                lineHeight = 22.sp,
            ),
            color = brand.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
fun InsightsCard(daily: Map<String, Long>, sessions: List<Session>, books: List<Book>?) {
    val brand = LocalBrandColors.current
    val insights = remember(daily, sessions, books) {
        buildList {
            val speed = readingSpeedWpm(sessions)
            if (speed != null) add("You read about $speed words per minute during tracked sessions.")
            val bestDay = daily.maxByOrNull { it.value }
            if (bestDay != null) add("Your strongest day was ${bestDay.key}, with ${formatDuration(bestDay.value)}.")
            val bestWeekday = daily.filterValues { it > 0 }.entries
                .groupBy { runCatching { LocalDate.parse(it.key).dayOfWeek }.getOrNull() }
                .maxByOrNull { entry -> entry.value.sumOf { it.value } }?.key
            if (bestWeekday != null) add("${bestWeekday.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())} is your steadiest reading day.")
            val genre = books.orEmpty().mapNotNull { it.genre().takeIf { g -> g.isNotBlank() } }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            if (genre != null) add("Your shelf leans towards $genre.")
            val avg = sessions.filter { it.duration > 0 }.map { it.duration }.average()
            if (!avg.isNaN()) add("An average session lasts ${formatDuration(avg.toLong())}.")
        }
    }
    if (insights.isEmpty()) return
    Surface(shape = MaterialTheme.shapes.large, color = brand.cardSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    LibrumIcons.Sparkle,
                    contentDescription = null,
                    tint = brand.terracotta,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Reading insights", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
            }
            insights.forEach { line ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(brand.terracotta),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = brand.ink, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun WrappedCard(onOpen: () -> Unit) {
    val brand = LocalBrandColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = brand.desk,
        contentColor = brand.onDesk,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(brand.deskAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    LibrumIcons.Sparkle,
                    contentDescription = null,
                    tint = brand.deskAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Reading wrapped", style = MaterialTheme.typography.titleLarge, color = brand.onDesk)
                Text("Your year in books, minutes and favourite stories",
                    style = MaterialTheme.typography.bodySmall, color = brand.deskLabel, modifier = Modifier.padding(top = 4.dp))
            }
            Icon(LibrumIcons.ChevronRight, contentDescription = null, tint = brand.onDesk)
        }
    }
}

@Composable
fun WrappedSheet(
    today: LocalDate,
    daily: Map<String, Long>,
    byBook: Map<String, Long>,
    sessions: List<Session>,
    completions: List<Pair<String, Long>>,
    books: List<Book>?,
    onDismiss: () -> Unit,
) {
    val year = today.year
    val yearDaily = remember(daily, year) { daily.filterKeys { it.startsWith("$year-") } }
    val total = yearDaily.values.sum()
    val days = yearDaily.count { it.value > 0 }
    val speed = readingSpeedWpm(sessions.filter { s ->
        val date = Instant.ofEpochMilli(s.started).atZone(ZoneId.systemDefault()).toLocalDate()
        date.year == year
    })
    val finishedIds = completions.filter { Instant.ofEpochMilli(it.second).atZone(ZoneId.systemDefault()).toLocalDate().year == year }
    val finishedTitles = finishedIds.mapNotNull { pair -> books?.firstOrNull { it.id == pair.first }?.title }
    val top = byBook.maxByOrNull { it.value }
    val topBook = top?.let { entry -> books?.firstOrNull { it.id == entry.key } }
    val bestDay = yearDaily.maxByOrNull { it.value }
    val streak = longestStreak(yearDaily)
    Panel("Reading wrapped $year", onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = LocalBrandColors.current.desk, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$year in reading", style = MaterialTheme.typography.titleLarge, color = LocalBrandColors.current.onDesk)
                Text(formatDuration(total), style = MaterialTheme.typography.headlineMedium, color = LocalBrandColors.current.onDesk)
                Text(
                    "$days reading day${if (days == 1) "" else "s"} · $streak-day best streak",
                    style = MaterialTheme.typography.bodyMedium, color = LocalBrandColors.current.deskLabel,
                )
            }
        }
        WrappedLine("Books finished", if (finishedIds.isEmpty()) "None yet" else finishedIds.size.toString())
        if (finishedTitles.isNotEmpty()) WrappedLine("Finished", finishedTitles.take(5).joinToString(", "))
        if (topBook != null && top != null) WrappedLine("Most time with", "${topBook.title} (${formatDuration(top.value)})")
        if (bestDay != null) WrappedLine("Best day", "${bestDay.key} · ${formatDuration(bestDay.value)}")
        if (speed != null) WrappedLine("Reading speed", "$speed words per minute")
        WrappedLine("Sessions", sessions.size.toString())
        val genres = books.orEmpty().mapNotNull { it.genre().takeIf { g -> g.isNotBlank() } }
        if (genres.isNotEmpty()) WrappedLine("Genres on your shelf", genres.distinct().joinToString(", "))
        Text("Keep reading: every minute adds to next year's story.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun WrappedLine(label: String, value: String) {
    val brand = LocalBrandColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(brand.surfaceRaised)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = brand.muted)
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = app.librum.reader.ui.theme.Literata,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            ),
            color = brand.ink,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
fun BookStatsSheet(
    book: Book,
    activity: List<ReadingDay>,
    sessions: List<Session>,
    daily: Map<String, Long>,
    today: LocalDate,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandColors.current
    val mine = remember(activity, book.id) { activity.filter { it.book == book.id } }
    val bookDaily = remember(mine) { mine.associate { it.day to it.millis } }
    val total = mine.sumOf { it.millis }
    val recent = remember(mine, today) {
        (0 until 14).sumOf { bookDaily[today.minusDays(it.toLong()).toString()] ?: 0L }
    }
    val predicted = remember(book.percent, total, recent) { predictedDaysLeft(book.percent, total, recent) }
    val dates = remember(today) { (27 downTo 0).map { today.minusDays(it.toLong()) } }
    val peak = remember(mine) { max(1L, mine.maxOfOrNull { it.millis } ?: 1L) }
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    var selected by rememberSaveable(book.id, today.toEpochDay()) { mutableStateOf(today.toString()) }
    val speed = remember(sessions, book.id) { readingSpeedWpm(sessions.filter { it.book == book.id }) }
    Panel(book.title, onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Jacket(book, Modifier.width(56.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${book.percent}% read · ${formatDuration(total)}", style = MaterialTheme.typography.titleMedium)
                Text(
                    predicted?.let { "At your recent pace, finished in about $it day${if (it == 1) "" else "s"}." }
                        ?: if (book.percent >= 100) "Book finished." else "Read a little more to unlock a finish prediction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = brand.muted,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordTile("Total time", formatDuration(total), LibrumIcons.Clock, Modifier.weight(1f))
            RecordTile("Speed", speed?.let { "$it wpm" } ?: "-", LibrumIcons.Sparkle, Modifier.weight(1f))
        }
        Button(
            onOpen,
            Modifier.fillMaxWidth().padding(top = 8.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text(if (book.percent in 1..99) "Continue reading" else "Open book") }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Last four weeks", style = MaterialTheme.typography.titleMedium)
        Text("${LocalDate.parse(selected).format(formatter)} · ${formatDuration(bookDaily[selected] ?: 0)}",
            style = MaterialTheme.typography.bodySmall, color = brand.muted)
        dates.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    val day = date.toString()
                    val time = bookDaily[day] ?: 0L
                    val fraction = (time.toFloat() / peak).coerceIn(0f, 1f)
                    val background = when {
                        selected == day -> MaterialTheme.colorScheme.primary
                        time == 0L -> brand.surfaceRaised
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f + 0.7f * fraction)
                    }
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(MaterialTheme.shapes.small)
                            .background(background).clickable { selected = day },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelSmall,
                            color = if (selected == day) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        val bookSessions = sessions.filter { it.book == book.id }
        if (bookSessions.isNotEmpty()) {
            Text("Recent sessions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            bookSessions.take(12).forEach { session ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(brand.surfaceRaised)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        DateTimeFormatter.ofPattern("d MMM, HH:mm").format(
                            Instant.ofEpochMilli(session.started).atZone(ZoneId.systemDefault()),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = brand.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Ch. ${session.section + 1} · ${formatDuration(session.duration)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Predicts a finish date for a currently-reading book at the recent pace. */
fun predictedFinishLabel(days: Int?): String =
    if (days == null) "" else if (days == 1) "about 1 day" else "about $days days"
