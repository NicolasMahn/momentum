package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk

/** The colours his dumbbell comes in, each plate with its ledge. None is red: that is the mitten between the plates. */
internal val DumbbellColours: List<Pair<Color, Color>> = listOf(
    MoPropPink to MoPropPinkDark,
    MoPropBlue to MoPropBlueDark,
    MoPropPurple to MoPropPurpleDark,
    MoPropGreen to MoPropGreenDark,
)

/**
 * His dumbbell, the same one whether it stays on the floor or goes up. [grip] is the middle of its
 * bar. [double] gives it a second, smaller plate at either end.
 */
internal fun DrawScope.dumbbell(grip: Offset, colours: Pair<Color, Color>, double: Boolean) {
    val (plate, ledge) = colours
    block(grip, 96f, 11f, MoPropSteel, corner = 5.5f)
    for (end in listOf(-1f, 1f)) {
        if (double) chunk(grip + Offset(end * 41f, 0f), 12f, 38f, plate, ledge, corner = 5f)
        chunk(grip + Offset(end * 26f, 0f), 18f, 55f, plate, ledge, corner = 7f)
    }
}
