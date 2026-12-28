package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGlass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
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
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * More of a hungry Mo: he dreams of dinner, gnaws his cutlery, begs, floats after a smell, makes one
 * pea last, and cannot reach the fruit jar. Nothing here is about what was logged; it is cartoon food.
 */

/** One smooth bump from 0 to 1 and back while [g] runs from [from] to [to], and 0 outside. */
private fun arc(g: Float, from: Float, to: Float): Float =
    if (g <= from || g >= to) 0f else sin((g - from) / (to - from) * PI.toFloat())

/** He chews air with his eyes shut while bites vanish from the food pictured in his thought cloud. Then it is empty, and he looks up at it, and at you. */
private object DreamDinner : MoAct("hungry_dream_dinner", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val PERIOD = 7f
    private const val LAST_BITE = 0.47f
    private const val GONE = 0.5f
    private const val TELLS_YOU = 0.64f
    private const val REFILL = 0.78f
    private const val SETTLED = 0.92f

    private val cloudColour = MoPropCream

    // His tip leans right, so the cloud is mostly on the left.
    private fun side(v: MoVariant) = if (v.chance(30, salt = 2)) 1f else -1f

    private fun cloud(v: MoVariant) = Offset(CENTRE + side(v) * 92f, 70f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val g = cycle(t, PERIOD)
        val dreaming = g < GONE || g >= SETTLED
        val chomp = pulse(t, 0.55f)
        // He chews from the settled moment right through the wrap, so neither mouth nor bounce pops
        // where the loop starts over; only the empty cloud and the refill stop him.
        val eating = 1f - ease((g - GONE + 0.03f) / 0.03f) + ease((g - SETTLED) / 0.03f)
        val idle = moIdle(t, energy = 0.7f)
        val atYou = ease((g - TELLS_YOU) / 0.05f) * (1f - ease((g - REFILL + 0.02f) / 0.05f))
        val up = ease((g - GONE) / 0.05f) * (1f - ease((g - SETTLED + 0.05f) / 0.05f)) * (1f - atYou)
        val facing = side * 28f * up
        val eye = if (dreaming) MoEye(shape = MoEyeShape.Shut) else MoEye(gaze = Offset(side * 0.6f, -0.9f) * up, lid = -0.3f)
        val onBelly = MoArm(Offset(-46f, 22f + 2f * chomp), bend = 0.4f, inFront = true).stayingPut(MoBodies.of(body), -side, facing)
        val hanging = MoArm.Down.copy(inFront = false)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (g >= GONE && g < REFILL) MoBrows(MoBrowKind.Worried, lift = 3f) else MoBrows(),
            mouth = when {
                dreaming -> MoMouth.Chew(open = 0.3f + 0.6f * chomp)
                g < TELLS_YOU -> MoMouth.Oh(5f)
                g < REFILL -> MoMouth.Frown(9f)
                else -> MoMouth.TongueOut
            },
            leftArm = if (side > 0f) onBelly else hanging,
            rightArm = if (side > 0f) hanging else onBelly,
            facing = facing,
            nod = 4f * chomp * eating - 18f * up,
            // Awake he burns higher, and small flames must not reach into the cloud he looks up at.
            temper = if (dreaming) null else MoTempers.Calm.copy(lick = 0.55f),
            squash = idle.squash + 0.012f * chomp * eating,
            tilt = side * 2f,
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val c = cloud(v)
        val g = cycle(t, PERIOD)
        // The cloud swells once as the picture puffs away, which is what empties it.
        val breathe = 1f + 0.03f * wave(t, 3f) + 0.1f * arc(g, GONE, GONE + 0.08f)
        puff(c, 50f * breathe, cloudColour)
        puff(c + Offset(0f, 16f), 44f * breathe, cloudColour)

        val shown = when {
            g < GONE -> 1f
            g < REFILL -> 0f
            else -> ease((g - REFILL) / 0.1f) * (1f + 0.18f * arc(g, REFILL + 0.04f, SETTLED))
        }
        if (shown <= 0f) return
        val bites = 3 + v.pick(2, salt = 3)
        val eaten = if (g < GONE) (0 until bites).count { g >= (it + 1) * LAST_BITE / bites } else 0
        // The food is drawn about 45 wide; the cloud has room for a third more.
        withTransform({ scale(shown * 1.35f, shown * 1.35f, c) }) {
            val meal = v.pick(3, salt = 1)
            val bitesTaken = Path().apply {
                biteCentres[meal].take(eaten).forEach { addOval(Rect(c + it, 9f)) }
            }
            clipPath(bitesTaken, ClipOp.Difference) {
                when (meal) {
                    0 -> watermelon(c)
                    1 -> carrot(c)
                    else -> broccoli(c)
                }
            }
        }
    }

    // Bite centres follow the edge of each food from the first mouthful to the last.
    private val biteCentres = listOf(
        listOf(Offset(17f, -11f), Offset(6f, -9f), Offset(-6f, -9f), Offset(-17f, -11f)),
        listOf(Offset(-20f, 18f), Offset(-10f, 4f), Offset(2f, -6f), Offset(18f, -10f)),
        listOf(Offset(-20f, -14f), Offset(-6f, -26f), Offset(8f, -26f), Offset(21f, -12f)),
    )

    /** A slice of watermelon, flat side up. */
    private fun DrawScope.watermelon(c: Offset) {
        val top = c + Offset(0f, -12f)
        for ((r, colour) in listOf(27f to MoPropGreenDark, 23.5f to MoPropMint, 20.5f to MoPropRed)) {
            drawArc(colour, 0f, 180f, useCenter = true, topLeft = top - Offset(r, r), size = Size(2f * r, 2f * r))
        }
        for (seed in listOf(Offset(-11f, 5f), Offset(0f, 5f), Offset(11f, 5f), Offset(-5.5f, 12f), Offset(5.5f, 12f))) {
            oval(top + seed, 1.4f, 2.2f, MoPropInk)
        }
    }

    /** A fat carrot lying aslant, its leafy top up at the right. */
    private fun DrawScope.carrot(c: Offset) {
        for (leaf in listOf(Offset(4f, -26f), Offset(14f, -24f), Offset(20f, -16f))) {
            limb(c + Offset(10f, -12f), c + leaf, MoPropGreen, 5f)
        }
        shape(MoPropOrange, c.x + 2f to c.y - 18f, c.x + 18f to c.y - 4f, c.x - 22f to c.y + 20f)
        drawCircle(MoPropOrange, 11.3f, c + Offset(10f, -11f))
        for (ridge in listOf(-4f, -12f)) limb(c + Offset(ridge, ridge * -0.35f + 2f), c + Offset(ridge + 5f, ridge * -0.35f + 6f), MoPropRedDark, 2f)
    }

    /** A broccoli floret: a pale stalk under three green puffs. */
    private fun DrawScope.broccoli(c: Offset) {
        shape(MoPropMint, c.x - 7f to c.y + 22f, c.x + 7f to c.y + 22f, c.x + 5f to c.y, c.x - 5f to c.y)
        for ((at, r) in listOf(Offset(-11f, -4f) to 11f, Offset(11f, -4f) to 11f, Offset(0f, -12f) to 13f)) {
            drawCircle(MoPropGreenDark, r, c + at)
            drawCircle(MoPropGreen, r - 3f, c + at + Offset(-1f, -1f))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        // The bubbles start beside his eye on whichever body he has, and always reach the fixed cloud.
        val start = Offset((if (side < 0f) rig.body.leftEyeX else rig.body.rightEyeX) + side * 54f, rig.body.eyeY - 64f)
        val cloudBottom = cloud(v) + Offset(-side * 6f, 68f)
        val bubbles = if (v.chance(50, salt = 4)) listOf(0.1f to 5f, 0.45f to 8f, 0.8f to 11f) else listOf(0.2f to 6f, 0.7f to 10f)
        bubbles.forEachIndexed { index, (along, size) ->
            drawCircle(cloudColour, size, mix(start, cloudBottom, along) + Offset(0f, 2f * wave(t + index * 0.6f, 1.9f)))
        }
    }

    override val sparkles get() = false
}

/** Hungry enough to eat the spoon: he finds a bite missing from it, gives you a flat look, and goes on chewing. */
private object SpoonGnawer : MoAct("hungry_spoon_gnawer", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val PERIOD = 6.4f
    private val chewingLever = Offset(-40f, -32f)
    private const val CHOMP = 0.45f
    private const val SIGH = 0.72f
    private const val BACK = 0.87f

    /** He stands this far from the spoon, or it is in his eye when he turns to it. */
    private const val ASIDE = 13f

    /** The bowl is modelled small and drawn this much larger, so the bite still reads at thumbnail size. */
    private const val HEAD = 1.7f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    /** Where in the loop he stops chewing and looks: fewer or more chews before he checks. */
    private fun check(v: MoVariant) = v.between(0.42f, 0.54f, salt = 5)

    // It starts on the look, because a spoon in his mouth does not show yet what is wrong with it.
    private fun moment(t: Float) = cycle(t, PERIOD, offset = 0.63f)

    private fun out(g: Float, v: MoVariant) = ease((g - check(v)) / 0.08f) * (1f - ease((g - BACK) / 0.1f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val g = moment(t)
        val out = out(g, v)
        val chomp = pulse(t, CHOMP)
        val shape = MoBodies.of(body)
        // He turns to it once it is out of his mouth, and is back before it is in again.
        val studying = ease((out - 0.4f) / 0.6f)
        val atYou = ease((g - SIGH) / 0.05f) * (1f - ease((g - BACK + 0.03f) / 0.04f))
        val facing = side * mix(28f, 8f, atYou) * studying
        val bite = shape.mouth + Offset(side * 25f, 5f)
        val shoulder = Offset(CENTRE + side * shape.shoulderHalf, shape.shoulderY)
        val chewingReach = Offset(side * (bite.x - shoulder.x), bite.y - shoulder.y) - chewingLever
        // Pull sideways below the eye before lifting the spoon to look at it.
        val spoonArm = MoArm(
            Offset(mix(chewingReach.x, 37f, ease(out / 0.55f)), mix(chewingReach.y, -14f, ease((out - 0.42f) / 0.58f))),
            bend = 0.65f,
            // Turned to it, he has this arm on his far side, or it lies across his mouth.
            inFront = studying < 0.4f,
        ).stayingPut(shape, side, facing)
        val eye = if (out > 0.5f) {
            MoEye(gaze = Offset(side * 0.6f, -0.15f) * (1f - atYou), lid = -0.45f * (1f - atYou), lidDrop = 0.4f * atYou)
        } else {
            // Heavy lids: he has long stopped expecting anything better.
            MoEye(gaze = Offset(0.5f * sin(t * 0.6f), -0.2f), lidDrop = 0.4f)
        }
        return moIdle(t, energy = 0.7f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (out <= 0.5f) MoBrows() else if (atYou > 0.5f) MoBrows(MoBrowKind.Flat) else MoBrows(MoBrowKind.Worried),
            mouth = when {
                out <= 0.5f -> MoMouth.Chew(open = 0.25f + 0.55f * chomp * (1f - out))
                g < SIGH -> MoMouth.Oh(6f)
                else -> MoMouth.Flat(9f)
            },
            leftArm = if (side < 0f) spoonArm else MoArm.Down,
            rightArm = if (side < 0f) MoArm.Down else spoonArm,
            armsInFront = true,
            facing = facing,
            nod = 5f * atYou - 4f * studying * (1f - atYou),
            squash = 0.012f * chomp * (1f - out) - 0.035f * arc(g, SIGH, SIGH + 0.1f),
            tilt = side * 1.5f,
            offset = Offset(-side * ASIDE, 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val out = out(moment(t), v)
        val hand = if (side < 0f) rig.leftHand else rig.rightHand
        val wag = 3f * PI.toFloat() / 180f * pulse(t, CHOMP) * (1f - out)
        val pitch = mix(atan2(chewingLever.y, chewingLever.x), -PI.toFloat() / 2f, out) + wag
        val head = hand + Offset(side * cos(pitch), sin(pitch)) * chewingLever.getDistance()

        // Never steel: a grey spoon with a bite out of it is a wrench.
        val (face, ledge) = v.of(
            listOf(MoPropSand to MoPropWood, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark),
            salt = 4,
        )
        val along = head - hand
        val angle = atan2(along.y, along.x) * 180f / PI.toFloat()
        limb(hand - along * 0.35f, head, ledge, 9f)
        for ((drop, colour) in listOf(3f to ledge, 0f to face)) {
            withTransform({
                translate(head.x, head.y + drop)
                rotate(angle, Offset.Zero)
                scale(HEAD, side * HEAD, Offset.Zero)
            }) { drawPath(bittenBowl, colour) }
        }
        withTransform({
            translate(head.x, head.y)
            rotate(angle, Offset.Zero)
            scale(HEAD, side * HEAD, Offset.Zero)
        }) { drawPath(hollow, ledge) }
        grip(rig, hand, side)
    }

    // The spoon's bowl lies around the origin with its far end along +x. The bite is cut out of the
    // path, so whatever is behind the spoon shows through it, and its scallops are his teeth. The
    // paths wait for the first drawing, because the act book is also read where no graphics exist.
    private val bite by lazy {
        Path().apply {
            listOf(Offset(17f, 1f), Offset(11f, -5f), Offset(4f, -11f), Offset(14f, -12f)).forEach { addOval(Rect(it, 5f)) }
        }
    }
    private val bittenBowl by lazy { bitten(Rect(-15f, -11f, 15f, 11f)) }
    private val hollow by lazy { bitten(Rect(-10f, -7f, 10f, 7f)) }

    private fun bitten(oval: Rect) = Path.combine(PathOperation.Difference, Path().apply { addOval(oval) }, bite)
}

/** He holds his empty bowl out to you in both mittens, on tiptoe, with the biggest eyes he has. */
private object PleaseSomeMore : MoAct("hungry_please_some_more", MoOccasion.Hungry, intensity = MoIntensity.Medium) {
    private const val PERIOD = 4.4f

    // 1 at t = 0 with a plateau around it, 0 half a period later.
    private fun ask(t: Float) = ease(pulse(t + PERIOD / 2f, PERIOD) * 1.5f)

    private fun peek(t: Float) = ease((0.3f - ask(t)) / 0.3f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val ask = ask(t)
        val peek = peek(t)
        val lean = if (v.chance(50, salt = 5)) 1f else -1f
        // The bowl's rim has to stay under his pout, and the Low body's mouth sits level with its shoulders.
        val shape = MoBodies.of(body)
        val reach = shape.mouth.y + 50f - shape.shoulderY
        val arm = MoArm(Offset(-50f, reach + 8f * (1f - ask)), bend = 0.3f)
        val rattles = if (v.chance(50, salt = 3)) 2 else 1
        val rattle = twitch(t, PERIOD, beat = 0.45f, offset = 0.04f) + if (rattles == 2) twitch(t, PERIOD, beat = 0.45f, offset = 0.2f) else 0f
        val eye = MoEye(gaze = Offset(0f, -0.6f * ask + 0.9f * peek), scale = 1f + 0.12f * ask, lid = -0.25f)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = if (v.chance(30, salt = 4)) eye.copy(tear = cycle(t, PERIOD)) else eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f * ask),
            mouth = if (peek > 0.5f) MoMouth.Oh(4f) else MoMouth.Pout,
            leftArm = arm,
            rightArm = arm,
            armsInFront = true,
            legs = MoLeg(roll = -24f * ask).both(),
            hips = Offset(0f, -8f * ask),
            squash = 0.025f * ask,
            flare = -6f * (1f - ask),
            shake = wave(t, 0.09f) * 1.3f * rattle,
            tilt = lean * 2f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, 2f)
        val (colour, ledge) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropSky to MoPropBlue, MoPropPink to MoPropPinkDark, MoPropCream to MoPropSand),
            salt = 1,
        )
        // Pushed toward you, the bowl grows: there is no depth here, so size is how near it is.
        val near = 1f + 0.14f * ask(t)
        withTransform({ scale(near, near, c) }) {
            chunk(c, width = 100f, height = 32f, colour = colour, ledge = ledge, corner = 16f)
            oval(c + Offset(0f, -13f), 48f, 10.5f, colour)
            oval(c + Offset(0f, -13f), 43f, 7.5f, MoPropInk)
            if (v.chance(40, salt = 2)) {
                val end = c + Offset(46f, -32f)
                limb(c + Offset(16f, -12f), end, MoPropSilver, 6f)
                drawCircle(MoPropSilver, 5f, end)
            }
        }
        // The mittens come near with the bowl, so they keep hold of its ends instead of sitting on its face.
        grip(rig, mix(c, rig.leftHand, near), -1f)
        grip(rig, mix(c, rig.rightHand, near), 1f)
    }
}

