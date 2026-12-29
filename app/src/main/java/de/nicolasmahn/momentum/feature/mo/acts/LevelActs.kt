package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameLedge
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.domain.mo.MoLevel
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.Pen
import de.nicolasmahn.momentum.feature.mo.chance
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.wander
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * How he stands there once he has reached [level]: hands on his hips, on the floor he has set alight. The film of his leap ends
 * in the first moment of this. Nothing in it comes round, so he can be looked at for as long as anybody likes.
 */
internal class AtHisLevel(level: MoLevel) : MoAct("level_${level.name.lowercase()}", MoOccasion.Proud, setOf(MoBodyKind.Tall)) {
    private val fire = MoLevelFire.of(level)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val eye = MoEye(gaze = Offset(0.25f, 0f))
        // His flame still leans the way the leap has blown it, and swings upright from there.
        val blown = 45f * exp(-t / 0.7f) * cos(5f * t)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye, rightEye = eye, mouth = MoMouth.Smile(26f, 21f),
            leftArm = Akimbo, rightArm = Akimbo,
            facing = -6f + 3f * wander(0, 1, t / 1.7f), tilt = 1.2f * wander(0, 2, t / 1.3f), nod = 4f,
            hips = Offset(-5f, 0f), sway = idle.sway + blown,
            temper = Triumphant,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = with(fire) {
        light(t)
        burn(t)
        embers(t)
        stars(t)
    }

    override val sparkles get() = false

    private companion object {
        /** Elbows out and hands at his sides, where one sees them. */
        val Akimbo = MoArm(Offset(0f, 38f), bend = 1.05f, inFront = true, thumb = 0f)

        /** What the leap has left of his fire: he stands taller than on any other day. */
        val Triumphant = MoTempers.Proud.copy(tall = 1.45f, lick = 1.22f)
    }
}

/** The fire that burns on round him: so [many] flames, up to so [high], and so many [embers] in the air at once. */
private class MoLevelFire(private val many: Int = 0, private val high: Float = 0f, private val embers: Int = 0) {
    private val layers = List(3) { Path() }
    private val pen = Pen()

    /** His light on the floor. It flickers with the fire. */
    fun DrawScope.light(t: Float) {
        val bright = 0.42f * (1f + 0.10f * wander(0, 3, 4f * t))
        withTransform({ translate(CENTRE, FEET); scale(1f, 0.26f, Offset.Zero) }) {
            drawCircle(Brush.radialGradient(0f to MoFlameMiddle.copy(alpha = bright), 0.45f to MoFlameOuter.copy(alpha = 0.7f * bright), 1f to MoFlameOuter.copy(alpha = 0f), center = Offset.Zero, radius = 172f), 172f, Offset.Zero)
        }
    }

    /** The flames stand on a ring round him: highest where they come out behind him, low at his sides, and open to us, or they would hide his feet. */
    fun DrawScope.burn(t: Float) {
        if (many == 0) return
        layers.forEach { it.rewind() }
        for (number in 0 until many) {
            val round = PI.toFloat() * (OPENS + (1f - 2f * OPENS) * (number + 0.5f) / many)
            val aside = cos(round)
            val back = sin(round)
            val licks = 1f + 0.20f * wander(number, 4, 1.5f * t) + 0.12f * wander(number, 5, 3.7f * t)
            val tall = max(high * SHARES[number % SHARES.size] * (0.36f + 0.64f * (back / 0.62f).coerceIn(0f, 1f)), 44f) * licks
            val wide = 15f + min(0.085f * high, 13f) * (0.35f + 0.65f * ((back + 0.2f) / 0.5f).coerceIn(0f, 1f))
            tongue(number, t, aside, back, tall, wide)
        }
        for ((layer, colour) in COLOURS.withIndex()) {
            // A few burn each on its own, and many are one fire.
            if (many > 8 && layer < BANDS.size) drawPath(band, colour, style = BANDS[layer])
            drawPath(layers[layer], colour)
        }
    }

    /** Where the flames grow together at their feet. */
    private val band = Path().apply {
        for (step in 0..24) place(PI.toFloat() * (OPENS + (1f - 2f * OPENS) * step / 24f)).let { if (step == 0) moveTo(it.x, it.y - 4f) else lineTo(it.x, it.y - 4f) }
    }

    private fun place(round: Float, far: Float = RING): Offset {
        val away = far * sin(round)
        return Offset(CENTRE + far * cos(round) * seenFrom(away), FEET - away * ABOVE)
    }

    private fun seenFrom(away: Float) = EYE / (EYE + away)

    private val spineX = FloatArray(JOINTS)
    private val spineY = FloatArray(JOINTS)

    /** Flame [number]: it goes out from him, up, and its tip curls away once more. */
    private fun tongue(number: Int, t: Float, aside: Float, back: Float, tall: Float, wide: Float) {
        val own = 3f * chance(number, 6, 0)
        val near = seenFrom(RING * back)
        var x = RING * aside
        var y = 0f
        for (joint in 0 until JOINTS) {
            val u = joint / (JOINTS - 1f)
            if (joint > 0) {
                val swings = 0.36f * sin(6.3f * t - 3f * u + own + 1.6f * wander(number, 7, 0.8f * t)) + 0.1f * wander(number, 8, 2f * t)
                val out = swings * u + 0.35f * aside * tan(0.62f - 2f * u * (1f - u))
                val step = tall / (JOINTS - 1) / sqrt(1f + out * out)
                x += out * step
                y += step
            }
            spineX[joint] = CENTRE + x * near
            spineY[joint] = FEET - 4f - y * near - RING * back * ABOVE
        }
        outline(layers[0], 0f, 1f, wide * near)
        outline(layers[1], 0.06f, 0.78f, 0.60f * wide * near)
        outline(layers[2], 0.10f, 0.55f, 0.32f * wide * near)
    }

