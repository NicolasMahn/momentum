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
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grippingMitten
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/*
 * A task with the teeth motif is neglected and it shows: his breath has turned green (MoStink.kt). These are the small and
 * middling ways he notices, hides it, or is let down by it. Every act runs on one master cycle cut into
 * phases, and each phase ends in the pose the next one starts from, so the loop has no seam.
 */

/** How far [x] has come from [from] to [to], held at 0 before and at 1 after. */
private fun span(x: Float, from: Float, to: Float): Float =
    if (to - from < 1e-4f) (if (x >= to) 1f else 0f) else ((x - from) / (to - from)).coerceIn(0f, 1f)

private fun mix(a: Float, b: Float, k: Float): Float = a + (b - a) * k

private fun mix(a: Offset, b: Offset, k: Float): Offset = Offset(mix(a.x, b.x, k), mix(a.y, b.y, k))

private fun mix(a: MoArm, b: MoArm, k: Float): MoArm = MoArm(mix(a.reach, b.reach, k), mix(a.bend, b.bend, k))

/** Half a sine over [x] from 0 to 1: up and back down once. */
private fun arc(x: Float): Float = sin(x.coerceIn(0f, 1f) * PI.toFloat())

/** Where an arm's hand ends up on [body], in the space `held` draws in. */
private fun handOf(body: MoBody, arm: MoArm, side: Float): Offset =
    Offset(CENTRE + side * (body.shoulderHalf + arm.reach.x), body.shoulderY + arm.reach.y)

/** He breathes into a mitten held up to his mouth, sniffs, and after a beat of nothing his own breath knocks him back. */
private object BreathCheck : MoAct("stinky_breath_check", MoOccasion.Stinky) {
    private const val HUFF = 0.24f
    private const val SNIFFED = 0.42f
    private const val SHAKE_OFF = 0.78f

    private fun phase(t: Float) = cycle(t, 5.6f, offset = 0.12f)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** The end of the beat in which nothing happens yet. */
    private fun hit(v: MoVariant) = SNIFFED + v.between(0.04f, 0.09f, salt = 4)

    // Level with his mouth, and only as close to it as leaves the breath between them to be seen.
    private fun cupped(body: MoBody) = MoArm(Offset(66f - body.shoulderHalf, body.mouth.y - body.shoulderY + 12f), bend = 0.7f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val s = side(v)
        val hit = hit(v)
        val recoil = ease(span(p, hit, hit + 0.05f)) * (1f - ease(span(p, SHAKE_OFF, 0.93f)))
        val checking = mix(cupped(MoBodies.of(body)), MoArm.Out, ease(span(p, hit, hit + 0.04f)) * (1f - ease(span(p, SHAKE_OFF + 0.03f, 0.97f))))
        val idle = moIdle(t, energy = 0.8f)
        val sniffs = arc(span(p, 0.27f, 0.33f)) + arc(span(p, 0.34f, 0.40f))

        val face = when {
            p < SNIFFED -> idle.eyes(MoEye(gaze = Offset(0.95f * s, 0.55f))).copy(
                brows = MoBrows(MoBrowKind.Raised, lift = 2f + 2f * sniffs),
                mouth = if (p < HUFF) MoMouth.Oh(size = 9f) else MoMouth.Flat(width = 8f),
            )
            p < hit -> idle.eyes(MoEye(iris = 0.5f)).copy(brows = MoBrows(MoBrowKind.Flat), mouth = MoMouth.Flat(width = 8f), blinks = false)
            p < SHAKE_OFF -> idle.eyes(if (v.chance(50, salt = 3)) MoEye(shape = MoEyeShape.Spiral) else MoEye(iris = 0.3f, scale = 1.05f)).copy(
                brows = MoBrows(MoBrowKind.Worried, lift = 5f),
                mouth = MoMouth.Wavy,
                blinks = false,
            )
            else -> idle.eyes(MoEye(gaze = Offset(0.9f * s, 0.25f), lidDrop = 0.3f * (1f - span(p, 0.94f, 1f)))).copy(
                brows = MoBrows(MoBrowKind.Flat),
                mouth = MoMouth.Pout,
            )
        }
        return face.copy(
            leftArm = if (s < 0f) checking else MoArm.Down,
            rightArm = if (s > 0f) checking else MoArm.Down,
            armsInFront = true,
            sway = idle.sway - 14f * s * recoil,
            // He is knocked flat for a moment and then holds a smaller slump.
            squash = idle.squash + 0.012f * sniffs - recoil * (0.02f + 0.03f * (1f - ease(span(p, hit + 0.04f, hit + 0.16f)))),
            tilt = mix(3f * s, -7f * s, recoil),
            offset = Offset(-8f * s * recoil, 0f),
            shake = if (p >= SHAKE_OFF) wave(t, 0.09f) * 2f * (1f - span(p, SHAKE_OFF, 1f)) else 0f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val s = side(v)
        val hit = hit(v)
        val palm = handOf(rig.body, cupped(rig.body), s)
        val huff = 1f - ease(span(p, HUFF - 0.04f, HUFF + 0.03f))
        stinkBreath(rig.mouth + Offset(s * 5f, 4f), palm - Offset(s * 6f, 4f), t, spread = 17f, out = ease(span(p, 0f, 0.08f)), strength = huff)
        // It gathers in his palm and spills over it, and once it has hit him it drifts off.
        val gone = span(p, hit, hit + 0.2f)
        val size = v.between(17f, 21f, salt = 2) * ease(span(p, 0.04f, HUFF - 0.04f))
        stinkCloud(palm + Offset(s * (16f + 14f * gone), 2f - 26f * gone), size, t, strength = 1f - ease(gone))
        if (p < hit) grippingMitten(rig, s)
    }
}

/** His own breath seeps out and rises beside his face, and his flame tip leans hard the other way to get clear. */
private object TipLeansAway : MoAct("stinky_tip_leans_away", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    // A quarter period ahead, so t = 0 is an extreme: the smell fully up, the tip as far away as it goes.
    private fun swing(t: Float) = wave(t + 1.75f, 7f)

    private fun startSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** Where the tip is, from -1 to 1 times the start side: it snaps across and rests at both ends. */
    private fun lean(t: Float) = -(2f * ease(0.5f + swing(t) * 1.6f) - 1f)

    /** How much smell there is: none while the swing passes zero, so it changes sides without crossing his face. */
    private fun there(t: Float) = ease(abs(swing(t)) * 2.4f - 0.2f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.7f)
        val lean = lean(t) * startSide(v)
        val hurry = 1f - abs(lean(t))
        val gaze = if (v.chance(30, salt = 4)) Offset(lean * 0.55f, -0.9f) else Offset(-lean * 0.9f, -0.2f)
        return idle.eyes(MoEye(gaze = gaze, iris = 0.7f)).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 3f * hurry),
            mouth = if (there(t) > 0.1f) MoMouth.Oh(size = 4f + 3f * there(t)) else MoMouth.Pout,
            sway = idle.sway * 0.3f + lean * v.between(30f, 40f, salt = 3),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = startSide(v) * if (swing(t) >= 0f) 1f else -1f
        val there = there(t)
        val beside = Offset(CENTRE + side * 120f, rig.mouth.y - 10f)
        stinkBreath(rig.mouth + Offset(side * 4f, 4f), beside, t, out = there, strength = there)
        stinkLines(beside - Offset(0f, 14f), t, height = v.between(84f, 100f, salt = 2) * there, strength = there)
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
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 2f * dart),
            mouth = MoMouth.Smile(width = 21f, depth = 8f),
            // Elbows tucked in along his sides, which leaves the space under each mitten to the smell.
            leftArm = MoArm(reach(k, -1f, v), bend = -0.3f),
            rightArm = MoArm(reach(k, 1f, v), bend = -0.3f),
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
        }
    }
}

