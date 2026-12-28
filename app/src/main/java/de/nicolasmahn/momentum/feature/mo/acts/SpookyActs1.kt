package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFlameBelly
import de.nicolasmahn.momentum.core.ui.theme.MoFlameLedge
import de.nicolasmahn.momentum.core.ui.theme.MoFlameMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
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
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.shoulder
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * The spooky night, played warm: the visitors are friendly, the pumpkin is a portrait, and the only
 * thing that burns is Mo.
 */

/** How far [p] is through the stretch from [from] to [to], from 0 to 1. The stretches are constants, never empty. */
private fun span(p: Float, from: Float, to: Float): Float = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** A point as the pair [shape] takes, for shapes built out of a moving frame. */
private fun Offset.pair(): Pair<Float, Float> = x to y

/** He carved a pumpkin with his own face on it and presents it: he is the candle inside. */
private object CarvedHimself : MoAct("spooky_carved_himself", MoOccasion.Spooky, intensity = MoIntensity.Mild) {
    private const val LOOK_SECONDS = 4.6f

    /** How far he stands aside, so all of the pumpkin shows beside him. */
    private const val ASIDE = 26f

    /** Where the pumpkin's middle is, out to its side, and the top of its stem. */
    private const val PUMPKIN_X = 112f
    private const val STEM_Y = FEET - 100f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = cycle(t, LOOK_SECONDS)
        val atPumpkin = ease((p - 0.35f) / 0.12f) - ease((p - 0.8f) / 0.12f)
        // Half the look period, so the proud little bounce can never drift out of step with it.
        val bounce = twitch(t, LOOK_SECONDS / 2f, beat = 0.45f, offset = 0.5f)
        val idle = moIdle(t)
        val eye = MoEye(gaze = Offset(s * 0.9f * atPumpkin, 0.55f * atPumpkin))
        val shape = MoBodies.of(body)
        val onToes = MoLeg(roll = -26f * bounce)
        // Swept up over the stem, open to his masterpiece, and a little higher with every proud bounce.
        val present = MoArm(
            Offset(PUMPKIN_X + 10f + ASIDE - shape.shoulderHalf, STEM_Y - 34f - shape.shoulderY - 8f * bounce),
            bend = 0.1f,
        )
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 2f),
            mouth = MoMouth.Grin(open = 0.5f),
            leftArm = if (s < 0f) present else MoArm.Hip,
            rightArm = if (s < 0f) MoArm.Hip else present,
            legs = onToes.both(),
            tilt = s * 2f,
            offset = Offset(-s * ASIDE, 0f),
            hips = Offset(0f, -7f * bounce),
            squash = idle.squash + 0.02f * bounce,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val c = Offset(CENTRE + side(v) * PUMPKIN_X, FEET - 45f)
        // The ribs and the cut of the face are what make it a pumpkin in every colour: smooth and green it is an apple.
        val (face, rib) = v.of(
            listOf(MoFlameMiddle to MoFlameLedge, MoPropGreen to MoPropGreenDark, MoPropPurple to MoPropPurpleDark),
            salt = 2,
        )
        floorShadow(c.x, 50f, MoPropShadow)
        shape(
            v.of(listOf(MoPropGrass, MoPropWood), salt = 4),
            c.x - 6f to c.y - 36f, c.x + 6f to c.y - 36f, c.x + 11f to c.y - 53f, c.x + 1f to c.y - 55f,
        )
        // Each rib lies on the darker edge of the one behind it, or five round shapes are one ball.
        for ((dx, half) in listOf(-26f to 19f, 26f to 19f, -14f to 21f, 14f to 21f, 0f to 17f)) {
            oval(c + Offset(dx, 3f), half + 1.5f, 41f, rib)
            oval(c + Offset(dx, 0f), half, 39f, face)
        }
        carved(c, rib, MoFlameBelly, v)
        // The light breathes on moIdle's own sway period, so the pumpkin flickers with his flame. It
        // brightens rather than reddens: an orange flicker vanished on the orange pumpkin.
        carved(c, null, MoPropCream.copy(alpha = 0.5f * (0.5f + 0.5f * wave(t, 2.9f))), v)
    }

    /** The cut-out face, which is his: two big wide-set eyes and a small mouth. [rind] is the thickness it is cut through. */
    private fun DrawScope.carved(c: Offset, rind: Color?, light: Color, v: MoVariant) {
        for ((colour, edge) in listOfNotNull(rind?.let { it to 3f }, light to 0f)) {
            for (side in listOf(-1f, 1f)) drawCircle(colour, 12f + edge, c + Offset(side * 20f, -9f - edge * 0.4f))
            when (v.pick(3, salt = 3)) {
                0 -> curve(c + Offset(-17f, 13f), c + Offset(0f, 29f), c + Offset(17f, 13f), colour, 7f + 2f * edge)
                1 -> oval(c + Offset(0f, 18f), 15f + edge, 8f + edge, colour)
                // Small and low, or it reads as a third eye.
                else -> drawCircle(colour, 6.5f + edge, c + Offset(0f, 20f))
            }
        }
    }

    override val ownsTheFloor get() = true
}

