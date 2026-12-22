package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.MomentumBarAction
import de.nicolasmahn.momentum.core.ui.rememberBarExplanation
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumDisclosure
import de.nicolasmahn.momentum.core.ui.MomentumPopOut
import de.nicolasmahn.momentum.core.ui.MomentumDropdown
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.domain.ViewLook
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.MoMotif
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.checklist.on
import de.nicolasmahn.momentum.domain.reminder.Bedtime
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.domain.substance.OwnSubstance
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.Substance
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceCheckIn
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceMotifs
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.substance.applyingEdits
import de.nicolasmahn.momentum.feature.substances.label
import de.nicolasmahn.momentum.feature.substances.nameRes
import de.nicolasmahn.momentum.feature.substances.SubstancesOwnWord
import de.nicolasmahn.momentum.feature.substances.presentation
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

/**
 * The Substances page as a draft: the stored choice as its baseline, and the ordered edits made on
 * the page, as a checklist's page keeps its edits ([SettingsDraft]). What the page shows is the
 * edits applied to the latest stored choice on [today], so a change stored meanwhile stays under
 * them and a dated change is dated by the day it is shown on; Save hands the edits over, and the
 * store applies them again on the habit day of that moment. So unsaved edits survive 04:00, every
 * dated change is dated by the save's day, and an edit the latest choice refuses, such as a rename
 * of a substance removed meanwhile, is left out of both. The page is dirty while what it shows
 * differs from what is stored, so a change taken back before Save leaves nothing.
 *
 * The page's fields belong to it: a name field left blank keeps the last name and holds Save back
 * ([blankNames]), and a name typed for a new substance but not added is work not to be lost
 * ([pendingText]). Kept across process death with the page.
 */
