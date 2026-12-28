package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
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
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.cobweb
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.nodsDown
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.stance
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/*
 * A task with the scale motif is still open: the bathroom scale and Mo, who would rather do anything than step on it.
 * The scale is always [bathroomScale], and it never shows a number.
 */

/** Leaves room for the scale and its shadow on either side as the Blazing body breathes. */
private const val BESIDE = 113f

/** The middle of the scale's top, where a thing on it stands. */
private const val SCALE_TOP = (SCALE_FRONT + SCALE_BACK) / 2f

private fun side(v: MoVariant, salt: Int): Float = if (v.chance(50, salt)) 1f else -1f

/** How far [p] is from [from] to [to], from 0 to 1 and straight. */
private fun along(p: Float, from: Float, to: Float): Float = ((p - from) / max(to - from, 1e-4f)).coerceIn(0f, 1f)

/** The same, eased. */
private fun span(p: Float, from: Float, to: Float): Float = ease(along(p, from, to))

/** Up and down again once while [p] crosses [from]..[to]. */
private fun bump(p: Float, from: Float, to: Float): Float = sin(along(p, from, to) * PI.toFloat())

/** A small round spider with friendly eyes, seen from the front, its legs out to both sides. */
private fun DrawScope.spider(at: Offset, size: Float, colour: Color, look: Float, wiggle: (leg: Int, side: Float) -> Float = { _, _ -> 0f }) {
    val unit = size / 9.5f
    for (leg in 0..3) {
        for (side in floatArrayOf(-1f, 1f)) {
            val knee = at + Offset(side * 16f, -8f + leg * 4f + wiggle(leg, side)) * unit
            limb(at + Offset(side * 6f, -3f + leg * 2f) * unit, knee, colour, 2.5f)
            limb(knee, knee + Offset(side * 3.5f, 6f) * unit, colour, 2.5f)
        }
    }
    drawCircle(colour, size, at)
    for (side in floatArrayOf(-1f, 1f)) {
        drawCircle(MoPropWhite, 3.1f * unit, at + Offset(side * 3.8f, -1.5f) * unit)
        drawCircle(MoPropInk, 1.6f * unit, at + Offset(side * 3.8f + look * 0.7f, -1f) * unit)
    }
}

/** The scale sneaks up on him while he looks away, and freezes the moment his eyes snap back. */
private object ScaleCreepsUp : MoAct("unweighed_scale_creeps_up", MoOccasion.Unweighed, intensity = MoIntensity.Mild) {
    private fun phase(t: Float) = cycle(t, 6f)

    /** How far he faces it while he keeps an eye on it, and how far the other way while he has seen nothing. */
    private const val WARY = 30f
    private const val INNOCENT = -40f

    /** How much he is looking away, from 0 to 1. Turning away is slow; the snap back is not. */
    private fun away(p: Float) = span(p, 0.28f, 0.40f) - span(p, 0.85f, 0.89f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v, salt = 1)
        val p = phase(t)
        val away = away(p)
        val caught = span(p, 0.86f, 0.89f) * (1f - span(p, 0.93f, 0.99f))
        val eye = MoEye(
            gaze = mix(Offset(s * 0.7f, 0.6f), Offset(-s * 0.5f, -0.6f), away),
            lidDrop = 0.3f * (1f - away),
            iris = 0.76f - 0.16f * caught,
        )
        val rock = away * wave(t, 1.5f)
        // The whistling mouth purses to the right, so whistling to the left takes a plain round one.
        val whistle = if (s < 0f) MoMouth.Whistle else MoMouth.Oh(size = 5.5f)
        val carefree = if (v.chance(50, salt = 4)) whistle else MoMouth.Smile(width = 12f, depth = 9f)
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (away < 0.5f) MoBrows(MoBrowKind.Raised, skew = 6f) else MoBrows(),
            mouth = if (away < 0.5f) MoMouth.Flat(12f) else carefree,
            // Rocking from his heels to his toes, the picture of innocence.
            tilt = -s * 2f * away,
            hips = Offset(0f, -3f * abs(rock)),
            // His feet point away from it all along, so he keeps an eye on it over his shoulder.
            legs = MoLeg(roll = 16f * rock).both().copy(turned = -s * 0.35f),
            facing = s * (mix(WARY, INNOCENT, away) + 8f * caught),
            nod = mix(12f, -10f, away),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v, salt = 1)
        val p = phase(t)
        val reach = v.between(24f, 34f, salt = 3)
        val hops = 0.5f * span(p, 0.50f, 0.60f) + 0.5f * span(p, 0.68f, 0.78f)
        val crept = if (p < 0.30f) reach * (1f - span(p, 0.12f, 0.30f)) else reach * hops
        val x = CENTRE + s * (BESIDE - crept)
        val hop = bump(p, 0.50f, 0.60f) + bump(p, 0.68f, 0.78f)
        // Caught mid-step it teeters like a child playing statues, and it waddles on the way home.
        val teeter = wave(t, 0.14f) * 2.5f * span(p, 0.85f, 0.87f) * (1f - along(p, 0.87f, 0.97f))
        val waddle = wave(t, 0.3f) * 2f * bump(p, 0.12f, 0.30f)
        for (landing in floatArrayOf(0.60f, 0.78f)) {
            if (p < landing || p > landing + 0.07f) continue
            val settle = along(p, landing, landing + 0.07f)
            // Behind it, but out past its side: the scale is wide enough to hide a puff of dust.
            puff(Offset(x + s * 44f, FEET - 7f - settle * 5f), 7f + settle * 3f, MoPropGrey.copy(alpha = 0.8f * (1f - settle)))
        }
        // Each hop tips it toward him, the way anything sneaking leans into its step.
        withTransform({ rotate(teeter + waddle - s * 7f * hop, Offset(x, FEET)) }) {
            bathroomScale(x, v.of(ScaleColours, salt = 2), lift = 8f * hop)
        }
    }

    override val ownsTheFloor get() = true
}

