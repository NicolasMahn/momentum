package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.ABOVE_THE_PICTURE
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Festive, part two: a visitor that has come to his warmth, and a decoration he cannot leave alone.
 * Both loops are one fixed period with the rest written into it, so the still frame is the settled
 * moment and every motion returns to it.
 */

// ------------------------------------------------------------------------------------------------

/** A robin has landed on his outstretched mitten to warm up, and he dares not move, or even blink. */
private object RobinOnTheMitten : MoAct("festive_robin_on_the_mitten", MoOccasion.Festive, intensity = MoIntensity.Mild) {
    private const val HOP_PERIOD = 4.6f
    private const val BREATH = 2.8f

    /** Where a bird stands on the floor beside him, far enough out to clear his base on both bodies. */
    private const val FLOOR_X = 130f

    /** How far he stands aside, so that the bird has room before his face. */
    private const val ASIDE = 16f

    /** The bird drawn a quarter larger than its unit shape, the most the box allows beside his mitten. */
    private const val SIZE = 1.25f

    private class Plumage(val body: Color, val wing: Color, val breast: Color, val belly: Color, val cap: Color, val face: Color)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    /** A robin wears its red right over its face; the tit has a cream one under a blue cap. */
    private fun plumage(v: MoVariant) = if (v.chance(70, salt = 2)) {
        Plumage(body = MoPropWood, wing = MoPropWoodDark, breast = MoPropRed, belly = MoPropCream, cap = MoPropWood, face = MoPropRed)
    } else {
        Plumage(body = MoPropSteel, wing = MoPropBlueDark, breast = MoPropYellow, belly = MoPropYellow, cap = MoPropBlue, face = MoPropCream)
    }

    private fun hop(t: Float) = twitch(t, HOP_PERIOD, beat = 0.28f, offset = 0.6f)

    /** The head cocks for the 0.6 s after a hop: quick in, slow back. */
    private fun cock(t: Float): Float {
        val at = cycle(t, HOP_PERIOD, offset = 0.6f) * HOP_PERIOD
        return ease((at - 0.28f) / 0.12f) * (1f - ease((at - 0.62f) / 0.26f))
    }

