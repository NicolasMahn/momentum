package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropNight
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.FOOTING
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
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
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.nodsDown
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The wind-down hour, on his feet: he is tired and fighting it, or has stopped fighting. None of
 * these is in bed, so none is Strong.
 */

/** 0 before [from], 1 after [to], eased in between. */
private fun ramp(p: Float, from: Float, to: Float): Float = if (to <= from) 0f else ease((p - from) / (to - from))

/** Trying to stay up: his head sinks, lids closing, he jerks awake, and checks to both sides whether anyone saw. You did. */
private object NoddingOff : MoAct("sleepy_nodding_off", MoOccasion.Sleepy) {
    private const val SINK_END = 0.66f
    private const val JERK_END = 0.72f

    /** How far his face tips by the time he is gone, and how far he turns to look round, which leaves his feet where they are. */
    private const val CHIN_DOWN = 23f
    private const val LOOK_ROUND = 30f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // 0.35 into the loop he is already half way down, which is the frame a still picture needs.
    private fun progress(t: Float, v: MoVariant) = cycle(t, v.between(5.5f, 7f, salt = 2), offset = 0.35f)

    private fun nod(p: Float, v: MoVariant): Float {
        if (p >= JERK_END) return 0f
        if (p >= SINK_END) return 1f - ramp(p, SINK_END, SINK_END + 0.025f)
        // False dips: he catches himself once or twice before the one that gets him.
        var dips = 0f
        for (index in 0 until v.pick(3, salt = 3)) {
            val into = (p - (0.12f + index * 0.16f)) / 0.09f
            if (into in 0f..1f) dips += 0.15f * sin(into * PI.toFloat())
        }
        return ease(p / SINK_END) + dips
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = progress(t, v)
        val side = side(v)
        val nod = nod(p, v)
        val jerk = if (p in SINK_END..JERK_END) sin((p - SINK_END) / (JERK_END - SINK_END) * PI.toFloat()) else 0f
        val alert = ramp(p, SINK_END, SINK_END + 0.02f) * (1f - ramp(p, 0.95f, 1f))
        // Left, right, and there you are.
        val check = -ramp(p, 0.725f, 0.765f) + 2f * ramp(p, 0.80f, 0.845f) - ramp(p, 0.88f, 0.92f)
        val eye = MoEye(
            lidDrop = (0.25f + 0.6f * nod) * (1f - alert),
            gaze = Offset(0.75f * check, 0.6f * nod),
            iris = mix(0.76f, 0.5f, alert),
            scale = 1f + 0.05f * alert,
        )
        val idle = moIdle(t, energy = 0.5f)
        val propped = v.chance(35, salt = 4)
        // On the clock and not on the nod: a false dip would throw the mitten up and let it drop.
        val prop = if (propped) ramp(p, 0.08f, 0.20f) * (1f - ramp(p, SINK_END, SINK_END + 0.025f)) else 0f
        // Out on the edge of his face: beside the eye, below it, and far enough that the mitten
        // breaks his outline instead of sitting orange on orange inside it.
        val onCheek = swung(MoArm.Down, MoArm(Offset(14f, -28f), bend = 0.6f), prop)
            // For the whole loop on a propped day: switching layers as the mitten rises would pop.
            .copy(inFront = true.takeIf { propped })
        // Asleep he hangs over one leg and the other foot tips up. The jerk has him off the floor, toes last.
        fun leg(on: Float) = MoLeg(roll = (if (on == side) 0f else 22f * ramp(nod, 0.6f, 1f)) * (1f - jerk) - 36f * jerk)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (alert > 0.3f) MoBrows(MoBrowKind.Raised, lift = 6f * alert) else MoBrows(),
            mouth = when {
                p in SINK_END..0.74f -> MoMouth.Oh(7f)
                alert > 0.05f -> MoMouth.Flat(12f)
                nod > 0.8f -> MoMouth.Oh(5f)
                else -> MoMouth.Flat(10f)
            },
            leftArm = if (side < 0f) onCheek else MoArm.Down,
            rightArm = if (side > 0f) onCheek else MoArm.Down,
            legs = MoLegs(leg(-1f), leg(1f)),
            facing = LOOK_ROUND * check,
            nod = body.nodsDown(CHIN_DOWN, most = 16f) * nod,
            tilt = side * (2f + (FOOTING - 2f) * nod),
            sway = idle.sway + side * 28f * nod,
            flare = -14f * nod + 12f * jerk,
            squash = idle.squash - 0.05f * nod + 0.04f * jerk,
            offset = Offset(0f, -16f * jerk),
            hips = Offset(0f, -6f * nod),
            blinks = alert < 0.1f,
        )
    }
}

