package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.flopped
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.onHisToes
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Dumb, part one: books and building blocks, all used with great confidence and no success. Each
 * loop is a row of beats along one cycle, and every beat is eased into the next with the helpers
 * below, so the last beat always lands where the first one starts.
 */

private const val PI_F = PI.toFloat()

/** The blank stare he falls back into between ideas: each eye on its own errand. */
private val DRIFT_LEFT = Offset(-0.7f, -0.3f)
private val DRIFT_RIGHT = Offset(0.8f, 0.4f)

/** 0 before [at] and 1 once [over] of the cycle has passed it, eased. */
private fun step(p: Float, at: Float, over: Float = 0.04f): Float = ease((p - at) / over)

/** 1 between [from] and [to] and 0 outside, eased at both ends. */
private fun span(p: Float, from: Float, to: Float, over: Float = 0.04f): Float = step(p, from, over) * (1f - step(p, to, over))

private fun side(right: Boolean): Float = if (right) 1f else -1f

/** A task with the book motif is open: he studies a book from every angle, and the little flame on its cover has its feet in the air. */
private object BookWrongWayUp : MoAct("dumb_book_wrong_way_up", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private val covers = listOf(
        MoPropTeal to MoPropTealDark,
        MoPropPurple to MoPropPurpleDark,
        MoPropRed to MoPropRedDark,
        MoPropBlue to MoPropBlueDark,
    )

    /** Where he has hold of the book: as low as it goes, so that his tongue shows over it. */
    private const val BOOK_Y = 377f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val first = side(v.chance(50, salt = 3))
        val lean = v.between(6f, 9f, salt = 4)
        // Cubed, so he rests upright for a while between the two leans.
        val s = wave(t, 6.4f)
        val late = wave(t - 0.35f, 6.4f)
        // The eyes crawl along the cover in opposite directions; the shift starts them apart.
        val crawl = 0.7f * wave(t + 0.6f, 2.3f)
        val idle = moIdle(t, energy = 0.7f)
        val figure = MoBodies.of(body)
        val leaning = first * s * s * s
        // From one page to the other, with his nose in it.
        val facing = 12f * leaning
        // Held wide, so the book is big enough for the picture on it to be read at a glance.
        val hold = MoArm(Offset(-12f, BOOK_Y - figure.shoulderY), bend = 0.3f, hold = MoHold.Pinched)
        return idle.copy(
            leftEye = MoEye(gaze = Offset(-crawl, 0.9f), iris = 0.66f),
            rightEye = MoEye(gaze = Offset(crawl, 0.9f), iris = 0.66f),
            brows = MoBrows(MoBrowKind.Raised, skew = 7f),
            mouth = MoMouth.TongueOut,
            leftArm = hold.stayingPut(figure, -1f, facing),
            rightArm = hold.stayingPut(figure, 1f, facing),
            armsInFront = true,
            facing = facing,
            nod = if (body == MoBodyKind.Tall) 9f else 2f,
            tilt = lean * leaning,
            sway = idle.sway - first * 5f * late * late * late,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (cover, coverDark) = v.of(covers, salt = 1)
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, 12f)
        // A little narrower than his grip, so that he has it by its outer edges.
        val panel = (abs(rig.rightHand.x - rig.leftHand.x) - 10f - 6f) / 2f
        for (half in listOf(-1f, 1f)) {
            chunk(c + Offset(half * (panel / 2f + 3f), 0f), panel, 48f, cover, coverDark, corner = 6f, drop = 4f)
        }
        block(c, 8f, 50f, coverDark, corner = 3f)
        block(c + Offset(0f, -24f), panel * 2f - 4f, 4f, MoPropCream, corner = 2f)

        // One of his own kind on the cover, with his short legs and big feet: feet in the air say
        // upside down at a size where a face is three dots. Long thin limbs make him a skull and crossbones.
        val picture = c + Offset(panel / 2f + 3f, 0f)
        withTransform({ rotate(180f, picture) }) {
            block(picture, panel - 8f, 40f, v.of(listOf(MoPropSky, MoPropMint, MoPropCream), salt = 2), corner = 4f)
            for (s in listOf(-1f, 1f)) {
                limb(picture + Offset(s * 4.5f, 6f), picture + Offset(s * 5f, 14f), MoFlameOuter, 5f)
                oval(picture + Offset(s * 7f, 15.5f), 5.5f, 3.4f, MoFlameOuter)
                limb(picture + Offset(s * 7f, 2f), picture + Offset(s * 17f, -1f), MoFlameOuter, 5f)
            }
            littleFlame(picture + Offset(0f, 9.5f), 28f, MoFlameOuter, MoFlameBelly)
        }
        grip(rig, -1f)
        grip(rig, 1f)
    }
}

