package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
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
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.nodsDown
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Festive, part one: the season happens around him, and every one of these is about the one thing a
 * living flame gets wrong about it. The timings are written as parts of a fixed loop, so the whole
 * act is one cycle and the rest beat is plainly visible in it.
 */

/** One smooth bump of [height], from nothing at [from] up and back down over [span]. */
private fun hump(x: Float, from: Float, span: Float, height: Float): Float {
    val k = (x - from) / max(span, 0.001f)
    return if (k > 0f && k < 1f) height * sin(k * PI.toFloat()) else 0f
}

/** A quadratic run of something: a cord, a rope, a string of lights, and where its parts sit on it. */
private class Strand(val from: Offset, val control: Offset, val to: Offset) {
    fun at(u: Float): Offset = lerp(lerp(from, control, u), lerp(control, to, u), u)
}

private fun DrawScope.strand(s: Strand, colour: Color, width: Float) = curve(s.from, s.control, s.to, colour, width)

// ------------------------------------------------------------------------------------------------

/** A snowman has chosen to stand beside him: Mo leans away and cannot look away, winces at every drip, and has a guilty look for us. */
private object SorryIAmWarm : MoAct("festive_sorry_i_am_warm", MoOccasion.Festive, intensity = MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun period(v: MoVariant) = v.between(2.6f, 4.0f, salt = 5)

    /** After every second drip, once it is in the puddle, he looks round at us. */
    private fun guilty(t: Float, v: MoVariant) = track(cycle(t, 2f * period(v)), 0.27f to 0f, 0.33f to 1f, 0.45f to 1f, 0.52f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val figure = MoBodies.of(body)
        val guilty = guilty(t, v)
        val facing = s * mix(27f, 10f, guilty)
        // The wince and the drip run off one period, so he flinches exactly as the drop lets go.
        val wince = twitch(t, period(v), beat = 0.6f, offset = 0.75f)
        val idle = moIdle(t, energy = 0.7f)
        val eye = MoEye(gaze = mix(Offset(s * 0.6f, 0.6f), Offset(-s * 0.2f, 0f), guilty), iris = 0.76f - 0.18f * wince)
        // Far enough across that the mittens land on the bright belly, where they can be seen at all. The far one goes under his mouth.
        fun tucked(side: Float): MoArm {
            val low = if (side == s) mix(36f, 24f, guilty) else 22f
            return MoArm(figure.reachTo(Offset(CENTRE + side * 34f + 0.6f * facing, figure.shoulderY + low), side, facing), bend = 0.45f, thumb = 0.2f)
        }
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 3f * max(wince, guilty)),
            mouth = MoMouth.Smile(width = 11f, depth = 8f - 6f * wince),
            leftArm = tucked(-1f),
            rightArm = tucked(1f),
            armsInFront = true,
            facing = facing,
            offset = Offset(-s * 20f, 0f),
            tilt = -s * (5f + 3f * wince),
            squash = idle.squash - 0.015f * wince,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val x = CENTRE + s * 118f
        // Everything that has melted is on the near side, the one turned toward Mo.
        val n = -s
        val c = cycle(t, period(v), offset = 0.35f)
        val ripple = if (c > 0.85f) sin((c - 0.85f) / 0.15f * PI.toFloat()) else 0f
        val scarf = v.of(listOf(MoPropRed, MoPropTeal, MoPropPurple, MoPropPink), salt = 2)
        val head = Offset(x + n * 3f, 340f)

        floorShadow(x, 38f, MoPropShadow)
        oval(Offset(x + n * 26f, FEET - 1f), 22f + 3f * ripple, 5.5f, MoPropWater)

        drawCircle(MoPropSilver, 32f, Offset(x, 397f))
        drawCircle(MoPropSnow, 32f, Offset(x, 393f))
        oval(Offset(x + n * 26f, 412f), 18f, 12f, MoPropSnow)
        drawCircle(MoPropSnow, 21f, head)
        curve(Offset(x + n * 23f, 374f), Offset(x + n * 30f, 390f), Offset(x + n * 23f, 406f), MoPropWhite, 4f)

        limb(Offset(x + s * 26f, 382f), Offset(x + s * 36f, 358f), MoPropWoodDark, 4.5f)
        if (v.chance(50, salt = 4)) {
            limb(Offset(x + n * 28f, 384f), Offset(x + n * 40f, 400f), MoPropWoodDark, 4.5f)
        } else {
            limb(Offset(x + n * 28f, 380f), Offset(x + n * 42f, 370f), MoPropWoodDark, 4.5f)
        }

        block(Offset(x, 362f), 46f, 10f, scarf, corner = 5f)
        block(Offset(x + s * 18f, 376f), 10f, 20f, scarf, corner = 5f)
        repeat(2 + v.pick(2, salt = 3)) { index -> drawCircle(MoPropCharcoal, 3.5f, Offset(x, 380f + index * 14f)) }

        drawCircle(MoPropInk, 3.5f, head + Offset(-8f, -6f))
        drawCircle(MoPropInk, 3.5f, head + Offset(8f, -6f))
        curve(head + Offset(-7f, 7f), head + Offset(0f, 13f), head + Offset(7f, 7f), MoPropInk, 3f)
        carrot(root = head + Offset(s * 1.5f, 0.5f), tip = head + Offset(s * 9.5f, 2f))

        // The drop swells on his shoulder, lets go, and lands in the puddle it has been making all day.
        val hang = Offset(x + n * 22f, 372f)
        when {
            c < 0.6f -> drop(hang, 6.5f * ease(c / 0.5f), MoPropWater)
            c < 0.85f -> drop(Offset(hang.x, hang.y + ease((c - 0.6f) / 0.25f) * 36f), 6.5f, MoPropWater)
        }
    }

    /**
     * Drawn as its own outline, not with `shape`: the stroke that rounds a shape's corners makes
     * it five units longer and taller, which on a nose this small is most of the nose.
     */
    private fun DrawScope.carrot(root: Offset, tip: Offset) {
        val thick = 2.8f
        val thin = 0.9f
        val taper = Path().apply {
            moveTo(root.x, root.y - thick)
            lineTo(tip.x, tip.y - thin)
            lineTo(tip.x, tip.y + thin)
            lineTo(root.x, root.y + thick)
            close()
        }
        drawCircle(MoPropOrange, thick, root)
        drawCircle(MoPropOrange, thin, tip)
        drawPath(taper, MoPropOrange)
    }

    override val ownsTheFloor get() = true
}

