package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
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
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

/*
 * Idle, part two: small company. A glance at you, a feather, a flower, a cat, a candle and a snail.
 * Each one runs on a fixed timeline inside its loop, cut into eased ramps so no part moves like a
 * machine and every loop has a stretch where nothing much happens.
 */

/** 0 before [from], 1 after [to], eased in between: one beat on an act's timeline. */
private fun ramp(at: Float, from: Float, to: Float): Float = ease((at - from) / (to - from))

/** He looks off one way, then slowly over to the other and right past you. Then his eyes come back: oh, hello, and a shy little wave. */
private object OhHello : MoAct("idle_oh_hello", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val WAG = 0.5f

    /** How far he turns to look about him, in degrees. */
    private const val ABOUT = 38f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        // The wave lasts a whole number of wags, so the hand is back in the middle when it stops.
        val hello = WAG * if (v.chance(40, salt = 3)) 4f else 3f
        val loop = hello + 5.4f
        // He starts a quarter of a wag in, with the hand at the far end of its swing.
        val at = cycle(t, loop, offset = WAG / 4f / loop) * loop
        val d = if (v.chance(50, salt = 2)) 1f else -1f

        val away = ramp(at, hello + 0.8f, hello + 1.6f)
        val across = ramp(at, hello + 2.6f, hello + 3.6f)
        // His eyes find you first, out of their corners, and the rest of him comes round after them.
        val spotted = ramp(at, loop - 1.25f, loop - 1.05f)
        val back = ramp(at, loop - 0.95f, loop - 0.45f)
        val drift = -away + 2f * across - back
        val noticed = 1f - ramp(at, hello, hello + 0.4f) + ramp(at, loop - 1.15f, loop - 0.95f)
        val grin = 1f - ramp(at, hello + 0.2f, hello + 0.6f) + ramp(at, loop - 0.35f, loop - 0.05f)
        val up = 1f - ramp(at, hello, hello + 0.8f) + ramp(at, loop - 0.5f, loop)
        val wag = if (at < hello) wave(at, WAG) else 0f

        val eye = MoEye(
            gaze = Offset(d * (-0.5f * away + across - spotted + 0.5f * back), -0.2f * away + 0.5f * across - 0.3f * spotted),
            scale = 1f + 0.05f * noticed,
        )
        val waving = swung(MoArm.Down, MoArm(Offset(40f + 12f * wag, -54f), bend = 0.5f), up)
        val leftWaves = v.chance(50, salt = 1)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (noticed > 0.02f) MoBrows(MoBrowKind.Raised, lift = 6f * noticed) else MoBrows(),
            mouth = when {
                grin > 0.05f -> MoMouth.Grin(open = 0.4f * grin, tongue = false)
                at > loop - 1.1f -> MoMouth.Oh(8f)
                else -> MoMouth.Smile(12f + 2f * (1f - away), 8f + 2f * (1f - away))
            },
            leftArm = if (leftWaves) waving else MoArm.Down,
            rightArm = if (leftWaves) MoArm.Down else waving,
            squash = idle.squash + if (v.chance(50, salt = 4)) 0.03f * up else 0f,
            // He only looks round, so his feet stay as they are.
            legs = MoLegs(turned = 0f),
            facing = ABOUT * d * drift,
            nod = -10f * away + 16f * across - 6f * back,
            tilt = 3f * d * drift,
        )
    }
}