/** A little bedsheet ghost has found the warmest thing in the room and holds its hands out to it. */
private object GhostWarmsItsHands : MoAct("spooky_ghost_warms_its_hands", MoOccasion.Spooky, intensity = MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    private fun driftSeconds(v: MoVariant) = v.between(5.6f, 7.2f, salt = 3)

    /** How far he turns to his guest, and what is left of it when he looks at us. */
    private const val AT_HIS_GUEST = 30f
    private const val AT_US = 11f

    /** He makes room for it: its hands are at his belly, and his face is clear of them. */
    private const val ASIDE = 30f

    /** 1 when it is up against him, 0 at the far end of its drift. */
    private fun near(t: Float, v: MoVariant) = 1f - pulse(t, driftSeconds(v))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val near = near(t, v)
        // He turns to it while it is close and comes back to us while it drifts off.
        val glance = ease(near * 1.6f - 0.3f)
        val eye = MoEye(gaze = Offset(s * 0.6f * glance, 0.4f * glance))
        val figure = MoBodies.of(body)
        val facing = s * mix(AT_US, AT_HIS_GUEST, glance)
        // One arm opens in welcome. The one on its side waves above his guest, straight and close to him:
        // hanging it would be behind the sheet all loop, and further out it grows from the sheet.
        val welcome = MoArm(Offset(14f, 14f), bend = 0.3f).stayingPut(figure, -s, facing)
        val waving = MoArm(Offset(26f + 5f * wave(t, 1.05f), -58f), bend = 0.05f).stayingPut(figure, s, facing)
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Smile(width = 19f, depth = 16f),
            leftArm = if (s < 0f) waving else welcome,
            rightArm = if (s < 0f) welcome else waving,
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 5f else 10f) * glance,
            legs = MoLegs(turned = s * 0.3f),
            offset = Offset(-s * ASIDE, 0f),
            tilt = s * (1f + 1.5f * near),
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val near = near(t, v)
        val far = 1f - near
        // Ghosts are cold: it only shivers out at the far end, and in short bursts.
        val burst = twitch(t, 1.1f, beat = 0.6f)
        val (face, hem) = v.of(
            listOf(MoPropCream to MoPropSand, MoPropMint to MoPropTeal, MoPropSky to MoPropBlue),
            salt = 2,
        )
        // Beside his belly on both bodies, well off the floor so it plainly floats, and under the
        // eyes of both; the foreground has no rig, so this is the one fixed number here.
        val g = Offset(
            CENTRE + s * (110f + 6f * far) + wave(t, 0.07f) * 2.2f * far * burst,
            352f + 4f * wave(t, 2.1f),
        )
        floorShadow(g.x, 20f, MoPropShadow.copy(alpha = 0.16f))
        sheet(g + Offset(0f, 6f), hem)
        sheet(g, face)
        // Past the dome's edge, or they would read as a bump in the sheet and not as arms, but short
        // of his eyes on either body.
        oval(g + Offset(-s * 34f, -6f), 13f, 7.5f, face)
        oval(g + Offset(-s * 32f, 12f), 13f, 7.5f, face)

        // Its face turns a little toward him, the way anyone at a fire faces it.
        val eyes = g + Offset(-s * 5f, -12f)
        // Close to him its eyes fall shut for joy and its mouth goes: it has all it came for.
        val content = ease((near - 0.48f) / 0.12f)
        for (w in listOf(-1f, 1f)) {
            val e = eyes + Offset(w * 11f, 0f)
            if (near > 0.6f) {
                curve(e + Offset(-6f, 3f), e + Offset(0f, -6f), e + Offset(6f, 3f), MoPropInk, 3.5f)
            } else if (v.chance(50, salt = 4)) {
                oval(e, 5f, 7f * (1f - 0.7f * content), MoPropInk)
            } else {
                oval(e, 5f, 5f * (1f - 0.6f * content), MoPropInk)
            }
        }
        if (near > 0.6f) return
        drawCircle(MoPropInk, 3.5f * (1f - content), g + Offset(-s * 5f, 8f))
        // The shiver itself, for as long as it is cold: on its far side, where he does not reach.
        val chill = MoPropSky.copy(alpha = ease((0.6f - near) / 0.2f) * burst)
        for (m in listOf(g + Offset(s * 34f, -18f), g + Offset(s * 37f, 4f))) {
            curve(m + Offset(0f, -7f), m + Offset(s * 7f, 0f), m + Offset(0f, 7f), chill, 4f)
        }
    }

    /** The sheet: a rounded dome with three scallops along its hem. */
    private fun DrawScope.sheet(c: Offset, colour: Color) {
        block(c, 60f, 72f, colour, corner = 30f)
        for (dx in listOf(-20f, 0f, 20f)) drawCircle(colour, 11f, c + Offset(dx, 34f))
    }
}