// ------------------------------------------------------------------------------------------------

/** The lights are wound round him and plugged into nothing: he squeezes the loose end and they run. */
private object PluggedIntoHimself : MoAct("festive_plugged_into_himself", MoOccasion.Festive) {
    private const val PERIOD = 2.6f
    private const val BULBS = 10

    /** Ten bulbs and three bulbs' worth of dark rest, which is what the head of the run counts out. */
    private const val RUN = 13f

    private fun hand(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun tail(v: MoVariant) = if (v.chance(30, salt = 3)) 1f else 3f

    private fun deadBulb(v: MoVariant) = v.chance(20, salt = 5)

    private fun colours(v: MoVariant): List<Pair<Color, Color>> = when (v.pick(3, salt = 2)) {
        0 -> listOf(MoPropGold to MoPropGoldDark)
        1 -> listOf(MoPropRed to MoPropRedDark, MoPropGreen to MoPropGreenDark)
        else -> listOf(
            MoPropRed to MoPropRedDark,
            MoPropYellow to MoPropYellowDark,
            MoPropBlue to MoPropBlueDark,
            MoPropPink to MoPropPinkDark,
        )
    }

    /**
     * The lead from his mitten and the two turns round his base, which is also where the bulbs sit.
     * The turns run on past his sides, where they are cut off along his outline as they go round him.
     */
    private fun strands(mouth: Offset, grip: Offset, h: Float): List<Strand> {
        val span = FEET - mouth.y
        val lead = Strand(
            grip + Offset(-h * 8f, 2f),
            Offset(mouth.x + h * 104f, mouth.y + span * 0.02f),
            Offset(mouth.x + h * 78f, mouth.y + span * 0.21f),
        )
        val turnOne = Strand(lead.to, Offset(mouth.x, mouth.y + span * 0.43f), Offset(mouth.x - h * 112f, mouth.y + span * 0.30f))
        val turnTwo = Strand(
            Offset(mouth.x - h * 112f, mouth.y + span * 0.34f),
            Offset(mouth.x, mouth.y + span * 0.73f),
            Offset(mouth.x + h * 112f, mouth.y + span * 0.34f),
        )
        return listOf(lead, turnOne, turnTwo)
    }

    private fun bulbAt(strands: List<Strand>, index: Int): Offset = when {
        index <= 0 -> strands[0].at(0.6f)
        index <= 4 -> strands[1].at((index - 0.5f) / 4f)
        else -> strands[2].at(0.23f + (index - 5) * 0.135f)
    }

    /** Where his mitten holds the loose end, which the pose needs before there is a rig to ask. */
    private fun grip(body: MoBodyKind, h: Float, squeeze: Float): Offset {
        val shape = MoBodies.of(body)
        return Offset(CENTRE + h * (shape.shoulderHalf + 40f), shape.shoulderY - 30f - 6f * squeeze)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 1.1f)
        val h = hand(v)
        val squeeze = twitch(t, PERIOD, beat = 0.3f, offset = 0.5f)
        val head = cycle(t, PERIOD, offset = 0.5f) * RUN
        val lead = head.toInt()
        val shape = MoBodies.of(body)
        // He looks down at himself for as long as they run, and up at us in the dark.
        val admiring = track(head, 0f to 0f, 2f to 1f, BULBS - 1.5f to 1f, BULBS + 0.5f to 0f)
        val eye = if (lead < BULBS) {
            val at = bulbAt(strands(shape.mouth, grip(body, h, squeeze), h), lead)
            MoEye(gaze = Offset(((at.x - CENTRE) / 100f).coerceIn(-1f, 1f), 0.8f))
        } else {
            MoEye(shape = MoEyeShape.Happy)
        }
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            // The one bulb that never lights holds his eye a moment longer than the others.
            brows = if (deadBulb(v) && lead == 7) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = if (body == MoBodyKind.Low) MoMouth.Smile(width = 10f, depth = 4f) else MoMouth.Grin(open = mix(0.7f, 0.5f, admiring)),
            leftArm = if (h < 0f) MoArm(Offset(40f, -30f - 6f * squeeze), bend = 0.35f) else MoArm.Hip,
            rightArm = if (h > 0f) MoArm(Offset(40f, -30f - 6f * squeeze), bend = 0.35f) else MoArm.Hip,
            // The run goes across him, back and across again, and so does his face.
            facing = h * 8f * track(head, 0f to 0f, 1.5f to 1f, 4.5f to -1f, BULBS - 0.5f to 1f, BULBS + 1f to 0f),
            nod = (if (body == MoBodyKind.Low) 4f else 8f) * admiring,
            flare = 6f * squeeze,
            squash = idle.squash + 0.02f * squeeze,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colours = colours(v)
        val round = v.chance(50, salt = 4)
        val h = hand(v)
        val head = cycle(t, PERIOD, offset = 0.5f) * RUN
        val grip = if (h < 0f) rig.leftHand else rig.rightHand
        // They stay on his belly, whichever way he tips his face.
        val strands = strands(rig.body.mouth, grip, h)
        strand(strands[0], MoPropGreenDark, 4f)
        clipPath(rig.skin) { strands.drop(1).forEach { strand(it, MoPropGreenDark, 4f) } }
        // It stands out of his fist, prongs up.
        val plug = grip + Offset(0f, -22f)
        for (dx in listOf(-4f, 4f)) {
            limb(plug + Offset(dx, -5f), plug + Offset(dx, -13f), MoPropSilver, 3.5f)
        }
        chunk(plug, 16f, 13f, MoPropGrey, MoPropGreyDark, corner = 3f, drop = 2f)
        grip(rig, h)
        val litCount = if (rig.body.kind == MoBodyKind.Low) 1f else tail(v)
        for (index in 0 until BULBS) {
            val (bright, dark) = colours[index % colours.size]
            val lit = head - index >= 0f && head - index < litCount && !(deadBulb(v) && index == 7)
            bulb(bulbAt(strands, index), lit, bright, dark, round)
        }
    }

