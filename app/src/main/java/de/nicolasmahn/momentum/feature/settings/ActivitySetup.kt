package de.nicolasmahn.momentum.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.AppLanguage
import de.nicolasmahn.momentum.core.text.titleRes
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonLabel
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.WeekPlan
import de.nicolasmahn.momentum.domain.activity.OtherActivityIcon
import de.nicolasmahn.momentum.domain.activity.activityNameKey
import de.nicolasmahn.momentum.domain.activity.freshActivityId
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.checklist.vector
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun ActivitySetup(
    activity: ActivityConfiguration,
    onSave: (List<ActivityEdit>) -> ViewWrite,
    onEnable: () -> Boolean,
    leaveRequested: Boolean,
    onLeaveAnswered: (Boolean) -> Unit,
    onUnsavedWorkChange: (Boolean) -> Unit,
    today: LocalDate,
    named: NamedActivityIds,
    reminderSettings: ReminderSettings,
    remindersAllowed: Boolean,
    saveReminder: (ReminderSettings) -> Boolean,
    reminderRow: @Composable (FeatureSettingsDraft, ActivityConfiguration?, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    onApplyExample: ((ActivityConfiguration) -> Boolean)? = null,
) {
    val editing = onApplyExample != null
    // While Apply closes this screen, the outer draft already contains the new selection.
    val existing = remember { if (editing) activity.activities else emptyList() }
    val suggestions = linkedMapOf(
        ViewIcon.Dumbbell to stringResource(R.string.builtin_gym),
        ViewIcon.Running to stringResource(R.string.builtin_jogging),
        ViewIcon.Bicycle to stringResource(R.string.builtin_cycling),
        ViewIcon.Bouldering to stringResource(R.string.builtin_bouldering),
    )
    val draft = rememberSaveable(saver = ActivitySettingsDraft.Saver) {
        val taken = named.activities.toMutableSet()
        val choices = suggestions.filterValues { label -> !editing || activity.activityNamed(label) == null }.map { (icon, label) ->
            ListedActivity(freshActivityId(taken).also(taken::add), label, icon)
        }
        ActivitySettingsDraft(activity.copy(activities = existing + choices), today)
    }
    val existingIds = remember(existing) { existing.map { it.id }.toSet() }
    draft.translateSuggestions(suggestions, today, existingIds)
    // Unticking an activity keeps its routine for a change of mind. Only checked rows are stored.
    val view = draft.edited
    var selected by rememberSaveable { mutableStateOf(existingIds.toList()) }
    var typed by rememberSaveable { mutableStateOf("") }
    var chosenIcon by rememberSaveable { mutableStateOf<ViewIcon?>(null) }
    var pickingIcon by rememberSaveable { mutableStateOf(false) }
    var planned by rememberSaveable {
        mutableStateOf(activity.week.on(today).days.mapNotNull { day -> day.activityId?.let { day.day to it } }.toMap())
    }
    var path by rememberSaveable { mutableStateOf("") }
    val level = ActivitiesLevel.of(path)
    // Keep view-wide edits separate from the suggested activities. Only checked suggestions are saved.
    val options = rememberSaveable(saver = ActivitySettingsDraft.Saver) { ActivitySettingsDraft(activity, today) }
    options.follow(activity, today)
    val settings = options.edited
    val reminder = rememberSaveable(saver = FeatureSettingsDraft.Saver) { FeatureSettingsDraft() }
    val pendingReminder = reminder.hasUnsavedWork(reminderSettings)
    val chosen = view.selectedForCreation(selected)
    val week = settings.week.on(today)
    // An unchecked sport can no longer be on the plan. The other weekdays keep their choices.
    val plan = week.copy(days = week.days.map { day -> day.copy(activityId = planned[day.day]?.takeIf { it in selected }) })
    val matching = view.activityNamed(typed)
    val newIcon = chosenIcon ?: matching?.icon ?: OtherActivityIcon
    val duplicate = matching?.id in selected
    fun needsAttention(id: String) = draft.holdsAnError(ActivitySettingsDraft.activityKey(id))
    val invalid = selected.any(::needsAttention) || (matching != null && needsAttention(matching.id))

    val focus = LocalFocusManager.current
    val resources = LocalResources.current
    fun acceptTyped() {
        if (typed.isBlank() || duplicate) return
        val id = matching?.id ?: draft.addActivity(typed.trim(), named, newIcon) ?: return
        if (matching != null && matching.icon != newIcon) draft.setActivityIcon(id, newIcon)
        selected = selected + id
        typed = ""
        chosenIcon = null
        pickingIcon = false
        focus.clearFocus()
    }

    BuiltInSetup(
        page = SettingsPage.NewActivity,
        identity = settings.presentation(),
        icon = SetupIcon(settings.icon, ActivityIcons, options::setIcon),
        initialName = activity.setupName(),
        editingExample = editing,
        changes = chosen != existing || invalid || typed.isNotBlank() || options.isDirty || plan != week || chosenIcon != null,
        waitingFor = when {
            duplicate -> R.string.builtin_duplicate
            selected.isEmpty() && typed.isBlank() -> R.string.builtin_choose_activity
            invalid -> R.string.activity_settings_to_fix
            else -> null
        },
        stored = !editing && activity.activities.isNotEmpty(),
        onSave = { name ->
            if (typed.isNotBlank() || chosen.isEmpty() || invalid) return@BuiltInSetup false
            if (onApplyExample != null) return@BuiltInSetup onApplyExample(settings.withSelection(chosen, plan, today).copy(label = name))
            val edits = buildList {
                add(ActivityEdit.Rename(name))
                addAll(options.edits)
                chosen.forEach { add(ActivityEdit.AddActivity(it)) }
                if (plan != week) add(ActivityEdit.SetWeek(plan))
            }
            onSave(edits) in listOf(ViewWrite.Stored, ViewWrite.StoredWithoutAlarm)
        },
        pendingReminder = pendingReminder,
        onEnable = {
            (!pendingReminder || saveReminder(reminder.appliedTo(reminderSettings))) && onEnable()
        },
        leaveRequested = leaveRequested,
        onLeaveAnswered = onLeaveAnswered,
        onUnsavedWorkChange = onUnsavedWorkChange,
        modifier = modifier,
        details = SetupDetails(
            streak = streakSummary(settings.rewards.takesPartOn(today)),
            reminder = reminderSummary(reminder.enabledIn(reminderSettings), reminder.timeIn(reminderSettings)),
            issue = SetupIssue.ReminderAccess.takeIf { reminder.enabledIn(reminderSettings) && !remindersAllowed },
            options = SetupOptions(R.string.setup_week, stringResource(R.string.setup_week_summary)),
        ) { part ->
            when (part) {
                ChecklistPage.Look -> LoggedViewLook(settings, options, "new_activity", ActivityIcons) {}
                ChecklistPage.Items -> {
                    ActivityWeek(settings, options, "new_activity", planned = {
                        if (chosen.isEmpty()) {
                            EditorNote(stringResource(R.string.builtin_choose_activity))
                        } else {
                            PlannedDays(settings.withSelection(chosen, plan, today), plan, "new_activity") { day, id ->
                                planned = if (id == null) planned - day else planned + (day to id)
                                true
                            }
                        }
                    }) {}
                }
                ChecklistPage.Streak -> ActivityStreak(settings, options, "new_activity")
                ChecklistPage.Reminders -> {
                    var pickingTime by rememberSaveable { mutableStateOf(false) }
                    reminderRow(reminder, settings) { pickingTime = true }
                    if (pickingTime) SettingsTimePickerDialog(
                        initialTime = reminder.timeIn(reminderSettings),
                        onDismiss = { pickingTime = false },
                        onConfirm = {
                            pickingTime = false
                            reminder.at(it)
                        },
                    )
                }
            }
        },
        scrollKey = path,
        addButton = if (typed.isBlank()) null else {
            BarButton(stringResource(R.string.setup_activity_add), !duplicate, "new_activity_add", ::acceptTyped)
        },
        barButton = if (level == ActivitiesLevel.List) null else {
            val back = if (level is ActivitiesLevel.Day) R.string.setup_back_to_activity else R.string.setup_details_done
            BarButton(stringResource(back), true, "new_activity_done") { path = level.up.path }
        },
    ) {
        if (level != ActivitiesLevel.List) {
            ActivitiesPart(view, draft, named, level, { path = it.path }, "new_activity", creating = true)
            return@BuiltInSetup
        }
        Column {
            view.activities.forEach { item ->
                val tag = "new_activity_" + (draft.stored.activity(item.id)?.icon?.name ?: item.id)
                key(item.id) {
                    ActivityChoice(
                        activity = item,
                        logsDuration = view.logsDurationFor(item),
                        draft = draft,
                        checked = item.id in selected,
                        toFix = needsAttention(item.id),
                        onCheckedChange = { check -> selected = if (check) selected + item.id else selected - item.id },
                        onEdit = { path = ActivitiesLevel.Activity(item.id).path },
                        onAddRoutine = {
                            draft.addDay(item, named, resources) { day -> path = ActivitiesLevel.Day(item.id, day).path }
                        },
                        tag = tag,
                    )
                }
            }
        }
        ActivityNameRow(
            icon = newIcon,
            testTag = "new_activity_own",
            expanded = pickingIcon,
            onExpandedChange = { pickingIcon = it },
            onSelect = { chosenIcon = it },
        ) {
            MomentumTextField(
                value = typed,
                onValueChange = { typed = it },
                label = stringResource(R.string.activity_settings_new_activity),
                error = if (duplicate) stringResource(R.string.activity_settings_name_taken) else null,
                modifier = Modifier.fillMaxWidth(),
                testTag = "new_activity_own_0",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (typed.isBlank()) focus.clearFocus() else acceptTyped() }),
            )
        }
        EditorGroup(stringResource(R.string.activity_settings_days_a_week)) {
            WeekdayToggles(settings.week.on(today).chosen, { "new_activity_day_${it.value}" }, options::setWeekDays)
        }
    }
}

