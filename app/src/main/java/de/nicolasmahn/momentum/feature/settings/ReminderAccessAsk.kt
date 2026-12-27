package de.nicolasmahn.momentum.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.LocalPaneSplit
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.SupportingPane
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.Mo
import de.nicolasmahn.momentum.feature.mo.MoAspectRatio
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.reminder.canScheduleExactReminders
import de.nicolasmahn.momentum.reminder.exactAlarmAccessIntent

/** What the phone still has to allow before a reminder can arrive, one question at a time. */
internal enum class ReminderAccessStep(@StringRes val title: Int, @StringRes val reason: Int, @StringRes val allow: Int) {
    Notifications(R.string.setup_ask_notifications_title, R.string.setup_ask_notifications_reason, R.string.settings_allow_notifications),

    /** Every reminder is an exact alarm, which Android 14 and later refuse a new installation. */
    ExactAlarm(R.string.setup_ask_alarms_title, R.string.setup_ask_alarms_reason, R.string.setup_ask_alarms_allow),
}

/** Null when nothing is left to ask. Someone who [declined] the phone's own question is not asked again. */
internal fun reminderAccessStep(notificationsAllowed: Boolean, declined: Boolean, exactAlarmAllowed: Boolean): ReminderAccessStep? = when {
    !notificationsAllowed -> ReminderAccessStep.Notifications.takeUnless { declined }
    !exactAlarmAllowed -> ReminderAccessStep.ExactAlarm
    else -> null
}

/** The last page of the setup, before Home. [onAnswered] is called once nothing is left to ask. */
@Composable
internal fun ReminderAccessAsk(onAccessGranted: () -> Unit, onAnswered: () -> Unit) {
    val context = LocalContext.current
    fun currentStep() = reminderAccessStep(
        notificationsAllowed = notificationsEnabled(context),
        declined = canAskForNotificationsAgain(context),
        exactAlarmAllowed = canScheduleExactReminders(context),
    )
    var step by remember { mutableStateOf(currentStep()) }
    var error by remember { mutableStateOf<Int?>(null) }

    // The phone's settings can change either permission while this page is stopped.
    LifecycleResumeEffect(Unit) {
        step = currentStep()
        onPauseOrDispose {}
    }
    LaunchedEffect(step) {
        if (step != null) return@LaunchedEffect
        if (notificationsEnabled(context)) onAccessGranted()
        onAnswered()
    }

    // Coming back from the phone's settings with the switch still off is an answer too.
    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val left = currentStep()
        if (left == step) onAnswered() else step = left
    }
    fun openNotificationSettings() {
        error = if (runCatching { systemSettings.launch(appNotificationSettingsIntent(context)) }.isSuccess) null
            else R.string.settings_error_open_notifications
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Android reports a dismissed dialog like one it never showed, so neither leads on into its settings.
        if (granted) step = currentStep() else onAnswered()
    }

    step?.let { asked ->
        ReminderAccessPage(
            step = asked,
            onAllow = {
                when (asked) {
                    ReminderAccessStep.Notifications ->
                        when (notificationAccessAction(Build.VERSION.SDK_INT, notificationsEnabled(context))) {
                            NotificationAccessAction.RequestPermission -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            NotificationAccessAction.OpenSystemSettings -> openNotificationSettings()
                            NotificationAccessAction.None -> step = currentStep()
                        }
                    ReminderAccessStep.ExactAlarm ->
                        error = if (runCatching { systemSettings.launch(exactAlarmAccessIntent(context)) }.isSuccess) null
                            else R.string.settings_error_open_precise_timing
                }
            },
            onLater = onAnswered,
            message = error?.let { stringResource(it) },
        )
    }
}

@Composable
internal fun ReminderAccessPage(step: ReminderAccessStep, onAllow: () -> Unit, onLater: () -> Unit, message: String? = null) {
    val besideMo = LocalPaneSplit.current != null
    SupportingPane(show = besideMo, leading = { SetupCompanion() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp).testTag("reminder_access")) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                if (!besideMo) Mo(look = MoLook(state = MoState.Blazing), modifier = Modifier.padding(bottom = 18.dp).size(MoWidth, MoWidth / MoAspectRatio))
                Text(stringResource(step.title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    stringResource(step.reason),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            ReservedMessage(text = message, testTag = "reminder_access_error")
            MomentumButton(
                text = stringResource(step.allow),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth(),
                testTag = "reminder_access_allow",
            )
            MomentumButton(
                text = stringResource(R.string.setup_ask_later),
                onClick = onLater,
                variant = MomentumButtonVariant.Quiet,
                modifier = Modifier.fillMaxWidth(),
                testTag = "reminder_access_later",
            )
        }
    }
}

private val MoWidth = 160.dp
