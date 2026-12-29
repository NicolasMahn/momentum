package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoColdInk
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameCore
import de.nicolasmahn.momentum.core.ui.theme.MoFlameDeep
import de.nicolasmahn.momentum.core.ui.theme.MoFlameLedge
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoGloss
import de.nicolasmahn.momentum.core.ui.theme.MoGoldenBelly
import de.nicolasmahn.momentum.core.ui.theme.MoGoldenCore
import de.nicolasmahn.momentum.core.ui.theme.MoGoldenLedge
import de.nicolasmahn.momentum.core.ui.theme.MoGoldenMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoGoldenOuter
import de.nicolasmahn.momentum.core.ui.theme.MoHusk
import de.nicolasmahn.momentum.core.ui.theme.MoHuskCrack
import de.nicolasmahn.momentum.core.ui.theme.MoHuskLedge
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.core.ui.theme.MoPaleBelly
import de.nicolasmahn.momentum.core.ui.theme.MoPaleCore
import de.nicolasmahn.momentum.core.ui.theme.MoPaleLedge
import de.nicolasmahn.momentum.core.ui.theme.MoPaleMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoPaleOuter
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoQueasyBelly
import de.nicolasmahn.momentum.core.ui.theme.MoQueasyCore
import de.nicolasmahn.momentum.core.ui.theme.MoQueasyLedge
import de.nicolasmahn.momentum.core.ui.theme.MoQueasyMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoQueasyOuter
import de.nicolasmahn.momentum.core.ui.theme.MoRageBelly
import de.nicolasmahn.momentum.core.ui.theme.MoRageCore
import de.nicolasmahn.momentum.core.ui.theme.MoRageLedge
import de.nicolasmahn.momentum.core.ui.theme.MoRageMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoRageOuter
import de.nicolasmahn.momentum.core.ui.theme.MoSlate
import de.nicolasmahn.momentum.core.ui.theme.MoSlateGloss
import de.nicolasmahn.momentum.core.ui.theme.MoSlateLedge
import de.nicolasmahn.momentum.domain.mo.MoNeglect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The kit every act is built from. An act never draws Mo himself: it describes a pose in the words
 * below, and the kit draws him from it on whichever body his state gives him. That is what keeps
 * two hundred acts looking like one character.
 *
 * Coordinates are his design space: 230 wide, centre x = 115 (CENTRE), feet on y = 425 (FEET), up is
 * smaller y. A Blazing Mo's view spans x from -45 to 275 and y from 0 to 431; keep everything an
 * act draws inside that.
 */

/** The bodies Mo can have. Blazing and Steady are Tall, Dimming is Low, Cold is the Droplet. */
internal enum class MoBodyKind { Tall, Low, Droplet, Husk }

/** Where a body keeps its parts, so one pose fits them all. */
internal class MoBody(
    val kind: MoBodyKind,
    val top: Float,
    val pivot: Float,
    val eyeY: Float,
    val leftEyeX: Float,
    val rightEyeX: Float,
    val eyeRadius: Float,
    val mouth: Offset,
    val shoulderY: Float,
    val shoulderHalf: Float,
    val legTop: Float,
    /** The lowest point of his body, which rests on the floor when he sits. */
    val bottom: Float,
    val leftLegX: Float,
    val rightLegX: Float,
    val leftFootX: Float,
    val rightFootX: Float,
    val defaultPalette: MoPalette,
)

/** The colours of one Mo. Acts choose among [MoPalettes]; they never build their own. */
internal data class MoPalette(
    val outer: Color,
    val middle: Color,
    val belly: Color,
    /** The light deep in his belly. */
    val core: Color,
    val ledge: Color,
    val gloss: Color,
    val limb: Color,
    /** The lower edge of an arm that lies over his body, which has the arm's own colour. */
    val limbLedge: Color,
    val feet: Color,
    val ink: Color,
    /** What his outermost flame turns to where it turns away from the light. */
    val deep: Color = lerp(outer, ledge, 0.4f),
)

internal object MoPalettes {
    val Warm = MoPalette(MoFlameOuter, MoFlameMiddle, MoFlameBelly, MoFlameCore, MoFlameLedge, MoGloss, MoFlameOuter, MoFlameLedge, MoFlameOuter, MoInk, MoFlameDeep)

    /** Dimming: the cold has reached his feet and the band at his base. */
    val Fading = Warm.copy(ledge = MoSlateLedge, feet = MoSlateLedge)

    /** Dimming in his bed, where the band at his base is still warm. */
    val Bedded = Fading.copy(ledge = Warm.ledge)

    /** Anger: his fire pushed from orange into red. */
    val Rage = MoPalette(MoRageOuter, MoRageMiddle, MoRageBelly, MoRageCore, MoRageLedge, MoGloss, MoRageOuter, MoRageLedge, MoRageOuter, MoInk)

    /** Fear: washed out, as if the blood had left his face. */
    val Pale = MoPalette(MoPaleOuter, MoPaleMiddle, MoPaleBelly, MoPaleCore, MoPaleLedge, MoGloss, MoPaleOuter, MoPaleLedge, MoPaleOuter, MoInk)

    /** Unwell or queasy: off-colour, with a greenish belly. */
    val Queasy = MoPalette(MoQueasyOuter, MoQueasyMiddle, MoQueasyBelly, MoQueasyCore, MoQueasyLedge, MoGloss, MoQueasyOuter, MoQueasyLedge, MoQueasyOuter, MoInk)

