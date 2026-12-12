package de.nicolasmahn.momentum.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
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
    onScratch: (() -> Unit)?,
    reminderSettings: ReminderSettings,
    remindersAllowed: Boolean,
    saveReminder: (ReminderSettings) -> Boolean,
    reminderRow: @Composable (FeatureSettingsDraft, ActivityConfiguration?, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggestions = linkedMapOf(
        ViewIcon.Dumbbell to stringResource(R.string.builtin_gym),
        ViewIcon.Running to stringResource(R.string.builtin_jogging),
        ViewIcon.Bicycle to stringResource(R.string.builtin_cycling),
        ViewIcon.Bouldering to stringResource(R.string.builtin_bouldering),
    )
    val draft = rememberSaveable(saver = ActivitySettingsDraft.Saver) {
        val taken = named.activities.toMutableSet()
        val choices = suggestions.map { (icon, label) ->
            ListedActivity(freshActivityId(taken).also(taken::add), label, icon)
        }
        ActivitySettingsDraft(activity.copy(activities = choices), today)
    }
    draft.translateSuggestions(suggestions, today)
    val start = draft.stored.activities.filter { onScratch != null && it.icon == ViewIcon.Running }
    // Unticking an activity keeps its routine for a change of mind. Only checked rows are stored.
    val view = draft.edited
    var selected by rememberSaveable { mutableStateOf(start.map { it.id }) }
    var typed by rememberSaveable { mutableStateOf("") }
    var chosenIcon by rememberSaveable { mutableStateOf<ViewIcon?>(null) }
    var pickingIcon by rememberSaveable { mutableStateOf(false) }
    var planned by rememberSaveable { mutableStateOf(emptyMap<DayOfWeek, String>()) }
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
        initialName = activity.setupName(),
        changes = chosen != start || invalid || typed.isNotBlank() || options.isDirty || plan != week || chosenIcon != null,
        waitingFor = when {
            duplicate -> R.string.builtin_duplicate
            selected.isEmpty() && typed.isBlank() -> R.string.builtin_choose_activity
            invalid -> R.string.activity_settings_to_fix
            else -> null
        },
        stored = activity.activities.isNotEmpty(),
        onSave = { name ->
            if (typed.isNotBlank() || chosen.isEmpty() || invalid) return@BuiltInSetup false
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
            appearance = R.string.setup_appearance_activity,
            reminder = reminderSummary(reminder.enabledIn(reminderSettings), reminder.timeIn(reminderSettings)),
            issue = SetupIssue.ReminderAccess.takeIf { reminder.enabledIn(reminderSettings) && !remindersAllowed },
            options = SetupOptions(R.string.setup_week, stringResource(R.string.setup_week_summary)),
            afterLink = { if (onScratch != null) StartFromScratch(onScratch) },
        ) { part ->
            when (part) {
                ChecklistPage.Look -> LoggedViewLook(settings, options, "new_activity", ActivityIcons, end = {
                    DurationSwitch(settings.logsDuration, "new_activity") { options.logDuration(it) }
                }) {}
                ChecklistPage.Items -> {
                    ActivityWeek(settings, options, "new_activity", planned = {
                        if (chosen.isEmpty()) {
                            EditorNote(stringResource(R.string.builtin_choose_activity))
                        } else {
                            PlannedDays(settings.copy(activities = chosen), plan, "new_activity") { day, id ->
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
        if (onScratch != null) Text(stringResource(R.string.example_sam), style = MaterialTheme.typography.titleMedium)
        Column {
            view.activities.forEach { item ->
                val tag = "new_activity_" + (draft.stored.activity(item.id)?.icon?.name ?: item.id)
                key(item.id) {
                    ActivityChoice(
                        label = item.label,
                        icon = item.icon,
                        checked = item.id in selected,
                        toFix = needsAttention(item.id),
                        onCheckedChange = { check -> selected = if (check) selected + item.id else selected - item.id },
                        onEdit = { path = ActivitiesLevel.Activity(item.id).path },
                        tag = tag,
                    )
                }
            }
        }
        MomentumTextField(
            value = typed,
            onValueChange = { typed = it },
            label = stringResource(R.string.activity_settings_new_activity),
            error = if (duplicate) stringResource(R.string.activity_settings_name_taken) else null,
            modifier = Modifier.fillMaxWidth(),
            testTag = "new_activity_own_0",
            leadingIcon = {
                IconButton(
                    onClick = {
                        focus.clearFocus()
                        pickingIcon = !pickingIcon
                    },
                    modifier = Modifier.testTag("new_activity_own_icon"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(newIcon.vector, contentDescription = stringResource(R.string.setup_activity_icon), tint = MaterialTheme.colorScheme.primary)
                        Icon(
                            if (pickingIcon) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (typed.isBlank()) focus.clearFocus() else acceptTyped() }),
        )
        if (pickingIcon) {
            IconGrid(newIcon, "new_activity_own", ActivityIcons) {
                chosenIcon = it
                pickingIcon = false
            }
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

internal fun ActivitySettingsDraft.translateSuggestions(suggestions: Map<ViewIcon, String>, today: LocalDate) {
    if (stored.activities.all { it.label == suggestions[it.icon] }) return
    // Edits replay in order, so even a name since changed must be free when its Add runs.
    val reserved = edits.mapNotNull { edit ->
        when (edit) {
            is ActivityEdit.AddActivity -> edit.activity.label
            is ActivityEdit.RenameActivity -> edit.label
            else -> null
        }
    }.mapTo(mutableSetOf(), ::activityNameKey)
    val translated = stored.activities.map { item ->
        val label = suggestions.getValue(item.icon)
        if (activityNameKey(label) in reserved) item else item.copy(label = label)
    }
    follow(stored.copy(activities = translated), today)
}

/** Let the action wrap under the activity when the two would squeeze each other. */
@Composable
private fun ActivityChoice(
    label: String,
    icon: ViewIcon,
    checked: Boolean,
    toFix: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    tag: String,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        MomentumCheckboxRow(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (checked) Modifier.width(IntrinsicSize.Max) else Modifier,
            testTag = tag,
        ) {
            Icon(icon.vector, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        if (checked) {
            val text = stringResource(if (toFix) R.string.activity_settings_to_fix else R.string.builtin_activity_details)
            val spoken = stringResource(R.string.builtin_activity_action, label, text)
            MomentumButton(
                variant = MomentumButtonVariant.Quiet,
                onClick = onEdit,
                testTag = "${tag}_details",
                faceModifier = Modifier.semantics { contentDescription = spoken },
            ) {
                Box(Modifier.clearAndSetSemantics {}) { MomentumButtonLabel(text) }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}
