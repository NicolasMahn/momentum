package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.BOX_WIDTH
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoGait
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.MoTrainer
import de.nicolasmahn.momentum.feature.mo.TRAINER_FLOOR
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.breathOverHisFace
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.flopped
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.trainer
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

/*
 * Activity is open and he would rather not. Every act here is a small comedy of effort avoided, timed
 * in seconds along one loop: track() reads a value off a list of keyframes, and reachTo() keeps a
 * mitten on a thing that stands still while the rest of him leans, stretches and trembles.
 */

/** How far from his middle [onTheRoad] is the same in every picture of him. */
private const val PAST_HIM = 90f

/**
 * Where to draw a thing that crosses the floor and has come [past] his middle, as a distance from it.
 * Near him the two are the same, so his eyes and his feet can go by [past]. A smaller body leaves more
 * floor beside it, and out there the road is drawn longer, so that whatever body he has the thing is
 * [beyond] the edge of his picture at the same moment.
 */
internal fun Rect.onTheRoad(past: Float, beyond: Float): Float {
    val outer = ((abs(past) - PAST_HIM) / (BOX_WIDTH / 2f + beyond - PAST_HIM)).coerceAtLeast(0f)
    return past + sign(past) * outer * outer * (width - BOX_WIDTH) / 2f
}

/** His own tip has wilted over like a fringe: he eyes it, blows it back upright from below, and it wilts again. */
private object BlowingTipBackUp : MoAct("lazy_blowing_tip_back_up", MoOccasion.Lazy, intensity = MoIntensity.Mild) {
    private fun twoPuffs(v: MoVariant) = v.chance(50, salt = 1)

    private fun period(v: MoVariant) = 6.2f + v.between(0.8f, 1.6f, salt = 2)

    // The loop starts with the tip flopped over and the first breath already on its way up to it, which
    // is the whole joke in one still.
    private fun seconds(t: Float, v: MoVariant): Float = period(v).let { cycle(t, it, offset = 4.9f / it) * it }

    private fun springAt(v: MoVariant) = if (twoPuffs(v)) 5.8f else 5.4f

    /** How hard he blows: one long breath, or a weak one that only makes the tip twitch and a second go. */
    private fun blowing(sec: Float, v: MoVariant): Float =
        if (twoPuffs(v)) {
            track(sec, 4.4f to 0f, 4.6f to 0.8f, 5f to 0.8f, 5.15f to 0f, 5.3f to 0f, 5.45f to 1f, 5.9f to 1f, 6.05f to 0f)
        } else {
            track(sec, 4.4f to 0f, 4.6f to 1f, 5.5f to 1f, 5.65f to 0f)
        }

    private fun droop(sec: Float, v: MoVariant): Float =
        if (twoPuffs(v)) {
            track(sec, 0f to 0f, 4.2f to 1f, 4.7f to 1f, 4.95f to 0.7f, 5.3f to 1f, 5.8f to 1f, 5.98f to 0f)
        } else {
            track(sec, 0f to 0f, 4.2f to 1f, 5.4f to 1f, 5.58f to 0f)
        }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val sec = seconds(t, v)
        val d = droop(sec, v)
        val sprung = sec - springAt(v)
        val wobble = if (sprung in 0f..0.8f) -12f * sin(sprung / 0.24f * 2f * PI.toFloat()) * (1f - ease(sprung / 0.8f)) else 0f
        val watching = track(sec, 3f to 0f, 3.7f to 1f, springAt(v) + 0.3f to 1f, springAt(v) + 0.8f to 0f)
        val pleased = sec >= springAt(v) + 0.1f || sec < 0.9f
        val eye = MoEye(
            lidDrop = track(sec, 0.6f to 0.3f, 1.8f to 0.45f, 3f to 0.45f, 3.7f to 0.3f),
            gaze = Offset((0.15f + 0.4f * d) * watching, -0.9f * watching),
        )
        val idle = moIdle(t, energy = 0.45f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (v.chance(50, salt = 3) && watching > 0.5f && sprung < 0f) MoBrows(MoBrowKind.Raised, skew = 6f) else MoBrows(),
            mouth = when {
                blowing(sec, v) > 0.3f -> MoMouth.Oh(9f)
                pleased -> MoMouth.Smile(width = 15f, depth = 13f)
                else -> MoMouth.Flat(12f)
            },
            // Far over and pulled down: anything less reads as his ordinary lean to the right.
            temper = MoTempers.Drowsy.flopped(d),
            sway = idle.sway * (1f - d) + 26f * d + wobble,
            // A low flame hangs over anyway, so there the breath has to lift it.
            flare = mix(if (body == MoBodyKind.Low) 26f else 0f, -14f, d),
            tilt = 1.5f * d,
            // His face goes up to it, and so the breath leaves it upwards. Once the tip stands he has a pleased look for us.
            facing = 8f * watching,
            nod = -22f * watching,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropWhite, MoPropCream, MoPropSnow), salt = 4)
        val lips = rig.mouth + Offset(0f, 4f)
        // Up between his eyes to the root of the drooping tip: aimed at its end, the breath would cross an eye.
        val aim = Offset(mix(CENTRE, rig.tip.x, 0.35f), rig.tip.y)
        breathOverHisFace(t, blowing(seconds(t, v), v), colour) { lips + (aim - lips) * it }
    }
}

