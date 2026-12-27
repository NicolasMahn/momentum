package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow

/** The colours of a pair of running shoes: the upper, the darker leather around it, and the laces. */
internal class MoTrainer(val upper: Color, val trim: Color, val laces: Color = MoPropCream)

/**
 * One running shoe from the side, the same shoe in every act that shows his.
 *
 * An act puts a pair on his feet with [MoPose.shoes], and the kit draws them where his feet are: they
 * point where his feet point, turn and tip with them, and his leg always ends in the shoe's ankle.
 * Call this only for a shoe that stands by itself.
 *
 * [foot] is the middle of the foot that would be inside it, [TRAINER_FLOOR] above the floor times
 * [size]. [toe] is the way the toe points, -1 left and 1 right; in between, the shoe is seen turned
 * towards the viewer. [toeUp] lifts the toe by that many degrees with the heel on the floor.
 * [behind] darkens the shoe, from 0 to 1, for the far one of a pair that stands half hidden by the
 * near one.
 */
internal fun DrawScope.trainer(
    foot: Offset,
    toe: Float,
    trainer: MoTrainer,
    size: Float = 1f,
    toeUp: Float = 0f,
    behind: Float = 0f,
) {
    withTransform({
        translate(foot.x, foot.y)
        scale(-toe * size, size, Offset.Zero)
        rotate(toeUp, Offset(24f, TRAINER_FLOOR))
    }) {
        drawPath(Upper, trainer.upper)
        drawPath(Trim, trainer.trim)
        drawPath(Sole, MoPropCream)
        limb(Offset(-16.5f, -8f), Offset(-14f, -3.5f), trainer.laces, 2.8f)
        limb(Offset(-10.5f, -10.5f), Offset(-8f, -6f), trainer.laces, 2.8f)
        limb(Offset(-4.5f, -13f), Offset(-2f, -8.5f), trainer.laces, 2.8f)
        if (behind > 0f) drawPath(Whole, MoPropShadow.copy(alpha = MoPropShadow.alpha * behind))
    }
}

/** How far the middle of the foot in a [trainer] is above the floor the shoe stands on. */
internal const val TRAINER_FLOOR = 12f

private val Upper by lazy {
    Path().apply {
        moveTo(-31f, 6f)
        quadraticTo(-33f, -6f, -21f, -9f)
        quadraticTo(-12f, -11f, -8f, -15f)
        quadraticTo(-5f, -19f, 0f, -16f)
        quadraticTo(6f, -11f, 13f, -12.5f)
        quadraticTo(21f, -17f, 25f, -13f)
        quadraticTo(29f, -4f, 27f, 6f)
        close()
    }
}

/** Around the heel, along the sole and over the toe. */
private val Trim by lazy {
    Path().apply {
        moveTo(27f, 6f)
        quadraticTo(29f, -4f, 25f, -13f)
        quadraticTo(21f, -17f, 15f, -13.5f)
        quadraticTo(13f, -2f, 5f, 0.5f)
        lineTo(-14f, 1f)
        quadraticTo(-20f, 0f, -21f, -9f)
        quadraticTo(-33f, -6f, -31f, 6f)
        close()
    }
}

/** A curve from one point to another that is pulled towards a third. */
private class Curve(val from: Offset, val pull: Offset, val to: Offset) {
    fun at(part: Float) = lerp(lerp(from, pull, part), lerp(pull, to, part), part)
}

/** The sole from the tip of the toe to the back of the heel, as far as the shoe can stand on it. */
private val Underside = listOf(
    Curve(Offset(-33f, 5f), Offset(-38f, 7f), Offset(-33f, 10.5f)),
    Curve(Offset(-33f, 10.5f), Offset(-30f, 12f), Offset(-24f, 12f)),
    Curve(Offset(-24f, 12f), Offset(-1f, 12f), Offset(22f, 12f)),
    Curve(Offset(22f, 12f), Offset(30f, 12f), Offset(30f, 5f)),
)

/** The edge of the sole around the middle of the foot, for a shoe that points to the right. */
internal val TRAINER_EDGE: List<Offset> = Underside.flatMap { curve -> List(6) { curve.at(it / 5f) } }.map { Offset(-it.x, it.y) }

/** Thick under the heel and turned up at the toe, which is what makes it a shoe to run in. */
private val Sole by lazy {
    Path().apply {
        moveTo(Underside.first().from.x, Underside.first().from.y)
        for (curve in Underside) quadraticTo(curve.pull.x, curve.pull.y, curve.to.x, curve.to.y)
        quadraticTo(30f, 1f, 27f, 0f)
        quadraticTo(0f, 7f, -33f, 5f)
        close()
    }
}

private val Whole by lazy { Path.combine(PathOperation.Union, Upper, Sole) }
