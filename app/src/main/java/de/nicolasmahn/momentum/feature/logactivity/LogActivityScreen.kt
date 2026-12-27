package de.nicolasmahn.momentum.feature.logactivity

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.formatDate
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.time.habitDate
import de.nicolasmahn.momentum.core.time.isValidDateKey
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.core.ui.DiscardChangesDialog
import de.nicolasmahn.momentum.core.ui.FollowTodayEffect
import de.nicolasmahn.momentum.core.ui.GuardUnsavedWork
import de.nicolasmahn.momentum.core.ui.LeaveGuard
import de.nicolasmahn.momentum.core.ui.MomentaryCompletionButton
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.SelectedDayLine
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.nextRoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.mo.MoWeekProgress
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.logactivity.gym.GymPlanPicker
import de.nicolasmahn.momentum.feature.logactivity.gym.GymWorkoutEditor
import de.nicolasmahn.momentum.feature.logactivity.gym.sessionFor
import de.nicolasmahn.momentum.feature.logactivity.gym.unfoldingFrom
import de.nicolasmahn.momentum.feature.logactivity.gym.withWorkoutDuration
import de.nicolasmahn.momentum.feature.logactivity.route.RecordingPage
import de.nicolasmahn.momentum.feature.logactivity.route.RouteBetaPill
import de.nicolasmahn.momentum.feature.logactivity.route.RoutePanel
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecorder
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecordingService
import de.nicolasmahn.momentum.feature.logactivity.route.formatDistance
import de.nicolasmahn.momentum.feature.logactivity.route.words
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch

@Composable
internal fun ActivityLogScreen(
    state: AppState,
    onStateChange: (AppState) -> Boolean,
    /** Opens the page of a recorded route; [Boolean] says whether its recording was finished just now. */
    onOpenRoute: (entryId: String, justFinished: Boolean) -> Unit,
    /** The same for a workout. */
    onOpenWorkout: (sessionId: String, justFinished: Boolean) -> Unit,
    todayKey: String,
    /** The activity a reminder's tap asked for, chosen on arrival while a retained activity has the ID, and consumed either way. */
    requestedActivityId: String? = null,
    onActivityRequestConsumed: () -> Unit = {},
    /** The day to come back to, from one of its recordings or workouts; it is selected once, its records in view, and consumed. */
    initialDateKey: String? = null,
    onInitialDateConsumed: () -> Unit = {},
    /** The week as the streak counts it: active days kept so far, and the days it asks for. */
    week: MoWeekProgress? = null,
    leave: LeaveGuard = LeaveGuard.None,
    /** Whether the recording's page is open, which the app keeps so its banner can open it from any screen. */
    recordingPage: RecordingPage = remember { RecordingPage() },
    /** What the app's header says while a workout has the screen. */
    workoutHeading: WorkoutHeading = remember { WorkoutHeading() },
    modifier: Modifier = Modifier,
) {
    val rules = state.activityRules
    val tiles = rules.tiles()
    // The tile a person tapped, kept as text; one that left the configuration since is no choice.
    // Until there is one the day's plan chooses, and on a day without a plan nothing does.
    var tappedChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRoutineDayId by rememberSaveable { mutableStateOf<String?>(null) }
    var nameText by rememberSaveable { mutableStateOf("") }
    // The activity picked under Other, by ID, so an entry moves to the one that was tapped and
    // not to whichever activity its name finds; a name typed by hand is a choice by name again.
    var chosenOtherId by rememberSaveable { mutableStateOf<String?>(null) }
    // The day the form works on, picked in the calendar below. It survives the activity being
    // recreated, as a correction must stay on its day.
    var selectedDateKey by rememberSaveable { mutableStateOf(initialDateKey?.takeIf(::isValidDateKey) ?: todayKey) }
    var durationText by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<ActivityFormMessage?>(null) }
    val timeline = remember(state.activityEntries, state.sessions, rules, selectedDateKey) {
        activityTimelineForDate(state, selectedDateKey)
    }

    fun tileOf(activity: ListedActivity): ActivityMark = tiles.firstOrNull { it is ActivityMark.Listed && it.activityId == activity.id } ?: ActivityMark.Other

    // The week's plan names the activity of a weekday; it is what a day without a record still asks.
    val planned = LocalDate.parse(selectedDateKey)
        .let { day -> rules.week.on(day).plannedOn(day.dayOfWeek) }
        ?.takeIf { timeline.isEmpty() }
        ?.let(rules::activity)
        ?.takeUnless { it.removed }
    val tappedMark = tiles.firstOrNull { it.choice == tappedChoice }
    val selectedMark = tappedMark ?: planned?.let(::tileOf)
    // The activity chosen, by its tile, under Other or by the plan, while Activity still offers
    // it; a name typed by hand is no choice of one.
    val selectedActivity = when {
        tappedMark == null -> planned
        else -> ((tappedMark as? ActivityMark.Listed)?.activityId ?: chosenOtherId?.takeIf { tappedMark == ActivityMark.Other })
            ?.let(rules::activity)
            ?.takeUnless { it.removed }
    }
    val selectedActivityId = selectedActivity?.id
    // The chosen activity's routine takes the place of the plain entry.
    val hasRoutine = selectedActivity?.hasRoutine == true
    // The day open in the editor, resolved through the whole configuration with removed ones kept:
    // the chosen activity's retained day, for a new or continued session, or any day a session on
    // the date was recorded on, so a session stays open though its day left the routine meanwhile.
    // A day the routine no longer offers with nothing recorded on the date is no selection, nor
    // is another activity's day the screen was saved with.
    val openDay = selectedRoutineDayId
        ?.let { dayId -> rules.activityOfDay(dayId)?.let { activity -> OpenRoutineDay(activity, requireNotNull(activity.day(dayId))) } }
        ?.takeIf { (activity, day) -> (hasRoutine && activity.id == selectedActivityId && !day.removed) || state.sessionFor(activity, day, selectedDateKey) != null }
    // A session opened from history can belong to a removed sport. A name under Other can
    // also resolve to an existing sport, just as it does when the entry is saved.
    val durationActivity = openDay?.activity ?: selectedActivity ?: rules.activityNamed(nameText)
    val logsDuration = rules.logsDurationFor(durationActivity)
    // Without the field nothing typed is read: text the form still holds from before the setting
    // was switched off, or from the session it opened, neither blocks a save nor reaches one.
    val typedDuration = if (logsDuration) durationText else ""
    val parsedDuration = typedDuration
        .trim()
        .takeIf { it.isNotEmpty() }
        ?.toIntOrNull()
    val durationIsValid = typedDuration.isBlank() || (parsedDuration != null && parsedDuration > 0)

    // Numbers dialled in the open workout for an exercise that was not recorded since.
    var exerciseUnsaved by remember { mutableStateOf(false) }
    // Whether the open workout was changed since it was opened, so leaving it shows what became of it.
    var workoutChanged by rememberSaveable { mutableStateOf(false) }

    // What the form holds and has not saved: something typed for a new entry, or in an open workout
    // an exercise not recorded yet, or minutes that are none or have no recorded set to belong to.
    // An activity picked from Other's list is a choice, not typing.
    val unsaved = if (openDay != null) {
        exerciseUnsaved || logsDuration && durationText.trim() != state.sessionFor(openDay.activity, openDay.day, selectedDateKey)?.durationMinutes?.toString().orEmpty()
    } else {
        typedDuration.isNotBlank() || (selectedMark == ActivityMark.Other && chosenOtherId == null && nameText.isNotBlank())
    }
    val focusManager = LocalFocusManager.current
    val screenScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    // A day chosen on the picker unfolds out of its card. Opened any other way (a recorded
    // session, a restore) it is simply there, which a negative start says.
    var unfoldFrom by remember { mutableFloatStateOf(-1f) }
    var pickerReturns by remember { mutableStateOf(false) }
    val history = remember(state.activityEntries, state.sessions, rules, todayKey) {
        activityHistoryGrid(state = state, todayKey = todayKey)
    }
    val presentation = rules.presentation()
    val locale = currentLocale()
    // The screen keeps one identity — Activity's own — so the eye has a single lead. What the
    // chosen activity contributes is its icon on the Save button, which names what is being saved.
    val formIcon = rules.lookOf(openDay?.let { ActivityMark.RoutineDay(it.activity.id, it.day.id) } ?: selectedMark ?: ActivityMark.Other).icon

    // A form that was started belongs to the day it was started on; only an untouched one moves.
    FollowTodayEffect(
        todayKey = todayKey,
        canFollow = { previousTodayKey ->
            selectedDateKey == previousTodayKey &&
                openDay == null &&
                nameText.isBlank() &&
                typedDuration.isBlank()
        },
        onFollow = { selectedDateKey = it },
    )

    /**
     * Closes the routine day open in the editor. Its minutes stay with it: left in the field, they
     * would be saved with the next day or entry as if they had been typed for it.
     */
    fun closeDay() {
        selectedRoutineDayId = null
        durationText = ""
        workoutChanged = false
    }

    // The workout that was just left, whose page opens once the records handed to this screen hold it.
    var finishedWorkoutId by remember { mutableStateOf<String?>(null) }

    /** Leaving a workout is what finishes it: everything done is stored, and its page says what came of it if anything changed. */
    fun leaveWorkout() {
        if (workoutChanged) finishedWorkoutId = openDay?.let { state.sessionFor(it.activity, it.day, selectedDateKey)?.id }
        closeDay()
    }

    // Back leaves the workout, so it asks first while something in it is not saved.
    var closeDayAsked by remember { mutableStateOf(false) }

    BackHandler(enabled = openDay != null) {
        pickerReturns = true
        if (unsaved) closeDayAsked = true else leaveWorkout()
    }

    // The day's records stand last, under the form and the calendar.
    val records = remember { BringIntoViewRequester() }

    fun selectActivity(mark: ActivityMark) {
        tappedChoice = mark.choice
        if (openDay != null) closeDay() else selectedRoutineDayId = null
        nameText = ""
        chosenOtherId = null
        message = null
        focusManager.clearFocus()
    }

    /** Chooses [activity] as a tap on it would: its tile, or Other with it chosen where it has no tile. */
    fun chooseActivity(activity: ListedActivity) {
        val tile = tileOf(activity)
        selectActivity(tile)
        if (tile == ActivityMark.Other) {
            nameText = activity.label
            chosenOtherId = activity.id
        }
    }

    /**
     * Makes the plan's choice the person's own once they use the form it opened: a day that gets a
     * record no longer asks for its plan, and the form in use must not go with it.
     */
    fun keepPlannedChoice() {
        if (tappedMark != null || planned == null) return
        val tile = tileOf(planned)
        tappedChoice = tile.choice
        if (tile == ActivityMark.Other) {
            nameText = planned.label
            chosenOtherId = planned.id
        }
    }

    LaunchedEffect(initialDateKey) {
        val day = initialDateKey ?: return@LaunchedEffect
        if (isValidDateKey(day) && openDay == null && !unsaved) {
            selectedDateKey = day
            // Coming back from a record leads to where it was opened, once the day has been laid out.
            repeat(2) { withFrameNanos { } }
            records.bringIntoView()
        }
        onInitialDateConsumed()
    }

    LaunchedEffect(requestedActivityId) {
        val requested = requestedActivityId ?: return@LaunchedEffect
        // An ID no retained activity has, removed since the notification was posted, leaves the
        // screen as it is; a session already open on the requested activity is not disturbed.
        val activity = rules.activity(requested)?.takeUnless { it.removed }
        if (activity != null && (selectedActivityId != activity.id || openDay == null)) {
            // The reminder asks for today's log of the activity it named: minutes typed before it
            // came were typed for another day or activity, and are let go.
            chooseActivity(activity)
            durationText = ""
            selectedDateKey = todayKey
            coroutineScope.launch { screenScrollState.animateScrollTo(0) }
        }
        onActivityRequestConsumed()
    }

    fun removeTimelineItem(item: ActivityTimelineItem): Boolean {
        val result = when (val source = item.source) {
            is ActivityTimelineSource.Logged -> deleteActivity(state, source.entry.id)
            is ActivityTimelineSource.Recorded -> deleteActivity(state, source.recorded.entry.id)
            is ActivityTimelineSource.Workout -> deleteWorkoutSession(state, source.session.id)
        }
        return result is DeleteActivityResult.Success && onStateChange(result.state)
    }

    var saveCelebrationSignal by remember { mutableIntStateOf(0) }

    // The one route recording of the app. While there is one, it takes the form's place, whichever
    // activity is selected: a run goes on when the app is left, and coming back finds it here.
    val context = LocalContext.current
    val recorder = remember(context) { RouteRecorder.of(context) }
    val recording by recorder.recording.collectAsState()
    val lastFixMillis by recorder.lastFixMillis.collectAsState()
    val unsavedOnPhone by recorder.unsavedOnPhone.collectAsState()
    var routeMessage by remember { mutableStateOf<Int?>(null) }
    // The route a recording just became. Its page opens once the records handed to this screen hold it.
    var finishedEntryId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(finishedWorkoutId, state.sessions) {
        val finished = finishedWorkoutId?.takeIf { id -> state.sessions.any { it.id == id } } ?: return@LaunchedEffect
        finishedWorkoutId = null
        onOpenWorkout(finished, true)
    }
    // The entry of a recording GPS never found. It has no page to open, so its row says why.
    var entryWithoutGps by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(finishedEntryId, state.activityEntries) {
        val finished = finishedEntryId?.takeIf { id -> state.activityEntries.any { it.id == id } } ?: return@LaunchedEffect
        finishedEntryId = null
        onOpenRoute(finished, true)
    }
    // A recording has the screen to itself, as a page of its own over this one: no tiles, no
    // calendar, nothing else to press. Back, or the arrow, closes it onto the screen behind, which
    // works as ever; the app's banner leads back to it. A new recording opens on its page.
    BackHandler(enabled = recording != null && recordingPage.open) { recordingPage.open = false }
    LaunchedEffect(recording == null) { if (recording == null) recordingPage.open = true }

    /** Whether the phone can measure a route now, location allowed and switched on; the line under the button says what is missing. */
    fun canMeasure(): Boolean {
        routeMessage = when {
            !RouteRecordingService.hasLocationPermission(context) -> R.string.activity_route_location_needed
            !RouteRecordingService.locationIsOn(context) -> R.string.activity_route_location_off
            else -> null
        }
        return routeMessage == null
    }

    // What to do once the person answered the question about their location: start, or resume.
    var afterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val askForLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        afterPermission?.invoke()
        afterPermission = null
    }

    /** Runs [action] where location may be used, and asks first where it may not yet. */
    fun withLocation(action: () -> Unit) {
        if (RouteRecordingService.hasLocationPermission(context)) return action()
        afterPermission = action
        // The notification that shows the recording is asked for with it, since Android 13 asks for each.
        val asked = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) +
            listOfNotNull(Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU })
        askForLocation.launch(asked.toTypedArray())
    }

    fun startRecording(activity: ListedActivity) = withLocation {
        if (canMeasure() && recorder.start(activity.id, System.currentTimeMillis())) RouteRecordingService.start(context, rules.distanceUnit)
    }

    fun resumeRecording() = withLocation {
        if (canMeasure()) {
            recorder.resume()
            RouteRecordingService.start(context, rules.distanceUnit)
        }
    }

    fun finishRecording() {
        // Paused first: the time it ran ends here, and a save that fails leaves it waiting.
        recorder.pause()
        val finished = recorder.recording.value ?: return
        val dateKey = habitDate(Instant.ofEpochMilli(finished.startedAtMillis).atZone(ZoneId.systemDefault())).toString()
        val result = recordRoute(state, finished, dateKey)
        if (result is RecordActivityResult.Success && onStateChange(result.state)) {
            recorder.clear()
            routeMessage = null
            val hasRoute = result.entry.route != null
            if (!hasRoute) entryWithoutGps = result.entry.id
            // What was recorded is shown at once, unless a session opened before it still waits
            // under the panel: leaving would close it.
            if (openDay == null) {
                selectedDateKey = dateKey
                if (hasRoute) finishedEntryId = result.entry.id
            }
        } else {
            // Kept, paused, so nothing of the run is lost: Finish can be tried again, or the recording discarded.
            routeMessage = R.string.activity_save_failed
        }
    }

    fun saveActivity() {
        keepPlannedChoice()
        if (!durationIsValid) {
            message = ActivityFormMessage(
                text = R.string.activity_duration_invalid,
                errorField = ActivityFormField.Duration,
            )
            return
        }

        val result = if (selectedActivityId != null) {
            recordActivityOf(state, selectedActivityId, selectedDateKey, parsedDuration, notes = null)
        } else {
            recordActivity(state, rawName = nameText, dateKey = selectedDateKey, durationMinutes = parsedDuration, notes = null)
        }

        when (result) {
            is RecordActivityResult.Success -> {
                if (onStateChange(result.state)) {
                    // The button celebrates the save; a second confirmation only pushes the page down.
                    saveCelebrationSignal += 1
                    if (selectedMark == ActivityMark.Other) {
                        nameText = ""
                        chosenOtherId = null
                    }
                    durationText = ""
                    message = null
                    focusManager.clearFocus()
                } else {
                    message = ActivityFormMessage(
                        text = R.string.activity_save_failed,
                        errorField = ActivityFormField.General,
                    )
                }
            }

            is RecordActivityResult.Invalid -> {
                val field = when (result.problem) {
                    ActivityProblem.InvalidDuration -> ActivityFormField.Duration
                    ActivityProblem.MissingName, ActivityProblem.NotFound -> ActivityFormField.Name
                    ActivityProblem.InvalidDate, ActivityProblem.BlankEntryId -> ActivityFormField.General
                }
                message = ActivityFormMessage(result.problem.message, errorField = field)
            }
        }
    }

    // What Other's field holds: the plan's activity fills it as a tap on that activity would.
    val otherName = if (tappedMark == null) planned?.label.orEmpty() else nameText
    val canSaveActivity = !hasRoutine &&
        (selectedMark != ActivityMark.Other || otherName.isNotBlank()) &&
        durationIsValid

    ViewTheme(presentation.colors) {
        GuardUnsavedWork(unsaved, leave, testTag = "activity_discard")
        if (closeDayAsked) {
            DiscardChangesDialog(
                testTag = "activity_discard",
                onDiscard = {
                    closeDayAsked = false
                    leaveWorkout()
                },
                onKeep = { closeDayAsked = false },
            )
        }
        val current = recording
        if (current != null && recordingPage.open) {
            RoutePanel(
                modifier = modifier,
                recording = current,
                activityLabel = rules.activity(current.activityId)?.label.orEmpty(),
                unit = rules.distanceUnit,
                lastFixMillis = lastFixMillis,
                // What the person must do comes first; a recording kept only in memory is said otherwise.
                message = (routeMessage ?: R.string.activity_route_unsaved.takeIf { unsavedOnPhone })?.let { stringResource(it) },
                reservedMessages = RouteMessages.map { stringResource(it) },
                onStartNow = { recorder.startNow() },
                onPause = recorder::pause,
                onResume = ::resumeRecording,
                onFinish = ::finishRecording,
                onDiscard = {
                    recorder.clear()
                    routeMessage = null
                },
            )
            return@ViewTheme
        }

        /** Stores [updated] with the minutes the field holds. Without the field a recorded duration stays: it is a fact. */
        fun storeWorkout(day: OpenRoutineDay, updated: AppState, minutesText: String = typedDuration): Boolean {
            val typed = minutesText.trim()
            val minutes = typed.toIntOrNull()?.takeIf { it > 0 }
            val withMinutes = if (logsDuration && (typed.isEmpty() || minutes != null)) updated.withWorkoutDuration(day.activity, day.day, selectedDateKey, minutes) else updated
            if (withMinutes == state) return true
            val before = state.sessionFor(day.activity, day.day, selectedDateKey)
            return onStateChange(withMinutes).also { stored ->
                if (stored && withMinutes.sessionFor(day.activity, day.day, selectedDateKey) != before) workoutChanged = true
            }
        }

        @Composable
        fun DurationField() = MomentumTextField(
            value = durationText,
            onValueChange = {
                keepPlannedChoice()
                durationText = it
                if (message?.errorField == ActivityFormField.Duration) message = null
                if (openDay != null) storeWorkout(openDay, state, minutesText = it)
            },
            label = stringResource(R.string.activity_duration_label),
            error = (
                message?.takeIf { it.errorField == ActivityFormField.Duration }?.text
                    ?: R.string.activity_duration_invalid.takeIf { !durationIsValid }
                )?.let { stringResource(it) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "activity_duration",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
            ),
        )

        // A workout has the screen to itself, as a recording does: during a set there is nothing
        // else to do here. Back leads out of it.
        if (openDay != null) {
            val workoutScroll = rememberScrollState()
            DisposableEffect(workoutHeading) { onDispose { workoutHeading.shown = null } }
            Box(modifier.fillMaxSize().imePadding().verticalScroll(workoutScroll), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = WorkoutWidth)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .unfoldingFrom(key = openDay.day.id, fromY = unfoldFrom, animate = unfoldFrom >= 0f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SelectedDayLine(selectedDateKey = selectedDateKey, openingDateKey = todayKey, testTag = "activity_selected_day")
                    GymWorkoutEditor(
                        configuration = rules,
                        activity = openDay.activity,
                        selectedDay = openDay.day.id,
                        dateKey = selectedDateKey,
                        state = state,
                        onStateChange = { storeWorkout(openDay, it) },
                        onUnsavedChange = { exerciseUnsaved = it },
                        onTitleChange = { workoutHeading.shown = WorkoutHeading.Shown(it, formIcon) },
                        onPageChange = { coroutineScope.launch { workoutScroll.scrollTo(0) } },
                        durationField = if (logsDuration) ({ DurationField() }) else null,
                    )
                }
            }
            return@ViewTheme
        }
        MomentumPanes(
            modifier = modifier,
            scroll = screenScrollState,
            verticalPadding = 12.dp,
            detailFirst = true,
            leading = {
                ActivityHistory(
                    grid = history,
                    configuration = rules,
                    selectedDateKey = selectedDateKey,
                    todayKey = todayKey,
                    onDayClick = { day ->
                        selectedDateKey = day.dateKey
                        selectedRoutineDayId = null
                        message = null
                    },
                )

                ActivityTimeline(
                    items = timeline.map { item ->
                        val logged = item.source as? ActivityTimelineSource.Logged
                        if (logged != null && logged.entry.id == entryWithoutGps) {
                            item.copy(detail = listOfNotNull(item.detail, uiText(R.string.activity_route_none_recorded)).joinedBy(" · "))
                        } else {
                            item
                        }
                    },
                    configuration = rules,
                    dayLabel = parseDateKey(selectedDateKey)
                        ?.let { formatDate(it, DateStyle.WeekdayDayMonth, locale) }
                        .orEmpty(),
                    onRemove = ::removeTimelineItem,
                    onOpenRoute = { entryId -> onOpenRoute(entryId, false) },
                    onOpenWorkout = { sessionId -> onOpenWorkout(sessionId, false) },
                    modifier = Modifier.bringIntoViewRequester(records),
                )
            },
        ) {
            SelectedDayLine(
                selectedDateKey = selectedDateKey,
                openingDateKey = todayKey,
                testTag = "activity_selected_day",
            )

            // The header already counts an ordinary week; only holidays or sick days lower the
            // target, and that is the one thing worth a line here.
            val usualWeeklyTarget = state.activityRules.daysAWeekOf(LocalDate.parse(todayKey).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
            if (week != null && week.expected < usualWeeklyTarget) {
                Text(
                    text = pluralStringResource(R.plurals.activity_lighter_week, week.expected, week.done, week.expected),
                    style = MaterialTheme.typography.titleMedium,
                    color = presentation.colors.label,
                    modifier = Modifier.testTag("activity_week_days"),
                )
            }
            ActivityTileRow(
                tiles = tiles,
                configuration = rules,
                selected = selectedMark,
                onSelect = ::selectActivity,
            )

            // Until something is chosen there is nothing to fill in.
            if (selectedMark != null) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (selectedMark == ActivityMark.Other || !hasRoutine) {
                    // Other owns the overflow picker, including activities with a routine.
                    val other = selectedMark == ActivityMark.Other
                    val underOther = rules.activitiesUnderOther()
                    if (other && underOther.isNotEmpty()) {
                        OtherActivityChoices(
                            activities = underOther,
                            configuration = rules,
                            chosenName = otherName,
                            onChoose = ::chooseActivity,
                        )
                    }
                    // Only Other is named here: a chosen tile already says what the activity is.
                    if (other) ActivityNameField(
                        value = otherName,
                        onValueChange = {
                            tappedChoice = ActivityMark.Other.choice
                            nameText = it
                            chosenOtherId = null
                            if (message?.errorField == ActivityFormField.Name) message = null
                        },
                        isError = message?.errorField == ActivityFormField.Name,
                    )
                }

                // Only where Settings asks for it. The duration belongs to the entry the button
                // below saves, so it stands above it.
                if (logsDuration) DurationField()

                // A recording measures what happens now, so it is offered on today alone, above
                // whatever else logs the activity: its routine's days, or the plain save. It is a
                // card as a routine's day is. One recording runs at a time: while this activity's
                // does, the card leads back to it, since this is where a person looks for it. What
                // the phone still needs before it can record, such as location, the card says itself.
                val recordable = selectedActivity?.takeIf {
                    it.recordsRoute && selectedDateKey == todayKey && RouteRecordingService.phoneHasGps(context)
                }
                val recordingCard: (@Composable () -> Unit)? = recordable?.takeIf { current == null || current.activityId == it.id }?.let { activity ->
                    {
                        val look = rules.lookOf(ActivityMark.Listed(activity.id))
                        if (current == null) {
                            LogStartCard(
                                title = stringResource(R.string.activity_route_start),
                                line = stringResource(R.string.activity_route_start_line),
                                detail = stringResource(routeMessage ?: R.string.activity_route_start_detail),
                                detailIsWarning = routeMessage != null,
                                badgeColor = look.containerColor,
                                badgeContentColor = look.contentColor,
                                onClick = { startRecording(activity) },
                                testTag = "activity_route_start",
                                pill = { RouteBetaPill(Modifier.testTag("activity_route_beta")) },
                            ) { Icon(imageVector = Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(28.dp)) }
                        } else {
                            LogStartCard(
                                title = stringResource(R.string.activity_route_back),
                                line = stringResource(if (current.paused) R.string.activity_route_back_paused else R.string.activity_route_back_running),
                                detail = stringResource(rules.distanceUnit.words.distance, formatDistance(current.route.distanceMeters, rules.distanceUnit, locale)),
                                badgeColor = look.containerColor,
                                badgeContentColor = look.contentColor,
                                onClick = { recordingPage.open = true },
                                testTag = "activity_route_back",
                            ) { Icon(imageVector = Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(28.dp)) }
                        }
                    }
                }

                if (hasRoutine) {
                    val activity = requireNotNull(selectedActivity)
                    // The ways today's log begins stand as one list, as far apart as the days are.
                    Column(verticalArrangement = Arrangement.spacedBy(LogStartCardSpacing)) {
                        recordingCard?.invoke()
                        GymPlanPicker(
                            configuration = rules,
                            activity = activity,
                            nextDayId = activity.nextRoutineDay(state.sessions)?.id,
                            modifier = Modifier.unfoldingFrom(key = activity.id, fromY = 0f, animate = pickerReturns),
                            onPlanSelected = { day, cardTop ->
                                when {
                                    !durationIsValid -> message = ActivityFormMessage(
                                        text = R.string.activity_duration_invalid,
                                        errorField = ActivityFormField.Duration,
                                    )

                                    else -> {
                                        keepPlannedChoice()
                                        // A recorded session opens on its own minutes, as it does from
                                        // the day's records; a new one takes what was typed for it.
                                        activity.day(day)?.let { state.sessionFor(activity, it, selectedDateKey) }?.durationMinutes
                                            ?.let { durationText = it.toString() }
                                        message = null
                                        unfoldFrom = cardTop
                                        pickerReturns = false
                                        selectedRoutineDayId = day
                                    }
                                }
                            },
                        )
                    }
                } else {
                    recordingCard?.invoke()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Momentary because the same activity can honestly be logged
                        // twice in a day.
                        MomentaryCompletionButton(
                            actionLabel = stringResource(R.string.activity_save),
                            completedLabel = stringResource(R.string.activity_saved),
                            onClick = ::saveActivity,
                            icon = formIcon,
                            testTag = "activity_save",
                            celebrationSignal = saveCelebrationSignal,
                            enabled = canSaveActivity,
                        )
                        // Under the button, where the space is already reserved: a failed
                        // save moves neither the choices above nor the day's records below.
                        ReservedMessage(
                            text = message
                                ?.takeIf {
                                    it.errorField == ActivityFormField.General ||
                                        it.errorField == ActivityFormField.Name
                                }
                                ?.text
                                ?.let { stringResource(it) },
                            testTag = "activity_form_message",
                        )
                    }
                }
            }
        }
    }
}

/** Every line the route's reserved message may show, so its space fits the longest at any font. */
private val RouteMessages = listOf(R.string.activity_route_location_needed, R.string.activity_route_location_off, R.string.activity_save_failed, R.string.activity_route_unsaved)

/** What the app's header says while a workout has the screen, in place of the view's name and its tokens. */
internal class WorkoutHeading {
    data class Shown(val title: String, val icon: ImageVector)

    var shown by mutableStateOf<Shown?>(null)
}

/** As wide as a workout gets on an open or large screen, so its buttons stay within reach of each other. */
private val WorkoutWidth = 520.dp

/** The routine day the editor is open on, with the activity whose routine it belongs to. */
private data class OpenRoutineDay(val activity: ListedActivity, val day: RoutineDay)

/** A tile's choice as the saved screen state keeps it: text, so a tile gone since reads as no choice. */
private val ActivityMark.choice: String
    get() = when (this) {
        ActivityMark.Other -> "custom"
        is ActivityMark.Listed -> "activity:$activityId"
        is ActivityMark.RoutineDay -> "routine:$dayId"
    }
