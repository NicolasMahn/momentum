package de.nicolasmahn.momentum.reminder

import de.nicolasmahn.momentum.domain.activity.DefaultActivityWeek
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZonedDateTime

class AndroidWorkoutReminderSchedulerTest {
    private val now = ZonedDateTime.parse("2026-09-16T17:30:00+02:00[Europe/Berlin]")

    @Test
    fun disabledReminderCancelsItsAlarm() {
        val gateway = FakeAlarmGateway()

        assertEquals(
            true,
            AndroidWorkoutReminderScheduler(gateway) { now }
                .replace(WorkoutReminderSettings(enabled = false), DefaultActivityWeek.chosen),
        )
        assertEquals(1, gateway.cancelCalls)
        assertEquals(emptyList<Long>(), gateway.triggers)
    }

    @Test
    fun enabledReminderSchedulesItsFixedTime() {
        val gateway = FakeAlarmGateway()
        assertEquals(
            true,
            AndroidWorkoutReminderScheduler(gateway) { now }
                .replace(WorkoutReminderSettings(enabled = true), DefaultActivityWeek.chosen),
        )
        assertEquals(
            listOf(
                ZonedDateTime.parse("2026-09-16T18:00:00+02:00[Europe/Berlin]")
                    .toInstant()
                    .toEpochMilli(),
            ),
            gateway.triggers,
        )
    }

    /** The alarm lands on the reminder's next day, skipping the days it does not come on. */
    @Test
    fun enabledReminderSchedulesTheNextOfItsDays() {
        val gateway = FakeAlarmGateway()

        assertEquals(
            true,
            AndroidWorkoutReminderScheduler(gateway) { now }
                .replace(WorkoutReminderSettings(enabled = true), setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
        )
        assertEquals(
            listOf(ZonedDateTime.parse("2026-09-19T18:00:00+02:00[Europe/Berlin]").toInstant().toEpochMilli()),
            gateway.triggers,
        )
    }

    @Test
    fun theWorkoutReminderSharesNoIdentityWithAViewsReminder() {
        assertNotEquals(ChecklistReminderRequestCode, WorkoutReminderRequestCode)
        assertNotEquals(ChecklistReminderRequestCode, WorkoutReminderNotification.WorkoutNotificationId)
    }

    @Test
    fun alarmWriteFailureIsObservable() {
        val gateway = FakeAlarmGateway(failWrite = true)

        assertEquals(
            false,
            AndroidWorkoutReminderScheduler(gateway) { now }
                .replace(WorkoutReminderSettings(enabled = true), DefaultActivityWeek.chosen),
        )
        assertEquals(emptyList<Long>(), gateway.triggers)
    }

    private class FakeAlarmGateway(
        private val failWrite: Boolean = false,
    ) : WorkoutReminderAlarmGateway {
        override fun overdue(now: ZonedDateTime): Instant? = null

        var cancelCalls = 0
        val triggers = mutableListOf<Long>()


        override fun cancel() {
            cancelCalls += 1
        }

        override fun setAlarm(triggerAtMillis: Long) {
            if (failWrite) error("AlarmManager rejected the alarm")
            triggers += triggerAtMillis
        }
    }
}