/** Asleep in a saucer candle holder, flame turned low, squirming now and then to get comfortable. */
private object CandleHolderBed : MoAct("sleepy_candle_holder_bed", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private const val BREATH = 3.6f

    /** The top of the wax: still under his mouth on the low body, and he plainly sits in it. */
    private const val RIM = 358f

    /** How far from his middle his mittens hang over the wax. */
    private const val HANDS = 97f

    /** Where the wax ran over its edge, off his middle, and how far down it got before it set. */
    private val DRIPS = listOf(-101f to 30f, -74f to 14f, -28f to 24f, 22f to 11f, 58f to 34f, 98f to 19f)

    private fun colours(v: MoVariant) = v.of(
        listOf(MoPropGold to MoPropGoldDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark),
        salt = 1,
    )

    private fun squirmPeriod(v: MoVariant) = BREATH * (2 + v.pick(3, salt = 3))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val breath = pulse(t, BREATH)
        val period = squirmPeriod(v)
        // Half a period in, so the still picture is the settled one.
        val squirm = twitch(t, period, beat = 1.3f, offset = 0.5f)
        val content = twitch(t, period, beat = 1.6f, offset = 0.5f - 1.3f / period)
        val asleep = moIdle(t, energy = 0.35f).copy(
            leftEye = MoEye(shape = MoEyeShape.Shut),
            rightEye = MoEye(shape = MoEyeShape.Shut),
            mouth = MoMouth.Smile(width = 12f + 3f * content, depth = 9f + 3f * content),
            armsInFront = true,
            flare = v.between(-34f, -24f, salt = 4) + 8f * breath,
            squash = 0.02f * breath - 0.01f,
            tilt = 2f + 3f * squirm * sin(t * 9f + 1f),
            hips = Offset(4f * squirm * sin(t * 9f), 0f),
            blinks = false,
        )
        // He squirms, and his mittens stay where they hang over the rim.
        fun onRim(side: Float) = MoArm(asleep.reachTo(overRim(side), side, MoBodies.of(body)), bend = 0.2f, hold = MoHold.Over)
        return asleep.copy(leftArm = onRim(-1f), rightArm = onRim(1f))
    }

    private fun overRim(side: Float) = Offset(CENTRE + side * HANDS, RIM + 2f)

    override fun DrawScope.world(t: Float, v: MoVariant) {
        floorShadow(CENTRE, 156f, MoPropShadow)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val (colour, ledge) = colours(v)
        // The ring is drawn first and half of it disappears behind the dish, so it reads as attached.
        val handle = Offset(CENTRE + (if (v.chance(50, salt = 2)) 1f else -1f) * 130f, 396f)
        drawCircle(ledge, radius = 19f, center = handle + Offset(0f, 5f), style = Stroke(9f))
        drawCircle(colour, radius = 19f, center = handle, style = Stroke(9f))
        chunk(Offset(CENTRE, 418f), width = 300f, height = 15f, colour, ledge, corner = 7f, drop = 6f)
        // A fat stub of a candle with him as its flame. The wax and its drips are what make this a
        // candlestick: a bare holder of his size is a teacup, and he is in the bath.
        block(Offset(CENTRE, (RIM + 412f) / 2f), 218f, 412f - RIM, MoPropCream, corner = 14f)
        chunk(Offset(CENTRE, 402f), width = 236f, height = 20f, colour, ledge, corner = 8f, drop = 4f)
        for ((x, length) in DRIPS) {
            val top = Offset(CENTRE + x, RIM + 9f)
            limb(top + Offset(2.5f, 3f), top + Offset(2.5f, length + 3f), MoPropSand, 15f)
            limb(top, top + Offset(0f, length), MoPropCream, 15f)
        }
        block(Offset(CENTRE, RIM + 5f), 224f, 12f, MoPropCream, corner = 6f)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Sheep hop a tiny fence at his feet. His head goes along with each, and sinks a little further with every landing. */
private object CountingSheep : MoAct("sleepy_counting_sheep", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    /** The line of sheep repeats after so many seconds, in which it has moved on by [LINE]. */
    private const val ROUND = 6f
    private const val LINE = 310f
    private const val HOP_WIDTH = 110f
    private const val HOP_HEIGHT = 26f
    private const val GROUND = 404f

    // As big as they can be while the top of a hop still passes under the low body's mouth.
    private const val SHEEP_SCALE = 1.4f

    /** From the middle of a sheep to its nose: this far outside the picture, none of it shows. */
    private const val HALF_A_SHEEP = 32f

    /** How far his head goes along with a sheep, to each side. */
    private const val ALONG = 17f

    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f
    private fun count(v: MoVariant) = 2 + v.pick(2, salt = 2)
    private fun gap(v: MoVariant) = LINE / count(v)

    /** How far the line has come. Sheep 0 is on top of its hop over the fence at 0, and the others follow a [gap] apart. */
    private fun gone(t: Float) = LINE * cycle(t, ROUND)

    /** How high a sheep is that is this far [past] the fence. */
    private fun hop(past: Float): Float = if (abs(past) < HOP_WIDTH / 2f) cos(past / HOP_WIDTH * PI.toFloat()) else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val gap = gap(v)
        // From one sheep over the fence, at 0, to the next one there, at 1. Half way he looks back for it.
        val between = (gone(t) / gap).mod(1f)
        val watched = gap * (between - ramp(between, 0.38f, 0.62f))
        val over = max(hop(gap * between), hop(gap * (between - 1f)))
        val since = (between - HOP_WIDTH / 2f / gap).mod(1f)
        val dip = if (since < 0.08f) ease(since / 0.08f) else 1f - ease((since - 0.08f) / 0.6f)
        val aside = (dir(v) * watched / 75f).coerceIn(-1f, 1f)
        val eye = MoEye(gaze = Offset(0.6f * aside, 0.95f - 0.35f * over), lidDrop = 0.38f + 0.3f * dip)
        // The hop passes right under the low body's mouth.
        val room = if (body == MoBodyKind.Tall) 1f else 0.55f
        return moIdle(t, energy = 0.5f).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Smile(width = 11f, depth = 7f),
            // He hardly turns, so neither comes before him.
            leftArm = MoArm.Down.copy(inFront = false),
            rightArm = MoArm.Down.copy(inFront = false),
            facing = ALONG * aside,
            nod = room * (14f - 11f * over + 9f * dip),
            tilt = 1.5f - 2.5f * dip,
            flare = -5f * dip,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val dir = dir(v)
        val n = count(v)
        val gap = gap(v)
        val (wood, woodLedge) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropCream to MoPropGrey), salt = 3)
        val dark = if (v.chance(40, salt = 4)) n - 1 else -1
        // Never sheep 0: that is the one over the fence at t = 0, and the still frame wants it whole.
        val lamb = if (v.chance(35, salt = 5)) n - 1 else -1

        floorShadow(CENTRE, 42f, MoPropShadow)
        for (post in listOf(-24f, 24f)) {
            chunk(Offset(CENTRE + post, 410f), 9f, 26f, wood, woodLedge, corner = 4.5f, drop = 4f)
        }
        for (rail in listOf(403f, 415f)) {
            limb(Offset(CENTRE - 33f, rail + 2f), Offset(CENTRE + 33f, rail + 2f), woodLedge, 5f)
            limb(Offset(CENTRE - 33f, rail), Offset(CENTRE + 33f, rail), wood, 5f)
        }

        val gone = gone(t)
        val outside = max(CENTRE - picture.left, picture.right - CENTRE) + HALF_A_SHEEP
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            for (place in ceil((gone - outside) / gap).toInt()..floor((gone + outside) / gap).toInt()) {
                val index = place.mod(n)
                val size = SHEEP_SCALE * if (index == lamb) 0.6f else 1f
                val wool = if (index == dark) MoPropGreyDark else MoPropCream
                val skin = if (index == dark) MoPropCream else MoPropCharcoal
                sheep(past = gone - place * gap, dir, size, wool, skin)
            }
        }
    }

    private fun DrawScope.sheep(past: Float, dir: Float, size: Float, wool: Color, skin: Color) {
        val x = CENTRE + dir * past
        val hop = hop(past)
        val air = ease(hop / 0.3f)
        // How far through the jump it is, counted from take-off.
        val through = (past / HOP_WIDTH + 0.5f).coerceIn(0f, 1f)
        // A leg swings 4 either way, so a stride takes it 16 along.
        val stride = past / size / 16f * 2f * PI.toFloat()
        floorShadow(x, 17f * size * (1f - 0.4f * hop), MoPropShadow)
        withTransform({
            translate(0f, -HOP_HEIGHT * hop)
            scale(size, size, Offset(x, FEET - 3f))
            // Nose up on the way over, nose down on the way back to the grass.
            rotate(-dir * 14f * sin(through * 2f * PI.toFloat()), Offset(x, GROUND))
        }) {
            val body = Offset(x, GROUND - 2f * abs(sin(stride)) * (1f - air))
            for ((legX, lead) in listOf(-9f to -1f, -4f to 1f, 4f to -1f, 9f to 1f)) {
                // Trotting on the ground; in the air the front pair reaches forward and the back pair trails.
                val trot = dir * lead * 4f * sin(stride) * (1f - air)
                val step = 3f * max(lead * cos(stride), 0f) * (1f - air)
                val leap = (if (legX > 0f) 1f else -1f) * 7f * hop
                limb(body + Offset(legX, 8f), Offset(x + legX + trot + leap, FEET - 3f - step - 4f * hop), skin, 3.5f)
            }
            puff(body, 15f, wool)
            drawCircle(wool, 5f, body + Offset(-dir * 15f, -2f))
            oval(body + Offset(dir * 15f, -5f), 7f, 6f, skin)
            oval(body + Offset(dir * 10f, -10f), 3.5f, 2.2f, skin)
        }
    }

    override val ownsTheFloor get() = true
}

