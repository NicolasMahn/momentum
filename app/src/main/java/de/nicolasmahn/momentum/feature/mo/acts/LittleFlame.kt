package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoEyeWhite
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoFlames
import de.nicolasmahn.momentum.feature.mo.MoLight
import de.nicolasmahn.momentum.feature.mo.MoPalettes
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.on
import de.nicolasmahn.momentum.feature.mo.seen

/** So small, all his flames at once would be bristles: a few short round ones stand by themselves, and none lets go, for that is a speck. */
internal val LittleFire = MoTempers.Tame.copy(pace = 0.8f, swing = 0.7f, tongues = 3f, plump = 1.5f)

/**
 * Somebody of his own kind and very small, a cousin or a likeness of him, standing on [base] and [height] tall. He burns as Mo
 * does, with the same light in him, and has his wide eyes: a plain flame with a face, this small, is a drop or a candle. Take
 * [colour] and [belly] from the tokens. It looks the way it is [facing], as he does.
 */
internal fun DrawScope.littleFlame(base: Offset, height: Float, colour: Color, belly: Color, t: Float = 0f, facing: Float = 0f) {
    littleFlame(base, height, colour, belly, t) {
        val body = MoBodies.Tall
        for (x in listOf(body.leftEyeX, body.rightEyeX)) {
            on(body.seen(Offset(x, body.eyeY - 6f), half = 34f, facing, tall = 20f)) { eye ->
                drawCircle(MoEyeWhite, 34f, eye)
                drawCircle(MoInk, 23f, eye)
            }
        }
        on(body.seen(body.mouth, half = 26f, facing, tall = 20f)) { mouth ->
            curve(mouth + Offset(-26f, 4f), mouth + Offset(0f, 38f), mouth + Offset(26f, 4f), MoInk, 14f)
        }
    }
}

/** The same with a [face] of its own, drawn where Mo's would be and as large as his. */
internal inline fun DrawScope.littleFlame(base: Offset, height: Float, colour: Color, belly: Color, t: Float, face: DrawScope.() -> Unit) {
    val body = MoBodies.Tall
    val scale = height / (body.bottom - body.top)
    val fire = MoFlames.besideHim().burn(body.kind, LittleFire, t)
    withTransform({
        translate(base.x - CENTRE, base.y - body.bottom)
        scale(scale, scale, Offset(CENTRE, body.bottom))
    }) {
        with(MoLight.of(body.kind, MoPalettes.kin(colour, belly))) { fire(fire, turn = 0f, bright = 1f) }
        face()
    }
}
