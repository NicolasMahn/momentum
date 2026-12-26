package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSkin
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Out, first part: the Husk does nothing, so every one of these is about something small that still
 * finds him worth being near. Nothing here burns and nothing lights up more than a glint; the spark
 * in his hollow is his. His shell spans x 35..198, his limp arms hang at x 44 and 190 down to y 400,
 * his feet sit at x 66..106 and 126..166, his closed eyes at y 312..324 and his hollow at x 98..134,
 * y 352..400, all of which the props keep clear of.
 */

/** How long one pulse of his spark takes: what breathes beside him breathes with it. */
private const val SPARK_SECONDS = 3.1f

/** A mouse has curled up against his base, because he is still the warmest thing around, and breathes with his spark. */
private object OutMouseAsleep : MoAct("out_mouse_asleep_against_him", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    // Wood stands in for brown: a mouse-sized patch of MoPropBrown all but vanishes on the dark ground.
    private val furs = listOf(MoPropGrey, MoPropSand, MoPropWood)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val fur = v.of(furs, salt = 1)
        // +1 sleeps on his left with its head towards him, -1 on his right.
        val toward = if (v.chance(50, salt = 2)) 1f else -1f
        val curled = v.chance(50, salt = 3)
        val innerEar = v.of(listOf(MoPropPink, MoPropCream), salt = 4)
        val breath = 0.5f + 0.5f * wave(t, SPARK_SECONDS)
        val ear = twitch(t, 6.3f, beat = 0.3f, offset = 0.55f)

        // Drawn facing right with its middle at the origin, and turned toward him.
        withTransform({ translate(if (toward > 0f) -6f else 240f, FEET); scale(toward, 1f, Offset.Zero) }) {
            oval(Offset(6f, 0f), 56f, 5f, MoPropShadow)
            // The tail grows out of its rump and lies along the floor, or curls up behind it.
            val tip = if (curled) Offset(-54f, -34f) else Offset(-92f, -12f)
            curve(Offset(-28f, -8f), Offset(-82f, if (curled) 6f else 4f), tip, MoPropSkin, 5f)
            val ry = 24f + 2.5f * breath
            oval(Offset(0f, -ry), 38f, ry, fur)
            // The head is tucked low at the front and barely rides the breath, so the flank does the breathing.
            val head = Offset(33f, -20f - 0.8f * breath)
            val earAt = head + Offset(-9f, -18f - 3f * ear)
            drawCircle(fur, 12f, earAt)
            drawCircle(innerEar, 7.5f, earAt)
            oval(head, 19f, 16f, fur)
            oval(head + Offset(11f, 4f), 14f, 10f, fur)
            curve(head + Offset(0f, -4f), head + Offset(6f, 3f), head + Offset(12f, -4f), MoPropInk, 3f)
            drawCircle(MoPropPink, 4f, head + Offset(25f, 4f))
            oval(Offset(28f, -4f), 9f, 4.5f, MoPropSkin)
        }
    }

    override val ownsTheFloor get() = true
}

/** A seedling has come up through the ash beside him, and leans toward his spark every time it brightens. */
private object OutSproutLeaning : MoAct("out_sprout_leaning_toward_the_spark", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val green = v.of(listOf(MoPropLeaf, MoPropGrass, MoPropMint), salt = 1)
        val toward = if (v.chance(50, salt = 2)) 1f else -1f
        val third = v.chance(40, salt = 3)
        val height = v.between(30f, 46f, salt = 4)
        // The same wave as his spark: brightest spark, deepest lean, and half way there at t = 0.
        val lean = 0.5f + 0.5f * wave(t, SPARK_SECONDS)

        val base = Offset(if (toward > 0f) 24f else 208f, FEET - 2f)
        floorShadow(base.x, 12f, MoPropShadow)
        // The split seed case it came out of, lying where it fell.
        oval(base + Offset(-6f, 0f), 4f, 2.4f, MoPropSand)
        oval(base + Offset(6f, 0f), 4f, 2.4f, MoPropSand)

        val top = base + Offset(toward * (3f + 14f * lean), -height + 4f * lean)
        curve(base, base + Offset(toward * 1f, -height * 0.62f), top, MoPropGreenDark, 4f)
        // Leaves turn toward the light the way the stem does, a little further than it.
        val turn = 22f * lean
        leaf(top, facing(toward, -145f + turn), 11f, 5f, green)
        leaf(top, facing(toward, -35f + turn), 11f, 5f, green)
        if (third) {
            val lower = base + Offset(toward * (2f + 7f * lean), -height * 0.55f + 2f * lean)
            leaf(lower, facing(toward, -150f + turn * 0.6f), 7.5f, 3.5f, green)
        }
    }

    /** An angle in degrees for a sprout with him on its right, mirrored when he is on its left. */
    private fun facing(toward: Float, degrees: Float): Float = if (toward > 0f) degrees else 180f - degrees

    /** One leaf growing out of [root] in the direction [degrees], rounded at both ends. */
    private fun DrawScope.leaf(root: Offset, degrees: Float, length: Float, half: Float, colour: Color) {
        withTransform({ rotate(degrees, root) }) {
            oval(root + Offset(length, 0f), length, half, colour)
        }
    }

    override val ownsTheFloor get() = true
}

