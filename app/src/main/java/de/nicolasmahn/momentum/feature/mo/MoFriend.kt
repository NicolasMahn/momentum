package de.nicolasmahn.momentum.feature.mo

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoEyeWhite
import de.nicolasmahn.momentum.core.ui.theme.MoGloss
import de.nicolasmahn.momentum.core.ui.theme.MoInk
import de.nicolasmahn.momentum.core.ui.theme.MoPaper
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoShadow
import kotlin.math.abs

internal enum class MoFriend { Jonas, Lena, Mara, Sam }

/** The surrounding row supplies the label. Several portraits can share a clock without recomposing on every frame. */
@Composable
internal fun FriendPortrait(friend: MoFriend, modifier: Modifier, clock: FloatState = rememberMoClock()) {
    Canvas(modifier) { drawFriend(friend, clock.floatValue) }
}

internal fun DrawScope.drawFriend(friend: MoFriend, time: Float) {
    val unit = size.minDimension / 240f
    withTransform({
        translate((size.width - unit * 240f) / 2f, (size.height - unit * 240f) / 2f)
        scale(unit, unit, Offset.Zero)
    }) {
        oval(Offset(120f, 218f), 76f, 11f, MoShadow)
        when (friend) {
            MoFriend.Jonas -> jonas(time)
            MoFriend.Lena -> lena(time)
            MoFriend.Mara -> mara(time)
            MoFriend.Sam -> sam(time)
        }
    }
}

private fun DrawScope.jonas(t: Float) {
    val read = wave(t, 2.8f)
    oval(Offset(75f, 210f), 24f, 12f, MoPropGreenDark)
    oval(Offset(165f, 210f), 24f, 12f, MoPropGreenDark)
    translate(top = -5f * pulse(t, 3f)) {
        rotate(6f * wave(t, 3f), Offset(120f, 68f)) {
            drawPath(Path().apply {
                moveTo(121f, 68f)
                cubicTo(77f, 68f, 63f, 48f, 58f, 24f)
                cubicTo(94f, 19f, 116f, 32f, 121f, 68f)
                cubicTo(125f, 25f, 155f, 15f, 192f, 17f)
                cubicTo(188f, 51f, 166f, 72f, 121f, 68f)
                close()
            }, MoPropGreen)
            curve(Offset(120f, 76f), Offset(126f, 49f), Offset(161f, 34f), MoPropGreenDark, 10f)
        }
        oval(Offset(120f, 140f), 87f, 78f, MoPropGreenDark)
        oval(Offset(120f, 131f), 87f, 76f, MoPropGreen)
        oval(Offset(120f, 142f), 73f, 60f, MoPropLeaf)
        curve(Offset(61f, 94f), Offset(66f, 83f), Offset(84f, 77f), MoPropMint, 10f)
        friendFace(Offset(120f, 113f), t, MoMouth.Smile(), Offset(0.7f * read, 0.6f))
    }
    rotate(3f * read, Offset(120f, 188f)) {
        shape(MoPropRedDark, 50f to 151f, 120f to 168f, 190f to 151f, 190f to 200f, 120f to 218f, 50f to 200f)
        shape(MoPaper, 59f to 146f, 106f to 153f, 120f to 166f, 134f to 153f, 181f to 146f, 181f to 192f, 120f to 208f, 59f to 192f)
        shape(MoPropRed, 52f to 157f, 120f to 173f, 188f to 157f, 188f to 196f, 120f to 213f, 52f to 196f)
        limb(Offset(120f, 173f), Offset(120f, 214f), MoPropRedDark, 7f)
        drawCircle(MoPropGreen, 16f, Offset(54f, 182f))
        drawCircle(MoPropGreen, 16f, Offset(186f, 182f))
    }
}

