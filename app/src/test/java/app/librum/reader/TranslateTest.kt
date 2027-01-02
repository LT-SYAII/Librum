package app.librum.reader

import app.librum.reader.ui.reader.deepLBody
import app.librum.reader.ui.reader.deepLCode
import app.librum.reader.ui.reader.deepLErrorMessage
import app.librum.reader.ui.reader.deepLUrl
import app.librum.reader.ui.reader.deepLWebBody
import app.librum.reader.ui.reader.deepLWebCode
import app.librum.reader.ui.reader.deepLWebErrorMessage
import app.librum.reader.ui.reader.deepLWebUrl
import app.librum.reader.ui.reader.pieces
import app.librum.reader.ui.reader.translationFromDeepL
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun readsTheTranslationFromDeepL() {
        val json = """{"translations":[{"detected_source_language":"EN","text":"Air pasang datang dengan tenang."}]}"""
        assertEquals("Air pasang datang dengan tenang.", translationFromDeepL(json))
    }

    @Test
    fun joinsSeveralDeepLTranslations() {
        val json = """{"translations":[{"text":"Halo"},{"text":"dunia"}]}"""
        assertEquals("Halo dunia", translationFromDeepL(json))
    }

    @Test(expected = java.io.IOException::class)
    fun rejectsAnEmptyDeepLResponse() {
        translationFromDeepL("""{"translations":[]}""")
    }

    @Test
    fun choosesTheFreeEndpointForFreeKeys() {
        assertEquals("https://api-free.deepl.com/v2/translate", deepLUrl("abc123:fx"))
        assertEquals("https://api.deepl.com/v2/translate", deepLUrl("abc123"))
    }

    @Test
    fun mapsLanguageTagsForDeepL() {
        assertEquals("JA", deepLCode("ja"))
        assertEquals("ID", deepLCode("id", target = true))
        assertEquals("EN", deepLCode("en"))
        assertEquals("EN-US", deepLCode("en", target = true))
    }

    @Test
    fun buildsTheDeepLRequestBody() {
        val body = deepLBody("The tide came in.", "auto", "id")
        assertTrue(body.contains("target_lang=ID"))
        assertTrue(body.contains("text=The+tide+came+in."))
        assertFalse(body.contains("source_lang="))
        assertTrue(deepLBody("Hello", "en", "ja").contains("source_lang=EN"))
    }

    @Test
    fun explainsDeepLErrors() {
        assertTrue(deepLErrorMessage(403).contains("API key"))
        assertTrue(deepLErrorMessage(456).contains("quota"))
        assertTrue(deepLErrorMessage(429).contains("busy"))
    }

    @Test
    fun usesTheFreeDeepLWebEndpoint() {
        assertEquals("https://oneshot-free.www.deepl.com/v1/translate", deepLWebUrl())
    }

    @Test
    fun mapsWebLanguageTagsInLowerCase() {
        assertEquals("ja", deepLWebCode("ja"))
        assertEquals("id", deepLWebCode("id", target = true))
        assertEquals("en", deepLWebCode("en"))
        assertEquals("en-US", deepLWebCode("en", target = true))
    }

    @Test
    fun buildsTheDeepLWebRequest() {
        val payload = JSONObject(deepLWebBody("こんにちは、世界。", "auto", "id"))
        assertEquals("id", payload.getString("target_lang"))
        assertEquals("こんにちは、世界。", payload.getJSONArray("text").getString(0))
        assertFalse(payload.has("source_lang"))
        val withSource = JSONObject(deepLWebBody("こんにちは、世界。", "ja", "id"))
        assertEquals("ja", withSource.getString("source_lang"))
        assertEquals("en-US", JSONObject(deepLWebBody("Halo", "id", "en")).getString("target_lang"))
    }

    @Test
    fun explainsFreeWebErrors() {
        assertTrue(deepLWebErrorMessage(429).contains("limiting"))
        assertTrue(deepLWebErrorMessage(403).contains("free web"))
        assertTrue(deepLWebErrorMessage(503).contains("trouble"))
    }
}