/** He heaves at a dumbbell with everything he has: he gets longer, and the dumbbell stays where it is. */
private object DumbbellStaysDown : MoAct("lazy_dumbbell_stays_down", MoOccasion.Lazy) {
    private const val PERIOD = 6.5f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    // He stands off to the far side, which is what leaves room for a dumbbell worth failing at.
    private const val APART = 18f

    private fun bar(v: MoVariant) = Offset(CENTRE + side(v) * 108f, FEET - 30f)

    // The loop starts deep in the heave, the frame that explains itself.
    private fun seconds(t: Float) = cycle(t, PERIOD, offset = 2.6f / PERIOD) * PERIOD

    private fun heave(sec: Float) = track(sec, 1f to 0f, 1.9f to 0.8f, 3.6f to 1f, 3.85f to 0f)

    /** From 0, his face at the dumbbell, to 1, at us: only once he has let go, worn out. */
    private fun givingUp(sec: Float) = track(sec, 3.7f to 0f, 4.05f to 1f, 5.3f to 1f, 5.8f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val sec = seconds(t)
        val h = heave(sec)
        // Let go, he bounces: squashed first, then a couple of ever smaller wobbles.
        val since = sec - 3.8f
        val rebound = if (since in 0f..1f) sin(since / 0.4f * 2f * PI.toFloat()) * (1f - ease(since)) else 0f
        val idle = moIdle(t, energy = 0.7f)
        val givingUp = givingUp(sec)
        val heaved = idle.copy(
            // Half turned to it the whole time: only the rest of him comes round to us.
            legs = MoLegs(turned = s * 0.3f),
            facing = s * mix(36f, 10f, givingUp),
            // He strains with his head up, which also keeps his teeth on him while he is squashed and leans over.
            nod = -6f * (1f - givingUp),
            squash = idle.squash - 0.07f - v.between(0.08f, 0.14f, salt = 5) * h - 0.06f * rebound,
            tilt = s * (3f + 4f * h),
            offset = Offset(-s * APART, 0f),
            shake = wave(t, 0.07f) * 1.4f * h,
        )
        val grip = MoArm(heaved.reachTo(bar(v) + Offset(0f, -4f), s, MoBodies.of(body)), bend = 0.45f)
        // A clenched fist held close: standing this far over, a flung-out arm would leave the picture.
        val counterweight = mix(MoArm.Hip, MoArm(Offset(-24f, 13f), bend = 0.8f), h).copy(inFront = true)
        val heaving = sec in 1f..3.7f
        val panting = sec > 3.7f && sec < 5.3f
        val eye = when {
            heaving -> MoEye(lidDrop = 0.2f, gaze = Offset(s * 0.4f, 0.6f))
            panting -> MoEye(lidDrop = 0.5f)
            else -> MoEye(lidDrop = 0.35f, gaze = Offset(s * 0.4f, 0.6f) * (1f - givingUp))
        }
        return heaved.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                heaving -> MoBrows(MoBrowKind.Flat, lift = 2f)
                panting -> MoBrows()
                else -> MoBrows(MoBrowKind.Worried)
            },
            mouth = when {
                heaving -> MoMouth.Gritted
                panting -> MoMouth.Oh(size = 6f + 3f * pulse(t, 0.5f))
                else -> MoMouth.Wavy
            },
            leftArm = if (s < 0f) grip else counterweight,
            rightArm = if (s < 0f) counterweight else grip,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val bar = bar(v)
        floorShadow(bar.x, 48f, MoPropShadow)
        dumbbell(bar, v.of(DumbbellColours, salt = 2), double = v.chance(50, salt = 3))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        if (!v.chance(40, salt = 4)) return
        val s = side(v)
        val fly = (seconds(t) - 3f) / 0.7f
        if (fly !in 0f..1f) return
        // It stays close to the back of his head: he stands far over and leans further, so a long arc would leave the
        // picture.
        val brow = Offset(CENTRE - s * 66f, rig.body.eyeY - 78f)
        drop(brow + Offset(-s * 14f * fly, -26f * fly + 22f * fly * fly), 8f, MoPropWater.copy(alpha = 1f - fly * fly))
    }

    override val ownsTheFloor get() = true
}

