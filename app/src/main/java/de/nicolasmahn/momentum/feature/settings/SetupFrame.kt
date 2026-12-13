package de.nicolasmahn.momentum.feature.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumBarAction
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.NavigationRow
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.on
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.reminder.Bedtime
import de.nicolasmahn.momentum.domain.reminder.ReminderTime

/** The host owns the phone's clock and notification access. A draft can only preview a reminder. */
internal class SetupReminders(
    val allowed: Boolean,
    val bedtime: Bedtime,
    val daysOff: HolidaySchedule,
    val row: @Composable (id: String, label: String, checkpoint: Checkpoint, tag: String, onChange: (Boolean) -> Unit) -> Unit,
)

/** The part particular to one kind, such as a question's answer scale. */
internal class SetupOptions(@param:StringRes val label: Int, val summary: String)

/** Each link and its tab lead to the same part of this draft. */
internal class SetupDetails(
    val streak: String,
    val reminder: String,
    @param:StringRes val appearance: Int = R.string.setup_appearance,
    val options: SetupOptions? = null,
    val issue: SetupIssue? = null,
    val content: @Composable (ChecklistPage) -> Unit,
) {
    val parts = listOfNotNull(
        ChecklistPage.Look,
        options?.let { ChecklistPage.Items },
        ChecklistPage.Reminders,
        ChecklistPage.Streak,
    )

    @Composable
    fun label(part: ChecklistPage) = stringResource(if (part == ChecklistPage.Items) requireNotNull(options).label else part.label)
}

@Composable
internal fun streakSummary(enabled: Boolean): String =
    stringResource(if (enabled) R.string.setup_on else R.string.setup_off)

@Composable
internal fun reminderSummary(enabled: Boolean, time: ReminderTime): String =
    stringResource(if (enabled) R.string.setup_time_on else R.string.setup_time_off, formatTime(time))

@Composable
internal fun SetupReminders.summary(checkpoint: Checkpoint): String {
    val time = checkpoint.at.on(bedtime)
    return reminderSummary(checkpoint.remind, ReminderTime(time.hour, time.minute))
}

internal enum class SetupIssue(val page: ChecklistPage, @param:StringRes val message: Int) {
    ReminderAccess(ChecklistPage.Reminders, R.string.setup_reminders_blocked),
    InvalidAnswers(ChecklistPage.Items, R.string.setup_review_answers),
    InvalidSteps(ChecklistPage.Streak, R.string.setup_streak_invalid),
}

/** An unsaved tracker has no destination for a test notification. */
internal val LocalCreatingTracker = staticCompositionLocalOf { false }

