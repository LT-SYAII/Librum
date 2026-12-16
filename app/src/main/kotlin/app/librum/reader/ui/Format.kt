package app.librum.reader.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import app.librum.reader.Book

/** Provided around the navigation host; null when there is nothing to hand a jacket over to. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = staticCompositionLocalOf<androidx.compose.animation.SharedTransitionScope?> { null }

/**
 * Makes [this] the shared element for [key] when both screens take part. The key is only granted
 * to the jacket that was tapped, so exactly one book cover can travel into the reader.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedJacket(key: String, visibility: AnimatedVisibilityScope?): Modifier {
    val scope = LocalSharedTransition.current
    if (scope == null || visibility == null) return this
    return with(scope) {
        this@sharedJacket.sharedElement(rememberSharedContentState(key), animatedVisibilityScope = visibility)
    }
}

/** Where a book is open: chapters for text, pages for PDFs. */
fun Book.location(section: Int = this.section): String =
    if (pdf()) "Page ${section + 1} of $count" else "Chapter ${section + 1} of $count"

fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    return when {
        millis <= 0 -> "0 min"
        minutes == 0L -> "Under a minute"
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/** Minutes to the end of a book at the pace recorded so far, or null without enough history. */
fun estimatedMinutesLeft(percent: Int, millis: Long): Int? {
    if (percent <= 0 || percent >= 100 || millis <= 0) return null
    val remaining = millis.toDouble() * (100 - percent) / percent
    return maxOf(1, (remaining / 60_000).roundToInt())
}
