package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A card that answers with a number and leads to the page behind it: whose number it is ([title]),
 * the number large, and beside it a small picture of how it came about. The words carry the
 * number, so the [picture] is silent, and gives its room to them at a very large font.
 */
@Composable
internal fun MomentumNumberCard(
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    identity: ViewIdentity? = null,
    /** One more line under the number, such as how it changed. */
    line: String? = null,
    picture: (@Composable (Modifier) -> Unit)? = null,
) {
    MomentumCard(onClick = onClick, modifier = modifier.fillMaxWidth(), testTag = testTag) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (identity != null) {
                Icon(imageVector = identity.icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = identity.colors.accent)
            }
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (line != null) Text(text = line, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (picture != null && LocalDensity.current.fontScale < PictureUpToFontScale) {
                Box(Modifier.clearAndSetSemantics { }) { picture(Modifier.size(width = PictureWidth, height = PictureHeight)) }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * How much of a goal was done, time after time: each bar is as full as its share, over a ground
 * that is the whole goal, so a full bar needs no number. Null is a time before anything was asked,
 * which is only a tick on the ground and never looks like nothing done.
 */
@Composable
internal fun GoalBars(shares: List<Float?>, colors: ViewColors, modifier: Modifier = Modifier) {
    val idle = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        if (shares.isEmpty()) return@Canvas
        val slot = size.width / shares.size
        val width = (slot * GoalBarFraction).coerceAtLeast(1f)
        val corner = CornerRadius(minOf(width / 2f, 4.dp.toPx()))
        shares.forEachIndexed { index, share ->
            val left = slot * index + (slot - width) / 2f
            fun bar(color: Color, height: Float) = drawRoundRect(color, Offset(left, size.height - height), Size(width, height), corner)
            if (share == null) return@forEachIndexed bar(idle, 3.dp.toPx())
            bar(colors.container, size.height)
            // Even a little of the goal stays visible as more than a hairline.
            if (share > 0f) bar(colors.accent, (size.height * share.coerceAtMost(1f)).coerceAtLeast(minOf(4.dp.toPx(), size.height)))
        }
    }
}

/** A share of a whole as a thin bar over the whole's ground. The number beside it says the same, so it is silent. */
@Composable
internal fun ShareBar(share: Float, color: Color, modifier: Modifier = Modifier, height: Dp = ShareBarHeight) {
    val ground = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(height)) {
        val corner = CornerRadius(size.height / 2f)
        drawRoundRect(ground, cornerRadius = corner)
        if (share > 0f) drawRoundRect(color, size = Size((size.width * share.coerceAtMost(1f)).coerceAtLeast(size.height), size.height), cornerRadius = corner)
    }
}

/** Values in a row as a small line over their own range; values that never change are a level line in the middle. */
@Composable
internal fun MiniLine(values: List<Double>, colors: ViewColors, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val stroke = 2.5.dp.toPx()
        val low = values.min()
        val range = values.max() - low
        val room = size.height - stroke * 2
        fun at(index: Int) = Offset(
            x = if (values.size == 1) size.width - stroke else stroke + (size.width - stroke * 2) * index / (values.size - 1),
            y = if (range == 0.0) size.height / 2f else stroke + room * (1f - ((values[index] - low) / range).toFloat()),
        )
        if (values.size == 1) {
            drawCircle(colors.accent, radius = stroke, center = at(0))
            return@Canvas
        }
        val path = Path().apply {
            moveTo(at(0).x, at(0).y)
            for (index in 1 until values.size) lineTo(at(index).x, at(index).y)
        }
        drawPath(path, colors.accent, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private const val PictureUpToFontScale = 1.5f
private const val GoalBarFraction = 0.72f
private val PictureWidth = 72.dp
private val PictureHeight = 32.dp
private val ShareBarHeight = 6.dp

/** The least width at which a card without an icon keeps every word of [values] whole beside its picture. */
@Composable
internal fun numberCardWidthWithPicture(values: List<String>): Dp =
    widestTextWidth(values.flatMap { it.split(' ') }, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) +
        14.dp + 8.dp + 12.dp * 2 + PictureWidth + 24.dp
