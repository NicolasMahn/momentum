package de.nicolasmahn.momentum.feature.tracker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.feature.settings.ReminderAccessRequirement
import de.nicolasmahn.momentum.feature.settings.SettingsSection
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerReminderFlowTest {
    private val counterType = TrackerTypeId("counter")
    private val target = TrackerReminderRef(TrackerRef(counterType, "water"), "daily")

    @Test
    fun ordinaryEditsStandWhileTheSwitchWaitsForNotifications() {
        val flow = TrackerReminderFlow()
        var ordinarySaved = false
        val started = flow.start(
            target,
            notificationsAllowed = false,
            saveOrdinary = { ordinarySaved = true; ViewWrite.Stored },
            saveAll = { error("The reminder cannot be enabled before access.") },
        )

        assertTrue(ordinarySaved)
        assertEquals(ViewWrite.ReminderWaits, started.write)
        assertEquals(TrackerReminderEffect.RequestAccess(ReminderAccessRequirement.Notifications), started.effect)
        assertEquals(PendingTrackerReminder(target, ReminderAccessRequirement.Notifications), flow.pending)
        val enabled = mutableListOf<String>()
        val modules = fourthModule { enabled += "enabled"; ViewWrite.Stored }

        assertTrue(enabled.isEmpty())
        assertEquals(
            TrackerReminderEffect.Finished(target, ViewWrite.Stored),
            flow.answer(notificationsAllowed = true, modules),
        )
        assertEquals(listOf("enabled"), enabled)
        assertNull(flow.pending)
    }

    @Test
    fun theGrantResolvesTheLatestCommandOfAnUnknownKindAndConsumesIntentBeforeCallingIt() {
        val flow = awaitingNotifications()
        val enabled = mutableListOf<Pair<String, Int>>()
        // The module shown before leaving for permission must never be captured by the flow.
        val old = fourthModule { enabled += "Water" to 8; ViewWrite.Stored }
        val current = fourthModule {
            assertNull(flow.pending)
            assertEquals(TrackerReminderEffect.None, flow.answer(true, fourthModule { error("Reentrant grant.") }))
            enabled += "Glasses of water" to 10
            ViewWrite.Stored
        }

        assertEquals(TrackerReminderEffect.Finished(target, ViewWrite.Stored), flow.answer(true, current))
        assertEquals(TrackerReminderEffect.None, flow.answer(true, old))
        assertEquals(listOf("Glasses of water" to 10), enabled)
    }

    @Test
    fun denialLeavesTheSwitchOffAndDiscardsTheIntent() {
        val modules = fourthModule { error("A denied permission cannot enable a reminder.") }
        val notifications = awaitingNotifications()
        assertEquals(TrackerReminderEffect.Refused(target), notifications.answer(false, modules))
        assertNull(notifications.pending)
        assertEquals(TrackerReminderEffect.None, notifications.answer(true, modules))
    }

    @Test
    fun aDeletedViewOrRemovedReminderIsReportedExplicitly() {
        val noView = TrackerModules(emptyList())
        val noReminder = fourthModule(reminders = emptyList())

        listOf(noView, noReminder).forEach { modules ->
            val flow = awaitingNotifications()
            assertEquals(TrackerReminderEffect.Unavailable(target), flow.answer(true, modules))
            assertNull(flow.pending)
        }
    }

    @Test
    fun aFailedOrdinarySaveDoesNotStartAPermissionContinuation() {
        listOf(ViewWrite.NotStored).forEach { failed ->
            val flow = TrackerReminderFlow()
            val started = flow.start(target, false, { failed }, { error("No full save without access.") })

            assertEquals(failed, started.write)
            assertEquals(TrackerReminderEffect.Finished(target, failed), started.effect)
            assertNull(flow.pending)
        }
    }

    @Test
    fun ordinaryEditsStoredWithoutAnAlarmStillAllowThePermissionRetry() {
        val flow = TrackerReminderFlow()
        val started = flow.start(target, false, { ViewWrite.StoredWithoutAlarm }, { error("Access is still missing.") })

        assertEquals(ViewWrite.ReminderWaits, started.write)
        assertEquals(TrackerReminderEffect.RequestAccess(ReminderAccessRequirement.Notifications), started.effect)
        assertEquals(target, flow.pending?.target)
    }

    @Test
    fun aReadySaveWritesEverythingImmediatelyAndReturnsTheActualWriteResult() {
        val flow = TrackerReminderFlow()
        val started = flow.start(
            target, true,
            saveOrdinary = { error("No separate ordinary write when access is already granted.") },
            saveAll = { ViewWrite.NotStored },
        )

        assertEquals(ViewWrite.NotStored, started.write)
        assertEquals(TrackerReminderEffect.Finished(target, ViewWrite.NotStored), started.effect)
        assertNull(flow.pending)
    }

    @Test
    fun enablingFailureIsReportedWithoutLeavingARetryableOldIntent() {
        val flow = awaitingNotifications()
        val modules = fourthModule { ViewWrite.StoredWithoutAlarm }

        assertEquals(TrackerReminderEffect.Finished(target, ViewWrite.StoredWithoutAlarm), flow.answer(true, modules))
        assertNull(flow.pending)
        assertEquals(TrackerReminderEffect.None, flow.answer(true, modules))
    }

    @Test
    fun anAlreadyEnabledCurrentReminderDoesNotRunTheEnableCommandAgain() {
        val flow = awaitingNotifications()
        val modules = fourthModule(reminders = listOf(TrackerReminderCommand("daily", enabled = true) { error("Already enabled.") }))

        assertEquals(TrackerReminderEffect.Finished(target, ViewWrite.Stored), flow.answer(true, modules))
    }

    @Test
    fun theSavedContinuationContainsOnlyStableIntentAndResolvesCurrentStateAfterRestore() {
        val flow = awaitingNotifications()
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = value is String || value is List<*>
        }
        val saved = with(TrackerReminderFlow.Saver) { scope.save(flow) }
        assertEquals(listOf("counter", "water", "daily", "Notifications"), saved)
        val restored = requireNotNull(TrackerReminderFlow.Saver.restore(requireNotNull(saved)))
        assertEquals(flow.pending, restored.pending)
        var enabled = 0

        assertEquals(
            TrackerReminderEffect.Finished(target, ViewWrite.Stored),
            restored.answer(true, fourthModule { enabled++; ViewWrite.Stored }),
        )
        assertEquals(1, enabled)
        assertNull(restored.pending)
    }

    private fun awaitingNotifications(): TrackerReminderFlow {
        val flow = TrackerReminderFlow()
        flow.start(target, false, { ViewWrite.Stored }, { error("Notifications are missing.") })
        return flow
    }

    /** A fourth kind contributes its own namespace and capability without changing the coordinator. */
    private fun fourthModule(enable: () -> ViewWrite): TrackerModules =
        fourthModule(listOf(TrackerReminderCommand("daily", enabled = false, enable)))

    private fun fourthModule(reminders: List<TrackerReminderCommand>): TrackerModules {
        val builtIns = listOf("measurement", "questions", "time").map { EmptyModule(TrackerTypeId(it)) }
        val counter = object : TrackerModule {
            override val typeId = counterType
            override val views = listOf(object : TrackerView {
                override val ref = target.view
                override val label = "Water"
                override val settingsSections = emptyList<SettingsSection>()
                override val tagName = "water"
                override val visible = true
                override val reminders = reminders
                override val opensOnReminderDate = false
                override fun setVisible(visible: Boolean) = true
                @Composable override fun identity(): ViewIdentity = error("No UI in this test.")
                @Composable override fun Screen(host: TrackerScreenHost) = Unit
                @Composable override fun Settings(host: TrackerSettingsHost) = Unit
            })
            override val creation: TrackerCreation? = null
        }
        return TrackerModules(builtIns + counter)
    }

    private class EmptyModule(override val typeId: TrackerTypeId) : TrackerModule {
        override val views = emptyList<TrackerView>()
        override val creation: TrackerCreation? = null
    }
}