    /** A celebration: brighter and more golden than an ordinary day. */
    val Golden = MoPalette(MoGoldenOuter, MoGoldenMiddle, MoGoldenBelly, MoGoldenCore, MoGoldenLedge, MoGloss, MoGoldenOuter, MoGoldenLedge, MoGoldenOuter, MoInk)

    /** Somebody of his own kind, whose fire goes from [colour] to [belly]. Take both from the tokens, for the light of every pair is kept. */
    fun kin(colour: Color, belly: Color) = Warm.copy(
        outer = colour, middle = lerp(colour, belly, 0.35f), belly = belly, core = lerp(belly, MoFlameCore, 0.5f),
        ledge = lerp(colour, MoInk, 0.25f), limb = colour, limbLedge = lerp(colour, MoInk, 0.25f), feet = colour, deep = lerp(colour, MoInk, 0.12f),
    )

    /** Cold: all slate. Only the Droplet wears it. */
    val Slate = MoPalette(MoSlate, MoSlate, MoSlate, MoSlate, MoSlateLedge, MoSlateGloss, MoSlateLedge, MoHuskLedge, MoSlateLedge, MoColdInk)

    /** Burnt out. Only the Husk wears it. */
    val Ash = MoPalette(MoHusk, MoHusk, MoHusk, MoHusk, MoHuskLedge, MoSlate, MoHuskLedge, MoHuskCrack, MoHuskLedge, MoHuskCrack)
}

internal object MoBodies {
    val Tall = MoBody(
        MoBodyKind.Tall,
        top = 82f, pivot = 250f, eyeY = 284f, leftEyeX = 71f, rightEyeX = 155f, eyeRadius = 27f,
        mouth = Offset(113f, 326f), shoulderY = 330f, shoulderHalf = 92f,
        legTop = 378f, bottom = 394f, leftLegX = 76f, rightLegX = 126f, leftFootX = 85f, rightFootX = 147f,
        defaultPalette = MoPalettes.Warm,
    )
    val Low = MoBody(
        MoBodyKind.Low,
        top = 150f, pivot = 262f, eyeY = 304f, leftEyeX = 74f, rightEyeX = 152f, eyeRadius = 25f,
        mouth = Offset(113f, 342f), shoulderY = 342f, shoulderHalf = 92f,
        legTop = 384f, bottom = 395f, leftLegX = 76f, rightLegX = 126f, leftFootX = 85f, rightFootX = 147f,
        defaultPalette = MoPalettes.Fading,
    )
    val Droplet = MoBody(
        MoBodyKind.Droplet,
        top = 157f, pivot = 270f, eyeY = 296f, leftEyeX = 78f, rightEyeX = 150f, eyeRadius = 25f,
        // As high under his eyes as a mouth goes: the core he holds is drawn over whatever reaches it.
        mouth = Offset(114f, 327f), shoulderY = 334f, shoulderHalf = 82f,
        legTop = 388f, bottom = 400f, leftLegX = 80f, rightLegX = 122f, leftFootX = 88f, rightFootX = 142f,
        defaultPalette = MoPalettes.Slate,
    )

    fun of(kind: MoBodyKind): MoBody = when (kind) {
        MoBodyKind.Tall -> Tall
        MoBodyKind.Low -> Low
        MoBodyKind.Droplet, MoBodyKind.Husk -> Droplet
    }

    /** The bodies that still burn, which is what most acts are written for. */
    val Burning = setOf(MoBodyKind.Tall, MoBodyKind.Low)
}

// --------------------------------------------------------------------------------------- the face

internal enum class MoEyeShape {
    /** His ordinary eye: white, a big dark iris, two highlights. Every field of [MoEye] applies. */
    Round,

    /** Squeezed shut in joy: an arc like a little hill. */
    Happy,

    /** Shut in sleep or contentment: an arc like a little bowl. */
    Shut,

    /** Knocked out: a cross. */
    Cross,

    /** Dizzy: a turning spiral. */
    Spiral,

    /** Delighted: a gold star where the iris was. */
    Star,

    /** Smitten: a heart where the iris was. */
    Heart,
}

/**
 * One eye. [gaze] runs from -1 to 1 on each axis, x positive to the viewer's right, y positive down.
 * [lid] slants the upper lid: positive drops its inner end into a glare, negative drops its outer
 * end into sadness. [lidDrop] lowers the whole lid, from 0 to 1, for sleepiness or suspicion.
 * [iris] is the iris size relative to the eye; about 0.5 looks startled, 0.3 terrified.
 */
internal data class MoEye(
    val shape: MoEyeShape = MoEyeShape.Round,
    val open: Float = 1f,
    val gaze: Offset = Offset.Zero,
    val iris: Float = 0.76f,
    val lid: Float = 0f,
    val lidDrop: Float = 0f,
    val scale: Float = 1f,
    /** A tear rolling down from this eye, as its progress from 0 to 1, or null for none. */
    val tear: Float? = null,
)

internal enum class MoBrowKind {
    None, Angry, Worried, Raised, Flat,

    /** Long and pressed down on the lid of an eye with a [MoEye.lid] of 1: a tantrum. */
    Glaring,
}

