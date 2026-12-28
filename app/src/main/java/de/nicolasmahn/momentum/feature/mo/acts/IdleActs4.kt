package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGlass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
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
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Idle acts, part four: things he has found to play with.
 */

private const val TURN = 2f * PI.toFloat()

private val TallOnly = setOf(MoBodyKind.Tall)

/** This point turned by [degrees] about [pivot], clockwise on screen like a canvas rotation. */
private fun Offset.turned(degrees: Float, pivot: Offset = Offset.Zero): Offset {
    val angle = degrees / 360f * TURN
    val from = this - pivot
    return pivot + Offset(from.x * cos(angle) - from.y * sin(angle), from.x * sin(angle) + from.y * cos(angle))
}

/** He shakes a snow globe, then holds perfectly still and watches the snow settle, a flame in love with snow. */
private object SnowGlobe : MoAct("idle_snow_globe", MoOccasion.Idle, TallOnly, MoIntensity.Mild) {
    private const val LOOP = 6f
    private const val FALL = 5.4f
    private const val RADIUS = 30f

    // The little world inside was drawn for a globe of 26, and grows with it.
    private const val SCENE = RADIUS / 26f

    /** How far before him he holds it, up where his eyes are, and how far he stands aside for it. */
    private const val OUT = 142f
    private const val ASIDE = 38f

    /** How far the middle of the glass is above his hand. */
    private const val ON_HIS_HAND = 33f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 5)) 1f else -1f

    // Starts 0.9 s into the fall: flakes in the air, his mouth still round.
    private fun local(t: Float) = cycle(t, LOOP, offset = 0.15f) * LOOP

    /** 0 while the snow falls, up to 1 and back over the shake. */
    private fun shake(local: Float) = if (local > FALL) sin((local - FALL) / (LOOP - FALL) * PI.toFloat()) else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val local = local(t)
        val shake = shake(local)
        val facing = s * mix(40f, 20f, shake)
        val shape = MoBodies.of(body)
        val jig = wave(local - FALL, 0.15f) * 7f * shake
        // The whole shake wears the shaking face, so the loop hands straight back to the round Oh.
        val shaking = local > FALL
        val watching = MoEye(gaze = Offset(s * 0.4f, 0.9f), scale = 1.04f)
        val holding = MoArm(shape.reachTo(Offset(CENTRE + s * OUT + jig, shape.eyeY + 16f + ON_HIS_HAND - abs(jig) * 0.6f), s, facing), bend = 0.3f)
        val happy = MoEye(shape = MoEyeShape.Happy)
        // The Oh shrinks until it is as small as the smile it turns into.
        val melt = ease((local - 1.8f) / 1.2f)
        return moIdle(t, energy = 0.4f).copy(
            leftEye = if (shaking) happy else watching,
            rightEye = if (shaking) happy else watching,
            brows = if (!shaking && local < 1.8f) MoBrows(MoBrowKind.Raised, lift = 4f) else MoBrows(),
            mouth = when {
                shaking -> MoMouth.Grin(open = 0.3f, tongue = false)
                local < 1.8f -> MoMouth.Oh(6f - 2.5f * ease(local / 1.8f))
                else -> MoMouth.Smile(width = 8f + 7f * melt, depth = 6f + 6f * melt)
            },
            leftArm = if (s < 0f) holding else MoArm.Down,
            rightArm = if (s > 0f) holding else MoArm.Down,
            legs = MoLegs(turned = s * 0.3f),
            offset = Offset(-s * ASIDE, 0f),
            facing = facing,
            nod = mix(6f, 0f, shake),
            squash = wave(t, 3.2f) * 0.008f + 0.02f * shake * wave(local - FALL, 0.15f),
            blinks = !shaking,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val local = local(t)
        val base = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropWood to MoPropWoodDark),
            salt = 2,
        )
        val s = side(v)
        val g = rig.hand(s) - Offset(0f, ON_HIS_HAND)
        val glass = Path().apply { addOval(Rect(g, RADIUS)) }

        // A night inside, because white snow would vanish against his belly.
        drawCircle(MoPropNavy, RADIUS, g)
        clipPath(glass) {
            withTransform({ scale(SCENE, SCENE, g) }) {
                oval(g + Offset(0f, 19f), 27f, 9f, MoPropSnow)
                inside(g, v.pick(4, salt = 1))
                flakes(g, local, count = 10 + v.pick(4, salt = 3))
            }
        }
        drawCircle(MoPropGlass.copy(alpha = 0.18f), RADIUS, g)
        curve(g + Offset(-22f, -7f), g + Offset(-20f, -20f), g + Offset(-8f, -23f), MoPropWhite, 3.5f)
        // A pedestal wider than his mitten, so the silhouette reads as a globe on a stand.
        chunk(g + Offset(0f, 30f), 58f, 18f, base.first, base.second, corner = 8f)
        grip(rig, s)
    }

    private fun DrawScope.inside(g: Offset, what: Int) {
        val floor = g.y + 13f
        when (what) {
            0 -> {
                block(Offset(g.x, floor - 2f), 4f, 7f, MoPropWood, corner = 1f)
                shape(MoPropGreen, g.x - 9f to floor - 5f, g.x + 9f to floor - 5f, g.x to floor - 16f)
                shape(MoPropGreen, g.x - 6f to floor - 13f, g.x + 6f to floor - 13f, g.x to floor - 23f)
            }
            1 -> {
                block(Offset(g.x, floor - 5f), 18f, 12f, MoPropRed, corner = 2f)
                shape(MoPropBrown, g.x - 11f to floor - 12f, g.x + 11f to floor - 12f, g.x to floor - 21f)
                block(Offset(g.x + 3f, floor - 5f), 5f, 5f, MoPropYellow, corner = 1f)
            }
            2 -> {
                drawCircle(MoPropWhite, 7f, Offset(g.x, floor - 5f))
                drawCircle(MoPropWhite, 5f, Offset(g.x, floor - 15f))
                limb(Offset(g.x - 4f, floor - 10.5f), Offset(g.x + 4f, floor - 10.5f), MoPropRed, 3f)
                drawCircle(MoPropInk, 1.1f, Offset(g.x - 2f, floor - 16.5f))
                drawCircle(MoPropInk, 1.1f, Offset(g.x + 2f, floor - 16.5f))
                limb(Offset(g.x + 0.2f, floor - 14.2f), Offset(g.x + 2.2f, floor - 13.9f), MoPropOrange, 1.4f)
            }
            else -> {
                limb(Offset(g.x, floor), Offset(g.x, floor - 8f), MoPropWood, 3f)
                sparkle(Offset(g.x, floor - 14f), 10f, 1f, MoPropGold)
            }
        }
    }

    private fun DrawScope.flakes(g: Offset, local: Float, count: Int) {
        for (index in 0 until count) {
            val start = g + Offset(17f * sin(index * 2.4f + 0.5f), -15f + 7f * cos(index * 1.7f))
            val ground = g + Offset(18f * sin(index * 1.3f + 2f), 14f + 2f * cos(index * 2.9f))
            val at = if (local <= FALL) {
                // Each flake takes its own 3 to 4.6 s, so the last one lands just before the next shake.
                val fall = ease(local / (3f + 1.6f * (index * 0.618f).mod(1f)))
                mix(start, ground, fall) + Offset(3.5f * sin(local * 2.2f + index) * 4f * fall * (1f - fall), 0f)
            } else {
                val up = (local - FALL) / (LOOP - FALL)
                val swirl = up * TURN * 1.5f + index
                mix(ground, start, ease(up)) + Offset(cos(swirl), sin(swirl)) * (9f * sin(up * PI.toFloat()))
            }
            drawCircle(MoPropSnow, 2.6f + index % 2 * 0.8f, at)
        }
    }
}

