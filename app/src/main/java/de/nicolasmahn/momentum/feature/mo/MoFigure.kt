package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFoam
import de.nicolasmahn.momentum.core.ui.theme.MoGear
import de.nicolasmahn.momentum.core.ui.theme.MoGloss
import de.nicolasmahn.momentum.core.ui.theme.MoHusk
import de.nicolasmahn.momentum.core.ui.theme.MoHuskCrack
import de.nicolasmahn.momentum.core.ui.theme.MoIce
import de.nicolasmahn.momentum.core.ui.theme.MoIceDeep
import de.nicolasmahn.momentum.core.ui.theme.MoIceLedge
import de.nicolasmahn.momentum.core.ui.theme.MoIceShine
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoRageBelly
import de.nicolasmahn.momentum.core.ui.theme.MoRageMiddle
import de.nicolasmahn.momentum.core.ui.theme.MoShadow
import de.nicolasmahn.momentum.core.ui.theme.MoSlate
import de.nicolasmahn.momentum.core.ui.theme.MoSlateGloss
import de.nicolasmahn.momentum.core.ui.theme.MoSlateLedge
import de.nicolasmahn.momentum.core.ui.theme.MoSmoke
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.core.ui.theme.MoTear
import de.nicolasmahn.momentum.core.ui.theme.MoTooth
import de.nicolasmahn.momentum.core.ui.theme.MoToothRotten
import de.nicolasmahn.momentum.core.ui.theme.MoToothStained
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.MoNeglect
import de.nicolasmahn.momentum.domain.mo.MoProp
import de.nicolasmahn.momentum.domain.mo.MoSaveAct
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.MoThrivingLook
import de.nicolasmahn.momentum.domain.mo.contentKey
import de.nicolasmahn.momentum.domain.mo.figure
import de.nicolasmahn.momentum.domain.mo.isFrozen
import de.nicolasmahn.momentum.feature.mo.acts.MoScene
import de.nicolasmahn.momentum.feature.mo.acts.bodyKind
import de.nicolasmahn.momentum.feature.mo.acts.moSessionScene
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Everything that decides how Mo looks, apart from time. */
internal data class MoLook(
    val state: MoState,
    val neglect: List<MoNeglectedDrawing> = emptyList(),
    /** Strong arms, glasses and a bright smile come from content, not task identity. */
    val thriving: Set<MoThrivingLook> = emptySet(),
    /** What was logged last today. While he burns, he is busy doing exactly that. */
    val doing: MoSaveAct? = null,
    /** A freeze was spent for him yesterday and nothing has thawed him yet. */
    val frozen: Boolean = false,
    /** Something is overdue today. Only a Mo who still burns has the fire to be angry about it. */
    val angry: Boolean = false,
    /** What he is up to at this time of this day. A passing [doing] moment takes its place. */
    val scene: MoScene? = null,
) {
    val teethNeglect: MoNeglect?
        get() = neglect.filter { it.prop == MoProp.LostTeeth }.maxOfOrNull { it.neglect }

    /** How many teeth have fallen out and lie on the floor. */
    val lostTeeth: Int
        get() = when (teethNeglect) {
            MoNeglect.Severe -> 1
            MoNeglect.Dire -> 2
            else -> 0
        }

    /**
     * The act that plays. An activity takes the place of the day's scene while he burns and nothing
     * weightier is going on; a Mo who is cold, frozen or in a tantrum keeps to his day.
     *
     * Looked up when first asked for and not when the look is made: a timer makes a new look on
     * every recomposition, and the book is searched only for the one that is drawn.
     */
    val playingScene: MoScene? by lazy {
        val activity = doing ?: scene?.act?.saveAct ?: return@lazy scene
        val body = state.bodyKind()
        when {
            // What he does not act out leaves his day as it is.
            !actsOut(activity) -> scene?.takeIf { it.act.saveAct == null }
            scene?.act?.saveAct == activity && body in scene.act.bodies -> scene
            // A timer or the gallery asks for an activity without choosing an act.
            else -> moSessionScene(activity, body)
        }
    }

    private val burning by lazy {
        val scene = playingScene ?: return@lazy null
        val body = state.bodyKind()
        MoTemperCourse { temperOf(body, scene.act.pose(it, scene.variant, body), scene.act.occasion, atHisBest = state == MoState.Blazing) }
    }

    /** How he holds himself [t] seconds into the scene he plays. A burnt-out husk has no pose. */
    fun poseAt(t: Float): MoPose? = when {
        state == MoState.Husk -> null
        else -> playingScene?.run { act.pose(t, variant, state.bodyKind()) } ?: plainPose(this, t)
    }

    /** How his fire burns then. */
    fun temperAt(t: Float): MoTemper = burning?.at(t) ?: poseAt(t)?.let { temperOf(state.bodyKind(), it, atHisBest = state == MoState.Blazing) } ?: MoTempers.Out

    /**
     * Whether he acts [activity] out as he is now. Only a Mo who burns does, and neither in a
     * tantrum nor in the ice, and a sore mouth keeps him from brushing for show. Home asks this
     * before a save takes the place of his day, so a save he will not act out interrupts nothing.
     */
    fun actsOut(activity: MoSaveAct): Boolean =
        state.bodyKind() in MoBodies.Burning && !frozen && !angry && !(activity == MoSaveAct.Brushing && teethNeglect != null)

    /** The stable task order breaks ties; changing to a drawing vocabulary must not move a prop. */
    val props: List<MoNeglectedDrawing>
        get() = neglect
            .filter { it.prop != MoProp.None && it.prop != MoProp.LostTeeth }
            .sortedWith(compareByDescending<MoNeglectedDrawing> { it.neglect }.thenBy { it.order })
            .take(2)

    companion object {
        /**
         * The one place that turns a mood into a look, so every surface shows the same Mo. What he
         * is [doing] is a passing moment the caller decides, not part of his mood.
         *
         * He only shows what is still open today: nothing lies around on a day that asks nothing, or
         * once the task is done. Bad teeth wait until the task is [overdue]. They change his whole
         * face, so they must never show while there is nothing to do about them, as between a
         * morning that is done and an evening that has not come.
         *
         * Anything overdue makes him angry; [angry] is given only to show him otherwise.
         */
        fun of(
            mood: MoMood,
            doing: TrackerRef? = null,
            overdue: Set<TrackerRef> = emptySet(),
            angry: Boolean = overdue.isNotEmpty(),
            scene: MoScene? = null,
        ): MoLook = MoLook(
            state = mood.state,
            neglect = mood.trackerNeglect.entries.mapNotNull { (need, level) ->
                val content = mood.contentKey(need).figure
                val shows = if (content.neglectWaitsUntilOverdue) need in overdue else need in mood.missingTrackersToday || need in mood.freeTrackersToday
                if (shows) {
                    MoNeglectedDrawing(content.prop, level, mood.trackerOrder.indexOf(need).takeIf { it >= 0 } ?: Int.MAX_VALUE)
                } else {
                    null
                }
            },
            thriving = mood.thrivingTrackers.map { mood.contentKey(it).figure.thrivingLook }.filter { it != MoThrivingLook.None }.toSet(),
            doing = doing?.let { mood.contentKey(it).figure.saveAct },
            frozen = mood.isFrozen,
            angry = angry && mood.state >= MoState.Dimming,
            scene = scene,
        )
    }
}

