package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoSmoke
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
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.balancing
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cobweb
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Hungry, first part: A task with the food motif is still open. He is never starving, only theatrically peckish, and
 * every joke ends on an empty plate.
 */

/** The middle of his belly, below his mouth, on whichever body he has. */
private val MoRig.belly: Offset get() = Offset(mouth.x + 2f, (mouth.y + body.bottom) / 2f + 7f)

/**
 * His belly rumbling: rings of sound that run outward from the middle of it. They lie on his belly,
 * in ink, because marks beside him are read as shivering or as a noise from somewhere else.
 */
internal fun DrawScope.bellyRumble(rig: MoRig, t: Float, strength: Float) {
    for (ring in 0..2) {
        val run = cycle(t, 0.75f, offset = 0.12f + ring / 3f)
        soundArcs(rig.belly, 13f + 40f * run, rig.palette.ink.copy(alpha = strength * min(1f, 3f * (1f - run))))
    }
}

/** A pair of arcs to either side of [centre], as a sound is drawn. They are flatter than round, for a low belly. */
private fun DrawScope.soundArcs(centre: Offset, radius: Float, colour: Color) {
    val size = Size(2f * radius, 1.5f * radius)
    for (start in floatArrayOf(-38f, 142f)) {
        drawArc(colour, start, 76f, useCenter = false, centre - Offset(size.width, size.height) / 2f, size, style = Stroke(5f, cap = StrokeCap.Round))
    }
}

/** A bowl standing on the floor at [foot], wide at the rim and narrow at the base, with [filling] level in it. */
internal fun DrawScope.standingBowl(foot: Offset, face: Color, ledge: Color, filling: Color) {
    floorShadow(foot.x, 38f, MoPropShadow)
    block(foot + Offset(0f, -4f), 42f, 8f, ledge, corner = 3f)
    shape(face, foot.x - 33f to foot.y - 28f, foot.x + 33f to foot.y - 28f, foot.x + 20f to foot.y - 8f, foot.x - 20f to foot.y - 8f)
    oval(foot + Offset(0f, -30f), 37f, 10f, face)
    oval(foot + Offset(0f, -30f), 31f, 6.5f, filling)
}

/** His belly growls loudly enough to startle him, so he clamps both mittens over it and checks who heard. */
private object GrowlEveryoneHeard : MoAct("hungry_growl_everyone_heard", MoOccasion.Hungry) {
    private const val PERIOD = 4.8f

    // Full at the wrap from both sides: the growl that opens the loop is the one that built up at its end.
    private fun growl(g: Float) = max(1f - ease(g / 0.2f), ease((g - 0.85f) / 0.15f))

    private fun clamp(g: Float) = ease((g - 0.2f) / 0.08f) * (1f - ease((g - 0.67f) / 0.12f))

