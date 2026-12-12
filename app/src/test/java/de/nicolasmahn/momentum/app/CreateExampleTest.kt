package de.nicolasmahn.momentum.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.feature.settings.ExampleSetup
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
        val choice = ExampleSetup(Example.Jonas.views(context::getString).filterNot { it is ExampleView.Measurement })

        store.writable = false
        assertNull(repository.createExample(choice, today))
        assertEquals(empty, repository.load())
        store.writable = true
        val saved = requireNotNull(repository.createExample(choice, today))
        assertEquals(before + 1, store.commits)
        assertEquals(saved, trackerRepository(store).load())
        assertFalse(saved.hasRecords)
        assertTrue(saved.measurements.isEmpty())
        val checklist = saved.checklists.single()
        assertEquals((choice.views.first() as ExampleView.Checklist).items, checklist.items.map { it.label })
        assertTrue(checklist.items.all { it.from == today })
        assertNotNull(checklist.rewards)
        assertEquals(180, saved.time.single().goal.current)
        assertNotNull(saved.time.single().rewards)
        assertNull(repository.createExample(choice, today))
        assertEquals(saved, repository.load())
    }

    @Test
    fun everyExampleIsReadableWithoutRecordsOrReminders() {
        Example.entries.forEach { example ->
            val store = CurrentTrackerStore()
            val repository = trackerRepository(store)
            assertTrue(repository.save(empty))
            val views = example.views(context::getString)
            val saved = requireNotNull(repository.createExample(ExampleSetup(views), today))
            assertEquals(saved, trackerRepository(store).load())
            assertFalse(saved.hasRecords)
            assertEquals(views.size, saved.checklists.size + saved.time.size + saved.measurements.size + saved.questions.size)
            assertTrue(saved.checklists.flatMap { it.checkpoints }.none { it.remind })
            assertTrue(saved.time.none { it.checkpoint.remind })
            assertTrue(saved.measurements.none { it.checkpoint.remind })
            assertTrue(saved.questions.none { it.checkpoint.remind })
        }
    }
}
