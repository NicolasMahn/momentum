package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * An icon grid shows the icons alone, every tile one size, and still names each for TalkBack.
 * Activity's pickers list the sport icons first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w320dp-h2400dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconGridTest {
    @get:Rule
    val compose = createComposeRule()

    private val tag = "feature_settings"

    @Test fun theColorGridExpandsOnRequestOrForASavedDeepColor() {
        compose.setContent {
            WorkoutTrackerTheme {
                Column {
                    HuePicker(ViewHue.Orange, "new") {}
                    HuePicker(ViewHue.Rust, "saved") {}
                }
            }
        }
        compose.onNodeWithTag("saved_hue_rust").assertIsSelected()
        compose.onNodeWithTag("new_hue_orange").assertIsSelected()
        compose.onNodeWithTag("new_hue_rust").assertDoesNotExist()
        compose.onNodeWithTag("new_hues_more").performClick()
        compose.onNodeWithTag("new_hue_rust").assertExists()
    }

    @Test
    @Config(qualifiers = "+de", fontScale = 2f)
    fun fourTilesOfOneSizeFillARowAndSpeakTheirNamesWithoutShowingThem() {
        val names = mutableMapOf<ViewIcon, String>()
        compose.setContent {
            WorkoutTrackerTheme {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ViewIcon.entries.forEach { names[it] = stringResource(it.labelRes) }
                    IconGrid(selected = ViewIcon.Dumbbell, testTag = tag) {}
                }
            }
        }
        val tiles = ViewIcon.entries.map { icon ->
            val name = names.getValue(icon)
            compose.onNodeWithTag("${tag}_icon_${icon.storageId}").assertContentDescriptionEquals(name)
            compose.onNodeWithText(name).assertDoesNotExist()
            compose.onNodeWithTag("${tag}_icon_${icon.storageId}").fetchSemanticsNode().boundsInRoot
        }
        assertEquals("Every tile is one height", 1, tiles.distinctBy { it.height }.size)
        assertEquals("Every row holds four", setOf(4), tiles.groupBy { it.top }.values.map { it.size }.toSet())
    }

    @Test
    fun aNarrowActivityButtonShowsTwoRowsWithTheCurrentIconFirst() {
        compose.setContent {
            WorkoutTrackerTheme {
                Column(Modifier.width(240.dp)) {
                    ActivityNameRow(ViewIcon.Tennis, tag, expanded = true, onExpandedChange = {}, onSelect = {}) {}
                }
            }
        }
        compose.onNodeWithTag("${tag}_icon_tennis").assertIsSelected()
        compose.onNodeWithTag("${tag}_icon_swimming").assertExists()
        compose.onNodeWithTag("${tag}_icon_ball").assertDoesNotExist()
        compose.onNodeWithTag("${tag}_icons_more").performClick()
        compose.onNodeWithTag("${tag}_icon_ball").assertExists()
        compose.onNodeWithTag("${tag}_icon_tennis").assertIsSelected()
    }

    /** Activity's own icon and each activity's list the sport icons first, then meditation, then the rest as the catalogue has them. */
    @Test
    fun activitysPickersListTheSportIconsFirst() {
        val draft = ActivitySettingsDraft(testActivityConfiguration(), LocalDate.parse("2026-10-14"))
        compose.setContent {
            WorkoutTrackerTheme {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ActivityPart(part = ChecklistPage.Look, view = draft.edited, draft = draft, named = NamedActivityIds(), testTag = tag, nameField = {}) {}
                }
            }
        }
        // Two rows before More, the whole catalogue after it.
        compose.onNodeWithTag("${tag}_icon_${ViewIcon.Tennis.storageId}").assertDoesNotExist()
        compose.onNodeWithTag("${tag}_icons_more").performClick()
        fun placeOf(icon: ViewIcon): Pair<Float, Float> = compose.onNodeWithTag("${tag}_icon_${icon.storageId}").fetchSemanticsNode().boundsInRoot.let { it.top to it.left }
        val order = ViewIcon.entries.sortedWith(compareBy({ placeOf(it).first }, { placeOf(it).second }))
        assertEquals(listOf(ViewIcon.Dumbbell, ViewIcon.Bouldering, ViewIcon.Bicycle, ViewIcon.Running, ViewIcon.Walk, ViewIcon.Hiking, ViewIcon.Swimming, ViewIcon.Ball), order.take(8))
        assertEquals(listOf(ViewIcon.Tennis, ViewIcon.Basketball, ViewIcon.Rowing, ViewIcon.Skiing, ViewIcon.MartialArts, ViewIcon.Golf, ViewIcon.Skateboarding, ViewIcon.Kayaking), order.drop(8).take(8))
        assertEquals(ViewIcon.Meditation, order[16])
        assertEquals(ViewIcon.Checklist, order[17])
        assertEquals(ViewIcon.entries.size, order.distinct().size)
    }
}
