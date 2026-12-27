package de.nicolasmahn.momentum.persistence

import android.content.Context
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import de.nicolasmahn.momentum.domain.settings.canCreateActivity
import de.nicolasmahn.momentum.domain.settings.canCreateSubstances
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility

/** Local to this installation. Restoring even one configured view also ends first start. */
internal class FirstStartLocal(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("momentum_first_start", Context.MODE_PRIVATE)

    fun waitsFor(state: AppState, visibility: FeatureVisibilitySettings, workout: WorkoutReminderSettings): Boolean {
        if (preferences.getBoolean("answered", false)) return false
        if (visibility == NewInstallationVisibility && state.isUntouched(workout)) {
            preferences.edit().putBoolean("notifications_to_ask", true).apply()
            return true
        }
        answer()
        return false
    }

    fun answer() {
        preferences.edit().putBoolean("answered", true).apply()
    }

    /**
     * Whether Home still has to ask for notifications. Only a first start sets it, and it
     * outlives that: a restored backup or a closed app must not skip the question.
     */
    val asksForNotifications: Boolean get() = preferences.getBoolean("notifications_to_ask", false)

    fun answerNotifications() {
        preferences.edit().putBoolean("notifications_to_ask", false).apply()
    }
}

/** Nothing made and nothing recorded: what a new installation holds. */
internal fun AppState.isUntouched(workout: WorkoutReminderSettings = WorkoutReminderSettings()): Boolean =
    checklists.isEmpty() && measurements.isEmpty() && questions.isEmpty() && time.isEmpty() &&
        NewInstallationVisibility.canCreateActivity(activity, workout) &&
        NewInstallationVisibility.canCreateSubstances(substances) && !hasRecords

/** Whether anything at all has been recorded, of any view. */
internal val AppState.hasRecords: Boolean
    get() = measurementLogs.isNotEmpty() || sessions.isNotEmpty() || activityEntries.isNotEmpty() || checklistDays.isNotEmpty() ||
        questionEntries.isNotEmpty() || timeLogs.isNotEmpty() || substanceLogs.isNotEmpty() || substanceNoneDays.isNotEmpty()
