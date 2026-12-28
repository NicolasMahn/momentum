package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.goneRound
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.radians
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * What he does on the stage of a special moment. None of it is in the book: no day ever picks it.
 */

/**
 * How a reward begins: he crouches, springs up, turns once all the way round in the air, has the floor back [LANDS] seconds
 * later and goes over into [then], which begins once he stands. A phone without animations shows [then] itself and never this.
 */
internal class LeapInto(private val then: MoAct) : MoAct("leap_into_${then.id}", then.occasion, then.bodies, then.intensity) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val next = then.pose((t - STANDS).coerceAtLeast(0f), v, body)
        val handedOver = ease((t - LANDS) / HANDS_OVER)
        if (handedOver == 1f) return next

        val crouch = track(t, 0f to 0f, 0.2f to 1f, SPRINGS - 0.06f to 1f, SPRINGS to 0f)
        val flight = ((t - SPRINGS) / (LANDS - SPRINGS)).coerceIn(0f, 1f)
        val height = 4f * flight * (1f - flight)
        val knees = if (t > LANDS) sin(PI.toFloat() * (t - LANDS) / HANDS_OVER) else 0f
        // Once round and front on again a moment before he lands, so he comes down looking at whoever earned it.
        val facing = 360f * ease((flight - 0.04f) / 0.84f)
        val raised = if (t < SPRINGS) mix(MoArm.Down, Gathering, ease(t / 0.2f)) else swung(Gathering, Raised, ease((t - SPRINGS) / 0.16f))
        fun arm(landed: MoArm) = mix(raised.goneRound(facing), landed, handedOver)
        val joy = MoEye(shape = MoEyeShape.Happy)
        val flying = MoLeg(lift = 9f * height, swing = 6f * height, roll = -24f * height)
        val idle = moIdle(t, energy = 1.6f)
        return idle.copy(
            palette = next.palette,
            leftEye = if (t < SPRINGS) MoEye(gaze = Offset(0f, -0.7f * crouch)) else if (t < LANDS) joy else next.leftEye,
            rightEye = if (t < SPRINGS) MoEye(gaze = Offset(0f, -0.7f * crouch)) else if (t < LANDS) joy else next.rightEye,
            mouth = if (t < SPRINGS) MoMouth.Smile() else if (t < LANDS) MoMouth.Grin(open = 1f) else next.mouth,
            leftArm = arm(next.leftArm),
            rightArm = arm(next.rightArm),
            // From the landing on, while they are still up beside him: half way down they would go behind him first.
            armsInFront = t > LANDS && next.armsInFront,
            legs = next.legs.copy(left = mix(flying, next.legs.left, handedOver), right = mix(flying, next.legs.right, handedOver)),
            hips = next.hips * handedOver,
            offset = next.offset * handedOver - Offset(0f, HIGH * height),
            sway = mix(idle.sway, next.sway, handedOver),
            squash = mix(-0.13f * crouch + 0.07f * height * (1f - flight), next.squash, handedOver) - 0.1f * knees,
            tilt = next.tilt * handedOver,
            flare = mix(26f * height, next.flare, handedOver),
            facing = if (t < LANDS) facing else next.facing * handedOver,
            nod = 10f * crouch - 6f * height + next.nod * handedOver,
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) = with(then) { world(t - STANDS, v, picture) }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        if (t >= STANDS) with(then) { held(t - STANDS, v, rig) }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) = with(then) { foreground(t - STANDS, v, picture) }

    override val ownsTheFloor get() = then.ownsTheFloor
    override val sparkles get() = then.sparkles

    companion object {
        private const val SPRINGS = 0.36f

        /** When he has the floor back, and what he brings can land beside him. */
        const val LANDS = 1.26f
        private const val HANDS_OVER = 0.3f
        private const val STANDS = LANDS + HANDS_OVER
        private const val HIGH = 58f
        private val Gathering = MoArm(Offset(26f, 26f), bend = 0.3f)
        private val Raised = MoArm(Offset(34f, -62f), bend = 0.3f)
    }
}

/** A perfect week: seven little flames, one for each day, run a ring round him, behind him and before him, and he turns to see them all. */
internal object SevenDays : MoAct("reward_seven_days", MoOccasion.Proud, intensity = MoIntensity.Strong) {
    private const val DAYS = 7

    /** How long one of them takes for the whole way round him. */
    private const val LAP = 6.3f
    private const val RING = 122f

    /** How much higher on the picture the far side of their ring lies than the near one. */
    private const val DEEP = 40f
    private const val SMALL = 56f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        // He goes with them for a while and swings back for the next ones.
        val follows = wave(t, LAP / 2f)
        val conducts = wave(t, HOP) * 5f
        fun arm(side: Float) = MoArm(Offset(30f, -34f + side * conducts), bend = 0.35f)
        return moIdle(t, energy = 1.6f).copy(
            mouth = MoMouth.Grin(open = 0.8f + 0.2f * abs(wave(t, HOP * 2f))),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            facing = 26f * follows,
            hips = Offset(3f * follows, 0f),
            squash = 0.02f * wave(t, HOP),
            flare = 8f,
        ).eyes(MoEye(gaze = Offset(0.5f * follows, 0.45f)))
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = days(t) { it < 0f }

    override fun DrawScope.foreground(t: Float, v: MoVariant) = days(t) { it >= 0f }

    /** Those of the seven whose place, from -1 behind him to 1 before him, is [where] this layer shows them. The far ones come first. */
    private fun DrawScope.days(t: Float, where: (near: Float) -> Boolean) {
        (0 until DAYS).map { 360f * (it / DAYS.toFloat() + t / LAP) }.sortedBy { cos(radians(it)) }.forEach { round ->
            val near = cos(radians(round))
            if (!where(near)) return@forEach
            val hop = abs(sin(PI.toFloat() * (t / HOP + round / 360f * DAYS)))
            val base = Offset(CENTRE + RING * sin(radians(round)), FEET + 2f - DEEP * (1f - near) / 2f - 13f * hop)
            littleFlame(base, SMALL * (1f + 0.14f * near), MoFlameOuter, MoFlameBelly, t + round / 90f, facing = heading((round + 90f).mod(360f)))
        }
    }

    /** They run to the right before him with their faces to the viewer, and show their backs only on the far side. [round] is the way they go. */
    private fun heading(round: Float) = if (round < 180f) mix(10f, 65f, round / 180f) else mix(65f, 370f, round / 180f - 1f)

    private const val HOP = 0.45f

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** A streak lost: he looks up to his fire as it shrinks, then down at himself, where the cold comes in. Once he is cold he plays nothing. */
internal object BurningDown : MoAct("moment_burning_down", MoOccasion.Cold, intensity = MoIntensity.Strong) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val looksDown = ease((t - 0.5f) / 0.35f)
        return moIdle(t, energy = 0.6f).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 3f),
            mouth = MoMouth.Oh(size = 6f),
            facing = 14f * (1f - looksDown),
            nod = mix(-20f, 18f, looksDown),
            blinks = false,
        ).eyes(MoEye(iris = 0.6f, gaze = Offset(0f, mix(-0.8f, 0.7f, looksDown))))
    }

    override val sparkles get() = false
}
