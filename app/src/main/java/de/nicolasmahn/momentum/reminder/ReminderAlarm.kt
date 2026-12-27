package de.nicolasmahn.momentum.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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

private fun Context.alarmTimes() = applicationContext.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)

/**
 * One reminder's alarm, which rings [intent]. It rings on time where the phone allows exact
 * alarms. Elsewhere Android picks the moment, which needs no permission.
 *
 * Every opening of the app sets the alarms again, and one that is past its time and still to ring
 * would be replaced by the next day's. So the time it is set for is kept under [key], and
 * [isStillToRing] leaves such an alarm alone. An alarm that rang is set for its next time at once,
 * which ends its wait. It is runtime bookkeeping, never a record, and stays out of the backup.
 */
internal class ReminderAlarm(context: Context, private val key: String, private val requestCode: Int, private val intent: Intent) {
    private val applicationContext = context.applicationContext
    private val alarmManager = applicationContext.getSystemService(AlarmManager::class.java)
    private val times = applicationContext.alarmTimes()

    fun set(atMillis: Long) {
        val operation = requireNotNull(operation(PendingIntent.FLAG_UPDATE_CURRENT))
        if (canScheduleExactReminders(applicationContext)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
        times.edit().putLong(key, atMillis).apply()
    }

    fun cancel() {
        operation(PendingIntent.FLAG_NO_CREATE)?.let(alarmManager::cancel)
        times.edit().remove(key).apply()
    }

    /** The time it is set for, once that has come. A phone that stopped the app dropped the alarm, and its [operation] with it. */
    fun overdue(now: ZonedDateTime): Instant? {
        if (!times.contains(key) || operation(PendingIntent.FLAG_NO_CREATE) == null) return null
        val at = Instant.ofEpochMilli(times.getLong(key, 0))
        return at.takeIf { it <= now.toInstant() && it > now.toInstant() - LongestWait }
    }

    private fun operation(flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(applicationContext, requestCode, intent, flag or PendingIntent.FLAG_IMMUTABLE)
}

/** After a restart or an update of the app none of its alarms is still to ring. */
internal fun forgetReminderAlarms(context: Context) = context.alarmTimes().edit().clear().apply()

/** Whether the alarm set for [overdue] is to be left to ring: [nextAfter] still names that time, as it does unless it rang or the settings changed. */
internal fun isStillToRing(overdue: Instant?, now: ZonedDateTime, nextAfter: (ZonedDateTime) -> Instant?): Boolean =
    overdue != null && nextAfter(overdue.minusMillis(1).atZone(now.zone)) == overdue
