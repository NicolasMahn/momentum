package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.checklist.ChecklistProgress
import de.nicolasmahn.momentum.domain.checklist.StarterCheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.applyingEdits
import de.nicolasmahn.momentum.domain.checklist.asSchedule
import de.nicolasmahn.momentum.domain.checklist.checkpointIds
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.checklist.startedOn
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec
import java.time.LocalDate

/** Unsaved rows may be empty. Only on Create do they become items with permanent IDs. */
internal class ChecklistSetupState(starter: ChecklistConfiguration) {
    var starter by mutableStateOf(starter)
        private set
    var name by mutableStateOf<String?>(null)
    var items by mutableStateOf<Map<String, List<String>>>(emptyMap())
    private var created = false

    val split: Boolean get() = starter.checkpoints.size > 1
    val touched: Boolean get() = !name.isNullOrEmpty() || split || items.values.any { rows -> rows.any { it.isNotBlank() } }
    val waitingFor: Int? get() = when {
        name.isNullOrBlank() -> R.string.checklist_editor_name_missing
        split && starter.checkpoints.any { it.label == null } -> R.string.checklist_setup_checkpoint_names_needed
        starter.checkpoints.any { items[it.id].orEmpty().none { text -> text.isNotBlank() } } ->
            if (split) R.string.checklist_setup_checkpoint_items_needed else R.string.checklist_setup_items_needed
        else -> null
    }

    fun addGroup(morning: String, evening: String, draft: ChecklistConfiguration = starter) {
        starter = if (!split) {
            val schedule = starter.asSchedule(at = draft.checkpoints.single().at)
            schedule.copy(checkpoints = schedule.checkpoints.mapIndexed { i, point -> point.copy(label = if (i == 0) morning else evening) })
        } else {
            val next = starter.checkpoints.first().copy(id = freshId("cpt", starter.checkpointIds), label = null, at = NewCheckpointTime)
            starter.copy(checkpoints = starter.checkpoints + next)
        }
    }

    fun removeGroup(id: String, draft: ChecklistConfiguration = starter) {
        val remaining = starter.checkpoints.filterNot { it.id == id }
        starter = if (remaining.size == 1) {
            val point = remaining.single()
            // An enabled reminder owns its displayed time, even if the person accepted the default.
            val reminder = draft.checkpoints.find { it.id == point.id && it.remind }
            val single = point.copy(label = null, at = reminder?.at ?: StarterCheckpointTime)
            starter.copy(icon = ViewIcon.Checklist, checkpoints = listOf(single))
        } else starter.copy(checkpoints = remaining)
        items = items - id
    }

    fun renameGroup(id: String, name: String?) {
        starter = starter.copy(checkpoints = starter.checkpoints.map { if (it.id == id) it.copy(label = name) else it })
    }

    fun itemEdits(): List<ChecklistEdit.AddItem> = buildList {
        val ids = mutableSetOf<String>()
        starter.checkpoints.forEach { point ->
            items[point.id].orEmpty().entriesToCreate().forEach { label ->
                val id = freshId("itm", ids)
                ids += id
                add(ChecklistEdit.AddItem(id, label, checkpoints = if (split) listOf(point.id) else null))
            }
        }
    }

    fun create(
        today: LocalDate,
        details: List<ChecklistEdit> = listOf(ChecklistEdit.JoinRewards),
        onCreate: (ChecklistConfiguration, List<ChecklistEdit>) -> Boolean,
    ): Boolean {
        if (created) return true
        if (waitingFor != null) return false
        val edits = buildList {
            add(ChecklistEdit.Rename(requireNotNull(name)))
            addAll(itemEdits())
            addAll(details)
        }
        created = onCreate(starter.startedOn(today), edits)
        return created
    }

    companion object {
        val Saver: Saver<ChecklistSetupState, Any> = listSaver(
            save = { state ->
                listOf(AppStateJsonCodec.encodeChecklist(state.starter), state.name.orEmpty()) +
                    state.starter.checkpoints.map { ArrayList(state.items[it.id].orEmpty()) }
            },
            restore = { saved ->
                ChecklistSetupState(AppStateJsonCodec.decodeChecklist(saved[0] as String)).apply {
                    name = (saved[1] as String).ifEmpty { null }
                    items = starter.checkpoints.mapIndexed { index, point ->
                        point.id to (saved[index + 2] as List<*>).map { it as String }
                    }.toMap()
                }
            },
        )
    }
}

