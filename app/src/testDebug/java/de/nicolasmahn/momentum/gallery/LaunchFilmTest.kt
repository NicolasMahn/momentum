package de.nicolasmahn.momentum.gallery

import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkBackground
import de.nicolasmahn.momentum.core.ui.theme.MomentumHues
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.core.ui.viewColors
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.acts.LeapInto
import de.nicolasmahn.momentum.feature.mo.acts.MoAct
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import de.nicolasmahn.momentum.feature.mo.acts.MoScene
import de.nicolasmahn.momentum.feature.mo.acts.MoVariant
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drawFireBurst
import de.nicolasmahn.momentum.feature.mo.drawMo
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.smoke
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Mo's part in the launch video, drawn by the app's own code as transparent pictures that
 * `scripts/launch_film.py` puts together. It is a tool, not a check: it only runs for that script.
 *
 * The week follows the app's own rule for one daily task: a missed day costs two of his ten heat,
 * so he still blazes after the first and is cold after the fourth.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1200dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LaunchFilmTest {
    private val out = System.getProperty("mo.acts.out")?.let { File(it) }
    private val scale = System.getProperty("mo.acts.step", "3").toFloat()
    private val every = System.getProperty("mo.acts.font", "1").toInt()

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mo() {
        assumeTrue(out != null)
        for (wide in listOf(false, true)) {
            for (clip in clips(wide)) {
                val dir = File(out, "${if (wide) "wide" else "upright"}/${clip.name}").apply { mkdirs() }
                for (frame in 0 until (clip.seconds * FPS).toInt() step every) {
                    val t = frame / FPS
                    shot(File(dir, "%04d.png".format(frame))) { box ->
                        clip.behind(this, t)
                        CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, box) { drawMo(clip.look, clip.from + t, MomentumDarkBackground) }
                    }
                }
            }
        }
    }

    /** He wakes on his stair, for `scripts/launch_story.py`. */
    @Test
    fun waking() {
        assumeTrue(out != null)
        val dir = File(out, "waking").apply { mkdirs() }
        val look = MoLook(MoState.Blazing, scene = MoScene(Waking, MoVariant.Plain))
        for (frame in 0 until (12 * FPS).toInt() step every) {
            shot(File(dir, "%04d.png".format(frame))) { box ->
                CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, box) { drawMo(look, frame / FPS, MomentumDarkBackground) }
            }
        }
    }

    private class Clip(val name: String, val seconds: Float, val look: MoLook, val from: Float = 0f, val behind: DrawScope.(Float) -> Unit = {})

    private fun clips(wide: Boolean): List<Clip> {
        fun acted(state: MoState, act: MoAct, variant: MoVariant = MoVariant.Plain) = MoLook(state, scene = MoScene(act, variant))
        val shoulder = MoActBook.first { it.id == "angry_cold_shoulder" }
        // He turns his back on the empty days, which lie to his right in the wide picture.
        val away = (0..99).map(::MoVariant).first { !it.chance(50, salt = 1) && !it.chance(35, salt = 3) && it.between(4.5f, 6f, salt = 2) < 4.8f }
        return listOf(
            Clip("blazing", 4.3f, acted(MoState.Blazing, Kept(wide))),
            // The last second runs up to the first moment of the film, so it loops without a jump.
            Clip("again", 1.1f, acted(MoState.Blazing, Kept(wide)), from = -0.8f),
            Clip("steady", 2.2f, acted(MoState.Steady, Judging(wide))),
            Clip("dimming", 2.8f, acted(MoState.Dimming, shoulder, away), from = 0.30f * 4.65f),
            Clip("cold", 3.9f, acted(MoState.Cold, Freezing(wide))),
            Clip("flare", 3.8f, acted(MoState.Blazing, LeapInto(Victorious))) { t ->
                val burst = (t - 0.36f) / 1.5f
                if (burst in 0f..1f) CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, Size(BOX_W * scale, BOX_H * scale)) { drawFireBurst(burst) }
            },
        )
    }

    private fun shot(file: File, draw: DrawScope.(Size) -> Unit) {
        val picture = ImageBitmap(((BOX_W + 2 * SIDE) * scale).toInt(), ((BOX_H + TOP + BOTTOM) * scale).toInt())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
            translate(SIDE * scale, TOP * scale) { draw(Size(BOX_W * scale, BOX_H * scale)) }
        }
        file.outputStream().use { picture.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The app's own checklist row, pressed and ticked. */
    @Test
    fun row() {
        assumeTrue(out != null)
        compose.mainClock.autoAdvance = false
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            var checked by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalDensity provides Density(4f)) {
                WorkoutTrackerTheme {
                    ViewTheme(MomentumHues.Teal.viewColors()) {
                        Box(Modifier.size(240.dp, 90.dp).testTag("row"), contentAlignment = Alignment.CenterStart) {
                            MomentumCheckboxRow(checked = checked, onCheckedChange = { checked = it }, modifier = Modifier.padding(start = 16.dp)) {
                                Text("Read one page", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
        val dir = File(out, "row").apply { mkdirs() }
        for (frame in 0 until 30) {
            if (frame == 3) compose.onNodeWithTag("row").performTouchInput { down(Offset(180f, 180f)) }
            if (frame == 7) compose.onNodeWithTag("row").performTouchInput { up() }
            compose.mainClock.advanceTimeBy(if (frame % 3 == 0) 32 else 33)
            val bounds = compose.onNodeWithTag("row").fetchSemanticsNode().boundsInRoot
            val bitmap = Bitmap.createBitmap(960, 360, Bitmap.Config.ARGB_8888)
            compose.runOnIdle {
                val canvas = android.graphics.Canvas(bitmap)
                canvas.translate(-bounds.left, -bounds.top)
                view.draw(canvas)
            }
            File(dir, "%04d.png".format(frame)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private companion object {
        const val FPS = 30f
        const val BOX_W = 320f
        const val BOX_H = 432f
        
        // Room for the fire he bursts into, which flies far past his box.
        const val SIDE = 160f
        const val TOP = 110f
        const val BOTTOM = 90f
    }
}

/** Where the week lies from him: under him in an upright picture, to his right in a wide one. */
private fun toTheWeek(wide: Boolean) = if (wide) Offset(0.95f, 0.1f) else Offset(0f, 0.95f)

/** Monday is kept and he throws his arms up. Tuesday is not, and his smile goes while he looks at it, and then at you. */
private class Kept(private val wide: Boolean) : MoAct("launch_kept", MoOccasion.Happy) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val falls = ease((t - 2.55f) / 0.4f)
        val looks = track(t, 2.3f to 0f, 2.5f to 1f, 3.2f to 1f, 3.36f to 0f)
        val stares = ease((t - 3.2f) / 0.16f)
        val raise = wave(t, 0.95f)
        val up = MoArm(Offset(31f - raise * 7f, -66f), bend = 0.1f)
        val open = 0.95f * (1f - falls)
        return moIdle(t, energy = 1.5f).copy(
            mouth = if (open > 0.3f) MoMouth.Grin(open) else MoMouth.Flat(13f),
            brows = if (stares > 0.3f) MoBrows(MoBrowKind.Raised, lift = -4f, skew = 9f * stares) else MoBrows(),
            facing = if (wide) 24f * looks else 0f,
            nod = if (wide) 0f else 12f * looks,
            legs = MoLegs(right = MoLeg(lift = (15f + raise * 4f) * (1f - falls), swing = 34f * (1f - falls), roll = 25f * (1f - falls))),
            blinks = false,
        ).arms(mix(up, MoArm.Down, falls)).eyes(MoEye(gaze = toTheWeek(wide) * looks, lidDrop = 0.3f * stares))
    }
}

/** Hands on his hips, one brow up, a tapping foot. He looks at the empty day once more, and back at you. */
private class Judging(private val wide: Boolean) : MoAct("launch_judging", MoOccasion.Angry) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val looks = track(t, 0.35f to 0f, 0.5f to 1f, 0.85f to 1f, 1f to 0f)
        val tap = maxOf(0f, wave(t, 0.36f))
        return moIdle(t, energy = 0.8f).copy(
            mouth = MoMouth.Flat(15f),
            brows = MoBrows(MoBrowKind.Raised, lift = -5f, skew = 12f),
            facing = if (wide) 20f * looks else 0f,
            nod = if (wide) 0f else 10f * looks,
            legs = MoLegs(right = MoLeg(swing = 10f, roll = 24f * tap)),
            tilt = -3f,
            blinks = false,
        ).arms(MoArm.Hip).eyes(MoEye(gaze = toTheWeek(wide) * looks, lidDrop = 0.36f))
    }
}

/** Grey, holding what is left of his fire. Then a task turns up, and he dares to look at it. */
private class Freezing(private val wide: Boolean) : MoAct("launch_freezing", MoOccasion.Cold, setOf(MoBodyKind.Droplet)) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val looks = track(t, 2.3f to 0f, 2.55f to 1f)
        val ticked = ease((t - TICKED) / 0.1f)
        val week = toTheWeek(wide)
        return moIdle(t, energy = 0f).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 7f * ticked),
            mouth = if (ticked > 0.5f) MoMouth.Oh(7f) else MoMouth.Frown(),
            armsInFront = true,
            facing = if (wide) 22f * looks else 0f,
            nod = if (wide) 0f else 8f * looks,
            squash = 0.05f * ticked - 0.02f * (1f - looks),
            shake = if (t < TICKED) wave(t, 0.11f) * 1.6f else 0f,
            blinks = t < 2f,
        ).arms(MoArm(Offset(-62f, 38f), bend = 0.45f)).let {
            val gaze = mix(Offset(0f, -0.7f), week * 0.8f, looks)
            val eye = MoEye(gaze = gaze, iris = mix(0.76f, 0.6f, ticked), scale = 1f + 0.08f * ticked)
            it.copy(leftEye = eye.copy(tear = tear(t, 0.9f)), rightEye = eye.copy(tear = tear(t, 1.5f)))
        }
    }

    private fun tear(t: Float, starts: Float) = ((t - starts) / 2.2f).takeIf { it in 0f..1f }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        smoke(rig.tip + Offset(28f, 8f), cycle(t, 3f), strength = 1f - ease((t - TICKED) / 0.2f))
    }

    private companion object {
        const val TICKED = 3.3f
    }
}