/** He inspects you through a big magnifying glass: one eye enormous behind the lens, looking slowly around. */
private object MagnifyingGlass : MoAct("idle_magnifying_glass", MoOccasion.Idle, TallOnly, MoIntensity.Mild) {
    private const val LENS = 36f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun scan(v: MoVariant) = v.between(4f, 6f, salt = 3)

    // Every 7.5 s he leans in for a closer look. The offset puts the first one at 2.4 s.
    private fun lean(t: Float) = twitch(t, period = 7.5f, beat = 2f, offset = 0.68f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val scan = scan(v)
        val swing = wave(t, scan)
        val lean = lean(t)
        // Cubed, the look lingers on you in the middle before it wanders off again.
        val look = Offset(0.85f * swing * swing * swing, 0.3f * wave(t, 3.1f))
        val big = MoEye(scale = v.between(1.19f, 1.26f, salt = 4) + 0.05f * lean, gaze = look)
        val spotted = cycle(t, scan, offset = 0.3f / scan) * scan < 0.6f
        // Low and outside his body, so the whole handle shows between the hand and the lens.
        val glass = MoArm(Offset(8f + 4f * swing, 44f), bend = 0.7f)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = if (s < 0f) big else MoEye(gaze = look),
            rightEye = if (s > 0f) big else MoEye(gaze = look),
            // The cocked brow is the one over the glass; skew can only raise the right one.
            brows = if (s > 0f) MoBrows(MoBrowKind.Raised, lift = 3f, skew = 10f) else MoBrows(MoBrowKind.Raised, lift = 13f, skew = -10f),
            mouth = if (spotted) MoMouth.Oh(5f) else MoMouth.Smile(12f, 8f),
            leftArm = if (s < 0f) glass else MoArm.Hip,
            rightArm = if (s > 0f) glass else MoArm.Hip,
            armsInFront = true,
            tilt = 3f * s * lean,
            hips = Offset(0f, -3f * lean),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        // Cool colours only: a gold or a red rim is lost against his own face, and the glass is the act.
        val frame = v.of(listOf(MoPropNavy, MoPropTeal, MoPropPurple, MoPropBlue), salt = 2)
        val eye = if (s > 0f) rig.rightEye else rig.leftEye
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        val c = eye + Offset(s * 1.5f + wave(t, scan(v)), -1.5f)
        val reach = hand - c
        val length = reach.getDistance()
        val along = if (length > 1f) reach / length else Offset(0f, 1f)

        limb(c + along * (LENS + 4f), hand + along * 20f, MoPropWood, 11f)
        limb(c + along * (LENS + 3f), c + along * (LENS + 11f), frame, 14f)
        grip(rig, hand, s)
        // Barely tinted: the eye behind it has to stay his own crisp brown.
        drawCircle(MoPropGlass.copy(alpha = 0.14f), LENS, c)
        drawCircle(frame, LENS, c, style = Stroke(8f))
        // The glint rides on the rim: the eye behind the lens is white where a glint would be.
        curve(c + Offset(-34.8f, -9.3f), c + Offset(-28.8f, -24.3f), c + Offset(-15.2f, -32.7f), MoPropWhite.copy(alpha = 0.85f), 3f)
    }
}