/** Order belongs to the source task; the drawing only knows what lies there and how neglected it is. */
internal data class MoNeglectedDrawing(val prop: MoProp, val neglect: MoNeglect, val order: Int = 0)

/**
 * Draws Mo, the one implementation every surface uses (see docs/mo.md). The in-app Mo calls it each
 * frame with the running [seconds]; the widget calls it once with 0, which is his resting pose.
 *
 * All motion is a function of [seconds] alone, so it never ends, never drifts, and needs no state.
 * [ground] is the colour behind him: the Husk's hollow is a real hole, so it shows that colour.
 *
 * He is drawn in a design space 230 wide with his feet on y = 425, traced from the approved render.
 * The scope is filled by a 320 x 432 box around that, which leaves room for raised arms, sparkles,
 * and the props that lie beside him.
 *
 * [lift] is how far off the floor he is, in pixels: a hop or a leap. It is drawn here and not
 * by moving the canvas, so his shadow and the things beside him stay on the floor.
 *
 * [life] is what the Mo on a screen has besides: a fire that has been burning for a while, and what he feels when he is
 * tapped. Without it he is a picture of himself.
 */
internal fun DrawScope.drawMo(look: MoLook, seconds: Float, ground: Color, lift: Float = 0f, life: MoLife? = null) {
    val unit = min(size.width / BOX_WIDTH, size.height / BOX_HEIGHT)
    val figure = Figure.of(look.state)
    val scale = figure.scale
    val scene = look.playingScene
    // In an act he breathes for himself, by his pose: his bed and the moon do not breathe with him.
    val breath = if (look.frozen || scene != null) 0f else wave(seconds, figure.breathPeriod) * figure.breathDepth
    val shiver = if (look.state == MoState.Cold && !look.frozen) wave(seconds, 0.11f) * 1.6f else 0f
    // Inside the ice nothing moves: he is drawn at rest and only the ice glints.
    val time = if (look.frozen) 0f else seconds
    val alive = life?.takeIf { !look.frozen }
    val pose = look.poseAt(time)?.let { it.copy(shake = it.shake + shiver) }?.let { alive?.felt(it, MoBodies.of(look.state.bodyKind())) ?: it }
    val temper = look.temperAt(time).let { alive?.felt(it) ?: it }
    // What cannot give way is only shaken by a knock.
    val knock = if (pose == null || look.frozen) life?.knock ?: 0f else 0f

    withTransform({
        translate(size.width / 2f, size.height - FLOOR_MARGIN * unit)
        scale(unit, unit, Offset.Zero)
    }) {
        // What lies on the floor stays there when he leaves it.
        val rise = lift / unit / scale
        if (!look.frozen && look.state != MoState.Husk) shadow(figure, pose, rise)
        if (scene?.act?.ownsTheFloor != true) {
            drawProps(look, halfWidth = figure.halfWidth * scale)
            if (!look.frozen) drawLostTeeth(look, besideHisFoot = FOOT_REACH * scale)
        }
        withTransform({
            scale(scale * (1f - breath / 2f), scale * (1f + breath), Offset.Zero)
            translate(-CENTRE, -FEET)
        }) {
            // The smaller he is, the more of his world the picture shows above him.
            val picture = Rect(
                left = CENTRE - BOX_WIDTH / 2f / scale,
                top = FEET - (BOX_HEIGHT - FLOOR_MARGIN) / scale,
                right = CENTRE + BOX_WIDTH / 2f / scale,
                bottom = FEET + FLOOR_MARGIN / scale,
            )
            withTransform({ translate(0f, -rise) }) { life?.run { flamesOff(pose?.palette ?: MoPalettes.Warm) } }
            if (scene != null) belowThePictureTop(picture.top) { with(scene.act) { world(seconds, scene.variant, picture) } }
            // Behind him, for his flames reach as far as they do.
            if (scene != null && look.state == MoState.Blazing && scene.act.sparkles && !look.frozen) blazingSparkles(seconds)
            // A hop or a leap takes him off the floor with whatever he holds. The world he stands
            // in stays where it is: a scale he has jumped off does not come up under his feet.
            withTransform({ translate(knock, -rise) }) {
                when {
                    pose == null -> drawHusk(time, ground, alive?.heat ?: 0f)
                    scene == null -> drawPlain(look, pose, temper, time, alive)
                    else -> drawPosed(MoBodies.of(look.state.bodyKind()), pose, time, temper, look.teethNeglect, lift = rise, life = alive) { rig ->
                        with(scene.act) { held(time, scene.variant, rig) }
                    }
                }
            }
            val ice = if (look.frozen) iceBounds(figure, look) else null
            if (ice != null) withTransform({ translate(knock) }) { drawIceBlock(ice, seconds, life?.glint) }
            if (scene != null) {
                belowThePictureTop(picture.top) {
                    with(scene.act) {
                        if (ice != null) atIce(seconds, scene.variant, ice)
                        foreground(seconds, scene.variant, picture)
                    }
                }
                if (pose != null) withTransform({ translate(0f, -rise) }) { drawInFront(MoBodies.of(look.state.bodyKind()), pose) }
            }
            life?.run { crumbs() }
        }
        // They fell out before he froze, so they lie in front of the block and not in its wall.
        if (look.frozen && scene?.act?.ownsTheFloor != true) drawLostTeeth(look, besideHisFoot = FOOT_REACH * scale)
    }
}

/**
 * Where a point of his design space lands in his box while he stands at rest in [state]: the way
 * from an act's numbers to the picture, for whatever has to find his face or his hands in it.
 */
