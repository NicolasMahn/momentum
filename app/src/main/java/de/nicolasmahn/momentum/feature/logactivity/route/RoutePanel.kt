package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RouteRecording
import de.nicolasmahn.momentum.domain.activity.route.kilometersPerHour
import de.nicolasmahn.momentum.domain.activity.route.kilometersPerHourAt
import de.nicolasmahn.momentum.domain.activity.route.topKilometersPerHour
import de.nicolasmahn.momentum.domain.activity.route.secondsPerKilometer
import kotlinx.coroutines.delay

/**
 * The recording under way, in place of the form while it lasts: what it is of, its distance and
 * the time it has run large, how fast under them, the route so far on the map, and what can be
 * done with it. The clock is a stopwatch: it runs from Start and stands only while paused. Pause and Resume share one place, so the buttons never move under the thumb;
 * Finish, the end of it all, is the one wide button under them.
 * Discard is the two-step remove every removal is. [message] says what the person must do for the
 * recording to measure, such as allow location, in the reserved line under the buttons.
 */
@Composable
internal fun RoutePanel(
    recording: RouteRecording,
    activityLabel: String,
    lastFixMillis: Long?,
    message: String?,
    /** Every line [message] may be, so the reserved space fits the longest. */
    reservedMessages: List<String> = emptyList(),
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The clock moves every second while the recording runs; the route itself changes only when a point is kept.
    val now by produceState(System.currentTimeMillis(), recording.paused) {
        while (!recording.paused) {
            value = System.currentTimeMillis()
            delay(1_000L - value % 1_000L)
        }
        value = System.currentTimeMillis()
    }
    val route = recording.route
    val searching = !recording.paused && (lastFixMillis == null || now - lastFixMillis > SearchingAfterMillis)
    val colors = LocalViewColors.current

    Column(modifier = modifier.fillMaxWidth().testTag("activity_route_panel"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = when {
                recording.paused -> stringResource(R.string.activity_route_paused, activityLabel)
                searching -> stringResource(R.string.activity_route_searching, activityLabel)
                else -> stringResource(R.string.activity_route_recording, activityLabel)
            },
            style = MaterialTheme.typography.titleMedium,
            color = colors.label,
            modifier = Modifier.testTag("activity_route_state"),
        )
        RouteNumbers(route = route, seconds = recording.runSeconds(now), nowSecondsIn = recording.secondsIn(now))
        RouteMap(route = route, finished = false)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MomentumButton(
                text = stringResource(if (recording.paused) R.string.activity_route_resume else R.string.activity_route_pause),
                onClick = if (recording.paused) onResume else onPause,
                variant = MomentumButtonVariant.Secondary,
                modifier = Modifier.weight(1f),
                testTag = "activity_route_pause",
            )
            MomentumRemoveButton(
                description = stringResource(R.string.activity_route_discard),
                onRemove = onDiscard,
                testTag = "activity_route_discard",
                resetKey = recording.startedAtMillis,
            )
        }
        // A row of its own: in German or at a large font, half a row breaks the word.
        MomentumButton(
            text = stringResource(R.string.activity_route_finish),
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth(),
            testTag = "activity_route_finish",
        )
        ReservedMessage(text = message, testTag = "activity_route_message", reserving = reservedMessages)
    }
}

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
internal fun RouteNumbers(route: Route, seconds: Long, nowSecondsIn: Long, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    Column(modifier = modifier.testTag("activity_route_numbers"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Side by side where they fit; a long run at a large font puts the time under the distance.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text(
                text = stringResource(R.string.activity_route_kilometers, formatKilometers(route.distanceMeters, locale)),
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
        RouteStatRow(
            RouteStat(R.string.activity_route_stat_now, speedText(route.kilometersPerHourAt(nowSecondsIn))),
            RouteStat(R.string.activity_route_stat_average, speedText(route.kilometersPerHour(seconds))),
            RouteStat(R.string.activity_route_stat_pace, paceText(route.secondsPerKilometer(seconds))),
        )
    }
}

/**
 * A finished route's speeds, each under its name: on average, as a pace, and at its fastest. How
 * far it went and for how long stand in its entry's row.
 */
@Composable
internal fun RouteStats(route: Route, modifier: Modifier = Modifier) {
    RouteStatRow(
        RouteStat(R.string.activity_route_stat_average, speedText(route.kilometersPerHour())),
        RouteStat(R.string.activity_route_stat_pace, paceText(route.secondsPerKilometer())),
        RouteStat(R.string.activity_route_stat_top, route.topKilometersPerHour()?.let { speedText(it) } ?: NotYet),
        modifier = modifier,
    )
}

/** One number of a route under the word that says what it is. */
private class RouteStat(@param:StringRes val label: Int, val value: String)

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
            // One element for TalkBack: "Average, 10.8 km/h".
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = stringResource(stat.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = stat.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun speedText(kilometersPerHour: Double): String = stringResource(R.string.activity_route_speed, formatSpeed(kilometersPerHour, currentLocale()))

/** A pace, or a dash before the route went far enough for one to mean anything. */
@Composable
private fun paceText(secondsPerKilometer: Long?): String =
    secondsPerKilometer?.let { stringResource(R.string.activity_route_pace, formatClock(it)) } ?: NotYet

private const val NotYet = "–"

/** Without a fix for this long the phone is looking for satellites again, under a roof or in a tunnel. */
private const val SearchingAfterMillis = 15_000L
