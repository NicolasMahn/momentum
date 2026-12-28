package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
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
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drawWorldRestToken
import de.nicolasmahn.momentum.feature.mo.drawWorldToken
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.onHisToes
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.sparkle
import kotlin.math.PI
import kotlin.math.sin

/*
 * Mo with his tokens on an ordinary day: the passes and rest days he banks are things he owns and
 * is fond of. The tokens are the ones the streak dialog shows, drawn in his world's own colours.
 */

/** The colours a token can come in here: one face and its ledge per habit-like hue. */
private val TokenHues = listOf(
    MoPropGreen to MoPropGreenDark,
    MoPropYellow to MoPropYellowDark,
    MoPropTeal to MoPropTealDark,
    MoPropPurple to MoPropPurpleDark,
    MoPropBlue to MoPropBlueDark,
    MoPropPink to MoPropPinkDark,
)

/** Proud of his bank: he lifts the top token to admire it, then lays it back on the tower. */
private object TokenTower : MoAct("proud_token_tower", MoOccasion.Proud, intensity = MoIntensity.Mild) {
    private const val LOOP = 3.6f

    override val ownsTheFloor get() = true

    // He tips the top token up to admire its face, then lays it flat again.
    private fun lift(t: Float): Float {
        val phase = cycle(t, LOOP, offset = 0.35f)
        return ease(phase / 0.35f) * (1f - ease((phase - 0.48f) / 0.28f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val up = lift(t)
        val hand = Offset(TOWER_X - AT_THE_EDGE, towerTop(v) - 40f * up)
        // Once he has it up, a proud glance: is it not a fine one?
        val shows = ease((up - 0.8f) / 0.2f)
        val look = mix(Offset(0.6f, 0.35f - 0.3f * up), Offset.Zero, shows)
        // The token takes him up onto his toes with it.
        val stance = moIdle(t).copy(
            legs = onHisToes(up).copy(turned = 0.3f),
            hips = Offset(-3f * up, -8f * up),
            offset = Offset(-ASIDE, 0f),
            facing = mix(38f, 14f, shows),
            nod = 14f * (1f - up),
        )
        return stance.copy(
            leftEye = MoEye(gaze = look),
            rightEye = MoEye(gaze = look),
            mouth = MoMouth.Smile(width = 14f, depth = 10f + 4f * up),
            leftArm = MoArm.Hip,
            rightArm = MoArm(stance.reachTo(hand, 1f, MoBodies.of(body)), bend = 0.2f, hold = MoHold.Pinched),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        floorShadow(TOWER_X, 32f, MoPropShadow)
        repeat(chips(v)) { index ->
            val at = Offset(TOWER_X, FEET - 10f - index * CHIP_STEP)
            chip(at, index, v, lift = 0f)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        chip(rig.rightHand + Offset(AT_THE_EDGE, 0f), chips(v), v, lift(t))
        grip(rig, 1f)
    }

    private fun DrawScope.chip(at: Offset, index: Int, v: MoVariant, lift: Float) {
        val (face, ledge) = TokenHues[(index + v.pick(TokenHues.size, salt = 2)) % TokenHues.size]
        scale(1f, 0.3f + 0.7f * lift, at) {
            drawWorldToken(at, CHIP_WIDTH / 2f, face, ledge, MoPropWhite.copy(alpha = 0.45f))
        }
    }

    private fun chips(v: MoVariant) = 3 + v.pick(4, salt = 1)
    private fun towerTop(v: MoVariant) = FEET - 10f - chips(v) * CHIP_STEP

    private const val TOWER_X = 242f

    /** From his mitten to the middle of the token he has by its edge. */
    private const val AT_THE_EDGE = 24f

    /** He stands away from his tower, or he would have to lift the token with his shoulder. */
    private const val ASIDE = 18f

    private const val CHIP_STEP = 13f
    private const val CHIP_WIDTH = 60f
}

/** An ordinary moment: he breathes on one of his tokens, watches it gleam and turns round to show it to us. */
private object PolishingAToken : MoAct("idle_polishing_a_token", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val LOOP = 4.8f
    private const val HUFF = 1f

    /** When the breath has cleared off the token, and when he turns to us with it and back again. */
    private const val CLEAR = 1.6f
    private const val SHOWS = 2.3f
    private const val DONE = 4.2f

    private const val AT_THE_TOKEN = -42f
    private const val AT_US = -12f

    /** He stands aside, so the token has room before his mouth. */
    private const val ASIDE = 24f

    // It starts in the middle of a breath.
    private fun clock(t: Float) = cycle(t, LOOP, offset = 0.5f * HUFF / LOOP) * LOOP

    private fun huff(t: Float) = clock(t).let { if (it < HUFF) sin(it / HUFF * PI.toFloat()) else 0f }

    private fun showing(t: Float) = clock(t).let { ease((it - SHOWS) / 0.4f) - ease((it - DONE) / 0.45f) }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val huff = huff(t)
        val showing = showing(t)
        val frame = MoBodies.of(body)
        val stance = moIdle(t, energy = 0.8f).copy(
            // His feet stay as they are when he looks round.
            legs = MoLegs(turned = -0.35f),
            tilt = -2f - 3f * huff + 4f * showing,
            offset = Offset(ASIDE, 0f),
            facing = mix(AT_THE_TOKEN, AT_US, showing),
        )
        val atHisMouth = Offset(-9f, frame.mouth.y + 32f)
        val besideHisFace = Offset(-4f, frame.mouth.y - 8f)
        // A connoisseur's look at the token, wide for the breath and wide again for us.
        val knowing = 0.2f * (1f - huff) * (1f - showing)
        return stance.eyes(MoEye(gaze = Offset(-0.9f * (1f - showing), 0.1f), lidDrop = knowing)).copy(
            brows = if (showing > 0.3f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = when {
                huff > 0.2f -> MoMouth.Oh(size = 6f + 4f * huff)
                showing > 0.5f -> MoMouth.Smile(width = 17f, depth = 14f)
                else -> MoMouth.Smile(width = 12f, depth = 8f)
            },
            leftArm = MoArm(stance.reachTo(mix(atHisMouth, besideHisFace, showing), -1f, frame), bend = 0.3f, hold = MoHold.Pinched),
            rightArm = MoArm.Hip,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (face, ledge) = v.of(TokenHues, salt = 1)
        val token = rig.leftHand + Offset(-3f, -23f)
        drawWorldToken(token, 27f, face, ledge, MoPropWhite.copy(alpha = 0.45f))
        // Level, below his far eye.
        val lips = rig.mouth + Offset(0f, 5f)
        breath(lips, Offset(token.x, lips.y + 8f), t, huff(t))
        val c = clock(t)
        // The breath fogs the token, and as it clears the token catches the light.
        if (c < CLEAR) {
            val fog = ease(c / (0.5f * HUFF)) * (1f - ease((c - 0.5f * HUFF) / (CLEAR - 0.5f * HUFF)))
            oval(token + Offset(0f, 2f), 20f, 14f, MoPropWhite.copy(alpha = 0.45f * fog))
        } else {
            val gleam = sin((c - CLEAR) / (LOOP - CLEAR) * PI.toFloat())
            sparkle(token + Offset(-12f, -16f), 10f, gleam, MoPropWhite)
            sparkle(token + Offset(14f, 10f), 6f, gleam * 0.8f, MoPropWhite)
        }
        grip(rig, -1f)
    }
}

/** A day off: he leans on a rest token as big as a pillow and dozes in the sun. */
private object LeaningOnTheRestToken : MoAct("weekend_leaning_on_the_rest_token", MoOccasion.Weekend, intensity = MoIntensity.Mild) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val breath = pulse(t, v.between(3.6f, 4.8f))
        val stance = moIdle(t, energy = 0.5f).copy(tilt = 7f + 1.5f * breath, offset = Offset(-16f, 0f))
        return stance.copy(
            leftEye = MoEye(shape = MoEyeShape.Shut),
            rightEye = MoEye(shape = MoEyeShape.Shut),
            mouth = MoMouth.Smile(width = 12f, depth = 7f + 2f * breath),
            leftArm = MoArm(Offset(2f, 30f), bend = 0.2f),
            // Along the top of the token, clear of the moon: that is the face it is known by.
            rightArm = MoArm(stance.reachTo(TOKEN + Offset(13f, -46f), 1f, MoBodies.of(body)), bend = 0f, thumb = 0f),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        floorShadow(TOKEN.x, 42f, MoPropShadow)
        drawWorldRestToken(TOKEN, 44f)
    }

    override val sparkles get() = false
    override val ownsTheFloor get() = true

    // Behind his right side, so he visibly leans against it.
    private val TOKEN = Offset(228f, FEET - 50f)
}

internal val tokenActs: List<MoAct> = listOf(TokenTower, PolishingAToken, LeaningOnTheRestToken)