/** A small friendly spider lets itself down onto the scale and lights it up: even the spider has been on today. */
private object SpiderGoesFirst : MoAct("unweighed_spider_goes_first", MoOccasion.Unweighed, intensity = MoIntensity.Mild) {
    private const val HANG_TOP = 30f
    private const val SPIDER = 9.5f

    /** How far he faces the spider, and what is left of it when he looks round at us. */
    private const val AT_THE_SPIDER = 38f
    private const val AT_US = 12f

    /** He leaves room for it to come down past his cheek. */
    private const val ASIDE = 14f

    private fun phase(t: Float) = cycle(t, 7f, offset = 0.2f)

    /** How far down its thread the spider is: 0 at the top, 1 on the scale. */
    private fun descent(p: Float) = span(p, 0f, 0.40f) - span(p, 0.60f, 1f)

    private fun press(p: Float) = span(p, 0.385f, 0.415f) - span(p, 0.585f, 0.615f)

    private fun spiderY(p: Float, v: MoVariant): Float {
        val hops = 2 + v.pick(2, salt = 5)
        val hop = abs(sin(along(p, 0.44f, 0.56f) * hops * PI.toFloat())) * 5f
        return HANG_TOP + descent(p) * (SCALE_TOP - SPIDER + 1.5f - HANG_TOP) + 4f * press(p) - hop
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v, salt = 1)
        val p = phase(t)
        val toViewer = span(p, 0.44f, 0.48f) - span(p, 0.55f, 0.59f)
        // From -1 with it high above him to 1 with it at his feet.
        val height = ((spiderY(p, v) - MoBodies.of(body).eyeY) / 110f).coerceIn(-1f, 1f)
        val follow = Offset(s * 0.6f, 0.8f * height)
        val eye = MoEye(gaze = mix(follow, Offset(0f, -0.3f), toViewer))
        return moIdle(t, energy = 0.8f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (toViewer > 0.5f) MoBrows(MoBrowKind.Worried, lift = 2f) else MoBrows(MoBrowKind.Raised),
            mouth = if (toViewer > 0.5f) MoMouth.Oh(size = 6f) else MoMouth.Flat(11f),
            legs = MoLegs(turned = s * 0.35f),
            offset = Offset(-s * ASIDE, 0f),
            facing = s * mix(AT_THE_SPIDER, AT_US, toViewer),
            nod = 16f * height * (1f - toViewer),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val x = CENTRE + side(v, salt = 1) * (BESIDE - 2f)
        val press = press(phase(t))
        val light = v.of(listOf(MoPropMint, MoPropSky, MoPropGold), salt = 4)
        val colours = v.of(ScaleColours.take(3) + (MoPropSteel to MoPropGreyDark), salt = 3)
        bathroomScale(x, colours, press = press, needle = 0.5f * press, dial = lerp(MoPropCream, light, press))
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = side(v, salt = 1)
        val p = phase(t)
        val colour = v.of(listOf(MoPropPurple, MoPropTeal, MoPropPink, MoPropYellow), salt = 2)
        val at = Offset(CENTRE + s * (BESIDE + 8f), spiderY(p, v))
        threadFromAbove(at - Offset(0f, SPIDER - 1f), MoPropSilver.copy(alpha = 0.8f), 1.5f)
        spider(at, SPIDER, colour, look = -s, wiggle = { leg, side -> wave(t + leg * 0.11f, 0.42f) * 1.6f * (1f - press(p)) * side })
    }

