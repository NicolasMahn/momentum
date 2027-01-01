package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.format.formatDate
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.domain.mo.MoEvent
import de.nicolasmahn.momentum.domain.mo.MoStreakLoss
import de.nicolasmahn.momentum.feature.mo.renderStreakShareImage
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.feature.mo.MoBackfill
import de.nicolasmahn.momentum.feature.mo.momentKey
import de.nicolasmahn.momentum.feature.mo.MoMomentsSeen
import de.nicolasmahn.momentum.feature.mo.MoEventLedger
import de.nicolasmahn.momentum.core.locale.withAppLanguage
import de.nicolasmahn.momentum.feature.statistics.statisticsExport
import de.nicolasmahn.momentum.feature.statistics.StatisticsExportInput
import de.nicolasmahn.momentum.domain.mo.trackerDueMinutes
import de.nicolasmahn.momentum.domain.mo.habitDayMinuteOf
import de.nicolasmahn.momentum.domain.substance.isSubstancesLoggedFor
import de.nicolasmahn.momentum.domain.substance.substanceAskedDay
import de.nicolasmahn.momentum.domain.substance.recordDayForStreak
import de.nicolasmahn.momentum.domain.TrackerStatisticsContribution

import de.nicolasmahn.momentum.domain.TrackerStatisticsIndex

import de.nicolasmahn.momentum.core.text.UiText

