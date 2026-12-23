package de.nicolasmahn.momentum.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import de.nicolasmahn.momentum.core.ui.LocalPaneSplit
import de.nicolasmahn.momentum.core.ui.PageWidth
import de.nicolasmahn.momentum.core.ui.firstPane
import de.nicolasmahn.momentum.core.ui.lastPane
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.core.ui.appPlaceViewColors
import de.nicolasmahn.momentum.core.ui.momentumScrollFades
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import de.nicolasmahn.momentum.feature.tracker.TrackerView
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel
import de.nicolasmahn.momentum.core.text.resolve
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.domain.mo.MoEvent
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.mo.MoAtHisBest
import de.nicolasmahn.momentum.feature.mo.MoBackfill
import de.nicolasmahn.momentum.feature.mo.MoEventTakeover
import de.nicolasmahn.momentum.feature.mo.MoLevelTakeover
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.feature.mo.MoLossTakeover
import de.nicolasmahn.momentum.feature.mo.MoHeader
import de.nicolasmahn.momentum.feature.mo.acts.MoScene

@Composable
internal fun HomeScreen(
    mood: MoMood,
    onOpenStreak: () -> Unit = {},
    moOverdue: Set<TrackerRef>,
    moScene: MoScene?,
    moEvent: MoEvent?,
    onMoEventDone: () -> Unit,
    celebrateMo: TrackerRef?,
    /** Which of an activity's acts a save plays today. */
    moSaveTurn: Int = 0,
    onMoCelebrated: () -> Unit,
    featureVisibility: FeatureVisibilitySettings,
    onLogActivity: () -> Unit,
    /** Activity's stored configuration, whose label and look its tile wears. */
    activity: ActivityConfiguration? = null,
    /** Substances' stored settings, whose name and look its tile wears. */
    substances: SubstanceSettings = SubstanceSettings(),
    trackers: List<TrackerView> = emptyList(),
    onOpenTracker: (TrackerRef) -> Unit = {},
    activityStatus: TrackerHomeStatus = TrackerHomeStatus.None,
    substanceStatus: TrackerHomeStatus = TrackerHomeStatus.None,
    onOpenSubstances: () -> Unit,
    /** Each view's picture of today, by its tracker. */
    pictures: Map<TrackerRef, HomeDayPicture> = emptyMap(),
    /** When each tracker's open parts are due today, as minutes since the habit day began; see [homeRowRank]. */
    dueMinutes: (TrackerRef) -> List<Int> = { emptyList() },
    /** Minutes since the habit day began, now. */
    nowMinute: Int = 0,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    onTrackNew: () -> Unit = {},
    createdTracker: TrackerRef? = null,
    onEditCreated: () -> Unit = {},
    backupPrompt: @Composable () -> Unit = {},
    /** Shares the streak as a picture, with Mo as [look] shows him. */
    onShareStreak: (MoLook) -> Unit = {},
    /** Hands the statistics export to the share sheet, for an agent to reason about. */
    onTalkToAgent: () -> Unit = {},
    /** The views whose miss broke a lost streak, offered to be filled in. */
    lossBackfills: List<MoBackfill> = emptyList(),
    pinnedTracker: TrackerRef? = null,
    onToggleHomePin: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val activityCards = if (featureVisibility.isVisible(DashboardFeature.Activity)) listOf(
        Launcher("home_log_activity", onLogActivity, { activity?.label ?: stringResource(AppDestination.Activity.label) }, { activity?.presentation() ?: AppDestination.Activity.viewIdentity() }, activityStatus, 0, ActivityTrackerRef),
    ) else emptyList()
    val trackerCards = trackers.filter { it.visible && it.usable }.map { view ->
        // Mo watches every bank that has an observation. One that came without, as an extension
        // module's may, is none of his tasks, so its standing in the streak speaks for it.
        val sharedStatus = mood.trackerProgress[view.ref]?.let { progress ->
            trackerHomeStatus(progress).let { if (it == TrackerHomeStatus.Done) TrackerHomeStatus.Kept else it }
        } ?: if (view.ref in mood.trackerOrder) TrackerHomeStatus.None else mood.streak.standings[view.ref]?.let { standing ->
            when {
                standing.keptToday -> TrackerHomeStatus.Kept
                standing.openToday -> TrackerHomeStatus.Open(0, 1)
                else -> TrackerHomeStatus.None
            }
        } ?: TrackerHomeStatus.None
        val status = view.homeStatus ?: sharedStatus
        Launcher("home_${view.tagName}", { onOpenTracker(view.ref) }, { view.label }, { view.identity() }, status, view.homeOrder, view.ref)
    }
    val substanceCards = if (featureVisibility.isVisible(DashboardFeature.Substances)) listOf(
        Launcher("home_substances", onOpenSubstances, { substances.viewLabel().resolve() }, { substances.viewIdentity() }, substanceStatus, 1000, SubstancesTrackerRef),
    ) else emptyList()
    val unsorted = (activityCards + trackerCards + substanceCards).sortedBy { it.order }
    // What is next comes first. The order is settled each time Home is shown, opened from a view or
    // brought back from the background, and kept while it stays in front, so no row moves under a
    // finger as a minute passes. The app returning stays on this same Home, so its start sorts too.
    var shown by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(Unit) {
        shown++
        onStopOrDispose {}
    }
    val order = remember(unsorted.map { it.ref }, shown, createdTracker) {
        unsorted.indices.sortedBy { index ->
            val row = unsorted[index]
            // Keep the new entry next to its Edit action on this visit, even on a long Home.
            if (row.ref == createdTracker) return@sortedBy -1
            val (group, minute) = homeRowRank(row.status, dueMinutes(row.ref), nowMinute)
            group.ordinal * MinutesInADay + minute
        }
    }

    val split = LocalPaneSplit.current
    val rowsScroll = rememberScrollState()

    @Composable
    fun Header(height: Dp, lift: Dp = 0.dp) {
        MoHeader(
            mood,
            moHeight = height.coerceAtLeast(0.dp),
            overdue = moOverdue,
            scene = moScene,
            celebrate = celebrateMo,
            saveTurn = moSaveTurn,
            onCelebrated = onMoCelebrated,
            onOpenStreak = onOpenStreak,
            lift = lift,
        )
    }

    @Composable
    fun Rows(modifier: Modifier) {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val compact = maxWidth < 288.dp
            val roomForNoticeIcons = maxWidth >= 220.dp * LocalDensity.current.fontScale
            Column(
                modifier = Modifier.fillMaxWidth()
                    .momentumScrollFades(rowsScroll, bleed = HomePadding)
                    .verticalScroll(rowsScroll),
                verticalArrangement = Arrangement.spacedBy(HomeRowDefaults.Gap, Alignment.CenterVertically),
            ) {
                order.forEach { index ->
                    val row = unsorted[index]
                    val identity = row.identity()
                    val title = row.title()
                    if (row.ref == createdTracker) CreatedNotice(title, roomForNoticeIcons, onEditCreated)
                    HomeRow(
                        title = title,
                        icon = identity.icon,
                        colors = identity.colors,
                        picture = pictures[row.ref] ?: HomeDayPicture.Empty,
                        status = row.status,
                        onClick = row.onClick,
                        testTag = row.testTag,
                        selected = pinnedTracker?.let { row.ref == it },
                        compact = compact,
                    )
                }
                backupPrompt()
                MomentumButton(
                    text = stringResource(R.string.settings_new),
                    onClick = onTrackNew,
                    variant = MomentumButtonVariant.Quiet,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_new",
                )
            }
        }
    }

    @Composable
    fun Places() {
        val pinned = pinnedTracker != null
        HomeBottomBar(
            onOpenStatistics = onOpenStatistics,
            onOpenSettings = onOpenSettings,
            pinned = pinned,
            onToggleHomePin = if (onToggleHomePin != null && order.isNotEmpty()) ({
                onToggleHomePin()
                if (!pinned) unsorted[order.first()].onClick()
            }) else null,
        )
    }

    Box(modifier.fillMaxSize()) {
        val page = Modifier.widthIn(max = PageWidth).fillMaxSize().padding(horizontal = HomePadding, vertical = 12.dp)
        if (split != null) {
            Box(Modifier.firstPane(split).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(page, verticalArrangement = Arrangement.spacedBy(HomeGap)) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) { Header(maxHeight - ScoreBarHeight) }
                    if (split.sideBySide) Places()
                }
            }
            Box(lastPane(split).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(page, verticalArrangement = Arrangement.spacedBy(HomeGap, Alignment.CenterVertically)) {
                    Rows(Modifier.weight(1f, fill = false))
                    if (!split.sideBySide) HomeBottomBar(onOpenStatistics, onOpenSettings)
                }
            }
        } else {
            BoxWithConstraints(page) {
                val share = when {
                    pinnedTracker != null -> 0.28f
                    maxWidth >= 560.dp -> 0.36f
                    else -> MoShare
                }
                val moHeight = (maxHeight * share - ScoreBarHeight)
                    .coerceAtLeast(if (pinnedTracker == null) MinimumMoHeight else 64.dp)
                    .coerceAtMost(maxHeight - ScoreBarHeight - BottomBarHeight - HomeRowDefaults.Height - HomeGap * 2)
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(HomeGap)) {
                    Header(moHeight, minOf(MoLift, moHeight.coerceAtLeast(0.dp) / 4))
                    Rows(Modifier.weight(1f).padding(top = RowsClearance))
                    Places()
                }
            }
        }
        // Drawn over all of Home, its padding included, and laid out by nothing, so Home itself never moves for it.
        when (moEvent) {
            null -> Unit
            is MoEvent.LevelReached -> MoLevelTakeover(
                arrival = moEvent.arrival,
                days = mood.streak.days,
                onShare = { onShareStreak(MoAtHisBest) },
                onDone = onMoEventDone,
            )
            // Whatever is chosen on it, the loss has been seen.
            is MoEvent.StreakLost -> MoLossTakeover(
                loss = moEvent.loss,
                backfills = lossBackfills.map { backfill -> MoBackfill(backfill.label, backfill.dateText) { onMoEventDone(); backfill.onOpen() } },
                onRestart = onMoEventDone,
                onStrategy = { onMoEventDone(); onOpenSettings() },
                onTalk = { onMoEventDone(); onTalkToAgent() },
            )
            else -> MoEventTakeover(moEvent, mood, onDone = onMoEventDone)
        }
    }
}

