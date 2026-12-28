package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoEyeWhite
import de.nicolasmahn.momentum.core.ui.theme.MoFoam
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoTear
import de.nicolasmahn.momentum.core.ui.theme.MoTongue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * His face. It is let into him: his eyes lie in his skin with nothing of them standing out, his lids close over them, and his
 * mouth goes into him, so its lower lip catches the light.
 */

/** Mo's friends share his eyes and expressions, with their own silhouettes and poses. */
internal fun DrawScope.friendFace(at: Offset, time: Float, expression: MoMouth, gaze: Offset = Offset.Zero) {
    val eyes = MoEye(gaze = gaze)
    val open = blink(time)
    val light = MoLight.of(MoBodyKind.Tall, MoPalettes.Warm)
    eye(at - Offset(30f, 0f), eyes, -1f, 24f, light, open)
    eye(at + Offset(30f, 0f), eyes, 1f, 24f, light, open)
    mouth(at + Offset(0f, 37f), expression, light, time)
}

internal fun DrawScope.eye(centre: Offset, eye: MoEye, side: Float, bodyRadius: Float, light: MoLight, blink: Float) {
    val r = bodyRadius * eye.scale
    val ink = light.palette.ink
    when (eye.shape) {
        MoEyeShape.Happy -> curve(centre + Offset(-r * 0.72f, r * 0.25f), centre + Offset(0f, -r * 0.95f), centre + Offset(r * 0.72f, r * 0.25f), ink, 6.5f)
        MoEyeShape.Shut -> curve(centre + Offset(-r * 0.72f, -r * 0.1f), centre + Offset(0f, r * 0.8f), centre + Offset(r * 0.72f, -r * 0.1f), ink, 6f)
        MoEyeShape.Cross -> {
            limb(centre + Offset(-r * 0.55f, -r * 0.55f), centre + Offset(r * 0.55f, r * 0.55f), ink, 6.5f)
            limb(centre + Offset(r * 0.55f, -r * 0.55f), centre + Offset(-r * 0.55f, r * 0.55f), ink, 6.5f)
        }
        else -> roundEye(centre, eye, side, r, light, opened((eye.open * blink).coerceIn(0f, 1f)))
    }
    eye.tear?.let { tear(centre + Offset(side * r * 0.75f, r * 0.6f), it.coerceIn(0f, 1f), side) }
}

/** The last bit of an eye shuts at once: a sliver of white under his lashes is a smudge. */
private fun opened(open: Float) = if (open < 0.25f) max(0f, (open - 0.1f) / 0.6f) else open

/**
 * An eye and the lids over it. [open] brings both lids together, and [MoEye.lidDrop] the upper one alone. They close in a
 * bow, as skin over a ball does, and cut off what they cover.
 */
private fun DrawScope.roundEye(centre: Offset, eye: MoEye, side: Float, r: Float, light: MoLight, open: Float) {
    val bow = LID_BOW * r * (1f - open)
    val staysInside = eye.gaze.getDistance() * GAZE + eye.iris <= 1f
    within(if (open < 1f || !staysInside) betweenLids(centre, r, open, bow) else null) {
        within(if (eye.lid != 0f || eye.lidDrop > 0f) underUpperLid(centre, eye, side, r, open, bow) else null) {
            ball(EyeWhite, centre, r, r)
            inEye(centre, eye, r, light, open, bow)
        }
    }

    // The upper lid brings the line down with it that a shut eye is, along all of its edge.
    val shut = ease((0.45f - open) / 0.3f)
    if (shut > 0f) {
        val lashes = Path().apply {
            moveTo(centre.x - 0.94f * r, centre.y)
            lid(centre, 0.94f * r, -r * open * loweredTo(eye.lidDrop), bow, way = 1f)
        }
        drawPath(lashes, light.palette.ink, style = Stroke(5.5f * shut, cap = StrokeCap.Round))
    }
    // So does the edge of a lowered lid. On one that is barely lowered it would be a short dash that reads as a second little brow.
    val edge = 3.5f * ease((eye.lidDrop - 0.1f) / 0.15f) * (1f - shut)
    if (edge > 0f) {
        val lowered = loweredTo(eye.lidDrop)
        val half = Offset(r * sqrt(1f - lowered * lowered), 0f)
        val lid = centre + Offset(0f, r * open * lowered)
        curve(lid - half, lid + Offset(0f, 2f * (bow + sag(eye.lidDrop, r))), lid + half, light.palette.ink, edge)
    }
}