    private fun DrawScope.bulb(at: Offset, lit: Boolean, bright: Color, dark: Color, round: Boolean) {
        block(at, 6f, 4f, MoPropGrey, corner = 1.5f)
        val centre = at + Offset(0f, 7f)
        // A lit bulb swells a little, which is what makes the run read at the size of a thumbnail.
        val swell = if (lit) 1.3f else 1f
        val rx = (if (round) 7f else 6.5f) * swell
        val ry = (if (round) 7f else 8.5f) * swell
        oval(centre, rx, ry, if (lit) bright else dark)
        if (lit) drawCircle(MoPropWhite, 2.4f, centre + Offset(-rx * 0.42f, -ry * 0.36f))
    }

    override val sparkles get() = false
}

// ------------------------------------------------------------------------------------------------

/** A present is sitting right there: he lifts the lid a crack, goes starry, sees us, and whistles it off. */
private object OneLittlePeek : MoAct("festive_one_little_peek", MoOccasion.Festive) {
    private const val PERIOD = 5.6f

    /** When the lid claps shut and he sees us, and when he has thought of whistling. */
    private const val CAUGHT = 0.5f
    private const val WHISTLES = 0.62f

    /** How far he stands aside, so that his arm has room between him and the box. */
    private const val ASIDE = 30f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun boxX(v: MoVariant) = CENTRE + side(v) * 120f