import de.nicolasmahn.momentum.domain.measurement.applyingMeasurementEdits
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.addMeasurement
import de.nicolasmahn.momentum.domain.measurement.deleteMeasurement
import de.nicolasmahn.momentum.domain.measurement.recordedDaysOf
import de.nicolasmahn.momentum.domain.measurement.starterMeasurement
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.feature.tracker.TrackerModule
import de.nicolasmahn.momentum.feature.tracker.TrackerModules
import de.nicolasmahn.momentum.feature.tracker.TrackerScreenHost
import de.nicolasmahn.momentum.feature.tracker.ChecklistTrackerModule
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import de.nicolasmahn.momentum.feature.tracker.MeasurementTrackerModule
import de.nicolasmahn.momentum.feature.tracker.QuestionsTrackerModule
import de.nicolasmahn.momentum.feature.tracker.TimeTrackerModule
import de.nicolasmahn.momentum.feature.tracker.LoggedTrackerActions
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.tracker.homeTracker
import de.nicolasmahn.momentum.feature.tracker.trackerRef
import de.nicolasmahn.momentum.feature.tracker.trackerCreationType
import de.nicolasmahn.momentum.feature.tracker.trackerCreationVariant
import de.nicolasmahn.momentum.core.text.resolve
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.core.time.localDateKeys
import de.nicolasmahn.momentum.core.time.nowMillis
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.LocalNoticePadding
import de.nicolasmahn.momentum.core.ui.LocalPaneSplit
import de.nicolasmahn.momentum.core.ui.SupportingPane
import de.nicolasmahn.momentum.core.ui.lastPane
import de.nicolasmahn.momentum.core.ui.LocalDaysOff
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.LocalDayCovers
import de.nicolasmahn.momentum.core.ui.NavigationRow
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.core.ui.LeaveGuard
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.core.ui.theme.MomentumTransparent
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.LoggedViewKind
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import de.nicolasmahn.momentum.domain.questions.addQuestions
import de.nicolasmahn.momentum.domain.questions.answeredDaysOf
import de.nicolasmahn.momentum.domain.questions.applyingQuestionsEdits
import de.nicolasmahn.momentum.domain.questions.deleteQuestions
import de.nicolasmahn.momentum.domain.questions.namedAnswerIds
import de.nicolasmahn.momentum.domain.questions.namedQuestionIds
import de.nicolasmahn.momentum.domain.questions.starterQuestions
import de.nicolasmahn.momentum.feature.settings.NamedQuestionIds
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.mo.DefaultRewardStart
import java.time.LocalDate
import de.nicolasmahn.momentum.persistence.PassChoices
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.SeededGym
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.SeededGymDayIds
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.mo.moDaySlot
import de.nicolasmahn.momentum.domain.mo.moEvents
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.domain.time.TimeEdit
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.namedActivityIds
import de.nicolasmahn.momentum.domain.time.TimeSession
import de.nicolasmahn.momentum.domain.time.addTime
import de.nicolasmahn.momentum.domain.time.applyingTimeEdits
import de.nicolasmahn.momentum.domain.time.deleteTime
import de.nicolasmahn.momentum.domain.time.loggedDaysOf
import de.nicolasmahn.momentum.domain.time.starterTime
import de.nicolasmahn.momentum.domain.time.finishTimeSession
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.applyingSubstanceEdits
import de.nicolasmahn.momentum.feature.questions.QuestionsDayChange
import de.nicolasmahn.momentum.feature.logactivity.ActivityLogScreen
import de.nicolasmahn.momentum.feature.logactivity.gym.WorkoutRecovery
import de.nicolasmahn.momentum.feature.logactivity.rememberWorkoutState
import de.nicolasmahn.momentum.feature.logactivity.route.RecordingBanner
import de.nicolasmahn.momentum.feature.logactivity.route.RecordingPage
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecorder
import de.nicolasmahn.momentum.feature.logactivity.route.recordedRoute
import de.nicolasmahn.momentum.feature.mo.moPicture
import de.nicolasmahn.momentum.feature.mo.MoNewsSeen
import de.nicolasmahn.momentum.feature.mo.TrackerBankPresentation
import de.nicolasmahn.momentum.feature.mo.bankReservation
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel
import de.nicolasmahn.momentum.feature.mo.label
import de.nicolasmahn.momentum.feature.mo.MoStreakScreen
import de.nicolasmahn.momentum.feature.mo.MoTaskStanding
import de.nicolasmahn.momentum.feature.mo.canSetAside
import de.nicolasmahn.momentum.feature.mo.canChooseRest
import de.nicolasmahn.momentum.domain.mo.canQuiet
import de.nicolasmahn.momentum.feature.tracker.CheckpointTokens
import de.nicolasmahn.momentum.domain.mo.MoChoices
import de.nicolasmahn.momentum.domain.mo.checkpointsToSetAside
import de.nicolasmahn.momentum.feature.mo.tokensLeft
import de.nicolasmahn.momentum.feature.mo.tokensOnCheckpoints
import de.nicolasmahn.momentum.feature.mo.plannedRestDays
import de.nicolasmahn.momentum.feature.mo.restDaysLeft
import de.nicolasmahn.momentum.feature.mo.moDayCovers
import de.nicolasmahn.momentum.feature.mo.saidTodayCovers
import de.nicolasmahn.momentum.feature.mo.isNews
import de.nicolasmahn.momentum.reminder.currentBedtime
import de.nicolasmahn.momentum.feature.mo.moFreeDayKeys
import de.nicolasmahn.momentum.feature.time.sessionAppearance
import de.nicolasmahn.momentum.feature.tracker.missingTrackerIdentity
import de.nicolasmahn.momentum.feature.time.TimeDayChange
import de.nicolasmahn.momentum.feature.time.TimeFocusQuestion
import de.nicolasmahn.momentum.feature.time.TimedMinutes
import de.nicolasmahn.momentum.feature.time.TimeSessionHost
import de.nicolasmahn.momentum.feature.time.TimeSessions
import de.nicolasmahn.momentum.feature.settings.BackupWarning
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.core.text.titleRes
import de.nicolasmahn.momentum.feature.settings.LocalRecordsExist
import de.nicolasmahn.momentum.feature.settings.LocalExampleDraft
import de.nicolasmahn.momentum.feature.settings.NotificationAsk
import de.nicolasmahn.momentum.feature.settings.SettingsPage
import de.nicolasmahn.momentum.feature.settings.SettingsSearchField
import de.nicolasmahn.momentum.feature.settings.SettingsStart
import de.nicolasmahn.momentum.feature.settings.parentPage
import de.nicolasmahn.momentum.persistence.hasRecords
import de.nicolasmahn.momentum.persistence.isUntouched
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.feature.settings.ExamplePreview
import de.nicolasmahn.momentum.feature.settings.SettingsScreen
import de.nicolasmahn.momentum.feature.statistics.StatisticsPage
import de.nicolasmahn.momentum.feature.statistics.StatisticsPageScreen
import de.nicolasmahn.momentum.feature.statistics.StatisticsRange
import de.nicolasmahn.momentum.feature.statistics.StatisticsScreen
import de.nicolasmahn.momentum.feature.statistics.defaultStatisticsRange
import de.nicolasmahn.momentum.feature.statistics.headingOf
import de.nicolasmahn.momentum.feature.statistics.shows
import de.nicolasmahn.momentum.feature.substances.SubstanceScreen
import de.nicolasmahn.momentum.domain.checklist.progressOf
import de.nicolasmahn.momentum.domain.checklist.recordDayFor
import de.nicolasmahn.momentum.domain.checklist.checklistRecordedDates
import de.nicolasmahn.momentum.domain.checklist.starterChecklist
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.visibilityInUse
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.feature.measurement.MeasurementDayChange
import de.nicolasmahn.momentum.domain.DayChangeResult
import de.nicolasmahn.momentum.domain.changingDay
import de.nicolasmahn.momentum.persistence.backup.DurableBackupManager
import de.nicolasmahn.momentum.reminder.ReminderCompletionNotification
import de.nicolasmahn.momentum.reminder.activityReminderSubject
import de.nicolasmahn.momentum.reminder.activityWasLoggedForDate
import de.nicolasmahn.momentum.reminder.substancesWereLoggedForDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@Composable
internal fun MomentumApp(
    state: AppState,
    rewardStart: LocalDate = DefaultRewardStart,
    onStateChange: (AppState) -> Boolean,
    /**
     * Stores Activity's page as saved and moves its reminder to the week as stored. It has no
     * default: storing the edits alone would leave the alarm waiting for a day the week dropped.
     */
    onActivitySave: (edits: List<ActivityEdit>) -> ViewWrite,
    featureVisibility: FeatureVisibilitySettings = FeatureVisibilitySettings(),
    holidaySchedule: HolidaySchedule = HolidaySchedule(),
    passChoices: PassChoices? = null,
    onPassChoicesChange: (PassChoices) -> Boolean = { true },
    onHolidayScheduleChange: (HolidaySchedule) -> Boolean = { true },
    onFeatureVisibilityChange: (FeatureVisibilitySettings) -> Boolean = { true },
    reminderSettings: ReminderSettings = ReminderSettings(),
    onReminderSettingsChange: (ReminderSettings) -> Boolean = { true },
    /** Stores a checklist's page as saved: the edits made on it, applied on the day they are saved. */
    onChecklistSave: (checklistId: String, edits: List<ChecklistEdit>) -> Boolean = { _, _ -> true },
    /** Stores a new checklist: its starter, and the edits the setup made to it. */
    onChecklistCreate: (starter: ChecklistConfiguration, edits: List<ChecklistEdit>) -> Boolean = { _, _ -> true },
    /** Deletes a checklist a person made, with its records, its reminders and its hidden entry. */
    onChecklistDelete: (checklistId: String) -> Boolean = { true },
    /** A save changed a checklist's records, so a reminder on show may have been answered. */
    onChecklistSaved: (checklistId: String, before: AppState, after: AppState) -> Unit = { _, _, _ -> },
    /** Stores the Substances page as saved: the edits made on it, applied on the day they are saved, with its check-in's alarm set or cancelled. */
    onSubstancesSave: (List<SubstanceEdit>) -> Boolean = { edits -> onStateChange(state.applyingSubstanceEdits(edits, currentHabitDate())) },
    /** Stores a measurement's page as saved: the edits made, applied on the habit day they are saved. */
    onMeasurementSave: (measurementId: String, edits: List<MeasurementEdit>) -> ViewWrite = { measurementId, edits ->
        viewWrite(onStateChange(state.applyingMeasurementEdits(measurementId, edits, currentHabitDate())))
    },
    /** Stores a new measurement: its starter, and the edits the setup made to it. Refused where anything names its ID by then. */
    onMeasurementCreate: (starter: MeasurementConfiguration, edits: List<MeasurementEdit>) -> ViewWrite = { starter, edits ->
        viewWrite(
            runCatching { state.addMeasurement(starter, featureVisibility.namedIds(LoggedViewKind.Measurement)).applyingMeasurementEdits(starter.id, edits, currentHabitDate()) }
                .getOrNull()?.let(onStateChange) ?: false,
        )
    },
    /** Deletes a measurement a person made, with every record of it, its reminder and its hidden entry. */
    onMeasurementDelete: (measurementId: String) -> Boolean = { measurementId ->
        runCatching { state.deleteMeasurement(measurementId) }.getOrNull()?.let(onStateChange) ?: false
    },
    /** Saves or removes one day's number of a measurement, decided against the records as they are stored at that moment. */
    onMeasurementDayChange: (MeasurementDayChange) -> DayChangeResult = { change -> state.changingDay(change, nowMillis(), onStateChange) },
    /** A stored tracker record may have answered its reminder for that day. */
    onDayLogged: (view: LoggedViewRef, dateKey: String, before: AppState, after: AppState) -> Unit = { _, _, _, _ -> },
    /** Stores a questions view's page as saved: the edits made, applied on the habit day they are saved. */
    onQuestionsSave: (viewId: String, edits: List<QuestionsEdit>) -> ViewWrite = { viewId, edits ->
        viewWrite(onStateChange(state.applyingQuestionsEdits(viewId, edits, currentHabitDate())))
    },
    /** Stores a new questions view: its starter, and the edits the setup made to it. Refused where anything names its ID by then. */
    onQuestionsCreate: (starter: QuestionsConfiguration, edits: List<QuestionsEdit>) -> ViewWrite = { starter, edits ->
        viewWrite(
            runCatching {
                state.addQuestions(starter.copy(madeOn = currentHabitDate()), featureVisibility.namedIds(LoggedViewKind.Questions)).applyingQuestionsEdits(starter.id, edits, currentHabitDate())
            }.getOrNull()?.let(onStateChange) ?: false,
        )
    },
    /** Deletes a questions view a person made, with every entry of it, its reminder and its hidden entry. */
    onQuestionsDelete: (viewId: String) -> Boolean = { viewId ->
        runCatching { state.deleteQuestions(viewId) }.getOrNull()?.let(onStateChange) ?: false
    },
    /** Saves or removes one day's answers of a questions view, decided against the entries as they are stored at that moment. */
    onQuestionsDayChange: (QuestionsDayChange) -> DayChangeResult = { change -> state.changingDay(change, nowMillis(), onStateChange) },
    /** Stores a time view's page as saved: the edits made, applied on the habit day they are saved. */
    onTimeSave: (viewId: String, edits: List<TimeEdit>) -> ViewWrite = { viewId, edits ->
        viewWrite(onStateChange(state.applyingTimeEdits(viewId, edits, currentHabitDate())))
    },
    /** Stores a new time view: its starter, and the edits the setup made to it. Refused where anything names its ID by then. */
    onTimeCreate: (starter: TimeConfiguration, edits: List<TimeEdit>) -> ViewWrite = { starter, edits ->
        viewWrite(
            runCatching { state.addTime(starter, featureVisibility.namedIds(LoggedViewKind.Time)).applyingTimeEdits(starter.id, edits, currentHabitDate()) }
                .getOrNull()?.let(onStateChange) ?: false,
        )
    },
    /** Deletes a time view a person made, with every log of it, its reminder and its hidden entry. */
    onTimeDelete: (viewId: String) -> Boolean = { viewId ->
        runCatching { state.deleteTime(viewId) }.getOrNull()?.let(onStateChange) ?: false
    },
    /** Adds minutes to one day of a time view or removes the day, decided against the logs as they are stored at that moment. */
    onTimeDayChange: (TimeDayChange) -> DayChangeResult = { change -> state.changingDay(change, nowMillis(), onStateChange) },
    /** Stores what a timed session timed as it ends, decided against the logs as they are stored at that moment. */
    onTimeSessionSave: (session: TimeSession, endMillis: Long) -> DayChangeResult = { session, endMillis ->
        state.changingDay(TimedMinutes(session, endMillis), nowMillis(), onStateChange)
    },
    additionalTrackerModules: List<TrackerModule> = emptyList(),
    requestedNavigation: AppNavigationRequest? = null,
    onDestinationConsumed: () -> Unit = {},
    onReminderCompletion: (ReminderCompletionNotification) -> Unit = {},
    /** The one timed session of the app, whichever time view it is of. */
    timeSessions: TimeSessions = TimeSessions.of(LocalContext.current.applicationContext),
    workoutRecovery: WorkoutRecovery? = null,
    onChooseExample: (Example) -> Unit = {},
    examplePreview: ExamplePreview? = null,
    windowFold: WindowFold? = null,
    firstStartOpen: Boolean = false,
    /** The first start was finished, and never comes again. */
    onFirstStartAnswered: () -> Unit = {},
    /** The setup's last question, shown in Home's place until it is answered. */
    asksForNotifications: Boolean = false,
    onNotificationsAnswered: () -> Unit = {},
) {
    val workouts = rememberWorkoutState(
        state, workoutRecovery,
        resume = requestedNavigation == null && !firstStartOpen && examplePreview == null &&
            timeSessions.session == null && featureVisibility.isVisible(DashboardFeature.Activity),
    )
    var selectedScreenName by rememberSaveable {
        mutableStateOf(when {
            examplePreview != null -> AppDestination.Settings.name
            firstStartOpen -> AppDestination.SettingsPage.name
            workouts.current != null -> AppDestination.Activity.name
            else -> AppDestination.Home.name
        })
    }
    var selectedChecklistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedLoggedViewId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackerType by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackerId by rememberSaveable { mutableStateOf<String?>(null) }
    // Effects must read the saved reference after navigation, including before recomposition.
    fun selectedTracker(): TrackerRef? = runCatching {
        selectedTrackerType?.let { type -> selectedTrackerId?.let { id -> TrackerRef(TrackerTypeId(type), id) } }
    }.getOrNull()
    var selectedSettingsPage by rememberSaveable { mutableStateOf(if (firstStartOpen) SettingsPage.Views.key else null) }
    var addingFromHome by rememberSaveable { mutableStateOf(false) }
    // The view that led to the Holidays page, until the person goes anywhere else.
    var holidayFor by rememberSaveable(stateSaver = OptionalTrackerRefSaver) { mutableStateOf(null) }
    // Home offers a shortcut to edit the new tracker until the person moves on.
    var createdPageKey by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedActivityId by rememberSaveable { mutableStateOf<String?>(null) }
    val recordingPage = remember { RecordingPage() }
    var requestedChecklistDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedSubstanceDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedLoggedDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var correctionDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedActivityDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedStatisticsPage by rememberSaveable { mutableStateOf<String?>(null) }
    var statisticsTrail by rememberSaveable(stateSaver = StatisticsTrail.Saver) { mutableStateOf(StatisticsTrail()) }
    // One range for every page of Statistics, so going deeper keeps looking at the same stretch of time.
    var statisticsRange by rememberSaveable { mutableStateOf<StatisticsRange?>(null) }
    // Going deeper replaces the page, and Back should find it scrolled where it was left.
    val statisticsPlaces = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val motionEnabled = platformAnimationsEnabled()
    // The one place the live day is collected. Every screen receives it as a plain string, so a
    // screen left open for days follows the day without owning a clock of its own.
    val systemDateKeys = remember { localDateKeys() }
    val todayKey by systemDateKeys.collectAsState(initial = currentDateKey())
    // A checklist with nothing on it is nowhere in use: Home, the streak and the doors read the
    // switches with such a checklist hidden; Settings reads them as they are.
    val shownVisibility = remember(state, featureVisibility, todayKey) {
        state.visibilityInUse(featureVisibility, requireNotNull(parseDateKey(todayKey)))
    }
    // Overdue depends on the clock, so Home looks at it again every minute while it is open.
    val minuteNow by produceState(LocalTime.now()) {
        while (true) {
            delay(MillisPerMinute - System.currentTimeMillis() % MillisPerMinute)
            value = LocalTime.now()
        }
    }
    // One walk of the history serves the mood and the calendars' free days, keyed on every input it
    // reads. The stored choices are applied on top, those that still stand, so choosing one does
    // not walk the history again.
    val moduleRewards = additionalTrackerModules.flatMap { it.rewards }
    val moduleObservations = additionalTrackerModules.flatMap { it.observations }
    val moEvaluation = remember(state, featureVisibility, todayKey, holidaySchedule, rewardStart, moduleRewards, moduleObservations) {
        MoEvaluation(state, featureVisibility, requireNotNull(parseDateKey(todayKey)), holidaySchedule, rewardStart, moduleRewards, moduleObservations)
    }
    val storedChoices = passChoices?.on(moEvaluation.today) ?: MoChoices()
    val choices = storedChoices.copy(tasks = storedChoices.tasks + additionalTrackerModules.flatMap { it.chosenPasses })
    val mood = remember(moEvaluation, choices) { moEvaluation.moodWith(choices) }
    val observationDay = moEvaluation.today
    val observedRecordTimes = moEvaluation.observations.associate { it.ref to it.latestActionToday(observationDay) }
    val observedActions = moEvaluation.observations.associate { it.ref to it.recordedActionKeysOn(observationDay) }
    val owedActions = moEvaluation.observations.mapNotNull { observation ->
        observation.owedActionKeysOn?.let { observation.ref to it(observationDay) }
    }.toMap()
    val observedKept = mood.keptTrackersToday.toSet()
    var observedCompletions by rememberSaveable {
        mutableStateOf(ObservedTrackerCompletions(todayKey, observedKept, observedRecordTimes, observedActions, owedActions))
    }
    val newlyLogged = observedCompletions.celebrating.takeIf { observedCompletions.dayKey == todayKey }
    SideEffect {
        val seen = observedCompletions.seeing(todayKey, observedKept, observedRecordTimes, observedActions, owedActions)
        if (seen != observedCompletions) observedCompletions = seen
    }
    val appContext = LocalContext.current.applicationContext
    val moEvents = remember(mood) { moEvents(mood) }
    val moNewsSeen = remember(appContext) { MoNewsSeen(appContext) }
    val moMomentsSeen = remember(appContext) { MoMomentsSeen(appContext) }
    // Events already true when the app opened have had their moment, except news that has not been
    // handed over today, and a lost streak or a level, which wait until their own screen was seen.
    var moLedger by remember {
        mutableStateOf(
            MoEventLedger(
                celebrated = moEvents.filter { it.momentKey == null && !(it.isNews && !moNewsSeen.isSeen(todayKey)) }.toSet(),
                momentsSeen = moMomentsSeen.all(),
            ),
        )
    }
    val moEvent = moLedger.next(moEvents)
    val bedtime = remember(reminderSettings.fallbackAlarmTime, reminderSettings.fixedBedtime, minuteNow) {
        appContext.currentBedtime(reminderSettings)
    }
    val livePicture = moPicture(mood, reminderSettings, LocalDateTime.of(requireNotNull(parseDateKey(todayKey)), minuteNow), bedtime)
    // What he is up to follows the day and the part of the day, so it is steady while Home is open.
    // How late things are is part of the key, but only in steps, so he does not change every minute.
    val steadyPicture = remember(mood, livePicture.asked.overdueBy.mapValues { it.value / 60 }, todayKey, moDaySlot(minuteNow.hour), livePicture.feeling) {
        livePicture
    }
    val timeSession = timeSessions.session
    // A session can end from a lifecycle callback long after this composition, so it saves into
    // whatever the records are by then.
    val latestState by rememberUpdatedState(state)

    /**
     * Typed or timed minutes answer the reminder for [viewId] on [dateKey], even when they do not
     * reach the configured weekly goal.
     */
    fun timeMinutesStored(viewId: String, dateKey: String, stored: DayChangeResult.Stored) =
        onDayLogged(LoggedViewRef(LoggedViewKind.Time, viewId), dateKey, stored.before, stored.after)

    fun changeTimeDay(change: TimeDayChange): DayChangeResult = onTimeDayChange(change).also { result ->
        if (result is DayChangeResult.Stored && change is TimeDayChange.Add) timeMinutesStored(change.viewId, change.dateKey, result)
    }
    val saveTimeSession: (TimeSession, Long) -> Int? =
        { session, endMillis ->
            // Under a minute, or on a day that is full, a session has nothing to store.
            if (finishTimeSession(latestState, session, endMillis).savedMinutes == 0) {
                0
            } else {
                when (val result = onTimeSessionSave(session, endMillis)) {
                    is DayChangeResult.Stored -> {
                        timeMinutesStored(session.viewId, session.dateKey, result)
                        finishTimeSession(result.before, session, endMillis).savedMinutes
                    }
                    // Its view was deleted while it waited: there is nothing to credit, and nothing to try again.
                    is DayChangeResult.Refused -> 0
                    DayChangeResult.Failed -> null
                }
            }
        }
    val homeStatuses = mood.homeStatuses(started = moEvaluation.observations.filter { it.firstDay != null }.mapTo(mutableSetOf()) { it.ref })
    val statisticsIndex = remember(state) { TrackerStatisticsIndex(state) }
    val modules = TrackerModules(listOf(
        ChecklistTrackerModule(
            state = state,
            visibility = featureVisibility,
            today = requireNotNull(parseDateKey(todayKey)),
            daysOff = holidaySchedule,
            mood = mood,
            onVisibilityChange = { id, visible -> onFeatureVisibilityChange(featureVisibility.withChecklistVisibility(id, visible, requireNotNull(parseDateKey(todayKey)))) },
            onStateChange = { id, updated -> onStateChange(updated).also { saved -> if (saved) onChecklistSaved(id, state, updated) } },
            onSave = onChecklistSave,
            onCreate = onChecklistCreate,
            onDelete = onChecklistDelete,
            starter = { label -> state.starterChecklist(label, currentHabitDate(), visibility = featureVisibility) },
            progress = { checklist -> state.progressOf(checklist, checklist.recordDayFor(requireNotNull(parseDateKey(todayKey))).toString(), holidaySchedule) },
            recordedDays = { checklist -> state.checklistDays.count { it.checklistId == checklist.id } },
            recordedDates = { checklist -> state.checklistRecordedDates(checklist.id) },
            homeStatuses = homeStatuses,
            statisticsIndex = statisticsIndex,
        ),
        MeasurementTrackerModule(
            state, featureVisibility,
            onVisibilityChange = { ref, visible -> onFeatureVisibilityChange(featureVisibility.withVisibility(ref, visible, requireNotNull(parseDateKey(todayKey)))) },
            actions = LoggedTrackerActions(onMeasurementSave, onMeasurementCreate, onMeasurementDelete),
            newMeasurement = { label -> state.starterMeasurement(label, visibility = featureVisibility) },
            onDayChange = { change -> onMeasurementDayChange(change).also { result ->
                if (result is DayChangeResult.Stored) onDayLogged(LoggedViewRef(LoggedViewKind.Measurement, change.measurementId), change.dateKey, result.before, result.after)
            } },
            recordedDays = { state.recordedDaysOf(it.id) },
            homeStatuses = homeStatuses,
            statisticsIndex = statisticsIndex,
        ),
        QuestionsTrackerModule(
            state, featureVisibility,
            onVisibilityChange = { ref, visible -> onFeatureVisibilityChange(featureVisibility.withVisibility(ref, visible, requireNotNull(parseDateKey(todayKey)))) },
            actions = LoggedTrackerActions(onQuestionsSave, onQuestionsCreate, onQuestionsDelete),
            newQuestions = { label, question -> state.starterQuestions(label, question, requireNotNull(parseDateKey(todayKey)), visibility = featureVisibility) },
            onDayChange = { change -> onQuestionsDayChange(change).also { result ->
                if (result is DayChangeResult.Stored) onDayLogged(LoggedViewRef(LoggedViewKind.Questions, change.viewId), change.dateKey, result.before, result.after)
            } },
            answeredDays = { state.answeredDaysOf(it.id) },
            namedIds = { view -> NamedQuestionIds(state.namedQuestionIds(view.id)) { questionId -> state.namedAnswerIds(view.id, questionId) } },
            homeStatuses = homeStatuses,
            statisticsIndex = statisticsIndex,
        ),
        TimeTrackerModule(
            state, featureVisibility,
            onVisibilityChange = { ref, visible -> onFeatureVisibilityChange(featureVisibility.withVisibility(ref, visible, requireNotNull(parseDateKey(todayKey)))) },
            actions = LoggedTrackerActions(onTimeSave, onTimeCreate, onTimeDelete),
            newTime = { label -> state.starterTime(label, visibility = featureVisibility) },
            onDayChange = ::changeTimeDay,
            loggedDays = { state.loggedDaysOf(it.id) },
            daysOff = holidaySchedule,
            sessions = { timeSessions },
            homeStatuses = homeStatuses,
            statisticsIndex = statisticsIndex,
        ),
    ) + additionalTrackerModules)
    fun recordDateForJudgmentDay(ref: TrackerRef, day: LocalDate): LocalDate? {
        if (ref == SubstancesTrackerRef) return state.substances.recordDayForStreak(day)
        val view = modules.view(ref)
        return if (view != null) view.recordDateForJudgmentDay(day) else day
    }
    val additionalViews = additionalTrackerModules.flatMap { it.views }
    val freeDays = remember(moEvaluation, additionalViews) {
        moFreeDayKeys(moEvaluation.trackerFreeDays(), ::recordDateForJudgmentDay)
    }
    val statisticsContributions = modules.views.filter { it.visible && it.usable }.mapNotNull { view ->
        view.statistics?.let { TrackerStatisticsContribution(view.ref, view.label, it) }
    }
    val settingsPage = selectedSettingsPage?.let(SettingsPage::fromKey)
    fun SettingsPage?.isOpenable(): Boolean = when (this) {
        null -> false
        SettingsPage.Views -> firstStartOpen
        SettingsPage.NewActivity -> state.activity != null
        else -> trackerRef?.let { modules.view(it) != null }
            ?: trackerCreationType?.let { modules.creation(it, trackerCreationVariant) != null } ?: true
    }
    // Every view with statistics to show, in the order the list and the export have them.
    val statisticsViews: List<TrackerRef> = buildList {
        if (shownVisibility.isVisible(DashboardFeature.Activity) && state.activity != null) add(ActivityTrackerRef)
        addAll(modules.views.filter { it.visible && it.usable }.sortedBy { it.homeOrder }.map { it.ref })
        if (shownVisibility.isVisible(DashboardFeature.Substances)) add(SubstancesTrackerRef)
    }
    fun hasStatistics(ref: TrackerRef): Boolean = ref in statisticsViews && (ref == ActivityTrackerRef || ref == SubstancesTrackerRef || modules.view(ref)?.statistics != null)
    /** Whether what the page is about is still there to show: its view is on, and its records exist. */
    fun StatisticsPage?.isOpenable(): Boolean = when (this) {
        null -> false
        is StatisticsPage.View -> hasStatistics(ref)
        is StatisticsPage.Activity, is StatisticsPage.Recording, is StatisticsPage.Workout -> hasStatistics(ActivityTrackerRef) && state.shows(this)
    }
    fun canOpen(target: NavigationTarget): Boolean = target.normalized().let { current ->
        shownVisibility.canOpen(current.screen) && when (current.screen) {
            AppDestination.Tracker -> current.tracker?.let(modules::view)?.let { it.visible && it.usable } == true
            AppDestination.StatisticsPage -> current.statisticsPage.isOpenable()
            AppDestination.SettingsPage -> current.pageKey?.let(SettingsPage::fromKey).isOpenable()
            else -> true
        }
    }
    /**
     * Where the app is, read from what is stored when it is asked for: an effect or the system
     * back handler can run with a callback from an earlier composition, whose place is an old one.
     */
    fun here(): NavigationTarget = NavigationTarget(
        AppDestination.Home,
        // These slots decode a destination saved before tracker routes shared one reference.
        checklistId = selectedChecklistId, loggedViewId = selectedLoggedViewId,
        pageKey = selectedSettingsPage, tracker = selectedTracker(),
        statisticsPage = selectedStatisticsPage?.let(StatisticsPage::fromKey),
    ).atSavedScreen(selectedScreenName)
    val storedTarget = here()
    val selectedScreen = storedTarget.screen.takeIf { canOpen(storedTarget) } ?: AppDestination.Home
    val inSettings = selectedScreen == AppDestination.Settings || selectedScreen == AppDestination.SettingsPage
    // A built-in can have saved its configuration before the final visibility write.
    // Keep its first-start origin across recreation while that write is retried.
    val startedOnFirstLaunch = rememberSaveable(selectedSettingsPage) {
        firstStartOpen && settingsPage != null && settingsPage != SettingsPage.Backups
    }
    var reviewingSetup by rememberSaveable(inSettings) { mutableStateOf(examplePreview != null) }
    // Keep the search while editing a result. A language change replaces the labels it matched.
    var settingsQuery by rememberSaveable(inSettings, currentLocale()) { mutableStateOf<String?>(null) }
    // A direct result can skip its parent. The editor saves its own position after opening.
    var directResultKey by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsStart by remember { mutableStateOf(SettingsStart()) }
    val openTracker = storedTarget.tracker?.let(modules::view)
    val dayTracker = when (selectedScreen) {
        AppDestination.Activity -> ActivityTrackerRef
        AppDestination.Substances -> SubstancesTrackerRef
        AppDestination.Tracker -> openTracker?.ref
        else -> null
    }
    // A pin belongs to this visit. A narrow window hides it until the book opens again.
    var pinHome by rememberSaveable { mutableStateOf(false) }
    val backupOffer = if (selectedScreen == AppDestination.Home || pinHome) rememberHomeBackupPrompt(state, todayKey) else null

    // A settings page or a day screen says whether it holds work that leaving would lose; while it
    // does, any way away from it waits in the guard until the person has answered, and the page asks.
    val guard = rememberSaveable(saver = NavigationGuard.Saver) { NavigationGuard() }

    /** Where the time view [viewId] is looked at. */
    fun timeTarget(viewId: String) = NavigationTarget(AppDestination.Tracker, tracker = TrackerRef(TrackerTypeId("time"), viewId))

    fun go(requested: NavigationTarget) {
        val target = requested.normalized()
        // Only a completed navigation can change where Back from the creation flow leads.
        addingFromHome = when (val page = target.pageKey?.let(SettingsPage::fromKey)) {
            SettingsPage.NewView -> !inSettings || addingFromHome
            else -> addingFromHome && page?.parentPage == SettingsPage.NewView
        }
        holidayFor = target.holidayFor
        if (target.screen == AppDestination.Settings && startedOnFirstLaunch) reviewingSetup = true
        if (target.screen != AppDestination.SettingsPage || target.pageKey != createdPageKey) {
            createdPageKey = null
        }
        // The note about the last session is for the next look at its view, not for later ones.
        if (timeSessions.note?.let { target.isAt(timeTarget(it.viewId)) } != true) timeSessions.dismissNote()
        selectedChecklistId = target.checklistId
        selectedLoggedViewId = target.loggedViewId
        if (selectedSettingsPage != target.pageKey) {
            directResultKey = null
            settingsStart = SettingsStart()
        }
        selectedSettingsPage = target.pageKey
        val screen = if (canOpen(target)) target.screen else AppDestination.Home
        if (screen != AppDestination.Activity) workouts.close()
        // Back from a recording opens Activity on the day it is of, which is not always today.
        val recordedOn = when (val page = target.statisticsPage) {
            is StatisticsPage.Recording -> state.recordedRoute(page.entryId)?.entry?.dateKey
            is StatisticsPage.Workout -> state.sessions.firstOrNull { it.id == page.sessionId }?.dateKey
            else -> null
        }
        val left = here().copy(loggedDateKey = recordedOn)
        val trail = if (screen == target.screen) statisticsTrail.going(left, target) else StatisticsTrail()
        // A page that is no longer on the way starts at its top the next time.
        val kept = trail.places.mapNotNull { it.statisticsKey } + listOfNotNull(target.statisticsKey)
        (statisticsTrail.places.mapNotNull { it.statisticsKey } + listOfNotNull(left.statisticsKey)).filterNot { it in kept }.forEach(statisticsPlaces::removeState)
        statisticsTrail = trail
        selectedStatisticsPage = target.statisticsPage?.key
        selectedTrackerType = target.tracker?.type?.value
        selectedTrackerId = target.tracker?.id
        selectedScreenName = screen.name
        // Pinned Home can ask to leave a draft. Keeping the draft also keeps the backup offer.
        if (screen == AppDestination.SettingsPage && target.pageKey == SettingsPage.Backups.key) {
            backupOffer?.answer()
        }
        if (screen != AppDestination.Activity && screen != AppDestination.Tracker && screen != AppDestination.Substances) {
            pinHome = false
        }
        // What a reminder asked for happens on arrival, where the screen reached consumes it.
        if (target.startSession && screen == AppDestination.Tracker) target.tracker?.let(modules::view)?.startSession?.invoke()
        if (target.activityTarget is ActivityLaunchTarget.Activity && screen == AppDestination.Activity) requestedActivityId = target.activityTarget.activityId
        if (target.substanceDateKey != null && screen == AppDestination.Substances) requestedSubstanceDateKey = target.substanceDateKey
        val opensOnReminderDate = screen == AppDestination.Tracker && target.tracker?.let(modules::view)?.opensOnReminderDate == true
        requestedLoggedDateKey = target.loggedDateKey?.takeIf { opensOnReminderDate }
        requestedActivityDateKey = target.loggedDateKey?.takeIf { screen == AppDestination.Activity }
        // Only the screen it was asked for shows it; any other way there leaves it behind.
        correctionDateKey = target.correctionDateKey?.takeIf { screen == AppDestination.Activity || screen == AppDestination.Tracker }
        requestedChecklistDateKey = null
    }

    fun openTarget(target: NavigationTarget) {
        val normalized = target.normalized()
        val sport = (normalized.activityTarget as? ActivityLaunchTarget.Activity)?.activityId
        val workout = workouts.current
        val replacesWorkout = workout != null && sport != null && sport != workout.activity.id &&
            state.activity?.activity(sport)?.removed == false
        if (!guard.holds(normalized, here(), replacesDraft = replacesWorkout)) go(normalized)
    }

    fun open(screen: AppDestination, checklistId: String? = null, loggedViewId: String? = null, page: SettingsPage? = null) =
        openTarget(NavigationTarget(screen, checklistId = checklistId, loggedViewId = loggedViewId, pageKey = page?.key))

    fun openStatistics(page: StatisticsPage) = openTarget(NavigationTarget(AppDestination.StatisticsPage, statisticsPage = page))

    fun returnFromEdit(): NavigationTarget? =
        if (createdPageKey != null && createdPageKey == selectedSettingsPage) NavigationTarget(AppDestination.Home) else null

    /** The open page closed itself, after saving, creating or deleting, so nothing on it is left to guard. */
    fun closePage() {
        guard.pageClosed()
        go(returnFromEdit() ?: NavigationTarget(AppDestination.Settings))
    }

    // Once nothing guards the page any more, as when it was discarded or disposed, the way waits no longer.
    LaunchedEffect(guard.unsavedWork, guard.pending) {
        guard.released()?.let { go(it) }
    }
    val leaveGuard = LeaveGuard(
        leaveRequested = guard.pending != null,
        onLeaveAnswered = { discard -> guard.answered(discard)?.let { go(it) } },
        onUnsavedWorkChange = { guard.unsavedWork = it },
    )

    fun backTarget(): NavigationTarget {
        if (firstStartOpen || startedOnFirstLaunch) {
            // After a partial save the configured view already exists. Its switch in the overview
            // can finish enabling it, but examples must no longer be able to create over it.
            if (!state.isUntouched(reminderSettings.workout)) return NavigationTarget(AppDestination.Settings)
            val parent = selectedSettingsPage?.let(SettingsPage::fromKey)?.parentPage ?: SettingsPage.Views
            return NavigationTarget(AppDestination.SettingsPage, pageKey = parent.key)
        }
        if (selectedScreenName == AppDestination.StatisticsPage.name) return statisticsTrail.back(::canOpen)
        if (selectedScreenName != AppDestination.SettingsPage.name) return NavigationTarget(AppDestination.Home)
        returnFromEdit()?.let { return it }
        holidayFor?.let { return NavigationTarget(AppDestination.Tracker, tracker = it) }
        if (directResultKey != null && selectedSettingsPage == directResultKey) return NavigationTarget(AppDestination.Settings)
        if (addingFromHome && selectedSettingsPage == SettingsPage.NewView.key) return NavigationTarget(AppDestination.Home)
        val parent = selectedSettingsPage?.let(SettingsPage::fromKey)?.parentPage
        return parent?.let { NavigationTarget(AppDestination.SettingsPage, pageKey = it.key) } ?: NavigationTarget(AppDestination.Settings)
    }

    /** The whole history as Markdown, offered to the share sheet for an agent to reason with. */
    fun exportStatistics(context: android.content.Context): Boolean {
        val today = LocalDate.parse(todayKey)
        val resources = context.withAppLanguage().resources
        val markdown = statisticsExport(
            StatisticsExportInput(
                state = state,
                today = today,
                exportedAt = LocalDateTime.now(),
                daysOff = holidaySchedule,
                reminders = reminderSettings,
                observations = moEvaluation.observations,
                history = mood.streak.history,
                currentStreak = mood.streak.days,
                views = statisticsViews,
            ),
            text = { it.resolve(resources) },
            locale = resources.configuration.locales[0],
        )
        return context.shareStatisticsExport(markdown, today)
    }

    /** The streak as a picture, with Mo as [look] shows him, offered to the share sheet. */
    fun shareStreak(context: android.content.Context, look: MoLook) {
        context.shareStreakImage(renderStreakShareImage(context, look, mood.streak.days), mood.streak.days)
    }

    /**
     * The views whose miss on [loss]'s day broke the streak, in judging order, each opened on the
     * day its record is about. A covered view did not break it, and a view hidden today is not offered.
     */
    fun lossBackfills(loss: MoStreakLoss, locale: java.util.Locale): List<MoBackfill> {
        // The walk's own account of the day: only views that took part in it, in the order it judged them.
        return mood.streak.history.firstOrNull { it.date == loss.lostOn }?.missedTrackers.orEmpty()
            .mapNotNull { ref ->
                val day = recordDateForJudgmentDay(ref, loss.lostOn) ?: return@mapNotNull null
                val dateText = formatDate(day, DateStyle.WeekdayDayMonth, locale)
                when (ref) {
                    ActivityTrackerRef -> state.activity?.takeIf { shownVisibility.isVisible(DashboardFeature.Activity) }?.let { activity ->
                        MoBackfill(activity.label, dateText) {
                            openTarget(NavigationTarget(AppDestination.Activity, correctionDateKey = day.toString()))
                        }
                    }
                    SubstancesTrackerRef -> if (shownVisibility.isVisible(DashboardFeature.Substances)) {
                        MoBackfill(state.substances.viewLabel().resolve(appContext.withAppLanguage().resources), dateText) {
                            openTarget(NavigationTarget(AppDestination.Substances, substanceDateKey = day.toString()))
                        }
                    } else null
                    else -> modules.view(ref)?.takeIf { it.visible && it.usable }?.let { view ->
                        MoBackfill(view.label, dateText) {
                            openTarget(NavigationTarget(AppDestination.Tracker, tracker = ref, loggedDateKey = day.toString(), correctionDateKey = day.toString().takeUnless { view.opensOnReminderDate }))
                        }
                    }
                }
            }
    }
    fun goBack() {
        if (examplePreview != null && selectedScreen == AppDestination.Settings) {
            examplePreview.onBack()
            return
        }
        openTarget(backTarget())
    }

    /** The stored choices as they hold today: a day's choices end with their day, a week's with its week. */
    fun choicesToday(): PassChoices = requireNotNull(parseDateKey(todayKey)).let { day -> passChoices?.carriedTo(day) ?: PassChoices(day) }

    /**
     * Leaves a task as it is for today, or takes that back: the close deals it its rest day or
     * spends its tokens, and a week's amount before its Sunday is only quieted for the day. Said
     * of a whole checklist, it replaces what was said of its checkpoints. A week's choice an
     * earlier version stored is taken back with it.
     */
    fun setAside(ref: TrackerRef, setAside: Boolean) {
        val stored = choicesToday()
        onPassChoicesChange(
            stored.copy(
                trackers = if (setAside) stored.trackers + ref else stored.trackers - ref,
                checkpoints = stored.checkpoints - ref,
                weeks = stored.weeks - ref,
            ),
        )
    }

    /**
     * Sets a token aside for one checkpoint of a checklist today, or takes it back, starting from
     * the checkpoints that hold one now: a choice of the whole checklist becomes its checkpoints'.
     */
    fun setCheckpointAside(ref: TrackerRef, checkpointId: String, setAside: Boolean) {
        val stored = choicesToday()
        val holding = mood.checkpointsSetAside[ref].orEmpty().let { if (setAside) it + checkpointId else it - checkpointId }
        onPassChoicesChange(
            stored.copy(
                trackers = stored.trackers - ref,
                checkpoints = if (holding.isEmpty()) stored.checkpoints - ref else stored.checkpoints + (ref to holding),
            ),
        )
    }

    /** The tokens [ref]'s screen shows on its checkpoints, or null where its header carries them or it has none. */
    fun checkpointTokens(ref: TrackerRef): CheckpointTokens? = if (!mood.tokensOnCheckpoints(ref)) null else CheckpointTokens(
        left = mood.tokensLeft(ref),
        offered = mood.checkpointsToSetAside(ref),
        setAside = mood.checkpointsSetAside[ref].orEmpty(),
    ) { checkpointId, chosen -> setCheckpointAside(ref, checkpointId, chosen) }

    fun reservationCommand(ref: TrackerRef): ((Boolean) -> Unit)? {
        // An extension module owns its choices and write command, including opting out entirely.
        additionalTrackerModules.firstOrNull { it.typeId == ref.type }?.let { module ->
            return module.views.firstOrNull { it.ref == ref }?.onSetAside
        }
        // Every view with a bank on show supports reservations, even outside Mo's tasks, and
        // quieting a day that costs nothing needs no bank.
        return if (ref in mood.streak.standings || mood.canQuiet(ref)) ({ chosen -> setAside(ref, chosen) }) else null
    }

    LaunchedEffect(requestedNavigation, shownVisibility) {
        requestedNavigation?.let {
            // Whatever the request asks for on arrival travels with the way, which may wait for a
            // page's answer and be forgotten with it.
            openTarget(
                NavigationTarget(
                    it.destination,
                    checklistId = it.checklistId,
                    startSession = it.startSession,
                    activityTarget = it.activityTarget,
                    checklistDateKey = it.checklistDateKey,
                    substanceDateKey = it.substanceDateKey,
                    loggedViewId = it.loggedViewId,
                    loggedDateKey = it.loggedDateKey,
                    tracker = it.tracker,
                ),
            )
            onDestinationConsumed()
        }
    }

    // Reads the stored name when it runs, not the screen this composition resolved: on a cold
    // start a reminder's destination is stored before this effect's first run, and a comparison
    // against the composed screen would send that launch straight back to Home.
    LaunchedEffect(shownVisibility, selectedScreenName, selectedSettingsPage, modules.views.map { it.ref to it.visible }, canOpen(storedTarget)) {
        if (!canOpen(here())) go(backTarget())
    }

    // A session always belongs to its view's screen, including one resumed after the process
    // died, so it is where he lands when it ends.
    LaunchedEffect(timeSession?.viewId) {
        timeSession?.let { openTarget(timeTarget(it.viewId)) }
    }

    // The time view a session or the question before it is of, while it is shown.
    fun timeView(viewId: String): TimeConfiguration? = state.time.firstOrNull { it.id == viewId && modules.view(TrackerRef(TrackerTypeId("time"), it.id))?.visible == true }
    val sessionView = timeSession?.let { timeView(it.viewId) }
    // A session runs on its view's screen. One whose view was hidden meanwhile ends here and keeps
    // what it timed; one whose view was deleted ends with nothing to credit. Either way the one
    // session of the app is free again, and a view's Start is never dead for a session nothing shows.
    LaunchedEffect(timeSession, sessionView == null) {
        if (timeSession != null && sessionView == null) timeSessions.end(leftApp = false, save = saveTimeSession)
    }

    val firstPicker = firstStartOpen && selectedScreen == AppDestination.SettingsPage && settingsPage == SettingsPage.Views
    // A reference to the local function compares equal across compositions and can keep
    // the tracker list from before Create. Back needs to see even a partially saved tracker.
    BackHandler(enabled = selectedScreen != AppDestination.Home && sessionView == null && !firstPicker) { goBack() }

    // The first start is Settings' pages; a way out of them, such as a notification's, answers it.
    LaunchedEffect(selectedScreen, firstStartOpen) {
        if (firstStartOpen && selectedScreen != AppDestination.SettingsPage) onFirstStartAnswered()
    }

    val setup = firstStartOpen || startedOnFirstLaunch || reviewingSetup
    val settingsLayout = inSettings && !setup && sessionView == null

    @Composable
    fun AppContent(innerPadding: PaddingValues) {
        val split = LocalPaneSplit.current
        val pinnedPane = split?.takeIf { it.sideBySide && pinHome && dayTracker != null }
        val sidebar = settingsLayout && split != null
        CompositionLocalProvider(
            LocalDayCovers provides remember(mood.streak, freeDays, additionalViews, state.substances, todayKey, mood.chosenTrackersToday) {
                moDayCovers(mood.streak, freeDays, ::recordDateForJudgmentDay, parseDateKey(todayKey), mood.saidTodayCovers())
            },
            LocalRecordsExist provides state.hasRecords,
            LocalExampleDraft provides (examplePreview != null),
            LocalDaysOff provides remember(holidaySchedule) { { key -> parseDateKey(key)?.let(holidaySchedule::dayOff) } },
            // Each task of Mo's wears its view's stored look, wherever Mo or a calendar shows it.
            LocalTrackerIdentity provides { ref -> modules.view(ref)?.identity() ?: when (ref) {
                ActivityTrackerRef -> state.activity?.presentation() ?: AppDestination.Activity.viewIdentity()
                SubstancesTrackerRef -> state.substances.viewIdentity()
                else -> missingTrackerIdentity()
            } },
        ) {
            @Composable
            fun Dashboard(pinned: TrackerRef? = null) {
                val context = LocalContext.current
                val createdPage = createdPageKey?.let(SettingsPage::fromKey)
                HomeScreen(
                    pinnedTracker = pinned,
                    onToggleHomePin = if (split?.sideBySide == true) ({ pinHome = pinned == null }) else null,
                    createdTracker = createdPage?.homeTracker,
                    onEditCreated = { createdPage?.let { open(AppDestination.SettingsPage, page = it) } },
                    backupPrompt = {
                        if (backupOffer != null) BackupPromptActions(backupOffer.last, onDismiss = backupOffer.answer) {
                            open(AppDestination.SettingsPage, page = SettingsPage.Backups)
                        }
                    },
                    onTrackNew = { open(AppDestination.SettingsPage, page = SettingsPage.NewView) },
                    mood = mood,
                    moOverdue = steadyPicture.asked.overdueBy.keys,
                    moScene = steadyPicture.scene,
                    moEvent = moEvent.takeIf { pinned == null },
                    onMoEventDone = {
                        moEvent?.let { shown ->
                            val key = shown.momentKey
                            // Every ordinary event waiting now counts as handed over, so news
                            // that a milestone played in front of must not replay after a restart.
                            if (key == null && moEvents.any { it.isNews }) moNewsSeen.markSeen(todayKey)
                            if (key != null) moMomentsSeen.markSeen(key)
                            moLedger = moLedger.handedOver(shown, moEvents)
                        }
                    },
                    onOpenStreak = { open(AppDestination.Streak) },
                    celebrateMo = newlyLogged,
                    moSaveTurn = steadyPicture.saveTurn,
                    onMoCelebrated = {
                        observedCompletions = observedCompletions.copy(pending = emptyList())
                    },
                    featureVisibility = shownVisibility,
                    onLogActivity = { open(AppDestination.Activity) },
                    activity = state.activity,
                    substances = state.substances,
                    trackers = modules.views,
                    onOpenTracker = { ref -> openTarget(NavigationTarget(AppDestination.Tracker, tracker = ref)) },
                    activityStatus = homeStatuses[ActivityTrackerRef] ?: TrackerHomeStatus.None,
                    substanceStatus = substancesHomeStatus(
                        homeStatuses[SubstancesTrackerRef],
                        checkInAnswered = state.isSubstancesLoggedFor(substanceAskedDay(LocalDate.parse(todayKey)).toString()),
                    ),
                    onOpenSubstances = { open(AppDestination.Substances) },
                    pictures = remember(state, todayKey, holidaySchedule) {
                        homeDayPictures(state, LocalDate.parse(todayKey), holidaySchedule)
                    },
                    dueMinutes = { ref -> mood.trackerDueMinutes(ref, reminderSettings) },
                    nowMinute = habitDayMinuteOf(minuteNow),
                    onOpenStatistics = { open(AppDestination.Statistics) },
                    onOpenSettings = { open(AppDestination.Settings) },
                    onShareStreak = { look -> shareStreak(context, look) },
                    onTalkToAgent = { exportStatistics(context) },
                    lossBackfills = (moEvent as? MoEvent.StreakLost)?.let { lossBackfills(it.loss, currentLocale()) }.orEmpty(),
                )
            }

            SupportingPane(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                show = pinnedPane != null,
                leading = { Dashboard(dayTracker) },
            ) {
                val statisticsPage = storedTarget.statisticsPage.takeIf { selectedScreen == AppDestination.StatisticsPage }
                val destination = DestinationContent(
                    selectedScreen,
                    setupOverview = selectedScreen == AppDestination.Settings && reviewingSetup,
                    statisticsPage = statisticsPage,
                    depth = statisticsTrail.places.size,
                    cameFrom = if (statisticsPage != null) statisticsTrail.back(::canOpen).statisticsPage else null,
                )
                val query = settingsQuery.takeIf { selectedScreen == AppDestination.Settings }
                val shownPage = settingsPage.takeIf { selectedScreen == AppDestination.SettingsPage }
                val trackerCreation = shownPage?.trackerCreationType?.let { modules.creation(it, shownPage.trackerCreationVariant) }
                val editingExample = examplePreview != null && shownPage?.homeTracker != null
                val draftHeader = editingExample || when (shownPage) {
                    SettingsPage.NewActivity, SettingsPage.NewSubstances -> true
                    else -> trackerCreation != null && trackerCreation.pageTitle == null
                }
                // Keep one editing session when the header moves into or out of the sidebar.
                val search = remember {
                    movableContentOf { text: String, inSidebar: Boolean, onChange: (String?) -> Unit ->
                        NavigationRow(onBack = { onChange(null) }) {
                            SettingsSearchField(text, onChange = onChange, inSidebar = inSidebar)
                        }
                    }
                }
                @Composable
                fun Navigation() {
                    if (query != null) {
                        BackHandler { settingsQuery = null }
                        search(query, sidebar) { settingsQuery = it }
                    } else if (sidebar && draftHeader) {
                        // The draft has its own Back button. Keep the list at the same height.
                        TopNavigation(
                            compact = true,
                            screenLabel = stringResource(AppDestination.Settings.label),
                            identity = AppDestination.Settings.viewIdentity(),
                            trailing = null,
                            onBack = null,
                        )
                    } else if (selectedScreen != AppDestination.Home && !firstPicker && !draftHeader &&
                        !destination.setupOverview
                    ) {
                        val shownTracker = when (selectedScreen) {
                            AppDestination.Tracker -> openTracker
                            AppDestination.SettingsPage -> settingsPage?.trackerRef?.let(modules::view)
                            AppDestination.StatisticsPage -> (statisticsPage as? StatisticsPage.View)?.ref?.let(modules::view)
                            else -> null
                        }
                        // A page about one activity is called and looks as that activity does.
                        val pageActivity = statisticsPage?.let { state.headingOf(it) }
                        val standingRef = dayTracker
                        // A checklist with several checkpoints shows its tokens on them, not here.
                        val bank = standingRef?.takeUnless(mood::tokensOnCheckpoints)?.let { mood.streak.standings[it] }
                        val restDays = mood.restDaysLeft(ActivityTrackerRef).takeIf { standingRef == ActivityTrackerRef && mood.plannedRestDays() > 0 }
                        // Mo asks only for the views he has begun to watch, so only those have anything to quiet.
                        val holidayAsk = shownTracker?.takeIf { it.ref == standingRef && it.ref in mood.watchedTrackersToday }
                            ?.holidayAsk(moEvaluation.today, holidaySchedule)
                        val pageFeature = when (val page = shownPage) {
                            is SettingsPage.Feature -> page.feature
                            SettingsPage.Substances -> DashboardFeature.Substances
                            else -> null
                        }
                        val statisticsOf = (statisticsPage as? StatisticsPage.View)?.ref
                        val shownActivity = state.activity.takeIf { selectedScreen == AppDestination.Activity || pageFeature == DashboardFeature.Activity || statisticsOf == ActivityTrackerRef }
                        val shownSubstances = state.substances.takeIf { selectedScreen == AppDestination.Substances || pageFeature == DashboardFeature.Substances || statisticsOf == SubstancesTrackerRef }
                        val pageTitle = when (shownPage) {
                            SettingsPage.Backups -> R.string.settings_backups_title
                            SettingsPage.Holidays -> R.string.settings_holidays_title
                            SettingsPage.SickDays -> R.string.settings_sick_title
                            SettingsPage.Sleep -> R.string.settings_sleep_title
                            SettingsPage.Reminders -> R.string.settings_reminders_title
                            SettingsPage.NewView -> when {
                                firstStartOpen -> R.string.settings_scratch
                                reviewingSetup -> R.string.setup_more
                                sidebar -> AppDestination.Settings.label
                                else -> R.string.settings_new
                            }
                            SettingsPage.About -> R.string.about_title
                            SettingsPage.Privacy -> R.string.about_privacy_title
                            SettingsPage.LegalNotice -> R.string.about_legal_notice_title
                            is SettingsPage.License -> R.string.about_license_title
                            else -> null
                        }
                        // The arrow is the system's back, so a page that guards unsaved work meets
                        // both the same way; without a dispatcher, as in a preview, it goes back itself.
                        val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                        // A workout has the screen to itself, header included: it is called what is being done.
                        val workout = workouts.heading.takeIf { selectedScreen == AppDestination.Activity }
                        val narrowPane = pinnedPane != null && pinnedPane.trailingSize < 360.dp
                        TopNavigation(
                            compact = sidebar || narrowPane,
                            screenLabel = workout?.title ?: pageActivity?.first ?: shownTracker?.label ?: trackerCreation?.pageTitle?.resolve() ?: shownActivity?.label ?: shownSubstances?.viewLabel()?.resolve() ?: (pageFeature?.titleRes ?: pageTitle ?: selectedScreen.label).let { stringResource(it) },
                            identity = pageActivity?.second
                                ?: shownTracker?.identity()
                                ?: trackerCreation?.icon?.let { selectedScreen.viewIdentity().copy(icon = it) }
                                ?: shownActivity?.presentation()?.let { if (workout != null) it.copy(icon = workout.icon) else it }
                                ?: shownSubstances?.viewIdentity()
                                ?: pageFeature?.destination?.viewIdentity()
                                ?: selectedScreen.viewIdentity(),
                            trailing = if (selectedScreen == AppDestination.Settings) ({
                                IconButton(onClick = { settingsQuery = "" }, modifier = Modifier.testTag("settings_search")) {
                                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.settings_search))
                                }
                            }) else standingRef?.takeIf { workout == null }?.takeIf { bank != null || restDays != null || holidayAsk != null || mood.canQuiet(it) }?.let { ref ->
                                {
                                    val command = reservationCommand(ref)
                                    MoTaskStanding(
                                        ref = ref,
                                        label = shownTracker?.label?.let(UiText::Verbatim)
                                            ?: shownActivity?.label?.let(UiText::Verbatim)
                                            ?: shownSubstances?.viewLabel()
                                            ?: mood.label(ref),
                                        tokens = bank?.let { mood.tokensLeft(ref) },
                                        restDays = restDays,
                                        reserved = ref in mood.chosenTrackersToday,
                                        onReserve = command?.takeIf { mood.canSetAside(ref) },
                                        thisWeek = ref in mood.weekJudgedTrackers,
                                        resting = ref in mood.restChosenTrackers,
                                        onRest = command?.takeIf { mood.canChooseRest(ref) },
                                        quiet = holidayAsk?.quiet ?: (ref in mood.quietTrackersToday),
                                        onQuiet = holidayAsk?.let { ask -> { chosen -> if (ask.makeOptional()) setAside(ref, chosen) } }
                                            ?: command?.takeIf { mood.canQuiet(ref) },
                                    )
                                }
                            },
                            onBack = { backDispatcher?.onBackPressed() ?: goBack() },
                        )
                    }
                }
                if (!sidebar) Navigation()

                val notice = if (pinnedPane == null) Modifier.padding(LocalNoticePadding.current) else Modifier
                // A recording under way is said on every screen but its own page, so one left
                // running is not forgotten; the banner opens that page.
                if (!LocalInspectionMode.current) {
                    val context = LocalContext.current
                    val recording by remember(context) { RouteRecorder.of(context) }.recording.collectAsState()
                    recording?.takeUnless { selectedScreen == AppDestination.Activity && recordingPage.open }?.let { under ->
                        RecordingBanner(
                            modifier = notice,
                            recording = under,
                            activityLabel = state.activity?.activity(under.activityId)?.label.orEmpty(),
                            colors = (state.activity?.presentation() ?: AppDestination.Activity.viewIdentity()).colors,
                            onOpen = {
                                recordingPage.open = true
                                open(AppDestination.Activity)
                            },
                        )
                    }
                }

                val asking = asksForNotifications && selectedScreen == AppDestination.Home
                if (!LocalInspectionMode.current && !firstStartOpen && !asking && examplePreview == null) {
                    val context = LocalContext.current
                    val backupManager = remember(context) { DurableBackupManager.get(context) }
                    val backupStatus by backupManager.status.collectAsState()
                    Box(notice) {
                        BackupWarning(backupStatus) { open(AppDestination.SettingsPage, page = SettingsPage.Backups) }
                    }
                }

                // A day to fill in that the screen cannot open on itself is named above it.
                correctionDateKey?.takeIf { selectedScreen == AppDestination.Activity || selectedScreen == AppDestination.Tracker }?.let { key ->
                    Text(
                        text = stringResource(R.string.mo_lost_backfill_hint, formatDate(LocalDate.parse(key), DateStyle.WeekdayDayMonth, currentLocale())),
                        modifier = notice.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("correction_hint"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                AnimatedContent(
                    targetState = destination,
                    // Compose restores child drafts by this key. An enum nested in a data class
                    // hashes by process identity, whereas a direct enum key uses its stable ordinal.
                    contentKey = { if (it.setupOverview) "setup_overview" else it.statisticsPage?.key ?: it.screen },
                    transitionSpec = { destinationTransform(motionEnabled) },
                    label = "destination",
                ) { (screen, setupOverview, shownStatistics, _, cameFrom) ->
                    when (screen) {
                        AppDestination.Home ->
                            if (asksForNotifications) NotificationAsk(onAnswered = onNotificationsAnswered)
                            else Dashboard()

                        AppDestination.Activity -> ActivityLogScreen(
                            state = state,
                            leave = leaveGuard,
                            onStateChange = { updated ->
                                val today = currentDateKey()
                                onStateChange(updated).also { stored ->
                                    // Its reminder is answered by anything logged on the day it asked about, as it was stored.
                                    if (stored && activityWasLoggedForDate(state, updated, today)) onReminderCompletion(ReminderCompletionNotification.Activity)
                                }
                            },
                            todayKey = todayKey,
                            week = mood.trackerWeekProgress[ActivityTrackerRef],
                            requestedActivityId = requestedActivityId,
                            onActivityRequestConsumed = { requestedActivityId = null },
                            initialDateKey = requestedActivityDateKey,
                            onInitialDateConsumed = { requestedActivityDateKey = null },
                            onOpenRoute = { entryId, justFinished -> openStatistics(StatisticsPage.Recording(entryId, justFinished)) },
                            recordingPage = recordingPage,
                            workouts = workouts,
                            onOpenWorkout = { sessionId, justFinished -> openStatistics(StatisticsPage.Workout(sessionId, justFinished)) },
                        )

                        AppDestination.Tracker -> openTracker?.let { view ->
                            key(view.ref) {
                                ViewTheme(view.identity().colors) {
                                    view.Screen(TrackerScreenHost(
                                        todayKey = todayKey,
                                        initialDateKey = requestedLoggedDateKey ?: requestedChecklistDateKey,
                                        checkpointTokens = checkpointTokens(view.ref),
                                        leave = leaveGuard,
                                        onPlanHoliday = if (examplePreview != null) null else ({
                                            openTarget(NavigationTarget(AppDestination.SettingsPage, pageKey = SettingsPage.Holidays.key, holidayFor = view.ref))
                                        }),
                                        onInitialDateConsumed = {
                                            requestedLoggedDateKey = null
                                            requestedChecklistDateKey = null
                                        },
                                    ))
                                }
                            }
                        }
                        // Compatibility entry points normalize before they reach rendering.
                        AppDestination.Checklist, AppDestination.Measurement, AppDestination.Questions, AppDestination.Time -> Unit

                        AppDestination.Substances -> SubstanceScreen(
                            state = state,
                            leave = leaveGuard,
                            onStateChange = { updated ->
                                val asked = substanceAskedDay(LocalDate.parse(currentDateKey())).toString()
                                onStateChange(updated).also { saved ->
                                    // The check-in asks only whether its day is logged, so any record of that day answers it.
                                    if (saved && substancesWereLoggedForDate(state, updated, asked)) {
                                        onReminderCompletion(ReminderCompletionNotification.Substances)
                                    }
                                }
                            },
                            todayKey = todayKey,
                            onOpenSettings = { open(AppDestination.SettingsPage, page = SettingsPage.Substances) },
                            initialDateKey = requestedSubstanceDateKey,
                            onInitialDateConsumed = { requestedSubstanceDateKey = null },
                        )

                        AppDestination.Streak -> {
                            fun reservation(ref: TrackerRef) = mood.bankReservation(ref, reservationCommand(ref))
                            val banks = modules.views.filter { it.visible && it.usable }.sortedBy { it.bankOrder }.map { view ->
                                view.bankOrder to TrackerBankPresentation(view.ref, view.label, view.bankTagName, view.tokenProgressInMinutes, reservation(view.ref))
                            } + listOf(
                                0 to TrackerBankPresentation(ActivityTrackerRef, state.activity?.label ?: stringResource(R.string.feature_activity), "streak_token_activity", reservation = reservation(ActivityTrackerRef), restDays = mood.restDaysLeft(ActivityTrackerRef).takeIf { mood.plannedRestDays() > 0 }),
                                200 to TrackerBankPresentation(SubstancesTrackerRef, state.substances.viewLabel().resolve(), "streak_substances", reservation = reservation(SubstancesTrackerRef)),
                            )
                            val context = LocalContext.current
                            MoStreakScreen(
                                mood = mood,
                                banks = banks.sortedBy { it.first }.map { it.second },
                                onShare = { shareStreak(context, MoLook.of(mood)) },
                            )
                        }

                        AppDestination.Statistics -> statisticsPlaces.SaveableStateProvider(StatisticsListKey) {
                            val context = LocalContext.current
                            StatisticsScreen(
                                state = state,
                                todayKey = todayKey,
                                featureVisibility = shownVisibility,
                                views = statisticsViews,
                                streak = mood.streak,
                                statisticsContributions = statisticsContributions,
                                observations = moEvaluation.observations,
                                daysOff = holidaySchedule,
                                onOpen = ::openStatistics,
                                onExport = { exportStatistics(context) },
                            )
                        }

                        AppDestination.StatisticsPage -> if (shownStatistics != null) statisticsPlaces.SaveableStateProvider(shownStatistics.key) {
                            StatisticsPageScreen(
                                page = shownStatistics,
                                state = state,
                                todayKey = todayKey,
                                range = statisticsRange ?: remember(todayKey) { defaultStatisticsRange(state, LocalDate.parse(todayKey)) },
                                onRangeChange = { statisticsRange = it },
                                contribution = (shownStatistics as? StatisticsPage.View)?.let { view -> statisticsContributions.firstOrNull { it.ref == view.ref } },
                                observations = moEvaluation.observations,
                                daysOff = holidaySchedule,
                                onOpen = ::openStatistics,
                                cameFrom = cameFrom,
                                onStateChange = onStateChange,
                                onLeave = ::goBack,
                            )
                        }

                        // A checklist's settings are a page of Settings, which owns the reminder
                        // permissions and time picker they share.
                        //
                        // A page that was closed is still drawn until its motion ends, with no page
                        // chosen any more. It shows nothing then, not the list: the screen coming
                        // in is that list, and building it twice made every return slower.
                        AppDestination.Settings, AppDestination.SettingsPage -> if (screen == AppDestination.Settings || settingsPage != null) {
                            SettingsScreen(
                                trackerModules = modules,
                                setup = setup,
                                sidebarHeader = if (sidebar) ({ Navigation() }) else null,
                                todayKey = todayKey,
                                holidaySchedule = holidaySchedule,
                                onHolidayScheduleChange = onHolidayScheduleChange,
                                holidayStartsToday = holidayFor != null,
                                settings = reminderSettings,
                                onSettingsChange = onReminderSettingsChange,
                                featureVisibility = featureVisibility,
                                onFeatureVisibilityChange = onFeatureVisibilityChange,
                                visibilityInUse = shownVisibility,
                                activityConfiguration = state.activity,
                                // The test is sent for the day of the clock it is tapped on, the day the real one lands on.
                                activityReminder = { activityReminderSubject(state, LocalDate.now(ZoneId.systemDefault()).dayOfWeek) },
                                activityNamedIds = remember(state.activity, state.activityEntries, state.sessions) { state.namedActivityIds },
                                onActivitySave = onActivitySave,
                                rewardsDay = parseDateKey(todayKey),
                                page = settingsPage.takeIf { screen == AppDestination.SettingsPage },
                                searchQuery = settingsQuery.takeIf { screen == AppDestination.Settings && !setupOverview },
                                onOpenPage = { open(AppDestination.SettingsPage, page = it) },
                                start = settingsStart,
                                onOpenResult = { target, position ->
                                    open(AppDestination.SettingsPage, page = target)
                                    directResultKey = target.key
                                    settingsStart = position
                                },
                                onClosePage = { closePage() },
                                onFinishSetup = if (setupOverview) ({
                                    open(AppDestination.Home)
                                }) else null,
                                onCreated = created@{ ref ->
                                    guard.pageClosed()
                                    if (startedOnFirstLaunch || reviewingSetup) {
                                        go(NavigationTarget(AppDestination.Settings))
                                        return@created
                                    }
                                    val editor = when (ref) {
                                        ActivityTrackerRef -> SettingsPage.Feature(DashboardFeature.Activity)
                                        SubstancesTrackerRef -> SettingsPage.Substances
                                        else -> SettingsPage.Tracker(ref)
                                    }
                                    go(NavigationTarget(AppDestination.Home))
                                    createdPageKey = editor.key
                                },
                                onChooseExample = onChooseExample,
                                examplePreview = examplePreview,
                                substanceSettings = state.substances,
                                recordedSubstances = remember(state.substanceLogs) {
                                    state.substanceLogs.mapTo(HashSet()) { it.substanceId }
                                },
                                onSubstancesSave = onSubstancesSave,
                                leaveRequested = guard.pending != null,
                                onLeaveAnswered = { discard -> guard.answered(discard)?.let { go(it) } },
                                onUnsavedWorkChange = { guard.unsavedWork = it },
                                // The Reminders page previews what today's reminder asks about: today's record, or yesterday's.
                                bedtime = bedtime,
                                mood = mood,
                            )
                        }
                    }
                }
            }
        }
    }

    MomentumWindow(windowFold, settings = settingsLayout) {
        if (!LocalInspectionMode.current) TimeFocusQuestion(timeSessions) { viewId -> timeView(viewId)?.sessionAppearance() }

        if (timeSession != null && sessionView != null) {
            TimeSessionHost(
                sessions = timeSessions,
                session = timeSession,
                appearance = sessionView.sessionAppearance(),
                onSave = saveTimeSession,
            )
            return@MomentumWindow
        }

        Scaffold(
            containerColor = MomentumTransparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = {
                val book = LocalPaneSplit.current?.takeIf { it.atFold && it.sideBySide }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    SnackbarHost(snackbarHostState, modifier = if (book == null) Modifier.padding(LocalNoticePadding.current) else lastPane(book))
                }
            },
            content = { AppContent(it) },
        )
    }
}

