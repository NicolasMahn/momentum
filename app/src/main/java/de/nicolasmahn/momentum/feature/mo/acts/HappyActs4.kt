package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoBubble
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.FOOTING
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
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.flameTongue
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
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Happy acts, part four: things a pleased flame does with a toy or a fine day. A train set, a
 * cartwheel that never quite happens, lanterns, soap bubbles, a beach towel and a party popper.
 */

private const val TAU = 2f * PI.toFloat()

/** 0 outside [from]..[to], 1 inside, eased over [edge] at both ends: one phase of a cycle. */
private fun during(c: Float, from: Float, to: Float, edge: Float): Float =
    ease((c - from) / edge) * (1f - ease((c - (to - edge)) / edge))

/** One bump from 0 to 1 and back while [c] runs from [from] to [to], and 0 outside: a hop or a landing. */
private fun arc(c: Float, from: Float, to: Float): Float = sin(((c - from) / (to - from)).coerceIn(0f, 1f) * PI.toFloat())

/** A fixed number from 0 to 1 for piece [index], so a crowd of things can differ without randomness. */
private fun scatter(index: Int, salt: Int): Float = (sin(index * 12.9898f + salt * 78.233f) * 43758.547f).mod(1f)

/** He watches a toy train run laps round his feet, and waves at it every time it comes past the front. */
private object ToyTrainLap : MoAct("happy_toy_train_lap", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val LAP_SECONDS = 4.8f
    private const val CAR_GAP = 0.42f
    private const val TOY_SCALE = 1.7f

    /** How wide a car is, seen from one of its ends. */
    private const val WIDE = 14f

    private val track = Offset(CENTRE, 410f)
    private const val TRACK_RX = 132f
    private const val TRACK_RY = 14f

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    // At t = 0 the engine is well past the middle of the front, so the wagons behind it are centred and he has turned after it.
    private fun lap(t: Float, v: MoVariant): Float = PI.toFloat() / 2f + direction(v) * (0.6f + cycle(t, LAP_SECONDS) * TAU)

    private fun onTrack(angle: Float) = track + Offset(cos(angle) * TRACK_RX, sin(angle) * TRACK_RY)

    /** How much of his attention the front of the lap has: 0 while the engine is behind him. */
    private fun inFront(angle: Float) = ease((sin(angle) + 0.25f) / 0.5f)

    /**
     * How far he is turned after the engine, from -1 left to 1 right. Once it is behind him he looks after it over his
     * shoulder, and then swings round past us to where it will come out.
     */
    private fun after(angle: Float) = cos(angle).let { if (sin(angle) >= 0f) it else 2f * ease(0.5f + 0.8f * it) - 1f }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val angle = lap(t, v)
        val front = inFront(angle)
        val engineX = onTrack(angle).x
        val after = after(angle)
        val facing = 40f * after
        // Past us he is all smiles.
        val glance = (1f - front) * ease(1f - 1.4f * abs(after))
        val look = Offset(0.5f * after, 0.3f + 0.3f * front) * (1f - glance)
        val wavingRight = v.chance(50, salt = 4)
        val shape = MoBodies.of(body)
        val side = if (wavingRight) 1f else -1f
        val inTheAir = Offset(CENTRE + side * (shape.shoulderHalf + 40f + 8f * wave(t, 0.35f)), shape.shoulderY - 40f)
        val waving = mix(MoArm.Down, MoArm(shape.reachTo(inTheAir, side, facing), bend = 0.4f), front)
        // A tiny courteous lift of each foot as the engine passes under it.
        fun lift(footX: Float) = 6f * front * ease(1f - abs(engineX - footX) / 44f)
        return moIdle(t).copy(
            leftEye = MoEye(gaze = look),
            rightEye = MoEye(gaze = look),
            brows = if (glance > 0f) MoBrows(MoBrowKind.Raised, lift = 4f * glance) else MoBrows(),
            mouth = if (max(front, glance) > 0.3f) MoMouth.Grin(open = 0.3f + 0.4f * max(front, glance)) else MoMouth.Smile(),
            leftArm = if (wavingRight) MoArm.Hip else waving,
            rightArm = if (wavingRight) waving else MoArm.Hip,
            // His feet stay where the engine comes past them: only the rest of him goes round.
            legs = MoLegs(MoLeg(lift = lift(shape.leftFootX)), MoLeg(lift = lift(shape.rightFootX)), turned = 0f),
            facing = facing,
            // Less where it passes his middle, or it steams into his mouth.
            nod = mix(2f, body.nodsDown(12f, most = 8f), abs(after)) * front,
        )
    }

    private fun DrawScope.rails(far: Boolean) {
        val half = if (far) -1f else 1f
        val steps = 24
        val points = (0..steps).map { onTrack(half * it / steps * PI.toFloat()) }
        points.drop(1).dropLast(1).forEach { limb(it + Offset(0f, -3f), it + Offset(0f, 3f), MoPropWood, 3f) }
        polyline(MoPropGreyDark, 3f, points)
    }

    /** The cars on one half of the lap, farthest first, so the train threads behind him car by car. */
    private fun DrawScope.train(t: Float, v: MoVariant, far: Boolean) {
        val direction = direction(v)
        val lead = lap(t, v)
        val livery = v.of(listOf(MoPropRed to MoPropRedDark, MoPropBlue to MoPropBlueDark, MoPropGreen to MoPropGreenDark), salt = 1)
        val wagons = listOf(MoPropYellow to MoPropYellowDark, MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark)
        val count = 1 + v.pick(3, salt = 2)
        (0..count).map { it to lead - direction * CAR_GAP * it }
            .filter { (_, angle) -> (sin(angle) <= 0f) == far }
            .sortedBy { (_, angle) -> sin(angle) }
            .forEach { (index, angle) ->
                val at = onTrack(angle)
                val size = TOY_SCALE * (0.925f + 0.075f * sin(angle))
                // Seen from the side across the front and the back, and end-on at the two turns.
                val along = (-sin(angle) * direction * 2.5f).coerceIn(-1f, 1f)
                val coming = cos(angle) * direction > 0f
                withTransform({
                    translate(at.x, at.y)
                    scale(size, size, Offset.Zero)
                }) {
                    if (index == 0) engine(livery, along, coming) else wagon(wagons[(index - 1) % wagons.size], along, coming)
                }
                if (index == 0) {
                    val funnel = at + Offset(along * size * 10f, -size * 34f)
                    for (n in 0..2) {
                        val rise = cycle(t, 0.8f, offset = n / 3f)
                        puff(funnel + Offset(-along * 16f * rise, -22f * rise), 4f + 4f * rise, MoPropWhite.copy(alpha = 0.9f * (1f - rise)))
                    }
                }
            }
    }

    // A car stands with its wheels on y = 0 and its middle on x = 0. It is a box that turns: [along]
    // is how much of its side shows, below zero when it goes left, and what the side loses an end
    // gains, the front of a car that is [coming] and the back of one that leaves.

    private fun DrawScope.engine(livery: Pair<Color, Color>, along: Float, coming: Boolean) {
        val (colour, ledge) = livery
        fun cabEnd() = end(if (coming) -3f else -15f, along) {
            block(Offset(0f, -20f), WIDE, 24f, colour, corner = 4f)
            block(Offset(0f, -25f), 8f, 7f, MoPropCream, corner = 2f)
        }
        block(Offset(along * 10f, -29f), 7f, 10f, MoPropCharcoal, corner = 2f)
        if (coming) cabEnd()
        side(along, coming) {
            block(Offset(-9f, -20f), 13f, 24f, colour, corner = 4f)
            block(Offset(-9f, -25f), 7f, 7f, MoPropCream, corner = 2f)
            chunk(Offset(3f, -14f), 30f, 14f, colour, ledge, corner = 5f, drop = 4f)
            drawCircle(MoPropGold, 3f, Offset(14f, -16f))
            drawCircle(MoPropCharcoal, 4.5f, Offset(-8f, -4.5f))
            drawCircle(MoPropCharcoal, 4.5f, Offset(9f, -4.5f))
        }
        if (coming) {
            end(18f, along) {
                chunk(Offset(0f, -14f), WIDE, 14f, colour, ledge, corner = 5f, drop = 4f)
                drawCircle(MoPropGold, 3.5f, Offset(0f, -15f))
            }
        } else {
            cabEnd()
        }
    }

    private fun DrawScope.wagon(livery: Pair<Color, Color>, along: Float, coming: Boolean) {
        val (colour, ledge) = livery
        side(along, coming) {
            chunk(Offset(0f, -12f), 24f, 13f, colour, ledge, corner = 4f, drop = 4f)
            drawCircle(MoPropCharcoal, 4f, Offset(-7f, -4f))
            drawCircle(MoPropCharcoal, 4f, Offset(7f, -4f))
        }
        end(if (coming) 12f else -12f, along) { chunk(Offset(0f, -12f), WIDE, 13f, colour, ledge, corner = 4f, drop = 4f) }
    }

    /** The side of a car that faces us, drawn for one that goes right. */
    private fun DrawScope.side(along: Float, coming: Boolean, draw: DrawScope.() -> Unit) {
        val nearer = sign(along) * endOn(along) * WIDE / 2f
        withTransform({
            translate(if (coming) -nearer else nearer)
            scale(along, 1f, Offset.Zero)
        }, draw)
    }

    /** An end of a car on its two wheels, [out] from its middle toward the front. */
    private fun DrawScope.end(out: Float, along: Float, draw: DrawScope.() -> Unit) {
        withTransform({
            translate(out * along)
            scale(endOn(along), 1f, Offset.Zero)
        }) {
            for (wheel in floatArrayOf(-4f, 4f)) block(Offset(wheel, -4.5f), 4f, 9f, MoPropCharcoal, corner = 2f)
            draw()
        }
    }

    private fun endOn(along: Float) = sqrt(1f - along * along)

    override fun DrawScope.world(t: Float, v: MoVariant) {
        rails(far = true)
        train(t, v, far = true)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        rails(far = false)
        train(t, v, far = false)
    }

    override val ownsTheFloor get() = true
}

