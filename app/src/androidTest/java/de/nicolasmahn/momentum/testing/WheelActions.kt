package de.nicolasmahn.momentum.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction

/** Turns the wheel [tag] to [number], as TalkBack does. */
fun ComposeTestRule.turnWheel(tag: String, number: Int) {
    onNodeWithTag(tag).performSemanticsAction(SemanticsActions.SetProgress) { it(number.toFloat()) }
    waitForIdle()
}

/** What a wheel says it stands on, "8 reps". */
fun SemanticsNodeInteraction.assertWheelSays(expected: String): SemanticsNodeInteraction =
    assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))
