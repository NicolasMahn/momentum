package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * His arms. An arm grows out of him: broad where it leaves his body, one soft bow without an elbow joint, slim at the
 * wrist, and a mitten with a thumb at its end.
 *
 * The kit draws his arms before an act draws what he holds, so the thing lies on his hand until [grip] closes the hand.
 */

/** The shoulder on his [side], which goes round his body with him when he is [facing] a side. */
internal fun shoulder(body: MoBody, side: Float, facing: Float = 0f) = Offset(CENTRE + side * body.shoulderHalf * cos(radians(facing)), body.shoulderY)

/** The middle of his palm, which is where he holds things. */
internal fun hand(body: MoBody, arm: MoArm, side: Float, facing: Float = 0f): Offset =
    shoulder(body, side, facing) + Offset(side * arm.reach.x, arm.reach.y)

/**
 * Where an arm's elbow is. It bows away from his body for a positive bend, which is what shows on
 * an arm that hangs or is raised. On an arm that runs level that bow falls along the arm itself and
 * shows nothing, so there the elbow hangs below it instead: his shoulders are as high as his mouth,
 * and a hand at his mouth with no elbow under it is a straight rod across his face.
 */
internal fun elbow(body: MoBody, arm: MoArm, side: Float, facing: Float = 0f): Offset {
    val from = shoulder(body, side, facing)
    val to = hand(body, arm, side, facing)
    val length = (to - from).getDistance()
    // From 0 for an arm that hangs or is raised to 1 for one that points straight sideways, and
    // close to 0 for everything in between, so only an arm that really runs level is changed by it.
    val level = if (length > 0f) ((to.x - from.x) / length).let { it * it * it * it } else 0f
    val hang = ELBOW_SAG + (ELBOW_HANG - ELBOW_SAG) * level
    val bow = Offset(side * arm.bend * length * 0.5f, abs(arm.bend) * length * hang)
    // An elbow close to his hand, or past it, would turn his mitten round, back to him.
    val along = if (length > 0f) (to - from) / length else Offset.Zero
    val past = (bow.x * along.x + bow.y * along.y - ELBOW_REACHES * length).coerceAtLeast(0f)
    return (from + to) / 2f + bow - along * past
}

// How far below the middle of his arm the elbow is, as a share of the arm's length at full bend:
// a slight sag on any arm, and a real hang on a level one.
private const val ELBOW_SAG = 0.12f
private const val ELBOW_HANG = 0.5f

// How far past the middle of his arm the elbow gets on the way to his hand.
private const val ELBOW_REACHES = 0.2f

/** Whether [arm] on his [side] is before him: where the act wants it, and else where his turn brings it. The far one goes behind him. */
internal fun MoPose.isInFront(arm: MoArm, side: Float): Boolean = arm.inFront ?: (armsInFront || side * sin(radians(facing)) < -A_GLANCE)

/** Turned this little to a side, both his arms stay where they are. */
private const val A_GLANCE = 0.15f

/** An arm and its mitten. Over his body, which has its colour, it needs the ledge everything solid in his world has. */
internal fun DrawScope.arm(body: MoBody, arm: MoArm, side: Float, facing: Float, light: MoLight, overHim: Boolean = false) =
    arm(ArmShape(body, arm, side, facing), light, overHim, thumb = arm.hold == MoHold.Around)

/** Drawn [from] one of his arm's spots to the end of his mitten. */
private fun DrawScope.arm(shape: ArmShape, light: MoLight, ledge: Boolean, thumb: Boolean, from: Int = 0) {
    solid(light.limb, light.palette.limbLedge.takeIf { ledge }) { shape.outline(it, thumb, from) }
    // The mittens of a Mo who dies down have gone cold, as his feet have.
    if (light.foot !== light.limb) solid(light.foot, light.foot.edge.takeIf { ledge }) { shape.mitten(it, thumb) }
}

private fun DrawScope.solid(skin: Rounded, ledge: Color?, outline: (inset: Float) -> Path) {
    if (ledge != null) withTransform({ translate(LEDGE.x, LEDGE.y) }) { drawPath(outline(0f), ledge) }
    skin.draw(this) { inset, colour -> drawPath(outline(inset), colour) }
}

/**
 * Closes his hand on his [side] on the thing an act has just drawn in it, the way [MoArm.hold] says. The hand lies over the
 * thing and runs on into his arm.
 */
