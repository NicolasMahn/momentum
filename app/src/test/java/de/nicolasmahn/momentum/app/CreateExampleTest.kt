package de.nicolasmahn.momentum.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.feature.settings.ExampleView
import de.nicolasmahn.momentum.persistence.CurrentTrackerStore
import de.nicolasmahn.momentum.persistence.hasRecords
import de.nicolasmahn.momentum.persistence.trackerRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class CreateExampleTest {
    private val today = LocalDate.of(2026, 12, 11)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val empty = AppState(activity = newInstallationActivity("Activity"))

    @Test
    fun onlyTheChosenViewsAreCreatedInOneCommitAndARetryCannotDuplicateThem() {
        val store = CurrentTrackerStore()
        val repository = trackerRepository(store)
        assertTrue(repository.save(empty))
        val before = store.commits
        val views = Example.Jonas.views(context::getString)
        val draft = empty.previewExample(views, today)
        val choice = draft.copy(visibility = draft.visibility.hiding(draft.state.measurements.single().ref))
            .selection(empty, ReminderSettings())

        store.writable = false
        assertNull(repository.createExample(choice))
        assertEquals(empty, repository.load())
        store.writable = true
        val saved = requireNotNull(repository.createExample(choice))
        assertEquals(before + 1, store.commits)
        assertEquals(saved, trackerRepository(store).load())
        assertFalse(saved.hasRecords)
        assertTrue(saved.measurements.isEmpty())
        val checklist = saved.checklists.single()
        assertEquals((views.first() as ExampleView.Checklist).items, checklist.items.map { it.label })
        assertTrue(checklist.items.all { it.from == today })
        assertEquals(CheckpointTime.Fixed(LocalTime.of(20, 0)), checklist.checkpoints.single().at)
        assertFalse(checklist.checkpoints.single().remind)
        assertNotNull(checklist.rewards)
        assertEquals(180, saved.time.single().goal.current)
        assertNotNull(saved.time.single().rewards)
        assertNull(repository.createExample(choice))
        assertEquals(saved, repository.load())
    }

    @Test
    fun anUncheckedSportLeavesNeitherTheActivityNorItsReminderBehind() {
        val views = Example.Sam.views(context::getString) + Example.Jonas.views(context::getString)
        val draft = empty.previewExample(views, today)
        val defaults = ReminderSettings()
        val selection = draft.copy(
            visibility = draft.visibility.withVisibility(DashboardFeature.Activity, false, today),
            reminders = defaults.copy(workout = WorkoutReminderSettings(enabled = true)),
        ).selection(empty, defaults)
        assertEquals(3, selection.count)
        assertEquals(empty.activity, selection.state.activity)
        assertEquals(defaults, selection.reminders)
        assertEquals(NewInstallationVisibility, selection.visibility)
        assertTrue(draft.state.activity!!.activities.isNotEmpty())
    }

    @Test
    fun comparingExamplesOvernightDoesNotCreateTasksBeforeConfirmation() {
        val tomorrow = today.plusDays(1)
        val views = Example.Jonas.views(context::getString) + Example.Sam.views(context::getString) +
            Example.Lena.views(context::getString).filterIsInstance<ExampleView.Questions>()
        val draft = empty.previewExample(views, today)
        val selected = draft.selection(empty, ReminderSettings()).startingOn(tomorrow)
        val saved = selected.state
        val period = listOf(RewardPeriod(tomorrow))
        assertTrue(saved.checklists.single().items.all { it.from == tomorrow })
        assertTrue(saved.checklists.single().checkpoints.all { it.from == tomorrow })
        assertEquals(period, saved.checklists.single().rewards?.periods)
        assertEquals(tomorrow, saved.questions.single().madeOn)
        assertEquals(period, saved.questions.single().rewards?.periods)
        assertEquals(period, saved.time.single().rewards?.periods)
        assertEquals(period, saved.measurements.single().rewards?.periods)
        assertFalse(selected.visibility.isVisibleOn(DashboardFeature.Activity, today))
        assertTrue(selected.visibility.isVisibleOn(DashboardFeature.Activity, tomorrow))

        val hidden = draft.copy(visibility = draft.visibility.withVisibility(DashboardFeature.Activity, false, tomorrow))
        assertEquals(NewInstallationVisibility, hidden.selection(empty, ReminderSettings()).startingOn(tomorrow).visibility)
    }

    @Test
    fun failingTheVisibilityReminderOrAlarmKeepsTheWholeExampleRetryable() {
        val repository = trackerRepository(CurrentTrackerStore())
        assertTrue(repository.save(empty))
        val defaults = ReminderSettings()
        val draft = empty.previewExample(Example.Sam.views(context::getString), today)
        val selection = draft.copy(reminders = defaults.copy(workout = WorkoutReminderSettings(enabled = true)))
            .selection(empty, defaults)
        var visibility = NewInstallationVisibility
        var reminders = defaults
        var shown = empty
        for (failAt in listOf("visibility", "reminder", "alarm", null)) {
            val result = repository.commitExample(
                selection, visibility, reminders,
                show = { _, next ->
                    (failAt != "visibility").also { if (it) visibility = next }
                },
                remind = { _, next ->
                    (failAt != "reminder").also { if (it) reminders = next }
                },
                reconcile = { saved ->
                    shown = saved
                    failAt != "alarm" || saved == empty
                },
                exactAlarmsAllowed = { true },
            )
            assertEquals(failAt == null, result)
            assertEquals(if (result) selection.state else empty, repository.load())
            assertEquals(repository.load(), shown)
            assertEquals(if (result) selection.visibility else NewInstallationVisibility, visibility)
            assertEquals(if (result) selection.reminders else defaults, reminders)
        }
    }

    @Test
    fun everyExampleIsReadableWithoutRecordsOrReminders() {
        Example.entries.forEach { example ->
            val store = CurrentTrackerStore()
            val repository = trackerRepository(store)
            assertTrue(repository.save(empty))
            val views = example.views(context::getString)
            val selection = empty.previewExample(views, today).selection(empty, ReminderSettings())
            val saved = requireNotNull(repository.createExample(selection))
            assertEquals(saved, trackerRepository(store).load())
            assertFalse(saved.hasRecords)
            assertEquals(views.size, selection.count)
            assertEquals(example == Example.Sam, saved.activity?.activities?.isNotEmpty())
            assertTrue(saved.checklists.flatMap { it.checkpoints }.none { it.remind })
            assertTrue(saved.time.none { it.checkpoint.remind })
            assertTrue(saved.measurements.none { it.checkpoint.remind })
            assertTrue(saved.questions.none { it.checkpoint.remind })
        }
    }
}
