package de.nicolasmahn.momentum.gallery

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkBackground
import de.nicolasmahn.momentum.domain.mo.MoNeglect
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoSpotTouched
import de.nicolasmahn.momentum.feature.mo.acts.MoAct
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.drawMo
import de.nicolasmahn.momentum.feature.mo.drawPosed
import java.io.File
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Renders acts to pictures on the PC, with the same drawing code the phone runs. It is a tool, not
 * a check: it only runs when `scripts/mo_acts.py` names a directory to write to, and that script is
 * how it is meant to be used.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoActRenderTest {
    private val out = System.getProperty("mo.acts.out")?.let(::File)
    private val only = System.getProperty("mo.acts.only").orEmpty().split(',').filter { it.isNotBlank() }
    private val acts: List<MoAct> get() = MoActBook.filter { wanted(it.id) }
    private val close = System.getProperty("mo.acts.close")?.let { name -> MoCloseUp.entries.first { it.name.equals(name, ignoreCase = true) } } ?: MoCloseUp.Whole

    private val teeth = System.getProperty("mo.acts.teeth")?.let(MoNeglect::valueOf)

    /** `1.2:Belly;2.0:Flame`: when he is tapped, and where. */
    private val taps = System.getProperty("mo.acts.taps").orEmpty().split(';').filter { it.isNotBlank() }.map { tap ->
        tap.split(':').let { (seconds, spot) -> MoTap(seconds.toFloat(), MoSpotTouched.valueOf(spot)) }
    }

    /** The moment of [look], in the life of one who was tapped if [taps] says so. */
    private fun shot(look: MoLook, seconds: Float, label: String?) = MoShot(look, seconds, label, if (taps.isEmpty()) null else look.lived(seconds, taps))

    // Eight whole cells of 240 px make a sheet 1920 px wide, which is as much as a reviewer can
    // take in. A close-up is asked for to see more, so it keeps its full size.
    private val scale = if (close == MoCloseUp.Whole) 0.75f else 1f

    private fun wanted(name: String) = only.isEmpty() || only.any { name.startsWith(it) }

    /** One review sheet per act: eight moments, brightest state above, dimmest below. */
    @Test
    fun sheets() {
        assumeTrue(out != null)
        acts.forEach { act -> save(moActSheet(act, act.reviewRows(teeth = teeth), scale, close), "${act.id}.png") }
        File(out, "index.txt").writeText(acts.joinToString("\n") { "${it.id}\t${it.occasion}\t${it.intensity}\t${it.bodies.joinToString(",")}" })
    }

    /** One sheet per act with two dozen of its variants, at half size: the shapes, counts and sides a day can choose. */
    @Test
    fun variants() {
        assumeTrue(out != null)
        acts.forEach { act -> save(moSheet(act.variantRows(teeth), 0.5f, close), "${act.id}.png") }
    }

    /**
     * Evenly spaced frames, for looking at one stretch of an act closely. Without a state every
     * state the act plays in gets its rows.
     */
    @Test
    fun film() {
        assumeTrue(out != null)
        val film = Film.of(System.getProperty("mo.acts.film")!!)
        // Only the states an act plays in: a film of any other would show a picture nobody ever gets.
        val (playing, not) = acts.partition { act -> film.state == null || film.state in act.states() }
        // Said out loud, or the old picture of an earlier request would pass for this one's.
        assertTrue("${not.map { it.id }} do not play on ${film.state}: there is nothing to film", playing.isNotEmpty())
        not.forEach { File(out, "${it.id}.png").delete() }
        playing.forEach { act ->
            val states = act.states().filter { film.state == null || it == film.state }
            val long = film.moments.size > IN_A_ROW
            val inARow = if (close == MoCloseUp.Whole || long) IN_A_ROW else IN_A_ROW / 2
            val rows = states.flatMap { state -> film.moments.map { shot(MoActMoment(state, film.seed, it, teeth).look(act), it, label = null) }.chunked(inARow) }
            save(moSheet(rows, if (long && close != MoCloseUp.Whole) scale / 2f else scale, close), "${act.id}.png")
        }
    }

    /**
     * Each act as a video, for a reviewer who can watch one: his brightest state on the left and
     * his dimmest on the right, as on a sheet, with the second written on each frame.
     */
    @Test
    fun video() {
        assumeTrue(out != null)
        val film = Film.of(System.getProperty("mo.acts.film")!!)
        acts.forEach { act ->
            val states = act.reviewRows(listOf(0f)).map { it.single() }
            out!!.mkdirs()
            val encoder = ProcessBuilder(
                "ffmpeg", "-y", "-v", "error", "-f", "image2pipe", "-framerate", "${film.perSecond}", "-i", "-",
                "-b:v", "3M", "-pix_fmt", "yuv420p", "-movflags", "+faststart", File(out, "${act.id}.mp4").path,
            ).redirectErrorStream(true).redirectOutput(File(out, "${act.id}.log")).start()
            encoder.outputStream.use { pipe ->
                film.moments.forEach { seconds ->
                    val shots = states.map { shot(MoActMoment(it.state, film.seed, seconds, teeth).look(act), seconds, "%.2f".format(Locale.ROOT, seconds)) }
                    moSheet(listOf(shots), scale, close).compress(Bitmap.CompressFormat.PNG, 100, pipe)
                }
            }
            val log = File(out, "${act.id}.log")
            assertTrue("ffmpeg failed on ${act.id}: ${log.readText()}", encoder.waitFor() == 0)
            log.delete()
        }
    }

    /** His classic drawings, which no act draws: one sheet per set of looks, one row per look. */
    @Test
    fun classic() {
        assumeTrue(out != null)
        val moments = System.getProperty("mo.acts.film")?.let { Film.of(it).moments } ?: ReviewMoments
        MoClassicLooks.filter { wanted(it.name) }.forEach { set ->
            val rows = set.looks.map { (label, look) -> moments.mapIndexed { index, seconds -> shot(look, seconds, label.takeIf { index == 0 }) } }
            save(moSheet(rows, scale, close), "${set.name}.png")
        }
    }

    /** The kit's parts, one to a cell: every mouth, eye and arm on every body an act can pose. */
    @Test
    fun kit() {
        assumeTrue(out != null)
        MoKitSheets.filter { wanted(it.name) }.forEach { save(moSheet(it.rows, close = it.close), "${it.name}.png") }
    }

    /** The picture that `docs/mo.md` opens with: his five states beside each other, on the ground of the app. */
    @Test
    fun reference() {
        assumeTrue(out != null)
        val cell = Size(CELL_WIDTH * REFERENCE_SCALE, CELL_HEIGHT * REFERENCE_SCALE)
        val states = MoState.entries.reversed()
        val picture = ImageBitmap((states.size * cell.width).toInt(), (cell.height + 2 * REFERENCE_MARGIN).toInt())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
            drawRect(MomentumDarkBackground)
            states.forEachIndexed { index, state ->
                translate(index * cell.width, REFERENCE_MARGIN) {
                    CanvasDrawScope().draw(this, layoutDirection, drawContext.canvas, cell) { drawMo(MoLook(state), 0f, MomentumDarkBackground) }
                }
            }
        }
        save(picture.asAndroidBitmap(), "mo-reference.png")
    }

    /** Each of his looks alone, large and on nothing, for pictures made outside the app: the store page, the website. */
    @Test
    fun stills() {
        assumeTrue(out != null)
        val looks = MoState.entries.associate { it.name.lowercase() to MoLook(it) } + ("frozen" to MoLook(MoState.Steady, frozen = true))
        looks.filterKeys(::wanted).forEach { (name, look) ->
            val picture = ImageBitmap(CELL_WIDTH * STILL_SCALE, CELL_HEIGHT * STILL_SCALE)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
                drawMo(look, 0f, MomentumDarkBackground)
            }
            save(picture.asAndroidBitmap(), "$name.png")
        }
    }

    /**
     * Him in the launcher icon and on the splash screen, and as the one colour of a themed icon, whose eyes and mouth are holes.
     * He has no limbs there: at the size of an icon they are only bumps on his outline.
     */
    @Test
    fun icon() {
        assumeTrue(out != null)
        val body = MoBodies.Tall.run {
            MoBody(
                kind, top, pivot, eyeY, leftEyeX, rightEyeX, eyeRadius, mouth, shoulderY, shoulderHalf = 40f,
                legTop, bottom, leftLegX, rightLegX, leftFootX, rightFootX, defaultPalette,
            )
        }
        val pose = MoPose(legs = MoLeg(lift = 60f).both(), blinks = false).arms(MoArm(Offset(-20f, -30f), bend = 0f, inFront = false))
        fun picture(content: DrawScope.() -> Unit) = ImageBitmap(ICON.toInt(), ICON.toInt()).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(ICON, ICON), content)
        }
        fun DrawScope.inPlace(content: DrawScope.() -> Unit) = withTransform({
            translate(ICON / 2f, ICON / 2f)
            scale(ICON_SCALE, ICON_SCALE, Offset.Zero)
            translate(-CENTRE, -ICON_MIDDLE)
        }) { content() }

        val him = picture { inPlace { drawPosed(body, pose, ICON_MOMENT) } }
        val mark = picture {
            drawImage(him, colorFilter = ColorFilter.tint(Color.White))
            inPlace {
                for (x in listOf(body.leftEyeX, body.rightEyeX)) {
                    val eye = Offset(x, body.eyeY)
                    drawCircle(Color.White, body.eyeRadius, eye, blendMode = BlendMode.Clear)
                    drawCircle(Color.White, 8f, eye + Offset(-7f, -9f))
                    drawCircle(Color.White, 4.5f, eye + Offset(9f, 10f))
                }
                val lips = Path().apply {
                    moveTo(body.mouth.x - 19f, body.mouth.y - 5f)
                    quadraticTo(body.mouth.x, body.mouth.y + 17f, body.mouth.x + 19f, body.mouth.y - 5f)
                }
                drawPath(lips, Color.White, style = Stroke(9f, cap = StrokeCap.Round), blendMode = BlendMode.Clear)
            }
        }
        save(him.asAndroidBitmap(), "mo_icon.webp")
        save(mark.asAndroidBitmap(), "mo_icon_monochrome.webp")
    }

    /** `from,to,frames`, optionally followed by a seed and a state. */
    private class Film(val moments: List<Float>, val seed: Int, val state: MoState?) {
        val perSecond: Float get() = 1f / (moments[1] - moments[0])

        companion object {
            fun of(property: String): Film {
                val parts = property.split(',')
                val (from, to) = parts[0].toFloat() to parts[1].toFloat()
                val frames = parts[2].toInt()
                return Film(
                    moments = List(frames) { from + (to - from) * it / (frames - 1).coerceAtLeast(1) },
                    seed = parts.getOrNull(3)?.toInt() ?: 1,
                    state = parts.getOrNull(4)?.let(MoState::valueOf),
                )
            }
        }
    }

    private companion object {
        const val IN_A_ROW = 8
        const val REFERENCE_SCALE = 1.25f
        const val REFERENCE_MARGIN = 40f
        const val STILL_SCALE = 4

        /** The splash screen shows the icon 288 dp wide: sharp there on a screen of three pixels to a dp. */
        const val ICON = 864f

        /** He fills the middle two thirds, which is all a launcher shows. */
        const val ICON_SCALE = 1.66f
        const val ICON_MIDDLE = 238f

        /** One tall flame with a small one on either side, and nothing that has let go of him. */
        const val ICON_MOMENT = 9.65f
    }

    private fun save(sheet: Bitmap, name: String) {
        out!!.mkdirs()
        File(out, name).outputStream().use { sheet.compress(if (name.endsWith(".webp")) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.PNG, 95, it) }
    }
}
