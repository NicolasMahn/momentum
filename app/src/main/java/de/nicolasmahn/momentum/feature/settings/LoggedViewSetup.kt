package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.LoggedView
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.feature.checklist.presentation
import java.time.LocalDate

/** These edits affect one existing entry in an example. The example owns the final save. */
internal class LoggedExample<C : LoggedView, E>(
    val original: C,
    val apply: (List<E>) -> ViewWrite,
    val delete: () -> Boolean,
)

/** Keep the starter's ID across restoration and retries, even when Create could not store it. */
internal abstract class LoggedViewSetupState<C : LoggedView, E, D : LoggedViewDraft<C, E>>(
    val form: D,
    name: String?,
    nameTouched: Boolean,
    private val joinRewards: E,
    val editingExample: Boolean,
) {
    init {
        // Keep this first so an explicit opt-out wins, even if the draft crosses the day boundary.
        if (!editingExample && form.edits.isEmpty()) form.edit(joinRewards)
    }

    val starter: C get() = form.stored
    var name: String? by mutableStateOf(if (nameTouched) name else form.stored.label)
        private set
    var nameTouched: Boolean by mutableStateOf(nameTouched)
        private set
    var created: Boolean by mutableStateOf(false)
        private set

    protected open val formTouched: Boolean
        get() = form.heldBack || if (editingExample) form.edited != starter else form.changedBeyond(joinRewards)
    val touched: Boolean get() = !created && (nameTouched || formTouched)
    val showsMissingName: Boolean get() = name == null && nameTouched
    val canCreate: Boolean get() = name != null && valid
    protected abstract val valid: Boolean
    protected open fun creationEdits(): List<E> = form.edits

    fun rename(typed: String?) {
        nameTouched = true
        name = typed
        form.named(starter.id, typed)
        if (typed != null) form.rename(typed)
    }

    fun create(onCreate: (starter: C, edits: List<E>) -> ViewWrite): ViewWrite {
        if (created) return ViewWrite.Stored
        if (!canCreate) return ViewWrite.NotStored
        return onCreate(starter, creationEdits()).also { created = it != ViewWrite.NotStored }
    }
}

internal fun <D : LoggedViewDraft<*, *>, S : LoggedViewSetupState<*, *, D>> setupStateSaver(
    formSaver: Saver<D, Any>,
    restored: (form: D, name: String?, nameTouched: Boolean, editingExample: Boolean) -> S,
): Saver<S, Any> = listSaver(
    save = { state ->
        val scope = this
        listOf(requireNotNull(with(formSaver) { scope.save(state.form) }), state.name.orEmpty(), state.nameTouched, state.editingExample)
    },
    restore = {
        restored(requireNotNull(formSaver.restore(it[0])), (it[1] as String).ifEmpty { null }, it[2] as Boolean, it.getOrNull(3) == true)
    },
)

@Composable
internal fun <C : LoggedView, E> LoggedViewSetup(
    state: LoggedViewSetupState<C, E, *>,
    today: LocalDate,
    testTag: String,
    pageKey: String,
    createLabel: String,
    titleLabel: String,
    takesPart: (C) -> Boolean,
    icons: List<ViewIcon>,
    reminders: SetupReminders,
    streak: @Composable (C) -> Unit,
    discard: DiscardQuestion,
    onCreate: (starter: C, edits: List<E>) -> ViewWrite,
    onClose: (String) -> Unit,
    example: LoggedExample<C, E>?,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    hint: String? = null,
    invalidStreak: Boolean = false,
    invalidAnswers: Boolean = false,
    options: SetupOptions? = null,
    items: @Composable (C) -> Unit = {},
    motifPicker: (@Composable (C) -> Unit)? = null,
    content: @Composable (C) -> Unit,
) {
    val form = state.form
    form.follow(form.stored, today)
    val draft = remember(form.stored, form.edits, today) { form.edited }
    var failure by remember { mutableStateOf<Int?>(null) }
    val waiting = if (state.showsMissingName) stringResource(R.string.setup_title_missing) else hint

    SetupFrame(
        testTag = testTag,
        pageKey = pageKey,
        colors = draft.presentation().colors,
        unsavedWork = state.touched,
        discard = discard,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        error = (failure?.let { stringResource(it) } ?: message)?.let { BarLine(it, "${testTag}_error") },
        icon = SetupIcon(draft.icon, icons, form::setIcon),
        title = {
            SetupTitle(
                title = state.name,
                suggested = !state.nameTouched,
                label = titleLabel,
                testTag = "${testTag}_name",
                onChange = state::rename,
            )
        },
        createLabel = createLabel,
        editingExample = state.editingExample,
        delete = exampleDelete(testTag, state.starter.label, example?.delete) {
            if (it) onClose(state.starter.id) else failure = R.string.settings_error_view
        },
        canCreate = state.canCreate && !state.created,
        onCreate = {
            val saved = state.create { starter, edits ->
                if (example == null) onCreate(starter, edits) else example.apply(edits)
            }
            if (saved == ViewWrite.NotStored) failure = R.string.settings_error_view else onClose(state.starter.id)
        },
        modifier = modifier,
        details = SetupDetails(
            streak = streakSummary(takesPart(draft)),
            appearance = if (motifPicker == null) R.string.setup_appearance else R.string.setup_appearance_mo,
            reminder = reminders.summary(draft.checkpoint),
            options = options,
            issue = when {
                invalidAnswers -> SetupIssue.InvalidAnswers
                !reminders.allowed && draft.checkpoint.remind -> SetupIssue.ReminderAccess
                invalidStreak -> SetupIssue.InvalidSteps
                else -> null
            },
        ) { part ->
            when (part) {
                ChecklistPage.Look -> LoggedViewLook(draft, form, testTag, icons, end = { motifPicker?.invoke(draft) }) {}
                ChecklistPage.Reminders -> {
                    var picking by rememberSaveable { mutableStateOf(false) }
                    if (picking) LoggedViewReminderTimePicker(draft, form) { picking = false }
                    LoggedViewReminder(
                        view = draft,
                        edits = form,
                        today = today,
                        bedtime = reminders.bedtime,
                        daysOff = reminders.daysOff,
                        testTag = testTag,
                        reminderRow = { view, tag, change -> reminders.row(view.id, view.label, view.checkpoint, tag, change) },
                        onSendTest = null,
                        onPickTime = { picking = true },
                    )
                }
                ChecklistPage.Streak -> streak(draft)
                ChecklistPage.Items -> items(draft)
            }
        },
        hint = waiting?.let { BarLine(it, "${testTag}_hint") },
    ) {
        content(draft)
    }
}
