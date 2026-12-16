package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import de.nicolasmahn.momentum.feature.mo.MoAspectRatio

@Composable
internal fun SetupCompanion() {
    BoxWithConstraints(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth * 0.7f, maxHeight * MoAspectRatio)
        Mo(look = MoLook(state = MoState.Blazing), modifier = Modifier.size(width, width / MoAspectRatio))
    }
}

@Composable
internal fun FirstStart(
    onRestore: () -> Unit,
    onChooseExample: (Example) -> Unit,
    offerActivity: Boolean,
    onScratch: () -> Unit,
    modifier: Modifier = Modifier,
    showMo: Boolean = true,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp)) {
        // Keep both exits within reach when the examples need to scroll.
        Column(
            modifier = Modifier.weight(1f).padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showMo) Mo(
                look = MoLook(state = MoState.Blazing),
                modifier = Modifier.padding(top = 8.dp, bottom = 18.dp).size(112.dp),
            )
            Text(
                stringResource(R.string.examples_question),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            ExampleChoices(onChoose = onChooseExample, offerActivity = offerActivity)
        }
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

/** Examples use the same editors and switches as the first saved list, with one explicit commit. */
@Composable
internal fun SetupOverview(
    hasEntries: Boolean,
    onAdd: () -> Unit,
    onHome: () -> Unit,
    preview: ExamplePreview?,
    modifier: Modifier = Modifier,
    entries: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Column(
            modifier = Modifier.weight(1f).padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (preview != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = preview.onBack, modifier = Modifier.testTag("example_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.app_back))
                    }
                    FriendPortrait(preview.example.friend, Modifier.size(56.dp))
                    Text(stringResource(preview.example.title), style = MaterialTheme.typography.headlineSmall)
                }
            } else if (hasEntries) {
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
            if (hasEntries) entries()
            if (preview?.example == Example.Sam) {
                EditorNote(stringResource(R.string.example_strength_source))
            }
        }
        MomentumButton(
            text = if (preview == null) stringResource(R.string.setup_home)
                else stringResource(R.string.examples_create, preview.selectedCount),
            icon = Icons.Rounded.Home,
            onClick = onHome,
            enabled = preview == null || preview.selectedCount > 0,
            modifier = Modifier.fillMaxWidth(),
            testTag = if (preview == null) "setup_home" else "example_create",
        )
    }
}
