package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One scroll on the cover, two independent scrolls when open. Both slots stay in composition:
 * only their measurement and placement change, so resizing keeps focus and unsaved form state.
 * A day starts with its editor on the phone and keeps history on the left or above a fold.
 */
@Composable
internal fun MomentumPanes(
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    verticalPadding: Dp = 6.dp,
    scroll: ScrollState = rememberScrollState(),
    detailFirst: Boolean = false,
    leading: @Composable ColumnScope.() -> Unit,
    detail: @Composable ColumnScope.() -> Unit,
) {
    val split = LocalPaneSplit.current
    val leadingScroll = rememberScrollState()
    val page = modifier.fillMaxSize().imePadding()
    val whole = if (split == null) page.verticalScroll(scroll) else page
    val arrangement = Arrangement.spacedBy(spacing)

    @Composable
    fun Pane(state: ScrollState, content: @Composable ColumnScope.() -> Unit) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .then(if (split == null) Modifier else Modifier.verticalScroll(state))
                .padding(horizontal = 16.dp, vertical = if (split == null) 0.dp else verticalPadding),
            verticalArrangement = arrangement,
            content = content,
        )
    }

    Layout(
        modifier = whole,
        content = {
            // Keep the phone's reading order in the semantics tree. These slots never move
            // in composition, even when the editor moves to the right of the calendar.
            if (detailFirst) Pane(scroll, detail)
            Pane(leadingScroll, leading)
            if (!detailFirst) Pane(scroll, detail)
        },
    ) { (first, second), constraints ->
        val width = constraints.maxWidth
        if (split == null) {
            val child = Constraints(maxWidth = width)
            val a = first.measure(child)
            val b = second.measure(child)
            val top = verticalPadding.roundToPx()
            val gap = if (a.height == 0 || b.height == 0) 0 else spacing.roundToPx()
            val height = top * 2 + a.height + gap + b.height + (spacing + 8.dp).roundToPx()
            layout(width, constraints.constrainHeight(height)) {
                a.place(0, top)
                b.place(0, top + a.height + gap)
            }
        } else {
            val height = constraints.maxHeight
            val across = split.sideBySide
            val trailing = split.trailingSize.roundToPx().coerceAtMost(if (across) width else height)
            val gap = split.gap.roundToPx()
            val right = if (across) width - trailing else 0
            val bottom = if (across) 0 else height - trailing
            val firstWidth = if (across) (right - gap).coerceAtLeast(0) else width
            val firstHeight = if (across) height else (bottom - gap).coerceAtLeast(0)
            val start = if (detailFirst) second else first
            val end = if (detailFirst) first else second
            // A calendar has seven columns of square days. On a short half-screen keep all
            // four weeks above the hinge, until shrinking further would cost touch area.
            val limit = if (detailFirst) {
                (firstHeight * 3 / 2).coerceIn(420.dp.roundToPx(), PageWidth.roundToPx())
            } else PageWidth.roundToPx()
            val a = start.measure(Constraints(maxWidth = minOf(firstWidth, limit), maxHeight = firstHeight))
            val b = end.measure(Constraints(maxWidth = minOf(width - right, 520.dp.roundToPx()), maxHeight = height - bottom))
            layout(width, height) {
                a.place((firstWidth - a.width) / 2, if (detailFirst) (firstHeight - a.height) / 2 else 0)
                b.place(right + (width - right - b.width) / 2, bottom + if (detailFirst) (height - bottom - b.height) / 2 else 0)
            }
        }
    }
}

/** Home and Settings can keep a list beside a full screen. Neither child should split again. */
@Composable
internal fun SupportingPane(
    show: Boolean,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val split = LocalPaneSplit.current
    val pair = split?.takeIf { show }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPaneSplit provides if (pair == null) split else null) {
            if (pair != null) {
                Box(Modifier.firstPane(pair).fillMaxSize()) { leading() }
            }
            Column(
                modifier = (if (pair == null) Modifier else lastPane(pair)).fillMaxSize(),
                content = content,
            )
        }
    }
}
