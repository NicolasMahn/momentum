package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropGlass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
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
import de.nicolasmahn.momentum.feature.mo.MoPalettes
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * More of a sick day: small games and small defeats. He is poorly, never in danger, and the
 * medicine around him is a prop like any other.
 */

/** Rises from 0 to 1 over [start]..[end]; the ends may not coincide, so the division is guarded. */
private fun ramp(x: Float, start: Float, end: Float): Float = ease((x - start) / max(end - start, 0.0001f))

/** Sickly: he keeps a tissue in the air with his breath, and his tired eyes ride up and down with it. */
private object TissueInTheAir : MoAct("sickly_tissue_in_the_air", MoOccasion.Sickly, intensity = MoIntensity.Mild) {
    private const val FACING = 40f

    /** The second tissue goes up less high than the first. */
    private const val SECOND_RISES = 0.7f

    private fun second(v: MoVariant) = v.chance(25, salt = 4)

    // The first frame is just after a landing: the breath that sends the tissue up again is in it.
    private fun flight(t: Float, behind: Float = 0f) = cycle(t, 3f, offset = 0.035f + behind)

    /** Shot up in the first fifth of the flight, then the long float back down to the mitten. */
    private fun rise(u: Float): Float =
        if (u < 0.22f) sin(u / 0.22f * PI.toFloat() / 2f) else 1f - ease((u - 0.22f) / 0.78f)

    /** How high the tissue he looks at is. With two in the air he looks to the one that comes down to his hand next. */
    private fun watched(t: Float, v: MoVariant): Float {
        val u = flight(t)
        if (!second(v)) return rise(u)
        val first = 1f - ease((u - 0.1f) / 0.12f) + ease((u - 0.6f) / 0.12f)
        return mix(SECOND_RISES * rise(flight(t, behind = 0.5f)), rise(u), first)
    }

    /** His breath sits astride the landing, so the tissue never quite touches his mitten. */
    private fun blow(u: Float): Float {
        val away = min(u, 1f - u)
        return if (away < 0.1f) cos(away / 0.1f * PI.toFloat() / 2f) else 0f
    }

