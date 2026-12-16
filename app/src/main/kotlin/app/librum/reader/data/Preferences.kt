package app.librum.reader.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Library-wide choices. Reading choices live in [ReaderPreferences] because the reader owns them. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val legacy = context.getSharedPreferences("LibraryActivity", Context.MODE_PRIVATE)

    private val _wallpaper = MutableStateFlow(prefs.getBoolean("wallpaper", false))
    val wallpaper: StateFlow<Boolean> = _wallpaper

    private val _listView = MutableStateFlow(prefs.getString("layout", null)?.let { it == "list" } ?: legacy.getBoolean("list", false))
    val listView: StateFlow<Boolean> = _listView

    private val _sort = MutableStateFlow(prefs.getString("sort", null) ?: Sort.ALL.getOrElse(legacy.getInt("sort", 0)) { Sort.NEWEST })
    val sort: StateFlow<String> = _sort

    private val _goalMinutes = MutableStateFlow(prefs.getInt("goalMinutes", 0))
    val goalMinutes: StateFlow<Int> = _goalMinutes

    private val _reminder = MutableStateFlow(prefs.getBoolean("reminder", false))
    val reminder: StateFlow<Boolean> = _reminder

    fun setWallpaper(enabled: Boolean) {
        prefs.edit().putBoolean("wallpaper", enabled).apply()
        _wallpaper.value = enabled
    }

    fun setListView(enabled: Boolean) {
        prefs.edit().putString("layout", if (enabled) "list" else "grid").apply()
        _listView.value = enabled
    }

    fun setSort(sort: String) {
        prefs.edit().putString("sort", sort).apply()
        _sort.value = sort
    }

    fun setGoalMinutes(minutes: Int) {
        prefs.edit().putInt("goalMinutes", minutes).apply()
        _goalMinutes.value = minutes
    }

    fun setReminder(enabled: Boolean) {
        prefs.edit().putBoolean("reminder", enabled).apply()
        _reminder.value = enabled
    }

    object Sort {
        const val NEWEST = "newest"
        const val TITLE = "title"
        const val AUTHOR = "author"
        const val PROGRESS = "progress"

        val ALL = listOf(NEWEST, TITLE, AUTHOR, PROGRESS)

        fun label(sort: String) = when (sort) {
            TITLE -> "Title A–Z"
            AUTHOR -> "Author A–Z"
            PROGRESS -> "Most progress"
            else -> "Newest first"
        }
    }
}

data class ReaderSettings(
    val palette: Int = Palette.DEVICE,
    val face: Int = Face.SERIF,
    val size: Int = 17,
    val spacing: Int = Spacing.BOOK,
    val flow: Int = Flow.SCROLL,
    val zoom: Int = 0,
    val margin: Int = Margin.NORMAL,
    val justify: Boolean = true,
    val hyphenate: Boolean = true,
    val spread: Boolean = true,
    val brightness: Float = -1f,
    val keepAwake: Boolean = true,
    val volumeTurn: Boolean = false,
    val customFont: String = "",
)

object Palette {
    const val DEVICE = 0
    const val PAPER = 1
    const val SEPIA = 2
    const val NIGHT = 3
    const val BLACK = 4
    val ALL = listOf(DEVICE, PAPER, SEPIA, NIGHT, BLACK)
    fun label(palette: Int) = when (palette) {
        PAPER -> "Paper"
        SEPIA -> "Sepia"
        NIGHT -> "Night"
        BLACK -> "Black"
        else -> "Match device"
    }
}

object Face {
    const val SERIF = 0
    const val SANS = 1
    const val MONO = 2
    val ALL = listOf(SERIF, SANS, MONO)
    fun label(face: Int) = when (face) {
        SANS -> "Sans"
        MONO -> "Mono"
        else -> "Serif"
    }
}

object Spacing {
    const val COMPACT = 0
    const val BOOK = 1
    const val OPEN = 2
    val ALL = listOf(COMPACT, BOOK, OPEN)
    fun label(spacing: Int) = when (spacing) {
        COMPACT -> "Compact"
        OPEN -> "Open"
        else -> "Book"
    }

