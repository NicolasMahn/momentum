package de.nicolasmahn.momentum.feature.logactivity

import de.nicolasmahn.momentum.feature.logactivity.gym.countText
import de.nicolasmahn.momentum.core.ui.GoalBars
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.core.ui.MomentumCardDefaults
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.feature.logactivity.route.RouteOutline
import de.nicolasmahn.momentum.feature.logactivity.route.text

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
    /** The chosen tile, or null while nothing is chosen. */
    selected: ActivityMark?,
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
 * What the chosen day holds. A recorded route and a workout are cards, for each opens a page of
 * its own, which shows it, compares it and removes it. Anything else is a bare row with its one
 * act, remove, at the right, where the thumb already is; it is corrected by removing it and
 * logging it again on its day.
 */
@Composable
internal fun ActivityTimeline(
    items: List<ActivityTimelineItem>,
    configuration: ActivityConfiguration,
    dayLabel: String,
    onRemove: (ActivityTimelineItem) -> Boolean,
    onOpenRoute: (entryId: String) -> Unit,
    onOpenWorkout: (sessionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth().testTag("activity_timeline")) {
        // The list sits under a calendar of 28 days, so it has to say which one it is showing.
        Text(
            text = dayLabel,
            modifier = Modifier.testTag("activity_timeline_day"),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        items.forEach { item ->
            when (val source = item.source) {
                is ActivityTimelineSource.Logged -> ActivityTimelineRow(item = item, configuration = configuration, onRemove = { onRemove(item) })
                is ActivityTimelineSource.Recorded -> {
                    val identity = configuration.identityOf(source.recorded.entry.activityId)
                    MomentumNumberCard(
                        title = item.title.resolve(),
                        value = item.detail?.resolve().orEmpty(),
                        line = source.comparison?.text()?.resolve(),
                        onClick = { onOpenRoute(source.recorded.entry.id) },
                        testTag = "activity_open_route_${source.recorded.entry.id}",
                        modifier = Modifier.padding(vertical = 6.dp),
                        identity = identity,
                        picture = { size -> RouteOutline(source.recorded.route, identity.colors, size) },
                    )
                }
                is ActivityTimelineSource.Workout -> {
                    val identity = configuration.identityOf(source.session.activityId)
                    MomentumNumberCard(
                        title = item.title.resolve(),
                        value = source.exercises.countText().resolve(),
                        line = item.detail?.resolve(),
                        onClick = { onOpenWorkout(source.session.id) },
                        testTag = "activity_open_workout_${source.session.id}",
                        modifier = Modifier.padding(vertical = 6.dp),
                        identity = identity,
                        // One bar for each exercise, as full as its sets were done.
                        picture = { size -> GoalBars(source.exercises.map { it.share }, identity.colors, size) },
                    )
                }
            }
        }
    }
}

/** A bare row on the background: a ledge would promise a press, and only its button is pressable. */
@Composable
private fun ActivityTimelineRow(item: ActivityTimelineItem, configuration: ActivityConfiguration, onRemove: () -> Boolean) {
    var removeFailed by remember(item.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_timeline_item_${item.id}"),
    ) {
        TimelineRowHeader(item = item, configuration = configuration) {
            MomentumRemoveButton(
                description = stringResource(R.string.activity_entry_remove, item.title.resolve()),
                onRemove = { removeFailed = !onRemove() },
                testTag = "activity_entry_remove_${item.id}",
                resetKey = item.id,
                variant = MomentumButtonVariant.Quiet,
            )
        }
        ReservedMessage(
            text = if (removeFailed) stringResource(R.string.activity_entry_remove_failed) else null,
            testTag = "activity_entry_message_${item.id}",
        )
    }
}

private val RowIconSize = 28.dp
private val RowSpacing = 8.dp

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
