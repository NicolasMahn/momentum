package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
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
import de.nicolasmahn.momentum.feature.mo.MoGait
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/*
 * Bedtime, second helping: one act asleep in the shared bed, and four on the way there, when the
 * last small things of the day get done half asleep.
 */

/** Eased progress of [p] through the window from [from] to [to]: 0 before it, 1 after it. */
private fun ramp(p: Float, from: Float, to: Float): Float = ease((p - from) / max(to - from, 0.001f))

private fun MoVariant.side(salt: Int): Float = if (chance(50, salt)) 1f else -1f

private val shutEye = MoEye(shape = MoEyeShape.Shut)

/** Asleep in bed with a smile, while the cloud over him dreams tomorrow: a toothbrush, a book and a dumbbell, each in turn. */
private object SleepyDreamOfTomorrow : MoAct("sleepy_bed_dream_of_tomorrow", MoOccasion.Sleepy, intensity = MoIntensity.Strong) {
    private const val PERIOD = 10.5f
    private const val PICTURES = 3

    private fun cloudSide(v: MoVariant) = v.side(salt = 1)

    /** Where picture [index] is in its turn: 0 in the middle of it, further from 0 the longer until or since. */
    private fun turn(t: Float, index: Int): Float =
        ((cycle(t, PERIOD) - index.toFloat() / PICTURES + 0.5f).mod(1f) - 0.5f) * PICTURES

