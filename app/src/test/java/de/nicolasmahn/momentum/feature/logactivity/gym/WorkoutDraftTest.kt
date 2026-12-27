package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.SeededGym
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutDraftTest {
    /**
     * A recorded session opens with every set it recorded: a fourth and fifth set stay beside a
     * three-set plan, and an exercise the routine never knew has its recorded ones.
     */
    @Test
    fun theDraftHoldsEveryRecordedSetAndSuggestsTheRest() {
        val day = SeededGym.day("A")!!
        val bench = listOf(LoggedSet(20.0, 8.0), LoggedSet(20.0, 8.0), LoggedSet(20.0, 8.0), LoggedSet(22.5, 6.0), LoggedSet(22.5, 5.0))
        val recorded = WorkoutSession(
            "s", "gym", "A", "2026-09-07", 1L,
            listOf(ExerciseLog("bench_press", "Bench Press", bench), ExerciseLog("ex_gone", "Leg press", listOf(LoggedSet(80.0, 12.0)))),
        )
        val state = AppState(sessions = listOf(recorded))

        val draft = createDraft(SeededGym, day, state.sessionExercises(SeededGym, day, "2026-09-07"), state, "2026-09-07")

        assertEquals(ExerciseDraft(bench.map { SetDraft(it.weightKg, it.reps) }, bench), draft.getValue("bench_press"))
        assertEquals(bench, draft.getValue("bench_press").doneSets)
        assertEquals(listOf(LoggedSet(80.0, 12.0)), draft.getValue("ex_gone").recorded)
        // The other exercises of the day suggest their starting set, with nothing recorded.
        val squat = day.exercises.first { it.id == "back_squat" }
        assertEquals(ExerciseDraft(List(squat.sets) { SetDraft(squat.weight?.startKg, squat.startReps.toDouble()) }), draft.getValue("back_squat"))
    }

    @Test
    fun aPlanOfFewerSetsNeverCutsRecordedOnes() {
        val recorded = ExerciseDraft.of(List(3) { LoggedSet(20.0, 8.0) }, rows = 3)
        assertEquals(recorded, recorded.withRows(2))
        assertEquals(listOf(8.0, 8.0, 8.0, 0.0), recorded.withRows(4).sets.map { it.reps })
        val suggested = ExerciseDraft(List(3) { SetDraft(20.0, 8.0) })
        assertEquals(2, suggested.withRows(2).sets.size)
        assertEquals(List(5) { SetDraft(20.0, 8.0) }, suggested.withRows(5).sets)
    }

    @Test
    fun aWeightIsAskedForOnlyWhereASetIsDoneAndNoneWasRecordedWithout() {
        val blank = ExerciseDraft(List(2) { SetDraft(null, 8.0) })
        assertTrue(blank.lacksWeight(weighted = true))
        assertFalse(blank.lacksWeight(weighted = false))
        assertFalse(blank.withReps(0, 0.0).withReps(1, 0.0).lacksWeight(weighted = true))
        assertFalse(ExerciseDraft.of(listOf(LoggedSet(null, 8.0)), rows = 1).withReps(0, 9.0).lacksWeight(weighted = true))
    }

    /** The wheel stands exactly on the number it opened with, however it was recorded, and holds the offered one beside its steps. */
    @Test
    fun theWheelsHoldTheNumbersTheyOpenWith() {
        val weights = wheelWeights(aroundKg = 22.125, stepKg = 2.5, alsoKg = 23.0)
        assertEquals(listOf(24.625, 23.0, 22.125, 19.625), weights.filter { it in 19.0..25.0 })
        assertEquals(0.3, steppedWeight(0.1, 0.1, 2), 0.0)
        assertEquals(listOf(7.0, 6.5, 6.0), wheelReps(most = 100, recorded = 6.5).filter { it in 6.0..7.0 })
    }
}