/** How far his lids bow down in the middle once they are shut, as a share of the eye's radius. */
private const val LID_BOW = 0.23f

/** How far below the middle of the eye a dropped lid reaches, in its radius: -1 is its upper end, and it never shuts all of it. */
private fun loweredTo(lidDrop: Float) = 1.44f * lidDrop.coerceIn(0f, 1f) - 1f

private fun sag(lidDrop: Float, r: Float) = 0.1f * r * lidDrop.coerceIn(0f, 1f)

private fun DrawScope.within(outline: Path?, draw: DrawScope.() -> Unit) = if (outline == null) draw() else clipPath(outline) { draw() }

/** What both lids leave of an eye: an ellipse as high as it is open, bent down by the [bow]. */
private fun betweenLids(centre: Offset, r: Float, open: Float, bow: Float) = Path().apply {
    val high = r * max(open, 0.04f)
    moveTo(centre.x - r, centre.y)
    lid(centre, r, high, bow, way = 1f)
    lid(centre, r, high, bow, way = -1f)
    close()
}

/** The edge of the upper lid from left to right, or at a [way] of -1 of the lower one and back: half an ellipse, bent down by the [bow]. */
private fun Path.lid(centre: Offset, r: Float, high: Float, bow: Float, way: Float) {
    val round = 0.5523f
    val shoulder = centre.y - way * high + bow * (1f - round * round)
    cubicTo(centre.x - way * r, centre.y - way * round * high, centre.x - way * round * r, shoulder, centre.x, centre.y - way * high + bow)
    cubicTo(centre.x + way * round * r, shoulder, centre.x + way * r, centre.y - way * round * high, centre.x + way * r, centre.y)
}

/** What the upper lid alone leaves of it. A slanted one cuts it along a straight line: a bow would take the edge off a glare. */
private fun underUpperLid(centre: Offset, eye: MoEye, side: Float, r: Float, open: Float, bow: Float) = Path().apply {
    val reach = side * (r + 5f)
    val dropped = if (eye.lidDrop > 0f) centre.y + r * open * loweredTo(eye.lidDrop) else centre.y - 2f * r
    val inner = max(centre.y - r * (1.25f - 1.13f * max(eye.lid, 0f)), dropped)
    val outer = max(centre.y - r * (1.25f - 1.13f * max(-eye.lid, 0f)), dropped)
    moveTo(centre.x + reach, outer)
    quadraticTo(centre.x, (outer + inner) / 2f + if (eye.lidDrop > 0f) 2f * (bow + sag(eye.lidDrop, r)) else 0f, centre.x - reach, inner)
    lineTo(centre.x - reach, centre.y + 2f * r)
    lineTo(centre.x + reach, centre.y + 2f * r)
    close()
}

/** How far his iris goes with his gaze, as a share of the eye's radius. */
private const val GAZE = 0.24f

private fun DrawScope.inEye(centre: Offset, eye: MoEye, r: Float, light: MoLight, open: Float, bow: Float) {
    when (eye.shape) {
        MoEyeShape.Spiral -> spiral(centre, r * 0.78f, light.palette.ink)
        MoEyeShape.Star -> sparkle(centre, r * 0.92f, 1f, MoPropGold)
        MoEyeShape.Heart -> heart(centre + Offset(0f, r * 0.05f), r * 0.8f, MoTongue)
        else -> {
            // It stays between his lids as they come together. Cut off by both it is a dark block, and the gleams in it are teeth.
            val pupil = centre + Offset(eye.gaze.x, eye.gaze.y * open) * (r * GAZE) + Offset(0f, bow)
            val iris = r * eye.iris
            ball(light.iris, pupil, iris, min(iris * mix(0.4f, 1f, open), 0.9f * r * open))
            val gleam = iris * ((open - 0.35f) / 0.2f).coerceIn(0f, 1f)
            drawCircle(MoEyeWhite, gleam * 0.32f, pupil + Offset(-iris * 0.34f, -iris * 0.43f * open))
            drawCircle(MoEyeWhite, gleam * 0.18f, pupil + Offset(iris * 0.43f, iris * 0.43f * open))
        }
    }
}

