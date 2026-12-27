package de.nicolasmahn.momentum.feature.tracker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.feature.settings.ReminderAccessRequirement
import de.nicolasmahn.momentum.feature.settings.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerVisibilityFlowTest {
    private val ref = TrackerRef(TrackerTypeId("counter"), "water")

    @Test
    fun showingARemindingTrackerWaitsForNotificationsAndWritesOnce() {
        val view = CounterView()
        val flow = TrackerVisibilityFlow()

        assertEquals(
            TrackerVisibilityEffect.RequestAccess(ReminderAccessRequirement.Notifications),
            flow.change(view, visible = true, notificationsAllowed = false),
        )
        assertTrue(view.writes.isEmpty())
        assertEquals(PendingTrackerVisibility(ref, ReminderAccessRequirement.Notifications), flow.pending)
        assertEquals(TrackerVisibilityEffect.Changed(ref, true), flow.answer(true, modules(view)))
        assertNull(flow.pending)
        assertEquals(TrackerVisibilityEffect.None, flow.answer(true, modules(view)))
        assertEquals(listOf(true), view.writes)
    }

    @Test
    fun aGrantFindsTheLatestFourthKindAndConsumesIntentBeforeExecutingItsCommand() {
        val old = CounterView()
        val flow = awaitingNotifications(old)
        val current = CounterView(beforeWrite = {
            assertNull(flow.pending)
            assertEquals(TrackerVisibilityEffect.None, flow.answer(true, modules(old)))
        })

        assertEquals(TrackerVisibilityEffect.Changed(ref, true), flow.answer(true, modules(current)))

        assertEquals(listOf(true), current.writes)
        assertTrue(old.writes.isEmpty())
    }

    @Test
    fun denialLeavesTheTrackerHiddenAndDiscardsTheIntent() {
        val view = CounterView()
        val notifications = awaitingNotifications(view)
        assertEquals(TrackerVisibilityEffect.Refused(ref), notifications.answer(false, modules(view)))
        assertNull(notifications.pending)
        assertEquals(TrackerVisibilityEffect.None, notifications.answer(true, modules(view)))
        assertTrue(view.writes.isEmpty())
    }

    @Test
    fun aDeletedTrackerIsReportedWithoutExecutingTheOldVisibilityCommand() {
        val deleted = CounterView()
        val flow = awaitingNotifications(deleted)

        assertEquals(TrackerVisibilityEffect.Unavailable(ref), flow.answer(true, modules()))
        assertNull(flow.pending)
        assertTrue(deleted.writes.isEmpty())
    }

    @Test
    fun hidingNeedsNoAccessAndCancelsAnOlderShowIntent() {
        val view = CounterView()
        val flow = awaitingNotifications(view)

        assertEquals(TrackerVisibilityEffect.Changed(ref, true), flow.change(view, false, false))
        assertEquals(listOf(false), view.writes)
        assertNull(flow.pending)
        assertEquals(TrackerVisibilityEffect.None, flow.answer(true, modules(view)))
    }

    @Test
    fun showingWithoutEnabledRemindersNeedsNoAccess() {
        listOf(emptyList(), listOf(reminder(enabled = false))).forEach { reminders ->
            val view = CounterView(reminders = reminders)
            val flow = TrackerVisibilityFlow()

            assertEquals(TrackerVisibilityEffect.Changed(ref, true), flow.change(view, true, false))
            assertEquals(listOf(true), view.writes)
            assertNull(flow.pending)
        }
    }

    @Test
    fun aStorageFailureIsReportedAndCancelMakesLaterAnswersInert() {
        val refusingStore = CounterView(stored = false)
        val flow = awaitingNotifications(refusingStore)
        assertEquals(TrackerVisibilityEffect.Changed(ref, false), flow.answer(true, modules(refusingStore)))
        assertNull(flow.pending)

        val cancelled = awaitingNotifications(refusingStore)
        cancelled.cancel()
        assertNull(cancelled.pending)
        assertEquals(TrackerVisibilityEffect.None, cancelled.answer(true, modules(refusingStore)))
        assertEquals(listOf(true), refusingStore.writes)
    }

    @Test
    fun theSaverKeepsOnlyTheStableIdentityAndPermissionStage() {
        val old = CounterView()
        val flow = awaitingNotifications(old)
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = value is String || value is List<*>
        }
        val saved = with(TrackerVisibilityFlow.Saver) { scope.save(flow) }
        assertEquals(listOf("counter", "water", "Notifications"), saved)
        val restored = requireNotNull(TrackerVisibilityFlow.Saver.restore(requireNotNull(saved)))
        assertEquals(flow.pending, restored.pending)
        val current = CounterView()

        assertEquals(TrackerVisibilityEffect.Changed(ref, true), restored.answer(true, modules(current)))
        assertTrue(old.writes.isEmpty())
        assertEquals(listOf(true), current.writes)
        assertNull(restored.pending)
    }

    private fun awaitingNotifications(view: TrackerView): TrackerVisibilityFlow = TrackerVisibilityFlow().also {
        it.change(view, true, false)
    }

    /** The app can discover a fourth kind without adding its identity to a closed kind switch. */
    private fun modules(vararg views: TrackerView): TrackerModules {
        val builtIns = listOf("measurement", "questions", "time").map { Module(TrackerTypeId(it)) }
        return TrackerModules(builtIns + Module(ref.type, views.toList()))
    }

    private inner class CounterView(
        override val reminders: List<TrackerReminderCommand> = listOf(reminder()),
        private val stored: Boolean = true,
        private val beforeWrite: () -> Unit = {},
    ) : TrackerView {
        override val ref = this@TrackerVisibilityFlowTest.ref
        override val label = "Water"
        override val settingsSections = emptyList<SettingsSection>()
        override val tagName = "water"
        override val visible = false
        override val opensOnReminderDate = false
        val writes = mutableListOf<Boolean>()

        override fun setVisible(visible: Boolean): Boolean {
            beforeWrite()
            writes += visible
            return stored
        }

        @Composable override fun identity(): ViewIdentity = error("No UI in this test.")
        @Composable override fun Screen(host: TrackerScreenHost) = Unit
        @Composable override fun Settings(host: TrackerSettingsHost) = Unit
    }

    private class Module(
        override val typeId: TrackerTypeId,
        override val views: List<TrackerView> = emptyList(),
    ) : TrackerModule {
        override val creation: TrackerCreation? = null
    }

    private fun reminder(enabled: Boolean = true) = TrackerReminderCommand("daily", enabled) {
        error("Changing visibility must not edit the reminder switch.")
    }
}
