package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.feature.logactivity.route.RouteBetaPill
import de.nicolasmahn.momentum.feature.logactivity.route.RouteExample
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecordingService

/**
 * In the picker an existing routine opens its editor. In that editor its days are already visible.
 * Where [onRecordRoute] is given, the activity can be recorded with GPS: a switch as the duration's
 * is, marked as beta, and while it is on, the pictures a recording gives under it. The switch is
 * tagged `<testTag>_route` and the pictures `<testTag>_route_example`.
 */
@Composable
internal fun ActivityOptions(
    activity: ListedActivity,
    logsDuration: Boolean,
    onDurationChange: (Boolean) -> Unit,
    onAddRoutine: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    toFix: Boolean = false,
    onRecordRoute: ((Boolean) -> Unit)? = null,
) {
    val routine = activity.routine?.takeIf { it.isOffered }
    val editLabel = when {
        toFix -> stringResource(R.string.activity_settings_to_fix)
        routine != null -> routineSummary(routine.retainedDays.size)
        else -> null
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onEdit != null && editLabel != null) {
            ActivityOptionButton(
                activity = activity,
                label = editLabel,
                testTag = "${testTag}_routine",
                onClick = onEdit,
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        } else if (editLabel == null) {
            ActivityOptionButton(
                activity = activity,
                label = stringResource(R.string.activity_settings_add_routine),
                testTag = if (onEdit == null) "${testTag}_add_routine" else "${testTag}_routine",
                onClick = onAddRoutine,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
            }
        }
        ActivityOptionButton(
            activity = activity,
            label = stringResource(R.string.activity_settings_logs_duration),
            testTag = "${testTag}_logs_duration",
            onClick = { onDurationChange(!logsDuration) },
            checked = logsDuration,
        ) {
            Switch(checked = logsDuration, onCheckedChange = null)
        }
        if (onRecordRoute != null) {
            ActivityOptionButton(
                activity = activity,
                label = stringResource(R.string.activity_settings_route),
                spokenLabel = stringResource(R.string.activity_settings_route_beta),
                testTag = "${testTag}_route",
                onClick = { onRecordRoute(!activity.recordsRoute) },
                checked = activity.recordsRoute,
                beta = true,
            ) {
                Switch(checked = activity.recordsRoute, onCheckedChange = null)
            }
            // Drawn, on a ground of its own as a chart has: the page asks the map server for nothing.
            if (activity.recordsRoute) MomentumCard(Modifier.fillMaxWidth()) {
                RouteExample(modifier = Modifier.padding(12.dp), testTag = "${testTag}_route_example")
            }
        }
    }
}

/** What switches GPS recording for [activityId] in [draft]; null on a phone without GPS, which offers no recording. */
@Composable
internal fun routeSwitch(draft: ActivitySettingsDraft, activityId: String): ((Boolean) -> Unit)? =
    if (RouteRecordingService.phoneHasGps(LocalContext.current)) ({ on -> draft.recordRoute(activityId, on) }) else null

@Composable
private fun ActivityOptionButton(
    activity: ListedActivity,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    checked: Boolean? = null,
    spokenLabel: String = label,
    beta: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    val spoken = stringResource(R.string.builtin_activity_action, activity.label, spokenLabel)
    MomentumButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        variant = MomentumButtonVariant.Secondary,
        testTag = testTag,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        faceModifier = Modifier.semantics {
            contentDescription = spoken
            if (checked != null) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
        },
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
            if (beta) RouteBetaPill()
        }
        trailing()
    }
}
