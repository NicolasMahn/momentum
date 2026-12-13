package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.checklist.addChecklist
import de.nicolasmahn.momentum.domain.checklist.applyEdit
import de.nicolasmahn.momentum.domain.checklist.freshId
import de.nicolasmahn.momentum.domain.checklist.itemIds
import de.nicolasmahn.momentum.domain.checklist.starterChecklist
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.addMeasurement
import de.nicolasmahn.momentum.domain.measurement.applyEdit
import de.nicolasmahn.momentum.domain.measurement.starterMeasurement
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import de.nicolasmahn.momentum.domain.questions.addQuestions
import de.nicolasmahn.momentum.domain.questions.applyEdit
import de.nicolasmahn.momentum.domain.questions.starterQuestion
import de.nicolasmahn.momentum.domain.questions.starterQuestions
import de.nicolasmahn.momentum.domain.time.TimeEdit
import de.nicolasmahn.momentum.domain.time.addTime
import de.nicolasmahn.momentum.domain.time.applyEdit
import de.nicolasmahn.momentum.domain.time.starterTime
import de.nicolasmahn.momentum.feature.settings.ExampleSetup
import de.nicolasmahn.momentum.feature.settings.ExampleView
import de.nicolasmahn.momentum.persistence.TrackerRepository
import de.nicolasmahn.momentum.persistence.isUntouched
import java.time.LocalDate

/** One commit for the entire choice. A retry after a successful save must not create it twice. */
internal fun TrackerRepository.createExample(example: ExampleSetup, today: LocalDate = currentHabitDate()): AppState? =
    update { state ->
        require(state.isUntouched() && example.views.isNotEmpty())
        example.views.fold(state) { current, view -> current.addExampleView(view, today) }
    }.updatedState()

private fun AppState.addExampleView(view: ExampleView, today: LocalDate): AppState = when (view) {
    is ExampleView.Checklist -> {
        val checklist = view.items.fold(starterChecklist(view.label, today)) { draft, item ->
            draft.applyEdit(ChecklistEdit.AddItem(freshId("itm", draft.itemIds), item), today)
        }
        addChecklist(checklist.applyEdit(ChecklistEdit.JoinRewards, today))
    }
    is ExampleView.Measurement -> addMeasurement(
        starterMeasurement(view.label)
            .applyEdit(MeasurementEdit.SetUnit(view.unit), today)
            .applyEdit(MeasurementEdit.JoinRewards, today),
    )
    is ExampleView.Questions -> addQuestions(
        starterQuestions(view.label, starterQuestion(view.prompt, view.answers), today)
            .applyEdit(QuestionsEdit.JoinRewards, today),
    )
    is ExampleView.Timer -> addTime(
        starterTime(view.label)
            .applyEdit(TimeEdit.SetGoal(view.minutes), today)
            .applyEdit(TimeEdit.JoinRewards, today),
    )
}
