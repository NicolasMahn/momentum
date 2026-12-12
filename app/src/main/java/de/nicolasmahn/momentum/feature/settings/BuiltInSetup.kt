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
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.feature.substances.label
import de.nicolasmahn.momentum.feature.substances.nameRes
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel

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
    val choices = SubstanceKind.Offered.associate { it.id to it.label().resolve() }
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var own by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val names = selected.map(choices::getValue) + own.entriesToCreate()
    BuiltInSetup(
        page = SettingsPage.NewSubstances,
        colors = substances.viewIdentity().colors,
        initialName = initialName,
        changes = names.isNotEmpty(),
        waitingFor = when {
            names.isEmpty() -> R.string.builtin_choose_substance
            names.distinctBy(::activityNameKey).size != names.size -> R.string.builtin_duplicate
            else -> null
        },
        stored = substances.tracked.isNotEmpty(),
        onSave = { name -> onSave(newSubstanceEdits(name.takeUnless { it == initialName }, selected, own, units)) },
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
        GrowingFields(own, { own = it }, stringResource(R.string.substance_settings_new), "new_substances_own") { index ->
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
internal fun BuiltInSetup(
    page: SettingsPage,
    colors: ViewColors,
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
    scrollKey: String = "",
    barButton: BarButton? = null,
    content: @Composable () -> Unit,
) {
    var typedName by rememberSaveable { mutableStateOf<String?>(null) }
    val name = typedName ?: initialName
    var failed by rememberSaveable { mutableStateOf(false) }
    val hint = when {
        stored -> null
        name.isBlank() -> R.string.checklist_editor_name_missing
        else -> waitingFor
    }
    val tag = page.key
    // Settings and visibility are separate writes. A retry only needs the second one.
    SetupFrame(
        testTag = tag,
        scrollKey = scrollKey,
        pageKey = tag,
        colors = colors,
        unsavedWork = !stored && (name != initialName || changes),
        discard = DiscardQuestion(stringResource(R.string.core_discard_title), stringResource(R.string.core_discard_message)),
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = if (failed && !stored && barButton == null) BarLine(stringResource(R.string.settings_error_features), "${tag}_error") else null,
        createLabel = stringResource(if (stored) R.string.builtin_retry else R.string.builtin_create),
        barButton = barButton,
        canCreate = hint == null,
        onCreate = {
            val saved = stored || onSave(name.trim())
            failed = !saved || !onEnable()
        },
        modifier = modifier,
        hint = hint?.let { BarLine(stringResource(it), "${tag}_hint") },
    ) {
        if (stored) {
            EditorNote(stringResource(R.string.builtin_saved_hidden, initialName))
        } else if (barButton != null) {
            content()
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
                content()
            }
        }
    }
}
