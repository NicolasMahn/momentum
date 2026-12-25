package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path

/*
 * Cloth, for the blankets, pillows and rags his acts put in his hands. What makes a surface cloth is
 * that it has no straight edge and no corner, and that it hangs from what holds it.
 */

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
