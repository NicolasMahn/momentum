package de.nicolasmahn.momentum.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

internal fun canScheduleExactReminders(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/**
 * Rings on time where the phone allows exact alarms. Elsewhere Android picks the moment, usually
 * within the hour, which is worth more than no reminder and needs no permission.
 */
internal fun AlarmManager.setReminder(context: Context, atMillis: Long, operation: PendingIntent) {
    if (canScheduleExactReminders(context)) setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
    else setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
}

internal fun exactAlarmAccessIntent(context: Context): Intent =
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:${context.packageName}")
    }
