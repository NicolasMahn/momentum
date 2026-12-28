package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.smoke
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin

/*
 * Cold, part two. He is the Droplet with nothing but his core to hold, and the world around him is
 * no warmer than he is: a flower that has wilted with him, a wind that blows right through.
 */

/** As far as a droplet nods: any further and his mouth goes under the core he holds. */
private const val TO_HIS_CORE = 4f

/** A potted sunflower beside him has drooped the way he has, and now and then lifts its face to the core in his belly as if it were the sun; he turns to it as it rises, and to us when it sags. */
private object ColdFlowerTakesHimForTheSun : MoAct("cold_flower_takes_him_for_the_sun", MoOccasion.Cold, setOf(MoBodyKind.Droplet), MoIntensity.Mild) {
    private const val LIFT_PERIOD = 6.4f
    private const val PETALS = 11

    /** How far he is turned as the two look at each other, and as he looks round at us. Any further, and the arm on its side hides his mouth. */
    private const val TO_THE_FLOWER = 27f
    private const val LOOKS_ROUND = 12f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // Half a period in, so the flower is up and turned to him at t = 0.
    private fun lift(t: Float) = ease(pulse(t + LIFT_PERIOD / 2f, LIFT_PERIOD))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val lift = lift(t)
        val meeting = ease((lift - 0.2f) / 0.6f)
        val gaze = mix(Offset(0f, -0.7f), Offset(side * 0.7f, 0.1f), meeting)
        val facing = side * mix(LOOKS_ROUND, TO_THE_FLOWER, meeting)
        // Once the flower is well up, the mitten on its side slides aside to show it the core.
        val nearArm = mix(coldHug, MoArm(Offset(-44f, 40f), bend = -0.3f, thumb = 0.2f), ease((lift - 0.5f) / 0.5f)).roundTheCore(side, facing)
        val farArm = coldHug.roundTheCore(-side, facing)
        // The near eye dries while the flower is up: its one tear wells up as the sag begins and has
        // faded out by the time the flower rises again, so it never appears or vanishes mid-fall.
        val sag = cycle(t, LIFT_PERIOD, offset = -0.25f)
        val nearEye = MoEye(gaze = gaze, lid = -0.3f, tear = (sag * 2f).takeIf { sag < 0.5f })
        val farEye = MoEye(gaze = gaze, lid = -0.3f, tear = cycle(t, 3.4f))
        return moIdle(t, energy = 0f).copy(
            leftEye = if (side < 0f) nearEye else farEye,
            rightEye = if (side < 0f) farEye else nearEye,
            brows = MoBrows(MoBrowKind.Worried, lift = 5f * lift),
            mouth = MoMouth.Frown(width = mix(11f, 7f, lift)),
            leftArm = if (side < 0f) nearArm else farArm,
            rightArm = if (side < 0f) farArm else nearArm,
            armsInFront = true,
            legs = MoLegs(turned = side * 0.3f),
            facing = facing,
            nod = TO_HIS_CORE * meeting,
            tilt = side * 2f * lift,
            shake = wave(t, 0.11f) * 1.6f * (1f - 0.5f * lift),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = side(v)
        val lift = lift(t)
        // Far enough out that the head, lifted toward him, stays clear of his flank.
        val px = CENTRE + side * 176f
        val (petal, petalDark) = v.of(listOf(MoPropYellow to MoPropYellowDark, MoPropGold to MoPropGoldDark, MoPropOrange to MoPropRed), salt = 1)
        val (pot, potLedge) = if (v.chance(50, salt = 5)) MoPropPurple to MoPropPurpleDark else MoPropTeal to MoPropTealDark

        // The petals it has already lost lie between the pot and his foot.
        for (index in 0 until 1 + v.pick(2, salt = 4)) {
            val fallen = Offset(px - side * (50f + index * 24f), 421f)
            rotate(side * (15f - index * 32f), fallen) { oval(fallen, 11f, 5f, petalDark) }
        }

        // Drooped, the stem arches up and hooks down beside the pot; lifted, it straightens and leans to him.
        val root = Offset(px, 372f)
        val control = mix(Offset(px + side * 6f, 238f), Offset(px + side * 10f, 300f), lift)
        val head = mix(Offset(px - side * 42f, 352f), Offset(px - side * 32f, 262f), lift)
        curve(root, control, head, MoPropGreen, 9f)
        for (index in 0 until 1 + v.pick(2, salt = 3)) {
            val at = along(root, control, head, 0.2f + index * 0.2f)
            val out = if (index == 0) side else -side
            rotate(out * -24f, at) { oval(at + Offset(out * 15f, 0f), 16f, 7.5f, MoPropGreen) }
        }
        floorShadow(px, 38f, MoPropShadow)
        chunk(Offset(px, 400f), 54f, 44f, pot, potLedge, corner = 10f)
        block(Offset(px, 376f), 66f, 14f, pot, corner = 6f)
        sunflower(head, looksAt = Offset(CENTRE, 366f), lift, petal, petalDark)
    }