private fun DrawScope.spiral(centre: Offset, radius: Float, ink: Color) {
    val points = (0..40).map { step ->
        val turn = step / 40f
        val angle = turn * 5f * PI.toFloat()
        centre + Offset(cos(angle), sin(angle)) * (radius * turn)
    }
    polyline(ink, 4f, points)
}

private fun DrawScope.heart(centre: Offset, size: Float, colour: Color) {
    val heart = Path().apply {
        moveTo(centre.x, centre.y + size * 0.78f)
        cubicTo(centre.x - size * 1.3f, centre.y - size * 0.1f, centre.x - size * 0.55f, centre.y - size * 1.05f, centre.x, centre.y - size * 0.35f)
        cubicTo(centre.x + size * 0.55f, centre.y - size * 1.05f, centre.x + size * 1.3f, centre.y - size * 0.1f, centre.x, centre.y + size * 0.78f)
        close()
    }
    drawPath(heart, colour)
}

/** The brow over the eye at [eye], whose radius is [r]. */
internal fun DrawScope.brow(eye: Offset, r: Float, brows: MoBrows, side: Float, ink: Color) {
    val y = eye.y - r - 9f - brows.lift - if (side > 0f) brows.skew else 0f
    val inner = Offset(eye.x - side * (r * 0.75f), y)
    val outer = Offset(eye.x + side * (r * 0.75f), y)
    when (brows.kind) {
        MoBrowKind.Angry -> limb(outer + Offset(0f, -9f), inner + Offset(0f, 9f), ink, 8.5f)
        MoBrowKind.Worried -> curve(outer + Offset(0f, 8f), Offset(eye.x, y - 7f), inner + Offset(0f, -7f), ink, 5.5f)
        MoBrowKind.Raised -> curve(outer + Offset(0f, 2f), Offset(eye.x, y - 13f), inner + Offset(0f, 2f), ink, 5.5f)
        MoBrowKind.Flat -> limb(outer, inner, ink, 6.5f)
        MoBrowKind.Glaring -> limb(eye + Offset(side * (r + 5f), -0.95f * r - 8f), eye + Offset(-side * (r + 1f), -0.12f * r - 8f), ink, 9f)
        MoBrowKind.None -> Unit
    }
}

/** His mouth at [m]. */
internal fun DrawScope.mouth(m: Offset, mouth: MoMouth, light: MoLight, t: Float) {
    if (mouth.goesIntoHim) withTransform({ translate(0.3f, 1.8f) }) { lips(m, mouth, light.lip, t, tongue = false) }
    lips(m, mouth, light.palette.ink, t, tongue = true)
}

/** How far a mouth reaches from where his body keeps it: up, down and to each side. */
internal class MoExtent(val top: Float, val bottom: Float, val half: Float)

internal val MoMouth.extent: MoExtent? get() = when (this) {
    is MoMouth.Smile -> MoExtent(-7.75f, maxOf(depth / 2f - 2.25f, -2.25f), width + 2.75f)
    is MoMouth.Grin -> (8f + 26f * open.coerceIn(0f, 1f)).let { MoExtent(-0.3f * it, 0.7f * it, 21f) }
    is MoMouth.Frown -> MoExtent(-0.25f, 11.75f, width + 2.75f)
    is MoMouth.Flat -> MoExtent(-0.75f, 4.75f, width + 2.75f)
    is MoMouth.Oh -> MoExtent(4f - size, 4f + size, size * 0.78f)
    MoMouth.Gritted -> MoExtent(-6f, 18f, 27f)
    MoMouth.Beam -> MoExtent(-10.2f, 23.8f, 25f)
    MoMouth.Wavy -> MoExtent(-3.5f, 9.5f, 22.5f)
    MoMouth.Zigzag -> MoExtent(-2.25f, 9.25f, 20.25f)
    MoMouth.TongueOut -> MoExtent(-7.75f, 18f, 19.75f)
    // The drop falls on behind whatever is below; the mouth itself is what counts.
    MoMouth.Drool -> MoExtent(-3f, 11f, 9f)
    is MoMouth.Chew -> (4f + 9f * open.coerceIn(0f, 1f)).let { MoExtent(2f - it, 2f + it, 15f) }
    is MoMouth.Yawn -> open.coerceIn(0f, 1f).let { MoExtent(-16f * it, 16f + 16f * it, 13f + 5f * it) }
    MoMouth.Whistle -> MoExtent(-3.75f, 11.75f, 16.75f)
    MoMouth.Pout -> MoExtent(-0.25f, 19f, 12.75f)
    MoMouth.Smirk -> MoExtent(-8.75f, 9f, 19.75f)
    MoMouth.Hidden -> null
}