internal class SubstanceSettingsDraft(
    stored: SubstanceSettings,
    today: LocalDate,
    edits: List<SubstanceEdit> = emptyList(),
    blankNames: Set<String> = emptySet(),
    pendingText: Boolean = false,
) : SettingsDraft<SubstanceSettings, SubstanceEdit>(stored, edits, blankNames, if (pendingText) setOf(NewSubstanceField) else emptySet()), ViewLookEdits {
    var today: LocalDate by mutableStateOf(today)
        private set

    /** Whether the field for a new substance holds a name not yet added. */
    val pendingText: Boolean get() = typedFields.isNotEmpty()

    /** The choice as the page shows it: the edits over the stored choice, applied on today. */
    val edited: SubstanceSettings get() = stored.applyingEdits(edits, today)

    /** Edits that take each other back leave nothing to save. */
    override val isDirty: Boolean get() = edited != stored

    /** A name is the view's own ([SubstancesNameKey]), or an own substance's by its ID. */
    override fun SubstanceEdit.names(key: String): Boolean = when (this) {
        is SubstanceEdit.Rename -> key == SubstancesNameKey
        is SubstanceEdit.AddOwn -> id == key
        is SubstanceEdit.RenameOwn -> id == key
        else -> false
    }

    override fun SubstanceEdit.removes(): String? = (this as? SubstanceEdit.RemoveOwn)?.id

    /** A new bank disappears on pause. Its choices still belong to this draft until Save. */
    fun beforePause(): SubstanceSettings? {
        val index = edits.indexOfLast { it is SubstanceEdit.SetGoal }
        if (index < 0 || edits[index] != SubstanceEdit.SetGoal(null)) return null
        return stored.applyingEdits(edits.take(index), today)
    }

    fun edit(edit: SubstanceEdit): Boolean {
        val current = edited
        val resume = if (edit is SubstanceEdit.SetGoal && edit.goal != null && current.activeGoalOn(today) == null) {
            beforePause()?.takeIf { it.activeGoalOn(today) == edit.goal }
        } else null
        if (!keep(edit) { current.applyEdit(edit, today) }) return false
        if (resume != null) restoreRules(resume)
        return true
    }

    fun restoreRules(from: SubstanceSettings) {
        val bank = from.rewards ?: return
        val current = edited
        if (current.exceptionsOnly.current != from.exceptionsOnly.current) {
            edit(SubstanceEdit.SetExceptionsOnly(from.exceptionsOnly.current))
        }
        if (current.rewards != bank) edit(SubstanceEdit.SetRewardRules(bank.maxPasses.current, bank.everyKeptDays.current))
    }

    /** A logging streak may have saved weekdays too. Only choosing a goal changes the rule. */
    fun goalToResume(settings: SubstanceSettings): SubstanceGoal {
        if (settings.stayingAway.current.isEmpty()) return SubstanceGoal.Logging
        val last = stored.rewards?.periods?.lastOrNull()?.until ?: today
        val unchanged = stored.stayingAway.on(last) == stored.stayingAway.current &&
            stored.stayAwayTargets.on(last) == stored.stayAwayTargets.current
        return edits.asReversed().firstNotNullOfOrNull {
            when (it) {
                is SubstanceEdit.SetGoal -> it.goal
                is SubstanceEdit.SetWeeklyGoal -> it.plan?.let { SubstanceGoal.StayingAway }
                else -> null
            }
        } ?: stored.goalOn(last)?.takeIf { unchanged } ?: SubstanceGoal.StayingAway
    }

    /** Every day needs no stored weekdays, but the draft can still restore them if the count goes back down. */
    fun planInEditor(settings: SubstanceSettings, id: String): StayAwayPlan? {
        val plan = settings.stayAwayTarget(id)
        if (plan?.isDaily != true) return plan
        val latest = edits.lastOrNull { it is SubstanceEdit.SetWeeklyGoal && it.id == id }
        return (latest as? SubstanceEdit.SetWeeklyGoal)?.plan ?: plan
    }

    override fun rename(label: String): Boolean = edit(SubstanceEdit.Rename(label))

    override fun setIcon(icon: ViewIcon): Boolean = edit(SubstanceEdit.SetIcon(icon))

    override fun setHue(hue: ViewHue): Boolean = edit(SubstanceEdit.SetHue(hue))

    fun setMotif(motif: MoMotif?): Boolean = edit(SubstanceEdit.SetMotif(motif))

    /** Whether own substance [id] can go: not while a stance before today names it, which the choice refuses. */
    fun canRemove(id: String): Boolean = runCatching { edited.applyEdit(SubstanceEdit.RemoveOwn(id), today) }.isSuccess

    /** A new own substance, tracked from the start: that is why it was named. */
    fun add(label: String, unit: SubstanceAmountUnit): String {
        val id = freshId("sub", edited.all.map { it.id })
        edit(SubstanceEdit.AddOwn(id, label, unit))
        return id
    }

    /** The stored choice as it is now, and the day it is; the edits are shown over both from here on. */
    fun follow(current: SubstanceSettings, today: LocalDate) {
        stored = current
        this.today = today
    }

    /** The field for a new substance holds [text]. */
    fun typing(text: String) = typing(NewSubstanceField, text)

    companion object {
        val Saver: Saver<SubstanceSettingsDraft, Any> = listSaver(
            save = {
                listOf(
                    AppStateJsonCodec.encodeSubstances(it.stored),
                    AppStateJsonCodec.encodeSubstanceEdits(it.edits),
                    ArrayList(it.blankNames),
                    it.pendingText,
                    it.today.toString(),
                )
            },
            restore = {
                SubstanceSettingsDraft(
                    stored = AppStateJsonCodec.decodeSubstances(it[0] as String),
                    edits = AppStateJsonCodec.decodeSubstanceEdits(it[1] as String),
                    blankNames = (it[2] as List<*>).mapTo(LinkedHashSet()) { id -> id as String },
                    pendingText = it[3] as Boolean,
                    today = LocalDate.parse(it[4] as String),
                )
            },
        )
    }
}

/** The one field something new is named in on the Substances page, by which its draft knows text not yet added. */
internal const val NewSubstanceField = "substance_settings_new_name"

/** What the draft knows the view's own name field by. No substance can have it: an ID holds no space. */
internal const val SubstancesNameKey = "the view"

/**
 * Substances' look in the shape the shared Look part reads ([LoggedViewLook]). [label] is the name
 * the page shows, the stored one or the app's own word.
 */
