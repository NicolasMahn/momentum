package de.nicolasmahn.momentum.feature.tracker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalDayCovers
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.DayChangeResult
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerStatisticsIndex
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.domain.time.TimeEdit
import de.nicolasmahn.momentum.feature.checklist.vector
import de.nicolasmahn.momentum.feature.settings.ChecklistPage
import de.nicolasmahn.momentum.feature.settings.MadeTimeSettingsPage
import de.nicolasmahn.momentum.feature.settings.TimeSetup
import de.nicolasmahn.momentum.feature.settings.settingsSections
import de.nicolasmahn.momentum.feature.time.TimeDayChange
import de.nicolasmahn.momentum.feature.time.TimeScreen
import de.nicolasmahn.momentum.feature.time.TimeSessions
import de.nicolasmahn.momentum.feature.time.words

/** The time kind owns its screens, setup, settings and typed store connections. */
internal class TimeTrackerModule(
    private val state: AppState,
    visibility: FeatureVisibilitySettings,
    onVisibilityChange: (LoggedViewRef, Boolean) -> Boolean,
    private val actions: LoggedTrackerActions<TimeConfiguration, TimeEdit>,
    private val newTime: (String) -> TimeConfiguration,
    private val onDayChange: (TimeDayChange) -> DayChangeResult,
    private val loggedDays: (TimeConfiguration) -> Int,
    private val daysOff: HolidaySchedule,
    private val sessions: () -> TimeSessions,
    private val homeStatuses: Map<TrackerRef, TrackerHomeStatus> = emptyMap(),
    private val statisticsIndex: TrackerStatisticsIndex = TrackerStatisticsIndex(state),
) : TrackerModule {
    override val typeId = TrackerTypeId("time")

    override val views: List<TrackerView> = state.time.map { view ->
        object : LoggedTrackerView<TimeConfiguration, TimeEdit>(
            typeId = typeId,
            configuration = view,
            visibility = visibility,
            onVisibilityChange = onVisibilityChange,
            actions = actions,
            homeStatus = homeStatuses[TrackerRef(typeId, view.id)] ?: TrackerHomeStatus.None,
            homeOrder = 400,
            reminderEdit = { TimeEdit.SetRemind(it) },
            reminderChange = { edit ->
                when (edit) {
                    is TimeEdit.SetRemind -> edit.remind
                    else -> null
                }
            },
        ) {
            override val tokenProgressInMinutes = true
            override val settingsSections get() = configuration.settingsSections()
            override val statistics get() = statisticsIndex.facts(configuration)
            override val opensOnReminderDate = false
            override val startSession: () -> Unit = { sessions().requestStart(configuration.id) }

            @Composable
            override fun Screen(host: TrackerScreenHost) {
                val timeSessions = sessions()
                TimeScreen(
                    state = state,
                    view = configuration,
                    todayKey = host.todayKey,
                    onDayChange = onDayChange,
                    words = remember(configuration) { configuration.words() },
                    daysOff = daysOff,
                    onStartSession = { timeSessions.requestStart(configuration.id) },
                    sessionNote = timeSessions.note?.takeIf { it.viewId == configuration.id && it.dateKey == host.todayKey },
                    covers = LocalDayCovers.current[ref].orEmpty(),
                    leave = host.leave,
                )
            }

            @Composable
            override fun Settings(host: TrackerSettingsHost) {
                MadeTimeSettingsPage(
                    opensOn = host.opensOn ?: ChecklistPage.Look,
                    view = configuration,
                    today = host.today,
                    loggedDays = loggedDays(configuration),
                    bedtime = host.bedtime,
                    daysOff = host.daysOff,
                    onSave = { save(host, it) },
                    reminderRow = { edited, tag, onChange -> host.LoggedReminderRow(typeId, edited, tag, onChange) },
                    onSendTest = sendTest(host),
                    onDelete = { delete(host) },
                    onClose = host.onClose,
                    leaveRequested = host.leaveRequested,
                    onLeaveAnswered = host.onLeaveAnswered,
                    onUnsavedWorkChange = host.onUnsavedWorkChange,
                    message = host.message,
                    modifier = host.modifier,
                )
            }
        }
    }

    override val creation: TrackerCreation = object : TrackerCreation {
        override val typeId = this@TimeTrackerModule.typeId
        override val title = uiText(R.string.time_destination)
        override val description = uiText(R.string.settings_new_time_description)
        override val icon = ViewIcon.Timer.vector
        override val testTag = "settings_time_new"

        @Composable
        override fun Setup(host: TrackerSettingsHost) {
            val resources = LocalResources.current
            TimeSetup(
                starter = { newTime(resources.getString(R.string.time_destination)) },
                today = host.today,
                onCreate = actions.create,
                example = actions.example(host.exampleEntry, state.time),
                reminders = host.setupReminders(typeId),
                onClose = { host.onCreated(TrackerRef(typeId, it)) },
                leaveRequested = host.leaveRequested,
                onLeaveAnswered = host.onLeaveAnswered,
                onUnsavedWorkChange = host.onUnsavedWorkChange,
                message = host.message,
                modifier = host.modifier,
            )
        }
    }
}