/** What a host without a store or alarms makes of a write, a preview, the gallery or a test: stored or not. */
private fun viewWrite(stored: Boolean): ViewWrite = if (stored) ViewWrite.Stored else ViewWrite.NotStored

/**
 * What fills the window. The setup list and full Settings can both be on screen if Settings opens
 * while the list is leaving, and so can two pages of Statistics, whose [depth] says which of the
 * two is the way back.
 */
private data class DestinationContent(
    val screen: AppDestination,
    val setupOverview: Boolean,
    val statisticsPage: StatisticsPage?,
    val depth: Int,
    /** The page of Statistics Back leads to, kept while this one leaves. */
    val cameFrom: StatisticsPage?,
)

/** Under which a place of Statistics keeps its scroll, or null for a place that is not one. */
private val NavigationTarget.statisticsKey: String?
    get() = when (screen) {
        AppDestination.Statistics -> StatisticsListKey
        AppDestination.StatisticsPage -> statisticsPage?.key
        else -> null
    }

private const val StatisticsListKey = "statistics"

/**
 * Opening a view pushes it in from just behind the launchpad; going back pulls it away again. The
 * new screen is composed at once, so the motion only covers the work, never waits for it. The size
 * snaps because the transform must never re-lay out the screen under a finger.
 */
private fun AnimatedContentTransitionScope<DestinationContent>.destinationTransform(
    motionEnabled: Boolean,
): ContentTransform {
    val keepSize = SizeTransform(clip = false) { _, _ -> snap() }
    if (!motionEnabled) {
        return (EnterTransition.None togetherWith ExitTransition.None) using keepSize
    }
    val opening = targetState.screen != AppDestination.Home && targetState.depth >= initialState.depth
    val entering = if (opening) EnteringScale else LeavingScale
    val leaving = if (opening) LeavingScale else EnteringScale
    val enter = fadeIn(tween(NavigationDurationMillis)) +
        scaleIn(tween(NavigationDurationMillis), initialScale = entering)
    val exit = fadeOut(tween(NavigationFadeOutMillis)) +
        scaleOut(tween(NavigationDurationMillis), targetScale = leaving)
    return (enter togetherWith exit) using keepSize
}