private class SubstancesLook(settings: SubstanceSettings, override val label: String) : ViewLook {
    override val id: String = SubstancesNameKey
    override val icon: ViewIcon = settings.icon
    override val hue: ViewHue = settings.hue
}

@Composable
internal fun SubstanceLook(
    edited: SubstanceSettings,
    draft: SubstanceSettingsDraft,
    today: LocalDate,
    testTag: String,
    nameField: @Composable () -> Unit = {},
) {
    LoggedViewLook(
        view = SubstancesLook(edited, edited.viewLabel().resolve()),
        edits = draft,
        testTag = testTag,
        icons = SubstanceIcons,
        end = {
            MoFlavorPicker(
                selected = edited.mo.motif,
                // A flavor stored from before the choice was limited stays on show, so the page says what is stored.
                motifs = (SubstanceMotifs + listOfNotNull(draft.stored.mo.motif)).distinct(),
                testTag = testTag,
                watched = edited.mo.enabled || edited.activeGoalOn(today) != null,
            ) { draft.setMotif(it) }
        },
    ) { nameField() }
}

internal fun SubstanceSettings.offeredKinds(recorded: Set<String>): List<SubstanceKind> =
    SubstanceKind.entries.filter { it in SubstanceKind.Offered || isTracked(it.id) || it.id in recorded }

/**
 * Which substances Momentum tracks and what it asks of the day, in the four parts every view's
 * page has ([ViewSettingsFrame]). Look is the one every view has ([LoggedViewLook]): the view's
 * name, which is the app's own word until a person types another and again once they type that
 * word back, its icon, its color and Mo's flavor. The second, under the app's word for
 * substances, holds the catalogue as tiles, each tracked or not by a tap, the person's own after
 * it, each renamable and removable while nothing was recorded of it. Reminders holds the check-in.
 * Streak owns the per-substance targets and how they count.
 * Changes stay on the page until Save hands the edits made to [onSave], which stores them on the
 * day it runs; saved, the page returns to the list through [onClose], unless a new substance's
 * name was typed and not added, which leaving would lose. [recorded] names the substances that
 * have records, which stay. [reminderRow] is the
 * check-in's switch with the permissions it may need, which Settings owns. Whoever owns the
 * navigation is told through [onUnsavedWorkChange] whether the page holds work that would be lost,
 * and asks to leave through [leaveRequested]; the page asks the person and answers through
 * [onLeaveAnswered]. The line over Save says what went wrong, here or in Settings ([message]);
 * Substances is built in, so its Delete is disabled and the line says to switch it off instead.
 */
