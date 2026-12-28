package de.nicolasmahn.momentum.feature.mo

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import de.nicolasmahn.momentum.core.ui.theme.MoEyeWhite
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameCore
import de.nicolasmahn.momentum.core.ui.theme.MoFlameLedge
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoHuskLedge
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.core.ui.theme.MoSlateGloss
import de.nicolasmahn.momentum.core.ui.theme.MoTongue
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/*
 * The light in him. Every edge of him is clear and the light lies inside it: darker where he turns away, brighter the
 * deeper one looks into him. The gradients stand still in his body, so they are made once and not sixty times a second.
 */

/** The light of one palette in one body. */
internal class MoLight private constructor(kind: MoBodyKind, val palette: MoPalette) {
    private val flames = flamesOf(kind)
    private val burns = kind == MoBodyKind.Tall

    /** Whether the cold has got into him from the floor, as it does when he dies down. In a rage or in fear he is all fire. */
    private val coldFeet = palette.feet != palette.limb

    // Once he dies down, his base has gone cold, and so has the end of his flame, where it hangs over. Burnt out he has one colour.
    private val ash = if (coldFeet || kind == MoBodyKind.Droplet) stone(palette.feet) else null
    private val base = flames.first().low.let { ball ->
        val round = Rect(Offset(CENTRE, FEET - ball.z), ball.r)
        val from = asin(BURNT / 2f / ball.r) * 180f / PI.toFloat()
        Path().apply {
            arcTo(round, -from, 180f + 2f * from, forceMoveTo = true)
            arcTo(round.translate(0f, -BURNT), 180f - from, 2f * from - 180f, forceMoveTo = false)
            close()
        }
    }

    private fun DrawScope.burnt(burning: MoFlames, turn: Float) {
        withTransform({ translate(-flames.first().low.y * sin(turn)) }) { drawPath(base, palette.ledge) }
        ash?.let { ash -> clipPath(burning.outline(0).skin) { ash.draw(this) { inset, colour -> drawPath(burning.end(inset), colour) } } }
    }

    private val glows = listOf(
        Glow(lerp(palette.outer, palette.middle, 0.32f), palette.deep, 1f, ledge = if (burns) palette.ledge else palette.deep),
        Glow(lerp(palette.middle, palette.belly, 0.2f), lerp(palette.middle, palette.outer, 0.12f), 0.8f),
        Glow(lerp(palette.belly, palette.core, 0.17f), lerp(palette.belly, palette.middle, 0.14f), 0.8f),
    )
    private val heart = flames.last().low.let { ball ->
        Brush.radialGradient(
            0f to palette.core, 0.35f to palette.core.copy(alpha = 0.9f), 1f to palette.core.copy(alpha = 0f),
            center = Offset(CENTRE, FEET - ball.z + 10f), radius = ball.r * 0.86f,
        )
    }

    /** His flames at this moment, turned by [turn] radians, with a heart as [bright]. */
    fun DrawScope.fire(burning: MoFlames, turn: Float, bright: Float) {
        for (index in 0 until burning.count) drawPath(burning.outline(index).loose, glows[index].deep)
        for (index in 0 until burning.count) {
            flame(burning.outline(index), glows[index])
            if (index == 0 && !burns) burnt(burning, turn)
        }
        if (burning.count == 1) return
        val ball = flames.last().low
        withTransform({ translate(-ball.y * sin(turn)) }) { drawCircle(heart, ball.r * 0.86f, Offset(CENTRE, FEET - ball.z + 10f), alpha = bright) }
    }

    /** One flame: its edge, the light inside it, and a soft way from the one to the other. */
    private fun DrawScope.flame(outline: MoOutline, glow: Glow) {
        // What burns behind him gets less of his light.
        for (tongue in 0 until outline.behind) drawPath(outline.behind(tongue), lerp(glow.deep, glow.edge, 0.8f * outline.depth(tongue)))
        drawPath(outline.skin, glow.edge)
        drawPath(outline.inside, glow.deep)
        Rim.here().draw(this, outline, glow)
    }

    // Where the white stroke lies on his skin: how far round his left side, in radians, and how high over the floor.
    private val gloss = when (kind) {
        MoBodyKind.Tall -> listOf(Offset(-0.86f, 164f), Offset(-0.84f, 188f), Offset(-0.71f, 206f))
        MoBodyKind.Low -> listOf(Offset(-0.86f, 154f), Offset(-0.84f, 176f), Offset(-0.68f, 192f))
        MoBodyKind.Droplet, MoBodyKind.Husk -> listOf(Offset(-0.80f, 146f), Offset(-0.76f, 166f), Offset(-0.60f, 180f))
    }

