package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** WindowManager reports the fold in window pixels, including any strip hidden by the hinge. */
internal data class WindowFold(val vertical: Boolean, val start: Int, val end: Int, val separating: Boolean)

/**
 * The right or bottom edge stays put when a screen adds a header. Measure from there so the
 * calendar and the editor still meet at the physical fold, even with a warning above them.
 */
internal data class PaneSplit(
    val sideBySide: Boolean,
    val trailingSize: Dp,
    val gap: Dp,
    val atFold: Boolean,
)

internal val LocalPaneSplit = compositionLocalOf<PaneSplit?> { null }

/** Global notices follow the physical book fold even when Settings chooses its own sidebar width. */
internal val LocalNoticePadding = compositionLocalOf { PaddingValues(0.dp) }

/** A dialog owns a separate Android window. Its anchor survives pinning Home beside the editor. */
internal data class DialogPane(val sideBySide: Boolean, val extent: Dp, val offset: Dp)

internal val LocalDialogPane = compositionLocalOf<DialogPane?> { null }

internal val PageWidth = 600.dp
private val PaneMinimum = 320.dp
private val Gutter = 16.dp

internal data class WindowPages(
    val split: PaneSplit? = null,
    val margins: PaddingValues = PaddingValues(0.dp),
    val widthLimit: Dp = PageWidth,
    val dialogPane: DialogPane? = null,
)

/** A flat window gets two pages only if both are useful. A flat horizontal crease is one surface. */
internal fun windowPages(
    width: Dp,
    height: Dp,
    foldVertical: Boolean? = null,
    foldStart: Dp = 0.dp,
    foldEnd: Dp = 0.dp,
    separating: Boolean = false,
    keyboardOpen: Boolean = false,
): WindowPages {
    if (foldVertical != null && (foldVertical || separating)) {
        val extent = if (foldVertical) width else height
        if (foldStart > 0.dp && foldEnd >= foldStart && foldEnd < extent) {
            val before = (foldStart - Gutter / 2).coerceAtLeast(0.dp)
            val after = (extent - foldEnd - Gutter / 2).coerceAtLeast(0.dp)
            val minimum = if (foldVertical) 280.dp else 200.dp
            // In tabletop posture the keyboard covers the controls on the lower half. Give
            // the editor the upper half until it closes. Keep a narrow, off-centre hinge clear too.
            val useTop = !foldVertical && keyboardOpen && before >= minimum
            val trailingDialog = DialogPane(foldVertical, after, (extent - after) / 2)
            if (before >= minimum && after >= minimum && !useTop) {
                return WindowPages(
                    split = PaneSplit(foldVertical, after, extent - before - after, atFold = true),
                    widthLimit = width,
                    dialogPane = trailingDialog,
                )
            }
            if (separating) {
                val margins = when {
                    foldVertical && before >= after -> PaddingValues.Absolute(right = extent - before)
                    foldVertical -> PaddingValues.Absolute(left = extent - after)
                    before >= after || useTop -> PaddingValues.Absolute(bottom = extent - before)
                    else -> PaddingValues.Absolute(top = extent - after)
                }
                return WindowPages(
                    margins = margins,
                    dialogPane = if (before >= after || useTop) DialogPane(foldVertical, before, (before - extent) / 2) else trailingDialog,
                )
            }
        }
    }
    if (width < PaneMinimum * 2 + Gutter || width < height) return WindowPages()
    val limit = minOf(width, PageWidth * 2)
    return WindowPages(
        split = PaneSplit(sideBySide = true, (limit - Gutter) / 2, Gutter, atFold = false),
        widthLimit = limit,
    )
}

/** Settings sizes the list to its labels and leaves the rest to the form, even across a crease. */
internal fun settingsPages(width: Dp): WindowPages {
    if (width < 640.dp) return WindowPages()
    val limit = minOf(width, PageWidth * 2)
    val sidebar = (limit * 0.32f).coerceIn(264.dp, 304.dp)
    return WindowPages(
        split = PaneSplit(sideBySide = true, trailingSize = limit - sidebar, gap = 0.dp, atFold = false),
        widthLimit = limit,
    )
}

/** Keep a single composition while a device changes size, density or posture. */
@Composable
internal fun MomentumWindow(
    fold: WindowFold? = null,
    settings: Boolean = false,
    content: @Composable () -> Unit,
) {
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(safe),
        contentAlignment = Alignment.TopCenter,
    ) {
        val density = LocalDensity.current
        val origin = if (fold?.vertical == true) safe.getLeft(density, LocalLayoutDirection.current) else safe.getTop(density)
        val window = windowPages(
            width = maxWidth,
            height = maxHeight,
            foldVertical = fold?.vertical,
            foldStart = with(density) { ((fold?.start ?: 0) - origin).toDp() },
            foldEnd = with(density) { ((fold?.end ?: 0) - origin).toDp() },
            separating = fold?.separating == true,
            keyboardOpen = fold?.vertical == false && WindowInsets.ime.getBottom(density) > safe.getBottom(density),
        )
        val pages = if (settings) settingsPages(maxWidth) else window
        val inset = (maxWidth - pages.widthLimit).coerceAtLeast(0.dp) / 2
        val book = window.split?.takeIf { it.atFold && it.sideBySide }
        val noticePadding = when {
            book != null -> PaddingValues.Absolute(right = (book.trailingSize + book.gap - inset).coerceAtLeast(0.dp))
            // Ordinary screens already apply these margins when just one page is usable.
            settings && fold?.vertical == true -> window.margins
            else -> PaddingValues(0.dp)
        }
        Box(
            Modifier.padding(pages.margins).consumeWindowInsets(pages.margins)
                .widthIn(max = pages.widthLimit).fillMaxSize(),
        ) {
            // The controls respect the safe area. The rail itself continues under both system bars.
            if (settings && pages.split != null) {
                val sidebar = MaterialTheme.colorScheme.surfaceContainerLowest
                Spacer(
                    Modifier.matchParentSize().firstPane(pages.split).drawBehind {
                        val left = if (inset == 0.dp) safe.getLeft(this, layoutDirection).toFloat() else 0f
                        val top = safe.getTop(this).toFloat()
                        drawRect(
                            color = sidebar,
                            topLeft = Offset(-left, -top),
                            size = Size(size.width + left, size.height + top + safe.getBottom(this)),
                        )
                    },
                )
            }
            CompositionLocalProvider(
                LocalPaneSplit provides pages.split,
                LocalNoticePadding provides noticePadding,
                LocalDialogPane provides window.dialogPane,
                content = content,
            )
        }
    }
}

/** For two independently laid-out surfaces, e.g. Home alongside a pinned tracker. */
internal fun Modifier.firstPane(split: PaneSplit): Modifier =
    if (split.sideBySide) absolutePadding(right = split.trailingSize + split.gap)
    else absolutePadding(bottom = split.trailingSize + split.gap)

internal fun BoxScope.lastPane(split: PaneSplit): Modifier =
    Modifier.align(AbsoluteAlignment.BottomRight).then(
        if (split.sideBySide) Modifier.width(split.trailingSize) else Modifier.height(split.trailingSize),
    )
