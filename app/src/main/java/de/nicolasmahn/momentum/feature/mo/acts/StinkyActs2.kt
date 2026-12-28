package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MITTEN
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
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
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/*
 * A task with the teeth motif is open, part two: what his breath does to the world around him. Flies faint, a skunk falls
 * in love, a flower backs off, and the things that would fix it stay just out of reach.
 */

/** 0 before [from], 1 after [to], eased in between: one step of a longer story told over a cycle. */
private fun ramp(x: Float, from: Float, to: Float): Float = ease((x - from) / max(to - from, 1e-4f))

/** 0 outside [from]..[to], rising to 1 in the middle of it. */
private fun bump(x: Float, from: Float, to: Float): Float {
    val middle = (from + to) / 2f
    return ramp(x, from, middle) * (1f - ramp(x, middle, to))
}

/** Which side the thing beside him is on: 1 for the viewer's right, -1 for the left. */
private fun side(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

/** Puts [near] on the arm of side [s] and [far] on the other one. */
private fun MoPose.arms(s: Float, near: MoArm, far: MoArm): MoPose =
    if (s > 0f) copy(rightArm = near, leftArm = far) else copy(leftArm = near, rightArm = far)

/** The same for his legs, which are [turned] so far to that side. */
private fun MoPose.legs(s: Float, near: MoLeg, far: MoLeg, turned: Float = 0f): MoPose =
    copy(legs = if (s > 0f) MoLegs(left = far, right = near, turned = turned) else MoLegs(left = near, right = far, turned = -turned))

/** How far his feet are turned to the thing beside him, the whole time: only the rest of him comes round to us and goes back. */
private const val STANCE = 0.35f

/** His face tipped down by so many [degrees]. The low body has its mouth right over the cold band at its base, so there it is less. */
private fun down(degrees: Float, body: MoBodyKind) = if (body == MoBodyKind.Low) 0.3f * degrees else degrees

/** To sigh he turns this far away from the thing he cannot have. */
private const val TURNED_AWAY = 17f

/** Where a sigh leaves him. It hangs there still when he has turned back, so it does not start at the mouth he has then. */
private fun sighingLips(rig: MoRig, s: Float) = rig.body.seen(rig.body.mouth, half = 8f, facing = -s * TURNED_AWAY).at + Offset(-s * 4f, 5f)

/** A foot that has come [gone] of the way to a spot [swing] further out, in one step. */
private fun stepping(gone: Float, swing: Float) = MoLeg(lift = 8f * upInAStep(gone), swing = swing * gone)

/** How high a foot is that has come [gone] of its step: on the floor at 0 and 1, and highest halfway. */
private fun upInAStep(gone: Float) = 4f * gone * (1f - gone)

private fun DrawScope.heart(centre: Offset, size: Float, colour: Color) {
    val heart = Path().apply {
        moveTo(centre.x, centre.y + size * 0.78f)
        cubicTo(centre.x - size * 1.3f, centre.y - size * 0.1f, centre.x - size * 0.55f, centre.y - size * 1.05f, centre.x, centre.y - size * 0.35f)
        cubicTo(centre.x + size * 0.55f, centre.y - size * 1.05f, centre.x + size * 1.3f, centre.y - size * 0.1f, centre.x, centre.y + size * 0.78f)
        close()
    }
    drawPath(heart, colour)
}

/**
 * A fly crosses his breath, faints, and lies on its back by his foot with its legs up. He shuts his
 * mouth and puts a mitten over it, a beat too late, and the next one is already on its way.
 */
private object FlyThatFainted : MoAct("stinky_fly_that_fainted", MoOccasion.Stinky) {
    // What a fly goes through, in seconds from where it sets out.
    private const val ARRIVED = 1.8f
    private const val STALLED = 2.16f
    private const val DROPPED = 2.76f
    private const val FLIP = 0.36f

    /** How far the first fly is at the start: on its back, and he has just covered his mouth. */
    private const val START = 3.3f

    /** How long before a fly arrives he breathes out. */
    private const val LEAD = 0.45f

    /** How far he stands aside, so that the flies have dark air to be seen in. */
    private const val ASIDE = 24f

    /** Where a fly comes in from and leaves towards, far enough in that it stays in frame. */
    private const val EDGE = 164f

    /** How far he is turned to the flies. When he looks round at us he goes a little past it, away from what he has done. */
    private const val AT_THEM = 38f
    private const val AT_US = -5f

    /** How far from his middle his face is while he is turned to them. */
    private const val FACE_OUT = 62f

    /** Two flies take turns, this many seconds apart: long enough to see one lie there before the next drops. */
    private const val FLIES = 2
    private const val INTERVAL = 3f

    private fun flown(t: Float, index: Int) = (t + START - index * INTERVAL).mod(FLIES * INTERVAL)

    /** The seconds since he breathed out for the fly before him now, and since that fly flew into it. */
    private fun sinceBreath(t: Float) = (t + START - ARRIVED + LEAD).mod(INTERVAL)
    private fun sinceFly(t: Float) = (t + START - ARRIVED).mod(INTERVAL)

    /** When a fainted fly comes round, and when it is gone: before the next one falls through the same air. */
    private fun awake(v: MoVariant) = DROPPED + v.between(0.9f, 1.25f, salt = 4)
    private fun gone(v: MoVariant) = awake(v) + FLIP + 1.1f

    /** Where his breath ends: past his cheek and at the height of his mouth, clear of everything on his face. */
    private fun haze(body: MoBody, s: Float) = Offset(CENTRE + 130f * s, body.mouth.y - 4f)

    private fun flyAt(f: Float, t: Float, v: MoVariant, body: MoBody): Offset {
        val s = side(v)
        val awake = awake(v)
        val haze = haze(body, s)
        // Beside his foot, not on it. On its legs it stands higher than it lies on its back.
        val floor = Offset(CENTRE + 122f * s, FEET - 10f)
        val standing = Offset(floor.x, FEET - 19f)
        return when {
            f < ARRIVED -> {
                val k = f / ARRIVED
                mix(Offset(CENTRE + EDGE * s, body.mouth.y - 96f), haze, ease(k)) + Offset(0f, sin(k * 9f) * 7f * (1f - k))
            }
            f < STALLED -> haze + Offset(wave(t, 0.09f) * 1.5f * bump(f, ARRIVED, STALLED), 0f)
            f < DROPPED -> {
                val k = (f - STALLED) / (DROPPED - STALLED)
                Offset(mix(haze.x, floor.x, k), mix(haze.y, floor.y, k * k))
            }
            f < awake -> floor
            f < awake + FLIP -> {
                val k = (f - awake) / FLIP
                mix(floor, standing, k) - Offset(0f, 14f * sin(k * PI.toFloat()))
            }
            else -> {
                // A dizzy curl that starts on the floor spot, widens, and drifts out. Low, because the
                // next fly comes in at the height of his mouth.
                val k = ((f - awake - FLIP) / (gone(v) - awake - FLIP)).coerceAtMost(1f)
                val radius = 4f + 10f * k
                val angle = k * 4f * PI.toFloat()
                mix(standing, Offset(CENTRE + (EDGE - 18f) * s, FEET - 34f), ease(1.6f * k)) + Offset(s * sin(angle) * radius, (cos(angle) - 1f) * radius * 0.8f)
            }
        }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val awake = awake(v)
        val on = MoBodies.of(body)
        // His eyes belong to whichever fly is closest to fainting, and glide from one to the next.
        var look = Offset(0.8f * s, 0f) * 0.15f
        var weight = 0.15f
        for (index in 0 until FLIES) {
            val f = flown(t, index)
            val at = flyAt(f, t, v, on)
            val care = ramp(f, 0.5f, 1.2f) * (1f - ramp(f, awake + 0.12f, awake + 0.7f)) * (1f + 6f * bump(f, 1.5f, awake))
            look += Offset(((at.x - CENTRE - FACE_OUT * s) / 90f).coerceIn(-1f, 1f), ((at.y - on.eyeY) / 110f).coerceIn(-1f, 1f)) * care
            weight += care
        }
        val hit = sinceFly(t)
        val alarm = bump(hit, 0.2f, 1.4f)
        // His face goes down with the fly. Once it lies there he claps a mitten over his mouth and looks round to see
        // who else has seen it, and he turns back for the next breath.
        val aghast = ramp(hit, 1.0f, 1.3f)
        val sorry = aghast * (1f - ramp(hit, INTERVAL - LEAD - 0.4f, INTERVAL - LEAD - 0.05f))
        val facing = s * mix(AT_THEM, AT_US, sorry)
        val nod = down(20f, body) * ramp(hit, STALLED - ARRIVED, DROPPED - ARRIVED) * (1f - aghast)
        val gaze = look / weight * (1f - sorry)
        val toMouth = MoArm(on.reachTo(on.seen(on.mouth, half = MITTEN, facing, nod).at + Offset(0f, 3f), -s, facing), bend = 0.8f, inFront = true)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = MoEye(gaze = gaze, iris = 0.66f),
            rightEye = MoEye(gaze = gaze, iris = 0.66f),
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 3f * alarm),
            mouth = when {
                sinceBreath(t) < 0.75f -> MoMouth.Oh(7f)
                sorry > 0.9f -> MoMouth.Hidden
                else -> MoMouth.Frown(9f)
            },
            offset = Offset(-ASIDE * s, 0f),
            legs = MoLegs(turned = STANCE * s),
            facing = facing,
            nod = nod,
        ).arms(s, near = MoArm.Down, far = mix(MoArm.Down, toMouth, sorry))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val awake = awake(v)
        val wing = v.of(listOf(MoPropSky, MoPropSilver, MoPropMint), salt = 3)
        val haze = haze(rig.body, s)
        val breath = sinceBreath(t)
        stinkBreath(
            rig.mouth + Offset(4f * s, 4f),
            haze,
            t,
            out = ramp(breath, 0f, 0.35f),
            left = 0.9f * ramp(breath, 0.70f, 1.2f),
            strength = 1f - ramp(breath, 0.9f, 1.3f),
        )
        // It hangs there for the fly to meet, and drifts off once the damage is done.
        stinkCloud(
            haze - Offset(0f, 34f * ramp(breath, 0.9f, 2.7f)),
            size = 21f * ramp(breath, 0.15f, 0.5f),
            t,
            strength = 1f - ramp(breath, 1.5f, 2.45f),
        )
        for (index in 0 until FLIES) {
            val f = flown(t, index)
            val at = flyAt(f, t, v, rig.body)
            val size = 1.2f * ramp(f, 0f, 0.3f) * (1f - ramp(f, gone(v) - 0.3f, gone(v)))
            val onFloor = ramp(f, DROPPED - 0.24f, DROPPED) * (1f - ramp(f, awake + FLIP, awake + FLIP + 0.24f))
            val onBack = ramp(f, STALLED, DROPPED) * (1f - ramp(f, awake, awake + FLIP))
            val flying = (1f - ramp(f, ARRIVED - 0.06f, ARRIVED + 0.06f)) + ramp(f, awake + FLIP - 0.06f, awake + FLIP + 0.06f)
            floorShadow(at.x, 20f, MoPropShadow.copy(alpha = MoPropShadow.alpha * onFloor))
            withTransform({
                scale(size * -s, size, at)
                rotate(180f * onBack, at)
            }) { fly(at, wing, flap = wave(t, 0.07f) * flying, onBack, kick = wave(t + index, 0.2f) * onBack) }
        }
    }

    /**
     * A fly from the side, facing right: big red eye, wings swept back, legs under it. [onBack] its
     * legs stretch, because sticking up out of it they are what says that it fainted.
     */
    private fun DrawScope.fly(at: Offset, wing: Color, flap: Float, onBack: Float, kick: Float) {
        for (leg in 0..3) {
            val hip = at + Offset(-7.5f + 5f * leg, 4f)
            val out = (leg - 1.5f) * 1.6f + kick * 2f * (1 - 2 * (leg and 1))
            limb(hip, hip + Offset(out, 8f + 8f * onBack), MoPropGrey, 2.5f + 0.7f * onBack)
        }
        oval(at, 13f, 8f, MoPropGreyDark)
        for (stripe in 0..1) limb(at + Offset(-7f + 6f * stripe, -4.5f), at + Offset(-7f + 6f * stripe, 4.5f), MoPropCharcoal, 2.5f)
        for (pair in 0..1) {
            val root = at + Offset(1f - 5f * pair, -6f)
            withTransform({ rotate(-52f - 24f * pair + 20f * flap, root) }) { oval(root + Offset(-10f, 0f), 11f, 5f, wing) }
        }
        drawCircle(MoPropGreyDark, 7f, at + Offset(13f, -1f))
        drawCircle(MoPropRed, 4.2f, at + Offset(15f, -2.5f))
    }

    // Blazing's sparkles are small bright things drifting through the air: exactly what the flies are.
    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** A skunk at the edge thinks he smells wonderful and sends him hearts; he leans politely away, shuffles after his lean, and begs us for help. */