    /** The white strokes. They lie on his skin, so they go round with him, and grow thin and faint towards his edge. */
    fun DrawScope.glosses(burning: MoFlames, turn: Float) {
        fun seen(spot: Offset) = Offset(CENTRE + flames[0].halfWidthAt(spot.y) * sin(spot.x + turn), FEET - spot.y)
        val broad = cos(gloss[1].x + turn)
        val shine = palette.gloss.copy(alpha = if (flames.size > 1) 0.88f else 0.6f)
        if (broad > HAIRLINE) curve(seen(gloss[0]), seen(gloss[1]), seen(gloss[2]), shine.faint(broad), 10f * broad.coerceAtMost(0.8f))

        if (!burns) return
        // The upper one rides on the left of his tall flame, wherever that swings.
        val round = CREST_GLOSS + turn
        val narrow = -sin(round)
        fun onCrest(ball: Int): Offset {
            val r = burning.crest[3 * ball + 2] - 0.5f
            return Offset(burning.crest[3 * ball] + r * cos(round), burning.crest[3 * ball + 1] - 0.25f * r)
        }
        if (narrow > HAIRLINE) curve(onCrest(3), onCrest(4), onCrest(6), palette.gloss.faint(narrow), 8.8f * narrow)
    }

    /** His arms and mittens, and his legs and feet. Cold feet are stone and have no heat in them. */
    val limb = Rounded(lerp(palette.limb, palette.limbLedge, 0.35f), lerp(palette.limb, palette.middle, 0.1f), lerp(palette.limb, palette.middle, 0.2f))
    val foot = if (coldFeet) stone(palette.feet) else limb

    /** The ledge of his mittens over what they lie on. */
    val mittenLedge = if (coldFeet) foot.edge else palette.limbLedge

    /** The edge under his mouth, where the light falls on his lower lip. */
    val lip = palette.core.copy(alpha = 0.6f)

    /** His iris as a ball of radius 1: deep in its middle, with the light of his belly in its lower half. */
    val iris: Brush = Brush.radialGradient(
        0f to lerp(palette.ink, palette.middle, 0.4f), 0.32f to lerp(palette.ink, palette.middle, 0.1f),
        0.5f to palette.ink.dimmed(), 0.75f to palette.ink.dimmed(), 1f to palette.ink,
        center = Offset(0f, 0.95f), radius = 1.95f,
    )

    companion object {
        private fun stone(colour: Color) = Rounded(lerp(colour, MoHuskLedge, 0.35f), colour, lerp(colour, MoSlateGloss, 0.08f))

        private val made = ConcurrentHashMap<Pair<MoBodyKind, MoPalette>, MoLight>()

        fun of(kind: MoBodyKind, palette: MoPalette): MoLight = made.getOrPut(kind to palette) { MoLight(kind, palette) }

        /** Where round his tall flame its white stroke lies, in radians from his right side over his back. */
        private const val CREST_GLOSS = 3.87f

        /** How high his burnt base reaches at its middle. */
        private const val BURNT = 12f

        /** So far round his side a white stroke is gone. */
        const val HAIRLINE = 0.25f
    }
}

/** The light in one flame: how it shines [deep] in it and at its [edge], how far its shade [reaches], and what the edge under him turns to. */
private class Glow(val deep: Color, val edge: Color, val reaches: Float, ledge: Color = edge) {
    private val edges = IntArray(DIRECTIONS + 1) {
        lerp(edge, ledge, ease((2f * it / DIRECTIONS - 1.5f) / 0.5f)).copy(alpha = 0f).toArgb()
    }

    /** The colour of an edge that looks [down], from -1 straight up to 1, without its alpha. */
    fun edge(down: Float): Int = edges[((down.coerceIn(-1f, 1f) + 1f) / 2f * DIRECTIONS).toInt()]

    private companion object {
        const val DIRECTIONS = 32
    }
}

/**
 * The shade that runs along the inside of an edge and fades into the light: rows of points round him with triangles
 * between them. Its outer row lies a hair inside him, for triangles have no smooth edge. Below Android 10 a screen leaves
 * triangles out, and his flames have clear edges and flat light there.
 */
private class Rim private constructor() {
    private val points = FloatArray(2 * ROWS * MoOutline.MOST_SPOTS)
    private val colours = IntArray(points.size)
    private val paint = Paint()

