package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumDropdown
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.OtherActivityIcon
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.domain.activity.freshActivityId
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.HiddenFromTheBeginning
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.substances.label
import de.nicolasmahn.momentum.feature.substances.nameRes
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel

/** A configured view switched off in Settings keeps its row and its history. */
internal fun FeatureVisibilitySettings.canCreateActivity(activity: ActivityConfiguration?): Boolean =
    hidden[ViewRef.Feature(DashboardFeature.Activity)] == HiddenFromTheBeginning &&
        activity != null && activity == newInstallationActivity(activity.label)

internal fun FeatureVisibilitySettings.canCreateSubstances(substances: SubstanceSettings): Boolean =
    hidden[ViewRef.Feature(DashboardFeature.Substances)] == HiddenFromTheBeginning && substances == SubstanceSettings()

@Composable
internal fun ActivitySetup(
    activity: ActivityConfiguration,
    onSave: (List<ActivityEdit>) -> ViewWrite,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = linkedMapOf(
        ViewIcon.Dumbbell to stringResource(R.string.builtin_gym),
        ViewIcon.Running to stringResource(R.string.builtin_jogging),
        ViewIcon.Bicycle to stringResource(R.string.builtin_cycling),
        ViewIcon.Bouldering to stringResource(R.string.builtin_bouldering),
    )
    val week = activity.week.current
    var days by rememberSaveable { mutableStateOf(week.chosen.toList()) }
    BuiltInSetup(
        page = SettingsPage.NewActivity,
        colors = activity.presentation().colors,
        initialName = activity.label,
        choices = options.mapKeys { it.key.name },
        newItem = stringResource(R.string.activity_settings_new_activity),
        missing = R.string.builtin_choose_activity,
        extraChanges = days.toSet() != week.chosen,
        stored = activity.activities.isNotEmpty(),
        onSave = { name, selected, own ->
            val ids = mutableSetOf<String>()
            val edits = buildList {
                add(ActivityEdit.Rename(name))
                add(ActivityEdit.SetWeek(week.withDays(days.toSet())))
                fun addActivity(label: String, icon: ViewIcon) {
                    val id = freshActivityId(ids)
                    ids.add(id)
                    add(ActivityEdit.AddActivity(ListedActivity(id, label, icon)))
                }
                options.forEach { (icon, label) -> if (icon.name in selected) addActivity(label, icon) }
                own.entriesToCreate().forEach { addActivity(it, OtherActivityIcon) }
            }
            onSave(edits) in listOf(ViewWrite.Stored, ViewWrite.StoredWithoutAlarm)
        },
        onEnable = onEnable,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
    ) {
        EditorGroup(stringResource(R.string.activity_settings_days_a_week)) {
            WeekdayToggles(days.toSet(), { "new_activity_day_${it.value}" }) {
                days = it.toList()
                true
            }
        }
    }
}

@Composable
internal fun SubstanceSetup(
    substances: SubstanceSettings,
    onSave: (List<SubstanceEdit>) -> Boolean,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // An amount's unit can't change after creation. Keep it with its row even if a row above is cleared.
    var units by rememberSaveable { mutableStateOf(emptyMap<Int, SubstanceAmountUnit>()) }
    val initialName = substances.viewLabel().resolve()
    BuiltInSetup(
        page = SettingsPage.NewSubstances,
        colors = substances.viewIdentity().colors,
        initialName = initialName,
        choices = SubstanceKind.Offered.associate { it.id to it.label().resolve() },
        newItem = stringResource(R.string.substance_settings_new),
        missing = R.string.builtin_choose_substance,
        stored = substances.tracked.isNotEmpty(),
        onSave = { name, selected, own ->
            onSave(newSubstanceEdits(name.takeUnless { it == initialName }, selected, own, units))
        },
        onEnable = onEnable,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        afterField = { index ->
            MomentumDropdown(
                label = stringResource(R.string.substance_settings_unit),
                options = SubstanceAmountUnit.entries,
                selected = units[index] ?: SubstanceAmountUnit.USES,
                onSelect = { units = units + (index to it) },
                optionLabel = { stringResource(it.nameRes) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "new_substances_unit_$index",
            )
        },
    )
}

internal fun newSubstanceEdits(
    name: String?,
    selected: List<String>,
    own: List<String>,
    units: Map<Int, SubstanceAmountUnit>,
): List<SubstanceEdit> = buildList {
    if (name != null) add(SubstanceEdit.Rename(name))
    selected.forEach { add(SubstanceEdit.Track(it, true)) }
    val ids = mutableSetOf<String>()
    own.forEachIndexed { index, text ->
        if (text.isNotBlank()) {
            val id = freshId("sub", ids)
            ids.add(id)
            add(SubstanceEdit.AddOwn(id, text.trim(), units[index] ?: SubstanceAmountUnit.USES))
        }
    }
    add(SubstanceEdit.SetGoal(SubstanceGoal.Logging))
}

@Composable
private fun BuiltInSetup(
    page: SettingsPage,
    colors: ViewColors,
    initialName: String,
    choices: Map<String, String>,
    newItem: String,
    missing: Int,
    stored: Boolean,
    onSave: (String, List<String>, List<String>) -> Boolean,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier,
    extraChanges: Boolean = false,
    afterField: @Composable (Int) -> Unit = {},
    extra: @Composable () -> Unit = {},
) {
    var typedName by rememberSaveable { mutableStateOf<String?>(null) }
    val name = typedName ?: initialName
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var own by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val names = selected.map(choices::getValue) + own.entriesToCreate()
    val hint = when {
        name.isBlank() -> R.string.checklist_editor_name_missing
        names.isEmpty() -> missing
        names.distinctBy(::activityNameKey).size != names.size -> R.string.builtin_duplicate
        else -> null
    }
    val tag = page.key
    // Settings and visibility are separate writes. A retry only needs the second one.
    SetupFrame(
        testTag = tag,
        pageKey = tag,
        colors = colors,
        unsavedWork = !stored && (name != initialName || names.isNotEmpty() || extraChanges),
        discard = DiscardQuestion(stringResource(R.string.core_discard_title), stringResource(R.string.core_discard_message)),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = if (failed && !stored) BarLine(stringResource(R.string.settings_error_features), "${tag}_error") else null,
        createLabel = stringResource(if (stored) R.string.builtin_retry else R.string.builtin_create),
        canCreate = stored || hint == null,
        onCreate = {
            val saved = stored || onSave(name.trim(), selected, own)
            failed = !saved || !onEnable()
        },
        modifier = modifier,
        hint = hint?.let { BarLine(stringResource(it), "${tag}_hint") },
    ) {
        if (stored) {
            EditorNote(stringResource(R.string.builtin_saved_hidden, initialName))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                MomentumTextField(
                    value = name,
                    onValueChange = { typedName = it },
                    label = stringResource(R.string.checklist_editor_name),
                    error = if (name.isBlank()) stringResource(R.string.checklist_editor_name_missing) else null,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "${tag}_name",
                )
                MomentumTileGrid(choices.keys.toList(), columns = 2) { id, tile ->
                    MomentumChoiceTile(
                        label = choices.getValue(id),
                        selected = id in selected,
                        onClick = { selected = if (id in selected) selected - id else selected + id },
                        modifier = tile,
                        role = Role.Checkbox,
                        testTag = "${tag}_$id",
                    )
                }
                GrowingFields(own, { own = it }, newItem, "${tag}_own", afterField = afterField)
                extra()
            }
        }
    }
}