/** [lift] raises both brows in design units; [skew] raises the right one further, for a quizzical look. */
internal data class MoBrows(val kind: MoBrowKind = MoBrowKind.None, val lift: Float = 0f, val skew: Float = 0f)

/** Everything his mouth can do. Sizes are in design units around the body's mouth position. */
internal sealed interface MoMouth {
    data class Smile(val width: Float = 19f, val depth: Float = 16f) : MoMouth
    data class Grin(val open: Float = 1f, val tongue: Boolean = true) : MoMouth
    data class Frown(val width: Float = 11f) : MoMouth
    data class Flat(val width: Float = 14f) : MoMouth
    data class Oh(val size: Float = 9f) : MoMouth

    /** A full row of clenched teeth: effort, anger, or a forced smile. */
    data object Gritted : MoMouth

    /** A wide white beam of a smile. */
    data object Beam : MoMouth

    /** A queasy wobble of a line. */
    data object Wavy : MoMouth

    /** A frightened zigzag. */
    data object Zigzag : MoMouth
    data object TongueOut : MoMouth

    /** Open, with a drop of drool forming and falling. */
    data object Drool : MoMouth
    data class Chew(val open: Float = 0.5f) : MoMouth
    data class Yawn(val open: Float = 1f) : MoMouth

    /** Pursed to one side, as for whistling or blowing. */
    data object Whistle : MoMouth
    data object Pout : MoMouth
    data object Smirk : MoMouth

    /** No mouth drawn: something the act draws itself covers it. */
    data object Hidden : MoMouth
}

// --------------------------------------------------------------------------------------- the limbs

/**
 * One arm, as where its hand is relative to its shoulder: x positive reaches outward, away from the
 * body, negative reaches across it; y positive is down. [bend] bows the elbow outward (positive) or
 * inward. The same arm works for either side and on every body.
 *
 * [inFront] puts this one arm over his body or behind it, whatever [MoPose.armsInFront] says for
 * both: a hand on his cheek while the other hangs at his side. A hand that reaches across his body
 * behind it is simply gone, and whatever it holds floats.
 *
 * [thumb] is how far his thumb is stuck out: at 1 as on any mitten, at 1.6 on a level arm it is a thumbs up.
 *
 * [hold] is how this hand has hold of what an act puts in it, once [grip] closes it.
 */
internal data class MoArm(
    val reach: Offset,
    val bend: Float = 0.22f,
    val inFront: Boolean? = null,
    val thumb: Float = 1f,
    val hold: MoHold = MoHold.Around,
) {
    companion object {
        val Down = MoArm(Offset(4f, 36f), bend = 0.1f)
        val Up = MoArm(Offset(30f, -62f))
        val Out = MoArm(Offset(52f, -4f), bend = 0.1f)
        val Hip = MoArm(Offset(-6f, 30f), bend = 0.75f, thumb = 0f)
        /**
         * A mitten on his cheek: beside his mouth and clear of his eye, on either burning body. The
         * droplet's eyes sit lower against his shoulders, so there this hand lies on an eye: a cold
         * act places its own.
         */
        val Cheek = MoArm(Offset(-30f, 2f), bend = 0.5f, thumb = 0f)
        val Front = MoArm(Offset(-52f, 34f), bend = 0.3f)
        val Flex = MoArm(Offset(34f, -52f), bend = 0.9f)
    }
}

/** How one of his hands has hold of a thing. */
internal enum class MoHold {
    /** His whole hand lies round it, with his thumb behind: a handle, a mug, a cloth. */
    Around,

    /** By its edge, with his thumb in front and his fingers behind: a coin, a card. */
    Pinched,

    /**
     * From behind it, with his fingers over its upper edge: a blanket he pulls up, a wall he looks over. The kit lays them
     * over everything an act draws, its foreground too, so this one needs no [grip].
     */
    Over,
}

/**
 * One leg, told by where its foot is: [lift] raises the foot, [swing] moves it sideways (positive
 * outward). The leg reaches from his hip to that foot whatever the pose does, so it never comes loose.
 *
 * [toe] is the way the toes point, -1 left, 0 at the viewer and 1 right; left alone they point
 * outward, as they do when he stands. [roll] tips the foot by so many degrees: above zero the toes
 * come up with the heel on the floor, a tap; below zero the heel comes up with the toes on the floor.
 */
internal data class MoLeg(val lift: Float = 0f, val swing: Float = 0f, val toe: Float? = null, val roll: Float = 0f)

/**
 * Both legs. [turned] is how far his hips face to one side, from -1 left to 1 right: turned, his
 * feet stand one behind the other and point the way he goes. Without it they follow [MoPose.facing], once that is more than a
 * glance; at 0 they stay as they are while he looks round. [sitting] puts his feet in front of him.
 */
internal data class MoLegs(
    val left: MoLeg = MoLeg(),
    val right: MoLeg = MoLeg(),
    val sitting: Boolean = false,
    val turned: Float? = null,
)

/** Both of his legs doing the same. */
internal fun MoLeg.both(): MoLegs = MoLegs(this, this)

