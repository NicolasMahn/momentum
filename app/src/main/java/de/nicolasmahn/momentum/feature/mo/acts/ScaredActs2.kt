package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoCoin
import de.nicolasmahn.momentum.core.ui.theme.MoCoinLedge
import de.nicolasmahn.momentum.core.ui.theme.MoCoinShine
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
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
import de.nicolasmahn.momentum.feature.mo.MoPalettes
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.flopped
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * More of the streak being in danger: small frights that show in his hands and his eyes before they
 * show anywhere else. Only the draught takes him over.
 */

/** A mitten that comes to rest on the cheek of its own [side], beside his mouth and clear of his eye, on a Mo who is [facing] any way. */
internal fun MoBody.onHisCheek(side: Float, facing: Float, nod: Float = 0f): MoArm {
    val cheek = seen(Offset(CENTRE + side * (shoulderHalf - 9f), shoulderY - 4f), 6f, facing, nod).at
    return MoArm(reachTo(cheek, side, facing), bend = 0.8f, thumb = 0f)
}

/** His streak stands beside him as a swaying tower of coins, and he does not dare to steady it. */
private object CoinTower : MoAct("scared_the_coin_tower", MoOccasion.Scared, intensity = MoIntensity.Mild) {
    private const val PITCH = 12f
    private const val SWAY = 3.4f

    // A full stack reaches his shoulder, which is what makes the tower look ready to go over.
    private fun coins(v: MoVariant) = 7 + v.pick(3, salt = 1)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // Positive leans toward him. Half a second in, so the first frame already shows it bending.
    private fun lean(t: Float) = wave(t + 0.5f, SWAY)

    /** Every second time it leans away from him he dares to look round at the viewer: can nobody help? */
    private fun pleads(t: Float) = track(cycle(t, 2f * SWAY) * 2f * SWAY, 1.25f to 0f, 1.6f to 1f, 2.35f to 1f, 2.7f to 0f)

    private fun topY(v: MoVariant) = FEET - 8f - (coins(v) - 1) * PITCH

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val lean = lean(t)
        val toward = max(lean, 0f)
        val b = MoBodies.of(body)
        val pleads = pleads(t)
        val idle = moIdle(t, energy = 0.7f)
        val stance = idle.copy(
            legs = MoLegs(turned = s * 0.3f),
            facing = s * mix(36f, 12f, pleads),
            nod = (if (body == MoBodyKind.Low) 6f else 12f) * (1f - pleads),
            // He shrinks back as it comes at him, and goes after it as it leaves.
            tilt = s * (3f - 2.5f * ease(toward)),
            hips = Offset(-s * 6f * lean, 0f),
            // He stands well over, both to make room for the tower and because he wants no part of it.
            offset = Offset(-s * 38f, 0f),
            squash = idle.squash - 0.125f * max(0f, abs(lean) - 0.8f),
        )
        // The mitten hovers clear above the top coin, wherever that is on this body, and lifts further as the tower comes at him.
        val overTheTop = Offset(CENTRE + s * (92f - 9f * lean + 3f * wave(t, 0.9f)), topY(v) - 27f - 8f * toward)
        val hover = MoArm(stance.reachTo(overTheTop, s, b), bend = -0.3f, inFront = false, thumb = 0f)
        val cheek = b.onHisCheek(-s, stance.facing, stance.nod)
        val eye = MoEye(iris = 0.55f, gaze = Offset(s * 0.7f, ((topY(v) - b.eyeY) / 110f).coerceIn(-0.2f, 0.8f) - 0.1f * lean) * (1f - pleads))
        return stance.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 3f * pleads),
            mouth = when {
                pleads > 0.5f -> MoMouth.Wavy
                // He holds his breath while it hangs at the end of a sway.
                abs(lean) > 0.85f -> MoMouth.Flat(11f)
                else -> MoMouth.Oh(size = 7f)
            },
            leftArm = if (s < 0f) hover else cheek,
            rightArm = if (s < 0f) cheek else hover,
            armsInFront = true,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val x0 = CENTRE + s * 108f
        val total = coins(v)
        val lean = lean(t)
        val slide = v.between(16f, 22f, salt = 3)
        val shine = v.chance(50, salt = 4)
        floorShadow(x0, 28f, MoPropShadow)
        for (index in 0 until total) {
            val height = index / (total - 1f)
            val shudder = if (index == total - 1) wave(t, 0.13f) * 1.4f * abs(lean) else 0f
            val at = Offset(x0 - s * slide * lean * height * height + shudder, FEET - 8f - index * PITCH)
            chunk(at, width = 48f, height = 8.5f, colour = MoCoin, ledge = MoCoinLedge, corner = 5f, drop = 3.5f)
            if (shine && index % 2 == 0) block(at + Offset(-11f, -4f), 13f, 3f, MoCoinShine, corner = 1.5f)
        }
    }

    override val ownsTheFloor get() = true
}

