package de.nicolasmahn.momentum.gallery

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.nicolasmahn.momentum.app.AppDestination
import de.nicolasmahn.momentum.app.AppNavigationRequest
import de.nicolasmahn.momentum.app.MomentumApp
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.feature.time.TimeSessionScreen
import de.nicolasmahn.momentum.feature.time.sessionAppearance

internal enum class AdaptiveExample(val title: String, val vertical: Boolean, val timer: Boolean) {
    Book("Book · Care", vertical = true, timer = false),
    Tabletop("Tabletop · Care", vertical = false, timer = false),
    BookSettings("Book · Settings", vertical = true, timer = false),
    BookTimer("Book · Timer", vertical = true, timer = true),
    TabletopTimer("Tabletop · Timer", vertical = false, timer = true),
}

/** Only the location of the fold is simulated. The app can resize, navigate and pin Home here. */
@Composable
internal fun AdaptiveSpecimen(example: AdaptiveExample, onDone: () -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val centre = (if (example.vertical) constraints.maxWidth else constraints.maxHeight) / 2
        val fold = WindowFold(example.vertical, centre, centre, separating = true)
        if (example.timer) {
            MomentumWindow(fold) {
                TimeSessionScreen(18, saveFailed = false, appearance = DemoReadingTime.sessionAppearance(), onDone = onDone)
            }
        } else {
            var state by remember { mutableStateOf(demoHistory(FixtureTodayKey)) }
            var reminders by remember { mutableStateOf(ReminderSettings()) }
            var request by remember {
                mutableStateOf<AppNavigationRequest?>(
                    if (example == AdaptiveExample.BookSettings) AppNavigationRequest(AppDestination.Settings)
                    else AppNavigationRequest(AppDestination.Checklist, checklistId = DemoCareChecklist.id),
                )
            }
            MomentumApp(
                state = state,
                windowFold = fold,
                onStateChange = { state = it; true },
                onActivitySave = { ViewWrite.NotStored },
                reminderSettings = reminders,
                onReminderSettingsChange = { reminders = it; true },
                requestedNavigation = request,
                onDestinationConsumed = { request = null },
                timeSessions = remember { galleryTimeSessions() },
            )
        }
    }
}

@Preview(widthDp = 784, heightDp = 728)
@Preview(widthDp = 576, heightDp = 742, locale = "de", fontScale = 2f)
@Composable
private fun BookPreview() = WorkoutTrackerTheme { AdaptiveSpecimen(AdaptiveExample.Book) }

@Preview(widthDp = 890, heightDp = 626)
@Composable
private fun WideBookTimerPreview() = WorkoutTrackerTheme { AdaptiveSpecimen(AdaptiveExample.BookTimer) }

@Preview(widthDp = 640, heightDp = 880)
@Composable
private fun TabletopPreview() = WorkoutTrackerTheme { AdaptiveSpecimen(AdaptiveExample.Tabletop) }

@Preview(widthDp = 640, heightDp = 880)
@Composable
private fun TabletopTimerPreview() = WorkoutTrackerTheme { AdaptiveSpecimen(AdaptiveExample.TabletopTimer) }

@Preview(widthDp = 890, heightDp = 626)
@Composable
private fun BookSettingsPreview() = WorkoutTrackerTheme { AdaptiveSpecimen(AdaptiveExample.BookSettings) }