/**
 * Everything about Mo at one moment. Start from [moIdle] so he keeps breathing, swaying and blinking,
 * and change only what the act is about.
 *
 * [sway] leans his flame tip sideways and [flare] shoots it upward, both in design units. [squash]
 * stretches him (positive) or squashes him (negative) from the feet. [tilt] leans his body in
 * degrees and [shake] is a sideways jitter already multiplied by time.
 *
 * His feet stay flat on the floor through all of that, up to a lean of [FOOTING], past which he
 * tips over and takes them along. [offset] moves all of him, feet included: a hop, or where he
 * stands. A weight that shifts or knees that bend are [hips], which move his body over feet that
 * stay where they are. Feet that slide over the floor without a step are never right.
 *
 * [facing] turns him, in degrees from the viewer: to the right for more than 0, to the left for less. His flames, his face and
 * his shoulders go round with him. At 60 his far eye is all but gone and his mouth is still read, at 90 he is seen from the
 * side and past 100 from behind. [nod] tips his face, in degrees: down for more than 0, up for less. Eyes that only glance are
 * the eye's own gaze; a Mo who goes somewhere faces the way he goes, and one who does something looks at it.
 */
internal data class MoPose(
    val palette: MoPalette? = null,
    val leftEye: MoEye = MoEye(),
    val rightEye: MoEye = MoEye(),
    val brows: MoBrows = MoBrows(),
    val mouth: MoMouth = MoMouth.Smile(),
    val leftArm: MoArm = MoArm.Down,
    val rightArm: MoArm = MoArm.Down,
    val armsInFront: Boolean = false,
    val legs: MoLegs = MoLegs(),
    val sway: Float = 0f,
    val flare: Float = 0f,
    val squash: Float = 0f,
    val tilt: Float = 0f,
    val offset: Offset = Offset.Zero,
    val hips: Offset = Offset.Zero,
    val facing: Float = 0f,
    val nod: Float = 0f,
    val shake: Float = 0f,
    val blinks: Boolean = true,
    /** The running shoes he wears. The kit draws them, because only it knows how his feet lie. */
    val shoes: MoTrainer? = null,
    /** How his fire burns, where his face and his colours do not say it already (see [temperOf]). */
    val temper: MoTemper? = null,
) {
    /** Both eyes at once, which is what most expressions want. */
    fun eyes(eye: MoEye): MoPose = copy(leftEye = eye, rightEye = eye)

    fun arms(arm: MoArm): MoPose = copy(leftArm = arm, rightArm = arm)
}

/**
 * Mo alive and doing nothing in particular: the base of every act. [energy] scales how lively the
 * flame is, from about 0.4 for tired to 2 for excited. At t = 0 it is his resting pose.
 */
internal fun moIdle(t: Float, energy: Float = 1f): MoPose = MoPose(
    sway = (wave(t, 2.9f / energy) * 6f + wave(t, 0.83f) * 1.5f) * energy,
    squash = wave(t, 3.2f) * 0.014f,
)

/**
 * Where his parts ended up, for whatever the act puts in his hands or around him. Positions are in
 * the same space the act's [MoAct.held] draws in, so they follow his tilt, hop and shake.
 */
internal class MoRig(
    val body: MoBody,
    val palette: MoPalette,
    val leftArm: MoArm,
    val rightArm: MoArm,
    val leftEye: Offset,
    val rightEye: Offset,
    val mouth: Offset,
    /** A little inside the end of his tall flame as it burns now, or its highest bend once it hangs over: where something lies on him. */
    val tip: Offset,
    /** The very end of his tall flame, wherever it hangs. */
    val tipEnd: Offset,
    /** The outline of all of him as he burns now, for what goes round him and is cut off where he ends. It is good for this frame. */
    val skin: Path,
    val leftFoot: Offset,
    val rightFoot: Offset,
    /**
     * How far a hop or a leap has him off the floor right now. Everything drawn in `held` leaves
     * the floor with him. A thing that stands there and that his hand only touches, a book on its
     * stand, is drawn this much lower, and stays put while his hand comes away from it.
     *
     * That holds for a pose that neither tilts nor stretches him: `held` draws inside his tilt and
     * his squash, where straight down is no longer the way back to the floor.
     */
    val lift: Float = 0f,
    /** The way he is turned and how far his face is tipped, as in [MoPose.facing] and [MoPose.nod]. */
    val facing: Float = 0f,
    val nod: Float = 0f,
    /** How he holds himself in this very frame, which is not all his act's doing: somebody may have tapped him. */
    private val pose: MoPose,
) {
    val leftHand = hand(body, leftArm, side = -1f, facing)
    val rightHand = hand(body, rightArm, side = 1f, facing)

    fun arm(side: Float) = if (side < 0f) leftArm else rightArm

    fun hand(side: Float) = if (side < 0f) leftHand else rightHand

    /**
     * Where the vein of [angerMark] stands on a burning body, right by default; [side] -1 is his
     * left, where it stands nearer the middle, clear of the gloss.
     */
    fun temple(side: Float = 1f): Offset {
        val tall = body.kind == MoBodyKind.Tall
        val out = if (side < 0f) -28f else if (tall) 46f else 36f
        return seen(Offset(CENTRE + out, if (tall) 206f else 229f)).at
    }

    /**
     * Where something that lies on his front is seen, now that he has turned: a drop on his forehead, crumbs on his cheek. Its
     * [point] is where it lies on a Mo who looks at the viewer, and it reaches [half] of its width to each side.
     */
    fun seen(point: Offset, half: Float = 6f): MoSpot = body.seen(point, half, facing, nod)

    /** Where a [point] of the still world lies in here: the hook a thread hangs from, the floor under what he holds. It stays there whatever he does. */
    fun still(point: Offset): Offset = pose.fromWorld(point, body)
}

