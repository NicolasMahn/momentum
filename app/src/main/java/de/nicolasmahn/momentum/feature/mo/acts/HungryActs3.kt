package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.FOOTING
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
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/*
 * More of a hungry Mo: a visitor with crumbs he will not touch, a stage faint, and a belt of plates
 * that are all empty.
 */

/** A small visitor eats crumbs beside him; he longs, finds us watching, turns away to whistle at nothing, and looks again. */
private object WatchingTheBird : MoAct("hungry_watching_the_bird", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val LOOP = 6.4f
    private const val VISITOR = 1.7f

    // He stands a little to the far side, which leaves the visitor room to be big enough to read.
    private const val ROOM = 25f

    /** How far his feet are turned to the visitor: they stay so while the rest of him looks elsewhere. */
    private const val STANDS = 0.3f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val g = cycle(t, LOOP)
        val lean = track(g, 0.36f to 1f, 0.42f to 0f, 0.84f to 0f, 0.97f to 1f)
        // Caught, he looks at us for a moment, and then very much the other way.
        val caught = g in 0.38f..0.48f
        val low = body == MoBodyKind.Low
        val longing = if (low) 26f else 33f
        val turn = track(g, 0.35f to longing, 0.4f to 12f, 0.47f to 12f, 0.55f to -30f, 0.84f to -30f, 0.97f to longing)
        // His eyes give him away: they creep back to the crumbs before the rest of him dares to.
        val away = track(g, 0.47f to 0f, 0.52f to 1f, 0.68f to 1f, 0.75f to 0f)
        val atTheCrumbs = track(g, 0.35f to 1f, 0.39f to 0f, 0.68f to 0f, 0.75f to 1f)
        val eye = MoEye(
            gaze = Offset(s * mix(1f, 0.7f, lean), 0.7f) * atTheCrumbs + Offset(-s * 0.6f, -0.5f) * away,
            scale = 1f + 0.06f * lean,
            iris = if (caught) 0.5f else 0.76f,
        )
        val whistling = track(g, 0.47f to 0f, 0.55f to 1f, 0.84f to 1f, 0.95f to 0f)
        val idle = moIdle(t, energy = 0.9f)
        // The near mitten is held back against his side, clear of the visitor and out of temptation. It hangs before he turns
        // away: up there it would come out from behind him in one jump.
        val nearArm = mix(MoArm(Offset(4f, 27f), bend = 0.1f), MoArm(Offset(9f, -12f), bend = 0.55f), lean * lean)
        // Eased onto his hip with the rest of him, so the elbow never snaps out between two frames.
        val farArm = mix(MoArm.Down, MoArm.Hip, 1f - lean)
        // His far heel comes up as he leans over, and that foot taps the time while he whistles.
        val farLeg = MoLeg(roll = 16f * twitch(t, 0.5f, beat = 0.2f) * whistling - 16f * lean)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (lean > 0.5f) MoBrows(MoBrowKind.Worried, lift = 3f) else MoBrows(MoBrowKind.Raised, skew = 4f),
            mouth = when {
                caught -> MoMouth.Oh(5f)
                lean > 0.5f -> MoMouth.TongueOut
                else -> MoMouth.Whistle
            },
            leftArm = if (s < 0f) nearArm else farArm,
            rightArm = if (s < 0f) farArm else nearArm,
            legs = if (s < 0f) MoLegs(right = farLeg, turned = STANDS * s) else MoLegs(left = farLeg, turned = STANDS * s),
            facing = s * turn,
            nod = (if (low) 2f else 9f) * lean - 10f * whistling,
            tilt = s * 7f * lean,
            hips = Offset(s * 6f * lean, 0f),
            offset = Offset(-s * (ROOM + if (low) 22f else 0f), 0f),
            sway = idle.sway + s * 6f * lean,
        )
    }

    // Drawn in front, so neither the visitor nor a crumb hides behind his base.
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val bx = CENTRE + s * 118f
        floorShadow(bx, 34f, MoPropShadow)
        val crumbs = 3 + v.pick(3, salt = 3)
        // Every fourth beat the visitor lifts its head and looks about instead of eating.
        val eating = if (cycle(t, 3.2f) < 0.75f) 1f else 0f
        // Drawn small and scaled up from the floor, so it reads at the size of a thumbnail.
        withTransform({ scale(VISITOR, VISITOR, Offset(bx, FEET)) }) {
            for (index in 0 until crumbs) {
                // Each crumb has its own size and sits a little nearer or further on the ground, so a
                // few of them scatter instead of lining up into a row of even dots.
                val jitter = index * 5 % 3 - 1
                val out = 27f + index * 13f / (crumbs - 1)
                drawCircle(MoPropSand, 3.4f - (jitter + 1) * 0.45f, Offset(bx - s * out, FEET - 3f + jitter * 2.5f))
            }
            if (v.chance(20, salt = 4)) mouse(t, bx, s, eating) else bird(t, v, bx, s, eating)
        }
    }

    private fun DrawScope.bird(t: Float, v: MoVariant, bx: Float, s: Float, eating: Float) {
        val (colour, dark) = v.of(listOf(MoPropSky to MoPropBlue, MoPropPink to MoPropPinkDark, MoPropYellow to MoPropYellowDark), salt = 1)
        val peck = twitch(t, 0.8f, beat = 0.3f) * eating
        limb(Offset(bx - 4f, FEET - 11f), Offset(bx - 4f, FEET - 1.5f), MoPropOrange, 3f)
        limb(Offset(bx + 4f, FEET - 11f), Offset(bx + 4f, FEET - 1.5f), MoPropOrange, 3f)
        // It tips forward from the hips, which brings the beak down between the crumbs, never onto one.
        withTransform({ rotate(-s * 40f * peck, Offset(bx, FEET - 12f)) }) {
            shape(dark, bx + s * 9f to FEET - 29f, bx + s * 20f to FEET - 38f, bx + s * 20f to FEET - 26f)
            drawCircle(colour, 14f, Offset(bx, FEET - 23f))
            oval(Offset(bx - s * 4f, FEET - 16f), 8f, 6f, MoPropCream)
            oval(Offset(bx + s * 5f, FEET - 22f), 8f, 5.5f, dark)
            shape(MoPropOrange, bx - s * 12f to FEET - 30f, bx - s * 22f to FEET - 23f, bx - s * 12f to FEET - 23f)
            drawCircle(MoPropInk, 2.6f, Offset(bx - s * 6f, FEET - 29f))
        }
    }

    private fun DrawScope.mouse(t: Float, bx: Float, s: Float, eating: Float) {
        val nibble = wave(t, 0.2f) * 1.2f * eating
        val head = Offset(bx - s * 14f, FEET - 17f + nibble)
        curve(Offset(bx + s * 14f, FEET - 8f), Offset(bx + s * 27f, FEET - 4f), Offset(bx + s * 20f, FEET - 24f), MoPropPink, 3f)
        oval(Offset(bx, FEET - 12f), 17f, 11f, MoPropGrey)
        for (ear in listOf(Offset(s * 4f, -9f), Offset(-s * 5f, -9f))) {
            drawCircle(MoPropGrey, 6.5f, head + ear)
            drawCircle(MoPropPink, 3.5f, head + ear)
        }
        drawCircle(MoPropGrey, 9f, head)
        drawCircle(MoPropInk, 2.2f, head + Offset(-s * 3f, -2f))
        drawCircle(MoPropPink, 2f, head + Offset(-s * 9f, 1f))
        // The one crumb it holds up to its mouth, in two tiny paws.
        drawCircle(MoPropSand, 3.5f, head + Offset(-s * 7f, 7f - nibble))
        drawCircle(MoPropGrey, 2.4f, head + Offset(-s * 3f, 9f - nibble))
    }

    override val ownsTheFloor get() = true
}