    /** Where he looks for whoever heard it: at one side, at the other, and then he has found us. */
    private fun dart(g: Float) = track(g, 0.22f to 0f, 0.28f to 1f, 0.35f to 1f, 0.42f to -1f, 0.49f to -1f, 0.55f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = cycle(t, PERIOD)
        val growl = growl(g)
        val clamp = clamp(g)
        val first = if (v.chance(50, salt = 2)) 1f else -1f
        val dart = first * dart(g)
        val facing = 20f * dart
        val caught = g > 0.52f && clamp > 0.3f
        val eye = MoEye(iris = 0.76f - 0.26f * max(growl, clamp), gaze = Offset(0.7f * dart, 0.9f * growl))
        val hug = MoArm(Offset(-58f, 30f), bend = -0.5f)
        // Thrown up while it growls: the belly is bare, and the noise at his flanks is not a waving hand.
        val arm = mix(mix(MoArm.Down, MoArm(Offset(36f, -44f), bend = 0.6f), growl), hug, clamp)
        val figure = MoBodies.of(body)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f * growl),
            mouth = when {
                growl > 0.5f -> MoMouth.Oh(7f)
                caught -> MoMouth.Smile(width = 11f, depth = 5f)
                clamp > 0.3f || growl > 0.1f -> MoMouth.Wavy
                else -> MoMouth.Flat(10f)
            },
            leftArm = arm.stayingPut(figure, -1f, facing),
            rightArm = arm.stayingPut(figure, 1f, facing),
            armsInFront = true,
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 5f else 9f) * growl,
            shake = wave(t, 0.07f) * 2.2f * growl,
            squash = 0.03f * growl,
            blinks = growl < 0.5f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val g = cycle(t, PERIOD)
        val clamp = clamp(g)
        bellyRumble(rig, t, growl(g))
        // Loud enough to be heard past his own flanks.
        for (ring in 0..1) {
            val run = cycle(t, 0.75f, offset = 0.12f + ring / 2f)
            for (side in floatArrayOf(-1f, 1f)) {
                val at = rig.belly + Offset(side * (104f + 24f * run), 0f)
                val reach = 14f + 6f * run
                curve(at - Offset(0f, reach), at + Offset(side * reach, 0f), at + Offset(0f, reach), MoPropCream.copy(alpha = growl(g) * min(1f, 3f * (1f - run))), 5f)
            }
        }
        val sweatSide = if (v.chance(50, salt = 3)) 1f else -1f
        // It breaks out once he sees that we have heard.
        val slide = ((g - 0.5f) / 0.27f).coerceIn(0f, 1f)
        val temple = rig.seen(Offset(CENTRE + sweatSide * 80f, rig.body.eyeY - 40f + 34f * slide)).at
        drop(temple, 7f, MoPropWater.copy(alpha = clamp * ease(6f * slide) * (1f - slide * slide)))
    }
}

/** He is a flame, so he is his own stove: he fries over the tip of his head, flips it, watches it fall, and is pleased with himself. */
private object OwnStove : MoAct("hungry_own_stove", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val PERIOD = 5f

    /** When he shakes the pan, when he flips what is in it, and when that has landed again. */
    private const val SHAKES = 0.4f
    private const val FLIPS = 0.68f
    private const val LANDS = 0.92f

    private val reach = Offset(30f, -62f)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun shakeX(g: Float) = if (g in SHAKES..FLIPS) sin((g - SHAKES) / (FLIPS - SHAKES) * 4f * PI.toFloat()) * 5f else 0f

    private fun flip(g: Float) = ((g - FLIPS) / (LANDS - FLIPS)).coerceIn(0f, 1f)

    private fun flight(g: Float) = sin(flip(g) * PI.toFloat())

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = cycle(t, PERIOD)
        val side = side(v)
        val up = flight(g)
        val dip = if (g > LANDS) sin((g - LANDS) / (1f - LANDS) * PI.toFloat()) * 4f else 0f
        // From 0, his face up to the pan, to 1, his face to us: did you see that?
        val pleased = track(g, 0.07f to 0f, 0.13f to 1f, 0.29f to 1f, 0.36f to 0f)
        val toss = 6f * sin(min(flip(g) * 4f, 1f) * PI.toFloat())
        val holding = MoArm(reach + Offset(side * shakeX(g), dip - toss), bend = 0.3f)
        val eye = MoEye(gaze = mix(Offset(0.1f, -0.9f), Offset.Zero, pleased), scale = 1f + 0.05f * ease(up * 3f))
        return moIdle(t, energy = 0.4f).copy(
            // A quiet flame, so his tip stays under the pan.
            temper = MoTempers.Calm.balancing().copy(lick = 0.7f),
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 5f * up),
            mouth = when {
                up > 0.12f -> MoMouth.Oh(6f)
                pleased > 0.5f -> MoMouth.Grin(open = 0.5f)
                else -> MoMouth.TongueOut
            },
            nod = -21f * (1f - pleased),
            leftArm = if (side < 0f) holding else MoArm.Hip,
            rightArm = if (side > 0f) holding else MoArm.Hip,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val g = cycle(t, PERIOD)
        val side = side(v)
        val hand = rig.hand(side)
        // It rests on his tip, which leaves no mark on it, and moves only as his hand does.
        val resting = Offset(CENTRE + side * (rig.body.shoulderHalf + reach.x), rig.body.shoulderY + reach.y)
        val pan = rig.tip - Offset(0f, 22f) + (hand - resting)
        val (face, ledge) = v.of(
            listOf(MoPropSteel to MoPropGreyDark, MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark),
            salt = 2,
        )

        val rim = pan + Offset(side * 34f, 3f)
        limb(hand, rim, MoPropGreyDark, 7f)
        limb(hand, mix(hand, rim, 0.3f), MoPropWoodDark, 11f)
        shape(ledge, pan.x - 34f to pan.y + 3f, pan.x + 34f to pan.y + 3f, pan.x + 26f to pan.y + 13f, pan.x - 26f to pan.y + 13f)
        oval(pan, 38f, 9.5f, face)
        oval(pan, 31f, 6.5f, MoPropCharcoal)
        grip(rig, side)

        val up = flight(g)
        steam(pan + Offset(0f, -10f), t, strength = 1f - ease(up * 3f), height = 38f)
        val at = pan + Offset(shakeX(g) * 0.6f, -4f - 46f * up)
        // It turns over once on the way.
        withTransform({ rotate(side * 360f * ease(flip(g)), at) }) {
            if (v.chance(50, salt = 3)) {
                oval(at + Offset(0f, 3f), 24f, 7f, MoPropSand)
                oval(at, 24f, 7f, MoPropWood)
            } else {
                oval(at + Offset(0f, 3f), 22f, 7f, MoPropGreenDark)
                oval(at, 22f, 7f, MoPropGreen)
                oval(at, 17f, 4.8f, MoPropMint)
            }
        }
    }
}

