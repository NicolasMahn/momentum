package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumDialog
import de.nicolasmahn.momentum.core.ui.MomentumDialogAction
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import kotlinx.coroutines.flow.drop

/** Keep even incomplete edits outside the dialog window, which can change when a fold opens. */
@Composable
internal fun CompactTimePicker(
    initialTime: ReminderTime,
    onDismiss: () -> Unit,
    onConfirm: (ReminderTime) -> Unit,
) {
    var hours by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val hour = formatTime(initialTime).substringBefore(':')
        mutableStateOf(TextFieldValue(hour, TextRange(0, hour.length)))
    }
    var minutes by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(formatTime(initialTime).substringAfter(':')))
    }
    var editingMinutes by rememberSaveable { mutableStateOf(false) }
    // Select a pair only when moving to the other field. Restoration keeps a partial edit's caret.
    LaunchedEffect(Unit) {
        snapshotFlow { editingMinutes }.drop(1).collect { minute ->
            hours = hours.copy(selection = if (minute) TextRange.Zero else TextRange(0, hours.text.length))
            minutes = minutes.copy(selection = if (minute) TextRange(0, minutes.text.length) else TextRange.Zero)
        }
    }
    val hour = hours.timePart(23)
    val minute = minutes.timePart(59)
    val time = if (hour != null && minute != null) ReminderTime(hour, minute) else null
    MomentumDialog(
        onDismissRequest = onDismiss,
        confirm = MomentumDialogAction(
            text = stringResource(R.string.settings_ok),
            onClick = { time?.let(onConfirm) },
            enabled = time != null,
        ),
        dismiss = MomentumDialogAction(stringResource(R.string.settings_cancel), onDismiss),
    ) {
        val hourFocus = remember { FocusRequester() }
        val minuteFocus = remember { FocusRequester() }
        val initialFocus = remember { if (editingMinutes) minuteFocus else hourFocus }
        Row(Modifier.widthIn(max = 232.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MomentumTextField(
                value = hours,
                onValueChange = { hours = it },
                label = stringResource(R.string.settings_time_hour),
                error = if (hour == null) stringResource(R.string.settings_time_hour_range) else null,
                modifier = Modifier.weight(1f).focusRequester(hourFocus)
                    .onFocusChanged { if (it.isFocused) editingMinutes = false },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                testTag = "clock_hour",
            )
            MomentumTextField(
                value = minutes,
                onValueChange = { minutes = it },
                label = stringResource(R.string.settings_time_minute),
                error = if (minute == null) stringResource(R.string.settings_time_minute_range) else null,
                modifier = Modifier.weight(1f).focusRequester(minuteFocus)
                    .onFocusChanged { if (it.isFocused) editingMinutes = true },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                testTag = "clock_minute",
            )
        }
        // Moving focus only on Next or a tap keeps fast keystrokes in the intended field.
        LaunchedEffect(Unit) { initialFocus.requestFocus() }
    }
}

private fun TextFieldValue.timePart(max: Int): Int? =
    text.toIntOrNull()?.takeIf { text.length <= 2 && text.all(Char::isDigit) && it in 0..max }
