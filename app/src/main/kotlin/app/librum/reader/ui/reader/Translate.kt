package app.librum.reader.ui.reader

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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

fun languageName(tag: String): String = TranslateLanguages.firstOrNull { it.tag == tag }?.label ?: tag

/** Fetches a translation from Google Translate's lightweight mobile page. Needs a connection. */
suspend fun googleTranslate(text: String, source: String, target: String): String = withContext(Dispatchers.IO) {
    val query = URLEncoder.encode(text, "UTF-8")
    val connection = URI("https://translate.google.com/m?sl=$source&tl=$target&q=$query").toURL().openConnection() as HttpURLConnection
    connection.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36",
    )
    connection.connectTimeout = 15_000
    connection.readTimeout = 20_000
    try {
        if (connection.responseCode !in 200..299) throw IOException("Google Translate answered ${connection.responseCode}")
        val html = connection.inputStream.bufferedReader().use { it.readText() }
        Jsoup.parse(html).selectFirst("div.result-container")?.text()
            ?: throw IOException("Google Translate returned no text. Try again or choose ML Kit.")
    } finally {
        connection.disconnect()
    }
}

/** Translates on device with ML Kit. The first use of a language pair downloads its model. */
suspend fun mlkitTranslate(text: String, source: String, target: String): String {
    val from = TranslateLanguage.fromLanguageTag(source) ?: throw IllegalArgumentException("ML Kit does not support ${languageName(source)}")
    val to = TranslateLanguage.fromLanguageTag(target) ?: throw IllegalArgumentException("ML Kit does not support ${languageName(target)}")
    if (from == to) throw IllegalArgumentException("Pick two different languages")
    val translator = Translation.getClient(
        TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build(),
    )
    try {
        return suspendCancellableCoroutine { continuation ->
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    translator.translate(text)
                        .addOnSuccessListener { result -> if (continuation.isActive) continuation.resume(result) }
                        .addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
                }
                .addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
        }
    } finally {
        translator.close()
    }
}
