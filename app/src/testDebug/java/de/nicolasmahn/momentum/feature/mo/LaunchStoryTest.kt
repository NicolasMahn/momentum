package de.nicolasmahn.momentum.feature.mo

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Transparent layers for scripts/launch_story.py. No device, app state or screen recording. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LaunchStoryTest {
    private val out = System.getProperty("mo.acts.out")?.let(::File)

    @Test
    fun spark() {
        assumeTrue(out != null)
        film("spark", frames = 109, pixels = 1440) { t ->
            // Ease the fire's clock to a stop on the exact moment chosen for the launcher.
            val remaining = 3.6f - t
            val untilStill = if (remaining < 0.6f) remaining * remaining / 1.2f else remaining - 0.3f
            val tuck = ease((t - 2.95f) / 0.52f)
            val body = LauncherMo.body(tuck)
            drawPosed(body, greeting(t, tuck), LauncherMo.MOMENT - untilStill, MoTempers.Calm)
        }
    }

    @Test
    fun steps() {
        assumeTrue(out != null)
        val light = MoLight.of(MoBodyKind.Tall, MoPalettes.Warm)
        film("fire", frames = 180, pixels = 240) { t ->
            val flames = MoFlames.here().burn(MoBodyKind.Tall, MoTempers.Tame, t, sway = 9f * wave(t, 1.4f))
            with(light) {
                fire(flames, turn = 0f, bright = 1f)
                glosses(flames, turn = 0f)
            }
        }
    }

    private fun film(name: String, frames: Int, pixels: Int, draw: DrawScope.(Float) -> Unit) {
        val dir = File(out, name).apply { mkdirs() }
        val scale = pixels / 480f
        for (frame in 0 until frames) {
            val image = ImageBitmap(pixels, pixels)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(pixels.toFloat(), pixels.toFloat())) {
                withTransform({
                    translate(center.x, center.y)
                    scale(scale, scale, Offset.Zero)
                    translate(-CENTRE, -LauncherMo.MIDDLE)
                }) { draw(frame / 30f) }
            }
            File(dir, "%04d.png".format(Locale.ROOT, frame)).outputStream().use {
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}

/** He glances back at the climber, catches himself, sees us, then waves twice and folds into the mark. */
private fun greeting(t: Float, tuck: Float): MoPose {
    if (tuck == 1f) return LauncherMo.pose
    val flying = 1f - ease((t - 0.42f) / 0.46f)
    val glance = track(t, 0f to 1f, 0.48f to 0.65f, 0.82f to 0f)
    val waving = track(t, 0.91f to 0f, 1.23f to 1f, 2.48f to 1f, 2.83f to 0f)
    val beat = wave(t - 1.23f, 0.62f)
    val grin = track(t, 0.65f to 0f, 0.99f to 1f, 2.56f to 1f, 2.89f to 0f)
    val bounce = track(t, 0.36f to 0.08f, 0.73f to -0.085f, 0.98f to 0.038f, 1.2f to 0f, 2.78f to 0f, 2.96f to -0.055f, 3.19f to 0.05f, 3.43f to 0f)
    val blink = track(t, 0.59f to 1f, 0.7f to 0f, 0.8f to 1f, 2.84f to 1f, 2.94f to 0f, 3.07f to 1f)
    val eye = if (blink < 0.1f) MoEye(MoEyeShape.Happy) else MoEye(open = blink, gaze = Offset(-0.88f, 0.62f) * glance)
    val mitten = MoArm(Offset(42f + 23f * beat, -61f + 20f * beat), bend = 0.36f)
    val left = mix(mix(MoArm.Down, MoArm.Hip, waving), MoArm.Out, flying)
    val right = mix(swung(MoArm.Down, mitten, waving), MoArm.Up, flying)
    val folded = LauncherMo.pose.rightArm
    val foot = LauncherMo.pose.legs.left
    return MoPose(
        leftArm = mix(left, folded, tuck),
        rightArm = mix(right, folded, tuck),
        legs = MoLegs(
            mix(MoLeg(lift = 18f * flying, swing = 26f * flying, roll = -26f * flying), foot, tuck),
            mix(MoLeg(lift = 8f * flying, swing = 15f * flying, roll = 25f * flying), foot, tuck),
        ),
        mouth = if (grin > 0.28f) MoMouth.Grin(grin * 0.91f) else MoMouth.Smile(),
        facing = -34f * glance,
        nod = 9f * glance - 3f * grin,
        tilt = -13f * flying + waving * (3.4f + 2.2f * beat),
        sway = 22f * flying - 8f * waving * wave(t - 1.33f, 0.62f),
        squash = bounce + 0.012f * waving * beat,
        blinks = false,
    ).eyes(eye)
}
