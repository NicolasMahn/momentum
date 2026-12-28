package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoBubble
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameOuter
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoSmoke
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
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.emberGlow
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.smoke
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

/*
 * Cold, part one. He is a small slate drop hugging the last of his fire; everything here is quiet,
 * slow and sad, and the only warmth in any picture is something he cannot have.
 */

private val droplet = setOf(MoBodyKind.Droplet)

/**
 * Both mittens round the core, the pose he always comes back to. His fingertips stay apart and his thumbs in, for the yellow
 * between them is all the fire he has left.
 */
internal val coldHug = MoArm(Offset(-58f, 38f), bend = -0.55f, thumb = 0.2f)

/**
 * This arm on a droplet who is [facing] a side. He holds the core before him and looks past it: his shoulders go round with
 * his face, and his mitten stays where it is. On the side he looks to, his elbow drops, or that arm lies over his small mouth.
 */
internal fun MoArm.stayingPut(side: Float, facing: Float): MoArm = copy(
    reach = MoBodies.Droplet.reachTo(hand(MoBodies.Droplet, this, side), side, facing),
    bend = mix(bend, 0.45f, ease(side * facing / 26f)),
)

/** As far as he nods down to the core he holds. Any further and his mouth goes under it. */
private const val UNDER_HIS_NOSE = 4f

/** Eyes up at the viewer, the plea of every Cold act. */
private val atViewer = Offset(0f, -0.7f)

/**
 * His shiver, as a share of the one in `cold_hugging_the_core`. The kit already shakes every Cold
 * Mo once by itself, so an amount of 0 shakes him the other way and holds him truly still: the
 * moment of rest these acts are about.
 */
private fun shiver(t: Float, amount: Float): Float = wave(t, 0.11f) * 1.6f * (2f * amount - 1f)

/** The thin wisp off his flopped tip that every Cold act keeps. */
private fun DrawScope.tipSmoke(t: Float, rig: MoRig) = smoke(rig.tip + Offset(28f, 8f), cycle(t, 3.8f))

/** Where [p] is between [from] and [to], from 0 to 1, clamped. */
private fun along(p: Float, from: Float, to: Float): Float = ((p - from) / max(to - from, 1e-4f)).coerceIn(0f, 1f)

/** The same, eased. */
private fun span(p: Float, from: Float, to: Float): Float = ease(along(p, from, to))

/** Up and down again once while [p] crosses [from]..[to]. */
private fun bump(p: Float, from: Float, to: Float): Float = sin(along(p, from, to) * PI.toFloat())

/** He warms a mitten on the core and presses it under one eye; for a breath the shiver stops and he smiles. */
private object WarmMittenOnTheCheek : MoAct("cold_warm_mitten_on_the_cheek", MoOccasion.Cold, droplet, MoIntensity.Mild) {
    // Under the eye, not on it: the Cheek preset would cover the eye on this small body.
    private val cheek = MoArm(Offset(-51f, 2f), bend = 0.3f, thumb = 0.2f)

    /** Two halves of one 9.6 s loop, a hand each; the swap falls exactly where the half wraps. */
    private fun half(t: Float) = cycle(t, 9.6f, offset = 0.25f)

    private fun u(t: Float) = (half(t) * 2f).mod(1f)

    private fun side(t: Float, v: MoVariant): Float {
        val first = if (v.chance(50, salt = 1)) -1f else 1f
        return if (half(t) < 0.5f) first else -first
    }

    private fun relief(u: Float) = span(u, 0.42f, 0.48f) * (1f - span(u, 0.62f, 0.70f))

    /** Warmth dries his eyes. A tear wells up at [from], once it has worn off, and has run before the next mitten is there. */
    private fun tear(u: Float, from: Float): Float? = ((u - from).mod(1f) / 0.54f).takeIf { it < 1f }

