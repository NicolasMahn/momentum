package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumTabs
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.Mo
import de.nicolasmahn.momentum.feature.mo.MoLook

private enum class StartTab(val title: Int, val tag: String) {
    Scratch(R.string.settings_scratch, "start_scratch"),
    Examples(R.string.settings_examples, "start_examples"),
}

@Composable
internal fun FirstStart(
    onRestore: () -> Unit,
    onExampleCreate: (ExampleSetup) -> Boolean,
    onRunning: (() -> Unit)?,
    returningFromRunning: Boolean,
    picker: @Composable () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(if (returningFromRunning) StartTab.Examples else StartTab.Scratch) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Mo(look = MoLook(state = MoState.Blazing), modifier = Modifier.size(64.dp))
        Text(
            stringResource(if (tab == StartTab.Examples) R.string.examples_friends else R.string.settings_first_question),
            style = MaterialTheme.typography.titleLarge,
        )
    }
    MomentumTabs(
        tabs = StartTab.entries,
        selected = tab,
        onSelect = { tab = it },
        label = { stringResource(it.title) },
        testTag = { it.tag },
    )
    when (tab) {
        StartTab.Scratch -> {
            picker()
            MomentumButton(
                text = stringResource(R.string.settings_first_restore),
                variant = MomentumButtonVariant.Quiet,
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_restore",
            )
        }
        StartTab.Examples -> ExampleSetups(onCreate = onExampleCreate, onRunning = onRunning)
    }
}