    /** How far the lid is up: eased open, held, and clapped shut, so it is 0 at both ends of the loop. */
    private fun peek(t: Float, v: MoVariant): Float {
        val c = cycle(t, PERIOD, offset = 0.3f)
        val open = ease((c - 0.15f) / 0.1f) * (1f - ease((c - CAUGHT) / 0.05f))
        // A greedy day: the lid dips halfway and comes back up in the middle of the peek.
        return if (v.chance(30, salt = 5)) open * (1f - 0.5f * hump(c, 0.30f, 0.08f, 1f)) else open
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val c = cycle(t, PERIOD, offset = 0.3f)
        val peek = peek(t, v)
        val idle = moIdle(t)
        val shape = MoBodies.of(body)
        // Bent over the box, caught by us, turned away as if there were none, and drawn back to it.
        val facing = s * track(c, CAUGHT to 45f, 0.545f to 0f, WHISTLES to 0f, 0.7f to -30f, 0.89f to -30f, 1f to 45f)
        // By the near edge of the lid, and up with it.
        val lid = Offset(CENTRE + s * (shape.shoulderHalf + ASIDE + 7f - 5f * peek), shape.shoulderY + 30f - 11f * peek)
        val reach = MoArm(shape.reachTo(lid, s, facing), bend = 0.35f, hold = MoHold.Pinched)
        val pose = idle.copy(
            offset = Offset(-s * ASIDE, 0f),
            // Half turned to the box all along: the rest of him comes and goes, his feet do not.
            legs = MoLegs(turned = s * 0.3f),
            facing = facing,
            nod = body.nodsDown(track(c, 0f to 10f, 0.15f to 20f, CAUGHT to 20f, 0.545f to 0f, WHISTLES to 0f, 0.7f to -10f, 0.89f to -10f, 1f to 10f), most = 9f),
            leftArm = if (s < 0f) reach else MoArm.Down,
            rightArm = if (s > 0f) reach else MoArm.Down,
        )
        return when {
            // Innocence, the rest beat: he looks the other way and whistles, leaning off the box,
            // with the mitten still on the lid. The free hand eases to his hip and back.
            c >= WHISTLES -> {
                // His eyes creep back before the rest of him does, already the temptation of the next round.
                val back = ease((c - 0.81f) / 0.07f)
                val look = MoEye(gaze = mix(Offset(-s * 0.8f, -0.5f), Offset(s * 0.9f, 0.5f), back), lidDrop = 0.35f * (1f - back))
                val hip = ease((c - WHISTLES) / 0.08f) * (1f - ease((c - 0.84f) / 0.06f))
                val free = MoArm(Offset(mix(4f, -6f, hip), mix(36f, 30f, hip)), bend = mix(0.1f, 0.75f, hip))
                pose.copy(
                    leftEye = look,
                    rightEye = look,
                    mouth = MoMouth.Whistle,
                    leftArm = if (s < 0f) pose.leftArm else free,
                    rightArm = if (s > 0f) pose.rightArm else free,
                    sway = idle.sway - s * 4f * hip,
                )
            }
            c >= CAUGHT -> pose.copy(
                leftEye = MoEye(iris = 0.45f),
                rightEye = MoEye(iris = 0.45f),
                mouth = MoMouth.Flat(12f),
                squash = idle.squash - 0.03f * sin(((c - CAUGHT) / 0.06f).coerceAtMost(1f) * PI.toFloat()),
            )
            c >= 0.15f -> pose.copy(
                leftEye = MoEye(shape = MoEyeShape.Star),
                rightEye = MoEye(shape = MoEyeShape.Star),
                brows = MoBrows(MoBrowKind.Raised, lift = 4f),
                mouth = MoMouth.Grin(open = 0.5f, tongue = false),
            )
            else -> {
                val look = MoEye(gaze = Offset(s * 0.9f, 0.5f))
                pose.copy(
                    leftEye = look,
                    rightEye = look,
                    brows = MoBrows(MoBrowKind.Raised, skew = 5f),
                    mouth = MoMouth.Oh(5f),
                )
            }
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(boxX(v), 34f, MoPropShadow)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        // The box stays where it is while he stands aside.
        val x = boxX(v) + s * ASIDE
        val peek = peek(t, v)
        val (paper, paperDark, ribbon) = v.of(
            listOf(
                Triple(MoPropRed, MoPropRedDark, MoPropGold),
                Triple(MoPropTeal, MoPropTealDark, MoPropPink),
                Triple(MoPropPurple, MoPropPurpleDark, MoPropYellow),
            ),
            salt = 2,
        )
        // Where the lid rests when the box is shut, which is also where the mitten finds it.
        val top = rig.body.shoulderY + 45f
        val height = FEET - top - 5f

        chunk(Offset(x, (top + FEET) / 2f), 58f, height, paper, paperDark)
        block(Offset(x, (top + FEET) / 2f), 10f, height, ribbon, corner = 2f)
        when (v.pick(3, salt = 3)) {
            1 -> repeat(6) { index ->
                drawCircle(ribbon, 3f, Offset(x - 20f + (index % 3) * 20f, top + 12f + (index / 3) * 18f))
            }
            2 -> repeat(3) { index -> block(Offset(x - 18f + index * 18f, (top + FEET) / 2f), 5f, height, ribbon, corner = 2f) }
        }
        if (peek > 0.01f) block(Offset(x - s * 3f, top - 4.5f * peek), 52f, 9f * peek, MoPropInk, corner = 3f)

        // The lid hinges on its outer end, so the crack opens on the side his mitten is on.
        withTransform({ rotate(s * 16f * peek, Offset(x + s * 31f, top - 7f)) }) {
            chunk(Offset(x, top - 7f), 62f, 14f, paper, paperDark, corner = 6f)
            block(Offset(x, top - 7f), 10f, 14f, ribbon, corner = 2f)
            val bow = Offset(x + s * 13f, top - 16f)
            oval(bow + Offset(-8f, -2f), 10f, 7f, ribbon)
            oval(bow + Offset(8f, -2f), 10f, 7f, ribbon)
            drawCircle(ribbon, 5f, bow)
        }
        grip(rig, s)

        val glint = v.of(listOf(MoPropGold, MoPropYellow, MoPropWhite), salt = 4)
        repeat(3) { index ->
            val rise = cycle(t, 1.1f, offset = index * 0.33f + 0.2f)
            // They leave the crack and drift up and outward, away from his face.
            val at = Offset(x + s * (-8f + index * 8f + rise * 16f), top - 8f - rise * 70f)
            sparkle(at, 11f, 1f, glint.copy(alpha = peek * (1f - rise)))
        }
    }

    override val ownsTheFloor get() = true
}

// ------------------------------------------------------------------------------------------------

/** Down the hill on his sled with the wind in his face, until he turns to beam at us: so he never sees the bump coming. */
private object SledHeadOn : MoAct(
    "festive_sled_head_on",
    MoOccasion.Festive,
    bodies = setOf(MoBodyKind.Tall),
    intensity = MoIntensity.Strong,
) {
    private const val PERIOD = 4f

    /** How steep the hill is, in degrees, and where its snow lies under the middle of him. */
    private const val SLOPE = 5f
    private const val SNOW_Y = 409f

    /** How far the seat holds him above the snow, and how fast the hill slides by under it. */
    private const val SEAT = 45f
    private const val SPEED = 430f

    /** He sits this far behind the middle of the sled, with his feet out in front of him: the near one here, the far one there. */
    private const val SITS_BACK = 16f
    private const val NEAR_FOOT = 58f
    private const val FAR_FOOT = 84f

    /** From one tree to the next; they stand further off than the bumps and pass by slower. */
    private const val TREE_GAP = 190f
    private const val TREE_SPEED = 170f

    /** Which way is downhill. */
    private fun way(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** When a bump reaches the nose of his sled, as a share of the loop, and how big it is. */
    private fun bumps(v: MoVariant) = if (v.chance(35, salt = 3)) listOf(0f to 1f, 0.56f to 0.5f) else listOf(0f to 1f)

    private fun beat(t: Float) = cycle(t, PERIOD, offset = 0.5f)

    private fun air(t: Float, v: MoVariant): Float =
        bumps(v).sumOf { (at, size) -> hump(beat(t), at, 0.14f + 0.08f * size, size).toDouble() }.toFloat()

    private fun land(t: Float, v: MoVariant): Float =
        bumps(v).sumOf { (at, size) -> hump(beat(t), at + 0.14f + 0.08f * size, 0.11f, size).toDouble() }.toFloat()

    /** How the sled lies: along the hill, with its nose up while it is in the air. */
    private fun tilt(t: Float, v: MoVariant) = way(v) * (SLOPE - 8f * air(t, v) + wave(t, 0.31f) * 0.5f)

    private fun height(t: Float, v: MoVariant) = 30f * air(t, v)

    /** From 0, his eyes on the way, to 1, his face to us: the moment before the big bump, which turns him back in the air. */
    private fun glance(t: Float) = track(beat(t), 0f to 1f, 0.08f to 0f, 0.74f to 0f, 0.82f to 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = way(v)
        val b = beat(t)
        val air = air(t, v)
        val tilt = tilt(t, v)
        val idle = moIdle(t, energy = 1.8f)
        val glance = glance(t)
        val shape = MoBodies.of(body)
        val facing = d * mix(48f, 12f, glance)
        val flying = air > 0.05f
        val gaze = Offset(d * 0.5f * (1f - glance), 0f)
        val eye = when {
            flying -> MoEye(iris = 0.5f, scale = 1.05f, gaze = gaze)
            b > 0.88f -> MoEye(shape = MoEyeShape.Happy)
            else -> MoEye(gaze = gaze)
        }
        // One mitten has the rope, the other is up in the wind: nobody rides like that who is afraid.
        val shoulder = shape.shoulderY
        val rope = MoArm(shape.reachTo(Offset(CENTRE + d * 128f, shoulder + 4f), d, facing), bend = 0.15f)
        val thrown = MoArm(shape.reachTo(Offset(CENTRE - d * 112f, shoulder - 72f + 5f * wave(t, 0.4f) - 10f * air), -d, facing), bend = 0.25f)
        val lean = tilt * PI.toFloat() / 180f
        // His feet lie on the seat, so the one further down the hill is lower by as much as the seat is.
        fun foot(side: Float): MoLeg {
            val ahead = if (side == d) FAR_FOOT else NEAR_FOOT
            // A swing counts outward from where the foot is when he sits turned like this, 15 to its side of his middle.
            return MoLeg(lift = -6f + 10f * air - d * ahead * sin(lean), swing = side * d * (ahead - 6f) - 15f)
        }
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (flying) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
            mouth = if (flying) MoMouth.Oh(9f) else MoMouth.Grin(open = 1f),
            leftArm = if (d < 0f) rope else thrown,
            rightArm = if (d < 0f) thrown else rope,
            // They stay on the seat, pointing down the hill, when only the rest of him turns to us.
            legs = MoLegs(foot(-1f), foot(1f), sitting = true, turned = d),
            facing = facing,
            nod = 5f * (1f - glance),
            // The wind of the ride lays his flame back; in the air it lets go of him for a moment.
            sway = idle.sway - d * (42f + 4f * wave(t, 0.23f) - 22f * air),
            flare = -8f + 3f * wave(t, 0.12f) + 8f * air,
            squash = -0.02f + 0.05f * air - 0.07f * land(t, v),
            tilt = tilt,
            // Seated square on the sled, which turns under him about the point on the snow below its middle.
            offset = Offset(SEAT * sin(lean) - d * SITS_BACK * cos(lean), -SEAT * cos(lean) - d * SITS_BACK * sin(lean) - height(t, v)),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val d = way(v)
        val middle = Offset(CENTRE, FEET)
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            hill(t, v, picture)
            withTransform({
                translate(0f, -height(t, v))
                rotate(tilt(t, v), middle)
                scale(d, 1f, middle)
            }) { sled(v) }
            spray(t, v)
        }
    }

    private fun DrawScope.hill(t: Float, v: MoVariant, picture: Rect) {
        val d = way(v)
        rotate(d * SLOPE, Offset(CENTRE, FEET)) {
            trees(t, v, picture)
            val far = picture.width
            drawRect(MoPropSnow, Offset(CENTRE - far, SNOW_Y), Size(2f * far, FEET))
            repeat(4) { index ->
                // The tracks of the hill rushing by, uphill and out of the picture.
                val along = cycle(t, 0.9f, offset = index * 0.25f)
                val x = CENTRE + d * far * (0.65f - 1.3f * along)
                limb(Offset(x, SNOW_Y + 9f + 4f * (index % 2)), Offset(x - d * 34f, SNOW_Y + 9f + 4f * (index % 2)), MoPropSilver, 4f)
            }
            for ((at, size) in bumps(v)) {
                val since = ((beat(t) - at + 0.5f).mod(1f) - 0.5f) * PERIOD
                val x = CENTRE + d * (132f - SPEED * since)
                oval(Offset(x, SNOW_Y + 4f), 52f, 20f + 12f * size, MoPropSnow)
            }
        }
    }

    /** The sled from its side, its nose to the right: a runner that curls up in front, and a seat on struts. */
    private fun DrawScope.sled(v: MoVariant) {
        val (seat, seatDark) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropWood to MoPropWoodDark),
            salt = 2,
        )
        for (strut in listOf(-78f, 0f, 78f)) {
            limb(Offset(CENTRE + strut, SEAT_Y), Offset(CENTRE + strut, SNOW_Y - 4f), MoPropWoodDark, 9f)
        }
        val runner = Path().apply {
            moveTo(CENTRE - 122f, SNOW_Y - 4f)
            lineTo(CENTRE + 96f, SNOW_Y - 4f)
            cubicTo(CENTRE + 138f, SNOW_Y - 4f, CENTRE + 154f, SNOW_Y - 26f, CURL.x, CURL.y)
            cubicTo(CENTRE + 142f, CURL.y - 14f, CENTRE + 126f, CURL.y - 8f, CENTRE + 128f, CURL.y + 6f)
        }
        val round = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        translate(0f, 3f) { drawPath(runner, MoPropWoodDark, style = round) }
        drawPath(runner, MoPropGold, style = round)
        chunk(Offset(CENTRE - 6f, SEAT_Y), 224f, 13f, seat, seatDark, corner = 6f, drop = 5f)
    }

    /** Snow thrown up behind the runner, and a burst of it when the sled comes down again. */
    private fun DrawScope.spray(t: Float, v: MoVariant) {
        val d = way(v)
        val land = land(t, v)
        val strength = (1f - ease(air(t, v) * 4f)) * (1f + 0.6f * land)
        repeat(4) { index ->
            val out = cycle(t, 0.6f, offset = index / 4f)
            val at = Offset(CENTRE - d * (124f + 30f * out), SNOW_Y - 12f - 26f * out * (1f + land))
            drawCircle(MoPropSnow, (3f + 7f * out) * (1f - out) * 2.2f * strength, at)
        }
    }

    private fun DrawScope.trees(t: Float, v: MoVariant, picture: Rect) {
        val d = way(v)
        val count = (picture.width / TREE_GAP).toInt() + 2
        val loop = count * TREE_GAP
        repeat(count) { index ->
            val along = ((index + 0.42f) * TREE_GAP + TREE_SPEED * t).mod(loop)
            val tall = if (index % 2 == 0) 1f else 0.78f
            fir(Offset(CENTRE + d * (loop / 2f - along), SNOW_Y + 6f), tall)
        }
    }

    private fun DrawScope.fir(foot: Offset, size: Float) {
        limb(foot, foot - Offset(0f, 24f * size), MoPropWoodDark, 10f * size)
        for ((up, half) in listOf(18f to 34f, 46f to 27f, 72f to 19f)) {
            val base = foot.y - up * size
            shape(MoPropGrass, foot.x - half * size to base, foot.x + half * size to base, foot.x to base - 40f * size)
            shape(
                MoPropSnow,
                foot.x - half * 0.36f * size to base - 25f * size, foot.x + half * 0.36f * size to base - 25f * size,
                foot.x to base - 40f * size,
            )
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val d = way(v)
        val rope = v.of(listOf(MoPropCream, MoPropYellow, MoPropSand), salt = 5)
        val hand = if (d < 0f) rig.leftHand else rig.rightHand
        // The sled lies in the world, turned about the snow under him, and not in his lap.
        val lean = tilt(t, v) * PI.toFloat() / 180f
        val curl = Offset(d * (CURL.x - CENTRE), CURL.y - FEET)
        val turned = Offset(curl.x * cos(lean) - curl.y * sin(lean), curl.x * sin(lean) + curl.y * cos(lean))
        val nose = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE, FEET - height(t, v)) + turned, rig.body)
        curve(hand, Offset((hand.x + nose.x) / 2f - d * 6f, nose.y - 4f), nose, rope, 4.5f)
        grip(rig, d)
    }

    /** The top of the runner's curl, which is where the rope is tied. */
    private val CURL = Offset(CENTRE + 148f, SNOW_Y - 38f)

    /** The middle of the seat he sits on. */
    private const val SEAT_Y = SNOW_Y - 27f

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

