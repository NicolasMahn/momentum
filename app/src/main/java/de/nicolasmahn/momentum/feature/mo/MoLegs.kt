package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * His legs and feet. The rest of him leans, stretches and shakes; his feet belong to the floor. So
 * a foot is placed in the still world first, and the leg is drawn from his hip to it afterwards.
 */

/** How far he can lean with both feet flat on the floor, in degrees. */
internal const val FOOTING = 14f

/**
 * One foot in the still world. [at] is its middle, [ankle] where the leg ends in it, [hip] where the
 * leg begins, [toe] the way it points and [angle] how far it is tipped, clockwise in degrees.
 */
internal class MoFoot(val hip: Offset, val at: Offset, val ankle: Offset, val toe: Float, val angle: Float, private val sole: MoSole) {
    /** The edge of its sole in the still world, bare or shod. Where it touches the floor, it stands. */
    fun sole(): List<Offset> = sole.edge(toe).map { at + it.turnedBy(angle) }
}

internal class MoStance(val left: MoFoot, val right: MoFoot) {
    val feet get() = listOf(left, right)
}

/** How far his hips face to one side, from -1 to 1. His feet stay where they are for a glance and come along when he turns further. */
private val MoPose.hipsTurned: Float
    get() = if (legs.turned != 0f) legs.turned else sin(radians(facing)).let { sign(it) * ease((abs(it) - 0.5f) / 0.4f) }

internal fun stance(body: MoBody, pose: MoPose) = MoStance(foot(body, pose, pose.legs.left, -1f), foot(body, pose, pose.legs.right, 1f))

private fun foot(body: MoBody, pose: MoPose, leg: MoLeg, side: Float): MoFoot {
    val turned = pose.hipsTurned
    val toe = leg.toe ?: (side + (turned - side) * abs(turned))
    val standing = (if (side < 0f) body.leftLegX else body.rightLegX) + LEG / 2f
    val hipX = standing + (CENTRE + side * ONE_BEHIND_THE_OTHER - standing) * abs(turned)
    val outward = if (side < 0f) body.leftFootX - standing else body.rightFootX - standing
    // Outward is as far as his body has it; any other way the toes point, the foot goes with them.
    val ahead = if (toe == side) outward else abs(outward) * toe
    val middle = Offset(hipX + side * leg.swing + ahead + if (pose.legs.sitting) side * APART_SITTING else 0f, FOOT_Y - leg.lift + if (pose.legs.sitting) 1f else 0f)

    // The foot tips about its heel or its ball, whichever is on the floor. Its sole is round: where
    // tipping would raise it, it comes down again as far, and it never goes through the floor.
    val roll = -toe * leg.roll
    val sole = if (pose.shoes == null) BARE else SHOD
    val pivot = middle + Offset(toe * if (leg.roll > 0f) -sole.heel else sole.ball, FEET - FOOT_Y)
    val lowest = if (roll == 0f) 0f else sole.edge(toe).maxOf { (pivot + (middle + it - pivot).turnedBy(roll)).y } - pivot.y
    val dips = lowest - lowest.coerceIn(0f, leg.lift.coerceAtLeast(0f))
    // Past his footing he topples, and his feet go over with the rest of him.
    val toppled = pose.tilt - pose.tilt.coerceIn(-FOOTING, FOOTING)
    val between = Offset(CENTRE, FEET)
    fun placed(point: Offset) = between + (pivot + (point - pivot).turnedBy(roll) - between).turnedBy(toppled) + pose.offset - Offset(0f, dips)

    return MoFoot(
        hip = pose.toWorld(Offset(hipX, body.legTop), body),
        at = placed(middle),
        ankle = placed(Offset(middle.x - ahead, middle.y + ANKLE)),
        toe = toe,
        angle = roll + toppled,
        sole = sole,
    )
}

/** How high the lower of his feet is, by a hop or a step: the way his whole weight is off the floor. */
internal val MoPose.offTheFloor: Float
    get() = -offset.y + if (legs.sitting) 0f else min(legs.left.lift, legs.right.lift)

/** Both legs and what he wears on his feet. Turned to one side, the far leg is behind the near one and darker. */
internal fun DrawScope.legs(stance: MoStance, pose: MoPose, light: MoLight) {
    val turned = pose.hipsTurned
    val far = if (turned > 0f) stance.right else stance.left
    for (foot in if (turned > 0f) stance.feet.reversed() else stance.feet) {
        val behind = if (foot === far) abs(turned) else 0f
        val along = foot.ankle - foot.hip
        light.foot.draw(this) { inset, colour ->
            val shade = lerp(colour, light.foot.edge, behind)
            withTransform({ rotate(atan2(-along.x, along.y) * 180f / PI.toFloat(), foot.hip) }) {
                drawPath(leg(foot.hip, along.getDistance(), inset), shade)
            }
            withTransform({ rotate(foot.angle, foot.at) }) { oval(foot.at, FOOT_LONG - inset, FOOT_HIGH - inset, shade) }
        }
        pose.shoes?.let { shoe -> withTransform({ rotate(foot.angle, foot.at) }) { trainer(foot.at, foot.toe, shoe, behind = behind) } }
    }
}

/**
 * It narrows down to his heel, so that the two are one line, and is round where it ends in the foot: no corner of it shows
 * beside a foot that is tipped or swung out.
 */
private fun leg(hip: Offset, length: Float, inset: Float) = Path().apply {
    val top = LEG / 2f - inset
    val ankle = HEEL - inset
    val round = min(6f, length / 2f)
    val end = hip.y + length
    moveTo(hip.x - top, hip.y)
    lineTo(hip.x - ankle, end - round)
    quadraticTo(hip.x - ankle, end, hip.x - ankle + round, end)
    lineTo(hip.x + ankle - round, end)
    quadraticTo(hip.x + ankle, end, hip.x + ankle, end - round)
    lineTo(hip.x + top, hip.y)
    close()
}

internal fun Offset.turnedBy(degrees: Float): Offset {
    val angle = degrees * PI.toFloat() / 180f
    return Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
}

private const val LEG = 30f

/** Half of how wide it is where it meets the foot, which reaches as far to the heel. */
private const val HEEL = 13f
private const val FOOT_LONG = 19f
private const val FOOT_HIGH = 12f

/** The middle of a foot flat on the floor. */
private const val FOOT_Y = 413f

/** From the middle of his foot down to where the leg ends inside it. */
private const val ANKLE = 1f

/** What meets the floor as a foot rolls: how far its [heel] and its [ball] are from its middle, and the [edge] of its sole. */
internal class MoSole(val heel: Float, val ball: Float, private val shod: Boolean, private val outline: List<Offset>) {
    /** Around its middle, for a foot that points to [toe]. A shoe is drawn narrower as it turns to the viewer, a bare foot is not. */
    fun edge(toe: Float): List<Offset> = if (shod) outline.map { Offset(it.x * toe, it.y) } else outline
}

private val BARE = MoSole(heel = 12f, ball = 10f, shod = false, List(17) { (it - 8) / 8f }.map { Offset(FOOT_LONG * it, FOOT_HIGH * sqrt(1f - it * it)) })
private val SHOD = MoSole(heel = 22f, ball = 24f, shod = true, TRAINER_EDGE)

/** How far each hip is from his middle when he is turned to the side. */
private const val ONE_BEHIND_THE_OTHER = 9f
private const val APART_SITTING = 6f
