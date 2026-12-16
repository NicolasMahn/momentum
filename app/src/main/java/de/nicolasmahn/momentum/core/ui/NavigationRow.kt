package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R

@Composable
internal fun NavigationRow(
    onBack: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val split = LocalPaneSplit.current?.takeIf { it.sideBySide }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            // An action already has breathing room inside its touch target.
            modifier = Modifier.weight(1f).padding(start = 12.dp, end = if (compact && trailing != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (onBack != null) IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.app_back),
                )
            }
            content()
        }
        // Even without actions, keep long names and the Settings search field clear of the hinge.
        if (split != null || trailing != null) {
            val side = if (split == null) Modifier else Modifier.width(split.trailingSize + split.gap).padding(start = split.gap)
            Box(side.padding(end = if (!compact && split == null) 20.dp else 12.dp), contentAlignment = Alignment.CenterEnd) { trailing?.invoke() }
        }
    }
}