private object SmittenSkunk : MoAct("stinky_smitten_skunk", MoOccasion.Stinky) {
    private const val ROUND = 4f

    /** How far his two steps take him from it. */
    private const val ROOM = 9f

    /** Where the skunk is in its round, which begins and ends with it furthest off. The first frame has it as close as it dares. */
    private fun round(t: Float) = cycle(t, ROUND, offset = 0.46f)

    /** The skunk's half step closer and back, which his lean answers. */
    private fun shuffle(t: Float) = pulse(round(t), 1f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val u = shuffle(t)
        val c = round(t)
        // The foot away from it goes first and the other one follows; back again it is the other way round.
        val far = ramp(c, 0.20f, 0.31f) - ramp(c, 0.84f, 0.95f)
        val near = ramp(c, 0.33f, 0.44f) - ramp(c, 0.70f, 0.81f)
        // Back as far as he gets, he looks round for somebody to help him.
        val pleading = ramp(c, 0.52f, 0.60f) * (1f - ramp(c, 0.76f, 0.85f))
        val facing = s * mix(38f, 10f, pleading)
        val look = MoEye(gaze = mix(Offset(0.6f * s, 0.4f), Offset.Zero, pleading), iris = 0.58f, scale = 1.05f)
        val on = MoBodies.of(body)
        val fending = MoArm(on.reachTo(Offset(CENTRE + s * (on.shoulderHalf + 21f), on.shoulderY - 28f - 6f * u), s, facing), bend = 0.2f)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 3f * pleading),
            mouth = MoMouth.Wavy,
            facing = facing,
            nod = down(14f, body) * (1f - pleading),
            tilt = -s * (3f + 4f * u),
            offset = Offset(-s * 6f, 0f),
            hips = Offset(-s * ROOM * (far + near) / 2f, 0f),
        )
            .arms(s, near = fending, far = MoArm.Down)
            .legs(s, near = stepping(near, -ROOM), far = stepping(far, ROOM), turned = STANCE)
    }

    private fun skunkX(t: Float, s: Float) = CENTRE + s * (126f - 8f * shuffle(t))

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        // A slate grey, not black: a charcoal animal disappears into the background at this size.
        val fur = MoPropGreyDark
        val x = skunkX(t, s)
        // Its feet only patter while it is actually moving.
        val moving = abs(wave(round(t), 1f))
        floorShadow(x, 28f, MoPropShadow)

        // The plume stands beside the body on the outer side, or the body would hide what makes it a skunk.
        val tailBase = Offset(x + 14f * s, FEET - 14f)
        withTransform({ rotate(5f * wave(t, v.between(0.7f, 1.2f, salt = 4)), tailBase) }) {
            oval(tailBase + Offset(0f, -42f), 14f, 42f, fur)
            oval(tailBase + Offset(0f, -46f), 6.5f, 33f, MoPropWhite)
        }
        for (foot in listOf(-1f, 1f)) {
            oval(Offset(x + foot * 9f - 3f * s, FEET - 4f - 3f * moving * max(foot * wave(t, 0.5f), 0f)), 9f, 5f, fur)
        }
        oval(Offset(x - 2f * s, FEET - 28f), 18f, 26f, fur)
        // The white stripe runs up his back, on the side the tail is on.
        oval(Offset(x + 7f * s, FEET - 38f), 6f, 17f, MoPropWhite)

        val head = Offset(x - 6f * s, FEET - 64f + 1.5f * wave(t, 1.6f))
        for (ear in listOf(-1f, 1f)) drawCircle(fur, 5.5f, head + Offset(ear * 11f, -13f))
        drawCircle(fur, 16f, head)
        oval(head + Offset(-s * 14f, 6f), 9f, 6.5f, fur)
        block(head + Offset(s * 2f, -10f), 8f, 17f, MoPropWhite, corner = 4f)
        for (eye in listOf(-1f, 1f)) {
            val at = head + Offset(eye * 6.5f - s * 5f, 1f)
            curve(at + Offset(-3.5f, 2f), at + Offset(0f, -4.5f), at + Offset(3.5f, 2f), MoPropCharcoal, 2.8f)
        }
        drawCircle(MoPropPink, 3.4f, head + Offset(-s * 21f, 5f))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        // Off the side of him that the skunk is not on, clear of the slope and the hook of his tip. His
        // mouth is left out of it: how it squirms is his whole answer to the hearts.
        val from = listOf(Offset(CENTRE - s * 108f, rig.body.shoulderY - 40f), rig.tip + Offset(-s * 44f, 50f))
        from.forEachIndexed { index, base ->
            stinkWhiff(base, t, rise = cycle(t, 2.8f, offset = 0.2f + index * 0.5f), climb = 56f)
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val colour = v.of(listOf(MoPropPink, MoPropRed, MoPropPurple), salt = 2)
        val total = 2 + v.pick(3, salt = 3)
        val x = skunkX(t, s)
        for (index in 0 until total) {
            val rise = cycle(t, 3.2f, offset = index.toFloat() / total)
            // They drift outward as they rise, away from his fending mitten.
            val at = Offset(x + s * (7f + 8f * rise) + sin(rise * 5f + index) * 6f, FEET - 98f - rise * 110f)
            heart(at, 9f + 5f * rise, colour.copy(alpha = ramp(rise, 0f, 0.1f) * (1f - rise * rise)))
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** His toothbrush stands just out of reach on a stool: he strains for it, falls short every time, and sighs green. */
private object BrushOutOfReach : MoAct("stinky_brush_out_of_reach", MoOccasion.Stinky) {
    private const val PERIOD = 5f

    /** Where the stool stands, from his middle, and how high it is. */
    private const val STOOL = 145f
    private const val SEAT = FEET - 52f

    private fun progress(t: Float) = cycle(t, PERIOD, offset = 0.155f)

    /** How far he stretches: 1 is all he has, and below 0 the spring back. */
    private fun stretch(p: Float): Float =
        1f - 1.12f * ramp(p, 0.66f, 0.74f) + 0.12f * ramp(p, 0.74f, 0.80f) + ramp(p, 0.90f, 1f)

    /** The mitten shooting forward, two or three times in one stretch. Each try stops short of the cup. */
    private fun lunge(p: Float, v: MoVariant): Float {
        val tries = 2 + v.pick(2, salt = 3)
        return (0 until tries).maxOf { bump(p, 0.06f + 0.19f * it, 0.24f + 0.19f * it) }
    }

    private fun sigh(p: Float) = bump(p, 0.72f, 0.94f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = progress(t)
        val stretch = stretch(p)
        val held = stretch.coerceIn(0f, 1f)
        val lunge = lunge(p, v)
        val sigh = sigh(p)
        // All of him goes for the brush. When he gives it up he turns away from it, and tells us.
        val facing = s * mix(-TURNED_AWAY, 38f, held)
        val on = MoBodies.of(body)
        fun reach(side: Float, out: Float, up: Float) = on.reachTo(Offset(CENTRE + side * (on.shoulderHalf + out), on.shoulderY - up), side, facing)
        // Straight and level, so that it points at the brush. His lean carries it lower, which the reach
        // makes up for. There is air between them at the very end of it, or he could simply take it.
        val reaching = MoArm(reach(s, out = 22f + 10f * lunge, up = if (body == MoBodyKind.Tall) 12f else 20f), bend = 0.08f)
        val balancing = MoArm(reach(-s, out = 30f, up = 16f + 8f * lunge), bend = 0.2f)
        val eye = MoEye(
            gaze = Offset(0.6f * s, 0.2f) * held,
            iris = 0.7f - 0.08f * lunge,
            lid = -0.35f * (1f - held),
        )
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 4f * lunge),
            mouth = when {
                held > 0.5f -> MoMouth.TongueOut
                sigh > 0.05f -> MoMouth.Oh(3f + 5f * sigh)
                else -> MoMouth.Frown(9f)
            },
            facing = facing,
            nod = down(6f, body) * held,
            tilt = s * (6f * stretch + 2f * lunge),
            offset = Offset(-s * 34f, 0f),
            hips = Offset(s * (3f * held + 4f * lunge), -4f * lunge),
            squash = -0.03f * sigh,
        )
            .arms(s, near = mix(MoArm.Down, reaching, held), far = mix(MoArm.Down, balancing, held))
            // All of him is on the one foot, and up on its toes for every try.
            .legs(s, near = MoLeg(roll = -18f * lunge), far = MoLeg(lift = 12f * held + 3f * lunge, swing = 7f * held, roll = -20f * held), turned = STANCE)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val x = CENTRE + s * STOOL
        floorShadow(x, 15f, MoPropShadow)
        for (leg in listOf(-1f, 1f)) limb(Offset(x + leg * 8f, SEAT + 6f), Offset(x + leg * 11f, FEET - 3f), MoPropWoodDark, 6f)
        chunk(Offset(x, SEAT + 5f), width = 29f, height = 8f, colour = MoPropWood, ledge = MoPropWoodDark, corner = 4f, drop = 4f)
        val rim = SEAT - 26f
        toothbrush(Offset(x - s * 1f, rim - 4f), s, v, salt = 2, angle = 82f)
        shape(MoPropSilver, x - 9f to rim, x + 9f to rim, x + 7f to SEAT - 3f, x - 7f to SEAT - 3f)
        limb(Offset(x - 9f, rim), Offset(x + 9f, rim), MoPropWhite, 4f)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val p = progress(t)
        val lips = sighingLips(rig, s)
        stinkBreath(
            lips,
            Offset(CENTRE - s * 116f, lips.y + 5f),
            t,
            out = ramp(p, 0.74f, 0.81f),
            left = 0.8f * ramp(p, 0.84f, 0.97f),
            strength = 1f - ramp(p, 0.89f, 0.99f),
        )
    }

    override val ownsTheFloor get() = true
}