@Composable
internal fun SubstanceSettingsPage(
    substances: SubstanceSettings,
    recorded: Set<String>,
    today: LocalDate,
    bedtime: Bedtime,
    onSave: (List<SubstanceEdit>) -> Boolean,
    reminderRow: @Composable (SubstanceCheckIn, (Boolean) -> Unit) -> Unit,
    onClose: () -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    /** The part the page opens on: Look, as every view's does, unless a host shows another first, as Settings does while nothing is tracked. */
    opensOn: ChecklistPage = ChecklistPage.Look,
) {
    val draft = rememberSaveable(saver = SubstanceSettingsDraft.Saver) { SubstanceSettingsDraft(substances, today) }
    draft.follow(substances, today)
    val edited = remember(draft.stored, draft.edits, today) { draft.edited }
    var error by remember { mutableStateOf<Int?>(null) }
    var part by rememberSaveable { mutableStateOf(opensOn) }
    val ownWord = SubstancesOwnWord.resolve()
    val typedText = stringResource(R.string.settings_typed_text_pending)
    fun edit(change: SubstanceEdit): Boolean = draft.edit(change)

    ViewSettingsFrame(
        testTag = "substance_settings",
        pageKey = SettingsPage.Substances.key,
        colors = edited.viewIdentity().colors,
        parts = LoggedViewParts,
        selected = part,
        onSelect = { part = it },
        partTestTag = { "substance_settings_tab_${if (it == ChecklistPage.Items) "substances" else it.tagName}" },
        unsavedWork = draft.hasUnsavedWork,
        discard = DiscardQuestion(
            title = stringResource(R.string.checklist_editor_discard_title),
            message = stringResource(R.string.checklist_editor_discard_message, draft.stored.viewLabel().resolve()),
        ),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = (error?.let { stringResource(it) } ?: message)?.let { BarLine(it, "substance_settings_error") },
        delete = ViewDelete.BuiltIn,
        buttons = {
            // Saved, yet the page stays while typed text waits to be added; it says so.
            val explain = rememberBarExplanation()
            MomentumBarAction(
                text = stringResource(R.string.substance_settings_save),
                onClick = {
                    if (onSave(draft.edits)) {
                        draft.saved()
                        error = null
                        if (!draft.hasUnsavedWork) onClose() else explain()
                    } else {
                        error = R.string.substance_settings_error_save_failed
                    }
                },
                ready = draft.canSave,
                testTag = "substance_settings_save",
            )
        },
        modifier = modifier,
        hint = typedText.takeIf { draft.holdsOnlyTypedText }?.let { BarLine(it, "substance_settings_hint") },
        // The kind's own part wears the app's word for substances, in its label and its tag: "Items" is
        // not what substances are, and a view renamed to "Alcohol" still lists substances there.
        partLabel = { stringResource(if (it == ChecklistPage.Items) R.string.feature_substances else it.label) },
    ) { shown ->
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            when (shown) {
                ChecklistPage.Items -> {
                    EditorNote(stringResource(R.string.substance_settings_note), testTag = "substance_settings_note")
                    // Read from what is stored, so a tile switched off here stays to be switched on again.
                    val offered = substances.offeredKinds(recorded)
                    MomentumTileGrid(offered, columns = CatalogueColumns) { kind, tileModifier ->
                        TrackTile(edited, kind, tileModifier) { edit(SubstanceEdit.Track(kind.id, !edited.isTracked(kind.id))) }
                    }
                    edited.own.forEach { own ->
                        key(own.id) {
                            OwnSubstanceEditor(own = own, settings = edited, recorded = own.id in recorded, draft = draft, onEdit = ::edit)
                        }
                    }
                    AddOwnSubstance(draft)
                }

                ChecklistPage.Reminders -> CheckInEditor(
                    checkIn = edited.checkIn,
                    bedtime = bedtime,
                    reminderRow = reminderRow,
                    onRemind = { edit(SubstanceEdit.Remind(it)) },
                    onChange = { edit(SubstanceEdit.CheckInAt(it)) },
                )

                ChecklistPage.Streak -> SubstanceStreak(edited, draft)

                ChecklistPage.Look -> SubstanceLook(edited, draft, today, "substance_settings") {
                    NameField(
                        name = edited.viewLabel().resolve(),
                        key = SubstancesNameKey,
                        label = stringResource(R.string.checklist_editor_name),
                        testTag = "substance_settings_name",
                        onName = { name ->
                            draft.named(SubstancesNameKey, name)
                            // The app's own word typed back is no name of one's own: the view follows the app's language again.
                            name?.let { edit(SubstanceEdit.Rename(it.takeUnless { typed -> typed == ownWord })) }
                        },
                        settled = draft.nameStored(SubstancesNameKey),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackTile(settings: SubstanceSettings, substance: Substance, modifier: Modifier, onToggle: () -> Unit) {
    val presentation = settings.presentation(substance)
    MomentumChoiceTile(
        label = substance.label().resolve(),
        selected = settings.isTracked(substance.id),
        onClick = onToggle,
        modifier = modifier.revealSetting(substance.label()),
        icon = presentation.icon,
        // The tile shows the hue the substance will wear in the calendar.
        accent = presentation.colors.accent,
        role = Role.Checkbox,
        testTag = "substance_settings_track_${substance.id}",
    )
}

/**
 * One own substance: its tile, its name, and the way out while nothing was recorded of it and no
 * day before today was judged against it.
 */
@Composable
private fun OwnSubstanceEditor(
    own: OwnSubstance,
    settings: SubstanceSettings,
    recorded: Boolean,
    draft: SubstanceSettingsDraft,
    onEdit: (SubstanceEdit) -> Boolean,
) {
    val stayedAwayBefore = !recorded && !draft.canRemove(own.id)
    Column(
        modifier = Modifier.testTag("substance_settings_own_${own.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrackTile(settings, own, Modifier.weight(1f)) { onEdit(SubstanceEdit.Track(own.id, !settings.isTracked(own.id))) }
            // A record is a fact that outlives the choice, so a substance with records stays; so
            // does one an earlier stance names, which judged the days it covered.
            MomentumRemoveButton(
                description = stringResource(R.string.checklist_editor_remove, own.label),
                onRemove = { onEdit(SubstanceEdit.RemoveOwn(own.id)) },
                testTag = "substance_settings_remove_${own.id}",
                variant = MomentumButtonVariant.Quiet,
                enabled = !recorded && !stayedAwayBefore,
            )
        }
        NameField(
            name = own.label,
            key = own.id,
            label = stringResource(R.string.checklist_editor_name),
            testTag = "substance_settings_name_${own.id}",
            onName = { name ->
                draft.named(own.id, name)
                name?.let { onEdit(SubstanceEdit.RenameOwn(own.id, it)) }
            },
            settled = draft.nameStored(own.id),
        )
        NoteText(
            text = stringResource(R.string.substance_settings_counted_in, stringResource(own.unit.nameRes)),
            testTag = "substance_settings_unit_${own.id}",
        )
        if (recorded) {
            NoteText(text = stringResource(R.string.substance_settings_keeps_records), testTag = "substance_settings_keep_${own.id}")
        } else if (stayedAwayBefore) {
            NoteText(text = stringResource(R.string.substance_settings_keeps_stance), testTag = "substance_settings_keep_${own.id}")
        }
    }
}

/** Names a new substance and the unit its amounts are counted in; Add puts it after the person's own, tracked. */
@Composable
private fun AddOwnSubstance(draft: SubstanceSettingsDraft) {
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(SubstanceAmountUnit.USES) }
    val trimmed = name.trim()
    fun type(text: String) {
        name = text
        draft.typing(text)
    }
    fun add() {
        if (trimmed.isEmpty()) return
        draft.add(trimmed, unit)
        type("")
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MomentumTextField(
            value = name,
            onValueChange = ::type,
            label = stringResource(R.string.substance_settings_new),
            error = null,
            modifier = Modifier.fillMaxWidth(),
            testTag = NewSubstanceField,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MomentumDropdown(
                label = stringResource(R.string.substance_settings_unit),
                options = SubstanceAmountUnit.entries,
                selected = unit,
                onSelect = { unit = it },
                optionLabel = { stringResource(it.nameRes) },
                modifier = Modifier.weight(1f),
                testTag = "substance_settings_new_unit",
                optionTestTag = { "substance_settings_new_unit_${it.storageId}" },
            )
            MomentumButton(
                text = stringResource(R.string.checklist_editor_add),
                onClick = ::add,
                enabled = trimmed.isNotEmpty(),
                variant = MomentumButtonVariant.Secondary,
                testTag = "substance_settings_add",
            )
        }
    }
}

@Composable
private fun goalSummary(plan: StayAwayPlan?): String {
    val locale = currentLocale()
    return when {
        plan == null -> stringResource(R.string.substance_just_tracking)
        plan.isDaily -> stringResource(R.string.checklist_editor_every_day)
        plan.fixed.isEmpty() -> pluralStringResource(R.plurals.substance_flexible_days, plan.daysPerWeek, plan.daysPerWeek)
        plan.fixed.size == DayOfWeek.entries.size - 1 -> {
            val except = DayOfWeek.entries.single { it !in plan.fixed }
            stringResource(R.string.substance_except_day, except.getDisplayName(TextStyle.FULL, locale))
        }
        else -> {
            val style = if (plan.fixed.size <= 2) TextStyle.FULL else TextStyle.SHORT
            val days = plan.fixed.sorted().joinToString { it.getDisplayName(style, locale) }
            if (plan.flexible == 0) days else pluralStringResource(
                R.plurals.substance_other_days, plan.flexible, days, plan.flexible,
            )
        }
    }
}

@Composable
private fun WeeklyGoalRow(
    settings: SubstanceSettings,
    substance: Substance,
    plan: StayAwayPlan?,
    onChoose: (StayAwayPlan?) -> Boolean,
) {
    val id = substance.id
    val label = substance.label().resolve()
    val identity = settings.presentation(substance)
    var expanded by rememberSaveable(id) { mutableStateOf(false) }
    MomentumPopOut(open = expanded, onClose = { expanded = false }) {
        MomentumDisclosure(
            label = label,
            expanded = expanded,
            onExpandedChange = { expanded = it },
            testTag = "substance_settings_goal_$id",
            modifier = Modifier.revealSetting(substance.label()),
            heading = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    Icon(identity.icon, contentDescription = null, tint = identity.colors.label, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = goalSummary(plan),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (plan == null) MaterialTheme.colorScheme.onSurfaceVariant else identity.colors.label,
                            modifier = Modifier.testTag("substance_settings_summary_$id"),
                        )
                    }
                }
            },
        ) {
            val fixed = plan?.fixed.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.substance_days_per_week), style = MaterialTheme.typography.bodyMedium)
                CountRow(
                    counts = (1..DayOfWeek.entries.size).toList(),
                    chosen = plan?.daysPerWeek ?: 0,
                    testTag = { "substance_settings_count_${id}_$it" },
                    spoken = { pluralStringResource(R.plurals.substance_stat_days_without, it, it) },
                    canChoose = { plan?.isDaily == true || it >= fixed.size },
                    wrapOnNarrowScreens = true,
                    onChoose = { count -> onChoose(StayAwayPlan(count, fixed.takeIf { it.size <= count }.orEmpty())) },
                )
            }
            if (plan?.isDaily != true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.substance_fixed_days), style = MaterialTheme.typography.bodyMedium)
                    WeekdayToggles(
                        chosen = fixed,
                        allowEmpty = true,
                        wrapOnNarrowScreens = true,
                        testTag = { "substance_settings_day_${id}_${it.value}" },
                        onChange = { days -> onChoose(StayAwayPlan(maxOf(plan?.daysPerWeek ?: 0, days.size), days)) },
                    )
                }
            }
            if (plan != null) {
                MomentumButton(
                    text = stringResource(R.string.substance_clear_goal),
                    variant = MomentumButtonVariant.Quiet,
                    testTag = "substance_settings_clear_$id",
                    onClick = { if (onChoose(null)) expanded = false },
                )
            }
        }
    }
}