internal class SetupIcon(val current: ViewIcon, val choices: List<ViewIcon>, val select: (ViewIcon) -> Unit)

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
    icon: SetupIcon?,
    title: @Composable () -> Unit,
    createLabel: String,
    canCreate: Boolean,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    hint: BarLine? = null,
    scrollKey: String = "",
    barButton: BarButton? = null,
    details: SetupDetails? = null,
    editingExample: Boolean = false,
    delete: ViewDelete? = null,
    content: @Composable () -> Unit,
) {
    var selected by rememberSaveable(pageKey) { mutableStateOf<ChecklistPage?>(null) }
    var iconsOpen by rememberSaveable(pageKey) { mutableStateOf(false) }
    val picking = iconsOpen && icon != null
    val focus = LocalFocusManager.current
    val part = selected?.takeIf { details != null && it in details.parts }
    val inDetails = part != null
    fun show(page: ChecklistPage?) {
        focus.clearFocus()
        iconsOpen = false
        selected = page
    }
    fun back() {
        if (picking) iconsOpen = false else show(null)
    }
    BackHandler(enabled = picking || inDetails) { back() }
    val issue = details?.issue?.let { stringResource(it.message) }
    ViewSettingsFrame(
        testTag = testTag,
        pageKey = when {
            picking && inDetails -> "$pageKey/icons"
            inDetails -> "$pageKey/details"
            else -> pageKey
        },
        scrollKey = Triple(scrollKey, inDetails, picking),
        barButton = barButton.takeUnless { inDetails },
        colors = colors,
        parts = if (inDetails && !picking) requireNotNull(details).parts else Basics,
        selected = if (picking) ChecklistPage.Items else part ?: ChecklistPage.Items,
        onSelect = ::show,
        partLabel = { requireNotNull(details).label(it) },
        partTestTag = { "${testTag}_tab_${it.tagName}" },
        unsavedWork = unsavedWork,
        discard = if (LocalExampleDraft.current) {
            DiscardQuestion(stringResource(R.string.core_discard_title), stringResource(R.string.core_discard_message))
        } else discard,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = error.takeUnless { inDetails },
        delete = delete.takeUnless { inDetails },
        header = {
            val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            NavigationRow(onBack = { dispatcher?.onBackPressed() }) {
                if (icon != null) {
                    ViewIconButton(icon.current, "${testTag}_title_icon", picking, size = 56.dp) { iconsOpen = !picking }
                }
                title()
            }
        },
        buttons = {
            if (inDetails) {
                MomentumBarAction(
                    text = stringResource(if (picking) R.string.app_back else R.string.setup_details_done),
                    onClick = { back() },
                    ready = true,
                    testTag = "${testTag}_details_done",
                )
            } else {
                MomentumBarAction(
                    text = when {
                        editingExample -> stringResource(R.string.examples_apply)
                        LocalExampleDraft.current -> stringResource(R.string.examples_add)
                        else -> createLabel
                    },
                    onClick = onCreate,
                    ready = canCreate && issue == null,
                    testTag = "${testTag}_create",
                )
            }
        },
        modifier = modifier,
        hint = if (inDetails) null else issue?.let { BarLine(it, "${testTag}_hint") } ?: hint,
        part = { page ->
            if (picking) {
                IconGrid(icon.current, "${testTag}_title", icon.choices, compact = true) {
                    icon.select(it)
                    iconsOpen = false
                }
            }
            if (details != null && inDetails && !picking) {
                CompositionLocalProvider(LocalCreatingTracker provides true) { details.content(page) }
            } else if (!inDetails) {
                content()
                if (details != null) {
                    EditorGroup(stringResource(R.string.setup_details)) {
                        for (option in details.parts) {
                            val warning = issue.takeIf { details.issue?.page == option }
                            val (icon, summary) = when (option) {
                                ChecklistPage.Look -> Icons.Rounded.Palette to stringResource(details.appearance)
                                ChecklistPage.Items -> Icons.Rounded.Tune to requireNotNull(details.options).summary
                                ChecklistPage.Reminders -> Icons.Rounded.Notifications to details.reminder
                                ChecklistPage.Streak -> Icons.Rounded.LocalFireDepartment to details.streak
                            }
                            SettingsLinkRow(
                                icon = icon,
                                title = details.label(option),
                                summary = warning ?: summary,
                                summaryIsWarning = warning != null,
                                onClick = { show(option) },
                                testTag = if (option == ChecklistPage.Look) "${testTag}_details" else "${testTag}_details_${option.tagName}",
                            )
                        }
                    }
                }
            }
        },
    )
}

/** An example entry can be removed entirely, or simply left out with its switch. */
@Composable
internal fun exampleDelete(testTag: String, label: String, onDelete: (() -> Boolean)?, closed: (Boolean) -> Unit): ViewDelete? {
    if (onDelete == null) return null
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (confirming) TrackerDeleteDialog(
        testTag = testTag,
        label = label,
        recordedDays = 0,
        onDismiss = { confirming = false },
        onConfirm = {
            confirming = false
            closed(onDelete())
        },
    )
    return ViewDelete.Offered { confirming = true }
}

/** Select the suggested Home title on focus. Later taps can move the cursor within it. */
@Composable
internal fun SetupTitle(
    title: String?,
    suggested: Boolean,
    label: String,
    testTag: String,
    onChange: (String?) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    val text = typed ?: title.orEmpty()
    var field by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (focused && suggested && typed == null) field = TextFieldValue(text, TextRange(0, text.length))
    }
    val shown = when {
        !focused -> TextFieldValue(text)
        field.text == text -> field
        else -> TextFieldValue(text, TextRange(text.length))
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 204.dp * LocalDensity.current.fontScale
        val style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
        CompositionLocalProvider(LocalTextStyle provides style) {
            MomentumTextField(
                value = shown,
                onValueChange = { next ->
                    field = next
                    if (next.text != text) {
                        typed = next.text
                        onChange(next.text.trim().ifEmpty { null })
                    }
                },
                label = if (maxWidth < 155.dp * LocalDensity.current.fontScale) stringResource(R.string.setup_home_title) else label,
                error = if (text.isBlank()) stringResource(R.string.setup_title_missing) else null,
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                testTag = testTag,
                trailingIcon = if (compact) null else { { Icon(Icons.Rounded.Edit, contentDescription = null) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            )
        }
    }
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
    filledLabel: String = label,
    error: (String) -> String? = { null },
    afterField: @Composable (Int) -> Unit = {},
) {
    val focus = LocalFocusManager.current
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
                label = if (text.isBlank()) label else filledLabel,
                maxLines = 4,
                error = error(text),
                // A long question can wrap. A physical Enter still advances to the next row.
                modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                    if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        if (index + 1 < count) focus.moveFocus(FocusDirection.Next) else focus.clearFocus()
                    }
                    true
                },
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