internal fun boxPoint(state: MoState, point: Offset): Offset {
    val scale = Figure.of(state).scale
    return Offset(BOX_WIDTH / 2f + (point.x - CENTRE) * scale, BOX_HEIGHT - FLOOR_MARGIN + (point.y - FEET) * scale)
}

/** The way back: which point of his design space is seen at [box] of his box. */
internal fun designPoint(state: MoState, box: Offset): Offset {
    val scale = Figure.of(state).scale
    return Offset(CENTRE + (box.x - BOX_WIDTH / 2f) / scale, FEET + (box.y - BOX_HEIGHT + FLOOR_MARGIN) / scale)
}

internal const val BOX_WIDTH = 320f
internal const val BOX_HEIGHT = 432f
internal const val FLOOR_MARGIN = 6f
internal const val CENTRE = 115f
internal const val FEET = 425f
private const val BLAZING_BODY = 343f

/** The share of his canvas above even a blazing flame: room for a hop, or what an act brings along. */
internal const val MoHeadroom = (BOX_HEIGHT - FLOOR_MARGIN - BLAZING_BODY) / BOX_HEIGHT
private const val PROP_SCALE = 1.5f

// With something on either side of him, this leaves room for a fallen tooth beside each foot.
private const val PROP_SCALE_BESIDE_TEETH = 1.2f

/** From his middle to the outside of his foot, in his design space. */
private const val FOOT_REACH = 51f

/** His shadow is this much narrower than he is. */
private const val SHADOW_SHARE = 0.78f

// Off the floor his shadow draws in by up to this share of its width, which it has lost once he
// is this high, in box units.
private const val SHADOW_DRAWS_IN = 0.3f
private const val SHADOW_DRAWN_IN_AT = 48f

// The web on a neglected thing reaches this far from the thing's middle, and nothing lies closer
// to the edge of his box than a hair.
private const val PROP_WEB_REACH = 38f
private const val PROP_EDGE = 3f

/**
 * Far above any picture of him. Whatever hangs into the picture from above it, a thread, a lamp's
 * rod, a curtain, starts here, and is cut off at the top of his picture.
 */
internal const val ABOVE_THE_PICTURE = -400f

/**
 * His shadow, under his middle wherever a [pose] has it. It draws in as he leaves the floor, by a
 * [rise] of his whole picture or a hop of his own, and it is as long as he is once he has fallen over.
 */
private fun DrawScope.shadow(figure: Figure, pose: MoPose?, rise: Float) {
    val middle = pose?.let { it.offset + it.hips }?.x ?: 0f
    val fallen = pose?.let { sin((it.tilt - it.tilt.coerceIn(-FOOTING, FOOTING)) * PI.toFloat() / 180f) } ?: 0f
    val tall = (FEET - figure.top) / 2f
    val halfWidth = figure.halfWidth + (tall - figure.halfWidth) * abs(fallen)
    val height = (rise + (pose?.offTheFloor ?: 0f) - figure.halfWidth * abs(fallen)).coerceAtLeast(0f)
    val drawnIn = 1f - SHADOW_DRAWS_IN * (height * figure.scale / SHADOW_DRAWN_IN_AT).coerceAtMost(1f)
    oval(Offset(middle + tall * fallen, 0f) * figure.scale, halfWidth * figure.scale * SHADOW_SHARE * drawnIn, 7f, MoShadow)
}

/** A thread or rod from a fixed support above the picture to its visible end. */
internal fun DrawScope.threadFromAbove(to: Offset, colour: Color, width: Float, anchorX: Float = to.x) {
    limb(Offset(anchorX, ABOVE_THE_PICTURE), to, colour, width)
}

private inline fun DrawScope.belowThePictureTop(top: Float, draw: DrawScope.() -> Unit) =
    clipRect(left = -FAR, top = top, right = FAR, bottom = FAR, block = draw)

private const val FAR = 10_000f

private fun DrawScope.blazingSparkles(seconds: Float) {
    sparkle(Offset(-20f, 120f), 17f, twinkle(seconds, 0f))
    sparkle(Offset(18f, 84f), 9f, twinkle(seconds, 0.4f))
    sparkle(Offset(232f, 110f), 14f, twinkle(seconds, 0.7f))
    sparkle(Offset(250f, 170f), 8f, twinkle(seconds, 0.2f))
}

/** Body heights relative to Blazing are exact and come from docs/mo.md. */
private enum class Figure(
    val relativeHeight: Float,
    val top: Float,
    val halfWidth: Float,
    val breathPeriod: Float,
    val breathDepth: Float,
) {
    Blazing(1.00f, 82f, 125f, 1.9f, 0.022f),
    Steady(0.85f, 82f, 110f, 3.2f, 0.014f),
    Dimming(0.60f, 150f, 108f, 4.2f, 0.010f),
    Cold(0.50f, 157f, 100f, 5.0f, 0.006f),
    Husk(0.40f, 206f, 90f, 1f, 0f),
    ;

    /** From his design space to his box: each body is drawn as tall as its share of Blazing's. */
    val scale: Float get() = relativeHeight * BLAZING_BODY / (FEET - top)

    companion object {
        fun of(state: MoState): Figure = when (state) {
            MoState.Blazing -> Blazing
            MoState.Steady -> Steady
            MoState.Dimming -> Dimming
            MoState.Cold -> Cold
            MoState.Husk -> Husk
        }
    }
}

// ------------------------------------------------------------------------------------ the states

private val MoLook.burnsAsUsual get() = !angry && state.bodyKind() == MoBodyKind.Tall
private val MoLook.isStrong get() = burnsAsUsual && MoThrivingLook.StrongArms in thriving

/** How he holds himself when nothing chose an act for him. */
private fun plainPose(look: MoLook, t: Float): MoPose =
    when {
        look.angry -> angryPose(t)
        look.state == MoState.Blazing -> blazingPose(t, kicks = look.props.size < 2)
        look.state == MoState.Steady -> moIdle(t)
        look.state == MoState.Dimming -> moIdle(t, energy = 0.6f)
            .copy(brows = MoBrows(MoBrowKind.Worried), mouth = MoMouth.Frown(9f))
            .eyes(MoEye(gaze = Offset(0f, -0.8f)))
        else -> coldPose(t)
    }.let { if (look.isStrong) it.arms(StrongArm) else it }
        .let { if (look.burnsAsUsual && MoThrivingLook.BrightSmile in look.thriving) it.copy(mouth = MoMouth.Hidden) else it }
        .copy(squash = 0f)

