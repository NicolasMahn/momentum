package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/** One action in a [MomentumDialog]: always a [MomentumButton], never a bare piece of text. */
internal data class MomentumDialogAction(
    val text: String,
    val onClick: () -> Unit,
    /** Error-colored, for an action that throws work away. Never the view's own identity. */
    val destructive: Boolean = false,
    val testTag: String? = null,
    /** False while the dialog still lacks what the action needs, such as a chosen day. */
    val enabled: Boolean = true,
)

internal object MomentumDialogDefaults {
    /** The same radius family as [MomentumButton] and [MomentumCard], so one app, one shape. */
    val CornerRadius = MomentumButtonDefaults.CornerRadius
    val ContentSpacing = 10.dp
    val ShortWindowHeight = 460.dp
}

/**
 * The single dialog surface of the app: container, shape, type scale and buttons are decided here
 * so no screen has to reassemble a Material `AlertDialog` and drift.
 *
 * A dialog is a real interruption, so the app keeps very few of them. Day edits never confirm —
 * removal is the two-step [MomentumRemoveButton] instead. What is left is only: guarding unsaved
 * work before it is thrown away, an irreversible bulk action such as restoring a backup over every
 * current record, and help the user asked for.
 *
 * Inside a [ViewTheme] the buttons take the view's identity, exactly like the rest of that screen.
 * [message] is the plain body; [content] adds richer body content under it, such as a scrollable
 * explanation with links. [modifier] lands on the dialog node, where a screen's own test tag goes.
 */
@Composable
internal fun MomentumDialog(
    onDismissRequest: () -> Unit,
    confirm: MomentumDialogAction,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    dismiss: MomentumDialogAction? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val pane = LocalDialogPane.current
    // On a phone turned sideways the keyboard can leave only one row for a field and its actions.
    val window = LocalWindowInfo.current.containerDpSize
    if (pane == null && title == null && message == null && content != null &&
        window.width >= 520.dp && window.height < MomentumDialogDefaults.ShortWindowHeight
    ) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(
                modifier = modifier.widthIn(max = 560.dp).safeDrawingPadding(),
                shape = RoundedCornerShape(MomentumDialogDefaults.CornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f, fill = false), content = content)
                    dismiss?.let { DialogAction(it) }
                    DialogAction(confirm)
                }
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.fitDialog(pane),
        shape = RoundedCornerShape(MomentumDialogDefaults.CornerRadius),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = title?.let {
            { Text(text = it, style = MaterialTheme.typography.titleLarge) }
        },
        text = if (message != null || content != null) {
            {
                Column(
                    verticalArrangement = Arrangement.spacedBy(
                        MomentumDialogDefaults.ContentSpacing,
                    ),
                ) {
                    if (message != null) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    }
                    content?.invoke(this)
                }
            }
        } else {
            null
        },
        confirmButton = {
            PositionDialog(pane)
            DialogAction(confirm)
        },
        dismissButton = dismiss?.let { { DialogAction(it) } },
    )
}

/**
 * The dialog without actions or a way out, for the moments in which the app must not be touched,
 * such as while a restore replaces every record. It wears the same container and shape as
 * [MomentumDialog]. The caller removes it when the work is over; back and outside taps do nothing.
 */
@Composable
internal fun MomentumBlockingDialog(
    message: String,
    modifier: Modifier = Modifier,
) {
    val pane = LocalDialogPane.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        PositionDialog(pane)
        Surface(
            modifier = modifier.fitDialog(pane),
            shape = RoundedCornerShape(MomentumDialogDefaults.CornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(text = message, modifier = Modifier.padding(BlockingDialogPadding))
        }
    }
}

private val BlockingDialogPadding = 24.dp

internal fun Modifier.fitDialog(pane: DialogPane?): Modifier = when {
    pane == null -> this
    pane.sideBySide -> widthIn(max = pane.extent - 24.dp)
    else -> heightIn(max = pane.extent - 24.dp)
}

/** Move the window itself so the outside-tap area and the visible dialog stay together. */
@Composable
internal fun PositionDialog(pane: DialogPane?) {
    if (pane == null) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val offset = with(LocalDensity.current) { pane.offset.roundToPx() }
    DisposableEffect(window, pane.sideBySide, offset) {
        val originalX = window.attributes.x
        val originalY = window.attributes.y
        window.attributes = window.attributes.apply {
            if (pane.sideBySide) x = offset else y = offset
        }
        onDispose {
            window.attributes = window.attributes.apply {
                x = originalX
                y = originalY
            }
        }
    }
}

@Composable
private fun DialogAction(action: MomentumDialogAction) {
    MomentumButton(
        text = action.text,
        onClick = action.onClick,
        variant = MomentumButtonVariant.Quiet,
        colors = if (action.destructive) {
            MomentumButtonDefaults.destructiveColors()
        } else {
            MomentumButtonDefaults.colors(MomentumButtonVariant.Quiet)
        },
        enabled = action.enabled,
        testTag = action.testTag,
    )
}