/** He leans in to smell a potted flower, his green breath gets there first, and it wilts away from him. Has anybody seen it? */
private object FlowerLeansAway : MoAct("stinky_flower_leans_away", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    /** Where the pot stands, from his middle. */
    private const val POT = 122f

    private fun progress(t: Float) = cycle(t, 6f, offset = 0.21f)

    private fun lean(p: Float) = ramp(p, 0f, 0.20f) * (1f - ramp(p, 0.50f, 0.70f))

    /** The flower bends as his breath reaches it, and only dares to straighten a moment after he has gone. */
    private fun bend(p: Float) = ramp(p, 0.09f, 0.22f) * (1f - ramp(p, 0.64f, 0.84f))

    // It drops further than it slides, which is what makes this read as wilting at thumbnail size
    // rather than as a flower standing still.
    private fun head(x: Float, s: Float, bend: Float) = Offset(x + s * 15f * bend, FEET - 112f + 36f * bend)

    /** Nobody has seen that, has anybody? */
    private fun guilty(p: Float) = ramp(p, 0.66f, 0.72f) * (1f - ramp(p, 0.84f, 0.91f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = progress(t)
        val lean = lean(p)
        val guilty = guilty(p)
        val base = moIdle(t, energy = 0.8f).copy(
            facing = s * mix(38f, 12f, guilty),
            nod = down(4f + 5f * lean, body) * (1f - guilty),
            tilt = s * 8f * lean,
            offset = Offset(-s * 34f, 0f),
        ).legs(s, near = MoLeg(), far = MoLeg(roll = -18f * lean), turned = STANCE)
        return when {
            // Still smiling at the scent with his eyes shut when the flower has long gone under.
            p < 0.38f -> base.eyes(MoEye(shape = MoEyeShape.Happy)).copy(
                brows = MoBrows(MoBrowKind.Raised, lift = 2f),
                mouth = if (p < 0.26f) MoMouth.Grin(open = 0.3f + 0.3f * lean, tongue = false) else MoMouth.Smile(12f, 9f),
            )
            p < 0.68f -> base.eyes(MoEye(gaze = Offset(0.6f * s, 0.4f), lid = -0.4f)).copy(
                brows = MoBrows(MoBrowKind.Worried),
                mouth = MoMouth.Frown(9f),
            )
            else -> base.eyes(MoEye(gaze = Offset(0.6f * s, 0.3f) * (1f - guilty))).copy(
                brows = MoBrows(MoBrowKind.Raised, lift = 1f),
                mouth = if (p < 0.88f) MoMouth.Flat(9f) else MoMouth.Smile(10f, 6f),
            )
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val p = progress(t)
        // Straight ahead of him, to where the flower stood before it bent away.
        val flower = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE + s * (POT + 4f), FEET - 88f), rig.body)
        stinkBreath(
            rig.mouth + Offset(s * 6f, 6f),
            flower,
            t,
            out = ramp(p, 0.03f, 0.13f),
            left = 0.85f * ramp(p, 0.21f, 0.37f),
            strength = 1f - ramp(p, 0.29f, 0.40f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val bend = bend(progress(t))
        val petal = petal(v)
        val (pot, potLedge) = v.of(listOf(MoPropTeal to MoPropTealDark, MoPropRed to MoPropRedDark, MoPropBlue to MoPropBlueDark), salt = 3)
        val x = CENTRE + s * POT
        val head = head(x, s, bend)
        floorShadow(x, 24f, MoPropShadow)
        curve(Offset(x, FEET - 28f), Offset(x + s * 4f * bend, FEET - 84f - 28f * bend), head, MoPropGreenDark, 6f)
        for (leaf in listOf(-1f, 1f)) {
            val root = Offset(x, FEET - 46f)
            withTransform({ rotate(leaf * (-24f + 50f * bend), root) }) { oval(root + Offset(leaf * 11f, 0f), 11f, 5f, MoPropGreen) }
        }
        chunk(Offset(x, FEET - 15f), width = 38f, height = 26f, colour = pot, ledge = potLedge, corner = 8f)

        val total = 5 + v.pick(2, salt = 5)
        for (index in 0 until total) {
            val angle = index * 2f * PI.toFloat() / total - PI.toFloat() / 2f
            // The petals on the lower half hang when it droops.
            val droop = if (sin(angle) > 0f) 6f * bend else 0f
            drawCircle(petal, 8f, head + Offset(cos(angle) * 13f, sin(angle) * 13f + droop))
        }
        drawCircle(if (petal == MoPropYellow) MoPropOrange else MoPropYellow, 8.5f, head)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        if (!v.chance(25, salt = 4)) return
        val s = side(v)
        val p = progress(t)
        if (p < 0.35f || p > 0.95f) return
        // One petal lets go at the moment he opens his eyes, and sways down to the floor.
        val fall = ramp(p, 0.35f, 0.75f)
        val from = head(CENTRE + s * POT, s, 1f) + Offset(0f, 16f)
        val at = Offset(from.x + sin(fall * 7f) * 6f * (1f - fall), mix(from.y, FEET - 5f, fall))
        oval(at, 8f, 5f, petal(v).copy(alpha = ramp(p, 0.35f, 0.38f) * (1f - ramp(p, 0.80f, 0.95f))))
    }

    private fun petal(v: MoVariant) = v.of(listOf(MoPropPink, MoPropYellow, MoPropSky, MoPropPurple), salt = 2)

    override val ownsTheFloor get() = true
}

/** A cloud of his own smell hangs beside his flame; he sidesteps away from it, it drifts after him, and he gives us a flat look. */
private object CloudFollowsHim : MoAct("stinky_cloud_follows_him", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val ROUND = 7f

    /** How long he takes to cross, and in how many steps or hops. He rests for the remainder of each half round. */
    private const val CROSSING = 1.3f
    private const val STEPS = 2

    /** How far from the middle he rests, on either side of it. */
    private const val ASIDE = 26f

    /** Where the cloud rests beside him, as a distance from his middle. */
    private const val BESIDE = 102f

    /** How much closer than it rests a cloud lets him come before he shoves it along. */
    private const val GIVE = 8f

    /** A round begins as he sets off, away from the cloud. The first frame has him just arrived there. */
    private fun round(t: Float) = cycle(t, ROUND, offset = 0.2f)

    /** The way his face is turned, from 1 to the cloud to -1 away from it. His steps are sidesteps, so his feet do not turn. */
    private fun turned(t: Float) = track(
        round(t) * ROUND,
        // Off he goes, and looks back whether it has stayed there. It has not, and we get to see what he thinks of that.
        0f to -1f, 1f to -1f, 1.35f to 1f, 2.45f to 1f, 2.8f to 0f, 3.3f to 0f,
        // So back again, straight at it, and he has it with him there too.
        3.6f to 1f, 4.9f to 1f, 5.3f to 0f, 6.3f to 0f, 6.7f to -1f, ROUND to -1f,
    )

    /** How much of the way across is behind him: 0 on the cloud's side, 1 clear of it. */
    private fun across(t: Float): Float {
        val into = round(t) * ROUND
        return (into / CROSSING).coerceAtMost(1f) - ((into - ROUND / 2f) / CROSSING).coerceIn(0f, 1f)
    }

    /** A spot [share] of the way across, as its distance from the middle, away from the cloud. */
    private fun spot(share: Float) = ASIDE * (2f * share - 1f)

    private fun lagOf(v: MoVariant) = v.between(0.7f, 1.1f, salt = 2)

    /** Where a thing that follows him is, from the middle: beside the spot he was on [lag] seconds ago. */
    private fun trailing(t: Float, lag: Float, rest: Float) = rest - spot(ease(across(t - lag)))

    private fun hops(v: MoVariant) = v.chance(50, salt = 4)

    /** One moment of his crossing: how far each foot has come, how high each is, and how far he is up in a hop. */
    private class Crossing(val far: Float, val near: Float, val farUp: Float = 0f, val nearUp: Float = 0f, val hop: Float = 0f, val crouch: Float = 0f) {
        val body = (far + near) / 2f
    }

    private fun crossing(t: Float, v: MoVariant): Crossing {
        val steps = across(t) * STEPS
        val done = floor(steps).coerceAtMost(STEPS - 1f)
        val step = steps - done
        if (hops(v)) {
            val air = ((step - 0.24f) / 0.52f).coerceIn(0f, 1f)
            val place = (done + air) / STEPS
            return Crossing(place, place, hop = sin(air * PI.toFloat()), crouch = bump(step, 0f, 0.34f) + bump(step, 0.66f, 1f))
        }
        // Away from the cloud the far foot goes first and the near one closes up to it. The way back
        // is the same steps in reverse, so there the near one goes first.
        val far = ease(step * 2f)
        val near = ease(step * 2f - 1f)
        return Crossing((done + far) / STEPS, (done + near) / STEPS, farUp = upInAStep(far), nearUp = upInAStep(near))
    }

    /** How far the cloud is from him now. Larger than [BESIDE] means it is still catching up. */
    private fun apart(t: Float, v: MoVariant) = trailing(t, lagOf(v), BESIDE) + spot(crossing(t, v).body)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val now = crossing(t, v)
        val hopeful = apart(t, v) > BESIDE + 3f
        val turned = turned(t)
        // Just before he sets off again he looks where he could go, and is all for it until the gap opens.
        val keen = hopeful || round(t) !in 0.04f..0.93f
        val atCloud = max(turned, 0f)
        val look = MoEye(gaze = Offset(0.5f * s * turned, -0.6f * atCloud), lidDrop = if (keen) 0f else 0.25f)
        val arm = if (hopeful) MoArm.Down else MoArm(MoArm.Down.reach + Offset(0f, 4f), MoArm.Down.bend)
        val spread = ASIDE * (now.far - now.near)
        val toes = -26f * now.hop
        val idle = moIdle(t)
        return idle.copy(
            leftEye = look,
            rightEye = look,
            brows = if (keen) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(MoBrowKind.Flat),
            mouth = if (hopeful) MoMouth.Smile(10f, 6f) else MoMouth.Flat(10f),
            leftArm = arm,
            rightArm = arm,
            facing = 30f * s * turned,
            nod = -12f * atCloud,
            offset = Offset(-s * spot(now.body), -14f * now.hop),
            squash = idle.squash + 0.04f * now.hop - 0.07f * now.crouch,
        ).legs(s, near = MoLeg(8f * now.nearUp, swing = spread, roll = toes), far = MoLeg(8f * now.farUp, swing = spread, roll = toes))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val size = v.between(19f, 25f, salt = 5)
        val pose = pose(t, v, rig.body.kind)
        val him = spot(crossing(t, v).body)
        // It hangs in the still world whatever he does, until he walks into it and shoves it along.
        fun hanging(lag: Float, rest: Float, y: Float) =
            pose.fromWorld(Offset(CENTRE + s * max(trailing(t, lag, rest), rest - GIVE - him), y), rig.body)
        // Beside a shoulder tongue on either body, near his face, never as high as his tip.
        val height = rig.body.top + (if (rig.body.kind == MoBodyKind.Tall) 104f else 68f) + 3f * wave(t, 2.1f)
        val centre = hanging(lagOf(v), BESIDE, height)
        val bumped = ((BESIDE - GIVE - apart(t, v)) / 6f).coerceIn(0f, 1f)
        if (v.chance(35, salt = 3)) {
            // On some days a small one trots after the big one.
            stinkCloud(hanging(2f * lagOf(v), BESIDE + 14f, height + 26f), size * 0.42f, t + 1f)
        }
        withTransform({ scale(1f - 0.1f * bumped, 1f + 0.06f * bumped, centre) }) {
            stinkLines(centre - Offset(0f, size * 0.95f), t, height = 34f, strands = 2 + v.pick(2, salt = 3), gap = 13f)
            stinkCloud(centre, size, t)
        }
    }
}

/**
 * A wind-up set of gleaming teeth chatters beside him. He looks at it with plain longing and feels
 * his own cheek, and when it has run down he sighs green.
 */
private object WindUpTeeth : MoAct("stinky_wind_up_teeth", MoOccasion.Stinky, intensity = MoIntensity.Mild) {
    private const val PERIOD = 4.4f
    private const val WIDE = 64f

    private const val SIGH = 0.72f
    private const val SIGHED = 0.88f

    private fun progress(t: Float) = cycle(t, PERIOD, offset = 0.1f)

    private fun burst(v: MoVariant) = v.between(0.42f, 0.56f, salt = 4)

    /** How hard the spring is driving it: up at once, and running down at the end of the burst. */
    private fun drive(b: Float, burst: Float) = ramp(b, 0f, 0.05f) * (1f - ramp(b, burst - 0.12f, burst))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val b = progress(t)
        val burst = burst(v)
        val watching = drive(b, burst)
        val feeling = ramp(b, 0.16f, 0.27f) * (1f - ramp(b, burst - 0.02f, burst + 0.09f))
        // The sigh is for us, and it goes the other way than the teeth.
        val sighing = ramp(b, SIGH - 0.09f, SIGH) * (1f - ramp(b, 0.92f, 1f))
        val facing = s * mix(38f, -TURNED_AWAY, sighing)
        val nod = down(14f, body) * (1f - sighing)
        val on = MoBodies.of(body)
        val cheek = on.seen(Offset(CENTRE - s * 50f, on.mouth.y + 9f), half = MITTEN, facing, nod).at
        val look = MoEye(gaze = mix(Offset(0.4f * s, 0.5f), Offset(0.6f * s, 0.7f), watching) * (1f - sighing), lid = -0.35f)
        return moIdle(t, energy = 0.7f).copy(
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f),
            mouth = if (b in SIGH..SIGHED) MoMouth.Oh(3f + 4f * bump(b, SIGH, SIGHED)) else MoMouth.Frown(9f),
            squash = -0.02f * bump(b, SIGH, 1f),
            legs = MoLegs(turned = STANCE * s),
            facing = facing,
            nod = nod,
            tilt = s * 2f,
            // Aside, because a set of teeth is wider than the floor beside him.
            offset = Offset(-s * 36f, 0f),
        ).arms(s, near = MoArm.Down, far = mix(MoArm.Down, MoArm(on.reachTo(cheek, -s, facing), bend = 0.5f, thumb = 0f), feeling))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        // The last of it is still in the air when the teeth start up again.
        val sigh = (progress(t) - SIGH).mod(1f)
        val lips = sighingLips(rig, s)
        stinkBreath(
            lips,
            Offset(CENTRE - s * 116f, lips.y + 5f),
            t,
            out = ramp(sigh, 0f, 0.10f),
            left = 0.75f * ramp(sigh, 0.15f, 0.36f),
            strength = 1f - ramp(sigh, 0.24f, 0.42f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val b = progress(t)
        val burst = burst(v)
        val drive = drive(b, burst)
        val gum = v.of(listOf(MoPropPink to MoPropPinkDark, MoPropRed to MoPropRedDark), salt = 2)
        val key = v.of(listOf(MoPropGold, MoPropSilver, MoPropTeal), salt = 3)

        // Shifted so that the first frame catches it in the air with its jaws apart.
        val hop = abs(sin(t / 0.32f * 2f * PI.toFloat() + 1f)) * drive
        val open = 13f * abs(cos(t / 0.16f * 2f * PI.toFloat() + 0.3f)) * drive
        val x = CENTRE + s * (112f - 3f * bump(b, 0f, burst))
        val lift = 7f * hop
        floorShadow(x, 32f - 5f * hop, MoPropShadow)
        for (foot in listOf(-1f, 1f)) oval(Offset(x + foot * 15f, FEET - 4f - lift), 11f, 5f, MoPropYellow)

        // Where the two rows of teeth meet when it shuts.
        val lower = FEET - 30f - lift
        val upper = lower - open
        key(Offset(x + s * (WIDE / 2f - 2f), upper - 12f), s, turn = cos(t * 3f), key)
        // The dark inside of its mouth, so the two jaws part instead of coming apart.
        block(Offset(x, (upper + lower) / 2f), WIDE - 12f, open + 12f, MoPropCharcoal, corner = 3f)
        jaw(Offset(x, upper), up = -1f, gum)
        jaw(Offset(x, lower), up = 1f, gum)

        val glint = bump(b, 0f, burst / 3f + 0.06f)
        // Half off the corner of the upper teeth: white on white cannot be seen at all, so the star
        // has to hang over the dark beside them. Its size is the glint, so it never pops.
        if (glint > 0.01f && (v.chance(50, salt = 5) || cycle(t, PERIOD * 2f, offset = 0.05f) < 0.5f)) {
            sparkle(Offset(x - s * (WIDE / 2f + 1f), upper - 20f), 11f, glint, MoPropWhite)
        }
    }

    /** One jaw, its teeth ending at [bite]: a round gum that holds the row of teeth between its ends. */
    private fun DrawScope.jaw(bite: Offset, up: Float, gum: Pair<Color, Color>) {
        val (face, ledge) = gum
        val middle = bite + Offset(0f, up * 11f)
        if (up > 0f) block(middle + Offset(0f, 4f), WIDE, 21f, ledge, corner = 11f)
        block(middle, WIDE, 21f, face, corner = 11f)
        for (tooth in -2..2) {
            block(bite + Offset(tooth * 10.4f, up * 6.5f), 9.4f, 13f, MoPropWhite, corner = 3f)
        }
    }

    /** The wind-up key at its side: a stem and two round wings that turn edge-on and back. */
    private fun DrawScope.key(root: Offset, s: Float, turn: Float, colour: Color) {
        val hub = root + Offset(s * 9f, 0f)
        limb(root, hub, colour, 4f)
        val wing = max(8f * abs(turn), 2f)
        for (half in listOf(-1f, 1f)) oval(hub + Offset(0f, half * wing), 5.5f, wing, colour)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val stinkyActs2: List<MoAct> = listOf(
    FlyThatFainted,
    SmittenSkunk,
    BrushOutOfReach,
    FlowerLeansAway,
    CloudFollowsHim,
    WindUpTeeth,
)
