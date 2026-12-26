package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.ui.LocalPaneSplit
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonLabel
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RouteRecording
import de.nicolasmahn.momentum.domain.activity.route.SpeedBars
import de.nicolasmahn.momentum.domain.activity.route.kilometersPerHour
import de.nicolasmahn.momentum.domain.activity.route.kilometersPerHourAt
import de.nicolasmahn.momentum.domain.activity.route.secondsPerKilometer
import kotlinx.coroutines.delay

/**
 * The recording under way, in place of the form while it lasts: what it is of, its distance and
 * the time it has run large, how fast under them, the route so far on the map, and what can be
 * done with it. The clock is a stopwatch: it runs from its start and stands only while paused.
 *
 * A recording waits a few seconds before it starts, so the phone finds GPS first. Until then the
 * map's place holds the countdown, with Start now and Cancel, and the buttons under it wait: the
 * countdown's own buttons stand where a tap a moment too late lands on the map, which takes none,
 * and never on Pause or Finish. Pause and Resume share one place, so the buttons never move under the thumb;
 * Finish, the end of it all, is the one wide button under them.
 * Discard is the two-step remove every removal is. [message] says what the person must do for the
 * recording to measure, such as allow location, in the reserved line under the buttons.
 */
@Composable
internal fun RoutePanel(
    recording: RouteRecording,
    activityLabel: String,
    unit: DistanceUnit,
    lastFixMillis: Long?,
    message: String?,
    /** Every line [message] may be, so the reserved space fits the longest. */
    reservedMessages: List<String> = emptyList(),
    onStartNow: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The clock moves every second while the recording runs; the route itself changes only when a point is kept.
    // A start moved to now ("Start now") is read at once, not at the next whole second.
    val now by produceState(System.currentTimeMillis(), recording.paused, recording.startedAtMillis) {
        while (!recording.paused) {
            value = System.currentTimeMillis()
            delay(1_000L - value % 1_000L)
        }
        value = System.currentTimeMillis()
    }
    val route = recording.route
    val searching = !recording.paused && (lastFixMillis == null || now - lastFixMillis > SearchingAfterMillis)
    val starting = !recording.paused && !recording.hasStarted(now)
    val colors = LocalViewColors.current

    MomentumPanes(
        modifier = modifier.testTag("activity_route_panel"),
        spacing = 12.dp,
        verticalPadding = 12.dp,
        leading = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // On a shallow tabletop, the numbers and the map can share the space above the hinge.
                val beside = LocalPaneSplit.current?.sideBySide == false && maxWidth >= 248.dp * 2 + 12.dp
                val mapWidth = if (beside) (maxWidth - 12.dp) / 2 else maxWidth
                FlowRow(
                    maxItemsInEachRow = if (beside) 2 else 1,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // A shorter status must not move Pause under a tap as the countdown ends.
                        val paused = stringResource(R.string.activity_route_paused, activityLabel)
                        val looking = stringResource(R.string.activity_route_searching, activityLabel)
                        val ready = stringResource(R.string.activity_route_ready, activityLabel)
                        val running = stringResource(R.string.activity_route_recording, activityLabel)
                        ReservedMessage(
                            text = when {
                                recording.paused -> paused
                                searching -> looking
                                starting -> ready
                                else -> running
                            },
                            reserving = listOf(paused, looking, ready, running),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.label,
                            testTag = "activity_route_state",
                            announced = false,
                        )
                        RouteNumbers(route = route, seconds = recording.runSeconds(now), nowSecondsIn = recording.secondsIn(now), unit = unit)
                    }
                    if (starting) {
                        RouteCountdown(
                            seconds = recording.secondsToStart(now),
                            onStartNow = onStartNow,
                            onCancel = onDiscard,
                            width = mapWidth,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        RouteMap(route = route, finished = false, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MomentumButton(
                onClick = if (recording.paused) onResume else onPause,
                variant = MomentumButtonVariant.Secondary,
                modifier = Modifier.weight(1f),
                enabled = !starting,
                testTag = "activity_route_pause",
                contentPadding = RecordingActionPadding,
            ) {
                MomentumButtonLabel(stringResource(if (recording.paused) R.string.activity_route_resume else R.string.activity_route_pause))
            }
            MomentumRemoveButton(
                description = stringResource(R.string.activity_route_discard),
                onRemove = onDiscard,
                testTag = "activity_route_discard",
                resetKey = recording.startedAtMillis,
                enabled = !starting,
            )
        }
        // A row of its own: in German or at a large font, half a row breaks the word.
        MomentumButton(
            text = stringResource(R.string.activity_route_finish),
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth(),
            enabled = !starting,
            testTag = "activity_route_finish",
        )
        ReservedMessage(text = message, testTag = "activity_route_message", reserving = reservedMessages)
        // Last on the page, in the room under the buttons. It stands from the start and fills from
        // the left, a bar for every stretch of the clock, so a recording is seen to run while the
        // person stands and nothing moves when the first bar comes.
        RouteSpeedBars(route.speedBars(seconds = recording.runSeconds(now)) ?: SpeedBars.None, unit, slots = SpeedBars.Most)
    }
}

/**
 * The seconds before a recording starts, in the map's place and of its [height]: how many are
 * left, and the two ways out of waiting, Start now and Cancel, which lets go of the recording.
 */
@Composable
private fun RouteCountdown(
    seconds: Long,
    onStartNow: () -> Unit,
    onCancel: () -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
) {
    val cancel = stringResource(R.string.activity_route_cancel)
    val startNow = stringResource(R.string.activity_route_start_now)
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val density = LocalDensity.current
    val widest = with(density) {
        maxOf(measurer.measure(cancel, label).size.width, measurer.measure(startNow, label).size.width).toDp()
    }
    val edge = 12.dp
    val gap = 12.dp
    val stackActions = (width - edge * 2 - gap) / 2 < widest + RecordingActionInset * 2
    val compact = stackActions || density.fontScale > 1.5f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = edge, vertical = if (compact) 6.dp else 16.dp)
            .testTag("activity_route_countdown"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // One element for TalkBack: "Starts in 8".
        FlowRow(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            maxItemsInEachRow = if (compact) 2 else 1,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.activity_route_starts_in),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = seconds.toString(),
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (stackActions) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MomentumButton(
                onClick = onCancel,
                variant = MomentumButtonVariant.Secondary,
                modifier = Modifier.weight(1f),
                testTag = "activity_route_cancel",
                contentPadding = RecordingActionPadding,
            ) { MomentumButtonLabel(cancel) }
            MomentumButton(
                onClick = onStartNow,
                modifier = Modifier.weight(1f),
                testTag = "activity_route_start_now",
                contentPadding = RecordingActionPadding,
            ) { MomentumButtonLabel(startNow) }
        }
    }
}

