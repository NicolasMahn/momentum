package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoStink
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * How it looks when his teeth have been let slide, the same in every act: a green haze with
 * strands wavering in it, which leaves his mouth, gathers in clouds, or rises off him.
 *
 * One strand alone is a worm, and a solid green shape is a bush. So there are always several
 * strands, and the haze shows what is behind it. What crosses his yellow belly is grass green,
 * because the paler [MoStink] cannot be seen on it. In the dark beside him it is the other way round,
 * and a grass green cloud there is a shrub: clouds and rising strands are [MoStink].
 *
 * None of it is the joke. A breath only says whose smell it is, and lets go of his mouth again: an
 * act that breathes all the way through is every other smelly act. What he does about it is the act.
 */

private const val TURN = 2f * PI.toFloat()

/** How much of what is behind it the haze covers. */
private const val HAZE = 0.5f

/**
 * His breath on its way from his [lips] to [aim]: a haze that widens to [spread] either side, with
 * three strands wavering along it. [out] is how much of the way its front has come, from 0 to 1, and
 * [left] how much its tail has: raise it after [out], and the breath lets go of his mouth and drifts
 * off. [strength] thins it out. He breathes it through an open mouth, such as an Oh, and only until
 * it has [left].
 */
internal fun DrawScope.stinkBreath(
    lips: Offset,
    aim: Offset,
    t: Float,
    spread: Float = 20f,
    out: Float = 1f,
    left: Float = 0f,
    strength: Float = 1f,
) {
    if (out - left < 0.05f || strength < 0.02f) return
    val way = aim - lips
    val far = way.getDistance().coerceAtLeast(1f)
    val across = Offset(-way.y, way.x) / far
    // How much of the way lies behind a point [along] the breath, which runs from 0 at its tail to 1.
    fun gone(along: Float) = left + (out - left) * along
    // [side] of its middle, from -1 to 1.
    fun at(along: Float, side: Float) = lips + (way + across * (side * spread)) * gone(along)

    fading(HAZE * strength.coerceAtMost(1f), Rect(lips, far * out + spread * 1.5f)) {
        drawPath(
            Path().apply {
                at(0f, 0f).let { moveTo(it.x, it.y) }
                for (corner in listOf(at(0.8f, -0.9f), at(0.8f, 0.9f))) lineTo(corner.x, corner.y)
                close()
            },
            MoPropGrass,
        )
        for (puff in 0 until PUFFS) {
            // They roll on down the way and close up where the breath ends, so its front never pops.
            val along = 0.45f + 0.55f * cycle(t, 1.5f, offset = puff / PUFFS.toFloat())
            val radius = spread * 0.72f * gone(along) * ease((along - 0.45f) / 0.12f) * (1f - ease((along - 0.86f) / 0.14f))
            drawCircle(MoPropGrass, radius, at(along, if (puff % 2 == 0) 0.45f else -0.45f))
        }
    }
    for (strand in -1..1) {
        val points = List(STEPS + 1) { step ->
            val along = 0.08f + 0.80f * step / STEPS
            // In step with each other: strands that cross are seaweed.
            at(along, strand * 0.62f) + across * (sin((gone(along) * far / 46f - t * 0.9f) * TURN) * 4f * ease(gone(along) * 2f))
        }
        drawPath(ribbon(points, halfWidth = 2.6f * ease(out * 2f)), MoPropGrass.copy(alpha = strength.coerceAtMost(1f)))
    }
}

private const val PUFFS = 8

/**
 * Smell that stands over something: strands side by side above [base]. [height] may shrink to
 * nothing, for smell that is patted down. They belong in the dark beside him.
 */
