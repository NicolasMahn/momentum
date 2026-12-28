package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.BOX_WIDTH
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Frozen: a freeze paid for yesterday, and nothing has thawed him yet. He holds one pose inside the
 * ice for the whole act, so every pose here is constant, and it is the world that moves: visitors,
 * weather, the sky.
 */

private val AllBodies = MoBodyKind.entries.toSet()

// For an act that is about his eyes. The Husk's are shut, and he looks at nobody.
private val EyesOpen = setOf(MoBodyKind.Tall, MoBodyKind.Low, MoBodyKind.Droplet)
private val frozenBody = MoPose(blinks = false)

/** How he stands in the ice, [facing] a side. The droplet's shoulders go round with him, and the core he hugs does not. */
internal fun frozenRest(body: MoBodyKind, facing: Float = 0f): MoPose {
    val turned = frozenBody.copy(facing = facing)
    if (body != MoBodyKind.Droplet) return turned
    fun hug(side: Float) = coldHug.copy(reach = with(MoBodies.Droplet) { reachTo(hand(this, coldHug, side), side, facing) })
    return turned.copy(leftArm = hug(-1f), rightArm = hug(1f), armsInFront = true)
}

private val TAU = 2f * PI.toFloat()

private fun MoVariant.side(salt: Int = 1) = if (chance(50, salt)) 1f else -1f

/** The side wall the visitor approaches, in the same coordinates as its feet. */
internal fun Rect.wall(side: Float) = if (side < 0f) left else right

/** The block Blazing sits in, the widest and with Steady's the tallest there is. */
private const val WIDEST_ICE = 245f
private const val TALLEST_ICE = 383f

/**
 * The strip of floor the picture still shows on either side of the block: 37 units when he blazes,
 * and more the smaller he is, because then more of his world fits into the same picture.
 */
private val Rect.strip: Float get() = 37f + 1.8f * (WIDEST_ICE - width)

/**
 * Draws a visitor at the block in a space of its own: the floor under its middle is the origin, up
 * is negative y, and he is always toward negative x, so a visitor on his left is the same one
 * mirrored. It keeps its size on the screen however small he is. [half] is half its width; where
 * the strip beside the block is too narrow for that, it stands partly in front of the ice.
 */
internal fun DrawScope.besideTheIce(ice: Rect, side: Float, half: Float, draw: DrawScope.() -> Unit) {
    val size = TALLEST_ICE / ice.height
    // Near enough to touch the ice, and never cut off by the edge of the picture.
    val out = min(ice.strip - half * size - 2f, half * size * 0.55f)
    withTransform({ translate(ice.wall(side) + side * out, FEET); scale(side * size, size, Offset.Zero) }, draw)
}

/** Frozen just as a feather rocked down and stuck to the ice in front of his nose: he can only squint at it until it slides off. */
private object FrozenFeatherBetweenHisEyes : MoAct("frozen_feather_between_his_eyes", MoOccasion.Frozen, EyesOpen, MoIntensity.Mild) {
    private const val PERIOD = 9f

    // Seconds into the loop: it falls, sticks, and lets go again.
    private const val LANDS = 2.4f
    private const val LETS_GO = 7f