/**
 * The pin stays on Home as the tracker beside it changes. When space is tight the destination
 * icons give way to the labels, and the longer label gets a larger share of a narrow book page.
 */
@Composable
internal fun HomeBottomBar(
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    pinned: Boolean = false,
    onToggleHomePin: (() -> Unit)? = null,
) {
    val labels = listOf(AppDestination.Statistics, AppDestination.Settings).map { stringResource(it.label) }
    val labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    ViewTheme(appPlaceViewColors()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = if (onToggleHomePin == null) PlaceGap else 6.dp
            val pinSpace = if (onToggleHomePin == null) 0.dp else PinWidth + gap
            val labelRoom = (maxWidth - gap - pinSpace) / 2 - PlacePadding * 2 - PlaceIconSize - PlaceIconGap
            val widths = labels.map { measurer.measure(it, labelStyle, maxLines = 1).size.width }
            val icons = widths.max() <= with(LocalDensity.current) { labelRoom.roundToPx() }
            val compact = onToggleHomePin != null && !icons
            fun share(index: Int) = if (compact) widths[index].toFloat() else 1f
            Row(
                modifier = Modifier.fillMaxWidth().height(BottomBarHeight),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaceButton(
                    labels[0], labelStyle, AppDestination.Statistics.viewIdentity().icon.takeIf { icons },
                    onOpenStatistics, "home_statistics", Modifier.weight(share(0)), compact,
                )
                PlaceButton(
                    labels[1], labelStyle, AppDestination.Settings.viewIdentity().icon.takeIf { icons },
                    onOpenSettings, "home_settings", Modifier.weight(share(1)), compact,
                )
                if (onToggleHomePin != null) {
                    MomentumCard(
                        onClick = onToggleHomePin,
                        modifier = Modifier.size(PinWidth, BottomBarHeight),
                        selected = pinned,
                        role = Role.Switch,
                        testTag = "pin_home",
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = stringResource(if (pinned) R.string.app_unpin_home else R.string.app_pin_home),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceButton(
    label: String,
    labelStyle: TextStyle,
    icon: ImageVector?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier,
    compact: Boolean,
) {
    val padding = when {
        icon != null -> PlacePadding
        compact -> 4.dp
        else -> 6.dp
    }
    MomentumButton(
        onClick = onClick,
        modifier = modifier,
        variant = MomentumButtonVariant.Secondary,
        testTag = testTag,
        contentPadding = PaddingValues(horizontal = padding),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(PlaceIconSize))
            Spacer(Modifier.width(PlaceIconGap))
        }
        Text(
            text = label,
            style = labelStyle,
            autoSize = TextAutoSize.StepBased(
                minFontSize = HomeRowDefaults.minLabelSize(if (compact) 14.dp else 16.dp),
                maxFontSize = labelStyle.fontSize,
                stepSize = 0.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PlaceGap = 12.dp
private val PinWidth = 48.dp
private val PlacePadding = 12.dp
private val PlaceIconSize = 22.dp
private val PlaceIconGap = 8.dp

private const val MinutesInADay = 24 * 60

private val HomeGap = 12.dp
private val ScoreBarHeight = 56.dp
private val BottomBarHeight = 56.dp
private val MinimumMoHeight = 150.dp
private const val MoShare = 0.5f

/** Mo stands this much higher than his room would put him, closer under the score. */
private val MoLift = 32.dp

/** The room between Mo's floor and the first row. */
private val RowsClearance = 12.dp
private val HomePadding = 16.dp

private class Launcher(
    val testTag: String,
    val onClick: () -> Unit,
    val title: @Composable () -> String,
    val identity: @Composable () -> ViewIdentity,
    val status: TrackerHomeStatus,
    val order: Int,
    val ref: TrackerRef,
)

@Composable
private fun CreatedNotice(title: String, showIcons: Boolean, onEdit: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showIcons) Icon(Icons.Rounded.CheckCircle, contentDescription = null)
        BoxWithConstraints(Modifier.weight(1f)) {
            // The tile below already names the entry. Keep the confirmation legible at large font sizes.
            val message = stringResource(R.string.setup_created, title)
            val style = MaterialTheme.typography.titleMedium
            val fits = rememberTextMeasurer().measure(message, style, maxLines = 1).size.width <= constraints.maxWidth
            Text(
                text = if (fits) message else stringResource(R.string.setup_created_short),
                style = style,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    if (!fits) contentDescription = message
                },
            )
        }
        MomentumButton(
            text = stringResource(R.string.setup_edit),
            icon = if (showIcons) Icons.Rounded.Edit else null,
            variant = MomentumButtonVariant.Quiet,
            onClick = onEdit,
            testTag = "created_edit",
        )
    }
}