/** A magician's string of knotted hankies comes out of his fist, tug after tug, onto the heap beside him, and nobody is more surprised than he is. */
private object EndlessHankies : MoAct("idle_endless_hankies", MoOccasion.Idle, TallOnly, MoIntensity.Medium) {
    private const val TUG = 0.95f
    private const val PULL = 0.5f
    private const val SHRUG = 1.2f
    private const val SPACING = 46f

    /** How many hankies one tug draws out. The colour set has as many, so a tug ends on the picture it began with. */
    private const val PER_TUG = 3

    /** How far from his fist he takes hold, measured along the string, and how far a tug takes him. */
    private const val GRIP = SPACING * 1.2f
    private const val REACH = SPACING * PER_TUG

    /** How many straight pieces the string is drawn from. */
    private const val STEPS = 40

    /** Where the dots of a dotted hanky are, along the string and down from it. */
    private val Dots = listOf(-9f to 0f, 9f to 0f, 0f to -6f, 0f to 6f, 0f to 15f)

    /** The hankies in the heap, from the back to the front: where each lies from its middle, and how far it is turned. */
    private val Folds = listOf(
        Triple(-10f, -14f, -28f),
        Triple(9f, -16f, 24f),
        Triple(-1f, -8f, 4f),
        Triple(-14f, -2f, 14f),
        Triple(14f, -3f, -16f),
        Triple(0f, 0f, 2f),
    )

    private class Beat(val tug: Int, val pulled: Float, val local: Float, val shrug: Float, val surprise: Float) {
        /** 1 while the string is stretched by his pull, 0 while it hangs slack between his fist and the heap. */
        val taut: Float get() = if (shrug > 0f) 0f else ease(local / 0.14f) * (1f - ease((local - PULL) / 0.22f))
    }

    private fun tugs(v: MoVariant) = 2 + v.pick(3, salt = 4)