    /**
     * The flower's face, turned toward [looksAt]: seen a little from the side, so its petals are
     * narrower that way and its middle sits forward of theirs. Drooped, it hangs and looks at the floor.
     */
    private fun DrawScope.sunflower(at: Offset, looksAt: Offset, lift: Float, petal: Color, petalDark: Color) {
        val toSun = looksAt - at
        val aim = mix(Offset(0f, 1f), toSun / toSun.getDistance(), lift)
        val turn = Math.toDegrees(atan2(aim.y, aim.x).toDouble()).toFloat()
        withTransform({ rotate(turn, at); scale(0.72f, 1f, at) }) {
            for ((reach, colour) in listOf(24f to petalDark, 21f to petal)) {
                for (index in 0 until PETALS) {
                    val angle = (index + if (colour == petal) 0.5f else 0f) * 360f / PETALS
                    rotate(angle, at) { oval(at + Offset(reach, 0f), 13f, 7f, colour) }
                }
            }
            drawCircle(MoPropWoodDark, 17f, at + Offset(3f, 0f))
            drawCircle(MoPropBrown, 13f, at + Offset(7f, 0f))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        smoke(rig.tip + Offset(28f, 8f), cycle(t, 3.8f))
    }

    override val ownsTheFloor get() = true
}

/** A gust crosses the picture with dry leaves in it; he leans into it with his mittens clamped on the core, then checks the core and looks back up. */
private object ColdWindAndLeaves : MoAct("cold_wind_and_leaves", MoOccasion.Cold, setOf(MoBodyKind.Droplet)) {
    private const val PERIOD = 5.6f
    private const val GUST = 2.4f
    private const val CHECK = 0.8f

    /** How long he takes to put a foot out, or to put it back. */
    private const val STEP = 0.35f

    // Seconds into the beat at which the wind has died down enough (gust under 0.2) for tears; two
    // of them fit in the lull before it is back.
    private const val CRY_START = 2.2f
    private const val TEAR = 1.8f

    private const val INTO_THE_WIND = 28f
    private const val LOOKS_ROUND = 12f

    // The gust peaks at t = 0, so the first frame is the one that says "wind".
    private const val START = 1.2f / PERIOD

    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** Seconds into the gust's beat; past [GUST] it is the lull. */
    private fun beat(t: Float) = cycle(t, PERIOD, offset = START) * PERIOD

    private fun gust(t: Float) = ease(twitch(t, PERIOD, beat = GUST, offset = START))

    /** The glance down at the core once the wind has dropped. */
    private fun checking(t: Float): Float {
        val since = beat(t) - GUST
        return if (since in 0f..CHECK) ease(sin(since / CHECK * PI.toFloat())) else 0f
    }

    /**
     * The wind takes his tears with it; they only come in the lull. A tear wells up [delay] seconds
     * into it, and only [count] whole tears run, so none is cut off mid-fall when the gust returns.
     */
    private fun lullTear(t: Float, delay: Float, count: Int): Float? {
        val since = (beat(t) - CRY_START).mod(PERIOD) - delay
        return if (since >= 0f && since < TEAR * count) (since / TEAR).mod(1f) else null
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val dir = dir(v)
        val gust = gust(t)
        val push = gust * v.between(0.8f, 1.2f, salt = 4)
        val check = checking(t)
        val viewer = Offset(0f, -0.7f)
        val gaze = viewer + (Offset(-dir * 0.7f, 0f) - viewer) * gust + (Offset(0f, 0.9f) - viewer) * check
        val lidDrop = 0.6f * gust + 0.35f * check
        // Into the wind for as long as it blows, and at the core and at us in the lull.
        val facing = -dir * mix(LOOKS_ROUND, INTO_THE_WIND, ease(gust / 0.6f))
        fun arm(side: Float) = mix(coldHug, MoArm(Offset(-61f, 35f), bend = -0.7f, thumb = 0.2f), gust).roundTheCore(side, facing)
        return moIdle(t, energy = 0f).copy(
            leftEye = MoEye(gaze = gaze, lidDrop = lidDrop, tear = lullTear(t, delay = 0f, count = 2)),
            rightEye = MoEye(gaze = gaze, lidDrop = lidDrop, tear = lullTear(t, delay = TEAR / 2f, count = 1)),
            brows = MoBrows(MoBrowKind.Worried, lift = -3f * gust),
            // His mouth tightens in the wind rather than switching shape, so nothing pops.
            mouth = MoMouth.Frown(width = mix(11f, 7f, gust)),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            armsInFront = true,
            facing = facing,
            nod = TO_HIS_CORE * check,
            sway = dir * 26f * push + wave(t, 0.23f) * 4f * gust,
            tilt = -dir * 4f * push,
            hips = Offset(dir * 5f * gust, 0f),
            legs = (if (dir < 0f) MoLegs(left = bracing(t)) else MoLegs(right = bracing(t))).copy(turned = -dir * 0.3f),
            squash = -0.03f * gust,
            shake = wave(t, 0.11f) * (1.6f + 1.2f * gust),
        )
    }

