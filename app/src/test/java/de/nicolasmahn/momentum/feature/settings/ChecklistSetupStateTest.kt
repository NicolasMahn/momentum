package de.nicolasmahn.momentum.feature.settings

import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.checklist.applyingEdits
import de.nicolasmahn.momentum.domain.checklist.starterChecklist
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistSetupStateTest {
    private val today = LocalDate.parse("2026-10-14")
    private val state = ChecklistSetupState(AppState().starterChecklist("Checklist", today))

    @Test
    fun aSplitKeepsTheTypedRowsAndEachGroupNeedsItsOwnItem() {
        assertFalse(state.touched)
        state.name = "Care"
        val morning = state.starter.checkpoints.single().id
        state.items = mapOf(morning to listOf("Brush", "", "Wash"))
        state.addGroup("Morning", "Evening")
        val evening = state.starter.checkpoints.last().id
        assertFalse(state.create(today) { _, _ -> error("No evening item yet") })
        state.items = state.items + (evening to listOf("Floss"))
        val saved = requireNotNull(with(ChecklistSetupState.Saver) { SaverScope { true }.save(state) })
        val restored = requireNotNull(ChecklistSetupState.Saver.restore(saved))
        assertEquals(state.starter, restored.starter)
        assertEquals(state.items, restored.items)

        val tomorrow = today.plusDays(1)
        val creations = mutableListOf<ChecklistConfiguration>()
        assertFalse(restored.create(tomorrow) { _, _ -> false })
        repeat(2) {
            assertTrue(restored.create(tomorrow) { starter, edits ->
                creations += starter.applyingEdits(edits, tomorrow)
                true
            })
        }
        val view = creations.single()
        assertEquals("Care", view.label)
        assertEquals(listOf("Brush", "Wash", "Floss"), view.items.map { it.label })
        assertEquals(listOf(morning, morning, evening), view.items.map { it.checkpoints?.single() })
        assertTrue(view.items.all { it.from == tomorrow })
        assertTrue(view.checkpoints.all { it.from == tomorrow && !it.remind })
        assertTrue(view.rewards != null)
    }

    @Test
    fun aRuleBelongsToItsItemAcrossRenamingSplittingAndRestoration() {
        val point = state.starter.checkpoints.single().id
        state.items = mapOf(point to listOf("Water", "Prune"))
        val id = state.itemEdits().last().itemId
        val target = ChecklistTarget.PerWeek(2)
        val rules = listOf(ChecklistEdit.SetItemTarget(id, target))
        state.items = mapOf(point to listOf("", "Trim"))
        state.addGroup("Morning", "Evening")
        state.items = state.items + (state.starter.checkpoints.last().id to listOf("Tidy"))
        val saved = requireNotNull(with(ChecklistSetupState.Saver) { SaverScope { true }.save(state) })
        val restored = requireNotNull(ChecklistSetupState.Saver.restore(saved))
        assertTrue(restored.create(today, rules) { starter, edits ->
            val made = starter.applyingEdits(edits, today)
            assertEquals(listOf("Trim", "Tidy"), made.items.map { it.label })
            assertEquals(target, made.items.first().target)
            assertNull(made.items.last().target)
            true
        })
    }

    @Test
    fun removingTheOnlyOtherGroupLeavesAPlainChecklist() {
        state.name = "Home"
        state.addGroup("Morning", "Evening")
        val (first, last) = state.starter.checkpoints
        state.items = mapOf(first.id to listOf("Water"), last.id to listOf("Tidy"))
        state.removeGroup(first.id)
        assertNull(state.starter.checkpoints.single().label)
        assertTrue(state.create(today) { starter, edits ->
            val item = starter.applyingEdits(edits, today).items.single()
            assertEquals("Tidy", item.label)
            assertNull(item.checkpoints)
            true
        })
    }

    @Test
    fun splittingAgainKeepsAnEnabledEveningReminderWithItsItems() {
        state.addGroup("Morning", "Evening")
        val times = state.starter.checkpoints.map { it.at }
        val (morning, evening) = state.starter.checkpoints
        state.items = mapOf(evening.id to listOf("Brush"))
        val edits = listOf(ChecklistEdit.SetCheckpointRemind(evening.id, true))
        state.removeGroup(morning.id, state.starter.applyingEdits(edits, today))
        state.addGroup("Morning", "Evening")
        val points = state.starter.applyingEdits(edits, today).checkpoints
        assertEquals(times, points.map { it.at })
        assertFalse(points.first().remind)
        assertTrue(points.last().remind)
        assertEquals(listOf("Brush"), state.items[points.last().id])
    }

    @Test
    fun splittingAgainKeepsTheSurvivingItemsAndRestoresMorningAndEveningTimes() {
        state.addGroup("Morning", "Evening")
        val times = state.starter.checkpoints.map { it.at }
        val (morning, evening) = state.starter.checkpoints
        state.items = mapOf(evening.id to listOf("Brush"))
        state.removeGroup(morning.id)
        state.addGroup("Morning", "Evening")
        assertEquals(times, state.starter.checkpoints.map { it.at })
        assertEquals(listOf("Brush"), state.items[state.starter.checkpoints.first().id])
    }
}