    private fun puller(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // Every set is cool: a red or orange hanky would be lost against his own flame.
    private fun colours(v: MoVariant) = v.of(
        listOf(
            listOf(MoPropTeal, MoPropPurple, MoPropSky),
            listOf(MoPropPink, MoPropGreen, MoPropBlue),
            listOf(MoPropPurple, MoPropMint, MoPropBlue),
        ),
        salt = 1,
    )

    private fun dotted(v: MoVariant) = v.chance(50, salt = 3)

    private fun heap(p: Float) = Offset(CENTRE + p * 122f, FEET - 12f)

    private fun beat(t: Float, v: MoVariant): Beat {
        val tugs = tugs(v)
        val loop = tugs * TUG + SHRUG
        // Starts near the end of the first tug, with his hand flung out and the string stretched after it.
        val at = cycle(t, loop, offset = 0.4f / loop) * loop
        if (at < tugs * TUG) {
            val tug = (at / TUG).toInt().coerceAtMost(tugs - 1)
            val local = at - tug * TUG
            val pulled = ease(local / PULL)
            return Beat(tug, pulled, local, shrug = 0f, surprise = (tug + pulled) / tugs)
        }
        val local = at - tugs * TUG
        return Beat(tugs, 0f, local, shrug = ease(local / 0.3f) * ease((SHRUG - local) / 0.3f), surprise = 1f - ease(local / 0.3f))
    }

    /** Where his pulling hand is after [pulled] of a tug: straight out from the fist, and rising as it goes. */
    private fun pull(fist: Offset, p: Float, pulled: Float): Offset {
        val angle = mix(0.2f, -0.22f, pulled)
        return fist + Offset(p * cos(angle), sin(angle)) * (GRIP + REACH * pulled)
    }

    /** The string from his fist to the heap, by way of his hand while he pulls. */
    private fun string(fist: Offset, hand: Offset, p: Float, taut: Float): List<Offset> {
        val heap = heap(p)
        fun slack(u: Float): Offset {
            val sag = Offset(mix(fist.x, heap.x, 0.5f), fist.y + 24f)
            val over = Offset(heap.x - p * 4f, fist.y - 6f)
            val w = 1f - u
            return fist * (w * w * w) + sag * (3f * w * w * u) + over * (3f * w * u * u) + heap * (u * u * u)
        }
        fun stretched(u: Float): Offset {
            // It sags a little even so, which keeps it under his mouth.
            if (u < 0.5f) return mix(fist, hand, u * 2f) + Offset(0f, 18f * sin(u * TURN))
            val k = u * 2f - 1f
            val over = Offset(heap.x + p * 8f, hand.y + 8f)
            return hand * ((1f - k) * (1f - k)) + over * (2f * k * (1f - k)) + heap * (k * k)
        }
        return (0..STEPS).map { step -> (step / STEPS.toFloat()).let { mix(slack(it), stretched(it), taut) } }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = puller(v)
        val tugs = tugs(v)
        val beat = beat(t, v)
        val shape = MoBodies.of(body)
        // Proud of it at first, and then he looks more and more closely at the fist where they all come from.
        val q = beat.surprise
        val facing = -p * 10f * q
        val fist = Offset(CENTRE - p * (shape.shoulderHalf - 40f), shape.shoulderY + 34f)
        val holding = MoArm(shape.reachTo(fist, -p, facing), bend = 0.4f)

        // He takes the string beside his fist, sweeps it out and up, lets go and reaches back for more.
        val back = if (beat.shrug == 0f && beat.tug < tugs) ((beat.local - PULL) / (TUG - PULL)).coerceIn(0f, 1f) else 0f
        val swept = mix(pull(fist, p, beat.pulled), pull(fist, p, 0f), ease(back)) + Offset(0f, 14f * sin(back * PI.toFloat()))
        val hand = mix(swept, Offset(CENTRE + p * (shape.shoulderHalf + 40f), shape.shoulderY - 12f), beat.shrug)
        val pulling = MoArm(shape.reachTo(hand, p, facing), bend = 0.6f, hold = MoHold.Pinched)

        val heave = if (beat.shrug == 0f && beat.local < PULL) sin(beat.local / PULL * PI.toFloat()) else 0f
        val eye = MoEye(iris = 0.76f - 0.26f * q, scale = 1f + 0.05f * q, gaze = Offset(-0.6f * p * q, 0.9f * q))
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (beat.shrug > 0.3f) MoBrows(MoBrowKind.Raised, lift = 5f, skew = 6f) else MoBrows(MoBrowKind.Raised, lift = 7f * q),
            mouth = when {
                // The Oh lingers into the shrug, and the smile then holds to the end, so the loop
                // hands straight from the smile to the grin without an Oh in between.
                beat.tug == tugs -> if (beat.local < 0.15f) MoMouth.Oh(6f) else MoMouth.Smile(10f, 5f)
                beat.tug == tugs - 1 -> MoMouth.Oh(6f)
                else -> MoMouth.Grin(open = 0.5f, tongue = false)
            },
            leftArm = if (p < 0f) pulling else holding,
            rightArm = if (p > 0f) pulling else holding,
            armsInFront = true,
            facing = facing,
            nod = 5f * q,
            squash = wave(t, 3.2f) * 0.014f - 0.02f * heave + 0.03f * beat.shrug,
            tilt = 2f * p * heave,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = puller(v)
        val beat = beat(t, v)
        val colours = colours(v)
        val fist = if (p > 0f) rig.leftHand else rig.rightHand
        val points = string(fist, pull(fist, p, beat.pulled), p, beat.taut)
        val lengths = points.zipWithNext { a, b -> (b - a).getDistance() }.runningFold(0f, Float::plus)
        fun at(length: Float): Offset {
            val a = length.coerceIn(0f, lengths.last())
            val index = (1 until points.lastIndex).firstOrNull { lengths[it] >= a } ?: points.lastIndex
            val span = lengths[index] - lengths[index - 1]
            return mix(points[index - 1], points[index], if (span > 0.001f) (a - lengths[index - 1]) / span else 0f)
        }

        // The slots still inside the fist are counted too, so the same hankies are on the string
        // whether the tug has moved them on by PER_TUG or the shrug has not moved them at all.
        val slots = (lengths.last() / SPACING).toInt() + 1
        for (slot in -PER_TUG..slots) {
            val front = (slot + PER_TUG * beat.pulled) * SPACING
            val rear = max(front - SPACING, 0f)
            if (front <= 2f || rear >= lengths.last()) continue
            // One tug moves every hanky on by exactly as many slots as there are colours, so the string repeats.
            hanky(at(rear), at(front), colours[Math.floorMod(slot, PER_TUG)], dotted(v))
        }
        for (slot in -PER_TUG..slots) {
            val along = (slot + PER_TUG * beat.pulled) * SPACING
            if (along > 6f && along < lengths.last()) knot(at(along), at(along + 4f) - at(along - 4f), colours[Math.floorMod(slot, PER_TUG)])
        }
        grip(rig, rig.leftHand, -1f)
        grip(rig, rig.rightHand, 1f)
    }

    /** A square of cloth held by two opposite corners: the upper one is drawn up, the lower one hangs. */
    private fun DrawScope.hanky(from: Offset, to: Offset, colour: Color, dotted: Boolean) {
        val span = (to - from).getDistance()
        if (span < 3f) return
        val tangent = (to - from) / span
        val across = Offset(-tangent.y, tangent.x).let { if (it.y < 0f) it * -1f else it }
        // One still coming out of the fist is as narrow as it is short, so it grows out of the
        // mitten as a whole hanky instead of appearing beside it as a bar of full width.
        val size = (span / SPACING).coerceAtMost(1f)
        val middle = (from + to) / 2f
        val up = middle - across * (13f * size)
        val down = middle + across * (23f * size)
        shape(colour, from.x to from.y, up.x to up.y, to.x to to.y, down.x to down.y)
        if (dotted) {
            for ((x, y) in Dots) drawCircle(MoPropWhite, 2.6f * size, middle + (tangent * x + across * y) * size)
        } else {
            limb(mix(from, down, 0.42f) - across * 3f * size, mix(from, down, 0.9f) - across * 6f * size, MoPropWhite, 3f * size)
            limb(mix(to, down, 0.42f) - across * 3f * size, mix(to, down, 0.9f) - across * 6f * size, MoPropWhite, 3f * size)
        }
    }

    /** Two corners tied together, their ends sticking out. */
    private fun DrawScope.knot(centre: Offset, along: Offset, colour: Color) {
        val tangent = along / along.getDistance().coerceAtLeast(0.01f)
        val across = Offset(-tangent.y, tangent.x)
        for (side in listOf(-1f, 1f)) limb(centre, centre + tangent * 5f + across * (side * 8f), colour, 6f)
        drawCircle(colour, 5f, centre)
    }

    /** What he has pulled out so far, on the floor where the string comes down. */
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val p = puller(v)
        val colours = colours(v)
        val heap = heap(p)
        val thump = beat(t, v).let { if (it.shrug == 0f) sin((it.local / TUG).coerceIn(0f, 1f) * PI.toFloat()) else 0f }
        floorShadow(heap.x, 34f, MoPropShadow)
        for ((index, fold) in Folds.withIndex()) {
            val (x, y, turn) = fold
            val at = heap + Offset(p * x, y - 1.5f * thump * (-y / 14f).coerceIn(0f, 1f))
            withTransform({ rotate(p * turn, at) }) {
                hanky(at - Offset(17f, 0f), at + Offset(17f, 0f), colours[index % colours.size], dotted(v))
            }
        }
    }

