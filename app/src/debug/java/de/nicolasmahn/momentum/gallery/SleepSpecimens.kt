package de.nicolasmahn.momentum.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.feature.settings.SettingsTimePickerDialog
import de.nicolasmahn.momentum.feature.settings.SleepSettings
import de.nicolasmahn.momentum.feature.settings.settingsPresentation

internal val sleepSettingsSpecimens = listOf(
    GallerySpecimen("Sleep, 8 hours before waking") { SleepSettingsSpecimen(ReminderSettings(fallbackAlarmTime = ReminderTime(7, 0))) },
    GallerySpecimen("Sleep, fixed after midnight") {
        SleepSettingsSpecimen(ReminderSettings(fallbackAlarmTime = ReminderTime(7, 0), fixedBedtime = ReminderTime(0, 30)))
    },
)

private enum class SleepTime { Wake, Bedtime }

@Composable
internal fun SleepSettingsSpecimen(initial: ReminderSettings) {
    var settings by remember { mutableStateOf(initial) }
    var editing by remember { mutableStateOf<SleepTime?>(null) }
    ViewTheme(settingsPresentation().colors) {
        SleepSettings(
            settings = settings,
            onEditWake = { editing = SleepTime.Wake },
            onFixedBedtimeChange = { settings = settings.copy(fixedBedtime = it) },
            onEditBedtime = { editing = SleepTime.Bedtime },
        )
        editing?.let { field ->
            SettingsTimePickerDialog(
                initialTime = if (field == SleepTime.Wake) settings.fallbackAlarmTime else requireNotNull(settings.fixedBedtime),
                onDismiss = { editing = null },
                onConfirm = { time ->
                    settings = when (field) {
                        SleepTime.Wake -> settings.copy(fallbackAlarmTime = time)
                        SleepTime.Bedtime -> settings.copy(fixedBedtime = time)
                    }
                    editing = null
                },
            )
        }
    }
}

@Preview
@Composable
private fun SleepSettingsPreview() {
    WorkoutTrackerTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                SleepSettingsSpecimen(ReminderSettings(fallbackAlarmTime = ReminderTime(7, 0)))
                SleepSettingsSpecimen(ReminderSettings(fallbackAlarmTime = ReminderTime(7, 0), fixedBedtime = ReminderTime(0, 30)))
            }
        }
    }
}
