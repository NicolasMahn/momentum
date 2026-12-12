package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.MomentumBarAction
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.ViewColors

/** Creation uses the editor's scroll, keyboard, action bar and discard guard on a single page. */
@Composable
internal fun SetupFrame(
    testTag: String,
    pageKey: String,
    colors: ViewColors,
    unsavedWork: Boolean,
    discard: DiscardQuestion,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    error: BarLine?,
    createLabel: String,
    canCreate: Boolean,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    hint: BarLine? = null,
    scrollKey: String = "",
    barButton: BarButton? = null,
    content: @Composable () -> Unit,
) {
    ViewSettingsFrame(
        testTag = testTag,
        pageKey = pageKey,
        scrollKey = scrollKey,
        barButton = barButton,
        colors = colors,
        parts = listOf(ChecklistPage.Items),
        selected = ChecklistPage.Items,
        onSelect = {},
        partTestTag = { testTag },
        unsavedWork = unsavedWork,
        discard = discard,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = error,
        delete = null,
        buttons = {
            MomentumBarAction(
                text = createLabel,
                onClick = onCreate,
                ready = canCreate,
                testTag = "${testTag}_create",
            )
        },
        modifier = modifier,
        hint = hint,
        part = { content() },
    )
}

/** Keep an empty row after the last entry. Clearing an earlier row must never move keyboard focus. */
@Composable
internal fun GrowingFields(
    values: List<String>,
    onChange: (List<String>) -> Unit,
    label: String,
    testTag: String,
    modifier: Modifier = Modifier,
    limit: Int = Int.MAX_VALUE,
    error: (String) -> String? = { null },
    afterField: @Composable (Int) -> Unit = {},
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val count = if (values.lastOrNull()?.isEmpty() == true) values.size else (values.size + 1).coerceAtMost(limit)
        repeat(count) { index ->
            val text = values.getOrNull(index).orEmpty()
            MomentumTextField(
                value = text,
                onValueChange = { typed ->
                    onChange(values.toMutableList().apply {
                        if (index == size) add(typed) else this[index] = typed
                    })
                },
                label = label,
                error = error(text),
                modifier = Modifier.fillMaxWidth(),
                testTag = "${testTag}_$index",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = if (index + 1 == limit) ImeAction.Done else ImeAction.Next,
                ),
            )
            if (text.isNotBlank()) afterField(index)
        }
    }
}

internal fun List<String>.entriesToCreate(): List<String> = map { it.trim() }.filter { it.isNotEmpty() }
