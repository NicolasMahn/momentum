package de.nicolasmahn.momentum.core.ui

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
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

/** A few amounts in a row as small bars, the tallest as tall as the picture; nothing at all is a tick on the ground. */
@Composable
internal fun MiniBars(values: List<Double>, colors: ViewColors, modifier: Modifier = Modifier) {
    val idle = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val top = values.maxOrNull()?.takeIf { it > 0.0 }
        val slot = size.width / values.size.coerceAtLeast(MiniSlots)
        val width = slot * 0.66f
        val corner = CornerRadius(minOf(width / 2f, 3.dp.toPx()))
        // Fewer than the picture has room for stand at its right end, where the newest always is.
        val from = size.width - slot * values.size
        values.forEachIndexed { index, value ->
            val height = if (top == null) 0f else (size.height * (value / top)).toFloat()
            val drawn = height.coerceAtLeast((if (value > 0.0) 4.dp else 2.dp).toPx())
            drawRoundRect(
                color = if (value > 0.0) colors.accent else idle,
                topLeft = Offset(from + slot * index + (slot - width) / 2f, size.height - drawn),
                size = Size(width, drawn),
                cornerRadius = corner,
            )
        }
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
private const val MiniSlots = 4
private val PictureWidth = 72.dp
private val PictureHeight = 32.dp
