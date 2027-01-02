package app.librum.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import app.librum.reader.data.TranslationTools
import app.librum.reader.ui.reader.TranslateLanguages
import app.librum.reader.ui.reader.wordAround
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeepLFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitText(text: String, substring: Boolean = false) {
        try {
            ui.waitUntil(30_000) { ui.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError(
                "Missing '$text':\n" + ui.onAllNodes(androidx.compose.ui.test.isRoot()).printToString(maxDepth = 8),
                timeout,
            )
        }
    }

    /** Fills the translation cache for the first word, so this UI test needs no network. */
    private fun seedSelectionCache() {
        val text = Library.get(ui.activity).chapter("tide", 0).text
        val selected = text.substring(wordAround(text, 0))
        val device = java.util.Locale.getDefault().language
        val to = if (TranslateLanguages.any { it.tag == device }) device else "en"
        TranslationTools.clearCache(ui.activity)
        TranslationTools.cache(ui.activity, "deepl|auto|$to|${selected.hashCode()}", "Terjemahan uji")
    }

    @Test
    fun translateSheetUsesDeepLAndOffersNoGoogleOrLocalEngine() {
        waitText("The Tide Ledger")
        seedSelectionCache()
        ui.onNodeWithText("Read").performClick()
        waitText("Every morning at six", substring = true)
        ui.onNodeWithText("Every morning at six", substring = true).performTouchInput { longClick(Offset(12f, 10f)) }
        waitText("Translate")
        ui.onNodeWithText("Translate").performClick()
        waitText("Free web translation")
        assertTrue(ui.onAllNodesWithText("Google online").fetchSemanticsNodes().isEmpty())
        assertTrue(ui.onAllNodesWithText("ML Kit on device").fetchSemanticsNodes().isEmpty())
        assertTrue(ui.onAllNodesWithText("Offline languages").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun privacyPanelOpensDeepLTranslationSettings() {
        waitText("The Tide Ledger")
        ui.onNodeWithContentDescription("Library options").performClick()
        waitText("Privacy and personalisation")
        ui.waitForIdle()
        ui.onNodeWithText("Privacy and personalisation").performScrollTo().performClick()
        waitText("Translation settings")
        ui.onNodeWithText("Translation settings").performScrollTo().performClick()
        waitText("DeepL API key", substring = true)
        assertTrue(ui.onAllNodesWithText("Offline translation languages").fetchSemanticsNodes().isEmpty())
    }
}
