package de.nicolasmahn.momentum.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/** How long an alarm past its time is left to ring: Android delivers an inexact alarm within the hour, unless the phone saves battery. */
private val LongestWait: Duration = Duration.ofHours(1)

internal const val WorkoutAlarmKey = "workout"
internal const val MoCheckInAlarmKey = "mo_check_in"
internal const val SubstanceCheckInAlarmKey = "substance_check_in"

/** A view's alarm, by its slot's key ([slotKey]). */
internal fun slotAlarmKey(slotKey: String) = "slot/$slotKey"

/**
 * Every reminder's alarm. It rings on time where the phone allows exact alarms. Elsewhere Android
 * picks the moment, which needs no permission.
 *
 * Every opening of the app sets the alarms again, and one that is past its time and still to ring
 * would be replaced by the next day's. So the time each is set for is kept here, and
 * [isStillToRing] leaves such an alarm alone. An alarm that rang is set for its next time at once,
 * which ends its wait. It is runtime bookkeeping, never a record, and stays out of the backup.
 */
internal class ReminderAlarms(context: Context) {
    private val applicationContext = context.applicationContext
    private val alarmManager = applicationContext.getSystemService(AlarmManager::class.java)
    private val setFor = applicationContext.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)

    fun set(key: String, atMillis: Long, operation: PendingIntent) {
        if (canScheduleExactReminders(applicationContext)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
        setFor.edit().putLong(key, atMillis).apply()
    }

    fun cancel(key: String, operation: PendingIntent) {
        alarmManager.cancel(operation)
        setFor.edit().remove(key).apply()
    }

    /** The phone dropped every alarm, as a restart does, so none is still to ring. */
    fun forgetAll() = setFor.edit().clear().apply()

    /** The time [key]'s alarm is set for, once that has come. */
    fun overdue(key: String, now: ZonedDateTime): Instant? {
        if (!setFor.contains(key)) return null
        val at = Instant.ofEpochMilli(setFor.getLong(key, 0))
        return at.takeIf { it <= now.toInstant() && it > now.toInstant() - LongestWait }
    }
}

/** Whether the alarm set for [overdue] is to be left to ring: [nextAfter] still names that time, as it does unless it rang or the settings changed. */
internal fun isStillToRing(overdue: Instant?, now: ZonedDateTime, nextAfter: (ZonedDateTime) -> Instant?): Boolean =
    overdue != null && nextAfter(overdue.minusMillis(1).atZone(now.zone)) == overdue
