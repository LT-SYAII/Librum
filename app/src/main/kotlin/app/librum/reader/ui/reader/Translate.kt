package app.librum.reader.ui.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder

/** A language offered by the translate sheet. */
data class Language(val tag: String, val label: String)

val TranslateLanguages = listOf(
    Language("id", "Indonesian"),
    Language("en", "English"),
    Language("es", "Spanish"),
    Language("fr", "French"),
    Language("de", "German"),
    Language("ja", "Japanese"),
    Language("ar", "Arabic"),
)

fun languageName(tag: String): String =
    if (tag == "auto") "detected language"
    else TranslateLanguages.firstOrNull { it.tag == tag }?.label ?: tag

/** Keeps each request small; long pages are translated in pieces. */
internal const val RequestLimit = 1200

/** DeepL handles long passages well, so a whole page travels as one field when it can. */
private const val DeepLTextLimit = 20_000

/** The public DeepL web endpoint used when no API key is saved. */
internal const val DeepLWebUrl = "https://oneshot-free.www.deepl.com/v1/translate"

/** The anonymous web endpoint accepts at most 1500 UTF-16 units per request. */
private const val DeepLWebLimit = 1400

/**
 * The DeepL API language code for one of our tags. Source languages use the plain form;
 * English as a target is pinned to US English, which is DeepL's default flavour.
 */
internal fun deepLCode(tag: String, target: Boolean = false): String {
    val clean = tag.trim().lowercase()
    return when (clean) {
        "en" -> if (target) "EN-US" else "EN"
        else -> clean.uppercase()
    }
}

/** Language codes for the free web endpoint, which expects lower-case BCP-47 tags. */
internal fun deepLWebCode(tag: String, target: Boolean = false): String {
    val clean = tag.trim().lowercase()
    return when (clean) {
        "en" -> if (target) "en-US" else "en"
        else -> clean
    }
}

/** DeepL free keys end with :fx and live on a separate host from Pro keys. */
internal fun deepLUrl(apiKey: String): String =
    if (apiKey.trim().endsWith(":fx")) "https://api-free.deepl.com/v2/translate"
    else "https://api.deepl.com/v2/translate"

internal fun deepLWebUrl(): String = DeepLWebUrl

private fun deepLForm(texts: List<String>, source: String, target: String): String {
    val fields = ArrayList<String>()
    fields += "target_lang=" + URLEncoder.encode(deepLCode(target, target = true), "UTF-8")
    if (source.isNotBlank() && source != "auto") {
        fields += "source_lang=" + URLEncoder.encode(deepLCode(source), "UTF-8")
    }
    texts.forEach { piece ->
        fields += "text=" + URLEncoder.encode(piece, "UTF-8")
    }
    return fields.joinToString("&")
}

/** Builds the form body for one official DeepL API request. */
internal fun deepLBody(text: String, source: String, target: String): String =
    deepLForm(pieces(text, DeepLTextLimit), source, target)

/** Builds the JSON body for the public DeepL web endpoint. */
internal fun deepLWebBody(text: String, source: String, target: String): String {
    val payload = JSONObject()
    val texts = JSONArray()
    pieces(text, DeepLWebLimit).forEach { texts.put(it) }
    payload.put("text", texts)
    payload.put("target_lang", deepLWebCode(target, target = true))
    if (source.isNotBlank() && source != "auto") payload.put("source_lang", deepLWebCode(source))
    return payload.toString()
}

/**
 * Translates with DeepL. A saved API key uses the official DeepL API; without one the app uses
 * DeepL's free web translator, the same stateless endpoint as DeepL's browser extension.
 */
suspend fun deepLTranslate(text: String, source: String, target: String, apiKey: String): String = withContext(Dispatchers.IO) {
    if (text.isBlank()) throw IOException("There is no text to translate.")
    if (source.isNotBlank() && source != "auto" && source.equals(target, ignoreCase = true)) {
        throw IllegalArgumentException("This page already seems to be in ${languageName(source)}")
    }
    val key = apiKey.trim()
    if (key.isEmpty()) {
        val chunks = pieces(text, DeepLWebLimit)
        val translated = ArrayList<String>()
        chunks.forEachIndexed { index, piece ->
            if (index > 0) delay(250)
            translated += deepLWebRequest(piece, source, target)
        }
        return@withContext translated.joinToString(" ")
    }
    val chunks = pieces(text, DeepLTextLimit)
    chunks.chunked(50).map { batch -> deepLRequest(batch, source, target, key) }.joinToString(" ")
}

