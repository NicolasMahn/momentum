package de.nicolasmahn.momentum.feature.mo

import android.animation.ValueAnimator
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.mo.MoLevel
import de.nicolasmahn.momentum.domain.mo.MoLevelArrival
import java.nio.ByteBuffer
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class MoFilmTest {
    @get:Rule
    val compose = createComposeRule()

    private var shared = 0
    private var done = 0

    @After
    fun animationsAsBefore() = durationScale(1f)

    @Test
    fun sevenDaysAreFilmedAndEveryOtherLevelIsDrawn() {
        assertEquals(listOf(7), MoLevel.entries.filter { it.film != null }.map { it.days })
    }

    @Test
    fun withoutAnimationsTheStillStandsThereAtOnce() {
        durationScale(0f)
        show(MoLevel.Spark)

        picture("mo_film_still").assertIsDisplayed()
    }

    /** Or the medal would wait for good for a leap that nobody plays, as after animations were turned off in the middle of it. */
    @Test
    fun withoutAnimationsHeHasLandedAtOnce() {
        durationScale(0f)
        var landed by mutableStateOf(false)
        compose.setContent { WorkoutTrackerTheme { MoFilmed(checkNotNull(MoLevel.Spark.film), landed, onLanded = { landed = true }) } }

        compose.runOnIdle { assertTrue(landed) }
    }

    /** A test has neither a graphics chip nor a decoder, so it is a phone that cannot play the film. */
    @Test
    fun aPhoneThatCannotPlayItShowsTheStillInstead() {
        compose.mainClock.autoAdvance = false
        show(MoLevel.Spark)
        compose.mainClock.advanceTimeByFrame()
        picture("mo_film_waits").assertIsDisplayed()

        compose.mainClock.advanceTimeBy(4_000)

        picture("mo_film_still").assertIsDisplayed()
    }

    @Test
    fun theButtonsWorkBeforeTheFilmHasBegun() {
        compose.mainClock.autoAdvance = false
        show(MoLevel.Spark)
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithTag("mo_level_share").performClick()
        compose.onNodeWithTag("mo_level_continue").performClick()

        assertEquals(1, shared)
        assertEquals(1, done)
    }

    @Test
    fun aDrawnLevelHasNoFilm() {
        show(MoLevel.Ember)

        picture("mo_film_still").assertDoesNotExist()
        picture("mo_film_waits").assertDoesNotExist()
    }

    /**
     * What the player takes for granted: a picture that needs none before it where the loop starts, or the seam shows; pictures
     * in the order they are seen; and nothing to hear.
     */
    @Test
    fun everyFilmCanGoRoundWithoutASeam() {
        val films = MoLevel.entries.mapNotNull { it.film }
        assertTrue(films.isNotEmpty())
        for (film in films) {
            val bytes = ApplicationProvider.getApplicationContext<Context>().resources.openRawResource(film.file).use { it.readBytes() }
            val track = ByteBuffer.wrap(bytes).box("moov").boxes().filter { it.first == "trak" }.single().second
            val media = track.box("mdia")
            assertEquals("vide", media.box("hdlr").let { it.position(it.position() + 8); it.word() })

            val table = media.box("minf").box("stbl")
            assertFalse("Its pictures are not in the order they are seen", table.boxes().any { it.first == "ctts" })
            val aSecond = media.box("mdhd").apply { position(position() + 12) }.getInt()
            val (runs, count, step) = table.box("stts").apply { position(position() + 4) }.let { Triple(it.getInt(), it.getInt(), it.getInt()) }
            assertEquals("Its pictures do not follow each other evenly", 1, runs)
            val alone = table.box("stss").apply { position(position() + 4) }.let { box -> List(box.getInt()) { (box.getInt() - 1) * step } }

            assertTrue("No picture stands alone where the loop starts", (film.loopFrom.toDouble(DurationUnit.SECONDS) * aSecond).toInt() in alone)
            assertTrue("It ends before its loop", (count * step).toDouble() / aSecond > (film.loopFrom + 1.seconds).toDouble(DurationUnit.SECONDS))
        }
    }

    private fun show(level: MoLevel) {
        val day = LocalDate.parse("2026-11-12")
        compose.setContent {
            WorkoutTrackerTheme {
                MoLevelTakeover(MoLevelArrival(level, day, day.minusDays(level.days - 1L)), level.days, onShare = { shared++ }, onDone = { done++ })
            }
        }
    }

    // The stage is one button that swallows every touch, so what stands on it is found in the unmerged tree only.
    private fun picture(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun durationScale(value: Float) {
        ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType).invoke(null, value)
    }

    /** The boxes an MP4 file, or one of its boxes, is made of: a length, a name of four letters and what is in it. */
    private fun ByteBuffer.boxes(): List<Pair<String, ByteBuffer>> = duplicate().let { rest ->
        buildList {
            while (rest.remaining() >= 8) {
                val end = rest.position() + rest.getInt()
                add(rest.word() to rest.duplicate().apply { limit(end) })
                rest.position(end)
            }
        }
    }

    private fun ByteBuffer.box(name: String): ByteBuffer = boxes().first { it.first == name }.second

    private fun ByteBuffer.word(): String = String(ByteArray(4) { get() }, Charsets.US_ASCII)
}
