package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MiniBars
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.ValueBar
import de.nicolasmahn.momentum.core.ui.ValueBars
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RouteSplit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToLong

/**
 * One recorded route: how far and for how long, how that sits beside the recording before it,
 * where it went, and how each kilometre went. Finishing a recording opens it, and so does every
 * place that lists one.
 */
@Composable
internal fun RoutePage(
    state: AppState,
    recorded: RecordedRoute,
    /** Removes the recording and leaves the page; false where that could not be stored. */
    onRemove: () -> Boolean,
    onOpenActivity: () -> Unit,
    /** Closes a recording that was just finished; null where the page was opened to look at one. */
    onDone: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val rules = state.activityRules
    val unit = rules.distanceUnit
    val locale = currentLocale()
    val entry = recorded.entry
    val label = rules.activityLabel(entry.activityId, entry.name)
    val comparison = remember(state.activityEntries, recorded, unit) { state.comparisonOf(recorded, unit) }
    val all = remember(state.activityEntries, entry.activityId) { state.recordedRoutesOf(entry.activityId) }
    var removeFailed by remember(entry.id) { mutableStateOf(false) }

    MomentumPanes(
        modifier = modifier.testTag("route_page"),
        verticalPadding = 12.dp,
        spacing = 18.dp,
        leading = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = dateText(entry.dateKey).resolve(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MomentumRemoveButton(
                        description = stringResource(R.string.activity_entry_remove, label),
                        onRemove = { removeFailed = !onRemove() },
                        testTag = "route_remove",
                        resetKey = entry.id,
                        variant = MomentumButtonVariant.Quiet,
                    )
                }
                RouteHeadline(meters = recorded.meters, seconds = recorded.seconds, unit = unit)
                ReservedMessage(
                    text = if (removeFailed) stringResource(R.string.activity_entry_remove_failed) else null,
                    testTag = "route_message",
                )
                when {
                    comparison != null -> {
                        Text(
                            text = comparison.text().resolve(),
                            modifier = Modifier.testTag("route_comparison"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LocalViewColors.current.label,
                        )
                        Text(
                            text = comparison.reference().resolve(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // One too short to measure is no beginning to compare with either.
                    recorded.secondsPerKilometer != null -> Text(
                        text = stringResource(R.string.activity_route_first),
                        modifier = Modifier.testTag("route_first"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RouteStats(recorded = recorded, unit = unit)
            RouteMap(route = recorded.route, finished = true)
        },
    ) {
        RouteSplitBars(recorded.splits(unit), unit, locale)
        MomentumNumberCard(
            title = label,
            value = pluralStringResource(R.plurals.activity_route_recordings_since, all.size, all.size, dateText(all.last().entry.dateKey, DateStyle.DayMonth).resolve()),
            onClick = onOpenActivity,
            testTag = "route_open_activity",
            picture = { size -> MiniBars(all.take(RecentRecordings).reversed().map { it.meters }, LocalViewColors.current, size) },
        )
        if (onDone != null) {
            MomentumButton(text = stringResource(R.string.activity_route_done), onClick = onDone, modifier = Modifier.fillMaxWidth(), testTag = "route_done")
        }
    }
}

/**
 * How each kilometre or mile went, the last bar what was left at the end. A taller bar is a
 * faster one; the bars start a little below the slowest, or every one of them would look alike.
 */
@Composable
private fun RouteSplitBars(splits: List<RouteSplit>, unit: DistanceUnit, locale: Locale) {
    if (splits.none { it.meters >= unit.meters }) return
    // Rounded once: a mile's seconds by way of rounded seconds per kilometre would miss the fastest mile's by one.
    fun paceOf(split: RouteSplit) = formatClock((split.secondsPerKilometer * unit.meters / 1_000).roundToLong())
    fun nameOf(index: Int, split: RouteSplit) = if (split.meters < unit.meters) formatDistance(split.meters, unit, locale) else "${index + 1}"
    val spoken = splits.mapIndexed { index, split -> uiText(unit.words.split, nameOf(index, split), paceOf(split)) }.joinedBy(", ").resolve()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(unit.words.splits),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ValueBars(
            bars = splits.mapIndexed { index, split -> ValueBar(value = 1_000 / split.secondsPerKilometer, valueText = paceOf(split), label = nameOf(index, split)) },
            description = spoken,
            modifier = Modifier.testTag("route_splits"),
            height = 64.dp,
            floor = splits.minOf { 1_000 / it.secondsPerKilometer } * SlowestShare,
        )
    }
}

/** The shape of a route alone, small enough for a card: which run it was is often seen by it. */
@Composable
internal fun RouteOutline(route: Route, colors: ViewColors, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val points = route.points
        if (points.size < 2) return@Canvas
        val stroke = 2.5.dp.toPx()
        // A degree of longitude is shorter the further from the equator it is.
        val narrowing = cos(Math.toRadians(points.first().latitude))
        val west = points.minOf { it.longitude }
        val north = points.maxOf { it.latitude }
        val wide = (points.maxOf { it.longitude } - west) * narrowing
        val tall = north - points.minOf { it.latitude }
        val room = size.minDimension - stroke * 2
        val scale = if (maxOf(wide, tall) > 0.0) room / maxOf(wide, tall) else 0.0
        val inset = Offset((size.width - (wide * scale).toFloat()) / 2f, (size.height - (tall * scale).toFloat()) / 2f)
        val path = Path()
        route.stretches.forEach { stretch ->
            stretch.forEachIndexed { index, point ->
                val x = inset.x + ((point.longitude - west) * narrowing * scale).toFloat()
                val y = inset.y + ((north - point.latitude) * scale).toFloat()
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        drawPath(path, colors.accent, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** How much of the slowest split's speed lies under the bars' ground. */
private const val SlowestShare = 0.7
private const val RecentRecordings = 6