/** His looks without an act, for the moments in which nothing chose one. */
private fun DrawScope.drawPlain(look: MoLook, pose: MoPose, temper: MoTemper, t: Float, life: MoLife?) {
    val glasses = MoThrivingLook.Glasses in look.thriving
    val body = MoBodies.of(look.state.bodyKind())
    if (look.state == MoState.Blazing && !look.angry && !look.frozen) blazingSparkles(t)
    drawPosed(body, pose, t, temper, look.teethNeglect, life = life) { rig ->
        if (look.angry) {
            angerMark(rig.temple(), 0.85f + 0.15f * surge(t))
            if (!look.frozen) spittingTongues(t, rig.tip)
        }
        if (look.burnsAsUsual) {
            if (look.isStrong) biceps(rig, pump = 1f + wave(t, 1.4f) * 0.08f)
            if (look.isStrong) sweatband(rig)
            if (glasses) glasses(rig)
            // His glasses reach lower than his eyes do, so his mouth makes room for the rims.
            if (pose.mouth == MoMouth.Hidden && look.teethNeglect == null) withTransform({ translate(0f, if (glasses) 6f else 0f) }) { brightSmile(t) }
        }
    }
    if (look.state == MoState.Cold) {
        if (!look.frozen) smoke(Offset(166f, 150f), phase(t, 3.8f))
        for ((x, r) in ASH_COLD) oval(Offset(x, 422f), r, r * 0.6f, MoSlate)
    }
}

private fun blazingPose(t: Float, kicks: Boolean): MoPose {
    val raise = wave(t, 0.95f)
    return moIdle(t, energy = 1.5f).copy(
        mouth = MoMouth.Grin(0.95f),
        // He kicks a leg up for joy, unless something lies where the foot would land.
        legs = if (kicks) MoLegs(right = MoLeg(lift = 15f + raise * 4f, swing = 34f, roll = 25f)) else MoLegs(),
    ).arms(MoArm(Offset(31f - raise * 7f, -66f), bend = 0.1f))
}

/** The last thing he does with his fire is to hold it. */
private fun coldPose(t: Float): MoPose = MoPose(
    leftEye = MoEye(gaze = Offset(0f, -0.7f), tear = phase(t + 78f, 3.4f)),
    rightEye = MoEye(gaze = Offset(0f, -0.7f), tear = phase(t + 150f, 3.4f)),
    brows = MoBrows(MoBrowKind.Worried),
    mouth = MoMouth.Frown(9f),
    armsInFront = true,
).arms(MoArm(Offset(-62f, 38f), bend = 0.45f))

/** What is left of him. His spark glows up by [heat] when somebody is there. */
private fun DrawScope.drawHusk(seconds: Float, ground: Color, heat: Float) {
    val light = MoLight.of(MoBodyKind.Husk, MoPalettes.Ash)
    light.limb.draw(this) { inset, colour ->
        for (side in floatArrayOf(-1f, 1f)) {
            fun beside(x: Float, y: Float) = Offset(117f + side * x, y)
            curve(beside(73f, 350f), beside(83f, 380f), beside(73f, 400f), colour, 17f - 2f * inset)
        }
    }
    with(light) { fire(MoFlames.here().burn(MoBodyKind.Husk, MoTempers.Out, seconds), turn = 0f, bright = 0f) }
    light.foot.draw(this) { inset, colour -> for (x in floatArrayOf(86f, 146f)) oval(Offset(x, 412f), 20f - inset, 13f - inset, colour) }

    polyline(MoHuskCrack, 3.5f, listOf(Offset(108f, 226f), Offset(116f, 240f), Offset(107f, 251f), Offset(114f, 265f)))
    polyline(MoHuskCrack, 3.5f, listOf(Offset(170f, 300f), Offset(160f, 310f), Offset(166f, 322f)))
    curve(Offset(66f, 312f), Offset(80f, 324f), Offset(94f, 312f), MoHuskCrack, 5f)
    curve(Offset(136f, 312f), Offset(150f, 324f), Offset(164f, 312f), MoHuskCrack, 5f)
    limb(Offset(108f, 336f), Offset(122f, 336f), MoHuskCrack, 4.5f)

    // On a transparent ground, as in a notification icon, painting the ground would paint nothing:
    // there the hollow is cut out of the shell instead.
    drawPath(HOLLOW.toPath(), ground, blendMode = if (ground.alpha == 0f) BlendMode.Clear else BlendMode.SrcOver)
    // The one thing that still moves: the spark that says he can be rekindled.
    val pulse = 0.55f + 0.45f * (0.5f + 0.5f * wave(seconds, 3.1f))
    drawCircle(MoSpark.copy(alpha = min(pulse + heat, 1f)), 3f + pulse + 3.5f * heat, Offset(115f, 390f))
    for ((x, r) in ASH_HUSK) oval(Offset(x, 423f), r, r * 0.55f, MoHusk)
}

// ------------------------------------------------------------------------------------------ anger

/**
 * Something is overdue and he still has the fire to mind. Anger is his fire turned up: he goes red,
 * his flame shoots up and flickers fast, he shakes his fists and grits his teeth. It is a tantrum,
 * not a threat, and it is over the moment the task is done.
 */
private fun angryPose(t: Float): MoPose = MoPose(
    palette = MoPalettes.Rage,
    leftEye = MoEye(gaze = Offset(0.6f, 0.45f), lid = 1f, iris = 0.56f),
    rightEye = MoEye(gaze = Offset(-0.6f, 0.45f), lid = 1f, iris = 0.56f),
    brows = MoBrows(MoBrowKind.Glaring),
    mouth = MoMouth.Gritted,
    sway = wave(t, 0.47f) * 7f + wave(t, 0.19f) * 2.5f,
    flare = 16f + 16f * surge(t),
    shake = wave(t, 0.085f) * 1.8f,
).arms(MoArm(Offset(34f + wave(t, 0.11f) * 3f, -60f), bend = 0.55f))

/** How far his temper is up, from 0 to 1. */
private fun surge(t: Float) = 0.5f + 0.5f * wave(t, 0.62f)

/** Tongues of fire spit off his [tip] and burn away, over and over. */
private fun DrawScope.spittingTongues(t: Float, tip: Offset) {
    for (index in 0..2) {
        val rise = phase(t + index * 0.43f, 1.3f)
        val at = tip + Offset((index - 1) * 46f, 30f - rise * 74f - index % 2 * 12f)
        flameTongue(at, 13f * (1f - rise), MoRageMiddle, MoRageBelly)
    }
}

