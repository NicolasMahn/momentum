package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.core.format.formatMetricNumber
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.SeededGym
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutDraftTest {
    private val swedish = Locale.forLanguageTag("sv")

    @Test
    fun aStepAdjustsAValueWrittenWithARealMinusSign() {
        assertEquals(formatted(-0.5), steppedNumber(formatted(-3.0), 2.5, swedish))
    }

    @Test
    fun anEmptyFieldStartsFromZeroButUnreadableTextIsLeftAlone() {
        assertEquals("2,5", steppedNumber("", 2.5, swedish))
        assertEquals("abc", steppedNumber("abc", 2.5, swedish))
        assertEquals("1", steppedNumber("1", -1.0, swedish, least = 1.0))
    }

    /**
     * A recorded session opens with every set it recorded: a fourth and fifth set stay as rows of a
     * three-set exercise, an exercise the routine never knew has its recorded rows and no weight to
     * start an empty one from, and a new row of a known exercise starts from the last recorded weight.
     */
    @Test
    fun theDraftHoldsEveryRecordedSetAndStartsEmptyRowsFromTheLastWeight() {
        val day = SeededGym.day("A")!!
        val bench = day.exercises.first { it.id == "bench_press" }
        val recorded = WorkoutSession(
            "s", "gym", "A", "2026-09-07", 1L,
            listOf(
                ExerciseLog("bench_press", "Bench Press", listOf(LoggedSet(20.0, 8.0), LoggedSet(20.0, 8.0), LoggedSet(20.0, 8.0), LoggedSet(22.5, 6.0), LoggedSet(22.5, 5.0))),
                ExerciseLog("ex_gone", "Leg press", listOf(LoggedSet(80.0, 12.0))),
            ),
        )
        val state = AppState(sessions = listOf(recorded))
        val exercises = state.sessionExercises(SeededGym, day, "2026-09-07")

        val draft = createDraft(SeededGym, day, exercises, state, "2026-09-07", swedish)

        assertEquals(5, draft.setsByExercise.getValue("bench_press").size)
        assertEquals(listOf("20", "20", "20", "22,5", "22,5"), draft.setsByExercise.getValue("bench_press").map(SetDraft::weightText))
        assertEquals(listOf("8", "8", "8", "6", "5"), draft.setsByExercise.getValue("bench_press").map(SetDraft::repsText))
        assertEquals(listOf(SetDraft("80", "12", recorded = LoggedSet(80.0, 12.0))), draft.setsByExercise.getValue("ex_gone"))
        // The other exercises of the day suggest their starting set, with nothing recorded.
        val squat = day.exercises.first { it.id == "back_squat" }
        assertEquals(List(squat.sets) { SetDraft(formatted(requireNotNull(squat.weight?.startKg)), formatted(squat.startReps.toDouble())) }, draft.setsByExercise.getValue("back_squat"))
        assertEquals(bench.sets, 3)
    }

    /** A recorded number the field shows rounded, or no longer shows at all, is written back exactly when only the other one is corrected. */
    @Test
    fun aCorrectionKeepsTheRecordedNumberItDidNotTouch() {
        val recorded = LoggedSet(22.125, 6.0)
        val shown = SetDraft(formatted(22.125), "7", recorded)
        assertEquals(LoggedSet(22.125, 7.0), shown.toLoggedSetOrNull(weighted = true, swedish))
        assertEquals(LoggedSet(22.125, 7.0), shown.copy(weightText = "").toLoggedSetOrNull(weighted = false, swedish))
        // Recorded without a weight, before the exercise had one.
        assertEquals(LoggedSet(null, 7.0), SetDraft("", "7", LoggedSet(null, 6.0)).toLoggedSetOrNull(weighted = true, swedish))
        assertEquals(null, SetDraft("", "7").toLoggedSetOrNull(weighted = true, swedish))
    }

    private fun formatted(value: Double) =
        formatMetricNumber(value, swedish)
}
