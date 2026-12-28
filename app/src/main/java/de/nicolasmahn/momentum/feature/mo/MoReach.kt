package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Getting his hands and his feet from one place to another, for every act that moves them.
 */

/** [from] at 0 and [to] at 1. */
internal fun mix(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount

internal fun mix(from: Offset, to: Offset, amount: Float): Offset = from + (to - from) * amount

/** An arm on its way from one place to another. It changes from behind him to before him half way. */
internal fun mix(from: MoArm, to: MoArm, amount: Float): MoArm = MoArm(
    reach = mix(from.reach, to.reach, amount),
    bend = mix(from.bend, to.bend, amount),
    inFront = if (amount < 0.5f) from.inFront else to.inFront,
    thumb = mix(from.thumb, to.thumb, amount),
    hold = if (amount < 0.5f) from.hold else to.hold,
)

/** A leg on its way from one place to another. */
internal fun mix(from: MoLeg, to: MoLeg, amount: Float): MoLeg = MoLeg(
    lift = mix(from.lift, to.lift, amount),
    swing = mix(from.swing, to.swing, amount),
    toe = if (amount < 0.5f) from.toe else to.toe,
    roll = mix(from.roll, to.roll, amount),
)

/**
 * [mix] for an arm that goes from hanging to raised: the mitten swings round his shoulder. The
 * straight way leads right past it, and half way up his arm would be a stump.
 */
internal fun swung(from: MoArm, to: MoArm, amount: Float): MoArm {
    val arc = sin(amount.coerceIn(0f, 1f) * PI.toFloat())
    return mix(from, to, amount).let { it.copy(reach = it.reach + Offset(SWING_ROUND * arc, 0f)) }
}

/**
 * An arm that goes round with all of him, for a Mo who spins: given as he holds it looking at the viewer, as he is seen
 * [facing] another way. Its reach is on the picture, so beside him it gets short and behind him it is on the other side.
 */
internal fun MoArm.goneRound(facing: Float): MoArm = copy(reach = Offset(reach.x * cos(radians(facing)), reach.y))

/** The [MoArm.reach] that puts the hand on his [side] on a [point] of him, his cheek or his belly, on any body [facing] any way. */
internal fun MoBody.reachTo(point: Offset, side: Float, facing: Float): Offset =
    (point - shoulder(this, side, facing)).let { Offset(it.x * side, it.y) }

/** The [MoArm.reach] that puts the hand on his [side] on a [point] of the still world, however he leans and wherever he stands. */
internal fun MoPose.reachTo(point: Offset, side: Float, body: MoBody): Offset = body.reachTo(fromWorld(point, body), side, facing)

/** This arm on a [body] turned to [facing]: the hand stays where a Mo who looks at the viewer has it, and only his shoulder goes round. */
internal fun MoArm.stayingPut(body: MoBody, side: Float, facing: Float): MoArm = copy(reach = body.reachTo(hand(body, this, side), side, facing))

/** A mitten that comes to rest on the cheek of its own [side], beside his mouth and clear of his eye, on a Mo who is [facing] any way. */
internal fun MoBody.onHisCheek(side: Float, facing: Float, nod: Float = 0f): MoArm {
    val cheek = seen(Offset(CENTRE + side * (shoulderHalf - 9f), shoulderY - 4f), 6f, facing, nod).at
    return MoArm(reachTo(cheek, side, facing), bend = 0.8f, thumb = 0f)
}

/**
 * How far he nods to nod by [degrees]. On the low body it is no more than the [most] that keeps his mouth off the cold band at
 * his base: about 6 for a wide mouth, 10 for gritted teeth and 16 for a small one.
 */
internal fun MoBodyKind.nodsDown(degrees: Float, most: Float = 6f): Float = if (this == MoBodyKind.Low) degrees.coerceAtMost(most) else degrees

/**
 * Both feet on their toes by [amount], from 0 to 1. It goes with [MoPose.hips] that rise by
 * [ON_HIS_TOES] at 1: a stretch leaves him standing, and only a hop is an offset.
 */
internal fun onHisToes(amount: Float): MoLegs = MoLeg(roll = -26f * amount).both()

internal const val ON_HIS_TOES = 8f

/**
 * His feet moved from where they stand, x to the right and y down as in the still world, for a step
 * that leads somewhere. A [MoLeg.swing] counts outward, so it differs from foot to foot.
 */
internal fun feetMoved(left: Offset, right: Offset, roll: Float = 0f): MoLegs =
    MoLegs(MoLeg(lift = -left.y, swing = -left.x, roll = roll), MoLeg(lift = -right.y, swing = right.x, roll = roll))

private const val SWING_ROUND = 24f
