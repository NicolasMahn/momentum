package de.nicolasmahn.momentum.gallery

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkBackground
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Mo's part in the website's front page, drawn by the app's own code as transparent pictures that
 * `scripts/website_film.py` puts together. It is a tool, not a check: it only runs for that script.
 *
 * It follows the app's own idea of one daily task: with every empty day he has less of his fire.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WebsiteFilmTest {
    private val out = System.getProperty("mo.acts.out")?.let { File(it) }

    @Test
    fun film() {
        assumeTrue(out != null)
        for (clip in clips()) {
            val dir = File(out, clip.name).apply { mkdirs() }
            for (frame in 0 until (clip.seconds * FPS).toInt()) {
                val t = frame / FPS
                shot(File(dir, "%04d.png".format(frame))) { box ->
                    clip.behind(this, t)
                    CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, box) { drawMo(clip.look, clip.from + t, MomentumDarkBackground) }
                }
            }
        }
    }

    private class Clip(val name: String, val seconds: Float, val look: MoLook, val from: Float = 0f, val behind: DrawScope.(Float) -> Unit = {})

    private fun clips(): List<Clip> {
        fun acted(state: MoState, act: MoAct, variant: MoVariant = MoVariant.Plain) = MoLook(state, scene = MoScene(act, variant))
        val shoulder = MoActBook.first { it.id == "angry_cold_shoulder" }
        val away = (0..99).map(::MoVariant).first { !it.chance(50, salt = 1) && !it.chance(35, salt = 3) && it.between(4.5f, 6f, salt = 2) < 4.8f }
        // A mood is a loop. It is drawn from a moment before it begins, which its end runs into.
        fun mood(name: String, period: Float, look: MoLook) = Clip(name, LEAD + period, look, from = -LEAD)
        return listOf(
            mood("content", Content.PERIOD, acted(MoState.Blazing, Content)),
            mood("judging", Judging.PERIOD, acted(MoState.Steady, Judging)),
            mood("sulking", SULKS, acted(MoState.Dimming, shoulder, away)),
            mood("waiting", Waiting.PERIOD, acted(MoState.Cold, Waiting)),
            mood("company", Company.PERIOD, acted(MoState.Blazing, Company)),
            Clip("ticked", 0.6f, acted(MoState.Cold, Surprised)),
            Clip("flare", 3.8f, acted(MoState.Blazing, LeapInto(Victorious))) { t ->
                val burst = (t - 0.36f) / 1.5f
                if (burst in 0f..1f) CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, Size(BOX_W * SCALE, BOX_H * SCALE)) { drawFireBurst(burst) }
            },
        )
    }

    private fun shot(file: File, draw: DrawScope.(Size) -> Unit) {
        val picture = ImageBitmap(((BOX_W + 2 * SIDE) * SCALE).toInt(), ((BOX_H + TOP + BOTTOM) * SCALE).toInt())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
            translate(SIDE * SCALE, TOP * SCALE) { draw(Size(BOX_W * SCALE, BOX_H * SCALE)) }
        }
        file.outputStream().use { picture.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val FPS = 30f
        const val SCALE = 2.2f
        const val BOX_W = 320f
        const val BOX_H = 432f
        const val SIDE = 80f
        const val TOP = 110f
        const val BOTTOM = 20f
        const val LEAD = 0.5f

        /** How long [away] takes to come round, from the act itself. */
        const val SULKS = 4.65f
    }
}

/** Where the day lies from him: under his feet. */
private val ToTheDay = Offset(0f, 0.95f)

/** The day is kept. He throws his arms up at you, has a look at the day, and is simply glad for a while. */
private object Content : MoAct("website_content", MoOccasion.Happy) {
    const val PERIOD = 5.7f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val at = t.mod(PERIOD)
        val calms = track(at, 1f to 0f, 1.35f to 1f, 5.2f to 1f, 5.6f to 0f)
        val looks = track(at, 1.7f to 0f, 1.9f to 1f, 2.7f to 1f, 2.95f to 0f)
        val raise = wave(t, 0.95f)
        val open = 0.95f * (1f - calms)
        return moIdle(t, energy = 1.5f - 0.5f * calms).copy(
            mouth = if (open > 0.3f) MoMouth.Grin(open) else MoMouth.Smile(),
            nod = 12f * looks,
            legs = MoLegs(right = MoLeg(lift = (15f + raise * 4f) * (1f - calms), swing = 34f * (1f - calms), roll = 25f * (1f - calms))),
            blinks = false,
        ).arms(mix(MoArm(Offset(31f - raise * 7f, -66f), bend = 0.1f), MoArm.Down, calms))
            .eyes(MoEye(gaze = ToTheDay * looks, open = if (at in 3.9f..4.02f) 0.05f else 1f))
    }
}

