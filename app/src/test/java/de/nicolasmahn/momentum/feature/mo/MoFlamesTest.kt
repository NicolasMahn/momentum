package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** His fire is never recorded, so nobody has seen every moment of it: these hold for all of them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoFlamesTest {
    private val tempers = mapOf(
        "Calm" to MoTempers.Calm, "Proud" to MoTempers.Proud, "Merry" to MoTempers.Merry, "Cross" to MoTempers.Cross, "Raging" to MoTempers.Raging,
        "Shy" to MoTempers.Shy, "Queasy" to MoTempers.Queasy, "Glum" to MoTempers.Glum, "Drowsy" to MoTempers.Drowsy, "Asleep" to MoTempers.Asleep,
        "Tired" to MoTempers.Tired,
    )

    @Test
    fun noMomentOfHisOutlineStandsOutFromTheOnesBesideIt() {
        val flashes = mutableListOf<String>()
        // Turned by 14 degrees, two small flames come so close that the corner between them is at its sharpest.
        val seen = listOf(0f to -14f, 0f to 0f, 0f to 14f, 14f to 0f)
        for ((name, temper) in tempers) for (kind in MoBodies.Burning) for ((degrees, sway) in seen) {
            val areas = List(FRAMES) { frame ->
                val fire = MoFlames.here().burn(kind, temper, frame / 60f, turn = Math.toRadians(degrees.toDouble()).toFloat(), sway = sway, flare = abs(sway))
                List(fire.count) { fire.outline(it).area() }
            }
            for (frame in 1 until FRAMES - 1) for (flame in areas[frame].indices) {
                val off = areas[frame][flame] - (areas[frame - 1][flame] + areas[frame + 1][flame]) / 2f
                if (abs(off) > SEEN) flashes += "$name $kind, turned $degrees, sway $sway, flame $flame at ${frame / 60f} s: ${off.toInt()}"
            }
        }
        assertEquals(flashes.joinToString("\n"), 0, flashes.size)
    }

    @Test
    fun noSmallFlameClosesOverAGapBesideHisTallOne() {
        for ((name, temper) in tempers) for (sway in listOf(-40f, 0f, 40f)) for (frame in 0 until FRAMES) {
            val fire = MoFlames.here().burn(MoBodyKind.Tall, temper, frame / 60f, sway = sway)
            assertEquals("$name, sway $sway at ${frame / 60f} s", 0, fire.outline(0).holes)
        }
    }

    @Test
    fun hisTipIsWhereAnActLaysSomethingOnIt() {
        for (kind in MoBodies.Burning) {
            val drawn = MoBodies.of(kind).top + 12f
            val tips = List(FRAMES) { MoFlames.here().burn(kind, temperOf(kind, MoPose()), it / 60f).tip.y }
            assertEquals("$kind at rest", drawn, tips.first(), 12f)
            assertEquals("$kind on average", drawn, tips.average().toFloat(), 6f)
        }
    }

    @Test
    fun theHookOfALowFlameStaysOpen() {
        val low = temperOf(MoBodyKind.Low, MoPose())
        for (turn in listOf(-0.6f, 0f, 0.6f)) for (sway in listOf(-40f, 0f, 30f)) for (flare in listOf(-30f, 0f, 20f)) for (frame in 0 until FRAMES) {
            val fire = MoFlames.here().burn(MoBodyKind.Low, low, frame / 60f, turn, sway, flare)
            fun ball(index: Int) = Offset(fire.crest[3 * index], fire.crest[3 * index + 1]) to fire.crest[3 * index + 2]
            val (end, round) = ball(CREST_BALLS - 1)
            val gap = (0 until CREST_BALLS / 2).minOf { val (at, r) = ball(it); (at - end).getDistance() - r - round }
            assertTrue("turned $turn, sway $sway, flare $flare at ${frame / 60f} s: $gap", gap > 4f)
        }
    }

    @Test
    fun hisFlamesStayInsideEachOther() {
        val lyingOver = listOf(-1f, -0.5f, -0.35f, 0.35f, 0.5f, 1f).associate { "Calm, over by $it" to MoTempers.Calm.flopped(abs(it), sign(it)) }
        val out = mutableMapOf<String, Float>()
        for ((name, temper) in tempers + lyingOver) for (kind in MoBodies.Burning) for (frame in 0 until FRAMES step 6) {
            val fire = MoFlames.here().burn(kind, temper, frame / 60f)
            for (flame in 1 until fire.count) out.merge("$name $kind, flame $flame", fire.outline(flame).farthestOutOf(fire.outline(flame - 1)), ::maxOf)
        }
        assertEquals("", out.filterValues { it > PEEPS_OUT }.entries.joinToString("\n"))
    }

    @Test
    fun withoutSwingHisTipStandsStill() {
        val still = MoTempers.Calm.copy(swing = 0f)
        val beside = List(FRAMES) { MoFlames.here().burn(MoBodyKind.Tall, still, it / 60f).tip.x }
        assertEquals(0f, beside.max() - beside.min(), 5f)
    }

    /** What the skin encloses, less the holes in it: those are walked the other way round. */
    private fun MoOutline.area(): Float {
        var twice = 0f
        for (line in 0..holes) {
            val from = lines[line]
            val to = if (line < holes) lines[line + 1] else spots
            for (spot in from until to - 1) {
                val at = MoOutline.SPOT * spot
                val next = at + MoOutline.SPOT
                twice += edge[at] * edge[next + 1] - edge[next] * edge[at + 1]
            }
        }
        return twice / 2f
    }

    /** How far this edge comes out of the edge [around] it at most. */
    private fun MoOutline.farthestOutOf(around: MoOutline): Float = (0 until spots).maxOf { spot ->
        val x = edge[MoOutline.SPOT * spot]
        val y = edge[MoOutline.SPOT * spot + 1]
        if (around.holds(x, y)) 0f else (0 until around.spots).minOf { hypot(around.edge[MoOutline.SPOT * it] - x, around.edge[MoOutline.SPOT * it + 1] - y) }
    }

    private fun MoOutline.holds(x: Float, y: Float): Boolean {
        var inside = false
        for (line in 0..holes) for (spot in lines[line] until (if (line < holes) lines[line + 1] else spots) - 1) {
            val at = MoOutline.SPOT * spot
            val next = at + MoOutline.SPOT
            if ((edge[at + 1] > y) != (edge[next + 1] > y) && x < edge[at] + (y - edge[at + 1]) / (edge[next + 1] - edge[at + 1]) * (edge[next] - edge[at])) inside = !inside
        }
        return inside
    }

    private companion object {
        /** Long enough for every small flame to be born twice. */
        const val FRAMES = 60 * 8

        /** In square units, of which he has about 45000: a gap this wide that is there for one frame only is seen as a flash. */
        const val SEEN = 400f

        /** A small flame in a rage is so thin that its edge gets here over the edge around it. */
        const val PEEPS_OUT = 4f
    }
}
