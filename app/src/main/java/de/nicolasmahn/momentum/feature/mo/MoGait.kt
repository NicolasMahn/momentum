package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * A way of getting along on two short legs, seen from the side. In one cycle each foot lands on its
 * heel [reach] ahead of him, passes under him at the speed of the ground, leaves by its toes as far
 * behind, and comes forward through the air.
 *
 * [grounded] is the share of the cycle a foot is on the floor: under a half he runs and is in the
 * air twice a cycle, over a half he walks. [tuck] is how high the free foot comes, [bounce] how much
 * his body rises, [push] how far the heel comes up, in degrees, and [spring] how much taller than
 * standing he carries himself, which is what shows his short legs.
 */
internal class MoGait(
    val reach: Float,
    val grounded: Float,
    val tuck: Float,
    val bounce: Float,
    val push: Float,
    val spring: Float,
) {
    /** How far the ground passes under him in one cycle. A Mo who gets anywhere takes his phase from the way he has come, divided by this, and never skates. */
    val length = 2f * reach / grounded

    /** One foot at [phase] of its own cycle, for a leg on [side] of a Mo heading [heading]. */
    private fun leg(phase: Float, side: Float, heading: Float): MoLeg {
        val u = phase.mod(1f)
        return if (u < grounded) {
            val p = u / grounded
            MoLeg(
                swing = side * heading * reach * (1f - 2f * p),
                roll = STRIKE * (1f - ease(p / 0.25f)) - push * ease((p - 0.55f) / 0.45f),
            )
        } else {
            val q = (u - grounded) / (1f - grounded)
            MoLeg(
                lift = tuck * sin(PI.toFloat() * q.pow(0.7f)),
                swing = side * heading * reach * (2f * ease(q) - 1f),
                roll = -push * (1f - ease((q - 0.2f) / 0.55f)) + STRIKE * ease((q - 0.7f) / 0.3f),
            )
        }
    }

    fun legs(phase: Float, heading: Float) = MoLegs(leg(phase, -1f, heading), leg(phase + 0.5f, 1f, heading), turned = heading)

    /** His body over those feet: lowest while one of them carries him, highest between two steps. */
    fun hips(phase: Float) = Offset(0f, -spring - bounce * (0.5f - 0.5f * cos(4f * PI.toFloat() * (phase - grounded / 2f))))

    /** How far forward the arm on his [side] is, from -1 to 1: always against the leg on that side. */
    fun arm(phase: Float, side: Float) = -cos(2f * PI.toFloat() * (phase + if (side > 0f) 0.5f else 0f))

    companion object {
        val Run = MoGait(reach = 26f, grounded = 0.36f, tuck = 20f, bounce = 9f, push = 46f, spring = 9f)
        val Walk = MoGait(reach = 16f, grounded = 0.6f, tuck = 8f, bounce = 3f, push = 24f, spring = 3f)

        // How far the toes are up as the heel lands.
        private const val STRIKE = 18f
    }
}
