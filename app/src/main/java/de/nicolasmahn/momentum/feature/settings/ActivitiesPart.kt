package de.nicolasmahn.momentum.feature.settings

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import de.nicolasmahn.momentum.core.ui.MomentumDisclosureChrome
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.formatMetricNumber
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonLabel
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTileRow
import de.nicolasmahn.momentum.core.ui.MomentumDialog
import de.nicolasmahn.momentum.core.ui.MomentumDialogAction
import de.nicolasmahn.momentum.core.ui.MomentumDisclosure
import de.nicolasmahn.momentum.core.ui.MomentumPopOut
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.widestTextWidth
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.routine.ExercisesADay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDays
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.routine.SetsAnExercise
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.activityKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.dayKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.exerciseKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.numberKey
import de.nicolasmahn.momentum.feature.logactivity.ActivityMark
import de.nicolasmahn.momentum.feature.logactivity.gym.symbol
import de.nicolasmahn.momentum.feature.logactivity.lookOf
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecordingService
import de.nicolasmahn.momentum.feature.logactivity.route.formatDistance

/**
 * Where Activities stands: its list; a new activity being made, first its name and icon, then
 * how it is logged; one activity's page; or one routine day's page under its
 * activity. It is kept as text, its [path], `new`, `new/<id>`, `activity/<id>` or
 * `activity/<id>/day/<dayId>`, a day reached while making its activity `new/<id>/day/<dayId>`,
 * the list's being empty, so it survives the process with the page.
 */
internal sealed interface ActivitiesLevel {
    val path: String

    /** Where Back goes from here: the list from an activity, the activity from its day. */
    val up: ActivitiesLevel

    data object List : ActivitiesLevel {
        override val path: String get() = ""
        override val up: ActivitiesLevel get() = this
    }

    data object New : ActivitiesLevel {
        override val path: String get() = "new"
        override val up: ActivitiesLevel get() = List
    }

    /** The second step of making [activityId]: what it comes with. Done, or the way up, ends it on the list. */
    data class Extras(val activityId: String) : ActivitiesLevel {
        override val path: String get() = "new/$activityId"
        override val up: ActivitiesLevel get() = List
    }

    data class Activity(val activityId: String) : ActivitiesLevel {
        override val path: String get() = "activity/$activityId"
        override val up: ActivitiesLevel get() = List
    }

    /** A routine day's page; one opened while its activity is being made ([settingUp]) goes up to that step. */
    data class Day(val activityId: String, val dayId: String, val settingUp: Boolean = false) : ActivitiesLevel {
        override val path: String get() = if (settingUp) "new/$activityId/day/$dayId" else "activity/$activityId/day/$dayId"
        override val up: ActivitiesLevel get() = if (settingUp) Extras(activityId) else Activity(activityId)
    }

    /** Whether this level is a step of making an activity, where the bar holds that step's button. */
    val makesAnActivity: Boolean get() = this == New || this is Extras || (this is Day && settingUp)

    companion object {
        /** The level [path] names, or the list for a path that names none. */
        fun of(path: String): ActivitiesLevel {
            val parts = path.split('/')
            return when {
                path == New.path -> New
                parts.size == 2 && parts[0] == "new" -> Extras(parts[1])
                parts.size == 2 && parts[0] == "activity" -> Activity(parts[1])
                parts.size == 4 && parts[0] in setOf("activity", "new") && parts[2] == "day" -> Day(parts[1], parts[3], settingUp = parts[0] == "new")
                else -> List
            }
        }
    }
}

/** This level where [view] still offers what it names; the list where it does not. */
private fun ActivitiesLevel.shownIn(view: ActivityConfiguration): ActivitiesLevel {
    fun offered(activityId: String) = view.activity(activityId)?.takeUnless { it.removed }
    val stands = when (this) {
        ActivitiesLevel.List, ActivitiesLevel.New -> true
        is ActivitiesLevel.Activity -> offered(activityId) != null
        is ActivitiesLevel.Extras -> offered(activityId) != null
        is ActivitiesLevel.Day -> offered(activityId)?.routine?.retainedDays?.any { it.id == dayId } == true
    }
    return if (stands) this else ActivitiesLevel.List
}

