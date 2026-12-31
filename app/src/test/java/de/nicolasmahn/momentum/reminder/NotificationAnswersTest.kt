package de.nicolasmahn.momentum.reminder

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.DayCheckpointId
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.persistence.PreferencesTrackerRepository
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Presses the action on the posted notification itself, so what it carries and what its receiver
 * reads stay the same: the answer reaches the stored records, for the day it was asked about.
 * What an answer does in every other case is [ReminderActionsTest]'s.
 */
@RunWith(RobolectricTestRunner::class)
class NotificationAnswersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val days = ReminderDays(dueDay = LocalDate.parse("2026-10-14"), recordDay = LocalDate.parse("2026-10-13"))
    private val waist = testMadeMeasurement()
    private val plants = ChecklistConfiguration(
        id = "chk_plants",
        label = "Plants",
        icon = ViewIcon.Checklist,
        hue = ViewHue.Sky,
        checkpoints = listOf(Checkpoint("cpt_morning", CheckpointTime.Fixed(LocalTime.of(8, 0)), remind = false)),
        items = listOf(ChecklistItem("itm_water", "Water the plants")),
    )

    @Before fun allowNotifications() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test fun aNumberTypedIntoTheReminderIsStoredForTheDayItAskedAbout() {
        PreferencesTrackerRepository(context).save(AppState(measurements = listOf(waist)))
        val key = slotKey(ReminderViewKind.Measurement, waist.id, DayCheckpointId)
        assertTrue(ChecklistReminderNotification(context).show(waist, key, days, quietly = false))

        press(key, reply = "81.5")

        val stored = PreferencesTrackerRepository(context).load().measurementLogs.single()
        assertEquals(waist.id to "2026-10-13", stored.measurementId to stored.dateKey)
        assertEquals(81.5, stored.value, 0.0)
        assertNull(posted(key))
    }

    @Test fun markAllDoneTicksTheRecordItAskedAbout() {
        PreferencesTrackerRepository(context).save(AppState(checklists = listOf(plants)))
        val key = slotKey(plants.id, "cpt_morning")
        assertTrue(ChecklistReminderNotification(context).show(plants, plants.checkpoints.single(), plants.items, key, days, quietly = false))

        press(key)

        val stored = PreferencesTrackerRepository(context).load().checklistDays.single()
        assertEquals("2026-10-13", stored.dateKey)
        assertEquals(setOf("cpt_morning/itm_water"), stored.ticks)
        assertNull(posted(key))
    }

    /** Without its day an answer could only be guessed into a record, so it is dropped. */
    @Test fun anAnswerThatLostItsDayStoresNothing() {
        PreferencesTrackerRepository(context).save(AppState(measurements = listOf(waist), checklists = listOf(plants)))
        val waistKey = slotKey(ReminderViewKind.Measurement, waist.id, DayCheckpointId)
        val plantsKey = slotKey(plants.id, "cpt_morning")
        ChecklistReminderNotification(context).show(waist, waistKey, days, quietly = false)
        ChecklistReminderNotification(context).show(plants, plants.checkpoints.single(), plants.items, plantsKey, days, quietly = false)

        listOf(ExtraActionDueDay, ExtraActionRecordDay).forEach { day ->
            val reply = answer(waistKey).withReply(action(waistKey), "81.5").apply { removeExtra(day) }
            MeasurementReplyReceiver().onReceive(context, reply)
            MarkAllDoneReceiver().onReceive(context, answer(plantsKey).apply { removeExtra(day) })
        }

        val stored = PreferencesTrackerRepository(context).load()
        assertTrue(stored.measurementLogs.isEmpty() && stored.checklistDays.isEmpty())
    }

    /** Sent as Android sends it: a receiver missing in the manifest, or a reply that may not be added, stores nothing. */
    private fun press(key: String, reply: String? = null) {
        val action = action(key)
        action.actionIntent.send(context, 0, reply?.let { Intent().withReply(action, it) })
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun action(key: String): Notification.Action = requireNotNull(posted(key)).actions.single()

    private fun answer(key: String) = Intent(shadowOf(action(key).actionIntent).savedIntent)

    private fun Intent.withReply(action: Notification.Action, reply: String) = apply {
        RemoteInput.addResultsToIntent(action.remoteInputs, this, Bundle().apply { putCharSequence(action.remoteInputs.single().resultKey, reply) })
    }

    private fun posted(key: String): Notification? =
        shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(key, ChecklistReminderRequestCode)
}
