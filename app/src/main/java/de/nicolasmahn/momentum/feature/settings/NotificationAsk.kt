package de.nicolasmahn.momentum.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

/**
 * The setup's last question, before Home. It ends with the phone's answer, whichever that is, and
 * asks nobody whose phone allows notifications or who already [declined][canAskForNotificationsAgain] them.
 */
@Composable
internal fun NotificationAsk(onAnswered: () -> Unit) {
    val context = LocalContext.current
    fun isSettled() = notificationsEnabled(context) || canAskForNotificationsAgain(context)
    var settled by remember { mutableStateOf(isSettled()) }
    var error by remember { mutableStateOf<Int?>(null) }

    // The phone's settings can change the permission while this page is stopped.
    LifecycleResumeEffect(Unit) {
        settled = isSettled()
        onPauseOrDispose {}
    }
    LaunchedEffect(settled) { if (settled) onAnswered() }
    if (settled) return

    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswered() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswered() }
    NotificationAskPage(
        onAllow = {
            when (notificationAccessAction(Build.VERSION.SDK_INT, notificationsEnabled(context))) {
                NotificationAccessAction.RequestPermission -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                NotificationAccessAction.OpenSystemSettings ->
                    error = if (runCatching { systemSettings.launch(appNotificationSettingsIntent(context)) }.isSuccess) null
                        else R.string.settings_error_open_notifications
                NotificationAccessAction.None -> onAnswered()
            }
        },
        onLater = onAnswered,
        message = error?.let { stringResource(it) },
    )
}

@Composable
internal fun NotificationAskPage(onAllow: () -> Unit, onLater: () -> Unit, message: String? = null) {
    val besideMo = LocalPaneSplit.current != null
    SupportingPane(show = besideMo, leading = { SetupCompanion() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp).testTag("notification_ask")) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                if (!besideMo) Mo(look = MoLook(state = MoState.Blazing), modifier = Modifier.padding(bottom = 18.dp).size(MoWidth, MoWidth / MoAspectRatio))
                Text(stringResource(R.string.setup_ask_notifications), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            }
            ReservedMessage(text = message, testTag = "notification_ask_error")
            MomentumButton(
                text = stringResource(R.string.settings_allow_notifications),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth(),
                testTag = "notification_ask_allow",
            )
            MomentumButton(
                text = stringResource(R.string.setup_ask_later),
                onClick = onLater,
                variant = MomentumButtonVariant.Quiet,
                modifier = Modifier.fillMaxWidth(),
                testTag = "notification_ask_later",
            )
        }
    }
}

private val MoWidth = 160.dp