/**
 * Draws Mo in [pose] on [body] and hands the result to [held], inside his own transform. A neglected
 * mouth always shows through, whatever the act wanted it to do, unless the act hides the mouth.
 */
internal fun DrawScope.drawPosed(
    body: MoBody,
    pose: MoPose,
    t: Float,
    temper: MoTemper = temperOf(body.kind, pose),
    teeth: MoNeglect? = null,
    lift: Float = 0f,
    life: MoLife? = null,
    held: DrawScope.(MoRig) -> Unit = {},
) {
    val palette = pose.palette ?: body.defaultPalette
    val light = MoLight.of(body.kind, palette)
    val turn = radians(pose.facing)
    val fire = MoFlames.here().burn(body.kind, temper, t, turn, pose.sway, pose.flare, life?.burnt ?: (t * temper.pace), life?.seed ?: 0) { pose.toWorld(it, body) }
    fun placed(arm: MoArm, side: Float) = arm.copy(inFront = pose.isInFront(arm, side))
    val leftArm = placed(pose.leftArm, side = -1f)
    val rightArm = placed(pose.rightArm, side = 1f)
    val (front, behind) = listOf(leftArm to -1f, rightArm to 1f).partition { (arm) -> arm.inFront == true }
    val stance = stance(body, pose)

    withTransform({ leaning(pose, body) }) { behind.forEach { (arm, side) -> arm(body, arm, side, pose.facing, light) } }
    if (!pose.legs.sitting) legs(stance, pose, light)

    withTransform({ leaning(pose, body) }) {
        with(light) {
            fire(fire, turn, temper.bright)
            glosses(fire, turn)
        }
        val ember = 1f + wave(t, 2.4f) * 0.07f + 0.3f * (life?.heat ?: 0f)
        if (body.kind == MoBodyKind.Droplet) emberGlow(EmberAt, ember)
        if (pose.legs.sitting) for (foot in stance.feet) light.foot.draw(this) { inset, colour -> oval(pose.fromWorld(foot.at, body), 21f - inset, 13f - inset, colour) }

        val blink = if (pose.blinks) blink(t, life?.seed ?: 0) else 1f
        fun turned(point: Offset, half: Float, tall: Float = 0f) = body.seen(point, half, pose.facing, pose.nod, tall)
        fun eyeAt(x: Float, eye: MoEye) = (body.eyeRadius * eye.scale).let { turned(Offset(x, body.eyeY), it, tall = 0.6f * it) }
        val left = eyeAt(body.leftEyeX, pose.leftEye)
        val right = eyeAt(body.rightEyeX, pose.rightEye)
        val neglected = teeth?.let {
            when (body.kind) {
                MoBodyKind.Tall -> MoTeeth(below = 4f, width = 56f)
                MoBodyKind.Low -> MoTeeth(below = 4f, width = 44f)
                // Between his eyes and his core there is room for a small mouth only.
                MoBodyKind.Droplet, MoBodyKind.Husk -> MoTeeth(below = -1f, width = 36f)
            }
        }
        val spans = if (pose.mouth == MoMouth.Hidden) null else neglected?.extent ?: pose.mouth.extent
        val lips = turned(body.mouth, half = spans?.half ?: 19f, tall = spans?.run { max(-top, bottom) } ?: 0f)
        on(left) { eye(it, pose.leftEye, side = -1f, body.eyeRadius, light, blink) }
        on(right) { eye(it, pose.rightEye, side = 1f, body.eyeRadius, light, blink) }
        // His forehead is narrower than his cheeks, so a brow does not turn as far out as the eye under it.
        val aboveTheEye = body.eyeRadius + 9f
        for ((x, side) in listOf(body.leftEyeX to -1f, body.rightEyeX to 1f)) {
            on(turned(Offset(x, body.eyeY - aboveTheEye), half = 0.75f * body.eyeRadius)) { brow(it + Offset(0f, aboveTheEye), body.eyeRadius, pose.brows, side, palette.ink) }
        }
        on(lips) {
            when {
                pose.mouth == MoMouth.Hidden -> Unit
                teeth != null && neglected != null -> teeth(it + Offset(0f, neglected.below), teeth, t, neglected.width)
                else -> mouth(it, pose.mouth, light, t)
            }
        }

        // His fire is now a core he has to hold. It never goes out while he is Cold.
        if (body.kind == MoBodyKind.Droplet) ember(EmberAt, ember)
        front.forEach { (arm, side) -> arm(body, arm, side, pose.facing, light, overHim = true) }

        held(
            MoRig(
                body = body,
                palette = palette,
                leftArm = leftArm,
                rightArm = rightArm,
                leftEye = left.at,
                rightEye = right.at,
                mouth = lips.at,
                tip = fire.tip,
                tipEnd = fire.tipEnd,
                skin = fire.outline(0).skin,
                leftFoot = pose.fromWorld(stance.left.at, body),
                rightFoot = pose.fromWorld(stance.right.at, body),
                lift = lift,
                facing = pose.facing,
                nod = pose.nod,
                pose = pose,
            ),
        )
    }
}

/** A place on his body as the viewer sees it, and how [narrow] and how [low] things look there, because it turns away from him. */
internal class MoSpot(val at: Offset, val narrow: Float, val low: Float)