/**
 * What Activity is made of, over [view] as [draft] is changing it, at [level]: the activities a
 * person lists ([ActivityList]), one activity's page ([ActivityPage]) or one routine day's
 * ([RoutineDayPage]), each moving to another through [onLevel]. A level naming what the draft no
 * longer offers shows the list. While a page is open, Back goes up one level: composed inside the
 * screen, this handler is registered after the app's and so answers first, and the header's arrow
 * goes through it as the system's Back does. A page also opens with the way up, named by where it
 * leads ([UpButton]). During creation the footer already offers this action.
 * Removing an activity returns to the list. Removing a day returns to its activity.
 * A new day opens on its own page, ready for the first exercise.
 */
@Composable
internal fun ActivitiesPart(
    view: ActivityConfiguration,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    level: ActivitiesLevel,
    onLevel: (ActivitiesLevel) -> Unit,
    testTag: String,
    creating: Boolean = false,
) {
    val shown = level.shownIn(view)
    // A search can enter halfway down the hierarchy. Back retraces that jump. The explicit
    // up button always follows the hierarchy, even on the first page of a search.
    val requested = LocalSettingToReveal.current
    var entry by rememberSaveable { mutableStateOf(requested?.level?.path) }
    fun up() {
        if (shown.path == entry) entry = null
        onLevel(shown.up)
    }
    BackHandler(enabled = shown != ActivitiesLevel.List && shown.path != entry) { up() }
    when (shown) {
        ActivitiesLevel.List -> ActivityList(view = view, draft = draft, testTag = testTag, onNew = { onLevel(ActivitiesLevel.New) }) { onLevel(ActivitiesLevel.Activity(it)) }
        ActivitiesLevel.New -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { up() }
            NewActivityPage(draft = draft, testTag = testTag)
        }
        is ActivitiesLevel.Extras -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { up() }
            val activity = requireNotNull(view.activity(shown.activityId))
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    text = stringResource(R.string.activity_settings_added, activity.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ActivityTracking(
                    view = view,
                    activity = activity,
                    draft = draft,
                    named = named,
                    rowTag = "${testTag}_activity_${activity.id}",
                    testTag = testTag,
                    onOpenDay = { onLevel(ActivitiesLevel.Day(activity.id, it, settingUp = true)) },
                )
            }
        }
        is ActivitiesLevel.Activity -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!creating) UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { up() }
            ActivityPage(
                view = view,
                activity = requireNotNull(view.activity(shown.activityId)),
                openIcon = shown.path == entry && requested?.id == R.string.checklist_editor_icon,
                draft = draft,
                named = named,
                testTag = testTag,
                onOpenDay = { onLevel(ActivitiesLevel.Day(shown.activityId, it)) },
                onRemoved = if (creating) null else ({ up() }),
            )
        }
        is ActivitiesLevel.Day -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val activity = requireNotNull(view.activity(shown.activityId))
            if (creating) {
                Text(activity.label, style = MaterialTheme.typography.titleMedium)
            } else {
                UpButton(to = activity.label, testTag = "${testTag}_up") { up() }
            }
            RoutineDayPage(
                activity = activity,
                day = requireNotNull(activity.day(shown.dayId)),
                draft = draft,
                named = named,
                testTag = testTag,
                onRemoved = { up() },
            )
        }
    }
}

/**
 * The activities a person lists, one pressable row each in the list's order ([SettingsLinkRow]):
 * the activity's icon in its color, its name and a line under it, how many days its routine has
 * and that it is recorded with GPS, or the option to add a routine. The line says instead that a
 * field has something to fix while one does; a quiet button that moves it up, which the first
 * cannot press; and the row opens its page through [onOpen]. The line keeps the height of the
 * longest it may say, so no row grows when it changes and every row stands alike. Under the rows
 * "New activity" opens the page that makes one ([onNew]), followed by the default for activities
 * without a duration choice and the units every activity speaks in ([UnitChoices]). A row is
 * tagged `<testTag>_activity_<id>`, its button `…_up`, and "New activity"
 * `<testTag>_new_activity`.
 */
