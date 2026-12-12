package de.nicolasmahn.momentum.feature.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumBarAction
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.reminder.Bedtime

/** The host owns the phone's clock and notification access. A draft can only preview a reminder. */
internal class SetupReminders(
    val allowed: Boolean,
    val bedtime: Bedtime,
    val daysOff: HolidaySchedule,
    val row: @Composable (id: String, label: String, checkpoint: Checkpoint, tag: String, onChange: (Boolean) -> Unit) -> Unit,
)

/** Optional parts of the same draft. Only the main action on the first page creates it. */
internal class SetupDetails(
    val parts: List<ChecklistPage> = listOf(ChecklistPage.Look, ChecklistPage.Reminders, ChecklistPage.Streak),
    val issue: SetupIssue? = null,
    val afterLink: @Composable () -> Unit = {},
    val content: @Composable (ChecklistPage) -> Unit,
)

internal enum class SetupIssue(val page: ChecklistPage, @param:StringRes val message: Int) {
    ReminderAccess(ChecklistPage.Reminders, R.string.setup_reminders_blocked),
    InvalidSteps(ChecklistPage.Streak, R.string.setup_streak_invalid),
}

/** An unsaved tracker has no destination for a test notification. */
internal val LocalCreatingTracker = staticCompositionLocalOf { false }

private val Basics = listOf(ChecklistPage.Items)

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
    details: SetupDetails? = null,
    content: @Composable () -> Unit,
) {
    var selected by rememberSaveable(pageKey) { mutableStateOf(ChecklistPage.Items) }
    val focus = LocalFocusManager.current
    val inDetails = details != null && selected in details.parts
    val part = if (inDetails) selected else ChecklistPage.Items
    fun show(page: ChecklistPage) {
        focus.clearFocus()
        selected = page
    }
    BackHandler(enabled = inDetails) { show(ChecklistPage.Items) }
    val issue = details?.issue?.let { stringResource(it.message) }
    ViewSettingsFrame(
        testTag = testTag,
        pageKey = pageKey,
        scrollKey = scrollKey,
        barButton = barButton,
        colors = colors,
        parts = if (inDetails) requireNotNull(details).parts else Basics,
        selected = part,
        onSelect = ::show,
        partTestTag = { "${testTag}_tab_${it.tagName}" },
        unsavedWork = unsavedWork,
        discard = discard,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = error.takeUnless { inDetails },
        delete = null,
        buttons = {
            if (inDetails) {
                MomentumBarAction(
                    text = stringResource(R.string.setup_details_done),
                    onClick = { show(ChecklistPage.Items) },
                    ready = true,
                    testTag = "${testTag}_details_done",
                )
            } else {
                MomentumBarAction(
                    text = createLabel,
                    onClick = onCreate,
                    ready = canCreate && issue == null,
                    testTag = "${testTag}_create",
                )
            }
        },
        modifier = modifier,
        hint = if (inDetails) null else issue?.let { BarLine(it, "${testTag}_hint") } ?: hint,
        part = { page ->
            if (details != null && page != ChecklistPage.Items) {
                CompositionLocalProvider(LocalCreatingTracker provides true) { details.content(page) }
            } else {
                content()
                if (details != null) {
                    SettingsLinkRow(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.setup_details),
                        summary = issue ?: details.parts.map { stringResource(it.label) }.joinToString(" · "),
                        summaryIsWarning = issue != null,
                        onClick = { show(details.issue?.page ?: details.parts.first()) },
                        testTag = "${testTag}_details",
                    )
                    details.afterLink()
                }
            }
        },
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
