package app.librum.reader.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

    private val _coverWidth = MutableStateFlow(prefs.getInt("coverWidth", 96))
    val coverWidth: StateFlow<Int> = _coverWidth
    private val _showAuthors = MutableStateFlow(prefs.getBoolean("showAuthors", true))
    val showAuthors: StateFlow<Boolean> = _showAuthors
    private val _showProgress = MutableStateFlow(prefs.getBoolean("showProgress", true))
    val showProgress: StateFlow<Boolean> = _showProgress
    private val _accent = MutableStateFlow(prefs.getInt("accent", 0))
    val accent: StateFlow<Int> = _accent
    private val _autoBackup = MutableStateFlow(prefs.getBoolean("autoBackup", false))
    val autoBackup: StateFlow<Boolean> = _autoBackup
    private val _backupUri = MutableStateFlow(prefs.getString("backupUri", "").orEmpty())
    val backupUri: StateFlow<String> = _backupUri
    private val _backupStamp = MutableStateFlow(prefs.getLong("backupStamp", 0L))
    val backupStamp: StateFlow<Long> = _backupStamp
    private val _folderUri = MutableStateFlow(prefs.getString("folderUri", "").orEmpty())
    val folderUri: StateFlow<String> = _folderUri
    private val _minimalNav = MutableStateFlow(prefs.getBoolean("minimalNav", false))
    val minimalNav: StateFlow<Boolean> = _minimalNav
    private val _monthlyGoal = MutableStateFlow(prefs.getInt("monthlyGoal", 0))
    val monthlyGoal: StateFlow<Int> = _monthlyGoal
    private val _pin = MutableStateFlow(prefs.getString("pin", "").orEmpty())
    val pin: StateFlow<String> = _pin
    private val _incognito = MutableStateFlow(prefs.getBoolean("incognito", false))
    val incognito: StateFlow<Boolean> = _incognito
    private val _privateEntry = MutableStateFlow(prefs.getBoolean("privateEntry", false))
    val privateEntry: StateFlow<Boolean> = _privateEntry
    private val _icon = MutableStateFlow(prefs.getInt("icon", 0))
    val icon: StateFlow<Int> = _icon

    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
        when (key) {
            "backupStamp" -> _backupStamp.value = shared.getLong(key, 0L)
            "backupUri" -> _backupUri.value = shared.getString(key, "").orEmpty()
            "autoBackup" -> _autoBackup.value = shared.getBoolean(key, false)
            "folderUri" -> _folderUri.value = shared.getString(key, "").orEmpty()
            "pin" -> _pin.value = shared.getString(key, "").orEmpty()
            "incognito" -> _incognito.value = shared.getBoolean(key, false)
            "minimalNav" -> _minimalNav.value = shared.getBoolean(key, false)
            "accent" -> _accent.value = shared.getInt(key, 0)
            "icon" -> _icon.value = shared.getInt(key, 0)
            "monthlyGoal" -> _monthlyGoal.value = shared.getInt(key, 0)
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun setCoverWidth(width: Int) { prefs.edit().putInt("coverWidth", width.coerceIn(76, 180)).apply(); _coverWidth.value = width.coerceIn(76, 180) }
    fun setShowAuthors(value: Boolean) { prefs.edit().putBoolean("showAuthors", value).apply(); _showAuthors.value = value }
    fun setShowProgress(value: Boolean) { prefs.edit().putBoolean("showProgress", value).apply(); _showProgress.value = value }
    fun setAccent(value: Int) { prefs.edit().putInt("accent", value).apply(); _accent.value = value }
    fun setAutoBackup(value: Boolean) { prefs.edit().putBoolean("autoBackup", value).apply(); _autoBackup.value = value }
    fun setBackupUri(uri: String) { prefs.edit().putString("backupUri", uri).apply(); _backupUri.value = uri }
    fun markBackup() { val now = System.currentTimeMillis(); prefs.edit().putLong("backupStamp", now).apply(); _backupStamp.value = now }
    fun setFolderUri(uri: String) { prefs.edit().putString("folderUri", uri).apply(); _folderUri.value = uri }
    fun setMinimalNav(value: Boolean) { prefs.edit().putBoolean("minimalNav", value).apply(); _minimalNav.value = value }
    fun setMonthlyGoal(minutes: Int) { prefs.edit().putInt("monthlyGoal", minutes.coerceAtLeast(0)).apply(); _monthlyGoal.value = minutes.coerceAtLeast(0) }
    fun setPin(hash: String) { prefs.edit().putString("pin", hash).apply(); _pin.value = hash }
    fun setIncognito(value: Boolean) { prefs.edit().putBoolean("incognito", value).apply(); _incognito.value = value }
    fun setPrivateEntry(value: Boolean) { prefs.edit().putBoolean("privateEntry", value).apply(); _privateEntry.value = value }
    fun setIcon(value: Int) { prefs.edit().putInt("icon", value).apply(); _icon.value = value }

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
        const val SERIES = "series"

        val ALL = listOf(NEWEST, TITLE, AUTHOR, PROGRESS, SERIES)

        fun label(sort: String) = when (sort) {
            TITLE -> "Title A–Z"
            AUTHOR -> "Author A–Z"
            PROGRESS -> "Most progress"
            SERIES -> "Series"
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
    val weight: Int = 400,
    val indent: Float = 1.4f,
    val gap: Int = 0,
    val taps: String = "PCN",
    val motion: Int = 0,
    val speed: Int = 24,
    val focus: Boolean = false,
    val texture: String = "",
    val opacity: Int = 8,
    val autoTranslate: Boolean = false,
    val pair: String = "",
    val spoiler: Boolean = false,
)

object Palette {
    const val DEVICE = 0
    const val PAPER = 1
    const val SEPIA = 2
    const val NIGHT = 3
    const val BLACK = 4
    const val COFFEE = 5
    const val FOREST = 6
    val ALL = listOf(DEVICE, PAPER, SEPIA, NIGHT, BLACK, COFFEE, FOREST)
    fun label(palette: Int) = when (palette) {
        PAPER -> "Paper"
        SEPIA -> "Sepia"
        NIGHT -> "Night"
        BLACK -> "AMOLED"
        COFFEE -> "Coffee"
        FOREST -> "Forest"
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

class ReaderPreferences(private val context: Context, private val book: String = "") {
    private val global = context.getSharedPreferences("reader", 0)
    private val custom = context.getSharedPreferences("reader-$book", 0)
    private val presets = context.getSharedPreferences("presets", 0)
    var personal by androidx.compose.runtime.mutableStateOf(book.isNotEmpty() && custom.contains("size"))
        private set
    private val prefs get() = if (personal) custom else global
    fun forBook(id:String) = ReaderPreferences(context, id)
    fun personalize(enabled:Boolean) {
        personal = enabled
        if (enabled) update { it } else {
            custom.edit().clear().apply()
            _settings.value = read()
        }
    }
    fun names() = presets.all.keys.sorted()
    fun save(name:String) {
        update { it }
        presets.edit().putString(name, org.json.JSONObject(prefs.all).toString()).apply()
    }
    fun delete(name:String) = presets.edit().remove(name).apply()
    fun load(name:String) {
        val data = org.json.JSONObject(presets.getString(name,"{}")!!)
        val editor = prefs.edit()
        data.keys().forEach { key ->
            when(val value = data.get(key)) {
                is Number -> if(key == "brightness" || key == "indent") editor.putFloat(key,value.toFloat()) else editor.putInt(key,value.toInt())
                is Boolean -> editor.putBoolean(key,value)
                is String -> editor.putString(key,value)
            }
        }
        editor.apply()
        _settings.value = read()
    }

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
        weight = prefs.getInt("weight",400), indent = prefs.getFloat("indent",1.4f), gap = prefs.getInt("gap",0),
        taps = prefs.getString("taps","PCN")!!, motion = prefs.getInt("motion",0), speed = prefs.getInt("speed",24),
        focus = prefs.getBoolean("focus",false), texture = prefs.getString("texture", "")!!, opacity = prefs.getInt("opacity",8),
        autoTranslate = prefs.getBoolean("autoTranslate",false), pair = prefs.getString("pair","").orEmpty(),
        spoiler = prefs.getBoolean("spoiler",false),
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
            .putInt("weight",next.weight).putFloat("indent",next.indent).putInt("gap",next.gap)
            .putString("taps",next.taps).putInt("motion",next.motion).putInt("speed",next.speed)
            .putBoolean("focus",next.focus).putString("texture",next.texture).putInt("opacity",next.opacity)
            .putBoolean("autoTranslate",next.autoTranslate).putString("pair",next.pair).putBoolean("spoiler",next.spoiler)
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
    Palette.COFFEE -> readerColors(Palette.NIGHT,true).copy(background=Color(0xFF2B201B),ink=Color(0xFFF5E2CA),quiet=Color(0xFFD6BFA9),accent=Color(0xFFFFCB91))
    Palette.FOREST -> readerColors(Palette.NIGHT,true).copy(background=Color(0xFF092C22),ink=Color(0xFFE2F4DC),quiet=Color(0xFFB9D7C4))
    Palette.PAPER -> ReaderColors(Color(0xFFF7F8F3), Color(0xFF1C302B), Color(0xFF576960), Color(0xFFCED8CF), Color(0xFF16473F), Color(0xFFE8D88D), Color(0xFF352F1D))
    Palette.SEPIA -> ReaderColors(Color(0xFFF2E4C6), Color(0xFF453525), Color(0xFF685740), Color(0xFFD1BD98), Color(0xFF6B4A2F), Color(0xFFE2B77A), Color(0xFF3A2A14))
    Palette.NIGHT -> ReaderColors(Color(0xFF121917), Color(0xFFE2E8DD), Color(0xFFAFC6B8), Color(0xFF3A4B43), Color(0xFFD7E9BB), Color(0xFF5B5A2C), Color(0xFFF2F3DC))
    Palette.BLACK -> ReaderColors(Color(0xFF000000), Color(0xFFD9DED6), Color(0xFF98A79E), Color(0xFF26302B), Color(0xFFD7E9BB), Color(0xFF5B5A2C), Color(0xFFF2F3DC))
    else -> if (systemDark) readerColors(Palette.NIGHT, true) else readerColors(Palette.PAPER, false)
}
