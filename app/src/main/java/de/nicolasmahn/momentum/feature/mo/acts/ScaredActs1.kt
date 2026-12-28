package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoHusk
import de.nicolasmahn.momentum.core.ui.theme.MoHuskCrack
import de.nicolasmahn.momentum.core.ui.theme.MoHuskLedge
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropGlass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropNight
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.FOOTING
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
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.likeness
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.nodsDown
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Scared, part one: no freeze is left and the day is running out. Most of these are small frights
 * he could keep up for a while; only the shape behind him takes him over and turns him pale.
 */

/** How far [c] is through the stretch from [from] to [to], from 0 to 1. The stretches are constants, never empty. */
private fun span(c: Float, from: Float, to: Float): Float = ((c - from) / (to - from)).coerceIn(0f, 1f)

/**
 * A bead of cold sweat that leaps off him beside [eye], [fly] of the way through its flight from 0
 * to 1. It stays in the dark next to him and above his eyes: any lower, or on his face, it is a tear.
 */
internal fun DrawScope.coldSweat(eye: Offset, side: Float, fly: Float, size: Float = 8f) {
    val at = eye + Offset(side * (63f + 11f * fly), -80f + 48f * fly * fly)
    drop(at, size * ease(fly / 0.15f), MoPropWater.copy(alpha = min(1f, 3f * (1f - fly))))
}

/** One pointed leaf, [length] long, that grows from [foot] along [degrees], where 0 points right and -90 up. */
private fun DrawScope.leafBlade(foot: Offset, degrees: Float, length: Float, colour: Color, vein: Color) {
    withTransform({
        translate(foot.x, foot.y)
        rotate(degrees, Offset.Zero)
    }) {
        val blade = Path().apply {
            moveTo(0f, 0f)
            cubicTo(0.18f * length, -0.34f * length, 0.64f * length, -0.34f * length, length, 0f)
            cubicTo(0.64f * length, 0.3f * length, 0.18f * length, 0.3f * length, 0f, 0f)
            close()
        }
        drawPath(blade, colour)
        limb(Offset(3f, 0f), Offset(0.68f * length, 0f), vein, 3f)
    }
}

/** Where his eye on a [side] is when he looks front: sweat that flies off from here stays off his fire as his face turns away. */
private fun MoBody.besideHisEye(side: Float) = Offset(if (side < 0f) leftEyeX else rightEyeX, eyeY)

/** The reach that puts a mitten on the eye of its own side, on whichever body he has. */
private fun overTheEye(b: MoBody, left: Boolean): Offset {
    val eyeFromCentre = if (left) CENTRE - b.leftEyeX else b.rightEyeX - CENTRE
    return Offset(-(b.shoulderHalf - eyeFromCentre), b.eyeY - b.shoulderY)
}

/** Both mittens over his eyes; one slides down to the cheek so that eye can peek, then the other. */
private object ScaredOneEyeAtATime : MoAct("scared_one_eye_at_a_time", MoOccasion.Scared) {
    private const val LOOP = 4.8f

    /** How large a shut eye is under a mitten. The ends of its lashes look out on both sides, or his eyes are gone. */
    private const val COVERED = 0.85f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val c = cycle(t, LOOP, offset = 0.1f)
        val leftPeeks = (c < 0.5f) == v.chance(50, salt = 1)
        val turn = (c * 2f).mod(1f)
        val peek = ease(turn / 0.1f) * (1f - ease((turn - v.between(0.5f, 0.68f, salt = 2)) / 0.1f))

