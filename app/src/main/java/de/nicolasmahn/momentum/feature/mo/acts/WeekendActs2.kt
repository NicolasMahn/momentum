package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A weekend with nowhere to be: he copies a garden flamingo, and he watches a snail cross the floor.
 */

/** Eased progress of [p] through the window from [from] to [to]: 0 before it, 1 after it. */
private fun weekendRamp(p: Float, from: Float, to: Float): Float = ease((p - from) / max(to - from, 0.001f))

/** A lawn flamingo stands on one leg, so he tries it too, wobbling and nearly going over. */
private object LikeTheFlamingo : MoAct("weekend_one_leg_like_the_flamingo", MoOccasion.Weekend, intensity = MoIntensity.Mild) {
    private const val PERIOD = 5.2f
    private const val STUMBLE = 0.9f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun birdX(v: MoVariant) = CENTRE + side(v) * 124f

    /** How far into the round we are, in seconds. It starts well clear of the stumble, so t = 0 is balanced. */
    private fun round(t: Float) = cycle(t, PERIOD, offset = 0.77f) * PERIOD

    /** The near-fall: one wobble too far that swells and settles over [STUMBLE] seconds. */
    private fun tipping(t: Float) = twitch(t, PERIOD, beat = STUMBLE, offset = 0.77f)

    /** The two hops on his one leg that catch him, the second lower than the first. */
    private fun hop(at: Float): Float {
        fun leap(from: Float, seconds: Float) = ((at - from) / seconds).let { if (it > 0f && it < 1f) sin(it * PI.toFloat()) else 0f }
        return 11f * leap(0.14f, 0.34f) + 7f * leap(0.52f, 0.28f)
    }

    /** Straight after catching himself he checks whether anyone saw that. */
    private fun glance(at: Float) = weekendRamp(at, 0.95f, 1.15f) * (1f - weekendRamp(at, 1.5f, 1.7f))