/** A bat has picked his arm as the warmest perch in the room, and he does not dare move. */
private object BatAsleepOnHisArm : MoAct("spooky_bat_asleep_on_his_arm", MoOccasion.Spooky, intensity = MoIntensity.Mild) {
    private const val PERIOD = 5.2f

    /** How far he turns to the bat, and what is left of it when he looks at us. */
    private const val AT_THE_BAT = 34f
    private const val AT_US = 11f

    /** He stands aside, for his arm has to stick out past him with a whole bat under it. */
    private const val ASIDE = 18f

    /** Where on his arm it hangs, measured from the middle of his hand. */
    private const val FROM_HIS_HAND = 21f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    /** How far the arm has given way, 0 to 1: slowly down all cycle, then hauled back up. */
    private fun droop(t: Float): Float {
        val p = cycle(t, PERIOD)
        return if (p < 0.85f) ease(p / 0.85f) else 1f - ease((p - 0.85f) / 0.15f)
    }

    /** The heave that gets it level again, a half sine that starts and ends at nothing. */
    private fun hoist(t: Float): Float {
        val p = cycle(t, PERIOD)
        return if (p > 0.85f) sin((p - 0.85f) / 0.15f * PI.toFloat()) else 0f
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = cycle(t, PERIOD)
        val sag = v.between(8f, 13f, salt = 4) * droop(t)
        val heave = hoist(t)
        // A glance at us in the middle of the cycle: look what has happened to me.
        val toViewer = ease((p - 0.3f) / 0.08f) - ease((p - 0.5f) / 0.08f)
        // Held out high, which is the only way a whole bat fits between his hand and the floor.
        val figure = MoBodies.of(body)
        val facing = s * mix(AT_THE_BAT, AT_US, toViewer)
        val hand = Offset(CENTRE + s * 156f, figure.shoulderY - 40f + sag + wave(t, 0.09f) * 1.5f * droop(t))
        val perch = MoArm(figure.reachTo(hand, s, facing), bend = 0.05f)
        val eye = MoEye(
            gaze = Offset(s * 0.6f, 0.4f) * (1f - toViewer),
            open = 1f - 0.85f * heave,
        )
        return moIdle(t, energy = 0.6f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 2f + 3f * heave),
            mouth = if (heave > 0.3f) MoMouth.Flat(width = 10f) else MoMouth.Smile(width = 10f, depth = 8f),
            leftArm = if (s < 0f) perch else MoArm.Down,
            rightArm = if (s < 0f) MoArm.Down else perch,
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 5f else 9f) * (1f - toViewer),
            legs = MoLegs(turned = s * 0.35f),
            offset = Offset(-s * ASIDE, 0f),
            tilt = -s * 1.5f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val (colour, dark) = v.of(
            listOf(MoPropPurple to MoPropPurpleDark, MoPropPink to MoPropPinkDark, MoPropTeal to MoPropTealDark),
            salt = 2,
        )
        val hand = rig.hand(s)
        val along = (shoulder(rig.body, s, rig.facing) - hand).let { it / it.getDistance() }
        val wing = if (v.chance(50, salt = 5)) 1f else -1f
        // One bat only: the arm is not long enough for two to hang side by side without overlapping.
        bat(hand + along * FROM_HIS_HAND, along * 7f, 0.15f * wave(t, PERIOD / 2f), 1.1f, colour, dark, twitch(t, PERIOD, beat = 1.4f, offset = 0.55f), wing)
    }

    /** One bat asleep upside down at [anchor], [angle] radians off vertical, at [scale]. */
    private fun DrawScope.bat(
        anchor: Offset,
        footSpacing: Offset,
        angle: Float,
        scale: Float,
        colour: Color,
        dark: Color,
        stretch: Float,
        wing: Float,
    ) {
        // Down the hanging bat and across it, so everything about it swings as one piece.
        fun at(down: Float, across: Float): Offset {
            val d = down * scale
            val a = across * scale
            return anchor + Offset(sin(angle) * d + cos(angle) * a, cos(angle) * d - sin(angle) * a)
        }
        for (w in listOf(-1f, 1f)) {
            // Over the top of his arm, which is what they hang by.
            val foot = anchor + footSpacing * w - Offset(0f, 9f)
            val across = if (foot.x < anchor.x) -5f else 5f
            limb(foot, at(15f, across), dark, 4f * scale)
            limb(foot, foot + Offset(-2f, 3f), dark, 4f * scale)
        }
        // Two scalloped wings, because a bat wrapped in a cloak is only a blob at thumbnail size.
        for (w in listOf(-1f, 1f)) {
            val spread = if (w * wing > 0f) 1f + 0.15f * stretch else 1f
            shape(
                dark,
                at(17f, w * 5f * spread).pair(),
                at(13f, w * 17f * spread).pair(),
                at(21f, w * 27f * spread).pair(),
                at(32f, w * 20f * spread).pair(),
                at(41f, w * 25f * spread).pair(),
                at(45f, w * 15f * spread).pair(),
                at(55f, w * 14f * spread).pair(),
                at(52f, w * 5f * spread).pair(),
            )
        }
        oval(at(34f, 0f), 11f * scale, 20f * scale, colour)
        drawCircle(colour, 11f * scale, at(58f, 0f))
        for (w in listOf(-1f, 1f)) {
            // The ears point down: everything about him is upside down, and that is the joke.
            shape(
                colour,
                at(64f, w * 11f).pair(),
                at(64f, w * 3f).pair(),
                at(80f, w * 9f).pair(),
            )
            curve(at(58f, w * 8f), at(54f, w * 5f), at(58f, w * 2f), MoPropInk, 2f * scale)
        }
    }
}

