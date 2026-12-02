package de.nicolasmahn.momentum.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import de.nicolasmahn.momentum.core.ui.MomentumDisclosure
import de.nicolasmahn.momentum.core.ui.MomentumPopOut
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.asksDuration
import de.nicolasmahn.momentum.domain.activity.routine.ExercisesADay
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDays
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.routine.SetsAnExercise
import de.nicolasmahn.momentum.feature.logactivity.ActivityMark
import de.nicolasmahn.momentum.feature.logactivity.gym.symbol
import de.nicolasmahn.momentum.feature.logactivity.lookOf
import de.nicolasmahn.momentum.feature.logactivity.route.RouteExample
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecordingService
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.activityKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.dayKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.exerciseKey
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft.Companion.numberKey
import java.util.Locale

/**
 * Where Activities stands: its list; a new activity being made, first its name and icon, then
 * what it comes with, a routine for now; one activity's page; or one routine day's page under its
 * activity. It is kept as text, its [path], `new`, `new/<id>`, `activity/<id>` or
 * `activity/<id>/day/<dayId>`, a day reached while making its activity `new/<id>/day/<dayId>`,
 * the list's being empty, so it survives the process with the page.
 */
internal sealed interface ActivitiesLevel {
    val path: String

    /** Where Back goes from here: the list. */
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

    companion object {
        /** The level [path] names, or the list for a path that names none. */
        fun of(path: String): ActivitiesLevel {
            val parts = path.split('/')
            return when {
                path == New.path -> New
                parts.size == 2 && parts[0] == "new" -> Extras(parts[1])
                parts.size == 2 && parts[0] == "activity" -> Activity(parts[1])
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
    }
    return if (stands) this else ActivitiesLevel.List
}

/**
 * What Activity is made of, over [view] as [draft] is changing it, at [level]: the activities a
 * person lists ([ActivityList]) or one activity's page ([ActivityPage]), each moving to the other
 * through [onLevel]. A level naming what the draft no longer offers shows the list. While a page
 * is open, Back goes up to the list: composed inside the screen, this handler is registered after
 * the app's and so answers first, and the header's arrow goes through it as the system's Back
 * does. A page also opens with the way up, named by where it leads ([UpButton]). Removing an
 * activity goes to the list. An activity's routine is planned on its page, inside the routine's
 * own box, so no page lies under an activity's. [unfolded] names a routine's day that stands
 * unfolded when the part is first shown, as the gallery shows one without a tap.
 */
@Composable
internal fun ActivitiesPart(
    view: ActivityConfiguration,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    level: ActivitiesLevel,
    onLevel: (ActivitiesLevel) -> Unit,
    testTag: String,
    unfolded: UnfoldedDay? = null,
) {
    val shown = level.shownIn(view)
    // Kept above the pages, so what a person unfolded while making an activity is still unfolded
    // on its page.
    var unfoldedSection by rememberSaveable { mutableStateOf(unfolded?.let { routineSection(it.activityId) }) }
    var unfoldedDay by rememberSaveable { mutableStateOf(unfolded?.dayId) }
    val unfolding = Unfolding(section = unfoldedSection, day = unfoldedDay, unfold = { unfoldedSection = it }, unfoldDay = { unfoldedDay = it })
    BackHandler(enabled = shown != ActivitiesLevel.List) { onLevel(shown.up) }
    when (shown) {
        ActivitiesLevel.List -> ActivityList(view = view, draft = draft, testTag = testTag, onNew = { onLevel(ActivitiesLevel.New) }) { onLevel(ActivitiesLevel.Activity(it)) }
        ActivitiesLevel.New -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { onLevel(shown.up) }
            NewActivityPage(draft = draft, testTag = testTag)
        }
        is ActivitiesLevel.Extras -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { onLevel(shown.up) }
            val activity = requireNotNull(view.activity(shown.activityId))
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                // The buttons under it name what can be added, on this phone and from now on.
                Text(
                    text = stringResource(R.string.activity_settings_added, activity.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LoggingRows(
                    activity = activity,
                    draft = draft,
                    named = named,
                    testTag = testTag,
                    unfolding = unfolding,
                )
            }
        }
        is ActivitiesLevel.Activity -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            UpButton(to = stringResource(R.string.activity_settings_activities_part), testTag = "${testTag}_up") { onLevel(shown.up) }
            ActivityPage(
                activity = requireNotNull(view.activity(shown.activityId)),
                draft = draft,
                named = named,
                testTag = testTag,
                unfolding = unfolding,
                onRemoved = { onLevel(ActivitiesLevel.List) },
            )
        }
    }
}