    /** How much of picture [index] shows: all of it in the middle of its turn, half where it crosses the next. */
    private fun showing(t: Float, index: Int): Float = 1f - ramp(abs(turn(t, index)), 0.32f, 0.68f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val brush = showing(t, 0)
        val book = showing(t, 1)
        val lift = showing(t, 2)
        val bed = moInBed(t, body, tilt = cloudSide(v) * 3f)
        // The dumbbell is the one dream he joins in with: both mittens draw in for a lift, without leaving the blanket.
        fun curl(arm: MoArm) = arm.copy(reach = arm.reach + Offset(-9f * lift, 0f), bend = arm.bend + 0.25f * lift)
        return bed.copy(
            leftEye = shutEye,
            rightEye = shutEye,
            brows = if (book > 0.5f) MoBrows(MoBrowKind.Raised, lift = 2f) else MoBrows(),
            mouth = MoMouth.Smile(width = 9f + 5f * brush + 2f * lift, depth = 6f + 3f * brush + 2f * lift),
            leftArm = curl(bed.leftArm),
            rightArm = curl(bed.rightArm),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = cloudSide(v)
        val moon = Offset(CENTRE - side * 118f, 46f)
        drawCircle(MoPropMoon, 20f, moon)
        drawCircle(MoPropGrey.copy(alpha = 0.35f), 5f, moon + Offset(-6f, -5f))
        sparkle(Offset(CENTRE - side * 62f, 28f), 5f, 1f + 0.3f * pulse(t + 0.7f, 3.1f), MoPropMoon)

        // As big as fits between the edge of the view and his tip, above the headboard.
        val cloud = Offset(CENTRE + side * 98f, 60f + 3f * wave(t, 4.3f))
        puff(cloud, 50f, MoPropSilver)
        val at = cloud + Offset(0f, 4f)
        for (index in 0 until PICTURES) {
            val showing = showing(t, index)
            if (showing <= 0.01f) continue
            val scale = 1.6f * (0.7f + 0.3f * showing)
            withTransform({ scale(scale, scale, at) }) {
                when (index) {
                    0 -> toothbrush(at + Offset(10f, 3f), 1f, v, salt = 2, angle = -12f, size = 0.60f, alpha = showing)
                    1 -> fading(showing, Rect(at, 26f)) {
                        withTransform({ translate(at.x, at.y); scale(0.42f, 0.42f, Offset.Zero) }) {
                            openBook(v.of(listOf(MoPropRed, MoPropBlue, MoPropGreen), salt = 3))
                        }
                    }
                    else -> fading(showing, Rect(at, 26f)) {
                        withTransform({ scale(0.46f, 0.46f, at) }) { dumbbell(at, MoPropCharcoal to MoPropInk, double = false) }
                    }
                }
            }
        }
        bedBehind()
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = cloudSide(v)
        // moInBed lifts the low body, so a point of the world sits that much lower in his own frame.
        val lift = MoBodies.Tall.mouth.y - rig.body.mouth.y
        val from = Offset(CENTRE + side * 62f, rig.tip.y + 36f)
        val to = Offset(CENTRE + side * 96f, 112f - lift)
        listOf(0.15f to 5f, 0.5f to 8f, 0.85f to 11f).forEachIndexed { index, (along, radius) ->
            // Each bubble swells a beat after the one below it, so the dream seems to travel up.
            drawCircle(MoPropSilver, radius * (0.8f + 0.3f * pulse(t - index * 0.8f, 2.4f)), mix(from, to, along))
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) = bedBlanket(t, v)

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Brushing his teeth half asleep: slow strokes under heavy lids, until a yawn takes the brush out; he blinks awake and brushes on. */
private object SleepyToothbrushLastThing : MoAct("sleepy_toothbrush_last_thing", MoOccasion.Sleepy) {
    private const val PERIOD = 7.5f

    private fun side(v: MoVariant) = v.side(salt = 1)

    private fun yawn(p: Float) = ramp(p, 0.42f, 0.50f) * (1f - ramp(p, 0.66f, 0.74f))

    private fun awake(p: Float) = ramp(p, 0.72f, 0.75f) * (1f - ramp(p, 0.86f, 1f))

    /** How far the brush is along its stroke: the yawn stops it, and the blink awake makes it brisker for a while. */
    private fun stroke(t: Float, p: Float) = 5f * wave(t, 1.3f) * (1f - yawn(p)) * (1f + 0.6f * awake(p))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = cycle(t, PERIOD)
        val yawn = yawn(p)
        val awake = awake(p)
        val shape = MoBodies.of(body)
        // The brush hand sits out on his cheek, under the eye and level with the mouth, on either body.
        val brushing = MoArm(Offset(-(shape.shoulderHalf - 52f) + stroke(t, p), shape.mouth.y + 13f - shape.shoulderY), bend = 0.55f)
        val dropped = MoArm(Offset(24f, 8f), bend = 0.25f)
        val stretch = MoArm(Offset(40f, -74f), bend = 0.25f)
        val lid = mix(0.72f + 0.06f * wave(t, 2.3f), 0.12f, awake)
        val eye = if (yawn > 0.55f) shutEye else MoEye(lidDrop = lid, gaze = Offset(s * 0.35f, 0.5f * (1f - awake)), iris = mix(0.76f, 0.62f, awake))
        val brushArm = mix(brushing, dropped, yawn)
        val freeArm = mix(MoArm.Down, stretch, yawn)
        val idle = moIdle(t, energy = 0.45f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (awake > 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            // His teeth stay visible above the brush until he lowers it to yawn.
            mouth = if (yawn > 0.04f) MoMouth.Yawn(open = yawn) else MoMouth.Beam,
            leftArm = if (s < 0f) brushArm else freeArm,
            rightArm = if (s < 0f) freeArm else brushArm,
            armsInFront = true,
            flare = 14f * yawn,
            squash = idle.squash + 0.04f * yawn,
            tilt = s * (1.5f - 2.5f * yawn),
            blinks = yawn < 0.5f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val p = cycle(t, PERIOD)
        val yawn = yawn(p)
        val hand = if (s < 0f) rig.leftHand else rig.rightHand
        toothbrush(hand, s, v, salt = 2, angle = -3f - 48f * yawn)
        grip(rig, s)
    }

    override val sparkles get() = false
}

/** Trudging off to bed, dragging a fat pillow along behind him by its edge: it bumps along, and he yawns. */
private object SleepyDraggingThePillow : MoAct("sleepy_dragging_the_pillow", MoOccasion.Sleepy) {
    private const val PERIOD = 6.4f
    private const val STRIDES = 4f

    /** Where in the loop the yawn is at its widest, and how much of his pace it takes. */
    private const val YAWN = 0.695f
    private const val SLACK = 0.6f

    /** Where the dragging hand hangs on every body, so the world can lay the pillow's edge in it. */
    private const val HAND_Y = 370f

    // The arm hangs almost straight: any further out and the pillow beside it would leave the view.
    private const val HAND_OUT = 4f

    /** He walks ahead of the middle, which is the room a whole pillow needs behind him. */
    private const val ASIDE = 24f

    private val PILLOW = Size(82f, 48f)

    /** He is too tired to pick his feet up: they stay down for long and hardly leave the floor. */
    private val Trudge = MoGait(reach = 15f, grounded = 0.66f, tuck = 5.5f, bounce = 2.5f, push = 16f, spring = 2f)

    private fun dir(v: MoVariant) = v.side(salt = 1)

    /** Where he has the pillow by its ear, before he stands aside for it. */
    private fun ear(v: MoVariant) = Offset(CENTRE - dir(v) * (MoBodies.Tall.shoulderHalf + HAND_OUT), HAND_Y)

    /**
     * The strides he has done, from a still frame with the far foot in the air, which is the moment
     * both are seen. He trudges on through his yawn, but it slows him down.
     */
    private fun strides(t: Float, v: MoVariant): Float {
        val slack = SLACK / (2f * PI.toFloat()) * wave(t / PERIOD - YAWN, 1f)
        return STRIDES * (t / PERIOD - slack) + if (dir(v) < 0f) 1.26f else 1.76f
    }

    private fun yawn(p: Float) = ramp(p, YAWN - 0.145f, YAWN - 0.065f) * (1f - ramp(p, YAWN + 0.065f, YAWN + 0.145f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val dir = dir(v)
        val p = cycle(t, PERIOD)
        val yawn = yawn(p)
        val strides = strides(t, v)
        val shape = MoBodies.of(body)
        val eye = if (yawn > 0.55f) shutEye else MoEye(lidDrop = 0.66f + 0.08f * wave(t, 2.7f), gaze = Offset(dir * 0.3f, 0.55f))
        val facing = dir * 28f
        val dragging = MoArm(shape.reachTo(ear(v), -dir, facing), bend = 0.1f)
        val hanging = MoArm(Offset(2f + 5f * Trudge.arm(strides, dir), 30f), bend = 0.15f)
        // A mitten comes up beside the yawn, politely missing it.
        val toMouth = MoArm(Offset(-(shape.shoulderHalf - 46f), shape.mouth.y + 24f - shape.shoulderY), bend = 0.5f, thumb = 0f)
        val leading = mix(hanging, toMouth, yawn)
        val idle = moIdle(t, energy = 0.4f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = if (yawn > 0.04f) MoMouth.Yawn(open = yawn) else MoMouth.Flat(9f),
            leftArm = if (dir > 0f) dragging else leading,
            rightArm = if (dir > 0f) leading else dragging,
            armsInFront = true,
            legs = Trudge.legs(strides, dir),
            hips = Trudge.hips(strides),
            facing = facing,
            // The tip trails behind the walk and hangs; only the yawn lifts it.
            sway = idle.sway - dir * 12f,
            flare = -16f + 10f * yawn,
            squash = idle.squash - 0.015f + 0.04f * yawn,
            // No tilt: the pillow is drawn in the world, where it has to meet a mitten it cannot see.
            offset = Offset(dir * ASIDE, 0f),
            blinks = yawn < 0.5f,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val out = -dir(v)
        val strides = strides(t, v)
        val hand = ear(v) - Offset(out * ASIDE, 0f) + Trudge.hips(strides)
        val bump = twitch(strides, 1f, beat = 0.3f)
        val (cloth, clothDark) = v.of(
            listOf(MoPropCream to MoPropSand, MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark, MoPropMint to MoPropTealDark),
            salt = 2,
        )
        // He has it by one ear, and the rest trails after him along the floor. Its far end lifts a
        // little with every stride, which is the bump.
        floorShadow(hand.x + out * 42f, 40f, MoPropShadow)
        withTransform({
            translate(hand.x, hand.y)
            scale(out, 1f, Offset.Zero)
            rotate(6f - 7f * bump, Offset.Zero)
        }) {
            val middle = PILLOW / 2f
            pillow(Offset(middle.width - 11f, middle.height - 5f), PILLOW, cloth, clothDark, dent = 0.55f)
        }
    }

    override fun floor(t: Float, v: MoVariant) = -dir(v) * strides(t, v) * Trudge.length

    override fun DrawScope.foreground(t: Float, v: MoVariant) = passingFloor(floor(t, v), dir(v))

    override val ownsTheFloor get() = true
}

/** A blanket round his shoulders like a cape, held shut under his chin: he shuffles over, stands and hums for you, and shuffles back. */
private object SleepyBlanketCape : MoAct("sleepy_blanket_cape", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private const val PERIOD = 9.6f

    /** The hem, high enough that his feet show under it while he shuffles. */
    private const val HEM = FEET - 18f

    /** He shuffles over in this many steps, one foot after the other, and each takes its foot so far. */
    private const val STEPS = 4
    private const val PACE = 12f
    private const val LIFT = 5f

    /** How much of the loop one way takes. */
    private const val WAY = 0.31f

    private const val HUM_FROM = 0.36f
    private const val BACK_FROM = 0.62f

    /** How far he turns to where he shuffles: any further, and he would face past the opening of the cape. */
    private const val ALONG = 28f

    // 0.05 into the loop he is mid-shuffle, which is the picture that explains it.
    private fun progress(t: Float) = cycle(t, PERIOD, offset = 0.05f)

    private fun resting(p: Float) = ramp(p, 0.30f, 0.38f) * (1f - ramp(p, 0.56f, 0.64f))

    /** The way he faces, from 1 for where he shuffles first to -1 for the way back. He turns while he stands. */
    private fun heading(p: Float) = track(p, 0f to 1f, 0.29f to 1f, 0.37f to 0f, 0.55f to 0f, 0.63f to -1f, 0.92f to -1f, 1f to 1f)

    /** Where the two edges of the cape meet: under his chin, and so round to the side with him. */
    private fun opening(body: MoBody, facing: Float) = body.seen(Offset(CENTRE, body.mouth.y + 22f), half = 12f, facing).at

    /** The note rises on the side he has come from, where there is room for it. */
    private fun humSide(v: MoVariant) = v.side(salt = 3)

    private class Foot(val at: Float, val lift: Float)

    /** The foot on [side], measured from the middle of his way. He first shuffles over to [goes] and then back. */
    private fun foot(p: Float, side: Float, goes: Float): Foot {
        val back = p > BACK_FROM
        val heading = if (back) -goes else goes
        val steps = ((if (back) p - BACK_FROM else p) / WAY * STEPS).coerceIn(0f, STEPS.toFloat())
        // Every second step is this foot's: the one on the side he heads for begins, the other comes after.
        val first = if (side == heading) 0 else 1
        val far = (first until STEPS step 2).fold(0f) { sum, step -> sum + PACE * ease(steps - step) }
        val stepping = (steps.toInt() - first) % 2 == 0
        return Foot(at = heading * (far - PACE), lift = if (stepping) LIFT * sin(steps % 1f * PI.toFloat()) else 0f)
    }

    private fun between(p: Float, goes: Float) = (foot(p, -1f, goes).at + foot(p, 1f, goes).at) / 2f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = progress(t)
        val rest = resting(p)
        val goes = -humSide(v)
        val left = foot(p, side = -1f, goes)
        val right = foot(p, side = 1f, goes)
        val between = between(p, goes)
        // He waddles: his weight is over the foot that stays.
        val weight = (left.lift - right.lift) / LIFT
        val shape = MoBodies.of(body)
        val heading = goes * heading(p)
        val facing = ALONG * heading
        // Both mittens meet under his chin and draw the cape a little closer while he rests. His arms are under it, and only his fingers show.
        fun hold(side: Float) = MoArm(shape.reachTo(opening(shape, facing) + Offset(side * (17f + 3f * rest), 0f), side, facing), bend = 0.4f, inFront = false, hold = MoHold.Over)
        val eye = MoEye(lidDrop = 0.55f + 0.25f * rest + 0.05f * wave(t, 3.1f), gaze = Offset(0.4f * heading, 0.5f))
        val idle = moIdle(t, energy = 0.45f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Smile(width = 10f + 3f * rest, depth = 7f + 2f * rest),
            leftArm = hold(-1f),
            rightArm = hold(1f),
            legs = MoLegs(MoLeg(left.lift, swing = between - left.at), MoLeg(right.lift, swing = right.at - between), turned = 0f),
            facing = facing,
            nod = 3f * abs(heading),
            offset = Offset(between, 0f),
            hips = Offset(4f * weight, 0f),
            tilt = 2.5f * weight,
            squash = idle.squash + 0.02f * rest,
            flare = -6f * rest,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = progress(t)
        val (cloth, clothDark) = v.of(
            listOf(MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark),
            salt = 1,
        )
        val top = rig.body.shoulderY - 26f
        val collar = rig.body.mouth.y + 20f
        // The hem is where he was a beat ago, which for the first beat is the end of the loop before.
        val goes = -humSide(v)
        val swing = 1.6f * (between((p + 0.96f) % 1f, goes) - between(p, goes))
        val round = opening(rig.body, rig.facing).x - CENTRE
        // Two halves, each gathered in the mitten that has it, and the later one laps over the first.
        for (side in listOf(-1f, 1f)) {
            fun front(out: Float, y: Float) = Offset(CENTRE + side * out, y)
            // The edges go all the way round with him, and what hangs from his shoulders hardly does.
            fun turned(point: Offset) = point + Offset(round * (1f - side * (point.x - CENTRE) / 126f), 0f)
            fun at(out: Float, y: Float) = turned(front(out, y))
            val drag = Offset(swing, 0f)
            // Its waves are counted from the front: narrower, it would have one less all at once.
            val hem = hem(right = front(if (side > 0f) 126f else -8f, HEM), left = front(if (side > 0f) -8f else 126f, HEM)).map { turned(it) + drag }
            val inner = listOf(at(-8f, collar + 8f), at(6f, collar - 8f), at(40f, collar + 3f), at(74f, top + 14f))
            val outer = listOf(at(94f, top + 2f), at(110f, top + 18f), at(116f, (top + HEM) / 2f))
            fringe(hem, clothDark)
            val half = softOutline(if (side > 0f) inner + outer + hem else (inner + outer).reversed() + hem)
            drawPath(half, cloth)
            for (out in listOf(34f, 66f, 96f)) {
                fold(at(14f + 0.2f * out, collar + 10f), at(out, HEM - 10f) + drag, clothDark)
            }
            when (v.pick(3, salt = 2)) {
                0 -> for (out in listOf(50f, 84f)) drawCircle(MoPropCream, 5f, at(out, mix(collar, HEM, 0.62f)) + drag * 0.5f)
                1 -> clipPath(half) { band(hem, above = 13f, MoPropCream) }
                else -> Unit
            }
        }
        fold(Offset(CENTRE - 4f + round, collar + 14f), Offset(CENTRE - 4f + round + swing, HEM - 2f), clothDark)

        // A hummed note floats up beside his cheek while he stands still, clear of the eye.
        val side = humSide(v)
        val rise = (p - HUM_FROM) / 0.22f
        if (rise in 0f..1f) {
            val colour = v.of(listOf(MoPropMoon, MoPropYellow, MoPropSky), salt = 4)
            val fade = colour.copy(alpha = ramp(rise, 0f, 0.15f) * (1f - ramp(rise, 0.7f, 1f)))
            val head = rig.body.mouth + Offset(side * (84f + 40f * rise), -8f - 70f * rise + 4f * sin(rise * 9f))
            oval(head, 7f, 5.5f, fade)
            limb(head + Offset(6f, 0f), head + Offset(6f, -22f), fade, 3.5f)
            limb(head + Offset(6f, -22f), head + Offset(15f, -17f), fade, 3.5f)
        }
    }

    // The cape trails on the floor on both sides of him, over where his neglected things would lie.
    override val ownsTheFloor get() = true
}

/** The last warm mug: he sips, and his lids and his head sink lower after every sip, until he nearly nods into it and starts awake. */
private object SleepyWarmMug : MoAct("sleepy_warm_mug", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private const val PERIOD = 9.5f

    /** How far from the middle of the cup his two mittens are. */
    private const val ON_THE_SIDE = 30f

    private val sips = listOf(0.12f, 0.40f, 0.68f)

    /** Where the mug rides: low on his belly, a clear span of face above it, clear of the floor below. */
    private fun mugY(body: MoBodyKind) = if (body == MoBodyKind.Low) 376f else 374f

    private fun mugScale(body: MoBodyKind) = if (body == MoBodyKind.Low) 0.82f else 1f

    /** How far the mug travels to reach his lips, which sit lower on the low body. */
    private fun sipLift(body: MoBodyKind) = if (body == MoBodyKind.Low) 20f else 38f

    /** How high the steam climbs: it is gone before it reaches his eye, which is closer to the mug on the low body. */
    private fun steamHeight(body: MoBodyKind) = if (body == MoBodyKind.Low) 21f else 28f

    /** The side he sinks to. The steam rises on the other one. */
    private fun drowsySide(v: MoVariant) = v.side(salt = 2)

    private fun sip(p: Float) = sips.maxOf { c -> ramp(p, c - 0.07f, c - 0.02f) * (1f - ramp(p, c + 0.03f, c + 0.09f)) }

    /** After the last sip he sinks towards the mug, until a small start brings him back. */
    private fun drowse(p: Float) = ramp(p, 0.78f, 0.88f) * (1f - ramp(p, 0.90f, 0.915f))

    private fun start(p: Float) = ramp(p, 0.90f, 0.92f) * (1f - ramp(p, 0.96f, 1f))

    /** How heavy his lids are: a step heavier after each sip, and light again once the start has shaken him. */
    private fun lid(p: Float): Float {
        val sunk = sips.fold(0f) { sum, c -> sum + ramp(p, c + 0.04f, c + 0.12f) }
        return mix(0.3f + 0.2f * sunk, 0.3f, ramp(p, 0.90f, 0.92f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD)
        val sip = sip(p)
        val drowse = drowse(p)
        val start = start(p)
        val side = drowsySide(v)
        val eye = if (sip > 0.5f) shutEye else MoEye(lidDrop = mix(mix(lid(p), 0.95f, 2f * sip), 0.08f, start), gaze = Offset(0f, 0.6f * (1f - start)), iris = mix(0.76f, 0.6f, start))
        val shape = MoBodies.of(body)
        // His arms go down with his head, so the mug is always just under his chin.
        val holding = MoArm(Offset(ON_THE_SIDE * mugScale(body) - shape.shoulderHalf, mugY(body) + 2f - shape.shoulderY - sipLift(body) * sip + 9f * drowse), bend = 0.3f)
        val nod = if (body == MoBodyKind.Low) mix(3f + 2f * lid(p), 9f, drowse) else mix(4f + 7f * lid(p), 17f, drowse)
        val idle = moIdle(t, energy = 0.45f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (start > 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = when {
                start > 0.5f -> MoMouth.Oh(4f)
                sip > 0.9f -> MoMouth.Hidden
                else -> MoMouth.Smile(mix(11f, 4f, sip), mix(7f, 1f, sip))
            },
            leftArm = holding,
            rightArm = holding,
            armsInFront = true,
            // He takes his head up to drink, and all the way up when he starts awake.
            nod = nod * (1f - sip) * (1f - start),
            tilt = 2.5f * wave(t, 3.4f) * (1f - sip) * (1f - drowse) + side * 7f * drowse,
            flare = -6f * drowse + 6f * start,
            squash = idle.squash - 0.02f * drowse + 0.02f * start,
            // Drowsing he sinks into his legs, and the start brings him up on his toes.
            hips = Offset(0f, 3f * drowse - 5f * start),
            legs = MoLeg(roll = -22f * start).both(),
            blinks = sip < 0.5f && start < 0.5f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = cycle(t, PERIOD)
        val sip = sip(p)
        // Never his own yellow: a mug the colour of his belly would vanish into it.
        val (mug, mugDark) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark),
            salt = 1,
        )
        val side = drowsySide(v)
        val scale = mugScale(rig.body.kind)
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, -2f)
        val width = 66f * scale
        val height = 50f * scale

        // It has no handle: under his hand there would be loose ends of one.
        chunk(c, width, height, mug, mugDark, corner = 16f * scale, drop = 5f)
        when (v.pick(3, salt = 3)) {
            0 -> for (dot in listOf(-16f, 0f, 16f)) drawCircle(MoPropCream, 4f * scale, c + Offset(dot * scale, 5f * scale))
            1 -> block(c + Offset(0f, 6f * scale), width, 8f * scale, MoPropCream, corner = 0f)
            else -> Unit
        }
        // A pale ring of rim around the dark drink, so the opening never reads as a second mouth.
        val rim = c + Offset(0f, -height * 0.4f)
        oval(rim, width * 0.44f, 7f * scale, MoPropCream)
        oval(rim, width * 0.44f - 5f * scale, 4.5f * scale, MoPropBrown)

        grip(rig, -1f)
        grip(rig, 1f)

        // Off the far end of the drink, beside his mouth and not over it.
        // It sinks as the mug comes up or his face comes down, or it would cross his eye.
        val room = 1f - 0.6f * max(sip, drowse(p))
        steam(rim + Offset(-side * width * 0.42f, -4f), t, strength = 1f - sip, height = steamHeight(rig.body.kind) * room)
    }

    override val sparkles get() = false
}

internal val sleepyBedActs2: List<MoAct> = listOf(
    SleepyDreamOfTomorrow,
    SleepyToothbrushLastThing,
    SleepyDraggingThePillow,
    SleepyBlanketCape,
    SleepyWarmMug,
)
