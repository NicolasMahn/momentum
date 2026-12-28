package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.ABOVE_THE_PICTURE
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
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoLight
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.body
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.elbow
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.likeness
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.quadTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.shoulder
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/*
 * Proud, second helping: the small and middling kinds of pride. Every act runs on one loop cut
 * into phases, and everything that changes between phases rides on a ramp, so nothing jumps.
 */

/** 0 before [from], 1 after [to], eased in between: the edge of a phase. */
private fun ramp(c: Float, from: Float, to: Float): Float = ease((c - from) / max(to - from, 0.001f))

/** 1 inside [from]..[to] and 0 outside, with eased edges [edge] wide. */
private fun during(c: Float, from: Float, to: Float, edge: Float = 0.04f): Float =
    ramp(c, from, from + edge) * (1f - ramp(c, to - edge, to))

/** A nod of [degrees] down, or as far as the low body has room for before his mouth is on the cold band at his base. */
private fun MoBody.nodsDown(degrees: Float): Float = if (kind == MoBodyKind.Low) degrees.coerceAtMost(6f) else degrees

/** Hands on the hips. [MoArm.Hip] tucks the mitten inside his silhouette, where no pose can be read. */
private val AKIMBO = MoArm(Offset(2f, 32f), bend = 0.9f)

/** A spotlight finds him: he tests it with a step to the side, it follows, and he basks in it. */
private object IsThatLightForMe : MoAct("proud_is_that_light_for_me", MoOccasion.Proud, intensity = MoIntensity.Mild) {
    private const val LOOP = 9f
    private const val STEP = 42f

    /** How far he turns up to the lamp, and how far to its side he basks: so little that his arms stay beside him. */
    private const val LAMPWARD = 35f
    private const val BASKS_AT = 12f

    private fun c(t: Float) = cycle(t, LOOP, offset = 0.6f)

    /** A step to the side, from [from] to [to]: one foot goes, his weight follows, and the other foot comes after. */
    private class SideStep(private val from: Float, private val to: Float) {
        fun firstFoot(c: Float) = part(c, 0f, 0.5f)

        fun weight(c: Float) = part(c, 0.2f, 0.8f)

        fun secondFoot(c: Float) = part(c, 0.5f, 1f)

        private fun part(c: Float, start: Float, end: Float) = ramp(c, mix(from, to, start), mix(from, to, end))
    }

    private val away = SideStep(0.12f, 0.23f)
    private val home = SideStep(0.27f, 0.38f)

    /** How far out of his spot he is, from 0 to 1. The light has just reached him there when he steps back. */
    private fun stepOut(c: Float) = away.weight(c) - home.weight(c)