    override val ownsTheFloor get() = true
}

/** He and the sock puppet on his mitten are deep in conversation, taking turns forever, and neither wins. */
private object SockPuppetChat : MoAct("idle_sock_puppet_chat", MoOccasion.Idle, TallOnly, MoIntensity.Mild) {
    private const val LOOP = 7.3f
    private const val FLAP = 0.3f

    /** How far he is turned to the puppet, and what is left of it when he looks round at us. */
    private const val AT_THE_PUPPET = 43f
    private const val AT_US = 12f

    /** Once both have had their say he looks round at us, from here to there: do you hear that? */
    private const val LOOKS_ROUND = 5.5f
    private const val LOOKS_BACK = 6.8f

    /** He stands aside, so the puppet has room before his face. */
    private const val ASIDE = 32f

    /** When it shakes its head, on the days it will have none of what he says. */
    private const val NO = 5f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // Starts with the puppet's jaw wide open, half a flap into its turn.
    private fun local(t: Float) = cycle(t, LOOP, offset = 0.15f / LOOP) * LOOP

    /** How open a talking mouth is, [since] seconds into a 2.4 s turn: eight flaps, one of them swallowed for breath. */
    private fun talk(since: Float): Float {
        if (since < 0f || since > 2.4f) return 0f
        val flap = (since / FLAP).toInt()
        return if (flap == 4) 0f else pulse(since, FLAP) * (0.65f + 0.35f * sin(flap * 2.1f))
    }