/** A spider drops in beside his face on a thread, and he jumps every single time. */
private object SpiderDropsIn : MoAct("spooky_spider_drops_in", MoOccasion.Spooky) {
    private const val PERIOD = 6f

    /** How much of the cycle he is in the air, and how far away from it he lands. */
    private const val HOP = 0.08f
    private const val AWAY = 16f

    /** Where he stands, with room for it before his face, and how far he turns to it. He does not dare to look away. */
    private const val ASIDE = 24f
    private const val FACING = 32f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    /** The jump: full at the drop, which is both the end and the start of the cycle. */
    private fun startle(p: Float): Float = when {
        p < 0.18f -> 1f - ease(p / 0.18f)
        p > 0.9f -> ease((p - 0.9f) / 0.1f)
        else -> 0f
    }

    /** How high the spider has climbed, 0 at eye level and 1 up near the ceiling. */
    private fun up(p: Float) = ease((p - 0.45f) / 0.15f) - ease((p - 0.85f) / 0.15f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val p = cycle(t, PERIOD)
        val jump = startle(p)
        // From the moment he leaves the floor. The spider arrives with him at the top of his hop.
        val since = cycle(t, PERIOD, offset = HOP / 2f)
        val hop = span(since, 0f, HOP)
        val height = sin(hop * PI.toFloat())
        val landing = span(since, HOP, 1.5f * HOP)

        // He lands well away from it, and creeps back to where he was in two steps while it is up.
        fun creep(near: Boolean) = if (near) span(since, 0.63f, 0.69f) else span(since, 0.71f, 0.77f)
        fun away(near: Boolean) = AWAY * (ease(hop) - ease(creep(near)))
        fun leg(side: Float): MoLeg {
            val near = side == s
            return MoLeg(lift = 7f * sin(creep(near) * PI.toFloat()), swing = -s * side * away(near), roll = -24f * height)
        }
        val eye = MoEye(
            gaze = Offset(s * 0.65f, -0.7f * up(p)),
            iris = 0.76f - 0.26f * jump,
            scale = 1f + 0.06f * jump,
        )
        val figure = MoBodies.of(body)
        // The mitten on its side keeps it off, from behind him: before him it would be before his face.
        val before = Offset(CENTRE + s * 119f, figure.shoulderY + 6f - 14f * jump)
        val shield = MoArm(figure.reachTo(before, s, s * FACING), bend = 0.2f)
        // The other one he holds before his chest, and it flies out when he jumps.
        val timid = mix(MoArm(Offset(-46f, 20f), bend = -0.4f), MoArm(Offset(12f, -10f), bend = 0.3f), jump)
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 4f * jump, skew = 3f),
            mouth = if (jump > 0.4f) MoMouth.Oh(size = 10f) else MoMouth.Wavy,
            leftArm = if (s < 0f) shield else timid,
            rightArm = if (s < 0f) timid else shield,
            facing = s * FACING,
            nod = -16f * up(p),
            tilt = -s * (3f + 3f * jump),
            legs = MoLegs(leg(-1f), leg(1f), turned = s * 0.3f),
            offset = Offset(-s * ASIDE, -18f * height),
            hips = Offset(-s * (away(near = true) + away(near = false)) / 2f, 6f * sin(landing * PI.toFloat())),
            shake = wave(t, 0.07f) * 1.2f * jump,
            flare = 8f * jump,
            blinks = false,
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v)
        val p = cycle(t, PERIOD)
        val climbed = up(p)
        val (colour, dark) = v.of(
            listOf(MoPropPurple to MoPropPurpleDark, MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark),
            salt = 2,
        )
        val anchorX = CENTRE + s * 124f
        // It only swings while it dangles; up at the top the thread is short and steady.
        val x = anchorX + 5f * wave(t, 1.9f) * (1f - climbed)
        val low = 288f - v.between(0f, 16f, salt = 3)
        val y = low - (low - 168f) * climbed + if (p > 0.9f) 6f * sin(startle(p) * PI.toFloat()) else 0f
        threadFromAbove(Offset(x, y - 12f), MoPropSilver, 2.5f, anchorX)

        val hello = if (v.chance(60, salt = 4)) -8f * pulse(t, 0.5f) * (1f - climbed) else 0f
        for (i in 0..3) {
            for (w in listOf(-1f, 1f)) {
                val knee = Offset(x + w * (17f + i), y - 14f + i * 6f)
                // The front leg on his side waves at him, which is what makes it friendly.
                val toe = Offset(x + w * (26f - i), y + 3f + i * 6f + if (i == 0 && w * s < 0f) hello else 0f)
                limb(Offset(x, y), knee, dark, 3.5f)
                limb(knee, toe, dark, 3.5f)
            }
        }
        oval(Offset(x, y), 16f, 13f, colour)
        for (w in listOf(-1f, 1f)) {
            val e = Offset(x + w * 6f, y - 3f)
            drawCircle(MoPropWhite, 4f, e)
            drawCircle(MoPropInk, 1.8f, e + Offset(-s * 1.5f, 0f))
        }
    }
}