// Stored names have no flag distinguishing a translated default from a custom name.
@Composable
private fun ActivityConfiguration.setupName(): String {
    val title = DashboardFeature.Activity.titleRes
    val current = stringResource(title)
    if (activities.isNotEmpty() || label == current) return label
    val context = LocalContext.current
    return remember(context, label, current) {
        val wasDefault = AppLanguage.entries.mapNotNull { it.tag }.any { tag ->
            val config = Configuration().apply { setLocale(Locale.forLanguageTag(tag)) }
            context.createConfigurationContext(config).getString(title) == label
        }
        if (wasDefault) current else label
    }
}

// Only existing sessions need removed days and exercises. A new activity has no history to preserve.
internal fun ActivityConfiguration.selectedForCreation(selected: List<String>): List<ListedActivity> =
    activities.filter { it.id in selected }.map { item ->
        val days = item.routine?.retainedDays?.map { it.copy(exercises = it.retainedExercises) } ?: return@map item
        item.copy(routine = if (days.isEmpty()) null else Routine(days))
    }

/** A draft has no sessions. Its week must not keep references to an unchecked sport. */
private fun ActivityConfiguration.withSelection(chosen: List<ListedActivity>, plan: WeekPlan, today: LocalDate): ActivityConfiguration {
    val selected = chosen.map { it.id }.toSet()
    val weeks = week.map { prior ->
        prior.copy(days = prior.days.map { it.copy(activityId = it.activityId?.takeIf(selected::contains)) })
    }
    return copy(activities = chosen, week = weeks.changedFrom(today, plan))
}