    private fun blow(t: Float, v: MoVariant): Float =
        if (second(v)) max(blow(flight(t)), blow(flight(t, behind = 0.5f))) else blow(flight(t))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.7f)
        val blow = blow(t, v)
        val rise = watched(t, v)
        val watch = MoEye(lidDrop = 0.35f, gaze = Offset(0.7f, 0.3f - 1.1f * rise))
        // An open mitten held out clear of his silhouette, for the tissue to land on.
        val figure = MoBodies.of(body)
        val open = figure.reachTo(Offset(CENTRE + 138f, figure.shoulderY - 6f + 3f * blow), side = 1f, FACING)
        return idle.copy(
            leftEye = watch,
            rightEye = watch,
            mouth = if (blow > 0f) MoMouth.Whistle else MoMouth.Flat(10f),
            leftArm = MoArm.Hip,
            rightArm = MoArm(open, bend = 0.25f),
            sway = idle.sway - 12f * blow,
            squash = idle.squash - 0.02f * blow,
            tilt = wave(t, 3f),
            offset = Offset(-14f, 0f),
            facing = FACING,
            nod = mix(5f, -22f, rise),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (colour, dark) = v.of(listOf(MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropSky to MoPropBlueDark), salt = 2)
        floorShadow(247f, 27f, MoPropShadow)
        chunk(Offset(247f, FEET - 16f), 50f, 32f, colour, dark)
        oval(Offset(247f, FEET - 32f), 15f, 3.5f, MoPropInk)
        shape(MoPropWhite, 238f to FEET - 33f, 240f to FEET - 50f, 246f to FEET - 43f, 253f to FEET - 54f, 256f to FEET - 33f)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The two pass each other in the air, so they are not the same colour.
        val (colour, other) = v.of(listOf(MoPropWhite to MoPropPink, MoPropPink to MoPropSky, MoPropSky to MoPropWhite), salt = 1)
        val apex = v.between(120f, 160f, salt = 3)
        if (second(v)) tissue(flight(t, behind = 0.5f), rig.rightHand + Offset(0f, 4f), apex * SECOND_RISES, other)
        tissue(flight(t), rig.rightHand, apex, colour)
        // In under the tissue, which carries it up and stays clear of his far eye.
        breath(rig.mouth + Offset(7f, 4f), rig.rightHand + Offset(0f, -8f), t, strength = blow(t, v))
    }

    private fun DrawScope.tissue(u: Float, hand: Offset, apex: Float, colour: Color) {
        // It only rocks like a leaf while it floats: not on the way up, and not as it lands.
        val floating = ease((u - 0.22f) / 0.15f) * ease((1f - u) / 0.12f)
        val rock = sin(u * 4f * PI.toFloat()) * floating
        val at = hand + Offset(2f + rock * 5f, -26f - apex * rise(u))
        // Blown thin on the way up, spread wide on the way down.
        val wide = 0.75f + 0.25f * ease((u - 0.19f) / 0.06f) * ease((1f - u) / 0.06f)
        withTransform({
            translate(at.x, at.y)
            rotate(rock * 24f, Offset.Zero)
            scale(wide, 1f, Offset.Zero)
        }) {
            // A square sheet with one wave through it and its corners standing out. Drooping corners and
            // a scalloped hem are a jellyfish.
            val sheet = Path().apply {
                moveTo(-27f, -9f)
                cubicTo(-12f, -24f, 4f, 2f, 24f, -16f)
                quadraticTo(22f, 2f, 29f, 11f)
                cubicTo(10f, 25f, -6f, 2f, -24f, 18f)
                quadraticTo(-21f, 4f, -27f, -9f)
                close()
            }
            drawPath(sheet, colour)
            curve(Offset(-9f, -8f), Offset(-4f, 1f), Offset(-7f, 8f), MoPropShadow, 2.5f)
            curve(Offset(11f, -7f), Offset(10f, 2f), Offset(15f, 9f), MoPropShadow, 2.5f)
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Sickly: woozy, he tips over very slowly, saves himself with windmilling arms, and starts to tip the other way. */
private object SlowTopple : MoAct("sickly_slow_topple", MoOccasion.Sickly, intensity = MoIntensity.Strong) {
    private val leaning = MoArm(Offset(28f, 2f), bend = 0.2f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.5f)
        val h = cycle(t, 7f, offset = 0.2f)
        val first = if (v.chance(50, salt = 1)) 1f else -1f
        val side = if (h < 0.5f) first else -first
        val q = (h * 2f).mod(1f)
        // As far as he can lean and still have a foot flat on the floor.
        val amp = v.between(FOOTING - 1.5f, FOOTING - 0.5f, salt = 2)
        val turns = 1 + v.pick(2, salt = 3)

        // The save overshoots to -2, which is the +2 the lean to the other side starts from.
        val lean = when {
            q < 0.62f -> mix(2f, amp, ease(q / 0.62f))
            q < 0.68f -> amp + wave(t, 0.09f) * 0.5f
            else -> mix(amp, -2f, ramp(q, 0.68f, 0.96f))
        }
        val far = abs(lean) / amp
        val saving = q >= 0.62f
        val relief = ramp(q, 0.92f, 1f)

        val windmill = ramp(q, 0.62f, 0.66f) * (1f - ramp(q, 0.86f, 0.95f))
        val angle = 2f * PI.toFloat() * turns * (q - 0.62f) / 0.3f
        fun arm(armSide: Float): MoArm {
            val resting = mix(MoArm.Down, leaning, max(lean * side * armSide, 0f) / amp)
            val turn = angle + if (armSide > 0f) 0f else PI.toFloat()
            // Low and close to the shoulder: a high mitten has the most leverage under the tilt, and
            // at the far side of a full lean it would be carried out of the frame.
            val whirl = MoArm(Offset(18f + 12f * cos(turn), -12f + 30f * sin(turn)), bend = 0.3f)
            return mix(resting, whirl, windmill)
        }

        val drowsy = MoEye(lidDrop = 0.2f + 0.5f * far, gaze = Offset(side * 0.5f, 0.3f))
        val eye = when {
            !saving -> drowsy
            q < 0.70f && v.chance(35, salt = 4) -> MoEye(shape = MoEyeShape.Spiral, scale = 1.06f)
            else -> MoEye(
                iris = mix(0.5f, 0.76f, relief),
                scale = mix(1.06f, 1f, relief),
                lidDrop = mix(0f, 0.2f + 0.5f * 2f / amp, relief),
                gaze = mix(Offset(side * 0.3f, -0.3f), Offset(-side * 0.5f, 0.3f), relief),
            )
        }
        // The foot on the high side peels off the floor as his weight leaves it, and kicks out for the save.
        val peeling = ramp(far, 0.6f, 1f)
        val foot = MoLeg(lift = 3f * peeling + 13f * windmill, swing = 8f * windmill, roll = 22f * peeling)
        return idle.copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            brows = if (saving && q < 0.92f) MoBrows(MoBrowKind.Raised, lift = 6f) else MoBrows(MoBrowKind.Worried),
            mouth = when {
                !saving -> MoMouth.Wavy
                q < 0.92f -> MoMouth.Zigzag
                else -> MoMouth.Oh(7f)
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            armsInFront = true,
            legs = if (side > 0f) MoLegs(left = foot) else MoLegs(right = foot),
            tilt = side * lean,
            // His flame hangs the other way like a counterweight, but not so far that it hides the lean.
            sway = idle.sway - side * lean * 2.6f,
            // He hangs over the one leg that still carries him, and it straightens under him.
            hips = Offset(0f, -8f * far),
            shake = if (q in 0.62f..0.68f) wave(t, 0.06f) * 1.5f else 0f,
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val h = cycle(t, 7f, offset = 0.2f)
        val first = if (v.chance(50, salt = 1)) 1f else -1f
        val side = if (h < 0.5f) first else -first
        val q = (h * 2f).mod(1f)
        if (q > 0.9f) {
            val k = (q - 0.9f) / 0.1f
            puffAway(rig.mouth + Offset(-side * 12f, 6f), rig.mouth + Offset(-side * 70f, 18f), k, size = 10f)
        }
    }

    override val sparkles get() = false
}

/** Sickly: a tablet fizzes in the glass of water he is about to drink. He watches it with no opinion whatsoever, and has none for us either. */
private object VitaminFizz : MoAct("sickly_vitamin_fizz", MoOccasion.Sickly, intensity = MoIntensity.Mild) {
    private const val BUBBLES = 18
    private const val SPITS = 6

    /** Half the width of the glass at its rim and at its foot, and how high and how full it is. */
    private const val RIM = 30f
    private const val FOOT = 24f
    private const val HEIGHT = 82f
    private const val SURFACE = 24f

    /** How far he stands from the middle: the glass has room to be as large as the point it makes, and stays clear of his eye. */
    private const val ASIDE = 35f

    /** How long he follows one bubble. */
    private const val CLIMB = 2.4f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** One spit lands on him with every bubble, and he blinks. */
    private fun splash(t: Float) = twitch(t, CLIMB, beat = 0.2f, offset = 0.08f)

    /** How far he has turned to us, after every third spit. */
    private fun deadpan(t: Float) = track(cycle(t, 3f * CLIMB) * 3f * CLIMB, 2.55f to 0f, 2.95f to 1f, 4f to 1f, 4.45f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.7f)
        val s = side(v)
        val splash = splash(t)
        val deadpan = deadpan(t)
        val facing = s * mix(36f, 12f, deadpan)
        // He is not suffering, he is unimpressed: the gaze climbs with a bubble and snaps back for the next, like an
        // eye reading lines. His face goes along with it, and nothing in it moves.
        val climb = cycle(t, CLIMB)
        val atTheBubble = Offset(s * 0.6f, 0.3f - 0.7f * climb)
        val watch = MoEye(lidDrop = 0.4f, gaze = mix(atTheBubble, Offset.Zero, deadpan), open = 1f - 0.8f * splash)
        val holding = MoArm(Offset(ASIDE + 4f, -14f), bend = 0.15f).stayingPut(MoBodies.of(body), s, facing)
        return idle.copy(
            leftEye = watch,
            rightEye = watch,
            brows = MoBrows(),
            mouth = MoMouth.Flat(10f),
            leftArm = if (s < 0f) holding else MoArm.Down,
            rightArm = if (s > 0f) holding else MoArm.Down,
            legs = MoLegs(turned = s * 0.3f),
            facing = facing,
            nod = mix(mix(6f, -6f, climb * (1f - ease((climb - 0.88f) / 0.12f))), 0f, deadpan),
            flare = 6f * splash,
            tilt = s * 2f,
            offset = Offset(-s * ASIDE, 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        // His hand lies round the near wall, which leaves the tablet at the bottom to be seen.
        val top = hand + Offset(s * 24f, -44f)
        val tablet = v.of(listOf(MoPropWhite to MoPropGrey, MoPropPink to MoPropPinkDark, MoPropMint to MoPropTealDark), salt = 2)
        val water = top.y + SURFACE

        // Medicine, but with a straw: some days he insists on it.
        if (v.chance(60, salt = 4)) {
            limb(top + Offset(-s * 8f, HEIGHT - 12f), top + Offset(s * 12f, -26f), MoPropPink, 5f)
            limb(top + Offset(s * 12f, -26f), top + Offset(s * 27f, -32f), MoPropPink, 5f)
        }
        glass(top)
        tablet(top + Offset(s * 2f + wave(t, 0.13f), HEIGHT - 16f), tablet)
        for (index in 0 until BUBBLES) {
            val rise = cycle(t, 1.5f + 0.1f * (index % 4), offset = index * 0.382f)
            // Another step than the offset's: with the same one the bubbles would climb in a single slanting row.
            val lane = (index * 0.755f).mod(1f) * 2f - 1f
            val at = Offset(top.x + lane * (9f + 13f * rise) + 2f * sin(rise * 9f + index), mix(top.y + HEIGHT - 30f, water + 3f, rise))
            drawCircle(MoPropWhite, (1.6f + 0.6f * (index % 3) + rise) * ease(rise / 0.1f), at)
        }
        // The head of foam it raises, and the spit that jumps out over the rim.
        for (bead in -4..4) {
            drawCircle(MoPropWhite, 4.6f + 1.4f * wave(t + bead * 0.7f, 0.8f), Offset(top.x + bead * 5.6f, water + (bead and 1) * 2f))
        }
        for (spit in 0 until SPITS) {
            val fly = cycle(t, 0.9f + 0.13f * (spit % 3), offset = 0.35f + spit * 0.382f)
            val lane = (spit - (SPITS - 1) / 2f) / (SPITS / 2f)
            val high = (26f + 14f * (spit * 0.618f).mod(1f)) * sin(fly * 2.5f)
            drawCircle(MoPropWhite, 3.6f * (1f - fly * fly), Offset(top.x + lane * (14f + 22f * fly), water - 6f - high))
        }
        // Light down one side, over everything in the glass.
        limb(top + Offset(-RIM + 8f, 32f), top + Offset(-FOOT + 6f, HEIGHT - 18f), MoPropWhite.copy(alpha = 0.7f), 4f)
        grip(rig, s)
    }

    /** A tumbler of water, its rim's middle at [top]. */
    private fun DrawScope.glass(top: Offset) {
        fun wall(side: Float, down: Float) = Offset(top.x + side * mix(RIM, FOOT, down / HEIGHT), top.y + down)
        fun filled(from: Float, colour: Color) = drawPath(
            Path().apply {
                moveTo(wall(-1f, from).x, wall(-1f, from).y)
                for (corner in listOf(wall(1f, from), wall(1f, HEIGHT), wall(-1f, HEIGHT))) lineTo(corner.x, corner.y)
                close()
            },
            colour,
        )
        filled(0f, MoPropGlass)
        filled(SURFACE, MoPropWater)
        limb(wall(-1f, HEIGHT - 2f), wall(1f, HEIGHT - 2f), MoPropSilver, 7f)
        for (side in listOf(-1f, 1f)) limb(wall(side, 0f), wall(side, HEIGHT - 2f), MoPropSilver, 4f)
    }

    /** A round tablet leaning on the bottom of the glass: a thick edge, and the line it breaks along. */
    private fun DrawScope.tablet(at: Offset, colours: Pair<Color, Color>) {
        val (face, edge) = colours
        withTransform({ rotate(-14f, at) }) {
            oval(at + Offset(0f, 5f), 17f, 12f, edge)
            oval(at, 17f, 12f, face)
            limb(at + Offset(-11f, 0f), at + Offset(11f, 0f), edge, 3f)
        }
    }

    override val sparkles get() = false
}

/** Sickly: a snail pulls his medicine past on a little cart. His whole face goes with it, and he is too slow today to catch even that. */
private object SnailCourier : MoAct("sickly_snail_courier", MoOccasion.Sickly, intensity = MoIntensity.Mild) {
    private const val STRETCHES = 7

    /** How far its middle starts and ends outside the picture, so that snail and cart are gone at both ends. */
    private const val OUTSIDE = 120f

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // Slow for a courier, quick for him: short enough that the crossing is visibly under way.
    private fun round(t: Float) = cycle(t, 13f, offset = 0.27f)

    /** How far through its stretches the snail is: it crosses in the first 70 percent of a round. */
    private fun stretch(u: Float): Float = (u / 0.7f).coerceIn(0f, 1f) * STRETCHES

    /** How far across the snail is, from 0 to 1: each stretch ends in a little rest. */
    private fun across(u: Float): Float {
        val at = stretch(u)
        val done = min(floor(at), STRETCHES.toFloat())
        return (done + ease((at - done) / 0.6f)) / STRETCHES
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.6f)
        val d = direction(v)
        val u = round(t)
        // Once it is gone he sighs at the viewer, then looks to the side it comes round from.
        val sigh = ramp(u, 0.80f, 0.83f) * (1f - ramp(u, 0.90f, 0.93f))
        // The cart is before him once the snail is well past his middle. His face rests whenever the snail does.
        val following = ((across(u) - 0.61f) / 0.22f).coerceIn(-1f, 1f)
        val face = d * mix(following, -1f, ramp(u, 0.92f, 1f)) * (1f - sigh)
        val facing = 40f * face
        val eye = MoEye(lidDrop = 0.3f, gaze = mix(Offset(0.5f * face, 0.7f), Offset(0f, -0.2f), sigh))
        // He starts after it once the cart is as good as gone, and arrives over empty floor.
        val reach = ramp(u, 0.62f, 0.73f) * (1f - ramp(u, 0.76f, 0.82f))
        val after = mix(MoArm.Down, MoArm(Offset(40f, 50f), bend = 0.1f).stayingPut(MoBodies.of(body), d, facing), reach)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried),
            mouth = if (sigh > 0.5f) MoMouth.Oh(5f) else MoMouth.Flat(10f),
            leftArm = if (d < 0f) after else MoArm.Down,
            rightArm = if (d > 0f) after else MoArm.Down,
            legs = MoLegs(turned = 0f),
            facing = facing,
            // No further down, or the bottle rolls past in front of his mouth.
            nod = (if (body == MoBodyKind.Low) 5f else 12f) * (1f - sigh),
            squash = idle.squash - 0.04f * reach - 0.02f * sigh,
            tilt = d * 5f * reach,
            shake = wave(t, 1.3f) * 1.2f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        puffAway(rig.mouth + Offset(direction(v) * 12f, 6f), rig.mouth + Offset(direction(v) * 70f, 18f), (round(t) - 0.82f) / 0.09f, size = 10f)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val u = round(t)
        if (u >= 0.7f) return
        val d = direction(v)
        val (start, end) = (picture.left - OUTSIDE to picture.right + OUTSIDE).let { (left, right) -> if (d > 0f) left to right else right to left }
        val x = mix(start, end, across(u))
        val at = stretch(u)
        val moving = ((at - floor(at)) / 0.6f).coerceIn(0f, 1f)
        val shell = v.of(listOf(MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropOrange to MoPropRedDark), salt = 2)
        val bottle = v.of(listOf(MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark, MoPropYellow to MoPropYellowDark), salt = 3)
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            // Drawn looking right and turned round for the other way, about the point it moves by.
            withTransform({ scale(d, 1f, Offset(x, FEET)) }) {
                // The cart rolls as far as the snail does. It is hitched on first, so the rope ends in the shell.
                cart(x - 74f, rolled = d * (x - start), bottle)
                limb(Offset(x - 46f, FEET - 13f), Offset(x - 14f, FEET - 24f), MoPropBrown, 3f)
                snail(x + 14f, t, stretched = sin(moving * PI.toFloat()), shell)
            }
        }
    }

    /** A snail in profile, its shell at [x]. The head goes first and the tail is pulled after, which is how a snail gets anywhere. */
    private fun DrawScope.snail(x: Float, t: Float, stretched: Float, shell: Pair<Color, Color>) {
        val head = x + 30f + 6f * stretched
        floorShadow(x, 38f, MoPropShadow)
        limb(Offset(x - 30f, FEET - 8f), Offset(head, FEET - 8f), MoPropSand, 16f)
        limb(Offset(head, FEET - 8f), Offset(head + 3f, FEET - 20f), MoPropSand, 15f)
        for (stalk in 0..1) {
            val from = Offset(head + stalk * 7f - 1f, FEET - 22f)
            val to = from + Offset(3f + wave(t + stalk * 0.2f, 0.6f) * 2f, -17f)
            limb(from, to, MoPropSand, 3.5f)
            drawCircle(MoPropSand, 4.5f, to)
            drawCircle(MoPropInk, 2f, to + Offset(1.2f, 0f))
        }
        val (face, spiral) = shell
        val middle = Offset(x - 5f, FEET - 27f)
        drawCircle(face, 21f, middle)
        drawCircle(spiral, 12f, middle, style = Stroke(4f))
        drawCircle(spiral, 4f, middle)
    }

    /** A little flat cart on two wheels, with his medicine standing on it. */
    private fun DrawScope.cart(x: Float, rolled: Float, bottle: Pair<Color, Color>) {
        floorShadow(x, 32f, MoPropShadow)
        medicineBottle(Offset(x, FEET - 18f), bottle, size = 0.95f)
        chunk(Offset(x, FEET - 15f), width = 58f, height = 8f, colour = MoPropWood, ledge = MoPropWoodDark, corner = 3f, drop = 3f)
        for (end in listOf(-1f, 1f)) {
            val hub = Offset(x + end * 18f, FEET - 8f)
            drawCircle(MoPropGreyDark, 8f, hub)
            val angle = rolled / 8f
            val spoke = Offset(cos(angle), sin(angle)) * 5f
            limb(hub - spoke, hub + spoke, MoPropSilver, 2.5f)
        }
    }

    override val ownsTheFloor get() = true
}