/** A feather drifts down beside his face; he blows it back up again, and his eyes never leave it. */
private object FeatherKeepUp : MoAct("idle_feather_keep_up", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val FALL = 3f
    private const val PUFF = 0.6f

    /** When he has blown himself out: a little before the loop ends, so its seam carries no face. The feather sails on. */
    private const val SETTLED = FALL + PUFF * 0.7f

    /** He faces it all along, and its way lies far enough from his middle to clear his cheek. */
    private const val FACING = 40f
    private const val FEATHER_OUT = 136f

    /** How far from his middle his face is while he is turned. */
    private const val FACE_OUT = 66f

    // Half a loop in, so the first frame has the feather beside his eye, well into its fall.
    private fun at(t: Float) = cycle(t, FALL + PUFF, offset = 0.5f) * (FALL + PUFF)

    private fun twice(v: MoVariant) = v.chance(35, salt = 3)

    /** How far the puff has sent it back up, 0 to 1; two short puffs send it up in two halves. */
    private fun rise(at: Float, twice: Boolean): Float {
        val k = ((at - FALL) / PUFF).coerceIn(0f, 1f)
        return when {
            !twice -> ease(k)
            k < 0.5f -> 0.5f * ease(k * 2f)
            else -> 0.5f + 0.5f * ease(k * 2f - 1f)
        }
    }

    /** How far down it is, 0 at the top to 1 at his mouth. It lingers a little at both ends. */
    private fun fallen(at: Float, twice: Boolean): Float =
        if (at < FALL) 0.5f * (at / FALL) + 0.5f * ease(at / FALL) else 1f - rise(at, twice)

    private fun blow(at: Float, twice: Boolean): Float {
        val k = ((at - FALL) / (SETTLED - FALL)).coerceIn(0f, 1f)
        return abs(sin(k * PI.toFloat() * if (twice) 2f else 1f))
    }

    // It stays on the viewer's right, because his whistling mouth purses to that side.
    private fun feather(t: Float, v: MoVariant, body: MoBody): Offset {
        val at = at(t)
        val f = fallen(at, twice(v))
        val drift = if (at < FALL) v.between(5f, 9f, salt = 2) * sin(f * 6f * PI.toFloat()) else 0f
        return Offset(CENTRE + FEATHER_OUT + drift, mix(body.eyeY - 120f, body.mouth.y + 6f, f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val shape = MoBodies.of(body)
        val at = at(t)
        val toFeather = feather(t, v, shape) - Offset(CENTRE + FACE_OUT, shape.eyeY)
        val eye = MoEye(gaze = toFeather / max(toFeather.getDistance(), 1f))
        val breathIn = ramp(at, FALL - 0.3f, FALL) * (1f - ramp(at, FALL, FALL + 0.1f))
        val blow = blow(at, twice(v))
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            // His face lets go before the feather is back at the top, so nothing of it jumps at the
            // moment the loop comes round.
            brows = if (at > FALL - 0.3f && at < SETTLED) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = when {
                at > FALL - 0.3f && at < FALL -> MoMouth.Oh(5f)
                at >= FALL && at < SETTLED -> MoMouth.Whistle
                else -> MoMouth.Smile(12f, 8f)
            },
            leftArm = MoArm.Hip,
            squash = idle.squash + 0.04f * breathIn - 0.05f * blow,
            tilt = 1.5f * blow,
            offset = Offset(-14f, 0f),
            facing = FACING,
            nod = mix(-20f, 5f, fallen(at, twice(v))),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val at = at(t)
        val twice = twice(v)
        val feather = feather(t, v, rig.body)
        // From the ring of his whistling mouth, which purses to the right, to where the feather was caught.
        breath(rig.mouth + Offset(8f, 4f), Offset(CENTRE + FEATHER_OUT, rig.mouth.y - 4f), t, strength = blow(at, twice))
        // It rocks as it falls and spins once on the way up, which lands it back on the rocking angle.
        val turn = if (at < FALL) 25f * cos(fallen(at, twice) * 6f * PI.toFloat()) else 25f + 360f * rise(at, twice)
        withTransform({ rotate(turn, feather) }) {
            // Splits in the vane and a bare quill under it: with veins and a whole edge it is a leaf.
            val vane = Path().apply {
                moveTo(feather.x + 4f, feather.y - 31f)
                relativeCubicTo(-14f, 5f, -21f, 21f, -18f, 33f)
                relativeLineTo(8f, -4f)
                relativeLineTo(-5f, 12f)
                relativeQuadraticTo(3f, 8f, 10f, 9f)
                relativeQuadraticTo(8f, -1f, 12f, -9f)
                relativeLineTo(-8f, -2f)
                relativeLineTo(11f, -7f)
                relativeCubicTo(3f, -12f, 1f, -26f, -10f, -32f)
                close()
            }
            drawPath(vane, v.of(listOf(MoPropWhite, MoPropSky, MoPropPink, MoPropPurple), salt = 1))
            // The quill reaches no further than the vane turned sideways, so a spin stays in the box.
            curve(feather + Offset(2f, -20f), feather + Offset(-3f, 4f), feather + Offset(0f, 31f), MoPropSand, 3.5f)
        }
    }

    override val sparkles get() = false
}

/** A potted flower keeps its face turned to him, not the sky. He sways near and away with it, flattered, and looks whether we have seen it bow. */
private object FlowerThinksHeIsTheSun : MoAct("idle_flower_thinks_he_is_the_sun", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val SWAY = 4f

    /** How far he stands off the middle, so the flower has room before his face. */
    private const val ASIDE = 33f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun near(t: Float) = 0.5f - 0.5f * wave(t, SWAY)

    /** From 0, his face to the flower, to 1, to us: every other time it bows to him. */
    private fun flattered(t: Float) = track(cycle(t, 2f * SWAY) * 2f * SWAY, 2.9f to 0f, 3.4f to 1f, 4.5f to 1f, 5.1f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val w = wave(t, SWAY)
        val near = near(t)
        val flattered = flattered(t)
        val facing = s * mix(36f, 12f, flattered)
        val shape = MoBodies.of(body)
        // Lower than the kit's cheek, which would cover the eye he watches the flower with.
        val onHisCheek = shape.seen(Offset(CENTRE - s * 76f, shape.shoulderY - 4f), half = 12f, facing).at
        val cheek = MoArm(shape.reachTo(onHisCheek, -s, facing), bend = 0.5f)
        // His weight goes from one foot to the other, and the heel of the one without it comes up.
        fun foot(side: Float) = MoLeg(roll = -28f * max(side * s * w, 0f))
        val eye = MoEye(gaze = Offset(0.5f * s, 0.1f) * (1f - flattered))
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 3f + 3f * flattered, skew = max(5f * s, 0f)),
            mouth = MoMouth.Smile(12f + 5f * near, 8f + 6f * near),
            leftArm = if (s > 0f) cheek else MoArm.Down,
            rightArm = if (s > 0f) MoArm.Down else cheek,
            legs = MoLegs(foot(-1f), foot(1f), turned = s * 0.3f),
            hips = Offset(-s * 8f * w, 0f),
            offset = Offset(-s * ASIDE, 0f),
            facing = facing,
            tilt = -s * 3f * w,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(CENTRE + side(v) * 134f, 24f, MoPropShadow)

    // In front of him, so the head is not lost behind his shoulder when he leans in.
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val x = CENTRE + s * 134f
        val near = near(t)
        // The head follows him a beat late.
        val lag = near(t - 0.45f)
        val head = Offset(x - s * (8f + 10f * lag), FEET - 140f + 3f * lag)
        val (pot, potDark) = v.of(listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark), salt = 2)
        val petal = v.of(listOf(MoPropYellow, MoPropPink, MoPropSky, MoPropWhite), salt = 1)

        curve(Offset(x, FEET - 38f), Offset(x, FEET - 104f), head + Offset(0f, 6f), MoPropLeaf, 5f)
        oval(Offset(x + 11f, FEET - 60f), 12f, 6f, MoPropGreen)
        oval(Offset(x - 11f, FEET - 78f), 12f, 6f, MoPropGreen)
        chunk(Offset(x, FEET - 18f), 38f, 32f, pot, potDark, corner = 8f)
        block(Offset(x, FEET - 36f), 44f, 10f, pot, corner = 5f)

        if (v.chance(30, salt = 5)) {
            for (fan in listOf(-1f, 1f, 0f)) {
                withTransform({ rotate(fan * (16f + 16f * near), head + Offset(0f, 10f)) }) {
                    oval(head + Offset(0f, -4f), 9f, 16f, petal)
                }
            }
        } else {
            val petals = 6 + v.pick(3, salt = 4)
            for (index in 0 until petals) {
                val angle = index * 2f * PI.toFloat() / petals
                drawCircle(petal, 9.5f, head + Offset(cos(angle), sin(angle)) * (13f + 3f * near))
            }
            drawCircle(if (petal == MoPropYellow) MoPropBrown else MoPropYellow, 10f, head)
        }
    }

    override val ownsTheFloor get() = true
}