    private fun disagrees(v: MoVariant) = v.chance(40, salt = 4)
    private fun shakes(v: MoVariant, local: Float) = if (disagrees(v)) twitch(local - NO, LOOP, beat = 0.6f) else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val local = local(t)
        val listening = local < 2.4f
        val isHurt = disagrees(v) && local in NO..LOOKS_BACK + 0.25f
        val talking = local in 3.2f..5.6f && !isHurt
        val answer = talk(local - 3.2f)
        // One slow blink in the pause, as he gathers what to say.
        val lids = 1f - twitch(local - 2.6f, LOOP, beat = 0.3f)
        val lookingRound = ease((local - LOOKS_ROUND) / 0.35f) - ease((local - LOOKS_BACK) / 0.4f)
        val eye = MoEye(gaze = Offset(0.9f * s * (1f - lookingRound), -0.1f), open = lids)
        val stance = moIdle(t).copy(
            // His feet stay turned to the puppet when the rest of him looks round.
            legs = MoLegs(turned = 0.4f * s),
            tilt = 2f * s,
            hips = Offset(0f, if (listening) 1.5f * pulse(local, 1.2f) else 0f),
            offset = Offset(-s * ASIDE, 0f),
            facing = s * mix(AT_THE_PUPPET, AT_US, lookingRound),
            nod = -4f * (1f - lookingRound),
        )
        val puppet = MoArm(stance.reachTo(Offset(CENTRE + s * 127f, 302f), s, MoBodies.of(body)), bend = 0.6f)
        // The free hand rises into its gesture and settles back, rather than snapping off his hip.
        val raise = ease((local - 3.2f) / 0.35f) * ease((5.6f - local) / 0.35f)
        val free = MoArm(
            mix(MoArm.Hip.reach, Offset(-34f, 22f + 8f * wave(local - 3.2f, 0.8f)), raise),
            bend = mix(MoArm.Hip.bend, 0.4f, raise),
        )
        return stance.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                listening -> MoBrows(MoBrowKind.Raised, lift = 4f)
                isHurt -> MoBrows(MoBrowKind.Flat)
                lookingRound > 0.5f -> MoBrows(MoBrowKind.Raised, lift = 1f, skew = 7f)
                else -> MoBrows()
            },
            mouth = when {
                talking -> MoMouth.Chew(open = answer)
                isHurt -> MoMouth.Pout
                lookingRound > 0.5f -> MoMouth.Smirk
                else -> MoMouth.Smile(12f, 8f)
            },
            leftArm = if (s < 0f) puppet else free,
            rightArm = if (s > 0f) puppet else free,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val local = local(t)
        val (sock, stripe) = v.of(
            listOf(MoPropGreen to MoPropYellow, MoPropPurple to MoPropPink, MoPropBlue to MoPropWhite, MoPropRed to MoPropCream),
            salt = 1,
        )
        val h = if (s > 0f) rig.rightHand else rig.leftHand
        val jaw = 40f * talk(local)
        // It nods along while he talks, four times, and on some days shakes its head at the end.
        val nod = if (local in 3.2f..5.6f) -11f * pulse(local - 3.2f, 0.6f) * (1f - ease((local - 4.7f) / 0.3f)) else 0f
        val no = shakes(v, local) * wave(local - NO, 0.2f) * 4f

        // Drawn facing left, for the puppet on his right mitten; mirrored about the hand for the other.
        withTransform({ scale(s, 1f, h) }) {
            block(h + Offset(0f, 5f), 34f, 52f, sock, corner = 14f)
            block(h + Offset(0f, 27f), 38f, 15f, sock, corner = 6f)
            block(h + Offset(0f, 23f), 38f, 4f, stripe, corner = 1f)
            block(h + Offset(0f, 31f), 38f, 4f, stripe, corner = 1f)

            val hinge = h + Offset(12f + no, -26f)
            withTransform({ rotate(nod, hinge) }) {
                val upper = hinge + Offset(-46f, 0f).turned(jaw * 0.35f)
                val lower = hinge + Offset(-44f, 0f).turned(-jaw * 0.65f)
                if (jaw > 0.5f) shape(MoPropInk, hinge.x to hinge.y, upper.x to upper.y, lower.x to lower.y)
                withTransform({ rotate(-jaw * 0.65f, hinge) }) {
                    block(hinge + Offset(-18f, 8f), 52f, 15f, sock, corner = 7f)
                }
                withTransform({ rotate(jaw * 0.35f, hinge) }) {
                    if (v.chance(50, salt = 3)) {
                        for (strand in -1..1) limb(hinge + Offset(1f, -14f), hinge + Offset(3f + strand * 8f, -29f + abs(strand) * 3f), MoPropYellow, 4f)
                    }
                    block(hinge + Offset(-20f, -9f), 56f, 18f, sock, corner = 9f)
                    for (x in listOf(-10f, -25f)) {
                        drawCircle(MoPropWhite, 7f, hinge + Offset(x, -19f))
                        drawCircle(MoPropInk, 3f, hinge + Offset(x - 2.2f, -18.5f))
                    }
                }
            }
        }
    }
}

/** He balances on a plank on a roller, tongue out, and at the end of a slide it nearly goes wrong. He never falls. */
private object RolaBola : MoAct("idle_rola_bola", MoOccasion.Idle, MoBodies.Burning, MoIntensity.Medium) {
    private const val PERIOD = 3f
    private const val ROLLER = 13f

    // The plank's underside rests on the roller: its top, plus the plank and its ledge under his feet.
    private const val RAISED = 2f * ROLLER + 2f + 14f

    // Where his heel and his ball stand on the plank, out from its middle.
    private const val HEEL = 18f
    private const val BALL = 42f

    private fun slide(v: MoVariant) = v.between(10f, 14f, salt = 4)

