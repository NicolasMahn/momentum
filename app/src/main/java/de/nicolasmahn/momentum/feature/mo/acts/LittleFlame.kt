package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoEyeWhite
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.curve

/**
 * Somebody of his own kind and very small, a cousin or a likeness of him, standing on [base] and
 * [height] tall. It has his outline, belly and wide eyes: a plain flame with a face, this small, is
 * a drop or a candle.
 */
internal fun DrawScope.littleFlame(base: Offset, height: Float, colour: Color, belly: Color) {
    val body = MoBodies.Tall
    val scale = height / (body.bottom - body.top)
    val shrink: (Offset) -> Offset = { base + (it - Offset(CENTRE, body.bottom)) * scale }
    drawPath(body.outer.toPath(shrink), colour)
    body.belly?.let { drawPath(it.toPath(shrink), belly) }
    val mouth = shrink(body.mouth)
    for (x in listOf(body.leftEyeX, body.rightEyeX)) {
        val eye = shrink(Offset(x, body.eyeY - 6f))
        drawCircle(MoEyeWhite, 34f * scale, eye)
        drawCircle(MoInk, 23f * scale, eye)
    }
    curve(mouth + Offset(-26f, 4f) * scale, mouth + Offset(0f, 38f) * scale, mouth + Offset(26f, 4f) * scale, MoInk, 14f * scale)
}
