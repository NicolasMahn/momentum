package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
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
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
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
import de.nicolasmahn.momentum.feature.mo.MoGait
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.flopped
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Sleepy on his feet, second helping: the hour before bed, when he is tired, half asleep, or
 * already gone while still standing. None of these is in bed.
 */

/** Eased progress of [p] from [from] to [to]; the two are always distinct constants. */
private fun span(p: Float, from: Float, to: Float): Float = ease((p - from) / (to - from))

private fun MoVariant.side(salt: Int): Float = if (chance(50, salt)) 1f else -1f

private val shutEye = MoEye(shape = MoEyeShape.Shut)

/** How much of the floor that passes under a walk is seen. */
private const val STRETCH_OF_FLOOR = 256f

/**
 * The floor passing under someone who heads for [heading], [moved] so far as [MoAct.floor] has it:
 * then a foot stays beside its scratch for as long as it is down. The scratches are thin and never
 * alike, because even dashes are the middle line of a road.
 */
internal fun DrawScope.passingFloor(moved: Float, heading: Float) {
    val scratches = listOf(0f to 12f, 0.15f to 24f, 0.41f to 9f, 0.52f to 30f, 0.8f to 16f)
    for ((index, scratch) in scratches.withIndex()) {
        val (start, length) = scratch
        // Each one fades in at one edge of the view and out at the other, so none ever pops.
        val along = cycle(-heading * moved, STRETCH_OF_FLOOR, offset = start)
        val from = Offset(CENTRE + heading * STRETCH_OF_FLOOR * (0.5f - along), if (index % 2 == 0) 429f else 425f)
        val alpha = 0.7f * span(along, 0f, 0.12f) * (1f - span(along, 0.88f, 1f))
        limb(from, from - Offset(heading * length, 0f), MoPropGreyDark.copy(alpha = alpha), 3f)
    }
}

/** Walking in his sleep: eyes shut, one arm stretched out ahead, a pillow dangling from one mitten. */
private object Sleepwalking : MoAct("sleepy_sleepwalking", MoOccasion.Sleepy) {
    /** One stride, both feet, in seconds. */
    private const val STRIDE = 1.4f

    private val PILLOW = Size(70f, 46f)

    /** Where the dragging hand hangs on every body, so that the pillow clears the floor. */
    private const val HAND_Y = 352f

    private fun direction(v: MoVariant) = v.side(salt = 1)

    // The still frame has the far foot in the air, which is the moment both are seen.
    private fun phase(t: Float, v: MoVariant) = t / STRIDE + if (direction(v) < 0f) 0.9f else 0.4f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val phase = phase(t, v)
        val step = wave(phase, 1f)
        val idle = moIdle(t, energy = 0.4f)
        val dir = direction(v)
        val shape = MoBodies.of(body)
        val facing = dir * 40f
        // The arm on the side he walks to is held straight out ahead of him, the sleepwalker's arm;
        // the other trails out behind him, where the pillow dangles clear of his legs.
        val ahead = MoArm(Offset(41f, -6f + 3f * step), bend = 0.05f).stayingPut(shape, dir, facing)
        val dragging = MoArm(Offset(18f, HAND_Y - shape.shoulderY + 2f * step), bend = 0.3f).stayingPut(shape, -dir, facing)
        return idle.copy(
            leftEye = shutEye,
            rightEye = shutEye,
            mouth = MoMouth.Oh(size = 5f + 1.5f * pulse(t, 2.8f)),
            leftArm = if (dir > 0f) dragging else ahead,
            rightArm = if (dir > 0f) ahead else dragging,
            legs = MoGait.Walk.legs(phase, dir),
            hips = MoGait.Walk.hips(phase),
            facing = facing,
            nod = if (body == MoBodyKind.Tall) 8f else 4f,
            tilt = dir * 1.5f + 2.5f * step,
            // The flame trails behind the walk.
            sway = idle.sway - dir * 6f,
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val dir = direction(v)
        // The pillow hangs from the hand that is not pointing the way, away from his legs.
        val hand = if (dir > 0f) rig.leftHand else rig.rightHand
        val (cloth, shade) = v.of(
            listOf(MoPropCream to MoPropSand, MoPropSky to MoPropBlue, MoPropMint to MoPropTeal, MoPropPink to MoPropPinkDark),
            salt = 3,
        )
        // 57 degrees hangs the pillow's diagonal straight down from the gripped corner; the swing
        // runs a beat behind the step.
        val degrees = 57f + 11f * wave(phase(t, v) - 0.2f, 1f)
        withTransform({
            translate(hand.x, hand.y)
            // Mirrored onto the hand that holds it, so the pillow always hangs clear of his body.
            scale(-dir, 1f, Offset.Zero)
            rotate(degrees, Offset.Zero)
        }) {
            val middle = PILLOW / 2f
            // He has a good fistful of it, not just the tip of its corner.
            pillow(Offset(middle.width - 14f, middle.height - 9f), PILLOW, cloth, shade, dent = 0.4f)
        }
        grip(rig, hand, -dir)
    }