/**
 * Where a [point] of his front is once he has turned and tipped his face, as [MoPose.facing] and [MoPose.nod] say it: it goes
 * round his body and does not slide over it. What reaches [half] of its width to each side ends where he does, and what
 * reaches [tall] up and down stays inside him there too, where his cheek curves away above and below it.
 */
internal fun MoBody.seen(point: Offset, half: Float, facing: Float, nod: Float = 0f, tall: Float = 0f): MoSpot {
    val tipped = radians(nod)
    val skin = flamesOf(kind).first()
    val x = point.x - CENTRE
    val up = FEET - point.y - skin.low.z
    val near = sqrt((skin.halfWidthAt(FEET - point.y).let { it * it } - x * x).coerceAtLeast(0f))
    val nearNow = near * cos(tipped) + up * sin(tipped)
    val upNow = up * cos(tipped) - near * sin(tipped)
    val angle = atan2(x, nearNow) + radians(facing)
    // From the front a thing looks as high as it is drawn, wherever it is on him.
    val low = if (nod == 0f) 1f else (cos(atan2(upNow, nearNow)) / cos(atan2(up, near))).coerceIn(0f, 1.1f)
    val height = skin.low.z + upNow
    val round = skin.halfWidthAt(height)
    val aside = round * abs(sin(angle))
    // How much of it has gone round his edge.
    val gone = (aside + half * cos(angle) - round).coerceAtLeast(0f)
    val cheek = min(skin.halfWidthAt(height - tall * low), skin.halfWidthAt(height + tall * low))
    val outside = (min(aside + half * cos(angle), round) - cheek).coerceAtLeast(0f)
    return MoSpot(
        at = Offset(CENTRE + (aside - gone / 2f - outside) * sign(sin(angle)), FEET - skin.low.z - upNow),
        narrow = if (cos(angle) <= 0f) 0f else if (gone == 0f) cos(angle) else cos(angle) - gone / 2f / half,
        low = low,
    )
}

/** Draws what lies on him at [spot], unless he has turned it away. */
internal inline fun DrawScope.on(spot: MoSpot, draw: DrawScope.(Offset) -> Unit) {
    if (spot.narrow > 0.05f) withTransform({ scale(spot.narrow, spot.low, spot.at) }) { draw(spot.at) }
}

// How far above the floor his body rests when he sits: the ledge at its base still shows.
private const val SEAT_GAP = 3f

private val EmberAt = Offset(CENTRE, 366f)

internal fun radians(degrees: Float): Float = degrees * PI.toFloat() / 180f

/** Sitting, he comes down this far, until his body rests on the floor and his feet stick out in front of it. */
private fun MoPose.seat(body: MoBody) = if (legs.sitting) FEET - SEAT_GAP - body.bottom else 0f

/**
 * Where a [point] of the still world lies in the space [MoAct.held] draws in, which sits, leans,
 * shifts and stretches with him. It lets something held, such as a string, reach a thing that must
 * not move with his body.
 */
internal fun MoPose.fromWorld(point: Offset, body: MoBody): Offset {
    val turned = (point - shift(body) - BetweenHisFeet).turnedBy(-tilt)
    return BetweenHisFeet + Offset(turned.x / (1f - squash / 2f), turned.y / (1f + squash))
}

/** What of him lies in front of all an act draws. */
internal fun DrawScope.drawInFront(body: MoBody, pose: MoPose) =
    withTransform({ leaning(pose, body) }) { fingersOver(body, pose, MoLight.of(body.kind, pose.palette ?: body.defaultPalette)) }

/** The way back: where a [point] of him, his hip or his hand, lies in the still world. */
internal fun MoPose.toWorld(point: Offset, body: MoBody): Offset {
    val stretched = point - BetweenHisFeet
    return BetweenHisFeet + Offset(stretched.x * (1f - squash / 2f), stretched.y * (1f + squash)).turnedBy(tilt) + shift(body)
}

private fun MoPose.shift(body: MoBody) = offset + hips + Offset(shake, seat(body))

private fun DrawTransform.leaning(pose: MoPose, body: MoBody) {
    val shift = pose.shift(body)
    translate(shift.x, shift.y)
    rotate(pose.tilt, BetweenHisFeet)
    scale(1f - pose.squash / 2f, 1f + pose.squash, BetweenHisFeet)
}

private val BetweenHisFeet = Offset(CENTRE, FEET)

// ------------------------------------------------------------------------------- things acts draw

/** A rounded rectangle given by its centre, which is how props are usually thought of. */
internal fun DrawScope.block(centre: Offset, width: Float, height: Float, colour: Color, corner: Float = 6f) =
    drawRoundRect(colour, Offset(centre.x - width / 2f, centre.y - height / 2f), Size(width, height), CornerRadius(corner))

/**
 * A chunky object in Momentum's style: a face in [colour] sitting on a darker [ledge] band, like a
 * button. Use it for anything solid he holds or stands next to.
 */
internal fun DrawScope.chunk(centre: Offset, width: Float, height: Float, colour: Color, ledge: Color, corner: Float = 8f, drop: Float = 5f) {
    block(centre + Offset(0f, drop / 2f), width, height, ledge, corner)
    block(centre - Offset(0f, drop / 2f), width, height, colour, corner)
}