/** He plays starving like a stage actor, mitten to his brow, and peeks to check that someone is watching. */
private object GreatSwoon : MoAct("hungry_great_swoon", MoOccasion.Hungry) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = if (v.chance(50, salt = 1)) 1f else -1f
        val b = MoBodies.of(body)
        val g = cycle(t, 5f)
        val further = ease((g - 0.7f) / 0.08f) * (1f - ease((g - 0.9f) / 0.1f))
        val peeking = if (v.chance(35, salt = 3)) g in 0.5f..0.57f || g in 0.62f..0.69f else g in 0.55f..0.68f
        val shut = MoEye(shape = MoEyeShape.Shut)
        val peek = MoEye(lidDrop = 0.35f, iris = 0.6f)
        val sigh = pulse(t, 2.5f)
        // As far in as he can reach, over the end of his brow and onto the bright middle of him, where a
        // mitten in his own colour shows. The elbow bows outside his silhouette and keeps the arm off his eye.
        val swooning = MoArm(Offset(-59f, b.eyeY - 41f - b.shoulderY), bend = 0.9f)
        val belly = MoArm(Offset(-46f, 22f), bend = 0.4f)
        // The foot he leans away from leaves the floor as he sinks further, for the back row.
        val kick = MoLeg(lift = 12f * further, swing = 5f + 9f * further, roll = 14f * further)
        val idle = moIdle(t, energy = 0.7f)
        return idle.copy(
            // He peeks with the eye that is not under his arm.
            leftEye = if (peeking && s < 0f) peek else shut,
            rightEye = if (peeking && s > 0f) peek else shut,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f + 2f * further),
            mouth = if (peeking) MoMouth.Flat(8f) else MoMouth.Oh(6f + 1.5f * sigh),
            leftArm = if (s > 0f) swooning else belly,
            rightArm = if (s > 0f) belly else swooning,
            armsInFront = true,
            legs = if (s > 0f) MoLegs(left = kick) else MoLegs(right = kick),
            // As far over as his feet will hold him: he swoons, he does not fall.
            tilt = s * (v.between(9f, FOOTING - 3f, salt = 4) + 3f * further),
            sway = idle.sway + s * (18f + 5f * further),
            flare = -8f,
            // Up a little, so the side he leans over does not sit down on its foot.
            hips = Offset(s * 5f * further, -5f),
            offset = Offset(s * 5f, 0f),
            squash = -0.015f + 0.02f * sigh,
            blinks = false,
        )
    }
}