/**
 * His first ride on a broom: astride the stick a hand's width off the floor, feet dangling, both
 * mittens on it before him. He has just let go with one of them to wave at us when it dips and his teeth grit.
 */
private object LearnersBroom : MoAct(
    "spooky_learners_broom",
    MoOccasion.Spooky,
    bodies = setOf(MoBodyKind.Tall),
) {
    /** The stick runs under him, along the bottom of his body, with its nose up a little. */
    private const val STICK_Y = 387f
    private const val NOSE_UP = 5f

    /** Where his mittens hold it, ahead of his middle: past his silhouette, or there is no grip to see. */
    private const val NEAR_GRIP = 52f
    private const val FAR_GRIP = 106f

    /** How far he leans into the ride, in degrees, which is what brings the near mitten to the stick. */
    private const val LEAN = 7f

    /** How long a dip takes, in seconds, and how long before the next one he turns to us. */
    private const val DIP = 0.7f
    private const val PROUD = 1.3f

    /** Where he is and how he lies in the air, which the broom under him shares. */
    private class Flight(val at: Offset, val tilt: Float)

    private fun bristleSide(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    private fun hover(v: MoVariant) = v.between(24f, 36f, salt = 3)

    /** From one dip to the next, in seconds. */
    private fun period(v: MoVariant) = v.of(listOf(3.9f, 4.8f, 5.7f), salt = 4)

    private fun sinceDip(t: Float, v: MoVariant) = cycle(t, period(v), offset = 0.5f) * period(v)

    private fun dip(t: Float, v: MoVariant) = twitch(t, period(v), beat = DIP, offset = 0.5f)

    /** From 0, his eyes on the way and both mittens on the stick, to 1, his face to us and one of them in the air. The dip snaps him back. */
    private fun glance(t: Float, v: MoVariant): Float {
        val turnsAt = period(v) - PROUD
        return track(sinceDip(t, v), 0f to 1f, 0.2f to 0f, turnsAt to 0f, turnsAt + 0.3f to 1f)
    }

    private fun flight(t: Float, v: MoVariant): Flight {
        val hover = hover(v)
        val dip = dip(t, v)
        // The lurch drops him most of the way to the floor, and never onto it.
        val height = hover + 4f * wave(t, 1.7f) - (hover - 7f) * dip
        return Flight(
            at = Offset(3f * wave(t, 2.6f) + wave(t, 0.08f) * 1.5f * dip, -height),
            tilt = 3f * wave(t, 1.3f) * (1f - dip) - bristleSide(v) * 5f * dip,
        )
    }

    /** Where in the air the stick is, so far [ahead] of his middle. */
    private fun stick(ahead: Float, flight: Flight, v: MoVariant): Offset {
        val up = ahead * sin(NOSE_UP * PI.toFloat() / 180f)
        return Offset(CENTRE, FEET) + Offset(-bristleSide(v) * ahead, STICK_Y - up - FEET).turnedBy(flight.tilt) + flight.at
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = bristleSide(v)
        val dip = dip(t, v)
        val flight = flight(t, v)
        val shape = MoBodies.of(body)
        val idle = moIdle(t, energy = 1.3f)
        // How far down is it, really?
        val lookDown = track(sinceDip(t, v), 1f to 0f, 1.25f to 1f, 1.5f to 1f, 1.75f to 0f)
        val glance = glance(t, v)
        val facing = -b * mix(50f, 15f, glance)
        val eye = MoEye(
            gaze = Offset(-b * 0.5f * (1f - glance), 0.7f * lookDown + 0.4f * dip),
            iris = 0.76f - 0.26f * dip,
            scale = 1f + 0.05f * dip,
        )
        val flying = idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 2f + 5f * dip),
            mouth = if (dip > 0.35f) MoMouth.Gritted else MoMouth.Grin(open = 0.8f),
            // His feet hang down on either side of the stick, toes down, and trail behind the ride. Near
            // the floor he pulls them up.
            legs = MoLegs(
                MoLeg(lift = 8f * dip, swing = -b * 9f + 4f * wave(t, 0.9f), roll = -18f),
                MoLeg(lift = 8f * dip, swing = b * 9f + 4f * wave(t + 0.45f, 0.9f), roll = -18f),
                turned = -b,
            ),
            facing = facing,
            nod = 7f * max(lookDown, dip),
            tilt = flight.tilt - b * LEAN,
            offset = flight.at,
            sway = idle.sway + b * 20f,
            flare = 10f * dip,
            squash = 0f,
        )
        fun holding(side: Float, ahead: Float) = MoArm(flying.reachTo(stick(ahead, flight, v), side, shape), bend = 0.3f)
        val waving = MoArm(shape.reachTo(Offset(CENTRE + b * (112f + 7f * wave(t, 0.45f)), shape.shoulderY - 66f), b, facing), bend = 0.25f)
        val near = swung(holding(b, NEAR_GRIP), waving, glance)
        val far = holding(-b, FAR_GRIP)
        return flying.copy(leftArm = if (b < 0f) near else far, rightArm = if (b < 0f) far else near)
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val b = bristleSide(v)
        // The night goes by beside him, or he is only hanging in the air.
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            for ((index, y) in listOf(150f, 236f, 318f).withIndex()) {
                val along = cycle(t, 1.3f, offset = index * 0.37f + 0.1f)
                val x = picture.center.x + b * picture.width * 1.3f * (along - 0.5f)
                limb(Offset(x, y), Offset(x - b * 30f, y), MoPropGreyDark, 4f)
            }
        }
        val flight = flight(t, v)
        withTransform({
            translate(flight.at.x, flight.at.y)
            rotate(flight.tilt, Offset(CENTRE, FEET))
            scale(b, 1f, Offset(CENTRE, FEET))
            rotate(NOSE_UP, Offset(CENTRE, STICK_Y))
        }) { broom(t, v) }
    }

    /** The broom with its bristles to the right. */
    private fun DrawScope.broom(t: Float, v: MoVariant) {
        val y = STICK_Y
        val (bristle, bristleDark) = v.of(
            listOf(MoPropSand to MoPropWood, MoPropGold to MoPropGoldDark, MoPropPink to MoPropPinkDark),
            salt = 2,
        )
        limb(Offset(CENTRE - 144f, y + 3f), Offset(CENTRE + 118f, y + 3f), MoPropWoodDark, 11f)
        limb(Offset(CENTRE - 144f, y), Offset(CENTRE + 118f, y), MoPropWood, 11f)
        for ((dy, colour) in listOf(5f to bristleDark, 0f to bristle)) {
            shape(
                colour,
                CENTRE + 116f to y - 9f + dy, CENTRE + 134f to y - 20f + dy, CENTRE + 152f to y - 24f + dy,
                CENTRE + 147f to y + dy, CENTRE + 152f to y + 22f + dy, CENTRE + 134f to y + 19f + dy, CENTRE + 116f to y + 9f + dy,
            )
        }
        for (side in listOf(-1f, 1f)) limb(Offset(CENTRE + 124f, y + side * 5f), Offset(CENTRE + 143f, y + side * 12f), bristleDark, 3f)
        block(Offset(CENTRE + 116f, y), 11f, 25f, v.of(listOf(MoPropPurple, MoPropTeal, MoPropRed), salt = 6), corner = 4f)
        if (v.chance(35, salt = 5)) {
            for (i in 0..2) {
                val fall = cycle(t, 1.6f, offset = i / 3f)
                sparkle(Offset(CENTRE + 124f + 20f * fall, y + 26f + fall * 22f), 9f * (1f - fall), 1f, MoPropGold)
            }
        }
    }

    override val ownsTheFloor get() = true
}

