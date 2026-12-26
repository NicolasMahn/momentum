package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.angerMark
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mitten
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * Angry, part four: two ways of making a scene about an overdue task that stop short of the red
 * tantrum, so both keep his own colours.
 */

/** Overdue and loud about it: a one-flame protest, banging a saucepan with a wooden spoon. */
private object PanAndSpoon : MoAct("angry_pan_and_spoon", MoOccasion.Angry) {
    private const val BEAT = 0.3f

    // Two silent beats, so the raised spoon hangs in the air long enough to be dreaded.
    private const val REST_BEATS = 2

    // How far into the bar t = 0 is: the blow has just landed, so the clang is out and he is shouting.
    private const val FIRST_FRAME = 0.06f
    private const val ATTACK = 0.04f
    private const val RINGING = 0.2f

    private const val SPOON = 52f

    // The spoon's angle from hanging straight down, swung toward the pan, when it lands.
    private const val STRIKE_DEGREES = 40f

    /** The pan's centre from the hand on its handle, x toward the spoon's side. */
    private val panFromHand = Offset(64f, 10f)

    /** Where the spoon's bowl lands, from the pan's centre: the far end of its rim. */
    private val rimFromPan = Offset(34f, -27f)

    /**
     * Where the bar is: how hard the last blow still rings, how far the spoon is up between two
     * blows, how far it is raised over the rest, and the [foot] that comes up with the spoon.
     */
    private class Bar(val hit: Float, val lift: Float, val raise: Float, val foot: Float)

    private fun bar(t: Float, v: MoVariant): Bar {
        val bangs = 3 + v.pick(2, salt = 3)
        val length = (bangs + REST_BEATS) * BEAT
        val at = cycle(t, length, offset = FIRST_FRAME / length) * length
        val lastBang = (bangs - 1) * BEAT
        val sinceBang = if (at < lastBang) at.mod(BEAT) else at - lastBang
        val hit = if (sinceBang < ATTACK) ease(sinceBang / ATTACK) else 1f - ease((sinceBang - ATTACK) / RINGING)
        // One foot and then the other: he stamps his beat as well as banging it.
        val foot = if ((at / BEAT).toInt() % 2 == 0) -1f else 1f
        if (at < lastBang) {
            // It rests on the rim for a moment, comes up slowly and goes down fast: a whack, not a wave.
            val up = ((sinceBang / BEAT - 0.15f) / 0.85f).coerceIn(0f, 1f)
            return Bar(hit, lift = sin(PI.toFloat() * up.pow(1.5f)), raise = 0f, foot)
        }
        val through = sinceBang / (length - lastBang)
        val down = ((through - 0.82f) / 0.18f).coerceIn(0f, 1f)
        return Bar(hit, lift = 0f, raise = ease((through - 0.06f) / 0.36f) * (1f - down * down), foot)
    }

    private fun panOnLeft(v: MoVariant) = v.chance(50, salt = 2)

    /** The pan sits under his mouth on either body, so the reach is measured from the mouth. */
    private fun panReach(shape: MoBody) = Offset(-36f, shape.mouth.y + 41f - shape.shoulderY)