    override val ownsTheFloor get() = true

    // Blazing's sparkles would sit on the spider's thread.
    override val sparkles get() = false
}

/** He blows the dust off the scale, and the dust answers with a sneeze that shoots his tip up. */
private object DustSneeze : MoAct("unweighed_dust_sneeze", MoOccasion.Unweighed) {
    private const val X = BESIDE - 2f

    // The offset puts the blow at t = 0 and the first sneeze a good three seconds in.
    private fun phase(t: Float) = cycle(t, 5.2f, offset = 0.08f)

    private fun twice(v: MoVariant) = v.chance(30, salt = 5)

    private fun sneeze(p: Float, v: MoVariant): Float =
        bump(p, 0.70f, 0.78f) + if (twice(v)) 0.7f * bump(p, 0.82f, 0.88f) else 0f

    /** The long breath out over the scale. It is over well before the phase comes round again. */
    private fun blow(p: Float) = span(p, 0f, 0.03f) - span(p, 0.15f, 0.18f)

    /** This scale always stands to his right: the kit purses his lips for a blow on that side only. */
    private const val SIDE = 1f

    /** He stands away from it, so that there is air between his lips and the dust. */
    private const val ASIDE = 30f

    /** How far he faces it: to blow, to sneeze, and with his nose tickling, when he has forgotten about it. */
    private const val AT_THE_SCALE = 42f
    private const val SNEEZING = 32f
    private const val AT_US = 10f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = SIDE
        val p = phase(t)
        val sneeze = sneeze(p, v)
        val settled = if (twice(v)) 0.88f else 0.78f
        val lean = 1f - span(p, 0.18f, 0.32f) + span(p, settled + 0.02f, 0.99f)
        val inhale = span(p, 0.45f, 0.69f) * (1f - span(p, 0.69f, 0.71f))
        // Head back and then forward, over the scale: that is what makes it a sneeze.
        val thrown = span(p, 0.69f, 0.73f) * (1f - span(p, settled + 0.02f, 0.99f))
        val sniff = bump(p, settled + 0.05f, settled + 0.09f)
        val down = Offset(s * 0.6f, 0.8f)
        val watery = MoEye(lidDrop = 0.45f + 0.2f * inhale, lid = -0.3f, gaze = Offset(0f, -0.4f - 0.4f * inhale))
        val tear = along(p, 0.18f, 0.45f)
        val eye = when {
            // Squeezed shut, the way a sneeze shuts them. A cross is for someone knocked out.
            sneeze > 0.05f -> MoEye(shape = MoEyeShape.Happy)
            p < 0.18f -> MoEye(gaze = down)
            p < 0.70f -> watery
            else -> MoEye(gaze = down, lidDrop = 0.2f)
        }
        val wells = p in 0.18f..0.45f
        val arm = MoArm(
            mix(MoArm.Down.reach, Offset(20f, 8f), inhale) + Offset(14f, 6f) * sneeze,
            bend = mix(0.1f, 0.4f, inhale),
        )
        return moIdle(t).copy(
            leftEye = if (wells && s < 0f) eye.copy(tear = tear) else eye,
            rightEye = if (wells && s > 0f) eye.copy(tear = tear) else eye,
            brows = when {
                sneeze > 0.05f -> MoBrows(MoBrowKind.Worried, lift = 4f)
                p < 0.18f -> MoBrows()
                p < 0.45f -> MoBrows(MoBrowKind.Worried, lift = 3f)
                p < 0.70f -> MoBrows(MoBrowKind.Raised, lift = 6f * inhale)
                else -> MoBrows(MoBrowKind.Worried)
            },
            mouth = when {
                sneeze > 0.05f -> MoMouth.Oh(size = 8f + 6f * sneeze)
                p < 0.18f -> MoMouth.Whistle
                p < 0.45f -> MoMouth.Wavy
                p < 0.70f -> MoMouth.Oh(size = 6f + 5f * inhale)
                else -> MoMouth.Flat(10f)
            },
            leftArm = arm,
            rightArm = arm,
            tilt = s * (6f * lean - 5f * inhale + 7f * sneeze),
            squash = moIdle(t).squash + 0.07f * inhale - 0.10f * sneeze,
            flare = v.between(20f, 32f, salt = 4) * sneeze,
            shake = wave(t, 0.06f) * 2f * sneeze,
            // The breath he draws in lifts him onto his toes, and the sneeze drops him back.
            hips = Offset(0f, -5f * inhale - 2f * sniff),
            legs = MoLeg(roll = -20f * inhale).both().copy(turned = s * 0.3f),
            offset = Offset(-s * ASIDE, 0f),
            facing = s * mix(mix(AT_US, AT_THE_SCALE, lean), SNEEZING, thrown),
            nod = body.nodsDown(mix(mix(-4f - 18f * inhale, 10f, lean), 14f, thrown), most = 8f),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val x = CENTRE + SIDE * X
        val p = phase(t)
        bathroomScale(x, v.of(ScaleColours, salt = 2), dust = 0.7f - 0.6f * span(p, 0f, 0.15f) + 0.6f * span(p, 0.78f, 0.97f))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        // The same breath says both things: aimed at the scale, then blown out again by the sneeze.
        val gust = max(blow(p), sneeze(p, v)).coerceIn(0f, 1f)
        if (gust < 0.02f) return
        val lips = rig.mouth + if (blow(p) > 0f) Offset(7f, 4f) else Offset.Zero
        // It has to be seen on the short way there, so it leaves his lips in a fan.
        val scale = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE + SIDE * (X - 8f), SCALE_BACK), rig.body)
        breath(lips, scale, t, gust, MoPropCream)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = SIDE
        val x = CENTRE + s * X
        val p = phase(t)
        val sneeze = sneeze(p, v)
        // Both clouds stay over the scale and clear of his eyes, so the face is never dusted over.
        val rise = along(p, 0f, 0.45f)
        puff(Offset(x - s * 8f, FEET - 46f - 56f * rise), 19f + 13f * rise, MoPropGrey.copy(alpha = 0.85f * span(p, 0f, 0.04f) * (1f - rise * rise)))
        val kick = along(p, 0.70f, 0.90f)
        puff(Offset(x + s * 6f, FEET - 40f - 36f * kick), 15f + 11f * kick, MoPropGrey.copy(alpha = 0.8f * span(p, 0.70f, 0.72f) * (1f - kick * kick)))

        val afloat = span(p, 0.01f, 0.40f) - span(p, 0.78f, 0.96f)
        for (mote in 0 until 3 + v.pick(3, salt = 3)) {
            val drift = sin(t * 1.7f + mote * 2.1f) * 5f * afloat
            val at = Offset(x - 26f + mote * 11f + drift, SCALE_BACK - afloat * (16f + mote % 3 * 13f) - sneeze * 9f)
            drawCircle(MoPropGreyDark.copy(alpha = 0.9f), 2.5f, at)
        }
    }

    override val ownsTheFloor get() = true
}