    /** Line height as a multiple of the type size. */
    fun leading(spacing: Int) = when (spacing) {
        COMPACT -> 1.45f
        OPEN -> 1.95f
        else -> 1.7f
    }
}

object Flow {
    const val SCROLL = 0
    const val PAGED = 1
}

/** Side margins around the reading column. */
object Margin {
    const val NARROW = 0
    const val NORMAL = 1
    const val WIDE = 2
    val ALL = listOf(NARROW, NORMAL, WIDE)
    fun label(margin: Int) = when (margin) {
        NARROW -> "Narrow"
        WIDE -> "Wide"
        else -> "Normal"
    }
    fun dp(margin: Int) = when (margin) {
        NARROW -> 20
        WIDE -> 44
        else -> 30
    }
}

class ReaderPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("reader", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<ReaderSettings> = _settings

    private fun read() = ReaderSettings(
        palette = prefs.getInt("palette", Palette.DEVICE),
        face = prefs.getInt("face", Face.SERIF),
        size = prefs.getInt("size", 20).coerceIn(14, 36),
        spacing = prefs.getInt("spacing", Spacing.BOOK),
        flow = prefs.getInt("flow", Flow.SCROLL),
        zoom = prefs.getInt("zoom", 0).coerceIn(0, 1),
        margin = prefs.getInt("margin", Margin.NORMAL).coerceIn(0, 2),
        justify = prefs.getBoolean("justify", false),
        hyphenate = prefs.getBoolean("hyphenate", true),
        spread = prefs.getBoolean("spread", true),
        brightness = prefs.getFloat("brightness", -1f),
        keepAwake = prefs.getBoolean("keepAwake", true),
        volumeTurn = prefs.getBoolean("volumeTurn", false),
        customFont = prefs.getString("customFont", "").orEmpty(),
    )

    fun update(change: (ReaderSettings) -> ReaderSettings) {
        val next = change(_settings.value)
        prefs.edit()
            .putInt("palette", next.palette)
            .putInt("face", next.face)
            .putInt("size", next.size)
            .putInt("spacing", next.spacing)
            .putInt("flow", next.flow)
            .putInt("zoom", next.zoom)
            .putInt("margin", next.margin)
            .putBoolean("justify", next.justify)
            .putBoolean("hyphenate", next.hyphenate)
            .putBoolean("spread", next.spread)
            .putFloat("brightness", next.brightness)
            .putBoolean("keepAwake", next.keepAwake)
            .putBoolean("volumeTurn", next.volumeTurn)
            .putString("customFont", next.customFont)
            .apply()
        _settings.value = next
    }
}

/** Ink and paper for the reading surface. Material roles drive the controls around it. */
data class ReaderColors(
    val background: Color,
    val ink: Color,
    val quiet: Color,
    val line: Color,
    val accent: Color,
    val highlight: Color,
    val onHighlight: Color,
) {
    val dark: Boolean get() = background.luminance() < 0.5f
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

fun readerColors(palette: Int, systemDark: Boolean): ReaderColors = when (palette) {
    Palette.PAPER -> ReaderColors(Color(0xFFF7F8F3), Color(0xFF1C302B), Color(0xFF576960), Color(0xFFCED8CF), Color(0xFF16473F), Color(0xFFE8D88D), Color(0xFF352F1D))
    Palette.SEPIA -> ReaderColors(Color(0xFFF2E4C6), Color(0xFF453525), Color(0xFF685740), Color(0xFFD1BD98), Color(0xFF6B4A2F), Color(0xFFE2B77A), Color(0xFF3A2A14))
    Palette.NIGHT -> ReaderColors(Color(0xFF121917), Color(0xFFE2E8DD), Color(0xFFAFC6B8), Color(0xFF3A4B43), Color(0xFFD7E9BB), Color(0xFF5B5A2C), Color(0xFFF2F3DC))
    Palette.BLACK -> ReaderColors(Color(0xFF000000), Color(0xFFD9DED6), Color(0xFF98A79E), Color(0xFF26302B), Color(0xFFD7E9BB), Color(0xFF5B5A2C), Color(0xFFF2F3DC))
    else -> if (systemDark) readerColors(Palette.NIGHT, true) else readerColors(Palette.PAPER, false)
}