/** He sighs, and the sigh is a green cloud so heavy that it drops to the floor and crawls away. */
private object HeavySigh : MoAct("stinky_heavy_sigh", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val OUT = 0.20f
    private const val LANDED = 0.44f
    private const val SETTLED = 0.52f

    /** The life of sigh [index], from 0 to 1. Two share the loop, half a life apart. The first frame is one on its way out. */
    private fun life(t: Float, v: MoVariant, index: Int) = cycle(t, v.between(5f, 6f, salt = 4), offset = 0.13f + 0.5f * index)

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun watching(q: Float, d: Float) = Offset(0.9f * d * ease(span(q, OUT - 0.08f, OUT + 0.04f)), 0.3f + 0.7f * ease(span(q, OUT, LANDED)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val young = minOf(life(t, v, 0), life(t, v, 1))
        val sigh = arc(span(young, 0f, OUT + 0.06f))
        // His eyes close for the sigh, and under the closed lids they move on to the new cloud.
        val gaze = watching(if (young >= 0.06f) young else young + 0.5f, direction(v))
        val idle = moIdle(t, energy = 0.6f)
        return idle.eyes(MoEye(gaze = gaze, lid = -0.3f, open = 1f - 0.92f * arc(span(young, 0f, 0.15f)))).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 3f * sigh),
            mouth = if (young < OUT) MoMouth.Oh(size = 3f + 6f * arc(span(young, 0f, OUT))) else MoMouth.Frown(width = 10f),
            squash = idle.squash - 0.03f * sigh,
            flare = -8f * sigh,
            // Room on the floor for the cloud to spread.
            offset = Offset(-14f * direction(v), 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val full = v.between(19f, 23f, salt = 2)
        val d = direction(v)
        val beside = Offset(CENTRE + d * 114f, rig.mouth.y + 14f)
        for (index in 0..1) {
            val q = life(t, v, index)
            val creep = span(q, SETTLED, 1f)
            val size = full * ease(span(q, 0.05f, OUT)) * mix(1f, 0.75f, creep)
            val flat = ease(span(q, LANDED - 0.02f, LANDED + 0.03f))
            val fall = span(q, OUT, LANDED).let { it * it }
            val hop = if (v.chance(40, salt = 3)) 8f * arc(span(q, LANDED + 0.01f, SETTLED)) else 0f
            val at = Offset(beside.x + d * 16f * ease(creep), mix(beside.y, FEET - 2f - size * 0.45f, fall) - hop)
            stinkCloud(at, size, t, strength = 1f - creep * creep, flat = flat)
            stinkBreath(
                rig.mouth + Offset(d * 4f, 5f),
                beside,
                t,
                out = ease(span(q, 0f, 0.07f)),
                strength = 1f - ease(span(q, OUT - 0.05f, OUT + 0.02f)),
            )
        }
    }

    override val ownsTheFloor get() = true
}

/** He dares a smile, green breath slips out of it, and his mitten claps over it again. */
private object HidingHisSmile : MoAct("stinky_hiding_his_smile", MoOccasion.Stinky) {
    private const val LOWERING = 0.12f
    private const val REALISING = 0.08f
    private const val CLAP = 0.10f

    private fun phase(t: Float) = cycle(t, 6f)

    private fun daring(v: MoVariant) = v.between(0.26f, 0.36f, salt = 4)

    /** How long he stays covered: what the other phases leave of the loop. */
    private fun covered(v: MoVariant) = 1f - LOWERING - REALISING - CLAP - daring(v)

    /** When the breath gets out of the smile. */
    private fun slip(v: MoVariant) = covered(v) + LOWERING + daring(v) * 0.8f

    // One mitten: two arms that meet at his mouth are a moustache.
    private fun hand(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun cover(body: MoBody, side: Float) =
        MoArm(Offset((body.mouth.x - CENTRE) * side - body.shoulderHalf, body.mouth.y - body.shoulderY + 3f), bend = 0.7f)

    /** 1 while the mitten is up at his mouth, 0 while it hangs. */
    private fun up(p: Float, v: MoVariant): Float =
        if (p > 1f - CLAP) ease(span(p, 1f - CLAP, 1f - CLAP + 0.06f)) else 1f - ease(span(p, covered(v), covered(v) + LOWERING))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val covered = covered(v)
        val tryFrom = covered + LOWERING
        val tryTo = tryFrom + daring(v)
        val up = up(p, v)
        val h = hand(v)
        val dart = ease(span(p, covered * 0.45f, covered * 0.5f)) * (1f - ease(span(p, covered * 0.72f, covered * 0.8f)))
        val side = if (v.chance(50, salt = 2)) 1f else -1f
        val trying = span(p, tryFrom, tryTo)
        val caught = p >= tryTo
        val idle = moIdle(t)

        val gaze = mix(Offset(0f, -0.3f), mix(Offset(-0.5f * h, 0.3f), Offset(0.9f * side, 0.1f), dart), up)
        val mouth = when {
            up > 0.96f -> MoMouth.Hidden
            up > 0.6f -> MoMouth.Flat(width = 9f)
            p < tryFrom + 0.04f -> MoMouth.Flat(width = 10f)
            trying < 0.8f -> ease(span(trying, 0.12f, 0.8f)).let { MoMouth.Smile(width = mix(12f, 20f, it), depth = mix(6f, 13f, it)) }
            else -> MoMouth.Grin(open = 0.45f, tongue = false)
        }
        val covering = mix(MoArm.Down, cover(MoBodies.of(body), h), up).copy(warm = up)
        return idle.eyes(MoEye(gaze = gaze, iris = if (caught) 0.5f else 0.62f)).copy(
            brows = when {
                caught -> MoBrows(MoBrowKind.Worried, lift = 6f)
                p < tryFrom -> MoBrows(MoBrowKind.Worried, lift = mix(1f, 4f, up))
                else -> MoBrows(MoBrowKind.Raised, lift = 2f)
            },
            mouth = mouth,
            leftArm = if (h < 0f) covering else MoArm.Down,
            rightArm = if (h > 0f) covering else MoArm.Down,
            armsInFront = true,
            squash = idle.squash - 0.02f * up - 0.04f * arc(span(p, 1f - CLAP, 1f - CLAP + 0.08f)),
            blinks = !caught,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val h = hand(v)
        val up = up(p, v)
        val covered = covered(v)
        val slip = slip(v)
        // It gets out of the smile, goes on seeping past the mitten, and dries up before that comes down.
        val out = if (p < covered) 1f else ease(span(p, slip, slip + 0.06f))
        val strength = if (p < covered) 1f - ease(span(p, covered - 0.08f, covered - 0.01f)) else 1f
        val beside = Offset(CENTRE - h * 116f, rig.mouth.y - 4f)
        stinkBreath(rig.mouth + Offset(-h * 6f * up, 5f), beside, t, spread = mix(22f, 18f, up), out = out, strength = strength)
        stinkLines(beside - Offset(0f, 12f), t, height = 54f * out, strength = strength * out, strands = 2 + v.pick(2, salt = 3))
        if (up > 0f) grippingMitten(rig, h, warm = up)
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
        return mix(waiting(body), clipping(body, c), up(p)).let { it.copy(reach = it.reach + Offset(0f, dip)) }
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
        if (p >= CAUGHT) grippingMitten(rig, c)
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
