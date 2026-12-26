package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.polyline

/*
 * Cloth, for the blankets, pillows and rags his acts put in his hands. What makes a surface cloth is
 * that it has no straight edge, that it hangs from what holds it, and that folds run down from there.
 */

/** How far apart the waves in a blanket's hem are, and how long its fringe is. */
private const val WAVE = 26f
private const val FRINGE = 7f

/** A closed outline that rounds every one of [points], so nothing about it is stiff. */
internal fun softOutline(points: List<Offset>): Path = Path().apply {
    val start = (points.last() + points.first()) / 2f
    moveTo(start.x, start.y)
    for ((index, point) in points.withIndex()) {
        val end = (point + points[(index + 1) % points.size]) / 2f
        quadraticTo(point.x, point.y, end.x, end.y)
    }
    close()
}

/**
 * The lower edge of a blanket from [right] to [left], as points for a [softOutline]. It hangs in
 * waves, and no two of them hang equally deep.
 */
internal fun hem(right: Offset, left: Offset): List<Offset> {
    val waves = ((right.x - left.x) / WAVE).toInt().coerceAtLeast(2)
    return (0..waves).map { index ->
        val at = right + (left - right) * (index.toFloat() / waves)
        at + Offset(0f, if (index % 2 == 0) 5f + 2f * (index % 3) else -5f)
    }
}

/** A woven band across a blanket, [above] its [hem] and calmer than it. */
internal fun DrawScope.band(hem: List<Offset>, above: Float, colour: Color) {
    val level = hem.map { it.y }.average().toFloat()
    polyline(colour, 6f, hem.map { Offset(it.x, (it.y + level) / 2f - above) })
}

/** The fringe of a blanket along its [hem]: the one trim that no box and no tub has. */
internal fun DrawScope.fringe(hem: List<Offset>, colour: Color) {
    for ((from, to) in hem.zipWithNext()) {
        for (along in listOf(0.25f, 0.75f)) {
            val at = from + (to - from) * along
            limb(at, at + Offset(0f, FRINGE), colour, 3.5f)
        }
    }
}

/** One fold of cloth, running down from where it is held at [from] to its hem at [to]. */
internal fun DrawScope.fold(from: Offset, to: Offset, shade: Color) {
    val middle = (from + to) / 2f
    curve(from, Offset(from.x + (middle.x - from.x) * 0.5f, middle.y), to, shade, 3.5f)
}

/**
 * A pillow of [size] round [at]. The stuffing fills its middle and leaves the four corners empty, so
 * they stick out like ears. [dent] is how deep its upper edge is pressed in, from 0 to 1.
 */
internal fun DrawScope.pillow(at: Offset, size: Size, colour: Color, shade: Color, dent: Float = 0f) {
    val half = Offset(size.width / 2f, size.height / 2f)
    val pinch = minOf(half.x, half.y) * 0.34f
    val corners = listOf(Offset(-half.x, -half.y), Offset(half.x, -half.y), Offset(half.x, half.y), Offset(-half.x, half.y))
    val outline = Path().apply {
        moveTo(at.x + corners[0].x, at.y + corners[0].y)
        for ((index, corner) in corners.withIndex()) {
            val next = corners[(index + 1) % corners.size]
            val along = (next - corner) / 2f
            val inward = Offset(-along.y, along.x) / along.getDistance()
            val middle = corner + along + inward * if (index == 0) dent * half.y * 0.6f else 0f
            fun to(first: Offset, second: Offset, end: Offset) =
                cubicTo(at.x + first.x, at.y + first.y, at.x + second.x, at.y + second.y, at.x + end.x, at.y + end.y)
            to(corner + along * 0.3f + inward * pinch, middle - along * 0.55f, middle)
            to(middle + along * 0.55f, next - along * 0.3f + inward * pinch, next)
        }
        close()
    }
    val seam = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    translate(0f, 4f) {
        drawPath(outline, shade)
        drawPath(outline, shade, style = seam)
    }
    drawPath(outline, colour)
    drawPath(outline, colour, style = seam)
    // The puckers where the stuffing ends, one short crease out of every ear. Faint, or they are print.
    val crease = shade.copy(alpha = 0.6f)
    for (corner in corners) {
        val from = at + corner * 0.8f
        curve(from, at + Offset(corner.x * 0.68f, corner.y * 0.56f), at + Offset(corner.x * 0.5f, corner.y * 0.5f), crease, 3f)
    }
    if (dent > 0f) {
        val bottom = at + Offset(0f, half.y * (0.6f * dent - 1f))
        for (side in listOf(-1f, 1f)) {
            val from = bottom + Offset(side * half.x * 0.12f, half.y * 0.2f)
            curve(from, from + Offset(side * half.x * 0.08f, half.y * 0.2f), from + Offset(side * half.x * 0.24f, half.y * 0.34f), crease, 3f)
        }
    }
}