/** His heart thumps right out of his chest, twice and a rest, and he presses a mitten to it. */
private object PoundingHeart : MoAct("scared_pounding_heart", MoOccasion.Scared) {
    private fun rate(v: MoVariant) = v.between(0.95f, 1.3f, salt = 3)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    // The offset puts t = 0 in the middle of the first thump; the second, smaller one follows 0.22 of a beat later.
    private fun beat(t: Float, v: MoVariant): Float =
        max(twitch(t, rate(v), beat = 0.16f, offset = 0.07f), 0.8f * twitch(t, rate(v), beat = 0.16f, offset = 0.07f - 0.22f))

    /** He looks down at it for every third beat, and up at the viewer again: did they see that? */
    private fun looksDown(t: Float, v: MoVariant) = track(cycle(t, 3f * rate(v)) * 3f, 1.2f to 0f, 1.45f to 1f, 2.15f to 1f, 2.35f to 0f)

    // His chest, on the side of his heart: a neglected mouth hangs down the middle of it.
    private fun chest(b: MoBody, s: Float) = Offset(CENTRE + s * 47f, b.mouth.y + 27f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val beat = beat(t, v)
        // The mitten lies on the outer edge of the heart, and every thump knocks it away.
        val pressed = chest(b, 1f) + Offset(21f + 5f * beat, 8f + 4f * beat)
        val clutch = MoArm(Offset(pressed.x - CENTRE - b.shoulderHalf, pressed.y - b.shoulderY), bend = 0.45f)
        val loose = MoArm(MoArm.Down.reach + Offset(wave(t, 0.12f), 0f), bend = 0.1f)
        val down = looksDown(t, v)
        val eye = MoEye(iris = 0.42f + 0.12f * down, scale = 1.05f + 0.03f * beat, gaze = Offset(side(v) * 0.6f, 0.9f) * down)
        val idle = moIdle(t, energy = 0.6f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f + 2f * beat),
            // The gulp, in the middle of the rest.
            mouth = if (cycle(t, rate(v), offset = 0.07f) in 0.6f..0.78f) MoMouth.Flat(7f) else MoMouth.Oh(size = 6f),
            leftArm = if (side(v) < 0f) clutch else loose,
            rightArm = if (side(v) < 0f) loose else clutch,
            armsInFront = true,
            legs = MoLeg(swing = -4f).both(),
            nod = (if (body == MoBodyKind.Low) 5f else 12f) * down,
            squash = idle.squash - 0.045f * beat,
        )
    }

    private fun DrawScope.heart(at: Offset, z: Float, colour: Color) {
        drawCircle(colour, 0.52f * z, at + Offset(-0.48f * z, -0.3f * z))
        drawCircle(colour, 0.52f * z, at + Offset(0.48f * z, -0.3f * z))
        shape(colour, at.x - 0.9f * z to at.y - 0.06f * z, at.x + 0.9f * z to at.y - 0.06f * z, at.x to at.y + 1.05f * z)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val beat = beat(t, v)
        val z = 17f * (1f + 0.4f * beat)
        val at = chest(rig.body, s)
        // Pink, because a red one is lost between his mitten and his flame. That he sweats says it is no crush.
        heart(at + Offset(0f, 4f), z + 1f, MoPropPinkDark)
        heart(at, z, MoPropPink)
        grip(rig, s)
        // From where his eye is when he looks up, or it would go down with his nod.
        coldSweat(Offset(if (s > 0f) rig.body.leftEyeX else rig.body.rightEyeX, rig.body.eyeY), -s, cycle(t, rate(v), offset = 0.3f))
        if (v.chance(70, salt = 4) && beat > 0.3f) {
            // The mitten has the lower side of the heart, so the thump rings out beside and above it.
            for (degrees in listOf(-202f, -38f)) for (ring in 0..1) {
                val out = z + 9f + ring * 10f
                val spread = 20f - ring * 2f
                fun on(angle: Float, far: Float) =
                    at + Offset(s * cos(angle * PI.toFloat() / 180f), sin(angle * PI.toFloat() / 180f)) * far
                curve(
                    on(degrees - spread, out), on(degrees, out * 1.08f), on(degrees + spread, out),
                    MoPropWhite.copy(alpha = beat * (1f - ring * 0.35f)), 4.5f,
                )
            }
        }
    }
}