/** He tips over for a cartwheel, wobbles on one mitten, gives up, and takes a proud bow for it anyway. */
private object AlmostCartwheel : MoAct("happy_almost_cartwheel", MoOccasion.Happy) {
    private const val LEAN = 27f

    /** He hops this far to the other side before he tips, which keeps his flame in the picture. */
    private const val ASIDE = 46f

    private fun attemptSeconds(v: MoVariant) = v.between(3.6f, 4.8f, salt = 3)

    // The offset puts t = 0 in the middle of a ta-da, and the two cycles stay in step with each other.
    private fun attempt(t: Float, v: MoVariant) = cycle(t, attemptSeconds(v), offset = 0.84f)

    private fun side(t: Float, v: MoVariant): Float {
        val first = if (v.chance(50, salt = 1)) 1f else -1f
        return if (cycle(t, attemptSeconds(v) * 2f, offset = 0.42f) < 0.5f) first else -first
    }

    private fun aside(h: Float) = ease((h - 0.02f) / 0.09f) - ease((h - 0.63f) / 0.1f)

    /** The hop that takes him there, and the one with which he pushes himself back up. */
    private fun hop(h: Float) = arc(h, 0.02f, 0.11f) + arc(h, 0.63f, 0.73f)

    private fun tipped(h: Float) = ease((h - 0.11f) / 0.15f) * (1f - ease((h - 0.6f) / 0.11f))