    override fun floor(t: Float, v: MoVariant) = -direction(v) * phase(t, v) * MoGait.Walk.length

    override fun DrawScope.foreground(t: Float, v: MoVariant) = passingFloor(floor(t, v), direction(v))

    override val ownsTheFloor get() = true
}

/** Not tired, he insists: rubbing one eye, a toy dangling from the other mitten, nearly nodding off. */
private object UpPastBedtime : MoAct("sleepy_up_past_bedtime", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private const val LOOP_SECONDS = 7f

    /** Where the toy's hand hangs on every body, so the toy clears the floor under the low one too. */
    private const val TOY_HAND_Y = 353f

    private const val TOY_SIZE = 1.15f

    /** The angle that puts the toy's weight straight under the paw it hangs by. */
    private const val HANG_DEGREES = 31.6f

    private fun rubbedSide(v: MoVariant) = v.side(salt = 1)

    /** 0 while the hand is on his eye, 1 while it has sunk. */
    private fun sunk(p: Float) = span(p, 0.60f, 0.68f) * (1f - span(p, 0.90f, 1f))

    private fun droop(p: Float) = span(p, 0.62f, 0.80f) * (1f - span(p, 0.85f, 0.87f))

    private fun start(p: Float) = span(p, 0.85f, 0.87f) * (1f - span(p, 0.89f, 0.93f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val shape = MoBodies.of(body)
        val side = rubbedSide(v)
        val p = cycle(t, LOOP_SECONDS)
        val sunk = sunk(p)
        val droop = droop(p)
        val start = start(p)

        val eyeX = if (side < 0f) shape.leftEyeX else shape.rightEyeX
        val circling = Offset(cos(t * 7f), sin(t * 7f)) * (3f * (1f - sunk))
        val onTheEye = Offset(-(shape.shoulderHalf - abs(eyeX - CENTRE)), shape.eyeY - shape.shoulderY) + circling
        val rubbing = mix(MoArm(onTheEye, bend = 0.5f), MoArm(Offset(-30f, 10f), bend = 0.3f), sunk)
        val toy = MoArm(Offset(8f, TOY_HAND_Y - shape.shoulderY + 4f * droop - 5f * start), bend = 0.1f)

        val lid = mix(mix(0.55f, 0.9f, droop), 0.2f, start)
        val free = MoEye(lidDrop = lid, gaze = Offset(0f, 0.7f * droop), iris = mix(0.76f, 0.6f, start))
        // The rubbed eye stays shut under the mitten and opens heavily once the hand has left it.
        val rubbed = if (sunk < 0.35f) shutEye else free.copy(lidDrop = mix(0.95f, lid, span(sunk, 0.35f, 0.9f)))

        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = if (side < 0f) rubbed else free,
            rightEye = if (side < 0f) free else rubbed,
            brows = if (start > 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(MoBrowKind.Flat, lift = -1f),
            mouth = when {
                start > 0.5f -> MoMouth.Oh(size = 5f)
                droop > 0.5f -> MoMouth.Flat(width = 8f)
                else -> MoMouth.Pout
            },
            leftArm = if (side < 0f) rubbing else toy,
            rightArm = if (side < 0f) toy else rubbing,
            armsInFront = true,
            tilt = side * (3f + 3f * droop - 2f * start),
            flare = -8f * droop,
            squash = idle.squash - 0.02f * droop,
            // The start brings him up on his toes.
            hips = Offset(0f, -5f * start),
            legs = MoLeg(roll = -22f * start).both(),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val outward = -rubbedSide(v)
        val hand = if (outward > 0f) rig.rightHand else rig.leftHand
        val (fur, dark) = v.of(
            listOf(MoPropWood to MoPropWoodDark, MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark, MoPropSky to MoPropBlueDark),
            salt = 2,
        )
        val bunny = v.chance(40, salt = 3)
        val patch = v.chance(50, salt = 4)
        val hang = HANG_DEGREES + 11f * wave(t, 2.3f)
        // The paw slides in his grip while he nods off, and the start snatches it back.
        val slip = 5f * droop(cycle(t, LOOP_SECONDS))
        withTransform({
            translate(hand.x, hand.y + slip)
            scale(outward * TOY_SIZE, TOY_SIZE, Offset.Zero)
            rotate(hang, Offset.Zero)
            // The toy is drawn upright round the middle of its body; this puts its raised paw in his hand.
            translate(16f, 30f)
        }) {
            val head = Offset(0f, -20f)
            limb(Offset(-9f, -8f), Offset(-16f, -30f), dark, 7f)
            limb(Offset(9f, -7f), Offset(16f, 2f), dark, 7f)
            oval(Offset(-7f, 14f), 5f, 6f, dark)
            oval(Offset(7f, 14f), 5f, 6f, dark)
            if (bunny) {
                // Long ears obey gravity, not the toy: undo its tilt so they hang straight down.
                withTransform({ rotate(-hang, head) }) {
                    oval(head + Offset(-9f, 10f), 4f, 13f, fur)
                    oval(head + Offset(9f, 10f), 4f, 13f, fur)
                }
            } else {
                drawCircle(fur, 4.5f, head + Offset(-8f, -9f))
                drawCircle(fur, 4.5f, head + Offset(8f, -9f))
            }
            oval(Offset.Zero, 12f, 14f, fur)
            if (patch) block(Offset(0f, 2f), 10f, 10f, MoPropCream, corner = 3f)
            drawCircle(fur, 11f, head)
            oval(head + Offset(0f, 3.5f), 5.5f, 4.5f, MoPropCream)
            drawCircle(MoPropBrown, 1.8f, head + Offset(0f, 1.5f))
            for (eye in listOf(-5f, 5f)) {
                limb(head + Offset(eye - 1.5f, -3f), head + Offset(eye + 1.5f, -3f), MoPropBrown, 2.5f)
            }
        }
        grip(rig, hand, outward)
    }

    // The toy dangles just above the floor exactly where a neglected thing would lie beside him.
    override val ownsTheFloor get() = true
}

/**
 * A cat sleeps against his warm base and he has eyes for nothing else. He holds very still, one
 * mitten up out of its way, turns away to stifle a yawn behind the other, and looks round at us: not a sound.
 */
private object CatOnTheWarmSpot : MoAct("sleepy_cat_on_the_warm_spot", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    private class Coat(val fur: Color, val shade: Color, val patch: Color?)

    private val coats = listOf(
        Coat(MoPropGrey, MoPropGreyDark, null),
        Coat(MoPropOrange, MoPropWood, MoPropCream),
        Coat(MoPropCream, MoPropSand, null),
        Coat(MoPropGreyDark, MoPropCharcoal, MoPropGrey),
    )

    private fun catSide(v: MoVariant) = v.side(salt = 2)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = catSide(v)
        val p = cycle(t, 8f, offset = 0.25f)
        val yawn = span(p, 0.45f, 0.55f) * (1f - span(p, 0.59f, 0.61f))
        val clamp = span(p, 0.59f, 0.61f) * (1f - span(p, 0.68f, 0.72f))
        val glance = span(p, 0.79f, 0.86f) * (1f - span(p, 0.91f, 0.98f))
        val shape = MoBodies.of(body)
        val stifling = span(p, 0.40f, 0.50f) * (1f - span(p, 0.70f, 0.78f))
        val facing = side * mix(mix(35f, 14f, stifling), 12f, glance)
        val nod = (if (body == MoBodyKind.Tall) mix(18f, 2f, stifling) else 5f) * (1f - glance)

        val lid = mix(0.25f + 0.12f * pulse(t, 5.2f) + 0.35f * yawn, 0.1f, clamp)
        val eye = MoEye(lidDrop = lid, gaze = mix(Offset(side * 0.5f, 0.9f), Offset.Zero, glance), iris = mix(0.76f, 0.65f, clamp))
        // The mitten away from the cat does the stifling, a little below his mouth so the yawn shows.
        val beforeHisMouth = shape.seen(shape.mouth, half = 6f, facing, nod).at + Offset(-side * 22f, 16f)
        val hush = MoArm(shape.reachTo(beforeHisMouth, -side, facing), bend = 0.45f, thumb = 0f)
        val hand = mix(MoArm.Down, hush, stifling)
        // The other one hangs over the cat if he lets it, so he holds it up, and higher when the yawn nearly got out.
        val clear = MoArm(Offset(26f, -30f - 6f * clamp), bend = 0.6f).stayingPut(shape, side, facing)
        val idle = moIdle(t, energy = 0.3f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 5f * clamp),
            mouth = when {
                clamp > 0.5f -> MoMouth.Flat(width = 12f)
                yawn > 0.05f -> MoMouth.Yawn(open = 0.35f * yawn)
                else -> MoMouth.Smile(width = 10f, depth = 7f)
            },
            leftArm = if (side < 0f) clear else hand,
            rightArm = if (side < 0f) hand else clear,
            facing = facing,
            nod = nod,
            legs = MoLegs(turned = side * 0.3f),
            tilt = -side * 2f,
            squash = idle.squash + 0.03f * yawn,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val side = catSide(v)
        val coat = v.of(coats, salt = 1)
        val breath = 2f * pulse(t, 3.2f)
        val earsToday = v.chance(35, salt = 4)
        // 0.35 s apart, which is 0.048 of the ear's period.
        val ear = twitch(t, 7.3f, beat = 0.2f, offset = 0.7f) + if (earsToday) twitch(t, 7.3f, beat = 0.2f, offset = 0.652f) else 0f
        val flick = if (earsToday) 0f else twitch(t, 5f, beat = 0.5f, offset = 0.4f)

        val cat = Offset(CENTRE + side * 86f, FEET)
        floorShadow(cat.x + side * 4f, 66f, MoPropShadow)
        sleepingCat(cat, side, 1.2f, coat, breath, ear, flick)
        if (v.chance(25, salt = 3)) {
            val kitten = coats[(coats.indexOf(coat) + 1 + v.pick(coats.size - 1, salt = 5)) % coats.size]
            // The kitten lies on the cat's back, sunk in a little, and rides its breathing.
            val back = cat + Offset(-side * 12f, -1.2f * (40f + 2f * breath))
            sleepingCat(back, -side, 0.6f, kitten, breath = 2f * pulse(t + 0.9f, 2.1f), ear = 0f, flick = twitch(t, 6.1f, beat = 0.4f, offset = 0.8f))
        }
    }

    /** A curled-up cat lying on [floor] with its head towards [facing]. Only its back rises as it breathes. */
    private fun DrawScope.sleepingCat(floor: Offset, facing: Float, size: Float, coat: Coat, breath: Float, ear: Float, flick: Float) {
        withTransform({
            translate(floor.x, floor.y)
            scale(facing * size, size, Offset.Zero)
        }) {
            val head = Offset(34f, -19f)
            oval(Offset(0f, -22f - breath), 46f, 22f + breath, coat.fur)
            drawCircle(coat.fur, 19f, Offset(-24f, -27f - breath))
            coat.patch?.let { oval(Offset(8f, -10f), 22f, 8f, it) }
            shape(coat.shade, head.x - 11f to head.y - 11f, head.x - 7f to head.y - 25f, head.x + 1f to head.y - 14f)
            shape(coat.shade, head.x + 3f to head.y - 14f, head.x + 12f to head.y - 24f - 4f * ear, head.x + 14f to head.y - 8f)
            drawCircle(coat.fur, 17f, head)
            for (eye in listOf(-7f, 8f)) {
                curve(head + Offset(eye - 4.5f, -1f), head + Offset(eye, 4.5f), head + Offset(eye + 4.5f, -1f), MoPropInk, 2.8f)
            }
            drawCircle(MoPropPink, 2.8f, head + Offset(0.5f, 7f))
            // The tail wraps round the front of it, and only its tip ever moves.
            curve(Offset(-42f, -14f), Offset(-26f, 3f), Offset(10f, -7f - 8f * flick), coat.shade, 9f)
        }
    }

    override val ownsTheFloor get() = true
}

/** Asleep and smiling, he dreams of being a flame with an important job. */
private object DreamingBig : MoAct("sleepy_dreaming_big", MoOccasion.Sleepy) {
    private fun cloudSide(v: MoVariant) = v.side(salt = 2)

    /** The moment his flame in the dream burns brightest: asleep as he is, he stands up for it. */
    private fun glory(t: Float): Float {
        val p = cycle(t, 7f)
        return span(p, 0.34f, 0.46f) * (1f - span(p, 0.70f, 0.86f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.4f)
        val smile = pulse(t, 4.8f)
        val glory = glory(t)
        val arm = mix(MoArm.Down, MoArm.Hip, glory)
        val tiptoe = MoLeg(roll = -20f * glory)
        return idle.copy(
            leftEye = shutEye,
            rightEye = shutEye,
            mouth = MoMouth.Smile(width = 14f + 3f * smile + 3f * glory, depth = 11f + 3f * smile + 4f * glory),
            leftArm = arm,
            rightArm = arm,
            legs = tiptoe.both(),
            hips = Offset(0f, -5f * glory),
            // His tip leans away from the cloud and keeps clear of it.
            sway = idle.sway - cloudSide(v) * 8f,
            squash = 0.02f * pulse(t, 3.6f) - 0.01f + 0.03f * glory,
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        // As big as fits between the edge of the view and his tip.
        val q = Offset(CENTRE + cloudSide(v) * 94f, 57f + 3f * wave(t, 4f))
        puff(q, 52f, MoPropSilver)
        val (colour, dark) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropPink to MoPropPinkDark),
            salt = 3,
        )
        val flicker = 1f + 0.15f * wave(t, 0.3f) + 0.4f * glory(t)
        withTransform({ scale(1.35f, 1.35f, q) }) {
            when (v.pick(4, salt = 1)) {
                0 -> lighthouse(q, colour, flicker)
                1 -> balloon(q, colour, dark, flicker)
                2 -> candlestick(q, colour, dark, flicker)
                else -> lantern(q, colour, dark, flicker)
            }
        }
    }

    private fun DrawScope.dreamFlame(base: Offset, size: Float) = flameTongue(base, size, MoSpark, MoFlameBelly)

    private fun DrawScope.lighthouse(q: Offset, colour: Color, flicker: Float) {
        // shape() rounds every corner with a stroke 2.5 wide, so the tower is drawn that much slimmer.
        shape(colour, q.x - 9f to q.y + 20f, q.x - 5f to q.y - 3f, q.x + 5f to q.y - 3f, q.x + 9f to q.y + 20f)
        block(q + Offset(0f, 3f), 13.5f, 5f, MoPropWhite, corner = 1f)
        block(q + Offset(0f, 13f), 17f, 5f, MoPropWhite, corner = 1f)
        block(q + Offset(0f, -7f), 22f, 4f, MoPropNavy, corner = 2f)
        limb(q + Offset(-8f, -9f), q + Offset(-8f, -24f), MoPropNavy, 2.5f)
        limb(q + Offset(8f, -9f), q + Offset(8f, -24f), MoPropNavy, 2.5f)
        dreamFlame(q + Offset(0f, -9f), 5f * flicker)
        // Over the flame, which reaches the roof at its brightest and belongs inside the lamp.
        block(q + Offset(0f, -26f), 22f, 4f, MoPropNavy, corner = 2f)
    }

    private fun DrawScope.balloon(q: Offset, colour: Color, dark: Color, flicker: Float) {
        limb(q + Offset(-10f, 2f), q + Offset(-4f, 17f), MoPropGreyDark, 1.8f)
        limb(q + Offset(10f, 2f), q + Offset(4f, 17f), MoPropGreyDark, 1.8f)
        drawCircle(colour, 17f, q + Offset(0f, -9f))
        oval(q + Offset(0f, -9f), 6.5f, 17f, dark)
        block(q + Offset(0f, 8f), 12f, 4f, dark, corner = 2f)
        dreamFlame(q + Offset(0f, 17f), 3.2f * flicker)
        chunk(q + Offset(0f, 21f), 12f, 7f, MoPropWood, MoPropWoodDark, corner = 2f, drop = 2f)
    }

    private fun DrawScope.candlestick(q: Offset, colour: Color, dark: Color, flicker: Float) {
        drawCircle(dark, 6f, q + Offset(12f, 12f), style = Stroke(width = 3f))
        chunk(q + Offset(0f, 18f), 26f, 7f, colour, dark, corner = 3f, drop = 2f)
        block(q + Offset(0f, 3f), 11f, 23f, MoPropGold, corner = 2f)
        block(q + Offset(0f, 12f), 15f, 6f, colour, corner = 2f)
        dreamFlame(q + Offset(0f, -8f), 7f * flicker)
    }

    private fun DrawScope.lantern(q: Offset, colour: Color, dark: Color, flicker: Float) {
        drawCircle(MoPropGreyDark, 5f, q + Offset(0f, -21f), style = Stroke(width = 2.5f))
        block(q + Offset(0f, 2f), 20f, 28f, MoPropNavy, corner = 3f)
        dreamFlame(q + Offset(0f, 13f), 6f * flicker)
        block(q + Offset(0f, -13f), 26f, 6f, colour, corner = 3f)
        block(q + Offset(0f, 17f), 26f, 6f, dark, corner = 3f)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = cloudSide(v)
        val from = Offset(CENTRE + side * 88f, rig.body.top + 110f)
        val to = Offset(CENTRE + side * 94f, 125f)
        listOf(0.15f to 5f, 0.5f to 8f, 0.85f to 11f).forEachIndexed { index, (along, radius) ->
            // Each bubble swells a beat after the one below it, so the dream seems to travel up.
            drawCircle(MoPropSilver, radius * (0.8f + 0.3f * pulse(t - index * 0.8f, 2.4f)), mix(from, to, along))
        }
    }

    override val sparkles get() = false
}

/** His flame tip falls asleep before he does, snore bubble and all, and he blows it awake again. */
private object TipNodsOff : MoAct("sleepy_tip_nods_off", MoOccasion.Sleepy, intensity = MoIntensity.Mild) {
    // The low body's tip hooks to the right: sunk to the left, its end sticks up and nothing looks asleep.
    private fun droopSide(v: MoVariant, body: MoBodyKind) = if (body == MoBodyKind.Low) 1f else v.side(salt = 1)

    private fun twoPuffs(v: MoVariant) = v.chance(40, salt = 3)

    // The 0.3 offset means the still frame already has the tip curled well over.
    private fun progress(t: Float, v: MoVariant) = cycle(t, v.between(6f, 7.5f, salt = 4), offset = 0.3f)

    /** How far the tip has sunk, 0 to 1, until he blows. */
    private fun droop(p: Float, v: MoVariant): Float {
        // On a two-puff day the first, weaker puff lifts the tip halfway and it sinks right back.
        val halfLift = if (twoPuffs(v)) 0.45f * span(p, 0.64f, 0.67f) * (1f - span(p, 0.68f, 0.74f)) else 0f
        // The sinking is over well before he notices, so most of the loop rests with the tip curled.
        return (ease(p / 0.36f) - halfLift) * (1f - span(p, 0.78f, 0.84f))
    }

    private fun blow(p: Float, v: MoVariant): Float {
        val last = span(p, 0.68f, 0.71f) * (1f - span(p, 0.77f, 0.80f))
        val first = if (twoPuffs(v)) 0.7f * span(p, 0.57f, 0.60f) * (1f - span(p, 0.63f, 0.66f)) else 0f
        return max(first, last)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = droopSide(v, body)
        val depth = v.between(22f, 30f, salt = 2)
        val p = progress(t, v)
        val droop = droop(p, v)
        val springing = (p - 0.78f).coerceIn(0f, 0.14f)
        val wobble = -18f * sin(springing * 70f) * (1f - ease(springing / 0.14f))
        val bump = sin(PI.toFloat() * (springing / 0.14f))

        val looking = span(p, 0.52f, 0.56f) * (1f - span(p, 0.84f, 0.90f))
        val eye = MoEye(
            lidDrop = mix(0.35f + 0.4f * droop, 0.2f, looking),
            gaze = mix(Offset(0f, 0.4f), Offset(side * 0.35f, -1f), looking),
        )
        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (looking > 0.5f) MoBrows(MoBrowKind.Raised, skew = 8f) else MoBrows(),
            mouth = when {
                blow(p, v) > 0.05f -> MoMouth.Oh(size = 7f)
                p in 0.84f..0.93f -> MoMouth.Smile(width = 10f, depth = 6f)
                else -> MoMouth.Flat(width = 10f)
            },
            leftArm = mix(MoArm.Down, MoArm.Hip, looking),
            temper = MoTempers.Drowsy.flopped(droop, side),
            sway = idle.sway + side * (depth * droop + wobble),
            // A low flame hangs over anyway, so there the puff has to lift it.
            flare = mix(if (body == MoBodyKind.Low) 22f else 0f, -14f, droop) + 8f * bump,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = progress(t, v)
        val side = droopSide(v, rig.body.kind)
        if (twoPuffs(v)) wakeUp(rig, (p - 0.57f) / 0.08f, size = 10f, side)
        wakeUp(rig, (p - 0.69f) / 0.10f, size = 17f, side)

        // The bubble is the tip's own snore: without it the tip is only a strand of hair out of place.
        val asleep = span(droop(p, v), 0.75f, 0.95f)
        val size = asleep * (7f + 6f * pulse(t, 2.4f))
        val at = rig.tipEnd + Offset(side * 2f, 6f + size)
        drawCircle(MoPropSky.copy(alpha = 0.85f), size, at)
        drawCircle(MoPropMoon, size * 0.24f, at + Offset(-size * 0.4f, -size * 0.4f))
    }

    /** One puff on its way from his mouth to the tip, [k] of the way there. It arrives as the tip springs up. */
    private fun DrawScope.wakeUp(rig: MoRig, k: Float, size: Float, side: Float) {
        if (k !in 0f..1f) return
        // Under his eye and up beside his flame, on the side the tip hangs on.
        val from = rig.mouth + Offset(side * 10f, 3f)
        val cheek = rig.mouth + Offset(side * 125f, 14f)
        val beside = rig.mouth + Offset(side * 136f, -120f)
        val to = rig.tipEnd + Offset(-side * 10f, 14f)
        val rest = 1f - k
        val at = from * (rest * rest * rest) + cheek * (3f * rest * rest * k) + beside * (3f * rest * k * k) + to * (k * k * k)
        puff(at, size * (0.35f + 0.65f * ease(k / 0.6f)), MoPropWhite.copy(alpha = ease(k / 0.1f) * (1f - ease((k - 0.85f) / 0.15f))))
    }
}

/** Asleep on his feet while a shooting star crosses over him; he looks up when only its dust is left. */
private object SleptThroughIt : MoAct("sleepy_slept_through_it", MoOccasion.Sleepy) {
    private const val CROSSING = 0.30f

    private val skySpots = listOf(Offset(-18f, 70f), Offset(252f, 46f), Offset(246f, 190f), Offset(-30f, 200f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, 8f, offset = 0.12f)
        val awake = span(p, 0.33f, 0.38f) * (1f - span(p, 0.70f, 0.78f))
        val breath = pulse(t, 3.6f)
        val idle = moIdle(t, energy = 0.4f)
        val asleep = idle.copy(
            leftEye = shutEye,
            rightEye = shutEye,
            mouth = MoMouth.Smile(width = 12f, depth = 9f),
            nod = mix(if (body == MoBodyKind.Tall) 10f else 4f, -20f, awake),
            tilt = mix(4f + 1.5f * breath, 1f, awake),
            squash = 0.02f * breath - 0.01f,
            blinks = false,
        )
        if (awake < 0.02f) return asleep

        // Where it went, then back to where it came from, as if there might be another one.
        val after = v.side(salt = 1) * mix(1f, -1f, span(p, 0.52f, 0.60f))
        // A slit that opens under a lid that stays heavy: he never really wakes up.
        val eye = MoEye(open = mix(0.1f, 1f, awake), lidDrop = 0.35f, gaze = Offset(0.7f * after, -0.8f))
        val looking = awake > 0.6f
        return asleep.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (looking) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = if (looking) MoMouth.Oh(size = 4f) else asleep.mouth,
            facing = 15f * after * awake,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val count = 2 + v.pick(2, salt = 4)
        val firstSpot = v.pick(skySpots.size, salt = 6)
        for (index in 0 until count) {
            val at = skySpots[(firstSpot + index) % skySpots.size]
            sparkle(at, 11f, 0.8f + 0.2f * pulse(t - index, 2.6f), MoPropMoon)
        }

        val p = cycle(t, 8f, offset = 0.12f)
        val dir = v.side(salt = 1)
        // Over the tip of his flame, with room to spare: behind it the star is a clip in his hair.
        val y0 = v.between(16f, 26f, salt = 2)
        val colour = v.of(listOf(MoPropMoon, MoPropGold, MoPropSky), salt = 3)
        fun at(s: Float) = Offset(if (dir > 0f) -38f + 306f * s else 268f - 306f * s, y0 + 44f * s * s)

        // Its dust hangs in the sky a while longer, and that is all he gets to see of it.
        for (index in 0..5) {
            val along = 0.1f + 0.16f * index
            val since = p - CROSSING * along
            val glow = span(since, 0.01f, 0.03f) * (1f - span(since, 0.2f + 0.04f * index, 0.34f + 0.04f * index))
            sparkle(at(along) + Offset(0f, 3f * (index % 2)), 7f, glow * (0.8f + 0.2f * pulse(t + index, 0.9f)), colour)
        }

        if (p >= CROSSING) return
        val s = p / CROSSING
        // It fades in and out at the edges of the view, so it never pops.
        val alpha = ease(s / 0.1f) * ease((1f - s) / 0.1f)
        val head = at(s)
        // The tail grows out of the edge of the view instead of starting beyond it.
        val end = at(max(s - 0.25f, 0f))
        val along = end - head
        val length = along.getDistance()
        if (length > 1f) {
            val across = Offset(-along.y, along.x) / length * 8f
            val tail = Path().apply {
                moveTo(head.x + across.x, head.y + across.y)
                lineTo(end.x, end.y)
                lineTo(head.x - across.x, head.y - across.y)
                close()
            }
            drawPath(tail, colour.copy(alpha = 0.6f * alpha))
        }
        sparkle(mix(head, end, 0.55f), 8f, 1f, colour.copy(alpha = alpha))
        sparkle(mix(head, end, 0.9f), 5f, 1f, colour.copy(alpha = alpha))
        sparkle(head, 20f, 1f, colour.copy(alpha = alpha))
        drawCircle(colour.copy(alpha = alpha), 5f, head)
    }

    override val sparkles get() = false
}

internal val sleepyActs2: List<MoAct> = listOf(
    Sleepwalking,
    UpPastBedtime,
    CatOnTheWarmSpot,
    DreamingBig,
    TipNodsOff,
    SleptThroughIt,
)