/** His little cousins have come to visit: cool wisps circling his feet, one perched on his mitten. */
private object WispCousins : MoAct("spooky_wisp_cousins", MoOccasion.Spooky, intensity = MoIntensity.Mild) {
    private const val PERIOD = 5.2f

    /** Low around his base, below the mouth of both bodies, so the ring never crosses his face. */
    private const val RING_Y = 392f

    private fun count(v: MoVariant) = 2 + v.pick(2, salt = 2)

    private fun turning(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun host(v: MoVariant) = if (v.chance(50, salt = 4)) -1f else 1f

    // Cool fire, and never plain blue: a small blue tongue with a pale core is read as a raindrop.
    private fun colours(v: MoVariant) = v.of(
        listOf(MoPropTeal to MoPropMint, MoPropPurple to MoPropCream, MoPropGreen to MoPropMint),
        salt = 1,
    )

    private fun angle(t: Float, i: Int, v: MoVariant) =
        turning(v) * 2f * PI.toFloat() * cycle(t, PERIOD, offset = i.toFloat() / count(v) + 0.2f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val h = host(v)
        val a = angle(t, 0, v)
        // His face goes along with the wisp that crosses in front, and while that one is behind him it is
        // the turn of the one on his mitten. On the way from one to the other he is all smiles at us.
        val down = ease((sin(a) + 0.1f) / 0.5f)
        val follow = cos(a) * down
        val atHisHand = ease((-sin(a) - 0.35f) / 0.4f)
        val eye = MoEye(gaze = Offset(0.6f * follow + h * 0.6f * atHisHand, 0.6f * down - 0.35f * atHisHand))
        val facing = 14f * follow + h * 30f * atHisHand
        val offered = MoArm(Offset(36f, -40f), bend = 0.5f, inFront = false).stayingPut(MoBodies.of(body), h, facing)
        // Before him whichever way he looks, or it would jump there and back.
        val hanging = MoArm(Offset(9f, 35f), bend = 0.1f, inFront = true)
        return moIdle(t, energy = 1.1f).copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Grin(open = 0.6f),
            leftArm = if (h < 0f) offered else hanging,
            rightArm = if (h < 0f) hanging else offered,
            facing = facing,
            // No further down, or the wisp crosses his mouth.
            nod = (if (body == MoBodyKind.Low) 0f else 8f) * down - 6f * atHisHand,
            tilt = 1.5f * wave(t, 2.6f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) = ring(t, v, inFront = false)

    override fun DrawScope.foreground(t: Float, v: MoVariant) = ring(t, v, inFront = true)

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (colour, core) = colours(v)
        val hand = if (host(v) < 0f) rig.leftHand else rig.rightHand
        wisp(hand + Offset(0f, -16f - 4f * pulse(t, 1.6f)), 50f, 4f * wave(t, 0.7f), colour, core, t)
    }

    /**
     * Half the ring: the far wisps go behind him and the near ones in front. They hand over at the
     * two ends of the circle, well outside his silhouette, so nothing ever pops into view.
     */
    private fun DrawScope.ring(t: Float, v: MoVariant, inFront: Boolean) {
        val (colour, core) = colours(v)
        for (i in 0 until count(v)) {
            val a = angle(t, i, v)
            if ((sin(a) >= 0f) != inFront) continue
            val base = Offset(CENTRE + cos(a) * 132f, RING_Y + sin(a) * 16f)
            // The near ones come bigger, which is what turns a flat circle into a ring around him.
            val height = (50f + 6f * sin(a)) * (1f + 0.05f * wave(t + i, 0.31f))
            wisp(base, height, 5f * wave(t + i, 0.7f), colour, core, t + i)
        }
    }

    /** One will-o'-the-wisp, swaying about its foot by [lean]. */
    private fun DrawScope.wisp(base: Offset, height: Float, lean: Float, colour: Color, core: Color, t: Float) =
        withTransform({ rotate(lean, base) }) { littleFlame(base, height, colour, core, t) }

    override val sparkles get() = false
}

internal val spookyActs1: List<MoAct> = listOf(
    CarvedHimself,
    GhostWarmsItsHands,
    BatAsleepOnHisArm,
    SpiderDropsIn,
    LearnersBroom,
    WispCousins,
)