@Composable
private fun ActivityList(view: ActivityConfiguration, draft: ActivitySettingsDraft, testTag: String, onNew: () -> Unit, onOpen: (String) -> Unit) {
    val toFixLine = stringResource(R.string.activity_settings_to_fix)
    val addRoutine = stringResource(R.string.activity_settings_add_routine)
    val gpsRecording = stringResource(R.string.activity_settings_route)
    val phoneHasGps = RouteRecordingService.phoneHasGps(LocalContext.current)
    // The longest line is a routine with GPS recording, and too long for a narrow phone: room
    // for it is kept only where an activity says it, so every other list stays one line a row.
    val saysGps = phoneHasGps && view.retainedActivities.any { it.recordsRoute }
    val lines = listOf(routineSummary(RoutineDays.last) + if (saysGps) " · $gpsRecording" else "", addRoutine, toFixLine)
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            view.retainedActivities.forEachIndexed { index, activity ->
                key(activity.id) {
                    val tag = "${testTag}_activity_${activity.id}"
                    val look = view.lookOf(ActivityMark.Listed(activity.id))
                    val toFix = draft.holdsAnError(activityKey(activity.id))
                    SettingsLinkRow(
                        icon = look.icon,
                        iconTint = look.containerColor,
                        title = activity.label,
                        summary = if (toFix) toFixLine else listOfNotNull(
                            activity.routine?.takeIf { it.isOffered }?.let { routineSummary(it.retainedDays.size) },
                            gpsRecording.takeIf { activity.recordsRoute && phoneHasGps },
                        ).joinToString(" · ").ifEmpty { addRoutine },
                        summaryIsWarning = toFix,
                        reserving = lines,
                        onClick = { onOpen(activity.id) },
                        testTag = tag,
                        action = { MoveUpButton(name = activity.label, enabled = index > 0, testTag = "${tag}_up") { draft.moveActivityUp(activity.id) } },
                    )
                }
            }
        }
        MomentumButton(
            text = stringResource(R.string.activity_settings_new_activity),
            onClick = onNew,
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            testTag = "${testTag}_new_activity",
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorSwitch(
                label = stringResource(R.string.activity_settings_duration_default),
                checked = view.logsDuration,
                testTag = "${testTag}_logs_duration",
                onCheckedChange = draft::logDuration,
            )
            EditorNote(stringResource(R.string.activity_settings_logs_duration_note), testTag = "${testTag}_logs_duration_note")
        }
        UnitChoices(view = view, draft = draft, testTag = testTag)
    }
}

/**
 * The units Activity speaks in. They are about every activity alike, so they stand under the list
 * and on no activity's page: what a route's distance and speed are measured in, which changes how
 * every route reads, and the word beside a routine's weights, which changes no number. A choice
 * is tagged `<testTag>_distance_<unit>` or `<testTag>_weight_<unit>`. Help uses `help` in place of `<unit>`.
 */
@Composable
private fun UnitChoices(view: ActivityConfiguration, draft: ActivitySettingsDraft, testTag: String) {
    EditorGroup(
        stringResource(R.string.activity_settings_units),
        Modifier.revealSetting(
            R.string.activity_settings_units, R.string.activity_settings_distance_unit, R.string.activity_settings_distance_km,
            R.string.activity_settings_distance_mi, R.string.activity_settings_weight_unit,
            R.string.activity_settings_weight_kg, R.string.activity_settings_weight_lb,
        ),
    ) {
        UnitChoice(
            label = stringResource(R.string.activity_settings_distance_unit),
            helpTitle = stringResource(R.string.activity_settings_distance_unit_title),
            helpDescription = stringResource(R.string.activity_settings_distance_unit_help),
            note = {
                val locale = currentLocale()
                val kilometers = 5.0
                stringResource(
                    R.string.activity_settings_distance_unit_note,
                    formatMetricNumber(kilometers, locale),
                    formatDistance(kilometers * DistanceUnit.Kilometers.meters, DistanceUnit.Miles, locale),
                )
            },
            options = DistanceUnit.entries,
            chosen = view.distanceUnit,
            name = { stringResource(if (it == DistanceUnit.Kilometers) R.string.activity_settings_distance_km else R.string.activity_settings_distance_mi) },
            testTag = "${testTag}_distance",
            id = DistanceUnit::storageId,
            onChoose = { draft.measureIn(it) },
        )
        UnitChoice(
            label = stringResource(R.string.activity_settings_weight_unit),
            helpTitle = stringResource(R.string.activity_settings_weight_unit_title),
            helpDescription = stringResource(R.string.activity_settings_weight_unit_help),
            note = { stringResource(R.string.activity_settings_weight_unit_note, formatMetricNumber(50.0, currentLocale())) },
            options = WeightUnit.entries,
            chosen = view.weightUnit,
            name = { stringResource(if (it == WeightUnit.Kilograms) R.string.activity_settings_weight_kg else R.string.activity_settings_weight_lb) },
            testTag = "${testTag}_weight",
            id = WeightUnit::storageId,
            onChoose = { draft.weighIn(it) },
        )
    }
}

