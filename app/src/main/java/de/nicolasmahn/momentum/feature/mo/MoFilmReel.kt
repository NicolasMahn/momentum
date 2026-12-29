package de.nicolasmahn.momentum.feature.mo

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import android.view.Surface
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Plays the film on [surface] once and returns when its last picture is on the screen, or as soon as it turns out that this
 * phone cannot play it. [onShown] hears how far the film is, on another thread, once a picture has reached the screen.
 *
 * The decoder is fed here, picture by picture, and not by a MediaPlayer: what he brings lands with one certain picture, and he
 * takes over from the last one, so it has to be known which one is on the screen.
 */
internal suspend fun MoFilm.play(context: Context, surface: Surface, onShown: (Duration) -> Unit) {
    withContext(Dispatchers.IO) {
        val source = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            context.resources.openRawResourceFd(file).use { source.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val format = source.getTrackFormat(0)
            source.selectTrack(0)
            decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
            decoder.configure(format, surface, null, 0)
            decoder.start()
            val reel = MoFilmReel(source, decoder)
            var now = Duration.ZERO
            var began: Duration? = null
            var shown: Duration? = null
            while (!reel.isOver) {
                ensureActive()
                val picture = reel.next() ?: continue
                if (began == null) {
                    // The clock starts once the first picture is there, however long the decoder took to get ready.
                    now = nextRefresh()
                    began = now - picture.due
                }
                while (now + RefreshSlack < began + picture.due) now = nextRefresh()
                picture.show()
                // One is on the screen a refresh after it was handed over, and so by the time the next one is.
                shown?.let(onShown)
                shown = picture.due
            }
            nextRefresh()
            shown?.let(onShown)
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            // Decoders fail in as many ways as there are phones, and each of them has the same answer: he is drawn.
            Log.w("MoFilm", "The film cannot be played", failure)
        } finally {
            decoder?.release()
            source.release()
        }
    }
}

/** The file going through the [decoder]. */
private class MoFilmReel(private val source: MediaExtractor, private val decoder: MediaCodec) {
    /** [due] is counted from the beginning of the film. */
    inner class Picture(private val index: Int, val due: Duration) {
        fun show() = decoder.releaseOutputBuffer(index, true)
    }

    var isOver = false
        private set
    private val info = MediaCodec.BufferInfo()
    private var isFed = false
    private var emptyHanded = 0

    /** The next decoded picture, or null if there is none yet or none any more. */
    fun next(): Picture? {
        feed()
        val index = decoder.dequeueOutputBuffer(info, DecoderWait.inWholeMicroseconds)
        if (index < 0) {
            check(++emptyHanded < PatienceTurns) { "The decoder gives no pictures" }
            return null
        }
        emptyHanded = 0
        isOver = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
        // The end may come with the last picture or on its own.
        if (info.size == 0) {
            decoder.releaseOutputBuffer(index, false)
            return null
        }
        return Picture(index, info.presentationTimeUs.microseconds)
    }

    private fun feed() {
        while (!isFed) {
            val index = decoder.dequeueInputBuffer(0)
            if (index < 0) return
            val size = source.readSampleData(requireNotNull(decoder.getInputBuffer(index)), 0)
            isFed = size < 0
            if (isFed) decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM) else decoder.queueInputBuffer(index, 0, size, source.sampleTime, 0)
            source.advance()
        }
    }
}

private suspend fun nextRefresh(): Duration = withInfiniteAnimationFrameNanos { it.nanoseconds }

private val DecoderWait = 10.milliseconds
private const val PatienceTurns = 300

/** A picture is due exactly at a refresh of most screens. Less than half of the shortest refresh keeps it from slipping to the next one. */
private val RefreshSlack = 3.milliseconds
