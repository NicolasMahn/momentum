package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.questions.MaximumQuestionTextLength
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import de.nicolasmahn.momentum.domain.questions.QuestionsPerView
import de.nicolasmahn.momentum.domain.questions.isValidQuestionText
import de.nicolasmahn.momentum.domain.questions.starterQuestion
import java.time.LocalDate

internal class QuestionsSetupState(
    form: QuestionsSettingsDraft,
    name: String? = null,
    nameTouched: Boolean = false,
    editingExample: Boolean = false,
) : LoggedViewSetupState<QuestionsConfiguration, QuestionsEdit, QuestionsSettingsDraft>(form, name, nameTouched, QuestionsEdit.JoinRewards, editingExample) {
    constructor(starter: QuestionsConfiguration, today: LocalDate, editingExample: Boolean = false) :
        this(QuestionsSettingsDraft(starter, today), editingExample = editingExample)

    // A row keeps its own question ID and scale even when an earlier row is cleared.
    private val original = if (editingExample) starter.questions.map { it.text } else emptyList()
    private var typed by mutableStateOf(original)
    var texts: List<String>
        get() = typed
        set(rows) {
            typed = rows
            val questions = form.edited.questions
            val ids = questions.mapTo(mutableSetOf()) { it.id }
            val template = starter.questions.first()
            for (index in questions.size until minOf(rows.size, QuestionsPerView.last)) {
                val question = starterQuestion(template.text, template.answers.map { it.label }, ids)
                ids += question.id
                form.edit(QuestionsEdit.AddQuestion(question))
            }
        }

    fun shown(index: Int): Boolean = !texts.getOrNull(index).isNullOrBlank() ||
        (index == 0 && texts.none { it.isNotBlank() })

    val invalidAnswers: Boolean get() = form.edited.questions.withIndex().any { (index, question) ->
        shown(index) && question.answers.any { QuestionsSettingsDraft.answerField(question.id, it.id) in form.unsettled }
    }

    override val valid: Boolean get() = !invalidAnswers && texts.entriesToCreate().let { prompts ->
        prompts.size in QuestionsPerView && prompts.all(::isValidQuestionText)
    }

    override val formTouched: Boolean get() = super.formTouched || texts.entriesToCreate() != original

    override fun creationEdits(): List<QuestionsEdit> = buildList {
        addAll(form.edits)
        form.edited.questions.forEachIndexed { index, question ->
            val prompt = texts.getOrNull(index)?.trim().orEmpty()
            if (prompt.isEmpty()) add(QuestionsEdit.RemoveQuestion(question.id))
            else add(QuestionsEdit.RenameQuestion(question.id, prompt))
        }
    }

    companion object {
        private val formSaver = setupStateSaver(QuestionsSettingsDraft.Saver, ::QuestionsSetupState)
        val Saver: Saver<QuestionsSetupState, Any> = listSaver(
            save = { state ->
                val scope = this
                listOf(requireNotNull(with(formSaver) { scope.save(state) }), ArrayList(state.texts))
            },
            restore = { saved ->
                requireNotNull(formSaver.restore(saved[0])).apply { texts = (saved[1] as List<*>).map { it as String } }
            },
        )
    }
}

@Composable
internal fun QuestionsSetup(
    starter: () -> QuestionsConfiguration,
    today: LocalDate,
    reminders: SetupReminders,
    onCreate: (starter: QuestionsConfiguration, edits: List<QuestionsEdit>) -> ViewWrite,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    example: LoggedExample<QuestionsConfiguration, QuestionsEdit>? = null,
) {
    val state = rememberSaveable(saver = QuestionsSetupState.Saver) {
        QuestionsSetupState(example?.original ?: starter(), today, editingExample = example != null)
    }
    val shown = state.form.edited.questions.filterIndexed { index, _ -> state.shown(index) }
    val scale = shown.singleOrNull()?.answers?.joinToString(" · ") { it.label }
    LoggedViewSetup(
        state = state,
        today = today,
        testTag = "questions_setup",
        pageKey = SettingsPage.NewQuestions.key,
        titleLabel = stringResource(R.string.setup_title_questions),
        takesPart = { it.rewards?.takesPartOn(today) == true },
        createLabel = stringResource(R.string.questions_setup_create),
        icons = QuestionsIcons,
        invalidAnswers = state.invalidAnswers,
        options = SetupOptions(R.string.setup_answers, scale ?: stringResource(R.string.setup_answer_options)),
        items = { view -> SetupAnswers(view, state, today) },
        reminders = reminders,
        streak = { DailyViewStreak(view = it, edits = state.form, today = today, testTag = "questions_setup", rewards = it.rewards) },
        discard = DiscardQuestion(
            title = stringResource(R.string.questions_setup_discard_title),
            message = stringResource(R.string.questions_setup_discard_message),
        ),
        onCreate = onCreate,
        example = example,
        onClose = onClose,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        message = message,
        hint = when {
            state.texts.none { it.isNotBlank() } -> stringResource(R.string.questions_settings_question_missing)
            state.texts.any { it.isNotBlank() && !isValidQuestionText(it.trim()) } -> stringResource(R.string.questions_settings_text_invalid, MaximumQuestionTextLength)
            else -> null
        },
    ) {
        val invalid = stringResource(R.string.questions_settings_text_invalid, MaximumQuestionTextLength)
        GrowingFields(
            values = state.texts,
            onChange = { state.texts = it },
            label = stringResource(R.string.questions_settings_question),
            testTag = "questions_setup_question",
            limit = QuestionsPerView.last,
            error = { text -> invalid.takeIf { text.isNotBlank() && !isValidQuestionText(text.trim()) } },
        )
    }
}