internal fun DrawScope.grip(rig: MoRig, side: Float) = grip(rig, rig.hand(side), side)

/** The same for a hand that is [at] a place the pose does not have it. */
internal fun DrawScope.grip(rig: MoRig, at: Offset, side: Float) {
    val off = at - rig.hand(side)
    val arm = rig.arm(side).let { it.copy(reach = it.reach + Offset(side * off.x, off.y)) }
    val light = MoLight.of(rig.body.kind, rig.palette)
    val shape = ArmShape(rig.body, arm, side, rig.facing)
    when (arm.hold) {
        MoHold.Pinched -> {
            withTransform({ translate(LEDGE.x, LEDGE.y) }) { drawPath(shape.thumbInFront(0f, root = 4f), light.mittenLedge) }
            light.foot.draw(this) { inset, colour -> drawPath(shape.thumbInFront(inset, root = 8f), colour) }
        }
        // They come after everything in front of him, and [fingersOver] draws them.
        MoHold.Over -> Unit
        // The rest of an arm that comes from behind him stays there.
        MoHold.Around -> when {
            arm.inFront == true -> arm(shape, light, ledge = true, thumb = false)
            light.foot !== light.limb -> solid(light.foot, ledge = null) { shape.mitten(it, thumb = false) }
            else -> clipPath(shape.ahead(-13f)) { arm(shape, light, ledge = false, thumb = false, from = shape.wrist) }
        }
    }
}

// Where everything solid in his world shows its ledge.
private val LEDGE = Offset(0.8f, 2.8f)

/** The ends of the mittens he lays over an edge from behind it. */
internal fun DrawScope.fingersOver(body: MoBody, pose: MoPose, light: MoLight) {
    for ((arm, side) in listOf(pose.leftArm to -1f, pose.rightArm to 1f)) {
        if (arm.hold != MoHold.Over) continue
        val at = hand(body, arm, side, pose.facing)
        solid(light.foot, light.mittenLedge) { inset ->
            Path().apply { skinOver(at - Offset(0f, 3f), MITTEN - inset, at + Offset(0f, 9f), FINGERTIPS - inset) }
        }
    }
}

/** An arm as balls with skin stretched over them, from his shoulder to the tip of his mitten. */
private class ArmShape(body: MoBody, arm: MoArm, side: Float, facing: Float) {
    private val hand = hand(body, arm, side, facing)
    private val isOver = arm.hold == MoHold.Over

    /** The way his mitten points, and the way his thumb does. */
    private val ahead: Offset
    private val aside: Offset

    // How far his thumb is out. On an arm that hangs it rests on his palm.
    private val spread: Float
    private val fist: Float
    private val raised: Float
    private val spots = Array(BOW + 1) { Offset.Zero }

    /** The last spot well behind his mitten. What is drawn from here on is his hand, however he bends the arm. */
    val wrist: Int
    private val palm: Float

    /** Where his mitten begins. */
    private val cuff: Offset

    /** The middle of the end of his mitten. */
    private val fingers get() = hand + ahead * ((FINGERS - 3f * fist) * palm)

    /** How large his palm is. */
    private val broad get() = MITTEN + 1.6f * raised + 2f * fist

    init {
        val from = shoulder(body, side, facing)
        // The bow goes through his elbow.
        val elbow = elbow(body, arm, side, facing)
        val pull = elbow * 2f - (from + hand) / 2f
        // A raised arm that is bent far has a corner there: a bow would come back to his head as the handle of a jug.
        val corner = 0.85f * ease((abs(arm.bend) - 0.3f) / 0.4f) * ease(2f * (from.y - hand.y) / (hand - from).getDistance().coerceAtLeast(0.01f))
        fun at(share: Float) = mix(bow(from, pull, hand, share), if (share < 0.5f) mix(from, elbow, 2f * share) else mix(elbow, hand, 2f * share - 1f), corner)
        val end = hand - at(0.88f)
        ahead = end / end.getDistance().coerceAtLeast(0.01f)
        palm = ((hand - from).getDistance() / 40f).coerceIn(0.7f, 1f)
        for (spot in 0..BOW) spots[spot] = at(spot / BOW.toFloat())
        var spot = BOW
        var far = 0f
        while (spot > 0 && far < 26f) far += (spots[spot] - spots[--spot]).getDistance()
        wrist = spot
        cuff = hand - ahead * CUFF

        // His thumb points to his body, and on a level arm up. A hand he raises before himself shows its back, so there it
        // points away from him.
        val up = -ahead.y
        val away = if (up > 0f) 2f * ease((-side * ahead.x - 0.2f) / 0.3f) - 1f else -1f
        val to = Offset(side * away * abs(up), -1.3f * (1f - abs(up)))
        val across = to - ahead * (to.x * ahead.x + to.y * ahead.y)
        // Where it changes to his other side it goes through his palm and does not jump.
        aside = across / across.getDistance().coerceAtLeast(0.7f)
        // A hand he flexes with beside himself is a fist.
        fist = corner * ease(arm.reach.x / 20f)
        spread = arm.thumb * (0.55f + 0.45f * ((up + 0.9f) / 1.2f).coerceIn(0f, 1f)) * (1f - 0.8f * fist)
        // A raised arm has his own flames behind it, in its own colour, so there its hand has to stand out by its shape.
        raised = ease((up + 0.2f) / 0.6f)
    }