/** The scale has stood so long that its cobweb has reached his foot, and the web always wins. */
private object WebbedFoot : MoAct("unweighed_webbed_foot", MoOccasion.Unweighed) {
    private fun phase(t: Float) = cycle(t, 4.4f, offset = 0.3f)

    private fun pull(p: Float) = span(p, 0.10f, 0.50f) - span(p, 0.62f, 0.66f)

    private fun squash(t: Float): Float {
        val p = phase(t)
        return moIdle(t).squash + 0.03f * pull(p) - 0.05f * bump(p, 0.66f, 0.76f)
    }

    /** The free foot steps away to brace him, and hops back when the web has won. */
    private fun brace(p: Float) = span(p, 0.08f, 0.20f) - span(p, 0.64f, 0.74f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v, salt = 1)
        val p = phase(t)
        val pull = pull(p)
        val tremble = span(p, 0.44f, 0.50f) * (1f - span(p, 0.62f, 0.64f))
        // The foot barely leaves the floor: lifted any higher it would vanish behind his own base and
        // take the ends of the strands with it. What sells the strain is the rest of him heaving away
        // from a foot that the web does not let go.
        val caught = MoLeg(
            lift = max(0f, 5f * pull + wave(t, 0.09f) * 1.4f * tremble),
            swing = 6f - 8f * pull,
            roll = -14f * pull,
        )
        val brace = brace(p)
        val free = MoLeg(lift = 36f * brace * (1f - brace), swing = 14f * brace)
        // Away from the scale while he pulls, and one lurch back toward it when the web wins.
        val heave = v.between(14f, 20f, salt = 5) * pull - 9f * bump(p, 0.66f, 0.80f)
        val toViewer = span(p, 0.76f, 0.80f) - span(p, 0.90f, 0.94f)
        val eye = MoEye(gaze = mix(Offset(s * 0.7f, 1f), Offset(0f, -0.4f), toViewer), iris = 0.76f - 0.16f * toViewer)
        val straining = p in 0.10f..0.66f
        val build = MoBodies.of(body)
        // He looks down at the foot, which stays as it stands: he turns no further than a glance.
        val facing = s * 24f * (1f - toViewer)
        fun arm(side: Float): MoArm {
            // Closer to him the further he heaves, which is what keeps his outer hand in the picture.
            val out = 32f - if (side == s) 0f else 14f * pull
            return MoArm(build.reachTo(Offset(CENTRE + side * (build.shoulderHalf + out), build.shoulderY + 22f - 42f * pull), side, facing), bend = 0.2f)
        }
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (straining) MoBrows(MoBrowKind.Flat, lift = -2f) else MoBrows(MoBrowKind.Worried),
            mouth = if (straining) MoMouth.Gritted else MoMouth.Flat(10f),
            leftArm = arm(-1f),
            rightArm = arm(1f),
            legs = if (s > 0f) MoLegs(left = free, right = caught) else MoLegs(left = caught, right = free),
            hips = Offset(-s * heave, 0f),
            tilt = -s * 0.25f * heave,
            facing = facing,
            nod = 6f * (1f - toViewer),
            flare = 10f * pull,
            squash = squash(t),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v, salt = 1)
        val x = CENTRE + s * BESIDE
        bathroomScale(x, v.of(ScaleColours, salt = 3))
        // The kit's web fans up and to the left of its anchor; mirrored, it always fans back over the slab.
        withTransform({
            translate(x + s * 44f, SCALE_FRONT + 6f)
            scale(s, 1f, Offset.Zero)
        }) { cobweb() }
        if (v.chance(35, salt = 4)) {
            // Yellow is the one colour no scale comes in.
            spider(Offset(x + s * 18f, SCALE_TOP - 9f), 8f, MoPropYellow, look = -s)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v, salt = 1)
        val p = phase(t)
        val pull = pull(p)
        val pose = pose(t, v, rig.body.kind)
        val twang = wave(t, 0.1f) * 4f * span(p, 0.64f, 0.66f) * (1f - along(p, 0.66f, 0.82f))
        val sag = 10f * (1f - pull) + twang
        // The web stretches between a leg that is his and a scale that stays in the room.
        val caught = stance(rig.body, pose).let { if (s > 0f) it.right else it.left }
        val ankle = pose.fromWorld(mix(caught.ankle, caught.hip, 0.35f), rig.body)
        // Thin threads from all along the scale's side, tied across to each other: that is what
        // makes them a web. Side by side and untied they are a broom or a hose. They all gather on
        // his ankle and go round it, or it is a net that hangs beside him.
        val count = 4 + v.pick(2, salt = 2)
        val threads = List(count) { strand ->
            val share = strand / (count - 1f)
            val from = Offset(CENTRE + s * (BESIDE - 33f - 6f * share), SCALE_BACK + 2f + 30f * share)
            Thread(
                pose.fromWorld(from, rig.body),
                ankle + Offset(s * 13f, -5f + 10f * share),
                sag = (sag + 4f * (1f - pull)) * (0.5f + share),
            )
        }
        val silk = MoPropSilver.copy(alpha = 0.95f)
        threads.forEach { curve(it.from, it.bow, it.to, silk, 2.2f) }
        for (tie in floatArrayOf(0.12f, 0.36f, 0.62f)) polyline(silk, 1.8f, threads.map { it.at(tie) })
        for (y in floatArrayOf(-4f, 3f)) curve(ankle + Offset(s * 14f, y), ankle + Offset(0f, y + 5f), ankle + Offset(-s * 14f, y - 1f), silk, 2.2f)
    }

    /** One thread of the web, which [sag]s between its ends. */
    private class Thread(val from: Offset, val to: Offset, sag: Float) {
        val bow = (from + to) / 2f + Offset(0f, sag)

        fun at(share: Float): Offset = mix(mix(from, bow, share), mix(bow, to, share), share)
    }

    override val ownsTheFloor get() = true
}

internal val unweighedActs1: List<MoAct> = listOf(
    ScaleCreepsUp,
    SpiderGoesFirst,
    DustSneeze,
    WebbedFoot,
)