    private fun wobbling(h: Float) = during(h, 0.24f, 0.62f, 0.04f)

    private fun taDa(h: Float) = during(h, 0.74f, 1f, 0.07f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val h = attempt(t, v)
        val d = side(t, v)
        val over = tipped(h)
        val up = taDa(h)
        val hop = hop(h)
        val wobbling = wobbling(h)
        val shape = MoBodies.of(body)
        val tilt = d * over * (LEAN + 2.5f * wave(t, 0.23f) * wobbling)

        // Past his footing he goes over the foot he tips toward, and that foot stays where it is.
        val foot = Offset((if (d < 0f) shape.leftFootX else shape.rightFootX) - CENTRE, 0f)
        val felled = tilt - tilt.coerceIn(-FOOTING, FOOTING)
        val stands = MoLeg(lift = 6f * hop, roll = -26f * hop - 20f * up)
        val kicks = stands.copy(
            lift = stands.lift + 44f * over,
            swing = 36f * over + 5f * wave(t, 0.31f) * wobbling,
            roll = stands.roll + 20f * over,
        )
        val landing = arc(h, 0.73f, 0.81f)
        val pose = moIdle(t, energy = 1.2f).let { idle ->
            idle.copy(
                legs = if (d < 0f) MoLegs(stands, kicks) else MoLegs(kicks, stands),
                sway = idle.sway + wave(t, 0.09f) * 5f * wobbling,
                flare = 14f * up,
                squash = idle.squash - 0.05f * landing,
                tilt = tilt,
                offset = foot - foot.turnedBy(felled) + Offset(-d * ASIDE * aside(h), -14f * hop),
                hips = Offset(0f, -10f * over - 7f * up),
                shake = wave(t, 0.07f) * 1.2f * wobbling,
                blinks = up < 0.5f,
            )
        }

        // The planted mitten is worked back from the floor, so it stays put while the rest of him wobbles.
        val lean = LEAN / 180f * PI.toFloat()
        val out = shape.shoulderHalf * cos(lean) + (FEET - shape.shoulderY) * sin(lean) + 18f - ASIDE
        val floor = pose.fromWorld(Offset(CENTRE + d * out, FEET - 12f), shape)
        val planted = MoArm(Offset(d * (floor.x - CENTRE) - shape.shoulderHalf, floor.y - shape.shoulderY), bend = 0.1f)
        val near = mix(MoArm.Down, planted, over)
        val far = mix(MoArm.Down, MoArm(Offset(50f, -30f), bend = 0.2f), over)
        val cheer = MoArm(Offset(40f, -60f), bend = 0.25f)

        val eye = when {
            up > 0.5f -> MoEye(shape = MoEyeShape.Star)
            else -> MoEye(iris = mix(0.76f, 0.6f, over), gaze = Offset(d * 0.8f, 0.8f) * over)
        }
        return pose.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (over > 0.5f) MoBrows(MoBrowKind.Raised, skew = 6f) else MoBrows(),
            mouth = when {
                up > 0.5f -> MoMouth.Beam
                wobbling > 0.5f -> MoMouth.Gritted
                over > 0.05f -> MoMouth.Oh(size = 6f)
                else -> MoMouth.Grin(open = 0.6f)
            },
            leftArm = mix(if (d < 0f) near else far, cheer, up),
            rightArm = mix(if (d < 0f) far else near, cheer, up),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val h = attempt(t, v)
        val d = side(t, v)
        val up = taDa(h)
        val colour = v.of(listOf(MoPropGold, MoPropPink, MoPropSky), salt = 2)
        if (up > 0f) {
            val spots = listOf(Offset(-74f, 46f), Offset(70f, 34f), Offset(-112f, 128f), Offset(100f, 112f))
            spots.forEachIndexed { index, spot ->
                sparkle(rig.tip + spot, 17f, up * (0.75f + 0.25f * pulse(t + index * 0.17f, 0.6f)), colour)
            }
        }
        // Drops of effort fly off beside his brow on the high side, never across his face.
        val effort = wobbling(h)
        if (effort > 0f) {
            val brow = if (d > 0f) rig.leftEye else rig.rightEye
            for (index in 0..1) {
                val fly = cycle(t, 0.8f, offset = index * 0.5f)
                drop(brow + Offset(-d * (64f + fly * 30f), -34f - fly * 22f + index * 16f), 6f, MoPropWater.copy(alpha = effort * (1f - fly)))
            }
        }
    }

    override val sparkles get() = false
}

