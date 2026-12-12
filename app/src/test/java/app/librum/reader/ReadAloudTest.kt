package app.librum.reader

import app.librum.reader.ui.reader.sentencesOf
import app.librum.reader.ui.reader.speechChunks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudTest {
    @Test
    fun splitsTextIntoSentences() {
        val text = "One. Two! Three?\nFour"
        assertEquals(
            listOf("One.", "Two!", "Three?", "Four"),
            sentencesOf(text).map { text.substring(it).trim() },
        )
    }

    @Test
    fun ignoresBlankRuns() {
        val text = "Wait...   Really?   "
        assertEquals(
            listOf("Wait...", "Really?"),
            sentencesOf(text).map { text.substring(it).trim() },
        )
    }

    @Test
    fun speechChunksKeepEverySentenceAndStayUnderTheLimit() {
        val text = (1..500).joinToString(" ") { "Sentence $it is here." }
        val chunks = speechChunks(text)
        assertTrue("expected more than one chunk", chunks.size > 1)
        assertTrue("a chunk exceeds the engine limit", chunks.all { it.last + 1 - it.first <= 2000 })
        assertEquals(text.trim(), chunks.joinToString("") { text.substring(it) }.trim())
    }
}