private val RecordingActionInset = 8.dp
private val RecordingActionPadding = PaddingValues(horizontal = RecordingActionInset)

/**
 * A route's speed over its time as bars, under a line that says how long one bar stands for and,
 * once something moved, how fast the tallest was. Standing still is a gap. The bars are drawn in
 * the view's accent, as the route's line is. A finished route's bars fill the width; a recording
 * gives [slots], the most it may get, and fills them from the left.
 */
@Composable
internal fun RouteSpeedBars(bars: SpeedBars, unit: DistanceUnit, modifier: Modifier = Modifier, slots: Int = bars.kilometersPerHour.size) {
    val top = bars.top
    Column(modifier = modifier.fillMaxWidth().testTag("activity_route_bars"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (bars.sliceSeconds < 60) {
                    stringResource(R.string.activity_route_bars_seconds, bars.sliceSeconds.toInt())
                } else {
                    stringResource(R.string.activity_route_bars_minutes, (bars.sliceSeconds / 60).toInt())
                },
                modifier = Modifier.padding(end = 12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (top > 0.0) Text(
                text = stringResource(unit.words.barsTop, formatSpeed(top, unit, currentLocale())),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpeedBarsChart(bars.kilometersPerHour, slots = slots)
    }
}

/**
 * Speeds in a row as bars in the view's accent over a ground line, the fastest as tall as the
 * chart; one of 0 is a gap. The line stands with no bar on it too, so an empty chart reads as one
 * that waits. The bars share the width among [slots], which may be more than there are bars yet.
 */
@Composable
internal fun SpeedBarsChart(speeds: List<Double>, modifier: Modifier = Modifier, slots: Int = speeds.size) {
    val accent = LocalViewColors.current.accent
    val ground = MaterialTheme.colorScheme.outlineVariant
    val top = speeds.maxOrNull() ?: 0.0
    Canvas(modifier = modifier.fillMaxWidth().height(BarsHeight)) {
        drawLine(color = ground, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = GroundLine.toPx())
        if (top <= 0.0) return@Canvas
        val slot = size.width / maxOf(slots, speeds.size)
        val width = (slot * BarWidthFraction).coerceAtLeast(1f)
        val corner = CornerRadius(minOf(width / 2f, BarCorner.toPx()))
        speeds.forEachIndexed { index, speed ->
            if (speed <= 0.0) return@forEachIndexed
            // Even a slow slice stays visible as more than a hairline.
            val barHeight = (size.height * (speed / top).toFloat()).coerceAtLeast(MinimumBarHeight.toPx())
            drawRoundRect(
                color = accent,
                topLeft = Offset(slot * index + (slot - width) / 2f, size.height - barHeight),
                size = Size(width, barHeight),
                cornerRadius = corner,
            )
        }
    }
}

private val BarsHeight = 64.dp
private val BarCorner = 3.dp
private val MinimumBarHeight = 2.dp
private val GroundLine = 1.dp
private const val BarWidthFraction = 0.7f

/**
 * Whether the recording's page is open on the Activity screen. The app keeps it, since its banner
 * leads there from every screen and stands aside while the page shows.
 */
@Stable
internal class RecordingPage {
    var open by mutableStateOf(true)
}

/**
 * The way back to a recording, under the header of every screen but the recording's own page: a
 * strip in Activity's own color ([colors]), so one left running is seen wherever the person is
 * and not found hours later. It says what is recorded and whether it waits paused.
 */
@Composable
internal fun RecordingBanner(recording: RouteRecording, activityLabel: String, colors: ViewColors, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth().testTag("activity_route_banner"),
        color = colors.accent,
        contentColor = colors.onAccent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Rounded.LocationOn, contentDescription = null)
            Text(
                text = stringResource(if (recording.paused) R.string.activity_route_open_paused else R.string.activity_route_open, activityLabel),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * A recording's numbers, read at a glance mid-run: how far and for how long, large, and under them
 * how fast, each number under its name: now ([nowSecondsIn] on the route's clock), on average,
 * and as a pace.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RouteNumbers(route: Route, seconds: Long, nowSecondsIn: Long, unit: DistanceUnit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    Column(modifier = modifier.testTag("activity_route_numbers"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RouteHeadline(meters = route.distanceMeters, seconds = seconds, unit = unit)
        RouteStatRow(
            RouteStat(R.string.activity_route_stat_now, speedText(route.kilometersPerHourAt(nowSecondsIn), unit)),
            RouteStat(R.string.activity_route_stat_average, speedText(route.kilometersPerHour(seconds), unit)),
            // It joins the row once the route went far enough for it to mean anything.
            RouteStat(unit.words.timePer, route.secondsPerKilometer(seconds)?.let { paceText(it, unit) }),
        )
    }
}

/** How far and for how long, large: side by side where they fit, else the time under the distance. */
@Composable
internal fun RouteHeadline(meters: Double, seconds: Long, unit: DistanceUnit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Text(
            text = stringResource(unit.words.distance, formatDistance(meters, unit, currentLocale())),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("activity_route_distance"),
        )
        Text(
            text = formatClock(seconds),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("activity_route_time"),
        )
    }
}

/**
 * How fast a finished route was, each number under its name: the time a kilometre took, on
 * average, and its fastest whole kilometre, which evens out what GPS is off by for a moment. One
 * a route too short cannot say is left out.
 */
@Composable
internal fun RouteStats(recorded: RecordedRoute, unit: DistanceUnit, modifier: Modifier = Modifier) {
    RouteStatRow(
        RouteStat(unit.words.timePer, recorded.secondsPerKilometer?.let { paceText(it, unit) }),
        RouteStat(R.string.activity_route_stat_average, speedText(recorded.route.kilometersPerHour(), unit)),
        RouteStat(unit.words.fastestOne, recorded.fastestSeconds(1, unit)?.let { stringResource(R.string.activity_route_pace, formatClock(it)) }),
        modifier = modifier,
    )
}

/** One number of a route under the word that says what it is; without a [value] it is not shown. */
private class RouteStat(@param:StringRes val label: Int, val value: String?)

/** Numbers side by side, each under its name; at a large font the last ones go to a second line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RouteStatRow(vararg stats: RouteStat, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.testTag("activity_route_stats"),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        stats.forEach { stat ->
            val value = stat.value ?: return@forEach
            // One element for TalkBack: "Average, 10.8 km/h".
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = stringResource(stat.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun speedText(kilometersPerHour: Double, unit: DistanceUnit): String =
    stringResource(unit.words.speed, formatSpeed(kilometersPerHour, unit, currentLocale()))

@Composable
private fun paceText(secondsPerKilometer: Long, unit: DistanceUnit): String =
    stringResource(R.string.activity_route_pace, formatClock(secondsPer(unit, secondsPerKilometer)))

/** Without a fix for this long the phone is looking for satellites again, under a roof or in a tunnel. */
private const val SearchingAfterMillis = 15_000L