/** A cuckoo clock in the corner: the bird shoots out, he leaps out of his skin, and then he eyes the door. */
private object TheCuckoo : MoAct("scared_the_cuckoo", MoOccasion.Scared) {
    private const val PERIOD = 4f

    // A second pop, so soon that he is barely back on the floor.
    private const val SECOND = 0.26f

    // He leaves the floor a moment after the door opens: it takes that long to reach him.
    private const val LEAPS = 0.02f
    private const val LANDS = 0.16f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun twice(v: MoVariant) = v.chance(30, salt = 4)

    // The offset puts t = 0 at the top of the leap, with the bird fully out.
    private fun at(t: Float) = cycle(t, PERIOD, offset = 0.09f)

    private fun out(c: Float, v: MoVariant): Float {
        fun pop(start: Float) = ease((c - start) / 0.04f) * (1f - ease((c - start - 0.13f) / 0.06f))
        return if (twice(v)) max(pop(0f), pop(SECOND)) else pop(0f)
    }

    private fun hop(c: Float, v: MoVariant): Float {
        fun leap(start: Float) = sin(((c - start - LEAPS) / (LANDS - LEAPS)).coerceIn(0f, 1f) * PI.toFloat())
        return if (twice(v)) max(leap(0f), 0.55f * leap(SECOND)) else leap(0f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val c = at(t)
        val late = if (twice(v)) SECOND else 0f
        val hop = hop(c, v)
        fun flung(start: Float) = ease((c - start - LEAPS) / 0.05f) * (1f - ease((c - start - LANDS) / 0.14f))
        val up = if (twice(v)) max(flung(0f), 0.7f * flung(SECOND)) else flung(0f)
        // Back on the floor he trembles with his eyes on the door, and lets go of it before the next pop.
        val tense = ease((c - LANDS - late) / 0.08f) * (1f - ease((c - 0.72f) / 0.14f))
        fun landed(start: Float) = sin(((c - start - LANDS) / 0.06f).coerceIn(0f, 1f) * PI.toFloat())
        val landing = if (twice(v)) landed(0f) + 0.7f * landed(SECOND) else landed(0f)

        // The shock is for the viewer. Only then he turns to the clock, slowly, and he has just turned away again when it strikes.
        val watches = ease((c - LANDS - late - 0.06f) / 0.18f) * (1f - ease((c - 0.7f) / 0.18f))
        val b = MoBodies.of(body)
        val facing = s * 36f * watches
        fun arm(side: Float): MoArm {
            val held = mix(MoArm(Offset(-14f, 30f), bend = 0.5f), MoArm(Offset(-26f, 24f), bend = 0.5f, thumb = 0f), tense)
            return mix(held, MoArm(Offset(40f, -50f), bend = 0.2f), up).stayingPut(b, side, facing)
        }
        val eye = MoEye(
            iris = mix(mix(0.6f, 0.45f, tense), 0.3f, up),
            scale = 1f + 0.12f * up,
            gaze = mix(mix(Offset(s * 0.5f, -0.4f), Offset(s * 0.9f, -0.8f), tense), Offset(s * 0.4f, -0.3f), up),
        )
        val idle = moIdle(t, energy = 0.7f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (up > 0.5f) MoBrows(MoBrowKind.Raised, lift = 7f) else MoBrows(MoBrowKind.Worried, lift = 2f + 2f * tense),
            mouth = when {
                up > 0.5f -> MoMouth.Oh(size = 10f)
                tense > 0.5f -> MoMouth.Zigzag
                else -> MoMouth.Wavy
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            armsInFront = true,
            legs = MoLeg(lift = 8f * hop, swing = 10f * hop, roll = -24f * hop).both().copy(turned = 0f),
            facing = facing,
            nod = -20f * watches,
            offset = Offset(-s * 6f * hop, -26f * hop),
            hips = Offset(0f, 7f * landing),
            flare = 32f * hop,
            squash = idle.squash + 0.05f * hop - 0.06f * landing,
            shake = wave(t, 0.06f) * 1.6f * tense * (1f - ease((c - LANDS - 0.08f - late) / 0.4f)),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val k = Offset(CENTRE + s * 118f, 72f)
        val out = out(at(t), v)

        // The pendulum's period divides the clock's, so the whole picture repeats exactly.
        val swing = wave(t, 1f) * 0.31f
        val bob = k + Offset(sin(swing) * 36f, 28f + cos(swing) * 36f)
        limb(k + Offset(0f, 28f), bob, MoPropWoodDark, 3.5f)
        drawCircle(MoPropGold, 7f, bob)

        chunk(k, width = 56f, height = 62f, colour = MoPropWood, ledge = MoPropWoodDark, corner = 7f)
        val roof = v.of(listOf(MoPropRed, MoPropTeal, MoPropPurple), salt = 2)
        shape(roof, k.x - 37f to k.y - 32f, k.x + 37f to k.y - 32f, k.x to k.y - 60f)
        val door = k + Offset(0f, -16f)
        block(door, 20f, 17f, if (out > 0.02f) MoPropInk else MoPropWoodDark, corner = 5f)
        val face = k + Offset(0f, 12f)
        drawCircle(MoPropCream, 14f, face)
        // On the hour, without a single mark on the face. A long hand straight up and a short one out
        // to the side of the pin: two hands that share no hemisphere can never read as a tick.
        limb(face, face + Offset(0f, -11.5f), MoPropInk, 3f)
        limb(face, face + Offset(8.5f, 5f), MoPropInk, 3.5f)
        drawCircle(MoPropInk, 2.5f, face)

        if (out > 0.02f) {
            val along = Offset(-s * 0.98f, 0.2f)
            val across = Offset(along.y, -along.x)
            val length = 44f * out
            val head = door + along * (length + 12f)
            val bird = v.of(listOf(MoPropYellow, MoPropSky, MoPropPink, MoPropMint), salt = 1)
            polyline(MoPropSteel, 4f, (0..8).map { door + along * (length * it / 8f) + across * (if (it % 2 == 0) 0f else if (it % 4 == 1) 5f else -5f) })
            val tip = head + along * 26f
            val jaw = head + along * 11f
            shape(MoPropOrange, jaw.x + across.x * 6f to jaw.y + across.y * 6f, jaw.x - across.x * 6f to jaw.y - across.y * 6f, tip.x to tip.y)
            drawCircle(bird, 13f, head)
            // A wing thrown back over the spring, which is what makes the blob read as a bird.
            oval(head - along * 11f, 9f, 6f, bird)
            drawCircle(MoPropInk, 2.8f, head + along * 4f + Offset(0f, -4f))
        }
    }

    // Blazing's sparkles would sit on the clock and its pendulum.
    override val sparkles get() = false
}

/** A gust nearly blows him out: tip flat and fluttering, arms up as a shield, one eye squeezed shut. */
private object Draught : MoAct("scared_draught", MoOccasion.Scared, intensity = MoIntensity.Strong) {
    // +1 blows to the right. From the right it goes against the natural lean of his tip, which is the worse one.
    private fun wind(v: MoVariant) = if (v.chance(60, salt = 1)) -1f else 1f

    // Half a period in, so t = 0 is the peak of a gust.
    private fun gust(t: Float, v: MoVariant): Float {
        val period = v.between(3.2f, 4.2f, salt = 4)
        return ease(pulse(t + period / 2f, period))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = wind(v)
        val g = gust(t, v)
        val b = MoBodies.of(body)
        // Into the wind, and round a little in the lull: is it over?
        val facing = -d * mix(12f, 29f, ease(g / 0.4f))
        // Out before his face, where it hides neither the eye he squeezes nor his teeth.
        val shield = MoArm(Offset(32f, -60f - 8f * g), bend = 0.3f, inFront = false).stayingPut(b, -d, facing)
        // The other arm comes across his chest, below the mouth on either body.
        val across = MoArm(Offset(-60f, b.mouth.y + 32f - b.shoulderY), bend = 0.4f, thumb = 0f).stayingPut(b, d, facing)
        val windward = if (g > 0.5f) {
            MoEye(shape = MoEyeShape.Shut)
        } else {
            MoEye(open = 1f - 0.85f * ease((g - 0.25f) / 0.25f), iris = 0.35f, lidDrop = 0.2f, gaze = Offset(-d * 0.6f, -0.1f))
        }
        val leeward = MoEye(iris = 0.3f, open = 0.6f + 0.4f * (1f - g), lidDrop = 0.35f * g, gaze = Offset(-d * 0.8f, -0.2f))
        val idle = moIdle(t, energy = 0.4f)
        return idle.copy(
            palette = MoPalettes.Pale,
            // A frightened flame is too short for the wind to get hold of, and with small ones beside it the wind bends a stump.
            temper = MoTempers.Shy.copy(tall = 1f, tongues = 0f).flopped(0.35f + 0.4f * g, d),
            leftEye = if (d > 0f) windward else leeward,
            rightEye = if (d > 0f) leeward else windward,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f),
            mouth = if (g > 0.35f) MoMouth.Gritted else MoMouth.Wavy,
            leftArm = if (d > 0f) shield else across,
            rightArm = if (d > 0f) across else shield,
            armsInFront = true,
            legs = MoLeg(swing = 9f).both(),
            facing = facing,
            nod = 5f * g,
            // The wind has pushed him back, which leaves room before his face for the mitten that shields it.
            offset = Offset(d * 10f, 0f),
            // Blown flat and fluttering, never gone; in the lull it springs halfway back.
            sway = idle.sway * 0.3f + d * (12f + 20f * g) + wave(t, 0.08f) * 5f * g,
            flare = -6f - 16f * g,
            tilt = -d * (2f + 6f * g),
            squash = idle.squash - 0.03f * g,
            shake = wave(t, 0.07f) * 1.2f * g,
            blinks = false,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val d = wind(v)
        val g = gust(t, v)
        if (g < 0.02f) return
        fun across(x: Float, y: Float) = Offset(if (d > 0f) x else 2f * CENTRE - x, y)
        // Heights that miss his eyes and his mouth on both bodies.
        val heights = listOf(216f, 104f, 392f, 160f)
        for (index in 0 until 3 + v.pick(2, salt = 2)) {
            val travel = cycle(t, 1.5f, offset = 0.2f + index * 0.27f)
            val fade = sin(travel * PI.toFloat())
            // Short of white: a gust passes over him, and at full strength it would read as a mark
            // drawn on his flame instead.
            val colour = MoPropWhite.copy(alpha = (0.75f * g * fade).coerceIn(0f, 1f))
            val tail = -40f + 200f * travel
            val y = heights[index] + 6f * sin(travel * 5f + index)
            // A bowed streak that ends in a curl, which is how a gust is drawn everywhere.
            val bow = (0..5).map { across(tail + 92f * it / 5f, y + sin(it / 5f * PI.toFloat()) * 7f * d) }
            val curl = (1..9).map {
                val angle = it / 9f * 1.7f * PI.toFloat()
                across(tail + 92f + sin(angle) * 12f, y - 12f + cos(angle) * 12f)
            }
            polyline(colour, 7f, bow + curl)
        }
        if (v.chance(30, salt = 3)) {
            // A leaf tumbling end over end along the floor, well clear of his face.
            val travel = cycle(t, 1.5f, offset = 0.55f)
            val turn = cycle(t, 1.1f) * 2f * PI.toFloat()
            val at = across(-20f + 240f * travel, 402f - 14f * sin(travel * PI.toFloat()))
            val shows = (g * sin(travel * PI.toFloat())).coerceIn(0f, 1f)
            withTransform({
                translate(at.x, at.y)
                rotate(d * turn * 180f / PI.toFloat(), Offset.Zero)
            }) {
                val leaf = Path().apply {
                    moveTo(-17f, 0f)
                    cubicTo(-8f, -14f, 6f, -12f, 17f, 0f)
                    cubicTo(6f, 12f, -8f, 14f, -17f, 0f)
                    close()
                }
                drawPath(leaf, MoPropLeaf.copy(alpha = shows))
                limb(Offset(-25f, 0f), Offset(7f, 0f), MoPropGreenDark.copy(alpha = shows), 3f)
            }
        }
    }

    override val sparkles get() = false
}

/** He holds his patchwork blanket to his chin and watches the room, and at a start yanks it up to his eyes. */
private object ComfortBlanket : MoAct("scared_comfort_blanket", MoOccasion.Scared) {
    private const val PATCH = 27f

    private fun period(v: MoVariant) = v.between(4.4f, 5.8f, salt = 4)

    // Yanked up fast, lowered slowly.
    private fun up(t: Float, v: MoVariant): Float {
        val c = cycle(t, period(v))
        return ease((c - 0.62f) / 0.04f) * (1f - ease((c - 0.8f) / 0.2f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val up = up(t, v)
        val first = if (v.chance(50, salt = 3)) 1f else -1f
        // Under his chin at rest, below even a neglected mouth; level with his mouth when he hides,
        // which puts the edge just under his eyes.
        val watched = first * sin(t * 1.3f + 0.9f) * (1f - up)
        val facing = 26f * watched
        // The blanket goes round with him, but not as far as his face, so it still covers him.
        fun hand(side: Float): MoArm {
            val edge = b.seen(Offset(CENTRE + side * 48f, b.mouth.y + 34f - 33f * up), 6f, 0.5f * facing).at
            return MoArm(b.reachTo(edge, side, facing), bend = 0.55f, hold = MoHold.Over)
        }
        val eye = MoEye(iris = 0.45f - 0.15f * up, scale = 1.05f, gaze = Offset(watched * 0.8f, -0.1f))
        val start = twitch(t, period(v), beat = 0.25f, offset = 0.38f)
        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f + 3f * up),
            mouth = MoMouth.Wavy,
            leftArm = hand(-1f),
            rightArm = hand(1f),
            armsInFront = true,
            legs = MoLeg(swing = -6f).both(),
            facing = facing,
            flare = 14f * start,
            squash = idle.squash + 0.03f * start,
            shake = wave(t, 0.07f) * (0.5f + 1.2f * up),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (colour, dark) = v.of(
            listOf(MoPropPink to MoPropPinkDark, MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark),
            salt = 1,
        )
        val l = rig.leftHand
        val r = rig.rightHand
        val top = l.y - 12f
        // As long as the body allows, and as wide as he is: narrower than him it is an apron.
        val bottom = l.y + FEET - 14f - (rig.mouth.y + 34f)
        val swing = wave(t, 1.7f) * 2f
        val sag = 7f * (1f - up(t, v))
        val middle = (l.x + r.x) / 2f

        // It hangs from his two mittens, and its corners droop past them.
        val blanket = Path().apply {
            moveTo(l.x - 32f, top + 22f)
            cubicTo(l.x - 26f, top + 8f, l.x - 14f, top, l.x, top)
            cubicTo(l.x + 28f, top + sag, r.x - 28f, top + sag, r.x, top)
            cubicTo(r.x + 14f, top, r.x + 26f, top + 8f, r.x + 32f, top + 22f)
            lineTo(r.x + 35f + swing, bottom - 4f)
            cubicTo(r.x + 8f + swing, bottom + 6f, middle + 26f + swing, bottom - 4f, middle + swing, bottom)
            cubicTo(middle - 26f + swing, bottom + 4f, l.x - 8f + swing, bottom - 6f, l.x - 35f + swing, bottom)
            close()
        }
        val patches = if (v.chance(50, salt = 2)) listOf(colour, dark, MoPropCream) else listOf(MoPropCream, colour, dark, colour)
        clipPath(blanket) {
            for (row in 0..3) for (column in -4..3) {
                val patch = patches[(column + 4 + row) % patches.size]
                drawRect(patch, Offset(middle + column * PATCH + swing * row / 3f, top + row * PATCH), Size(PATCH + 1f, PATCH + 1f))
            }
        }
        // The binding round its edge.
        drawPath(blanket, dark, style = Stroke(5f, join = StrokeJoin.Round))
    }

    // It hangs almost to the floor, over where his neglected things would lie.
    override val ownsTheFloor get() = true
}

/** Mittens on his hips and a wide white smile for courage, which keeps giving way to knocking knees. */
private object BraveFace : MoAct("scared_brave_face", MoOccasion.Scared, intensity = MoIntensity.Mild) {
    private fun period(v: MoVariant) = v.between(4.8f, 6.4f, salt = 1)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = cycle(t, period(v))
        val slip = ease((c - 0.6f) / 0.08f) * (1f - ease((c - 0.84f) / 0.05f))
        val lead = if (v.chance(50, salt = 4)) 1f else -1f
        // He catches himself and pulls the pose back on a little too hard.
        val pulledTogether = twitch(t, period(v), beat = 0.3f, offset = 0.13f)
        // The bend is what makes the pose read: it throws the elbow clear of his silhouette.
        val arm = mix(MoArm(Offset(-16f, 30f), bend = 1.35f), MoArm(Offset(6f, 38f), bend = 0.25f), slip)
        val eye = MoEye(iris = 0.62f - 0.2f * slip, gaze = if (v.chance(40, salt = 3)) Offset(0.6f, -0.2f) else Offset(0.15f, -0.1f))
        val idle = moIdle(t, energy = 0.8f)

        // His feet creep together one after the other, toes in, knock against each other in turn, and
        // stamp back out the way they came.
        val knock = wave(t, 0.32f) * slip
        fun leg(side: Float): MoLeg {
            val wait = if (side == lead) 0f else 0.05f
            val creep = ((c - 0.58f - wait) / 0.06f).coerceIn(0f, 1f)
            val stamp = ((c - 0.82f - wait) / 0.05f).coerceIn(0f, 1f)
            val turnedIn = ease(creep) - ease(stamp)
            val up = max(0f, -side * knock)
            return MoLeg(
                lift = 5f * sin(creep * PI.toFloat()) + 12f * sin(stamp * PI.toFloat()) + 4f * up,
                swing = 4f * turnedIn - 6f * up,
                toe = side * (1f - 2f * turnedIn),
                roll = -12f * up,
            )
        }
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            // The brows stay worried under the smile: they are what gives him away.
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 3f * slip),
            mouth = if (slip < 0.4f) MoMouth.Beam else MoMouth.Zigzag,
            leftArm = arm,
            rightArm = arm,
            armsInFront = true,
            legs = MoLegs(leg(-1f), leg(1f)),
            hips = Offset(2.5f * knock, 0f),
            squash = idle.squash + 0.025f * (1f - slip) - 0.03f * slip + 0.04f * pulledTogether,
            shake = wave(t, 0.07f) * 0.8f * slip,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // Two drops to every smile, so the drop never jumps where the loop closes.
        val fall = cycle(t, period(v) / 2f, offset = 0.3f)
        // Down his temple on the side without the gloss, and gone before it reaches his eye. Beside or
        // below the eye it is a tear.
        val temple = rig.rightEye + Offset(27f, -84f + 44f * fall)
        // It dwindles and never fades: half gone over his fire, blue water is grey.
        drop(temple, 10f * ease(fall / 0.08f) * ease((1f - fall) / 0.25f), MoPropWater)
    }
}

internal val scaredActs2: List<MoAct> = listOf(
    CoinTower,
    PoundingHeart,
    TheCuckoo,
    Draught,
    ComfortBlanket,
    BraveFace,
)