/** A closed shape from points, for anything that is not a box or a circle. */
internal fun DrawScope.shape(colour: Color, vararg points: Pair<Float, Float>) {
    val path = Path().apply {
        moveTo(points[0].first, points[0].second)
        points.drop(1).forEach { lineTo(it.first, it.second) }
        close()
    }
    val solid = colour.copy(alpha = 1f)
    fading(colour.alpha, path.getBounds().inflate(3f)) {
        drawPath(path, solid)
        // The same colour stroked round rounds every corner, as everything in his world is rounded.
        drawPath(path, solid, style = Stroke(width = 5f, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
}

/**
 * Draws [block] as one thing at [alpha], within [bounds]. Parts that overlap then fade together.
 * Each drawn at its own alpha, they show through one another: a thing built of several shapes
 * shows its joints as it fades, and a shape with a stroke round it turns into a frame.
 */
internal inline fun DrawScope.fading(alpha: Float, bounds: Rect, block: DrawScope.() -> Unit) {
    when {
        alpha <= 0f -> Unit
        alpha >= 1f -> block()
        else -> {
            val canvas = drawContext.canvas
            canvas.saveLayer(bounds, Paint().also { it.alpha = alpha })
            block()
            canvas.restore()
        }
    }
}

/**
 * A little flame, for sparks, candles, and anything else that burns: with a [core] it is flames inside each other, as he is.
 * Every edge is clear, every tip round, and the light lies inside. It fades as one, by the alpha of its [colour].
 */
internal fun DrawScope.flameTongue(base: Offset, size: Float, colour: Color, core: Color? = null) {
    if (size < 0.5f) return
    fading(colour.alpha, Rect(base.x - size, base.y - 3f * size, base.x + size, base.y + size)) {
        fun flame(share: Float, edge: Color, deep: Color) {
            val r = 0.62f * size * share
            val low = Offset(base.x, base.y - r)
            val light = Brush.radialGradient(0.2f to deep, 1f to edge, center = low, radius = 1.5f * r)
            drawPath(Path().apply { looseFlame(low.x, low.y, r, low.x, base.y - 2.42f * size * share) }, light)
        }

        val outer = colour.copy(alpha = 1f)
        if (core == null) {
            flame(1f, outer, lerp(outer, MoFlameCore, 0.18f))
        } else {
            val inner = core.copy(alpha = 1f)
            val between = lerp(outer, inner, 0.5f)
            flame(1f, outer, lerp(outer, between, 0.4f))
            flame(0.74f, between, lerp(between, inner, 0.4f))
            flame(0.48f, inner, lerp(inner, MoFlameCore, 0.4f))
        }
    }
}

/**
 * Fire that is blown: flames inside each other, as in a [flameTongue], along [spine]. They are as thick as [near] where they
 * start and as [far] at the other end, where they run out into three round tongues. The light lies where the fire comes from.
 */
internal fun DrawScope.flameJet(spine: List<Offset>, near: Float, far: Float, t: Float, colour: Color, core: Color) {
    if (far < 0.5f) return
    val end = spine.last()
    val ahead = (end - spine[spine.lastIndex - 1]).let { it / it.getDistance() }
    val aside = Offset(-ahead.y, ahead.x)
    fun flame(share: Float, edge: Color, deep: Color) {
        fun thick(spot: Int): Float {
            val along = spot / spine.lastIndex.toFloat()
            return share * mix(near, far, along * along)
        }
        val broad = share * far
        val skin = Path().apply {
            for (spot in 0 until spine.lastIndex) skinOver(spine[spot], thick(spot), spine[spot + 1], thick(spot + 1))
            for (tongue in -1..1) {
                val root = end + aside * (0.36f * broad * tongue)
                val long = broad * (1.5f - 0.35f * abs(tongue) + 0.25f * wave(t + 0.13f * tongue, 0.31f))
                skinOver(root, 0.64f * broad, root + ahead * long + aside * (0.3f * broad * tongue) - Offset(0f, 0.3f * broad), 0.27f * broad)
            }
        }
        drawPath(skin, Brush.linearGradient(0f to deep, 1f to edge, start = spine.first(), end = end + ahead * far))
    }

    val between = lerp(colour, core, 0.5f)
    flame(1f, colour, between)
    flame(0.68f, between, core)
    flame(0.38f, core, lerp(core, MoFlameCore, 0.6f))
}

/** A puff of cloud, dust or thought: three overlapping circles that fade as one, however see-through [colour] is. */
internal fun DrawScope.puff(centre: Offset, size: Float, colour: Color) = fading(colour.alpha, Rect(centre, size * 1.3f)) {
    val solid = colour.copy(alpha = 1f)
    drawCircle(solid, size * 0.62f, centre + Offset(-size * 0.55f, size * 0.12f))
    drawCircle(solid, size * 0.8f, centre)
    drawCircle(solid, size * 0.58f, centre + Offset(size * 0.6f, size * 0.16f))
}

/**
 * A [puff] on its way: it leaves [from] small, swells as it drifts to [to] and is gone there, with
 * [gone] running from 0 to 1. It is one event, a sigh or a temper bursting. What stands there hot
 * has [steam].
 */
internal fun DrawScope.puffAway(from: Offset, to: Offset, gone: Float, size: Float, colour: Color = MoPropWhite) {
    if (gone <= 0f || gone >= 1f) return
    // It shoots out and then hangs in the air. It starts as a small one and not as a faint one: half
    // see-through on the dark ground, white is a grey smudge.
    val at = from + (to - from) * (1f - (1f - gone) * (1f - gone))
    val swollen = size * min(1f, 7f * gone) * (0.7f + 0.7f * gone)
    puff(at, swollen, colour.copy(alpha = colour.alpha * (1f - gone * gone * gone)))
}

/**
 * Steam off something hot: wavy strands that rise from [base] side by side and thin out. A [puff]
 * says cloud, dust or thought. Beside a mug or a kettle it is a ball of cotton wool.
 */
internal fun DrawScope.steam(base: Offset, t: Float, strength: Float = 1f, height: Float = 44f, strands: Int = 2, colour: Color = MoPropWhite) {
    for (strand in 0 until strands) {
        val rise = cycle(t, 2.2f, offset = 0.45f + strand * 0.41f)
        val foot = base + Offset((strand - (strands - 1) / 2f) * 15f, -height * 0.45f * rise)
        val alpha = strength * min(1f, 5f * rise) * min(1f, 3f * (1f - rise))
        // One slow wave to a strand: with more of them, or fewer points, it is a zigzag.
        val points = List(17) { step ->
            val up = step / 16f
            foot + Offset(sin((up + rise * 0.5f + strand * 0.3f) * 2f * PI.toFloat()) * height * 0.10f, -height * 0.62f * up)
        }
        polyline(colour.copy(alpha = colour.alpha * alpha), 5f, points)
    }
}

/**
 * His breath, blown from his [lips] toward [aim]: strokes that leave his mouth in a narrow fan. Air
 * has to be seen leaving him. A puff that only appears where it lands belongs to nobody. The mouth
 * that blows is an Oh or a Whistle, and [strength] runs from 0 to 1 with it.
 */
internal fun DrawScope.breath(lips: Offset, aim: Offset, t: Float, strength: Float, colour: Color = MoPropWhite) {
    if (strength < 0.02f) return
    val way = aim - lips
    val far = way.getDistance().coerceAtLeast(1f)
    for (streak in 0..2) {
        val turn = (streak - 1) * 0.17f
        val dir = Offset(way.x * cos(turn) - way.y * sin(turn), way.x * sin(turn) + way.y * cos(turn)) / far
        val travel = cycle(t, 0.42f, offset = streak / 3f)
        val swell = sin(travel * PI.toFloat()) * strength
        val from = lips + dir * (10f + 0.62f * far * travel)
        limb(from, from + dir * (6f + 14f * swell), colour.copy(alpha = colour.alpha * min(1f, 1.4f * swell)), 4f)
    }
}

/**
 * His breath where it has to cross his face, along a [path] from his lips at 0 to its end at 1: puffs
 * that leave his mouth small and swell on the way. The strokes of [breath] are scratches there.
 */
internal fun DrawScope.breathOverHisFace(t: Float, strength: Float, colour: Color = MoPropWhite, path: (Float) -> Offset) {
    if (strength < 0.02f) return
    for (index in 0..2) {
        val travel = cycle(t, 0.66f, offset = index / 3f)
        val alpha = strength * min(1f, 6f * travel) * min(1f, 3f * (1f - travel))
        puff(path(0.14f + 0.86f * travel), 5f + 8f * travel, colour.copy(alpha = colour.alpha * alpha))
    }
}

/** A drop of sweat, water or rain, falling point-up. */
internal fun DrawScope.drop(top: Offset, size: Float, colour: Color) {
    val path = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(top.x + size, top.y + size * 1.4f, top.x + size * 0.9f, top.y + size * 2.4f, top.x, top.y + size * 2.4f)
        cubicTo(top.x - size * 0.9f, top.y + size * 2.4f, top.x - size, top.y + size * 1.4f, top.x, top.y)
        close()
    }
    drawPath(path, colour)
}

/** The soft shadow that says something stands on the floor. */
internal fun DrawScope.floorShadow(centreX: Float, halfWidth: Float, colour: Color) =
    oval(Offset(centreX, FEET), halfWidth, 5f, colour)

/** A number from 0 to 1 that eases in and out, for anything that should not move like a machine. */
internal fun ease(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/** The value at [x] along eased keyframes of (position, value); flat before the first and after the last. */
internal fun track(x: Float, vararg keys: Pair<Float, Float>): Float {
    if (x <= keys.first().first) return keys.first().second
    for (index in 1 until keys.size) {
        val (to, toValue) = keys[index]
        if (x <= to) {
            val (from, fromValue) = keys[index - 1]
            val span = to - from
            return if (span <= 0f) toValue else fromValue + (toValue - fromValue) * ease((x - from) / span)
        }
    }
    return keys.last().second
}

/** 0 to 1 and back to 0 over [period] seconds, eased: a breath, a bounce, a glow. */
internal fun pulse(t: Float, period: Float): Float = 0.5f - 0.5f * cos(t / period * 2f * PI.toFloat())

/** How far into a repeating [period] the time [t] is, from 0 to 1, starting [offset] of the way in. */
internal fun cycle(t: Float, period: Float, offset: Float = 0f): Float = (t / period + offset).mod(1f)

/** True for a short [beat] at the start of every [period]: a twitch, a glance, a hiccup. */
internal fun twitch(t: Float, period: Float, beat: Float = 0.25f, offset: Float = 0f): Float {
    val at = cycle(t, period, offset) * period
    return if (at < beat) sin(at / beat * PI.toFloat()) else 0f
}