/** The smell of a bowl of soup curls up to his nose, and he floats after it off the floor, face first. */
private object CarriedByASmell : MoAct("hungry_carried_by_a_smell", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val SNIFF = 6.4f

    // Where the soup stands, out from the middle of the picture.
    private const val SOUP = 122f

    private fun from(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // The deep sniff sits in the middle of its period and the peek before it, so t = 0 is plain bliss.
    private fun sniff(t: Float) = ease(twitch(t, SNIFF, beat = 1.6f, offset = 0.5f))

    /** How high he floats. */
    private fun rise(t: Float, v: MoVariant) = v.between(14f, 20f, salt = 6) + 5f * pulse(t, 3.2f) + 6f * sniff(t)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = from(v)
        val sniff = sniff(t)
        val peek = if (v.chance(50, salt = 5)) ease(twitch(t, SNIFF, beat = 1f, offset = 0.75f)) else 0f
        val idle = moIdle(t, energy = 0.8f)
        val eye = if (peek > 0.2f) MoEye(gaze = Offset(s * 0.8f, 0.7f), lidDrop = 0.3f) else MoEye(shape = MoEyeShape.Shut)
        // The soup has him by the nose: his arms hang and trail, and so do his feet, toes down.
        fun arm(side: Float) = MoArm(Offset(-side * s * 24f, 30f + 4f * wave(t + 0.4f, 3.2f)), bend = 0.25f)
        fun trailing(side: Float, wag: Float) = MoLeg(swing = -side * s * (13f + 3f * wag), toe = s, roll = -38f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 3f + 4f * sniff),
            mouth = if (v.chance(50, salt = 4)) MoMouth.Drool else MoMouth.TongueOut,
            leftArm = arm(-1f),
            rightArm = arm(1f),
            legs = MoLegs(trailing(-1f, wave(t, 1.6f)), trailing(1f, wave(t + 0.5f, 1.6f))),
            offset = Offset(-s * 36f, -rise(t, v)),
            squash = 0.02f + 0.02f * sniff,
            sway = idle.sway + s * (12f + 6f * sniff),
            tilt = s * 9f,
            facing = s * 42f,
            nod = -10f - 5f * sniff + 18f * peek,
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val foot = Offset(CENTRE + from(v) * SOUP, FEET)
        val (bowl, ledge) = v.of(listOf(MoPropTeal to MoPropTealDark, MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark), salt = 2)
        val (soup, bits) = v.of(listOf(MoPropOrange to MoPropGreen, MoPropGreen to MoPropCream), salt = 7)
        standingBowl(foot, bowl, ledge, soup)
        for ((x, y) in listOf(-15f to -31f, -2f to -28f, 12f to -32f)) oval(foot + Offset(x, y), 4f, 2f, bits)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val soup = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE + from(v) * SOUP, FEET - 34f), rig.body)
        // It beckons right before his face, low enough to stay clear of his far eye when he peeks down.
        val nose = rig.mouth + Offset(from(v) * 47f, 6f)
        if (v.chance(40, salt = 3)) {
            scent(t, v, soup, nose, width = 7f, apart = -8f, lag = 0f)
            scent(t, v, soup, nose, width = 7f, apart = 8f, lag = 0.9f)
        } else {
            scent(t, v, soup, nose, width = 11f, apart = 0f, lag = 0f)
        }
    }

    /** A ribbon from the [soup] up and round to his [nose]. */
    private fun DrawScope.scent(t: Float, v: MoVariant, soup: Offset, nose: Offset, width: Float, apart: Float, lag: Float) {
        val s = from(v)
        val corner = Offset(soup.x + s * 26f, nose.y + 6f)
        val last = 27
        val drift = (0..last).map { i ->
            val along = i / last.toFloat()
            val risen = mix(soup, corner, along)
            val bent = mix(corner, nose, along)
            // A travelling wave has no beginning or end, so it can run forever; it calms down toward either end.
            val calm = min(1f, min(i / 4f, (last - i) / 8f))
            val swell = (6f * sin(i * 0.45f - t * 2.4f + lag) + apart * 0.6f) * calm
            mix(risen, bent, along) + Offset(swell * (1f - along), swell * along)
        }
        // The end curls up toward his face like a beckoning finger, and beckons.
        val beckon = 0.5f + 0.05f * wave(t + lag, 1.6f)
        var at = drift.last()
        val curl = (1..9).map { j ->
            val heading = (if (s < 0f) 0f else PI.toFloat()) + s * beckon * j
            at += Offset(cos(heading), sin(heading)) * (mix(13f, 5f, j / 9f) * 0.55f)
            at
        }
        (drift + curl).zipWithNext().forEachIndexed { index, (from, to) ->
            limb(from, to, MoPropCream, width * (0.4f + 0.6f * ease(index / 9f)))
        }
    }

    override val ownsTheFloor get() = true
}

