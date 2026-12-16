package de.nicolasmahn.momentum.feature.logactivity.route

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RouteRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val started = 1_763_366_400_000L

    /**
     * The file is written when a point is kept, and someone who stands, or runs without GPS,
     * keeps none: the clock still ran, and a recording read back after the app was stopped says so.
     */
    @Test
    fun aRecordingReadBackKeepsTheTimeItRanWithoutAKeptPoint() {
        val file = File(folder.root, "route-recording.json")
        val recorder = RouteRecorder(file)
        assertTrue(recorder.start("cycling", nowMillis = started, delayMillis = 0))
        recorder.stillRunning(started + 180_000)

        val back = requireNotNull(RouteRecorder(file).recording.value)
        assertTrue(back.paused)
        assertEquals(180, back.runSeconds(started + 600_000))
    }
}