    /** And then he is quietly pleased with himself for a second. */
    private fun pleased(at: Float) = weekendRamp(at, 0.95f, 1.25f) * (1f - weekendRamp(at, 1.9f, 2.4f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val at = round(t)
        val k = tipping(t)
        val away = glance(at)
        val proud = pleased(at)
        // Folded on his flanks at rest, and opening into a flap as he goes over: the two beat against
        // each other, and they snap open faster than he tips, so a mitten is outside his silhouette
        // for the whole wobble. The reach stops where one would leave the frame on the far side.
        val spread = sqrt(max(k, 0f))
        val figure = MoBodies.of(body)
        val facing = s * mix(28f, 12f, away)
        // Turned, both stay out on his flanks, the far one behind him, or it would beat before his eye.
        fun wing(side: Float): MoArm {
            val folded = if (side == s) 2f else -10f
            val at = Offset(CENTRE + side * (figure.shoulderHalf + mix(folded, 22f, spread)), figure.shoulderY + 24f - 38f * spread - side * wave(t, 0.16f) * 12f * k)
            return MoArm(figure.reachTo(at, side, facing), bend = 0.9f - 0.8f * spread)
        }
        val watch = Offset(s * 0.6f, -0.1f) * (1f - away)
        val eye = if (k > 0.3f) MoEye(gaze = watch, iris = 0.5f, scale = 1.05f) else MoEye(gaze = watch)
        // The standing foot comes in under his middle, like the bird's, and the other is up out of sight
        // until the stumble drops it far enough to show.
        val stands = MoLeg(swing = -20f)
        val tucked = MoLeg(lift = 26f - 12f * k, swing = -6f)
        return moIdle(t, energy = 0.9f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (k > 0.3f) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
            mouth = if (k > 0.3f) MoMouth.Oh(size = 8f) else MoMouth.Smile(14f + 3f * proud, 10f + 5f * proud),
            leftArm = wing(-1f),
            rightArm = wing(1f),
            legs = if (v.chance(50, salt = 2)) MoLegs(tucked, stands) else MoLegs(stands, tucked),
            // Two slow wobbles of balance, and the stumble that throws him away from the bird.
            tilt = wave(t, 2.3f) * 2f + wave(t, 0.9f) * 0.8f - s * 7f * k,
            flare = 8f * k,
            facing = facing,
            offset = Offset(-s * 14f, -hop(at)),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val fx = birdX(v)
        val (plumage, dark) = if (v.chance(20, salt = 3)) {
            v.of(listOf(MoPropTeal to MoPropTealDark, MoPropYellow to MoPropYellowDark), salt = 4)
        } else {
            MoPropPink to MoPropPinkDark
        }

        floorShadow(fx, 18f, MoPropShadow)
        polyline(dark, 6.5f, listOf(Offset(fx, 338f), Offset(fx + s * 7f, 382f), Offset(fx - s * 2f, FEET)))
        polyline(dark, 6f, listOf(Offset(fx + s * 6f, 336f), Offset(fx + s * 16f, 352f), Offset(fx + s * 6f, 362f)))

        // The neck is one S from two curves, drawn under the body so the join is hidden. It leans out
        // over its own back before coming back, which keeps its whole length clear of Mo.
        val head = Offset(fx - s * 12f, 212f)
        curve(Offset(fx - s * 10f, 312f), Offset(fx + s * 12f, 282f), Offset(fx + s * 4f, 252f), plumage, 12f)
        curve(Offset(fx + s * 4f, 252f), Offset(fx - s * 10f, 228f), head, plumage, 12f)
        // The body carries its own tail, so the point at its back cannot hide inside an oval.
        shape(
            plumage,
            (fx - s * 27f) to 318f,
            (fx - s * 20f) to 336f,
            (fx + s * 8f) to 341f,
            (fx + s * 32f) to 310f,
            (fx + s * 14f) to 305f,
            (fx - s * 8f) to 303f,
        )
        oval(Offset(fx + s * 10f, 322f), 15f, 10f, dark)

        // One gloss glint slides along his back and nothing else about the bird ever moves.
        val g = cycle(t, 4f)
        val from = Offset(fx - s * 16f + s * 24f * g, 306f)
        limb(from, from + Offset(s * 8f, 0f), MoPropWhite.copy(alpha = 0.7f * sin(PI.toFloat() * g)), 4.5f)

        drawCircle(plumage, 12f, head)
        val tip = Offset(head.x - s * 11f, head.y + 14f)
        shape(MoPropCream, (head.x - s * 9f) to (head.y - 4f), tip.x to tip.y, (head.x + s * 2f) to (head.y + 7f))
        drawCircle(MoPropInk, 3.5f, tip + Offset(s * 2f, -1f))
        drawCircle(MoPropInk, 2.8f, head + Offset(-s * 4f, -3f))
    }

    override val ownsTheFloor get() = true
}

/** Nowhere to be: chin in his mitten, his head goes along with a snail that takes the whole floor to cross it, until he has to change hands. */
private object ASnailGoesBy : MoAct("weekend_a_snail_goes_by", MoOccasion.Weekend, intensity = MoIntensity.Mild) {
    private const val CROSSING = 18f
    private const val SIZE = 1.3f

    // They stop on opposite sides of him when the little one follows.
    private const val PAUSE_X = 102f
    private const val TRAIL = 204f

    /** Where in its crossing it passes his middle, and where he looks back for the next one. */
    private const val PASSES = 0.20f
    private const val LOOKS_BACK = 0.95f

    /** By how much one hand is ahead of that and the other one behind it. */
    private const val APART = 0.005f

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** Where it is in its crossing. It starts a third of the way in, so the pause comes round early. */
    private fun round(t: Float) = cycle(t, CROSSING, offset = 0.40f)

    /** Distance from his centre, easing to a stop beside his foot before it crawls on. */
    private fun position(c: Float, extent: Float): Float = when {
        c < 0.45f -> PAUSE_X - (extent + PAUSE_X) * (1f - c / 0.45f).let { it * it }
        c < 0.55f -> PAUSE_X
        else -> PAUSE_X + (extent - PAUSE_X) * ((c - 0.55f) / 0.45f).let { it * it }
    }

    /**
     * How far his chin is in one mitten, the one on the side where the snail goes or the one where it comes from. He changes
     * hands as it passes, the new one there before the old one goes. The shoulder on the side he faces would lie on his eye,
     * so that arm goes behind him.
     */
    private fun propping(c: Float, whereItGoes: Boolean): Float {
        fun changed(at: Float) = weekendRamp(c, at - 0.009f, at + 0.009f)
        return if (whereItGoes) 1f - changed(PASSES + APART) + changed(LOOKS_BACK - APART) else changed(PASSES - APART) - changed(LOOKS_BACK + APART)
    }

    /** The pause in the middle, where it lifts its stalks at him. */
    private fun resting(c: Float) = weekendRamp(c, 0.46f, 0.49f) * (1f - weekendRamp(c, 0.51f, 0.54f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = direction(v)
        val c = round(t)
        val gazeX = d * (position(c, 220f) / 115f).coerceIn(-1f, 1f) *
            (1f - weekendRamp(c, 0.90f, 1f)) - d * weekendRamp(c, 0.90f, 1f)
        val still = resting(c)
        val eye = if (still > 0.5f) {
            MoEye(shape = MoEyeShape.Happy)
        } else {
            MoEye(gaze = Offset(0.7f * gazeX, 0.9f), lidDrop = 0.28f)
        }
        val figure = MoBodies.of(body)
        val facing = 30f * gazeX
        // Least where it passes, or its shell would hide his smile.
        val nod = mix(-1f, 15f, abs(gazeX))
        // Beside his mouth, wherever his head goes.
        fun arm(side: Float): MoArm {
            val chin = figure.seen(Offset(CENTRE + side * 32f, figure.shoulderY + 16f), half = 6f, facing, nod).at
            val propping = propping(c, whereItGoes = side == d)
            // Only once it is out beside him does it change to behind him.
            return swung(MoArm(Offset(14f, 38f), bend = 0.3f), MoArm(figure.reachTo(chin, side, facing), bend = 0.5f), propping)
                .copy(inFront = propping > 0.15f)
        }
        return moIdle(t, energy = 0.6f).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Smile(13f + 5f * still, 9f + 7f * still),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            legs = MoLegs(sitting = true),
            facing = facing,
            nod = nod,
            tilt = gazeX * 2.5f,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val d = direction(v)
        val c = round(t)
        val extent = picture.width / 2f + 62f
        val along = position(c, extent)
        val still = resting(c)
        val (shell, dark) = v.of(
            listOf(
                MoPropPink to MoPropPinkDark,
                MoPropTeal to MoPropTealDark,
                MoPropYellow to MoPropYellowDark,
                MoPropPurple to MoPropPurpleDark,
            ),
            salt = 2,
        )
        val nested = v.chance(50, salt = 3)
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            if (v.chance(20, salt = 4)) {
                // Behind on the same road, and round the end of it on its own when the leader starts over.
                val behind = (along + extent - TRAIL).mod(2f * extent) - extent
                snail(CENTRE + d * behind, d, 0.8f, wave(t + 0.7f, 1.6f), 0f, t + 0.7f, shell, dark, nested)
            }
            // It stops stretching while it rests, and its body keeps whatever length it had.
            snail(CENTRE + d * along, d, SIZE, wave(t, 1.6f) * (1f - still), still, t, shell, dark, nested)
        }
    }

    private fun DrawScope.snail(
        x: Float,
        d: Float,
        scale: Float,
        stretch: Float,
        lean: Float,
        t: Float,
        shell: Color,
        dark: Color,
        nested: Boolean,
    ) {
        withTransform({ scale(scale, scale, Offset(x, FEET)) }) {
            floorShadow(x, 26f, MoPropShadow)
            val head = Offset(x + d * (30f + 5f * stretch), 411f)
            oval(Offset(x + d * 6f, 418f), 26f + 5f * stretch, 7f, MoPropCream)
            drawCircle(MoPropCream, 8f, head)
            for (index in 0..1) {
                // The second stalk sways only a little behind the first, so one eye never covers the other.
                val tip = head + Offset(
                    d * (index * 11f - 5f - 4f * lean) + wave(t + index * 0.15f, 1.1f) * 3f,
                    -15f - 5f * lean,
                )
                limb(head, tip, MoPropCream, 3f)
                // An eye on every stalk: a dark dot would be lost on the dark floor, and leave it two ears.
                drawCircle(MoPropCream, 4.2f, tip)
                drawCircle(MoPropInk, 2.2f, tip + Offset(d * 1f, 0f))
            }
            val centre = Offset(x - d * 4f, 399f)
            drawCircle(dark, 17f, centre + Offset(0f, 3f))
            drawCircle(shell, 17f, centre)
            if (nested) {
                drawCircle(dark, 10f, centre + Offset(d * 2f, 1f))
                drawCircle(shell, 4f, centre + Offset(d * 3f, 2f))
            } else {
                curve(centre + Offset(-d * 13f, -5f), centre + Offset(-d * 3f, 1f), centre + Offset(-d * 10f, 10f), dark, 4f)
                curve(centre + Offset(d * 1f, -14f), centre + Offset(d * 9f, -2f), centre + Offset(d * 3f, 11f), dark, 4f)
            }
        }
    }

    // The snail has the whole floor for its road, so nothing else may lie on it.
    override val ownsTheFloor get() = true
}

internal val weekendActs2: List<MoAct> = listOf(
    LikeTheFlamingo,
    ASnailGoesBy,
)
