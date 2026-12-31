package app.librum.reader

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.lifecycle.Lifecycle
import app.librum.reader.ui.reader.bookProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.fakes.BaseCursor
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeJourneyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun text(label: String, substring: Boolean = false) = ui.onNodeWithText(label, substring = substring).also {
        try {
            ui.waitUntil(30_000) { ui.onAllNodesWithText(label, substring = substring).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Missing '$label':\n${ui.onAllNodes(isRoot()).printToString(maxDepth = 8)}", timeout)
        }
    }

    @Test
    @Config(sdk = [37])
    fun resumesTheSamePageAndBookmarkFromTheLibrary() {
        val db = Library.get(ui.activity)
        text("Read").performClick()
        text("Every morning at six", substring = true)
        ui.onNodeWithContentDescription("Reading settings").performClick()
        text("Pages").performScrollTo().performClick()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Every morning at six", substring = true).performTouchInput { click(Offset(width * 0.9f, height / 2f)) }
        ui.waitUntil(30_000) { db.book("tide").anchor > 0 }
        val position = db.book("tide")
        assertEquals(0, position.section)
        assertTrue(position.percent in 1..32)
        ui.onNodeWithContentDescription("Bookmark this place").performClick()
        ui.waitUntil(30_000) { db.marks("tide", 0).singleOrNull()?.start == position.anchor }
        ui.onNodeWithContentDescription("Back to library").performClick()
        text("Continue").performClick()
        ui.onNodeWithContentDescription("Remove bookmark").assertIsDisplayed()
        assertEquals(position.anchor, db.book("tide").anchor)
    }

    @Test
    fun savesSelectedWordsAndOpensTheirNote() {
        text("Read").assertIsDisplayed().performClick()
        text("Every morning at six", substring = true).performTouchInput { longClick(Offset(12f, 10f)) }
        text("Note").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("The opening word")
        text("Save note").performScrollTo().performClick()
        val db = Library.get(ui.activity)
        ui.waitUntil(30_000) { db.marks("tide", 0).any { it.note == "The opening word" } }
        val mark = db.marks("tide", 0).single()
        assertEquals(db.chapter("tide", 0).text.substring(mark.start, mark.end), mark.quote)
        assertTrue(mark.quote.isNotBlank())
        ui.onNodeWithContentDescription("Back to library").performClick()
        text("Notebook").performClick()
        text("The opening word").performClick()
        text("THE EXTRA TIDE").assertIsDisplayed()
    }

    @Test
    fun restoresLegacyPreferencesAndJumpsToASavedPlaceInTheSameChapter() {
        val screen = ui.activity
        val db = Library.get(screen)
        val store = (screen.application as LibrumApp).store()
        val anchor = db.chapter("tide", 0).text.indexOf("Ina took the ledger")
        assertTrue(anchor > 0)
        screen.getSharedPreferences("LibraryActivity", 0).edit().putBoolean("list", true).commit()
        screen.getSharedPreferences("reader", 0).edit().putInt("size", 28).commit()
        store.change {
            it.opened("tide")
            it.position("tide", 0, anchor, 20)
            it.mark("tide", 0, 0, 0, "The first line", null)
        }
        ui.activityRule.scenario.recreate()
        assertTrue(ui.onAllNodesWithText("Librum Press").fetchSemanticsNodes().isNotEmpty())
        text("Continue").performClick()
        text("Every morning at six", substring = true)
        val scrolling = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        fun scrollY() = scrolling.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        ui.waitUntil(30_000) { scrollY() > 0f }
        assertEquals(anchor, db.book("tide").anchor)
        ui.onNodeWithContentDescription("Table of contents").performClick()
        text("Saved places").performClick()
        text("The first line").performClick()
        text("0%", substring = true).assertIsDisplayed()
        ui.waitUntil(30_000) { scrollY() == 0f && db.book("tide").anchor == 0 }
        ui.onNodeWithContentDescription("Remove bookmark").assertIsDisplayed()
    }

    @Test
    fun excludesTimeSpentInTheBackground() {
        val db = Library.get(ui.activity)
        val store = (ui.activity.application as LibrumApp).store()
        text("Read").performClick()
        text("Every morning at six", substring = true)
        val main = shadowOf(Looper.getMainLooper())
        main.idleFor(Duration.ofSeconds(3))
        ui.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        // Read on the store's write queue so the pause callback has flushed its time.
        runBlocking { store.contents("tide") }
        val foreground = db.bookTotals().getValue("tide")
        assertTrue(foreground >= 3_000)
        main.idleFor(Duration.ofSeconds(65))
        runBlocking { store.contents("tide") }
        assertEquals(foreground, db.bookTotals().getValue("tide"))
        ui.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        main.idleFor(Duration.ofSeconds(2))
        ui.onNodeWithContentDescription("Back to library").performClick()
        text("Activity").performClick()
        text("This week").assertIsDisplayed()
        val elapsed = db.bookTotals().getValue("tide") - foreground
        assertTrue("Expected only the resumed session, got $elapsed ms", elapsed in 2_000..10_000)
    }

    @Test
    fun importsTheDocumentPickedFromTheLibraryAndFindsItByTitle() {
        val uri = Uri.parse("content://documents.fixture/document/17")
        val screen = ui.activity
        shadowOf(screen.contentResolver).apply {
            setCursor(uri, object : BaseCursor() {
                override fun moveToFirst() = true
                override fun isNull(column: Int) = false
                override fun getString(column: Int) = "Station draft.txt"
                override fun close() = Unit
            })
            registerInputStreamSupplier(uri) { "# Platform one\nA clock with no hands.".byteInputStream() }
        }
        ui.onNodeWithContentDescription("Import books").performClick()
        val request = shadowOf(screen).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
        ui.activityRule.scenario.onActivity {
            it.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, Intent().setData(uri))
        }
        text("Station draft")
        ui.onNodeWithContentDescription("Search books").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("Station draft")
        ui.onAllNodesWithText("The Tide Ledger").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        ui.onNodeWithContentDescription("Open Station draft").performClick()
        text("A clock with no hands.").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h640dp-port-mdpi")
    fun switchesLayoutAndSelectsBooksOnASmallPhone() {
        assertTrue(ui.onAllNodesWithText("The Tide Ledger").fetchSemanticsNodes().isNotEmpty())
        ui.onNodeWithContentDescription("Import books").assertIsDisplayed()
        ui.onNodeWithContentDescription("Use list view").performClick()
        ui.onNodeWithContentDescription("Use cover grid").assertIsDisplayed()
        text("The Tide Ledger", substring = true)
        ui.onNodeWithContentDescription("Library options").performClick()
        text("Select books").performClick()
        ui.onAllNodesWithText("The Tide Ledger")[0].performTouchInput { click() }
        text("1 selected")
        ui.onNodeWithContentDescription("Remove selected books").assertIsDisplayed()
        ui.onNodeWithContentDescription("Cancel selection").performClick()
        ui.onNodeWithContentDescription("Use cover grid").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [26], qualifiers = "w840dp-h720dp-land-mdpi")
    fun opensTheBundledLibraryOnAnAndroidEightTablet() {
        assertTrue(ui.onAllNodesWithText("The Tide Ledger").fetchSemanticsNodes().isNotEmpty())
        text("Activity").performClick()
        text("Browse the library").performClick()
        text("Read").performClick()
        text("Every morning at six", substring = true).assertIsDisplayed()
    }
}

class ReadingProgressTest {
    @Test fun measuresACharacterOffsetWithinItsChapter() {
        assertEquals(0.375f, bookProgress(1, 500, 1000, 4), 0.0001f)
        assertEquals(0.5f, bookProgress(2, 0, 0, 4), 0.0001f)
        assertEquals(1f, bookProgress(3, Int.MAX_VALUE, 10_000, 4), 0.0001f)
    }
}