private fun DrawScope.lena(t: Float) {
    val nod = pulse(t, 3.6f)
    oval(Offset(76f, 211f), 23f, 11f, MoPropBlueDark)
    oval(Offset(154f, 211f), 23f, 11f, MoPropBlueDark)
    translate(top = 5f * nod) {
        chunk(Offset(109f, 153f), 173f, 99f, MoPropBlue, MoPropBlueDark, 49f, 11f)
        drawCircle(MoPropBlue, 51f, Offset(69f, 113f))
        drawCircle(MoPropBlue, 61f, Offset(113f, 86f))
        drawCircle(MoPropBlue, 46f, Offset(159f, 111f))
        oval(Offset(111f, 135f), 76f, 57f, MoPropSky)
        curve(Offset(81f, 56f), Offset(90f, 43f), Offset(111f, 42f), MoEyeWhite, 10f)
        limb(Offset(82f, 118f), Offset(141f, 118f), MoPropNavy, 10f)
        for (x in listOf(81f, 141f)) {
            drawCircle(MoPropNavy, 30f, Offset(x, 121f))
            drawCircle(MoPropSky, 24f, Offset(x, 121f))
        }
        friendFace(Offset(111f, 121f), t + 0.8f, MoMouth.Grin(0.56f), Offset(0.65f * nod, -0.5f * nod))
        oval(Offset(39f, 174f), 21f, 15f, MoPropBlueDark)
        rotate(15f + 11f * wave(t, 3.6f), Offset(191f, 166f)) {
            block(Offset(191f, 153f), 23f, 86f, MoPropGold, 4f)
            block(Offset(191f, 195f), 23f, 20f, MoPropPink, 5f)
            block(Offset(191f, 183f), 25f, 10f, MoPaper, 2f)
            shape(MoPropSand, 182f to 110f, 191f to 83f, 200f to 110f)
            shape(MoInk, 188f to 92f, 191f to 83f, 194f to 92f)
        }
        drawCircle(MoPropBlue, 17f, Offset(184f, 165f))
    }
}

private fun DrawScope.mara(t: Float) {
    val beat = wave(t, 2.4f)
    val sing = pulse(t, 1.2f)
    oval(Offset(81f, 211f), 22f, 11f, MoPropPurpleDark)
    oval(Offset(151f, 211f - 10f * sing), 22f, 11f, MoPropPurpleDark)
    rotate(7f * beat, Offset(115f, 199f)) {
        translate(top = -7f * sing) {
            oval(Offset(115f, 127f), 84f, 80f, MoPropPurpleDark)
            oval(Offset(115f, 120f), 83f, 78f, MoPropPurple)
            oval(Offset(115f, 141f), 67f, 52f, MoPropPink)
            curve(Offset(70f, 76f), Offset(77f, 66f), Offset(96f, 61f), MoGloss, 9f)
            friendFace(Offset(115f, 123f), t + 1.6f, MoMouth.Grin(0.4f + 0.6f * sing))
            curve(Offset(31f, 137f), Offset(30f, 36f), Offset(115f, 36f), MoPropGold, 13f)
            curve(Offset(115f, 36f), Offset(200f, 36f), Offset(199f, 137f), MoPropGold, 13f)
            for (x in listOf(34f, 196f)) {
                chunk(Offset(x, 135f), 37f, 65f, MoPropGold, MoPropGoldDark, 17f)
                block(Offset(x, 132f), 15f, 41f, MoPropMoon, 8f)
            }
        }
    }
    translate(9f * beat, -10f * sing) {
        oval(Offset(186f, 60f), 13f, 10f, MoPaper)
        limb(Offset(195f, 59f), Offset(195f, 28f), MoPaper, 8f)
        limb(Offset(195f, 28f), Offset(214f, 34f), MoPaper, 9f)
    }
}

private fun DrawScope.sam(t: Float) {
    val stride = wave(t + 0.21f, 1.2f)
    val lift = 10f * abs(stride)
    for (side in listOf(-1f, 1f)) {
        val foot = Offset(120f + side * (42f + 10f * stride), 209f - 19f * (side * stride).coerceAtLeast(0f))
        limb(Offset(120f + side * 24f, 170f - lift), foot, MoPropGoldDark, 21f)
        chunk(foot, 43f, 21f, MoEyeWhite, MoPropRed, 12f, 7f)
    }
    translate(top = -lift) {
        rotate(8f * stride, Offset(66f, 83f)) {
            shape(MoPropRedDark, 64f to 77f, 10f to 57f, 24f to 85f, 12f to 101f, 66f to 87f)
        }
        oval(Offset(126f, 122f), 81f, 80f, MoPropGoldDark)
        oval(Offset(126f, 112f), 82f, 79f, MoPropGold)
        oval(Offset(135f, 132f), 66f, 53f, MoPropYellow)
        curve(Offset(86f, 60f), Offset(97f, 49f), Offset(115f, 49f), MoPropMoon, 10f)
        curve(Offset(55f, 79f), Offset(125f, 63f), Offset(195f, 79f), MoPropRed, 27f)
        curve(Offset(51f, 76f), Offset(125f, 60f), Offset(199f, 76f), MoPaper, 7f)
        friendFace(Offset(136f, 121f), t + 2.4f, MoMouth.Grin(0.84f), Offset(0.6f, 0f))
        limb(Offset(64f, 147f), Offset(45f + 15f * stride, 162f - 17f * stride), MoPropGoldDark, 28f)
        limb(Offset(185f, 155f), Offset(200f - 15f * stride, 141f + 17f * stride), MoPropYellow, 30f)
    }
}