/** A cat has curled up asleep against his side, where the spark still gives off a little warmth. */
private object OutCatWarmSpot : MoAct("out_cat_who_found_the_warm_spot", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    private class Coat(val fur: Color, val shade: Color)

    // Never orange, so nothing about it is mistaken for a piece of him, and never dark: at night that is no cat at all.
    private val coats = listOf(
        Coat(MoPropCream, MoPropSand),
        Coat(MoPropGrey, MoPropGreyDark),
        Coat(MoPropSand, MoPropWood),
        Coat(MoPropWood, MoPropWoodDark),
    )

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val coat = v.of(coats, salt = 1)
        // +1 lies on his left with its head towards him, -1 on his right.
        val toward = if (v.chance(50, salt = 2)) 1f else -1f
        val whiteTip = v.chance(50, salt = 3)
        val twitchingEar = if (v.chance(50, salt = 4)) 1f else -1f
        val earPeriod = v.of(listOf(4.7f, 8.3f), salt = 5)
        val breath = 0.5f + 0.5f * wave(t, SPARK_SECONDS)
        // The tail and the ear keep their own time, so the two never move together.
        val flick = twitch(t, 6.7f, beat = 0.5f, offset = 0.3f)
        val ear = twitch(t, earPeriod, beat = 0.25f, offset = 0.6f)

        val cx = if (toward > 0f) 28f else 204f
        floorShadow(cx, 50f, MoPropShadow)
        val ry = 24f + 2f * breath
        oval(Offset(cx, FEET - ry), 40f, ry, coat.fur)
        // The tail wraps round the front of it, and only its tip ever moves.
        val tip = Offset(cx + toward * 30f, FEET - 9f - 7f * flick)
        curve(Offset(cx - toward * 36f, FEET - 20f), Offset(cx - toward * 6f, FEET + 4f), tip, coat.shade, 10f)
        if (whiteTip) drawCircle(MoPropCream, 5f, tip)

        val head = Offset(cx + toward * 18f, FEET - 41f - 0.8f * breath)
        val earLift = { side: Float -> if (side == twitchingEar) 4f * ear else 0f }
        for (side in listOf(-1f, 1f)) {
            shape(
                coat.shade,
                head.x + side * 3f to head.y - 13f,
                head.x + side * 11f to head.y - 22f - earLift(side),
                head.x + side * 13f to head.y - 8f,
            )
        }
        drawCircle(coat.fur, 16f, head)
        for (eye in listOf(-7f, 7f)) {
            curve(head + Offset(eye - 4.5f, -1f), head + Offset(eye, 4f), head + Offset(eye + 4.5f, -1f), MoPropInk, 2.8f)
        }
        drawCircle(MoPropPink, 2.6f, head + Offset(0f, 6.5f))
    }

    override val ownsTheFloor get() = true
}

