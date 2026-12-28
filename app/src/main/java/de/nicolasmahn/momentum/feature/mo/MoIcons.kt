package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoCoin
import de.nicolasmahn.momentum.core.ui.theme.MoColdInk
import de.nicolasmahn.momentum.core.ui.theme.MoCoinLedge
import de.nicolasmahn.momentum.core.ui.theme.MoCoinShine
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameCore
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoIce
import de.nicolasmahn.momentum.core.ui.theme.MoIceLedge
import de.nicolasmahn.momentum.core.ui.theme.MoIceShine
import de.nicolasmahn.momentum.core.ui.theme.MoSlate
import de.nicolasmahn.momentum.core.ui.theme.MoSlateLedge
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The streak coin: a gold coin stamped with Mo's flame. Like everything pressable or precious in
 * Momentum it has a solid ledge under it. Drawn in a 100-unit box and scaled to the scope.
 */
internal fun DrawScope.drawStreakCoin() = inHundred {
    drawCircle(MoCoinLedge, 44f, Offset(50f, 54f))
    drawCircle(MoCoin, 44f, Offset(50f, 46f))
    for ((flame, colour) in StampedFlames) drawPath(flame, colour)
    drawLine(MoCoinShine, Offset(20f, 38f), Offset(27f, 25f), strokeWidth = 5f, cap = StrokeCap.Round)
}

/** His flames at rest, as large as the coin has room for. */
private val StampedFlames: List<Pair<Path, Brush>> by lazy {
    val body = MoBodies.Tall
    val size = 64f / (body.bottom - body.top)
    val low = Offset(50f, 60f)
    fun light(edge: Color, deep: Color, reach: Float) = Brush.radialGradient(0.3f to deep, 1f to edge, center = low, radius = reach)
    listOf(
        light(MoFlameOuter, lerp(MoFlameOuter, MoFlameMiddle, 0.4f), 34f),
        light(MoFlameMiddle, lerp(MoFlameMiddle, MoFlameBelly, 0.4f), 26f),
        light(MoFlameBelly, MoFlameCore, 18f),
    ).mapIndexed { index, light -> body.kind.likeness(index) { Offset(50f, 80f) + (it - Offset(CENTRE, body.bottom)) * size } to light }
}

/**
 * A freeze: a chunky ice cube with hard-edged shine, in the same kit as the coin. It is one soft
 * face on a ledge, like the coin beside it, and has no drawn top or side: the owner finds a cube
 * with faces too sharp at the size of a score chip.
 */
internal fun DrawScope.drawFreezeCube() = inHundred {
    withTransform({ rotate(-8f, Offset(50f, 50f)) }) {
        drawRoundRect(MoIceLedge, Offset(12f, 20f), Size(76f, 72f), CornerRadius(16f))
        drawRoundRect(MoIce, Offset(12f, 10f), Size(76f, 72f), CornerRadius(16f))
        drawLine(MoIceShine, Offset(26f, 40f), Offset(26f, 26f), strokeWidth = 7f, cap = StrokeCap.Round)
        drawLine(MoIceShine, Offset(26f, 26f), Offset(40f, 26f), strokeWidth = 7f, cap = StrokeCap.Round)
        drawLine(MoIceLedge, Offset(62f, 66f), Offset(74f, 66f), strokeWidth = 6f, cap = StrokeCap.Round)
        drawLine(MoIceLedge, Offset(74f, 66f), Offset(74f, 54f), strokeWidth = 6f, cap = StrokeCap.Round)
    }
}

private inline fun DrawScope.inHundred(crossinline draw: DrawScope.() -> Unit) {
    val unit = min(size.width, size.height) / 100f
    withTransform({
        translate((size.width - 100f * unit) / 2f, (size.height - 100f * unit) / 2f)
        scale(unit, unit, Offset.Zero)
    }) { draw() }
}

/**
 * A finished workout: tongues of fire fly out of him in every direction and burn away. [progress]
 * runs from 0 to 1. It draws past the scope, because the fire is bigger than he is.
 */
internal fun DrawScope.drawFireBurst(progress: Float) {
    val figureHeight = min(size.height, size.width / MoAspectRatio)
    val centre = Offset(center.x, size.height - figureHeight * 0.43f)
    for (index in 0 until BURST_TONGUES) {
        val delay = index % 3 * 0.045f
        val t = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
        if (t == 0f || t == 1f) continue
        val angle = (index + 0.17f * (index % 3)) * 2f * PI.toFloat() / BURST_TONGUES
        val reach = figureHeight * (0.61f + (index * 7 % 5) * 0.025f)
        val travelled = (0.20f + 0.80f * t * (2f - t)) * reach
        val at = centre + Offset(cos(angle) * travelled, sin(angle) * travelled * 0.85f)
        // They burn down and do not fade: fire one can see through is brown.
        val unit = figureHeight * (0.04f + (index % 3) * 0.006f) * sqrt(1f - t)
        withTransform({
            translate(at.x, at.y)
            rotate(angle * 180f / PI.toFloat() + 90f, Offset.Zero)
            scale(unit, unit, Offset.Zero)
        }) {
            flameTongue(Offset(0f, 1f), 1.2f, MoFlameOuter, MoFlameBelly)
        }
    }
}

private const val BURST_TONGUES = 14

/** The coin gone cold: what a streak that restarts looks like. */
internal fun DrawScope.drawSpentCoin() = inHundred {
    drawCircle(MoSlateLedge, 44f, Offset(50f, 54f))
    drawCircle(MoSlate, 44f, Offset(50f, 46f))
    drawLine(MoColdInk, Offset(36f, 32f), Offset(64f, 60f), strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(MoColdInk, Offset(64f, 32f), Offset(36f, 60f), strokeWidth = 9f, cap = StrokeCap.Round)
}