/** The moon is a ceiling lamp on a pull chain: he tugs it dark, dozes, and his sagging arm tugs it on again. */
private object LightsOut : MoAct("sleepy_lights_out", MoOccasion.Sleepy) {
    private const val OFF_AT = 0.04f
    private const val ON_AT = 0.62f
    private const val LIFT_AT = 0.80f
    private const val PULL = 26f

    /** How far he turns up to the lamp. */
    private const val TO_THE_LAMP = 35f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f
    private fun progress(t: Float, v: MoVariant) = cycle(t, v.between(5.5f, 7f, salt = 5))

    /** How far the chain is pulled, 0 to 1. The lamp clicks whenever it reaches 1. */
    private fun pull(p: Float): Float = when {
        p < 2f * OFF_AT -> sin(p / (2f * OFF_AT) * PI.toFloat())
        p < 0.12f -> 0f
        // The sleeping arm sags slowly at first and drops the last bit, as a dozing arm does.
        p < ON_AT -> ((p - 0.12f) / (ON_AT - 0.12f)).let { it * it * it }
        p < LIFT_AT -> 1f
        else -> 1f - ramp(p, LIFT_AT, 1f)
    }

    private fun lit(p: Float) = p < OFF_AT || p >= ON_AT

    private fun moon(p: Float, side: Float) = Offset(CENTRE + side * 125f, 58f + 6f * pull(p))

