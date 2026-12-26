package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.shape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colours a scale comes in, each face with its ledge. */
internal val ScaleColours: List<Pair<Color, Color>> = listOf(
    MoPropTeal to MoPropTealDark,
    MoPropBlue to MoPropBlueDark,
    MoPropPink to MoPropPinkDark,
    MoPropPurple to MoPropPurpleDark,
)

internal const val SCALE_WIDTH = 84f

/** The near edge of its top, which is where the dial is, and the far edge. */
internal const val SCALE_FRONT = FEET - 11f
internal const val SCALE_BACK = FEET - 41f

/**
 * His bathroom scale, on the floor at [x]. It is seen a little from above, because from the side it
 * is a slab that could be anything: what says "scale" is the dial in front and the two places for
 * feet behind it. The dial has marks and a needle and never a number, which would be about a
 * logged value.
 *
 * [press] sinks its top like a pushed button and [needle] swings the needle, both from 0 to 1.
 * [dust] lies over the top and dulls the dial. [dial] is the colour the dial is lit in.
 */
internal fun DrawScope.bathroomScale(
    x: Float,
    colours: Pair<Color, Color>,
    width: Float = SCALE_WIDTH,
    lift: Float = 0f,
    press: Float = 0f,
    needle: Float = 0f,
    dust: Float = 0f,
    dial: Color = MoPropCream,
) {
    val (face, ledge) = colours
    val front = SCALE_FRONT - lift + 4f * press
    val back = SCALE_BACK - lift + 4f * press
    val half = width / 2f
    floorShadow(x, half + 3f - lift, MoPropShadow)
    block(Offset(x, FEET - 8f - lift), width, 16f, ledge, corner = 7f)
    fun top(colour: Color, inset: Float) = shape(
        colour,
        x - half + 3f + inset to front - 3f,
        x - half * 0.80f + inset to back + 3f,
        x + half * 0.80f - inset to back + 3f,
        x + half - 3f - inset to front - 3f,
    )
    top(face, inset = 0f)
    for (side in floatArrayOf(-1f, 1f)) {
        shape(
            ledge,
            x + side * half * 0.68f to front - 13f,
            x + side * half * 0.60f to back + 7f,
            x + side * half * 0.22f to back + 7f,
            x + side * half * 0.25f to front - 19f,
            x + side * half * 0.45f to front - 13f,
        )
    }

    val centre = Offset(x, front - 9f)
    val rx = width * 0.21f
    oval(centre, rx + 3f, 11f, ledge)
    oval(centre, rx, 8.5f, dial)
    // The needle turns about a point low in the dial, and the marks lie on the arc it sweeps.
    val pivot = centre + Offset(0f, 5f)
    fun onArc(share: Float, reach: Float): Offset {
        val angle = PI.toFloat() * (1f - share)
        return pivot + Offset(cos(angle) * rx * 0.86f, -sin(angle) * 11f) * reach
    }
    for (mark in 1..5) drawCircle(MoPropInk, 1.2f, onArc(mark / 6f, reach = 0.95f))
    limb(pivot, onArc(0.2f + 0.55f * needle, reach = 0.78f), MoPropRed, 2.6f)
    if (dust > 0f) top(MoPropGrey.copy(alpha = dust), inset = 1f)
}