    /** The spoon arm's reach that puts the bowl exactly on the rim, worked back from the pan. */
    private fun strikeReach(shape: MoBody): Offset {
        val strike = STRIKE_DEGREES * PI.toFloat() / 180f
        val pan = panReach(shape)
        // x runs from his centre toward the spoon's side.
        val bowlX = -(shape.shoulderHalf + pan.x) + panFromHand.x + rimFromPan.x
        val handX = bowlX + SPOON * sin(strike)
        return Offset(handX - shape.shoulderHalf, pan.y + panFromHand.y + rimFromPan.y - SPOON * cos(strike))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val now = bar(t, v)
        val shape = MoBodies.of(body)
        val panArm = MoArm(panReach(shape) + Offset(0f, 3f * now.hit), bend = 0.3f)
        // The raise goes up more than out: halfway round the spoon points straight out, and must stay in view.
        val spoonArm = MoArm(strikeReach(shape) + Offset(0f, 8f * now.hit) + Offset(16f, -26f) * now.lift + Offset(14f, -52f) * now.raise, bend = 0.5f)
        val idle = moIdle(t, energy = 1.5f)
        // Over the rest he takes aim at the pan; otherwise the noise is meant for whoever is watching.
        val eye = MoEye(lid = 0.8f, iris = 0.6f, gaze = Offset(0f, 0.85f * now.raise))
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Angry),
            mouth = if (now.hit > 0.35f) MoMouth.Oh(7f + 8f * now.hit) else MoMouth.Gritted,
            leftArm = if (panOnLeft(v)) panArm else spoonArm,
            rightArm = if (panOnLeft(v)) spoonArm else panArm,
            armsInFront = true,
            flare = 6f + 9f * now.hit,
            // A foot goes up with the spoon and comes down with the blow. Under the raised spoon he
            // breathes in and stands on his toes.
            legs = MoLegs(left = foot(now, -1f), right = foot(now, 1f)),
            hips = Offset(-3f * now.foot * now.lift, -4f * now.lift - 7f * now.raise),
            squash = idle.squash - 0.035f * now.hit + 0.03f * now.raise,
            shake = wave(t, 0.07f) * 1.3f * now.hit,
            blinks = false,
        )
    }

    private fun foot(now: Bar, side: Float) =
        MoLeg(lift = if (side == now.foot) 13f * now.lift else 0f, roll = -26f * now.raise)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val now = bar(t, v)
        val panOnLeft = panOnLeft(v)
        val inward = if (panOnLeft) 1f else -1f
        val panHand = if (panOnLeft) rig.leftHand else rig.rightHand
        val spoonHand = if (panOnLeft) rig.rightHand else rig.leftHand
        val (colour, dark) = v.of(
            listOf(MoPropSteel to MoPropGreyDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark),
            salt = 1,
        )
        // On the pan's side, because the spoon swings past the other temple.
        angerMark(rig.temple(side = -inward), 0.75f + 0.1f * now.hit)

        val pan = panHand + Offset(inward * panFromHand.x, panFromHand.y)
        // The far end dips under the blow, turning about the hand that holds it.
        rotate(degrees = inward * 5f * now.hit, pivot = panHand) {
            limb(panHand - Offset(inward * 17f, 0f), pan + Offset(-inward * 34f, -panFromHand.y), MoPropCharcoal, 8f)
            chunk(pan, 68f, 34f, colour, dark, corner = 10f)
            block(pan + Offset(0f, -19f), 76f, 8f, dark, corner = 4f)
            limb(pan + Offset(-inward * 22f, -7f), pan + Offset(-inward * 22f, 5f), MoPropWhite.copy(alpha = 0.45f), 5f)
        }
        fist(rig, panHand, -inward)

        // The clang rings off the pan's sides, clear of the handle and the floor, and fades as it travels.
        val clang = v.of(listOf(MoPropWhite, MoPropSky), salt = 4).copy(alpha = now.hit)
        val travel = 7f * (1f - now.hit)
        for ((side, degrees) in listOf(inward to -15f, inward to 12f, inward to 40f, -inward to 12f, -inward to 40f)) {
            val angle = degrees * PI.toFloat() / 180f
            val out = Offset(side * cos(angle), sin(angle))
            val from = pan + Offset(out.x * (46f + travel), 2f + out.y * (24f + travel))
            limb(from, from + out * 12f, clang, 4.5f)
        }

        // It trembles while he holds it up.
        val degrees = STRIKE_DEGREES - 25f * now.lift - 200f * now.raise + 3f * wave(t, 0.09f) * now.raise
        rotate(degrees = inward * degrees, pivot = spoonHand) {
            // Pale wood, because a brown spoon is lost against his orange.
            limb(spoonHand, spoonHand + Offset(0f, SPOON - 8f), MoPropSand, 8f)
            oval(spoonHand + Offset(0f, SPOON), 11f, 14f, MoPropSand)
            oval(spoonHand + Offset(0f, SPOON + 0.5f), 7f, 9.5f, MoPropWood)
        }
        fist(rig, spoonHand, inward)
    }

    /** A mitten closed round a handle. It lies on his own colour, so it needs the ledge his arm has. */
    private fun DrawScope.fist(rig: MoRig, at: Offset, side: Float) {
        drawCircle(rig.palette.limbLedge, 13f, at + Offset(0f, 3.5f))
        mitten(rig, at, side)
    }

    override val sparkles get() = false
}

/** Impatient: his temper has small copies of him marching round his feet, and he stamps and pumps his fist in time with them. */
private object HisTemperMarches : MoAct("angry_his_temper_marches", MoOccasion.Angry, intensity = MoIntensity.Mild) {
    private const val RING_HALF_WIDTH = 130f
    private const val RING_DEPTH = 14f
    private const val RING_Y = FEET - 15f

    // Where the first marcher starts on the ring: just left of front and centre, under his eyes.
    private val start = 100f * PI.toFloat() / 180f

    private fun count(v: MoVariant) = 3 + v.pick(2, salt = 1)

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    private fun hasRunt(v: MoVariant) = v.chance(60, salt = 3)

    private fun step(v: MoVariant) = if (v.chance(50, salt = 4)) 0.5f else 0.4f

    /** Where marcher [index] is on the ring; the sine of it is how near the viewer he is. */
    private fun angle(t: Float, v: MoVariant, index: Int): Float {
        // The runt cannot quite keep its place in the file.
        val lag = if (isRunt(v, index)) -0.04f else 0f
        // Twelve steps to a lap, so his stamping and the ring come round together. They get on only
        // while they are in the air, and are still for the moment they touch the floor.
        val steps = t / stepOf(v, index)
        val landed = steps - sin(2f * PI.toFloat() * steps) / (2f * PI.toFloat())
        val lap = landed * stepOf(v, index) / (12f * step(v)) + index.toFloat() / count(v) + lag
        return start + direction(v) * lap.mod(1f) * 2f * PI.toFloat()
    }

