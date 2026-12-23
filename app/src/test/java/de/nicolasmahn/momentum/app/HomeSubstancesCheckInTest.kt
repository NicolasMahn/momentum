package de.nicolasmahn.momentum.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** On a day the weekly goal asks nothing of, answering the check-in about yesterday settles the row. */
@RunWith(RobolectricTestRunner::class)
class HomeSubstancesCheckInTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = ApplicationProvider.getApplicationContext<Context>().getString(R.string.app_home_task_done)
    private val today = currentHabitDate()
    private val yesterday = today.minusDays(1)
    private val kind = SubstanceKind.CANNABIS

    private fun goalOnlyOn(day: LocalDate) = AppState(
        substances = SubstanceSettings(tracked = setOf(kind.id))
            .applyEdit(SubstanceEdit.SetWeeklyGoal(kind.id, StayAwayPlan(1, setOf(day.dayOfWeek))), today.minusDays(6)),
    )

    @Test
    fun anAnsweredCheckInSettlesTheRowWhateverTheAnswer() {
        val none = listOf(SubstanceNoneDay(yesterday.toString(), 1L))
        val use = listOf(SubstanceLog("use", kind.id, yesterday.toString(), 1L))
        val offDay = goalOnlyOn(today.minusDays(3))
        var state by mutableStateOf(offDay)
        compose.setContent { WorkoutTrackerTheme { MomentumApp(state = state, onStateChange = { true }, onActivitySave = ActivitySaveNotExpected) } }
        val check = compose.onNode(hasContentDescription(done) and hasAnyAncestor(hasTestTag("home_substances")), useUnmergedTree = true)

        check.assertDoesNotExist()
        for (answered in listOf(
            offDay.copy(substanceNoneDays = none),
            offDay.copy(substanceLogs = use),
            goalOnlyOn(yesterday).copy(substanceLogs = use),
        )) {
            compose.runOnIdle { state = answered }
            check.assertExists()
            compose.runOnIdle { state = offDay }
            check.assertDoesNotExist()
        }
    }
}
