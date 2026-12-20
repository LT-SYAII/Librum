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
 * Reads a chapter aloud with the platform voice in paragraph-sized chunks. The whole chapter is
 * queued at once so playback never depends on one callback arriving before the next chunk, and the
 * range being spoken is reported so the reader can follow along.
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
    private var text = ""
    private var lastChunk = -1

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (!ready) return@TextToSpeech
            val voice = engine ?: return@TextToSpeech
            val device = voice.setLanguage(Locale.getDefault())
            if (device == TextToSpeech.LANG_MISSING_DATA || device == TextToSpeech.LANG_NOT_SUPPORTED) {
                voice.setLanguage(Locale.ENGLISH)
            }
            voice.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                        main.post {
                            if (!playing) return@post
                            lastChunk = at
                            speaking = chunks.getOrNull(at)
                        }
                    }

                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                        main.post {
                            val chunk = chunks.getOrNull(at) ?: return@post
                            if (!playing) return@post
                            lastChunk = at
                            speaking = (chunk.first + start) until (chunk.first + end).coerceAtMost(chunk.last + 1)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val at = utteranceId?.substringAfterLast('-')?.toIntOrNull() ?: return
                        main.post {
                            if (playing && at >= chunks.lastIndex) {
                                playing = false
                                speaking = null
                            }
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

    /**
     * Starts at [from] (a character offset) or pauses when already reading. Resuming continues
     * with the chunk that was being spoken instead of restarting the page.
     */
    fun toggle(from: Int, plain: String) {
        if (playing) {
            pause()
            return
        }
        if (chunks.isEmpty() || text != plain) {
            text = plain
            chunks = speechChunks(plain)
            lastChunk = -1
        }
        if (chunks.isEmpty()) return
        val containing = chunks.indexOfFirst { it.last >= from }.coerceAtLeast(0)
        val start = if (lastChunk in containing until chunks.size) lastChunk else containing
        playing = true
        enqueue(start)
    }

    private fun enqueue(from: Int) {
        val engine = engine ?: return
        if (!ready || !playing) return
        for (index in from until chunks.size) {
            val mode = if (index == from) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(text.substring(chunks[index]), mode, Bundle(), "chunk-$index")
        }
    }

    fun pause() {
        playing = false
        speaking = null
        engine?.stop()
    }

    fun stop() {
        pause()
        lastChunk = -1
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