private fun deepLRequest(texts: List<String>, source: String, target: String, apiKey: String): String {
    val body = deepLForm(texts, source, target).toByteArray(Charsets.UTF_8)
    val connection = URI(deepLUrl(apiKey)).toURL().openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.doOutput = true
    connection.setRequestProperty("Authorization", "DeepL-Auth-Key $apiKey")
    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
    connection.setRequestProperty("Accept", "application/json")
    connection.setFixedLengthStreamingMode(body.size)
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    try {
        connection.outputStream.use { it.write(body) }
        val status = connection.responseCode
        if (status !in 200..299) {
            val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val message = runCatching { JSONObject(detail).optString("message") }.getOrNull()?.takeIf { it.isNotBlank() }
            throw IOException(deepLErrorMessage(status, message))
        }
        val payload = connection.inputStream.bufferedReader().use { it.readText() }
        return translationFromDeepL(payload)
    } finally {
        connection.disconnect()
    }
}

private fun deepLWebRequest(text: String, source: String, target: String): String {
    val payload = JSONObject()
    payload.put("text", JSONArray().put(text))
    payload.put("target_lang", deepLWebCode(target, target = true))
    if (source.isNotBlank() && source != "auto") payload.put("source_lang", deepLWebCode(source))
    val body = payload.toString().toByteArray(Charsets.UTF_8)
    val connection = URI(DeepLWebUrl).toURL().openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.doOutput = true
    connection.setRequestProperty("Authorization", "None")
    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
    connection.setRequestProperty("Accept", "application/json")
    connection.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36",
    )
    connection.setFixedLengthStreamingMode(body.size)
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    try {
        connection.outputStream.use { it.write(body) }
        val status = connection.responseCode
        if (status !in 200..299) {
            val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw IOException(deepLWebErrorMessage(status, detail))
        }
        val response = connection.inputStream.bufferedReader().use { it.readText() }
        return translationFromDeepL(response)
    } finally {
        connection.disconnect()
    }
}

internal fun deepLErrorMessage(status: Int, detail: String? = null): String = when (status) {
    400 -> "DeepL could not translate this text" + (detail?.let { ": $it" } ?: ".")
    403 -> "DeepL rejected the API key. Check the key in Translation settings."
    404 -> "DeepL could not find the translation service. Try again later."
    429 -> "DeepL is busy right now. Try again in a moment."
    456 -> "The DeepL quota for this billing period is used up."
    in 500..599 -> "DeepL is having trouble right now. Try again in a moment."
    else -> "DeepL refused the request (HTTP $status)" + (detail?.let { ": $it" } ?: ".")
}

internal fun deepLWebErrorMessage(status: Int, detail: String? = null): String = when (status) {
    400 -> "DeepL could not translate this text. Try a shorter passage or check the language pair."
    403 -> "DeepL refused the free web translation. Try again later or add a DeepL API key in Translation settings."
    429 -> "DeepL is limiting free translations right now. Wait a moment, or add a DeepL API key in Translation settings."
    in 500..599 -> "DeepL is having trouble right now. Try again in a moment."
    else -> "DeepL refused the request (HTTP $status)" + (detail?.let { ": $it" } ?: ".")
}

/** Reads the translated text out of DeepL's JSON response. */
internal fun translationFromDeepL(body: String): String {
    val translations = JSONObject(body).optJSONArray("translations")
        ?: throw IOException("no translation in the response")
    val translated = buildString {
        for (index in 0 until translations.length()) {
            val item = translations.optJSONObject(index) ?: continue
            val words = item.optString("text")
            if (words.isNotEmpty()) {
                if (isNotEmpty()) append(' ')
                append(words)
            }
        }
    }
    return translated.trim().ifEmpty { throw IOException("no translation in the response") }
}

/** Splits at a word or sentence boundary so each piece stays under [limit]. */
internal fun pieces(text: String, limit: Int): List<String> {
    if (text.length <= limit) return listOf(text)
    val parts = ArrayList<String>()
    var start = 0
    while (start < text.length) {
        var end = (start + limit).coerceAtMost(text.length)
        if (end < text.length) {
            val cut = maxOf(text.lastIndexOf(' ', end), text.lastIndexOf('.', end), text.lastIndexOf('\n', end))
            if (cut > start + limit / 2) end = (cut + 1).coerceAtMost(start + limit)
        }
        parts += text.substring(start, end)
        start = end
    }
    return parts
}