    private fun first(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun lampSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = c(t)
        val out = stepOut(c)
        val way = first(v)
        // A leg whose foot is [at] of the way out, on the side of him he steps to or on the other.
        fun leg(at: Float, onThatSide: Boolean) =
            MoLeg(lift = 40f * at * (1f - at), swing = (if (onThatSide) STEP else -STEP) * (at - out))
        val leading = leg(away.firstFoot(c) - home.secondFoot(c), onThatSide = true)
        val following = leg(away.secondFoot(c) - home.firstFoot(c), onThatSide = false)
        val leaning = pulse(away.weight(c), 1f) - pulse(home.weight(c), 1f)
        // He asks the lamp, then the pool at his feet, then the lamp again, and lifts his face into the light for us.
        val asksLamp = 1f - ramp(c, 0.12f, 0.16f) + during(c, 0.4f, 0.54f) + ramp(c, 0.96f, 1f)
        val asksPool = during(c, 0.12f, 0.44f)
        val basks = 1f - asksLamp - asksPool
        val lamp = lampSide(v)
        val facing = lamp * (LAMPWARD * asksLamp + BASKS_AT * basks) + way * 15f * asksPool
        val gaze = Offset(lamp * 0.4f, -0.8f) * asksLamp + Offset(way * 0.3f * out, 0.8f) * asksPool
        val basking = c in 0.5f..0.95f
        val eye = if (basking) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = gaze)
        val bask = during(c, 0.5f, 0.99f, edge = 0.05f)
        val shape = MoBodies.of(body)
        fun arm(side: Float) = mix(MoArm.Down, MoArm(Offset(40f, -20f), bend = 0.3f).stayingPut(shape, side, facing), bask)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (basking) MoBrows() else MoBrows(MoBrowKind.Raised, lift = 3f),
            mouth = when {
                c < 0.12f -> MoMouth.Oh(6f)
                c < 0.4f -> MoMouth.Flat(8f)
                c < 0.5f -> MoMouth.Smile(14f, 10f)
                c < 0.95f -> MoMouth.Smile(19f, 16f)
                else -> MoMouth.Oh(6f)
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            // His feet step to the side, whatever he looks at.
            legs = if (way > 0f) MoLegs(following, leading, turned = 0f) else MoLegs(leading, following, turned = 0f),
            facing = facing,
            nod = -25f * asksLamp + shape.nodsDown(18f) * asksPool - 10f * basks,
            tilt = way * 4f * leaning + 1.5f * bask * wave(t, 2.4f),
            squash = idle.squash + 0.015f * bask,
            offset = Offset(way * STEP * out, 0f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        // Only warm light: a cold beam at this strength is a grey board standing behind him.
        val tint = v.of(listOf(MoPropYellow, MoPropGold), salt = 2)
        // The light is the same step played late, so it always trails him and always comes home.
        val lag = v.between(0.4f, 0.7f, salt = 4)
        val x = CENTRE + first(v) * STEP * stepOut(c(t - lag))
        // The lamp is always in the picture, however little of the sky his state shows, so the beam
        // has something to come from.
        val lamp = Offset(if (lampSide(v) > 0f) 246f else -16f, max(picture.top + 26f, -50f))
        val beam = Path().apply {
            moveTo(lamp.x, lamp.y)
            lineTo(x + 104f, FEET - 5f)
            lineTo(x - 104f, FEET - 5f)
            close()
        }
        drawPath(beam, tint.copy(alpha = 0.26f))
        oval(Offset(x, FEET - 5f), 110f, 11f, tint.copy(alpha = 0.5f))
        threadFromAbove(lamp, MoPropGreyDark, 5f)
        withTransform({ rotate(atan2(lamp.x - x, FEET - 5f - lamp.y) * 180f / PI.toFloat(), lamp) }) {
            block(lamp, 36f, 28f, MoPropCharcoal, corner = 9f)
            oval(lamp + Offset(0f, 13f), 15f, 5f, tint)
        }
    }

    override val ownsTheFloor get() = true
}

/** He blows a limp little flag into flying, stands proud while it streams, and watches it droop again. */
private object TheLimpFlag : MoAct("proud_the_limp_flag", MoOccasion.Proud) {
    private const val POLE = 220f
    private const val STANDS_ASIDE = 26f
    private const val TO_THE_FLAG = 38f
    private const val COLUMNS = 5
    private const val LENGTH = 46f
    private const val HEIGHT = 38f

    private fun c(t: Float) = cycle(t, 6.5f, offset = 0.42f)

    private fun flyEnd(v: MoVariant) = 0.32f + v.between(0.35f, 0.5f, salt = 5)

    private fun poleTop(v: MoVariant) = v.between(250f, 275f, salt = 4)