/** A cat has fallen asleep against his foot, the warmest spot around, and he hardly dares to move. When its ear flicks, he looks at us: not a sound. */
private object CatInHisWarmth : MoAct("idle_cat_in_his_warmth", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // The two periods share no beat with each other or with the arm, so the scene never quite repeats.
    private fun earPeriod(v: MoVariant) = if (v.chance(50, salt = 4)) 7.1f else 5.2f

    private fun tailPeriod(v: MoVariant) = if (v.chance(50, salt = 4)) 5.2f else 7.1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        // His far arm starts to move, thinks better of it, and is lowered twice as carefully.
        val at = cycle(t, 6f) * 6f
        val reach = ramp(at, 2f, 2.9f) * (1f - ramp(at, 3.6f, 5.2f))
        val far = mix(MoArm.Down, MoArm(Offset(30f, -8f), bend = 0.35f), reach * 0.8f)
        val near = MoArm(Offset(14f, 22f))
        // The ear flicks, he is sure he has woken it, and only his face moves.
        val alarm = track(cycle(t, earPeriod(v), offset = 0.9f) * earPeriod(v), 0.05f to 0f, 0.35f to 1f, 1.5f to 1f, 2f to 0f)
        val eye = MoEye(gaze = Offset(0.4f * s, 0.9f) * (1f - alarm), iris = 0.76f - 0.2f * alarm)
        val facing = s * mix(21f, 10f, alarm)
        val shape = MoBodies.of(body)
        val chin = if (body == MoBodyKind.Tall) 20f else 6f
        return moIdle(t, energy = 0.5f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (alarm > 0.05f) MoBrows(MoBrowKind.Worried, lift = 2f * alarm) else MoBrows(),
            mouth = MoMouth.Smile(12f - 4f * alarm, 9f - 5f * alarm),
            leftArm = (if (s > 0f) far else near).stayingPut(shape, side = -1f, facing),
            rightArm = (if (s > 0f) near else far).stayingPut(shape, side = 1f, facing),
            facing = facing,
            nod = chin * (1f - alarm),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(CENTRE + side(v) * 94f, 48f, MoPropShadow)

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val x = CENTRE + s * 92f
        // Each marking is a good step darker than its fur, or the tail is lost against the body.
        val (fur, mark) = v.of(
            listOf(MoPropGrey to MoPropGreyDark, MoPropOrange to MoPropWoodDark, MoPropCream to MoPropWood, MoPropWood to MoPropBrown),
            salt = 1,
        )
        val ry = 25f + 2.5f * pulse(t, 3.6f)
        oval(Offset(x, FEET + 1f - ry), 41f, ry, fur)
        if (v.chance(40, salt = 3)) oval(Offset(x + s * 10f, FEET + 10f - 2f * ry), 14f, 8f, MoPropWhite)

        // Its head is the end against his foot.
        val head = Offset(x - s * 26f, FEET - 21f)
        val flick = twitch(t, earPeriod(v), beat = 0.2f, offset = 0.9f)
        for (ear in listOf(-1f, 1f)) {
            val base = head + Offset(ear * 10.5f, -13f)
            // Only the ear away from him twitches.
            withTransform({ rotate(if (ear == s) ear * 16f * flick else 0f, base) }) {
                shape(fur, base.x - 6.5f to base.y, base.x + ear * 2.5f to base.y - 17f, base.x + 6.5f to base.y)
                shape(mark, base.x - 2f to base.y - 2f, base.x + ear * 2f to base.y - 10f, base.x + 2.5f to base.y - 2f)
            }
        }
        drawCircle(fur, 19.5f, head)
        for (eye in listOf(-1f, 1f)) {
            val centre = head + Offset(eye * 8.5f, -1f)
            curve(centre + Offset(-4.5f, -1.5f), centre + Offset(0f, 4.5f), centre + Offset(4.5f, -1.5f), MoPropInk, 3f)
        }
        drawCircle(MoPropPink, 2.6f, head + Offset(0f, 6.5f))

        // The tail leaves the back, swings clear of the silhouette, and comes round the front to the chin.
        val lift = 9f * twitch(t, tailPeriod(v), beat = 0.4f, offset = 0.5f)
        curve(Offset(x + s * 30f, FEET - 19f), Offset(x + s * 54f, FEET - 3f), Offset(x - s * 12f, FEET - 4f - lift), mark, 9f)
    }

    override val ownsTheFloor get() = true
}