    fun outline(inset: Float, thumb: Boolean, from: Int = 0) = Path().apply {
        for (spot in from until BOW) skinOver(spots[spot], thick(spot) - inset, spots[spot + 1], thick(spot + 1) - inset)
        handOver(inset, thumb)
    }

    /** His hand from its cuff on. */
    fun mitten(inset: Float, thumb: Boolean) = Path().apply {
        skinOver(cuff, 11.8f - inset, hand, 12f - inset)
        handOver(inset, thumb)
    }

    private fun Path.handOver(inset: Float, thumb: Boolean) {
        // The fingers that lie over an edge are drawn there, and are not behind it as well.
        if (isOver) return
        skinOver(hand, 12f - inset, hand + ahead * (2f * palm), broad - inset)
        skinOver(hand + ahead * (2f * palm), broad - inset, fingers, FINGERTIPS + (broad - MITTEN) - inset)
        if (thumb) skinOver(hand - ahead * 3.5f + aside * (6f * spread), 6.2f - inset, hand + ahead * (5.5f - 3f * min(spread, 1f)) + aside * (15f * spread), (4.9f - inset).coerceAtLeast(0.6f))
    }

    /**
     * His thumb on the near side of what his fingers are behind. It comes out of his palm, so nothing shows where it begins:
     * neither its edge nor its ledge, which has a small [root] and stays under it there.
     */
    fun thumbInFront(inset: Float, root: Float) = Path().apply { skinOver(hand - ahead * 3f + aside * 3f, root, hand + ahead * 9f + aside * 7f, 5.6f - inset) }

    /** All of him that lies further along this arm than [from] his palm. */
    fun ahead(from: Float) = Path().apply {
        val across = Offset(-ahead.y, ahead.x)
        val near = hand + ahead * from
        // Round, for his mitten is.
        val spots = listOf(near - across * 60f, near - across * MITTEN, near + ahead * 5f, near + across * MITTEN, near + across * 60f)
        moveTo(spots[0].x, spots[0].y)
        lineTo(spots[1].x, spots[1].y)
        quadraticTo(spots[2].x, spots[2].y, spots[3].x, spots[3].y)
        for (corner in listOf(spots[4], spots[4] + ahead * 60f, spots[0] + ahead * 60f)) lineTo(corner.x, corner.y)
        close()
    }

    // Broad where he lets it out, slim at the wrist, and wider again into the palm.
    private fun thick(spot: Int): Float {
        val along = spot / BOW.toFloat()
        val slim = 10.3f - 1.8f * raised
        val slimmest = WRIST + 0.15f * raised
        return if (along < slimmest) mix(14.5f, slim, ease(along / slimmest)) else mix(slim, 12f, ease((along - slimmest) / (1f - slimmest)))
    }

    private companion object {
        const val FINGERS = 7.5f

        /** How far behind the middle of his palm the cuff is, less its roundness. */
        const val CUFF = 3f

        /** In how many pieces the bow is drawn. */
        const val BOW = 12

        /** How far along his arm it is slimmest. */
        const val WRIST = 0.55f

        fun bow(from: Offset, pull: Offset, to: Offset, share: Float) = mix(mix(from, pull, share), mix(pull, to, share), share)
    }
}


/** How large his palm is. */
internal const val MITTEN = 12.5f

/** How large the round end of his mitten is. */
private const val FINGERTIPS = 11.4f
