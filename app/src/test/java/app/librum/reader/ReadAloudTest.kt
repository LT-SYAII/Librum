package app.librum.reader

import app.librum.reader.ui.reader.sentencesOf
import org.junit.Assert.assertEquals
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
}
