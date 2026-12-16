package de.nicolasmahn.momentum.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.persistence.backup.DurableBackupManager

@Composable
internal fun HomeBackupPrompt(state: AppState, todayKey: String, onOpenSettings: () -> Unit) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val manager = remember(context) { DurableBackupManager.get(context) }
    val status by manager.status.collectAsState()
    if (status.configured || status.error != null) return

    var due by remember(manager, state, todayKey) { mutableStateOf(manager.prompts.due(state, todayKey)) }
    val prompt = due ?: return
    fun answer() {
        manager.prompts.answer(prompt)
        due = null
    }
    BackupPromptActions(
        last = prompt.last,
        onDismiss = ::answer,
        onOpen = {
            answer()
            onOpenSettings()
        },
    )
}

@Composable
internal fun BackupPromptActions(last: Boolean, onDismiss: () -> Unit, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_backup_warning_setup), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            MomentumButton(
                text = stringResource(if (last) R.string.backup_prompt_stop else R.string.backup_prompt_later),
                onClick = onDismiss,
                variant = MomentumButtonVariant.Quiet,
                testTag = "backup_prompt_dismiss",
            )
            MomentumButton(
                text = stringResource(R.string.backup_prompt_setup),
                onClick = onOpen,
                modifier = Modifier.weight(1f),
                testTag = "backup_prompt_setup",
            )
        }
    }
}
