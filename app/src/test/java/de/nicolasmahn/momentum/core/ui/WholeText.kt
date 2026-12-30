package de.nicolasmahn.momentum.core.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Every place that shows [text] shows all of it. Use native graphics so line breaks reflect the actual glyph widths. */
internal fun ComposeContentTestRule.assertWordsFit(text: String) {
    val nodes = onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes()
    assertTrue("\"$text\" is not shown", nodes.isNotEmpty())
    nodes.forEach { assertWordsFit(text, it) }
}

private fun assertWordsFit(text: String, node: SemanticsNode) {
    val layouts = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
    val layout = layouts.single()
    assertFalse("\"$text\" is cut vertically", layout.didOverflowHeight)
    assertEquals(text, text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    for (line in 0 until layout.lineCount) {
        // A centred label's semantics paragraph can span the button. Check the drawn line.
        val width = layout.getLineRight(line) - layout.getLineLeft(line)
        assertTrue("\"$text\" is cut horizontally", width <= layout.size.width + 1 && !layout.isLineEllipsized(line))
        if (line > 0) assertTrue("\"$text\" breaks inside a word", text[layout.getLineStart(line) - 1].isWhitespace())
    }
}