@Composable
private fun <T> UnitChoice(
    label: String,
    helpTitle: String,
    helpDescription: String,
    note: @Composable () -> String,
    options: List<T>,
    chosen: T,
    name: @Composable (T) -> String,
    testTag: String,
    id: (T) -> String,
    onChoose: (T) -> Unit,
) {
    var showingHelp by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
            SmallIconButton(
                description = helpDescription,
                icon = Icons.Outlined.Info,
                enabled = true,
                testTag = "${testTag}_help",
                onClick = { showingHelp = true },
            )
        }
        MomentumChoiceTileRow {
            options.forEach { option ->
                MomentumChoiceTile(
                    label = name(option),
                    selected = option == chosen,
                    onClick = { onChoose(option) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    testTag = "${testTag}_${id(option)}",
                )
            }
        }
    }
    if (showingHelp) {
        val close = { showingHelp = false }
        MomentumDialog(
            onDismissRequest = close,
            title = helpTitle,
            message = note(),
            confirm = MomentumDialogAction(text = stringResource(R.string.activity_settings_unit_close), onClick = close),
        )
    }
}

/**
 * Making an activity: its name, refused where another activity has it, and its icon, which also
 * gives it its color. Nothing is chosen for the person. Both are held by the draft, so leaving the
 * page keeps them and Save waits on the typed name as on any typed field; Next, which adds it and
 * goes on to what it comes with, is the page's own, in the bar. Tags: the field `<testTag>_add_activity` and an icon `<testTag>_new_icon_<icon>`.
 */
@Composable
private fun NewActivityPage(draft: ActivitySettingsDraft, testTag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        MomentumTextField(
            value = draft.newActivityText,
            onValueChange = { draft.typing(ActivitySettingsDraft.NewActivityField, it) },
            label = stringResource(R.string.activity_name_label),
            error = stringResource(R.string.activity_settings_name_taken).takeIf { draft.newActivityTaken },
            modifier = Modifier.fillMaxWidth(),
            testTag = "${testTag}_add_activity",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        EditorGroup(stringResource(R.string.checklist_editor_icon)) {
            IconGrid(selected = draft.newActivityIcon, testTag = "${testTag}_new", icons = ActivityIcons, onSelect = draft::chooseNewActivityIcon)
        }
    }
}

/** What a routine of [days] days is, in a line: "Routine · 3 days". */
@Composable
internal fun routineSummary(days: Int): String =
    stringResource(R.string.activity_settings_routine) + " · " + pluralStringResource(R.plurals.activity_settings_routine_days, days, days)

/** The same icon button beside the name when adding an activity and when changing it. */
@Composable
internal fun ActivityNameRow(
    icon: ViewIcon,
    testTag: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (ViewIcon) -> Unit,
    nameField: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ViewIconButton(icon, "${testTag}_icon", expanded, stringResource(R.string.setup_activity_icons)) {
                onExpandedChange(!expanded)
            }
            nameField()
        }
        if (expanded) {
            IconGrid(icon, testTag, ActivityIcons, compact = true) {
                onSelect(it)
                onExpandedChange(false)
            }
        }
    }
}

@Composable
private fun ActivityPage(
    view: ActivityConfiguration,
    activity: ListedActivity,
    openIcon: Boolean,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    testTag: String,
    onOpenDay: (String) -> Unit,
    onRemoved: (() -> Unit)?,
) {
    val tag = "${testTag}_activity_${activity.id}"
    val key = activityKey(activity.id)
    var showingIcon by rememberSaveable(activity.id) { mutableStateOf(openIcon) }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ActivityNameRow(
            icon = activity.icon,
            testTag = tag,
            expanded = showingIcon,
            onExpandedChange = { showingIcon = it },
            onSelect = { draft.setActivityIcon(activity.id, it) },
        ) {
            NameField(
                name = draft.textOf(key) ?: activity.label,
                key = key,
                label = stringResource(R.string.activity_name_label),
                testTag = "${tag}_name",
                onName = { draft.nameActivity(activity.id, it) },
                // The draft keeps what was typed, so the field only ever mirrors it.
                settled = true,
                error = stringResource(R.string.activity_settings_name_taken).takeIf { draft.nameTaken(activity.id) },
                onText = { draft.keepText(key, it) },
            )
        }
        ActivityTracking(view = view, activity = activity, draft = draft, named = named, rowTag = tag, testTag = testTag, onOpenDay = onOpenDay)
        if (onRemoved != null) RemoveRow(
            text = stringResource(R.string.checklist_editor_remove, activity.label),
            testTag = "${tag}_remove",
        ) { if (draft.removeActivity(activity.id)) onRemoved() }
    }
}