    /** Where he has the knob, whichever way he faces: the chain hangs from the moon and not from him. */
    private fun knob(p: Float, side: Float, body: MoBody) = Offset(CENTRE + side * (body.shoulderHalf + 30f), body.shoulderY - 62f + PULL * pull(p))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = progress(t, v)
        val side = side(v)
        val asleep = ramp(p, 0.10f, 0.18f) * (1f - ramp(p, ON_AT, ON_AT + 0.02f))
        val atTheMoon = Offset(side * 0.5f, -0.9f)
        val shut = MoEye(shape = MoEyeShape.Shut)
        val heavy = MoEye(lidDrop = 0.5f, gaze = atTheMoon)
        val puzzled = MoEye(lidDrop = 0.3f, gaze = atTheMoon, iris = 0.62f)
        val dozing = p in 0.10f..ON_AT
        val oneEyed = p > ON_AT && p < LIFT_AT
        // The eye beside the lamp stays shut against the light, and the other one, which we see best, has a look.
        val lampEye = if (dozing || oneEyed) shut else heavy
        val otherEye = when {
            dozing -> shut
            oneEyed -> puzzled
            else -> heavy
        }
        // The light has his head up at once, and it goes down with the arm that is going to do it again.
        val away = ramp(p, 0.09f, 0.19f) * (1f - ramp(p, ON_AT, ON_AT + 0.06f))
        val facing = side * TO_THE_LAMP * (1f - away)
        val figure = MoBodies.of(body)
        val pulling = MoArm(figure.reachTo(knob(p, side, figure), side, facing), bend = 0.22f, hold = MoHold.Pinched)
        val idle = moIdle(t, energy = 0.5f)
        // No tilt, squash, offset or shake at all: the chain in his hand has to meet a moon that hangs in the world.
        return idle.copy(
            leftEye = if (side < 0f) lampEye else otherEye,
            rightEye = if (side > 0f) lampEye else otherEye,
            brows = if (oneEyed) MoBrows(MoBrowKind.Raised, lift = 5f + 3f * side, skew = -6f * side) else MoBrows(),
            mouth = when {
                dozing -> MoMouth.Smile(12f, 9f)
                oneEyed -> MoMouth.Oh(7f)
                else -> MoMouth.Flat(10f)
            },
            leftArm = if (side < 0f) pulling else MoArm.Down,
            rightArm = if (side > 0f) pulling else MoArm.Down,
            sway = idle.sway - side * 10f * asleep,
            flare = -8f * asleep,
            squash = 0f,
            facing = facing,
            nod = mix(-20f, 5f + 12f * pull(p), away),
            legs = MoLegs(turned = side * 0.3f),
            blinks = !dozing && !oneEyed,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val p = progress(t, v)
        val side = side(v)
        val moon = moon(p, side)
        threadFromAbove(moon, MoPropGreyDark, 3f)
        if (lit(p)) {
            drawCircle(MoPropMoon, 26f, moon)
            drawCircle(MoPropGrey.copy(alpha = 0.35f), 6f, moon + Offset(-8f, -6f))
            drawCircle(MoPropGrey.copy(alpha = 0.35f), 4f, moon + Offset(9f, 8f))
        } else {
            drawCircle(MoPropNight, 26f, moon)
            drawCircle(MoPropMoon.copy(alpha = 0.6f), 24.5f, moon, style = Stroke(3f))
            // With the lamp off, the real night comes out on the far side of the sky.
            val stars = listOf(Offset(-120f, 40f), Offset(-95f, 112f), Offset(-138f, 176f), Offset(58f, 24f))
            stars.take(3 + v.pick(2, salt = 4)).forEachIndexed { index, star ->
                val out = ramp(p, OFF_AT + index * 0.03f, OFF_AT + 0.08f + index * 0.03f)
                sparkle(Offset(CENTRE + side * star.x, star.y), 14f, out * (0.85f + 0.15f * wave(t + index, 1.7f)), MoPropMoon)
            }
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = progress(t, v)
        val side = side(v)
        val hand = if (side > 0f) rig.rightHand else rig.leftHand
        val top = moon(p, side) + Offset(0f, 26f)
        val end = v.pick(3, salt = 2)
        // A tassel is held by its strands, the others by the knob itself.
        val knob = hand + Offset(0f, if (end == 2) -26f else -12f)
        val beads = 13
        for (index in 0..beads) {
            val at = index.toFloat() / beads
            drawCircle(MoPropSilver, 3f, Offset(mix(top.x, knob.x, at), mix(top.y, knob.y, at)))
        }
        val (colour, ledge) = v.of(
            listOf(MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark, MoPropGold to MoPropGoldDark),
            salt = 3,
        )
        when (end) {
            0 -> {
                drawCircle(ledge, 8.5f, knob + Offset(0f, 3f))
                drawCircle(colour, 8.5f, knob)
            }
            1 -> {
                sparkle(knob + Offset(0f, 3f), 14f, 1f, ledge)
                sparkle(knob, 14f, 1f, colour)
            }
            else -> {
                for (strand in -1..1) limb(knob + Offset(0f, 2f), knob + Offset(strand * 4f, 18f), ledge, 3.5f)
                block(knob, 11f, 9f, colour, corner = 4f)
            }
        }
        grip(rig, side)
    }

    override val sparkles get() = false
}

/** A huge yawn, arms up and eyes squeezed shut. The sleeper in the sky catches it, and that sets him off again. */
private object SleepyCatchingYawn : MoAct("sleepy_catching_yawn", MoOccasion.Sleepy) {
    private const val PERIOD = 7f
    private const val TEAR_FROM = 0.91f
    private const val TEAR_SPAN = 0.30f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD)
        val side = side(v)
        val yawn = (1f - ramp(p, 0f, 0.14f)) + ramp(p, 0.80f, 1f)
        val looking = ramp(p, 0.24f, 0.32f) * (1f - ramp(p, 0.68f, 0.78f))
        val squeezed = yawn > 0.55f
        val tearOnLeft = v.chance(50, salt = 4)
        // The tear wells up as his eyes squeeze shut and rolls across the loop boundary, so nothing pops at t = 0.
        val tear = ((p - TEAR_FROM).mod(1f) / TEAR_SPAN).takeIf { it < 1f }
        fun eye(left: Boolean) = MoEye(
            shape = if (squeezed) MoEyeShape.Shut else MoEyeShape.Round,
            lidDrop = 0.55f - 0.1f * looking,
            gaze = Offset(side * 0.4f * looking, mix(0.3f, -0.9f, looking)),
            tear = if (left == tearOnLeft) tear else null,
        )
        // High and wide of his own silhouette: an arm reaching straight up would be orange on orange.
        val stretch = swung(MoArm.Down, MoArm(Offset(40f, -76f), bend = 0.25f), yawn)
        // Some days only the arm away from the sleeper goes up, and the other mitten goes to his hip.
        val oneArmed = v.chance(40, salt = 3)
        val lazy = if (oneArmed) mix(MoArm.Down, MoArm.Hip, yawn) else stretch
        return moIdle(t, energy = 0.6f).copy(
            leftEye = eye(left = true),
            rightEye = eye(left = false),
            brows = if (looking > 0.5f) MoBrows(MoBrowKind.Raised, lift = 2f) else MoBrows(),
            mouth = when {
                yawn > 0.05f -> MoMouth.Yawn(open = yawn)
                p in 0.16f..0.28f -> MoMouth.Chew(open = 0.3f * abs(wave(t, 0.35f)))
                else -> MoMouth.Flat(10f)
            },
            leftArm = if (side < 0f) lazy else stretch,
            rightArm = if (side > 0f) lazy else stretch,
            // The stretch goes all the way through him, up on his toes.
            legs = MoLeg(roll = -28f * yawn).both().copy(turned = side * 0.3f),
            hips = Offset(0f, -8f * yawn),
            facing = side * 36f * looking,
            nod = -10f * yawn - 18f * looking,
            flare = 16f * yawn,
            squash = 0.05f * yawn - 0.01f,
            tilt = -side * 2f * yawn,
            blinks = !squeezed,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val p = cycle(t, PERIOD)
        val caught = ramp(p, 0.30f, 0.40f) * (1f - ramp(p, 0.52f, 0.62f))
        val centre = Offset(CENTRE + side(v) * 114f, 58f)
        val swell = 1f + 0.06f * caught
        val face = when (v.pick(3, salt = 2)) {
            0 -> {
                drawCircle(MoPropMoon, 34f * swell, centre)
                MoPropGreyDark
            }
            1 -> {
                withTransform({
                    translate(centre.x, centre.y)
                    scale(swell, swell, Offset.Zero)
                }) {
                    shape(
                        MoPropGold, 0f to -35f, 11f to -14f, 34f to -9f, 18f to 8f,
                        21f to 31f, 0f to 21f, -21f to 31f, -18f to 8f, -34f to -9f, -11f to -14f,
                    )
                }
                MoPropWoodDark
            }
            else -> {
                puff(centre + Offset(0f, 2f), 33f * swell, MoPropSilver)
                MoPropGreyDark
            }
        }
        for (eye in listOf(-11f, 11f)) {
            curve(centre + Offset(eye - 6f, -6f), centre + Offset(eye, 2f), centre + Offset(eye + 6f, -6f), face, 3.5f)
        }
        oval(centre + Offset(0f, 10f), 4f + 3f * caught, 2f + 8f * caught, face)
    }