    /** Between his eyes on every body, whose eyes are level within twenty units of each other, and clear of his mouth. */
    private val stuck = Offset(CENTRE - 2f, 283f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val shape = MoBodies.of(body)
        fun squint(eyeX: Float): MoEye {
            val toFeather = stuck - Offset(eyeX, shape.eyeY)
            return MoEye(gaze = toFeather / toFeather.getDistance() * 1.1f, iris = 0.6f)
        }
        return frozenRest(body).copy(
            leftEye = squint(shape.leftEyeX),
            rightEye = squint(shape.rightEyeX),
            brows = MoBrows(MoBrowKind.Raised, lift = 4f),
            mouth = MoMouth.Oh(size = 5f),
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        // Bright ones only, and no red: a white feather between two white eyes is a nose, a red one a cut.
        val (vane, quill) = v.of(
            listOf(MoPropPink to MoPropPinkDark, MoPropPurple to MoPropPurpleDark, MoPropOrange to MoPropRed),
            salt = 1,
        )
        val dir = v.side(salt = 2)
        val swings = 2 + v.pick(2, salt = 3)
        // Stuck fast at t = 0: that is the picture the act is about.
        val p = cycle(t, PERIOD, offset = (LANDS + 0.6f) / PERIOD) * PERIOD
        val rest = dir * 14f
        val (at, lean) = when {
            p < LANDS -> {
                val fall = p / LANDS
                val rock = sin((1f - fall) * swings * TAU) * (1f - fall)
                Offset(stuck.x + dir * 46f * rock, mix(picture.top - 40f, stuck.y, fall)) to rest + dir * 50f * rock
            }
            // A corner of it trembles in the draught, but it stays where it is.
            p < LETS_GO -> stuck to rest + 3f * wave(t, 0.5f) * pulse(p - LANDS, (LETS_GO - LANDS) / 2f)
            else -> {
                val fall = (p - LETS_GO) / (PERIOD - LETS_GO)
                // Straight down until it is past his eyes, or it hides the one it swings to.
                val rock = sin(fall * TAU) * ease((fall - 0.55f) / 0.3f)
                Offset(stuck.x + dir * 40f * rock, mix(stuck.y, FEET - 34f, fall * fall)) to rest + dir * 40f * rock
            }
        }
        val gone = ease((p - PERIOD + 0.4f) / 0.4f)
        fading(1f - gone, Rect(at, 60f)) { feather(at, lean, vane, quill) }
    }

    override val sparkles get() = false
}

/** A feather with its quill down: a pointed vane, split twice, and a shaft that shows past the end of it. */
private fun DrawScope.feather(at: Offset, degrees: Float, vane: Color, quill: Color) {
    // Small enough to fit between his eyes and stop short of his mouth.
    withTransform({ translate(at.x, at.y); rotate(degrees, Offset.Zero); scale(0.74f, 0.74f, Offset.Zero) }) {
        val plume = Path().apply {
            moveTo(6f, -46f)
            quadraticTo(-17f, -32f, -15f, -6f)
            lineTo(-6f, -11f)
            lineTo(-14f, 2f)
            quadraticTo(-13f, 18f, -1f, 28f)
            quadraticTo(12f, 20f, 13f, 6f)
            lineTo(5f, 8f)
            lineTo(15f, -5f)
            quadraticTo(19f, -28f, 6f, -46f)
            close()
        }
        drawPath(plume, vane)
        curve(Offset(-3f, 38f), Offset(-3f, 8f), Offset(4f, -34f), quill, 3.4f)
    }
}

/** A polar bear cub licks his block like a lolly until its tongue sticks; he can only stare sideways. */
private object FrozenCubLicksTheIce : MoAct("frozen_cub_licks_the_ice", MoOccasion.Frozen, AllBodies, MoIntensity.Mild) {
    private const val LICK = 0.9f
    private const val STUCK = 1.5f
    private const val SHAKE = 0.6f
    private const val REST = 0.7f

