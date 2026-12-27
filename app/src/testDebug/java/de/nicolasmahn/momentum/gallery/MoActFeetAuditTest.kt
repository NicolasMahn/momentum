package de.nicolasmahn.momentum.gallery

import androidx.compose.ui.geometry.Offset
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoFoot
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoTrainer
import de.nicolasmahn.momentum.feature.mo.ON_HIS_TOES
import de.nicolasmahn.momentum.feature.mo.acts.MoAct
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import de.nicolasmahn.momentum.feature.mo.acts.MoVariant
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.onHisToes
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.stance
import de.nicolasmahn.momentum.feature.mo.wave
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Reads where every act puts his feet and finds what a floor would not allow. [feetBelongToTheFloor]
 * holds every act to it. [feet] is the tool behind `scripts/mo_acts.py feet`: it looks at more days
 * and writes `feet.tsv`, one line per act, body and kind, at the worst moment found, with how long it
 * lasts.
 *
 * - `skate`: a foot that stays on the floor slides along it, where it touches it: a foot that rolls
 *   over its heel or its toes does not. Where the floor passes under him, [MoAct.floor] says how far.
 *   The size is how far the foot gets without a step, in design units, however slowly.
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
        val findings = MoActBook.flatMap { act -> read(act, listOf(1, 4)) }
        val wrong = findings.filterNot { it.kind == "hover" && offTheFloor.keys.any(it.act.id::startsWith) || it.kind == "stretched" && it.act.id in hipsOutOfSight }
        assertTrue(wrong.joinToString("", prefix = "Look at these with scripts/mo_acts.py film:\n") { it.line() }, wrong.isEmpty())
    }

    @Test
    fun aFootThatSlidesIsFound() {
        val slides = mapOf(
            "facing us" to skater { copy(offset = Offset(6f * it, 0f)) },
            "too slowly to notice" to skater { copy(offset = Offset(0.8f * it, 0f)) },
            "turned the way he goes" to skater { copy(legs = MoLegs(turned = 1f), offset = Offset(6f * it, 0f)) },
            "on the heels of his shoes" to skater { copy(legs = MoLeg(roll = 18f).both(), shoes = MoTrainer(MoPropTeal, MoPropTealDark), offset = Offset(6f * it, 0f)) },
            "standing on a floor that passes" to skater(floor = 6f) { this },
            "slowly aside while he taps it" to skater { copy(legs = MoLegs(right = MoLeg(swing = 7f * pulse(it, 6f), roll = 16f * pulse(it, 0.5f)))) },
            "as his bare foot rolls onto its toes" to skater { pushingOff(it) },
            "as his shoe rolls onto its toes" to skater { pushingOff(it).copy(shoes = MoTrainer(MoPropTeal, MoPropTealDark)) },
        )
        for ((how, act) in slides) assertEquals(how, setOf("skate"), read(act, listOf(1)).map { it.kind }.toSet())
    }

    @Test
    fun aFootThatStandsOrRollsIsNot() {
        val stands = mapOf(
            "standing" to skater { this },
            "carried by the floor" to skater(floor = 6f) { copy(offset = Offset(6f * it, 0f)) },
            "rocking his shoe to a beat" to skater { rocking(it, beat = 0.6f) },
            "rocking his shoe to a fast beat" to skater { rocking(it + 0.08f, beat = 0.25f) },
            "up on his toes and down again" to skater { onHisToes(pulse(it, 2f)).let { legs -> copy(legs = legs, hips = Offset(0f, -ON_HIS_TOES * pulse(it, 2f))) } },
        )
        for ((how, act) in stands) assertEquals(how, emptySet<String>(), read(act, listOf(1)).map { it.kind }.toSet())
    }

    private fun MoPose.rocking(t: Float, beat: Float) =
        copy(legs = MoLegs(right = MoLeg(roll = 24f * wave(t, beat))), shoes = MoTrainer(MoPropTeal, MoPropTealDark))

    private fun MoPose.pushingOff(t: Float) = ease(t / 0.1f).let { copy(legs = MoLegs(right = MoLeg(swing = 7f * it, roll = -46f * it))) }

    private fun skater(floor: Float = 0f, pose: MoPose.(Float) -> MoPose) = object : MoAct("skater", MoOccasion.Idle) {
        override fun pose(t: Float, v: MoVariant, body: MoBodyKind) = moIdle(t).pose(t)

        override fun floor(t: Float, v: MoVariant) = floor * t
    }

    @Test
    fun feet() {
        val out = System.getProperty("mo.acts.out")?.let(::File)
        assumeTrue(out != null)
        val wanted = System.getProperty("mo.acts.only").orEmpty().split(',').filter { it.isNotBlank() }
        val acts = MoActBook.filter { act -> wanted.isEmpty() || wanted.any { act.id.startsWith(it) } }
        val findings = acts.flatMap { act -> read(act, DAYS) }
        out!!.mkdirs()
        File(out, "feet.tsv").writeText(
            "kind\tact\tbody\tseed\tseconds\tsize\tlasts\tdetail\n" +
                findings.sortedWith(compareBy<Finding> { it.kind }.thenByDescending { it.size }).joinToString("") { it.line() },
        )
    }

    private fun read(act: MoAct, days: List<Int>) = (act.bodies - MoBodyKind.Husk).flatMap { read(act, it, days) }

    private fun read(act: MoAct, kind: MoBodyKind, days: List<Int>): List<Finding> {
        val body = MoBodies.of(kind)
        val worst = mutableMapOf<String, Finding>()
        val lasting = mutableMapOf<String, Float>()
        fun found(what: String, seed: Int, seconds: Float, size: Float, detail: String) {
            lasting.merge(what, STEP / days.size, Float::plus)
            if (size > (worst[what]?.size ?: 0f)) worst[what] = Finding(what, act, kind, seed, seconds, size, detail)
        }
        for (seed in days) {
            val variant = MoVariant(seed)
            // How far each foot has slid since it came down.
            val slid = FloatArray(2)
            var hanging = 0f
            var before: List<MoFoot>? = null
            var floor = act.floor(0f, variant)
            for (frame in 0..(SECONDS / STEP).toInt()) {
                val seconds = frame * STEP
                val pose = act.pose(seconds, variant, kind)
                val passed = act.floor(seconds, variant) - floor
                floor += passed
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
                        val slides = before?.get(index)?.let { foot.slidesFrom(it, passed) } ?: 0f
                        slid[index] += slides
                        if (abs(slides) > STANDS * STEP && abs(slid[index]) > SKATE) found("skate", seed, seconds, abs(slid[index]), "$name foot")
                    }
                    val leg = (foot.ankle - foot.hip).getDistance()
                    if (leg > LEG && !pose.legs.sitting) found("stretched", seed, seconds, leg, "$name leg")
                }
                val still = before?.let { was -> feet.indices.all { (feet[it].at - was[it].at).getDistance() < MOVING * STEP } } == true
                val height = feet.minOf { FEET - it.lowest() }
                hanging = if (still && height > HOVER) hanging + STEP else 0f
                if (hanging > TOP_OF_A_HOP) found("hover", seed, seconds, height, "both feet")
                before = feet
            }
        }
        return worst.values.map { it.copy(lasts = lasting.getValue(it.kind)) }
    }

    private fun MoFoot.lowest(): Float = sole().maxOf { it.y }

    /**
     * How far the spot this foot stands on has moved over a floor that has [passed] on since the foot
     * was [before], a [STEP] ago. A foot that rolls turns about that spot, which takes its middle
     * along by the angle times its height, and only the rest is a slide. One that is just landing
     * or leaving is not standing.
     */
    private fun MoFoot.slidesFrom(before: MoFoot, passed: Float): Float {
        if (FEET - before.lowest() > ON_THE_FLOOR || abs(lowest() - before.lowest()) > LANDS * STEP) return 0f
        // From heel to toes the way leads over the flat sole, where his middle is lowest.
        val way = if (angle * before.angle < 0f) listOf(before.tipped(), Tipped(0f, FLAT), tipped()) else listOf(before.tipped(), tipped())
        val rolled = way.zipWithNext { from, to -> (to.angle - from.angle) * (from.height + to.height) / 2f }.sum()
        return at.x - before.at.x - rolled - passed
    }

    /** How far a foot is tipped, in radians, and how high its middle is above the floor. */
    private class Tipped(val angle: Float, val height: Float)

    private fun MoFoot.tipped() = Tipped(angle * PI.toFloat() / 180f, FEET - at.y)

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
        const val FLAT = 12f

        // In design units a second.
        const val STANDS = 0.15f
        const val LANDS = 7.5f

        // In seconds. In coarser steps a foot rolls from its heel to its toes between two of them,
        // and nothing tells that from a slide.
        const val STEP = 1f / 60f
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
