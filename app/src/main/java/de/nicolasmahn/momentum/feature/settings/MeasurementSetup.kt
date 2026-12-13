package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.measurement.MaximumMeasurementUnitLength
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import java.time.LocalDate

internal class MeasurementSetupState(
    form: MeasurementDraft,
    name: String? = null,
    nameTouched: Boolean = false,
    editingExample: Boolean = false,
) : LoggedViewSetupState<MeasurementConfiguration, MeasurementEdit, MeasurementDraft>(form, name, nameTouched, MeasurementEdit.JoinRewards, editingExample) {
    constructor(starter: MeasurementConfiguration, today: LocalDate, editingExample: Boolean = false) :
        this(MeasurementDraft(starter, today), editingExample = editingExample)

    override val valid: Boolean get() = !form.unitRefused

    companion object {
        val Saver: Saver<MeasurementSetupState, Any> = setupStateSaver(MeasurementDraft.Saver, ::MeasurementSetupState)
    }
}

@Composable
internal fun MeasurementSetup(
    starter: () -> MeasurementConfiguration,
    today: LocalDate,
    reminders: SetupReminders,
    onCreate: (starter: MeasurementConfiguration, edits: List<MeasurementEdit>) -> ViewWrite,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    example: LoggedExample<MeasurementConfiguration, MeasurementEdit>? = null,
) {
    val state = rememberSaveable(saver = MeasurementSetupState.Saver) {
        MeasurementSetupState(example?.original ?: starter(), today, editingExample = example != null)
    }
    // Both routes to the unit must show the same text, including a value the draft can't store.
    val unit = rememberSaveable(saver = NameFieldText.Saver) { NameFieldText(state.starter.unit) }
    val days = state.form.edited.trendDays
    LoggedViewSetup(
        state = state,
        today = today,
        testTag = "measurement_setup",
        pageKey = SettingsPage.NewMeasurement.key,
        titleLabel = stringResource(R.string.setup_title_measurement),
        takesPart = { it.rewards?.takesPartOn(today) == true },
        createLabel = stringResource(R.string.measurement_setup_create),
        icons = MeasurementIcons,
        reminders = reminders,
        options = SetupOptions(
            R.string.measurement_settings_unit_part,
            stringResource(R.string.setup_unit_summary, pluralStringResource(R.plurals.measurement_settings_trend_days, days, days)),
        ),
        items = { view ->
            MeasurementUnitPart(view, state.form, "measurement_setup") {
                MeasurementUnitField(view, state.form, "measurement_setup", unit)
            }
        },
        streak = { MeasurementStreak(it, state.form, today, "measurement_setup") },
        discard = DiscardQuestion(
            title = stringResource(R.string.measurement_setup_discard_title),
            message = stringResource(R.string.measurement_setup_discard_message),
        ),
        onCreate = onCreate,
        example = example,
        onClose = onClose,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        message = message,
        hint = if (state.form.unitRefused) stringResource(R.string.measurement_settings_unit_invalid, MaximumMeasurementUnitLength) else null,
    ) { draft ->
        MeasurementUnitField(draft, state.form, "measurement_setup", unit)
    }
}