/** Asleep in his own light, he opens his eyes, looks up the stairs behind him, then at you, and waves you along. */
private object Waking : MoAct("launch_waking", MoOccasion.Happy) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val open = track(t, 1.5f to 0f, 1.66f to 0.45f, 1.8f to 0.15f, 2.05f to 1f)
        val upstairs = track(t, 2.35f to 0f, 2.6f to 1f, 3.35f to 1f, 3.6f to 0f)
        val beckons = track(t, 6.7f to 0f, 6.95f to 1f, 9.2f to 1f, 9.5f to 0f)
        val glad = ease((t - 3.6f) / 0.25f)
        // His hand goes out to the side and scoops in over his shoulder, towards the stairs.
        val scoop = 0.5f - 0.5f * wave(t - 6.95f + 0.1875f, 0.75f)
        val hand = MoArm(mix(Offset(58f, -12f), Offset(22f, -66f), scoop), bend = 0.3f)
        val eye = if (open <= 0.02f) MoEye(MoEyeShape.Shut) else MoEye(open = open, gaze = Offset(0.55f, -0.85f) * upstairs)
        return moIdle(t, energy = 0.5f + 0.8f * glad).copy(
            mouth = if (glad > 0.35f) MoMouth.Grin(0.9f * glad) else MoMouth.Smile(width = 14f, depth = 9f),
            brows = if (upstairs > 0.4f) MoBrows(MoBrowKind.Raised, lift = 3f * upstairs) else MoBrows(),
            facing = 24f * upstairs,
            nod = -10f * upstairs,
            tilt = 5f * beckons * (0.5f + 0.5f * scoop),
            blinks = t > 3.8f,
        ).arms(MoArm.Down).copy(rightArm = mix(MoArm.Down, hand, beckons)).eyes(eye)
    }
}

/** Back on his feet he throws his arms up, and then remembers who left him out in the cold. */
private object Victorious : MoAct("launch_victorious", MoOccasion.Proud) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val remembers = track(t, 0.4f to 0f, 0.65f to 1f, 1.62f to 1f, 1.86f to 0f)
        val raise = wave(t, 0.95f)
        val open = 1f - remembers
        return moIdle(t, energy = 1.4f).copy(
            mouth = if (open > 0.35f) MoMouth.Grin(open) else MoMouth.Smirk,
            brows = if (remembers > 0.4f) MoBrows(MoBrowKind.Raised, lift = -4f, skew = 12f * remembers) else MoBrows(),
            facing = -16f * remembers,
            blinks = false,
        ).arms(mix(MoArm(Offset(31f - raise * 7f, -66f), bend = 0.1f), MoArm.Hip, remembers))
            .eyes(MoEye(gaze = Offset(0.55f, 0f) * remembers, lidDrop = 0.36f * remembers))
    }
}