/** Slumped on the floor, he pats about for a remote that lies a hand's width too far, and pleads with us instead of getting up. */
private object RemoteOutOfReach : MoAct("lazy_remote_out_of_reach", MoOccasion.Lazy) {
    private const val PERIOD = 8f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    private fun remote(v: MoVariant) = Offset(CENTRE + side(v) * 124f, FEET - 13f)

    private fun seconds(t: Float) = cycle(t, PERIOD, offset = 0.3f) * PERIOD

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val sec = seconds(t)
        val lean = track(sec, 0f to 0f, 1.6f to 1f, 4.96f to 1f, 6f to 0f)
        val pats = 2 + v.pick(2, salt = 2)
        val patting = (sec - 1.76f) / 1.6f
        val lift = if (patting in 0f..1f) 12f * abs(sin(pats * PI.toFloat() * patting)) else 0f
        val idle = moIdle(t, energy = 0.5f)
        // He turns to us for the plea alone, and so it counts.
        val plea = track(sec, 3.4f to 0f, 3.75f to 1f, 4.95f to 1f, 5.3f to 0f)
        // One sigh while he sits there beaten, before the next try.
        val sitting = idle.copy(
            legs = MoLegs(sitting = true, turned = s * 0.3f),
            facing = s * mix(35f, 10f, plea),
            nod = -5f * plea,
            squash = idle.squash - 0.04f - 0.025f * track(sec, 6.4f to 0f, 7f to 1f, 7.7f to 0f),
            tilt = s * 10f * lean,
            // Off to the far side, so the reach toward the remote has room to be a reach.
            offset = Offset(-s * 48f, 0f),
        )
        // Half a mitten and a bit: always short of the remote, by a different amount each day.
        val short = 29f + 12.5f + v.between(8f, 16f, salt = 4)
        val floor = sitting.reachTo(remote(v) + Offset(-s * short, -1f - lift), s, MoBodies.of(body))
        val reaching = mix(MoArm.Down, MoArm(floor, bend = 0.05f), lean)
        val hanging = MoArm(Offset(2f, 40f), bend = 0.1f)
        val pleading = sec > 3.5f && sec < 5.1f
        val trying = sec <= 3.5f
        val eye = when {
            pleading -> MoEye(lid = -0.4f, gaze = Offset(0f, -0.4f))
            trying -> MoEye(lidDrop = 0.3f, gaze = Offset(s * 0.5f, 0.8f))
            else -> MoEye(lidDrop = 0.5f, gaze = Offset(s * 0.4f, 0.7f))
        }
        return sitting.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                pleading -> MoBrows(MoBrowKind.Worried, lift = 3f)
                trying -> MoBrows(MoBrowKind.Flat)
                else -> MoBrows()
            },
            // The tip of his tongue is all the effort he puts into it.
            mouth = when {
                pleading -> MoMouth.Pout
                trying -> MoMouth.TongueOut
                else -> MoMouth.Frown(9f)
            },
            leftArm = if (s < 0f) reaching else hanging,
            rightArm = if (s < 0f) hanging else reaching,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val remote = remote(v)
        floorShadow(remote.x, 32f, MoPropShadow)
        remote(remote, s, v.of(RemoteColours, salt = 3))
    }

    override val ownsTheFloor get() = true
}