/** Hands on his hips, one brow up, a tapping foot. He looks at the empty day, and back at you. */
private object Judging : MoAct("website_judging", MoOccasion.Angry) {
    private const val TAP = 0.36f
    const val PERIOD = 10 * TAP

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val looks = track(t.mod(PERIOD), 0.9f to 0f, 1.05f to 1f, 1.6f to 1f, 1.75f to 0f)
        val tap = maxOf(0f, wave(t, TAP))
        return moIdle(t, energy = 0.8f).copy(
            mouth = MoMouth.Flat(15f),
            brows = MoBrows(MoBrowKind.Raised, lift = -5f, skew = 12f),
            nod = 10f * looks,
            legs = MoLegs(right = MoLeg(swing = 10f, roll = 24f * tap)),
            tilt = -3f,
            blinks = false,
        ).arms(MoArm.Hip).eyes(MoEye(gaze = ToTheDay * looks, lidDrop = 0.36f))
    }
}

/** Still grey, and the day under him is ticked: he cannot believe it. */
private object Surprised : MoAct("website_surprised", MoOccasion.Cold, setOf(MoBodyKind.Droplet)) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val sees = ease(t / 0.1f)
        val eye = MoEye(gaze = ToTheDay * 0.8f, iris = mix(0.76f, 0.6f, sees), scale = 1f + 0.08f * sees)
        return moIdle(t, energy = 0f).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 7f * sees),
            mouth = if (sees > 0.5f) MoMouth.Oh(7f) else MoMouth.Frown(),
            armsInFront = true,
            nod = 8f,
            squash = 0.05f * sees,
            blinks = false,
        ).arms(MoArm(Offset(-62f, 38f), bend = 0.45f)).eyes(eye)
    }
}

/** Grey and waiting: he looks at you, at the open day, and at you again. After [PERIOD] seconds he is where he began. */
private object Waiting : MoAct("website_waiting", MoOccasion.Cold, setOf(MoBodyKind.Droplet)) {
    const val PERIOD = 3.2f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val at = t.mod(PERIOD)
        val looks = track(at, 1.5f to 0f, 1.75f to 1f, 2.55f to 1f, 2.8f to 0f)
        return moIdle(t, energy = 0f).copy(
            brows = MoBrows(MoBrowKind.Worried, lift = 2f * looks),
            mouth = MoMouth.Frown(),
            armsInFront = true,
            nod = 8f * looks,
            squash = -0.02f * (1f - looks),
            shake = wave(t, PERIOD / 29f) * 1.6f,
            blinks = false,
        ).arms(MoArm(Offset(-62f, 38f), bend = 0.45f)).let {
            val eye = MoEye(gaze = mix(Offset(0f, -0.7f), Offset(0f, 0.76f), looks), iris = 0.76f)
            it.copy(leftEye = eye.copy(tear = tear(at, 0.45f)), rightEye = eye.copy(tear = tear(at, 0.85f)))
        }
    }

    private fun tear(at: Float, starts: Float) = ((at - starts) / 2.1f).takeIf { it in 0f..1f }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) = smoke(rig.tip + Offset(28f, 8f), cycle(t, PERIOD))
}

/** In the corner of the page: he cheers at you, watches what goes by on his left, and is back where he began after [PERIOD] seconds. */
private object Company : MoAct("website_company", MoOccasion.Happy) {
    const val PERIOD = 4.75f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val at = t.mod(PERIOD)
        val watches = track(at, 0.95f to 0f, 1.25f to 1f, 3.75f to 1f, 4.1f to 0f)
        // From one thing to the next, a little higher each time.
        val up = track(at, 1.9f to 0f, 2.05f to 1f, 2.8f to 1f, 2.95f to 0f)
        val raise = wave(t, 0.95f)
        val open = 0.95f * (1f - watches)
        return moIdle(t, energy = 1.5f).copy(
            mouth = if (open > 0.3f) MoMouth.Grin(open) else MoMouth.Smile(),
            brows = MoBrows(),
            facing = -26f * watches,
            legs = MoLegs(right = MoLeg(lift = (15f + raise * 4f) * (1f - watches), swing = 34f * (1f - watches), roll = 25f * (1f - watches))),
            blinks = false,
        ).arms(mix(MoArm(Offset(31f - raise * 7f, -66f), bend = 0.1f), MoArm.Hip, watches))
            .eyes(MoEye(gaze = mix(Offset(-0.85f, 0f), Offset(-0.7f, -0.65f), up) * watches))
    }
}

/** Back on his feet he throws his arms up, and then remembers who left him out in the cold. */
private object Victorious : MoAct("website_victorious", MoOccasion.Proud) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val remembers = track(t, 0.65f to 0f, 0.95f to 1f, 1.6f to 1f, 1.85f to 0f)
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