    fun draw(scope: DrawScope, outline: MoOutline, glow: Glow) {
        val spots = outline.spots
        for (spot in 0 until spots) {
            val from = MoOutline.SPOT * spot
            val outX = outline.edge[from + 2]
            val outY = outline.edge[from + 3]
            val shade = outline.edge[from + 4] * glow.reaches
            val colour = glow.edge(outY)
            for (row in 0 until ROWS) {
                val inward = 0.6f + shade * REACH[row]
                val at = ROWS * spot + row
                points[2 * at] = outline.edge[from] - outX * inward
                points[2 * at + 1] = outline.edge[from + 1] - outY * inward
                colours[at] = colour or (ALPHA[row] shl 24)
            }
        }
        val canvas = scope.drawContext.canvas.nativeCanvas
        for (line in 0..outline.holes) {
            val from = outline.lines[line]
            val to = if (line < outline.holes) outline.lines[line + 1] else spots
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, 2 * ROWS * spots, points, 0, null, 0, colours, 0,
                CORNERS, 6 * (ROWS - 1) * from, 6 * (ROWS - 1) * (to - 1 - from), paint,
            )
        }
    }

    companion object {
        private const val ROWS = 4
        private val REACH = floatArrayOf(0f, 0.3f, 0.65f, 1f)
        private val ALPHA = intArrayOf(255, 160, 50, 0)

        /** Two triangles between two spots and two rows. */
        private val CORNERS = ShortArray(6 * (ROWS - 1) * (MoOutline.MOST_SPOTS - 1)) {
            val spot = it / (6 * (ROWS - 1))
            val row = it / 6 % (ROWS - 1)
            val corner = ROWS * spot + row
            when (it % 6) {
                0 -> corner
                1, 3 -> corner + 1
                2, 4 -> corner + ROWS
                else -> corner + ROWS + 1
            }.toShort()
        }

        private val own = object : ThreadLocal<Rim>() {
            override fun initialValue() = Rim()
        }

        fun here(): Rim = checkNotNull(own.get())
    }
}

/**
 * The light on his limbs: an [edge], the [colour] a little inside it, and a [bright] middle, each a flat shape nearer to the
 * light. Whatever is drawn in one go, an arm and its mitten or a leg and its foot, is one piece without a seam.
 */
internal class Rounded(val edge: Color, private val colour: Color, private val bright: Color) {
    fun draw(scope: DrawScope, piece: DrawScope.(inset: Float, colour: Color) -> Unit) = with(scope) {
        piece(0f, edge)
        withTransform({ translate(-0.6f, -0.7f) }) { piece(1.2f, colour) }
        withTransform({ translate(-1.5f, -1.3f) }) { piece(3.8f, bright) }
    }
}

/** The light on a ball of radius 1, from its brightest spot to where it turns away. */
internal fun ballLight(bright: Color, colour: Color, edge: Color): Brush =
    Brush.radialGradient(0f to bright, 0.5f to colour, 1f to edge, center = Offset(-0.25f, -0.4f), radius = 1.5f)

/** A white stroke fades as it goes round his side, before it is a scratch on him. */
private fun Color.faint(broad: Float) = copy(alpha = alpha * ease((broad - MoLight.HAIRLINE) / 0.3f))

private fun Color.dimmed() = copy(red = red * 0.55f, green = green * 0.55f, blue = blue * 0.55f)

/** A round part of him, in the light [light] made for a ball of radius 1. */
internal fun DrawScope.ball(light: Brush, centre: Offset, rx: Float, ry: Float) = withTransform({
    translate(centre.x, centre.y)
    scale(rx, ry, Offset.Zero)
}) { drawCircle(light, 1f, Offset.Zero) }

// ------------------------------------------------------------------------------------------ his eyes

/**
 * The white of an eye of radius 1, a touch creamy towards its rim, so that it is round. It stays bright to its very edge, and
 * his skin around it stays clean: any shade there reads as dark circles, as if he had not slept.
 */
internal val EyeWhite: Brush = Brush.radialGradient(0.72f to MoEyeWhite, 1f to lerp(MoEyeWhite, MoFlameBelly, 0.07f), center = Offset(0f, 0.06f), radius = 1.06f)

internal val TongueLight = ballLight(lerp(MoTongue, MoEyeWhite, 0.15f), MoTongue, lerp(MoTongue, MoInk, 0.35f))

/** The light of his last [ember] on the coal around it. */
internal fun DrawScope.emberGlow(at: Offset, swell: Float) = ball(EmberGlow, at, 38f * swell, 38f * swell)

/** The last ember a cold Mo holds, his fire in small: red, orange and yellow, each with its edge. */
internal fun DrawScope.ember(at: Offset, swell: Float) {
    ball(EmberOuter, at, 25f * swell, 25f * swell)
    ball(EmberMiddle, at + Offset(0f, 1.5f), 17.5f * swell, 17.5f * swell)
    ball(EmberHeart, at + Offset(0f, 3f), 10f * swell, 10f * swell)
}

private val EmberGlow = Brush.radialGradient(0.5f to MoFlameOuter.copy(alpha = 0.5f), 1f to MoFlameOuter.copy(alpha = 0f), center = Offset.Zero, radius = 1f)
private val EmberOuter = ballLight(lerp(MoFlameOuter, MoFlameMiddle, 0.3f), MoFlameOuter, lerp(MoFlameOuter, MoFlameLedge, 0.5f))
private val EmberMiddle = ballLight(lerp(MoFlameMiddle, MoFlameBelly, 0.4f), MoFlameMiddle, lerp(MoFlameMiddle, MoFlameOuter, 0.2f))
private val EmberHeart = Brush.radialGradient(0f to MoFlameCore, 1f to MoFlameBelly, center = Offset(0f, 0.2f), radius = 1f)