/**
 * Clenched teeth. They fill his mouth and his lips cut them off, so they sit in it and not on it:
 * a block of teeth with its own corners, laid inside a mouth that has none, reads as painted on.
 */
internal fun DrawScope.grittedTeeth(centre: Offset) {
    val width = 54f
    val height = 24f
    val left = centre.x - width / 2f
    val top = centre.y - height / 2f
    val mouth = Path().apply {
        // Corners pulled down: the opposite of a smile.
        moveTo(left, top + height)
        cubicTo(left - 2f, top + 2f, left + width * 0.2f, top, centre.x, top)
        cubicTo(left + width * 0.8f, top, left + width + 2f, top + 2f, left + width, top + height)
        close()
    }
    // The mouth's own edge is this fill's: the edge of a clip is not smoothed on every phone.
    drawPath(mouth, MoInk)
    val gap = 2.8f
    clipPath(mouth) {
        drawPath(mouth, MoFoam)
        // Where the two rows meet. It sags toward the corners as his upper lip does, so the row
        // turns away from us there and does not end flat against his cheek.
        curve(Offset(left, top + 16f), Offset(centre.x, top + 8f), Offset(left + width, top + 16f), MoInk, gap)
        for (column in -1..1) {
            // Two wide teeth in front and a narrow one either side, as of a row that goes back
            // there. The gaps fan out downward, as the sides of his mouth do.
            val x = centre.x + column * 15f
            limb(Offset(x - column * 2f, top), Offset(x + column * 2f, top + height), MoInk, gap)
        }
        // His lips are the inner half of this line, which keeps them one width all the way round.
        drawPath(mouth, MoInk, style = Stroke(width = 7f))
    }
}

/**
 * The four little arcs that mean "fuming" in every cartoon: a vein on his temple, around [at]. They
 * are in the ink of his face, so they belong to him as his brows do, and they stay wholly on his
 * flame, because on the dark ground that ink is lost. While they are still too small to be told from
 * a ring, they fade.
 */
