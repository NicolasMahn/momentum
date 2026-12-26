package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk

/** The colours his remote comes in: the case and its keys. */
internal val RemoteColours: List<Pair<Color, Color>> = listOf(
    MoPropGreyDark to MoPropSilver,
    MoPropSilver to MoPropCharcoal,
    MoPropCream to MoPropNavy,
)

/**
 * His television remote, lying across with its front end toward [side]. It is seen from above, so
 * its face shows: the power button, the ring to steer with, small keys and the coloured ones under
 * them are what tells a remote from any other box with lights on it.
 */
internal fun DrawScope.remote(centre: Offset, side: Float, colours: Pair<Color, Color>) {
    val (case, key) = colours
    chunk(centre, 62f, 28f, case, if (case == MoPropGreyDark) MoPropCharcoal else MoPropSteel, corner = 10f, drop = 4f)
    val face = centre - Offset(0f, 2f)
    drawCircle(MoPropRed, 4.5f, face + Offset(side * 24f, -5f))
    drawCircle(key, 9f, face + Offset(side * 8f, 0f))
    drawCircle(case, 4f, face + Offset(side * 8f, 0f))
    for ((column, bright) in listOf(MoPropGreen, MoPropYellow, MoPropSky).withIndex()) {
        block(face + Offset(side * (-7f - column * 8f), -5f), 5f, 5f, key, corner = 2f)
        block(face + Offset(side * (-7f - column * 8f), 5f), 6f, 6f, bright, corner = 2f)
    }
}
