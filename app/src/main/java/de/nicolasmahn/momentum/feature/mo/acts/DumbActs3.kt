package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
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
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.balancing
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.nodsDown
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.quadTo
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

/*
 * A task with the book motif is open, third helping: a pet rock, a yo-yo he cannot work, a spider that has moved in,
 * and a book that will not switch on.
 */

private fun radians(degrees: Float) = degrees * PI.toFloat() / 180f

/** How far he stands from the middle, so that the hand he holds a line with can reach out level and the line hangs clear of his arm. */
private const val LINE_ASIDE = 18f

/** How far from his own middle that hand is, however he is turned. */
private const val LINE_OUT = 138f

/** Closes his hand on a line that has just been drawn from the middle of it, with [turns] of the line round his mitten. */
private fun DrawScope.gripLine(rig: MoRig, side: Float, colour: Color, width: Float, turns: Int) {
    grip(rig, side)
    for (turn in 0 until turns) {
        val at = rig.hand(side) + Offset(side * (0.5f + 7f * (turn - (turns - 1) / 2f)), 0f)
        curve(at + Offset(0f, -12f), at + Offset(side * 6f, 0f), at + Offset(-side * 1f, 12f), colour, width)
    }
}

/** A task with the book motif is open: he walks a pet rock with googly eyes, a gentle tug makes it do its one trick, and he looks round at us: did we see that? */
private object WalkingTheRock : MoAct("dumb_walking_the_rock", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private const val ROCK_OUT = 114f
    private const val COLLAR_UP = 21f
    private const val LEDGE = 6f
    private const val STEP = 0.35f

    /** How far from its middle the stone stands on its edge when it tips. */
    private const val EDGE = 30f

    /** The top of the collar at the middle of the stone, where the lead ends behind it. */
    private const val CLIP_UP = COLLAR_UP - 2f

    // Round, flat and lumpy, as corners relative to the spot it sits on; pebble() rounds them off.
    private val outlines = listOf(
        listOf(-38f to 0f, -42f to -24f, -28f to -46f, -4f to -52f, 22f to -47f, 40f to -26f, 40f to 0f),
        listOf(-40f to 0f, -44f to -20f, -32f to -45f, 4f to -53f, 32f to -44f, 43f to -18f, 41f to 0f),
        listOf(-38f to 0f, -42f to -20f, -34f to -34f, -23f to -36f, -18f to -56f, 17f to -60f, 24f to -38f, 37f to -33f, 42f to -13f, 40f to 0f),
    )

    /** A closed path that cuts every corner of [corners], so any polygon becomes a smooth stone. */
    private fun pebble(corners: List<Offset>): Path = Path().apply {
        var from = (corners.last() + corners.first()) / 2f
        moveTo(from.x, from.y)
        corners.forEachIndexed { index, corner ->
            val next = (corner + corners[(index + 1) % corners.size]) / 2f
            quadTo(this, from, corner, next)
            from = next
        }
        close()
    }

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun period(v: MoVariant) = v.between(4.0f, 5.4f, salt = 5)

    /** Seconds since the tug began. The loop starts a quarter second in, so the first frame is mid-tug. */
    private fun seconds(t: Float, v: MoVariant): Float = period(v).let { cycle(t, it, offset = 0.25f / it) * it }

    private fun tug(s: Float) = if (s < 0.5f) sin(s / 0.5f * PI.toFloat()) else 0f

    /** The rock tips toward him a beat after the tug, rocks back, and settles. */
    private fun rock(s: Float): Float {
        val u = (s - 0.15f) / 1.1f
        return if (u in 0f..1f) sin(u * 3f * PI.toFloat()) * (1f - u) * (1f - u) else 0f
    }

    private fun proud(s: Float) = ease((s - 0.45f) / 0.2f) * (1f - ease((s - 1.9f) / 0.4f))

    /** From 0, all eyes for the rock, to 1, a look round at us once it has done its trick. */
    private fun glance(s: Float) = track(s, 1.95f to 0f, 2.3f to 1f, 3.1f to 1f, 3.45f to 0f)

    /** How far the stone is tipped, in degrees. */
    private fun tipped(t: Float, v: MoVariant) = -side(v) * 8f * rock(seconds(t, v))

    /** The edge the stone stands on, which is the one on the side it tips to. */
    private fun edge(t: Float, v: MoVariant) = Offset(CENTRE + side(v) * ROCK_OUT + EDGE * sign(tipped(t, v)), FEET)

    /** Where the lead meets the collar, in the world, following the stone as it tips. */
    private fun clip(t: Float, v: MoVariant): Offset {
        val edge = edge(t, v)
        return edge + (Offset(CENTRE + side(v) * ROCK_OUT, FEET - CLIP_UP) - edge).turnedBy(tipped(t, v))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = seconds(t, v)
        // He sets off with one step, which is as far as the walk goes, and steps back to a rock he loves.
        val untilTug = period(v) - s
        val out = if (untilTug < STEP) ease(1f - untilTug / STEP) else 1f - ease((s - 0.55f) / STEP)
        val farFoot = MoLeg(lift = 36f * out * (1f - out), swing = 16f * out)
        val away = out * (0.5f + 0.5f * tug(s))
        val glance = glance(s)
        val facing = side(v) * mix(32f, 12f, glance)
        // Held out level, so that the lead falls from under his fist and not along his arm.
        val shape = MoBodies.of(body)
        val fist = Offset(CENTRE + side(v) * LINE_OUT, shape.shoulderY - 12f - 14f * tug(s))
        val lead = MoArm(shape.reachTo(fist, side(v), facing), bend = 0f)
        val smitten = proud(s) >= 0.5f
        val eye = if (smitten) MoEye(shape = MoEyeShape.Heart) else MoEye(gaze = Offset(side(v) * 0.6f, 0.7f) * (1f - glance), lidDrop = 0.15f * (1f - glance))
        val idle = moIdle(t, energy = 0.8f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (glance > 0.5f) MoBrows(MoBrowKind.Raised, lift = 4f) else MoBrows(),
            mouth = if (smitten) MoMouth.Beam else MoMouth.Smile(),
            leftArm = if (side(v) < 0f) lead else MoArm.Down,
            rightArm = if (side(v) > 0f) lead else MoArm.Down,
            legs = (if (side(v) < 0f) MoLegs(right = farFoot) else MoLegs(left = farFoot)).copy(turned = side(v) * 0.3f),
            facing = facing,
            nod = mix(body.nodsDown(14f), 0f, glance),
            hips = Offset(-side(v) * 12f * away, 0f),
            offset = Offset(-side(v) * LINE_ASIDE, 0f),
            tilt = -side(v) * 4f * away,
            squash = idle.squash + 0.02f * proud(s),
            blinks = !smitten,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) =
        floorShadow(CENTRE + side(v) * ROCK_OUT, 44f, MoPropShadow)

    // In front of the lead, which goes down behind its head to the collar and never across its eyes.
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val x = CENTRE + side(v) * ROCK_OUT
        val collar = v.of(listOf(MoPropRed, MoPropSky, MoPropPink, MoPropGreen), salt = 2)
        val outline = outlines[v.pick(outlines.size, salt = 3)]
        withTransform({ rotate(tipped(t, v), edge(t, v)) }) {
            drawPath(pebble(outline.map { (dx, dy) -> Offset(x + dx, FEET + dy) }), MoPropGreyDark)
            val face = pebble(outline.map { (dx, dy) -> Offset(x + dx, FEET + dy - LEDGE) })
            drawPath(face, MoPropGrey)
            // Clipped by the stone, the collar fits whichever outline the day picked.
            clipPath(face) {
                curve(Offset(x - 60f, FEET - COLLAR_UP - 3f), Offset(x, FEET - COLLAR_UP + 8f), Offset(x + 60f, FEET - COLLAR_UP - 3f), collar, 9f)
                // Pits on the side away from him and from the tag: they are what says stone.
                oval(Offset(x + side(v) * 27f, FEET - 31f), 3.5f, 2.5f, MoPropGreyDark)
                oval(Offset(x + side(v) * 24f, FEET - 11f), 4f, 2.5f, MoPropGreyDark)
            }
            // Glued on, with loose pupils that swing a moment after the stone: a grey lump on a cord
            // is a vacuum cleaner until it looks at you.
            val swung = -side(v) * 3f * rock(seconds(t, v) - 0.12f)
            for (eye in listOf(-1f, 1f)) {
                val at = Offset(x + eye * 9f, FEET - 40f)
                drawCircle(MoPropWhite, 8.5f, at)
                drawCircle(MoPropInk, 4.5f, at + Offset(swung, 2.5f))
            }
            if (v.chance(60, salt = 4)) {
                val tag = Offset(x - side(v) * 12f, FEET - COLLAR_UP + 11f)
                drawCircle(MoPropGoldDark, 5.5f, tag + Offset(0f, 1.5f))
                drawCircle(MoPropGold, 5.5f, tag)
            }
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropRed, MoPropSky, MoPropPink, MoPropGreen), salt = 2)
        val hand = if (side(v) > 0f) rig.rightHand else rig.leftHand
        val end = pose(t, v, rig.body.kind).fromWorld(clip(t, v), rig.body)
        val slack = 1f - tug(seconds(t, v))
        val sag = Offset(side(v) * (20f + 3f * wave(t, 1.7f)) * slack, (16f + 3f * wave(t + 0.4f, 1.7f)) * slack)
        curve(hand, (hand + end) / 2f + sag, end, colour, 4.5f)
        gripLine(rig, side(v), colour, 4f, turns = 2)
    }

    override val ownsTheFloor get() = true
}