/** One pea on a big plate, or one cherry or one grape: he tips it from side to side, watches his whole dinner roll, and looks at you over it. */
private object OnePea : MoAct("hungry_one_pea", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val LAG = 0.45f

    private fun period(v: MoVariant) = v.between(4.4f, 6f, salt = 3)

    // The morsel follows the tilt a moment late, as a rolling thing does, and lies still against the rim until he tips it back.
    private fun roll(t: Float, v: MoVariant) = (1.25f * wave(t - LAG, period(v))).coerceIn(-1f, 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val period = period(v)
        val lean = wave(t, period)
        val roll = roll(t, v)
        val shape = MoBodies.of(body)
        // On the other side of the plate from where he licks his lips.
        val atYou = ease(twitch(t, period, beat = 1.4f, offset = 1f - (LAG + 0.75f * period - 0.8f) / period) * 1.6f)
        val gaze = Offset(0.6f * roll, 0.9f) * (1f - atYou)
        val facing = 14f * roll * (1f - atYou)
        fun arm(side: Float) = MoArm(Offset(-15f, 47f), bend = 0.3f, hold = MoHold.Pinched).stayingPut(shape, side, facing)
        // His tongue comes out for a moment as the morsel stops against the rim on one side.
        val arrives = LAG + period / 4f - 0.25f
        val licking = twitch(t, period, beat = 0.5f, offset = 1f - arrives / period) > 0f
        return moIdle(t, energy = 0.7f).copy(
            leftEye = MoEye(gaze = gaze, lid = -0.2f * (1f - atYou), lidDrop = 0.4f * atYou),
            rightEye = MoEye(gaze = gaze, lid = -0.2f * (1f - atYou), lidDrop = 0.4f * atYou),
            brows = if (atYou > 0.5f) MoBrows(MoBrowKind.Flat) else MoBrows(MoBrowKind.Worried, lift = 2f),
            mouth = if (licking) MoMouth.TongueOut else MoMouth.Flat(10f),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            armsInFront = true,
            facing = facing,
            // He comes up a little to lick his lips, or his tongue is on the plate.
            nod = (if (body == MoBodyKind.Low) 5f else 13f) * (1f - atYou) * (1f - 0.5f * roll.coerceAtLeast(0f)),
            tilt = 6f * lean,
            hips = Offset(3f * lean, 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, -4f)
        val rim = v.of(listOf(MoPropTeal, MoPropPink, MoPropSky, MoPropYellow), salt = 2)
        oval(c + Offset(0f, 5f), 70f, 16f, MoPropGrey)
        oval(c, 70f, 15f, MoPropWhite)
        oval(c, 55f, 10.5f, rim)
        oval(c, 48f, 8.5f, MoPropWhite)
        grip(rig, rig.leftHand, -1f)
        grip(rig, rig.rightHand, 1f)

        val at = c + Offset(36f * roll(t, v), -7f)
        oval(at + Offset(0f, 8f), 9f, 2.8f, MoPropGrey)
        when (v.pick(3, salt = 1)) {
            0 -> {
                drawCircle(MoPropGreen, 8.5f, at)
                drawCircle(MoPropMint, 2.6f, at + Offset(-3f, -3.2f))
            }
            1 -> {
                limb(at + Offset(1f, -6f), at + Offset(6f, -16f), MoPropLeaf, 3f)
                drawCircle(MoPropRed, 8.5f, at)
                drawCircle(MoPropPink, 2.4f, at + Offset(-3f, -3.2f))
            }
            else -> {
                limb(at + Offset(0f, -7f), at + Offset(-1f, -13f), MoPropWood, 3f)
                drawCircle(MoPropPurpleDark, 8.5f, at)
                drawCircle(MoPropPurple, 2.6f, at + Offset(-3f, -3.2f))
            }
        }
    }
}

/** The fruit jar is on the high shelf: tiptoe, tongue out, two hops that fall short, and a breather with a look that asks you for help. */
private object JarOnTheHighShelf : MoAct("hungry_jar_on_the_high_shelf", MoOccasion.Hungry, intensity = MoIntensity.Medium) {
    private const val PERIOD = 5.6f
    private const val SHELF_TOP = 180f

    /** He stands this far from the shelf, so it hangs beside his flame and not off his head. */
    private const val ASIDE = 18f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun hops(v: MoVariant): List<Pair<Float, Float>> =
        listOf(0.2f to 0.35f, 0.4f to 0.55f) + if (v.chance(35, salt = 4)) listOf(0.05f to 0.18f) else emptyList()

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val g = cycle(t, PERIOD)
        val stretch = 1f - ease((g - 0.58f) / 0.06f) + ease((g - 0.86f) / 0.12f)
        val hop = hops(v).sumOf { (from, to) -> arc(g, from, to).toDouble() }.toFloat()
        val landing = hops(v).sumOf { (_, to) -> arc(g, to, to + 0.04f).toDouble() }.toFloat()
        val pant = pulse(t, 0.5f) * (1f - stretch)
        val asking = ease((g - 0.6f) / 0.06f) * (1f - ease((g - 0.79f) / 0.07f))
        val facing = s * mix(37f, 12f, asking)
        val shape = MoBodies.of(body)
        // Even at the top of a hop the mitten has to end a hand short of the shelf, on the Tall body too.
        val reaching = mix(MoArm.Down, MoArm.Up, stretch).stayingPut(shape, s, facing)
        val balancing = mix(MoArm.Down, MoArm(Offset(40f, -4f + 6f * wave(t, 0.5f)), bend = 0.1f), stretch)
        val eye = MoEye(gaze = Offset(s * 0.5f, -0.9f) * (1f - asking), lid = -0.3f * asking, lidDrop = 0.25f * (1f - stretch) * (1f - asking))
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (stretch > 0.5f) MoBrows(MoBrowKind.Flat, lift = 2f) else MoBrows(MoBrowKind.Worried),
            mouth = if (stretch > 0.5f) MoMouth.TongueOut else MoMouth.Oh(5f + 2f * pant),
            leftArm = if (s < 0f) reaching else balancing,
            rightArm = if (s < 0f) balancing else reaching,
            legs = MoLeg(lift = 8f * hop, roll = -24f * stretch - 8f * hop).both().copy(turned = s * 0.35f),
            facing = facing,
            nod = mix(-19f, 5f, asking),
            hips = Offset(0f, -8f * stretch),
            offset = Offset(-s * ASIDE, -18f * hop),
            squash = idle.squash + 0.05f * stretch + 0.03f * hop - 0.04f * landing + 0.015f * pant,
            tilt = s * 3f * stretch,
            sway = idle.sway + s * 10f * stretch,
            flare = 6f * hop,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        // Short and far out, so the shelf ends before his flame begins.
        val x = CENTRE + side(v) * 126f
        for (bracket in listOf(x - 23f, x + 23f)) {
            shape(MoPropWoodDark, bracket - 7f to SHELF_TOP + 12f, bracket + 7f to SHELF_TOP + 12f, bracket to SHELF_TOP + 22f)
        }
        chunk(Offset(x, SHELF_TOP + 6f), width = 66f, height = 12f, colour = MoPropWood, ledge = MoPropWoodDark, corner = 5f)

        val filling = v.pick(3, salt = 3)
        val (lid, lidLedge) = v.of(listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark), salt = 2)
        // The jar stands toward the outer end of the shelf, so the hopping flame never covers it.
        val jarX = x + side(v) * 4f
        withTransform({ scale(1.2f, 1.2f, Offset(jarX, SHELF_TOP)) }) { jar(jarX, filling, lid, lidLedge) }
    }

    private fun DrawScope.jar(x: Float, filling: Int, lid: Color, lidLedge: Color) {
        // The glass goes behind the fruit, so the fruit keeps its colour and still reads as inside.
        block(Offset(x, SHELF_TOP - 27f), 44f, 54f, MoPropGlass.copy(alpha = 0.5f), corner = 11f)
        listOf(Offset(-9f, -10f), Offset(9f, -11f), Offset(-1f, -23f), Offset(-10f, -35f), Offset(9f, -36f)).forEach { place ->
            val at = Offset(x, SHELF_TOP) + place
            when (filling) {
                0 -> {
                    drawCircle(MoPropRed, 8.5f, at)
                    limb(at + Offset(0f, -7f), at + Offset(1.5f, -11f), MoPropWoodDark, 2f)
                }
                1 -> {
                    drawCircle(MoPropOrange, 8.5f, at)
                    drawCircle(MoPropLeaf, 1.8f, at + Offset(0f, -6f))
                }
                else -> {
                    drawCircle(MoPropGreen, 8.5f, at)
                    limb(at + Offset(0f, -7f), at + Offset(1.5f, -11f), MoPropWoodDark, 2f)
                }
            }
        }
        limb(Offset(x - 14f, SHELF_TOP - 44f), Offset(x - 14f, SHELF_TOP - 30f), MoPropWhite.copy(alpha = 0.8f), 3.5f)
        chunk(Offset(x, SHELF_TOP - 56f), width = 38f, height = 10f, colour = lid, ledge = lidLedge, corner = 5f)
    }

    override val sparkles get() = false
}

internal val hungryActs2: List<MoAct> = listOf(
    DreamDinner,
    SpoonGnawer,
    PleaseSomeMore,
    CarriedByASmell,
    OnePea,
    JarOnTheHighShelf,
)