/**
 * The routine, the duration option and GPS recording on a sport’s page. “Add a routine” opens its
 * first day. A phone without GPS offers no recording, and so shows none an activity has from
 * another phone. An existing routine has one row per retained day with its name and what it asks,
 * "5 exercises · 14 sets", which says instead that a field on its page has something to fix while
 * one does, keeping the height of the longest it may say, with a quiet button that moves it up;
 * the row opens the day's page ([onOpenDay]). Under them "Add a day", which
 * opens the day it adds, and the two-step remove of the whole routine, which keeps the days for
 * the sessions that name them. Tags follow from [rowTag], the activity's: the button
 * `<rowTag>_add_routine`, a day's row `<rowTag>_day_<dayId>` with `…_up`, and `<rowTag>_add_day`
 * and `<rowTag>_remove_routine`.
 */
@Composable
private fun ActivityTracking(
    view: ActivityConfiguration,
    activity: ListedActivity,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    rowTag: String,
    testTag: String,
    onOpenDay: (String) -> Unit,
) {
    val routine = activity.routine
    val resources = LocalResources.current
    fun addDay() = draft.addDay(activity, named, resources, onOpenDay)
    ActivityOptions(
        modifier = Modifier.revealSetting(
            R.string.activity_settings_logs_duration, R.string.activity_settings_route, R.string.activity_settings_add_routine,
        ),
        activity = activity,
        logsDuration = view.logsDurationFor(activity),
        onDurationChange = { draft.logDuration(activity.id, it) },
        onAddRoutine = ::addDay,
        testTag = rowTag,
        onRecordRoute = routeSwitch(draft, activity.id),
    )
    if (routine == null || !routine.isOffered) return
    val days = routine.retainedDays
    val toFixLine = stringResource(R.string.activity_settings_to_fix)
    val lines = listOf(daySummary(ExercisesADay.last, ExercisesADay.last * SetsAnExercise.last), toFixLine)
    EditorGroup(
        stringResource(R.string.activity_settings_routine),
        Modifier.revealSetting(R.string.activity_settings_routine, R.string.activity_settings_add_day, R.string.activity_settings_remove_routine),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEachIndexed { index, day ->
                key(day.id) {
                    val tag = "${rowTag}_day_${day.id}"
                    val look = view.lookOf(ActivityMark.RoutineDay(activity.id, day.id))
                    val toFix = draft.holdsAnError(dayKey(activity.id, day.id)) || day.exercises.any { draft.holdsAnError(exerciseKey(activity.id, it.id)) }
                    SettingsLinkRow(
                        icon = look.icon,
                        iconTint = look.containerColor,
                        title = day.label,
                        summary = if (toFix) toFixLine else daySummary(day.retainedExercises.size, day.totalSets),
                        summaryIsWarning = toFix,
                        reserving = lines,
                        onClick = { onOpenDay(day.id) },
                        testTag = tag,
                        action = { MoveUpButton(name = day.label, enabled = index > 0, testTag = "${tag}_up") { draft.moveDayUp(day.id) } },
                    )
                }
            }
        }
        MomentumButton(
            text = stringResource(R.string.activity_settings_add_day),
            onClick = ::addDay,
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            enabled = days.size < RoutineDays.last,
            testTag = "${rowTag}_add_day",
        )
        RemoveRow(text = stringResource(R.string.activity_settings_remove_routine), testTag = "${rowTag}_remove_routine") { draft.removeRoutine(activity.id) }
    }
}