/** Whether the edge under his mouth is a lip that catches the light. Where his tongue or his teeth lie on it, it does not. */
private val MoMouth.goesIntoHim: Boolean
    get() = this != MoMouth.Hidden && this != MoMouth.Gritted && this != MoMouth.Beam && this != MoMouth.TongueOut && this != MoMouth.Drool

private fun DrawScope.lips(m: Offset, mouth: MoMouth, ink: Color, t: Float, tongue: Boolean) {
    when (mouth) {
        is MoMouth.Smile -> curve(m + Offset(-mouth.width, -5f), m + Offset(0f, mouth.depth - 5f), m + Offset(mouth.width, -5f), ink, 5.5f)
        is MoMouth.Grin -> openMouth(m, width = 42f, height = 8f + 26f * mouth.open.coerceIn(0f, 1f), ink, tongue && mouth.tongue)
        is MoMouth.Frown -> curve(m + Offset(-mouth.width, 9f), m + Offset(0f, -4f), m + Offset(mouth.width, 9f), ink, 5.5f)
        is MoMouth.Flat -> limb(m + Offset(-mouth.width, 2f), m + Offset(mouth.width, 2f), ink, 5.5f)
        is MoMouth.Oh -> oval(m + Offset(0f, 4f), mouth.size * 0.78f, mouth.size, ink)
        MoMouth.Gritted -> grittedTeeth(m + Offset(0f, 6f))
        MoMouth.Beam -> toothyMouth(mouthShape(m, width = 50f, height = 34f), teethDownTo = m.y - 34f * ABOVE_THE_MOUTH + 15f, ink)
        MoMouth.Wavy -> polyline(ink, 5f, (0..8).map { m + Offset(-20f + it * 5f, 3f + sin(it * 1.57f) * 4f) })
        MoMouth.Zigzag -> polyline(ink, 4.5f, (0..6).map { m + Offset(-18f + it * 6f, if (it % 2 == 0) 0f else 7f) })
        MoMouth.TongueOut -> {
            val (from, control, to) = Triple(m + Offset(-17f, -5f), m + Offset(0f, 10f), m + Offset(17f, -5f))
            // The tongue comes out of the smile: it is cut off along the lip, and the lip is drawn
            // over the cut, so it hangs from his mouth instead of lying beside it.
            val belowTheLip = Path().apply {
                moveTo(from.x, from.y)
                quadTo(this, from, control, to)
                lineTo(to.x, m.y + 40f)
                lineTo(from.x, m.y + 40f)
                close()
            }
            clipPath(belowTheLip) {
                drawRoundRect(MoTongue, m + Offset(-3f, -8f), Size(17f, 26f), CornerRadius(8.5f))
                limb(m + Offset(5.5f, 2f), m + Offset(5.5f, 10f), ink.copy(alpha = 0.3f), 2.5f)
            }
            curve(from, control, to, ink, 5.5f)
        }
        MoMouth.Drool -> {
            oval(m + Offset(0f, 4f), 9f, 7f, ink)
            val fall = phase(t, 2.2f)
            // The drop stays its own colour until it is nearly gone: half see-through over his belly it is olive.
            val gone = ease((fall - 0.8f) / 0.2f)
            oval(m + Offset(8f, 10f + fall * 22f), 3.5f * (1f - 0.5f * gone), (4.5f + fall * 3f) * (1f - 0.5f * gone), MoTear.copy(alpha = 1f - gone))
        }
        is MoMouth.Chew -> {
            oval(m + Offset(0f, 2f), 15f, 4f + 9f * mouth.open.coerceIn(0f, 1f), ink)
        }
        is MoMouth.Yawn -> {
            val open = mouth.open.coerceIn(0f, 1f)
            val centre = m + Offset(0f, 8f)
            val rx = 13f + 5f * open
            val ry = 8f + 16f * open
            oval(centre, rx, ry, ink)
            // His tongue lies on the floor of his mouth, however little of it is open.
            if (!tongue) return
            val inside = Path().apply { addOval(Rect(centre.x - rx, centre.y - ry, centre.x + rx, centre.y + ry)) }
            clipPath(inside) { ball(TongueLight, centre + Offset(0f, ry * 0.86f), rx * 0.66f, ry * 0.46f) }
        }
        MoMouth.Whistle -> drawCircle(ink, 5.5f, m + Offset(9f, 4f), style = Stroke(width = 4.5f))
        MoMouth.Pout -> {
            curve(m + Offset(-10f, 7f), m + Offset(0f, -3f), m + Offset(10f, 7f), ink, 5.5f)
            curve(m + Offset(-6f, 13f), m + Offset(0f, 17f), m + Offset(6f, 13f), ink, 4f)
        }
        MoMouth.Smirk -> curve(m + Offset(-13f, 3f), m + Offset(6f, 10f), m + Offset(17f, -6f), ink, 5.5f)
        MoMouth.Hidden -> Unit
    }
}

