package app.librum.reader

import app.librum.reader.ui.reader.pieces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
