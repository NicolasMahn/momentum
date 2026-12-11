package de.nicolasmahn.momentum.persistence.backup

import android.content.SharedPreferences
import de.nicolasmahn.momentum.domain.AppState

/** The folder grant belongs to this phone, so its setup prompts stay here too. */
internal class BackupPrompts(private val preferences: SharedPreferences) {
    data class Prompt(val recordedDays: Set<String>, val last: Boolean)

    fun due(state: AppState, todayKey: String): Prompt? {
        if (preferences.getBoolean(Finished, false)) return null
        val seen = preferences.getStringSet(Seen, null)

        // Count facts across views once per habit date. A streak can include protected days.
        val days = buildSet<String> {
            state.measurementLogs.mapTo(this) { it.dateKey }
            state.sessions.mapTo(this) { it.dateKey }
            state.activityEntries.mapTo(this) { it.dateKey }
            state.checklistDays.mapTo(this) { it.dateKey }
            state.questionEntries.mapTo(this) { it.dateKey }
            state.timeLogs.mapTo(this) { it.dateKey }
            state.substanceLogs.mapTo(this) { it.dateKey }
            state.substanceNoneDays.mapTo(this) { it.dateKey }
        }.filterTo(mutableSetOf()) { it <= todayKey }

        // Deleting an earlier record must not move the next offer further away.
        val due = if (seen == null) days.size >= 3 else days.count { it !in seen } >= 7
        return if (due) Prompt(days, last = seen != null) else null
    }

    fun answer(prompt: Prompt) {
        if (prompt.last) finish()
        else preferences.edit().putStringSet(Seen, prompt.recordedDays).apply()
    }

    fun finish() {
        preferences.edit().remove(Seen).putBoolean(Finished, true).apply()
    }

    private companion object {
        const val Seen = "backup_prompt_recorded_dates"
        const val Finished = "backup_prompts_finished"
    }
}