    /** How far the head rises over one lick. */
    private const val STROKE = 16f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val look = MoEye(gaze = Offset(v.side(), 0.6f), iris = 0.5f)
        return frozenRest(body).copy(
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Raised, lift = 2f, skew = 6f),
            mouth = MoMouth.Wavy,
        )
    }

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val licks = 2 + v.pick(3, salt = 2)
        val stretch = v.between(11f, 15f, salt = 3)
        val (fur, shade) = v.of(listOf(MoPropSnow to MoPropGrey, MoPropCream to MoPropSand), salt = 4)
        val scarf = if (v.chance(30, salt = 5)) v.of(listOf(MoPropTeal, MoPropPink, MoPropYellow), salt = 6) else null

        // A lick draws the tongue up the ice as the head lifts; the last one sticks at the top of its stroke.
        val licking = (licks - 0.5f) * LICK
        val period = licking + STUCK + SHAKE + REST
        // Half a lick in, so the first frame has the tongue out flat on the ice.
        val p = cycle(t, period, offset = LICK / 2f / period) * period
        var lift = 0f
        var pull = 0f
        var tongue = 0f
        var startled = false
        var tilt = 0f
        when {
            p < licking -> {
                lift = pulse(p.mod(LICK), LICK)
                tongue = lift
            }
            p < licking + STUCK -> {
                val local = p - licking
                val snap = ease((local - STUCK + 0.2f) / 0.2f)
                // It tugs, gives a little, and tugs harder; then the tongue snaps home and the head with it.
                val tug = ease(local / 0.4f) * (0.8f + 0.2f * wave(local, 0.36f))
                lift = 1f - snap
                pull = tug * (1f - snap)
                tongue = 1f - snap
                startled = true
            }
            p < licking + STUCK + SHAKE -> {
                val local = (p - licking - STUCK) / SHAKE
                tilt = 9f * sin(local * 3f * TAU) * sin(PI.toFloat() * local)
            }
        }

        besideTheIce(ice, v.side(), half = 46f) {
            val head = Offset(-3f + stretch * pull, -68f - STROKE * lift - 0.4f * stretch * pull)
            val neck = head + Offset(6f, 20f)
            oval(Offset(12f, 0f), 34f, 5f, MoPropShadow)
            val rump = Offset(17f, -24f)
            oval(rump + Offset(0f, 3f), 28f, 24f, shade)
            limb(rump, neck, fur, 40f)
            oval(rump, 28f, 24f, fur)
            // The hind paw on the floor and a front paw on the ice, holding on to his lolly.
            oval(Offset(4f, -5f), 17f, 7f, shade)
            limb(neck + Offset(-2f, 19f), Offset(-31f, -32f), shade, 17f)
            limb(neck + Offset(-2f, 16f), Offset(-31f, -36f), fur, 16f)
            scarf?.let { limb(neck + Offset(-15f, 4f), neck + Offset(15f, 6f), it, 11f) }
            if (tongue > 0.08f) {
                // The tip stays planted on the ice even while the cub pulls its head away.
                val mouth = head + Offset(-16f, 16f)
                val tip = Offset(-43f, -68f - STROKE + 20f)
                limb(mouth, mix(mouth, tip, tongue), MoPropPink, 11f - 4f * pull)
                drawCircle(MoPropPink, 6.5f * tongue, mix(mouth, tip, tongue))
            }
            withTransform({ rotate(tilt, neck) }) { cubHead(head, fur, shade, startled) }
        }
    }

    private fun DrawScope.cubHead(at: Offset, fur: Color, shade: Color, startled: Boolean) {
        for (dx in listOf(-13f, 17f)) {
            drawCircle(fur, 9f, at + Offset(dx, -19f))
            drawCircle(shade, 4.8f, at + Offset(dx, -18f))
        }
        drawCircle(shade, 25f, at + Offset(0f, 3f))
        drawCircle(fur, 25f, at)
        oval(at + Offset(-18f, 8f), 15f, 11.5f, shade)
        oval(at + Offset(-18f, 6f), 15f, 11f, MoPropWhite)
        oval(at + Offset(-30f, 1f), 6.5f, 5.5f, MoPropInk)
        val eye = at + Offset(-7f, -6f)
        if (startled) {
            drawCircle(MoPropInk, 5.5f, eye)
            drawCircle(MoPropWhite, 2f, eye + Offset(-1.5f, -2f))
        } else {
            curve(eye + Offset(-7f, 2f), eye + Offset(0f, -8f), eye + Offset(7f, 2f), MoPropInk, 4f)
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** A seal pup has fallen asleep against his block, so holding still suddenly looks like a kindness. */
private object FrozenDoNotWakeThePup : MoAct("frozen_do_not_wake_the_pup", MoOccasion.Frozen, AllBodies, MoIntensity.Mild) {
    private const val BREATH = 3.6f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val look = MoEye(gaze = Offset(v.side() * 0.6f, 0.8f), iris = 0.7f, lidDrop = 0.15f)
        return frozenRest(body, facing = v.side() * 20f).copy(
            // The lower his face is, the sooner it is behind the pup, or behind the core he hugs.
            nod = when (body) {
                MoBodyKind.Tall -> 18f
                MoBodyKind.Low -> 12f
                MoBodyKind.Droplet, MoBodyKind.Husk -> 3f
            },
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Worried, lift = 3f),
            mouth = MoMouth.Smile(width = 9f, depth = 5f),
        )
    }

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val (fur, shade) = v.of(listOf(MoPropSnow to MoPropGrey, MoPropSilver to MoPropSteel, MoPropCream to MoPropSand), salt = 2)
        val spotted = v.chance(40, salt = 4)
        // Whole breaths between wriggles, so the breath and the wriggle close together.
        val period = (2 + v.pick(3, salt = 3)) * BREATH
        val p = cycle(t, period, offset = 0.5f) * period
        val wriggle = if (p < period - 0.6f) 0f else sin(PI.toFloat() * (p - period + 0.6f) / 0.6f)
        val breath = pulse(t, BREATH)

        besideTheIce(ice, v.side(), half = 60f) {
            oval(Offset(0f, 0f), 54f, 5f, MoPropShadow)
            // It lies on its belly with its face to us and its tail flippers up behind it.
            val hinge = Offset(39f, -17f)
            for (fan in listOf(-62f, -14f)) {
                withTransform({ rotate(fan - 16f * wriggle, hinge) }) {
                    oval(hinge + Offset(11f, 1.5f), 13f, 6.5f, shade)
                    oval(hinge + Offset(11f, 0f), 13f, 6f, fur)
                }
            }
            val back = Path().apply {
                moveTo(-28f, 0f)
                quadraticTo(-42f, 0f, -42f, -14f)
                cubicTo(-42f, -40f - 3f * breath, 4f, -46f - 5f * breath, 24f, -28f)
                quadraticTo(34f, -20f, 44f, -20f)
                quadraticTo(48f, -10f, 34f, -4f)
                quadraticTo(20f, 0f, -28f, 0f)
                close()
            }
            drawPath(back, shade)
            withTransform({ translate(0f, -3.5f) }) { drawPath(back, fur) }
            if (spotted) for ((x, y) in listOf(8f to -28f, 20f to -20f, 6f to -14f)) oval(Offset(x, y - 2f * breath), 5f, 3.5f, shade)
            withTransform({ rotate(-14f - 20f * wriggle, Offset(2f, -10f)) }) { oval(Offset(-4f, -5f), 15f, 6f, shade) }
            pupFace(Offset(-26f, -28f - 1.5f * breath), fur, shade, breath)
        }
    }

    private fun DrawScope.pupFace(at: Offset, fur: Color, shade: Color, breath: Float) {
        drawCircle(shade, 24f, at + Offset(0f, 3f))
        drawCircle(fur, 24f, at)
        for (side in listOf(-1f, 1f)) {
            val eye = at + Offset(side * 11f, -4f)
            curve(eye + Offset(-6f, 0f), eye + Offset(0f, 7f), eye + Offset(6f, 0f), MoPropInk, 4f)
            for (droop in listOf(0f, 5f)) limb(at + Offset(side * 11f, 9f + droop * 0.6f), at + Offset(side * 22f, 8f + droop * 1.4f), MoPropGreyDark, 1.8f)
            oval(at + Offset(side * 5f, 10f), 7.5f, 6f, shade)
            oval(at + Offset(side * 5f, 9f), 7.5f, 5.5f, MoPropWhite)
        }
        val nose = at + Offset(0f, 4f)
        oval(nose, 5f, 3.6f, MoPropInk)
        // A bubble at its nose swells and shrinks with its breath: nothing else says so plainly that it sleeps.
        val size = 4f + 9f * breath
        val bubble = nose + Offset(-4f - size * 0.8f, size * 0.35f)
        drawCircle(MoPropSky.copy(alpha = 0.75f), size, bubble)
        drawCircle(MoPropWhite, size * 0.24f, bubble + Offset(-size * 0.35f, -size * 0.35f))
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** A penguin has found the best sled on the ice: it lies on its belly on top of his block, and off they go, whee. */
private object FrozenPenguinSled : MoAct("frozen_penguin_sled", MoOccasion.Frozen, AllBodies) {
    private const val STRIDE = 1.6f

    /** He looks where they are going, as the penguin does. The droplet turns less, or his own arm hides his small mouth. */
    private fun turned(body: MoBodyKind) = if (body == MoBodyKind.Droplet) 26f else 46f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = v.side()
        val rest = frozenRest(body, facing = s * turned(body))
        return if (body == MoBodyKind.Droplet) {
            rest.copy(
                leftEye = MoEye(gaze = Offset(s * 0.6f, 0.3f), iris = 0.5f),
                rightEye = MoEye(gaze = Offset(s * 0.6f, 0.3f), iris = 0.5f),
                brows = MoBrows(MoBrowKind.Worried, lift = 3f),
                mouth = MoMouth.Oh(size = 7f),
            )
        } else {
            rest.copy(
                leftEye = MoEye(gaze = Offset(s * 0.6f, 0.1f), scale = 1.05f),
                rightEye = MoEye(gaze = Offset(s * 0.6f, 0.1f), scale = 1.05f),
                brows = MoBrows(MoBrowKind.Raised, lift = 4f),
                mouth = MoMouth.Grin(open = 0.7f),
            )
        }
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val s = v.side()
        // Scratches in the ice he slides over: the floor goes by, and he does not.
        val scratches = 5 + v.pick(2, salt = 4)
        val length = picture.width / scratches * 0.5f
        for (index in 0 until scratches) {
            val x = picture.left - length + (picture.width + 2f * length) * (index / scratches.toFloat() - s * cycle(t, STRIDE)).mod(1f)
            val y = FEET - 2f + (index % 2) * 5f
            val from = max(x - length / 2f, picture.left + 2f)
            val to = min(x + length / 2f, picture.right - 2f)
            if (from < to) limb(Offset(from, y), Offset(to, y), MoPropSilver, 4f)
        }
    }

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val s = v.side()
        speedLines(t, ice, behind = -s)
        val size = TALLEST_ICE / ice.height
        withTransform({ translate(ice.center.x, ice.top + 1f); scale(s * size, size, Offset.Zero) }) {
            penguin(
                t,
                belly = if (v.chance(50, salt = 5)) MoPropWhite else MoPropCream,
                scarf = v.of(listOf(MoPropRed to MoPropRedDark, MoPropYellow to MoPropYellowDark, MoPropTeal to MoPropTealDark), salt = 2),
            )
        }
    }

    /** Lines that trail from the wall [behind] him, in the strip of night the picture leaves there. */
    private fun DrawScope.speedLines(t: Float, ice: Rect, behind: Float) {
        val wall = ice.wall(behind)
        val reach = min(ice.strip - 6f, 70f)
        for ((index, y) in listOf(0.34f, 0.55f, 0.76f).withIndex()) {
            val travel = cycle(t, 0.7f, offset = index * 0.37f)
            val from = 7f + reach * 0.5f * travel
            val height = mix(ice.top, ice.bottom, y)
            limb(
                Offset(wall + behind * from, height),
                Offset(wall + behind * (from + reach * 0.42f), height),
                MoPropSnow.copy(alpha = sin(PI.toFloat() * travel)),
                6f,
            )
        }
    }

    /** On its belly with its beak to the right, on a floor at y = 0. */
    private fun DrawScope.penguin(t: Float, belly: Color, scarf: Pair<Color, Color>) {
        val bump = 1.5f * abs(wave(t, 0.4f))
        withTransform({ translate(0f, -bump) }) {
            // It kicks now and then, for more speed.
            val kick = twitch(t, 2.4f, beat = 0.9f)
            for (index in 0..1) {
                val up = 7f * kick * max(0f, wave(t + index * 0.15f, 0.3f))
                limb(Offset(-44f, -12f), Offset(-59f, -8f - index * 8f - up), MoPropOrange, 8f)
            }
            // The grey back and black head of an emperor penguin: all black it is lost in the night, and blue it is a duck.
            block(Offset(-8f, -14f), 86f, 28f, MoPropGreyDark, corner = 14f)
            block(Offset(-1f, -6f), 76f, 12f, belly, corner = 6f)
            // A flipper laid back along its side, as they do on a slide.
            limb(Offset(13f, -14f), Offset(-17f, -17f - 3f * wave(t, 0.8f)), MoPropCharcoal, 10f)
            drawCircle(MoPropCharcoal, 17f, Offset(41f, -21f))
            oval(Offset(46f, -18f), 11f, 10f, belly)
            triangle(MoPropOrange, Offset(54f, -24f), Offset(66f, -18f), Offset(54f, -13f))
            curve(Offset(41f, -22f), Offset(45.5f, -29f), Offset(50f, -22f), MoPropInk, 3.4f)
            // The end of the scarf streams out behind it, over its back.
            val (cloth, fold) = scarf
            val flap = 4f * wave(t, 0.5f)
            curve(Offset(24f, -28f), Offset(2f, -37f - flap), Offset(-26f, -33f + flap), fold, 9f)
            limb(Offset(24f, -30f), Offset(27f, -4f), cloth, 10f)
        }
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

private fun DrawScope.triangle(colour: Color, a: Offset, b: Offset, c: Offset) {
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        close()
    }
    drawPath(path, colour)
}