        fun arm(left: Boolean): MoArm {
            val cover = overTheEye(b, left)
            return if (left == leftPeeks) {
                MoArm(cover + Offset(4f, 40f) * peek, bend = 0.55f)
            } else {
                MoArm(cover + Offset(0f, wave(t, 0.1f) * 1.5f), bend = 0.55f)
            }
        }
        val gaze = if (v.chance(40, salt = 3)) Offset(0f, -0.9f) else Offset((sin(t * 5f) * 3f).coerceIn(-1f, 1f) * 0.75f, -0.2f)
        val peeking = if (peek > 0.4f) {
            MoEye(open = ease((peek - 0.4f) / 0.4f), iris = 0.3f, scale = 1.12f, gaze = gaze)
        } else {
            MoEye(shape = MoEyeShape.Shut, scale = mix(COVERED, 1f, (peek / 0.4f).coerceAtMost(1f)))
        }
        val covered = MoEye(shape = MoEyeShape.Shut, scale = COVERED)
        return moIdle(t, energy = 0.6f).copy(
            leftEye = if (leftPeeks) peeking else covered,
            rightEye = if (leftPeeks) covered else peeking,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f + 3f * peek),
            mouth = MoMouth.Zigzag,
            leftArm = arm(left = true),
            rightArm = arm(left = false),
            armsInFront = true,
            // His toes turn in, and he trembles over feet that do not dare to move.
            legs = MoLegs(MoLeg(swing = 3f, toe = 1f), MoLeg(swing = 3f, toe = -1f)),
            hips = Offset(wave(t, 0.17f) * 1.5f, 0f),
            // His tip stands on end each time a mitten comes down; the offset lines it up with the peeks.
            flare = 20f * twitch(t, LOOP / 2f, beat = 0.5f, offset = 0.2f),
            shake = wave(t, 0.07f),
            squash = -0.02f,
            blinks = false,
            // An eye he covers does not say that he is afraid.
            temper = MoTempers.Shy,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        for (index in 0..v.pick(2, salt = 4)) {
            val side = if (index == 0) -1f else 1f
            coldSweat(if (index == 0) rig.leftEye else rig.rightEye, side, cycle(t, 1.2f, offset = 0.25f + index * 0.45f))
        }
    }
}

/** The last of the day runs through an hourglass: at the last grains he grabs it and heaves it over, and has one moment's peace. */
private object HaulingTimeOver : MoAct("scared_holding_time_level", MoOccasion.Scared) {
    private const val HALF_HEIGHT = 50f
    private const val GLASS = HALF_HEIGHT - 7f
    private const val STANDS_ASIDE = 34f

    // The sand is through a moment before he turns it over, and runs again as soon as the glass stands.
    private const val RUN_OUT = 0.7f
    private const val HAULS = 0.74f
    private const val HAULED = 0.86f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    /** Where in the loop he is. At t = 0 the last sand is running and he is at his most frightened. */
    private fun at(t: Float, v: MoVariant) = cycle(t, v.between(4.4f, 5.6f, salt = 4), offset = 0.56f)

    private fun haul(c: Float) = ease(span(c, HAULS, HAULED))

    /** How much of the sand is through. */
    private fun run(c: Float) = span((c - HAULED).mod(1f), 0f, RUN_OUT - HAULED + 1f)

    private fun dread(c: Float) = ease(span(c, 0.16f, 0.45f)) * (1f - ease(span(c, 0.83f, 0.92f)))