/** He jogs on the spot in extreme slow motion, and a snail glides past his feet and leaves him behind. */
private object OvertakenByASnail : MoAct("lazy_overtaken_by_a_snail", MoOccasion.Lazy, intensity = MoIntensity.Mild) {
    /** How far its horns are ahead of the snail, and so how far past the edge of the picture its road goes. */
    private const val HORNS = 45f
    private const val ROAD = BOX_WIDTH + 2f * HORNS

    // The follower trails this far behind, so a pair needs a longer road for both to cross.
    private const val TRAIL = 56f

    /** Both feet, in seconds: he never leaves the floor, and he never gets anywhere. */
    private const val STRIDE = 4f
    private val OnTheSpot = MoGait(reach = 0f, grounded = 0.54f, tuck = 18f, bounce = 4f, push = 38f, spring = 4f)

    private fun direction(v: MoVariant) = if (v.chance(50, salt = 2)) -1f else 1f

    private fun pair(v: MoVariant) = v.chance(15, salt = 4)

    // A multiple of his stride, so his feet and the snail repeat together.
    private fun crossing(v: MoVariant) = STRIDE * v.of(listOf(5, 6, 7), salt = 3)

    private fun road(v: MoVariant) = ROAD + if (pair(v)) TRAIL else 0f

    /** How far the leading snail is past his middle. The loop starts with it just ahead of his feet. */
    private fun past(t: Float, v: MoVariant) = cycle(t, crossing(v), offset = (ROAD / 2f + 64f) / road(v)) * road(v) - ROAD / 2f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = direction(v)
        val past = past(t, v)
        val level = (1f - abs(past) / 40f).coerceIn(0f, 1f)
        // It comes up from behind, he turns his face along with it, and once it has left him he has one flat look for us.
        val seen = track(past, -100f to 0f, -60f to 1f, 85f to 1f, 97f to 0f)
        val glance = track(past, 85f to 0f, 97f to 1f, 137f to 1f, 149f to 0f)
        val facing = d * track(past, -100f to 42f, -60f to 27f, 45f to 42f, 85f to 42f, 97f to 13f, 137f to 13f, 149f to 42f)
        val speed = road(v) / crossing(v)
        // The sag is gone again by the time the snail comes round, so the loop has no seam.
        val sag = ease((past - 40f) / speed / 1.5f) * ease((road(v) - ROAD / 2f - past) / speed / 2f)
        val eye = MoEye(
            lidDrop = 0.5f - 0.25f * level,
            gaze = mix(Offset(d * 0.4f * (1f - glance), 0.1f * (1f - glance)), Offset(d * (past / 90f).coerceIn(-0.6f, 0.4f), 0.9f), seen),
        )
        val phase = t / STRIDE
        // The fists of somebody who runs, at the height of somebody who does not mean it.
        val shape = MoBodies.of(body)
        fun fist(side: Float, ahead: Float, behind: Float): MoArm {
            val swung = 0.5f + 0.5f * OnTheSpot.arm(phase, side)
            val at = Offset(CENTRE + d * mix(behind, ahead, swung), shape.shoulderY + mix(30f, 12f, swung))
            return MoArm(shape.reachTo(at, side, facing), bend = 0.65f, inFront = side != d)
        }
        fun arm(side: Float) = if (side == d) fist(side, ahead = 114f, behind = 66f) else fist(side, ahead = mix(-14f, -46f, glance), behind = -88f)
        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (level > 0.3f) MoBrows(MoBrowKind.Raised, lift = 5f * level) else MoBrows(MoBrowKind.Flat),
            mouth = if (level > 0.7f) MoMouth.Oh(5f) else MoMouth.Flat(13f),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            legs = OnTheSpot.legs(phase, d),
            hips = OnTheSpot.hips(phase),
            facing = facing,
            nod = 8f * seen,
            tilt = d * 4f,
            sway = idle.sway + d * 5f * level,
            squash = idle.squash - 0.03f * sag,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) = clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        val (shell, dark) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropYellow to MoPropYellowDark, MoPropPurple to MoPropPurpleDark),
            salt = 1,
        )
        fun at(past: Float) = CENTRE + direction(v) * picture.onTheRoad(past, beyond = HORNS)
        val past = past(t, v)
        if (pair(v)) snail(at(past - TRAIL), direction(v), 0.8f, t + 0.5f, shell, dark)
        snail(at(past), direction(v), 1.4f, t, shell, dark)
    }

    private fun DrawScope.snail(x: Float, dir: Float, scale: Float, t: Float, shell: Color, dark: Color) {
        // A touch below his feet, so it plainly passes in front of them.
        val floor = FEET + 3f
        val skin = MoPropCream
        val stretch = pulse(t, 1.2f)
        floorShadow(x, 22f * scale, MoPropShadow)
        val front = Offset(x + dir * (15f + 2f * stretch) * scale, floor - 8f * scale)
        for (stalk in listOf(0f, 1f)) {
            val tip = front + Offset(dir * (3f + stalk * 6f) * scale, (-12f + stalk * 2f) * scale + wave(t + stalk * 0.4f, 1.7f) * scale)
            limb(front, tip, skin, 3.5f * scale)
            drawCircle(skin, 3.5f * scale, tip)
            drawCircle(MoPropInk, 1.6f * scale, tip + Offset(dir * 0.8f * scale, 0f))
        }
        oval(Offset(x, floor - 6f * scale), (21f + 2f * stretch) * scale, 6f * scale, skin)
        val centre = Offset(x - dir * 4f * scale, floor - 19f * scale)
        drawCircle(dark, 13f * scale, centre + Offset(0f, 3f * scale))
        drawCircle(shell, 13f * scale, centre)
        val spiral = (0..18).map { step ->
            val turn = step / 18f
            val angle = turn * 3f * PI.toFloat()
            centre + Offset(-dir * cos(angle), sin(angle)) * ((1.5f + 7.5f * turn) * scale)
        }
        polyline(dark, 3f * scale, spiral)
    }

    // The snail has the whole floor for its road, so nothing else may lie on it.
    override val ownsTheFloor get() = true
}