// ------------------------------------------------------------------------------------------------

/** Tongue out and face up for one fat snowflake: his eyes cross as it comes, and his own warmth takes it away. */
private object TheFlakeThatGotAway : MoAct("festive_the_flake_that_got_away", MoOccasion.Festive, intensity = MoIntensity.Mild) {
    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun period(v: MoVariant) = v.between(3.8f, 5.0f, salt = 5)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val dir = dir(v)
        val c = cycle(t, period(v), offset = 0.4f)
        val f = (c / 0.72f).coerceIn(0f, 1f)
        // He stretches up on his toes for it, and is back on his heels as it goes up in steam.
        val stretch = ease((f - 0.3f) / 0.6f) * (1f - ease((c - 0.74f) / 0.08f))
        val foot = MoLeg(roll = -24f * stretch)
        // His face comes down with it and is square to us before it lands. With the let-down it sinks a little.
        val up = track(c, 0.2f to 1f, 0.7f to 0f, 0.91f to 0f, 1f to 1f)
        val idle = moIdle(t, energy = 0.8f).copy(
            legs = foot.both(),
            hips = Offset(0f, -7f * stretch),
            leftArm = MoArm.Down.copy(inFront = false),
            rightArm = MoArm.Down.copy(inFront = false),
            facing = dir * 16f * up,
            nod = -26f * up + 5f * track(c, 0.82f to 0f, 0.88f to 1f, 0.91f to 1f, 0.97f to 0f),
        )
        return when {
            // The fall: he tracks it in from the side until both eyes are crossed on his own face.
            c < 0.72f -> idle.copy(
                leftEye = MoEye(gaze = Offset(mix(dir * 0.7f, 0.9f, ease(f)), mix(-1f, 0.5f, f))),
                rightEye = MoEye(gaze = Offset(mix(dir * 0.7f, -0.9f, ease(f)), mix(-1f, 0.5f, f))),
                brows = MoBrows(MoBrowKind.Raised, lift = 3f),
                mouth = MoMouth.TongueOut,
                tilt = dir * 3f * (1f - f),
            )
            c < 0.86f -> idle.copy(
                leftEye = MoEye(iris = 0.5f, gaze = Offset(0.3f, 0.4f)),
                rightEye = MoEye(iris = 0.5f, gaze = Offset(-0.3f, 0.4f)),
                brows = MoBrows(MoBrowKind.Raised, lift = 6f),
                mouth = MoMouth.Oh(5f),
            )
            c < 0.95f -> idle.copy(
                leftEye = MoEye(gaze = Offset(0f, 0.3f), lidDrop = 0.15f),
                rightEye = MoEye(gaze = Offset(0f, 0.3f), lidDrop = 0.15f),
                brows = MoBrows(MoBrowKind.Flat),
                mouth = if (v.chance(50, salt = 4)) MoMouth.Pout else MoMouth.Flat(10f),
            )
            else -> idle.copy(
                leftEye = MoEye(gaze = Offset(dir * 0.7f, -1f)),
                rightEye = MoEye(gaze = Offset(dir * 0.7f, -1f)),
                brows = MoBrows(MoBrowKind.Raised, lift = 3f),
                mouth = MoMouth.TongueOut,
                // He leans in for the next one as he looks up, so the fall starts without a jolt.
                tilt = dir * 3f * ease((c - 0.95f) / 0.05f),
            )
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val count = 4 + v.pick(2, salt = 3)
        repeat(count) { index ->
            val fall = cycle(t, 6f, offset = index.toFloat() / count)
            val x = picture.left + (index + 0.5f) * picture.width / count + sin(fall * 5f + index) * 10f
            val visible = ease(fall / 0.08f) * ease((1f - fall) / 0.08f)
            sparkle(Offset(x, mix(picture.top, FEET, fall)), 5f, 1f, MoPropSnow.copy(alpha = 0.9f * visible))
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val dir = dir(v)
        val c = cycle(t, period(v), offset = 0.4f)
        // The bridge between his eyes is clear on either face when he straightens to catch the flake.
        val landing = Offset(CENTRE + 2f, 297f)
        if (c < 0.72f) {
            val f = c / 0.72f
            // It comes in beside his tip, never across it, and ends on his midline, in the gap
            // between his eyes, where a fat flake can be fat without hiding one.
            val at = Offset(
                landing.x + dir * 66f * (1f - ease(f)) + sin(f * 7f) * 10f * (1f - f),
                mix(picture.top - 20f, landing.y, f),
            )
            flake(at, v.between(15f, 18f, salt = 2) - 4f * f, spin = f * 1.5f, size = ease(f / 0.07f))
            return
        }
        if (c < 0.84f) {
            val k = (c - 0.72f) / 0.12f
            val base = landing
            puff(base + Offset(0f, -18f * k), 7f + 7f * k, MoPropWhite.copy(alpha = 0.8f * (1f - k)))
            puff(base + Offset(-5f, -18f * (k - 0.3f)), 5f + 5f * k, MoPropWhite.copy(alpha = 0.5f * (1f - k)))
        }
    }

    override val sparkles get() = false

    /** Six arms through one centre: a snowflake, plainly, and not one of his own sparks. */
    private fun DrawScope.flake(at: Offset, r: Float, spin: Float, size: Float) {
        val colour = MoPropWhite.copy(alpha = size)
        for (arm in 0..5) {
            val angle = spin + arm * PI.toFloat() / 3f
            val along = Offset(cos(angle), sin(angle))
            limb(at, at + along * (r * size), colour, 3.5f)
            // Two barbs on every arm: six bare strokes through a point are an asterisk.
            val fork = at + along * (r * size * 0.5f)
            for (side in listOf(-1f, 1f)) {
                val barb = angle + side * PI.toFloat() / 4f
                limb(fork, fork + Offset(cos(barb), sin(barb)) * (r * size * 0.36f), colour, 2.5f)
            }
        }
        drawCircle(MoPropWhite, 3.5f * size, at)
    }
}

// ------------------------------------------------------------------------------------------------

/** A gingerbread man his own shape stands beside him and copies his step half a beat late: they dance for us, and on every second beat he turns to beam at his twin. */
private object GingerbreadTwin : MoAct("festive_gingerbread_twin", MoOccasion.Festive) {
    private const val PERIOD = 2.2f

