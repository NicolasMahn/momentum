package de.nicolasmahn.momentum.core.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowPagesTest {
    @Test
    fun aFlatWindowNeedsRoomForBothPagesAndCapsTheirLineLength() {
        assertNull(windowPages(466.dp, 678.dp).split)
        assertNull(windowPages(744.dp, 1080.dp).split)
        assertNull(windowPages(655.dp, 390.dp).split)
        assertEquals(320.dp, windowPages(656.dp, 390.dp).split?.trailingSize)
        assertEquals(437.dp, windowPages(890.dp, 626.dp).split?.trailingSize)
        val desktop = windowPages(1920.dp, 1080.dp)
        assertEquals(1200.dp, desktop.widthLimit)
        assertEquals(592.dp, desktop.split?.trailingSize)
    }

    @Test
    fun settingsKeepsTheSidebarNarrowAndReservesSpaceForTheForm() {
        assertNull(settingsPages(639.dp).split)
        assertEquals(PaneSplit(true, 376.dp, 0.dp, atFold = false), settingsPages(640.dp).split)
        assertEquals(776.dp, settingsPages(1080.dp).split?.trailingSize)
        assertEquals(settingsPages(1200.dp), settingsPages(1920.dp))
    }

    @Test
    fun aReportedCreaseCanMakeAPortraitWindowABookButOnlyABentScreenIsATabletop() {
        val book = windowPages(720.dp, 800.dp, foldVertical = true, foldStart = 320.dp, foldEnd = 332.dp)
        assertEquals(PaneSplit(sideBySide = true, 380.dp, 28.dp, atFold = true), book.split)
        assertEquals(DialogPane(sideBySide = true, 380.dp, 170.dp), book.dialogPane)
        val flat = windowPages(720.dp, 800.dp, foldVertical = false, foldStart = 400.dp, foldEnd = 400.dp)
        assertNull(flat.split)
    }

    @Test
    fun theKeyboardLeavesTheUpperScreenForTheForm() {
        fun layout(keyboard: Boolean) = windowPages(
            720.dp, 800.dp, foldVertical = false, foldStart = 390.dp, foldEnd = 404.dp,
            separating = true, keyboardOpen = keyboard,
        )
        assertEquals(PaneSplit(sideBySide = false, 388.dp, 30.dp, atFold = true), layout(false).split)
        assertNull(layout(true).split)
        assertEquals(418.dp, layout(true).margins.calculateBottomPadding())
        assertEquals(DialogPane(sideBySide = false, 382.dp, (-209).dp), layout(true).dialogPane)
    }

    @Test
    fun aWindowThatBarelyOverlapsTheHingeUsesOnlyTheLargerSide() {
        val window = windowPages(800.dp, 600.dp, foldVertical = true, foldStart = 110.dp, foldEnd = 120.dp, separating = true)
        assertNull(window.split)
        assertEquals(128.dp, window.margins.calculateLeftPadding(LayoutDirection.Ltr))
    }
}
