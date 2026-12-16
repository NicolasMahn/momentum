package de.nicolasmahn.momentum.feature.logactivity

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonDefaults
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumPopOut
import de.nicolasmahn.momentum.core.ui.MomentumPopOutGroup
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.core.ui.MomentumCardDefaults
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.feature.logactivity.gym.formatExerciseSets
import de.nicolasmahn.momentum.feature.logactivity.route.RouteMap
import de.nicolasmahn.momentum.feature.logactivity.route.RouteSpeedBars
import de.nicolasmahn.momentum.feature.logactivity.route.RouteStats

internal enum class ActivityFormField {
    Name,
    Duration,
    General,
}

internal data class ActivityFormMessage(
    @param:StringRes val text: Int,
    val errorField: ActivityFormField? = null,
)

/**
 * The screen's choices as one row of equal tiles that never scrolls, [TilesInARow] at most, at any
 * width and in any language: a long name wraps or is cut inside its tile. A shorter row keeps its
 * tiles the width of a full one, so Other stays where it is while activities come and go.
 */
@Composable
internal fun ActivityTileRow(
    tiles: List<ActivityMark>,
    configuration: ActivityConfiguration,
    selected: ActivityMark,
    onSelect: (ActivityMark) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_standard_choices"),
        horizontalArrangement = Arrangement.spacedBy(TileSpacing),
    ) {
        tiles.forEach { mark ->
            val look = configuration.lookOf(mark)
            StandardActivityCard(
                title = configuration.labelOf(mark).resolve(),
                icon = look.icon,
                iconContainerColor = look.containerColor,
                iconContentColor = look.contentColor,
                testTag = look.testTag,
                selected = mark == selected,
                onClick = { onSelect(mark) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(TilesInARow - tiles.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * What Other offers to pick: every activity without a tile, in rows of three, each in its own
 * icon and color. The chosen one is the one whose name the field below holds, so picking one
 * fills the field and typing a name is the same choice made by hand; nothing else is selected.
 */
@Composable
internal fun OtherActivityChoices(
    activities: List<ListedActivity>,
    configuration: ActivityConfiguration,
    chosenName: String,
    onChoose: (ListedActivity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosenKey = activityNameKey(chosenName)
    MomentumTileGrid(items = activities, columns = OtherColumns, modifier = modifier.testTag("activity_other_choices")) { activity, tileModifier ->
        val look = configuration.lookOf(ActivityMark.Listed(activity.id))
        MomentumChoiceTile(
            label = activity.label,
            selected = activityNameKey(activity.label) == chosenKey,
            onClick = { onChoose(activity) },
            modifier = tileModifier,
            icon = look.icon,
            accent = look.containerColor,
            testTag = "activity_other_${activity.id}",
        )
    }
}

/**
 * The name under Other's tiles: what a tile above put there, or a new activity typed by hand. The
 * error speaks in the one reserved line under the Save button; a supporting line here would only
 * wedge blank space above it.
 */
@Composable
internal fun ActivityNameField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_name"),
        label = { Text(stringResource(R.string.activity_name_label)) },
        placeholder = { Text(stringResource(R.string.activity_name_placeholder)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        isError = isError,
    )
}

private val TileSpacing = 4.dp
private const val OtherColumns = 3

@Composable
internal fun StandardActivityCard(
    title: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    testTag: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MomentumCard(
        onClick = onClick,
        modifier = modifier.height(112.dp),
        selected = selected,
        // The whole edge takes the activity's own color, so the choice reads as that activity.
        selectedColors = MomentumCardDefaults.selectedColors(accent = iconContainerColor),
        role = Role.RadioButton,
        testTag = testTag,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // One vivid thing at a time: eight filled wells side by side turn the row into noise,
            // so only the chosen activity floods its well. The rest still name their color, in ink.
            IconContainer(
                icon = icon,
                contentDescription = null,
                containerColor = if (selected) {
                    iconContainerColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (selected) iconContentColor else iconContainerColor,
                containerSize = 48.dp,
                iconSize = 34.dp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            // Two lines, hyphenated, so a long name is read rather than cut; the tile's height is
            // fixed, so a wrapped name moves nothing beside or below the row.
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(hyphens = Hyphens.Auto),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IconContainer(
    icon: ImageVector,
    contentDescription: String?,
    containerColor: Color,
    contentColor: Color,
    containerSize: Dp = 42.dp,
    iconSize: Dp = 22.dp,
) {
    Surface(
        modifier = Modifier.size(containerSize),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * One way today's log of an activity begins, as the pressable card they all share, so a routine's
 * day and a route recording stand alike: a [badge] in the thing's own color, its [title] with a
 * [pill] beside it where it has something to say, what it holds in a [line], and a [detail] under
 * that, which may instead say what stands in its way ([detailIsWarning]). A card that is one
 * choice of several says so with [selected]. Several stand [LogStartCardSpacing] apart.
 */
@Composable
internal fun LogStartCard(
    title: String,
    line: String,
    detail: String,
    badgeColor: Color,
    badgeContentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    detailIsWarning: Boolean = false,
    selected: Boolean? = null,
    role: Role = Role.Button,
    pill: (@Composable () -> Unit)? = null,
    badge: @Composable () -> Unit,
) {
    MomentumCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        selected = selected,
        // A chosen one wears its own color.
        selectedColors = MomentumCardDefaults.selectedColors(accent = badgeColor),
        role = role,
        testTag = testTag,
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                color = badgeColor,
                contentColor = badgeContentColor,
            ) {
                Box(contentAlignment = Alignment.Center) { badge() }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    pill?.invoke()
                }
                Text(text = line, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = detail,
                    // What stands in the way is news when it appears, so TalkBack says it.
                    modifier = if (detailIsWarning) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (detailIsWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** How far apart the cards that begin a log stand, a routine's days and a recording alike. */
internal val LogStartCardSpacing = 14.dp

/**
 * What the chosen day holds. Every row carries its one act, remove, at the right, where the thumb
 * already is. A record is corrected by removing it and logging it again on its day; a gym session
 * opens again from its day on the plan. A gym session and a recorded route additionally unfold,
 * because the sets and the map are worth seeing and no other place shows them.
 */
@Composable
internal fun ActivityTimeline(
    items: List<ActivityTimelineItem>,
    configuration: ActivityConfiguration,
    dayLabel: String,
    expandedItemId: String?,
    onExpandedItemChange: (String?) -> Unit,
    onRemove: (ActivityTimelineItem) -> Boolean,
) {
    if (items.isEmpty()) return

    // One row is unfolded at a time, and Back folds it before it leaves the screen.
    MomentumPopOutGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity_timeline"),
        ) {
            // The list sits under a calendar of 28 days, so it has to say which one it is showing.
            Text(
                text = dayLabel,
                modifier = Modifier.testTag("activity_timeline_day"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            items.forEach { item ->
                ActivityTimelineRow(
                    item = item,
                    configuration = configuration,
                    expanded = item.id == expandedItemId,
                    onExpandedChange = { expanded ->
                        onExpandedItemChange(if (expanded) item.id else null)
                    },
                    onRemove = { onRemove(item) },
                )
            }
        }
    }
}

/**
 * Every entry is the same bare row on the background, whatever it holds: a ledge would promise a
 * press, and the row itself is not the pressable thing; its buttons are. One that unfolds has a
 * chevron in the slot the others leave empty, so the trash cans line up down the day, and while
 * it is unfolded it pops out of the page with what it shows ([MomentumPopOut]). Each row keeps
 * the pop-out's room, unfolding or not, so the rows stand evenly apart.
 */
@Composable
private fun ActivityTimelineRow(
    item: ActivityTimelineItem,
    configuration: ActivityConfiguration,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onRemove: () -> Boolean,
) {
    var removeError by remember(item.id) { mutableStateOf<Int?>(null) }
    val workout = item.source as? ActivityTimelineSource.Workout
    val route = (item.source as? ActivityTimelineSource.Logged)?.entry?.route
    val unfolds = workout != null || route != null
    val title = item.title.resolve()
    val motionEnabled = platformAnimationsEnabled()

    MomentumPopOut(open = unfolds && expanded, onClose = { onExpandedChange(false) }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity_timeline_item_${item.id}"),
        ) {
            TimelineRowHeader(item = item, configuration = configuration) {
                if (unfolds) {
                    QuietIconButton(
                        icon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        description = stringResource(
                            when {
                                route != null && expanded -> R.string.activity_entry_hide_route
                                route != null -> R.string.activity_entry_show_route
                                expanded -> R.string.activity_entry_hide_sets
                                else -> R.string.activity_entry_show_sets
                            },
                            title,
                        ),
                        onClick = {
                            removeError = null
                            onExpandedChange(!expanded)
                        },
                        testTag = "activity_entry_expand_${item.id}",
                    )
                } else {
                    // The empty slot is kept, so the button every row has stays in one column.
                    Spacer(modifier = Modifier.width(MomentumButtonDefaults.QuietMinHeight))
                }
                MomentumRemoveButton(
                    description = stringResource(R.string.activity_entry_remove, title),
                    onRemove = {
                        removeError = if (onRemove()) null else R.string.activity_entry_remove_failed
                    },
                    testTag = "activity_entry_remove_${item.id}",
                    resetKey = item.id,
                    variant = MomentumButtonVariant.Quiet,
                )
            }
            ReservedMessage(
                text = removeError?.let { stringResource(it) },
                testTag = "activity_entry_message_${item.id}",
            )
            if (unfolds) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (motionEnabled) expandVertically() + fadeIn() else EnterTransition.None,
                    exit = if (motionEnabled) shrinkVertically() + fadeOut() else ExitTransition.None,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("activity_timeline_detail_${item.id}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Indented under the row's text, not under its icon, so the sets and the
                        // speed read as the record's own detail; the map takes the whole width.
                        if (workout != null) Box(Modifier.padding(start = RowTextInset)) { WorkoutSetReview(workout, configuration.weightUnit) }
                        if (route != null) {
                            // How far and for how long stand in the row above; these say how fast.
                            RouteStats(route = route, unit = configuration.distanceUnit, modifier = Modifier.padding(start = RowTextInset))
                            RouteMap(route = route, finished = true, testTag = "activity_route_map_${item.id}")
                            // A run that never moved has no bars worth a chart.
                            route.speedBars()?.takeIf { it.top > 0.0 }?.let { RouteSpeedBars(it, configuration.distanceUnit) }
                        }
                    }
                }
            }
        }
    }
}

private val RowIconSize = 28.dp
private val RowSpacing = 8.dp
private val RowTextInset = RowIconSize + RowSpacing

@Composable
private fun TimelineRowHeader(
    item: ActivityTimelineItem,
    configuration: ActivityConfiguration,
    actions: @Composable RowScope.() -> Unit,
) {
    val look = configuration.lookOf(item.mark)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RowSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = look.icon,
            contentDescription = null,
            modifier = Modifier.size(RowIconSize),
            tint = look.containerColor,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title.resolve(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            item.detail?.resolve()?.takeIf { it.isNotBlank() }?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions()
    }
}

/** A chevron beside a trash can needs no caption, and a caption would not fit the row. */
@Composable
private fun QuietIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    testTag: String,
) {
    MomentumButton(
        onClick = onClick,
        modifier = Modifier.width(MomentumButtonDefaults.QuietMinHeight),
        variant = MomentumButtonVariant.Quiet,
        contentPadding = PaddingValues(0.dp),
        testTag = testTag,
        faceModifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

/**
 * What a finished workout logged: one line per exercise, its sets condensed by
 * [formatExerciseSets]. A line per set filled the screen for a four-exercise workout and said the
 * same load four times over.
 */
@Composable
private fun WorkoutSetReview(source: ActivityTimelineSource.Workout, unit: WeightUnit) {
    val loggedExercises = source.session.exerciseLogs.filter { it.sets.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        loggedExercises.forEach { exerciseLog ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workout_review_exercise_${exerciseLog.exerciseId}"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = source.exerciseLabels[exerciseLog.exerciseId] ?: exerciseLog.exerciseName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                )
                Text(
                    text = formatExerciseSets(exerciseLog.sets, unit).resolve(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
