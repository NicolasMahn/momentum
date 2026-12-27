package de.nicolasmahn.momentum.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.measurement.withWeight
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.persistence.PreferencesTrackerRepository
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import de.nicolasmahn.momentum.domain.questions.testMadeQuestions
import de.nicolasmahn.momentum.domain.questions.withEating
import de.nicolasmahn.momentum.domain.time.testMadeTime
import de.nicolasmahn.momentum.domain.time.withReading
import de.nicolasmahn.momentum.domain.activity.withActivity

/**
 * What a checklist's reminder left on the phone before a measurement could remind is still that
 * checklist's afterwards: its alarm, the intent that alarm delivers, and its bookkeeping. Each is
 * written out here as the version before wrote it, never built by the code under test.
 */
@RunWith(RobolectricTestRunner::class)
class ReminderAlarmIdentityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val plants = ChecklistConfiguration(
        id = "chk_plants",
        label = "Plants",
        icon = ViewIcon.Plant,
        hue = ViewHue.Forest,
        checkpoints = listOf(Checkpoint("cpt_morning", CheckpointTime.Fixed(LocalTime.of(8, 0)), remind = true)),
        items = listOf(ChecklistItem("itm_water", "Water the plants")),
    )
    private val plantsSlot = ReminderSlot(ReminderViewKind.Checklist, "chk_plants", "cpt_morning", CheckpointTime.Fixed(LocalTime.of(8, 0)))

    @Before fun allowRemindersToArrive() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    /** Without exact alarms a reminder still rings, when Android finds the moment for it. */
    @Test fun aReminderNeedsNoExactAlarmsAndUsesThemWhereAllowed() {
        val windowAndroidChooses = -1L
        fun window(exactAllowed: Boolean): Long {
            ShadowAlarmManager.setCanScheduleExactAlarms(exactAllowed)
            assertTrue(AndroidChecklistReminderGateway(context).schedule(plantsSlot, null, ReminderTime(7, 0), null))
            return shadowOf(alarms).scheduledAlarms.single().windowLengthMs
        }
        assertEquals(windowAndroidChooses, window(exactAllowed = false))
        assertEquals(0L, window(exactAllowed = true))
    }

    /** Opening the app sets every alarm again, which must not lose one Android has not delivered yet. */
    @Test fun aReminderStillToRingSurvivesTheAppBeingOpened() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        fun setAt(time: String, slot: ReminderSlot = plantsSlot): String {
            val now = ZonedDateTime.parse("2026-12-28T$time:00+01:00[Europe/Berlin]")
            assertTrue(AndroidChecklistReminderGateway(context) { now }.schedule(slot, null, ReminderTime(7, 0), null))
            return Instant.ofEpochMilli(shadowOf(alarms).scheduledAlarms.single().triggerAtMs).atZone(now.zone).toLocalDateTime().toString()
        }
        assertEquals("2026-12-28T08:00", setAt("07:30"))
        assertEquals("2026-12-28T08:00", setAt("08:05"))
        // Another time chosen meanwhile is the one that counts.
        assertEquals("2026-12-28T20:00", setAt("08:06", plantsSlot.copy(at = CheckpointTime.Fixed(LocalTime.of(20, 0)))))

    }

    /** Two views remind at one time: the first to ring leaves the other's alarm alone and moves on to its own next day. */
    @Test fun aReminderThatRangMovesOnWhileAnotherIsStillToRing() {
        val now = ZonedDateTime.parse("2026-12-28T08:00:01+01:00[Europe/Berlin]")
        val gateway = AndroidChecklistReminderGateway(context) { now }
        val other = plantsSlot.copy(viewId = "chk_other")
        listOf(plantsSlot, other).forEach { AndroidChecklistReminderGateway(context) { now.minusMinutes(5) }.schedule(it, null, ReminderTime(7, 0), null) }

        gateway.schedule(plantsSlot, now.toLocalDate().plusDays(1), ReminderTime(7, 0), null)
        gateway.schedule(other, null, ReminderTime(7, 0), null)

        assertEquals(
            listOf("2026-12-28", "2026-12-29"),
            shadowOf(alarms).scheduledAlarms.map { Instant.ofEpochMilli(it.triggerAtMs).atZone(now.zone).toLocalDate().toString() }.sorted(),
        )
    }

    /** A stopped app loses its alarms, so nothing waits for one that will never ring. */
    @Test fun anAlarmThePhoneDroppedIsSetAgain() {
        val now = ZonedDateTime.now()
        val alarm = ReminderAlarm(context, "test", 1, Intent("test"))
        alarm.set(now.minusMinutes(1).toInstant().toEpochMilli())
        assertNotNull(alarm.overdue(now))

        PendingIntent.getBroadcast(context, 1, Intent("test"), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE).cancel()
        assertNull(alarm.overdue(now))

        alarm.set(now.minusMinutes(1).toInstant().toEpochMilli())
        ReminderRescheduleReceiver().onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertNull(alarm.overdue(now))
    }

    /** The intent of a checklist's alarm exactly as the version before this block built it. */
    private fun alarmIntentSetBefore() = Intent(context, ChecklistReminderReceiver::class.java).apply {
        action = "de.nicolasmahn.momentum.action.CHECKLIST_REMINDER"
        data = Uri.parse("momentum://reminder/chk_plants%2Fcpt_morning")
        putExtra("de.nicolasmahn.momentum.extra.REMINDER_CHECKLIST_ID", "chk_plants")
        putExtra("de.nicolasmahn.momentum.extra.REMINDER_CHECKPOINT_ID", "cpt_morning")
    }

    private fun setAlarmAsBefore() = alarms.setExactAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        1_000L,
        PendingIntent.getBroadcast(context, 20_000, alarmIntentSetBefore(), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
    )

    @Test fun aChecklistsAlarmSetBeforeIsReplacedByItsSlotNeverSetTwice() {
        setAlarmAsBefore()
        assertEquals(1, shadowOf(alarms).scheduledAlarms.size)

        assertTrue(AndroidChecklistReminderGateway(context).schedule(plantsSlot, earliestDate = null, fallbackAlarmTime = ReminderTime(7, 0), fixedBedtime = null))

        val set = shadowOf(alarms).scheduledAlarms.single()
        assertTrue(set.triggerAtMs > 1_000L)
        // What it delivers names the checklist exactly as it did.
        val delivered = shadowOf(requireNotNull(set.operation)).savedIntent
        assertTrue(delivered.filterEquals(alarmIntentSetBefore()))
        assertEquals("chk_plants", delivered.getStringExtra("de.nicolasmahn.momentum.extra.REMINDER_CHECKLIST_ID"))
        assertEquals("cpt_morning", delivered.getStringExtra("de.nicolasmahn.momentum.extra.REMINDER_CHECKPOINT_ID"))
        assertEquals(setOf("de.nicolasmahn.momentum.extra.REMINDER_CHECKLIST_ID", "de.nicolasmahn.momentum.extra.REMINDER_CHECKPOINT_ID"), delivered.extras?.keySet())
    }

    @Test fun aChecklistsAlarmSetBeforeIsCancelledByItsKeyAndByNoMeasurements() {
        setAlarmAsBefore()
        val gateway = AndroidChecklistReminderGateway(context)
        // A measurement under the checklist's ID, with a checkpoint under its checkpoint's.
        val measurement = ReminderSlot(ReminderViewKind.Measurement, "chk_plants", "cpt_morning", CheckpointTime.Fixed(LocalTime.of(9, 0)))
        assertTrue(gateway.schedule(measurement, earliestDate = null, fallbackAlarmTime = ReminderTime(7, 0), fixedBedtime = null))
        assertEquals(2, shadowOf(alarms).scheduledAlarms.size)

        gateway.cancel(measurement.key)
        assertTrue(shadowOf(requireNotNull(shadowOf(alarms).scheduledAlarms.single().operation)).savedIntent.filterEquals(alarmIntentSetBefore()))

        gateway.cancel("chk_plants/cpt_morning")
        assertEquals(0, shadowOf(alarms).scheduledAlarms.size)
    }

    /** Delivered after the update, the alarm rings its checklist and sets tomorrow's, once. */
    @Test fun anAlarmSetBeforeStillRingsItsChecklist() {
        PreferencesTrackerRepository(context).save(AppState(checklists = listOf(plants)).withWeight().withEating().withReading().withActivity())
        setAlarmAsBefore()

        ChecklistReminderReceiver().onReceive(context, alarmIntentSetBefore())

        val posted = requireNotNull(shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification("chk_plants/cpt_morning", 20_000))
        assertEquals("Plants", posted.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertTrue(shadowOf(requireNotNull(shadowOf(alarms).scheduledAlarms.single().operation)).savedIntent.filterEquals(alarmIntentSetBefore()))
        assertEquals(setOf("chk_plants/cpt_morning"), PreferencesChecklistReminderRuntime(context).scheduled())
    }

    /**
     * A measurement's alarm, delivered, rings that measurement under its own tag and never the
     * checklist that shares its ID and its checkpoint's; the checklist's alarm rings the checklist.
     */
    @Test fun eachKindsAlarmRingsItsOwnViewUnderOneId() {
        val checklist = plants.copy(id = "same", checkpoints = listOf(plants.checkpoints.single().copy(id = "day")))
        val mood = testMadeMeasurement(id = "same", label = "Mood", unit = "", step = "1").let { it.copy(checkpoint = it.checkpoint.copy(remind = true)) }
        PreferencesTrackerRepository(context).save(AppState(checklists = listOf(checklist)).withWeight().withEating().withReading().withActivity().let { it.copy(measurements = it.measurements + mood) })
        assertTrue(context.checklistReminderCoordinator().reconcile())
        val delivered = shadowOf(alarms).scheduledAlarms.map { shadowOf(requireNotNull(it.operation)).savedIntent }
        assertEquals(
            listOf("momentum://reminder/same%2Fday", "momentum://reminder/measurement%2Fsame%2Fday"),
            delivered.map { it.dataString },
        )
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))

        ChecklistReminderReceiver().onReceive(context, delivered[1])
        assertEquals("Mood", notifications.getNotification("measurement/same/day", 20_000)?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertNull(notifications.getNotification("same/day", 20_000))

        ChecklistReminderReceiver().onReceive(context, delivered[0])
        assertEquals("Plants", notifications.getNotification("same/day", 20_000)?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(2, shadowOf(alarms).scheduledAlarms.size)
        assertEquals(setOf("same/day", "measurement/same/day"), PreferencesChecklistReminderRuntime(context).posted().keys)
    }

    /**
     * A questions view's alarm names its view in an extra of its own and its slot in its data, and
     * delivered it rings that view alone: not the checklist nor the measurement that share its ID
     * and its checkpoint's, whose alarms are what they were.
     */
    @Test fun aQuestionsViewsAlarmRingsItsOwnViewUnderAnIdAllThreeKindsShare() {
        val checklist = plants.copy(id = "qst_same", checkpoints = listOf(plants.checkpoints.single().copy(id = "day")))
        val mood = testMadeMeasurement(id = "qst_same", label = "Mood", unit = "", step = "1").let { it.copy(checkpoint = it.checkpoint.copy(remind = true)) }
        val evening = testMadeQuestions(id = "qst_same", label = "Evening", madeOn = LocalDate.parse("2026-01-01")).let { it.copy(checkpoint = it.checkpoint.copy(remind = true)) }
        PreferencesTrackerRepository(context).save(
            AppState(checklists = listOf(checklist)).withWeight().withEating().withReading().withActivity().let { it.copy(measurements = it.measurements + mood, questions = it.questions + evening) },
        )
        assertTrue(context.checklistReminderCoordinator().reconcile())
        val delivered = shadowOf(alarms).scheduledAlarms.map { shadowOf(requireNotNull(it.operation)).savedIntent }
        assertEquals(
            listOf("momentum://reminder/qst_same%2Fday", "momentum://reminder/measurement%2Fqst_same%2Fday", "momentum://reminder/questions%2Fqst_same%2Fday"),
            delivered.map { it.dataString },
        )
        assertEquals(
            listOf("REMINDER_CHECKLIST_ID", "REMINDER_MEASUREMENT_ID", "REMINDER_QUESTIONS_ID").map { setOf("de.nicolasmahn.momentum.extra.$it", "de.nicolasmahn.momentum.extra.REMINDER_CHECKPOINT_ID") },
            delivered.map { it.extras?.keySet() },
        )
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))

        ChecklistReminderReceiver().onReceive(context, delivered[2])
        assertEquals("Evening", notifications.getNotification("questions/qst_same/day", 20_000)?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertNull(notifications.getNotification("qst_same/day", 20_000))
        assertNull(notifications.getNotification("measurement/qst_same/day", 20_000))
        assertEquals(3, shadowOf(alarms).scheduledAlarms.size)
        assertEquals(setOf("questions/qst_same/day"), PreferencesChecklistReminderRuntime(context).posted().keys)
    }

    /**
     * A time view's alarm names its view in an extra of its own and its slot in its data, and
     * delivered it rings that view alone, saying the minutes its week still asks for: not the
     * measurement that shares its ID and its checkpoint's, whose alarm is what it was.
     */
    @Test fun aTimeViewsAlarmRingsItsOwnViewUnderAnIdAMeasurementShares() {
        val mood = testMadeMeasurement(id = "tim_k2p9", label = "Mood", unit = "", step = "1").let { it.copy(checkpoint = it.checkpoint.copy(remind = true)) }
        val piano = testMadeTime().let { it.copy(checkpoint = it.checkpoint.copy(remind = true)) }
        PreferencesTrackerRepository(context).save(
            AppState().withWeight().withEating().withReading().withActivity().let { it.copy(measurements = it.measurements + mood, time = it.time + piano) },
        )
        assertTrue(context.checklistReminderCoordinator().reconcile())
        val delivered = shadowOf(alarms).scheduledAlarms.map { shadowOf(requireNotNull(it.operation)).savedIntent }
        assertEquals(listOf("momentum://reminder/measurement%2Ftim_k2p9%2Fday", "momentum://reminder/time%2Ftim_k2p9%2Fday"), delivered.map { it.dataString })
        assertEquals(
            listOf("REMINDER_MEASUREMENT_ID", "REMINDER_TIME_ID").map { setOf("de.nicolasmahn.momentum.extra.$it", "de.nicolasmahn.momentum.extra.REMINDER_CHECKPOINT_ID") },
            delivered.map { it.extras?.keySet() },
        )
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))

        ChecklistReminderReceiver().onReceive(context, delivered[1])
        val posted = notifications.getNotification("time/tim_k2p9/day", 20_000)
        assertEquals("Piano", posted?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("60 minutes to go this week", posted?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertNull(notifications.getNotification("measurement/tim_k2p9/day", 20_000))
        assertEquals(2, shadowOf(alarms).scheduledAlarms.size)
        assertEquals(setOf("time/tim_k2p9/day"), PreferencesChecklistReminderRuntime(context).posted().keys)
    }

    /** The bookkeeping as the version before wrote it, in both forms a posted notification ever had. */
    @Test fun bookkeepingWrittenBeforeIsReadAsTheChecklists() {
        context.getSharedPreferences("checklist_reminder_runtime", Context.MODE_PRIVATE).edit()
            .putStringSet("scheduled", setOf("chk_plants/cpt_morning"))
            .putString("posted", """{"chk_plants/cpt_morning":{"due":"2026-10-13","record":"2026-10-12"},"chk_plants/cpt_evening":"2026-10-12"}""")
            .commit()
        val runtime = PreferencesChecklistReminderRuntime(context)

        assertEquals(setOf("chk_plants/cpt_morning"), runtime.scheduled())
        assertEquals(
            mapOf(
                "chk_plants/cpt_morning" to ReminderDays(LocalDate.parse("2026-10-13"), LocalDate.parse("2026-10-12")),
                "chk_plants/cpt_evening" to ReminderDays(LocalDate.parse("2026-10-12"), LocalDate.parse("2026-10-12")),
            ),
            runtime.posted(),
        )

        // The first reconcile after the update keeps the checklist's alarm as its own.
        PreferencesTrackerRepository(context).save(AppState(checklists = listOf(plants)).withWeight().withEating().withReading().withActivity())
        setAlarmAsBefore()
        assertTrue(context.checklistReminderCoordinator().reconcile())
        assertEquals(1, shadowOf(alarms).scheduledAlarms.size)
        assertEquals(setOf("chk_plants/cpt_morning"), runtime.scheduled())
        assertNull(shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification("chk_plants/cpt_morning", 20_000))
    }
}