/** A line of ants carries an unlit match past his feet, stops in front of his hollow to look up at the spark, and carries on. */
private object OutAntsMatchstick : MoAct("out_ants_and_the_matchstick", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    private const val PERIOD = 16f
    private const val REST_FROM = 0.40f
    private const val REST_TO = 0.55f
    private const val HALF_MATCH = 78f

    /** From the middle of the match back to the end of the last straggler. */
    private const val TAIL = 220f

    /** Where the group is at [u] of the round when it walks left to right. */
    private fun along(u: Float, picture: Rect): Float = when {
        u < REST_FROM -> mix(picture.left - HALF_MATCH - 16f, CENTRE, glide(u / REST_FROM))
        u < REST_TO -> CENTRE
        else -> mix(CENTRE, picture.right + TAIL, glide((u - REST_TO) / (1f - REST_TO)))
    }

    // Has them arriving at his near foot at t = 0, most of the line still on the open floor.
    private const val OFFSET = 0.27f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val stragglers = 1 + v.pick(2, salt = 1)
        val d = if (v.chance(50, salt = 2)) 1f else -1f
        val (ants, legs) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropGrey to MoPropGreyDark, MoPropYellowDark to MoPropWood), salt = 3)
        val youngStraggler = v.chance(50, salt = 4)

        val u = cycle(t, PERIOD, offset = OFFSET)
        val x = CENTRE + d * (along(u, picture) - CENTRE)
        val resting = ramp(u, 0.385f, 0.415f) * (1f - ramp(u, 0.535f, 0.565f))
        val moving = 1f - resting
        val look = ramp(u, 0.43f, 0.46f) * (1f - ramp(u, 0.50f, 0.53f))
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            val step = 0.42f
            val matchY = 395f + 1.8f * wave(t, step) * moving
            // One at either end of the match, with the night between them: closer, they are one brown line.
            ant(Offset(x - d * HALF_MATCH * 0.62f, 411f), d, wave(t, step) * moving, 0f, 1f, ants, legs)
            // Only the lead ant looks up at the spark.
            ant(Offset(x + d * HALF_MATCH * 0.58f, 411f), d, wave(t + 0.17f, step) * moving, look, 1f, ants, legs)
            // Pale wood and a red head: the one thing on this floor that could light a fire.
            val head = Offset(x + d * HALF_MATCH, matchY)
            limb(Offset(x - d * HALF_MATCH, matchY + 3f), head + Offset(0f, 3f), MoPropWood, 8f)
            limb(Offset(x - d * HALF_MATCH, matchY), head, MoPropCream, 8f)
            oval(head + Offset(0f, 2.5f), 13f, 9.5f, MoPropRedDark)
            oval(head, 13f, 9.5f, MoPropRed)

            // The others are behind the match and hurrying, with quicker steps and always a little further back.
            for (index in 0 until stragglers) {
                val lag = 34f + index * 50f + 10f * (0.5f + 0.5f * wave(t - index * 0.6f, 3.7f))
                val hurry = 0.28f + index * 0.03f
                val size = if (youngStraggler && index == stragglers - 1) 0.75f else 1f
                val at = Offset(x - d * (HALF_MATCH + lag), FEET - 13f * size - 2f * abs(wave(t, hurry)) * moving)
                ant(at, d, wave(t, hurry) * moving, 0f, size, ants, legs)
            }
        }
    }

    /** One ant at [at] walking in direction [d]: three beads, two feelers and legs that scissor with [stride]; [look] lifts its head. */
    private fun DrawScope.ant(at: Offset, d: Float, stride: Float, look: Float, size: Float, colour: Color, legs: Color) {
        withTransform({ translate(at.x, at.y); scale(d * size, size, Offset.Zero) }) {
            for ((index, hip) in listOf(-5f, 1f, 7f).withIndex()) {
                val swing = 6f * stride * if (index % 2 == 0) 1f else -1f
                limb(Offset(hip, 2f), Offset(hip * 2.2f + swing, 13f), legs, 3f)
            }
            oval(Offset(-17f, 1f), 13f, 8.5f, colour)
            drawCircle(colour, 7f, Offset.Zero)
            // Looking up lifts the head and tilts the feelers up with it.
            val head = Offset(14f, -1f - 7f * look)
            curve(head + Offset(3f, -6f), head + Offset(6f, -14f - 4f * look), head + Offset(15f - 7f * look, -13f - 7f * look), legs, 2.5f)
            curve(head + Offset(6f, -4f), head + Offset(12f, -10f - 4f * look), head + Offset(20f - 8f * look, -7f - 8f * look), legs, 2.5f)
            drawCircle(colour, 8.5f, head)
            drawCircle(MoPropWhite, 3.8f, head + Offset(3f, -2f))
            drawCircle(MoPropInk, 2.2f, head + Offset(4f, -2f - 1.2f * look))
        }
    }

    override val ownsTheFloor get() = true
}