/**
 * The activities a person lists, one pressable row each in the list's order ([SettingsLinkRow]):
 * the activity's icon in its color, its name and a line under it, how many days its routine has
 * or that it has none, which says instead that a field on its pages has something to fix while
 * one does; a quiet button that moves it up, which the first cannot press; and the row opens its
 * page through [onOpen]. The line keeps the height of the longest it may say, so no row grows
 * when it changes and every row stands alike. Under the rows "New activity" opens the page that
 * makes one ([onNew]), and last stands what logging any of them asks for ([DurationSwitch]). A row
 * is tagged `<testTag>_activity_<id>`, its button `…_up`, and "New activity"
 * `<testTag>_new_activity`.
 */
@Composable
private fun ActivityList(view: ActivityConfiguration, draft: ActivitySettingsDraft, testTag: String, onNew: () -> Unit, onOpen: (String) -> Unit) {
    val toFixLine = stringResource(R.string.activity_settings_to_fix)
    val noRoutine = stringResource(R.string.activity_settings_no_routine)
    val gpsRecording = stringResource(R.string.activity_settings_route)
    val phoneHasGps = RouteRecordingService.phoneHasGps(LocalContext.current)
    val lines = listOf(routineSummary(RoutineDays.last) + " · " + gpsRecording, noRoutine, toFixLine)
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
                        ).joinToString(" · ").ifEmpty { noRoutine },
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
        UnitChoices(view = view, draft = draft, testTag = testTag)
    }
}

/**
 * The units Activity speaks in. They are about every activity alike, so they stand under the list
 * and on no activity's page: what a route's distance and speed are measured in, which changes how
 * every route reads, and the word beside a routine's weights, which changes no number. A choice
 * is tagged `<testTag>_distance_<unit>` or `<testTag>_weight_<unit>`.
 */
@Composable
private fun UnitChoices(view: ActivityConfiguration, draft: ActivitySettingsDraft, testTag: String) {
    EditorGroup(stringResource(R.string.activity_settings_units)) {
        UnitChoice(
            label = stringResource(R.string.activity_settings_distance_unit),
            note = stringResource(R.string.activity_settings_distance_unit_note),
            options = DistanceUnit.entries,
            chosen = view.distanceUnit,
            name = { stringResource(if (it == DistanceUnit.Kilometers) R.string.activity_settings_distance_km else R.string.activity_settings_distance_mi) },
            tag = { "${testTag}_distance_${it.storageId}" },
            onChoose = { draft.measureIn(it) },
        )
        UnitChoice(
            label = stringResource(R.string.activity_settings_weight_unit),
            note = stringResource(R.string.activity_settings_weight_unit_note),
            options = WeightUnit.entries,
            chosen = view.weightUnit,
            name = { stringResource(if (it == WeightUnit.Kilograms) R.string.activity_settings_weight_kg else R.string.activity_settings_weight_lb) },
            tag = { "${testTag}_weight_${it.storageId}" },
            onChoose = { draft.weighIn(it) },
        )
    }
}

/** One unit to choose: what it is the unit of, the units side by side, and what choosing does. */
@Composable
private fun <T> UnitChoice(
    label: String,
    note: String,
    options: List<T>,
    chosen: T,
    name: @Composable (T) -> String,
    tag: (T) -> String,
    onChoose: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        MomentumChoiceTileRow {
            options.forEach { option ->
                MomentumChoiceTile(
                    label = name(option),
                    selected = option == chosen,
                    onClick = { onChoose(option) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    testTag = tag(option),
                )
            }
        }
        EditorNote(note)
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
private fun routineSummary(days: Int): String =
    stringResource(R.string.activity_settings_routine) + " · " + pluralStringResource(R.plurals.activity_settings_routine_days, days, days)

/**
 * One activity's page: its name, refused in the field where another activity has it; its icon,
 * folded under the name of the one it wears; how it is logged ([LoggingRows]); and last the
 * two-step remove of the activity, which goes back to the list ([onRemoved]). A removal belongs
 * with the thing it removes, so it is here and not on the list's row. Tags follow from the
 * activity's, `<testTag>_activity_<id>`: its field `…_name`, the icon's fold `…_icon`, an icon
 * `…_icon_<icon>` and the remove `…_remove`.
 */
@Composable
private fun ActivityPage(
    activity: ListedActivity,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    testTag: String,
    unfolding: Unfolding,
    onRemoved: () -> Unit,
) {
    val tag = "${testTag}_activity_${activity.id}"
    val key = activityKey(activity.id)
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            FoldedSection(
                label = stringResource(R.string.checklist_editor_icon),
                summary = stringResource(activity.icon.labelRes),
                section = "${activity.id}/icon",
                unfolding = unfolding,
                testTag = "${tag}_icon",
            ) {
                IconGrid(selected = activity.icon, testTag = tag, icons = ActivityIcons) { draft.setActivityIcon(activity.id, it) }
            }
        }
        LoggingRows(activity = activity, draft = draft, named = named, testTag = testTag, unfolding = unfolding)
        RemoveRow(
            text = stringResource(R.string.checklist_editor_remove, activity.label),
            testTag = "${tag}_remove",
        ) { if (draft.removeActivity(activity.id)) onRemoved() }
    }
}

