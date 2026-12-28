package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.ABOVE_THE_PICTURE
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.toWorld
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/* More of the days Care has been let slide: he smells, he knows it, and he tries to cover it up. */

/** A point along a quadratic curve, for a prop that has to travel an arc rather than a straight line. */
private fun bend(from: Offset, control: Offset, to: Offset, at: Float): Offset {
    val back = 1f - at
    return from * (back * back) + control * (2f * back * at) + to * (at * at)
}

/** He sprays pink perfume into the air beside him with his eyes shut in hope, then peeks and sees it all turn green. */
private object PerfumeInstead : MoAct("stinky_perfume_instead", MoOccasion.Stinky, setOf(MoBodyKind.Tall)) {
    private const val PERIOD = 5.2f

    // The loop starts a third of the way in, so the first frame already has clouds strung up beside him.
    private const val START = 0.35f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    private fun clouds(v: MoVariant) = v.pick(2, salt = 3) + 3

    /** Where cloud [index] is in its life: they are spread evenly, so there is always one of each colour. */
    private fun life(t: Float, index: Int, total: Int): Float = cycle(t, PERIOD, offset = START - index.toFloat() / total)

    /** One squeeze of the bulb for every cloud, so nothing in the air is without a cause. */
    private fun squeeze(t: Float, v: MoVariant): Float {
        val total = clouds(v)
        return (0 until total).maxOf { twitch(t, PERIOD, beat = 0.45f, offset = START - it.toFloat() / total) }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val h = side(v)
        val p = cycle(t, PERIOD, offset = START)
        val peek = ease((p - 0.55f) / 0.07f) * (1f - ease((p - 0.9f) / 0.06f))
        val sag = ease((p - 0.64f) / 0.07f) * (1f - ease((p - 0.9f) / 0.06f))
        val shut = MoEye(shape = MoEyeShape.Shut)
        val peeking = if (peek < 0.05f) shut else MoEye(
            open = peek,
            gaze = Offset(0.9f * h, -0.8f),
            iris = 0.76f - 0.16f * sag,
            lid = -0.3f * sag,
        )
        // The near one, which he turns towards us.
        val leftPeeks = h > 0f
        // Far enough out that the bottle stands clear of his own silhouette.
        val facing = h * 26f * peek
        val holding = MoArm(Offset(30f, -18f - 4f * squeeze(t, v)), bend = 0.1f).stayingPut(MoBodies.of(body), h, facing)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = if (leftPeeks) peeking else shut,
            rightEye = if (leftPeeks) shut else peeking,
            brows = MoBrows(if (sag > 0.5f) MoBrowKind.Worried else MoBrowKind.Raised, lift = 3f * (1f - sag)),
            mouth = if (sag > 0.5f) MoMouth.Flat(9f) else MoMouth.Smile(width = 12f, depth = 8f * (1f - 2f * sag)),
            leftArm = if (h < 0f) holding else MoArm.Hip,
            rightArm = if (h < 0f) MoArm.Hip else holding,
            facing = facing,
            nod = -12f,
            tilt = -h * 2f * (1f - sag),
            offset = Offset(-h * 18f, 0f),
            squash = idle.squash + 0.015f - 0.03f * sag,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val h = side(v)
        val hand = if (h < 0f) rig.leftHand else rig.rightHand
        val flask = hand + Offset(h * 3f, -25f)
        val nozzle = flask + Offset(-h * 5f, -39f)

        stinkWhiff(Offset(CENTRE - h * 108f, rig.body.shoulderY - 50f), t, rise = cycle(t, PERIOD / 2f, offset = 0.2f), climb = 100f)

        // What he has sprayed is in the still world, and he slumps beside it without taking it along.
        val pose = pose(t, v, rig.body.kind)
        val start = pose.toWorld(nozzle, rig.body)
        val end = Offset(CENTRE + h * 100f, rig.body.top + 34f)
        val bow = Offset(start.x + h * 6f, (start.y + end.y) / 2f)
        val total = clouds(v)
        for (index in 0 until total) {
            val along = life(t, index, total)
            val drifting = Offset(sin(along * 7f + index) * 3f, 0f)
            val at = pose.fromWorld(bend(start, bow, end, along) + drifting, rig.body)
            val size = (5f + 16f * ease(along / 0.7f)) * (1f - ease((along - 0.9f) / 0.1f))
            // Pink going in, green coming out: the story reads by colour alone, bottom to top. The
            // green opens up while the pink closes, because every mixture of the two is a brown smudge.
            stinkCloud(at, size * ease((along - 0.46f) / 0.14f), t)
            stinkCloud(at, size * (1f - ease((along - 0.50f) / 0.14f)), t, colour = MoPropPink)
        }

        val press = squeeze(t, v)
        mist(nozzle, h, press)
        atomiser(flask, h, press, v)
        grip(rig, h)
    }

    /** The spray at the nozzle while the bulb is pressed: fine drops in a fan, straight up and a little out. */
    private fun DrawScope.mist(nozzle: Offset, h: Float, press: Float) {
        for (row in 1..2) {
            for (drop in -1..1) {
                val angle = drop * 0.5f + h * 0.15f
                drawCircle(MoPropPink, 2.6f * press, nozzle + Offset(sin(angle), -cos(angle)) * (9f * row * (0.6f + 0.4f * press)))
            }
        }
    }

