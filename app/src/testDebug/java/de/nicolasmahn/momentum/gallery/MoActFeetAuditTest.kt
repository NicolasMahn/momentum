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
import de.nicolasmahn.momentum.feature.mo.turnedBy
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Reads where every act puts his feet and finds what a floor would not allow. [feetBelongToTheFloor]
 * holds every act to it. [feet] is the tool behind `scripts/mo_acts.py feet`: it looks at more days
 * and more moments and writes `feet.tsv`, one line per act, body and kind, at the worst moment found,
 * with how long it lasts.
 *
 * - `skate`: a foot that stays on the floor slides along it, where it touches it: a foot that rolls
 *   over its heel or its toes does not. The size is how far it gets without a step, in design units.
 * - `sunk`: a foot is below the floor. The size is how deep.
 * - `hover`: both feet are off the floor and neither he nor they move, for longer than the top of
 *   a hop, so nothing holds him up.
 * - `stretched`: a leg is longer than he has one. The size is its length.
 *
 * A thing he stands or lies on explains a `hover`, and [offTheFloor] names it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoActFeetAuditTest {
    @Test
    fun feetBelongToTheFloor() {
        val findings = MoActBook.flatMap { act -> read(act, listOf(1, 4), step = 1f / 15f) }
        val wrong = findings.filterNot { it.kind == "hover" && offTheFloor.keys.any(it.act.id::startsWith) || it.kind == "stretched" && it.act.id in hipsOutOfSight }
        assertTrue(wrong.joinToString("", prefix = "Look at these with scripts/mo_acts.py film:\n") { it.line() }, wrong.isEmpty())
    }

    @Test
    fun feet() {
        val out = System.getProperty("mo.acts.out")?.let(::File)
        assumeTrue(out != null)
        val wanted = System.getProperty("mo.acts.only").orEmpty().split(',').filter { it.isNotBlank() }
        val acts = MoActBook.filter { act -> wanted.isEmpty() || wanted.any { act.id.startsWith(it) } }
        val findings = acts.flatMap { act -> read(act, DAYS, step = 1f / 30f) }
        out!!.mkdirs()
        File(out, "feet.tsv").writeText(
            "kind\tact\tbody\tseed\tseconds\tsize\tlasts\tdetail\n" +
                findings.sortedWith(compareBy<Finding> { it.kind }.thenByDescending { it.size }).joinToString("") { it.line() },
        )
    }

    private fun read(act: MoAct, days: List<Int>, step: Float) = (act.bodies - MoBodyKind.Husk).flatMap { read(act, it, days, step) }

    private fun read(act: MoAct, kind: MoBodyKind, days: List<Int>, step: Float): List<Finding> {
        val body = MoBodies.of(kind)
        val worst = mutableMapOf<String, Finding>()
        val lasting = mutableMapOf<String, Float>()
        fun found(what: String, seed: Int, seconds: Float, size: Float, detail: String) {
            lasting.merge(what, step / days.size, Float::plus)
            if (size > (worst[what]?.size ?: 0f)) worst[what] = Finding(what, act, kind, seed, seconds, size, detail)
        }
        for (seed in days) {
            val variant = MoVariant(seed)
            // How far each foot has slid since it came down.
            val slid = FloatArray(2)
            var hanging = 0f
            var before: List<MoFoot>? = null
            for (frame in 0..(SECONDS / step).toInt()) {
                val seconds = frame * step
                val pose = act.pose(seconds, variant, kind)
                if (pose.legs.sitting) {
                    slid.fill(0f)
                    hanging = 0f
                    before = null
                    continue
                }
                val feet = stance(body, pose).feet
                feet.forEachIndexed { index, foot ->
                    val name = if (index == 0) "left" else "right"
                    val above = FEET - foot.lowest()
                    if (above < -SUNK) found("sunk", seed, seconds, -above, "$name foot")
                    if (above > ON_THE_FLOOR) {
                        slid[index] = 0f
                    } else {
                        val slides = before?.get(index)?.takeIf { FEET - it.lowest() <= ON_THE_FLOOR }?.let { foot.slidesFrom(it) } ?: 0f
                        slid[index] += slides
                        val moving = abs(slides) > MOVING * step
                        // A run or a treadmill has the floor pass under him, and it is turned to one side for it.
                        if (moving && abs(slid[index]) > SKATE && abs(pose.legs.turned) < 0.5f) found("skate", seed, seconds, abs(slid[index]), "$name foot")
                    }
                    val leg = (foot.ankle - foot.hip).getDistance()
                    if (leg > LEG && !pose.legs.sitting) found("stretched", seed, seconds, leg, "$name leg")
                }
                val still = before?.let { was -> feet.indices.all { (feet[it].at - was[it].at).getDistance() < MOVING * step } } == true
                val height = feet.minOf { FEET - it.lowest() }
                hanging = if (still && height > HOVER) hanging + step else 0f
                if (hanging > TOP_OF_A_HOP) found("hover", seed, seconds, height, "both feet")
                before = feet
            }
        }
        return worst.values.map { it.copy(lasts = lasting.getValue(it.kind)) }
    }

    private fun MoFoot.lowest(): Float = at.y + touches().turnedBy(angle).y

    /** The spot of an oval foot that is lowest as it is tipped, from its middle and before it is tipped. */
    private fun MoFoot.touches(): Offset {
        val down = Offset(0f, 1f).turnedBy(-angle)
        val reach = Offset(FOOT_LONG * down.x, FOOT_HIGH * down.y).getDistance()
        return Offset(FOOT_LONG * FOOT_LONG * down.x, FOOT_HIGH * FOOT_HIGH * down.y) / reach
    }

    /** How far the spot of this foot that is on the floor has moved over it since the foot was [before]. */
    private fun MoFoot.slidesFrom(before: MoFoot): Float =
        (at + touches().turnedBy(angle)).x - (before.at + touches().turnedBy(before.angle)).x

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
        // Between them they turn every act to both sides.
        val DAYS = listOf(1, 2, 3, 4, 7)
        const val SECONDS = 12f

        // In design units, in which he is 230 wide and a foot is 38 long.
        const val SUNK = 1.5f
        const val ON_THE_FLOOR = 1.5f
        const val SKATE = 3f
        const val HOVER = 3f
        const val LEG = 60f
        const val FOOT_LONG = 19f
        const val FOOT_HIGH = 12f

        // In seconds.
        const val TOP_OF_A_HOP = 0.1f

        /** What holds him up where both his feet are off the floor. */
        val offTheFloor = mapOf(
            "idle_rola_bola" to "the board on its roller",
            "sleepy_bed_" to "his bed",
            "lazy_the_beanbag_wins" to "the beanbag",
            "lazy_yoga_mat_rolls_back" to "the mat, seen a little from above",
            "doing_weighing_stand_on_the_scale" to "the scale",
            "proud_trying_not_to_grin" to "the podium",
            "morning_hoisting_the_sun" to "the rope, when the sun is heavier than he is",
        )

        /** Acts that hide how his legs go on: the measured leg is long, and nobody sees more than its end. */
        val hipsOutOfSight = setOf("lazy_hammock_one_toe_push")

        // Slower than this in a second is standing still.
        const val MOVING = 3.6f
    }
}