internal fun DrawScope.angerMark(at: Offset, size: Float) {
    val ink = MoInk.copy(alpha = ease((size - 0.25f) / 0.25f))
    if (ink.alpha == 0f) return
    val reach = 17f * size
    for ((dx, dy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
        val corner = at + Offset(dx * reach * 0.42f, dy * reach * 0.42f)
        curve(
            from = corner + Offset(dx * reach, 0f),
            control = corner + Offset(dx * reach * 0.12f, dy * reach * 0.12f),
            to = corner + Offset(0f, dy * reach),
            colour = ink,
            width = 6.5f * size,
        )
    }
}

// --------------------------------------------------------------------------------------- symptoms

/** How [wide][width] a neglected mouth is on one of his bodies, and how far [below] the place of his mouth it lies. */
internal class MoTeeth(val below: Float, val width: Float) {
    val extent get() = (width * TEETH_HEIGHT / 2f).let { MoExtent(below - it, below + it, width / 2f) }
}

private const val TEETH_HEIGHT = 0.56f

/**
 * Neglect with the teeth motif shows in his mouth: stains first, then rot and a gap, and in the
 * end a few crooked stumps and a smell. The teeth are clipped by the mouth itself, so they grow out
 * of his lips instead of sitting on top of his face.
 */
internal fun DrawScope.teeth(centre: Offset, neglect: MoNeglect, seconds: Float, width: Float = 56f) {
    val height = width * TEETH_HEIGHT
    val left = centre.x - width / 2f
    val top = centre.y - height / 2f
    val mouth = Path().apply {
        // A wince: flat on top, sagging at the corners.
        moveTo(left, top + height * 0.30f)
        cubicTo(left + width * 0.2f, top - height * 0.06f, left + width * 0.8f, top - height * 0.06f, left + width, top + height * 0.30f)
        cubicTo(left + width * 1.02f, top + height * 0.82f, left + width * 0.82f, top + height, centre.x, top + height)
        cubicTo(left + width * 0.18f, top + height, left - width * 0.02f, top + height * 0.82f, left, top + height * 0.30f)
        close()
    }
    drawPath(mouth, MoInk)

    // Upper and lower row, outside in. Null is a tooth that is gone.
    val (upper, lower) = when (neglect) {
        MoNeglect.Mild -> listOf(MoTooth, MoToothStained, MoTooth, MoTooth, MoToothStained) to
            listOf(MoToothStained, MoTooth, MoTooth, MoToothStained, MoTooth)
        MoNeglect.Severe -> listOf(MoToothStained, null, MoToothRotten, MoToothStained, MoToothStained) to
            listOf(MoToothRotten, MoToothStained, null, MoToothStained, MoToothRotten)
        // Two stumps above and one below. A rotten one is as dark as his mouth and would leave it empty.
        MoNeglect.Dire -> listOf(null, MoToothStained, null, MoToothStained, null) to
            listOf(null, null, MoToothStained, null, null)
    }
    val tooth = width / 5f
    clipPath(mouth) {
        upper.forEachIndexed { index, colour ->
            if (colour == null) return@forEachIndexed
            // Rotten teeth and the last stumps stand crooked and short.
            val short = if (colour == MoToothRotten || (neglect == MoNeglect.Dire && index == 1)) 0.72f else 1f
            drawRoundRect(
                colour,
                Offset(left + index * tooth + 1f, top - 4f),
                Size(tooth - 2f, (height * 0.50f + 4f) * short),
                CornerRadius(3.5f),
            )
        }
        lower.forEachIndexed { index, colour ->
            if (colour == null) return@forEachIndexed
            val short = if (colour == MoToothRotten) 0.7f else 1f
            val toothHeight = height * 0.40f * short
            drawRoundRect(
                colour,
                Offset(left + index * tooth + 1f, top + height - toothHeight),
                Size(tooth - 2f, toothHeight + 4f),
                CornerRadius(3.5f),
            )
        }
    }
    if (neglect == MoNeglect.Dire) {
        // The smell drifts off past his cheek. Straight up from his mouth is his eye.
        val reach = width * 0.3f
        for (index in 0..1) {
            // Started a little way in, so his still picture has both.
            val rise = phase(seconds + 0.5f + index * 1.3f, 2.6f)
            val x = centre.x + width * (0.62f + index * 0.2f + rise * 0.5f)
            val y = centre.y + reach - rise * width * 0.18f
            val stink = Path().apply {
                moveTo(x, y)
                cubicTo(x + reach / 3f, y - reach / 3f, x - reach / 3f, y - reach * 2f / 3f, x, y - reach)
            }
            // Leaf green, since the pale green of a stink cloud cannot be seen on his yellow belly.
            drawPath(stink, MoPropGrass.copy(alpha = min(1f, 8f * rise) * (1f - rise * rise)), style = Stroke(width = width / 11f, cap = StrokeCap.Round))
        }
    }
}

/**
 * What he is missing lies beside him, unused and in the colour of things gone cold. Only the two
 * most neglected show, so a bad week never turns him into clutter.
 */
private fun DrawScope.drawProps(look: MoLook, halfWidth: Float) {
    val scale = if (look.props.size > 1 && look.lostTeeth > 0) PROP_SCALE_BESIDE_TEETH else PROP_SCALE
    look.props.forEachIndexed { index, (prop, neglect) ->
        val side = if (index == 0) -1f else 1f
        val webbed = neglect >= MoNeglect.Severe
        // The widget cuts his picture at his box, so a thing lies as far out as it still fits
        // whole, web and all.
        val outer = max(prop.halfWidth, if (webbed) PROP_WEB_REACH else 0f) * scale
        val x = side * min(halfWidth + 40f, BOX_WIDTH / 2f - PROP_EDGE - outer)
        withTransform({
            translate(x, 0f)
            scale(scale, scale, Offset.Zero)
        }) {
            prop(prop)
            // The web hangs on the side away from him, where it cannot catch on his mitten.
            if (webbed) withTransform({ scale(-side, 1f, Offset.Zero) }) { cobweb(PROP_WEB_REACH) }
        }
    }
}

private fun DrawScope.drawLostTeeth(look: MoLook, besideHisFoot: Float) {
    repeat(look.lostTeeth) { index ->
        // With something lying on either side of him, there is room for one tooth beside each foot.
        val x = if (look.props.size < 2) besideHisFoot + 18f + index * 26f else (besideHisFoot + 13f) * if (index == 0) 1f else -1f
        withTransform({ rotate(-32f + index * 66f, Offset(x, -8f)) }) { lostTooth(Offset(x, -8f)) }
    }
}

/** A tooth that fell out. Its two roots are what make it one: without them it is a die or a lump of sugar. */
private fun DrawScope.lostTooth(centre: Offset) {
    val tooth = Path().apply {
        moveTo(centre.x - 9f, centre.y - 5f)
        cubicTo(centre.x - 9f, centre.y - 12f, centre.x - 3f, centre.y - 11f, centre.x, centre.y - 9f)
        cubicTo(centre.x + 3f, centre.y - 11f, centre.x + 9f, centre.y - 12f, centre.x + 9f, centre.y - 5f)
        cubicTo(centre.x + 9f, centre.y + 2f, centre.x + 7f, centre.y + 11f, centre.x + 4.5f, centre.y + 11f)
        cubicTo(centre.x + 2f, centre.y + 11f, centre.x + 3f, centre.y + 3f, centre.x, centre.y + 3f)
        cubicTo(centre.x - 3f, centre.y + 3f, centre.x - 2f, centre.y + 11f, centre.x - 4.5f, centre.y + 11f)
        cubicTo(centre.x - 7f, centre.y + 11f, centre.x - 9f, centre.y + 2f, centre.x - 9f, centre.y - 5f)
        close()
    }
    drawPath(tooth, MoTooth)
    clipPath(tooth) { oval(centre + Offset(4f, -8f), 4f, 3f, MoToothStained) }
}

/** How far a prop reaches to either side of its middle, in its own units. */
private val MoProp.halfWidth: Float
    get() = when (this) {
        MoProp.Weights -> 32f
        // The bottle lies on its side, and the bowl's rim ends in a round cap past the bowl itself.
        MoProp.PillBottle, MoProp.EmptyBowl -> 27f
        else -> 25f
    }

/** Props are drawn around x = 0 with the floor at y = 0, about 50 wide. */
private fun DrawScope.prop(prop: MoProp) {
    when (prop) {
        MoProp.Book -> {
            drawRoundRect(MoSlateLedge, Offset(-24f, -16f), Size(48f, 16f), CornerRadius(3f))
            drawRoundRect(MoSlateGloss, Offset(-20f, -13f), Size(42f, 10f), CornerRadius(2f))
            drawRoundRect(MoSlate, Offset(-24f, -19f), Size(48f, 6f), CornerRadius(3f))
        }
        MoProp.Weights -> {
            limb(Offset(-16f, -12f), Offset(16f, -12f), MoSlateGloss, 5f)
            for (x in floatArrayOf(-20f, 20f)) {
                drawRoundRect(MoSlateLedge, Offset(x - 5f, -24f), Size(10f, 24f), CornerRadius(3.5f))
            }
            for (x in floatArrayOf(-28f, 28f)) {
                drawRoundRect(MoSlate, Offset(x - 4f, -20f), Size(8f, 16f), CornerRadius(3f))
            }
        }
        MoProp.PillBottle -> withTransform({ rotate(-78f, Offset(0f, -10f)) }) {
            drawRoundRect(MoSlate, Offset(-10f, -26f), Size(20f, 30f), CornerRadius(5f))
            drawRoundRect(MoSlateGloss, Offset(-10f, -16f), Size(20f, 9f), CornerRadius(1f))
            drawRoundRect(MoSlateLedge, Offset(-12f, -33f), Size(24f, 9f), CornerRadius(3f))
        }
        MoProp.EmptyBowl -> {
            val bowl = Path().apply {
                moveTo(-24f, -16f)
                cubicTo(-22f, 4f, 22f, 4f, 24f, -16f)
                close()
            }
            drawPath(bowl, MoSlate)
            limb(Offset(-25f, -16f), Offset(25f, -16f), MoSlateGloss, 4f)
        }
        MoProp.Scale -> {
            // Seen a little from above, as his real one is in the acts: from the side it is only a slab.
            drawRoundRect(MoSlateLedge, Offset(-25f, -9f), Size(50f, 9f), CornerRadius(4f))
            shape(MoSlate, -22f to -8f, -18f to -21f, 18f to -21f, 22f to -8f)
            oval(Offset(0f, -12f), 10f, 5f, MoSlateGloss)
            limb(Offset(0f, -9.5f), Offset(-4f, -14f), MoSlateLedge, 1.8f)
        }
        MoProp.None, MoProp.LostTeeth -> Unit
    }
}

/**
 * A small web fanning out from the top corner of whatever has been left lying, as far as [reach]
 * to the left of the thing's middle.
 */
internal fun DrawScope.cobweb(reach: Float = 46f) {
    val anchor = Offset(-22f, -17f)
    val web = MoSlateGloss
    val wide = (reach + anchor.x) / 24f
    val tips = listOf(Offset(-24f, 3f), Offset(-20f, -15f), Offset(-6f, -25f), Offset(12f, -23f)).map { anchor + Offset(if (it.x < 0f) it.x * wide else it.x, it.y) }
    tips.forEach { limb(anchor, it, web, 1.8f) }
    for (reach in floatArrayOf(0.5f, 0.85f)) {
        tips.zipWithNext { from, to ->
            val a = anchor + (from - anchor) * reach
            val b = anchor + (to - anchor) * reach
            curve(a, anchor + ((a + b) / 2f - anchor) * 0.86f, b, web, 1.8f)
        }
    }
}

// ------------------------------------------------------------------------------ what he is up to

private val StrongArm = MoArm(Offset(40f, -80f), bend = 0.72f)

private fun DrawScope.biceps(rig: MoRig, pump: Float) {
    val light = MoLight.of(rig.body.kind, rig.palette)
    for (side in floatArrayOf(-1f, 1f)) {
        val bicep = Offset(CENTRE + side * 121f, 303f)
        light.limb.draw(this) { inset, colour -> drawCircle(colour, 23f * pump - inset, bicep) }
        curve(bicep + Offset(-side * 12f, -11f), bicep + Offset(0f, -19f), bicep + Offset(side * 11f, -12f), MoGloss.copy(alpha = 0.85f), 4.5f)
    }
}

private fun DrawScope.sweatband(rig: MoRig) {
    clipPath(rig.skin) {
        drawRect(MoGear, Offset(0f, 222f), Size(230f, 17f))
        drawRect(MoFoam, Offset(0f, 228.5f), Size(230f, 4f))
    }
}

private fun DrawScope.glasses(rig: MoRig) {
    for (eye in listOf(rig.leftEye, rig.rightEye)) drawCircle(MoInk, 31f, eye, style = Stroke(width = 6f))
    val middle = (rig.leftEye + rig.rightEye) / 2f
    curve(middle + Offset(-11f, -4f), middle + Offset(0f, -12f), middle + Offset(11f, -4f), MoInk, 6f)
}

/** A thriving teeth motif: a wide smile full of white teeth, with a glint that comes and goes. */
private fun DrawScope.brightSmile(seconds: Float) {
    val smile = Path().apply {
        moveTo(88f, 316f)
        cubicTo(104f, 313f, 122f, 313f, 138f, 316f)
        cubicTo(136f, 340f, 126f, 348f, 113f, 348f)
        cubicTo(100f, 348f, 90f, 340f, 88f, 316f)
        close()
    }
    toothyMouth(smile, teethDownTo = 327f, MoInk)
    // The glint sits at the end of his teeth, below his eye: a mouth this wide ends right under it.
    sparkle(Offset(142f, 325f), 10f, 0.45f + 0.55f * max(wave(seconds, 2.4f), 0f), MoFoam)
}

private fun iceBounds(figure: Figure, look: MoLook): Rect {
    val bodyHalf = figure.halfWidth * 0.98f
    val resting = if (look.state >= MoState.Dimming) max(bodyHalf, RESTING_MITTENS) else bodyHalf
    val half = when {
        look.playingScene != null || look.state < MoState.Dimming -> resting
        look.angry -> 148f
        look.state >= MoState.Steady && MoThrivingLook.StrongArms in look.thriving -> 157f
        look.state == MoState.Blazing -> 138f
        else -> resting
    }
    return Rect(CENTRE - half, figure.top - 34f, CENTRE + half, FEET + 6f)
}

/** He sits in a block of ice and only the ice moves: a glint that slides across it now and then, and one more once it is [knocked] on. */
private fun DrawScope.drawIceBlock(ice: Rect, seconds: Float, knocked: Float?) {
    val top = ice.top
    val block = Path().apply {
        addRoundRect(RoundRect(ice, CornerRadius(34f)))
    }
    drawPath(block, MoIceLedge.copy(alpha = 0.34f))
    clipPath(block) {
        withTransform({ translate(0f, -14f) }) { drawPath(block, MoIce.copy(alpha = 0.30f)) }
        // The bands slant, so they reach sideways past their own width: they start and end that
        // much further out, or the glint would appear inside the ice and vanish inside it. A third
        // of the way across at rest, so the still picture has its glint.
        val reach = sin(GLINT_SLANT * PI.toFloat() / 180f) * (FEET - top + 80f) / 2f
        val glint = knocked ?: phase(seconds + 1.2f, 3.6f)
        val x = ice.left - GLINT_WIDTH - reach + glint * (ice.width + GLINT_WIDTH + reach * 2f)
        withTransform({ rotate(GLINT_SLANT, Offset(x, (top + FEET) / 2f)) }) {
            drawRect(MoIceShine.copy(alpha = 0.29f), Offset(x, top - 40f), Size(26f, FEET - top + 80f))
            drawRect(MoIceShine.copy(alpha = 0.22f), Offset(x + 38f, top - 40f), Size(GLINT_WIDTH - 38f, FEET - top + 80f))
        }
    }
    limb(Offset(ice.left + 22f, top + 62f), Offset(ice.left + 22f, top + 26f), MoIceShine, 8f)
    limb(Offset(ice.left + 22f, top + 26f), Offset(ice.left + 56f, top + 26f), MoIceShine, 8f)
    limb(Offset(ice.right - 22f, FEET - 48f), Offset(ice.right - 22f, FEET - 20f), MoIceDeep, 7f)
    limb(Offset(ice.right - 22f, FEET - 20f), Offset(ice.right - 50f, FEET - 20f), MoIceDeep, 7f)
}

// Half the width of a burning body with its arms down, mittens included, and a little ice round them.
private const val RESTING_MITTENS = 113f
private const val GLINT_SLANT = 18f
private const val GLINT_WIDTH = 47f


// ------------------------------------------------------------------------------------------ parts

internal fun DrawScope.body(outline: Path, fill: Color, ledge: Color, lift: Float) {
    drawPath(outline, ledge)
    clipPath(outline) {
        withTransform({ translate(0f, -lift) }) { drawPath(outline, fill) }
    }
}

internal fun DrawScope.sparkle(centre: Offset, radius: Float, size: Float, colour: Color = MoSpark) {
    val r = radius * size
    val star = Path().apply {
        var from = Offset(centre.x, centre.y - r)
        moveTo(from.x, from.y)
        for ((dx, dy) in listOf(1f to 0f, 0f to 1f, -1f to 0f, 0f to -1f)) {
            val to = Offset(centre.x + dx * r, centre.y + dy * r)
            quadTo(this, from, centre, to)
            from = to
        }
        close()
    }
    drawPath(star, colour)
}

/** A tear at [top]. It leans away from his nose: [side] is -1 under his left eye and 1 under his right. */
internal fun DrawScope.tear(top: Offset, fall: Float, side: Float = 1f) {
    val drop = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-5f, 8f, -6f, 16f, -1f, 20f)
        cubicTo(6f, 25f, 12f, 20f, 11f, 13f)
        cubicTo(10f, 7f, 5f, 3f, 0f, 0f)
        close()
    }
    // A tear wells up, rolls down a little, dwindles and is gone, over and over. It keeps its
    // colour until the last: half see-through it is olive on his belly and tan on his flame, a
    // smudge on his cheek and no longer water.
    val gone = ease((fall - 0.8f) / 0.2f)
    val size = ease(fall / 0.12f) * (1f - 0.55f * ease((fall - 0.5f) / 0.5f))
    withTransform({
        translate(top.x, top.y + fall * 14f)
        scale(side * size, size, Offset.Zero)
    }) {
        drawPath(drop, MoTear.copy(alpha = 1f - gone))
    }
}