    /** How far the flag is out, from hanging (0) to streaming (1). The breath needs a moment to arrive. */
    private fun fly(c: Float, v: MoVariant): Float {
        val end = flyEnd(v)
        return ramp(c, 0.15f, 0.32f) * (1f - ramp(c, end, end + (1f - end) * 0.8f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = c(t)
        val end = flyEnd(v)
        val inhale = during(c, 0f, 0.16f, edge = 0.06f)
        val blow = during(c, 0.12f, 0.34f)
        val proud = during(c, 0.3f, end + 0.08f, edge = 0.07f)
        val toUs = during(c, 0.46f, end + 0.03f, edge = 0.05f)
        val eye = MoEye(gaze = lerp(Offset(0.5f, -0.1f), Offset.Zero, toUs), lidDrop = 0.2f * blow)
        val droop = ramp(c, end, 1f)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                c < 0.12f -> MoBrows(MoBrowKind.Raised, lift = 3f)
                c > end + 0.05f -> MoBrows(MoBrowKind.Raised, lift = 3f * droop)
                else -> MoBrows()
            },
            mouth = when {
                c < 0.12f -> MoMouth.Oh(6f + 2f * inhale)
                c < 0.32f -> MoMouth.Whistle
                c < end -> MoMouth.Beam
                droop < 0.7f -> MoMouth.Smile(17f - 8f * ease(droop / 0.7f), 15f - 9f * ease(droop / 0.7f))
                else -> MoMouth.Oh(6f)
            },
            leftArm = mix(MoArm.Down, AKIMBO, proud),
            legs = MoLegs(turned = 0.35f),
            // Less far round once he beams at it: the beam is as wide as his face.
            facing = mix(mix(TO_THE_FLAG, 28f, during(c, 0.28f, 1f, edge = 0.06f)), 12f, toUs),
            // His head goes back for the breath and down after the drooping cloth.
            nod = track(c, 0f to 5f, 0.11f to -10f, 0.18f to 3f, 0.34f to 0f, end to 0f, 1f to 5f),
            squash = idle.squash + 0.04f * inhale - 0.05f * blow + 0.02f * proud,
            tilt = 3f * blow,
            flare = -4f * blow,
            offset = Offset(-STANDS_ASIDE, 0f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val top = poleTop(v)
        floorShadow(POLE, 24f, MoPropShadow)
        limb(Offset(POLE, FEET - 14f), Offset(POLE, top), MoPropWood, 6f)
        // Set in a stone: a pole that comes out of a patch of green is a hole on a golf course.
        chunk(Offset(POLE, FEET - 8f), 42f, 16f, MoPropGrey, MoPropGreyDark, corner = 5f)

        val fly = fly(c(t), v)
        val angle = mix(80f, 0f, fly) * PI.toFloat() / 180f
        // The middle line of the cloth at a column; the hoist is pinned, so the ripple grows along it.
        fun spine(column: Float): Offset {
            val d = column / COLUMNS * LENGTH
            val ripple = sin(column * 1.2f - t * 9f) * 4f * fly * (column / COLUMNS)
            return Offset(POLE + 2f + d * cos(angle), top + 6f + HEIGHT / 2f + d * sin(angle) + ripple)
        }
        val form = v.pick(3, salt = 2)
        fun half(column: Float) = if (form == 1) HEIGHT / 2f * (1f - 0.9f * column / COLUMNS) else HEIGHT / 2f
        val columns = (0..COLUMNS).map { it.toFloat() }
        val upper = columns.map { spine(it) - Offset(0f, half(it)) }
        val lower = columns.reversed().map { spine(it) + Offset(0f, half(it)) }
        val notch = if (form == 2) listOf(spine(COLUMNS - 1.4f)) else emptyList()
        val colour = v.of(listOf(MoPropRed, MoPropBlue, MoPropPurple, MoPropTeal, MoPropPink), salt = 1)
        shape(colour, *(upper + notch + lower).map { it.x to it.y }.toTypedArray())

        // The emblem only shows once the cloth is open enough to carry it.
        val open = ramp(fly, 0.45f, 0.9f)
        val at = spine(if (form == 1) 1.5f else 2.1f)
        if (open > 0f) when (v.pick(3, salt = 3)) {
            0 -> oval(at, 7f * open, 7f, MoPropWhite)
            1 -> sparkle(at, 10f, open, MoPropWhite)
        }
        drawCircle(MoPropGold, 5f, Offset(POLE, top))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = c(t)
        val blowing = during(c, 0.12f, 0.32f, edge = 0.03f)
        // held draws in his own space, and he stands aside from the pole's. He blows at the cloth where it hangs, level with
        // his mouth.
        breath(rig.mouth + Offset(4f, 4f), Offset(POLE + STANDS_ASIDE + 4f, rig.mouth.y), t, blowing)
    }

    override val ownsTheFloor get() = true
}

/** Between stage curtains he takes bow after bow, one mitten on his belly, while roses land at his feet. */
private object CurtainCall : MoAct("proud_curtain_call", MoOccasion.Proud) {
    private class Rose(val colour: Color, val heart: Color)

    private val roses = listOf(
        Rose(MoPropRed, MoPropRedDark),
        Rose(MoPropPink, MoPropPinkDark),
        Rose(MoPropYellow, MoPropYellowDark),
        Rose(MoPropWhite, MoPropSand),
    )

    private const val PERIOD = 3.6f

    private fun c(t: Float) = cycle(t, PERIOD, offset = 0.7f)

    private fun bow(t: Float): Float = ramp(c(t), 0f, 0.25f) * (1f - ramp(c(t), 0.45f, 0.6f))

    /** The half of the house he is turned to, -1 left and 1 right: every bow is for the other one, with a grin at the middle in between. */
    private fun house(t: Float): Float {
        val c = c(t)
        val half = if (cycle(t, 2f * PERIOD, offset = 0.35f) < 0.5f) 1f else -1f
        return half * (1f - ramp(c, 0.5f, 0.66f) - ramp(c, 0.86f, 1f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = bow(t)
        val shape = MoBodies.of(body)
        val house = house(t)
        val facing = 20f * house
        val nod = shape.nodsDown(12f) * d
        val rightOpens = v.chance(50, salt = 6)
        val openSide = if (rightOpens) 1f else -1f
        // His mitten sinks with his mouth, or that goes under his arm.
        val belly = MoArm(Offset(-70f, shape.mouth.y + 30f + 1.2f * nod - shape.shoulderY), bend = 0.4f, thumb = 0f).stayingPut(shape, -openSide, facing)
        val open = mix(MoArm(Offset(50f, -30f), bend = 0.15f), MoArm(Offset(20f, 30f), bend = 0.1f), d).stayingPut(shape, openSide, facing)
        val eye = if (d > 0.3f) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(0.4f * house, 0f))
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = if (d > 0.3f) MoMouth.Smile(18f, 15f) else MoMouth.Grin(0.7f),
            leftArm = if (rightOpens) belly else open,
            rightArm = if (rightOpens) open else belly,
            armsInFront = true,
            // He cannot lean toward us, so the bow is a nod and a squash, with a tip that sinks.
            squash = idle.squash - 0.1f * d,
            flare = -10f * d,
            facing = facing,
            nod = nod,
            hips = Offset(0f, 4f * d),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (colour, dark) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropPurple to MoPropPurpleDark, MoPropBlue to MoPropBlueDark),
            salt = 1,
        )
        val sway = 2f * wave(t, 4f)
        for (side in listOf(-1f, 1f)) {
            // Written for the left curtain and mirrored about his centre for the right one.
            fun at(x: Float, y: Float) = Offset(if (side < 0f) x else 2f * CENTRE - x, y)
            val cinch = at(-24f, 300f)
            // A curtain hangs from above the picture, however much of it his state shows.
            val drape = Path().apply {
                moveTo(at(-42f, 0f).x, ABOVE_THE_PICTURE)
                lineTo(at(0f, 0f).x, ABOVE_THE_PICTURE)
                lineTo(at(0f, 0f).x, 0f)
                quadTo(this, at(0f, 0f), at(-2f, 210f), cinch)
                quadTo(this, cinch, at(-22f, 370f), at(-10f + sway, FEET))
                lineTo(at(-42f, FEET).x, FEET)
                close()
            }
            drawPath(drape, colour)
            for (fold in listOf(10f, 20f)) {
                limb(at(-fold, ABOVE_THE_PICTURE), at(-fold, 0f), dark, 5f)
                curve(at(-fold, 0f), at(-2f - fold, 210f), at(-24f - fold * 0.7f, 300f), dark, 5f)
                curve(at(-24f - fold * 0.7f, 300f), at(-22f - fold, 370f), at(-10f - fold + sway, FEET - 3f), dark, 5f)
            }
            chunk(at(-29f, 300f), 26f, 12f, MoPropGold, MoPropGoldDark, corner = 6f)
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val count = 3 + v.pick(3, salt = 7)
        val bouquet = v.chance(35, salt = 8)
        for (index in 0 until count) {
            val q = cycle(t, 5.4f, offset = index.toFloat() / count)
            val wrapped = bouquet && index == 0
            val spot = Offset(40f + 160f * index / (count - 1), FEET - if (wrapped) 14f else 6f)
            // Each comes from the nearer wing and stays low, so none crosses his face or his flung mitten.
            val side = if (spot.x < CENTRE) -1f else 1f
            val flight = (q / 0.25f).coerceIn(0f, 1f)
            val hop = 5f * sin(((q - 0.25f) / 0.07f).coerceIn(0f, 1f) * PI.toFloat())
            val at = lerp(Offset(CENTRE + side * 128f, 372f), spot, flight) - Offset(0f, 160f * flight * (1f - flight) + hop)
            // It tumbles in and comes to rest bloom first, pointing the way it flew.
            val rest = (if (side < 0f) -0.35f else PI.toFloat() + 0.35f) + (index % 2 - 0.5f) * 0.3f
            val angle = rest + side * 2.6f * (1f - ease(flight))
            // It appears just inside the curtain, because nothing may be drawn beyond his box.
            val alpha = ramp(q, 0f, 0.03f) * (1f - ramp(q, 0.85f, 1f))
            if (flight >= 1f) oval(Offset(spot.x, FEET + 2f), 20f, 4f, MoPropShadow.copy(alpha = MoPropShadow.alpha * alpha))
            val rose = v.of(roses, salt = 10 + index)
            rose(at, angle, rose, alpha, wrapped)
        }
    }

    private fun DrawScope.rose(at: Offset, angle: Float, rose: Rose, alpha: Float, bouquet: Boolean) {
        val along = Offset(cos(angle), sin(angle))
        val across = Offset(-along.y, along.x)
        val head = at + along * 14f
        val tail = at - along * 14f
        limb(tail, head, MoPropGreen.copy(alpha = alpha), 5f)
        oval(at - along * 4f + across * 5f, 8f, 4f, MoPropLeaf.copy(alpha = alpha))
        if (bouquet) {
            val wrap = listOf(tail, at + along * 6f + across * 12f, at + along * 6f - across * 12f)
            shape(MoPropCream.copy(alpha = alpha), *wrap.map { it.x to it.y }.toTypedArray())
        }
        val blooms = if (bouquet) listOf(head - along * 3f + across * 11f, head - along * 3f - across * 11f, head + along * 4f) else listOf(head)
        blooms.forEach {
            drawCircle(rose.colour.copy(alpha = alpha), 11f, it)
            drawCircle(rose.heart.copy(alpha = alpha), 4.5f, it)
        }
    }

    override val ownsTheFloor get() = true
}

/** He flexes and strains, and every pump sends his flame tip higher until a sparkle pops off the top. */
private object FlexingUpTheFlame : MoAct("proud_flexing_up_the_flame", MoOccasion.Proud) {
    private const val SIGHS_TO = 24f

    private fun c(t: Float) = cycle(t, 5f, offset = 0.35f)

    private fun top(v: MoVariant) = v.between(42f, 50f, salt = 4)

    private fun pumps(v: MoVariant) = 2 + v.pick(3, salt = 3)

    /** Whether the arm on this [side] flexes. On some days one of them rests on his hip. */
    private fun flexes(side: Float, v: MoVariant) = v.pick(3, salt = 1) != if (side < 0f) 2 else 1

    /** The squeeze of each pump, from 0 to 1 and back. */
    private fun pump(c: Float, v: MoVariant) = if (c < 0.5f) pulse(c / 0.5f * pumps(v), 1f) else 0f

    /** How far through the sparkle's moment at the top he is, from 0 to 1. */
    private fun atTheTop(c: Float) = ((c - 0.5f) / 0.18f).coerceIn(0f, 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = c(t)
        val pumps = pumps(v)
        val m = (c / 0.5f).coerceAtMost(1f) * pumps
        val within = m - floor(m)
        // Each pump lifts the tip one step, and it sags a little before the next one.
        val sag = sin(((within - 0.625f) / 0.375f).coerceIn(0f, 1f) * PI.toFloat())
        val climbing = top(v) / pumps * (floor(m) + ease(within * 1.6f)) - 3f * sag
        val flare = if (c < 0.5f) climbing else top(v) * (1f - ramp(c, 0.68f, 0.85f))

        val effort = max(1f - ramp(c, 0.47f, 0.52f), ramp(c, 0.95f, 1f))
        val strain = (c / 0.5f) * (1f - ramp(c, 0.47f, 0.52f))
        val flexed = max(1f - ramp(c, 0.68f, 0.79f), ramp(c, 0.95f, 1f))
        val shakeOut = during(c, 0.84f, 0.96f, edge = 0.03f)
        val pump = pump(c, v)
        val facing = SIGHS_TO * during(c, 0.66f, 0.9f, edge = 0.07f)
        val shape = MoBodies.of(body)
        fun flexing(side: Float) = mix(
            MoArm(Offset(4f + side * wave(t, 0.12f) * 6f * shakeOut, 36f - 4f * shakeOut), bend = 0.1f),
            MoArm(Offset(34f + wave(t, 0.09f) * 2f * strain, -52f - 6f * pump), bend = 0.9f),
            flexed,
        ).let {
            // Round the outside, or on the way his arm shrinks to a stub at his shoulder.
            it.copy(reach = it.reach + Offset(22f * pulse(flexed, 1f), 0f))
        }
        // Both stay behind him where they are while he sighs to the side.
        fun arm(side: Float) = (if (flexes(side, v)) flexing(side) else MoArm.Hip).copy(inFront = false).stayingPut(shape, side, facing)

        val eye = when {
            c < 0.5f -> MoEye(gaze = Offset(0.15f, -0.9f))
            c < 0.68f -> MoEye(gaze = Offset(0.2f, -1f), scale = 1.06f)
            c < 0.85f -> MoEye(shape = MoEyeShape.Shut)
            else -> MoEye(gaze = lerp(Offset.Zero, Offset(0.15f, -0.9f), ramp(c, 0.95f, 1f)))
        }
        val watching = max(1f - ramp(c, 0.66f, 0.74f), ramp(c, 0.94f, 1f))
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                c < 0.5f || c > 0.97f -> MoBrows(MoBrowKind.Flat, lift = 2f)
                c < 0.68f -> MoBrows(MoBrowKind.Raised, lift = 5f)
                else -> MoBrows()
            },
            mouth = when {
                c < 0.5f || c > 0.97f -> MoMouth.Gritted
                c < 0.68f -> MoMouth.Grin(0.9f)
                c < 0.85f -> MoMouth.Oh(8f)
                else -> MoMouth.Smile()
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            flare = flare,
            // His face goes up after his tip, further with every pump, and he sighs to the side.
            nod = -(15f + 5f * pump + 8f * during(c, 0.45f, 0.9f, edge = 0.1f)) * watching,
            facing = facing,
            squash = idle.squash - 0.02f * effort - 0.04f * during(c, 0.68f, 0.87f, edge = 0.06f),
            shake = wave(t, 0.07f) * 1.2f * strain,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = c(t)
        val flexed = max(1f - ramp(c, 0.68f, 0.78f), ramp(c, 0.97f, 1f))
        for (side in listOf(-1f, 1f)) {
            if (flexes(side, v)) biceps(rig, side, flexed * (0.75f + 0.25f * pump(c, v)))
        }

        val k = atTheTop(c)
        if (k > 0f && k < 1f) {
            val colour = v.of(listOf(MoPropGold, MoPropWhite, MoPropYellow, MoPropSky), salt = 2)
            val pop = ramp(k, 0f, 0.2f) * (1f - ramp(k, 0.75f, 1f))
            sparkle(rig.tip + Offset(0f, -10f - 8f * ease(k)), 24f, pop, colour)
            for (side in listOf(-1f, 1f)) {
                sparkle(rig.tip + Offset(side * (20f + 30f * k), -8f - 10f * k), 9f, ramp(k, 0f, 0.2f) * (1f - k), colour)
            }
        }
        // One big sigh as he lets go. It drifts off past his side, where it shows against the night.
        val lips = rig.body.seen(rig.body.mouth, half = 8f, SIGHS_TO).at
        puffAway(lips + Offset(26f, 6f), lips + Offset(104f, -12f), (c - 0.7f) / 0.2f, size = 15f)
    }

    /** The muscle on top of a raised upper arm. It is what makes two fists in the air a flex. */
    private fun DrawScope.biceps(rig: MoRig, side: Float, size: Float) {
        if (size < 0.1f) return
        val middle = lerp(shoulder(rig.body, side, rig.facing), elbow(rig.body, rig.arm(side), side, rig.facing), 0.52f)
        val round = 17f * size
        MoLight.of(rig.body.kind, rig.palette).limb.draw(this) { inset, colour ->
            drawCircle(colour, round - inset, middle - Offset(0f, 12f * size))
        }
        curve(
            middle + Offset(-side * round * 0.5f, -12f * size - round * 0.5f),
            middle + Offset(0f, -12f * size - round * 0.95f),
            middle + Offset(side * round * 0.5f, -12f * size - round * 0.45f),
            rig.palette.gloss,
            4f * size,
        )
    }

    override val sparkles get() = false
}

/** He shows off his calendar with every single day ticked: he goes through them once more, one by one, and it is still true. */
private object EveryDayTicked : MoAct("proud_every_day_ticked", MoOccasion.Proud, intensity = MoIntensity.Mild) {
    private const val PERIOD = 5.6f
    private const val COLUMNS = 7
    private const val DAYS = 2 * COLUMNS

    // Seconds into the loop: he starts counting, and he is through.
    private const val COUNTS = 1.5f
    private const val THROUGH = 3.9f

    private const val WIDE = 144f
    private const val TALL = 60f
    private const val STEP = 19f

    private fun seconds(t: Float) = cycle(t, PERIOD, offset = 0.3f / PERIOD) * PERIOD

    /** The day he is at, as a number that runs through all of them. */
    private fun day(sec: Float) = (sec - COUNTS) / (THROUGH - COUNTS) * DAYS

    private fun counting(sec: Float) = track(sec, COUNTS - 0.3f to 0f, COUNTS to 1f, THROUGH to 1f, THROUGH + 0.25f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val sec = seconds(t)
        val counting = counting(sec)
        val showing = 1f - counting
        // Along the first week, back like the carriage of a typewriter, and along the second.
        val along = track(day(sec), 0f to -1f, COLUMNS - 0.7f to 1f, COLUMNS + 0.7f to -1f, DAYS.toFloat() to 1f) * counting
        val shape = MoBodies.of(body)
        val facing = 14f * along
        val edge = if (body == MoBodyKind.Low) Offset(-30f, 33f) else Offset(-20f, 30f)
        val hold = MoArm(edge - Offset(0f, 3f * showing), bend = 0.3f, hold = MoHold.Pinched)
        val idle = moIdle(t)
        return idle.copy(
            brows = if (showing > 0.5f) MoBrows(MoBrowKind.Raised, lift = 4f * showing) else MoBrows(),
            // The beam has room above the calendar once his face is up again.
            mouth = if (showing > 0.85f) MoMouth.Beam else MoMouth.Smile(15f, 12f),
            leftArm = hold.stayingPut(shape, -1f, facing),
            rightArm = hold.stayingPut(shape, 1f, facing),
            armsInFront = true,
            facing = facing,
            nod = shape.nodsDown(9f) * counting,
            tilt = 1.5f * wave(t, 3.2f),
            squash = idle.squash + 0.02f * showing,
            flare = 6f * showing,
        ).eyes(MoEye(gaze = Offset(0.5f * along, 0.95f * counting)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val sec = seconds(t)
        val (ink, ledge) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark, MoPropGreen to MoPropGreenDark),
            salt = 1,
        )
        val page = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, if (rig.body.kind == MoBodyKind.Low) 20f else 22f)
        val top = page.y - TALL / 2f
        // As big as fits between his mouth and his feet, and the low body has less room there.
        val size = if (rig.body.kind == MoBodyKind.Low) 0.8f else 0.92f
        withTransform({ scale(size, size, page) }) {
            chunk(page, WIDE, TALL, MoPropCream, MoPropSand, corner = 6f)
            // The coloured head and the two rings it hangs from are what makes a sheet of boxes a calendar.
            block(Offset(page.x, top + 5f), WIDE, 15f, v.of(listOf(MoPropRed, MoPropPink), salt = 2), corner = 5f)
            for (side in listOf(-1f, 1f)) limb(Offset(page.x + side * 46f, top - 4f), Offset(page.x + side * 46f, top + 5f), MoPropSilver, 6f)
            for (index in 0 until DAYS) {
                val at = Offset(page.x + (index % COLUMNS - (COLUMNS - 1) / 2f) * STEP, top + 24f + (index / COLUMNS) * STEP)
                val since = day(sec) - index
                val pop = if (since in 0f..1.6f) sin(since / 1.6f * PI.toFloat()) else 0f
                withTransform({ scale(1f + 0.3f * pop, 1f + 0.3f * pop, at) }) {
                    block(at, 16f, 16f, if (pop > 0f) ink else ledge, corner = 4f)
                    polyline(MoPropWhite, 3.2f, listOf(at + Offset(-4.2f, 0.4f), at + Offset(-1.2f, 3.6f), at + Offset(4.4f, -3.4f)))
                }
            }
        }
        grip(rig, -1f)
        grip(rig, 1f)
        val glint = (sec - THROUGH) / 0.8f
        if (glint in 0f..1f) sparkle(Offset(page.x + WIDE / 2f - 12f, top + 2f), 24f * sin(glint * PI.toFloat()), 1f, MoPropWhite)
    }
}

/** He holds the hero pose of the gold statue of himself on its column, and keeps peeking to check it. */
private object PosingLikeHisStatue : MoAct("proud_posing_like_his_statue", MoOccasion.Proud, intensity = MoIntensity.Mild) {
    /** How big the cast is next to him. A third of his height still leaves it plainly a statue of him. */
    private const val CAST = 0.33f

