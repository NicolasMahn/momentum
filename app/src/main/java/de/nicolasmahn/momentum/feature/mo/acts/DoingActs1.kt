package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoSaveAct
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave

private class BrushTeeth(id: String, private val showSmile: Boolean) : MoAct(id, MoOccasion.Doing, saveAct = MoSaveAct.Brushing) {
    private fun lowered(t: Float) = if (showSmile) ease((pulse(t, 4.8f) - 0.62f) / 0.36f) else 0f
    private fun side(v: MoVariant) = if (v.chance(50)) -1f else 1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val frame = MoBodies.of(body)
        val rest = lowered(t)
        val stroke = 7f * wave(t, if (showSmile) 0.54f else 0.42f) * (1f - rest)
        val height = if (showSmile) 23f * rest else 2.5f * wave(t + 0.105f, 0.42f)
        val grip = MoArm(
            Offset(50f - frame.shoulderHalf + stroke + 31f * rest, frame.mouth.y - frame.shoulderY + 13f + height),
            bend = 0.55f, inFront = true,
        )
        val s = side(v)
        return moIdle(t, 0.8f).copy(
            mouth = MoMouth.Beam,
            leftArm = if (s < 0f) grip else MoArm.Down,
            rightArm = if (s > 0f) grip else MoArm.Down,
            tilt = s * (1.4f - 3f * rest),
        ).eyes(MoEye(gaze = Offset(s * 0.24f * (1f - rest), 0.45f * (1f - rest))))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        toothbrush(if (s < 0f) rig.leftHand else rig.rightHand, s, v, salt = 2, angle = -32f * lowered(t))
        grip(rig, s)
    }
}

private object FollowTheLine : MoAct("doing_reading_follow_the_line", MoOccasion.Doing, saveAct = MoSaveAct.Reading) {
    override val forASession get() = true

    private const val LINE = 3.6f

    /** After so many lines he looks up at us, pleased with what he has just read. */
    private const val LINES = 3
    private const val LOOKS_UP = 2 * LINE - 0.6f

    /** Where the middle of the book is: under his smile, which comes down as he bends over it. */
    private const val BOOK_Y = 385f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val sweep = cycle(t, LINE)
        val along = -1f + 2f * (ease(sweep / 0.85f) - ease((sweep - 0.85f) / 0.15f))
        val into = cycle(t, LINES * LINE) * LINES * LINE - LOOKS_UP
        val up = ease(into / 0.3f) - ease((into - 1.1f) / 0.4f)
        val frame = MoBodies.of(body)
        val facing = 8f * along * (1f - up)
        fun arm(side: Float) = MoArm(frame.reachTo(Offset(CENTRE + side * 52f, BOOK_Y - 7f), side, facing), bend = 0.6f, inFront = true)
        return moIdle(t, 0.45f).copy(
            leftArm = arm(-1f),
            rightArm = arm(1f),
            mouth = MoMouth.Smile(width = mix(10f, 14f, up), depth = mix(7f, 11f, up)),
            tilt = 1.1f * wave(t, 7.2f),
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 6f else 14f) * (1f - up),
        ).eyes(MoEye(gaze = mix(Offset(0.5f * along, 1.15f), Offset.Zero, up)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val spine = Offset(CENTRE, rig.leftHand.y + 7f)
        val cover = v.of(BookCovers)
        withTransform({ translate(spine.x, spine.y) }) {
            for (s in listOf(-1f, 1f)) {
                withTransform({ scale(s, 1f, Offset.Zero) }) {
                    shape(cover, 0f to -22f, 55f to -32f, 57f to 13f, 0f to 23f)
                    shape(MoPropSand, 1f to -24f, 52f to -33f, 53f to -28f, 1f to -18f)
                    shape(MoPropCream, 1f to -24f, 48f to -35f, 51f to -33f, 1f to -21f)
                }
            }
            shape(MoPropGold, 28f to -31f, 34f to -32f, 34f to -14f, 31f to -17f, 28f to -14f)
        }
        grip(rig, -1f)
        grip(rig, 1f)
    }
}

