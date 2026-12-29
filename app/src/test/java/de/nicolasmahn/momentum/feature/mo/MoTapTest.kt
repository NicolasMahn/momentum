package de.nicolasmahn.momentum.feature.mo

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.mo.MoState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** He is on screens that scroll and beside buttons, so not every finger is meant for him. */
@RunWith(RobolectricTestRunner::class)
class MoTapTest {
    @get:Rule
    val compose = createComposeRule()

    private var felt = 0

    @After
    fun animationsAsBefore() = durationScale(1f)

    @Test
    fun heFeelsATap() {
        show()
        him().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, felt) }
    }

    @Test
    fun theAirBesideHimIsNotHim() {
        show()
        him().performTouchInput { click(Offset(2f, 2f)) }
        compose.runOnIdle { assertEquals(0, felt) }
    }

    @Test
    fun aFingerThatScrollsPastHimIsNotATap() {
        show()
        him().performTouchInput { swipeUp(startY = centerY, endY = top, durationMillis = 80) }
        compose.runOnIdle { assertEquals(0, felt) }
    }

    @Test
    fun norIsOneThatLiesOnHimAndThenScrolls() {
        show()
        him().performTouchInput {
            down(center)
            advanceEventTime(400)
            repeat(10) { moveBy(Offset(0f, -20f)) }
            up()
        }
        compose.runOnIdle { assertEquals(0, felt) }
    }

    @Test
    fun withoutAnimationsHeIsAPicture() {
        durationScale(0f)
        show()
        him().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(0, felt) }
    }

    private fun show() = compose.setContent {
        val counts = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                felt++
            }
        }
        CompositionLocalProvider(LocalHapticFeedback provides counts) {
            WorkoutTrackerTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Mo(MoLook(MoState.Steady), Modifier.height(300.dp).testTag("mo"))
                    Spacer(Modifier.height(2000.dp))
                }
            }
        }
    }

    private fun him() = compose.onNodeWithTag("mo")

    private fun durationScale(value: Float) {
        ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType).invoke(null, value)
    }
}
