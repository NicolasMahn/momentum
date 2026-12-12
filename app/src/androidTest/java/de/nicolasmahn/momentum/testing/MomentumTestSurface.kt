package de.nicolasmahn.momentum.testing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme

/** Isolated components need the app scaffold's colors and system bar insets. */
@Composable
internal fun MomentumTestSurface(content: @Composable () -> Unit) {
    WorkoutTrackerTheme {
        Scaffold { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) { content() }
        }
    }
}
