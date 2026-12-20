package app.librum.reader.ui.reader

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.jsoup.Jsoup
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A language offered by the translate sheet. */
data class Language(val tag: String, val label: String)

val TranslateLanguages = listOf(
    Language("id", "Indonesian"),
    Language("en", "English"),
    Language("ms", "Malay"),
    Language("es", "Spanish"),
    Language("fr", "French"),
    Language("de", "German"),
    Language("ja", "Japanese"),
    Language("ar", "Arabic"),
)

fun languageName(tag: String): String =
    if (tag == "auto") "detected language"
    else TranslateLanguages.firstOrNull { it.tag == tag }?.label ?: tag

/** The language of a passage, guessed on device; "en" when nothing is clear. */
suspend fun detectLanguage(text: String): String {
    val identifier = LanguageIdentification.getClient()
    try {
        return suspendCancellableCoroutine { continuation ->
            identifier.identifyLanguage(text.take(600))
                .addOnSuccessListener { tag -> if (continuation.isActive) continuation.resume(if (tag == "und") "en" else tag) }
                .addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
        }
    } finally {
        identifier.close()
    }
}

/** Keeps each web request small; long pages are translated in pieces to avoid rejection. */
private const val RequestLimit = 1200

/**
 * Translates with Google's web translators. The mobile page is tried first, then the lightweight
 * JSON endpoint used by Chrome. Both are unofficial and can be blocked; callers should offer ML Kit.
 */
suspend fun googleTranslate(text: String, source: String, target: String): String = withContext(Dispatchers.IO) {
    pieces(text, RequestLimit).map { piece -> googlePiece(piece, source, target) }.joinToString(" ")
}

/** Tries each Google endpoint in turn; the Chrome dictionary endpoint is the most reliable. */
private fun googlePiece(text: String, source: String, target: String): String {
    val failures = ArrayList<String>()
    for (engine in listOf(::translateClients5, ::translatePage, ::translateJson)) {
        val result = runCatching { engine(text, source, target) }
        if (result.isSuccess) return result.getOrThrow()
        failures += result.exceptionOrNull()?.message ?: result.exceptionOrNull()?.javaClass?.simpleName ?: "failed"
    }
    throw IOException("Google Translate refused the request (${failures.joinToString("; ")}). Try ML Kit.")
}

private fun translateClients5(text: String, source: String, target: String): String {
    val query = URLEncoder.encode(text, "UTF-8")
    val url = URI("https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=$source&tl=$target&q=$query").toURL()
    val connection = url.openConnection() as HttpURLConnection
    connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
    connection.connectTimeout = 15_000
    connection.readTimeout = 20_000
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IOException("HTTP $status")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        return translationFromClients5(body)
    } finally {
        connection.disconnect()
    }
}

/** Reads the flat (or segment-array) response of the Chrome dictionary endpoint. */
internal fun translationFromClients5(body: String): String {
    val array = JSONArray(body)
    val translated = buildString {
        for (index in 0 until array.length()) {
            when (val item = array.opt(index)) {
                is String -> append(item)
                is JSONArray -> append(item.optString(0))
            }
        }
    }
    return translated.trim().ifEmpty { throw IOException("no translation in the response") }
}

private fun translatePage(text: String, source: String, target: String): String {
    val query = URLEncoder.encode(text, "UTF-8")
    val connection = URI("https://translate.google.com/m?sl=$source&tl=$target&q=$query").toURL().openConnection() as HttpURLConnection
    connection.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36",
    )
    connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
    connection.connectTimeout = 15_000
    connection.readTimeout = 20_000
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IOException("HTTP $status")
        if ("sorry" in connection.url.toString()) throw IOException("Google asked for a captcha")
        val html = connection.inputStream.bufferedReader().use { it.readText() }
        return translationFromPage(html) ?: throw IOException("no translation in the response")
    } finally {
        connection.disconnect()
    }
}

/** Pulls the translated text out of Google Translate's mobile page. */
internal fun translationFromPage(html: String): String? =
    Jsoup.parse(html).selectFirst("div.result-container")?.text()?.takeIf { it.isNotBlank() }

private fun translateJson(text: String, source: String, target: String): String {
    val query = URLEncoder.encode(text, "UTF-8")
    val url = URI("https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl=$source&tl=$target&q=$query").toURL()
    val connection = url.openConnection() as HttpURLConnection
    connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
    connection.connectTimeout = 15_000
    connection.readTimeout = 20_000
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IOException("HTTP $status")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        return translationFromJson(body)
    } finally {
        connection.disconnect()
    }
}

/** Joins the translated segments of the JSON endpoint's response. */
internal fun translationFromJson(body: String): String {
    val segments = JSONArray(body).optJSONArray(0) ?: throw IOException("no translation in the response")
    val translated = buildString {
        for (index in 0 until segments.length()) {
            val segment = segments.optJSONArray(index) ?: continue
            val words = segment.optString(0)
            if (words.isNotEmpty()) append(words)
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

/** Translates on device with ML Kit. The first use of a language pair downloads its model. */
suspend fun mlkitTranslate(text: String, source: String, target: String): String {
    val detected = if (source == "auto") detectLanguage(text) else source
    val from = TranslateLanguage.fromLanguageTag(detected) ?: throw IllegalArgumentException("ML Kit does not support ${languageName(detected)}")
    val to = TranslateLanguage.fromLanguageTag(target) ?: throw IllegalArgumentException("ML Kit does not support ${languageName(target)}")
    if (from == to) throw IllegalArgumentException("This page already seems to be in ${languageName(detected)}")
    val translator = Translation.getClient(
        TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build(),
    )
    try {
        suspendCancellableCoroutine { continuation ->
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { if (continuation.isActive) continuation.resume(Unit) }
                .addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(mlkitFailure("download the $from-$to model", error)) }
        }
        val result = suspendCancellableCoroutine { continuation ->
            translator.translate(text)
                .addOnSuccessListener { translated -> if (continuation.isActive) continuation.resume(translated) }
                .addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(mlkitFailure("translate $from to $to", error)) }
        }
        return result.ifBlank { throw IOException("ML Kit returned an empty translation") }
    } finally {
        translator.close()
    }
}

private fun mlkitFailure(stage: String, error: Exception): IOException {
    val detail = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
    return IOException("ML Kit could not $stage: $detail")
}
