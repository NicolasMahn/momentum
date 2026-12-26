package de.nicolasmahn.momentum.feature.settings

import androidx.annotation.StringRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.AppLanguage
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.isSchedule
import de.nicolasmahn.momentum.domain.checklist.liveCheckpoints
import de.nicolasmahn.momentum.domain.checklist.liveItems
import de.nicolasmahn.momentum.domain.holiday.DayOff
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.feature.substances.label
import de.nicolasmahn.momentum.feature.substances.nameRes
import java.time.LocalDate

/** Labels of controls that can be reached together, plus the names currently in their editor. */
internal class SettingsSection(
    val tab: ChecklistPage?,
    @StringRes vararg labels: Int,
    names: List<UiText> = emptyList(),
    val level: ActivitiesLevel = ActivitiesLevel.List,
    val path: List<UiText> = emptyList(),
) {
    val fields = labels.map { uiText(it) } + names
}

internal fun homeVisibility(label: String) = SettingsSection(
    null, names = listOf(uiText(R.string.settings_show_feature_on_home, label)),
)

private val Delete = SettingsSection(null, R.string.checklist_editor_delete)

private fun look(icon: ViewIcon, hue: ViewHue, motif: Boolean = false) = SettingsSection(
    ChecklistPage.Look, R.string.checklist_editor_tab_look, R.string.checklist_editor_name,
    R.string.checklist_editor_icon, R.string.checklist_editor_hue,
    R.string.checklist_editor_icons_more, R.string.checklist_editor_hues_more,
    // Index the actual choices. Looking for “green” should not match every palette.
    names = listOfNotNull(
        uiText(R.string.checklist_editor_motif).takeIf { motif },
        uiText(icon.labelRes), uiText(hue.labelRes),
    ),
)

private fun reminders(names: List<UiText> = emptyList()) = SettingsSection(
    ChecklistPage.Reminders, R.string.checklist_editor_tab_reminders, R.string.checklist_settings_reminder,
    R.string.checklist_editor_time, R.string.checklist_editor_time_fixed, R.string.checklist_editor_time_after_wake,
    R.string.checklist_editor_time_before_sleep, R.string.settings_send_test,
    names = names,
)

private fun streak(@StringRes vararg options: Int, names: List<UiText> = emptyList()) = SettingsSection(
    ChecklistPage.Streak, R.string.checklist_editor_rewards, R.string.checklist_settings_rewards,
    R.string.checklist_editor_max_passes, R.string.checklist_editor_away,
    R.string.checklist_editor_away_due, R.string.checklist_editor_away_excused, *options,
    names = names,
)

internal fun ChecklistConfiguration.settingsSections(today: LocalDate): List<SettingsSection> {
    val items = liveItems(today).map { UiText.Verbatim(it.label) }
    val checkpoints = liveCheckpoints(today).mapNotNull { it.label?.let(UiText::Verbatim) }
    val rhythm = if (isSchedule(today)) {
        listOf(uiText(R.string.checklist_editor_add_checkpoint), uiText(R.string.checklist_editor_checkpoint_unnamed))
    } else {
        listOf(uiText(R.string.checklist_editor_rhythm_daily), uiText(R.string.checklist_editor_rhythm_weekly))
    }
    val advanced = if (itemsThatCanLogOnlyMisses(today).isEmpty()) emptyList() else listOf(
        uiText(R.string.checklist_editor_advanced), uiText(R.string.checklist_editor_exceptions_only),
    )
    return listOf(
        look(icon, hue, motif = true),
        SettingsSection(
            ChecklistPage.Items, R.string.checklist_editor_items, R.string.checklist_editor_item_name, R.string.checklist_editor_add_item,
            R.string.checklist_editor_about_today, R.string.checklist_editor_about_yesterday,
            R.string.checklist_editor_due, R.string.checklist_editor_due_as_checklist, R.string.checklist_editor_every_day,
            R.string.checklist_editor_some_days, R.string.checklist_editor_times_a_week,
            R.string.checklist_editor_all_year, R.string.checklist_editor_some_months,
            names = rhythm + items + checkpoints,
        ),
        reminders(checkpoints),
        streak(
            R.string.checklist_editor_every_kept_days, R.string.checklist_editor_away_lower,
            R.string.checklist_editor_away_times, names = advanced + items,
        ),
        Delete,
    )
}

