package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.shape
import kotlin.math.abs

internal val BookCovers = listOf(MoPropBlueDark, MoPropPurpleDark, MoPropTealDark)

/** How far the middle of the book on its stand is above the floor. */
internal const val BOOK_UP = 55f

/** How wide one of its pages is. */
internal const val BOOK_PAGE = 43f

/** The stand his picture book has, under a book with its middle at [spine]. */
internal fun DrawScope.bookStand(spine: Offset) {
    block(spine + Offset(0f, 32f), 12f, 43f, MoPropWoodDark)
    block(spine + Offset(0f, 52f), 58f, 6f, MoPropWoodDark)
}

/**
 * His picture book, open toward us with its middle at the origin. A closed one is a box with a
 * label on it: the two pages, one with a picture and one with lines, are what says book.
 */
internal fun DrawScope.openBook(cover: Color) {
    for (side in listOf(-1f, 1f)) withTransform({ scale(side, 1f, Offset.Zero) }) {
        shape(cover, 0f to -16f, 46f to -26f, 49f to 17f, 0f to 26f)
        shape(MoPropCream, 0f to -20f, BOOK_PAGE to -27f, 46f to 12f, 0f to 21f)
    }
    for (side in listOf(-1f, 1f)) printed(Offset(side * BOOK_PAGE, -20f))
}

/**
 * What is printed on the leaf whose free corner is at [edge]: a picture on the left of the book
 * and lines on the right, which is what makes it a book and not a painting on an easel.
 */
internal fun DrawScope.printed(edge: Offset) {
    val side = edge.x / BOOK_PAGE
    // Edge-on there is nothing of the page to see, and it comes into view as the leaf opens.
    val seen = ease((abs(side) - 0.1f) / 0.25f)
    if (seen == 0f) return
    fun at(across: Float, down: Float) = lerp(
        Offset(edge.x * across, -20f + (edge.y + 13f) * across),
        Offset((edge.x + 3f * side) * across, 21f + (edge.y + 11f) * across),
        down,
    )
    if (side > 0f) {
        for ((line, end) in listOf(0.86f, 0.80f, 0.86f, 0.52f).withIndex()) {
            val down = 0.22f + 0.19f * line
            limb(at(0.16f, down), at(end, down), MoPropGrey.copy(alpha = seen), 3.5f)
        }
        return
    }
    fun area(colour: Color, vararg corners: Pair<Float, Float>) = drawPath(
        Path().apply {
            corners.forEachIndexed { index, (across, down) ->
                val corner = at(across, down)
                if (index == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
            }
            close()
        },
        colour.copy(alpha = seen),
    )
    area(MoPropSky, 0.12f to 0.14f, 0.88f to 0.14f, 0.88f to 0.84f, 0.12f to 0.84f)
    oval(at(0.62f, 0.36f), -7f * side, 7f, MoPropYellow.copy(alpha = seen))
    area(MoPropGrass, 0.12f to 0.70f, 0.38f to 0.52f, 0.62f to 0.66f, 0.88f to 0.60f, 0.88f to 0.84f, 0.12f to 0.84f)
}
