package de.nicolasmahn.momentum.app

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.LoggedView
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.domain.loggedView
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.questions.testMadeQuestions
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.time.testMadeTime
import de.nicolasmahn.momentum.feature.checklist.tagName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

/**
 * A logged view's Save that switches its reminder on while the phone does not allow exact alarms
 * stores the rest of the Save at once and asks the phone; the reminder is stored only once the
 * phone has given what it needs. Refused, or never answered, the reminder stays off, and the
 * page holds the switch alone. A measurement, a questions view and a time view alike.
 */
@RunWith(RobolectricTestRunner::class)
class ReminderSwitchWaitsForThePhoneTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(AppState(measurements = listOf(testMadeMeasurement()), questions = listOf(testMadeQuestions()), time = listOf(testMadeTime())))

    @Before fun noExactAlarms() {
        shadowOf(compose.activity.application as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
    }

    private var writes = 0
    private var reconciliations = 0

    private fun setApp(restoration: StateRestorationTester? = null) {
        val app = @Composable {
            WorkoutTrackerTheme {
                MomentumApp(
                    state = state,
                    onStateChange = { state = it; true },
                    onActivitySave = ActivitySaveNotExpected,
                    onReminderSettingsChange = { writes++; true },
                    onReminderAccessGranted = { reconciliations++ },
                )
            }
        }
        if (restoration == null) compose.setContent(app) else restoration.setContent(app)
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private val LoggedView.page: String get() = "${kind.tagName}_settings"

    private fun stored(view: LoggedViewRef) = requireNotNull(state.loggedView(view))

    /** Renames [view] and switches its reminder on, then presses Save, as a person does on its page. */
    private fun renameSwitchOnAndSave(view: LoggedView) {
        click("home_settings")
        click("settings_group_${view.kind.tagName}_${view.id}")
        compose.onNodeWithTag("${view.page}_name").performTextReplacement("Renamed")
        click("${view.page}_tab_reminders")
        click("${view.page}_reminder")
        click("${view.page}_save")
    }

    /** The phone's screen for exact alarms, asked for once, is left with exact alarms [granted] or not. */
    private fun answerExactAlarms(granted: Boolean) {
        val asked = requireNotNull(shadowOf(compose.activity).nextStartedActivityForResult) { "The phone was not asked." }
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, asked.intent.action)
        ShadowAlarmManager.setCanScheduleExactAlarms(granted)
        shadowOf(compose.activity).receiveResult(asked.intent, Activity.RESULT_CANCELED, null)
        compose.waitForIdle()
    }

    /** The name is stored at once, the reminder waits, and the page holds the switch alone. */
    private fun assertWaiting(view: LoggedView) {
        assertEquals("Renamed", stored(view.ref).label)
        assertFalse(stored(view.ref).checkpoint.remind)
        compose.onNodeWithTag("${view.page}_reminder").assertIsOn()
        compose.onNodeWithTag("${view.page}_save").assertIsEnabled()
    }

    private fun openNewTimerReminder() {
        setApp()
        click("home_settings")
        click("settings_new")
        click("settings_time_new")
        click("time_setup_details")
        click("time_setup_tab_reminders")
        click("time_setup_reminder")
    }

    @Test fun grantingAccessForAnUnsavedTimerDoesNotWriteReminderSettings() {
        val before = state
        openNewTimerReminder()
        click("time_setup_reminder_allow")
        answerExactAlarms(granted = false)
        click("time_setup_details_done")
        compose.onNodeWithTag("time_setup_error").assertDoesNotExist()
        compose.onNodeWithTag("time_setup_create").assertIsNotEnabled().performClick()
        compose.onNodeWithTag("time_setup_hint").assertTextEquals(compose.activity.getString(R.string.setup_reminders_blocked))
        click("time_setup_details")
        click("time_setup_reminder_allow")
        answerExactAlarms(granted = true)
        compose.onNodeWithTag("time_setup_reminder_dependency").assertDoesNotExist()
        compose.onNodeWithTag("time_setup_reminder").assertIsOn()
        assertEquals(0, writes)
        assertEquals(1, reconciliations)
        assertEquals(before, state)
    }

    @Test fun returningFromAndroidSettingsWithAccessReschedulesExistingAlarmsOnce() {
        openNewTimerReminder()
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithTag("time_setup_reminder_dependency").assertDoesNotExist()
        assertEquals(1, reconciliations)
        assertEquals(0, writes)
    }

    @Test fun decliningNotificationsAndSwitchingOffTheReminderRestoresTheDraftHint() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val activity = compose.activity
        val permission = Manifest.permission.POST_NOTIFICATIONS
        shadowOf(activity.application as Application).denyPermissions(permission)
        shadowOf(activity.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        shadowOf(activity.packageManager).setShouldShowRequestPermissionRationale(permission, true)
        openNewTimerReminder()
        val asked = requireNotNull(shadowOf(activity).lastRequestedPermission)
        assertEquals(listOf(permission), asked.requestedPermissions.toList())
        compose.runOnIdle {
            activity.activityResultRegistry.dispatchResult(asked.requestCode, false)
        }
        compose.onNodeWithTag("time_setup_reminder_dependency").assertExists()
        click("time_setup_reminder")
        click("time_setup_details_done")
        compose.onNodeWithTag("time_setup_error").assertDoesNotExist()
        compose.onNodeWithTag("time_setup_create").assertIsNotEnabled().performClick()
        compose.onNodeWithTag("time_setup_hint").assertTextEquals(activity.getString(R.string.checklist_editor_name_missing))
    }

    @Test fun aMeasurementRefusedStaysOff() = refused(testMadeMeasurement())

    @Test fun aQuestionsViewRefusedStaysOff() = refused(testMadeQuestions())

    @Test fun aTimeViewRefusedStaysOff() = refused(testMadeTime())

    @Test fun aMeasurementGivenRemindsAndItsPageCloses() = given(testMadeMeasurement())

    @Test fun aQuestionsViewGivenRemindsAndItsPageCloses() = given(testMadeQuestions())

    @Test fun aTimeViewGivenRemindsAndItsPageCloses() = given(testMadeTime())

    @Test fun aMeasurementInterruptedStaysOff() = interrupted(testMadeMeasurement())

    @Test fun aQuestionsViewInterruptedStaysOff() = interrupted(testMadeQuestions())

    @Test fun aTimeViewInterruptedStaysOff() = interrupted(testMadeTime())

    /** Refused, the reminder stays off, and the page says so with the switch still waiting on it. */
    private fun refused(view: LoggedView) {
        setApp()
        renameSwitchOnAndSave(view)
        assertWaiting(view)

        answerExactAlarms(granted = false)

        assertFalse(stored(view.ref).checkpoint.remind)
        compose.onNodeWithTag("${view.page}_error").assertTextEquals(compose.activity.getString(R.string.measurement_settings_alarm_not_set))
        compose.onNodeWithTag("${view.page}_reminder").assertIsOn()
    }

    /** Given, the reminder is stored and the page returns to the list, its Save finished. */
    private fun given(view: LoggedView) {
        setApp()
        renameSwitchOnAndSave(view)
        assertWaiting(view)

        answerExactAlarms(granted = true)

        assertTrue(stored(view.ref).checkpoint.remind)
        compose.onNodeWithTag(view.page).assertDoesNotExist()
        compose.onNodeWithTag("settings_new").assertExists()
    }

    /** The process dies while the phone is asked and no answer comes: the reminder stays off, and the switch still waits on the page. */
    private fun interrupted(view: LoggedView) {
        val restoration = StateRestorationTester(compose)
        setApp(restoration)
        renameSwitchOnAndSave(view)

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertWaiting(view)
    }
}