    /**
     * Where the statue's feet are. Beside his flame he is narrow enough to leave room for both of its
     * arms; any lower, the inner one stands behind him, and that they match is the joke.
     */
    private const val PLINTH = 226f

    /** How far he turns to it for a peek. */
    private const val PEEKS = 25f

    /** What one arm does in the day's hero pose. The statue holds the same one. */
    private enum class Hero { Up, Flex, Hip }

    /** -1 when the statue stands on the viewer's left, 1 on the right. */
    private fun statueSide(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    /**
     * The hero pose of the day, the same arm for both of them: one fist up and one on the hip, a double
     * flex, or both fists up. The single fist is the one away from the statue, where nothing is behind it.
     */
    private fun hero(v: MoVariant, armSide: Float): Hero = when (v.pick(3, salt = 1)) {
        0 -> if (armSide == statueSide(v)) Hero.Hip else Hero.Up
        1 -> Hero.Flex
        else -> Hero.Up
    }

    // Nearer to him than MoArm.Up and MoArm.Flex: he stands aside for the statue, so his box
    // ends just past the far arm and the column begins just past the near one.
    private fun moArm(hero: Hero): MoArm = when (hero) {
        Hero.Up -> MoArm(Offset(28f, -70f), bend = 0.25f)
        Hero.Flex -> MoArm(Offset(22f, -46f), bend = 0.6f, inFront = true)
        Hero.Hip -> AKIMBO
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = statueSide(v)
        val period = v.between(3.8f, 5.5f, salt = 5)
        val looking = cycle(t, period, offset = 0.6f) * period
        val peek = ramp(looking, 0f, 0.3f) * (1f - ramp(looking, 1f, 1.35f))
        val facing = side * PEEKS * peek
        val shape = MoBodies.of(body)
        // Half a second after the peek he corrects an arm quickly, and it sinks back slowly: never quite.
        val since = cycle(t, period, offset = 0.6f - 0.5f / period) * period
        val nudge = if (since < 0.3f) ease(since / 0.3f) else 1f - ease((since - 0.3f) / 1.5f)
        fun arm(armSide: Float): MoArm {
            val base = moArm(hero(v, armSide))
            val k = if (armSide == side) 0f else nudge
            // His arms hold the pose while his face goes over to the statue, both on their side of him.
            return base.copy(reach = base.reach + Offset(0f, -9f * k), inFront = base.inFront ?: false).stayingPut(shape, armSide, facing)
        }
        val eye = MoEye(gaze = lerp(Offset(-side * 0.3f, -0.45f), Offset(side * 0.7f, -0.6f), peek))
        val idle = moIdle(t, energy = 0.7f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (peek > 0.4f) MoBrows(MoBrowKind.Raised, skew = 5f) else MoBrows(),
            mouth = if (peek > 0.4f) MoMouth.Flat(8f) else MoMouth.Smile(18f, 14f),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            squash = idle.squash + 0.02f,
            facing = facing,
            nod = -10f * peek,
            offset = Offset(-side * 27f, 0f),
            shake = wave(t, 0.08f) * 0.7f,
            temper = MoTempers.Tame,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = statueSide(v)
        val x = CENTRE + side * 112f
        val (stone, dark) = v.of(listOf(MoPropGrey to MoPropGreyDark, MoPropSilver to MoPropSteel, MoPropSand to MoPropWood), salt = 3)
        floorShadow(x, 32f, MoPropShadow)
        // Foot, shaft and cap: three stones, or the column reads as a box he has been stood in.
        val shaft = FEET - 14f - PLINTH - 12f
        chunk(Offset(x, FEET - 8f), 62f, 14f, stone, dark, corner = 4f)
        block(Offset(x, FEET - 14f - shaft / 2f), 40f, shaft + 6f, stone, corner = 4f)
        for (flute in listOf(-9f, 0f, 9f)) limb(Offset(x + flute, PLINTH + 26f), Offset(x + flute, FEET - 28f), dark, 3f)
        chunk(Offset(x, PLINTH + 7f), 58f, 14f, stone, dark, corner = 4f)

        val feet = Offset(x, PLINTH)
        // Cast from his own outline, or a little gold flame on a plinth just reads as a candle.
        withTransform({
            translate(feet.x - CENTRE * CAST, feet.y - FEET * CAST)
            scale(CAST, CAST, Offset.Zero)
        }) {
            for (armSide in listOf(-1f, 1f)) {
                val shoulder = Offset(CENTRE + armSide * 88f, 332f)
                // Longer and thicker than his own arm: at a third his size a tucked-in arm says nothing.
                val joints = when (hero(v, armSide)) {
                    Hero.Up -> listOf(shoulder + Offset(armSide * 42f, -92f))
                    Hero.Flex -> listOf(shoulder + Offset(armSide * 32f, 2f), shoulder + Offset(armSide * 22f, -62f))
                    Hero.Hip -> listOf(shoulder + Offset(armSide * 28f, 16f), shoulder + Offset(armSide * 2f, 42f))
                }
                var from = shoulder
                for (joint in joints) {
                    limb(from, joint, MoPropGold, 24f)
                    from = joint
                }
                drawCircle(MoPropGold, 14f, from)
            }
            for (footX in listOf(85f, 147f)) {
                limb(Offset(footX, 378f), Offset(footX, 413f), MoPropGold, 24f)
                oval(Offset(footX, 413f), 19f, 12f, MoPropGold)
            }
            body(MoBodyKind.Tall.likeness(), MoPropGold, MoPropGoldDark, lift = 11f)
            drawPath(MoBodyKind.Tall.likeness(flame = 2), MoPropMoon)
            for (eyeSide in listOf(-1f, 1f)) drawCircle(MoPropGoldDark, 11f, Offset(CENTRE + eyeSide * 42f, 284f))
            curve(Offset(96f, 318f), Offset(113f, 334f), Offset(130f, 318f), MoPropGoldDark, 7f)
        }
        sparkle(Offset(x + 10f * wave(t, 5f), feet.y - 86f + 8f * wave(t, 2.5f)), 8f, pulse(t, 2.5f), MoPropWhite)
    }

    override val ownsTheFloor get() = true
}

internal val proudActs2: List<MoAct> = listOf(
    IsThatLightForMe,
    TheLimpFlag,
    CurtainCall,
    FlexingUpTheFlame,
    EveryDayTicked,
    PosingLikeHisStatue,
)
