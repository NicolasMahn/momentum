package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.MaximumMeasurementUnitLength
import java.time.LocalDate

internal class MeasurementSetupState(
    form: MeasurementDraft,
    name: String? = null,
    nameTouched: Boolean = false,
) : LoggedViewSetupState<MeasurementConfiguration, MeasurementEdit, MeasurementDraft>(form, name, nameTouched, MeasurementEdit.JoinRewards) {
    constructor(starter: MeasurementConfiguration, today: LocalDate) : this(MeasurementDraft(starter, today))

    override val valid: Boolean get() = !form.unitRefused

    companion object {
        val Saver: Saver<MeasurementSetupState, Any> = setupStateSaver(MeasurementDraft.Saver, ::MeasurementSetupState)
    }
}

@Composable
internal fun MeasurementSetup(
    starter: () -> MeasurementConfiguration,
    today: LocalDate,
    onCreate: (starter: MeasurementConfiguration, edits: List<MeasurementEdit>) -> ViewWrite,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    reminder: SetupReminder? = null,
    remindersAllowed: Boolean = true,
) {
    val state = rememberSaveable(saver = MeasurementSetupState.Saver) { MeasurementSetupState(starter(), today) }
    LoggedViewSetup(
        state = state,
        today = today,
        testTag = "measurement_setup",
        pageKey = SettingsPage.NewMeasurement.key,
        createLabel = stringResource(R.string.measurement_setup_create),
        icons = MeasurementIcons,
        reminder = reminder,
        remindersAllowed = remindersAllowed,
        lookEnd = { view ->
            MeasurementTrendChoice(view.trendDays, "measurement_setup") { state.form.edit(MeasurementEdit.SetTrendDays(it)) }
        },
        streak = { MeasurementStreak(it, state.form, today, "measurement_setup") },
        discard = DiscardQuestion(
            title = stringResource(R.string.measurement_setup_discard_title),
            message = stringResource(R.string.measurement_setup_discard_message),
        ),
        onCreate = onCreate,
        onClose = onClose,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        message = message,
        hint = if (state.form.unitRefused) stringResource(R.string.measurement_settings_unit_invalid, MaximumMeasurementUnitLength) else null,
    ) { draft ->
        MeasurementUnitField(draft, state.form, "measurement_setup")
    }
}
