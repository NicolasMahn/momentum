package de.nicolasmahn.momentum.persistence.backup

import android.content.SharedPreferences
import de.nicolasmahn.momentum.domain.AppState

/** The folder grant belongs to this phone, so its setup prompts stay here too. */
internal class BackupPrompts(private val preferences: SharedPreferences) {
    data class Prompt(val recordedDays: Int, val last: Boolean)

    fun due(state: AppState, todayKey: String): Prompt? {
        val answeredAt = preferences.getInt(AnsweredAt, 0)
        if (answeredAt == Finished) return null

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
        }.count { it <= todayKey }

        val threshold = if (answeredAt == 0) 3 else answeredAt + 7
        return if (days >= threshold) Prompt(days, last = answeredAt != 0) else null
    }

    fun answer(prompt: Prompt) {
        preferences.edit().putInt(AnsweredAt, if (prompt.last) Finished else prompt.recordedDays).apply()
    }

    private companion object {
        const val AnsweredAt = "backup_prompt_answered_at_days"
        const val Finished = -1
    }
}
