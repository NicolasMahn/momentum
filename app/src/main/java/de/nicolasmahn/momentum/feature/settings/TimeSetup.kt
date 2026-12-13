package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.domain.time.TimeEdit
import de.nicolasmahn.momentum.domain.time.TimerMotifs
import de.nicolasmahn.momentum.domain.time.WeeklyGoalMinutes
import java.time.LocalDate

internal class TimeSetupState(
    form: TimeSettingsDraft,
    name: String? = null,
    nameTouched: Boolean = false,
    editingExample: Boolean = false,
) : LoggedViewSetupState<TimeConfiguration, TimeEdit, TimeSettingsDraft>(form, name, nameTouched, TimeEdit.JoinRewards, editingExample) {
    constructor(starter: TimeConfiguration, today: LocalDate, editingExample: Boolean = false) :
        this(TimeSettingsDraft(starter, today), editingExample = editingExample)

    override val valid: Boolean get() = !form.goalRefused && !form.stepsRefused

    companion object {
        val Saver: Saver<TimeSetupState, Any> = setupStateSaver(TimeSettingsDraft.Saver, ::TimeSetupState)
    }
}

@Composable
internal fun TimeSetup(
    starter: () -> TimeConfiguration,
    today: LocalDate,
    reminders: SetupReminders,
    onCreate: (starter: TimeConfiguration, edits: List<TimeEdit>) -> ViewWrite,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    example: LoggedExample<TimeConfiguration, TimeEdit>? = null,
) {
    val state = rememberSaveable(saver = TimeSetupState.Saver) {
        TimeSetupState(example?.original ?: starter(), today, editingExample = example != null)
    }
    LoggedViewSetup(
        state = state,
        today = today,
        testTag = "time_setup",
        pageKey = SettingsPage.NewTime.key,
        titleLabel = stringResource(R.string.setup_title_time),
        takesPart = { it.rewards?.takesPartOn(today) == true },
        createLabel = stringResource(R.string.time_setup_create),
        icons = TimeIcons,
        reminders = reminders,
        invalidStreak = state.form.stepsRefused,
        motifPicker = { view ->
            MoFlavorPicker(selected = view.motif, motifs = TimerMotifs, testTag = "time_setup") { state.form.setMotif(it) }
        },
        streak = { TimeStreak(it, state.form, today, "time_setup") },
        discard = DiscardQuestion(
            title = stringResource(R.string.time_setup_discard_title),
            message = stringResource(R.string.time_setup_discard_message),
        ),
        onCreate = onCreate,
        example = example,
        onClose = onClose,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        message = message,
        hint = if (state.form.goalRefused) stringResource(R.string.time_settings_goal_invalid, WeeklyGoalMinutes.first, WeeklyGoalMinutes.last) else null,
    ) { draft ->
        TimeGoalPart(draft, state.form, today, "time_setup")
    }
}