/** An owl stares him down and loses every round: he cannot blink, and his blank face never moves. */
private object FrozenStaringContest : MoAct("frozen_staring_contest", MoOccasion.Frozen, EyesOpen, MoIntensity.Mild) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val look = MoEye(gaze = Offset(v.side() * 0.9f, 0.6f))
        // The smaller he is, the higher the owl stands before him: turned further he would have its ear over an eye.
        return frozenRest(body, facing = v.side() * if (body == MoBodyKind.Tall) 25f else 17f).copy(
            nod = if (body == MoBodyKind.Droplet) 0f else 8f,
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Flat),
            mouth = MoMouth.Flat(width = 12f),
        )
    }

    override fun DrawScope.atIce(t: Float, v: MoVariant, ice: Rect) {
        val hold = v.between(3f, 5f, salt = 2)
        val forward = v.chance(50, salt = 3)
        val (feathers, shade) = v.of(listOf(MoPropSnow to MoPropGrey, MoPropSand to MoPropWood, MoPropGrey to MoPropGreyDark, MoPropWood to MoPropWoodDark), salt = 4)

        val period = hold + 3f
        val p = cycle(t, period) * period
        // It leans in closer and closer to stare, and beaten it sags forward or falls back.
        val start = -4f
        val leanIn = mix(start, -9f, ease(p / hold))
        val leanOut = if (forward) -13f else 7f
        var lean = leanIn
        var squash = 0f
        var open = 1f
        var sag = 0f
        var jitter = 0f
        when {
            p < hold -> jitter = wave(t, 0.09f) * 2f * ease((p - hold + 1.4f) / 1.4f)
            p < hold + 0.3f -> open = 1f - ease((p - hold) / 0.3f)
            p < hold + 1.5f -> {
                val give = ease((p - hold - 0.3f) / 0.4f)
                lean = mix(leanIn, leanOut, give)
                squash = 0.08f * give
                open = 0f
                sag = give * ease((hold + 1.5f - p) / 0.15f)
            }
            p < hold + 2.1f -> {
                val local = p - hold - 1.5f
                open = ease(local / 0.2f)
                lean = leanOut + 5f * wave(local, 0.3f) * sin(PI.toFloat() * local / 0.6f)
                squash = 0.08f
            }
            else -> {
                val back = ease((p - hold - 2.1f) / 0.9f)
                lean = mix(leanOut, start, back)
                squash = 0.08f * (1f - back)
            }
        }

        besideTheIce(ice, v.side(), half = 44f) {
            oval(Offset.Zero, 32f, 5f, MoPropShadow)
            // Its feet stay flat on the floor, whichever way it leans.
            for (dx in listOf(-11f, 11f)) oval(Offset(dx, -3f), 9f, 5f, MoPropOrange)
            withTransform({ rotate(lean, Offset.Zero); scale(1f + squash * 0.5f, 1f - squash, Offset.Zero) }) {
                owl(feathers, shade, open, sag, jitter)
            }
        }
    }

    /** Its eyes are [open] from 0 to 1; once they are shut, the lids [sag] into the curve of sleep. */
    private fun DrawScope.owl(feathers: Color, shade: Color, open: Float, sag: Float, jitter: Float) {
        for (side in listOf(-1f, 1f)) shape(shade, side * 10f to -80f, side * 25f to -95f, side * 28f to -72f)
        oval(Offset(0f, -41f), 32f, 38f, shade)
        oval(Offset(0f, -45f), 32f, 38f, feathers)
        for ((dx, dy) in listOf(-9f to -27f, 9f to -27f, 0f to -19f, -13f to -16f, 13f to -16f)) {
            curve(Offset(dx - 5f, dy), Offset(dx, dy + 6f), Offset(dx + 5f, dy), shade, 3f)
        }
        // Wings folded at its sides: with them it is an owl, and without them an egg.
        for (side in listOf(-1f, 1f)) withTransform({ rotate(side * 9f, Offset(side * 29f, -44f)) }) { oval(Offset(side * 29f, -36f), 7.5f, 23f, shade) }
        for (side in listOf(-1f, 1f)) {
            val eye = Offset(side * 14f, -60f)
            drawCircle(shade, 17f, eye)
            drawCircle(MoPropWhite, 15f, eye)
            if (open < 0.2f) {
                curve(eye + Offset(-9f, -1f), eye + Offset(0f, 10f * sag - 1f), eye + Offset(9f, -1f), MoPropInk, 4.5f)
            } else {
                withTransform({ scale(1f, open, eye) }) {
                    drawCircle(MoPropYellow, 12.5f, eye)
                    drawCircle(MoPropInk, 6.5f, eye + Offset(-4f + jitter, -1f))
                    drawCircle(MoPropWhite, 2.2f, eye + Offset(-6f + jitter, -3.5f))
                }
            }
        }
        triangle(MoPropOrange, Offset(-6f, -53f), Offset(6f, -53f), Offset(0f, -42f))
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Northern lights ripple across the sky behind him; if you have to be stuck somewhere, at least the view is good. */
private object FrozenNorthernLights : MoAct("frozen_northern_lights", MoOccasion.Frozen, AllBodies, MoIntensity.Mild) {
    /** As shares of the picture, all of them clear of the block. */
    private val stars = listOf(Offset(0.05f, 0.10f), Offset(0.27f, 0.03f), Offset(0.76f, 0.05f), Offset(0.95f, 0.17f), Offset(0.6f, 0.02f), Offset(0.04f, 0.34f), Offset(0.96f, 0.4f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val look = MoEye(gaze = Offset(v.side(salt = 5) * 0.3f, -0.8f), iris = 0.82f, scale = 1.05f)
        return frozenRest(body, facing = v.side(salt = 5) * 12f).copy(
            nod = if (body == MoBodyKind.Droplet) -14f else -23f,
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Raised, lift = 5f),
            mouth = MoMouth.Oh(size = 5f),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val (first, second) = v.of(listOf(MoPropTeal to MoPropGreen, MoPropPurple to MoPropPink, MoPropMint to MoPropSky), salt = 1)
        val drift = v.side(salt = 3)
        // Blazing's block reaches almost to the top of the picture. The smaller he is, the more sky
        // there is to fill, and the ribbons grow with it. They stay above his flame on every body.
        val sky = ((picture.width - BOX_WIDTH) / 180f).coerceIn(0f, 1f)
        val size = mix(1f, 2.3f, sky)
        val top = picture.top + mix(18f, 92f, sky)
        val gap = mix(30f, 88f, sky)
        ribbon(t, picture, base = top, size, k = 0f, drift, first)
        ribbon(t, picture, base = top + gap, size * 0.85f, k = 2.1f, -drift, second)
        if (sky > 0.5f && v.chance(50, salt = 2)) ribbon(t, picture, base = top + 1.9f * gap, size * 0.6f, k = 4f, drift, first.copy(alpha = 0.6f))
        val skipped = if (v.chance(50, salt = 6)) -1 else v.pick(stars.size, salt = 4)
        stars.forEachIndexed { index, place ->
            if (index == skipped) return@forEachIndexed
            val period = floatArrayOf(3f, 4f, 6f)[index % 3]
            val at = Offset(picture.left + picture.width * place.x, picture.top + picture.height * place.y)
            sparkle(at, mix(7f, 12f, sky), 0.6f + 0.4f * pulse(t + index, period), MoPropMoon)
        }
    }

    /**
     * One broad band of light that waves, swells and narrows, and runs out in a point at either end
     * of the sky, with a faint curtain standing up from it. The curtain rises and falls slowly: with
     * a row of sharp rays it is a sound wave.
     */
    private fun DrawScope.ribbon(t: Float, picture: Rect, base: Float, size: Float, k: Float, drift: Float, colour: Color) {
        val stretch = picture.width / BOX_WIDTH
        fun edge(x: Float, phase: Float): Float {
            val along = (x - picture.left) / stretch
            return base + size * (9f * sin(along / 40f + drift * TAU * t / 6f + k + phase) + 4f * sin(along / 17f - drift * TAU * t / 12f + phase))
        }
        fun taper(x: Float) = ease(min(x - picture.left, picture.right - x) / (70f * stretch))
        fun curtain(x: Float) = size * taper(x) * (22f + 8f * sin((x - picture.left) / stretch / 24f + k - drift * TAU * t / 9f))
        val xs = List(STEPS + 1) { mix(picture.left, picture.right, it / STEPS.toFloat()) }
        fun band(from: (Float) -> Float, to: (Float) -> Float) = Path().apply {
            moveTo(xs.first(), from(xs.first()))
            xs.forEach { lineTo(it, from(it)) }
            xs.asReversed().forEach { lineTo(it, to(it)) }
            close()
        }
        val lower = { x: Float -> edge(x, 0.9f * taper(x)) + 24f * size * taper(x) }
        for ((share, alpha) in listOf(1f to 0.16f, 0.5f to 0.2f)) {
            drawPath(band({ edge(it, 0f) - share * curtain(it) }, lower), colour.copy(alpha = colour.alpha * alpha))
        }
        drawPath(band({ edge(it, 0f) }, lower), colour.copy(alpha = colour.alpha * 0.85f))
    }

    /** How finely the ribbons are drawn: fewer points and their waves have corners. */
    private const val STEPS = 48

    override val sparkles get() = false
}

internal val frozenActs1: List<MoAct> = listOf(
    FrozenFeatherBetweenHisEyes,
    FrozenCubLicksTheIce,
    FrozenDoNotWakeThePup,
    FrozenPenguinSled,
    FrozenStaringContest,
    FrozenNorthernLights,
)