/**
 * An open mouth with a white row of teeth across its top, down to [teethDownTo]. The ink is drawn
 * only below the teeth: under them it shows past the edge of the white as a dark, broken hairline
 * along his lip.
 */
internal fun DrawScope.toothyMouth(shape: Path, teethDownTo: Float, ink: Color) {
    val bounds = shape.getBounds()
    fun band(top: Float, bottom: Float) = Path.combine(
        PathOperation.Intersect,
        shape,
        Path().apply { addRect(Rect(bounds.left - 2f, top, bounds.right + 2f, bottom)) },
    )
    // The ink reaches a little way up under the teeth, so no ground shows where the two meet.
    drawPath(band(teethDownTo - 1f, bounds.bottom + 2f), ink)
    drawPath(band(bounds.top - 2f, teethDownTo), MoFoam)
}

private fun mouthShape(m: Offset, width: Float, height: Float): Path = Path().apply {
    val top = m.y - height * ABOVE_THE_MOUTH
    val half = width / 2f
    val corner = min(5f, 0.3f * height)
    moveTo(m.x - half + corner, top - 1f)
    quadraticTo(m.x, top - 3f, m.x + half - corner, top - 1f)
    quadraticTo(m.x + half, top - 1f, m.x + half, top + corner)
    cubicTo(m.x + 0.92f * half, top + height * 0.7f, m.x + 0.6f * half, top + height, m.x, top + height)
    cubicTo(m.x - 0.6f * half, top + height, m.x - 0.92f * half, top + height * 0.7f, m.x - half, top + corner)
    quadraticTo(m.x - half, top - 1f, m.x - half + corner, top - 1f)
    close()
}

private fun DrawScope.openMouth(m: Offset, width: Float, height: Float, ink: Color, tongue: Boolean) {
    val shape = mouthShape(m, width, height)
    drawPath(shape, ink)
    // A mouth that is barely open has no room for a tongue: a sliver of it reads as a painted lip.
    val grown = ease((height - 11f) / 8f)
    if (tongue && grown > 0f) {
        clipPath(shape) { ball(TongueLight, Offset(m.x, m.y + height * (0.95f - ABOVE_THE_MOUTH)), width * 0.36f, height * 0.34f * grown) }
    }
}

/**
 * How much of an open mouth lies above the place the body keeps its mouth. It opens mostly
 * downward, as a jaw drops: his eyes sit close above it, and wider than the gap between them.
 */
private const val ABOVE_THE_MOUTH = 0.3f