internal fun DrawScope.stinkLines(
    base: Offset,
    t: Float,
    height: Float = 62f,
    strength: Float = 1f,
    strands: Int = 3,
    gap: Float = 15f,
) {
    if (height < 4f || strength < 0.02f) return
    val swing = gap * 0.34f * (height / 62f).coerceAtMost(1f)
    for (strand in 0 until strands) {
        val x = base.x + (strand - (strands - 1) / 2f) * gap
        // The middle one stands tallest, and each breathes at its own pace.
        val tall = height * (if (strands == 3 && strand == 1) 1f else 0.78f) * (1f - 0.10f * (1f + wave(t + strand * 0.6f, 2.1f)))
        val points = List(STEPS + 1) { step ->
            val up = step / STEPS.toFloat()
            Offset(x + sin((up * 1.35f - t * 0.55f + strand * 0.1f) * TURN) * swing, base.y - tall * up)
        }
        drawPath(ribbon(points, halfWidth = 3.9f), MoStink.copy(alpha = strength.coerceAtMost(1f)))
    }
}

/**
 * A whiff of it: two strands that leave [base], drift up by [climb] and are gone. [rise] is how
 * far through that they are, from 0 to 1. [stinkLines] stand there; this happens, and happens again.
 */
internal fun DrawScope.stinkWhiff(
    base: Offset,
    t: Float,
    rise: Float,
    climb: Float,
    height: Float = 58f,
) = stinkLines(base - Offset(0f, climb * rise), t, height, strength = ease(rise / 0.15f) * (1f - rise * rise), strands = 2)

/**
 * A cloud of it, about [size] from its middle to its edge: a thin haze round a denser heart, both
 * of them rolling. [flat] from 0 to 1 spreads it out, for one that lies on the floor. [thick] is how
 * little shows through its edge, for one that has a weight or crosses his belly. [colour] is for a
 * cloud that is not his breath, or not yet.
 */
internal fun DrawScope.stinkCloud(
    centre: Offset,
    size: Float,
    t: Float,
    strength: Float = 1f,
    flat: Float = 0f,
    thick: Float = HAZE,
    colour: Color = MoStink,
) {
    if (size < 1f) return
    val wide = size * (1f + 0.5f * flat)
    val high = size * (1f - 0.5f * flat)
    val bounds = Rect(centre, size * 2.2f)
    fun billow(scale: Float, cover: Float, late: Float) = fading(cover * strength.coerceIn(0f, 1f), bounds) {
        Lobes.forEachIndexed { index, (x, y, radius) ->
            // They roll and swell out of step, so the outline is never at rest.
            val turn = t * 0.9f + index * 1.7f + late
            val swell = radius * (1f + 0.12f * sin(turn * 1.3f)) * scale
            val from = Offset((x + 0.07f * cos(turn)) * wide, (y + 0.07f * sin(turn)) * high)
            oval(centre + from * scale, wide * swell, high * swell, colour)
        }
    }
    billow(scale = 1f, cover = thick, late = 0f)
    billow(scale = 0.76f, cover = 0.92f, late = 1.1f)
}

/** The lobes of a cloud of size one: where each sits, and how big it is. No two alike, or the cloud is a flower. */
private val Lobes = listOf(
    Triple(0f, 0f, 0.62f),
    Triple(-0.80f, 0.14f, 0.44f),
    Triple(-0.34f, -0.34f, 0.50f),
    Triple(0.44f, -0.26f, 0.56f),
    Triple(0.92f, 0.16f, 0.36f),
    Triple(0.28f, 0.34f, 0.46f),
)

private const val STEPS = 16

/** A stroke along [points] that swells from almost nothing to [halfWidth] and thins out again. */
private fun ribbon(points: List<Offset>, halfWidth: Float): Path {
    val edges = points.indices.map { step ->
        val along = points[minOf(step + 1, points.lastIndex)] - points[maxOf(step - 1, 0)]
        val wide = halfWidth * sin(PI.toFloat() * (0.06f + 0.88f * step / points.lastIndex))
        Offset(-along.y, along.x) / along.getDistance().coerceAtLeast(0.01f) * wide
    }
    return Path().apply {
        moveTo(points[0].x + edges[0].x, points[0].y + edges[0].y)
        for (step in points.indices) lineTo(points[step].x + edges[step].x, points[step].y + edges[step].y)
        for (step in points.indices.reversed()) lineTo(points[step].x - edges[step].x, points[step].y - edges[step].y)
        close()
    }
}