    /** A scent bottle with a rubber bulb: a round flask half full of perfume, a gold collar, and the bulb on its tube. */
    private fun DrawScope.atomiser(flask: Offset, h: Float, press: Float, v: MoVariant) {
        val (glass, glassLedge) = v.of(
            listOf(MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark),
            salt = 1,
        )
        val bulb = if (v.chance(50, salt = 5)) MoPropPink to MoPropPinkDark else MoPropGold to MoPropGoldDark
        val neck = flask + Offset(0f, -26f)
        val bulbAt = flask + Offset(h * 27f, -14f)
        curve(neck, neck + Offset(h * 24f, -10f), bulbAt, MoPropGoldDark, 4f)
        oval(bulbAt + Offset(0f, 2.5f), 10f * (1f - 0.3f * press), 12f, bulb.second)
        oval(bulbAt, 10f * (1f - 0.3f * press), 12f, bulb.first)
        chunk(flask, width = 46f, height = 42f, colour = glass, ledge = glassLedge, corner = 19f)
        curve(flask + Offset(-14f, 4f), flask + Offset(-15f, -9f), flask + Offset(-5f, -16f), MoPropWhite.copy(alpha = 0.7f), 4.5f)
        limb(neck, neck + Offset(-h * 5f, -11f), MoPropGold, 7f)
        block(neck + Offset(0f, 1f), 20f, 9f, MoPropGold, corner = 3f)
    }

    override val sparkles get() = false
}

/** Little scented trees dangle beside him; he looks up at one hopefully, then at his own shoulder, and droops. */
private object ScentedTrees : MoAct("stinky_scented_trees", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val ROUND = 7f

    private val colours = listOf(
        MoPropTeal to MoPropTealDark,
        MoPropPink to MoPropPinkDark,
        MoPropYellow to MoPropYellowDark,
        MoPropBlue to MoPropBlueDark,
    )

    /** The side he looks up at, which is also where a third tree hangs. */
    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val g = side(v)
        val p = cycle(t, ROUND, offset = 0.05f)
        val away = ease((p - 0.45f) / 0.1f) * (1f - ease((p - 0.92f) / 0.08f))
        val droop = ease((p - 0.55f) / 0.07f) * (1f - ease((p - 0.88f) / 0.06f))
        val gaze = Offset(0.5f * g, -0.9f) * (1f - away) + Offset(-0.7f * g, 0.5f) * away
        val idle = moIdle(t, energy = 0.7f)
        return idle.copy(
            leftEye = MoEye(gaze = gaze, lidDrop = 0.35f * droop, lid = -0.2f * droop),
            rightEye = MoEye(gaze = gaze, lidDrop = 0.35f * droop, lid = -0.2f * droop),
            brows = MoBrows(if (droop > 0.5f) MoBrowKind.Worried else MoBrowKind.Raised, lift = 3f * (1f - droop)),
            mouth = if (droop > 0.5f) MoMouth.Flat(10f) else MoMouth.Smile(width = 12f, depth = 8f * (1f - 2f * droop)),
            facing = g * mix(20f, -20f, away),
            nod = mix(-20f, 6f, away),
            tilt = g * (2.5f - 4f * away),
            squash = idle.squash - 0.015f * droop,
            // His small flames stay low, or they grow over the trees and hang beside them as if they were on a thread too.
            temper = MoTempers.Tame,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val g = side(v)
        // Never fewer than two, so there is always one on each side of him.
        for (index in 0..1 + v.pick(2, salt = 1)) {
            // The first hangs far out on his side, the second far out on the other, the third short and close to his tip.
            val near = index == 2
            val anchor = Offset(CENTRE + (if (index == 1) -g else g) * (if (near) 58f else 108f), ABOVE_THE_PICTURE)
            // The near one ends above where the far ones begin, so two swinging trees never tangle.
            val topY = if (near) v.between(16f, 30f, salt = 6 + index) else v.between(66f, 90f, salt = 6 + index)
            val top = Offset(anchor.x, topY)
            val swing = 6f * (topY + 32f) / (topY + 32f - anchor.y) * wave(t + v.between(0f, 3f, salt = 9 + index), 3.1f + 0.6f * index)
            // A card turning on its thread. Overdriving the cosine keeps it flat and readable most of
            // the time and flicks it quickly through the edge, where its darker back comes round.
            val turn = (1.6f * cos(t * 0.62f + index * 1.9f)).coerceIn(-1f, 1f)
            val (front, back) = v.of(colours, salt = 3 + index)
            withTransform({ rotate(swing, anchor) }) {
                threadFromAbove(top, MoPropGrey, 2f)
                withTransform({ scale(0.1f + 0.9f * abs(turn), 1f, anchor) }) {
                    tree(top, if (near) 0.8f else 1f, if (turn < 0f) back else front)
                }
            }
        }
    }

    private fun DrawScope.tree(top: Offset, size: Float, colour: Color) {
        // Cut from one card, trunk and all: with a brown trunk it is a Christmas tree.
        block(top + Offset(0f, 62f * size), 22f * size, 16f * size, colour, corner = 2f)
        listOf(16f, 23f, 30f).forEachIndexed { tier, half ->
            val y = top.y + tier * 16f * size
            shape(colour, top.x to y, top.x + half * size to y + 24f * size, top.x - half * size to y + 24f * size)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val g = side(v)
        // Off his own shoulder and all the way up to the tree on that side. Half of his round, so one
        // is always just leaving him at the moment he looks down there and finds out.
        for (index in 0..1) {
            stinkWhiff(
                Offset(CENTRE - g * 116f, rig.body.shoulderY - 30f),
                t,
                rise = cycle(t, ROUND / 2f, offset = 0.2f + index * 0.5f),
                climb = 140f,
            )
        }
    }

    override val sparkles get() = false
}

internal val stinkyActs3: List<MoAct> = listOf(
    PerfumeInstead,
    ScentedTrees,
)