/** A task with the book motif is open: he cannot make the yo-yo come back up, and watching it swing has put him under. */
private object YoYoSpell : MoAct("dumb_yo_yo_spell", MoOccasion.Dumb, intensity = MoIntensity.Strong) {
    private const val SWING = 2.4f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // His lean trails the yo-yo and his tip trails his lean, so the swing seems to pull him along.
    private fun lean(t: Float) = 3.5f * wave(t - 0.3f, SWING)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        // His face goes with the yo-yo, a little late.
        val facing = side(v) * 28f + 8f * wave(t - 0.15f, SWING)
        // Held out level, so that the string falls from under his fist and not along his arm.
        val shape = MoBodies.of(body)
        val holding = MoArm(shape.reachTo(Offset(CENTRE + side(v) * LINE_OUT, shape.shoulderY - 36f), side(v), facing), bend = 0f)
        return moIdle(t, energy = 0.5f).copy(
            leftEye = MoEye(shape = MoEyeShape.Spiral),
            rightEye = MoEye(shape = MoEyeShape.Spiral),
            mouth = if (v.chance(65, salt = 4)) MoMouth.Drool else MoMouth.Oh(6f),
            leftArm = if (side(v) < 0f) holding else MoArm.Down,
            rightArm = if (side(v) > 0f) holding else MoArm.Down,
            sway = 7f * wave(t - 0.6f, SWING),
            tilt = lean(t),
            facing = facing,
            nod = 10f,
            legs = MoLegs(turned = side(v) * 0.3f),
            offset = Offset(-side(v) * LINE_ASIDE, 0f),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (rim, hub) = v.of(
            listOf(MoPropRed to MoPropYellow, MoPropBlue to MoPropSky, MoPropPurple to MoPropPink, MoPropGreen to MoPropMint),
            salt = 2,
        )
        val hand = if (side(v) > 0f) rig.rightHand else rig.leftHand
        val length = v.between(66f, 78f, salt = 3)
        // This is drawn leaning with him, so his lean comes off the angle and the string hangs true.
        // Swing, string and rim are sized together: at full swing on the longest string, with his
        // lean added, the rim stops about five units inside the edge of the view on either side.
        val angle = radians(12f * wave(t, SWING) - lean(t))
        val along = Offset(sin(angle), cos(angle))
        val disc = hand + along * length
        limb(hand, disc - along * 18f, MoPropCream, 3.5f)
        gripLine(rig, side(v), MoPropCream, 3.5f, turns = 1)
        drawCircle(rim, 19f, disc)
        drawCircle(hub, 11.5f, disc)
        drawCircle(MoPropWhite, 4.5f, disc)
    }
}