    /** The foot on the lee side: it steps out as the wind gets hold of him and is back as it lets go. */
    private fun bracing(t: Float): MoLeg {
        val beat = beat(t)
        val out = ease((beat - 0.25f) / STEP)
        val back = ease((beat - (GUST - STEP)) / STEP)
        return MoLeg(lift = 9f * sin(PI.toFloat() * (out - back)), swing = 13f * (out - back))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val dir = dir(v)
        val gust = gust(t)
        val base = rig.tip + Offset(34f + dir * 14f * gust, 8f)
        // The kit's wisp only rises, so it is turned at its base to stream downwind.
        rotate(degrees = dir * 55f * gust, pivot = base) { smoke(base, cycle(t, 3.8f)) }
        for (offset in listOf(0f, 0.5f)) {
            val r = cycle(t, 0.8f, offset)
            oval(rig.tip + Offset(dir * (12f + 60f * r), 4f + 10f * r), 2.6f, 2f, MoPropGreyDark.copy(alpha = (1f - r) * gust))
        }
    }

    // The wind blows behind him: a streak across his head is a scratch on the picture.
    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val gust = gust(t)
        if (gust <= 0f) return
        for ((index, y) in listOf(168f, 246f, 392f).withIndex()) {
            val at = Offset(across(t, v, picture, lag = index * 0.15f, margin = 58f), y)
            val colour = MoPropGrey.copy(alpha = 0.85f * gust * fadeIn(t, lag = index * 0.15f))
            curve(at + Offset(-58f, 0f), at + Offset(-20f, 13f), at + Offset(10f, 0f), colour, 6f)
            curve(at + Offset(10f, 0f), at + Offset(36f, -11f), at + Offset(58f, 2f), colour, 6f)
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val gust = gust(t)
        if (gust <= 0f) return
        val dir = dir(v)
        val w = beat(t) / GUST
        val colours = listOf(MoPropOrange to MoPropWoodDark, MoPropYellowDark to MoPropWoodDark, MoPropRed to MoPropRedDark, MoPropSand to MoPropWood)
        val first = v.pick(colours.size, salt = 3)
        // None of them crosses at eye height or over the core, and none is in front of him at t = 0.
        val lags = listOf(0.28f, 0.22f, 0.36f)
        val heights = listOf(214f, 402f, 132f)
        for (index in 0 until 2 + v.pick(2, salt = 2)) {
            val at = Offset(across(t, v, picture, lag = lags[index], margin = 24f), heights[index] + sin(w * 7f + index) * 12f)
            val (colour, vein) = colours[(first + index) % colours.size]
            val alpha = gust * fadeIn(t, lags[index])
            fading(alpha, Rect(at, 40f)) { leaf(at, degrees = dir * (w * 330f + index * 115f), colour, vein) }
        }
    }

    /** Progress of something that sets off [lag] into the gust and still arrives with it. */
    private fun lagged(t: Float, lag: Float) = ((beat(t) / GUST - lag) / (1f - lag)).coerceIn(0f, 1f)

    private fun fadeIn(t: Float, lag: Float) = ease(lagged(t, lag) * 6f)

    private fun across(t: Float, v: MoVariant, picture: Rect, lag: Float, margin: Float): Float {
        val progress = lagged(t, lag)
        return mix(picture.left + margin, picture.right - margin, if (dir(v) > 0f) progress else 1f - progress)
    }
}

/** A dry leaf with its stalk and vein, turned by [degrees]. */
private fun DrawScope.leaf(at: Offset, degrees: Float, colour: Color, vein: Color) = rotate(degrees, at) {
    val blade = Path().apply {
        moveTo(at.x - 20f, at.y)
        quadraticTo(at.x - 4f, at.y - 19f, at.x + 20f, at.y)
        quadraticTo(at.x - 4f, at.y + 19f, at.x - 20f, at.y)
        close()
    }
    drawPath(blade, colour)
    limb(at + Offset(-28f, 0f), at + Offset(10f, 0f), vein, 3f)
}

/** A point along a quadratic curve, for what sits on a stem. */
private fun along(from: Offset, control: Offset, to: Offset, s: Float): Offset {
    val u = 1f - s
    return from * (u * u) + control * (2f * u * s) + to * (s * s)
}

internal val coldActs2: List<MoAct> = listOf(
    ColdFlowerTakesHimForTheSun,
    ColdWindAndLeaves,
)
