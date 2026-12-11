package de.nicolasmahn.momentum.persistence.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.measurement.MeasurementLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.time.TimeLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class BackupPromptsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun prompts() = BackupPrompts(context.getSharedPreferences("test_backup", Context.MODE_PRIVATE))

    @Test
    fun firstOfferCountsDistinctRecordedDatesThroughTodayAcrossViews() {
        val records = AppState(
            measurementLogs = listOf(MeasurementLog("weight", "2026-12-01", 1, 80.0)),
            timeLogs = listOf(TimeLog("reading", "2026-12-01", 2, 30), TimeLog("reading", "2026-12-02", 3, 5)),
            substanceNoneDays = listOf(SubstanceNoneDay("2026-12-03", 4)),
        )
        assertNull(prompts().due(records, "2026-12-02"))
        assertEquals(BackupPrompts.Prompt(3, last = false), prompts().due(records, "2026-12-03"))
    }

    @Test
    fun answeringLateStillLeavesSevenMoreRecordedDaysAndOnlyOneMoreOfferAcrossRestarts() {
        fun due(days: Int) = prompts().due(
            AppState(timeLogs = List(days) { TimeLog("timer", LocalDate.of(2026, 12, 1).plusDays(it.toLong()).toString(), 1, 15) }),
            todayKey = "2026-12-31",
        )

        prompts().answer(requireNotNull(due(5)))
        assertNull(due(11))
        val last = requireNotNull(due(12))
        assertEquals(BackupPrompts.Prompt(12, last = true), last)
        prompts().answer(last)
        assertNull(due(31))
    }
}
