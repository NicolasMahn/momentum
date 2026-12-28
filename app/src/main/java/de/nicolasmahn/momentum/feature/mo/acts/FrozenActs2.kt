package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.likeness
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Frozen: someone left a mug of cocoa beside the block for when he is out, and he can only look. */
private object FrozenCocoaForLater : MoAct(
    "frozen_cocoa_for_later",
    MoOccasion.Frozen,
    // It is about his eyes on the mug, and the Husk's are shut.
    setOf(MoBodyKind.Tall, MoBodyKind.Low, MoBodyKind.Droplet),
    MoIntensity.Mild,
) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        return when (body) {
            MoBodyKind.Droplet, MoBodyKind.Husk -> {
                val facing = s * 20f
                // His shoulders have gone round with him, and the core he hugs has not.
                fun hug(side: Float) = coldHug.copy(reach = with(MoBodies.Droplet) { reachTo(hand(this, coldHug, side), side, facing) })
                val eye = MoEye(gaze = Offset(s * 0.7f, 0.8f), lid = -0.3f, tear = 0.35f)
                frozenRest(body).eyes(eye).copy(
                    leftArm = hug(-1f),
                    rightArm = hug(1f),
                    facing = facing,
                    brows = MoBrows(MoBrowKind.Worried),
                    mouth = MoMouth.Smile(width = 8f, depth = 4f),
                )
            }
            // Hearts look nowhere, so it takes all of his face to say what they are for.
            MoBodyKind.Tall, MoBodyKind.Low -> frozenRest(body).eyes(MoEye(shape = MoEyeShape.Heart)).copy(
                facing = s * 32f,
                nod = 10f,
                brows = MoBrows(MoBrowKind.Raised, lift = 3f),
                mouth = MoMouth.Oh(size = 6f),
            )
        }
    }

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val (colour, ledge) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropYellow to MoPropYellowDark),
            salt = 1,
        )
        val marshmallows = 2 + v.pick(2, salt = 3)
        besideTheIce(ice, side(v), half = 38f) {
            oval(Offset.Zero, 36f, 5f, MoPropShadow)
            // The handle goes on first so the mug covers its ends; it always faces away from him.
            for ((tone, drop) in listOf(ledge to 4f, colour to 0f)) {
                curve(Offset(14f, -42f + drop), Offset(50f, -30f + drop), Offset(14f, -13f + drop), tone, 8f)
            }
            chunk(Offset(-8f, -29f), 48f, 52f, colour, ledge, corner = 11f)
            // Its mouth is tipped to us a little, or nobody sees what is in it.
            val surface = Offset(-8f, -56f)
            oval(surface, 24f, 8f, MoPropCream)
            oval(surface, 20.5f, 5.8f, MoPropBrown)
            if (v.chance(40, salt = 5)) straw(surface + Offset(9f, 0f))
            for (index in 0 until marshmallows) {
                val bob = wave(t + index * 0.7f, 2.4f) * 1.2f
                chunk(surface + Offset((index - (marshmallows - 1) / 2f) * 14f, -4f + bob), 11f, 9f, MoPropWhite, MoPropSilver, corner = 4f, drop = 2f)
            }
            steam(surface + Offset(0f, -10f), t, height = 52f, strands = 2 + v.pick(2, salt = 4))
        }
    }

    /** A striped straw, leaning away from him: they even thought of that. */
    private fun DrawScope.straw(foot: Offset) {
        val top = foot + Offset(13f, -40f)
        limb(foot, top, MoPropWhite, 7f)
        val along = (top - foot) / (top - foot).getDistance()
        val across = Offset(-along.y, along.x) * 2f
        for (share in listOf(0.3f, 0.56f, 0.82f)) {
            val at = foot + (top - foot) * share
            limb(at - across, at + across, MoPropRed, 4.5f)
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Frozen: somebody built a little snow Mo beside the block, scarf and carrot and all, and he is not sure it is a compliment. */
private object FrozenSnowTwin : MoAct("frozen_the_snow_twin", MoOccasion.Frozen, MoBodyKind.entries.toSet(), MoIntensity.Mild) {
    /** The twin's height against his own. */
    private const val TWIN = 0.32f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = frozenRest(body).copy(
        leftEye = MoEye(gaze = Offset(side(v), 0.4f), iris = 0.7f),
        rightEye = MoEye(gaze = Offset(side(v), 0.4f), iris = 0.7f),
        brows = MoBrows(MoBrowKind.Raised, lift = 1f, skew = 7f),
        mouth = MoMouth.Flat(width = 10f),
    )

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val s = side(v)
        val (colourA, colourB) = v.of(listOf(MoPropRed to MoPropCream, MoPropTeal to MoPropYellow, MoPropPink to MoPropPurple), salt = 1)
        val armsUp = v.chance(50, salt = 3)
        val buttons = if (v.chance(30, salt = 5)) colourA else MoPropInk
        // The wind comes up eased, holds a moment and dies away; squaring the pulse leaves half the loop nearly still.
        val gust = pulse(t, v.between(3.6f, 5f, salt = 4)).let { it * it }
        val shiver = wave(t, 0.12f) * 2f * gust

        besideTheIce(ice, s, half = 46f) {
            oval(Offset.Zero, 42f, 5f, MoPropShadow)
            for (dir in listOf(-1f, 1f)) {
                val hand = Offset(dir * 43f, (if (armsUp) -66f else -36f) + shiver)
                limb(Offset(dir * 28f, -44f), hand, MoPropWood, 5f)
                limb(hand + Offset(-dir * 5f, if (armsUp) 7f else -2f), hand + Offset(dir * 1f, if (armsUp) 10f else -12f), MoPropWood, 4f)
            }
            // His own outline, in snow. A stack of snowballs with a tip on it is a snowman with a rabbit's ear.
            val snowMo = MoBodyKind.Tall.likeness { Offset((it.x - CENTRE) * TWIN * s, (it.y - MoBodies.Tall.bottom) * TWIN - 6f) }
            withTransform({ translate(0f, 4f) }) { drawPath(snowMo, MoPropGrey) }
            drawPath(snowMo, MoPropSnow)
            oval(Offset(0f, -2f), 40f, 7f, MoPropGrey)
            oval(Offset(0f, -4f), 40f, 7f, MoPropSnow)

            for (dx in listOf(-13f, 13f)) drawCircle(MoPropInk, 5f, Offset(dx, -53f))
            curve(Offset(-9f, -37f), Offset(0f, -31f), Offset(9f, -37f), MoPropInk, 3.5f)
            // The carrot points away from the ice, where there is night behind it.
            shape(MoPropOrange, 0f to -49f, 21f to -43f, 0f to -42f)
            drawCircle(buttons, 3.5f, Offset(0f, -10f))
            scarf(colourA, colourB, gust, t)
        }
    }

    private fun DrawScope.scarf(colourA: Color, colourB: Color, gust: Float, t: Float) {
        val from = Offset(-31f, -25f)
        val to = Offset(31f, -25f)
        curve(from, Offset(0f, -15f), to, colourA, 10f)
        for (dx in listOf(-14f, 6f)) limb(Offset(dx, -23f), Offset(dx + 2f, -17f), colourB, 6f)
        val knot = Offset(19f, -21f)
        // The tails hang nearly straight down at rest and stream outward in a gust, with a flap on top.
        val angle = (76f - 40f * gust + wave(t, 0.18f) * 8f * gust) * PI.toFloat() / 180f
        limb(knot, knot + Offset(cos(angle), sin(angle)) * 18f, colourA, 9f)
        limb(knot + Offset(cos(angle), sin(angle)) * 14f, knot + Offset(cos(angle), sin(angle)) * 18f, colourB, 9f)
        drawCircle(colourA, 7f, knot)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val frozenActs2: List<MoAct> = listOf(
    FrozenCocoaForLater,
    FrozenSnowTwin,
)