/** A lost balloon hangs beside him, swings in on a draught, taps his shoulder twice, and drifts back out, as if trying to wake him. */
private object OutLostBalloon : MoAct("out_lost_balloon", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    private const val SWING_SECONDS = 5.5f
    private const val REACH = 46f
    private const val WIDTH = 31f
    private const val HEIGHT = 37f

    /** How far in of the swing it is at [t], from 0 far out to 1 pressing his shoulder. */
    private fun inward(t: Float): Float {
        val phase = cycle(t, SWING_SECONDS)
        // At the inner end of the swing it backs off once and comes again, which is a knock.
        val backOff = 0.4f * ease(1f - abs(phase - 0.25f) / 0.08f)
        return 0.5f + 0.5f * sin(phase * 2f * PI.toFloat()) - backOff
    }

    /** The last stretch of the swing is spent squashing against him rather than moving further in. */
    private const val TOUCH_FROM = 0.82f

    /**
     * The balloon's centre where its flank meets his slope for a hang height [cy]: both slopes are
     * near 45 degrees, so a lower balloon sits further out. The right slope is the collapsed tip's
     * and sits further in than a mirror of the left would, so each side has its own fit.
     */
    private fun contactX(cy: Float, outward: Float): Float =
        if (outward < 0f) 41f - (cy - 238f) * 0.88f else 194f + (cy - 242f) * 0.85f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val colour = v.of(listOf(MoPropRed, MoPropPink, MoPropSky, MoPropYellow, MoPropPurple), salt = 1)
        val outward = if (v.chance(50, salt = 2)) -1f else 1f
        // A tired balloon hangs lower; on his right it hangs lower still, below the fold of his tip.
        val cy = v.between(226f, 240f, salt = 3) + if (outward > 0f) 10f else 0f
        val stringLength = v.between(80f, 105f, salt = 4)

        fun reach(at: Float) = min(inward(at), TOUCH_FROM) / TOUCH_FROM
        val touch = ((inward(t) - TOUCH_FROM) / (1f - TOUCH_FROM)).coerceIn(0f, 1f)
        val rx = WIDTH * (1f - 0.22f * touch)
        val ry = HEIGHT * (1f + 0.12f * touch)
        val contact = contactX(cy, outward)
        // The face towards him stays where it landed while the rest of it squashes outward.
        fun x(at: Float) = contact + outward * REACH * (1f - reach(at))
        val balloon = Offset(x(t) - outward * (WIDTH - rx), cy + 3f * wave(t, 3.7f))

        // Nobody holds the string: it hangs free above the floor, and its loose end lags behind the balloon.
        val knot = balloon + Offset(0f, ry + 6f)
        polyline(MoPropSilver, 3.5f, List(13) { step ->
            val down = step / 12f
            val follow = x(t - 0.7f * down) - x(t)
            knot + Offset(follow + sin(down * 7f - t * 1.7f) * 7f * down, stringLength * down)
        })
        shape(colour, balloon.x to knot.y - 6f, balloon.x - 5f to knot.y + 1f, balloon.x + 5f to knot.y + 1f)
        oval(balloon, rx, ry, colour)
        curve(
            balloon + Offset(-rx * 0.58f, -ry * 0.1f),
            balloon + Offset(-rx * 0.55f, -ry * 0.6f),
            balloon + Offset(-rx * 0.15f, -ry * 0.72f),
            MoPropWhite.copy(alpha = 0.8f),
            6f,
        )
    }

    override val ownsTheFloor get() = true
}

