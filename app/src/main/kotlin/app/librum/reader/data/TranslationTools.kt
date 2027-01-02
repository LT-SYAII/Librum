package app.librum.reader.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistent, bounded translation memory plus a small custom glossary. */
object TranslationTools {
    private const val LIMIT = 240
    private const val PREFS = "translation-tools"
    private val lock = Any()

    private fun cacheFile(context: Context) = File(context.filesDir, "translation-cache.json")

    private fun readCache(file: File): JSONObject = runCatching {
        if (file.isFile) JSONObject(file.readText()) else JSONObject()
    }.getOrElse { JSONObject() }

    fun cached(context: Context, key: String): String? = synchronized(lock) {
        readCache(cacheFile(context)).optString(key).takeIf { it.isNotBlank() }
    }

    fun cache(context: Context, key: String, value: String) = synchronized(lock) {
        val file = cacheFile(context)
        val data = readCache(file)
        data.put(key, value)
        while (data.length() > LIMIT) {
            val first = data.keys().asSequence().firstOrNull() ?: break
            data.remove(first)
        }
        runCatching { file.writeText(data.toString()) }
    }

    fun clearCache(context: Context) = synchronized(lock) { runCatching { cacheFile(context).delete() } }

    fun cacheSize(context: Context): Int = synchronized(lock) { readCache(cacheFile(context)).length() }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The DeepL API key the reader supplied. Empty until the reader saves one. */
    fun deepLApiKey(context: Context): String =
        prefs(context).getString("deeplApiKey", "").orEmpty().trim()

    fun setDeepLApiKey(context: Context, key: String) {
        prefs(context).edit().putString("deeplApiKey", key.trim()).apply()
    }

    fun glossary(context: Context): List<Pair<String, String>> {
        val raw = prefs(context).getString("glossary", "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val term = item.optString("term").trim()
            val replace = item.optString("replace").trim()
            if (term.isBlank() || replace.isBlank()) null else term to replace
        }
    }

    fun addGlossary(context: Context, term: String, replace: String) {
        val clean = term.trim()
        if (clean.isBlank()) return
        val list = glossary(context).filterNot { it.first.equals(clean, ignoreCase = true) } + (clean to replace.trim())
        val array = JSONArray()
        list.forEach { (a, b) -> array.put(JSONObject().put("term", a).put("replace", b)) }
        prefs(context).edit().putString("glossary", array.toString()).apply()
    }

    fun removeGlossary(context: Context, term: String) {
        val list = glossary(context).filterNot { it.first.equals(term, ignoreCase = true) }
        val array = JSONArray()
        list.forEach { (a, b) -> array.put(JSONObject().put("term", a).put("replace", b)) }
        prefs(context).edit().putString("glossary", array.toString()).apply()
    }

    fun applyGlossary(text: String, glossary: List<Pair<String, String>>): String {
        var result = text
        glossary.forEach { (term, replace) ->
            result = result.replace(term, replace, ignoreCase = true)
        }
        return result
    }
}