internal fun ActivitySettingsDraft.translateSuggestions(suggestions: Map<ViewIcon, String>, today: LocalDate, existing: Set<String> = emptySet()) {
    if (stored.activities.all { it.id in existing || it.label == suggestions[it.icon] }) return
    // Edits replay in order, so even a name since changed must be free when its Add runs.
    val reserved = edits.mapNotNull { edit ->
        when (edit) {
            is ActivityEdit.AddActivity -> edit.activity.label
            is ActivityEdit.RenameActivity -> edit.label
            else -> null
        }
    }.mapTo(mutableSetOf(), ::activityNameKey)
    stored.activities.filter { it.id in existing }.mapTo(reserved) { activityNameKey(it.label) }
    val translated = stored.activities.map { item ->
        if (item.id in existing) return@map item
        val label = suggestions.getValue(item.icon)
        if (activityNameKey(label) in reserved) item else item.copy(label = label)
    }
    follow(stored.copy(activities = translated), today)
}

/** Routine and minutes are independent. The pencil opens the rest of the sport’s settings. */
@Composable
private fun ActivityChoice(
    activity: ListedActivity,
    logsDuration: Boolean,
    draft: ActivitySettingsDraft,
    checked: Boolean,
    toFix: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onAddRoutine: () -> Unit,
    tag: String,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 328.dp * LocalDensity.current.fontScale
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MomentumCheckboxRow(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.weight(1f),
                    testTag = tag,
                ) {
                    Icon(activity.icon.vector, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(activity.label, style = MaterialTheme.typography.bodyLarge)
                }
                if (checked) {
                    val text = stringResource(if (toFix) R.string.activity_settings_to_fix else R.string.builtin_activity_details)
                    val spoken = stringResource(R.string.builtin_activity_action, activity.label, text)
                    MomentumButton(
                        variant = MomentumButtonVariant.Quiet,
                        onClick = onEdit,
                        testTag = "${tag}_details",
                        faceModifier = Modifier.semantics { contentDescription = spoken },
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
            }
            if (checked) {
                val routine = activity.routine?.takeIf { it.isOffered }
                val text = when {
                    toFix -> stringResource(R.string.activity_settings_to_fix)
                    routine != null -> routineSummary(routine.retainedDays.size)
                    else -> stringResource(R.string.activity_settings_add_routine)
                }
                val spoken = stringResource(R.string.builtin_activity_action, activity.label, text)
                val add = routine == null && !toFix
                Column(Modifier.padding(start = if (compact) 0.dp else 48.dp, bottom = 8.dp)) {
                    DurationSwitch(activity, logsDuration, draft, tag)
                    MomentumButton(
                        variant = MomentumButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = if (add) onAddRoutine else onEdit,
                        testTag = "${tag}_routine",
                        faceModifier = Modifier.semantics { contentDescription = spoken },
                    ) {
                        if (add) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(Modifier.clearAndSetSemantics {}) { MomentumButtonLabel(text) }
                        if (!add) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
