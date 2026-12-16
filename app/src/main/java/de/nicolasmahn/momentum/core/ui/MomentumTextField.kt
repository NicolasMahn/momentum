package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * A single-line field whose error speaks in the label's place. A supporting line would either grow
 * the field when it appears or, reserved in advance, leave a permanent gap under a valid one; the
 * label already has a line, so the error borrows it and nothing around the field ever moves. An
 * error is read whole: it keeps the label's minimized size even while it rests inside an empty,
 * unfocused field, where a plain label is set large.
 *
 * The error is also the field's accessibility error and a polite live region, so TalkBack says it
 * when it appears. [testTag] lands on the text field itself, so tests type into and read from the
 * same node. A field that only shows what cannot be changed here is not [enabled]; nothing can
 * scroll its line then, so it wraps and shows all of its text. A number with a [suffix] is set
 * against it with [textAlign] at the end, so "200 %" reads as one value.
 *
 * [maxLines] lets a longer prompt wrap. Keep it stable while editing so Compose can restore
 * the field's scroll direction.
 *
 * A [placeholder] is what an empty field means, such as "No unit", so it shows greyed whether or
 * not the field is focused, with the label small above it. Material shows a placeholder only while
 * the field is focused; unfocused, [ShownWhileEmpty] draws it as the field's text instead, which
 * lifts the label the same way and leaves the value empty.
 */
@Composable
internal fun MomentumTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    enabled: Boolean = true,
    placeholder: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    suffix: String? = null,
    textAlign: TextAlign = TextAlign.Start,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    maxLines: Int = 1,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = LocalTextStyle.current.copy(textAlign = textAlign),
        modifier = modifier.fieldSemantics(testTag, error),
        enabled = enabled,
        label = { FieldLabel(label, error) },
        placeholder = placeholder?.let { text -> { Text(text) } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        suffix = suffix?.let { text -> { Text(text) } },
        isError = error != null,
        visualTransformation = if (placeholder != null && !focused) ShownWhileEmpty(placeholder, hint) else VisualTransformation.None,
        interactionSource = interactionSource,
        singleLine = enabled && maxLines == 1,
        maxLines = if (enabled) maxLines else Int.MAX_VALUE,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    )
}

/** Use [TextFieldValue] when a caller needs to set the initial selection. */
@Composable
internal fun MomentumTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fieldSemantics(testTag, error),
        label = { FieldLabel(label, error) },
        isError = error != null,
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

private fun Modifier.fieldSemantics(testTag: String?, error: String?): Modifier = this
    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    .semantics {
        if (error != null) {
            error(error)
            liveRegion = LiveRegionMode.Polite
        }
    }

@Composable
private fun FieldLabel(label: String, error: String?) {
    Text(
        text = error ?: label,
        style = if (error != null) MaterialTheme.typography.bodySmall else LocalTextStyle.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Shows [text] in [color] while the field is empty, and what was typed otherwise. */
private class ShownWhileEmpty(private val text: String, private val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        if (text.isNotEmpty()) {
            TransformedText(text, OffsetMapping.Identity)
        } else {
            TransformedText(
                AnnotatedString(this.text, SpanStyle(color = color)),
                object : OffsetMapping {
                    override fun originalToTransformed(offset: Int) = 0
                    override fun transformedToOriginal(offset: Int) = 0
                },
            )
        }

    override fun equals(other: Any?) = other is ShownWhileEmpty && other.text == text && other.color == color

    override fun hashCode() = 31 * text.hashCode() + color.hashCode()
}