    /** Goes round the flame along its spine from the share [foot] of its length to [tip]: up one side, over its round end, and down the other. */
    private fun outline(path: Path, foot: Float, tip: Float, wide: Float) {
        // Full below and slim only towards its end, or it would be a cone.
        fun thick(u: Float) = wide * (TIP + (1f - TIP) * (1f - u * sqrt(u)))
        fun side(joint: Int, side: Float, along: Float = 0f) {
            val u = joint / (JOINTS - 1f)
            val at = mix(foot, tip, u) * (JOINTS - 1)
            val below = floor(at).toInt().coerceIn(0, JOINTS - 2)
            val x = mix(spineX[below], spineX[below + 1], at - below)
            val y = mix(spineY[below], spineY[below + 1], at - below)
            val wayX = spineX[below + 1] - spineX[below]
            val wayY = spineY[below + 1] - spineY[below]
            val long = sqrt(wayX * wayX + wayY * wayY).coerceAtLeast(0.01f)
            val r = thick(u)
            pen.to(path, x + r * (side * -wayY + along * wayX) / long, y + r * (side * wayX + along * wayY) / long)
        }
        for (joint in 1 until JOINTS) side(joint, -1f)
        side(JOINTS - 1, -0.8f, 0.7f)
        side(JOINTS - 1, 0f, 1.3f)
        side(JOINTS - 1, 0.8f, 0.7f)
        for (joint in JOINTS - 1 downTo 0) side(joint, 1f)
        side(0, 0.95f, -0.45f)
        side(0, 0.5f, -1f)
        side(0, -0.5f, -1f)
        side(0, -0.95f, -0.45f)
        side(0, -1f)
        side(1, -1f)
        pen.close(path)
    }

    /** Small flames that let go of the fire and rise beside him. Each place has one after the other, and none like the last. */
    fun DrawScope.embers(t: Float) = repeat(embers) { place ->
        born(t, seconds = 2.3f, first = place * 0.618f) { count, age ->
            val round = PI.toFloat() * (OPENS + (1f - 2f * OPENS) * (0.5f + 0.5f * chance(place, 9, count)))
            val size = (11f + 3f * chance(place, 10, count)) * ease(age / 0.1f) * (1f - age * age)
            val from = place(round, RING * (1f + 0.25f * age))
            flameTongue(from + Offset(14f * sin(6f * age + place), -40f - 330f * age), 1.5f * size, MoFlameOuter, MoFlameBelly)
        }
    }

    fun DrawScope.stars(t: Float) = repeat(4) { place ->
        born(t, seconds = 3.1f, first = 0.27f * place) { count, age ->
            val side = if (place % 2 == 0) -1f else 1f
            val at = Offset(CENTRE + side * (134f + 18f * chance(place, 11, count)), FEET - 350f - 50f * chance(place, 12, count))
            sparkle(at, 15f + 5f * chance(place, 13, count), if (age < 0.4f) sin(PI.toFloat() * sqrt(age / 0.4f)) else 0f)
        }
    }

    private inline fun born(t: Float, seconds: Float, first: Float, draw: (count: Int, age: Float) -> Unit) {
        val at = t / seconds + first
        val count = floor(at).toInt()
        draw(count, at - count)
    }

    companion object {
        fun of(level: MoLevel) = when (level) {
            MoLevel.Spark -> MoLevelFire()
            MoLevel.Flicker -> MoLevelFire(5, 50f)
            MoLevel.Ember -> MoLevelFire(8, 72f, 1)
            MoLevel.Flame -> MoLevelFire(11, 105f, 2)
            MoLevel.Fire -> MoLevelFire(14, 145f, 3)
            MoLevel.Blaze -> MoLevelFire(17, 195f, 4)
            MoLevel.Inferno -> MoLevelFire(21, 255f, 5)
        }

        /** How far from him the fire stays, and how far round to us it comes, in half turns. */
        const val RING = 150f
        const val OPENS = -0.12f

        /** How high one flame is beside the next. */
        val SHARES = floatArrayOf(1f, 0.66f, 0.86f, 0.58f)

        /** We look at him from so far away, and from a little above. */
        const val EYE = 950f
        const val ABOVE = 0.17f
        const val JOINTS = 8

        /** How broad a flame is at its tip. */
        const val TIP = 0.3f

        /** What burns behind him is a darker red, or his arms would be lost before it. */
        val COLOURS = listOf(lerp(MoFlameOuter, MoFlameLedge, 0.45f), lerp(MoFlameMiddle, MoFlameOuter, 0.25f), MoFlameBelly)
        val BANDS = listOf(Stroke(24f, cap = StrokeCap.Round), Stroke(10f, cap = StrokeCap.Round))
    }
}