/** The check-in: its switch, with what Settings has to say about it, and when it asks. */
@Composable
internal fun CheckInEditor(
    checkIn: SubstanceCheckIn,
    bedtime: Bedtime,
    reminderRow: @Composable (SubstanceCheckIn, (Boolean) -> Unit) -> Unit,
    onRemind: (Boolean) -> Unit,
    onChange: (CheckpointTime) -> Unit,
) {
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    if (pickingTime) {
        val time = checkIn.at.on(bedtime)
        SettingsTimePickerDialog(
            initialTime = ReminderTime(time.hour, time.minute),
            onDismiss = { pickingTime = false },
            onConfirm = { chosen ->
                pickingTime = false
                onChange(CheckpointTime.Fixed(LocalTime.of(chosen.hour, chosen.minute)))
            },
        )
    }
    Column(
        modifier = Modifier.testTag("substance_settings_check_in"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        reminderRow(checkIn, onRemind)
        TimeEditor(
            at = checkIn.at,
            today = checkIn.at.on(bedtime),
            testTag = "substance_settings_check_in",
            onChange = { onChange(it); true },
            onPickTime = { pickingTime = true },
        )
    }
}

@Composable
internal fun SubstanceStreak(settings: SubstanceSettings, draft: SubstanceSettingsDraft) {
    val today = draft.today
    val onEdit = draft::edit
    val goal = settings.activeGoalOn(today)
    if (settings.tracked.isEmpty() && goal == null) {
        EditorNote(stringResource(if (LocalCreatingTracker.current) R.string.setup_choose_for_days else R.string.substance_choose_for_goal))
        return
    }
    val resume = goal ?: draft.goalToResume(settings)
    Column(
        modifier = Modifier.testTag("substance_settings_streak"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (settings.tracked.isNotEmpty()) Text(stringResource(R.string.substance_weekly_goals), style = MaterialTheme.typography.titleMedium)
        Column {
            settings.trackedSubstances.forEach { substance ->
                key(substance.id) {
                    WeeklyGoalRow(settings, substance, draft.planInEditor(settings, substance.id)) {
                        onEdit(SubstanceEdit.SetWeeklyGoal(substance.id, it))
                    }
                }
            }
        }
        EditorSwitch(
            label = stringResource(if (resume == SubstanceGoal.Logging) R.string.substance_count_logging else R.string.checklist_settings_rewards),
            checked = goal != null,
            testTag = "substance_settings_rewards",
            onCheckedChange = { enabled -> onEdit(SubstanceEdit.SetGoal(resume.takeIf { enabled })) },
        )
        when (goal) {
            SubstanceGoal.Logging -> {
                if (settings.stayingAway.current.isEmpty()) {
                    EditorNote(stringResource(R.string.substance_daily_entry), testTag = "substance_settings_streak_note")
                } else {
                    EditorNote(stringResource(R.string.substance_settings_streak_note), testTag = "substance_settings_streak_note")
                    MomentumButton(
                        text = stringResource(R.string.substance_count_goals),
                        variant = MomentumButtonVariant.Quiet,
                        testTag = "substance_settings_count_goals",
                        onClick = { onEdit(SubstanceEdit.SetGoal(SubstanceGoal.StayingAway)) },
                    )
                }
            }
            SubstanceGoal.StayingAway -> {
                val exceptionsOnly = settings.exceptionsOnly.on(today)
                MomentumCheckboxRow(
                    checked = exceptionsOnly,
                    onCheckedChange = { onEdit(SubstanceEdit.SetExceptionsOnly(it)) },
                    testTag = "substance_settings_only_uses",
                ) {
                    Text(text = stringResource(R.string.substance_settings_only_uses), style = MaterialTheme.typography.bodyLarge)
                }
                val explanations = listOf(
                    stringResource(R.string.substance_settings_staying_away_note),
                    stringResource(R.string.substance_settings_staying_away_check_in_note),
                )
                ReservedMessage(
                    text = explanations[if (exceptionsOnly) 0 else 1],
                    testTag = "substance_settings_streak_note",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    reserving = explanations,
                )
            }
            null -> Unit
        }
        if (goal != null) SubstanceRewardOptions(settings, today, onEdit)
    }
}

@Composable
private fun SubstanceRewardOptions(settings: SubstanceSettings, today: LocalDate, onEdit: (SubstanceEdit) -> Boolean) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    MomentumPopOut(open = expanded, onClose = { expanded = false }) {
        MomentumDisclosure(
            label = stringResource(R.string.substance_reward_options),
            expanded = expanded,
            onExpandedChange = { expanded = it },
            testTag = "substance_settings_reward_options",
        ) {
            StreakNotes("substance_settings")
            RewardRuleSteppers(requireNotNull(settings.rewards), today, testTag = "substance_settings") { maxPasses, everyKeptDays ->
                onEdit(SubstanceEdit.SetRewardRules(maxPasses, everyKeptDays))
            }
            AwayRuleEditor(
                rule = settings.whenAway.on(today),
                options = listOf(WhenAway.Due, WhenAway.Excused),
                testTag = "substance_settings_away",
                title = stringResource(R.string.checklist_editor_away),
                onChoose = { onEdit(SubstanceEdit.SetWhenAway(it)) },
            )
        }
    }
}

/**
 * Two to a row: a quarter-width tile cannot hold "Benzodiazepines" or "Nikotinbeutel", and sixteen
 * is eight full rows of two.
 */
private const val CatalogueColumns = 2
