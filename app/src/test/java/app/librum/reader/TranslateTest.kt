package app.librum.reader

import app.librum.reader.ui.reader.pieces
import app.librum.reader.ui.reader.translationFromClients5
import app.librum.reader.ui.reader.translationFromJson
import app.librum.reader.ui.reader.translationFromPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TranslateTest {
    @Test
    fun splitsLongTextAtWordBoundaries() {
        val text = (1..400).joinToString(" ") { "word$it" }
        val parts = pieces(text, 100)
        assertTrue("expected several parts", parts.size > 1)
        assertTrue("a part is over the limit", parts.all { it.length <= 100 })
        assertEquals(text, parts.joinToString(""))
    }

    @Test
    fun keepsShortTextWhole() {
        assertEquals(listOf("Short page."), pieces("Short page.", 100))
    }

    @Test
    fun readsTheTranslationFromTheMobilePage() {
        val html = """<html><body><div class="result-container">Air pasang datang dengan tenang.</div></body></html>"""
        assertEquals("Air pasang datang dengan tenang.", translationFromPage(html))
        assertNull(translationFromPage("<html><body>Sorry...</body></html>"))
    }

    @Test
    fun joinsTheSegmentsOfTheJsonResponse() {
        val json = """[[["Air pasang datang ","The tide came "],["dengan tenang.","in quietly."]],null,"en"]"""
        assertEquals("Air pasang datang dengan tenang.", translationFromJson(json))
    }

    @Test
    fun readsTheChromeDictionaryResponse() {
        assertEquals("Air pasang datang dengan tenang.", translationFromClients5("""["Air pasang datang dengan tenang."]"""))
        assertEquals("Dua kalimat.", translationFromClients5("""[["Dua ",0],["kalimat.",0]]"""))
    }

    @Test(expected = java.io.IOException::class)
    fun rejectsAnEmptyJsonResponse() {
        translationFromJson("[[],null,\"en\"]")
    }
}
