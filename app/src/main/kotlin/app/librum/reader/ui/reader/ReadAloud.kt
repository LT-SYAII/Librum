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
 * Reads a chapter aloud with the platform voice in paragraph-sized chunks. Chunks are large enough
 * that the engine never drops a sentence between utterances, and the range being spoken is reported
 * so the reader can follow along.
 */
class ReadAloud(context: Context) {
    var speaking: IntRange? by mutableStateOf(null)
        private set
    var playing: Boolean by mutableStateOf(false)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var chunks: List<IntRange> = emptyList()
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
                            main.post { if (at == index) speaking = chunks.getOrNull(at) }
                        }

                        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                            val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                            main.post {
                                val chunk = chunks.getOrNull(at) ?: return@post
                                if (at != index) return@post
                                speaking = (chunk.first + start) until (chunk.first + end).coerceAtMost(chunk.last + 1)
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                            main.post {
                                // A stale callback from a flushed utterance must not skip the next chunk.
                                if (at != index) return@post
                                index++
                                speak()
                            }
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
        if (chunks.isEmpty() || text != plain) {
            text = plain
            chunks = speechChunks(plain)
        }
        index = chunks.indexOfFirst { it.last >= from }.coerceAtLeast(0)
        playing = true
        speak()
    }

    private fun speak() {
        if (!ready || !playing) return
        val range = chunks.getOrNull(index) ?: run {
            stop()
            return
        }
        speaking = range
        engine?.speak(text.substring(range), TextToSpeech.QUEUE_FLUSH, Bundle(), "chunk-$index")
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

/**
 * Groups whole sentences into chunks below the engine's input limit, so one utterance carries a
 * paragraph instead of a single sentence that could be lost between callbacks.
 */
fun speechChunks(text: String, limit: Int = 2000): List<IntRange> {
    val chunks = ArrayList<IntRange>()
    var start = -1
    var end = -1
    fun flush() {
        if (start >= 0) {
            var from = start
            while (end - from > limit) {
                chunks += from until from + limit
                from += limit
            }
            chunks += from until end
        }
        start = -1
        end = -1
    }
    for (sentence in sentencesOf(text)) {
        if (start < 0) {
            start = sentence.first
            end = sentence.last + 1
        } else if (sentence.last + 1 - start <= limit) {
            end = sentence.last + 1
        } else {
            flush()
            start = sentence.first
            end = sentence.last + 1
        }
        if (end - start >= limit) flush()
    }
    flush()
    return chunks
}
