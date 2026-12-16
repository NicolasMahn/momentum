package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.core.ui.MomentumCardColors
import de.nicolasmahn.momentum.core.ui.MomentumCardDefaults
import de.nicolasmahn.momentum.core.ui.theme.MomentumTransparent

@Composable
internal fun SettingsSidebar(
    query: String?,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val scroll = key(query) { rememberScrollState() }
    Column(Modifier.fillMaxSize().imePadding()) {
        header()
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .testTag("settings_sidebar")
                .scrollIndicator(scroll, MaterialTheme.colorScheme.onSurfaceVariant)
                .verticalScroll(scroll)
                .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) { content() }
    }
}

/** Keep the thumb visible between gestures so a clipped list is discoverable. */
private fun Modifier.scrollIndicator(scroll: ScrollState, ink: Color) = drawWithContent {
    drawContent()
    val range = scroll.maxValue
    if (range <= 0 || range == Int.MAX_VALUE || size.height == 0f) return@drawWithContent
    val thumb = (size.height * size.height / (size.height + range))
        .coerceIn(minOf(32.dp.toPx(), size.height), size.height)
    val top = (size.height - thumb) * scroll.value / range
    drawRoundRect(
        color = ink,
        alpha = 0.65f,
        topLeft = Offset(size.width - 6.dp.toPx(), top),
        size = Size(3.dp.toPx(), thumb),
        cornerRadius = CornerRadius(2.dp.toPx()),
    )
}

@Composable
internal fun SettingsSidebarItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    note: (@Composable () -> Unit)? = null,
) {
    val view = LocalViewColors.current
    val item = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) item.bringIntoView() }
    // Reserve the same footprint for every row so choosing another never shifts the list.
    MomentumCard(
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(item),
        onClick = onClick,
        selected = selected,
        colors = MomentumCardColors(
            container = MomentumTransparent,
            content = view.label,
            border = MomentumTransparent,
            ledge = MomentumTransparent,
        ),
        selectedColors = MomentumCardDefaults.selectedColors().copy(content = view.label),
        testTag = testTag,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                note?.invoke()
            }
        }
    }
}
