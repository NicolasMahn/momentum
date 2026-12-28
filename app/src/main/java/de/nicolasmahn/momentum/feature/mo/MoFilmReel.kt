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
 * Plays the film on [surface] until the caller is cancelled, and returns only if this phone cannot play it. It starts at
 * [from], the film's beginning or its loop, and goes round the loop from then on. [onShown] hears how far the film is, on
 * another thread, once a picture has reached the screen.
 *
 * The decoder is fed here and not by a MediaPlayer, which seeks at the end of a round and stands still meanwhile. The first
 * picture of the loop needs none before it, so the decoder can take it right after the last one and never stops. There is no
 * sound in a film, so whoever listens to music goes on listening.
 */
internal suspend fun MoFilm.play(context: Context, surface: Surface, from: Duration, onShown: (Duration) -> Unit) {
    withContext(Dispatchers.IO) {
        val source = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            context.resources.openRawResourceFd(file).use { source.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val format = source.getTrackFormat(0)
            source.selectTrack(0)
            source.seekTo(from.inWholeMicroseconds, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME))).apply {
                configure(format, surface, null, 0)
                start()
            }
            val reel = MoFilmReel(source, decoder, loopFrom, length = format.getLong(MediaFormat.KEY_DURATION).microseconds)
            var now = Duration.ZERO
            var began: Duration? = null
            var shown: Duration? = null
            while (true) {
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
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            // Decoders fail in as many ways as there are phones, and each of them has the same answer: the still picture.
            Log.w("MoFilm", "The film cannot be played", failure)
        } finally {
            decoder?.release()
            source.release()
        }
    }
}

/** The file going through the [decoder], its loop laid behind itself again and again as if the film never ended. */
private class MoFilmReel(
    private val source: MediaExtractor,
    private val decoder: MediaCodec,
    private val loopFrom: Duration,
    private val length: Duration,
) {
    /** [due] is counted from the beginning of the film and on through every round. */
    inner class Picture(private val index: Int, val due: Duration) {
        fun show() = decoder.releaseOutputBuffer(index, true)
    }

    private val info = MediaCodec.BufferInfo()

    /** What the rounds so far add to the times in the file. */
    private var rounds = Duration.ZERO
    private var emptyHanded = 0

    /** The next decoded picture, or null if there is none yet. */
    fun next(): Picture? {
        feed()
        val index = decoder.dequeueOutputBuffer(info, DecoderWait.inWholeMicroseconds)
        if (index < 0) {
            check(++emptyHanded < PatienceTurns) { "The decoder gives no pictures" }
            return null
        }
        emptyHanded = 0
        return Picture(index, info.presentationTimeUs.microseconds)
    }

    private fun feed() {
        while (true) {
            val index = decoder.dequeueInputBuffer(0)
            if (index < 0) return
            if (source.sampleTime < 0) {
                source.seekTo(loopFrom.inWholeMicroseconds, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                rounds += length - loopFrom
            }
            val size = source.readSampleData(requireNotNull(decoder.getInputBuffer(index)), 0)
            decoder.queueInputBuffer(index, 0, size, source.sampleTime + rounds.inWholeMicroseconds, 0)
            source.advance()
        }
    }
}

private suspend fun nextRefresh(): Duration = withInfiniteAnimationFrameNanos { it.nanoseconds }

private val DecoderWait = 10.milliseconds
private const val PatienceTurns = 300

/** A picture is due exactly at a refresh of most screens. Less than half of the shortest refresh keeps it from slipping to the next one. */
private val RefreshSlack = 3.milliseconds
