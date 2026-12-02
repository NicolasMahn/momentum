package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * What recording a route gives, shown where GPS recording is added to an activity: the two
 * pictures a recorded run has, its line on a map and its speed as bars, of an invented run. It
 * carries no number, so nobody takes it for a record of theirs, and both pictures are drawings:
 * a settings page asks the map server for nothing. TalkBack is told what they show.
 */
@Composable
internal fun RouteExample(modifier: Modifier = Modifier, testTag: String = "activity_route_example") {
    val description = stringResource(R.string.activity_route_example)
    Column(
        modifier = modifier.fillMaxWidth().testTag(testTag).semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RouteSketch(modifier = Modifier.fillMaxWidth().height(SketchHeight))
        SpeedBarsChart(ExampleSpeeds)
    }
}

/**
 * The example's map: a few streets and the run along them in the view's accent, from its ring to
 * its flag, as [RouteMap] marks a finished route. Drawn, because it shows no place there is.
 */
@Composable
private fun RouteSketch(modifier: Modifier = Modifier) {
    val accent = LocalViewColors.current.accent
    val ground = MaterialTheme.colorScheme.background
    val streets = MaterialTheme.colorScheme.outlineVariant
    val flagColor = MaterialTheme.colorScheme.onSurface
    val flag = painterResource(R.drawable.ic_route_finish)
    Canvas(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(ground)) {
        // The town lies a little askew on the page, as towns do; the flag still stands upright.
        fun place(point: Offset): Offset {
            val x = (point.x - 0.5f) * size.width
            val y = (point.y - 0.5f) * size.height
            return Offset(center.x + x * SketchTiltCos - y * SketchTiltSin, center.y + x * SketchTiltSin + y * SketchTiltCos)
        }
        SketchStreets.forEach { street ->
            drawLine(color = streets, start = place(street.from), end = place(street.to), strokeWidth = street.width.toPx(), cap = StrokeCap.Round)
        }
        val line = Path().apply {
            ExamplePath.map(::place).forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
        }
        drawPath(
            path = line,
            color = accent,
            style = Stroke(
                width = RouteLineWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                // Nobody runs a square corner.
                pathEffect = PathEffect.cornerPathEffect(RouteCorner.toPx()),
            ),
        )
        val start = place(ExamplePath.first())
        drawCircle(color = ground, radius = StartRadius.toPx(), center = start)
        drawCircle(color = accent, radius = (StartRadius + StartRing / 2).toPx(), center = start, style = Stroke(width = StartRing.toPx()))
        // The foot of the flag's pole stands on the route's end.
        val end = place(ExamplePath.last())
        val flagSize = Size(flag.intrinsicSize.width, flag.intrinsicSize.height)
        translate(left = end.x, top = end.y - flagSize.height) {
            with(flag) { draw(size = flagSize, colorFilter = ColorFilter.tint(flagColor)) }
        }
    }
}

// Above the streets, which are built from them as this file loads.
private val SideStreetWidth = 2.dp
private val MainStreetWidth = 4.dp

/** A street of the sketch between two places on its page, where 0 to 1 is the page's width and its height. */
private class SketchStreet(val from: Offset, val to: Offset, val width: Dp = SideStreetWidth)

private fun across(y: Float, from: Float = -0.2f, to: Float = 1.2f, width: Dp = SideStreetWidth) = SketchStreet(Offset(from, y), Offset(to, y), width)

private fun down(x: Float, from: Float = -0.4f, to: Float = 1.4f, width: Dp = SideStreetWidth) = SketchStreet(Offset(x, from), Offset(x, to), width)

/** Drawn past the page on every side, so the tilt uncovers no bare corner. */
private val SketchStreets = listOf(
    across(-0.08f),
    across(0.22f),
    across(0.50f, width = MainStreetWidth),
    across(0.78f),
    across(1.08f),
    across(0.36f, from = 0.44f, to = 0.63f),
    across(0.64f, from = 0.08f, to = 0.27f),
    down(-0.08f),
    down(0.08f),
    down(0.27f),
    down(0.44f, width = MainStreetWidth),
    down(0.63f),
    down(0.80f),
    down(0.97f),
    down(0.36f, from = 0.50f, to = 0.78f),
    down(0.72f, from = 0.22f, to = 0.50f),
    down(0.18f, from = 0.22f, to = 0.50f),
)

/** The run, corner by corner along the sketch's streets: a loop that ends a few doors from where it began. */
private val ExamplePath = listOf(
    Offset(0.27f, 0.78f),
    Offset(0.63f, 0.78f),
    Offset(0.63f, 0.50f),
    Offset(0.80f, 0.50f),
    Offset(0.80f, 0.22f),
    Offset(0.44f, 0.22f),
    Offset(0.44f, 0.50f),
    Offset(0.08f, 0.50f),
    Offset(0.08f, 0.78f),
    Offset(0.16f, 0.78f),
)

/**
 * The example's bars: a jog that starts easy and picks up, breathes as it goes, and ends on a
 * sprint. Only their shape is shown, so what the speeds are in is of no matter.
 */
private val ExampleSpeeds = List(ExampleBars) { bar ->
    val part = (bar + 0.5) / ExampleBars
    2.4 + 0.6 * part + 0.45 * sin(2 * PI * 3.2 * part) + 0.15 * sin(2 * PI * 9 * part + 1) + if (bar == ExampleBars - 1) 0.7 else 0.0
}

private const val ExampleBars = 16

private val SketchHeight = 150.dp

// The route's line and its start as the real map draws them (RouteMap's layers).
private val RouteLineWidth = 4.5.dp
private val RouteCorner = 7.dp
private val StartRadius = 5.dp
private val StartRing = 3.dp

/** Seven degrees, up to the right. */
private const val SketchTiltSin = -0.122f
private const val SketchTiltCos = 0.993f
