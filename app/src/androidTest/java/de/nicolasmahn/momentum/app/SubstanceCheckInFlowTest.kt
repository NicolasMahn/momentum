package de.nicolasmahn.momentum.app

import android.Manifest
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.testing.appString
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Daily logging can be turned on explicitly and survives changes to the reminder. */
class SubstanceCheckInFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(AppState(substances = SubstanceSettings.Legacy))

    private fun setApp() {
        composeRule.setContent {
            WorkoutTrackerTheme {
                MomentumApp(
                    state = state,
                    onStateChange = { state = it; true },
                    onActivitySave = ActivitySaveNotExpected,
                )
            }
        }
    }

    @Test
    fun withNoGoalsTheSwitchOptsIntoDailyLogging() {
        state = AppState(substances = SubstanceSettings(tracked = SubstanceSettings.Legacy.tracked))
        setApp()
        composeRule.onNodeWithTag("home_settings").performClick()
        composeRule.onNodeWithTag("settings_group_substances").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_tab_streak").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_rewards").performScrollTo().assertIsOff()
            .assert(hasContentDescription(appString(R.string.substance_count_logging))).performClick()
        composeRule.onNodeWithTag("substance_settings_only_uses").assertDoesNotExist()
        composeRule.onNodeWithTag("substance_settings_save").performClick()
        composeRule.runOnIdle {
            assertEquals(SubstanceGoal.Logging, state.substances.goalOn(LocalDate.parse(currentDateKey())))
            assertTrue(state.substances.stayingAway.current.isEmpty())
        }
    }

    @Test
    fun changingRemindersPreservesAnExistingLoggingStreak() {
        // This flow edits a reminder. A clean install would open the system permission dialog over the streak tab.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val today = LocalDate.parse(currentDateKey())
        val logging = SubstanceSettings(tracked = SubstanceSettings.Legacy.tracked).applyEdit(SubstanceEdit.SetStreak(true), today)
        state = AppState(substances = logging)
        setApp()

        // An existing logging streak keeps its rule when only reminder and holiday settings change.
        assertTileStatus("home_substances", appString(R.string.app_home_task_open))
        composeRule.onNodeWithTag("home_settings").performClick()
        composeRule.onNodeWithTag("settings_group_substances").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings").assertIsDisplayed()

        // The switch, the goal and what an away day asks stay on the page until Save.
        composeRule.onNodeWithTag("substance_settings_tab_reminders").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_reminder").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_tab_streak").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_rewards").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("substance_settings_rewards").performScrollTo().assertIsOff().performClick()
        composeRule.onNodeWithTag("substance_settings_only_uses").assertDoesNotExist()
        composeRule.onNodeWithTag("substance_settings_reward_options").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_away_excused").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_settings_away_excused").assertIsSelected()
        composeRule.runOnIdle { assertEquals(logging, state.substances) }
        composeRule.onNodeWithTag("substance_settings_save").performClick()
        composeRule.runOnIdle {
            assertTrue(state.substances.checkIn.remind)
            assertEquals(SubstanceGoal.Logging, state.substances.goalOn(today))
            assertEquals(WhenAway.Excused, state.substances.whenAway.on(today))
        }

        // Before the first logging record, reminder and reward settings create no completion.
        Espresso.pressBack()
        assertTileStatus("home_substances", appString(R.string.app_home_task_open))

        // The screen opens on yesterday, and "None yesterday" logs it; the day logged is the coin: kept,
        // as Substances' day is never "done".
        val yesterday = today.minusDays(1)
        composeRule.onNodeWithTag("home_substances").performClick()
        composeRule.onNodeWithTag("substance_none_today").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_none_today").assertIsOn()
        composeRule.onNodeWithTag("substance_save").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(yesterday.toString()), state.substanceNoneDays.map { it.dateKey })
            assertTrue(state.substanceLogs.isEmpty())
        }
        composeRule.onNodeWithTag("top_back").performClick()
        assertTileStatus("home_substances", appString(R.string.app_home_task_kept))

        // Logging a use instead of none keeps the day exactly the same way.
        composeRule.onNodeWithTag("home_substances").performClick()
        composeRule.onNodeWithTag("substance_choice_cannabis").performScrollTo().performClick()
        composeRule.onNodeWithTag("substance_none_today").assertIsOff()
        composeRule.onNodeWithTag("substance_save").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertTrue(state.substanceNoneDays.isEmpty())
            assertEquals(listOf(yesterday.toString()), state.substanceLogs.map { it.dateKey })
        }
        composeRule.onNodeWithTag("top_back").performClick()
        assertTileStatus("home_substances", appString(R.string.app_home_task_kept))
    }

    /** What the badge on the Home tile [tag] says to TalkBack. */
    private fun assertTileStatus(tag: String, description: String) {
        composeRule.onNode(
            hasContentDescription(description) and hasAnyAncestor(hasTestTag(tag)),
            useUnmergedTree = true,
        ).assertExists()
    }
}