    /** The middle of the glass. He lifts it clear of the floor on its way round, or its corners would go through it. */
    private fun middle(s: Float, c: Float) = Offset(CENTRE + s * 101f, FEET - HALF_HEIGHT - 20f * sin(haul(c) * PI.toFloat()))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val s = side(v)
        val c = at(t, v)
        val dread = dread(c)
        val hauling = pulse(haul(c), 1f)
        // His mitten lies on the upper end, fingers over its edge. It takes the glass by the waist and holds on until it
        // stands again: a glass that turns beside a mitten that has let go turns by itself.
        val grip = ease(span(c, 0.67f, HAULS)) * (1f - ease(span(c, HAULED, 0.95f)))
        val top = middle(s, 0f) + Offset(-s * 6f, -HALF_HEIGHT - 5f)
        val hand = mix(top, middle(s, c), grip) - Offset(s * 10f * sin(grip * PI.toFloat()), 0f)
        // At the height of his fright he turns to the viewer: do they see this?
        val pleads = ease(span(c, 0.46f, 0.52f)) * (1f - ease(span(c, 0.63f, 0.69f)))
        val idle = moIdle(t, energy = 0.7f)
        val stance = idle.copy(
            legs = MoLegs(turned = s * 0.3f),
            offset = Offset(-s * STANDS_ASIDE, 0f),
            // A little less while he heaves, or his gritted teeth would go round his edge.
            facing = s * (mix(37f, 12f, pleads) - 12f * grip),
            nod = body.nodsDown(12f, most = 9f) * (1f - pleads),
            sway = idle.sway - s * 18f * hauling,
            squash = idle.squash - 0.05f * hauling,
            shake = wave(t, 0.07f) * dread * (1f - hauling),
        )
        val onTheGlass = MoArm(
            stance.reachTo(hand, s, b),
            bend = 0.02f,
            inFront = false,
            thumb = 0f,
            hold = if (grip < 0.1f) MoHold.Over else MoHold.Around,
        )
        // The other mitten goes up to keep his balance. He stands too near the edge to throw it out.
        val cheek = b.seen(Offset(CENTRE - s * (b.shoulderHalf - 14f), b.shoulderY - 6f), 6f, stance.facing, stance.nod).at
        val onHisCheek = MoArm(b.reachTo(cheek, -s, stance.facing), bend = 0.8f, thumb = 0f)
        val free = mix(mix(MoArm.Down, onHisCheek, dread), MoArm(Offset(21f, -46f), bend = 0.4f), hauling)
        val eye = MoEye(iris = 0.62f - 0.24f * dread, scale = 1f + 0.06f * dread, gaze = Offset(s * 0.7f, 0.5f) * (1f - pleads))
        return stance.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 1f + 5f * dread),
            mouth = when {
                hauling > 0.1f -> MoMouth.Gritted
                dread > 0.75f -> MoMouth.Oh(size = 8f)
                dread > 0.2f -> MoMouth.Wavy
                else -> MoMouth.Smile(width = 11f, depth = 7f)
            },
            leftArm = if (s < 0f) onTheGlass else free,
            rightArm = if (s < 0f) free else onTheGlass,
            armsInFront = true,
        )
    }

    /** One bulb with its neck at the origin: the upper one for -1, the lower one for 1. */
    private fun bulb(side: Float) = Path().apply {
        moveTo(-4f, 0f)
        cubicTo(-5f, side * 14f, -22f, side * 15f, -20f, side * GLASS)
        lineTo(20f, side * GLASS)
        cubicTo(22f, side * 15f, 5f, side * 14f, 4f, 0f)
        close()
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (cap, capDark) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark), salt = 1)
        val sand = v.of(listOf(MoPropGold, MoPropOrange, MoPropPink), salt = 2)
        val s = side(v)
        val c = at(t, v)
        val at = middle(s, c)
        val run = run(c)
        // Turned all the way round it is the glass it was, with the full bulb above again.
        val turned = if (c < HAULED) -s * 180f * haul(c) else 0f

        floorShadow(at.x, 30f, MoPropShadow)
        withTransform({
            translate(at.x, at.y)
            rotate(turned, Offset.Zero)
        }) {
            for (side in listOf(-1f, 1f)) drawPath(bulb(side), MoPropGlass.copy(alpha = 0.9f))
            // The bulbs are cones, so the last sand goes fast and the first hardly shows. That is the fright of it.
            val left = GLASS * sqrt(1f - run)
            clipPath(bulb(-1f)) { drawRect(sand, Offset(-HALF_HEIGHT, -left), Size(2f * HALF_HEIGHT, left)) }
            val heap = GLASS * (1f - sqrt(1f - run))
            clipPath(bulb(1f)) {
                drawRect(sand, Offset(-HALF_HEIGHT, GLASS - heap), Size(2f * HALF_HEIGHT, heap))
                if (run > 0f && run < 1f) limb(Offset.Zero, Offset(0f, GLASS), sand, 4f)
            }
            curve(Offset(-13f, -35f), Offset(-14f, -24f), Offset(-9f, -17f), MoPropWhite.copy(alpha = 0.7f), 3.5f)
            curve(Offset(13f, 35f), Offset(14f, 24f), Offset(9f, 17f), MoPropWhite.copy(alpha = 0.7f), 3.5f)
            // Two posts and two end plates. Without its frame a glass like this is a bow tie.
            for (post in listOf(-23f, 23f)) limb(Offset(post, -GLASS), Offset(post, GLASS), capDark, 5f)
            for (end in listOf(-1f, 1f)) {
                block(Offset(0f, end * (HALF_HEIGHT - 2f)), 58f, 8f, capDark, corner = 4f)
                block(Offset(0f, end * (HALF_HEIGHT - 5f)), 58f, 8f, cap, corner = 4f)
            }
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        if (dread(at(t, v)) < 0.5f) return
        coldSweat(rig.body.besideHisEye(-s), -s, cycle(t, 1.1f, offset = 0.3f))
    }

    // The glass stands where his neglected things would lie.
    override val ownsTheFloor get() = true
}

