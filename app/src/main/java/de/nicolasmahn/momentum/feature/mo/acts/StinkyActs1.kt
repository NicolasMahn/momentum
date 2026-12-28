package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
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
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.flopped
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.toWorld
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

/*
 * A task with the teeth motif is neglected and it shows: his breath has turned green (MoStink.kt). These are the small and
 * middling ways he notices, hides it, or is let down by it. Every act runs on one master cycle cut into
 * phases, and each phase ends in the pose the next one starts from, so the loop has no seam.
 */

/** How far [x] has come from [from] to [to], held at 0 before and at 1 after. */
private fun span(x: Float, from: Float, to: Float): Float =
    if (to - from < 1e-4f) (if (x >= to) 1f else 0f) else ((x - from) / (to - from)).coerceIn(0f, 1f)

/** Half a sine over [x] from 0 to 1: up and back down once. */
private fun arc(x: Float): Float = sin(x.coerceIn(0f, 1f) * PI.toFloat())

/**
 * He breathes into a mitten held up to his mouth and sniffs. He looks at us for a beat of nothing, and his own breath
 * knocks him back. Then he holds that mitten well away from him and gives it a look, before he tries again.
 */
private object BreathCheck : MoAct("stinky_breath_check", MoOccasion.Stinky) {
    private const val HUFF = 0.20f
    private const val SNIFFED = 0.36f
    private const val REVOLTED = 0.60f
    private const val RETRY = 0.87f

    /** How long the foot he catches himself with is in the air, and how far behind him it comes down. */
    private const val STEP = 0.05f
    private const val BACK = 14f

    /** How he leans to his mitten while he checks, in degrees. */
    private const val CHECKING = 3f

    private fun phase(t: Float) = cycle(t, 5.8f, offset = 0.12f)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** The end of the beat in which nothing happens yet. */
    private fun hit(v: MoVariant) = SNIFFED + v.between(0.04f, 0.09f, salt = 4)

    /** How far back that foot has come: his body goes first, and it follows. Then he steps up to his mitten again. */
    private fun caught(p: Float, hit: Float) = span(p, hit + 0.01f, hit + 0.01f + STEP) - span(p, RETRY + 0.03f, RETRY + 0.03f + STEP)

    /** How far he stands aside, so that his mitten has room before his mouth. */
    private const val ASIDE = 12f

    /** The mitten he breathes into, up before his mouth and far enough from it that the cloud there stays clear of his eye. */
    private fun cupped(body: MoBody, s: Float) = Offset(CENTRE + s * 131f, body.mouth.y - 12f)