    private fun scary(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val w = wave(t, PERIOD)
        val leaving = w * cos(t / PERIOD * TURN) < 0f
        val thisSide = w * scary(v) > 0f
        // Only one end of the slide is the scary one; at the other he turns round calmly and rests.
        val panic = ease((abs(w) - 0.78f) / 0.17f) * if (thisSide) 1f else 0.3f
        val relief = if (leaving && thisSide) sin(((0.95f - abs(w)) / 0.8f).coerceIn(0f, 1f) * PI.toFloat()) else 0f
        val spin = cycle(t, 0.45f) * TURN
        // The plank tips a moment after he gets there.
        val tilt = (5f + 3f * panic) * wave(t - 0.2f, PERIOD)
        val slope = sin(tilt / 360f * TURN)
        // Both feet lie on the slope: the low one on its ball, the high one on its heel.
        fun foot(side: Float): MoLeg = MoLeg(lift = if (side * slope < 0f) (BALL + HEEL) * abs(slope) else 0f, roll = -side * tilt)

        fun arm(side: Float): MoArm {
            val steady = Offset(32f - 6f * abs(w), -4f + 8f * w * side)
            val turn = spin + if (side > 0f) PI.toFloat() else 0f
            // Reaching no further than this keeps the outer mitten inside the view at the far end of
            // the slide, where the tilt and the squash both push it outward too.
            val windmill = Offset(9f + 15f * cos(turn), -16f - 30f * sin(turn))
            return MoArm(mix(steady, windmill, panic), bend = 0.15f, inFront = true)
        }
        val eye = MoEye(iris = mix(0.76f, 0.5f, panic), gaze = Offset(0.3f * w, 0.8f) * (1f - panic))
        return moIdle(t, energy = 1.1f).let { idle ->
            idle.copy(
                leftEye = eye,
                rightEye = eye,
                brows = if (panic > 0.5f) MoBrows(MoBrowKind.Raised, lift = 6f) else MoBrows(),
                mouth = when {
                    panic > 0.5f -> MoMouth.Oh(7f)
                    relief > 0.15f -> if (body == MoBodyKind.Tall) MoMouth.Smile(14f, 11f) else MoMouth.Smile(10f, 6f)
                    else -> MoMouth.TongueOut
                },
                leftArm = arm(-1f),
                rightArm = arm(1f),
                legs = MoLegs(foot(-1f), foot(1f)),
                // His flame trails behind the slide.
                sway = idle.sway - 10f * w,
                tilt = tilt,
                // The feet are measured up from the lower one, his body from the middle of the plank.
                offset = Offset(slide(v) * w, BALL * abs(slope) - RAISED),
                hips = Offset(0f, -BALL * abs(slope)),
                squash = idle.squash - 0.015f * abs(w) - 0.03f * relief,
            )
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (face, ledge) = v.of(listOf(MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark, MoPropYellow to MoPropYellowDark), salt = 2)
        // The roller travels half as far as the plank on top of it, and turns by exactly that distance.
        val travel = slide(v) / 2f * wave(t, PERIOD)
        val centre = Offset(CENTRE + travel, FEET - ROLLER - 2f)
        val turned = travel / ROLLER
        floorShadow(centre.x, 62f, MoPropShadow)
        drawCircle(ledge, ROLLER, centre + Offset(0f, 2f))
        drawCircle(face, ROLLER, centre)
        // Seen from its end it is a piece of pipe, and the mark on the rim shows it rolling.
        drawCircle(MoPropInk, ROLLER * 0.55f, centre)
        drawCircle(MoPropWhite, 2.2f, centre + Offset(cos(turned), sin(turned)) * (ROLLER * 0.78f))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (face, ledge) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropTeal to MoPropTealDark, MoPropRed to MoPropRedDark), salt = 1)
        val plank = Offset(CENTRE, FEET + 7f)
        for (side in listOf(-1f, 1f)) block(plank + Offset(side * 80f, -8f), 9f, 9f, ledge, corner = 3f)
        chunk(plank, 170f, 10f, face, ledge, corner = 5f, drop = 4f)
    }

    override val ownsTheFloor get() = true
}