/** A belt of plates glides past his feet, fork at the ready. His face goes down and along with each, every single one is empty, and after every second he looks up at us. */
private object BeltOfEmptyPlates : MoAct("hungry_belt_of_empty_plates", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    /** The belt reaches this far to either side of him, and its top face lies this high. */
    private const val HALF = 152f
    private const val TOP = FEET - 28f

    /** The share of a plate's way, before and after it is in front of him, in which he goes back to meet the next. */
    private const val BACK = 0.14f

    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** How far apart the plates ride. */
    private fun spacing(v: MoVariant) = if (v.chance(50, salt = 2)) 92f else 108f

    private fun spacingSeconds(v: MoVariant) = v.between(2.2f, 3f, salt = 6)

    private fun forkLeft(v: MoVariant) = v.chance(50, salt = 7)

    /** After every second plate, from 0, his face down to it, to 1, his face up to us. */
    private fun complaining(t: Float, v: MoVariant) =
        track(cycle(t, 2f * spacingSeconds(v)), 0.54f to 0f, 0.6f to 1f, 0.72f to 1f, 0.79f to 0f)

    private fun droop(t: Float, v: MoVariant): Float {
        val g = cycle(t, spacingSeconds(v), offset = 0.5f)
        return ease((g - 0.6f) / 0.25f) * (1f - ease((g - 0.9f) / 0.1f))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val dir = dir(v)
        // Half way in at t = 0, which is a plate right in front of him.
        val g = cycle(t, spacingSeconds(v), offset = 0.5f)
        // He follows a plate across and eases back to the next, so his face never jumps.
        // The return straddles the wrap, so he looks straight down when the plate is right in front of him.
        val along = if (g in BACK..1f - BACK) mix(-1f, 1f, (g - BACK) / (1f - 2f * BACK)) else mix(1f, -1f, ease(cycle(g, 1f, offset = BACK) / (2f * BACK)))
        val near = 1f - abs(along)
        val gone = g in 0.67f..0.93f
        val complaining = complaining(t, v)
        val down = 1f - complaining
        val eye = MoEye(gaze = Offset(dir * 0.5f * along, 0.75f) * down, scale = 1f + 0.05f * near)
        val low = body == MoBodyKind.Low
        val facing = dir * (if (low) 26f else 32f) * along * mix(1f, 0.3f, complaining)
        val fork = MoArm(Offset(30f, -40f + 8f * droop(t, v)), bend = 0.6f, inFront = false).stayingPut(MoBodies.of(body), if (forkLeft(v)) -1f else 1f, facing)
        val free = MoArm.Down.copy(inFront = false)
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            // Hope for the one that comes, and a long face after the one that was as empty as the last.
            brows = if (gone) MoBrows(MoBrowKind.Worried, lift = 3f) else MoBrows(MoBrowKind.Raised, lift = 2f + 5f * near),
            mouth = when {
                gone -> MoMouth.Frown(10f)
                g < 0.33f || g > 0.67f -> MoMouth.Flat(10f)
                v.chance(30, salt = 8) -> MoMouth.TongueOut
                else -> MoMouth.Oh(5f)
            },
            leftArm = if (forkLeft(v)) fork else free,
            rightArm = if (forkLeft(v)) free else fork,
            facing = facing,
            nod = (if (low) 5f else 15f) * down,
            tilt = dir * 2f * along,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = floorShadow(CENTRE, HALF, MoPropShadow)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = if (forkLeft(v)) -1f else 1f
        val hand = if (forkLeft(v)) rig.leftHand else rig.rightHand
        // The fork sinks outward as his hope does.
        withTransform({ rotate(side * 18f * droop(t, v), hand) }) {
            limb(hand, hand + Offset(0f, -44f), MoPropSilver, 6f)
            block(hand + Offset(0f, -48f), 18f, 10f, MoPropSilver, corner = 3f)
            for (prong in -1..1) limb(hand + Offset(prong * 6.5f, -50f), hand + Offset(prong * 6.5f, -64f), MoPropSilver, 4f)
        }
        grip(rig, side)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val dir = dir(v)
        val spacing = spacing(v)
        // In plates: how many have gone by since he appeared.
        val gone = t / spacingSeconds(v)
        belt(dir * gone * spacing)

        val rims = listOf(MoPropTeal, MoPropPink, MoPropBlue, MoPropYellow)
        val firstRim = v.pick(rims.size, salt = 3)
        val nearest = -floor(gone).toInt()
        for (index in nearest - 2..nearest + 2) {
            val out = spacing * (index + gone)
            val at = Offset(CENTRE + dir * out, TOP - 5f)
            // They fade in and out where the belt turns, and never hang over the end of it.
            fading(ease((HALF - 30f - abs(out)) / 14f), Rect(at, 40f)) { plate(at, rims[(firstRim + index).mod(rims.size)]) }
        }
    }

    /** A belt round a row of rollers, which turn with it. */
    private fun DrawScope.belt(travelled: Float) {
        val middle = Offset(CENTRE, TOP + 14f)
        block(middle, 2f * HALF, 28f, MoPropGreyDark, corner = 14f)
        block(middle, 2f * HALF - 10f, 18f, MoPropCharcoal, corner = 9f)
        val turn = travelled / 8f
        for (index in -4..4) {
            val axle = middle + Offset(index * 34f, 0f)
            drawCircle(MoPropSteel, 8f, axle)
            limb(axle - Offset(cos(turn), sin(turn)) * 5f, axle + Offset(cos(turn), sin(turn)) * 5f, MoPropCharcoal, 2.5f)
        }
    }

    /** Seen a little from above, so the bare middle of it shows: a few crumbs is all there is. */
    private fun DrawScope.plate(at: Offset, rim: Color) {
        oval(at + Offset(0f, 4f), 37f, 11f, MoPropGrey)
        oval(at, 37f, 11f, MoPropWhite)
        oval(at, 28f, 7.5f, rim)
        oval(at, 24f, 5.8f, MoPropWhite)
        for ((x, y) in listOf(-7f to 1f, 4f to -2f, 9f to 2f)) drawCircle(MoPropWood, 1.7f, at + Offset(x, y))
    }

    override val ownsTheFloor get() = true
}

internal val hungryActs3: List<MoAct> = listOf(
    WatchingTheBird,
    GreatSwoon,
    BeltOfEmptyPlates,
)