/** He lifts the serving dome, finds the plate bare, puts it back, and then checks again just in case. */
private object UnderTheCloche : MoAct("hungry_under_the_cloche", MoOccasion.Hungry) {
    private const val PERIOD = 5.2f
    private const val APART = 24f
    private const val PLATE = FEET - 66f

    /** How far he turns to what is under the dome, and what is left of it when he pouts at us. */
    private const val AT_THE_PLATE = 32f
    private const val AT_US = 12f

    // His fist is round the neck of the knob and the dome hangs under it: this far from his hand down to the dome's rim.
    private const val RIM = 55f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun standX(v: MoVariant) = CENTRE + side(v) * 124f

    private fun lift(g: Float) = 1f - ease((g - 0.25f) / 0.15f) + ease((g - 0.75f) / 0.15f)

    private fun look(g: Float) = ease((g - 0.38f) / 0.06f) * (1f - ease((g - 0.66f) / 0.09f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = cycle(t, PERIOD)
        val side = side(v)
        val b = MoBodies.of(body)
        val lift = lift(g)
        val look = look(g)
        val dare = v.between(0.7f, 1f, salt = 4)
        // Hope is up on both sides of the wrap and falls as he takes in the bare plate.
        val hope = max(ease((g - 0.72f) / 0.06f), 1f - ease((g - 0.04f) / 0.14f))
        val find = max(ease((g - 0.93f) / 0.05f), 1f - ease((g - 0.08f) / 0.1f))
        val eye = MoEye(
            gaze = mix(Offset(side * 0.6f, 0.5f), Offset.Zero, look),
            iris = 0.76f - 0.26f * find,
            scale = 1f + 0.08f * hope,
        )
        val tap = MoLeg(roll = 18f * twitch(t, 0.45f, beat = 0.2f) * look)
        val pose = moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                look > 0.5f -> MoBrows()
                hope > 0.5f -> MoBrows(MoBrowKind.Raised, lift = 6f * hope)
                else -> MoBrows(MoBrowKind.Worried)
            },
            mouth = when {
                look > 0.5f -> MoMouth.Pout
                hope > 0.5f -> MoMouth.Oh(6f)
                else -> MoMouth.Flat(11f)
            },
            facing = side * mix(AT_THE_PLATE, AT_US, look),
            nod = (if (body == MoBodyKind.Low) 5f else 10f) * (1f - look),
            legs = if (side > 0f) MoLegs(left = tap, turned = side * 0.35f) else MoLegs(right = tap, turned = side * 0.35f),
            offset = Offset(-side * APART, 0f),
        )
        // Measured from the stand, so the mitten is on the knob on either body.
        val knob = Offset(standX(v), PLATE - RIM - 34f * lift * dare)
        val lifting = MoArm(pose.reachTo(knob, side, b), bend = -0.3f)
        return if (side < 0f) pose.copy(leftArm = lifting) else pose.copy(rightArm = lifting)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val x = standX(v)
        floorShadow(x, 34f, MoPropShadow)
        chunk(Offset(x, FEET - 27f), 30f, 50f, MoPropWood, MoPropWoodDark)
        chunk(Offset(x, FEET - 58f), 68f, 12f, MoPropWood, MoPropWoodDark)
        oval(Offset(x, PLATE + 2f), 33f, 7f, MoPropGrey)
        oval(Offset(x, PLATE), 33f, 7f, MoPropWhite)
        oval(Offset(x, PLATE), 22f, 4f, MoPropSilver)
        sparkle(Offset(x - 25f, PLATE - 4f), 6f, 1f, MoPropWhite)
        when (v.pick(4, salt = 3)) {
            1 -> drawCircle(MoPropSand, 3f, Offset(x + 4f, PLATE - 2f))
            2 -> drawCircle(MoPropGreen, 4f, Offset(x - 3f, PLATE - 3f))
            3 -> withTransform({
                translate(x + 32f, PLATE + 17f)
                // It stretches with the lid, and sinks again far enough to go under it.
                scale(1.2f, mix(0.9f, 1.2f, lift(cycle(t, PERIOD))), Offset.Zero)
            }) { cobweb() }
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val hand = rig.hand(side)
        val rim = hand + Offset(0f, RIM)
        val (face, ledge) = v.of(listOf(MoPropSilver to MoPropSteel, MoPropGold to MoPropGoldDark), salt = 2)
        val dome = Path().apply {
            arcTo(Rect(rim, 31f), 180f, 180f, forceMoveTo = true)
            close()
        }
        limb(hand - Offset(0f, 17f), rim - Offset(0f, 30f), ledge, 8f)
        drawCircle(face, 8f, hand - Offset(0f, 19f))
        drawPath(dome, face)
        block(rim + Offset(0f, 2f), 66f, 6f, ledge, corner = 3f)
        curve(rim + Offset(-23f, -9f), rim + Offset(-21f, -22f), rim + Offset(-10f, -27f), MoPropWhite, 4f)
        grip(rig, side)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        if (!v.chance(15, salt = 5)) return
        // All that was under there: a moth, let out with every lift and gone before the wrap.
        val away = ((cycle(t, PERIOD) - 0.78f) / 0.2f).coerceIn(0f, 1f)
        val alpha = sin(away * PI.toFloat())
        val at = Offset(standX(v) + sin(away * 9f) * 14f, PLATE - 8f - away * 210f)
        val flap = abs(wave(t, 0.09f))
        oval(at + Offset(-6f, -2f - flap * 4f), 7f, 5f, MoPropGrey.copy(alpha = 0.9f * alpha))
        oval(at + Offset(6f, -2f - flap * 4f), 7f, 5f, MoPropGrey.copy(alpha = 0.9f * alpha))
        oval(at, 3f, 5.5f, MoSmoke.copy(alpha = alpha))
    }