/** Sickly: too hot, with his tongue out and a mitten fanning; one hopeful beat; then too cold, hugging himself. */
private object TooHotTooCold : MoAct("sickly_too_hot_too_cold", MoOccasion.Sickly) {
    private val hug = MoArm(Offset(-58f, 30f), bend = -0.5f)

    /** Where he is between the fever (1) and the chills (-1); clipped, so each spell holds for a while. */
    private fun fever(t: Float, v: MoVariant): Float {
        val period = v.between(7f, 9f, salt = 3)
        val start = if (v.chance(50, salt = 1)) 0.25f else 0.75f
        return (1.6f * sin((cycle(t, period, offset = start)) * 2f * PI.toFloat())).coerceIn(-1f, 1f)
    }

    private fun fanSide(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.8f)
        val k = fever(t, v)
        val hot = max(k, 0f)
        val cold = max(-k, 0f)
        val right = 1f - min(abs(k) / 0.3f, 1f)
        val f = fanSide(v)

        // It flaps beside his face, clear of his silhouette and never over an eye, and only as hard as he is hot.
        val fan = MoArm(Offset(26f + wave(t, 0.22f) * 12f * hot, -46f + wave(t, 0.44f) * 4f * hot), bend = 0.6f)
        fun arm(side: Float): MoArm = when {
            k < 0f -> mix(MoArm.Down, hug, ease(cold))
            side == f -> swung(MoArm.Down, fan, ease(hot))
            else -> MoArm.Down
        }
        val eye = MoEye(lidDrop = 0.5f * hot, iris = mix(0.76f, 0.6f, cold), lid = -0.2f * cold)
        // In the chills he stamps from one foot to the other.
        val stamp = wave(t, 0.44f) * cold
        return idle.copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            brows = when {
                right > 0f -> MoBrows(MoBrowKind.Raised, lift = 3f * right)
                else -> MoBrows(MoBrowKind.Worried, lift = 3f * cold)
            },
            mouth = when {
                k > 0.3f -> MoMouth.TongueOut
                k < -0.3f -> MoMouth.Gritted
                else -> MoMouth.Smile(width = 12f, depth = 10f)
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            // Always in front: the hug needs it, and switching sides of the body mid-loop would show.
            armsInFront = true,
            legs = MoLegs(MoLeg(lift = 9f * max(stamp, 0f)), MoLeg(lift = 9f * max(-stamp, 0f))),
            hips = Offset(4f * stamp, 0f),
            flare = 22f * hot - 8f * cold,
            squash = idle.squash + 0.05f * hot - 0.06f * cold,
            shake = wave(t, 0.06f) * 2f * cold,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val k = fever(t, v)
        val hot = max(k, 0f)
        val cold = max(-k, 0f)
        // Sweat rolls down the cheek the mitten is not fanning.
        val f = fanSide(v)
        val cheek = if (f > 0f) rig.leftEye else rig.rightEye
        val drops = if (v.chance(40, salt = 4)) 2 else 1
        for (index in 0 until drops) {
            val fall = cycle(t, 1.5f, offset = index * 0.5f)
            // Just outside his silhouette, beside the cheek, where water blue shows up.
            val at = cheek + Offset(-f * (64f + index * 12f), -44f - index * 22f + 58f * fall)
            drop(at, 7f, MoPropWater.copy(alpha = hot * ramp(fall, 0f, 0.12f) * (1f - fall * fall)))
        }
        // The little draught his mitten makes, on its way to his face.
        val hand = if (f > 0f) rig.rightHand else rig.leftHand
        val flap = wave(t, 0.22f)
        for (row in 0..1) {
            val from = hand + Offset(-f * (20f + 4f * flap), -12f + row * 14f)
            limb(from, from + Offset(-f * 12f, 0f), MoPropWhite.copy(alpha = 0.85f * hot * (0.5f + 0.5f * flap)), 4f)
        }
        for (side in listOf(-1f, 1f)) {
            for (row in 0..1) {
                val at = rig.mouth + Offset(side * (112f + row * 6f + wave(t, 0.2f) * 3f), 6f - row * 30f)
                limb(at, at + Offset(side * 7f, -7f), MoPropSky.copy(alpha = cold), 4f)
                limb(at + Offset(side * 7f, -7f), at + Offset(side * 14f, 0f), MoPropSky.copy(alpha = cold), 4f)
            }
        }
    }