    /** Once the bird has settled again he glances at us, with nothing but his eyes. */
    private fun asking(t: Float): Float {
        val at = cycle(t, HOP_PERIOD, offset = 0.6f) * HOP_PERIOD
        return ease((at - 1.1f) / 0.15f) * (1f - ease((at - 2.0f) / 0.15f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val idle = moIdle(t, energy = 0.35f)
        // The hop startles him a little, and his pupils take the rest of the beat to recover.
        val startle = twitch(t, HOP_PERIOD, beat = 0.6f, offset = 0.6f)
        // The rest of him keeps as still as it was. Only his eyes ask whether we are seeing this, too.
        val asking = asking(t)
        val smile = MoMouth.Smile(width = 9f + 3f * asking, depth = 6f + 2f * asking)
        val over = MoEye(gaze = Offset(s * mix(0.7f, -0.8f, asking), 0f), iris = 0.76f - 0.2f * startle)
        val facing = s * 32f
        val on = MoBodies.of(body)
        // Flat, with no thumb in the way of its feet, and far enough out to keep the beak off his face.
        val out = MoArm(on.reachTo(Offset(CENTRE + s * 143f, on.shoulderY - 10f), s, facing), bend = 0.1f, thumb = 0f)
        return idle.copy(
            leftEye = over,
            rightEye = over,
            brows = MoBrows(MoBrowKind.Raised, lift = 2f + 3f * asking),
            mouth = smile,
            leftArm = if (s < 0f) out else MoArm.Down,
            rightArm = if (s > 0f) out else MoArm.Down,
            facing = facing,
            offset = Offset(-s * ASIDE, 0f),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val count = 3 + v.pick(2, salt = 3)
        for (index in 0 until count) {
            val fall = cycle(t, 6.5f, offset = index / count.toFloat())
            val x = picture.left + 24f + index * (picture.width - 48f) / (count - 1) + sin(fall * 5f + index * 2f) * 10f
            val visible = ease(fall / 0.08f) * ease((1f - fall) / 0.08f)
            sparkle(Offset(x, picture.top + (FEET - picture.top) * fall), 6.5f, 1f, MoPropSnow.copy(alpha = 0.9f * visible))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val plumage = plumage(v)
        val cockSide = if (v.chance(50, salt = 4)) 1f else -1f
        val floor = Offset(CENTRE + s * (FLOOR_X + ASIDE), FEET - 2f)
        val hand = if (s < 0f) rig.leftHand else rig.rightHand
        bird(hand + Offset(0f, -12f), SIZE, s, t, hop(t), cockSide * cock(t), up = 0f, plumage)
        if (v.chance(15, salt = 5)) {
            // A smaller one on the floor, on its own beat, looking up at the one that got the mitten.
            val late = t + HOP_PERIOD / 2f
            floorShadow(floor.x, 14f, MoPropShadow)
            bird(floor, 0.9f, s, late, hop(late), -cockSide * cock(late), up = 1f, plumage)
        }
    }

    /** One round bird on [perch], facing Mo, who is on the -[s] side; [up] turns its face toward his. */
    private fun DrawScope.bird(perch: Offset, size: Float, s: Float, t: Float, hop: Float, cock: Float, up: Float, p: Plumage) =
        withTransform({ scale(size, size, perch) }) { unitBird(perch, s, t, hop, cock, up, p) }

    private fun DrawScope.unitBird(perch: Offset, s: Float, t: Float, hop: Float, cock: Float, up: Float, p: Plumage) {
        val fluff = 1f + 0.08f * pulse(t, BREATH)
        val feet = perch + Offset(0f, -5f * hop)
        val b = feet + Offset(0f, -18f)
        val head = b + Offset(-s * 7f, -11f)
        for (dx in listOf(-4.5f, 4.5f)) limb(b + Offset(dx, 6f), feet + Offset(dx, 0f), MoPropWoodDark, 2.5f)
        shape(p.wing, (b.x + s * 10f) to (b.y - 1f), (b.x + s * 21f) to (b.y - 8f), (b.x + s * 21f) to (b.y - 3f))
        oval(b, 14f * fluff, 12f * fluff, p.body)
        oval(b + Offset(-s * 3f, 5f), 9f, 6.5f, p.belly)
        oval(b + Offset(-s * 7f, 0f), 7.5f * fluff, 8f * fluff, p.breast)
        oval(b + Offset(s * 5f, -1f - 3f * hop), 8f, 5.5f, p.wing)
        // The head turns as one piece about the neck, and is what makes a bird of the ball below it.
        withTransform({ rotate(s * 35f * up + 15f * cock, head + Offset(0f, 5f)) }) {
            // Short and dark: a long yellow bill makes a parrot of any bird this colourful.
            shape(MoPropCharcoal, (head.x - s * 8f) to (head.y - 0.5f), (head.x - s * 11.5f) to (head.y + 1f), (head.x - s * 8f) to (head.y + 2f))
            drawCircle(p.cap, 9.5f, head)
            oval(head + Offset(-s * 2.5f, 2.5f), 7f, 6.5f, p.face)
            val eye = head + Offset(-s * 3.5f, -0.5f)
            drawCircle(MoPropInk, 2.6f, eye)
            drawCircle(MoPropWhite, 1f, eye + Offset(-0.8f, -0.9f))
        }
    }

    override val sparkles get() = false
    override val ownsTheFloor get() = true
}

// ------------------------------------------------------------------------------------------------

/** A bauble hangs beside him with a tiny Mo in it: he pats it, watches it swing down, and they grin. */
private object TinyMoInTheBauble : MoAct("festive_tiny_mo_in_the_bauble", MoOccasion.Festive) {
    private const val PERIOD = 4.2f

    /** From here on the bauble hangs still, and the two of them share the moment until he turns back to it. */
    private const val REST = 0.78f
    private const val AGAIN = 0.94f

    /** How far he steps away from the thread, so the ball stays clear of him on the inward swing too. */
    private const val STEP = 40f

    private fun side(v: MoVariant) = if (v.chance(70, salt = 3)) -1f else 1f

    /** Smaller on the right, where his tip leans. */
    private fun radius(v: MoVariant) = if (side(v) < 0f) 28f else 25f

    private fun restY(v: MoVariant) = v.between(245f, 260f, salt = 4)

    private fun anchor(v: MoVariant) = Offset(CENTRE + side(v) * 112f, ABOVE_THE_PICTURE)

    /** How hard he pats it, in degrees for a thread as long as the visible drop. */
    private fun amplitude(v: MoVariant) = v.between(3.5f, 5f, salt = 5)

    private fun at(t: Float) = cycle(t, PERIOD, offset = 0.9f)

    private fun pat(t: Float) = twitch(t, PERIOD, beat = 0.3f, offset = 0.9f)

    /** Three swings that die away, exactly zero at both ends so the next pat meets a bauble at rest. */
    private fun swing(c: Float): Float = sin(c * 6f * PI.toFloat()) * (1f - c) * (1f - c)

    /** The reflection's two little hops of joy while the bauble hangs still. */
    private fun skip(t: Float) = twitch(t, PERIOD, beat = 0.22f, offset = 0.07f) + twitch(t, PERIOD, beat = 0.22f, offset = 0.99f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val c = at(t)
        val pat = pat(t)
        // The mitten waits 8 units under the bauble's lower side, right under the thread on either body, and
        // meets the ball only on the pat.
        val waiting = Offset(anchor(v).x + s * 3f * pat, restY(v) + radius(v) + 20f - 16f * pat)
        val resting = c in REST..AGAIN
        val eye = if (resting) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(s * (0.6f + 0.3f * swing(c)), -0.2f))
        val pose = moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = if (resting) MoMouth.Grin(open = 0.5f, tongue = false) else MoMouth.Smile(),
            offset = Offset(-s * STEP, 0f),
            tilt = s * 1.5f * pat,
            // He plays with it, and for the grin he comes round to us, still half with the other one.
            facing = s * track(c, REST - 0.1f to 36f, REST to 14f, AGAIN - 0.01f to 14f, 1f to 36f),
            legs = MoLegs(turned = s * 0.3f),
        )
        val raised = MoArm(pose.reachTo(waiting, s, MoBodies.of(body)), bend = 0.35f)
        return if (s < 0f) pose.copy(leftArm = raised) else pose.copy(rightArm = raised)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val r = radius(v)
        val length = restY(v) - ABOVE_THE_PICTURE
        val c = at(t)
        val swing = swing(c)
        val theta = s * amplitude(v) * swing * restY(v) / length
        val hang = Offset(sin(theta * PI.toFloat() / 180f), cos(theta * PI.toFloat() / 180f))
        val anchor = anchor(v)
        val centre = anchor + hang * length
        // No red one: the little flame inside would be lost in it.
        val colour = v.of(listOf(MoPropTeal, MoPropGreen, MoPropBlue, MoPropPurple, MoPropGold), salt = 1)
        val rest = if (c > REST) skip(t) else 0f

        threadFromAbove(centre - hang * (r + 7f), MoPropGrey, 2.5f, anchor.x)
        withTransform({ rotate(-theta, centre) }) {
            block(Offset(centre.x, centre.y - r - 3f), 12f, 8f, MoPropGoldDark, corner = 3f)
            drawCircle(colour, r, centre)
            clipPath(Path().apply { addOval(Rect(centre, r)) }) {
                when (v.pick(3, salt = 2)) {
                    1 -> block(centre + Offset(0f, -r * 0.6f), 2f * r, r * 0.28f, MoPropCream, corner = 0f)
                    2 -> for (index in 0 until 5) {
                        val angle = index * 2f * PI.toFloat() / 5f
                        drawCircle(MoPropCream, r * 0.12f, centre + Offset(sin(angle), -cos(angle)) * (r * 0.7f))
                    }
                }
                // The tiny Mo sits low in the ball and slides against the swing, the way a reflection does.
                tinyMo(centre + Offset(-r * 0.15f * swing, r * 0.66f - r * 0.12f * rest), r * 0.56f)
            }
            // It shines by one flat gloss mark and nothing else.
            curve(centre + Offset(-r * 0.62f, -r * 0.3f), centre + Offset(-r * 0.5f, -r * 0.62f), centre + Offset(-r * 0.2f, -r * 0.72f), MoPropWhite, 4f)
        }
    }

    /** He on the ball's own scale, [size] being half his width: arms up, feet and a face, or he is a candle. */
    private fun DrawScope.tinyMo(feet: Offset, size: Float) {
        val base = feet - Offset(0f, size * 0.18f)
        for (side in listOf(-1f, 1f)) {
            limb(base + Offset(side * size * 0.5f, -size * 0.6f), base + Offset(side * size * 1.1f, -size * 1.1f), MoFlameOuter, size * 0.26f)
            oval(feet + Offset(side * size * 0.3f, -size * 0.08f), size * 0.24f, size * 0.15f, MoFlameOuter)
        }
        littleFlame(base, size * 2.5f, MoFlameOuter, MoFlameBelly)
    }

    override val sparkles get() = false
}

internal val festiveActs2: List<MoAct> = listOf(
    RobinOnTheMitten,
    TinyMoInTheBauble,
)