@Composable
internal fun ChecklistSetup(
    starter: () -> ChecklistConfiguration,
    today: LocalDate,
    reminders: SetupReminders,
    mood: MoMood?,
    progress: (ChecklistConfiguration) -> ChecklistProgress,
    onCreate: (starter: ChecklistConfiguration, edits: List<ChecklistEdit>) -> Boolean,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val state = rememberSaveable(saver = ChecklistSetupState.Saver) { ChecklistSetupState(starter()) }
    val starter = state.starter.startedOn(today)
    val form = rememberSaveable(saver = ChecklistDraft.Saver) {
        ChecklistDraft(starter, edits = listOf(ChecklistEdit.JoinRewards))
    }
    form.follow(starter)
    val draft = form.draft(today, emptySet())
    var error by remember { mutableStateOf<Int?>(null) }
    val morning = stringResource(R.string.care_session_morning)
    val evening = stringResource(R.string.care_session_evening)
    SetupFrame(
        testTag = "checklist_setup",
        pageKey = SettingsPage.NewChecklist.key,
        colors = draft.presentation().colors,
        unsavedWork = state.touched || draft != starter.applyingEdits(listOf(ChecklistEdit.JoinRewards), today),
        discard = DiscardQuestion(
            title = stringResource(R.string.checklist_setup_discard_title),
            message = stringResource(R.string.checklist_setup_discard_message),
        ),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = (error?.let { stringResource(it) } ?: message)?.let { BarLine(it, "checklist_setup_error") },
        createLabel = stringResource(R.string.checklist_setup_create),
        canCreate = state.waitingFor == null,
        onCreate = {
            if (state.create(today, form.edits, onCreate)) onClose(state.starter.id) else error = R.string.checklist_error_save_failed
        },
        modifier = modifier,
        details = SetupDetails(
            issue = SetupIssue.ReminderAccess.takeIf { !reminders.allowed && draft.checkpoints.any { it.remind } },
        ) { page ->
            // The reminder can already preview the typed items. Their IDs are only final on Create.
            val preview = if (page == ChecklistPage.Reminders) {
                val items = remember(starter, state.items) { state.itemEdits() }
                draft.copy(label = state.name ?: draft.label).applyingEdits(items, today)
            } else draft
            ChecklistPageContent(
                page = page,
                checklist = preview,
                today = today,
                bedtime = reminders.bedtime,
                mood = mood,
                progress = progress(preview),
                form = form,
                onEdit = { form.edit(it, today, emptySet()) },
                reminderRow = { view, point, change ->
                    reminders.row(view.id, view.label, point, "checklist_setup_${point.id}_reminder", change)
                },
                onSendTest = null,
                nameField = {},
            )
        },
        hint = state.waitingFor?.let { BarLine(stringResource(it), "checklist_setup_hint") },
    ) {
        NameField(
            name = state.name,
            key = state.starter.id,
            onName = { state.name = it },
            label = stringResource(R.string.checklist_editor_name),
            missingShown = false,
            imeAction = ImeAction.Next,
            testTag = "checklist_setup_name",
        )
        state.starter.checkpoints.forEachIndexed { index, point ->
            key(point.id) {
                if (state.split) {
                    val label = stringResource(R.string.setup_time_of_day)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NameField(
                            name = point.label,
                            key = point.id,
                            label = label,
                            testTag = "checklist_setup_checkpoint_$index",
                            onName = { state.renameGroup(point.id, it) },
                            missingShown = false,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f),
                        )
                        MomentumRemoveButton(
                            description = stringResource(R.string.checklist_editor_remove, point.label ?: label),
                            testTag = "checklist_setup_remove_$index",
                            onRemove = { state.removeGroup(point.id, draft) },
                        )
                    }
                }
                GrowingFields(
                    values = state.items[point.id].orEmpty(),
                    onChange = { state.items = state.items + (point.id to it) },
                    label = stringResource(R.string.checklist_editor_add_item),
                    testTag = "checklist_setup_item_$index",
                )
            }
        }
        MomentumButton(
            text = stringResource(if (state.split) R.string.setup_add_time else R.string.setup_split),
            onClick = { state.addGroup(morning, evening, draft) },
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = if (state.split) Icons.Rounded.Add else Icons.Rounded.Schedule,
            testTag = "checklist_setup_split",
        )
    }
}