internal fun DrawScope.smoke(base: Offset, rise: Float, strength: Float = 1f) {
    val wisp = Path().apply {
        moveTo(base.x, base.y)
        cubicTo(base.x - 12f, base.y - 14f, base.x + 12f, base.y - 28f, base.x, base.y - 42f)
        cubicTo(base.x - 8f, base.y - 50f, base.x + 4f, base.y - 54f, base.x, base.y - 58f)
    }
    val drift = (rise + 0.25f).mod(1f)
    withTransform({ translate(0f, -drift * 16f) }) {
        drawPath(
            wisp,
            MoSmoke.copy(alpha = 0.8f * strength * pulse(drift, 1f)),
            style = Stroke(width = 6f, cap = StrokeCap.Round),
        )
    }
}

internal fun DrawScope.limb(from: Offset, to: Offset, colour: Color, width: Float) =
    drawLine(colour, from, to, strokeWidth = width, cap = StrokeCap.Round)

internal fun DrawScope.oval(centre: Offset, rx: Float, ry: Float, colour: Color) =
    drawOval(colour, Offset(centre.x - rx, centre.y - ry), Size(rx * 2f, ry * 2f))

internal fun DrawScope.polyline(colour: Color, width: Float, points: List<Offset>) {
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    drawPath(path, colour, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A quadratic stroke; [warp] lets a mark ride along with the part of the flame it sits on. */
internal fun DrawScope.curve(
    from: Offset,
    control: Offset,
    to: Offset,
    colour: Color,
    width: Float,
    warp: (Offset) -> Offset = { it },
) {
    val path = Path().apply {
        val start = warp(from)
        moveTo(start.x, start.y)
        quadTo(this, start, warp(control), warp(to))
    }
    drawPath(path, colour, style = Stroke(width = width, cap = StrokeCap.Round))
}

/** A quadratic segment as a cubic, which every Compose version draws the same way. */
internal fun quadTo(path: Path, from: Offset, control: Offset, to: Offset) {
    path.cubicTo(
        from.x + (control.x - from.x) * 2f / 3f, from.y + (control.y - from.y) * 2f / 3f,
        to.x + (control.x - to.x) * 2f / 3f, to.y + (control.y - to.y) * 2f / 3f,
        to.x, to.y,
    )
}

// ----------------------------------------------------------------------------------------- motion

/** A sine between -1 and 1 that is 0 at rest, so the still pose is simply [seconds] = 0. */
internal fun wave(seconds: Float, period: Float): Float = sin(seconds / period * 2f * PI.toFloat())

internal fun phase(seconds: Float, period: Float): Float = (seconds / period).mod(1f)

internal fun twinkle(seconds: Float, offset: Float): Float = 0.75f + 0.25f * wave(seconds + offset * 1.9f, 1.9f)

/** Open most of the time and shut for a moment every few seconds, sooner or later than one would think, and now and then twice. */
internal fun blink(seconds: Float, seed: Int = 0): Float {
    val number = floor(seconds / BLINK_EVERY).toInt()
    val since = seconds - BLINK_EVERY * (number + 0.55f + 0.3f * chance(seed, 30, number))
    fun shut(at: Float) = (abs(at - 0.08f) / 0.08f).coerceAtMost(1f)
    return if (chance(seed, 31, number) > 0.6f) min(shut(since), shut(since - 0.27f)) else shut(since)
}

private const val BLINK_EVERY = 3.9f

// ----------------------------------------------------------------------------------------- shapes

/** A closed outline of cubic segments: a start point, then control, control, end for each segment. */
internal class Outline(private vararg val numbers: Float) {
    fun toPath(): Path = Path().apply {
        val points = List(numbers.size / 2) { Offset(numbers[it * 2], numbers[it * 2 + 1]) }
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size step 3) {
            cubicTo(points[i].x, points[i].y, points[i + 1].x, points[i + 1].y, points[i + 2].x, points[i + 2].y)
        }
        close()
    }
}

internal val HOLLOW = Outline(
    115f, 352f,
    126f, 364f, 134f, 374f, 132f, 386f,
    130f, 396f, 122f, 400f, 115f, 400f,
    106f, 400f, 98f, 394f, 98f, 384f,
    98f, 378f, 101f, 373f, 105f, 369f,
    107f, 374f, 110f, 374f, 111f, 370f,
    112f, 364f, 113f, 358f, 115f, 352f,
)

internal val ASH_COLD = listOf(30f to 6f, 48f to 3.5f, 196f to 5f, 212f to 3f)
internal val ASH_HUSK = listOf(22f to 7f, 40f to 4f, 56f to 2.5f, 180f to 3f, 200f to 6f, 216f to 3.5f)