/** A birthday candle stands beside him. He bends and waves at its tiny flame, it wiggles back, and he turns to us: it said hello! */
private object LittleCousin : MoAct("idle_little_cousin", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val LOOP = 5.6f
    private const val WAG = 0.4f
    private const val HELLO = 1.6f

    /** How far he stands off the middle, so the candle has room before his face. */
    private const val ASIDE = 24f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    // A little way in, so the first frame catches him bent over with his hand at the top of a wag.
    private fun at(t: Float) = cycle(t, LOOP, offset = 1.25f * WAG / LOOP) * LOOP

    private fun reply(at: Float) = ramp(at, HELLO, HELLO + 0.4f) * (1f - ramp(at, 3f, 3.4f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val at = at(t)
        val bent = 1f - ramp(at, 3.7f, 4.4f) + ramp(at, 5f, LOOP)
        val wag = if (at < HELLO) wave(at, WAG) else 0f
        // The hand waves at a fixed height above the floor rather than at a fixed reach from a
        // shoulder the low body carries lower, and his lean swings it a good step further down and
        // out: with the tallest candle lit up to reply, the mitten still clears its tip by a hand's
        // width on either body, so it never looks dipped in the flame.
        val waving = MoArm(Offset(30f, FEET - 166f - MoBodies.of(body).shoulderY + 6f * wag), bend = 0.1f)
        val telling = track(at, 2.15f to 0f, 2.5f to 1f, 3.3f to 1f, 3.7f to 0f)
        val facing = s * mix(38f, 14f, telling)
        val shape = MoBodies.of(body)
        val near = swung(MoArm.Down, waving, bent).stayingPut(shape, s, facing)
        // The other one hangs back a little as he bends, for balance.
        val far = MoArm(mix(MoArm.Down.reach, Offset(12f, 31f), bent), bend = 0.2f).stayingPut(shape, -s, facing)
        val delighted = at > HELLO + 0.15f && at < 3.4f
        val eye = MoEye(
            shape = if (delighted) MoEyeShape.Happy else MoEyeShape.Round,
            gaze = mix(Offset(0.4f * s, 0.7f), Offset(0.5f * s, 0.9f), bent),
        )
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = when {
                at < HELLO -> MoMouth.Grin(open = 0.35f, tongue = false)
                // The smile rides the same lean the rest of him does, rather than shrinking in one frame.
                telling > 0.3f -> MoMouth.Grin(open = 0.6f * telling)
                at < 5.3f -> MoMouth.Smile(12f + 4f * bent, 8f + 5f * bent)
                else -> MoMouth.Grin(open = 0.35f * ramp(at, 5.3f, LOOP), tongue = false)
            },
            leftArm = if (s > 0f) far else near,
            rightArm = if (s > 0f) near else far,
            legs = MoLegs(turned = s * 0.3f),
            offset = Offset(-s * ASIDE, 0f),
            facing = facing,
            nod = (if (body == MoBodyKind.Tall) 12f else 4f) * (1f - telling),
            tilt = s * mix(1.5f, 7f, bent),
            // His hips go back as he bends, or he hides the flame of a candle that stands close to him.
            hips = Offset(-s * 7f * bent, 0f),
            blinks = !delighted,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val at = at(t)
        val (wax, stripe) = v.of(listOf(MoPropPink to MoPropWhite, MoPropSky to MoPropYellow, MoPropMint to MoPropRed), salt = 1)
        if (v.chance(30, salt = 4)) {
            val x = CENTRE + s * 134f
            // No wider than the holder, which is as far out as the visible box reaches.
            floorShadow(x, 24f, MoPropShadow)
            chunk(Offset(x, FEET - 8f), 46f, 10f, MoPropGold, MoPropGoldDark, corner = 5f)
            // Both stand clear of his silhouette, or a little orange flame on his orange belly is no
            // flame at all. The tall one, out under his hand, wears the colours the other way round
            // and answers late.
            candle(x - s * 11f, 48f, wax, stripe, s, reply(at), t)
            candle(x + s * 11f, 64f, stripe, wax, s, reply(at - 0.4f), t + 0.5f)
        } else {
            val x = CENTRE + s * 136f
            floorShadow(x, 22f, MoPropShadow)
            chunk(Offset(x, FEET - 8f), 32f, 10f, MoPropGold, MoPropGoldDark, corner = 5f)
            candle(x, if (v.chance(50, salt = 2)) 50f else 66f, wax, stripe, s, reply(at), t)
        }
    }

    private fun DrawScope.candle(x: Float, height: Float, wax: Color, stripe: Color, s: Float, reply: Float, t: Float) {
        val top = FEET - 15f - height
        block(Offset(x, top + height / 2f), 18f, height, wax, corner = 6f)
        for (index in 1..3) block(Offset(x, top + height * index / 4f), 18f, 5f, stripe, corner = 0f)
        val wick = Offset(x, top - 6f)
        limb(Offset(x, top), wick, MoPropInk, 2.5f)
        // It leans his way and wiggles while it answers, and otherwise only flickers.
        val lean = -s * 26f * reply + 12f * wave(t, 0.3f) * reply + 3f * wave(t, 1.1f)
        withTransform({ rotate(lean, wick) }) {
            flameTongue(wick + Offset(0f, 3f), 8f + 3f * reply, MoFlameMiddle, MoFlameBelly)
        }
    }

    override val ownsTheFloor get() = true
}

/** A snail crosses the floor in front of him. He bends his face down to it and politely lifts each foot to let it under, and then he looks up at us. */
private object SnailCrossing : MoAct("idle_snail_crossing", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    private const val SIZE = 1.3f

    // High enough that there is daylight between the sole and the shell: with none, he treads on it.
    private const val LIFT = 34f
    private const val ASIDE = 32f

    // His base would hide a foot raised that far. So it also swings out beside him, he rises a little
    // on the leg he stands on, and he leans over that leg, which takes his base up with the foot.
    private const val STRETCH = 6f
    private const val LEAN = 6f

    /** How far past the middle of his feet his weight goes, onto the one that stays down. */
    private const val WEIGHT = 9f

    // His feet are 62 apart, which is what times one foot against the other.
    private const val STRIDE = 62f

    // It crawls in from one edge of the view and out at the other, turning round out of sight. The
    // little one follows far enough behind that both feet are back where they belong before it arrives.
    private const val IN = CENTRE - 160f
    private const val SEEN = 320f
    private const val BEHIND = 230f

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun hasFollower(v: MoVariant) = v.chance(20, salt = 5)

    /**
     * Where a snail is, worked out as if it came from the left. The first frame is the widget's still,
     * so it has the leader already under him, past the foot he set aside and towards the one he holds
     * up: a snail just short of a rising foot looks as if it is about to be stepped on.
     */
    private fun fromLeft(t: Float, v: MoVariant, behind: Float): Float {
        val way = SEEN + if (hasFollower(v)) BEHIND else 0f
        val period = way * v.between(16f, 22f, salt = 4) / 270f
        return IN + way * cycle(t, period, offset = (CENTRE - IN) / way) - behind
    }

    /** How far he turns his face along with it: no further, for each foot has to go out sideways to let it pass. */
    private const val ALONG = 20f

    /** He looks up from the floor once the snail is well past his feet. */
    private fun attention(x: Float) = ramp(x, -20f, 10f) * (1f - ramp(x, 212f, 242f))

    // The snail is longer than the gap between his feet, so he can never have both up at once: the
    // first foot goes up before the feelers reach it and comes down out to the side the moment the
    // tail is out from under it, and only then does the second go up, in time for the feelers, to
    // stay up until the whole snail is past. near is the snail's centre past the foot in question.
    private fun firstUp(near: Float) = ramp(near, -84f, -68f) * (1f - ramp(near, -3f, 8f))

    private fun secondUp(near: Float) = ramp(near, -55f, -43f) * (1f - ramp(near, 46f, 58f))

    /** His weight is off a foot a moment before it leaves the floor, and back on it as it lands. */
    private fun onSecond(near: Float) = ramp(near, -94f, -74f) * (1f - ramp(near, -6f, 10f))

    private fun onFirst(near: Float) = ramp(near, -64f, -46f) * (1f - ramp(near, 48f, 66f))

    /** Once the first foot has come down beside him, the middle of his stance is halfway out to it. */
    private fun wide(near: Float) = ramp(near, -6f, 10f) * (1f - ramp(near, 118f, 138f))

    /** The first foot stays out where it landed until the second is down again, then steps back home. */
    private fun firstOut(near: Float) = ramp(near, -84f, -68f) * (1f - ramp(near, 120f, 136f))

    private fun stepHome(near: Float) = sin(((near - 120f) / 16f).coerceIn(0f, 1f) * PI.toFloat())

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val direction = direction(v)
        val snails = if (hasFollower(v)) listOf(0f, BEHIND) else listOf(0f)
        // Worked out as if it came from the left; the feet swap over when it comes from the right.
        val firstFoot = CENTRE - STRIDE / 2f
        var first = MoLeg()
        var second = MoLeg()
        var firstRaised = 0f
        var secondRaised = 0f
        var weight = 0f
        var look = 0f
        var along = 0f
        var seen = 0f
        for (behind in snails) {
            val x = fromLeft(t, v, behind)
            val near = x - firstFoot
            val one = firstUp(near)
            val two = secondUp(near - STRIDE)
            first = MoLeg(
                lift = max(first.lift, LIFT * one + 7f * stepHome(near)),
                swing = max(first.swing, ASIDE * firstOut(near)),
            )
            // The second comes straight back down where it stood, so its swing follows its lift. He has
            // his middle halfway out to the first by then, which leaves it only half as far to swing.
            second = MoLeg(lift = max(second.lift, LIFT * two), swing = max(second.swing, ASIDE / 2f * two))
            firstRaised = max(firstRaised, one)
            secondRaised = max(secondRaised, two)
            weight += WEIGHT * (onSecond(near) - onFirst(near - STRIDE)) - ASIDE / 2f * wide(near)
            look += direction * ((x - CENTRE) / 150f).coerceIn(-1f, 1f) * attention(x)
            along += direction * ((x - CENTRE) / 75f).coerceIn(-1f, 1f) * attention(x)
            seen += attention(x)
        }
        val up = max(firstRaised, secondRaised)
        // Only the arm over the foot in the air goes out, which reads as care and not as a windmill.
        val leftUp = if (direction > 0f) firstRaised else secondRaised
        val rightUp = if (direction > 0f) secondRaised else firstRaised
        val balance = MoArm(Offset(34f, 6f), bend = 0.2f)
        // Between two snails he looks at us, rather pleased with his manners.
        val watching = seen.coerceAtMost(1f)
        val eye = MoEye(gaze = Offset(0.7f * look, 0.95f * watching))
        val facing = ALONG * along
        val shape = MoBodies.of(body)
        return moIdle(t, energy = 0.7f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (up > 0.1f) MoBrows(MoBrowKind.Raised, lift = 3f * up) else MoBrows(),
            mouth = MoMouth.Smile(15f - 3f * watching, 12f - 4f * watching),
            // He turns so little that neither comes before him.
            leftArm = mix(MoArm.Down, balance, leftUp).stayingPut(shape, side = -1f, facing).copy(inFront = false),
            rightArm = mix(MoArm.Down, balance, rightUp).stayingPut(shape, side = 1f, facing).copy(inFront = false),
            facing = facing,
            nod = (if (body == MoBodyKind.Tall) 20f else 6f) * watching,
            legs = if (direction > 0f) MoLegs(first, second) else MoLegs(second, first),
            hips = Offset(direction * weight, -STRETCH * up),
            tilt = direction * LEAN * (firstRaised - secondRaised),
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) =
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            val direction = direction(v)
            for ((behind, size) in if (hasFollower(v)) listOf(BEHIND to 0.6f * SIZE, 0f to SIZE) else listOf(0f to SIZE)) {
                val fromLeft = fromLeft(t, v, behind)
                // Keep the crawl under his feet in step with his pose. Only the approach and departure
                // lengthen when a smaller body leaves more floor on either side.
                val distance = fromLeft - CENTRE
                val outer = ((abs(distance) - 90f) / 70f).coerceAtLeast(0f)
                val extension = outer * outer * (picture.width / 2f + 50f - 160f)
                val x = CENTRE + direction * (distance + sign(distance) * extension)
                snail(x, direction, size, t + behind, v)
            }
        }

    private fun DrawScope.snail(x: Float, direction: Float, size: Float, t: Float, v: MoVariant) {
        val (shell, shellDark) = v.of(
            listOf(MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropGold to MoPropGoldDark),
            salt = 1,
        )
        val skin = MoPropSand
        // The head reaches out and the rest bunches up behind it.
        val stretch = 8f * pulse(t, 1.4f)
        val tail = x - direction * 13f * size
        val head = x + direction * (13f + stretch) * size
        // The trail is the one part that may still be behind the edge while the snail is in sight.
        val trailEnd = tail - direction * 22f * size
        limb(Offset(tail - direction * 3f, FEET - 1f), Offset(trailEnd, FEET - 1f), MoPropWhite.copy(alpha = 0.25f), 2f)
        for (stalk in 0..1) {
            val from = Offset(head - direction * (2f + stalk * 5f) * size, FEET - 6f * size)
            val to = from + Offset(direction * (2f + 3f * wave(t + stalk * 0.4f, 1.9f)) * size, -10f * size)
            limb(from, to, skin, 2.5f * size)
            drawCircle(skin, 2.5f * size, to)
        }
        block(Offset((tail + head) / 2f, FEET - 4f * size), (26f + stretch) * size, 8f * size, skin, corner = 4f * size)
        val centre = Offset(x - direction * 4f * size, FEET - 13f * size)
        drawCircle(shell, 9f * size, centre)
        if (v.chance(50, salt = 2)) {
            drawCircle(shellDark, 5f * size, centre)
            drawCircle(shell, 2f * size, centre)
        } else {
            for (stripe in listOf(-1f, 1f)) {
                val at = centre + Offset(stripe * 3.5f * size, 0f)
                curve(at + Offset(0f, -7f * size), at + Offset(stripe * 3f * size, 0f), at + Offset(0f, 7f * size), shellDark, 2.5f * size)
            }
        }
    }

    override val ownsTheFloor get() = true
}

internal val idleActs2: List<MoAct> = listOf(
    OhHello,
    FeatherKeepUp,
    FlowerThinksHeIsTheSun,
    CatInHisWarmth,
    LittleCousin,
    SnailCrossing,
)
