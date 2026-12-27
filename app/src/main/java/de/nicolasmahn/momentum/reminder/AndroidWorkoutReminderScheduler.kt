package de.nicolasmahn.momentum.reminder

import android.content.Context
import android.content.Intent
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

internal const val WorkoutReminderRequestCode = 8_101

internal class AndroidWorkoutReminderScheduler(
    private val alarmGateway: WorkoutReminderAlarmGateway,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now(ZoneId.systemDefault()) },
) : WorkoutReminderScheduler {
    constructor(context: Context) : this(AndroidWorkoutReminderAlarmGateway(context))

    override fun replace(
        settings: WorkoutReminderSettings,
        days: Set<DayOfWeek>,
        earliestLocalDate: LocalDate?,
    ): Boolean = runCatching {
        if (!settings.enabled) {
            alarmGateway.cancel()
            return@runCatching
        }

        val currentTime = now()
        val nextAfter = { from: ZonedDateTime ->
            nextReminderOnOrAfterHabitDate(from, earliestLocalDate) { searchFrom ->
                nextWorkoutReminderInstant(
                    now = searchFrom,
                    settings = settings,
                    days = days,
                    earliestLocalDate = earliestLocalDate ?: from.toLocalDate(),
                )
            }
        }
        if (isStillToRing(alarmGateway.overdue(currentTime), currentTime, nextAfter)) return true
        val instant = nextAfter(currentTime) ?: return false
        alarmGateway.setAlarm(instant.toEpochMilli())
    }.isSuccess
}

internal interface WorkoutReminderAlarmGateway {
    fun cancel()

    fun setAlarm(triggerAtMillis: Long)

    /** The time the alarm is set for, once that has come by [now]. */
    fun overdue(now: ZonedDateTime): Instant?
}

private class AndroidWorkoutReminderAlarmGateway(
    context: Context,
) : WorkoutReminderAlarmGateway {
    private val alarm = ReminderAlarm(context, WorkoutAlarmKey, WorkoutReminderRequestCode, Intent(context, WorkoutReminderReceiver::class.java))

    override fun cancel() = alarm.cancel()

    override fun setAlarm(triggerAtMillis: Long) = alarm.set(triggerAtMillis)

    override fun overdue(now: ZonedDateTime): Instant? = alarm.overdue(now)
}