/** He reads a picture book on a stand, catching the corner and folding the whole leaf across, and looks round at us with every new page. */
private object TurnThePage : MoAct("doing_reading_turn_the_page", MoOccasion.Doing, saveAct = MoSaveAct.Reading) {
    override val ownsTheFloor get() = true
    private val spine = Offset(CENTRE + 96f, FEET - BOOK_UP)
    private const val STAND_ASIDE = 42f

    /** How far he turns to the book, and what is left of it when he looks at us. */
    private const val AT_THE_PAGE = 32f
    private const val AT_US = 12f

    private fun phase(t: Float) = cycle(t, 4.6f, offset = 0.22f)
    private fun turn(t: Float) = ease((phase(t) - 0.12f) / 0.46f)
    private fun corner(p: Float) = Offset(BOOK_PAGE * (1f - 2f * p), -20f - 22f * 4f * p * (1f - p))

    /** Where his hand is that has the leaf by this corner: over its upper edge, with his fingers in front of it. */
    private fun atTheCorner(p: Float) = spine + corner(p) + Offset(-9f * (1f - 2f * p), -12f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val frame = MoBodies.of(body)
        val p = turn(t)
        val hand = atTheCorner(p)
        val back = ease((phase(t) - 0.64f) / 0.32f)
        val next = atTheCorner(0f)
        // Back along the upper edge of the book: up in the air a hand that holds nothing is a knob.
        val reach = hand + (next - hand) * back
        // Once the leaf has landed he looks round: have you seen this one?
        val toUs = track(phase(t), 0.54f to 0f, 0.61f to 1f, 0.78f to 1f, 0.86f to 0f)
        val pose = moIdle(t, 0.7f).copy(
            offset = Offset(-STAND_ASIDE, 0f),
            squash = 0f,
            facing = mix(AT_THE_PAGE, AT_US, toUs),
            nod = (if (body == MoBodyKind.Low) 5f else 11f) * (1f - toUs),
            legs = MoLegs(turned = 0.35f),
            leftArm = MoArm.Hip,
            brows = if (toUs > 0f) MoBrows(MoBrowKind.Raised, lift = 4f * toUs) else MoBrows(),
            mouth = if (toUs > 0.5f) MoMouth.Grin(open = 0.5f) else MoMouth.Smile(width = 15f, depth = 10f),
        ).eyes(MoEye(gaze = mix(Offset(0.6f - 0.3f * p * (1f - back), 0.6f), Offset.Zero, toUs)))
        return pose.copy(rightArm = MoArm(pose.reachTo(reach, 1f, frame), bend = 0.3f, hold = MoHold.Over))
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        bookStand(spine)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The book is drawn here so that it covers the arm he reaches over it with, but it stands on its
        // stand: when a hop takes him off the floor, his hand comes away and the book stays.
        withTransform({ translate(spine.x + STAND_ASIDE, spine.y + rig.lift) }) {
            openBook(v.of(BookCovers))
            val p = turn(t)
            val edge = corner(p)
            val arch = 4f * p * (1f - p)
            val side = 1f - 2f * p
            val page = Path().apply {
                moveTo(0f, -20f)
                quadraticTo(edge.x / 2f + 5f * arch, (edge.y - 27f) / 2f - 8f * arch, edge.x, edge.y - 7f)
                lineTo(edge.x + 3f * side, edge.y + 32f)
                quadraticTo(edge.x / 2f, (edge.y + 53f) / 2f - 5f * arch, 0f, 21f)
                close()
            }
            drawPath(page, lerp(MoPropCream, MoPropSand, arch))
            printed(edge)
        }
    }
}

internal val doingActs1: List<MoAct> = listOf(
    BrushTeeth("doing_brushing_little_circles", showSmile = false),
    BrushTeeth("doing_brushing_show_the_smile", showSmile = true),
    FollowTheLine,
    TurnThePage,
)
