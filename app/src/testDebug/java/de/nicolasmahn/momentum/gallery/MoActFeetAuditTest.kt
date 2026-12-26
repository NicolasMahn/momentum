package de.nicolasmahn.momentum.gallery

import androidx.compose.ui.geometry.Offset
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoFoot
import de.nicolasmahn.momentum.feature.mo.acts.MoAct
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import de.nicolasmahn.momentum.feature.mo.acts.MoVariant
import de.nicolasmahn.momentum.feature.mo.stance
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Reads where every act puts his feet and writes what a floor would not allow to `feet.tsv`, one
 * line per act, body and kind, at the worst moment found, with how long it lasts. Like
 * [MoActPoseAuditTest] it is a tool that `scripts/mo_acts.py` runs: a finding is a place to look.
 *
 * - `skate`: a foot that stays on the floor slides along it. The size is how far it gets without
 *   a step, in design units.
 * - `sunk`: a foot is below the floor. The size is how deep.
 * - `hover`: both feet are off the floor and neither he nor they move, so nothing holds him up.
 * - `stretched`: a leg is longer than he has one. The size is its length.
 *
 * A thing he stands on, a slope or ice, explains some of them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoActFeetAuditTest {
    @Test
    fun feet() {
        val out = System.getProperty("mo.acts.out")?.let(::File)
        assumeTrue(out != null)
        val wanted = System.getProperty("mo.acts.only").orEmpty().split(',').filter { it.isNotBlank() }
        val acts = MoActBook.filter { act -> wanted.isEmpty() || wanted.any { act.id.startsWith(it) } }
        val findings = acts.flatMap { act -> (act.bodies - MoBodyKind.Husk).flatMap { body -> read(act, body) } }
        out!!.mkdirs()
        File(out, "feet.tsv").writeText(
            "kind\tact\tbody\tseed\tseconds\tsize\tlasts\tdetail\n" +
                findings.sortedWith(compareBy<Finding> { it.kind }.thenByDescending { it.size }).joinToString("") { it.line() },
        )
    }

    private fun read(act: MoAct, kind: MoBodyKind): List<Finding> {
        val body = MoBodies.of(kind)
        val worst = mutableMapOf<String, Finding>()
        val lasting = mutableMapOf<String, Float>()
        fun found(what: String, seed: Int, seconds: Float, size: Float, detail: String) {
            lasting.merge(what, STEP / SEEDS.size, Float::plus)
            if (size > (worst[what]?.size ?: 0f)) worst[what] = Finding(what, act, kind, seed, seconds, size, detail)
        }
        for (seed in SEEDS) {
            val variant = MoVariant(seed)
            // Where each foot came down, and how far it has slid from there since.
            val landed = arrayOfNulls<Float>(2)
            val slid = FloatArray(2)
            var before: List<MoFoot>? = null
            for (frame in 0..(SECONDS / STEP).toInt()) {
                val seconds = frame * STEP
                val pose = act.pose(seconds, variant, kind)
                if (pose.legs.sitting) {
                    landed.fill(null)
                    before = null
                    continue
                }
                val feet = stance(body, pose).feet
                feet.forEachIndexed { index, foot ->
                    val name = if (index == 0) "left" else "right"
                    val above = FEET - foot.lowest()
                    if (above < -SUNK) found("sunk", seed, seconds, -above, "$name foot")
                    if (above > ON_THE_FLOOR) {
                        landed[index] = null
                    } else {
                        val from = landed[index] ?: foot.at.x.also { landed[index] = it }
                        slid[index] = foot.at.x - from
                        val moving = before?.let { abs(foot.at.x - it[index].at.x) > MOVING } == true
                        // A run or a treadmill has the floor pass under him, and it is turned to one side for it.
                        if (moving && abs(slid[index]) > SKATE && abs(pose.legs.turned) < 0.5f) found("skate", seed, seconds, abs(slid[index]), "$name foot")
                    }
                    val leg = (foot.ankle - foot.hip).getDistance()
                    if (leg > LEG && !pose.legs.sitting) found("stretched", seed, seconds, leg, "$name leg")
                }
                val still = before?.let { was -> feet.indices.all { (feet[it].at - was[it].at).getDistance() < MOVING } } == true
                val height = feet.minOf { FEET - it.lowest() }
                if (still && height > HOVER) found("hover", seed, seconds, height, "both feet")
                before = feet
            }
        }
        return worst.values.map { it.copy(lasts = lasting.getValue(it.kind)) }
    }

    /** The lowest point of an oval foot, tipped by its angle. */
    private fun MoFoot.lowest(): Float {
        val radians = Math.toRadians(angle.toDouble())
        val reach = Offset(19f * kotlin.math.sin(radians).toFloat(), 12f * kotlin.math.cos(radians).toFloat()).getDistance()
        return at.y + max(reach, 12f)
    }

    private data class Finding(
        val kind: String,
        val act: MoAct,
        val body: MoBodyKind,
        val seed: Int,
        val seconds: Float,
        val size: Float,
        val detail: String,
        val lasts: Float = 0f,
    ) {
        fun line() = String.format(Locale.ROOT, "%s\t%s\t%s\t%d\t%.2f\t%.2f\t%.2f\t%s\n", kind, act.id, body, seed, seconds, size, lasts, detail)
    }

    private companion object {
        val SEEDS = listOf(1, 2, 3, 7)
        const val SECONDS = 12f
        const val STEP = 1f / 30f

        // In design units, in which he is 230 wide and a foot is 38 long.
        const val SUNK = 1.5f
        const val ON_THE_FLOOR = 1.5f
        const val SKATE = 3f
        const val HOVER = 3f
        const val LEG = 60f

        // Slower than this per frame is standing still.
        const val MOVING = 0.12f
    }
}
