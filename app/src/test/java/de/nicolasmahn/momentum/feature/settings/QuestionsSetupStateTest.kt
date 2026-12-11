package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.questions.MaximumQuestionTextLength
import de.nicolasmahn.momentum.domain.questions.applyingEdits
import de.nicolasmahn.momentum.domain.questions.starterQuestion
import de.nicolasmahn.momentum.domain.questions.starterQuestions
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionsSetupStateTest {
    private val today = LocalDate.parse("2026-10-14")
    private val answers = listOf("Very bad", "Bad", "Okay", "Good", "Very good")
    private val starter = AppState().starterQuestions("Questions", starterQuestion("Question", answers), today)

    @Test
    fun onlyTypedQuestionsAreCreatedWithTheDefaultScaleAndUniqueIds() {
        val state = QuestionsSetupState(starter, today)
        assertFalse(state.touched)
        state.rename("Sleep")
        assertFalse(state.canCreate)
        state.texts = listOf("How rested?", "a".repeat(MaximumQuestionTextLength + 1))
        assertFalse(state.canCreate)
        state.texts = listOf("How rested?", "  ", "Mood?")
        val saved = requireNotNull(with(QuestionsSetupState.Saver) { SaverScope { true }.save(state) })
        val restored = requireNotNull(QuestionsSetupState.Saver.restore(saved))
        assertTrue(restored.touched)
        assertEquals(ViewWrite.NotStored, restored.create { _, _ -> ViewWrite.NotStored })
        assertEquals(ViewWrite.Stored, restored.create { view, edits ->
            assertEquals(starter.id, view.id)
            val made = view.applyingEdits(edits, today)
            assertEquals("Sleep", made.label)
            assertEquals(listOf("How rested?", "Mood?"), made.questions.map { it.text })
            assertEquals(2, made.questions.map { it.id }.distinct().size)
            assertTrue(made.questions.all { question -> question.answers.map { it.label } == answers })
            assertTrue(made.rewards != null)
            ViewWrite.Stored
        })
        assertFalse(restored.touched)
        restored.create { _, _ -> error("Already created") }
    }
}