    override val ownsTheFloor get() = true
}

/** He waits at a laid table, thumping fork and spoon in turn like a child who was promised dinner. */
private object TableDrumroll : MoAct("hungry_table_drumroll", MoOccasion.Hungry) {
    private const val PERIOD = 2.6f
    private const val BEAT = 0.18f

    // Where the butts of the cutlery land: the top face of the table.
    private const val TABLE_TOP = FEET - 35f

    private fun beats(t: Float, v: MoVariant, left: Boolean): Float {
        val phases = when {
            v.chance(50, salt = 5) -> if (left) listOf(0f, 0.4f) else listOf(0.2f, 0.6f)
            else -> if (left) listOf(0f, 0.5f) else listOf(0.25f)
        }
        return phases.maxOf { twitch(t, PERIOD, BEAT, offset = -it) }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = cycle(t, PERIOD)
        val left = beats(t, v, left = true)
        val right = beats(t, v, left = false)
        val thump = max(left, right)
        val glance = (if (v.chance(50, salt = 6)) 1f else -1f) * ease((g - 0.78f) / 0.06f) * (1f - ease((g - 0.93f) / 0.06f))
        val eye = MoEye(gaze = Offset(glance * 0.85f, -0.5f + 0.3f * abs(glance)), scale = 1.05f)
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 4f + 3f * thump),
            mouth = if (thump > 0.3f) MoMouth.Oh(4f + 3f * thump) else MoMouth.Smile(13f, 10f),
            leftArm = MoArm(Offset(30f, 4f + 16f * left), bend = 0.2f),
            rightArm = MoArm(Offset(30f, 4f + 16f * right), bend = 0.2f),
            hips = Offset(0f, 3f * thump),
            squash = idle.squash - 0.02f * thump,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(CENTRE, 124f, MoPropShadow)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropSilver, MoPropGold, MoPropWood), salt = 7)
        val forkSide = if (v.chance(50, salt = 1)) 1f else -1f
        // Long enough below the fist to meet the table when the arm is all the way down, on either body.
        val butt = TABLE_TOP - (rig.body.shoulderY + 20f)
        for (side in floatArrayOf(-1f, 1f)) {
            val hand = rig.hand(side)
            limb(hand + Offset(0f, butt), hand + Offset(0f, -44f), colour, 7f)
            if (side == forkSide) {
                block(hand + Offset(0f, -50f), 18f, 12f, colour, corner = 3f)
                for (prong in -1..1) limb(hand + Offset(prong * 7f, -54f), hand + Offset(prong * 7f, -70f), colour, 4f)
            } else {
                oval(hand + Offset(0f, -56f), 10f, 14f, colour)
                oval(hand + Offset(-3f, -60f), 3f, 5f, MoPropWhite.copy(alpha = 0.7f))
            }
            grip(rig, side)
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val (top, ledge) = v.of(
            listOf(MoPropWood to MoPropWoodDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropBlue to MoPropBlueDark),
            salt = 2,
        )
        val rim = v.of(listOf(MoPropSky, MoPropRed, MoPropGold, MoPropGreen), salt = 3)
        val hop = 2f * max(beats(t, v, left = true), beats(t, v, left = false))
        block(Offset(CENTRE, FEET - 9f), 30f, 22f, MoPropWoodDark)
        chunk(Offset(CENTRE, FEET - 24f), 270f, 16f, top, ledge, corner = 8f)
        val plate = Offset(CENTRE, FEET - 35f - hop)
        oval(plate + Offset(0f, 2.5f), 42f, 8f, MoPropGrey)
        oval(plate, 42f, 8f, MoPropWhite)
        oval(plate, 31f, 5.5f, rim)
        oval(plate, 23f, 3.8f, MoPropWhite)
    }

    override val ownsTheFloor get() = true
}