/** A task with the book motif is open: he looks far and wide for the book on his mind, which he is sitting on, until he forgets what he is looking for. */
private object SittingOnTheBook : MoAct("dumb_sitting_on_the_book", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private val covers = listOf(
        MoPropTeal to MoPropTealDark,
        MoPropPurple to MoPropPurpleDark,
        MoPropGreen to MoPropGreenDark,
        MoPropRed to MoPropRedDark,
    )
    private const val THICK = 46f

    private fun cover(v: MoVariant) = v.of(covers, salt = 1)

    private fun ribbon(v: MoVariant) = v.of(listOf(MoPropGold, MoPropPink), salt = 2)

    private fun p(t: Float) = cycle(t, 8.4f, offset = 0.12f)

    // His tip leans right, so the thought is mostly on the left.
    private fun thoughtSide(v: MoVariant) = side(v.chance(30, salt = 5))

    private fun thought(v: MoVariant) = Offset(CENTRE + if (thoughtSide(v) > 0f) 102f else -95f, 52f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val first = side(v.chance(50, salt = 4))
        val p = p(t)
        val b = MoBodies.of(body)
        val here = 1f - step(p, 0.27f) + step(p, 0.95f)
        val there = span(p, 0.32f, 0.55f)
        val shrug = span(p, 0.59f, 0.75f)
        val blank = span(p, 0.78f, 0.93f)
        val look = first * (here - there)
        val facing = 38f * look
        val shrugged = MoArm(Offset(40f, -22f), bend = 0.6f)
        // The mitten on the near side shades his eyes, as a lookout does.
        fun arm(side: Float): MoArm {
            val up = if (side == first) there else here
            val brow = b.seen(Offset(CENTRE + side * 58f, b.eyeY - 36f), half = 6f, facing).at
            val lookout = MoArm(b.reachTo(brow, side, facing), bend = 0.6f)
            // Swung up from the side, or the mitten wipes over the eye on its way.
            val raised = mix(MoArm.Down, lookout, up).let { it.copy(reach = it.reach + Offset(80f * up * (1f - up), 0f)) }
            return mix(raised, shrugged, shrug)
        }
        val gaze = Offset(look * 0.6f, -0.15f * abs(look) + 0.1f * shrug)
        fun eye(drift: Offset) = MoEye(gaze = mix(gaze, drift, blank), iris = mix(0.76f, 0.62f, blank))
        val idle = moIdle(t, energy = 0.8f)
        return idle.copy(
            leftEye = eye(DRIFT_LEFT),
            rightEye = eye(DRIFT_RIGHT),
            brows = when {
                shrug > 0.5f -> MoBrows(MoBrowKind.Raised, lift = 7f)
                blank > 0.5f -> MoBrows(MoBrowKind.Raised, skew = 7f)
                else -> MoBrows(MoBrowKind.Flat)
            },
            mouth = if (blank > 0.5f) MoMouth.TongueOut else MoMouth.Flat(10f),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            // His feet hang over the front of the book and swing.
            legs = MoLegs(MoLeg(lift = 4f * wave(t, 1.3f) - 10f), MoLeg(lift = -4f * wave(t, 1.3f) - 10f), sitting = true, turned = 0f),
            facing = facing,
            tilt = 2f * look,
            squash = idle.squash + 0.02f * shrug,
            offset = Offset(0f, -THICK),
            // Small flames that stay out of the thought beside him.
            temper = MoTempers.Calm.copy(lick = 0.7f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (face, ledge) = cover(v)
        val r = side(v.chance(50, salt = 3))
        floorShadow(CENTRE, 140f, MoPropShadow)
        block(Offset(CENTRE, FEET - THICK / 2f), 260f, THICK, ledge, corner = 7f)
        // The pages stop short of the spine, which is at the end away from the ribbon.
        val pages = Offset(CENTRE + r * 8f, FEET - THICK / 2f)
        block(pages, 244f, THICK - 14f, MoPropCream, corner = 3f)
        for (leaf in -1..1) limb(pages + Offset(-114f, leaf * 8f), pages + Offset(114f, leaf * 8f), MoPropSand, 2f)
        block(Offset(CENTRE, FEET - THICK + 4f), 260f, 11f, face, corner = 5f)
        val top = Offset(CENTRE + r * 104f, FEET - THICK + 8f)
        limb(top, top + Offset(0f, 22f), ribbon(v), 9f)
        limb(top + Offset(0f, 22f), top + Offset(-4f, 30f), ribbon(v), 5f)
        limb(top + Offset(0f, 22f), top + Offset(4f, 30f), ribbon(v), 5f)

        // The very same book, closed and upright, is all he can think of.
        val c = thought(v)
        puff(c, 48f, MoPropCream)
        puff(c + Offset(0f, 14f), 42f, MoPropCream)
        val book = c + Offset(0f, 6f)
        block(book + Offset(4f, 3f), 38f, 50f, MoPropSand, corner = 3f)
        block(book, 38f, 50f, face, corner = 4f)
        block(book + Offset(-15f, 0f), 8f, 50f, ledge, corner = 3f)
        limb(book + Offset(10f, -23f), book + Offset(10f, -4f), ribbon(v), 6f)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = thoughtSide(v)
        val from = Offset(CENTRE + s * 100f, rig.body.eyeY - 66f)
        // Drawn on him, so what lifts him onto the book comes off again to reach the thought.
        val to = thought(v) + Offset(-s * 4f, 62f + THICK - (FEET - 3f - rig.body.bottom))
        for ((along, size) in listOf(0.2f to 5f, 0.55f to 8f, 0.92f to 11f)) drawCircle(MoPropCream, size, mix(from, to, along))
    }

    override val ownsTheFloor get() = true

    // One of them would lie in the middle of the thought.
    override val sparkles get() = false
}

/** He taps a block onto the one hole of a shape sorter it will never fit, with undimmed hope. */
private object SquareBlockRoundHole : MoAct("dumb_square_block_round_hole", MoOccasion.Dumb) {
    private val boxes = listOf(MoPropBlue to MoPropBlueDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark)

    // Never red, which would be lost on his mitten.
    private val blocks = listOf(
        MoPropYellow to MoPropYellowDark,
        MoPropGreen to MoPropGreenDark,
        MoPropPink to MoPropPinkDark,
    )

    private fun boxSide(v: MoVariant) = side(v.chance(50, salt = 1))

    private fun taps(v: MoVariant) = 2 + v.pick(2, salt = 5)

    /** He stands this far from the box, so the block and the arm that holds it are clear of him. */
    private const val ASIDE = 26f

    /** Where the block is while it rests on the box, measured from his middle and the floor. */
    private const val BLOCK_OUT = 119f
    private const val BLOCK_UP = 81f

    // Started at the top of the first tap, so the still frame shows the round hole and not the block over it.
    private fun p(t: Float, v: MoVariant) = cycle(t, 4.2f, offset = 0.25f / taps(v))

    /** How far the block is above the hole: bouncing taps in the first half, a long look in the second. */
    private fun lift(t: Float, v: MoVariant): Float {
        val p = p(t, v)
        return if (p < 0.5f) 18f * abs(sin(p / 0.5f * taps(v) * PI_F)) else 30f * span(p, 0.5f, 0.9f, over = 0.1f)
    }

    /** Which block it is: a square one, a triangle or a star. */
    private fun kind(v: MoVariant) = v.pick(3, salt = 4)

    /** From the middle of the block to the nearest place he can take it by, x toward him. */
    private fun edge(v: MoVariant) = when (kind(v)) {
        0 -> Offset(22f, 3f)
        1 -> Offset(15f, 9f)
        else -> Offset(18f, -5f)
    }

    /** The middle of the block, in the world. */
    private fun block(t: Float, v: MoVariant) = Offset(CENTRE + boxSide(v) * BLOCK_OUT, FEET - BLOCK_UP - lift(t, v))

    /** How hard the block is resting on the box top, which is simply how low it is. */
    private fun contact(t: Float, v: MoVariant): Float = (1f - lift(t, v) / 4f).coerceIn(0f, 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = boxSide(v)
        val p = p(t, v)
        val lift = lift(t, v)
        val idle = moIdle(t, energy = 0.8f)
        val blank = span(p, 0.8f, 0.95f)
        val stance = idle.copy(
            facing = side * mix(35f, 12f, blank),
            nod = (if (body == MoBodyKind.Tall) 15f else 4f) * (1f - blank),
            legs = MoLegs(turned = side * 0.3f),
            squash = idle.squash - 0.012f * contact(t, v),
            offset = Offset(-side * ASIDE, 0f),
        )
        // By the edge toward him, so that all of its corners show.
        val edge = edge(v)
        val byItsEdge = block(t, v) + Offset(-side * edge.x, edge.y)
        val tapping = MoArm(stance.reachTo(byItsEdge, side, MoBodies.of(body)), bend = 0.35f, hold = MoHold.Pinched)
        val onBlock = Offset(side * 0.6f, 0.75f - lift / 18f * 0.25f)
        fun gaze(drift: Offset): Offset {
            var g = onBlock
            g = mix(g, Offset(side * 0.6f, 0.1f), step(p, 0.5f, over = 0.08f))
            g = mix(g, Offset(side * 0.6f, 0.85f), step(p, 0.68f))
            g = mix(g, drift, step(p, 0.8f))
            return mix(g, onBlock, step(p, 0.94f, over = 0.05f))
        }
        return stance.copy(
            leftEye = MoEye(gaze = gaze(DRIFT_LEFT), iris = mix(0.66f, 0.6f, blank)),
            rightEye = MoEye(gaze = gaze(DRIFT_RIGHT), iris = mix(0.66f, 0.6f, blank)),
            brows = MoBrows(MoBrowKind.Raised, skew = 6f),
            mouth = MoMouth.TongueOut,
            leftArm = if (side < 0f) tapping else MoArm.Hip,
            rightArm = if (side > 0f) tapping else MoArm.Hip,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = boxSide(v)
        val (box, boxDark) = v.of(boxes, salt = 2)
        val b = Offset(CENTRE + side * 121f, FEET - 31.5f)
        floorShadow(b.x, 39f, MoPropShadow)
        chunk(b, 74f, 58f, box, boxDark, corner = 10f)
        // Narrower than the block, so it plainly cannot go in.
        oval(Offset(b.x, FEET - 59f), 19f, 6f, MoPropInk)
        // The front holes are no help either: neither is the shape he holds. They sit on a slant,
        // because two holes side by side over the rim would make the box a face.
        drawCircle(MoPropInk, 9f, b + Offset(-15f, -3f))
        val o = b + Offset(14f, 13f)
        if (kind(v) == 1) {
            block(o, 18f, 18f, MoPropInk, corner = 3f)
        } else {
            shape(MoPropInk, o.x - 9f to o.y + 7f, o.x + 9f to o.y + 7f, o.x to o.y - 8f)
        }
        val contact = contact(t, v)
        for (end in listOf(-1f, 1f)) {
            val from = Offset(b.x + end * 30f, FEET - 68f)
            limb(from, from + Offset(end * 6f, -6f), MoPropWhite.copy(alpha = contact), 4f)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (colour, dark) = v.of(blocks, salt = 3)
        // The flat undersides rest on the box top at lift 0; the star rests on its two lower points.
        val c = pose(t, v, rig.body.kind).fromWorld(block(t, v), rig.body)
        when (kind(v)) {
            0 -> chunk(c, 42f, 38f, colour, dark, corner = 5f, drop = 4f)
            1 -> for ((tone, down) in listOf(dark to 4f, colour to 0f)) {
                shape(tone, c.x - 21f to c.y + 19f + down, c.x + 21f to c.y + 19f + down, c.x to c.y - 20f + down)
            }
            else -> for ((tone, down) in listOf(MoPropGoldDark to 4f, MoPropGold to 0f)) {
                withTransform({ translate(c.x, c.y + down) }) {
                    shape(tone, 0f to -22f, 7f to -10f, 21f to -8f, 12f to 3f, 15f to 17f,
                        0f to 11f, -15f to 17f, -12f to 3f, -21f to -8f, -7f to -10f)
                }
            }
        }
        grip(rig, boxSide(v))
    }

    override val ownsTheFloor get() = true
}

/** He is very proud of a tower built smallest block first, keeps having to catch it, and beams at us again as if nothing had been. */
private object BiggestBlockOnTop : MoAct("dumb_biggest_block_on_top", MoOccasion.Dumb) {
    private val colours = listOf(
        MoPropRed to MoPropRedDark,
        MoPropYellow to MoPropYellowDark,
        MoPropBlue to MoPropBlueDark,
        MoPropGreen to MoPropGreenDark,
    )

    private fun towerSide(v: MoVariant) = side(v.chance(50, salt = 1))

    private fun sizes(v: MoVariant) = if (v.chance(35, salt = 2)) listOf(24f, 34f, 44f, 54f) else listOf(30f, 42f, 54f)

    private fun p(t: Float) = cycle(t, 5f, offset = 0.12f)

    // As far apart as the picture allows, so the whole tower stands clear of him.
    private const val TOWER = 132f
    private const val ASIDE = 26f

    /** How far the top block has drifted toward him. It is 0 at both ends of the cycle. */
    private fun lean(t: Float, v: MoVariant): Float {
        val p = p(t)
        val grow = ease(p / 0.55f)
        val wobbling = v.between(11f, 15f, salt = 4) * grow * (1f + 0.25f * wave(t, 0.7f))
        return wobbling * (1f - step(p, 0.62f, over = 0.18f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = towerSide(v)
        val p = p(t)
        val sizes = sizes(v)
        val topBlock = Offset(CENTRE + side * (TOWER - lean(t, v)), FEET - 2f - sizes.sum() + sizes.last() / 2f)
        val alarm = span(p, 0.4f, 0.78f)
        val alarmed = alarm > 0.5f
        val idle = moIdle(t)
        val farFoot = MoLeg(roll = -24f * alarm)
        val stance = idle.copy(
            // He leans back to admire it, then goes over on one leg to save it.
            legs = (if (side < 0f) MoLegs(right = farFoot) else MoLegs(left = farFoot)).copy(turned = side * 0.3f),
            hips = Offset(side * 8f * alarm, 0f),
            facing = side * 40f * alarm,
            nod = 5f * alarm,
            tilt = side * mix(-2f, 4f, alarm),
            // A proud little bounce while all is well.
            squash = idle.squash + 0.018f * pulse(t, 0.62f) * (1f - alarm),
            offset = Offset(-side * ASIDE, 0f),
        )
        // The mitten lands flat on the top block and rides it back as the tower straightens.
        val steady = MoArm(stance.reachTo(topBlock, side, MoBodies.of(body)), bend = 0.3f)
        val reach = step(p, 0.55f, over = 0.07f) * (1f - step(p, 0.85f, over = 0.15f))
        val towerArm = mix(MoArm.Down, steady, reach)
        val eye = if (alarmed) MoEye(iris = 0.5f, gaze = Offset(side * 0.6f, 0.3f)) else MoEye(shape = MoEyeShape.Happy)
        return stance.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (alarmed) MoBrows(MoBrowKind.Raised, lift = 6f) else MoBrows(),
            mouth = if (alarmed) MoMouth.Oh(8f) else MoMouth.Beam,
            leftArm = if (side < 0f) towerArm else MoArm.Hip,
            rightArm = if (side > 0f) towerArm else MoArm.Hip,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = towerSide(v)
        val sizes = sizes(v)
        val turn = v.pick(4, salt = 3)
        val lean = lean(t, v)
        val x = CENTRE + side * TOWER
        floorShadow(x, 26f, MoPropShadow)
        var floor = FEET - 2f
        sizes.forEachIndexed { index, size ->
            val height = index / (sizes.size - 1f)
            val (colour, dark) = colours[(index + turn) % colours.size]
            val centre = Offset(x - side * lean * height * height, floor - size / 2f)
            withTransform({ rotate(-side * lean * 0.4f * height, centre) }) {
                chunk(centre, size, size, colour, dark, corner = 6f, drop = 4f)
            }
            floor -= size
        }
    }

    override val ownsTheFloor get() = true
}

/** He has noticed the tip of his own flame and tries to net it like a butterfly. It ducks every time, and he cannot think how. */
private object ChasingHisTip : MoAct("dumb_chasing_his_tip", MoOccasion.Dumb) {
    private const val SWIPE = 1.7f
    private const val FREEZE = 1.7f

    // Far enough that the tip plainly gets away from the net, even at the size of a thumbnail. The low
    // body's tip curls over to the right: that way it is a long flat smear if it goes as far.
    private fun duck(body: MoBodyKind) = if (body == MoBodyKind.Tall) Offset(50f, 38f) else Offset(30f, 20f)

    /**
     * How far the net has come over his tip, how far the tip has ducked away from it and his free
     * mitten shot up after it, and how far he is into the shrug at the end, each from 0 to 1.
     */
    private class Moment(val net: Float, val duck: Float, val grab: Float, val flick: Float, val shrug: Float, val taunt: Float)

    private fun netSide(v: MoVariant) = side(v.chance(50, salt = 1))

    private fun moment(t: Float, v: MoVariant): Moment {
        val n = 2 + v.pick(2, salt = 2)
        val period = n * SWIPE + FREEZE
        // Into the first swipe, so the still frame has the net coming down and the tip already gone.
        val s = cycle(t, period, offset = 0.36f * SWIPE / period) * period
        if (s >= n * SWIPE) {
            val still = s - n * SWIPE
            val shrug = span(still, 0f, FREEZE - 0.22f, over = 0.22f)
            return Moment(0f, 0f, 0f, 0f, shrug, if (still in 0.6f..1.2f) sin((still - 0.6f) / 0.6f * 4f * PI_F) else 0f)
        }
        val u = (s / SWIPE).mod(1f)
        val net = ease((u - 0.14f) / 0.28f) * (1f - ease((u - 0.62f) / 0.3f))
        // The tip is off before the net is there, and only pokes up again once it has gone.
        val duck = ease((u - 0.18f) / 0.16f) * (1f - ease((u - 0.74f) / 0.2f))
        val grab = ease((u - 0.2f) / 0.2f) * (1f - ease((u - 0.66f) / 0.26f))
        return Moment(net, duck, grab, span(u, 0.22f, 0.6f, over = 0.1f), 0f, 0f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val m = moment(t, v)
        val side = netSide(v)
        val idle = moIdle(t, energy = 0.6f)
        val gaze = Offset(-side * 0.6f * m.duck, -1f) * (1f - m.shrug)
        val duck = duck(body)
        // At the ready for as long as he is after it, so that throwing it up at the end is giving up.
        val ready = MoArm(Offset(20f, -30f), bend = 0.5f)
        val thrown = MoArm(Offset(38f, -34f), bend = 0.5f)
        val free = mix(mix(ready, MoArm.Up, m.grab), thrown, m.shrug)
        return idle.copy(
            leftEye = MoEye(gaze = gaze + Offset(0.2f, 0f), iris = 0.6f),
            rightEye = MoEye(gaze = gaze - Offset(0.2f, 0f), iris = 0.6f),
            brows = MoBrows(MoBrowKind.Raised, lift = 4f + 4f * m.shrug),
            mouth = if (m.shrug < 0.5f) MoMouth.TongueOut else MoMouth.Flat(8f),
            leftArm = if (side < 0f) MoArm.Up else free,
            rightArm = if (side > 0f) MoArm.Up else free,
            // Small flames that stay low, or one of them would be drawn out further than the tip he is after.
            // The low body's hook points right and does not lean left, so that way the tip throws itself over.
            temper = MoTempers.Calm.copy(lick = 0.5f)
                .flopped(if (body == MoBodyKind.Low && side > 0f) 0.45f * m.duck else 0f, side = -side),
            sway = -side * duck.x * m.duck + 5f * m.taunt + wave(t, 0.83f) * 1.2f,
            // It ducks as well as leans, which is what makes it dodging.
            flare = -duck.y * m.duck,
            // Every swipe has him up on his toes after it.
            legs = onHisToes(m.net),
            hips = Offset(0f, -8f * m.net),
            facing = -side * 8f * (1f - m.shrug),
            nod = -24f * (1f - m.shrug),
            tilt = -side * 2f * m.net,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = netSide(v)
        // The flick of the tip as it gets away, on the side the net does not cover.
        val flick = moment(t, v).flick
        val swish = MoPropWhite.copy(alpha = 0.85f * flick)
        // The tall body's tip is a clean point only to the right. Leaning left it is a broad shoulder,
        // and the low body's curls over, so there the marks stand further out and up to be clear of him.
        val pointed = side < 0f && rig.body.kind == MoBodyKind.Tall
        val tip = if (pointed) rig.tip else rig.tip - Offset(side * 20f, 10f)
        curve(tip + Offset(-side * 20f, -12f), tip + Offset(-side * 36f, 6f), tip + Offset(-side * 24f, 28f), swish, 5.5f)
        curve(tip + Offset(-side * 36f, -2f), tip + Offset(-side * 46f, 10f), tip + Offset(-side * 38f, 24f), swish, 4.5f)

        val hand = if (side < 0f) rig.leftHand else rig.rightHand
        // The net is as long as his tip is far, wherever his body keeps it.
        val home = Offset(128f, rig.body.top + 14f) - hand
        val over = atan2(home.x, -home.y) * 180f / PI_F
        val raised = -side * 6f
        val hoop = hand - Offset(0f, home.getDistance())
        withTransform({ rotate(mix(raised, over, moment(t, v).net), hand) }) {
            limb(hand + Offset(0f, 26f), hoop + Offset(0f, 26f), MoPropWood, 7f)
            net(hoop, side, v.of(listOf(MoPropTeal, MoPropPurple, MoPropPink), salt = 3))
        }
        grip(rig, side)
    }

    /** A butterfly net, its mouth toward the tip he is after and its bag trailing out to [side]. */
    private fun DrawScope.net(hoop: Offset, side: Float, rim: Color) {
        val bag = Path().apply {
            moveTo(hoop.x, hoop.y - 26f)
            cubicTo(hoop.x + side * 30f, hoop.y - 24f, hoop.x + side * 46f, hoop.y - 6f, hoop.x + side * 46f, hoop.y + 8f)
            cubicTo(hoop.x + side * 40f, hoop.y + 24f, hoop.x + side * 20f, hoop.y + 26f, hoop.x, hoop.y + 26f)
            close()
        }
        drawPath(bag, MoPropCream.copy(alpha = 0.35f))
        clipPath(bag) {
            for (thread in 0..5) {
                val from = hoop + Offset(side * (thread * 13f - 26f), -30f)
                limb(from, from + Offset(side * 40f, 60f), MoPropCream, 2f)
                limb(from + Offset(side * 40f, 0f), from + Offset(0f, 60f), MoPropCream, 2f)
            }
        }
        drawPath(bag, MoPropCream, style = Stroke(width = 3f))
        drawOval(rim, hoop - Offset(8f, 27f), Size(16f, 54f), style = Stroke(width = 6f))
    }

    // The net sweeps through them, and would seem to be after the sparkles.
    override val sparkles get() = false
}

/** Too warm, he fans himself with a book, and is startled every time his flame shoots up. */
private object FanningTheFlame : MoAct("dumb_fanning_the_flame", MoOccasion.Dumb, intensity = MoIntensity.Strong) {
    private val covers = listOf(
        MoPropTeal to MoPropTealDark,
        MoPropRed to MoPropRedDark,
        MoPropPurple to MoPropPurpleDark,
        MoPropBlue to MoPropBlueDark,
    )

    private fun fanSide(v: MoVariant) = side(v.chance(50, salt = 2))

    private fun flaps(v: MoVariant) = 2 + v.pick(3, salt = 3)

    // The start is shifted by a part of one waft, so the still frame has the book swung and the flame up.
    private fun p(t: Float, v: MoVariant) = cycle(t, 3.6f, offset = 0.2f / flaps(v))

    /** The book's swing, from -1 to 1, positive toward him. It fans in the first half of the cycle and hangs still in the second. */
    private fun fan(t: Float, v: MoVariant): Float {
        val p = p(t, v)
        return if (p < 0.5f) sin(p / 0.5f * flaps(v) * 2f * PI_F) else 0f
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = fanSide(v)
        val p = p(t, v)
        val f = fan(t, v)
        val maxFlare = v.between(40f, 58f, salt = 4)
        // Each waft lifts the flame a moment late, and the last one lifts it highest and lets it sink slowly.
        val wafted = if (p < 0.535f) 0.7f * max(0f, sin((p - 0.035f) / 0.5f * flaps(v) * 2f * PI_F)) else 0f
        val last = step(p, 0.47f, over = 0.06f) * (1f - step(p, 0.58f, over = 0.22f))
        val startle = span(p, 0.5f, 0.8f)
        val blank = span(p, 0.8f, 0.96f)
        // Eyes shut in relief while he fans, which is why he never sees who does it.
        val cooling = startle < 0.5f && blank < 0.5f
        fun eye(drift: Offset): MoEye {
            var gaze = Offset(side * 0.5f, 0.2f)
            gaze = mix(gaze, Offset(0.3f, -1f), startle)
            gaze = mix(gaze, drift, blank)
            return MoEye(
                shape = if (cooling) MoEyeShape.Shut else MoEyeShape.Round,
                gaze = gaze,
                iris = mix(mix(0.76f, 0.5f, startle), 0.62f, blank),
            )
        }
        // Far enough out that the mitten shows under the book, instead of the book hanging in the air.
        val fanning = MoArm(Offset(30f + 8f * f, -16f), bend = 0.6f)
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            leftEye = eye(DRIFT_LEFT),
            rightEye = eye(DRIFT_RIGHT),
            brows = if (startle > 0.5f) MoBrows(MoBrowKind.Raised, lift = 7f) else MoBrows(),
            mouth = when {
                startle > 0.5f -> MoMouth.Oh(8f)
                blank > 0.5f -> MoMouth.TongueOut
                // Panting, which is what says hot rather than asleep.
                else -> MoMouth.Grin(open = 0.55f)
            },
            leftArm = if (side < 0f) fanning else MoArm.Down,
            rightArm = if (side > 0f) fanning else MoArm.Down,
            flare = maxFlare * max(wafted, last),
            // The last one shoots up so high that it takes him along onto his toes.
            legs = onHisToes(last),
            hips = Offset(0f, -8f * last),
            nod = -20f * startle,
            squash = idle.squash + 0.03f * last,
            tilt = -side * 2f * (1f - step(p, 0.5f)) * step(p, 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = fanSide(v)
        val (cover, coverDark) = v.of(covers, salt = 1)
        val f = fan(t, v)
        val hand = if (side < 0f) rig.leftHand else rig.rightHand
        // A wide swing, mostly toward him: held nearly still beside his head it would be a telephone.
        withTransform({ rotate(-side * (7f + 17f * f), hand) }) {
            // The pages show along the outer and the lower edge, which is what makes it a book.
            block(hand + Offset(side * 4f, -32f), 50f, 62f, MoPropCream, corner = 3f)
            chunk(hand + Offset(side * 1f, -38f), 46f, 62f, cover, coverDark, corner = 5f, drop = 4f)
            block(hand + Offset(-side * 18f, -40f), 8f, 62f, coverDark, corner = 3f)
            block(hand + Offset(side * 5f, -50f), 22f, 12f, MoPropGold, corner = 3f)
        }
        grip(rig, side)
        // The air he sends his own way, which is the whole problem: gusts over his eyes, between him
        // and the book, and under them.
        val air = MoPropWhite.copy(alpha = max(0f, f))
        for ((out, up, length) in listOf(Triple(32f, 74f, 52f), Triple(36f, 40f, 20f), Triple(30f, 6f, 34f))) {
            val from = hand + Offset(-side * out, -up)
            curve(from, from + Offset(-side * length * 0.45f, -9f), from + Offset(-side * length, 3f), air, 6.5f)
        }

        // He is warm, as flames are: a bead of sweat rolls down the far temple while he fans. It grows
        // and shrinks instead of fading, because half see-through on his orange it is grey.
        val p = p(t, v)
        val warm = step(p, 0f) * (1f - step(p, 0.46f))
        val bead = cycle(t, 1.8f, offset = 0.4f)
        val size = 11f * warm * min(1f, 2f * sin(bead * PI_F))
        val temple = (if (side < 0f) rig.rightEye else rig.leftEye) + Offset(-side * 38f, -50f + 34f * bead)
        if (size > 1f) drop(temple, size, MoPropWater)
    }

    override val sparkles get() = false
}

internal val dumbActs1: List<MoAct> = listOf(
    BookWrongWayUp,
    SittingOnTheBook,
    SquareBlockRoundHole,
    BiggestBlockOnTop,
    ChasingHisTip,
    FanningTheFlame,
)
