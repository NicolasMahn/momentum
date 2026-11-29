package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RouteRecording
import de.nicolasmahn.momentum.domain.activity.route.kilometersPerHour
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
        RouteNumbers(route = route, seconds = recording.runSeconds(now))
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
 * The way back to a recording whose page was closed, at the top of the Activity screen: the one
 * filled button there, since a recording left running must not be lost sight of. It says whether
 * the recording runs or waits paused, and of what.
 */
@Composable
internal fun RecordingBanner(recording: RouteRecording, activityLabel: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    MomentumButton(
        text = stringResource(if (recording.paused) R.string.activity_route_open_paused else R.string.activity_route_open, activityLabel),
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        icon = Icons.Rounded.LocationOn,
        testTag = "activity_route_banner",
    )
}

/**
 * A recording's numbers, read at a glance mid-run: how far and for how long, large, and under them
 * how fast.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RouteNumbers(route: Route, seconds: Long, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    Column(modifier = modifier.testTag("activity_route_numbers"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
        RouteSpeed(route = route, seconds = seconds)
    }
}

/**
 * How fast a route was over [seconds]: its speed, which a cyclist reads, and once it went far
 * enough to say, its pace, which a runner reads. The speed is there from the start, 0 while
 * nothing is covered, so the line never appears out of nowhere.
 */
@Composable
internal fun RouteSpeed(route: Route, modifier: Modifier = Modifier, seconds: Long = route.seconds) {
    val speed = formatSpeed(route.kilometersPerHour(seconds), currentLocale())
    val pace = route.secondsPerKilometer(seconds)
    Text(
        text = if (pace == null) {
            stringResource(R.string.activity_route_speed, speed)
        } else {
            stringResource(R.string.activity_route_speed_and_pace, speed, formatClock(pace))
        },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.testTag("activity_route_speed"),
    )
}

/** Without a fix for this long the phone is looking for satellites again, under a roof or in a tunnel. */
private const val SearchingAfterMillis = 15_000L