/** The first day and additional days use the same labels, whether opened from setup or Settings. */
internal fun ActivitySettingsDraft.addDay(
    activity: ListedActivity,
    named: NamedActivityIds,
    resources: Resources,
    onOpenDay: (String) -> Unit,
) {
    // A discarded draft day has no history. A saved day keeps its letter, even after removal.
    val labels = activity.routine?.days.orEmpty().filter { !it.removed || stored.routineDay(it.id) != null }.map { it.label }
    val newDayLabel = generateSequence(labels.size) { it + 1 }
        .map { resources.getString(R.string.activity_settings_day_lettered, dayLetter(it)) }
        .first { it !in labels }
    if (addRoutineDay(activity.id, newDayLabel, resources.getString(R.string.activity_settings_exercise_name), named)) {
        edited.activity(activity.id)?.routine?.retainedDays?.lastOrNull()?.let { onOpenDay(it.id) }
    }
}

/** What a day of [exercises] and [sets] asks, in a line: "5 exercises · 14 sets". */
@Composable
private fun daySummary(exercises: Int, sets: Int): String = listOf(
    pluralStringResource(R.plurals.activity_gym_plan_exercises, exercises, exercises),
    pluralStringResource(R.plurals.activity_sets, sets, sets),
).joinToString(" · ")

/** A, B, C, …, and a number once the alphabet is spent. */
private fun dayLetter(index: Int): String = if (index < Alphabet) ('A' + index).toString() else (index + 1).toString()

private const val Alphabet = 26

/**
 * One routine day's page: its name; its exercises as Block 34 built them ([ExerciseEditor]), why
 * a day's last exercise stays and "Add an exercise"; and last the two-step remove of the day,
 * which goes back to its activity ([onRemoved]), disabled with why while the day is its routine's
 * last. Tags follow from [testTag]: the field is `<testTag>_day_<id>_name`, the remove `…_remove`
 * with its line `…_keep_day`, the last exercise's line `…_keep` and the button `…_add_exercise`.
 */
@Composable
private fun RoutineDayPage(activity: ListedActivity, day: RoutineDay, draft: ActivitySettingsDraft, named: NamedActivityIds, testTag: String, onRemoved: () -> Unit) {
    val tag = "${testTag}_day_${day.id}"
    val key = dayKey(activity.id, day.id)
    val exercises = day.retainedExercises
    val last = activity.routine?.retainedDays?.size == 1
    val exerciseWord = stringResource(R.string.activity_settings_exercise_name)
    var typedIn by rememberSaveable(day.id) { mutableStateOf(draft.textOf(key) != "") }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        NameField(
            name = draft.textOf(key) ?: day.label,
            key = key,
            label = stringResource(R.string.activity_settings_day_name),
            testTag = "${tag}_name",
            onName = { draft.nameDay(day.id, it) },
            settled = true,
            missingShown = typedIn,
            onText = {
                typedIn = true
                draft.keepText(key, it)
            },
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            exercises.forEachIndexed { index, exercise ->
                key(exercise.id) { ExerciseEditor(activity = activity, exercise = exercise, first = index == 0, removable = exercises.size > 1, draft = draft, testTag = testTag) }
            }
            StayNote(stringResource(R.string.activity_settings_last_exercise), shown = exercises.size == 1, testTag = "${tag}_keep")
            MomentumButton(
                text = stringResource(R.string.activity_settings_add_exercise),
                onClick = { draft.addExercise(day.id, exerciseWord, named) },
                modifier = Modifier.fillMaxWidth(),
                variant = MomentumButtonVariant.Secondary,
                icon = Icons.Rounded.Add,
                enabled = exercises.size < ExercisesADay.last,
                testTag = "${tag}_add_exercise",
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RemoveRow(
                text = stringResource(R.string.checklist_editor_remove, day.label),
                testTag = "${tag}_remove",
                enabled = !last,
            ) { if (draft.removeRoutineDay(day.id)) onRemoved() }
            StayNote(stringResource(R.string.activity_settings_last_day), shown = last, testTag = "${tag}_keep_day")
        }
    }
}

/**
 * One exercise: its name beside the button that moves it up and the two-step remove, and under
 * them its numbers behind a disclosure that reads like "3 sets · 8–10 reps": the sets as a
 * stepper, the rep range, "With weight", and the starting set and, done with a weight, its
 * optional starting weight as typed fields. The step of the weight's wheel is set in the
 * workout. The disclosure stays open while a field holds an error. Tags follow from [testTag]: the exercise is `<testTag>_exercise_<id>`, its field
 * `…_name`, its buttons `…_up` and `…_remove`, the disclosure `…_plan`, the stepper `…_sets`, the
 * checkbox `…_weight` and each number by its own name.
 */
