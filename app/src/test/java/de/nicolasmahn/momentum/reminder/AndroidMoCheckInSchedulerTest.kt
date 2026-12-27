package de.nicolasmahn.momentum.reminder

import de.nicolasmahn.momentum.domain.reminder.MoCheckInSettings
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidMoCheckInSchedulerTest {
    private val now = ZonedDateTime.parse("2026-09-16T17:30:00+02:00[Europe/Berlin]")

    @Test
    fun disabledCheckInCancelsItsAlarm() {
        val gateway = FakeAlarmGateway()

        assertEquals(
            true,
            AndroidMoCheckInScheduler(gateway) { now }.replace(MoCheckInSettings(enabled = false)),
        )
        assertEquals(1, gateway.cancelCalls)
        assertEquals(emptyList<Long>(), gateway.triggers)
    }

    @Test
    fun enabledCheckInSchedulesTheNextNudgeWithItsMoment() {
        val gateway = FakeAlarmGateway()
        assertEquals(true, AndroidMoCheckInScheduler(gateway) { now }.replace(MoCheckInSettings()))
        assertEquals(listOf(millis("2026-09-16T18:00:00+02:00[Europe/Berlin]")), gateway.triggers)
        assertEquals(listOf(LocalDateTime.parse("2026-09-16T18:00")), gateway.nudges)
    }

    @Test
    fun theArchivedChosenTimeDoesNotAddANudgeAndTheScheduleMovesToTomorrow() {
        val chosen = MoCheckInSettings(fixedTime = ReminderTime(17, 45))

        val before = FakeAlarmGateway()
        AndroidMoCheckInScheduler(before) { now }.replace(chosen)
        assertEquals(listOf(millis("2026-09-16T18:00:00+02:00[Europe/Berlin]")), before.triggers)

        val night = FakeAlarmGateway()
        AndroidMoCheckInScheduler(night) { now.withHour(21) }.replace(MoCheckInSettings())
        assertEquals(listOf(millis("2026-09-17T12:00:00+02:00[Europe/Berlin]")), night.triggers)
    }

    @Test
    fun aNudgeThatJustFiredIsNotScheduledAgain() {
        val gateway = FakeAlarmGateway()
        val firedEarly = ZonedDateTime.parse("2026-09-16T19:59:58+02:00[Europe/Berlin]")

        AndroidMoCheckInScheduler(gateway) { firedEarly }.replace(
            settings = MoCheckInSettings(),
            firedNudge = LocalDateTime.parse("2026-09-16T20:00"),
        )

        assertEquals(listOf(millis("2026-09-16T21:00:00+02:00[Europe/Berlin]")), gateway.triggers)
    }

    @Test
    fun moCheckInSharesNoAlarmOrNotificationIdentityWithAnotherReminder() {
        val requestCodes = listOf(WorkoutReminderRequestCode, ChecklistReminderRequestCode)
        val notificationIds = listOf(
            WorkoutReminderNotification.WorkoutNotificationId,
            SubstanceCheckInNotification.NotificationId,
            ChecklistReminderRequestCode,
        )

        assertEquals(false, MoCheckInRequestCode in requestCodes)
        assertEquals(false, MoCheckInNotification.MoCheckInNotificationId in notificationIds)
    }

    @Test
    fun alarmWriteFailureIsObservable() {
        val gateway = FakeAlarmGateway(failWrite = true)

        assertEquals(false, AndroidMoCheckInScheduler(gateway) { now }.replace(MoCheckInSettings()))
    }

    private fun millis(zonedDateTime: String): Long =
        ZonedDateTime.parse(zonedDateTime).toInstant().toEpochMilli()

    private class FakeAlarmGateway(
        private val failWrite: Boolean = false,
    ) : MoCheckInAlarmGateway {
        override fun overdue(now: ZonedDateTime): Instant? = null

        var cancelCalls = 0
        val triggers = mutableListOf<Long>()
        val nudges = mutableListOf<LocalDateTime>()


        override fun cancel() {
            cancelCalls += 1
        }

        override fun setAlarm(triggerAtMillis: Long, nudge: LocalDateTime) {
            if (failWrite) error("AlarmManager rejected the alarm")
            triggers += triggerAtMillis
            nudges += nudge
        }
    }
}
