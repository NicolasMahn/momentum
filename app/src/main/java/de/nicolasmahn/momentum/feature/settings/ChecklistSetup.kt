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
import de.nicolasmahn.momentum.domain.checklist.isAt
import de.nicolasmahn.momentum.domain.checklist.liveItems
import de.nicolasmahn.momentum.domain.checklist.startedOn
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec
import java.time.LocalDate

/** Rules attach to the same item while its name is typed or its checkpoint moves. */
internal class ChecklistSetupState(starter: ChecklistConfiguration) {
    var starter by mutableStateOf(starter.copy(items = emptyList()))
        private set
    var name by mutableStateOf<String?>(starter.label)
    private data class Row(val id: String, val text: String)
    private var rows by mutableStateOf(
        starter.checkpoints.associate { point ->
            point.id to starter.items.filter { it.isAt(point) }.map { Row(it.id, it.label) }
        }.filterValues { it.isNotEmpty() },
    )

    var items: Map<String, List<String>>
        get() = rows.mapValues { (_, entries) -> entries.map { it.text } }
        set(groups) {
            val taken = rows.values.flatten().mapTo(mutableSetOf()) { it.id }
            rows = groups.mapValues { (point, texts) ->
                texts.mapIndexed { index, text ->
                    val existing = rows[point]?.getOrNull(index)
                    Row(existing?.id ?: freshId("itm", taken).also(taken::add), text)
                }
            }
        }

    private var created = false

    val split: Boolean get() = starter.checkpoints.size > 1
    val touched: Boolean get() = name != starter.label || split || items.values.any { rows -> rows.any { it.isNotBlank() } }
    val waitingFor: Int? get() = when {
        name.isNullOrBlank() -> R.string.setup_title_missing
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
            val next = starter.checkpoints.first().copy(id = freshId("cpt", starter.checkpointIds), label = null, at = NewCheckpointTime, remind = false)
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
            starter.copy(icon = if (starter.icon == ViewIcon.Schedule) ViewIcon.Checklist else starter.icon, checkpoints = listOf(single))
        } else starter.copy(checkpoints = remaining)
        items = items - id
    }

    fun renameGroup(id: String, name: String?) {
        starter = starter.copy(checkpoints = starter.checkpoints.map { if (it.id == id) it.copy(label = name) else it })
    }

    fun itemEdits(): List<ChecklistEdit.AddItem> = starter.checkpoints.flatMap { point ->
        rows[point.id].orEmpty().filter { it.text.isNotBlank() }.map { row ->
            ChecklistEdit.AddItem(row.id, row.text.trim(), checkpoints = if (split) listOf(point.id) else null)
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
                    state.starter.checkpoints.map { point ->
                        state.rows[point.id].orEmpty().flatMapTo(ArrayList()) { listOf(it.id, it.text) }
                    }
            },
            restore = { saved ->
                ChecklistSetupState(AppStateJsonCodec.decodeChecklist(saved[0] as String)).apply {
                    name = (saved[1] as String).ifEmpty { null }
                    rows = starter.checkpoints.mapIndexed { index, point ->
                        point.id to (saved[index + 2] as List<*>).chunked(2) { Row(it[0] as String, it[1] as String) }
                    }.toMap()
                }
            },
        )
    }
}

/** Only example drafts have no record history and can replace their items as a whole. */
internal class ChecklistExample(
    val original: ChecklistConfiguration,
    val apply: (ChecklistConfiguration) -> Boolean,
    val delete: () -> Boolean,
)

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
    example: ChecklistExample? = null,
) {
    // A rule changed after 04:00 can leave two dated versions of the same draft item.
    val original = example?.original?.let { it.copy(items = it.liveItems(today)) }
    val state = rememberSaveable(saver = ChecklistSetupState.Saver) { ChecklistSetupState(original ?: starter()) }
    val starter = remember(state.starter, state.items, state.name, today, original) {
        val base = if (original == null) state.starter.startedOn(today) else state.starter
        val list = base.copy(label = state.name ?: base.label).applyingEdits(state.itemEdits(), today)
        // The text fields own names and grouping. A row keeps the rules set in earlier visits.
        if (original == null) list else list.copy(items = list.items.map { row ->
            original.items.find { it.id == row.id }?.copy(label = row.label, checkpoints = row.checkpoints) ?: row
        })
    }
    val form = rememberSaveable(saver = ChecklistDraft.Saver) {
        ChecklistDraft(starter, edits = if (original == null) listOf(ChecklistEdit.JoinRewards) else emptyList())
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
        unsavedWork = if (original == null) state.touched || draft != starter.applyingEdits(listOf(ChecklistEdit.JoinRewards), today)
            else state.name == null || draft != original,
        discard = DiscardQuestion(
            title = stringResource(R.string.checklist_setup_discard_title),
            message = stringResource(R.string.checklist_setup_discard_message),
        ),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = (error?.let { stringResource(it) } ?: message)?.let { BarLine(it, "checklist_setup_error") },
        icon = SetupIcon(draft.icon, if (state.split) ScheduleIcons else ChecklistIcons) {
            form.edit(ChecklistEdit.SetIcon(it), today, emptySet())
        },
        title = {
            SetupTitle(
                title = state.name,
                suggested = state.name == state.starter.label,
                label = stringResource(R.string.setup_title_checklist),
                testTag = "checklist_setup_name",
                onChange = { state.name = it },
            )
        },
        createLabel = stringResource(R.string.checklist_setup_create),
        editingExample = example != null,
        delete = exampleDelete("checklist_setup", example?.original?.label ?: starter.label, example?.delete) {
            if (it) onClose(starter.id) else error = R.string.checklist_editor_delete_failed
        },
        canCreate = state.waitingFor == null,
        onCreate = {
            val applied = example?.apply?.invoke(draft) ?: state.create(today, form.edits, onCreate)
            if (applied) onClose(starter.id) else error = R.string.checklist_error_save_failed
        },
        modifier = modifier,
        details = SetupDetails(
            streak = streakSummary(draft.rewards?.takesPartOn(today) == true),
            appearance = R.string.setup_appearance_mo,
            options = SetupOptions(R.string.setup_checklist_rules, stringResource(R.string.setup_checklist_summary)),
            reminder = draft.checkpoints.map { point ->
                listOfNotNull(point.label, reminders.summary(point)).joinToString(" · ")
            }.joinToString("\n"),
            issue = SetupIssue.ReminderAccess.takeIf { !reminders.allowed && draft.checkpoints.any { it.remind } },
        ) { page ->
            ChecklistPageContent(
                page = page,
                checklist = draft,
                today = today,
                bedtime = reminders.bedtime,
                mood = mood,
                progress = progress(draft),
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
                    filledLabel = stringResource(R.string.checklist_editor_item_name),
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