/** He holds a balloon out at arm's length and leans his whole flame away from it, to keep it safe. */
private object CarefulWithTheBalloon : MoAct("idle_careful_with_the_balloon", MoOccasion.Idle, TallOnly, MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    // A breeze every 5 s pushes the balloon toward him. The offset brings the first at 1.5 s.
    private fun breeze(t: Float) = twitch(t, period = 5f, beat = 1.6f, offset = 0.7f)

    private fun tilt(t: Float, s: Float) = -s * (5f + 3f * breeze(t))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val breeze = breeze(t)
        // A fond look up at it for two seconds, then back to you.
        val glance = cycle(t, 3.5f, offset = 0.1f) * 3.5f
        val up = maxOf(ease(glance / 0.3f) * ease((2f - glance) / 0.3f), ease(breeze * 3f))
        val eye = MoEye(iris = mix(0.76f, 0.6f, breeze), gaze = Offset(0.5f * s, -0.9f) * up)
        // He keeps a little of his turn for the look at you, so his arms stay on their sides of him.
        val facing = s * mix(12f, 34f, up)
        // Held out as far whichever way he looks, or he would pull it to himself.
        val shape = MoBodies.of(body)
        val string = MoArm(shape.reachTo(Offset(CENTRE + s * 132f, shape.shoulderY - 40f), s, facing), bend = 0.2f)
        return moIdle(t).let { idle ->
            idle.copy(
                leftEye = eye,
                rightEye = eye,
                brows = if (breeze > 0.2f) MoBrows(MoBrowKind.Worried, lift = 3f) else MoBrows(),
                mouth = if (breeze > 0.2f) MoMouth.Oh(5f) else MoMouth.Smile(14f, 11f),
                leftArm = if (s < 0f) string else MoArm.Hip,
                rightArm = if (s > 0f) string else MoArm.Hip,
                facing = facing,
                nod = -22f * up,
                sway = idle.sway * 0.4f - s * (10f + 8f * breeze),
                tilt = tilt(t, s),
                // Up on his toes, giving way.
                legs = MoLeg(roll = -24f * breeze).both().copy(turned = s * 0.2f),
                hips = Offset(0f, -5f * breeze),
                squash = idle.squash + 0.03f * breeze,
            )
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val breeze = breeze(t)
        val colours = listOf(MoPropRed, MoPropSky, MoPropPink, MoPropYellow, MoPropPurple)
        val first = v.pick(colours.size, salt = 1)
        val kind = v.pick(3, salt = 2)
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        // He leans, the balloon does not: its place is turned back so that it rises straight above his hand.
        val lean = tilt(t, s)
        fun above(x: Float, y: Float) = hand + Offset(x, y).turned(-lean)

        // Drawn from the last to the first, so the one he cares about most is in front.
        for (index in (0 until 1 + v.pick(3, salt = 4)).reversed()) {
            val drift = Offset(-s * (4f + 14f * breeze) + 3f * wave(t + index * 0.6f, 2.3f), 4f * wave(t + index * 0.9f, 3.1f))
            val place = when (index) {
                0 -> Offset(0f, -120f)
                // Kept close in: an outer balloon this high clears the edge of the view by very little.
                1 -> Offset(s * 10f, -92f)
                // And this one clear of his far eye, which the breeze blows it towards.
                else -> Offset(-s * 16f, -98f)
            }
            val size = if (index == 0) 1f else 0.85f
            val centre = above(place.x + drift.x, place.y + drift.y)
            val knot = above(place.x + drift.x, place.y + drift.y + 31f * size)
            val slack = above((place.x + drift.x) / 2f + 10f * wave(t + index * 0.6f, 2.3f), place.y / 2f)
            curve(hand, slack, knot, MoPropWhite, 2.5f)
            withTransform({ rotate(-lean, centre) }) {
                balloon(centre, size, kind, colours[(first + index * 2) % colours.size])
            }
        }
        curve(hand, above(s * 5f, 13f), above(s * (7f + wave(t, 2.3f)), 28f), MoPropWhite, 2.5f)
        grip(rig, s)
    }

    private fun DrawScope.balloon(c: Offset, size: Float, kind: Int, colour: Color) {
        val below = 30f * size
        shape(colour, c.x - 4f to c.y + below + 4f, c.x + 4f to c.y + below + 4f, c.x to c.y + below - 4f)
        when (kind) {
            0 -> oval(c, 24f * size, 29f * size, colour)
            1 -> {
                drawCircle(colour, 14f * size, c + Offset(-11f, -9f) * size)
                drawCircle(colour, 14f * size, c + Offset(11f, -9f) * size)
                shape(colour, c.x - 22f * size to c.y - 1f * size, c.x + 22f * size to c.y - 1f * size, c.x to c.y + below - 3f)
            }
            else -> {
                // A foil star, plump and soft at its points, so that it is a balloon before it is
                // a star. A thin star on a string read as a wand, and the shine lay beside it.
                val star = Path().apply {
                    for (point in 0 until 10) {
                        val reach = (if (point % 2 == 0) 25f else 15f) * size
                        val angle = -PI.toFloat() / 2f + point * PI.toFloat() / 5f
                        val at = c + Offset(cos(angle), sin(angle)) * reach
                        if (point == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
                    }
                    close()
                }
                drawPath(star, colour)
                drawPath(star, colour, style = Stroke(width = 8f * size, join = StrokeJoin.Round))
                limb(c, c + Offset(0f, below - 2f), colour, 5f)
            }
        }
        // On the body of whichever shape it is: a star's is its middle.
        val shine = if (kind == 2) Offset(-6f, -5f) else Offset(-9f, -13f)
        val gleam = if (kind == 2) 0.75f else 1f
        oval(c + shine * size, 4f * size * gleam, 7f * size * gleam, MoPropWhite.copy(alpha = 0.6f))
    }
}

internal val idleActs4: List<MoAct> = listOf(
    SnowGlobe,
    MagnifyingGlass,
    EndlessHankies,
    SockPuppetChat,
    RolaBola,
    CarefulWithTheBalloon,
)