/** He warms a paper lantern in his mittens until it lifts off, and watches it join the others in the sky. */
private object SkyLanterns : MoAct("happy_sky_lanterns", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val RELEASE_SECONDS = 5f
    private const val WARMING = 0.5f
    private const val HANDOVER_Y = 320f
    private const val HANDOVER_X = 130f
    private const val SKY_TOP = 10f
    private val colours = listOf(MoPropRed, MoPropPink, MoPropYellow, MoPropMint, MoPropPurple)

    private fun inTheSky(v: MoVariant) = 2 + v.pick(2, salt = 5)

    /**
     * The one clock everything reads: how many lanterns he has let go, counted round a span long
     * enough to tell odd from even, and how far into the present one he is. Layers that each kept
     * their own cycle could disagree for a frame at the handover and flash a lantern on the wrong side.
     */
    private fun clock(t: Float, v: MoVariant): Pair<Int, Float> {
        val span = inTheSky(v) * 2
        val turns = cycle(t, RELEASE_SECONDS * span, offset = 0.35f / span) * span
        val released = floor(turns).toInt().coerceIn(0, span - 1)
        return released to (turns - released).coerceIn(0f, 1f)
    }

    /** Releases drift off to alternate sides. */
    private fun side(release: Int, v: MoVariant): Float =
        (if (v.chance(50, salt = 6)) 1f else -1f) * (if (Math.floorMod(release, 2) == 0) 1f else -1f)

    // Stepping by two from one pick keeps the lanterns that share the sky in different colours.
    private fun colour(index: Int, v: MoVariant) = colours[(v.pick(colours.size, salt = 1) + index * 2) % colours.size]

    /**
     * A paper lantern: a tall dome narrowing to an open rim, lit from below by the flame burning in
     * it. Without the flame it is a cupcake.
     */
    private fun DrawScope.lantern(centre: Offset, size: Float, colour: Color, v: MoVariant) {
        val round = v.chance(50, salt = 7)
        val w = paperWidth(v) * size
        val h = (if (round) 60f else 70f) * size
        // One path, so it stays one flat shape while it is still small and half faded in.
        val alpha = ease(size * 4f)
        val paper = Path().apply {
            moveTo(centre.x - w / 2f, centre.y - h * 0.12f)
            cubicTo(centre.x - w / 2f, centre.y - h * 0.63f, centre.x + w / 2f, centre.y - h * 0.63f, centre.x + w / 2f, centre.y - h * 0.12f)
            lineTo(centre.x + w * 0.3f, centre.y + h / 2f)
            lineTo(centre.x - w * 0.3f, centre.y + h / 2f)
            close()
        }
        fading(alpha, paper.getBounds().inflate(12f * size)) {
            drawPath(paper, colour)
            clipPath(paper) { oval(centre + Offset(0f, h * 0.42f), w * 0.34f, h * 0.44f, MoPropMoon) }
            limb(centre + Offset(-w * 0.3f, h / 2f), centre + Offset(w * 0.3f, h / 2f), MoPropBrown, 5f * size)
            flameTongue(centre + Offset(0f, h * 0.5f), 9f * size, MoPropOrange, MoPropYellow)
        }
    }

    private fun paperWidth(v: MoVariant) = if (v.chance(50, salt = 7)) 56f else 46f

    private fun launchHeight(mouth: Offset) = mouth.y + 48f

    /** He takes up a folded one at half its size, and it fills with warm air until it is ready to go. */
    private fun paperSize(c: Float) = (0.5f + 0.5f * ease(c / WARMING)) * ease(c / 0.05f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val (released, c) = clock(t, v)
        val drift = side(released + 1, v)
        val away = ease((c - WARMING) / 0.22f) * (1f - ease((c - 0.9f) / 0.1f))
        // The lantern is still below his eyes when the sky takes it over. By then he looks up to the others it will join.
        val up = ease((c - 0.62f) / 0.18f)
        val look = mix(Offset(0f, 0.8f), Offset(drift * 0.5f, mix(0.4f, -0.5f, up)), away)
        val facing = drift * 34f * away
        val open = during(c, WARMING, 0.98f, 0.1f)
        val size = mix(paperSize(c.coerceAtMost(WARMING)), paperSize(0f), ease((c - 0.9f) / 0.1f))
        val shape = MoBodies.of(body)
        val grip = paperWidth(v) * size / 2f + 7f - shape.shoulderHalf
        fun cupped(side: Float): MoArm {
            // Empty, they rest on his front, which has turned.
            val resting = shape.seen(Offset(CENTRE + side * (shape.shoulderHalf - 34f), shape.shoulderY + 28f), half = 12f, facing).at
            return mix(MoArm(Offset(grip, launchHeight(shape.mouth) - shape.shoulderY), bend = 0.3f, hold = MoHold.Pinched), MoArm(shape.reachTo(resting, side, facing), bend = 0.3f), open)
        }
        return moIdle(t, energy = 0.7f).copy(
            leftEye = MoEye(gaze = look, iris = 0.8f),
            rightEye = MoEye(gaze = look, iris = 0.8f),
            brows = if (c in WARMING..0.9f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = if (c in WARMING..0.68f) MoMouth.Oh(size = 6f) else MoMouth.Smile(width = 15f, depth = 12f),
            leftArm = cupped(-1f),
            rightArm = cupped(1f),
            armsInFront = true,
            legs = MoLegs(turned = 0f),
            facing = facing,
            // His face comes up with the paper as it fills, goes on up after it, and sinks to the next one.
            nod = mix(track(c, 0f to 17f, WARMING to 0f, 0.9f to 0f, 1f to 17f), -16f * up, away),
            flare = 8f * ease(c / WARMING) * (1f - ease((c - WARMING) / 0.08f)),
            // He rocks a little, but stands straight at the moment a lantern leaves him for the sky,
            // so it does not jump when the world takes it over.
            tilt = 1.2f * sin((c - WARMING) / (1f - WARMING) * TAU),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val count = inTheSky(v)
        val (released, c) = clock(t, v)
        for (index in 0 until count) {
            // The sky lantern at [index] is the latest release that landed on its turn.
            val age = Math.floorMod(released - index, count)
            val rise = (age + c) / count
            // They lean in over his shoulders as they climb, where the narrowing flame leaves them room.
            val at = Offset(
                CENTRE + side(released - age, v) * (HANDOVER_X - 40f * rise) + 6f * sin(rise * 9f),
                mix(HANDOVER_Y, SKY_TOP, rise),
            )
            // Far away at the top, they dwindle to nothing before they reach the edge of the picture.
            lantern(at, (1f - 0.3f * rise) * (1f - ease((rise - 0.8f) / 0.2f)), colour(index, v), v)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (released, c) = clock(t, v)
        val release = released + 1
        val index = Math.floorMod(release, inTheSky(v))
        val hands = (rig.leftHand + rig.rightHand) / 2f
        if (c < WARMING) {
            lantern(hands, paperSize(c), colour(index, v), v)
            for (side in listOf(-1f, 1f)) grip(rig, side)
        } else {
            // Out to the side first and then up, so it never crosses his eyes, arriving at the speed
            // the sky lanterns rise with.
            val r = (c - WARMING) / (1f - WARMING)
            val startY = launchHeight(rig.body.mouth)
            val climb = max(startY - HANDOVER_Y, 1f)
            val skySpeed = (HANDOVER_Y - SKY_TOP) / (RELEASE_SECONDS * inTheSky(v))
            val slope = (skySpeed * RELEASE_SECONDS * (1f - WARMING) / climb).coerceIn(0f, 2f)
            val up = (3f - slope) * r * r + (slope - 2f) * r * r * r
            val at = Offset(hands.x + (CENTRE + side(release, v) * HANDOVER_X - hands.x) * ease(r * 1.25f), startY - climb * up)
            lantern(at, 1f, colour(index, v), v)
        }
    }

    override val sparkles get() = false
}

/** He blows soap bubbles up the side, and goes cross-eyed when one drifts back to sit on his tip. */
private object BlowingBubbles : MoAct("happy_blowing_bubbles", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val ROUND_SECONDS = 5.2f
    private const val STREAM_SECONDS = 2.6f
    private const val BLOWING = 0.55f
    private const val VISITOR = 16f
    private const val ASIDE = 40f

    /** How far from his middle he holds the ring while he is turned [ASIDE]: right before his lips. */
    private const val RING_ASIDE = 83f

    /** Which way the wand points once it is down: away from him and to the floor. */
    private const val LOWERED = 0.94f

    private fun round(t: Float) = cycle(t, ROUND_SECONDS, offset = 0.4f)

    private fun wandSide(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    private fun onTheTip(v: MoVariant) = v.chance(60, salt = 4)

    private fun bubbles(v: MoVariant) = 4 + v.pick(3, salt = 3)

    /** From the last breath on he is there for the one that comes back. */
    private fun visiting(c: Float) = during(c, BLOWING, 1f, 0.08f)

    /** How far the wand is down from his lips, so that it is out of the way of his smile. */
    private fun lowered(c: Float) = ease((c - BLOWING) / 0.09f) * (1f - ease((c - 0.91f) / 0.09f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = round(t)
        val s = wandSide(v)
        val visit = visiting(c)
        // He beams at it as it lands, and then does not dare to breathe.
        val sitting = c in 0.74f..0.9f
        val facing = s * mix(ASIDE, if (onTheTip(v)) 0f else -25f, visit)
        val free = if (onTheTip(v)) MoArm.Hip.copy(inFront = true) else mix(MoArm.Hip, MoArm(Offset(38f, -8f), bend = 0.1f), visit)
        // The far hand comes round his side with the wand, and lets it hang there while the bubbles rise.
        val figure = MoBodies.of(body)
        val atHisLips = Offset(CENTRE + s * 118f, figure.mouth.y + 32f)
        val aside = Offset(CENTRE + s * 116f, figure.mouth.y + 28f)
        val wand = MoArm(figure.reachTo(mix(atHisLips, aside, lowered(c)), s, facing), bend = 0.3f, inFront = false)
        val stream = Offset(s * 0.6f, -0.2f)
        fun eye(side: Float) = MoEye(
            gaze = mix(stream, if (onTheTip(v)) Offset(-side * 0.35f, -1f) else Offset(-s * 0.7f, 0.15f), visit),
        )
        // His cheeks give a little with every bubble he sends off.
        val huff = twitch(t, STREAM_SECONDS / bubbles(v), beat = 0.3f) * (1f - visit)
        return moIdle(t).let { idle ->
            idle.copy(
                leftEye = eye(-1f),
                rightEye = eye(1f),
                brows = if (visit > 0.5f) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
                mouth = when {
                    sitting -> MoMouth.Oh(size = 6f)
                    lowered(c) > 0.9f -> MoMouth.Smile()
                    else -> MoMouth.Oh(size = 6.5f)
                },
                leftArm = if (s < 0f) wand else free,
                rightArm = if (s < 0f) free else wand,
                legs = MoLegs(turned = s * 0.3f),
                // Aside, for the stream to have its room in the picture.
                offset = Offset(-s * 14f, 0f),
                facing = facing,
                nod = if (onTheTip(v)) -20f * visit else 0f,
                // He holds himself still and gentle so the bubble can sit.
                sway = idle.sway * (1f - 0.5f * visit),
                flare = -4f * visit,
                squash = idle.squash - 0.02f * huff,
            )
        }
    }

    /** A thin bright skin with a shine on it and next to nothing inside: filled in, it is a pearl. */
    private fun DrawScope.bubble(centre: Offset, radius: Float, alpha: Float) {
        drawCircle(MoBubble.copy(alpha = 0.22f * alpha), radius, centre)
        drawCircle(MoPropSky.copy(alpha = alpha), radius - 1.5f, centre, style = Stroke(width = 3f))
        val shine = MoPropWhite.copy(alpha = alpha)
        curve(centre + Offset(-radius * 0.6f, -radius * 0.05f), centre + Offset(-radius * 0.55f, -radius * 0.55f), centre + Offset(-radius * 0.05f, -radius * 0.6f), shine, radius * 0.2f)
        drawCircle(shine, radius * 0.1f, centre + Offset(radius * 0.42f, radius * 0.38f))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = round(t)
        val s = wandSide(v)
        val colour = v.of(listOf(MoPropPink, MoPropSky, MoPropMint), salt = 1)
        val hand = if (s < 0f) rig.leftHand else rig.rightHand
        // Where he blows, and not where his mouth is now: the bubbles on their way do not come round with him.
        val blown = Offset(CENTRE + s * RING_ASIDE, rig.body.mouth.y + 4f)
        val lowered = lowered(c)
        // It swings round his hand on its handle, over the top and away from him, so it never passes through his mitten.
        val toLips = blown - hand
        val angle = mix(atan2(toLips.y, s * toLips.x), LOWERED, lowered)
        val ring = hand + Offset(s * cos(angle), sin(angle)) * mix(toLips.getDistance(), 37f, lowered)
        // He blows through it, so it is seen from half a side as he is.
        val narrow = mix(cos(ASIDE * PI.toFloat() / 180f), 1f, lowered)
        val handle = (hand - ring).let { it / it.getDistance() }
        limb(hand, ring + Offset(narrow * handle.x, handle.y) * 13f, colour, 5f)
        grip(rig, s)
        withTransform({ scale(narrow, 1f, ring) }) {
            drawCircle(MoBubble.copy(alpha = 0.35f), 12f, ring)
            drawCircle(colour, 13f, ring, style = Stroke(width = 5f))
        }

        val total = bubbles(v)
        for (index in 0 until total) {
            val r = cycle(t, STREAM_SECONDS, offset = index.toFloat() / total)
            // A bubble exists only if it left the ring while he was blowing.
            val bornAt = (c - r * STREAM_SECONDS / ROUND_SECONDS).mod(1f)
            if (bornAt !in 0.01f..BLOWING) continue
            // Blown out level past his side first, and only then up, so none crosses his eye.
            val out = ease(r / 0.4f) * 52f
            val up = (r - 0.16f).coerceAtLeast(0f) / 0.84f
            val at = blown + Offset(s * out + 6f * up * sin(r * 7f + index), -215f * up * (0.35f + 0.65f * up))
            bubble(at, 7f + 11f * ease(r / 0.5f), alpha = min(1f, r / 0.04f) * (1f - ease((r - 0.85f) / 0.15f)))
        }

        // The one that comes back, settles for a moment, and floats on without popping.
        val arrive = ease((c - 0.54f) / 0.16f)
        val leave = ease((c - 0.9f) / 0.1f)
        if (arrive > 0f) {
            val freeHand = if (s < 0f) rig.rightHand else rig.leftHand
            // rig.tip lies a little inside the flame, so the bubble sits higher, on its very top.
            val seat = if (onTheTip(v)) rig.tip + Offset(4f, -22f) else freeHand + Offset(0f, -12.5f - VISITOR + 2f)
            val from = if (onTheTip(v)) seat + Offset(s * 96f, 34f) else seat + Offset(-s * 12f, -110f)
            val wobble = Offset(2f * wave(t, 1.1f), 1.5f * wave(t, 0.7f))
            val at = mix(from, seat, arrive) + wobble * arrive + Offset(-s * 12f, -38f) * leave
            bubble(at, VISITOR, alpha = min(1f, arrive * 2f) * (1f - leave))
        }
    }

    override val sparkles get() = false
}

/** He sits on a beach towel with his eyes shut and his face held up into the sun, and now and then his tip reaches for it. */
private object Sunbathing : MoAct("happy_sunbathing", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    /** How far he is turned to the sun: as far as he gets while his feet stay out in front of him. */
    private const val FACING = 30f

    private fun sunSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun bask(t: Float, v: MoVariant) = cycle(t, v.between(6f, 9f, salt = 4), offset = 0.2f)

    /** One long breath out at the end of the cycle, from 0 to 1. */
    private fun breathOut(c: Float) = ((c - 0.9f) / 0.1f).coerceIn(0f, 1f)

    private fun sigh(c: Float) = sin(breathOut(c) * PI.toFloat())

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = bask(t, v)
        val s = sunSide(v)
        val reach = during(c, 0.7f, 0.92f, 0.07f)
        val peek = ease((reach - 0.15f) / 0.85f)
        val peeking = if (reach > 0.15f) MoEye(gaze = Offset(s * 0.9f, -0.55f), lidDrop = 1f - 0.7f * peek) else MoEye(shape = MoEyeShape.Shut)
        val shut = MoEye(shape = MoEyeShape.Shut)
        val facing = s * FACING
        val figure = MoBodies.of(body)
        // Mittens folded on his belly, rising and falling with it. They do not go round as far as his face: his near arm would not reach.
        fun folded(side: Float): MoArm {
            val belly = figure.seen(Offset(CENTRE + side * 20f, figure.shoulderY + 22f - 3f * wave(t, 3.4f)), half = 12f, 0.5f * facing).at
            return MoArm(figure.reachTo(belly, side, facing), bend = 0.35f, thumb = 0f)
        }
        return moIdle(t, energy = 0.5f).let { idle ->
            idle.copy(
                leftEye = if (s < 0f) peeking else shut,
                rightEye = if (s < 0f) shut else peeking,
                mouth = if (sigh(c) > 0.2f) MoMouth.Oh(size = 5f) else MoMouth.Smile(width = 16f + 4f * reach, depth = 13f + 3f * reach),
                leftArm = folded(-1f),
                rightArm = folded(1f),
                armsInFront = true,
                legs = MoLegs(sitting = true),
                facing = facing,
                nod = -20f - 4f * reach,
                // Up onto the towel.
                offset = Offset(0f, -4f),
                sway = idle.sway + s * 14f * reach,
                flare = 12f * reach,
                squash = -0.015f + 0.012f * wave(t, 3.4f) - 0.03f * sigh(c),
                tilt = -s * 3f,
                blinks = false,
            )
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = sunSide(v)
        val sun = Offset(CENTRE + s * 108f, 65f)
        for (index in 0 until 10) {
            val angle = index / 10f * TAU + t * 0.15f
            val ray = Offset(cos(angle), sin(angle))
            limb(sun + ray * 34f, sun + ray * (44f + 5f * pulse(t + index * 0.3f, 2.4f)), MoPropYellow, 6f)
        }
        drawCircle(MoPropGold, 26f, sun + Offset(0f, 3f))
        drawCircle(MoPropYellow, 26f, sun)

        val (towel, towelLedge) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark, MoPropPink to MoPropPinkDark),
            salt = 2,
        )
        floorShadow(CENTRE, 156f, MoPropShadow)
        chunk(Offset(CENTRE, 422f), 300f, 12f, towel, towelLedge, corner = 5f, drop = 4f)
        for (x in listOf(-138f, -118f, 118f, 138f)) block(Offset(CENTRE + x, 420f), 9f, 12f, MoPropWhite, corner = 2f)

        // One thing beside him on the side away from the sun.
        val beside = Offset(CENTRE - s * 140f, 414f)
        if (v.chance(50, salt = 3)) {
            limb(beside + Offset(3f, -26f), beside + Offset(3f + s * 9f, -52f), MoPropRed, 4f)
            chunk(beside + Offset(0f, -17f), 24f, 32f, MoPropSky, MoPropBlue, corner = 6f, drop = 4f)
        } else {
            beachBall(beside + Offset(0f, -17f), 17f, spin = 0.6f, listOf(MoPropRed, MoPropYellow, MoPropBlue))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = sunSide(v)
        puffAway(rig.mouth + Offset(s * 12f, 6f), rig.mouth + Offset(s * 78f, 10f), breathOut(bask(t, v)), size = 9f)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** He sets off a party popper over his shoulder and watches the confetti flutter all the way down. */
private object ConfettiPopper : MoAct("happy_confetti_popper", MoOccasion.Happy) {
    private const val POP_SECONDS = 3f
    private const val POP_OFFSET = 0.12f

    private fun sincePop(t: Float) = cycle(t, POP_SECONDS, offset = POP_OFFSET)

    private fun popperSide(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun popperArm(t: Float) = MoArm(Offset(30f, -50f + 8f * twitch(t, POP_SECONDS, beat = 0.25f, offset = POP_OFFSET)), bend = 0.4f)

    /** The way the cone points: up, and inward over his shoulder. */
    private fun aim(s: Float): Offset = Offset(-s * 0.33f, -0.944f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = sincePop(t)
        val s = popperSide(v)
        val kick = twitch(t, POP_SECONDS, beat = 0.4f, offset = POP_OFFSET)
        val thrown = 1f - ease((c - 0.4f) / 0.2f) + ease((c - 0.94f) / 0.06f)
        val free = mix(MoArm(Offset(42f, -18f), bend = 0.4f), MoArm(Offset(36f, -56f), bend = 0.3f), thrown.coerceIn(0f, 1f))
        val fall = ease((c - 0.1f) / 0.8f)
        val eye = if (c < 0.1f) {
            MoEye(shape = MoEyeShape.Happy)
        } else {
            MoEye(iris = 0.8f, gaze = mix(Offset(-s * 0.3f, -0.9f), Offset(0f, 0.4f), fall))
        }
        val seconds = c * POP_SECONDS
        // The bang is for us. Then his face goes up after the confetti and down with it, and comes back for the next one.
        val nod = body.nodsDown(track(c, 0.05f to 0f, 0.15f to -20f, 0.26f to -20f, 0.8f to 14f, 0.88f to 14f, 0.98f to 0f), most = 7f)
        return moIdle(t, energy = 1.3f).let { idle ->
            idle.copy(
                leftEye = eye,
                rightEye = eye,
                mouth = if (c < 0.35f) MoMouth.Beam else MoMouth.Grin(open = 0.8f),
                leftArm = if (s < 0f) popperArm(t) else free,
                rightArm = if (s < 0f) free else popperArm(t),
                // He ducks at the bang and springs back up.
                squash = idle.squash + if (seconds < 0.4f) -0.04f * sin(seconds / 0.4f * TAU) else 0f,
                flare = 16f * kick,
                tilt = -s * 2f,
                legs = MoLeg(roll = -22f * kick).both(),
                offset = Offset(0f, -8f * kick),
                nod = nod,
            )
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = popperSide(v)
        val colour = v.of(listOf(MoPropPurple, MoPropBlue, MoPropRed, MoPropTeal), salt = 2)
        val hand = if (s < 0f) rig.leftHand else rig.rightHand
        val axis = aim(s)
        val across = Offset(-axis.y, axis.x)
        val point = hand - axis * 8f
        fun along(f: Float, w: Float) = point + axis * (70f * f) + across * (21f * f * w)
        shape(colour, point.x to point.y, along(1f, 1f).let { it.x to it.y }, along(1f, -1f).let { it.x to it.y })
        limb(along(0.45f, 0.6f), along(0.45f, -0.6f), MoPropWhite, 5f)
        limb(along(0.7f, 0.75f), along(0.7f, -0.75f), MoPropWhite, 5f)
        // Open at the wide end, and we look a little way into it: that is where the confetti came from.
        val rim = along(1f, 0f)
        withTransform({ rotate(atan2(across.y, across.x) * 360f / TAU, rim) }) {
            oval(rim, 24f, 9f, MoPropGold)
            oval(rim, 18f, 5f, MoPropInk)
        }
        grip(rig, s)
        val bang = sincePop(t) * POP_SECONDS / 0.25f
        if (bang < 1f) sparkle(along(1.2f, 0f), 24f, 1f - bang, MoSpark)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = confetti(t, v, behindHim = true)

    override fun DrawScope.foreground(t: Float, v: MoVariant) = confetti(t, v, behindHim = false)

    /**
     * The pieces of one pop. Most come down on either side of him. The rest fall behind him, so none
     * ever lies on his face, and each keeps to its layer from the bang to the floor.
     */
    private fun DrawScope.confetti(t: Float, v: MoVariant, behindHim: Boolean) {
        val c = sincePop(t)
        val s = popperSide(v)
        val palette = listOf(MoPropPink, MoPropSky, MoPropYellow, MoPropMint, MoPropPurple, MoPropRed)
        val first = v.pick(palette.size, salt = 1)
        val pieces = 26 + v.pick(13, salt = 4)
        // The pieces scatter at once, so where the cone's mouth is on a body in between is near enough.
        val arm = popperArm(t)
        val mouth = Offset(CENTRE + s * (92f + arm.reach.x), 336f + arm.reach.y) + aim(s) * 56f
        for (index in 0 until pieces) {
            val fallsBehind = index % 3 == 0
            if (fallsBehind != behindHim) continue
            // Up and inward in a fan, never far outward, where the edge of the picture is.
            val degrees = mix(-62f, 12f, scatter(index, 1))
            val angle = degrees / 180f * PI.toFloat()
            val height = mix(70f, 190f, scatter(index, 2))
            val burst = 1f - (1f - min(c / 0.16f, 1f)).let { it * it }
            val peak = mouth + Offset(s * sin(angle), -cos(angle)) * (height * burst)
            // Quick pieces land and lie there; slow ones are still in the air at the next pop.
            val floor = mix(414f, 426f, scatter(index, 3))
            val speed = mix(190f, 460f, scatter(index, 4))
            val falling = max(c - 0.14f, 0f) / 0.86f
            val landing = max(floor - peak.y, 0f) / speed
            val landed = falling >= landing
            // A landed piece keeps the place and the turn it had when it touched down.
            val inTheAir = min(falling, landing)
            val airTime = t - (falling - inTheAir) * 0.86f * POP_SECONDS
            val flutter = 10f * sin(airTime * 4f + index) * ease(inTheAir * 4f)
            val end = when {
                fallsBehind -> CENTRE + mix(-80f, 80f, scatter(index, 5))
                else -> CENTRE + (if (index % 2 == 0) s else -s) * mix(94f, 150f, scatter(index, 5))
            }
            // Most of the way out while it is still above his eyes, and he holds his face up to it.
            val still = 1f - inTheAir / max(landing, 0.01f)
            val at = Offset(
                (mix(end, peak.x, still.pow(5)) + flutter).coerceIn(-38f, 268f),
                min(peak.y + falling * speed, floor),
            )
            val colour = palette[(first + index % 4) % palette.size].copy(alpha = 1f - ease((c - 0.88f) / 0.12f))
            if (index % 5 == 0) {
                drawCircle(colour, 5f, at)
            } else {
                // It settles flat once it lies on the floor.
                val flat = if (landed) ease((falling - landing) / 0.03f) else 0f
                val flip = mix(abs(cos(airTime * 6f + index)), 1f, flat)
                block(at, 15f, max(10f * flip, 4f), colour, corner = 3f)
            }
        }
    }

    override val sparkles get() = false
}

internal val happyActs4: List<MoAct> = listOf(
    ToyTrainLap,
    AlmostCartwheel,
    SkyLanterns,
    BlowingBubbles,
    Sunbathing,
    ConfettiPopper,
)