internal fun MeasurementConfiguration.settingsSections() = listOf(
    look(icon, hue),
    SettingsSection(
        ChecklistPage.Items, R.string.measurement_settings_unit_part, R.string.measurement_settings_unit,
        R.string.measurement_settings_no_unit, R.string.measurement_settings_choose_unit, R.string.measurement_settings_trend,
        names = (SuggestedMeasurementUnits + unit).filter { it.isNotBlank() }.map { UiText.Verbatim(it) },
    ),
    reminders(),
    streak(R.string.view_settings_away_optional, R.string.checklist_editor_every_kept_days),
    Delete,
)

internal fun QuestionsConfiguration.settingsSections() = listOf(
    look(icon, hue),
    SettingsSection(
        ChecklistPage.Items, R.string.questions_settings_questions, R.string.questions_settings_about,
        R.string.questions_settings_about_today, R.string.questions_settings_about_yesterday,
        R.string.questions_settings_question, R.string.questions_settings_answer, R.string.questions_settings_add_question,
        R.string.questions_settings_add_answer, R.string.questions_settings_colors, R.string.questions_settings_help,
        names = questions.flatMap { question ->
            listOfNotNull(UiText.Verbatim(question.text), question.help?.let(UiText::Verbatim)) +
                question.answers.map { UiText.Verbatim(it.label) }
        },
    ),
    reminders(),
    streak(R.string.view_settings_away_optional, R.string.checklist_editor_every_kept_days),
    Delete,
)

internal fun TimeConfiguration.settingsSections() = listOf(
    look(icon, hue, motif = true),
    SettingsSection(ChecklistPage.Items, R.string.time_settings_goal_part, R.string.time_settings_goal),
    reminders(),
    streak(
        R.string.settings_steps, R.string.settings_add_step, R.string.time_settings_step_goal,
        R.string.time_settings_step_of_goal, R.string.time_settings_step_tokens_at_goal, R.string.time_settings_token_cover,
    ),
    Delete,
)

internal fun activitySections(activity: ActivityConfiguration?, gps: Boolean): List<SettingsSection> = buildList {
    if (activity != null) {
        add(look(activity.icon, activity.hue))
        add(SettingsSection(
            ChecklistPage.Items, R.string.activity_settings_activities_part, R.string.activity_settings_new_activity,
            R.string.activity_settings_duration_default, R.string.activity_settings_units, R.string.activity_settings_distance_unit,
            R.string.activity_settings_distance_km, R.string.activity_settings_distance_mi, R.string.activity_settings_weight_unit,
            R.string.activity_settings_weight_kg, R.string.activity_settings_weight_lb,
        ))
        for (sport in activity.retainedActivities) {
            val name = UiText.Verbatim(sport.label)
            val routine = sport.routine?.takeIf { it.isOffered }
            add(SettingsSection(
                ChecklistPage.Items, R.string.activity_name_label, R.string.activity_settings_logs_duration, R.string.checklist_editor_icon,
                R.string.activity_settings_routine,
                names = buildList {
                    if (gps) add(uiText(R.string.activity_settings_route))
                    if (routine == null) add(uiText(R.string.activity_settings_add_routine))
                    else {
                        add(uiText(R.string.activity_settings_add_day))
                        add(uiText(R.string.activity_settings_remove_routine))
                    }
                },
                level = ActivitiesLevel.Activity(sport.id),
                path = listOf(name),
            ))
            for (day in routine?.retainedDays.orEmpty()) {
                add(SettingsSection(
                    ChecklistPage.Items, R.string.activity_settings_day_name, R.string.activity_settings_exercise_name,
                    R.string.activity_settings_add_exercise, R.string.activity_settings_target, R.string.activity_settings_sets,
                    R.string.activity_settings_reps_from, R.string.activity_settings_reps_to, R.string.activity_settings_with_weight,
                    R.string.activity_settings_start_weight, R.string.activity_settings_start_reps,
                    names = day.retainedExercises.map { UiText.Verbatim(it.label) },
                    level = ActivitiesLevel.Day(sport.id, day.id),
                    path = listOf(name, UiText.Verbatim(day.label)),
                ))
            }
        }
    }
    // On a tie, “Days a week” opens Week before “Days a week on holiday” on Streak.
    add(SettingsSection(
        ChecklistPage.Reminders, R.string.settings_reminder_workout, R.string.settings_send_test,
        names = if (activity == null) emptyList() else listOf(
            uiText(R.string.activity_settings_week_part), uiText(R.string.activity_settings_days_a_week),
            uiText(R.string.activity_settings_planned), uiText(R.string.activity_settings_any_activity),
        ),
    ))
    if (activity != null) add(streak(
        R.string.settings_steps, R.string.settings_add_step, R.string.activity_settings_step_days, R.string.activity_settings_step_tokens_at_days,
        R.string.activity_settings_away_days, R.string.activity_settings_away_lower,
    ))
}