@Composable
private fun ExerciseEditor(activity: ListedActivity, exercise: RoutineExercise, first: Boolean, removable: Boolean, draft: ActivitySettingsDraft, testTag: String) {
    val tag = "${testTag}_exercise_${exercise.id}"
    val key = exerciseKey(activity.id, exercise.id)
    val locale = currentLocale()
    var open by rememberSaveable(exercise.id) { mutableStateOf(false) }
    // One just added waits for its name without calling it missing until something was typed.
    var typedIn by rememberSaveable(exercise.id) { mutableStateOf(draft.textOf(key) != "") }
    // The unit is a word beside the numbers, the one Activity's units say.
    val kg = stringResource(draft.edited.weightUnit.symbol)
    val refused = ExerciseNumber.entries.any { draft.numberRefused(exercise.id, it) }
    MomentumPopOut(open = open || refused, onClose = { if (!refused) open = false }) {
        Column(modifier = Modifier.revealNamedSetting(exercise.label).testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stackButtons = maxWidth < 320.dp * LocalDensity.current.fontScale
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NameField(
                        name = draft.textOf(key) ?: exercise.label,
                        key = key,
                        label = stringResource(R.string.activity_settings_exercise_name),
                        maxLines = 4,
                        testTag = "${tag}_name",
                        onName = { draft.nameExercise(exercise.id, it) },
                        modifier = Modifier.weight(1f),
                        settled = true,
                        missingShown = typedIn,
                        onText = {
                            typedIn = true
                            draft.keepText(key, it)
                        },
                    )
                    FlowRow(
                        maxItemsInEachRow = if (stackButtons) 1 else 2,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MoveUpButton(name = exercise.label, enabled = !first, testTag = "${tag}_up") { draft.moveExerciseUp(exercise.id) }
                        MomentumRemoveButton(
                            description = stringResource(R.string.checklist_editor_remove, exercise.label),
                            onRemove = { draft.removeExercise(exercise.id) },
                            testTag = "${tag}_remove",
                            variant = MomentumButtonVariant.Quiet,
                            enabled = removable,
                        )
                    }
                }
            }
            // An error opens the fold, and the fold stays open once it is fixed: a field shown again
            // with its error must not fold away under the first digit that settles it.
            LaunchedEffect(refused) { if (refused) open = true }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                MomentumDisclosure(
                    label = stringResource(R.string.activity_settings_target),
                    summary = exerciseSummary(exercise, maxWidth),
                    expanded = open || refused,
                    onExpandedChange = { if (!refused) open = it },
                    testTag = "${tag}_plan",
                ) {
                    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberStepper(
                            label = stringResource(R.string.activity_settings_sets),
                            value = exercise.sets,
                            range = SetsAnExercise,
                            valueText = exercise.sets.toString(),
                            testTag = "${tag}_sets",
                            onChange = { draft.setSets(exercise.id, it) },
                        )
                        ExerciseNumberFields { field ->
                            ExerciseNumberField(activity, exercise, ExerciseNumber.RepsFrom, exercise.reps.first.toString(), stringResource(R.string.activity_settings_reps_from), draft, tag, field)
                            ExerciseNumberField(activity, exercise, ExerciseNumber.RepsTo, exercise.reps.last.toString(), stringResource(R.string.activity_settings_reps_to), draft, tag, field)
                        }
                        val weight = exercise.weight
                        MomentumCheckboxRow(
                            checked = weight != null,
                            onCheckedChange = { draft.setWeighted(exercise.id, it) },
                            testTag = "${tag}_weight",
                        ) {
                            Text(text = stringResource(R.string.activity_settings_with_weight), style = MaterialTheme.typography.bodyLarge)
                        }
                        ExerciseNumberFields { field ->
                            if (weight != null) {
                                ExerciseNumberField(
                                    activity, exercise, ExerciseNumber.StartWeight,
                                    weight.startKg?.let { formatMetricNumber(it, locale) }.orEmpty(),
                                    stringResource(R.string.activity_settings_start_weight), draft, tag, field, suffix = kg,
                                )
                            }
                            ExerciseNumberField(
                                activity, exercise, ExerciseNumber.StartReps, exercise.startReps.toString(),
                                stringResource(R.string.activity_settings_start_reps), draft, tag, field,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Two of an exercise's numbers side by side, or one above the other where their labels would not fit. Each takes the modifier it is given. */
@Composable
private fun ExerciseNumberFields(fields: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 320.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { fields(Modifier.fillMaxWidth()) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { fields(Modifier.weight(1f)) }
        }
    }
}

/**
 * What an exercise asks, in one line: its sets and its rep range, in full where [width] holds the
 * words. That is asked of the widest usual numbers, so the rows of a day agree.
 */
@Composable
private fun exerciseSummary(exercise: RoutineExercise, width: Dp): String {
    @Composable
    fun full(sets: Int, reps: IntRange) = pluralStringResource(R.plurals.activity_gym_exercise_target, sets, sets, reps.first, reps.last)
    val typography = MaterialTheme.typography
    val words = widestTextWidth(listOf(full(10, 20..20)), typography.titleSmall) +
        widestTextWidth(listOf(stringResource(R.string.activity_settings_target)), typography.bodyMedium)
    return if (width < words + MomentumDisclosureChrome) {
        stringResource(R.string.activity_settings_short_target, exercise.sets, exercise.reps.first, exercise.reps.last)
    } else {
        full(exercise.sets, exercise.reps)
    }
}

/**
 * One typed number of an exercise, kept by the draft as typed ([ActivitySettingsDraft.typeNumber]):
 * [text] is the number as the exercise has it, shown while nothing typed waits. Refused text says
 * the rule in the label's place: a count of reps, the other end of the range where that is what
 * refuses it, or the kilograms a weight may be.
 */
@Composable
private fun ExerciseNumberField(
    activity: ListedActivity,
    exercise: RoutineExercise,
    number: ExerciseNumber,
    text: String,
    label: String,
    draft: ActivitySettingsDraft,
    testTag: String,
    modifier: Modifier,
    suffix: String? = null,
) {
    val refused = draft.numberRefused(exercise.id, number)
    val bound = draft.repsBoundRefusing(exercise.id, number)
    TypedPartField(
        text = draft.numberText(exercise.id, number) ?: text,
        key = numberKey(activity.id, exercise.id, number),
        label = label,
        error = when {
            !refused -> null
            bound != null -> stringResource(if (number == ExerciseNumber.RepsFrom) R.string.activity_settings_reps_at_most else R.string.activity_settings_reps_at_least, bound)
            number == ExerciseNumber.StartWeight -> stringResource(R.string.activity_settings_weight_invalid, stringResource(draft.edited.weightUnit.symbol))
            else -> stringResource(R.string.activity_settings_reps_invalid)
        },
        // The draft keeps what was typed, so the field only ever mirrors it.
        settled = true,
        testTag = "${testTag}_${number.tag}",
        onType = { draft.typeNumber(exercise.id, number, it) },
        keyboardType = if (suffix == null) KeyboardType.Number else KeyboardType.Decimal,
        modifier = modifier,
        suffix = suffix,
    )
}

/** The way up from a page, named by where it leads, as Back goes: the list from an activity, the activity from its day. */
@Composable
private fun UpButton(to: String, testTag: String, onClick: () -> Unit) {
    val spoken = stringResource(R.string.activity_settings_up, to)
    MomentumButton(
        onClick = onClick,
        variant = MomentumButtonVariant.Quiet,
        testTag = testTag,
        faceModifier = Modifier.semantics { contentDescription = spoken },
    ) {
        Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        // TalkBack hears where it leads in a sentence, so the bare name is not said again.
        Box(Modifier.clearAndSetSemantics {}) { MomentumButtonLabel(to) }
    }
}

/** What a remove does, in words, beside its two-step button: a routine, an activity or a day, each on its own page. */
@Composable
private fun RemoveRow(text: String, testTag: String, enabled: Boolean = true, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MomentumRemoveButton(description = text, onRemove = onRemove, testTag = testTag, variant = MomentumButtonVariant.Quiet, enabled = enabled)
    }
}

/** The quiet button that moves an activity, a day or an exercise one place up; the first cannot move. */
@Composable
private fun MoveUpButton(name: String, enabled: Boolean, testTag: String, onClick: () -> Unit) {
    SmallIconButton(
        description = stringResource(R.string.activity_settings_move_up, name),
        icon = Icons.Rounded.ArrowUpward,
        enabled = enabled,
        testTag = testTag,
        onClick = onClick,
    )
}