    /** Where he looks, from 0 at us to 1 at his mitten: he checks it, and later he eyes it out there. */
    private fun atMitten(p: Float) = 1f - ease(span(p, SNIFFED - 0.03f, SNIFFED + 0.02f)) * (1f - ease(span(p, REVOLTED - 0.02f, REVOLTED + 0.06f)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val s = side(v)
        val hit = hit(v)
        val recoil = ease(span(p, hit, hit + 0.05f)) * (1f - ease(span(p, RETRY, 0.98f)))
        // He is knocked flat for a moment and then holds a smaller slump.
        val knocked = recoil * (1f - ease(span(p, hit + 0.04f, hit + 0.16f)))
        val caught = caught(p, hit)
        val behind = MoLeg(lift = 9f * arc(caught), swing = BACK * ease(caught))
        val rocked = MoLeg(roll = 24f * knocked)
        val held = ease(span(p, hit, hit + 0.04f)) * (1f - ease(span(p, RETRY, 0.99f)))
        val figure = MoBodies.of(body)
        val facing = s * mix(8f, mix(28f, 35f, held), atMitten(p))
        val checking = MoArm(
            figure.reachTo(mix(cupped(figure, s), Offset(CENTRE + s * 158f, figure.shoulderY - 2f), held), s, facing),
            bend = mix(0.7f, 0.1f, held),
            inFront = false,
        )
        val hanging = MoArm.Down.copy(inFront = true)
        val idle = moIdle(t, energy = 0.8f)
        val sniffs = arc(span(p, 0.22f, 0.28f)) + arc(span(p, 0.29f, 0.35f))

        val face = when {
            p < SNIFFED -> idle.eyes(MoEye(gaze = Offset(0.7f * s, 0.3f))).copy(
                brows = MoBrows(MoBrowKind.Raised, lift = 2f + 2f * sniffs),
                mouth = if (p < HUFF) MoMouth.Oh(size = 9f) else MoMouth.Flat(width = 8f),
            )
            p < hit -> idle.eyes(MoEye(iris = 0.5f)).copy(brows = MoBrows(MoBrowKind.Flat), mouth = MoMouth.Flat(width = 8f), blinks = false)
            p < REVOLTED -> idle.eyes(if (v.chance(50, salt = 3)) MoEye(shape = MoEyeShape.Spiral) else MoEye(iris = 0.3f, scale = 1.05f)).copy(
                brows = MoBrows(MoBrowKind.Worried, lift = 5f),
                mouth = MoMouth.Wavy,
                blinks = false,
            )
            else -> idle.eyes(MoEye(gaze = Offset(0.95f * s, 0.25f), lidDrop = 0.42f * (1f - span(p, RETRY, 0.98f)))).copy(
                brows = MoBrows(MoBrowKind.Flat),
                mouth = MoMouth.Pout,
            )
        }
        return face.copy(
            leftArm = if (s < 0f) checking else hanging,
            rightArm = if (s > 0f) checking else hanging,
            facing = facing,
            nod = mix(0f, mix(9f, 2f, held), atMitten(p)),
            offset = Offset(-ASIDE * s, 0f),
            sway = idle.sway - 14f * s * recoil,
            legs = if (s < 0f) MoLegs(left = rocked, right = behind, turned = -0.2f) else MoLegs(left = behind, right = rocked, turned = 0.2f),
            squash = idle.squash + 0.012f * sniffs - 0.02f * recoil - 0.03f * knocked,
            tilt = mix(CHECKING * s, -7f * s, recoil),
            hips = Offset(-9f * s * recoil, 0f),
            shake = if (p >= REVOLTED) wave(t, 0.09f) * 2f * (1f - span(p, REVOLTED, REVOLTED + 0.14f)) else 0f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val s = side(v)
        val hit = hit(v)
        val palm = cupped(rig.body, s)
        val huff = 1f - ease(span(p, HUFF - 0.04f, HUFF + 0.03f))
        val caughtAt = palm + Offset(-s * 15f, 21f)
        stinkBreath(rig.mouth + Offset(s * 5f, 3f), caughtAt, t, spread = 15f, out = ease(span(p, 0f, 0.08f)), strength = huff)
        // It gathers against his palm and spills over it. Once it has hit him it hangs where it was, under the
        // arm he snatches out, and drifts off.
        val gone = span(p, hit, hit + 0.2f)
        val size = v.between(19f, 23f, salt = 2) * ease(span(p, 0.04f, HUFF - 0.04f))
        val pose = pose(t, v, rig.body.kind)
        val checking = moIdle(t).copy(tilt = CHECKING * s, offset = Offset(-ASIDE * s, 0f))
        val spilt = caughtAt + Offset(s * 34f * gone, 14f * gone)
        // It lies before his open hand, so no grip closes over it: what knocks him back has to be seen.
        stinkCloud(pose.fromWorld(checking.toWorld(spilt, rig.body), rig.body), size, t, strength = 1f - ease(gone))
    }
}

/** A little breath slips out of him and climbs beside his flame, and his own tip leans hard the other way to get clear. */
private object TipLeansAway : MoAct("stinky_tip_leans_away", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val PERIOD = 7f

    /** How long the smell takes to climb to where his tip is, in seconds. Only then does the tip shy from it. */
    private const val NOTICED = 0.65f

    // A quarter period ahead, so t = 0 is an extreme: the smell well up, the tip as far away as it goes.
    private fun swing(t: Float) = wave(t + PERIOD / 4f, PERIOD)

    /** How far the smell is on the side it is on now, from 0 to 1. Then it starts again on the other. */
    private fun turn(t: Float) = cycle(t, PERIOD / 2f, offset = 0.5f)

    private fun startSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** The side the smell is on now. */
    private fun side(t: Float, v: MoVariant) = startSide(v) * if (cycle(t, PERIOD, offset = 0.25f) < 0.5f) 1f else -1f

    /** Where the tip is, from -1 to 1 times the start side: it snaps across and rests at both ends. */
    private fun lean(t: Float) = -(2f * ease(0.5f + swing(t - NOTICED) * 1.6f) - 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.7f)
        val turn = turn(t)
        val lean = lean(t) * startSide(v)
        val hurry = 1f - abs(lean(t))
        // From the breath that slips out of him up to his tip, which will have none of it. On some
        // days he cannot take his eyes off the smell.
        val atTip = if (v.chance(30, salt = 4)) 0f else 1f - ease(span(turn, 0f, 0.07f)) + ease(span(turn, 0.18f, 0.32f))
        val atSmell = side(t, v) * mix(-0.9f, 0.9f, ease(span(turn, 0f, 0.05f)))
        val gaze = mix(Offset(atSmell, -0.2f), Offset(lean * 0.55f, -0.9f), atTip)
        return idle.eyes(MoEye(gaze = gaze, iris = 0.7f)).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 3f * hurry),
            mouth = if (turn in 0.03f..0.21f) MoMouth.Oh(size = 4f + 3f * arc(span(turn, 0.03f, 0.21f))) else MoMouth.Pout,
            sway = idle.sway * 0.3f + lean * v.between(14f, 22f, salt = 3),
            // His head only goes a little after his eyes, for it is his tip that acts.
            facing = 9f * gaze.x,
            nod = 13f * gaze.y,
            // By itself his tip leans to the right.
            temper = MoTempers.Calm.flopped(abs(lean) * if (lean > 0f) 0.35f else if (body == MoBodyKind.Low) 0.8f else 0.5f, sign(lean)),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(t, v)
        val turn = turn(t)
        val beside = Offset(CENTRE + side * 120f, rig.body.mouth.y - 16f)
        stinkBreath(
            rig.mouth + Offset(side * 4f, 4f),
            beside,
            t,
            out = ease(span(turn, 0.04f, 0.17f)),
            left = 0.8f * ease(span(turn, 0.17f, 0.34f)),
            strength = 1f - ease(span(turn, 0.24f, 0.36f)),
        )
        // What it turns into goes on up, as high as his tip was.
        val up = span(turn, 0.17f, 1f)
        stinkLines(
            beside - Offset(0f, 4f + 74f * up),
            t,
            height = v.between(84f, 100f, salt = 2) * ease(span(turn, 0.17f, 0.40f)),
            strength = ease(span(turn, 0.17f, 0.28f)) * (1f - ease(span(turn, 0.80f, 0.98f))),
        )
    }
}

