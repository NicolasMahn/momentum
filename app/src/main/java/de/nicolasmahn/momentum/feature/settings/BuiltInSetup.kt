package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumDropdown
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.checklist.on
import de.nicolasmahn.momentum.domain.reminder.Bedtime
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceCheckIn
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyingEdits
import de.nicolasmahn.momentum.feature.substances.label
import de.nicolasmahn.momentum.feature.substances.nameRes
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel
import java.time.LocalDate

@Composable
internal fun SubstanceSetup(
    substances: SubstanceSettings,
    today: LocalDate,
    onSave: (List<SubstanceEdit>) -> Boolean,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    bedtime: Bedtime,
    remindersAllowed: Boolean,
    reminderRow: @Composable (SubstanceCheckIn, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    onApplyExample: ((SubstanceSettings) -> Boolean)? = null,
) {
    val editing = onApplyExample != null
    val existing = if (editing) substances.own else emptyList()
    // An amount's unit can't change after creation. Keep it with its row even if a row above is cleared.
    var units by rememberSaveable { mutableStateOf(existing.indices.associateWith { existing[it].unit }) }
    val initialName = substances.viewLabel().resolve()
    val choices = SubstanceKind.Offered.associate { it.id to it.label().resolve() }
    var selected by rememberSaveable { mutableStateOf(if (editing) choices.keys.filter(substances::isTracked) else emptyList()) }
    var own by rememberSaveable { mutableStateOf(existing.map { it.label }) }
    var ownIds by rememberSaveable { mutableStateOf(existing.indices.associateWith { existing[it].id }) }
    val names = selected.map(choices::getValue) + own.entriesToCreate()
    val base = newSubstanceEdits(selected, own, units, ownIds)
    // An example can be opened again with a plan. Rebuild its goals over the current rows
    // just as when removing a row, so deselected goals cannot reappear on a later edit.
    val initial = if (editing) SubstanceSettings(
        label = substances.label, icon = substances.icon, hue = substances.hue, mo = substances.mo,
        checkIn = substances.checkIn, whenAway = substances.whenAway,
    ) else substances
    val selection = initial.applyingEdits(base, today)
    val options = rememberSaveable(saver = SubstanceSettingsDraft.Saver) {
        SubstanceSettingsDraft(substances, today).apply {
            if (editing) rebuildSetupGoals(selection, today)
        }
    }
    options.followSetup(selection, today)
    val settings = options.edited
    val checkIn = settings.checkIn
    val time = checkIn.at.on(bedtime)
    BuiltInSetup(
        page = SettingsPage.NewSubstances,
        identity = settings.viewIdentity(),
        icon = SetupIcon(settings.icon, SubstanceIcons, options::setIcon),
        initialName = initialName,
        editingExample = editing,
        changes = if (editing) settings != substances else names.isNotEmpty() || options.isDirty,
        waitingFor = when {
            names.isEmpty() -> R.string.builtin_choose_substance
            names.distinctBy(::activityNameKey).size != names.size -> R.string.builtin_duplicate
            else -> null
        },
        stored = !editing && substances.tracked.isNotEmpty(),
        onSave = { name ->
            if (onApplyExample != null) return@BuiltInSetup onApplyExample(if (name == initialName) settings else settings.copy(label = name))
            onSave(buildList {
                if (name != initialName) add(SubstanceEdit.Rename(name))
                addAll(base)
                addAll(options.edits)
            })
        },
        details = SetupDetails(
            streak = when (settings.activeGoalOn(today)) {
                null -> stringResource(if (settings.stayingAway.current.isEmpty()) R.string.setup_substance_streak else R.string.setup_off)
                SubstanceGoal.Logging -> stringResource(R.string.setup_substance_logging)
                SubstanceGoal.StayingAway -> settings.trackedSubstances.filter { settings.isStayingAway(it.id) }
                    .map { it.label().resolve() }.joinToString()
            },
            appearance = R.string.setup_appearance_mo,
            reminder = reminderSummary(checkIn.remind, ReminderTime(time.hour, time.minute)),
            issue = SetupIssue.ReminderAccess.takeIf { checkIn.remind && !remindersAllowed },
        ) { part ->
            when (part) {
                ChecklistPage.Look -> SubstanceLook(settings, options, today, "new_substances")
                ChecklistPage.Streak -> SubstanceStreak(settings, options)
                ChecklistPage.Reminders -> CheckInEditor(
                    checkIn = checkIn,
                    bedtime = bedtime,
                    reminderRow = reminderRow,
                    onRemind = { options.edit(SubstanceEdit.Remind(it)) },
                    onChange = { options.edit(SubstanceEdit.CheckInAt(it)) },
                )
                ChecklistPage.Items -> Unit
            }
        },
        onEnable = onEnable,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
    ) {
        MomentumTileGrid(choices.keys.toList(), columns = 2) { id, tile ->
            MomentumChoiceTile(
                label = choices.getValue(id),
                selected = id in selected,
                onClick = { selected = if (id in selected) selected - id else selected + id },
                modifier = tile,
                role = Role.Checkbox,
                testTag = "new_substances_$id",
            )
        }
        GrowingFields(
            values = own,
            onChange = { rows ->
                // Stances refer to IDs. Clearing a row ends that choice even if the row is reused.
                ownIds = buildMap {
                    rows.forEachIndexed { index, text ->
                        if (text.isNotBlank()) put(index, ownIds[index] ?: freshId("sub", ownIds.values + values))
                    }
                }
                own = rows
            },
            label = stringResource(R.string.substance_settings_new),
            testTag = "new_substances_own",
        ) { index ->
            MomentumDropdown(
                label = stringResource(R.string.substance_settings_unit),
                options = SubstanceAmountUnit.entries,
                selected = units[index] ?: SubstanceAmountUnit.USES,
                onSelect = { units = units + (index to it) },
                optionLabel = { stringResource(it.nameRes) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "new_substances_unit_$index",
            )
        }
    }
}

/** A later goal must not become the first and switch the streak on again when a setup row goes. */
internal fun SubstanceSettingsDraft.followSetup(selection: SubstanceSettings, today: LocalDate) {
    if (selection.tracked.containsAll(stored.tracked)) return follow(selection, today)
    rebuildSetupGoals(selection, today)
}

private fun SubstanceSettingsDraft.rebuildSetupGoals(selection: SubstanceSettings, today: LocalDate) {
    val previous = edited

    // Setup starts with a blank view. Rebuild the remaining goals first, then apply the shared choices.
    val goals = previous.stayingAway.current.intersect(selection.tracked).map { id ->
        SubstanceEdit.SetWeeklyGoal(id, planInEditor(previous, id))
    }
    val goal = previous.activeGoalOn(today)
    val rules = if (goal == null) beforePause() else previous
    val otherEdits = edits.filterNot {
        it is SubstanceEdit.SetWeeklyGoal || it is SubstanceEdit.StayAway || it is SubstanceEdit.SetStayAwayDays ||
            it is SubstanceEdit.SetGoal || it is SubstanceEdit.SetExceptionsOnly || it is SubstanceEdit.SetRewardRules
    }
    follow(selection, today)
    saved()
    otherEdits.forEach(::edit)
    goals.forEach(::edit)
    if (rules?.activeGoalOn(today) == SubstanceGoal.Logging) edit(SubstanceEdit.SetGoal(SubstanceGoal.Logging))
    if (edited.goalOn(today) == null) return
    rules?.let(::restoreRules)
    if (goal == null) edit(SubstanceEdit.SetGoal(null))
}

internal fun newSubstanceEdits(
    selected: List<String>,
    own: List<String>,
    units: Map<Int, SubstanceAmountUnit>,
    ownIds: Map<Int, String>,
): List<SubstanceEdit> = buildList {
    selected.forEach { add(SubstanceEdit.Track(it, true)) }
    own.forEachIndexed { index, text ->
        if (text.isNotBlank()) {
            add(SubstanceEdit.AddOwn(ownIds.getValue(index), text.trim(), units[index] ?: SubstanceAmountUnit.USES))
        }
    }
}

@Composable
internal fun BuiltInSetup(
    page: SettingsPage,
    identity: ViewIdentity,
    icon: SetupIcon,
    initialName: String,
    changes: Boolean,
    waitingFor: Int?,
    stored: Boolean,
    onSave: (String) -> Boolean,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier,
    details: SetupDetails,
    scrollKey: String = "",
    barButton: BarButton? = null,
    addButton: BarButton? = null,
    pendingReminder: Boolean = false,
    editingExample: Boolean = false,
    content: @Composable () -> Unit,
) {
    var typedName by rememberSaveable { mutableStateOf<String?>(null) }
    val name = typedName ?: initialName
    var failed by rememberSaveable { mutableStateOf(false) }
    val hint = when {
        stored && pendingReminder -> details.issue?.message
        stored -> null
        name.isBlank() -> R.string.setup_title_missing
        else -> waitingFor
    }
    val tag = page.key
    // Configuration, the optional workout reminder and visibility can fail independently.
    // Once the configuration exists, a retry must never add the same activities again.
    SetupFrame(
        testTag = tag,
        editingExample = editingExample,
        scrollKey = scrollKey,
        pageKey = tag,
        colors = identity.colors,
        unsavedWork = pendingReminder || (!stored && (name != initialName || changes)),
        discard = DiscardQuestion(stringResource(R.string.core_discard_title), stringResource(R.string.core_discard_message)),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = if (failed && !stored && barButton == null) BarLine(stringResource(R.string.settings_error_features), "${tag}_error") else null,
        icon = icon.takeUnless { stored || barButton != null },
        title = {
            if (stored || barButton != null) {
                Text(name, style = MaterialTheme.typography.titleLarge)
            } else {
                SetupTitle(
                    title = name,
                    suggested = typedName == null,
                    label = stringResource(if (page == SettingsPage.NewActivity) R.string.setup_title_activity else R.string.setup_title_substances),
                    testTag = "${tag}_name",
                    onChange = { typedName = it.orEmpty() },
                )
            }
        },
        createLabel = stringResource(when {
            stored && pendingReminder -> R.string.setup_retry
            stored -> R.string.builtin_retry
            page == SettingsPage.NewActivity -> R.string.setup_activity_create
            else -> R.string.setup_substances_create
        }),
        barButton = if (stored) null else barButton ?: addButton,
        details = details.takeUnless { stored || barButton != null },
        canCreate = hint == null,
        onCreate = {
            val saved = stored || onSave(name.trim())
            failed = !saved || !onEnable()
        },
        modifier = modifier,
        hint = hint?.let { BarLine(stringResource(it), "${tag}_hint") },
    ) {
        if (stored && pendingReminder) {
            EditorNote(stringResource(R.string.setup_reminder_retry, initialName))
            CompositionLocalProvider(LocalCreatingTracker provides true) { details.content(ChecklistPage.Reminders) }
        } else if (stored) {
            EditorNote(stringResource(R.string.builtin_saved_hidden, initialName))
        } else {
            content()
        }
    }
}