private const val NavigationDurationMillis = 200
private const val NavigationFadeOutMillis = 110
private const val EnteringScale = 0.92f
private const val LeavingScale = 1.06f

private fun FeatureVisibilitySettings.canOpen(destination: AppDestination): Boolean =
    destination.dashboardFeature?.let(::isVisible) ?: true

@Composable
private fun TopNavigation(
    compact: Boolean,
    screenLabel: String,
    identity: ViewIdentity,
    trailing: (@Composable () -> Unit)?,
    onBack: (() -> Unit)?,
) {
    val actions: (@Composable () -> Unit)? = trailing?.let { { ViewTheme(identity.colors, it) } }
    NavigationRow(onBack, trailing = actions, compact = compact) {
        // In a narrow pane the title needs the space between Back and the actions.
        if (!compact || trailing == null) Icon(
            imageVector = identity.icon,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = identity.colors.accent,
        )
        // Beside the standing badges a long name or a large font shrinks the name before it is cut.
        val labelStyle = MaterialTheme.typography.titleLarge
        Text(
            text = screenLabel,
            modifier = Modifier.weight(1f),
            style = labelStyle,
            color = identity.colors.label,
            autoSize = TextAutoSize.StepBased(
                minFontSize = if (compact) 14.sp else 16.sp,
                maxFontSize = labelStyle.fontSize,
                stepSize = 0.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TrackerPreview() {
    WorkoutTrackerTheme {
        MomentumApp(
            state = AppState(
                sessions = listOf(
                    WorkoutSession(
                        id = "preview",
                        activityId = GymActivityId,
                        day = SeededGymDayIds[0],
                        dateKey = currentDateKey(),
                        timestampMillis = nowMillis(),
                        exerciseLogs = SeededGym.day(SeededGymDayIds[0])!!.exercises.map { exercise ->
                            ExerciseLog(
                                exerciseId = exercise.id,
                                exerciseName = exercise.label,
                                sets = listOf(exercise.start),
                            )
                        },
                    ),
                ),
            ),
            onStateChange = { true },
            onActivitySave = { ViewWrite.NotStored },
        )
    }
}


private const val MillisPerMinute = 60_000L