    /** The arm that carries the warmth: from the core up to his cheek and back. */
    private fun arm(u: Float) = mix(coldHug, cheek, span(u, 0.30f, 0.42f) - span(u, 0.80f, 1f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val u = u(t)
        val side = side(t, v)
        val relief = relief(u)
        val rested = relief > 0.5f
        val active = arm(u)
        val farTearEscapes = v.chance(30, salt = 4)
        fun eye(on: Float, criesFrom: Float) = MoEye(
            shape = if (rested) MoEyeShape.Shut else MoEyeShape.Round,
            open = 1f - 1.8f * relief.coerceAtMost(0.5f),
            gaze = atViewer,
            lid = -0.3f,
            tear = if (farTearEscapes && on != side && u in 0.42f..0.80f) along(u, 0.42f, 0.80f) else tear(u, criesFrom),
        )
        return moIdle(t, energy = 0f).copy(
            leftEye = eye(on = -1f, criesFrom = 0.80f),
            rightEye = eye(on = 1f, criesFrom = 0.88f),
            brows = MoBrows(MoBrowKind.Worried, lift = 3f * relief),
            mouth = if (rested) MoMouth.Smile(width = 9f, depth = 9f) else MoMouth.Frown(),
            leftArm = if (side < 0f) active else coldHug,
            rightArm = if (side > 0f) active else coldHug,
            armsInFront = true,
            tilt = side * v.between(4f, 7f, salt = 3) * relief,
            squash = -0.02f * relief,
            shake = shiver(t, 1f - relief),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        tipSmoke(t, rig)
        // The mitten is as grey as the rest of him. That it is warm is the light it brings along from the core.
        val u = u(t)
        val warmth = span(u, 0.05f, 0.28f) * (1f - span(u, 0.62f, 0.78f))
        if (warmth <= 0f) return
        val side = side(t, v)
        // On his cheek, and clear of his smile.
        emberGlow(rig.hand(side) + Offset(side * 6f, -7f), 0.8f * warmth)
        grip(rig, side)
    }
}

/** One snowflake wobbles down toward his fire; he hunches over it and the flake melts on a mitten. */
private object OneSnowflake : MoAct("cold_one_snowflake", MoOccasion.Cold, droplet) {
    private val tight = MoArm(Offset(-61f, 34f), bend = -0.7f, thumb = 0.2f)

    /** Two 6 s flakes in one 12 s loop, one from each side; the side swaps where a flake wraps. */
    private fun half(t: Float) = cycle(t, 12f, offset = 0.2f)

    private fun f(t: Float) = (half(t) * 2f).mod(1f)

    private fun side(t: Float, v: MoVariant): Float {
        val first = if (v.chance(50, salt = 1)) -1f else 1f
        return if (half(t) < 0.5f) first else -first
    }

    /** Where it lands: the top of the mitten on its side, once he has tightened the hug. */
    private fun landing(side: Float) = Offset(CENTRE + side * 14f, 358f)

    private fun flake(f: Float, side: Float, v: MoVariant): Offset {
        val q = ease(f / 0.72f)
        val q4 = q * q * q * q
        // The twelfth power keeps it wide of the eye he turns to it until it is below, then it curls in.
        val curl = q4 * q4 * q4
        val wobble = v.between(6f, 14f, salt = 4)
        return Offset(
            CENTRE + side * (105f - 91f * curl) + sin(f * 9f) * wobble * (1f - q),
            20f + 338f * q,
        )
    }

    private fun hunch(f: Float) = span(f, 0.5f, 0.7f) * (1f - span(f, 0.82f, 0.97f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val f = f(t)
        val side = side(t, v)
        val q = ease(f / 0.72f)
        val hunch = hunch(f)
        val at = if (f < 0.72f) flake(f, side, v) else landing(side)
        // On the viewer at both ends of the flake, so the eyes never snap where one flake hands over to the next.
        val look = max(span(f, 0.78f, 0.90f), 1f - span(f, 0f, 0.08f))
        fun eye(eyeAt: Offset, tear: Float): MoEye {
            val toFlake = (at - eyeAt) / 80f
            val onFlake = Offset(toFlake.x.coerceIn(-1f, 1f), toFlake.y.coerceIn(-1f, 1f))
            return MoEye(gaze = mix(onFlake, atViewer, look), iris = mix(0.76f, 0.55f, q * (1f - look)), lid = -0.2f, tear = tear)
        }
        val breath = bump(f, 0.79f, 0.92f)
        val shape = MoBodies.of(body)
        // His whole face goes down with it, and comes up to the viewer once it has melted. The last bit down has to wait, or
        // the flake is before his eye.
        val facing = 0.19f * (at.x - CENTRE) * (1f - look)
        val nod = ((0.25f * (at.y - shape.eyeY)).coerceIn(-22f, 0f) + UNDER_HIS_NOSE * span(f, 0.66f, 0.74f)) * (1f - look)
        return moIdle(t, energy = 0f).copy(
            leftEye = eye(Offset(shape.leftEyeX, shape.eyeY), cycle(t, 3.4f)),
            rightEye = eye(Offset(shape.rightEyeX, shape.eyeY), cycle(t, 3.4f, offset = 0.5f)),
            brows = MoBrows(MoBrowKind.Worried, lift = 6f * q * (1f - look)),
            mouth = when {
                breath > 0.1f -> MoMouth.Oh(size = 3f + 2.5f * breath)
                // He holds his breath over the core while it lands.
                hunch > 0.2f -> MoMouth.Flat(width = 7f)
                else -> MoMouth.Frown()
            },
            leftArm = mix(coldHug, tight, hunch).stayingPut(-1f, facing),
            rightArm = mix(coldHug, tight, hunch).stayingPut(1f, facing),
            armsInFront = true,
            facing = facing,
            nod = nod,
            squash = -0.04f * hunch,
            tilt = -side * 2f * hunch,
            shake = shiver(t, 1f - 0.6f * hunch),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val f = f(t)
        val side = side(t, v)
        if (f in 0.74f..0.92f) {
            val p = along(f, 0.74f, 0.92f)
            val hand = if (side < 0f) rig.leftHand else rig.rightHand
            drop(hand + Offset(side * 2f, -12f + 26f * p), 4f, MoPropWater.copy(alpha = 1f - p * p))
        }
        tipSmoke(t, rig)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val f = f(t)
        val side = side(t, v)
        val colour = v.of(listOf(MoPropSky, MoPropSnow, MoPropMoon), salt = 2)
        val radius = 16f * v.between(0.85f, 1.2f, salt = 3)
        if (f < 0.78f) {
            // It joins the part of the fall he follows with his eyes while it is still high overhead.
            val approach = 1f - span(f, 0f, 0.36f)
            val at = flake(f, side, v) + Offset(0f, (picture.top - radius - 20f) * approach)
            snowflake(at, radius * (1f - along(f, 0.72f, 0.78f)), colour)
        }

    }

}

/** A snowflake with six forked arms. */
internal fun DrawScope.snowflake(at: Offset, radius: Float, colour: Color) {
    if (radius <= 0f) return
    for (arm in 0 until 6) {
        rotate(arm * 60f, at) {
            limb(at, at + Offset(0f, -radius), colour, radius * 0.16f)
            val fork = at + Offset(0f, -radius * 0.48f)
            for (side in listOf(-1f, 1f)) {
                limb(fork, fork + Offset(side * radius * 0.32f, -radius * 0.24f), colour, radius * 0.13f)
            }
        }
    }
}

/** A tickle builds into a sneeze that throws his whole body to one side and blows his wisp away; he checks the core in a fright. */
private object SneezeScare : MoAct("cold_sneeze_scare", MoOccasion.Cold, droplet) {
    private const val SNEEZE_O = 7f

    // Beside the core rather than above it, so the open mouth stays clear of the mittens.
    private val lifted = MoArm(Offset(-44f, 26f), bend = -0.4f)
    private val clamp = MoArm(Offset(-61f, 36f), bend = -0.6f)

    private fun period(v: MoVariant) = v.between(6.4f, 8f, salt = 1)

    // Opens in the middle of the sneeze: the build before it is only a face with its mouth open.
    private fun s(t: Float, v: MoVariant) = cycle(t, period(v), offset = 0.83f)

    private fun dir(v: MoVariant) = if (v.chance(50, salt = 2)) -1f else 1f

    /** The sneeze itself: out in an instant, and held for as long as the spray flies. */
    private fun sneeze(s: Float): Float = span(s, 0.80f, 0.815f) * (1f - span(s, 0.86f, 0.90f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = s(t, v)
        val dir = dir(v)
        val build = span(s, 0.55f, 0.80f)
        // He gasps his way up to it rather than gliding there.
        val gasp = build * (0.75f + 0.25f * pulse(s, 0.0625f))
        val stretch = gasp * (1f - span(s, 0.80f, 0.815f))
        val k = sneeze(s)
        val liftedBy = build * (1f - span(s, 0.86f, 0.89f))
        val clampedBy = span(s, 0.86f, 0.89f) * (1f - span(s, 0.94f, 1f))
        val arm = MoArm(
            coldHug.reach + (lifted.reach - coldHug.reach) * liftedBy + (clamp.reach - coldHug.reach) * clampedBy,
            coldHug.bend + (lifted.bend - coldHug.bend) * liftedBy + (clamp.bend - coldHug.bend) * clampedBy,
            thumb = coldHug.thumb,
        )
        val calm = span(s, 0.96f, 1f)
        val up = build * (1f - calm)
        val eye = when {
            k > 0.3f -> MoEye(shape = MoEyeShape.Happy)
            s < 0.55f -> MoEye(gaze = atViewer)
            s < 0.82f -> MoEye(gaze = mix(atViewer, Offset(0f, -0.9f), build), open = 1f - 0.55f * build, lid = -0.2f * build)
            else -> MoEye(iris = mix(0.5f, 0.76f, calm), scale = mix(1.05f, 1f, calm), gaze = mix(Offset(0f, 0.9f), atViewer, calm))
        }
        val afterSneeze = (s + 0.07f).mod(1f)
        // The tickle tips his head back, the sneeze throws it round to the side, and then he looks down at his core.
        val facing = dir * (12f * stretch + 31f * k)
        val fright = span(s, 0.86f, 0.90f) * (1f - calm)
        return moIdle(t, energy = 0f).copy(
            leftEye = eye.copy(tear = along(afterSneeze, 0f, 0.40f)),
            rightEye = eye.copy(tear = along(afterSneeze, 0.21f, 0.62f)),
            brows = when {
                k > 0.3f -> MoBrows(MoBrowKind.Angry, lift = -2f)
                up > 0.5f -> MoBrows(MoBrowKind.Raised, lift = 8f * up)
                else -> MoBrows(MoBrowKind.Worried, lift = 8f * up)
            },
            mouth = when {
                s < 0.55f || s >= 0.98f -> MoMouth.Frown()
                // The Droplet's mouth sits right over the core, so even a big O stays modest:
                // any larger and it would join the top of the core at its brightest.
                else -> MoMouth.Oh(size = (4f + 5f * stretch + 5f * k).coerceAtMost(SNEEZE_O))
            },
            leftArm = arm.stayingPut(-1f, facing),
            rightArm = arm.stayingPut(1f, facing),
            armsInFront = true,
            facing = facing,
            nod = -20f * stretch - 6f * k + UNDER_HIS_NOSE * fright,
            sway = dir * (24f * k - 14f * stretch),
            flare = 8f * stretch,
            tilt = dir * (9f * k - 6f * stretch),
            squash = 0.06f * stretch - 0.09f * k,
            // He comes up on his toes with the tickle, and the sneeze throws one foot off the floor.
            legs = MoLegs(left = foot(-1f, dir, stretch, k), right = foot(1f, dir, stretch, k), turned = dir * 0.15f),
            hips = Offset(dir * 6f * k, -5f * stretch),
            shake = shiver(t, 1f - 0.7f * stretch) + wave(t, 0.05f) * 2.5f * k,
        )
    }

    private fun foot(side: Float, dir: Float, stretch: Float, sneeze: Float) = if (side == dir) {
        MoLeg(roll = -22f * stretch)
    } else {
        MoLeg(lift = 15f * sneeze, swing = 10f * sneeze, roll = -22f * stretch - 10f * sneeze)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = s(t, v)
        val dir = dir(v)
        // The sneeze takes the wisp with it, and it is a while before he smokes again.
        val wisp = span(s, 0.02f, 0.30f) * (1f - span(s, 0.80f, 0.815f))
        smoke(rig.tip + Offset(28f, 8f), cycle(t, 3.8f), strength = wisp)

        val k = sneeze(s)
        if (k <= 0f) return
        // Out to the side and past his arm: straight down it would be a breath to rekindle the core.
        val lips = rig.mouth + Offset(dir * 6f, 4f)
        val aim = lips + Offset(dir * 142f, -26f)
        breath(lips, aim, t, k)
        val drops = 6 + v.pick(3, salt = 3)
        for (index in 0 until drops) {
            val flight = cycle(t, 0.36f, offset = index * 0.62f)
            val fan = -78f + 74f * index / (drops - 1)
            val at = lips + Offset(dir * (30f + 112f * flight), fan * flight + 22f * flight * flight)
            drop(at, 6f + index % 2 * 2.5f, MoPropWater.copy(alpha = k * ease(flight * 6f) * (1f - flight * flight * flight)))
        }
    }

    /**
     * His own smoke, knocked off his tip in one piece and drifting away: this is what he checks his
     * core for. It is not his any more, so it does not come back upright with him.
     */
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val dir = dir(v)
        // Where his tip is at the height of the sneeze, leaning over with all of him.
        val brokeOff = Offset(if (dir > 0f) 200f else 62f, 160f)
        val gone = (s(t, v) - 0.805f).mod(1f) / 0.24f
        puffAway(brokeOff, brokeOff + Offset(dir * 46f, -96f), gone, size = 20f, colour = MoSmoke)
    }
}

/** A thought puff floats above him with something warm in it, a fire, the sun or a hot drink; he gazes up at it, still. */
private object DreamingOfFire : MoAct("cold_dreaming_of_fire", MoOccasion.Cold, droplet, MoIntensity.Mild) {
    private const val PUFF_X = 10f
    private const val PUFF = 66f

    private fun d(t: Float) = cycle(t, 8f, offset = 0.3f)

    /** The shiver that runs through him and thins the dream, once a loop. */
    private fun fade(d: Float) = span(d, 0.70f, 0.78f) * (1f - span(d, 0.88f, 0.98f))

    private fun height(t: Float, v: MoVariant) = v.between(76f, 100f, salt = 3) + 3f * wave(t, 5f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = d(t)
        val fade = fade(d)
        val eye = MoEye(gaze = mix(Offset(-0.6f, -0.8f), atViewer, fade), lid = -0.45f, lidDrop = 0.15f * (1f - fade))
        // Up at the dream, and back to the viewer when it thins out.
        val facing = mix(-27f, 0f, fade)
        return moIdle(t, energy = 0f).copy(
            leftEye = eye.copy(tear = if (d in 0.72f..0.98f) along(d, 0.72f, 0.98f) else null),
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f),
            mouth = MoMouth.Frown(width = 7f + 4f * fade),
            leftArm = coldHug.stayingPut(-1f, facing),
            rightArm = coldHug.stayingPut(1f, facing),
            armsInFront = true,
            facing = facing,
            nod = mix(-24f, 0f, fade),
            squash = -0.03f * pulse(t, 4f),
            tilt = -2f,
            shake = shiver(t, fade),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val d = d(t)
        val fade = fade(d)
        val scale = 1f - 0.45f * fade
        val h = height(t, v)
        // Opaque, or the three circles of the puff would show through one another.
        val cloud = v.of(listOf(MoBubble.copy(alpha = 1f), MoPropMoon, MoPropSnow), salt = 2)
        drawCircle(cloud, 7f * scale, Offset(64f, h + 110f))
        drawCircle(cloud, 12f * scale, Offset(42f, h + 80f))
        val centre = Offset(PUFF_X, h)
        puff(centre, PUFF * scale, cloud)
        val dream = 1.65f * scale * (1f - 0.5f * fade)
        when (v.pick(3, salt = 1)) {
            0 -> flameTongue(centre + Offset(wave(t, 0.47f) * 2f, 20f * dream), 16f * dream * (1f + 0.1f * wave(t, 0.31f)), MoFlameOuter, MoFlameBelly)
            1 -> sun(centre, dream, t)
            else -> mug(centre + Offset(-4f * dream, 5f * dream), dream, t)
        }
    }

    private fun DrawScope.sun(at: Offset, size: Float, t: Float) {
        val turn = cycle(t, 18f) * 2f * PI.toFloat()
        for (index in 0..5) {
            val angle = turn + index * PI.toFloat() / 3f
            val ray = Offset(cos(angle), sin(angle))
            limb(at + ray * (19f * size), at + ray * (27f * size), MoPropGoldDark, 4.5f * size)
        }
        drawCircle(MoPropGold, 15f * size, at)
    }

    private fun DrawScope.mug(at: Offset, size: Float, t: Float) {
        // An open handle: a solid stub on the side of it is the handle of a saucepan.
        curve(at + Offset(11f, -6f) * size, at + Offset(32f, -3f) * size, at + Offset(11f, 9f) * size, MoPropRedDark, 4.5f * size)
        chunk(at + Offset(0f, 2f * size), 26f * size, 25f * size, MoPropRed, MoPropRedDark, corner = 6f * size)
        steam(at + Offset(0f, -13f * size), t, height = 17f * size, colour = MoPropGreyDark)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) = tipSmoke(t, rig)
}

/** A campfire is laid beside him and nothing burns in it; he holds a mitten out over it anyway. */
private object UnlitCampfire : MoAct("cold_unlit_campfire", MoOccasion.Cold, droplet) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    /** The fire's centre: as far out as his mitten reaches over it. */
    private fun fireX(v: MoVariant) = CENTRE + side(v) * 154f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val g = cycle(t, 6.4f)
        val hold = v.between(0.30f, 0.45f, salt = 5)
        // He looks over at the wood and leans in after his mitten, as if it might have caught by now.
        val onLogs = span(g, hold, hold + 0.15f) * (1f - span(g, 0.85f, 1f))
        val eye = MoEye(gaze = mix(atViewer, Offset(side * 0.9f, 0.6f), onLogs), lid = -0.3f)
        val farHeel = MoLeg(roll = -16f * onLogs)
        // His face goes over to the wood with him, and comes back to say that it is still cold.
        val facing = side * mix(14f, 35f, onLogs)
        // High enough that the night shows between his mitten and the wood: resting on it, he leans on a stool.
        val overTheWood = Offset(CENTRE + side * (142f + wave(t, 0.13f) * 1.5f), 318f + 4f * onLogs + wave(t, 0.17f))
        val warming = MoArm(MoBodies.Droplet.reachTo(overTheWood, side, facing), bend = 0.05f, inFront = false, thumb = 0.2f)
        val hugging = coldHug.stayingPut(-side, facing)
        return moIdle(t, energy = 0f).copy(
            leftEye = if (side < 0f) eye.copy(tear = cycle(t, 3.2f)) else eye,
            rightEye = if (side > 0f) eye.copy(tear = cycle(t, 3.2f)) else eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f * (1f - onLogs)),
            mouth = MoMouth.Frown(),
            leftArm = if (side < 0f) warming else hugging,
            rightArm = if (side > 0f) warming else hugging,
            armsInFront = true,
            facing = facing,
            nod = 12f * onLogs,
            tilt = side * (3f + 2f * onLogs),
            hips = Offset(side * (3f + 5f * onLogs), 0f),
            legs = (if (side < 0f) MoLegs(right = farHeel) else MoLegs(left = farHeel)).copy(turned = side * 0.3f),
            shake = shiver(t, 1f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val cx = fireX(v)
        floorShadow(cx, 62f, MoPropShadow)
        // Laid crosswise and low, with the ends sticking out past one another as in every picture of a campfire.
        val logs = listOf(Pair(-44f, 34f), Pair(44f, -34f), Pair(-16f, 20f), Pair(18f, -14f))
        for ((index, log) in logs.take(3 + v.pick(2, salt = 2)).withIndex()) {
            val (foot, top) = log
            val from = Offset(cx + foot, 414f)
            val to = Offset(cx + top, if (index < 2) 380f else 372f)
            limb(from + Offset(0f, 4f), to + Offset(0f, 4f), MoPropWoodDark, 16f)
            limb(from, to, MoPropWood, 16f)
            drawCircle(MoPropSand, 7f, to)
            drawCircle(MoPropWood, 3f, to)
        }
        // Nobody has lit this wood for so long that it has a leaf again. Green, because an orange fleck would be an ember.
        if (v.chance(40, salt = 4)) {
            val twig = Offset(cx - 34f, 372f)
            limb(twig, twig + Offset(-5f, -13f), MoPropGreen, 4f)
            for ((out, turn) in listOf(-1f to -34f, 1f to 28f)) {
                val leaf = twig + Offset(-5f, -13f)
                rotate(turn, leaf) { oval(leaf + Offset(out * 10f, -2f), 11f, 5.5f, MoPropLeaf) }
            }
        }
        val stones = 5 + v.pick(2, salt = 3)
        for (index in 0 until stones) {
            val x = cx - 50f + 100f * index / (stones - 1)
            oval(Offset(x, 420f), 12f, 8f, MoPropGreyDark)
            oval(Offset(x, 417f), 12f, 7.5f, MoPropGrey)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) = tipSmoke(t, rig)

    override val ownsTheFloor get() = true
}

/** A snail with a lit window in its shell crawls past behind him, and his eyes follow the warm light. */
private object SnailWithALitWindow : MoAct("cold_snail_with_a_lit_window", MoOccasion.Cold, droplet, MoIntensity.Mild) {
    private const val SIZE = 1.6f

    /** How far from the middle of its way the lit window goes behind him. */
    private const val HIDDEN = 0.12f

    // Opens with the snail beside him, before he covers any of it.
    private fun c(t: Float) = cycle(t, 24f, offset = 0.2f)

    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun watch(c: Float) = span(c, 0.10f, 0.125f) * (1f - span(c, 0.85f, 0.875f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = c(t)
        val watch = watch(c)
        val across = dir(v) * (2f * c - 1f)
        // Behind him the light is gone: he looks at the viewer, and finds it again on his other side.
        val follows = watch * ease((abs(across) - HIDDEN) / 0.08f)
        val eye = MoEye(gaze = mix(atViewer, Offset(sign(across) * 0.7f, 0.7f), follows), lid = -0.3f)
        val facing = sign(across) * 25f * follows
        return moIdle(t, energy = 0f).copy(
            leftEye = eye.copy(tear = cycle(t, 3.4f)),
            rightEye = eye.copy(tear = cycle(t, 3.4f, offset = 0.5f)),
            brows = MoBrows(MoBrowKind.Worried, lift = 3f * follows),
            mouth = MoMouth.Frown(),
            leftArm = coldHug.stayingPut(-1f, facing),
            rightArm = coldHug.stayingPut(1f, facing),
            armsInFront = true,
            facing = facing,
            tilt = sign(across) * 2f * follows,
            shake = shiver(t, 1f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) = tipSmoke(t, rig)

    // Behind him: he is so small that a snail in front of him hides his core, the one warm thing he has.
    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) =
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            val dir = dir(v)
            val margin = 44f * SIZE
            val x = mix(picture.left - margin, picture.right + margin, if (dir > 0f) c(t) else 1f - c(t))
            // Never red: the only fire in the picture is his core.
            val (shell, shellDark) = v.of(
                listOf(MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropBlue to MoPropBlueDark),
                salt = 2,
            )
            // Drawn crawling to the right, with the floor under its middle at the origin.
            withTransform({ translate(x, FEET); scale(dir * SIZE, SIZE, Offset.Zero) }) {
                snail(t, shell, shellDark, twoWindows = v.chance(35, salt = 3), smoking = v.chance(75, salt = 4))
            }
        }

    private fun DrawScope.snail(t: Float, shell: Color, shellDark: Color, twoWindows: Boolean, smoking: Boolean) {
        oval(Offset.Zero, 32f, 4f, MoPropShadow)
        // The head reaches out first and the tail gathers after it, which is how a snail moves.
        val head = 23f + 5f * pulse(t, 1.6f)
        val tail = -27f + 5f * pulse(t - 0.4f, 1.6f)
        limb(Offset(tail, -5f), Offset(head, -5f), MoPropSand, 10f)
        limb(Offset(head, -5f), Offset(head + 1f, -15f), MoPropSand, 11f)
        val nod = wave(t, 1.6f) * 2f
        for ((root, tip) in listOf(-2f to -4f, 4f to 8f)) {
            val eye = Offset(head + tip + nod, -31f)
            limb(Offset(head + root, -17f), eye, MoPropSand, 3f)
            drawCircle(MoPropWhite, 3.8f, eye)
            drawCircle(MoPropInk, 2.2f, eye + Offset(0.8f, 0f))
        }
        val chimney = Offset(-13f, -42f)
        block(chimney, 8f, 14f, shellDark, corner = 2f)
        if (smoking) {
            for (index in 0..1) {
                val rise = cycle(t, 1.8f, offset = index * 0.5f)
                puff(chimney + Offset(-4f * rise, -10f - 20f * rise), 4f + 3.5f * rise, MoPropGrey.copy(alpha = 0.8f * (1f - rise)))
            }
        }
        val centre = Offset(-4f, -25f)
        drawCircle(shellDark, 19f, centre + Offset(0f, 2.5f))
        drawCircle(shell, 19f, centre)
        if (twoWindows) {
            for (dx in listOf(-7f, 7f)) litWindow(centre + Offset(dx, 0f), 10f, shellDark)
        } else {
            litWindow(centre, 17f, shellDark)
        }
    }

    /** A window with a cross in it. Without one it is only a yellow square on a shell. */
    private fun DrawScope.litWindow(at: Offset, size: Float, frame: Color) {
        block(at, size, size * 1.1f, MoPropYellow, corner = 2f)
        limb(at + Offset(0f, -size * 0.45f), at + Offset(0f, size * 0.45f), frame, 1.8f)
        limb(at + Offset(-size * 0.4f, 0f), at + Offset(size * 0.4f, 0f), frame, 1.8f)
    }

    override val ownsTheFloor get() = true
}

internal val coldActs1: List<MoAct> = listOf(
    WarmMittenOnTheCheek,
    OneSnowflake,
    SneezeScare,
    DreamingOfFire,
    UnlitCampfire,
    SnailWithALitWindow,
)