/** A task with the book motif is open for so long that a spider lives in his tip, and he goes cross-eyed watching it bob. */
private object LodgerInHisTip : MoAct("dumb_lodger_in_his_tip", MoOccasion.Dumb, intensity = MoIntensity.Strong) {
    /** Modelled small and drawn this much larger, so its legs still count at the size of a thumbnail. */
    private const val SPIDER = 1.35f

    /** Seconds into its way down at t = 0, so that the still picture has it nearly between his eyes. */
    private const val ON_ITS_WAY = 1.1f

    private fun tempo(v: MoVariant) = v.between(2.6f, 3.6f, salt = 3)

    private fun lingers(v: MoVariant) = v.chance(30, salt = 6)

    /** How far down its thread the spider is, from 0 to 1. Some days it lingers at the bottom. */
    private fun bob(t: Float, v: MoVariant): Float {
        if (!lingers(v)) return pulse(t + ON_ITS_WAY, tempo(v))
        val p = cycle(t + ON_ITS_WAY, tempo(v))
        return ease(p / 0.36f) * (1f - ease((p - 0.62f) / 0.38f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = moIdle(t, energy = 0.5f).copy(
        // Each eye follows a little late, and not equally late, so they are never quite in step.
        leftEye = MoEye(gaze = Offset(1.15f, -1f + 0.9f * bob(t - 0.15f, v)), iris = 0.6f),
        rightEye = MoEye(gaze = Offset(-1.15f, -1f + 0.9f * bob(t - 0.4f, v)), iris = 0.6f),
        brows = MoBrows(MoBrowKind.Raised),
        mouth = MoMouth.Oh(7f),
        tilt = 1.5f * wave(t, tempo(v)),
        // Nothing has moved here for long: his tip stands still, and no small flame grows into the web beside it.
        temper = MoTempers.Calm.copy(tongues = 2f).balancing(),
    )

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        web(t, v, rig)

        val colour = v.of(listOf(MoPropInk, MoPropPurpleDark, MoPropNavy), salt = 1)
        val down = bob(t, v)
        val depth = v.between(68f, 76f, salt = 2)
        // From over his brows all the way down between his pupils, which is what crosses them. It has
        // to travel: a dark thing that only ever sits there is the bridge of a pair of glasses.
        val sp = Offset((rig.leftEye.x + rig.rightEye.x) / 2f + (rig.tip.x - 128f) * 0.3f, rig.leftEye.y - 90f + depth * down)
        limb(rig.tip, sp + Offset(0f, -7f), MoPropSilver, 2f)

        // The legs draw in while it climbs and spread while it lets itself down.
        val curl = ((bob(t - 0.1f, v) - down) * 10f).coerceIn(-1f, 1f)
        val p = cycle(t + ON_ITS_WAY, tempo(v))
        val hello = if (lingers(v)) ease((p - 0.4f) / 0.05f) * (1f - ease((p - 0.56f) / 0.05f)) else 0f
        withTransform({ scale(SPIDER, SPIDER, sp) }) {
            for (legSide in listOf(-1f, 1f)) {
                for (index in 0..3) {
                    val waving = if (legSide > 0f && index == 0) hello else 0f
                    val out = radians(-48f + index * 30f - 40f * waving - 14f * waving * wave(t, 0.3f))
                    val knee = sp + Offset(legSide * cos(out) * 14f, sin(out) * 12f - 2f)
                    val foot = knee + Offset(legSide * (5f - 3f * curl), (8f - 5f * curl) * (1f - waving) - 7f * waving)
                    limb(sp, knee, colour, 2.6f)
                    limb(knee, foot, colour, 2.6f)
                }
            }
            oval(sp, 10f, 9f, colour)
            drawCircle(MoPropWhite, 2.6f, sp + Offset(-3.8f, -1f))
            drawCircle(MoPropWhite, 2.6f, sp + Offset(3.8f, -1f))
        }
    }

    /** A web spun across the crook beside his tip, from its side or the end of his hook to his shoulder. The spots are read off his outline, which cuts the threads off. */
    private fun DrawScope.web(t: Float, v: MoVariant, rig: MoRig) {
        if (!v.chance(60, salt = 4)) return
        val (wall, crook, shoulder) = when (rig.body.kind) {
            MoBodyKind.Tall -> Triple(Offset(133f, 105f), Offset(139f, 146f), Offset(181f, 184f))
            else -> rig.tipEnd.let { Triple(it, it + Offset(-15f, 9f), it + Offset(4f, 38f)) }
        }
        // The web rides on the flame, so it leans with it exactly as the outline under it does. A hook's end has leant already.
        val sway = if (rig.body.kind == MoBodyKind.Tall) moIdle(t, energy = 0.5f).sway else 0f
        val reach = (rig.body.pivot - rig.body.top).coerceAtLeast(1f)
        val onFlame: (Offset) -> Offset = { point ->
            val height = ((rig.body.pivot - point.y) / reach).coerceIn(0f, 1.2f)
            Offset(point.x + sway * height * height, point.y)
        }
        val silk = MoPropSilver.copy(alpha = 0.9f)
        val ends = (0..3).map { index ->
            val across = wall + (shoulder - wall) * (index / 3f)
            // The outer thread sags toward the crook between the two walls it hangs from.
            if (index in 1..2) across + (crook - across) * 0.14f else across
        }
        clipPath(rig.skin, ClipOp.Difference) {
            ends.forEach { limb(onFlame(crook), onFlame(it), silk, 1.6f) }
            for (ring in floatArrayOf(0.5f, 1f)) {
                ends.zipWithNext { from, to ->
                    val a = crook + (from - crook) * ring
                    val b = crook + (to - crook) * ring
                    curve(a, crook + ((a + b) / 2f - crook) * 0.82f, b, silk, 1.6f, onFlame)
                }
            }
        }
    }
}

/** A task with the book motif is open: he points the television remote at the book on its stand, and it will not start. */
private object RemoteForTheBook : MoAct("dumb_remote_for_the_book", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private const val PERIOD = 7.2f
    private const val PRESS = 0.6f
    private const val AGAIN = 3.2f
    private const val ASIDE = 38f

    /** Where he holds the remote: high enough on either body to point down at the book, and before his face. */
    private const val AIM_FROM = 268f
    private const val AIM_OUT = 121f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // The first frame is in the middle of a press.
    private fun seconds(t: Float) = cycle(t, PERIOD, offset = 0.25f / PERIOD) * PERIOD

    /** How far into a press he is, or null between them: three, and two more after the shake. */
    private fun press(sec: Float): Float? = when (sec) {
        in 0f..3 * PRESS -> (sec / PRESS).mod(1f)
        in AGAIN..AGAIN + 2 * PRESS -> ((sec - AGAIN) / PRESS).mod(1f)
        else -> null
    }

    private fun shaking(sec: Float) = track(sec, 1.9f to 0f, 2.1f to 1f, 2.8f to 1f, 3.1f to 0f)

    private fun asking(sec: Float) = track(sec, 4.5f to 0f, 4.9f to 1f, 6.7f to 1f, 7.1f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val sec = seconds(t)
        val ask = asking(sec)
        val shake = shaking(sec)
        val push = press(sec)?.let { sin(it * PI.toFloat()) } ?: 0f
        val shape = MoBodies.of(body)
        // The low one has his eyes hardly above the book, and it is before them once he bends over it.
        val low = body == MoBodyKind.Low
        val facing = s * (if (low) 28f else 34f) * (1f - ask)
        val aiming = Offset(CENTRE + s * (AIM_OUT + 4f * push), AIM_FROM + 6f * push - 10f * shake + 7f * shake * wave(t, 0.17f))
        val remoteArm = MoArm(shape.reachTo(aiming, s, facing), bend = 0.5f)
        // On the belly flame beside his mouth, where an arm in his own colour still shows.
        val tap = abs(sin((sec - 4.9f) / 1.8f * 3f * PI.toFloat()))
        val chinArm = MoArm(lerp(MoArm.Down.reach, Offset(-56f + 3f * tap, 13f - 7f * tap), ask), bend = 0.1f + 0.5f * ask, inFront = true)
        val atTheBook = Offset(s * 0.6f, 0.7f)
        val atTheRemote = Offset(s * 0.7f, -0.2f)
        return moIdle(t, energy = 0.8f).copy(
            // It must be the batteries: he screws up his whole face over it, and then he asks us.
            brows = if (ask > 0.5f) MoBrows(MoBrowKind.Worried, lift = 5f) else MoBrows(MoBrowKind.Flat, skew = 6f),
            mouth = if (ask > 0.5f) MoMouth.Oh(6f) else MoMouth.Pout,
            leftArm = if (s < 0f) remoteArm else chinArm,
            rightArm = if (s < 0f) chinArm else remoteArm,
            facing = facing,
            nod = (if (low) 4f else 12f) * (1f - max(shake, ask)),
            legs = MoLegs(turned = s * 0.3f),
            tilt = s * (3f * (1f - ask) + 1.5f * push),
            offset = Offset(-s * ASIDE, 0f),
        ).eyes(MoEye(gaze = lerp(lerp(atTheBook, atTheRemote, shake), Offset.Zero, ask), scale = 1f + 0.06f * ask, iris = 0.7f + 0.1f * ask))
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val spine = Offset(CENTRE + side(v) * 100f, FEET - BOOK_UP)
        floorShadow(spine.x, 34f, MoPropShadow)
        bookStand(spine)
        withTransform({ translate(spine.x, spine.y) }) { openBook(v.of(BookCovers, salt = 1)) }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val sec = seconds(t)
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        // Pointed down at the book, and held level while he looks at it and while he asks.
        val down = 58f * (1f - max(0.8f * shaking(sec), asking(sec)))
        withTransform({ rotate(s * down, hand); scale(0.95f, 0.95f, hand) }) {
            remote(hand + Offset(s * 24f, 0f), s, v.of(RemoteColours, salt = 3))
            press(sec)?.let { pressed ->
                val front = hand + Offset(s * 57f, 0f)
                for (index in 0..1) {
                    val out = 6f + 16f * pressed + 11f * index
                    val arc = Rect(front - Offset(s * 6f, 0f), out)
                    val strength = sin(pressed * PI.toFloat())
                    drawArc(MoPropSky.copy(alpha = strength), if (s > 0f) -42f else 138f, 84f, false, arc.topLeft, arc.size, style = Stroke(4.5f, cap = StrokeCap.Round))
                }
            }
        }
        grip(rig, s)
    }

    override val ownsTheFloor get() = true
}

internal val dumbActs3: List<MoAct> = listOf(
    WalkingTheRock,
    YoYoSpell,
    LodgerInHisTip,
    RemoteForTheBook,
)
