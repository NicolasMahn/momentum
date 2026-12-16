package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.activity.freshActivityId
import de.nicolasmahn.momentum.domain.activity.namedActivityIds
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.checklist.addChecklist
import de.nicolasmahn.momentum.domain.checklist.applyEdit
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.checklist.itemIds
import de.nicolasmahn.momentum.domain.checklist.liveCheckpoints
import de.nicolasmahn.momentum.domain.checklist.liveItems
import de.nicolasmahn.momentum.domain.checklist.starterChecklist
import de.nicolasmahn.momentum.domain.measurement.MeasurementBank
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.addMeasurement
import de.nicolasmahn.momentum.domain.measurement.applyEdit
import de.nicolasmahn.momentum.domain.measurement.starterMeasurement
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import de.nicolasmahn.momentum.domain.questions.addQuestions
import de.nicolasmahn.momentum.domain.questions.applyEdit
import de.nicolasmahn.momentum.domain.questions.starterQuestion
import de.nicolasmahn.momentum.domain.questions.starterQuestions
import de.nicolasmahn.momentum.domain.time.TimeEdit
import de.nicolasmahn.momentum.domain.time.addTime
import de.nicolasmahn.momentum.domain.time.applyEdit
import de.nicolasmahn.momentum.domain.time.starterTime
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.feature.settings.ExampleView
import de.nicolasmahn.momentum.persistence.TrackerRepository
import de.nicolasmahn.momentum.persistence.isUntouched
import java.time.LocalDate

/** There are no records in an example. Switches keep the full draft intact until confirmation. */
internal data class ExampleDraft(
    val state: AppState,
    val visibility: FeatureVisibilitySettings = NewInstallationVisibility,
    val reminders: ReminderSettings = ReminderSettings(),
) {
    fun selection(base: AppState, defaults: ReminderSettings): ExampleSelection {
        val activity = visibility.isVisible(DashboardFeature.Activity)
        val substances = visibility.isVisible(DashboardFeature.Substances)
        return ExampleSelection(
            base = base,
            state = base.copy(
                checklists = state.checklists.filter { visibility.isChecklistVisible(it.id) },
                measurements = state.measurements.filter { visibility.shows(it.ref) },
                questions = state.questions.filter { visibility.shows(it.ref) },
                time = state.time.filter { visibility.shows(it.ref) },
                activity = if (activity) state.activity else base.activity,
                substances = if (substances) state.substances else base.substances,
            ),
            visibility = FeatureVisibilitySettings(visibility.hidden.filterKeys { it is ViewRef.Feature }),
            reminders = if (activity) defaults.copy(workout = reminders.workout) else defaults,
        )
    }
}

internal data class ExampleSelection(
    val base: AppState,
    val state: AppState,
    val visibility: FeatureVisibilitySettings,
    val reminders: ReminderSettings,
) {
    val count = state.checklists.size + state.measurements.size + state.questions.size + state.time.size +
        listOf(DashboardFeature.Activity, DashboardFeature.Substances).count(visibility::isVisible)

    /** A draft can stay open past 04:00. Nothing was due while the person was comparing examples. */
    fun startingOn(today: LocalDate): ExampleSelection {
        fun periods(enabled: Boolean) = if (enabled) listOf(RewardPeriod(today)) else emptyList()
        fun ChecklistRewards.startingToday() = copy(periods = periods(takesPartOn(today)))

        return copy(
            state = state.copy(
                checklists = state.checklists.map { list ->
                    list.copy(
                        checkpoints = list.liveCheckpoints(today).map { it.copy(from = today) },
                        items = list.liveItems(today).map { it.copy(from = today) },
                        rewards = list.rewards?.startingToday(),
                    )
                },
                questions = state.questions.map { it.copy(madeOn = today, rewards = it.rewards?.startingToday()) },
                measurements = state.measurements.map { view ->
                    // New measurements always use the standard bank.
                    val bank = view.rewards as? MeasurementBank.Standard
                    if (bank == null) view else view.copy(rewards = bank.copy(rewards = bank.rewards.startingToday()))
                },
                time = state.time.map { view ->
                    view.copy(rewards = view.rewards?.let { it.copy(periods = periods(it.takesPartOn(today))) })
                },
            ),
            visibility = NewInstallationVisibility
                .withVisibility(DashboardFeature.Activity, visibility.isVisible(DashboardFeature.Activity), today)
                .withVisibility(DashboardFeature.Substances, visibility.isVisible(DashboardFeature.Substances), today),
        )
    }
}