    /** The dances they know, and how many degrees they lean from side to side in each. */
    private enum class Dance(val degrees: Float) { StepTouch(2f), JumpingJack(0f), Sway(5f) }

    /**
     * One moment of the step they share: how far the arm and the leg of each side are out, how high
     * the leap has them, how deep they land in their knees, and how far they [lean] onto one foot.
     * [beam] is the beat on which he smiles at his twin.
     */
    private class Step(
        val left: Float,
        val right: Float,
        val leap: Float = 0f,
        val dip: Float = 0f,
        val lean: Float = 0f,
        val beam: Float,
    )

    private fun stepOf(t: Float, dance: Dance, s: Float): Step {
        // The first moment, which is the widget, is the beat he is at his twin.
        val raw = -s * wave(t + PERIOD / 4f, PERIOD)
        val toward = max(-s * raw, 0f)
        return when (dance) {
            Dance.StepTouch -> Step(max(raw, 0f), max(-raw, 0f), lean = raw, beam = toward)
            Dance.JumpingJack -> {
                // Two leaps in every beat, one to land with everything out and one to land closed.
                val c = cycle(t, PERIOD / 2f, offset = 0.5f)
                val out = ease((c - 0.12f) / 0.26f) - ease((c - 0.62f) / 0.26f)
                val leap = hump(c, 0.12f, 0.26f, 1f) + hump(c, 0.62f, 0.26f, 1f)
                val dip = hump(c, 0.38f, 0.16f, 1f) + hump(c, 0.88f, 0.16f, 1f)
                Step(out, out, leap = leap, dip = dip, beam = toward)
            }
            Dance.Sway -> Step(0f, 0f, lean = raw, beam = toward)
        }
    }

