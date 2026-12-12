package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.questions.MaximumQuestionTextLength
import de.nicolasmahn.momentum.domain.questions.QuestionsPerView
import de.nicolasmahn.momentum.domain.questions.isValidQuestionText
import de.nicolasmahn.momentum.domain.questions.starterQuestion
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import java.time.LocalDate

internal class QuestionsSetupState(
    form: QuestionsSettingsDraft,
    name: String? = null,
    nameTouched: Boolean = false,
) : LoggedViewSetupState<QuestionsConfiguration, QuestionsEdit, QuestionsSettingsDraft>(form, name, nameTouched, QuestionsEdit.JoinRewards) {
    constructor(starter: QuestionsConfiguration, today: LocalDate) : this(QuestionsSettingsDraft(starter, today))

    override val valid: Boolean get() = texts.entriesToCreate().let { it.size in QuestionsPerView && it.all(::isValidQuestionText) }

    var texts: List<String> by mutableStateOf(emptyList())
    override val formTouched: Boolean get() = super.formTouched || texts.any { it.isNotBlank() }

    override fun creationEdits(): List<QuestionsEdit> = buildList {
        addAll(form.edits)
        val first = starter.questions.single()
        val prompts = texts.entriesToCreate()
        add(QuestionsEdit.RenameQuestion(first.id, prompts.first()))
        val taken = mutableSetOf(first.id)
        prompts.drop(1).forEach { text ->
            val question = starterQuestion(text, first.answers.map { it.label }, taken)
            taken += question.id
            add(QuestionsEdit.AddQuestion(question))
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
    onCreate: (starter: QuestionsConfiguration, edits: List<QuestionsEdit>) -> ViewWrite,
    onClose: (String) -> Unit,
    leaveRequested: Boolean,
    onLeaveAnswered: (discard: Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    reminder: SetupReminder? = null,
    remindersAllowed: Boolean = true,
) {
    val state = rememberSaveable(saver = QuestionsSetupState.Saver) { QuestionsSetupState(starter(), today) }
    LoggedViewSetup(
        state = state,
        today = today,
        testTag = "questions_setup",
        pageKey = SettingsPage.NewQuestions.key,
        createLabel = stringResource(R.string.questions_setup_create),
        icons = QuestionsIcons,
        reminder = reminder,
        remindersAllowed = remindersAllowed,
        streak = { DailyViewStreak(view = it, edits = state.form, today = today, testTag = "questions_setup", rewards = it.rewards) },
        discard = DiscardQuestion(
            title = stringResource(R.string.questions_setup_discard_title),
            message = stringResource(R.string.questions_setup_discard_message),
        ),
        onCreate = onCreate,
        onClose = onClose,
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        message = message,
        hint = when {
            state.texts.none { it.isNotBlank() } -> stringResource(R.string.questions_settings_question_missing)
            !state.canCreate -> stringResource(R.string.questions_settings_text_invalid, MaximumQuestionTextLength)
            else -> null
        },
    ) { draft ->
        val invalid = stringResource(R.string.questions_settings_text_invalid, MaximumQuestionTextLength)
        GrowingFields(
            values = state.texts,
            onChange = { state.texts = it },
            label = stringResource(R.string.questions_settings_question),
            testTag = "questions_setup_question",
            limit = QuestionsPerView.last,
            error = { text -> invalid.takeIf { text.isNotBlank() && !isValidQuestionText(text.trim()) } },
        )
        val answers = draft.questions.single().answers
        EditorNote(stringResource(R.string.setup_question_answers, answers.first().label, answers.last().label))
    }
}