internal fun SubstanceSettings.settingsSections(recorded: Set<String>, today: LocalDate) = listOf(
    look(icon, hue, motif = true),
    SettingsSection(
        ChecklistPage.Items, R.string.feature_substances, R.string.substance_settings_new, R.string.substance_settings_unit,
        names = (offeredKinds(recorded) + own).map { it.label() } + SubstanceAmountUnit.entries.map { uiText(it.nameRes) },
    ),
    reminders(listOf(uiText(R.string.substance_settings_check_in))),
    streak(
        R.string.substance_weekly_goals, R.string.substance_days_per_week, R.string.substance_fixed_days,
        R.string.substance_clear_goal, R.string.substance_just_tracking, R.string.substance_reward_options,
        R.string.checklist_editor_every_kept_days,
        names = buildList {
            val goal = goalOn(today)
            if (tracked.isNotEmpty() || goal != null) add(uiText(streakSwitchLabel))
            if (goal == SubstanceGoal.StayingAway) add(uiText(R.string.substance_settings_only_uses))
            trackedSubstances.mapTo(this) { it.label() }
        },
    ),
)

internal fun daysOffSection(kind: DayOff, schedule: HolidaySchedule, today: LocalDate): SettingsSection {
    val words = kind.words
    return SettingsSection(
        null, words.add,
        names = shownRanges(kind, schedule, today).map { uiText(words.remove, it.label()) },
    )
}

internal fun reminderSection(notificationsAllowed: Boolean, exactAlarmAllowed: Boolean) = SettingsSection(
    null, R.string.settings_reminder_mo, R.string.settings_send_test,
    names = listOfNotNull(
        uiText(R.string.settings_allow_notifications).takeUnless { notificationsAllowed },
        uiText(R.string.settings_precise_timing).takeUnless { exactAlarmAllowed },
    ),
)
internal val SleepSettingsSection = SettingsSection(
    null, R.string.settings_sleep_wake, R.string.settings_sleep_bedtime, R.string.settings_sleep_bedtime_automatic,
    R.string.settings_sleep_bedtime_fixed,
)
internal fun backupSection(configured: Boolean) = if (configured) SettingsSection(
    null, R.string.settings_backup_change_folder, R.string.settings_backup_now,
    R.string.settings_backup_restore, R.string.settings_backup_tidy,
) else SettingsSection(
    null, R.string.settings_backup_choose_folder, R.string.settings_backup_restore,
)
internal val LanguageSettingsSection = SettingsSection(
    null, R.string.settings_language_system,
    names = AppLanguage.entries.mapNotNull { it.ownName?.let(UiText::Verbatim) },
)
