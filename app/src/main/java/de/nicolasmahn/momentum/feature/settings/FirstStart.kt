package de.nicolasmahn.momentum.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.FriendPortrait
import de.nicolasmahn.momentum.feature.mo.Mo
import de.nicolasmahn.momentum.feature.mo.MoLook

@Composable
internal fun FirstStart(
    onRestore: () -> Unit,
    onExampleCreate: (example: ExampleSetup, customize: Boolean) -> Boolean,
    onRunning: (() -> Unit)?,
    onScratch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf<Example?>(null) }
    val example = selected
    val listScroll = rememberScrollState()
    BackHandler(enabled = example != null) { selected = null }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp)) {
        // Keep the way to start from scratch within reach even if the friends need to scroll.
        Column(
            modifier = Modifier.weight(1f)
                .padding(bottom = 16.dp)
                .verticalScroll(if (example == null) listScroll else rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (example == null) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Mo(look = MoLook(state = MoState.Blazing), modifier = Modifier.padding(bottom = 22.dp).size(112.dp))
                    Text(
                        stringResource(R.string.examples_question),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.examples_browse),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExampleChoices(onChoose = { selected = it }, onRunning = onRunning)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = { selected = null }, modifier = Modifier.testTag("example_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.app_back))
                    }
                    FriendPortrait(example.friend, Modifier.size(56.dp))
                    Text(stringResource(example.title), style = MaterialTheme.typography.titleLarge)
                }
                key(example) { ExampleSelection(example, onExampleCreate) }
            }
        }
        if (example == null) {
            MomentumButton(
                text = stringResource(R.string.settings_scratch),
                onClick = onScratch,
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_scratch",
            )
            MomentumButton(
                text = stringResource(R.string.settings_first_restore),
                onClick = onRestore,
                variant = MomentumButtonVariant.Quiet,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_restore",
            )
        }
    }
}

/** The first save is complete. These rows reopen the same editors as Settings. */
@Composable
internal fun SetupOverview(
    hasEntries: Boolean,
    onAdd: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
    entries: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Column(
            modifier = Modifier.weight(1f).padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (hasEntries) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 12.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(28.dp))
                    Text(
                        stringResource(R.string.setup_saved),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            MomentumButton(
                text = stringResource(if (hasEntries) R.string.setup_more else R.string.settings_new),
                icon = Icons.Rounded.Add,
                onClick = onAdd,
                variant = MomentumButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth(),
                testTag = "settings_new",
            )
            if (hasEntries) {
                Text(
                    stringResource(R.string.setup_saved_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
                entries()
            }
        }
        MomentumButton(
            text = stringResource(R.string.setup_home),
            icon = Icons.Rounded.Home,
            onClick = onHome,
            modifier = Modifier.fillMaxWidth(),
            testTag = "setup_home",
        )
    }
}