/** Hungry enough to eat his own mitten: with a sly look he salts it on a plate of salad, is caught, and whistles at the sky until it is safe. */
private object PinchOfSalt : MoAct("hungry_pinch_of_salt", MoOccasion.Hungry) {
    private const val PERIOD = 7f
    private const val CAUGHT = 0.42f

    // The top face of the table, and how far out on it the plate and the mitten are. He stands aside, so that
    // his arm shows beside him: without it his mitten is a tomato in the salad.
    private const val TABLE_TOP = FEET - 33f
    private const val PLATE_OUT = 111f
    private const val MITTEN_OUT = 106f
    private const val ASIDE = 18f

    /** From the foot of the shaker to the holes in its cap. */
    private const val SHAKER = 52f

    /** How far he turns to the plate, and the other way when he has never heard of it. */
    private const val AT_DINNER = 32f
    private const val INNOCENT = -30f

    /** -1 when the viewer's left mitten is the one on the plate. */
    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    /** The whistle lasts until here; the mitten creeps back first and the shaker follows it. */
    private fun back(v: MoVariant) = v.between(0.7f, 0.8f, salt = 3)

    private fun served(g: Float, v: MoVariant) = 1f - ease((g - CAUGHT) / 0.06f) + ease((g - back(v)) / 0.12f)