/** He smiles stiffly at you while patting down the green smell that keeps rising at his sides. */
private object WhackAWisp : MoAct("stinky_whack_a_wisp", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val SMELL_X = 30f
    private const val SMELL_BASE = 6f

    // A mitten is 12.5 in radius and the smell ends a little below it: pressed this low, nothing is left.
    private const val MITTEN = 15f
    private val rest = Offset(SMELL_X, -66f)

    // Low at his side, so only the mitten with smell under it is ever up: two raised hands read as a surrender.
    private val waiting = Offset(30f, 26f)
    private val pressed = Offset(SMELL_X, SMELL_BASE - MITTEN)

    private fun beat(t: Float, v: MoVariant) = cycle(t, v.between(2.8f, 3.4f, salt = 2), offset = 0.14f)

    private fun firstSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** How far into its own half of the beat [side] is, or past 1 while the other side has its turn. */
    private fun turn(k: Float, side: Float, v: MoVariant): Float = if (side == firstSide(v)) k * 2f else (k * 2f + 1f).mod(2f)

    private fun stubborn(side: Float, v: MoVariant) = side != firstSide(v) && v.chance(30, salt = 3)

    /** The pat, from 0 (mitten up) to 1 (pressed flat). Stubborn smell springs back and needs a second one. */
    private fun press(u: Float, twice: Boolean): Float =
        if (twice) 0.55f * ease(span(u, 0.72f, 0.80f)) - 0.35f * ease(span(u, 0.80f, 0.87f)) + 0.8f * ease(span(u, 0.87f, 0.96f))
        else ease(span(u, 0.80f, 0.92f))

    private fun reach(k: Float, side: Float, v: MoVariant): Offset {
        val u = turn(k, side, v)
        if (u > 1f) return mix(pressed, waiting, ease(span(u - 1f, 0f, 0.2f)))
        // The smell rises under the waiting mitten and lifts it, always a little ahead of its own top.
        val lifted = mix(waiting, rest, ease(span(u, 0f, 0.24f)))
        // It winds up in a little arc first, then comes straight down on it.
        val over = span(u, 0.56f, 0.72f)
        return mix(lifted - Offset(0f, 8f * arc(over)), pressed, press(u, stubborn(side, v)))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val k = beat(t, v)
        val u = (k * 2f).mod(1f)
        val newSide = if (k < 0.5f) firstSide(v) else -firstSide(v)
        val dart = ease(span(u, 0.04f, 0.09f)) * (1f - ease(span(u, 0.40f, 0.48f)))
        val idle = moIdle(t)
        return idle.eyes(MoEye(gaze = Offset(0.95f * newSide * dart, 0.1f * dart))).copy(
            // Raised, not worried: nothing is going on here, and he will thank you not to look down.
            brows = MoBrows(MoBrowKind.Raised, lift = 3f + 2f * dart),
            mouth = MoMouth.Smile(width = 21f, depth = 8f),
            // Elbows tucked in along his sides, which leaves the space under each mitten to the smell. A flat hand has no thumb up.
            leftArm = MoArm(reach(k, -1f, v), bend = -0.3f, thumb = 0f),
            rightArm = MoArm(reach(k, 1f, v), bend = -0.3f, thumb = 0f),
            squash = idle.squash - 0.015f * arc(span(u, 0.84f, 1f)),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val k = beat(t, v)
        val full = v.between(56f, 62f, salt = 4)
        for (side in listOf(-1f, 1f)) {
            val u = turn(k, side, v)
            if (u > 1f) continue
            val hand = if (side < 0f) rig.leftHand else rig.rightHand
            val base = Offset(CENTRE + side * (rig.body.shoulderHalf + SMELL_X), rig.body.shoulderY + SMELL_BASE)
            // The green only shows in the space below the mitten, including while it rises.
            val top = max(base.y - full * ease(span(u, 0f, 0.24f)), hand.y + MITTEN)
            stinkLines(base, t, height = base.y - top, strength = ease(span(u, 0f, 0.1f)), gap = 13f)
            // Patted flat, the last of it squirts out from under the mitten.
            val pat = press(u, stubborn(side, v))
            stinkCloud(
                base + Offset(side * (2f + 9f * pat), -1f),
                size = 12f * ease(span(pat, 0.5f, 1f)),
                t,
                strength = 1f - ease(span(u, 0.92f, 1f)),
                flat = 1f,
            )
        }
    }
}

/** He sighs, and the sigh is a green lump so heavy that it drops off his lip to the floor and crawls away. */
private object HeavySigh : MoAct("stinky_heavy_sigh", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val OUT = 0.16f
    private const val LANDED = 0.40f
    private const val SETTLED = 0.50f

    /** The life of sigh [index], from 0 to 1. Two share the loop, half a life apart. The first frame is one about to drop. */
    private fun life(t: Float, v: MoVariant, index: Int) = cycle(t, v.between(4.6f, 5.6f, salt = 4), offset = 0.135f + 0.5f * index)

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun watching(q: Float, d: Float) = Offset(0.9f * d * ease(span(q, OUT, OUT + 0.12f)), 0.3f + 0.7f * ease(span(q, OUT, LANDED)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val young = minOf(life(t, v, 0), life(t, v, 1))
        val sigh = arc(span(young, 0f, OUT + 0.06f))
        // His eyes close for the sigh, and under the closed lids they move on to the new lump.
        val gaze = watching(if (young >= 0.06f) young else young + 0.5f, direction(v))
        // His head comes up for the next one and goes down with it.
        val hanging = track(young, 0f to 1f, 0.09f to 0f, OUT to 0f, LANDED to 1f)
        // All the way, and early: half shut they are neither tired nor closed.
        val shut = ease(1.6f * arc(span(young, 0f, OUT + 0.02f)))
        val idle = moIdle(t, energy = 0.6f)
        return idle.eyes(MoEye(gaze = gaze, lid = -0.3f, open = 1f - shut)).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 3f * sigh),
            mouth = if (young < OUT) MoMouth.Oh(size = 3f + 5f * arc(span(young, 0f, OUT))) else MoMouth.Frown(width = 10f),
            squash = idle.squash - 0.03f * sigh,
            flare = -8f * sigh,
            facing = direction(v) * mix(10f, 24f, hanging),
            // The low one has less room under his mouth.
            nod = mix(2f, if (body == MoBodyKind.Low) 11f else 20f, hanging),
            // Room on the floor for the lump to spread.
            offset = Offset(-14f * direction(v), 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val full = v.between(22f, 26f, salt = 2)
        val d = direction(v)
        for (index in 0..1) {
            val q = life(t, v, index)
            val creep = span(q, SETTLED, 1f)
            val size = full * mix(0.15f, 1f, ease(span(q, 0f, OUT))) * mix(1f, 0.65f, creep)
            // It hits the floor flat and then pulls itself together, as something with a weight does.
            val flat = ease(span(q, LANDED - 0.02f, LANDED + 0.01f)) * mix(1f, 0.45f, ease(span(q, LANDED + 0.02f, SETTLED)))
            val fall = span(q, OUT, LANDED).let { it * it }
            val hop = if (v.chance(40, salt = 3)) 8f * arc(span(q, LANDED + 0.01f, SETTLED)) else 0f
            // It slides past his cheek as it drops, so that it falls and lands in the dark beside his
            // feet and not as a smear down his belly.
            val out = ease(span(q, OUT, OUT + 0.11f))
            val at = Offset(
                mix(rig.mouth.x, CENTRE + d * 104f, out) + d * 24f * ease(creep),
                mix(rig.mouth.y + 14f + 12f * ease(span(q, 0f, OUT)), FEET - 1f - size * 0.8f * (1f - 0.5f * flat), fall) - hop,
            )
            val strength = ease(span(q, 0f, 0.04f)) * (1f - creep * creep)
            floorShadow(at.x, size * 1.3f * ease(span(q, OUT + 0.12f, LANDED)), MoPropShadow.copy(alpha = MoPropShadow.alpha * strength))
            stinkCloud(at, size, t, strength, flat, thick = 0.78f)
        }
    }

    override val ownsTheFloor get() = true
}

/** He dares a smile, green breath slips out of it, and he claps both mittens over it. It gets out above them all the same. */
private object HidingHisSmile : MoAct("stinky_hiding_his_smile", MoOccasion.Stinky) {
    private const val LOWERING = 0.12f
    private const val REALISING = 0.08f
    private const val CLAP = 0.10f

    private fun phase(t: Float) = cycle(t, 6f)

    private fun daring(v: MoVariant) = v.between(0.26f, 0.36f, salt = 4)

    /** How long he stays covered: what the other phases leave of the loop. */
    private fun covered(v: MoVariant) = 1f - LOWERING - REALISING - CLAP - daring(v)

    /** When the breath gets out of the smile. */
    private fun slip(v: MoVariant) = covered(v) + LOWERING + daring(v) * 0.75f

    /** The mitten that lies over the other one. */
    private fun upper(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // One over the other and a little apart: two arms that meet at one point below his eyes are a moustache.
    private fun cover(body: MoBody, side: Float, v: MoVariant): MoArm {
        val over = side == upper(v)
        val hand = body.mouth + Offset(side * 16f, if (over) -2f else 7f)
        return MoArm(Offset((hand.x - CENTRE) * side - body.shoulderHalf, hand.y - body.shoulderY), bend = if (over) 0.75f else 0.55f)
    }

    /** 1 while the mittens are up at his mouth, 0 while they hang. */
    private fun up(p: Float, v: MoVariant): Float =
        if (p > 1f - CLAP) ease(span(p, 1f - CLAP, 1f - CLAP + 0.06f)) else 1f - ease(span(p, covered(v), covered(v) + LOWERING))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val covered = covered(v)
        val tryFrom = covered + LOWERING
        val tryTo = tryFrom + daring(v)
        val up = up(p, v)
        val dart = ease(span(p, covered * 0.45f, covered * 0.5f)) * (1f - ease(span(p, covered * 0.72f, covered * 0.8f)))
        val side = if (v.chance(50, salt = 2)) 1f else -1f
        val trying = span(p, tryFrom, tryTo)
        val caught = p >= tryTo
        val idle = moIdle(t)
        val figure = MoBodies.of(body)

        // Up at what gets past his mittens, and then to the side: did anybody notice?
        val gaze = mix(Offset(0f, -0.3f), mix(Offset(0f, -0.5f), Offset(0.9f * side, 0.1f), dart), up)
        val mouth = when {
            up > 0.96f -> MoMouth.Hidden
            up > 0.6f -> MoMouth.Flat(width = 9f)
            p < tryFrom + 0.04f -> MoMouth.Flat(width = 10f)
            trying < 0.75f -> ease(span(trying, 0.12f, 0.75f)).let { MoMouth.Smile(width = mix(12f, 20f, it), depth = mix(6f, 13f, it)) }
            else -> MoMouth.Grin(open = 0.45f, tongue = false)
        }
        fun covering(arm: Float) = mix(MoArm.Down, cover(figure, arm, v), up)
        return idle.eyes(MoEye(gaze = gaze, iris = if (caught) 0.5f else 0.62f)).copy(
            brows = when {
                caught -> MoBrows(MoBrowKind.Worried, lift = 6f)
                p < tryFrom -> MoBrows(MoBrowKind.Worried, lift = mix(1f, 4f, up))
                else -> MoBrows(MoBrowKind.Raised, lift = 2f)
            },
            mouth = mouth,
            leftArm = covering(-1f),
            rightArm = covering(1f),
            armsInFront = true,
            squash = idle.squash - 0.02f * up - 0.04f * arc(span(p, 1f - CLAP, 1f - CLAP + 0.08f)),
            blinks = !caught,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val h = upper(v)
        val up = up(p, v)
        val covered = covered(v)
        val slip = slip(v)
        stinkBreath(
            rig.mouth + Offset(-h * 10f, 5f),
            Offset(CENTRE - h * 116f, rig.mouth.y - 12f),
            t,
            out = ease(span(p, slip, slip + 0.07f)),
            left = 0.85f * ease(span(p, slip + 0.07f, slip + 0.18f)),
            strength = 1f - ease(span(p, slip + 0.10f, slip + 0.19f)),
        )
        // Up the gap between his eyes, the one way past two mittens. It starts as they arrive and
        // dries up before they come down.
        val leaking = if (p > 0.5f) ease(span(p, 0.95f, 1f)) else 1f - ease(span(p, covered - 0.08f, covered - 0.01f))
        val seep = cycle(t, v.between(2f, 2.6f, salt = 3), offset = 0.45f)
        stinkBreath(
            rig.mouth + Offset(1f, 2f),
            rig.mouth - Offset(-1f, 92f),
            t,
            spread = 13f,
            out = ease(span(seep, 0f, 0.5f)),
            left = 0.8f * ease(span(seep, 0.4f, 1f)),
            strength = leaking * (1f - ease(span(seep, 0.6f, 0.96f))),
        )
        if (up > 0f) {
            grip(rig, -h)
            grip(rig, h)
        }
    }
}

/** He has clipped a clothes peg where a nose would be, against his own smell. It slips off into his mitten, and he clips it back on. */
private object PegWithNoNose : MoAct("stinky_peg_with_no_nose", MoOccasion.Stinky, setOf(MoBodyKind.Tall)) {
    private const val SLID = 0.46f
    private const val CAUGHT = 0.53f
    private const val LOOKED = 0.70f
    private const val CLIPPED = 0.82f
    private const val LETTING_GO = 0.88f
    private const val SLIDE = 9f

    /** From his mitten to the middle of the peg: lying across it, and held up by its jaws. */
    private val lying = Offset(0f, -15f)
    private val byItsJaws = Offset(0f, -21f)

    private fun phase(t: Float, v: MoVariant) = cycle(t, v.between(4.6f, 6f, salt = 3), offset = 0.08f)

    private fun catcher(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    /** Between his eyes, where a nose would be, and high enough to leave his mouth alone. */
    private fun home(body: MoBody) = Offset((body.leftEyeX + body.rightEyeX) / 2f, body.eyeY - 1f)

    /** Before his chest and beside his mouth, where what slips off his face lands. */
    private fun waiting(body: MoBody) = MoArm(Offset(48f - body.shoulderHalf, body.mouth.y + 34f - body.shoulderY), bend = 0.6f)

    private fun clipping(body: MoBody, c: Float): MoArm {
        val hand = home(body) - byItsJaws
        return MoArm(Offset((hand.x - CENTRE) * c - body.shoulderHalf, hand.y - body.shoulderY), bend = 0.9f)
    }

    /** 1 while the mitten is up at the peg, 0 while it waits below. */
    private fun up(p: Float) = ease(span(p, LOOKED, CLIPPED)) * (1f - ease(span(p, LETTING_GO, 1f)))

    private fun arm(body: MoBody, p: Float, c: Float): MoArm {
        val dip = 6f * arc(span(p, CAUGHT, CAUGHT + 0.07f))
        val hold = if (p < CAUGHT) MoHold.Around else MoHold.Pinched
        return mix(waiting(body), clipping(body, c), up(p)).let { it.copy(reach = it.reach + Offset(0f, dip), hold = hold) }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t, v)
        val c = catcher(v)
        val figure = MoBodies.of(body)
        val slide = span(p, 0f, SLID).let { it * it } * (1f - ease(span(p, LOOKED, CLIPPED)))
        // His eyes cross onto the peg while he wears it, and go down with it when it falls.
        val worn = if (p < SLID) 1f else ease(span(p, LOOKED + 0.03f, CLIPPED))
        val fallen = Offset(0.35f * c, 0.95f)
        val idle = moIdle(t, energy = 0.8f)
        fun eye(side: Float) = MoEye(
            gaze = mix(fallen, Offset(-0.9f * side, 0.1f + 0.4f * slide), worn),
            iris = if (p >= SLID && p < CAUGHT) 0.5f else 0.6f,
            lidDrop = 0.25f * ease(span(p, CAUGHT, CAUGHT + 0.03f)) * (1f - ease(span(p, LOOKED, LOOKED + 0.04f))),
        )
        val arm = arm(figure, p, c)
        return idle.copy(
            leftEye = eye(-1f),
            rightEye = eye(1f),
            brows = if (p >= CAUGHT && p < LOOKED) MoBrows(MoBrowKind.Flat) else MoBrows(MoBrowKind.Raised, lift = 4f - 3f * slide),
            mouth = when {
                p < SLID -> MoMouth.Smile(width = 12f, depth = 8f)
                p < CAUGHT -> MoMouth.Oh(size = 6f)
                p < CLIPPED -> MoMouth.Pout
                else -> MoMouth.Smile(width = 12f, depth = 8f)
            },
            leftArm = if (c < 0f) arm else MoArm.Down,
            rightArm = if (c > 0f) arm else MoArm.Down,
            armsInFront = true,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t, v)
        val c = catcher(v)
        val home = home(rig.body)
        val slid = home + Offset(0f, SLIDE)
        val hand = if (c < 0f) rig.leftHand else rig.rightHand
        val colours = v.of(
            listOf(MoPropWood to MoPropWoodDark, MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark),
            salt = 1,
        )
        stinkLines(Offset(CENTRE - c * 122f, rig.body.shoulderY - 34f), t, height = 76f)

        val (at, turn) = when {
            p < SLID -> {
                val slide = span(p, 0f, SLID).let { it * it }
                (home + Offset(0f, SLIDE * slide)) to 3f * wave(t, 0.9f) * (0.3f + slide)
            }
            p < CAUGHT -> {
                val fall = span(p, SLID, CAUGHT)
                // It tips off to the side, past the corner of his mouth.
                (mix(slid, hand + lying, fall * fall) + Offset(c * 12f * arc(fall), 0f)) to c * 80f * fall
            }
            p < CLIPPED -> up(p).let { (hand + mix(lying, byItsJaws, it)) to c * 80f * (1f - it) }
            else -> home to 0f
        }
        withTransform({ rotate(turn, at) }) { peg(at, colours.first, colours.second) }
        if (p >= CAUGHT) grip(rig, c)
    }

    /** A clothes peg, jaws down: they meet below its round spring, and above it the handles spread. */
    private fun DrawScope.peg(at: Offset, face: Color, ledge: Color) {
        for ((side, colour) in listOf(1f to ledge, -1f to face)) {
            shape(
                colour,
                at.x + side * 0.8f to at.y + 19f,
                at.x + side * 8f to at.y + 17f,
                at.x + side * 9f to at.y,
                at.x + side * 17f to at.y - 22f,
                at.x + side * 8f to at.y - 25f,
                at.x + side * 0.8f to at.y - 2f,
            )
        }
        drawCircle(MoPropSteel, 6.5f, at)
        drawCircle(MoPropInk, 2.6f, at)
    }
}

internal val stinkyActs1: List<MoAct> = listOf(
    BreathCheck,
    TipLeansAway,
    WhackAWisp,
    HeavySigh,
    HidingHisSmile,
    PegWithNoNose,
)
