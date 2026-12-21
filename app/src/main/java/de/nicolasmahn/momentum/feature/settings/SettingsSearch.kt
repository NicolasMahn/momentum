package de.nicolasmahn.momentum.feature.settings

import android.content.res.Resources
import androidx.annotation.StringRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText

/** Only an opening position. Once there, the editor owns its current tab, scroll and draft. */
internal data class SettingsStart(
    val tab: ChecklistPage? = null,
    val level: ActivitiesLevel = ActivitiesLevel.List,
    val field: UiText? = null,
)

internal data class SettingsMatch(
    val score: Int,
    val detail: UiText?,
    val start: SettingsStart,
)

internal class SettingsSearch(text: String, private val resources: Resources) {
    private val query = SettingsQuery(text)
    private val labels = mutableMapOf<UiText, String>()

    fun find(@StringRes title: Int, section: SettingsSection?): SettingsMatch? =
        match(listOf(uiText(title)), section)

    /** A tracker appears once, unless the same setting exists on several sports or routine days. */
    fun views(title: UiText, kind: UiText?, sections: List<SettingsSection>): List<SettingsMatch> {
        val common = listOfNotNull(title, kind)
        val matches = buildList {
            match(common, null)?.let(::add)
            sections.mapNotNullTo(this) { match(common, it) }
        }
        val best = matches.maxOfOrNull { it.score } ?: return emptyList()
        return matches.filter { it.score == best }.distinctBy { it.start.level }
    }

    /** "Add timer" can use the parent label. "Add" alone should only show the parent. */
    fun childScore(@StringRes parent: Int, title: UiText, description: UiText?): Int? {
        val fields = listOfNotNull(uiText(parent), title, description)
        val hit = query.match(fields.map(::searchText)) ?: return null
        if (hit.field == 0) return null
        return rank(hit)
    }

    private fun match(common: List<UiText>, section: SettingsSection?): SettingsMatch? {
        val path = section?.path.orEmpty()
        val fields = common + path + section?.fields.orEmpty()
        val hit = query.match(fields.map(::searchText)) ?: return null
        // A sport's name alone opens the sport, without listing each day of its routine.
        if (path.isNotEmpty() && hit.field < common.size + path.lastIndex) return null
        val label = fields[hit.field]
        val detail = when {
            hit.field == 0 -> null
            // Only the Backups page reads the folder. Reveal Tidy up if it exists,
            // but show the backup status here until we know there's something to remove.
            label is UiText.Resource && label.id == R.string.settings_backup_tidy -> null
            path.isEmpty() -> label
            hit.field < common.size + path.size -> path.joinedBy(" · ")
            else -> (path + label).joinedBy(" · ")
        }
        val start = if (section == null || hit.field < common.size) SettingsStart()
            else SettingsStart(section.tab, section.level, label)
        return SettingsMatch(rank(hit), detail, start)
    }

    // Only top-level titles win ties. Keep the usual order for other equally strong matches,
    // so "icons" lists the editable icons before the icon library's licence.
    private fun rank(hit: SettingsQuery.Match) = hit.score * 2 + if (hit.field == 0) 1 else 0

    private fun searchText(label: UiText): String = labels.getOrPut(label) {
        val text = label.resolve(resources)
        val alias = (label as? UiText.Resource)?.id?.let(::searchTerms)
        if (alias == null) text else "$text ${resources.getString(alias)}"
    }
}

/** Alternative words point at the actual control. They are never used as result captions. */
@StringRes
private fun searchTerms(@StringRes label: Int): Int? = when (label) {
    R.string.checklist_editor_hue, R.string.checklist_editor_hues_more -> R.string.settings_terms_colour
    R.string.checklist_editor_icon, R.string.checklist_editor_icons_more -> R.string.settings_terms_icon
    R.string.checklist_editor_tab_look -> R.string.settings_terms_look
    R.string.checklist_editor_name -> R.string.settings_terms_name
    R.string.checklist_editor_motif -> R.string.settings_terms_motif
    R.string.checklist_editor_rewards -> R.string.settings_terms_streak
    R.string.checklist_editor_max_passes -> R.string.settings_terms_tokens
    R.string.checklist_editor_due -> R.string.settings_terms_schedule
    R.string.checklist_editor_time -> R.string.settings_terms_time
    R.string.settings_show_feature_on_home -> R.string.settings_terms_visibility
    R.string.settings_new -> R.string.settings_terms_new
    R.string.settings_reminders_title, R.string.checklist_editor_tab_reminders,
    R.string.settings_reminder_workout -> R.string.settings_terms_reminders
    R.string.settings_precise_timing -> R.string.settings_terms_alarms
    R.string.settings_sleep_wake -> R.string.settings_terms_wake
    R.string.settings_holidays_title -> R.string.settings_terms_holiday
    R.string.settings_sick_title -> R.string.settings_terms_sick
    R.string.settings_backups_title -> R.string.settings_terms_backup
    R.string.settings_backup_restore -> R.string.settings_terms_restore
    R.string.settings_language_title -> R.string.settings_terms_language
    R.string.activity_settings_route -> R.string.settings_terms_gps
    R.string.activity_settings_logs_duration -> R.string.settings_terms_duration
    R.string.activity_settings_distance_km -> R.string.settings_terms_km
    R.string.activity_settings_distance_mi -> R.string.settings_terms_miles
    R.string.activity_settings_weight_lb -> R.string.settings_terms_pounds
    R.string.activity_settings_weight_kg -> R.string.settings_terms_kilograms
    R.string.time_settings_goal -> R.string.settings_terms_weekly_goal
    R.string.substance_weekly_goals -> R.string.settings_terms_abstinence
    R.string.measurement_settings_trend -> R.string.settings_terms_trend
    else -> null
}