internal fun AppState.previewExample(
    views: List<ExampleView>,
    today: LocalDate = currentHabitDate(),
    reminders: ReminderSettings = ReminderSettings(),
): ExampleDraft {
    val preview = views.fold(this) { current, view -> current.addExampleView(view, today) }
    val visibility = NewInstallationVisibility.withVisibility(DashboardFeature.Activity, views.any { it is ExampleView.Strength }, today)
    return ExampleDraft(preview, visibility, reminders)
}

/** Commit only configurations. A retry or a restore from another screen must never overwrite records. */
internal fun TrackerRepository.createExample(selection: ExampleSelection): AppState? = update { state ->
    require(state == selection.base && state.isUntouched() && selection.count > 0)
    selection.state
}.updatedState()

/** Activity and Substances share their normal stores. A refused write returns to the intact draft. */
internal fun TrackerRepository.commitExample(
    selection: ExampleSelection,
    visibility: FeatureVisibilitySettings,
    reminders: ReminderSettings,
    show: (FeatureVisibilitySettings, FeatureVisibilitySettings) -> Boolean,
    remind: (ReminderSettings, ReminderSettings) -> Boolean,
    reconcile: (AppState) -> Boolean,
    exactAlarmsAllowed: () -> Boolean,
): Boolean {
    val saved = createExample(selection) ?: return false
    val shown = visibility == selection.visibility || show(visibility, selection.visibility)
    val reminded = shown && (reminders == selection.reminders || remind(reminders, selection.reminders))
    if (reminded && (reconcile(saved) || !exactAlarmsAllowed() || !selection.needsAlarm)) return true

    if (reminded && reminders != selection.reminders) remind(selection.reminders, reminders)
    if (shown && visibility != selection.visibility) show(selection.visibility, visibility)
    val restored = update { current ->
        require(current == saved)
        selection.base
    }.updatedState()
    reconcile(restored ?: load())
    return false
}

private val ExampleSelection.needsAlarm: Boolean
    get() = reminders.workout.enabled || state.substances.checkIn.remind ||
        state.checklists.any { list -> list.checkpoints.any { it.remind } } ||
        state.measurements.any { it.checkpoint.remind } || state.questions.any { it.checkpoint.remind } ||
        state.time.any { it.checkpoint.remind }

private fun AppState.addExampleView(view: ExampleView, today: LocalDate): AppState = when (view) {
    is ExampleView.Strength -> {
        val ids = namedActivityIds
        val gym = ListedActivity(freshActivityId(ids.activities), view.sport, view.icon, routine = view.routine(ids))
        val week = requireNotNull(activity).week.on(today)
        applyingActivityEdits(
            listOf(
                ActivityEdit.Rename(view.label),
                ActivityEdit.SetIcon(view.icon),
                ActivityEdit.AddActivity(gym),
                ActivityEdit.SetWeek(week.copy(days = week.days.map { it.copy(activityId = gym.id) })),
            ),
            today,
        )
    }
    is ExampleView.Checklist -> {
        val checklist = view.items.fold(starterChecklist(view.label, today, at = view.at)) { draft, item ->
            draft.applyEdit(ChecklistEdit.AddItem(freshId("itm", draft.itemIds), item), today)
        }
        addChecklist(checklist.applyEdit(ChecklistEdit.SetIcon(view.icon), today).applyEdit(ChecklistEdit.JoinRewards, today))
    }
    is ExampleView.Measurement -> addMeasurement(
        starterMeasurement(view.label)
            .applyEdit(MeasurementEdit.SetIcon(view.icon), today)
            .applyEdit(MeasurementEdit.SetUnit(view.unit), today)
            .applyEdit(MeasurementEdit.JoinRewards, today),
    )
    is ExampleView.Questions -> addQuestions(
        starterQuestions(view.label, starterQuestion(view.prompt, view.answers), today)
            .applyEdit(QuestionsEdit.SetIcon(view.icon), today)
            .applyEdit(QuestionsEdit.JoinRewards, today),
    )
    is ExampleView.Timer -> addTime(
        starterTime(view.label)
            .applyEdit(TimeEdit.SetIcon(view.icon), today)
            .applyEdit(TimeEdit.SetGoal(view.minutes), today)
            .applyEdit(TimeEdit.JoinRewards, today),
    )
}