    /** A foot that goes out to its side leaves the floor on the way, and is back on it once it is there. */
    private fun stepUp(out: Float) = sin(out * PI.toFloat())

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun dance(v: MoVariant) = v.of(Dance.entries, salt = 4)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val dance = dance(v)
        val step = stepOf(t, dance, s)
        val idle = moIdle(t, energy = 1.2f)
        val toHisTwin = ease(step.beam / 0.8f)
        val eye = if (step.beam > 0.5f) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = mix(Offset(-s * 0.2f, 0f), Offset(s * 0.7f, 0.3f), toHisTwin))
        // Never quite square to us, so his arms stay on their sides of him.
        val facing = s * mix(11f, 27f, toHisTwin)
        fun arm(side: Float, up: Float) =
            if (dance == Dance.Sway) MoArm.Down else mix(MoArm.Down, MoArm(Offset(28f, -52f), bend = 0.3f).stayingPut(MoBodies.of(body), side, facing), up)
        fun leg(side: Float, out: Float) = MoLeg(
            lift = 7f * stepUp(out),
            swing = 14f * out,
            roll = when (dance) {
                Dance.StepTouch -> 24f * out
                Dance.JumpingJack -> 0f
                // The heel his weight has left comes up.
                Dance.Sway -> -20f * max(side * -step.lean, 0f)
            },
        )
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Grin(open = 0.6f),
            leftArm = arm(-1f, step.left),
            rightArm = arm(1f, step.right),
            legs = MoLegs(leg(-1f, step.left), leg(1f, step.right), turned = 0f),
            facing = facing,
            nod = 4f * toHisTwin,
            offset = Offset(-s * 18f, -11f * step.leap),
            hips = Offset(7f * step.lean, 4f * step.dip),
            tilt = dance.degrees * step.lean,
            squash = idle.squash + 0.015f * max(step.left, step.right),
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val x = CENTRE + s * 127f
        // The cookie runs the same beat a fraction late, so he plainly echoes without breaking step.
        val dance = dance(v)
        val step = stepOf(t - 0.18f, dance, s)
        val button = v.of(listOf(MoPropRed, MoPropGreen, MoPropPink), salt = 2)
        fun hand(side: Float, up: Float) = Offset(x + side * (20f + 7f * up), 398f - 64f * up)