/** An inchworm climbs him like a hill, rears up beside his collapsed tip to look about, finds nothing, and humps down the other side. */
private object OutInchwormExpedition : MoAct("out_inchworm_expedition", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    /** The worm's path, 5 outside his silhouette: floor, hanging arm, slope, tip, slope, arm, floor. */
    private val forward = listOf(
        Offset(-90f, 420f), Offset(14f, 420f), Offset(27f, 407f),
        Offset(26f, 392f), Offset(27f, 372f), Offset(30f, 352f), Offset(30f, 335f),
        Offset(33f, 318f), Offset(38f, 296f), Offset(46f, 278f), Offset(53f, 267f), Offset(60f, 257f),
        Offset(68f, 248f), Offset(76f, 239f), Offset(86f, 229f), Offset(97f, 220f), Offset(108f, 211f),
        Offset(121f, 205f), Offset(133f, 205f), Offset(146f, 210f), Offset(156f, 222f), Offset(158f, 234f),
        Offset(155f, 246f), Offset(167f, 257f), Offset(172f, 263f), Offset(185f, 280f), Offset(196f, 301f),
        Offset(201f, 318f), Offset(203f, 335f), Offset(204f, 352f), Offset(207f, 380f), Offset(203f, 404f),
        Offset(210f, 418f), Offset(224f, 420f), Offset(320f, 420f),
    )
    private val trails = listOf(OutTrail(forward, outward = 1f), OutTrail(forward.reversed(), outward = -1f))

    /** Where it stops to look about: the flat of the top, beside the collapsed tip. */
    private val summit = Offset(121f, 205f)

    /** Where the first frame finds it, mid-arch on his shoulder. */
    private val shoulders = listOf(Offset(60f, 257f), Offset(185f, 280f))

    private const val THIN = 32f
    private const val WIDTH = 16f
    private const val LIFT_SECONDS = 0.6f
    private const val SWAY_SECONDS = 1.3f

    private class Gait(val stride: Float, val seconds: Float)

    private val gaits = listOf(Gait(26f, 1.7f), Gait(32f, 1.5f), Gait(38f, 1.3f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val (colour, stripe) = v.of(listOf(MoPropLeaf to MoPropGreenDark, MoPropMint to MoPropTealDark, MoPropYellow to MoPropYellowDark), salt = 1)
        val way = v.pick(2, salt = 2)
        val sways = 1 + v.pick(3, salt = 3)
        val gait = v.of(gaits, salt = 4)
        val trail = trails[way]

        val stride = gait.stride
        val extraFloor = forward.first().x - picture.left + THIN + stride
        val strides = floor((trail.total + 2f * extraFloor) / stride) + 1f
        val topStride = floor((extraFloor + trail.along(summit)) / stride)
        val swayTime = 2f * LIFT_SECONDS + sways * SWAY_SECONDS
        val loop = strides * gait.seconds + swayTime
        val start = (floor((extraFloor + trail.along(shoulders[way])) / stride) + 0.85f) * gait.seconds
        val time = cycle(t, loop, offset = start / loop) * loop

        // The stride clock stops while it looks about, then picks up where it left off.
        val atTop = ((time - topStride * gait.seconds) / swayTime).coerceIn(0f, 1f) * swayTime
        val striding = (time - atTop) / gait.seconds
        val step = floor(striding)
        val phase = striding - step
        // The front reaches out first, then the rear is drawn up after it into an arch.
        val rear = trail.at(step * stride - extraFloor + if (phase < 0.5f) 0f else stride * ease(phase * 2f - 1f))
        val frontS = step * stride - extraFloor + THIN + if (phase < 0.5f) stride * ease(phase * 2f) else stride
        val front = trail.at(frontS)
        val span = (front - rear).getDistance()
        val normal = trail.normal(frontS - THIN / 2f, over = THIN)
        val arch = max(THIN + stride - span, 0f) * 0.75f
        val crawlControl = (rear + front) / 2f + normal * (2f * arch)

        // Rearing up: the head lifts off him and sways like a periscope, then settles back down.
        val lift = ramp(atTop, 0f, LIFT_SECONDS) * (1f - ramp(atTop, swayTime - LIFT_SECONDS, swayTime))
        val sway = if (atTop > LIFT_SECONDS && atTop < swayTime - LIFT_SECONDS) 0.55f * sin((atTop - LIFT_SECONDS) / SWAY_SECONDS * 2f * PI.toFloat()) else 0f
        val direction = trail.direction(frontS - THIN / 2f, over = THIN)
        val up = trail.normal(trail.along(summit))
        val raisedHead = rear + (up * cos(sway) + direction * sin(sway)) * (THIN + stride) * 0.8f
        val raisedControl = rear + up * (THIN + stride) * 0.55f
        val head = mix(front, raisedHead, lift)
        val control = mix(crawlControl, raisedControl, lift)

        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            polyline(colour, WIDTH, (0..14).map { i -> quad(rear, control, head, i / 14f) })
            for (ring in listOf(0.2f, 0.4f, 0.6f)) drawCircle(stripe, 5f, quad(rear, control, head, ring))
            face(head, ahead = direction, above = normal, colour, stripe)
        }
    }

    /** A head larger than the body, with an eye and two feelers, or all that climbs him is a coloured hook. */
    private fun DrawScope.face(at: Offset, ahead: Offset, above: Offset, colour: Color, feelers: Color) {
        for (lean in listOf(0.1f, 0.9f)) {
            val tip = at + above * 21f + ahead * (12f * lean)
            limb(at + above * 6f, tip, feelers, 3f)
            drawCircle(feelers, 3.5f, tip)
        }
        drawCircle(colour, 12f, at)
        drawCircle(MoPropWhite, 5.5f, at + ahead * 4f + above * 3f)
        drawCircle(MoPropInk, 3f, at + ahead * 5.5f + above * 3f)
    }

    private fun quad(a: Offset, c: Offset, b: Offset, s: Float): Offset {
        val r = 1f - s
        return a * (r * r) + c * (2f * r * s) + b * (s * s)
    }
}

