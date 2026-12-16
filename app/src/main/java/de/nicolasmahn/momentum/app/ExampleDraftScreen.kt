package de.nicolasmahn.momentum.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.checklist.addChecklist
import de.nicolasmahn.momentum.domain.checklist.applyingEdits
import de.nicolasmahn.momentum.domain.checklist.deleteChecklist
import de.nicolasmahn.momentum.domain.checklist.startedOn
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.feature.settings.ExamplePreview
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.persistence.FeatureVisibilitySettingsCodec
import de.nicolasmahn.momentum.persistence.ReminderSettingsCodec
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec

private val DraftSaver = listSaver<ExampleDraft, String>(
    save = {
        listOf(
            AppStateJsonCodec.encode(it.state),
            FeatureVisibilitySettingsCodec.encode(it.visibility),
            ReminderSettingsCodec.encode(it.reminders),
        )
    },
    restore = {
        ExampleDraft(
            AppStateJsonCodec.decodeVersion32(it[0]),
            FeatureVisibilitySettingsCodec.decode(it[1]),
            ReminderSettingsCodec.decode(it[2]) ?: return@listSaver null,
        )
    },
)

/** A separate navigation scope keeps all editor writes, including reminder settings, in this draft. */
@Composable
internal fun ExampleDraftScreen(
    windowFold: WindowFold?,
    example: Example,
    initial: AppState,
    reminders: ReminderSettings,
    onBack: () -> Unit,
    onConfirm: (ExampleSelection) -> Boolean,
) {
    val resources = LocalResources.current
    var draft by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(initial.previewExample(example.views(resources::getString), reminders = reminders))
    }

    fun change(state: AppState): Boolean {
        draft = draft.copy(state = state)
        return true
    }

    val selection = draft.selection(initial, reminders)
    MomentumApp(
        windowFold = windowFold,
        state = draft.state,
        featureVisibility = draft.visibility,
        reminderSettings = draft.reminders,
        onStateChange = ::change,
        onFeatureVisibilityChange = {
            draft = draft.copy(visibility = it)
            true
        },
        onReminderSettingsChange = {
            draft = draft.copy(reminders = it)
            true
        },
        onActivitySave = { edits ->
            change(draft.state.applyingActivityEdits(edits, currentHabitDate()))
            ViewWrite.Stored
        },
        onChecklistSave = { id, edits -> change(draft.state.applyingEdits(id, edits, currentHabitDate())) },
        onChecklistCreate = { starter, edits ->
            val today = currentHabitDate()
            val created = draft.state.addChecklist(starter.startedOn(today), draft.visibility.namedChecklistIds)
            change(created.applyingEdits(starter.id, edits, today))
        },
        onChecklistDelete = { change(draft.state.deleteChecklist(it)) },
        examplePreview = ExamplePreview(example, draft.state, selection.count, onBack, ::change) {
            onConfirm(selection.startingOn(currentHabitDate()))
        },
    )
}
