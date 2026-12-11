package de.nicolasmahn.momentum.persistence

import android.content.Context
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility

/** Local to this installation. Restoring even one configured view also ends first start. */
internal class FirstStartLocal(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("momentum_first_start", Context.MODE_PRIVATE)

    fun waitsFor(state: AppState, visibility: FeatureVisibilitySettings): Boolean {
        if (preferences.getBoolean("answered", false)) return false
        if (state.isUntouched() && visibility == NewInstallationVisibility) return true
        answer()
        return false
    }

    fun answer() {
        preferences.edit().putBoolean("answered", true).apply()
    }
}

/** Nothing made and nothing recorded: what a new installation holds. */
internal fun AppState.isUntouched(): Boolean =
    checklists.isEmpty() && measurements.isEmpty() && questions.isEmpty() && time.isEmpty() &&
        activity?.activities.isNullOrEmpty() && substances.tracked.isEmpty() && !hasRecords

/** Whether anything at all has been recorded, of any view. */
internal val AppState.hasRecords: Boolean
    get() = measurementLogs.isNotEmpty() || sessions.isNotEmpty() || activityEntries.isNotEmpty() || checklistDays.isNotEmpty() ||
        questionEntries.isNotEmpty() || timeLogs.isNotEmpty() || substanceLogs.isNotEmpty() || substanceNoneDays.isNotEmpty()