/** A routine's day that stands unfolded on its activity's page. */
internal data class UnfoldedDay(val activityId: String, val dayId: String)

/** The key of the routine's section on [activityId]'s page. */
private fun routineSection(activityId: String): String = "$activityId/routine"

/**
 * What stands unfolded on an activity's page: one [section] of it, by its key, and inside the
 * routine one [day], by its ID. One of each at a time: a page with everything open is a page to
 * scroll. [unfold] and [unfoldDay] put another, or none, in their place.
 */
private class Unfolding(val section: String?, val day: String?, val unfold: (String?) -> Unit, val unfoldDay: (String?) -> Unit)

/**
 * A part of an activity's page folded under its [label], with what it is set to beside it
 * ([summary]). Unfolded, it pops out of the page as a box with [content], as everything that
 * unfolds does, and so what is in it, such as its remove, is plainly its own. One that is
 * [standing] is a box folded too: a thing the person added, there to be pressed. [keepOpen] holds
 * it open while it has something to fix, so an error cannot hide behind the fold. The fold is
 * tagged [testTag].
 */
@Composable
private fun FoldedSection(
    label: String,
    summary: String?,
    section: String,
    unfolding: Unfolding,
    testTag: String,
    standing: Boolean = false,
    keepOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val open = keepOpen || unfolding.section == section
    MomentumPopOut(open = open, onClose = { if (unfolding.section == section) unfolding.unfold(null) }, standing = standing) {
        MomentumDisclosure(
            label = label,
            expanded = open,
            onExpandedChange = { unfolding.unfold(if (it) section else null) },
            testTag = testTag,
            summary = summary,
        ) {
            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

/**
 * How an activity is logged beyond the plain entry, on its page and in the step that follows
 * making it: by a routine ([RoutineSection]), with its route recorded by GPS ([GpsSection]), with
 * the minutes it took ([DurationSection]), or any of them together, which is the person's to
 * judge. They are the same kind of thing, so each is added by a button of the same look and then
 * stands as a box in its place, the button gone. A routine added unfolds on its first day, where
 * its exercise waits for a name; the others unfold on what they mean. A phone without GPS offers
 * no recording. Tags follow from the activity's, `<testTag>_activity_<id>`: the buttons are
 * `…_add_routine`, `…_add_route` and `…_add_duration`.
 */
@Composable
private fun LoggingRows(
    activity: ListedActivity,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    testTag: String,
    unfolding: Unfolding,
) {
    val asksDuration = draft.edited.asksDuration(activity)
    val durationSection = "${activity.id}/duration"
    val rowTag = "${testTag}_activity_${activity.id}"
    val routine = activity.routine?.takeIf { it.isOffered }
    val recordsRoute = activity.recordsRoute && RouteRecordingService.phoneHasGps(LocalContext.current)
    val offersRoute = !activity.recordsRoute && RouteRecordingService.phoneHasGps(LocalContext.current)
    val routeSection = "${activity.id}/route"
    val addDay = dayAdder(activity, draft, named) { dayId ->
        unfolding.unfold(routineSection(activity.id))
        unfolding.unfoldDay(dayId)
    }
    if (routine != null || recordsRoute || asksDuration) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (routine != null) RoutineSection(activity, routine, draft, named, testTag, routineSection(activity.id), unfolding, addDay)
        if (recordsRoute) GpsSection(rowTag, routeSection, unfolding) {
            draft.recordRoute(activity.id, false)
            unfolding.unfold(null)
        }
        if (asksDuration) DurationSection(rowTag, durationSection, unfolding) {
            draft.logDuration(activity.id, false)
            unfolding.unfold(null)
        }
    }
    if (routine == null || offersRoute || !asksDuration) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (routine == null) MomentumButton(
            text = stringResource(R.string.activity_settings_add_routine),
            onClick = addDay,
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            testTag = "${rowTag}_add_routine",
        )
        if (offersRoute) MomentumButton(
            text = stringResource(R.string.activity_settings_add_route),
            onClick = {
                draft.recordRoute(activity.id, true)
                unfolding.unfold(routeSection)
            },
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            testTag = "${rowTag}_add_route",
        )
        if (!asksDuration) MomentumButton(
            text = stringResource(R.string.activity_settings_add_duration),
            onClick = {
                draft.logDuration(activity.id, true)
                unfolding.unfold(durationSection)
            },
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            testTag = "${rowTag}_add_duration",
        )
    }
}

/**
 * An activity whose log asks how long it took, a box on its page as a routine is: unfolded, what
 * that adds, and its two-step remove, which takes the field away and no minutes already recorded.
 * Tags follow from [rowTag], the activity's: the fold `<rowTag>_duration`, the line
 * `<rowTag>_duration_note` and the remove `<rowTag>_remove_duration`.
 */
@Composable
private fun DurationSection(rowTag: String, section: String, unfolding: Unfolding, onRemove: () -> Unit) {
    FoldedSection(
        label = stringResource(R.string.activity_settings_duration),
        summary = null,
        section = section,
        unfolding = unfolding,
        testTag = "${rowTag}_duration",
        standing = true,
    ) {
        EditorNote(stringResource(R.string.activity_settings_logs_duration_note), testTag = "${rowTag}_duration_note")
        RemoveRow(text = stringResource(R.string.activity_settings_remove_duration), testTag = "${rowTag}_remove_duration", onRemove = onRemove)
    }
}

/** What adds a day to [activity]'s routine, its first too, and hands the day it added to [onAdded]. */
@Composable
private fun dayAdder(activity: ListedActivity, draft: ActivitySettingsDraft, named: NamedActivityIds, onAdded: (String) -> Unit): () -> Unit {
    val exerciseWord = stringResource(R.string.activity_settings_exercise_name)
    // A day's letter follows every day the routine ever had, so no two days are lettered alike.
    val newDayLabel = stringResource(R.string.activity_settings_day_lettered, dayLetter(activity.routine?.days?.size ?: 0))
    return {
        if (draft.addRoutineDay(activity.id, newDayLabel, exerciseWord, named)) {
            draft.edited.activity(activity.id)?.routine?.retainedDays?.lastOrNull()?.let { onAdded(it.id) }
        }
    }
}

/**
 * An activity recorded with GPS, a box on its page as a routine is: beside its name nothing,
 * since it is there or not, and unfolded the pictures a recording gives ([RouteExample]) over
 * its two-step remove. Tags follow from [rowTag], the activity's: the fold `<rowTag>_route`, the
 * example `<rowTag>_route_example` and the remove `<rowTag>_remove_route`.
 */
@Composable
private fun GpsSection(rowTag: String, section: String, unfolding: Unfolding, onRemove: () -> Unit) {
    FoldedSection(
        label = stringResource(R.string.activity_settings_route),
        summary = null,
        section = section,
        unfolding = unfolding,
        testTag = "${rowTag}_route",
        standing = true,
    ) {
        RouteExample(testTag = "${rowTag}_route_example")
        RemoveRow(text = stringResource(R.string.activity_settings_remove_route), testTag = "${rowTag}_remove_route", onRemove = onRemove)
    }
}

/**
 * An activity's routine, a box on its page under how many days it has, and the whole of its
 * planning inside that box: nothing about a routine is set on another page. Unfolded, one fold
 * per retained day: its name and what it asks, "5 exercises · 14 sets", which says instead that a
 * field in it has something to fix while one does, and which unfolds the day ([RoutineDayEditor])
 * in place, one day at a time. Under the days "Add a day", which unfolds the day it adds, and the
 * two-step remove of the whole routine, which keeps the days for the sessions that name them. The
 * routine and a day stay unfolded while they have something to fix. Tags follow from the
 * activity's, `<testTag>_activity_<id>`: the routine's fold `…_routine`, a day's fold
 * `…_day_<dayId>`, and `…_add_day` and `…_remove_routine`.
 */
@Composable
private fun RoutineSection(
    activity: ListedActivity,
    routine: Routine,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    testTag: String,
    section: String,
    unfolding: Unfolding,
    addDay: () -> Unit,
) {
    val rowTag = "${testTag}_activity_${activity.id}"
    val days = routine.retainedDays
    val toFixLine = stringResource(R.string.activity_settings_to_fix)
    val toFix = days.filter { day -> draft.holdsAnError(dayKey(activity.id, day.id)) || day.exercises.any { draft.holdsAnError(exerciseKey(activity.id, it.id)) } }
    FoldedSection(
        label = stringResource(R.string.activity_settings_routine),
        summary = pluralStringResource(R.plurals.activity_settings_routine_days, days.size, days.size),
        section = section,
        unfolding = unfolding,
        testTag = "${rowTag}_routine",
        standing = true,
        keepOpen = toFix.isNotEmpty(),
    ) {
        Column {
            days.forEachIndexed { index, day ->
                key(day.id) {
                    MomentumDisclosure(
                        label = day.label,
                        expanded = unfolding.day == day.id || day in toFix,
                        onExpandedChange = { unfolding.unfoldDay(if (it) day.id else null) },
                        testTag = "${rowTag}_day_${day.id}",
                        summary = if (day in toFix) toFixLine else daySummary(day.retainedExercises.size, day.totalSets),
                    ) {
                        RoutineDayEditor(activity = activity, day = day, first = index == 0, draft = draft, named = named, testTag = testTag) {
                            unfolding.unfoldDay(null)
                        }
                    }
                }
            }
        }
        MomentumButton(
            text = stringResource(R.string.activity_settings_add_day),
            onClick = addDay,
            modifier = Modifier.fillMaxWidth(),
            variant = MomentumButtonVariant.Secondary,
            icon = Icons.Rounded.Add,
            enabled = days.size < RoutineDays.last,
            testTag = "${rowTag}_add_day",
        )
        RemoveRow(text = stringResource(R.string.activity_settings_remove_routine), testTag = "${rowTag}_remove_routine") { draft.removeRoutine(activity.id) }
    }
}

/** What a day of [exercises] and [sets] asks, in a line: "5 exercises · 14 sets". */
@Composable
private fun daySummary(exercises: Int, sets: Int): String = listOf(
    pluralStringResource(R.plurals.activity_gym_plan_exercises, exercises, exercises),
    pluralStringResource(R.plurals.activity_sets, sets, sets),
).joinToString(" · ")

/** A day's letter by its place among every day the routine ever had: A, B, C, …, and a number once the alphabet is spent. */
private fun dayLetter(index: Int): String = if (index < Alphabet) ('A' + index).toString() else (index + 1).toString()

private const val Alphabet = 26

/**
 * One routine day, unfolded inside the routine's box: its name beside the button that moves the
 * day up; its exercises as Block 34 built them ([ExerciseEditor]), why a day's last exercise
 * stays and "Add an exercise"; and last the two-step remove of the day ([onRemoved]), disabled
 * with why while the day is its routine's last. Tags follow from [testTag]: the field is
 * `<testTag>_day_<id>_name`, the button `…_up`, the remove `…_remove` with its line
 * `…_keep_day`, the last exercise's line `…_keep` and the button `…_add_exercise`.
 */
@Composable
private fun RoutineDayEditor(
    activity: ListedActivity,
    day: RoutineDay,
    first: Boolean,
    draft: ActivitySettingsDraft,
    named: NamedActivityIds,
    testTag: String,
    onRemoved: () -> Unit,
) {
    val tag = "${testTag}_day_${day.id}"
    val key = dayKey(activity.id, day.id)
    val exercises = day.retainedExercises
    val last = activity.routine?.retainedDays?.size == 1
    val exerciseWord = stringResource(R.string.activity_settings_exercise_name)
    var typedIn by rememberSaveable(day.id) { mutableStateOf(draft.textOf(key) != "") }
    Column(modifier = Modifier.padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NameField(
                name = draft.textOf(key) ?: day.label,
                key = key,
                label = stringResource(R.string.activity_settings_day_name),
                testTag = "${tag}_name",
                onName = { draft.nameDay(day.id, it) },
                modifier = Modifier.weight(1f),
                settled = true,
                missingShown = typedIn,
                onText = {
                    typedIn = true
                    draft.keepText(key, it)
                },
            )
            MoveUpButton(name = day.label, enabled = !first, testTag = "${tag}_up") { draft.moveDayUp(day.id) }
        }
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
 * them its numbers behind a disclosure that reads like "3 sets · 8–10 reps · ±2.5 kg": the sets
 * as a stepper, the rep range, "With weight", and the starting set and, done with a weight, its
 * starting weight and the step of the − and + buttons as typed fields, each saying its rule in its
 * label's place while it holds no number the exercise may have. It stays open while a field holds
 * an error. Tags follow from [testTag]: the exercise is `<testTag>_exercise_<id>`, its field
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
        Column(modifier = Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NameField(
                    name = draft.textOf(key) ?: exercise.label,
                    key = key,
                    label = stringResource(R.string.activity_settings_exercise_name),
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
                MoveUpButton(name = exercise.label, enabled = !first, testTag = "${tag}_up") { draft.moveExerciseUp(exercise.id) }
                MomentumRemoveButton(
                    description = stringResource(R.string.checklist_editor_remove, exercise.label),
                    onRemove = { draft.removeExercise(exercise.id) },
                    testTag = "${tag}_remove",
                    variant = MomentumButtonVariant.Quiet,
                    enabled = removable,
                )
            }
            // An error opens the fold, and the fold stays open once it is fixed: a field shown again
            // with its error must not fold away under the first digit that settles it.
            LaunchedEffect(refused) { if (refused) open = true }
            MomentumDisclosure(
                label = stringResource(R.string.activity_settings_target),
                summary = exerciseSummary(exercise, kg, locale),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExerciseNumberField(activity, exercise, ExerciseNumber.RepsFrom, exercise.reps.first.toString(), stringResource(R.string.activity_settings_reps_from), draft, tag, Modifier.weight(1f))
                        ExerciseNumberField(activity, exercise, ExerciseNumber.RepsTo, exercise.reps.last.toString(), stringResource(R.string.activity_settings_reps_to), draft, tag, Modifier.weight(1f))
                    }
                    val weight = exercise.weight
                    MomentumCheckboxRow(
                        checked = weight != null,
                        onCheckedChange = { draft.setWeighted(exercise.id, it) },
                        testTag = "${tag}_weight",
                    ) {
                        Text(text = stringResource(R.string.activity_settings_with_weight), style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (weight != null) {
                            ExerciseNumberField(activity, exercise, ExerciseNumber.StartWeight, formatMetricNumber(weight.startKg, locale), stringResource(R.string.activity_settings_start_weight), draft, tag, Modifier.weight(1f), suffix = kg)
                        }
                        ExerciseNumberField(activity, exercise, ExerciseNumber.StartReps, exercise.startReps.toString(), stringResource(R.string.activity_settings_start_reps), draft, tag, Modifier.weight(1f))
                    }
                    if (weight != null) {
                        ExerciseNumberField(activity, exercise, ExerciseNumber.Step, formatMetricNumber(weight.stepKg, locale), stringResource(R.string.measurement_settings_step), draft, tag, Modifier, suffix = kg)
                    }
                }
            }
        }
    }
}

/** What an exercise asks, in one line: its sets, its rep range and, done with a weight, the step of its − and + buttons. */
@Composable
private fun exerciseSummary(exercise: RoutineExercise, weightUnit: String, locale: Locale): String = listOfNotNull(
    pluralStringResource(R.plurals.activity_sets, exercise.sets, exercise.sets),
    stringResource(R.string.activity_settings_reps_range, exercise.reps.first, exercise.reps.last),
    exercise.weight?.let { stringResource(R.string.activity_settings_step_summary, formatMetricNumber(it.stepKg, locale), weightUnit) },
).joinToString(" · ")

/**
 * One typed number of an exercise, kept by the draft as typed ([ActivitySettingsDraft.typeNumber]):
 * [text] is the number as the exercise has it, shown while nothing typed waits. Refused text says
 * the rule in the label's place: a count of reps, the other end of the range where that is what
 * refuses it, or what a weight or a step may be.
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
            number == ExerciseNumber.Step -> stringResource(R.string.activity_settings_step_invalid, stringResource(draft.edited.weightUnit.symbol))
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