    /** How long one step of marcher [index] takes. The runt takes two to everyone else's one. */
    private fun stepOf(v: MoVariant, index: Int) = if (isRunt(v, index)) step(v) / 2f else step(v)

    private fun isRunt(v: MoVariant, index: Int) = index == 0 && hasRunt(v)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val tempo = step(v)
        val march = wave(t, 2f * tempo)
        // They all glare the same way, at whoever has not done the task yet: he is with them, not after them.
        val eye = MoEye(lid = 0.8f, iris = 0.6f, gaze = Offset(0f, 0.1f))
        // The fist goes up and he shouts on every other step.
        val up = ease(0.5f + 1.2f * march)
        val fist = MoArm(Offset(20f + 6f * up, -34f - 32f * up), bend = 0.7f - 0.4f * up)
        val shouting = march > 0.35f
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Angry),
            mouth = if (shouting) MoMouth.Oh(size = 11f) else MoMouth.Gritted,
            leftArm = if (direction(v) > 0f) fist else MoArm.Hip,
            rightArm = if (direction(v) > 0f) MoArm.Hip else fist,
            legs = MoLegs(stamp(t / (2f * tempo)), stamp(t / (2f * tempo) + 0.5f)),
            // Over the foot he stands on, and up with the other one.
            hips = Offset(4f * march, -3f * abs(march)),
            squash = idle.squash - 0.02f * twitch(t, tempo, beat = 0.14f),
            flare = 3f + 3f * pulse(t, tempo),
        )
    }

    /** One foot at [phase] of two steps: up in the first half and slowly, down much faster. */
    private fun stamp(phase: Float): MoLeg {
        val up = sin(PI.toFloat() * (2f * phase.mod(1f)).coerceAtMost(1f).pow(1.4f))
        return MoLeg(lift = 15f * up, roll = -12f * up)
    }

    private fun DrawScope.marchers(t: Float, v: MoVariant, near: Boolean) {
        for (index in 0 until count(v)) {
            val at = angle(t, v, index)
            val depth = sin(at)
            // They change layers at the ends of the ring, which lie outside his silhouette, so nothing pops.
            if ((depth >= 0f) != near) continue
            val runt = isRunt(v, index)
            val size = (if (runt) 19f else 26f) * (0.92f + 0.08f * depth)
            // In step with him, all but the runt.
            val stride = wave(t, 2f * stepOf(v, index))
            val floor = Offset(CENTRE + cos(at) * RING_HALF_WIDTH, RING_Y + depth * RING_DEPTH)
            val base = floor - Offset(0f, 6f * abs(stride))
            // Positive when he is heading to the viewer's right.
            val heading = -depth * direction(v)

            oval(floor + Offset(0f, 2f), size * (0.8f - 0.15f * abs(stride)), 3.5f, MoPropShadow)
            for (side in listOf(-1f, 1f)) {
                oval(base + Offset(side * size * 0.38f, -3.5f * max(side * stride, 0f)), size * 0.32f, size * 0.2f, MoFlameOuter)
            }
            // The tip trails behind, as a flame's does when it moves.
            rotate(degrees = -9f * heading + 3f * wave(t + index, 0.45f), pivot = base) {
                // One small fist up, like his.
                val shoulder = base + Offset(-direction(v) * size * 0.6f, -size * 0.8f)
                limb(shoulder, shoulder + Offset(-direction(v) * size * 0.3f, -size * (0.25f + 0.3f * max(stride, 0f))), MoFlameOuter, size * 0.24f)
                flameTongue(base, size, MoFlameOuter)
                flameTongue(base - Offset(0f, 1f), size * 0.8f, MoFlameMiddle, MoFlameBelly)
                oval(base - Offset(0f, size * 0.72f), size * 0.56f, size * 0.56f, MoFlameBelly)
                val face = base + Offset(heading * size * 0.14f, -size * 0.7f)
                for (side in listOf(-1f, 1f)) {
                    val eye = face + Offset(side * size * 0.27f, 0f)
                    drawCircle(MoInk, size * 0.15f, eye)
                    limb(eye + Offset(side * size * 0.2f, -size * 0.42f), eye + Offset(-side * size * 0.16f, -size * 0.22f), MoInk, size * 0.16f)
                }
            }
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = marchers(t, v, near = false)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        angerMark(rig.temple(), 0.65f)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) = marchers(t, v, near = true)

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val angryActs4: List<MoAct> = listOf(
    PanAndSpoon,
    HisTemperMarches,
)