/** His running shoes wait beside him, one tapping its toe. He looks; it stops, hopeful. He looks away and whistles. */
private object TheWaitingShoes : MoAct("lazy_the_waiting_shoes", MoOccasion.Lazy, intensity = MoIntensity.Mild) {
    private const val PERIOD = 7f

    /** A little under the size he wears them, which is what the floor beside a blazing Mo has room for. */
    private const val PAIR_SIZE = 0.9f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    private fun looking(t: Float): Float {
        val sec = cycle(t, PERIOD) * PERIOD
        return track(sec, 3.1f to 0f, 3.75f to 1f, 5.6f to 1f, 6.3f to 0f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val look = looking(t)
        val eye = MoEye(lidDrop = 0.35f, gaze = mix(Offset(-s * 0.5f, -0.6f), Offset(s * 0.5f, 0.85f), look))
        val shape = MoBodies.of(body)
        val facing = s * mix(-36f, 38f, look)
        // Both hands tucked behind him, as if the shoes might be handed to him otherwise. They stay there however he turns.
        fun tucked(side: Float) = MoArm.Hip.copy(reach = shape.reachTo(hand(shape, MoArm.Hip, side), side, facing), inFront = false)
        // He whistles, so he taps the time to it, with the foot that is farther from them.
        val tapping = MoLeg(roll = 16f * pulse(t, 1.4f) * (1f - look))
        return moIdle(t, energy = 0.6f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (look < 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(MoBrowKind.Worried, lift = 2f),
            mouth = when {
                look < 0.3f -> MoMouth.Whistle
                look > 0.5f -> MoMouth.Wavy
                else -> MoMouth.Flat(10f)
            },
            leftArm = tucked(-1f),
            rightArm = tucked(1f),
            // His feet stay as they are. It is only his head that he cannot keep away from them.
            legs = (if (s > 0f) MoLegs(left = tapping) else MoLegs(right = tapping)).copy(turned = -s * 0.15f),
            facing = facing,
            nod = mix(-12f, 5f, look),
            tilt = mix(-s * 2.5f, s * 1.5f, look),
            // He stands well clear of them, which also leaves the shoes room to be seen.
            offset = Offset(-s * 44f, 0f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val look = looking(t)
        val (upper, trim) = v.of(
            listOf(MoPropBlue to MoPropBlueDark, MoPropGreen to MoPropGreenDark, MoPropPink to MoPropPinkDark, MoPropPurple to MoPropPurpleDark),
            salt = 2,
        )
        val trainers = MoTrainer(upper, trim, laces = v.of(listOf(MoPropYellow, MoPropWhite, MoPropMint), salt = 6))
        val tapper = v.pick(2, salt = 3)
        val beat = v.between(0.35f, 0.6f, salt = 4)
        // While he looks it holds its toe up and still, waiting; the moment he looks away it taps again.
        val tap = 9f * abs(sin(t * PI.toFloat() / beat)) * (1f - look) + 6f * ease((look - 0.4f) / 0.4f)
        floorShadow(CENTRE + s * 108f, 47f, MoPropShadow)
        // A pair as it is left on the floor: toes towards him, the far shoe half behind the near one
        // and a little further back. Side by side at his size they would not fit beside him.
        for (index in 0..1) {
            val far = index == 0
            val at = Offset(CENTRE + s * (if (far) 96f else 126f), FEET - TRAINER_FLOOR * PAIR_SIZE - if (far) 4f else 0f)
            trainer(at, toe = -s, trainers, size = PAIR_SIZE, toeUp = if (index == tapper) tap * 1.5f else 0f, behind = if (far) 1f else 0f)
        }
    }

    override val ownsTheFloor get() = true
}

/** Sunk deep in a beanbag that swells up on both sides of him, he tries to heave himself out, and it takes him back. He does not mind. */
private object TheBeanbagWins : MoAct("lazy_the_beanbag_wins", MoOccasion.Lazy) {
    private const val PERIOD = 7f

    private fun seconds(t: Float) = cycle(t, PERIOD) * PERIOD

    private fun twoHeaves(v: MoVariant) = v.chance(40, salt = 3)

    /** When the bag takes him back, and when he has settled again. */
    private fun release(v: MoVariant) = if (twoHeaves(v)) 4.7f else 4f

    private fun settled(v: MoVariant) = if (twoHeaves(v)) 5.8f else 5.4f

    private fun sink(sec: Float, v: MoVariant): Float =
        if (twoHeaves(v)) {
            track(sec, 2f to 1f, 2.8f to 0.5f, 3.1f to 0.5f, 3.6f to 0.85f, 4.4f to 0.35f, 4.7f to 0.35f, 5.8f to 1f)
        } else {
            track(sec, 2f to 1f, 3.4f to 0.15f, 4f to 0.15f, 5.4f to 1f)
        }

    private fun colours(v: MoVariant) = v.of(
        // Cool colours only: on a warm bag his own hands and feet vanish.
        listOf(MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark, MoPropBlue to MoPropBlueDark),
        salt = 1,
    )

    /** The side on which the bag is slumped a little higher. */
    private fun highSide(v: MoVariant) = if (v.chance(50, salt = 2)) -1f else 1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val sec = seconds(t)
        val s = sink(sec, v)
        // Any further out and the mitten leaves the picture when the bag stretches him at his deepest.
        val draped = MoArm(Offset(44f, -6f), bend = 0.35f)
        val pushing = MoArm(Offset(27f, 30f), bend = 0.1f)
        // One arm goes first, as it does when nobody has planned the getting up.
        fun push(lead: Float) = ((1f - sink(sec + lead, v)) / 0.6f).coerceIn(0f, 1f)
        val first = mix(draped, pushing, push(0.4f))
        val second = mix(draped, pushing, push(0f))
        val leftFirst = v.chance(50, salt = 4)
        val heaving = sec > 2f && sec < release(v)
        val breathingOut = sec >= release(v) && sec < settled(v)
        // Feet tucked up, so they stay swallowed by the front of the bag however deep he sits.
        val foot = MoLeg(lift = 28f)
        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = MoEye(lidDrop = if (heaving) 0.1f else 0.6f, gaze = Offset(0f, if (heaving) -0.3f else 0.2f)),
            rightEye = MoEye(lidDrop = if (heaving) 0.1f else 0.6f, gaze = Offset(0f, if (heaving) -0.3f else 0.2f)),
            brows = if (heaving) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
            mouth = when {
                heaving -> MoMouth.Gritted
                breathingOut -> MoMouth.Oh(6f)
                else -> MoMouth.Smile(width = 12f, depth = 8f)
            },
            leftArm = if (leftFirst) first else second,
            rightArm = if (leftFirst) second else first,
            legs = foot.both(),
            offset = Offset(0f, (if (body == MoBodyKind.Low) 9f else 17f) * s),
            squash = idle.squash - 0.06f * s + 0.03f * (1f - s),
            shake = if (heaving) wave(t, 0.08f) * 1.2f * (1f - s) else 0f,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (bag, dark) = colours(v)
        // The deeper he sits, the higher the bag comes up beside him.
        val swell = 10f * sink(seconds(t), v)
        floorShadow(CENTRE, 150f, MoPropShadow)
        withTransform({
            translate(CENTRE, FEET)
            scale(highSide(v), 1f, Offset.Zero)
        }) {
            val sack = Path().apply {
                moveTo(-124f, 0f)
                cubicTo(-162f, -8f, -156f, -58f, -147f, -84f)
                cubicTo(-140f, -122f, -118f, -140f - swell, -92f, -138f - swell)
                cubicTo(-50f, -134f, 40f, -144f, 86f, -158f - swell)
                cubicTo(118f, -164f - swell, 142f, -138f, 148f, -92f)
                cubicTo(157f, -58f, 162f, -8f, 124f, 0f)
                close()
            }
            drawPath(sack, bag)
            // The seams run over each swell from the top, as they do on a bag sewn from wedges.
            curve(Offset(114f, -146f - swell), Offset(142f, -96f), Offset(128f, -56f), dark, 3.5f)
            curve(Offset(-114f, -126f - swell), Offset(-140f, -90f), Offset(-128f, -50f), dark, 3.5f)
        }
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val (bag, dark) = colours(v)
        val sec = seconds(t)
        val sag = 5f * sink(sec, v)
        withTransform({
            translate(CENTRE, FEET)
            scale(highSide(v), 1f, Offset.Zero)
        }) {
            val lap = Path().apply {
                moveTo(-148f, -56f)
                cubicTo(-112f, -66f, -80f, -40f + sag, -27f, -43f + sag)
                cubicTo(24f, -38f + sag, 84f, -46f, 145f, -64f)
                quadraticTo(160f, 2f, 106f, 2f)
                lineTo(-106f, 2f)
                quadraticTo(-160f, 0f, -148f, -56f)
                close()
            }
            drawPath(lap, bag)
            // The folds his weight presses into the cloth.
            curve(Offset(-126f, -46f), Offset(-96f, -38f), Offset(-86f, -10f), dark, 3.5f)
            curve(Offset(122f, -48f), Offset(92f, -38f), Offset(84f, -12f), dark, 3.5f)
            curve(Offset(-22f, -30f + sag), Offset(4f, -20f + sag), Offset(34f, -28f + sag), dark, 3.5f)
        }
        if (!v.chance(50, salt = 5)) return
        // A few beads squeezed out of a seam as he lands, on the lower side.
        val seam = Offset(CENTRE - highSide(v) * 104f, FEET - 44f)
        for (index in 0..3) {
            val fly = (sec - release(v) - 0.5f - index * 0.12f) / 0.9f
            if (fly !in 0f..1f) continue
            val out = -highSide(v) * (8f + index * 5f) * fly
            drawCircle(MoPropWhite.copy(alpha = 1f - fly * fly), 2.5f, seam + Offset(out, -34f * fly + 40f * fly * fly))
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val lazyActs1: List<MoAct> = listOf(
    BlowingTipBackUp,
    DumbbellStaysDown,
    RemoteOutOfReach,
    OvertakenByASnail,
    TheWaitingShoes,
    TheBeanbagWins,
)
