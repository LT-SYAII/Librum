package app.librum.reader

import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.librum.reader.data.AppIcons
import app.librum.reader.data.AutoBackup
import app.librum.reader.data.Session
import app.librum.reader.data.TranslationTools
import app.librum.reader.data.checkPin
import app.librum.reader.data.editMetadata
import app.librum.reader.data.favorite
import app.librum.reader.data.genre
import app.librum.reader.data.notesJson
import app.librum.reader.data.notesText
import app.librum.reader.data.pinHash
import app.librum.reader.data.rating
import app.librum.reader.data.series
import app.librum.reader.data.seriesIndex
import app.librum.reader.ui.reader.TranslationMemory
import app.librum.reader.ui.reader.paragraphRanges
import app.librum.reader.ui.stats.longestStreak
import app.librum.reader.ui.stats.monthMillis
import app.librum.reader.ui.stats.predictedDaysLeft
import app.librum.reader.ui.stats.readingSpeedWpm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeatureTest {
    @Test
    fun pinsAreCheckedAgainstTheirStoredHash() {
        val stored = pinHash("2468")
        assertTrue(checkPin(stored, "2468"))
        assertFalse(checkPin(stored, "2469"))
        assertFalse(checkPin("", "2468"))
        assertFalse(pinHash("2468") == "2468")
    }

    @Test
    fun paragraphRangesSkipBlankLinesAndTrailingSpace() {
        assertEquals(listOf(0..2, 5..13), paragraphRanges("one\n\ntwo three\n"))
        assertEquals(emptyList<IntRange>(), paragraphRanges(" \n\n "))
        assertEquals(listOf(0..0), paragraphRanges("a"))
    }

    @Test
    fun statisticsHelpersMeasureSpeedStreaksMonthsAndPrediction() {
        val sessions = listOf(
            Session("tide", 0L, 60_000L, 0, 200),
            Session("tide", 1L, 60_000L, 1, 100),
        )
        assertEquals(150, readingSpeedWpm(sessions))
        assertNull(readingSpeedWpm(emptyList()))
        assertEquals(2, longestStreak(mapOf(
            "2026-01-01" to 10L, "2026-01-02" to 20L, "2026-01-04" to 30L, "2026-01-06" to 0L,
        )))
        assertEquals(0, longestStreak(emptyMap()))
        val days = mapOf("2026-01-05" to 1_000L, "2026-02-01" to 5_000L)
        assertEquals(1_000L, monthMillis(days, YearMonth.of(2026, 1)))
        assertEquals(20, predictedDaysLeft(50, 1_000L, 700L, 14))
        assertNull(predictedDaysLeft(100, 1_000L, 700L, 14))
        assertNull(predictedDaysLeft(50, 1_000L, 0L, 14))
    }

    @Test
    fun translationMemoryKeepsTheMostRecentPagesOnly() {
        TranslationMemory.clear()
        repeat(30) { TranslationMemory.put("p$it", "v$it") }
        assertEquals(24, TranslationMemory.size())
        assertNull(TranslationMemory.get("p0"))
        assertEquals("v29", TranslationMemory.get("p29"))
        TranslationMemory.clear()
        assertEquals(0, TranslationMemory.size())
    }

    @Test
    fun autoBackupSchedulesOnceAndCancelsWhenDisabled() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("autoBackup", true).putString("backupUri", "content://example/tree/folder").apply()
        AutoBackup.syncScheduling(context)
        val shadow = shadowOf(context.getSystemService(AlarmManager::class.java))
        assertEquals(1, shadow.scheduledAlarms.size)
        AutoBackup.syncScheduling(context)
        assertEquals(1, shadow.scheduledAlarms.size)
        prefs.edit().putBoolean("autoBackup", false).apply()
        AutoBackup.syncScheduling(context)
        assertTrue(shadow.scheduledAlarms.isEmpty())
    }

    @Test
    fun appIconChoiceSwitchesLauncherAliasesIdempotently() {
        val context = RuntimeEnvironment.getApplication()
        val pm = context.packageManager
        fun state(alias: String) = pm.getComponentEnabledSetting(ComponentName(context.packageName, context.packageName + alias))
        AppIcons.apply(context, AppIcons.MOSS)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(".LauncherPine"))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(".LauncherMoss"))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(".LauncherClay"))
        AppIcons.apply(context, AppIcons.MOSS)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(".LauncherMoss"))
        AppIcons.apply(context, AppIcons.CLAY)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(".LauncherMoss"))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(".LauncherClay"))
        AppIcons.apply(context, AppIcons.PINE)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(".LauncherPine"))
    }

    @Test
    fun upgradesVersionTwoDatabaseWithoutLosingBooks() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librum.db")
        val file = context.getDatabasePath("librum.db")
        file.parentFile?.mkdirs()
        val old = SQLiteDatabase.openOrCreateDatabase(file, null)
        old.execSQL("CREATE TABLE shelves(name TEXT PRIMARY KEY COLLATE NOCASE)")
        old.execSQL("CREATE TABLE books(id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL, format TEXT NOT NULL, cover TEXT NOT NULL, design INTEGER NOT NULL, sections INTEGER NOT NULL, shelf TEXT REFERENCES shelves(name), added INTEGER NOT NULL, opened INTEGER DEFAULT 0, status INTEGER DEFAULT 0, section INTEGER DEFAULT 0, anchor INTEGER DEFAULT 0, percent INTEGER DEFAULT 0)")
        old.execSQL("CREATE TABLE chapters(book TEXT REFERENCES books(id) ON DELETE CASCADE, pos INTEGER, title TEXT, body TEXT, pictures TEXT, PRIMARY KEY(book,pos))")
        old.execSQL("CREATE TABLE marks(id INTEGER PRIMARY KEY, book TEXT REFERENCES books(id) ON DELETE CASCADE, section INTEGER, start INTEGER, end INTEGER, quote TEXT, note TEXT DEFAULT '', updated INTEGER, color INTEGER NOT NULL DEFAULT 0, UNIQUE(book,section,start,end))")
        old.execSQL("CREATE TABLE activity(book TEXT REFERENCES books(id) ON DELETE CASCADE, day TEXT, millis INTEGER, PRIMARY KEY(book,day))")
        old.execSQL("INSERT INTO shelves VALUES('Librum originals')")
        old.execSQL("INSERT INTO books(id,title,author,format,cover,design,sections,shelf,added,opened) VALUES('oldbook','Old Book','Author','TXT','',0,1,'Librum originals',123,456)")
        old.version = 2
        old.close()
        val library = Library(context)
        try {
            assertEquals("Old Book", library.book("oldbook").title)
            val db = library.writableDatabase
            assertEquals(3, db.version)
            val columns = mutableSetOf<String>()
            db.rawQuery("PRAGMA table_info(books)", null).use { c -> while (c.moveToNext()) columns += c.getString(1) }
            assertTrue(columns.containsAll(listOf("metadata", "hidden", "removed", "changed")))
            val tables = mutableSetOf<String>()
            db.rawQuery("SELECT name FROM sqlite_master WHERE type IN ('table','trigger')", null).use { c -> while (c.moveToNext()) tables += c.getString(0) }
            assertTrue(tables.containsAll(listOf("sessions", "completions", "journal", "completed")))
            library.status("oldbook", Book.FINISHED)
            db.rawQuery("SELECT COUNT(*) FROM completions WHERE book='oldbook'", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            library.close()
        }
    }

    @Test
    fun translationToolsCacheAndGlossaryPersistLocally() {
        val context = RuntimeEnvironment.getApplication()
        TranslationTools.clearCache(context)
        TranslationTools.cache(context, "k", "v")
        assertEquals("v", TranslationTools.cached(context, "k"))
        assertEquals(1, TranslationTools.cacheSize(context))
        TranslationTools.clearCache(context)
        assertNull(TranslationTools.cached(context, "k"))
        TranslationTools.addGlossary(context, "tide", "pasang")
        assertEquals("The pasang came", TranslationTools.applyGlossary("The Tide came", TranslationTools.glossary(context)))
        assertTrue(TranslationTools.glossary(context).any { it.first == "tide" && it.second == "pasang" })
        TranslationTools.removeGlossary(context, "tide")
        assertTrue(TranslationTools.glossary(context).isEmpty())
    }

    @Test
    fun libraryStoresExtendedMetadataReadingTablesAndNotes() {
        val context = RuntimeEnvironment.getApplication()
        val library = Library(context)
        try {
            library.editMetadata("tide") {
                it.put("favorite", true)
                it.put("series", "Tide Cycle")
                it.put("seriesIndex", 2)
                it.put("genre", "Literary")
                it.put("rating", 5)
            }
            val book = library.book("tide")
            assertTrue(book.favorite())
            assertEquals("Tide Cycle", book.series())
            assertEquals(2, book.seriesIndex())
            assertEquals("Literary", book.genre())
            assertEquals(5, book.rating())
            library.mark("tide", 0, 0, 3, "The", "Opening word")
            val marks = library.marks("tide", 0)
            assertEquals(1, marks.size)
            val text = notesText(mapOf("tide" to book), marks)
            assertTrue(text.contains("The Tide Ledger"))
            assertTrue(text.contains("Opening word"))
            val json = notesJson(mapOf("tide" to book), marks)
            assertTrue(json.contains("\"The Tide Ledger\""))
            library.status("tide", Book.FINISHED)
            val db = library.writableDatabase
            db.rawQuery("SELECT COUNT(*) FROM completions WHERE book='tide'", null).use { c: Cursor ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                val names = mutableSetOf<String>()
                while (c.moveToNext()) names += c.getString(0)
                assertTrue(names.containsAll(listOf("sessions", "completions", "journal")))
            }
        } finally {
            library.close()
        }
    }
}