/** A path along his silhouette by arc length, with the normal that points away from him. */
private class OutTrail(private val points: List<Offset>, private val outward: Float) {
    private val marks: List<Float> = points.zipWithNext { a, b -> (b - a).getDistance() }.runningFold(0f) { sum, d -> sum + d }
    val total: Float = marks.last()

    /** The arc length of the point on the path nearest to [near]. */
    fun along(near: Offset): Float = points.indices.minByOrNull { (points[it] - near).getDistance() }?.let { marks[it] } ?: 0f

    private fun segment(s: Float): Int {
        val clamped = s.coerceIn(0f, total)
        var index = 0
        while (index < marks.size - 2 && marks[index + 1] < clamped) index++
        return index
    }

    fun at(s: Float): Offset {
        if (s < 0f) return points.first() + Offset(outward * s, 0f)
        if (s > total) return points.last() + Offset(outward * (s - total), 0f)
        val i = segment(s)
        val length = marks[i + 1] - marks[i]
        val share = if (length > 0f) ((s.coerceIn(0f, total) - marks[i]) / length).coerceIn(0f, 1f) else 0f
        return points[i] + (points[i + 1] - points[i]) * share
    }

    /** Which way the path runs at [s], taken [over] a stretch of it, so it turns smoothly past a corner. */
    fun direction(s: Float, over: Float = 1f): Offset {
        val d = at(s + over / 2f) - at(s - over / 2f)
        val length = d.getDistance()
        return if (length > 0f) d / length else Offset(1f, 0f)
    }

    fun normal(s: Float, over: Float = 1f): Offset {
        val d = direction(s, over)
        return Offset(d.y, -d.x) * outward
    }
}

private fun mix(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount

private fun mix(from: Offset, to: Offset, amount: Float): Offset = from + (to - from) * amount

private fun ramp(x: Float, from: Float, to: Float): Float = if (to <= from) 0f else ease((x - from) / (to - from))

/** 0 to 1 at a steady pace with a soft start and stop, for anything that walks somewhere and halts. */
private fun glide(s: Float): Float {
    val soft = 0.15f
    val c = s.coerceIn(0f, 1f)
    val distance = when {
        c < soft -> c * c / (2f * soft)
        c > 1f - soft -> (1f - soft) - (1f - c) * (1f - c) / (2f * soft)
        else -> c - soft / 2f
    }
    return distance / (1f - soft)
}

internal val outActs1: List<MoAct> = listOf(
    OutMouseAsleep,
    OutSproutLeaning,
    OutCatWarmSpot,
    OutAntsMatchstick,
    OutLostBalloon,
    OutInchwormExpedition,
)