/** What he fears to become looms over one shoulder, burnt out and ember-eyed, and ducks behind him whenever he looks. */
private object TheShapeBehindHim : MoAct("scared_the_shape_behind_him", MoOccasion.Scared, intensity = MoIntensity.Strong) {
    private const val LOOP = 6f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** How far up the shape is: up while he looks front, gone within half a second of his look, back by the seam. */
    private fun loom(c: Float): Float = (1f - ease(span(c, 0.5f, 0.55f))) + ease(span(c, 0.8f, 1f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = cycle(t, LOOP)
        val loom = loom(c)
        val quick = v.chance(35, salt = 4)
        val look = if (quick) {
            ease(span(c, 0.51f, 0.57f)) * (1f - ease(span(c, 0.72f, 0.77f)))
        } else {
            ease(span(c, 0.46f, 0.58f)) * (1f - ease(span(c, 0.72f, 0.82f)))
        }
        // Not a glance but a look over his shoulder: it takes his whole face round to send the shape back down.
        val facing = side(v) * 45f * look
        val eye = MoEye(iris = 0.3f, scale = 1.05f, gaze = Offset(side(v) * 0.8f * look, -0.5f * look))
        val b = MoBodies.of(body)
        // The near mitten goes round with him. The far one slides down his side, for its shoulder comes right above it.
        fun huddled(side: Float): MoArm {
            val far = side == side(v)
            val held = MoArm(Offset(-48f, 22f) + if (far) Offset(8f, 12f) * look else Offset.Zero, bend = 0.5f, thumb = 0f)
            val at = hand(b, held, side)
            return held.copy(reach = b.reachTo(if (far) at else b.seen(at, 6f, 0.4f * facing).at, side, facing))
        }
        return moIdle(t, energy = 0.5f).copy(
            palette = MoPalettes.Pale,
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 5f),
            mouth = if (c in 0.64f..0.78f) MoMouth.Oh(size = 6f) else MoMouth.Zigzag,
            leftArm = huddled(-1f),
            rightArm = huddled(1f),
            armsInFront = true,
            legs = MoLeg(swing = -8f).both().copy(turned = side(v) * 0.15f),
            flare = -8f * loom,
            squash = -0.03f,
            shake = wave(t, 0.06f) * 1.4f * loom,
            facing = facing,
            // Up to where its eyes were.
            nod = -17f * look,
            blinks = false,
            // No loose flame gets in front of the eyes behind him.
            temper = MoTempers.Shy.copy(lick = 0.5f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val c = cycle(t, LOOP)
        val loom = loom(c)
        val alpha = ease(loom / 0.25f)
        if (alpha < 0.01f) return
        // It swells a little the longer he does not look. While it is down the swelling can reset unseen.
        val creep = if (c < 0.7f) ease(c / 0.55f) else 0f
        val k = (0.5f + 0.5f * loom) * v.between(0.96f, 1f, salt = 3) * (1f + 0.03f * creep)
        // Behind his back when it is down, and towering over his shoulder when it is up.
        val cx = CENTRE + s * 48f * loom

        // His own outline when he is dying down, drawn out until it towers, with its tip bent toward him.
        fun grown(point: Offset): Offset {
            val height = (FEET - point.y) / (FEET - MoBodies.Low.top)
            return Offset(cx + s * (1.04f * k * (point.x - CENTRE) - 10f * loom * height * height), FEET - 1.46f * k * (FEET - point.y))
        }

        val burntOut = MoBodyKind.Low.likeness(put = ::grown)
        drawPath(burntOut, MoHusk.copy(alpha = alpha))
        clipPath(burntOut) { oval(Offset(cx, FEET - 8f), 105f * k, 40f * k, MoHuskLedge.copy(alpha = alpha)) }
        val crack = listOf(Offset(178f, 256f), Offset(191f, 267f), Offset(181f, 279f), Offset(193f, 291f))
        polyline(MoHuskCrack.copy(alpha = alpha), 5f, crack.map(::grown))

        // Two embers for eyes, up beside his tip where he cannot cover them. They make a dark shape
        // somebody, and somebody who is looking at him.
        val blink = 1f - v.pick(2, salt = 2) * twitch(t, LOOP / 2f, beat = 0.18f, offset = 0.3f)
        for (x in listOf(143f, 171f)) {
            val socket = grown(Offset(x, 225f))
            oval(socket, 10f, 12f * blink, MoPropNight.copy(alpha = alpha))
            oval(socket + Offset(-s * 3f, 2f), 5.5f, 5.5f * blink, MoSpark.copy(alpha = alpha))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        for (index in 0..1) {
            val fly = cycle(t, 1.1f, offset = index * 0.5f)
            coldSweat(rig.body.besideHisEye(-s), -s, fly)
        }
    }

    override val sparkles get() = false

    // The shape rises from the floor beside him, through where his neglected things would lie.
    override val ownsTheFloor get() = true
}

/** A small raincloud creeps toward his flame; he leans away, then blows it back to the edge in one long breath. */
private object BlowingTheCloudBack : MoAct("scared_blowing_the_cloud_back", MoOccasion.Scared, intensity = MoIntensity.Mild) {
    private const val LOOP = 5f
    private const val SIZE = 34f

    private fun at(t: Float) = cycle(t, LOOP, offset = 0.35f)

    /** How close the cloud is: three seconds of creeping, held while he breathes in, blown away fast. */
    private fun near(c: Float) = ease(c / 0.6f) * (1f - ease(span(c, 0.71f, 0.83f)))

    private fun blow(c: Float) = ease(span(c, 0.7f, 0.73f)) * (1f - ease(span(c, 0.82f, 0.9f)))

    /** With the cloud gone he looks at the viewer, relieved, until it comes creeping back. */
    private fun relief(t: Float): Float {
        val after = (at(t) - 0.86f).mod(1f)
        return ease(span(after, 0f, 0.06f)) * (1f - ease(span(after, 0.18f, 0.25f)))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = at(t)
        val near = near(c)
        val blow = blow(c)
        val inhale = ease(span(c, 0.6f, 0.68f)) * (1f - ease(span(c, 0.7f, 0.74f)))
        // One step away from it, and back again once the coast is clear.
        val away = span(c, 0.14f, 0.21f)
        val back = span(c, 0.86f, 0.93f)
        val stepping = MoLeg(lift = 9f * (sin(away * PI.toFloat()) + sin(back * PI.toFloat())), swing = 15f * (ease(away) - ease(back)))
        val relief = relief(t)
        val aimed = ease(span(c, 0.57f, 0.66f)) * (1f - ease(span(c, 0.86f, 0.92f)))
        val facing = 30f + 18f * aimed - 20f * relief
        val eye = MoEye(iris = 0.62f - 0.24f * near, gaze = Offset(0.7f, -0.8f) * (1f - relief))
        val idle = moIdle(t, energy = 0.8f)
        val figure = MoBodies.of(body)
        // Both show beside him, however far he has turned that shoulder away.
        val hanging = Offset(CENTRE + 98f, figure.shoulderY + 36f)
        val shield = Offset(CENTRE + 132f, figure.shoulderY - 42f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f),
            mouth = when {
                relief > 0.5f -> MoMouth.Smile(width = 11f, depth = 9f)
                c < 0.6f -> if (near > 0.3f) MoMouth.Wavy else MoMouth.Flat(10f)
                c < 0.7f -> MoMouth.Oh(size = 8f)
                c < 0.87f -> MoMouth.Oh(size = 7f)
                else -> MoMouth.Flat(10f)
            },
            // A mitten goes up between him and the cloud as a shield. Reaching only as far as his
            // own outline it read as a wart on his side, so it holds it out at arm's length.
            rightArm = mix(
                MoArm.Down.copy(reach = figure.reachTo(hanging, side = 1f, facing)),
                MoArm(figure.reachTo(shield, side = 1f, facing), bend = 0.3f),
                near * (1f - blow),
            ),
            leftArm = MoArm.Down.copy(inFront = true),
            // The nearer it comes, the more he hangs on the far foot, until the other has only its heel down.
            legs = MoLegs(left = stepping, right = MoLeg(roll = 16f * near * (1f - blow)), turned = 0.3f),
            facing = facing,
            nod = (-15f - 7f * aimed) * (1f - relief),
            tilt = -7f * near * (1f - 0.7f * inhale) * (1f - blow) + 3f * blow,
            sway = idle.sway - 12f * near + 10f * blow,
            squash = idle.squash + 0.06f * inhale + 0.02f * blow,
            hips = Offset(-12f * near * (1f - blow) + 6f * blow, 0f),
            // Aside, for his breath to have its way to the cloud.
            offset = Offset(-14f, 0f),
        )
    }

    private fun cloudX(t: Float, v: MoVariant): Float {
        val c = at(t)
        val wobble = sin(t * 14f) * 4f * ease(span(c, 0.7f, 0.74f)) * (1f - ease(span(c, 0.82f, 0.92f)))
        // Leave room at the right for the wobble. The cloud creeps far enough
        // that the step back reads as a retreat, and still never close enough to rain on him.
        return 228f - v.between(30f, 40f, salt = 3) * near(c) + wobble
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (light, dark) = v.of(listOf(MoPropGrey to MoPropGreyDark, MoPropSteel to MoPropCharcoal, MoPropGreyDark to MoPropCharcoal), salt = 1)
        val cloud = Offset(cloudX(t, v), 118f)

        val drops = 3 + v.pick(2, salt = 2)
        for (index in 0 until drops) {
            val fall = cycle(t, 0.9f, offset = index * 0.37f)
            // A drop falls from where the cloud was as it let go of it, whatever the cloud does since.
            val released = t - 0.9f * fall
            // The closer it is, the more the rain slants away from him, so it lands beside him and
            // not on him. The spread is what keeps the far drop and its splash inside x = 275.
            val x = cloudX(released, v) + 12f + index * 16f / (drops - 1)
            val slant = 22f * near(at(released))
            drop(Offset(x + slant * fall, 144f + fall * (FEET - 161f)), 7f, MoPropWater.copy(alpha = 1f - fall * fall * fall * fall))
            if (fall < 0.35f) {
                val splash = fall / 0.35f
                oval(Offset(x + slant, FEET - 1f), 4f + 6f * splash, 2f + 2f * splash, MoPropWater.copy(alpha = 1f - splash))
            }
        }
        // The little one trails up and behind, clear of the big one: stacked on top it turns the cloud into a sack.
        if (v.chance(25, salt = 4)) puff(cloud + Offset(24f, -32f), 10f, light)
        puff(cloud + Offset(0f, 7f), SIZE * 0.93f, dark)
        puff(cloud, SIZE, light)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val gust = span(at(t), 0.7f, 0.9f)
        // It leaves him the way he faces and rises to the cloud, clear of his far eye.
        val lips = rig.mouth + Offset(9f, 3f)
        val bend = Offset(258f, rig.mouth.y - 16f)
        val under = Offset(238f, 158f)
        for (index in 0..8) {
            val fly = span(gust, index * 0.06f, index * 0.06f + 0.5f)
            if (fly <= 0f || fly >= 1f) continue
            // Close together at his lips, broad and slowing out in the rain, where it has to move a cloud.
            fun at(u: Float) = lips * ((1f - u) * (1f - u)) + bend * (2f * u * (1f - u)) + under * (u * u) + Offset((index % 3 - 0.8f) * 14f * u, 0f)
            val front = fly * (1.5f - 0.5f * fly)
            val streak = List(5) { at((front - 0.05f * it).coerceAtLeast(0f)) }
            polyline(MoPropWhite.copy(alpha = min(1f, 8f * fly) * min(1f, 3f * (1f - fly))), 4.5f + 4f * front, streak)
        }
    }

    override val sparkles get() = false
}

/** He crouches behind a knee-high seedling as if it hid him, and keeps hauling down the tip that gives him away. */
private object BehindASeedling : MoAct("scared_behind_a_seedling", MoOccasion.Scared, intensity = MoIntensity.Mild) {
    private const val RIM_Y = FEET - 38f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = cycle(t, v.between(3.6f, 5.2f, salt = 4), offset = 0.2f)
        val pop = ease(span(c, 0.6f, 0.65f)) * (1f - ease(span(c, 0.72f, 0.84f)))
        val wince = ease(span(c, 0.72f, 0.75f)) * (1f - ease(span(c, 0.84f, 0.92f)))
        val alarmed = c in 0.6f..0.72f
        // The eyes travel to the tip and back, so neither end of the alarm is a jump.
        val alarm = ease(span(c, 0.6f, 0.63f)) * (1f - ease(span(c, 0.72f, 0.76f)))
        val first = if (v.chance(50, salt = 3)) 1f else -1f
        val eye = MoEye(
            iris = mix(0.5f, 0.32f, alarm),
            scale = mix(1f, 1.08f, alarm),
            open = 1f - 0.5f * wince,
            gaze = Offset(
                mix(first * sin(t * 1.4f + 1.2f) * 0.9f * (1f - wince), 0.2f, alarm),
                mix(0.1f - 0.8f * wince, -1f, alarm),
            ),
        )
        // The low body is squashed less, so his mouth stays above the leaves on both.
        val crouch = if (body == MoBodyKind.Tall) -0.09f else -0.03f
        val gripping = MoArm(Offset(-47f, RIM_Y - MoBodies.of(body).shoulderY), bend = 0.4f)
        return moIdle(t, energy = 0.5f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (alarmed) MoBrows(MoBrowKind.Raised, lift = 6f) else MoBrows(MoBrowKind.Worried, lift = 3f),
            mouth = when {
                alarmed -> MoMouth.Oh(size = 8f)
                // The low body's teeth would reach into the leaves.
                wince > 0.5f -> if (body == MoBodyKind.Tall) MoMouth.Gritted else MoMouth.Wavy
                else -> MoMouth.Zigzag
            },
            leftArm = gripping,
            rightArm = gripping,
            armsInFront = true,
            legs = MoLeg(swing = -6f).both(),
            flare = -10f + 40f * pop,
            squash = crouch - 0.025f * wince,
            shake = wave(t, 0.07f) * 0.8f,
            blinks = !alarmed,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (pot, potDark) = v.of(listOf(MoPropTeal to MoPropTealDark, MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark), salt = 1)
        val (leaf, vein) = v.of(listOf(MoPropLeaf to MoPropGreenDark, MoPropGreen to MoPropGreenDark, MoPropMint to MoPropTeal), salt = 2)
        val nod = wave(t, 2.3f) * 3f
        // A stem with two leaves held open like a V. Laid out flat they are the bow of a tie. They end
        // below his mouth on either body, so his face stays in full view: that he does not see this is the joke.
        val low = rig.body.kind == MoBodyKind.Low
        val fork = Offset(CENTRE, RIM_Y - if (low) 10f else 13f)
        limb(Offset(CENTRE, RIM_Y), fork, MoPropGreenDark, 6f)
        leafBlade(fork, -152f + nod, if (low) 41f else 44f, leaf, vein)
        leafBlade(fork, -28f - nod, if (low) 41f else 44f, leaf, vein)
        shape(potDark, CENTRE - 34f to RIM_Y, CENTRE + 34f to RIM_Y, CENTRE + 25f to FEET + 2f, CENTRE - 25f to FEET + 2f)
        shape(pot, CENTRE - 34f to RIM_Y, CENTRE + 34f to RIM_Y, CENTRE + 26f to FEET - 4f, CENTRE - 26f to FEET - 4f)
        block(Offset(CENTRE, RIM_Y + 3f), 82f, 14f, potDark, 5f)
        block(Offset(CENTRE, RIM_Y), 82f, 13f, pot, 5f)
        grip(rig, -1f)
        grip(rig, 1f)
    }

    override val ownsTheFloor get() = true
}

/** It is all too much: the back of a mitten to his forehead, he goes woozy, keels over stiff as a board and is gone, until a foot saves him. */
private object TheSwoon : MoAct("scared_the_swoon", MoOccasion.Scared) {
    /** Where in the loop his eyes fall shut. */
    private const val OUT = 0.47f

    /** How far out from between his feet he tips over: the middle of the foot he falls onto. */
    private const val HINGE = 32f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun at(t: Float, v: MoVariant) = cycle(t, v.between(4.6f, 6f, salt = 3), offset = 0.42f)

    /** The foot shoots out at the last moment and stays out while he gets his balance back. */
    private fun catches(c: Float) = ease(span(c, 0.58f, 0.62f)) * (1f - ease(span(c, 0.74f, 0.88f)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val s = side(v)
        val c = at(t, v)
        val over = span(c, 0.12f, 0.5f)
        val snap = ease(span(c, 0.58f, 0.64f))
        val settle = ease(span(c, 0.66f, 0.78f))
        val flung = catches(c)
        // He goes over slowly, hangs at full lean for a moment, and rebounds a little past upright.
        val tilt = s * v.between(17f, 22f, salt = 2) *
            (over * over * (1f - snap) - 0.16f * snap * (1f - settle))

        // The back of a mitten to his brow, on the far side from the fall. Beside his head it would be
        // a wave. It goes up outside of his open eye, and leaves straight for the catch.
        val headSide = -s
        val spread = MoArm(Offset(39f, -8f), bend = 0.1f)
        // Towards heaven, until he is caught.
        val nod = -14f * ease(span(c, 0.03f, 0.3f)) * (1f - snap)
        val brow = b.seen(Offset(CENTRE + headSide * (b.shoulderHalf - 34f), b.eyeY - b.eyeRadius - 18f), 6f, 0f, nod).at
        val woe = MoArm(b.reachTo(brow, headSide, 0f), bend = 0.5f, thumb = 0f)
        val beside = MoArm(Offset(28f, -66f), bend = 0.4f)
        val up = ease(span(c, 0.03f, 0.14f))
        val swooning = if (c < 0.66f) mix(mix(MoArm.Down, beside, up), mix(beside, woe, up), up) else MoArm.Down
        val headArm = mix(swooning, spread, flung)
        val otherArm = mix(MoArm.Down, spread, flung)

        // His eyes roll up under heavy lids all the way down, and only at the deepest he is out.
        val woozy = ease(span(c, 0.02f, 0.14f))
        val fright = snap * (1f - ease(span(c, 0.8f, 0.95f)))
        val eye = when {
            c >= 0.56f -> MoEye(iris = 0.5f - 0.18f * fright, scale = 1f + 0.12f * fright)
            c >= OUT -> MoEye(shape = MoEyeShape.Shut)
            else -> MoEye(gaze = Offset(0f, -woozy), iris = mix(0.5f, 0.6f, woozy), lidDrop = 0.5f * woozy + 0.4f * ease(span(c, OUT - 0.03f, OUT)))
        }
        // Far out for the catch, and a small step home when he trusts his legs again.
        val out = span(c, 0.57f, 0.62f)
        val home = span(c, 0.82f, 0.89f)
        val foot = MoLeg(swing = 26f * (ease(out) - ease(home)), lift = 16f * sin(out * PI.toFloat()) + 8f * sin(home * PI.toFloat()))
        // All of his weight lands on it.
        val caught = ease(span(c, 0.6f, 0.65f)) * (1f - ease(span(c, 0.68f, 0.8f)))
        // With his feet no longer flat he goes over like a felled tree, about the foot on that side.
        val hinge = Offset(s * HINGE, 0f)
        val felled = tilt - tilt.coerceIn(-FOOTING, FOOTING)
        val idle = moIdle(t, energy = 0.6f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 5f),
            mouth = when {
                c < 0.06f -> MoMouth.Flat(12f)
                c < OUT -> MoMouth.Wavy
                c < 0.56f -> MoMouth.Oh(size = 6f)
                c < 0.74f -> MoMouth.Oh(size = 9f)
                else -> MoMouth.Zigzag
            },
            leftArm = if (headSide < 0f) headArm else otherArm,
            rightArm = if (headSide < 0f) otherArm else headArm,
            armsInFront = true,
            legs = if (s > 0f) MoLegs(right = foot) else MoLegs(left = foot),
            tilt = tilt,
            nod = nod,
            // He stands a little to the other side, or the fall takes him out of the picture.
            offset = Offset(-s * 12f, 0f) + hinge - hinge.turnedBy(felled),
            hips = Offset(s * 14f, 8f) * caught,
            flare = 14f * flung,
            squash = idle.squash - 0.05f * flung,
            shake = wave(t, 0.07f) * ease(span(c, 0.63f, 0.7f)) * (1f - ease(span(c, 0.85f, 0.97f))),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val c = at(t, v)
        if (c !in 0.58f..0.8f) return
        // Off the side he did not fall to.
        coldSweat(if (s > 0f) rig.leftEye else rig.rightEye, -s, span(c, 0.58f, 0.8f))
    }
}

internal val scaredActs1: List<MoAct> = listOf(
    ScaredOneEyeAtATime,
    HaulingTimeOver,
    TheShapeBehindHim,
    BlowingTheCloudBack,
    BehindASeedling,
    TheSwoon,
)
