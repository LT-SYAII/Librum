package app.librum.reader.ui.reader

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Reads a chapter aloud with the platform voice, one sentence at a time, and reports the range
 * being spoken so the reader can follow along.
 */
class ReadAloud(context: Context) {
    var speaking: IntRange? by mutableStateOf(null)
        private set
    var playing: Boolean by mutableStateOf(false)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var sentences: List<IntRange> = emptyList()
    private var index = 0
    private var text = ""

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                engine?.language = Locale.getDefault()
                engine?.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                            main.post {
                                index = at
                                speaking = sentences.getOrNull(at)
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            main.post { next() }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            main.post { stop() }
                        }
                    },
                )
            }
        }
    }

    /** Starts at [from] (a character offset) or pauses when already reading. */
    fun toggle(from: Int, plain: String) {
        if (playing) {
            pause()
            return
        }
        if (sentences.isEmpty() || text != plain) {
            text = plain
            sentences = sentencesOf(plain)
        }
        index = sentences.indexOfFirst { it.last >= from }.coerceAtLeast(0)
        playing = true
        speak()
    }

    private fun speak() {
        if (!ready || !playing) return
        val range = sentences.getOrNull(index) ?: run {
            stop()
            return
        }
        speaking = range
        engine?.speak(text.substring(range), TextToSpeech.QUEUE_FLUSH, Bundle(), "sentence-$index")
    }

    private fun next() {
        if (!playing) return
        index++
        if (index >= sentences.size) stop() else speak()
    }

    fun pause() {
        playing = false
        engine?.stop()
    }

    fun stop() {
        playing = false
        speaking = null
        engine?.stop()
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}

/** Sentence-sized ranges, keeping terminal punctuation with its sentence. */
fun sentencesOf(text: String): List<IntRange> {
    val result = ArrayList<IntRange>()
    var start = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '.' || c == '!' || c == '?' || c == '\n') {
            var end = i + 1
            while (end < text.length && (text[end] == '.' || text[end] == '!' || text[end] == '?' || text[end].isWhitespace())) end++
            if (text.substring(start, end).isNotBlank()) result += start until end
            start = end
            i = end
        } else {
            i++
        }
    }
    if (start < text.length && text.substring(start).isNotBlank()) result += start until text.length
    return result
}
