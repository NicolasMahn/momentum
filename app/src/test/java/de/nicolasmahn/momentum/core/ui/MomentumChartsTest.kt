package de.nicolasmahn.momentum.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MomentumChartsTest {
    @Test
    fun anAxisCountsInStepsAPersonCountsIn() {
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0), axisNumbers(0.0, 3.0, countingSteps(from = 1.0)))
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0, 80.0), axisNumbers(0.0, 75.0, countingSteps(from = 1.0)))
        assertEquals(listOf(40.0, 50.0, 60.0, 70.0), axisNumbers(42.5, 62.5, countingSteps(from = 1.0)))
    }

    /** Whatever is on the chart, its axis has two numbers at least and holds all of it. */
    @Test
    fun everyValueIsWithinTheAxis() {
        listOf(0.0 to 0.0, 0.0 to 0.4, 80.0 to 80.0, -20.0 to -12.5, -5.0 to 5.0, 0.0 to 12_345.0, 79.9 to 80.1).forEach { (low, high) ->
            val axis = axisNumbers(low, high, countingSteps(from = 0.1))
            assertTrue("$low to $high: $axis", axis.size in 2..6 && axis.first() <= low && axis.last() >= high)
        }
        // A line that never moves runs through the middle, not along the ground.
        assertEquals(listOf(79.0, 80.0, 81.0), axisNumbers(80.0, 80.0, countingSteps(from = 1.0)))
    }
}