        floorShadow(x, 32f, MoPropShadow)
        withTransform({
            translate(0f, -9f * step.leap)
            scale(0.88f, 0.88f, Offset(x, FEET))
            rotate(dance.degrees * step.lean, Offset(x, 414f))
        }) {
            // Every part is drawn twice: once low in the dark dough as its ledge, then in the light.
            for (pass in 0..1) {
                val colour = if (pass == 0) MoPropWoodDark else MoPropWood
                val dy = if (pass == 0) 3f else 0f
                for (side in listOf(-1f, 1f)) {
                    val out = if (side < 0f) step.left else step.right
                    val foot = Offset(x + side * (13f + 9f * out), 414f - 6f * stepUp(out) + dy)
                    limb(Offset(x + side * 11f, 398f + dy), foot, colour, 16f)
                    drawCircle(colour, 10f, foot)
                }
                block(Offset(x, 385f + dy), 44f, 52f, colour, corner = 16f)
                drawCircle(colour, 22f, Offset(x, 340f + dy))
                for (side in listOf(-1f, 1f)) {
                    val up = if (side < 0f) step.left else step.right
                    limb(Offset(x + side * 19f, 372f + dy), hand(side, up) + Offset(0f, dy), colour, 15f)
                    drawCircle(colour, 10f, hand(side, up) + Offset(0f, dy))
                }
            }

            for (side in listOf(-1f, 1f)) {
                val up = if (side < 0f) step.left else step.right
                icing(lerp(Offset(x + side * 19f, 372f), hand(side, up), 0.74f))
                icing(Offset(x + side * (12f + 7f * up), 407f - 6f * stepUp(up)))
            }
            repeat(2 + v.pick(2, salt = 3)) { index -> drawCircle(button, 4f, Offset(x, 372f + index * 13f)) }
            drawCircle(MoPropInk, 3f, Offset(x - 7f, 336f))
            drawCircle(MoPropInk, 3f, Offset(x + 7f, 336f))
            if (v.chance(50, salt = 5)) {
                curve(Offset(x - 9f, 348f), Offset(x, 356f), Offset(x + 9f, 348f), MoPropCream, 3.5f)
            } else {
                oval(Offset(x, 350f), 6f, 5f, MoPropCream)
            }
        }
    }

    /** The wavy line of icing across a wrist or an ankle. */
    private fun DrawScope.icing(at: Offset) =
        polyline(MoPropCream, 3f, listOf(at + Offset(-6f, -2f), at + Offset(0f, 2f), at + Offset(6f, -2f)))

    override val ownsTheFloor get() = true
}

internal val festiveActs1: List<MoAct> = listOf(
    SorryIAmWarm,
    PluggedIntoHimself,
    OneLittlePeek,
    SledHeadOn,
    TheFlakeThatGotAway,
    GingerbreadTwin,
)