    override val sparkles get() = false
}

/** His blanket is too short: up to his chin and his feet are out, down over his feet and his belly is bare. */
private object BlanketTooShort : MoAct("sleepy_blanket_too_short", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private const val WIDTH = 212f

    /** Pulled down, the blanket reaches past his soles. With a toe still out it would warm neither end of him. */
    private const val ON_THE_FLOOR = FEET + 5f

    private fun period(v: MoVariant) = v.between(5.5f, 7f, salt = 4)

    // 0.2 into the loop the blanket is up and his feet are out, which is the picture that explains it.
    private fun round(t: Float, v: MoVariant) = cycle(t, period(v), offset = 0.2f)

    private fun up(t: Float, v: MoVariant) = round(t, v).let { ramp(it, 0f, 0.15f) * (1f - ramp(it, 0.45f, 0.60f)) }

    /** With his belly bare he looks at the viewer, and it is all their fault. */
    private fun reproach(t: Float, v: MoVariant) = round(t, v).let { ramp(it, 0.64f, 0.70f) * (1f - ramp(it, 0.90f, 0.97f)) }

    /**
     * The blanket's top edge when pulled up, and its height: from under his mouth down to the top of
     * his feet, which still leaves them out and gives the short low body enough cloth to read as one.
     */
    private fun topUp(body: MoBodyKind) = MoBodies.of(body).mouth.y + if (body == MoBodyKind.Tall) 16f else 18f
    private fun height(body: MoBodyKind) = (if (body == MoBodyKind.Tall) 404f else 403f) - topUp(body)
    private fun top(body: MoBodyKind, up: Float) = mix(ON_THE_FLOOR - height(body), topUp(body), up)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val up = up(t, v)
        val leftFoot = v.chance(50, salt = 3)
        // A little heavier with every tug, over three tugs, and then he pulls himself together.
        val heavier = 0.15f * pulse(t, 3f * period(v))
        val reproach = reproach(t, v)
        val down = Offset(0f, 1f - reproach)
        val peeking = MoEye(lidDrop = mix(0.6f - 0.2f * reproach, 0.3f, up) + heavier, gaze = down)
        val drooping = MoEye(lidDrop = mix(0.6f - 0.2f * reproach, 0.7f, up) + heavier, gaze = down)
        val wiggle = ramp(up, 0.5f, 1f)
        fun leg(big: Boolean, phase: Float) = MoLeg(roll = (if (big) 30f else 14f) * wiggle * pulse(t + phase, 0.5f))
        val onTheEdge = MoArm(Offset(-22f, top(body, up) - MoBodies.of(body).shoulderY), bend = 0.5f, hold = MoHold.Over)
        return moIdle(t, energy = 0.5f).copy(
            leftEye = if (leftFoot) peeking else drooping,
            rightEye = if (leftFoot) drooping else peeking,
            brows = if (up > 0.5f) MoBrows(MoBrowKind.Raised, skew = if (leftFoot) 0f else 6f) else MoBrows(MoBrowKind.Worried),
            mouth = if (up > 0.5f) MoMouth.Oh(5f) else MoMouth.Pout,
            leftArm = onTheEdge,
            rightArm = onTheEdge,
            armsInFront = true,
            legs = MoLegs(leg(leftFoot, 0f), leg(!leftFoot, 0.13f)),
            nod = 8f * (1f - reproach),
            tilt = 1.5f * wiggle * wave(t, 0.8f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (colour, ledge) = v.of(
            listOf(MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark, MoPropMint to MoPropTealDark, MoPropPurple to MoPropPurpleDark),
            salt = 1,
        )
        val height = height(rig.body.kind)
        val up = up(t, v)
        val top = top(rig.body.kind, up)
        val left = rig.leftHand
        val right = rig.rightHand
        val sway = 3f * wave(t, 2.6f)
        // It hangs from his two mittens: it sags between them and its corners drop past them.
        val droop = 0.34f * height
        val edge = listOf(
            Offset(CENTRE - WIDTH / 2f + 4f, top + droop), Offset(left.x - 22f, top - 1f), Offset(left.x, top - 7f),
            Offset(CENTRE, top + 0.26f * height),
            Offset(right.x, top - 7f), Offset(right.x + 22f, top - 1f), Offset(CENTRE + WIDTH / 2f - 4f, top + droop),
        )
        // On the floor its waves lie flat, because a toe would look out under each of them, and only the
        // ends of the fringe show.
        val low = top + height - 3f + 4f * (1f - up)
        val hem = hem(right = Offset(CENTRE + WIDTH / 2f + sway, low), left = Offset(CENTRE - WIDTH / 2f + sway, low))
            .map { it.copy(y = min(it.y, FEET + 3f)) }
        fringe(hem.map { it.copy(y = min(it.y, FEET - 2f)) }, ledge)
        val blanket = softOutline(edge + hem)
        drawPath(blanket, colour)
        when (v.pick(3, salt = 2)) {
            0 -> for (column in -2..2) {
                drawCircle(MoPropCream, 5f, Offset(CENTRE + column * 38f + sway * 0.6f, top + height * if (column % 2 == 0) 0.68f else 0.46f))
            }
            1 -> clipPath(blanket) { band(hem, above = 0.26f * height, MoPropCream) }
            else -> Unit
        }
        for ((hand, out) in listOf(left to -1f, right to 1f)) for (spread in listOf(-16f, 12f)) {
            fold(hand + Offset(out * spread * 0.4f, 12f), Offset(hand.x + out * spread + sway, top + height * 0.86f), ledge)
        }
    }

    // The blanket hangs to the floor on both sides of him, over where his neglected things would lie.
    override val ownsTheFloor get() = true
}

internal val sleepyActs1: List<MoAct> = listOf(
    NoddingOff,
    CandleHolderBed,
    CountingSheep,
    LightsOut,
    SleepyCatchingYawn,
    BlanketTooShort,
)