    private fun tipped(g: Float, v: MoVariant) = 1f - ease((g - CAUGHT) / 0.06f) + ease((g - back(v) - 0.06f) / 0.12f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = cycle(t, PERIOD)
        val side = side(v)
        val b = MoBodies.of(body)
        val stare = ease((g - CAUGHT + 0.02f) / 0.03f) * (1f - ease((g - 0.52f) / 0.06f))
        val sky = ease((g - 0.52f) / 0.06f) * (1f - ease((g - back(v)) / 0.08f))
        val facing = side * mix(mix(AT_DINNER, 0f, stare), INNOCENT, sky)
        fun reaching(at: Offset, arm: Float) = MoArm(b.reachTo(at, arm, facing), bend = 0.4f)
        // Off the plate it goes to his hip, as if it had never been anywhere else.
        val dish = reaching(Offset(CENTRE + side * (ASIDE + MITTEN_OUT), TABLE_TOP - 13f), side).copy(bend = 0.6f, inFront = false)
        val dinner = mix(MoArm.Hip, dish, served(g, v))
        // As far across as he can reach, clear of his mouth and just above the table.
        val salting = MoArm(Offset(-86f, TABLE_TOP - 15f + 3f * wave(t, 0.3f) - b.shoulderY), bend = 0.4f)
        val innocent = reaching(Offset(CENTRE - side * (b.shoulderHalf + 26f), b.shoulderY + 2f), -side)
        val eye = MoEye(
            gaze = mix(mix(Offset(side * 0.5f, 0.8f), Offset.Zero, stare), Offset(-side * 0.4f, -0.8f), sky),
            iris = 0.76f - 0.31f * stare,
            lidDrop = 0.3f * (1f - max(stare, sky)),
        )
        // The table moves with whatever he does, so he neither tilts nor swells. His flame breathes for him.
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (stare > 0.3f) MoBrows(MoBrowKind.Raised, lift = 5f * stare) else MoBrows(),
            mouth = when {
                stare > 0.3f -> MoMouth.Flat(9f)
                // The whistling mouth purses to the right, so whistling to the left takes a plain round one.
                sky > 0.3f -> if (side < 0f) MoMouth.Whistle else MoMouth.Oh(size = 5.5f)
                else -> MoMouth.TongueOut
            },
            leftArm = if (side < 0f) dinner else mix(innocent, salting, tipped(g, v)),
            rightArm = if (side > 0f) dinner else mix(innocent, salting, tipped(g, v)),
            armsInFront = true,
            facing = facing,
            // His mouth stays clear of the shaker, which on the low one it does only with his chin up.
            nod = mix((if (body == MoBodyKind.Low) -6f else 3f) * (1f - stare), -18f, sky),
            offset = Offset(-side * ASIDE, 0f),
            // He stands at the table as he stood, and only the rest of him goes round.
            legs = MoLegs(turned = 0f),
            squash = 0f,
            flare = 5f * wave(t, 3.2f),
            blinks = stare < 0.3f,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(CENTRE, 124f, MoPropShadow)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val g = cycle(t, PERIOD)
        val side = side(v)
        val (top, ledge) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark), salt = 1)
        val table = Offset(CENTRE + side * ASIDE, TABLE_TOP)
        block(Offset(table.x, FEET - 9f), 30f, 22f, MoPropWoodDark)
        chunk(table + Offset(0f, 9f), 308f, 16f, top, ledge, corner = 8f)

        val plate = table + Offset(side * PLATE_OUT, 0f)
        oval(plate + Offset(0f, 3f), 41f, 10f, MoPropGrey)
        oval(plate, 41f, 10f, MoPropWhite)
        for (leaf in listOf(-24f, 24f, -14f, 14f)) {
            val at = plate + Offset(leaf, -3f)
            oval(at + Offset(0f, 1.5f), 11f, 8f, MoPropGreenDark)
            oval(at, 11f, 7.5f, MoPropGreen)
        }

        val dish = rig.hand(side)
        val served = served(g, v)
        // It lies in the leaves only once it is down on them.
        if (served > 0.5f) grip(rig, dish, side)
        val salted = ease((served - 0.6f) / 0.4f)
        for ((x, y) in listOf(-6f to -4f, 0f to -8f, 6f to -4f, -2f to -1f, 3f to 3f)) {
            drawCircle(MoPropWhite.copy(alpha = salted), 2.4f, dish + Offset(x, y))
        }

        val hand = rig.hand(-side)
        val tipped = tipped(g, v)
        // Tipped over before it comes in and until it is out again: upright it would pass across his mouth.
        val angle = (82f + 5f * wave(t, 0.3f)) * min(1f, 2f * tipped)
        // Upright he has it round its middle, and to shake it by its foot.
        val foot = 16f * (1f - tipped)
        withTransform({ rotate(side * angle, hand) }) { saltShaker(hand + Offset(0f, foot)) }
        grip(rig, -side)

        val tip = angle * PI.toFloat() / 180f
        val cap = hand + Offset(side * sin(tip), -cos(tip)) * (SHAKER - foot)
        val pouring = ease((tipped - 0.8f) / 0.2f)
        for (index in 0..6) {
            val fall = cycle(t, 0.6f, offset = index / 7f)
            val landing = dish + Offset((index - 3f) * 4f, -10f)
            // Shaken out, so it goes up a little before it comes down.
            val at = mix(cap, landing, fall) - Offset(0f, 12f * 4f * fall * (1f - fall))
            drawCircle(MoPropWhite.copy(alpha = pouring * (1f - fall * fall * fall)), 3f, at)
        }
    }

    /** A glass shaker on its [foot], half full, with the holes in its steel cap that say what it is. */
    private fun DrawScope.saltShaker(foot: Offset) {
        shape(MoPropSky, foot.x - 12f to foot.y - 2f, foot.x + 12f to foot.y - 2f, foot.x + 9f to foot.y - 35f, foot.x - 9f to foot.y - 35f)
        shape(MoPropWhite, foot.x - 10f to foot.y - 3f, foot.x + 10f to foot.y - 3f, foot.x + 8.5f to foot.y - 21f, foot.x - 8.5f to foot.y - 21f)
        block(foot + Offset(0f, -41f), 27f, 10f, MoPropSteel, corner = 3f)
        oval(foot + Offset(0f, -46f), 12f, 8f, MoPropSteel)
        for (hole in -1..1) drawCircle(MoPropInk, 1.8f, foot + Offset(hole * 5.5f, -49f + abs(hole) * 1.5f))
    }

    override val ownsTheFloor get() = true
}

internal val hungryActs1: List<MoAct> = listOf(
    GrowlEveryoneHeard,
    OwnStove,
    UnderTheCloche,
    TableDrumroll,
    PinchOfSalt,
)
