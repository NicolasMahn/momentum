package de.nicolasmahn.momentum.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.nicolasmahn.momentum.domain.reminder.MoCheckInSettings
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

internal const val MoCheckInRequestCode = 8_601
internal const val MoCheckInNudgeKey = "mo_check_in_nudge"

internal class AndroidMoCheckInScheduler(
    private val alarmGateway: MoCheckInAlarmGateway,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now(ZoneId.systemDefault()) },
) : MoCheckInScheduler {
    constructor(context: Context) : this(AndroidMoCheckInAlarmGateway(context))

    override fun replace(
        settings: MoCheckInSettings,
        firedNudge: LocalDateTime?,
    ): Boolean = runCatching {
        if (!settings.enabled) {
            alarmGateway.cancel()
            return@runCatching
        }

        val currentTime = now()
        val nudgeAfter = { from: ZonedDateTime -> nextMoNudge(now = from, firedNudge = firedNudge) }
        if (isStillToRing(alarmGateway.overdue(currentTime), currentTime) { nudgeAfter(it).atZone(it.zone).toInstant() }) return true
        val nudge = nudgeAfter(currentTime)
        alarmGateway.setAlarm(nudge.atZone(currentTime.zone).toInstant().toEpochMilli(), nudge)
    }.isSuccess
}

internal interface MoCheckInAlarmGateway {
    fun cancel()

    /** [nudge] travels with the alarm, so a late delivery still knows which moment it speaks for. */
    fun setAlarm(triggerAtMillis: Long, nudge: LocalDateTime)

    /** The time the alarm is set for, once that has come by [now]. */
    fun overdue(now: ZonedDateTime): Instant?
}

private class AndroidMoCheckInAlarmGateway(
    context: Context,
) : MoCheckInAlarmGateway {
    private val applicationContext = context.applicationContext
    private val alarms = ReminderAlarms(applicationContext)

    override fun cancel() {
        alarms.cancel(MoCheckInAlarmKey, reminderPendingIntent())
    }

    override fun setAlarm(triggerAtMillis: Long, nudge: LocalDateTime) {
        alarms.set(MoCheckInAlarmKey, triggerAtMillis, reminderPendingIntent(nudge))
    }

    override fun overdue(now: ZonedDateTime): Instant? = alarms.overdue(MoCheckInAlarmKey, now)

    private fun reminderPendingIntent(nudge: LocalDateTime? = null): PendingIntent =
        PendingIntent.getBroadcast(
            applicationContext,
            MoCheckInRequestCode,
            Intent(applicationContext, MoCheckInReceiver::class.java).apply {
                nudge?.let { putExtra(MoCheckInNudgeKey, it.toString()) }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