    override val sparkles get() = false
}

/** Sickly: a spoonful of medicine creeps toward a mouth clamped shut that turns away from it, and every time he loses his nerve. */
private object TheSpoonful : MoAct("sickly_the_spoonful", MoOccasion.Sickly) {
    /**
     * From the mitten in to the bowl and down to it, [close] to his mouth from 0 to 1. A spoon is one rigid thing: only the
     * hand brings it closer, and lays it flatter as it does.
     */
    private fun handle(close: Float) = Offset(101f, 0f).turnedBy(mix(36f, 18f, close))

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun turn(t: Float) = cycle(t, 6.5f, offset = 0.30f)

    /** How close the spoon has come: up in small brave steps, a trembling hold, and back down. */
    private fun approach(p: Float, v: MoVariant): Float {
        val steps = 2 + v.pick(2, salt = 3)
        val x = (p / 0.55f).coerceIn(0f, 1f) * steps
        val done = min(floor(x), steps.toFloat())
        val up = (done + ease((x - done) * 2f)) / steps
        return up * (1f - ramp(p, 0.65f, 0.78f))
    }

    private fun tremble(p: Float) = if (p in 0.55f..0.65f) 1f else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val idle = moIdle(t, energy = 0.7f)
        val s = side(v)
        val p = turn(t)
        val a = approach(p, v)
        val sheepish = ramp(p, 0.78f, 0.82f) * (1f - ramp(p, 0.94f, 1f))
        // With every step it takes his face goes as far away from it, while his eye stays on it.
        val facing = -s * 20f * a * (1f - sheepish)
        // The bowl comes after his mouth at its height, on either body, which keeps it under his eye. The mitten is up beside
        // him and his arm behind him, or his own arm would lie along the handle and hide it.
        val figure = MoBodies.of(body)
        val bowl = figure.seen(figure.mouth, half = 11f, facing).at + mix(Offset(s * 57f, 12f), Offset(s * 34f, 6f), a)
        val hand = bowl + handle(a).let { Offset(s * it.x, -it.y) }
        val spoonArm = MoArm(figure.reachTo(hand, s, facing), bend = 0.3f, inFront = false)
        val bracing = mix(MoArm.Down, MoArm(Offset(36f, 4f), bend = 0.1f).stayingPut(figure, -s, facing), a)
        val eyeing = MoEye(iris = mix(0.55f, 0.76f, sheepish), gaze = mix(Offset(s * (0.3f - 0.4f * a), 0.9f), Offset(0f, -0.2f), sheepish))
        val squeezed = MoEye(open = 0.15f + 0.85f * (1f - a), gaze = mix(Offset(s * 0.3f, 0.5f), Offset(0f, -0.2f), sheepish))
        return idle.copy(
            palette = MoPalettes.Queasy,
            leftEye = if (s < 0f) eyeing else squeezed,
            rightEye = if (s > 0f) eyeing else squeezed,
            brows = if (sheepish > 0.5f) MoBrows(MoBrowKind.Raised, lift = 4f) else MoBrows(MoBrowKind.Worried, lift = 2f, skew = 4f),
            mouth = if (sheepish > 0.5f) MoMouth.Wavy else MoMouth.Pout,
            leftArm = if (s < 0f) spoonArm else bracing,
            rightArm = if (s > 0f) spoonArm else bracing,
            facing = facing,
            // All of him leans away from it, the tip most of all.
            tilt = -s * (3f + 5f * a) * (1f - sheepish),
            sway = idle.sway - s * (8f + 16f * a) * (1f - sheepish),
            squash = idle.squash - 0.02f * a,
            shake = wave(t, 0.06f) * 1.4f * tremble(p),
            blinks = a <= 0f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        val p = turn(t)
        // It stops a pout's width short of his lips.
        val bowl = hand + handle(approach(p, v)).let { Offset(-s * it.x, it.y) }
        val syrup = syrup(v)
        val wobble = wave(t, 0.3f) * (1f + 2f * tremble(p))
        limb(hand - (bowl - hand) * 0.15f, bowl + Offset(s * 14f, -1f), MoPropSteel, 7f)
        if (v.chance(40, salt = 4)) drop(bowl + Offset(0f, 9f), 3.5f + pulse(t, 1.8f) * 1.5f, syrup.first)
        // Seen a little from above, so the bowl is a bowl and the medicine lies in it.
        oval(bowl + Offset(0f, 4f), 20f, 11f, MoPropSteel)
        oval(bowl, 20f, 11f, MoPropSilver)
        oval(bowl + Offset(0f, 0.5f), 15.5f + wobble, 7.5f, syrup.first)
        drawCircle(MoPropWhite.copy(alpha = 0.7f), 2.5f, bowl + Offset(-6f, -2f))
        grip(rig, s)
    }

    /** The bottle it came out of stands under his spoon, and says that this is no treat. */
    override fun DrawScope.world(t: Float, v: MoVariant) {
        val x = CENTRE + side(v) * 141f
        floorShadow(x, 20f, MoPropShadow)
        medicineBottle(Offset(x, FEET), syrup(v))
    }

    private fun syrup(v: MoVariant) = v.of(
        listOf(MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark, MoPropOrange to MoPropRedDark, MoPropPurple to MoPropPurpleDark),
        salt = 2,
    )

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val sicklyActs2: List<MoAct> = listOf(
    TissueInTheAir,
    SlowTopple,
    VitaminFizz,
    SnailCourier,
    TooHotTooCold,
    TheSpoonful,
)
