package de.nicolasmahn.momentum.app

import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import de.nicolasmahn.momentum.core.ui.LocalPaneSplit
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.PageWidth
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.lastPane
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import kotlinx.coroutines.flow.map

@Composable
internal fun MainActivity.MainWindow(content: @Composable (WindowFold?) -> Unit) {
    val folds = remember(this) {
        WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this).map { info ->
            val features = info.displayFeatures.filterIsInstance<FoldingFeature>()
            (features.firstOrNull { it.isSeparating } ?: features.firstOrNull())?.let { fold ->
                val vertical = fold.orientation == FoldingFeature.Orientation.VERTICAL
                val bounds = fold.bounds
                WindowFold(
                    vertical = vertical,
                    start = if (vertical) bounds.left else bounds.top,
                    end = if (vertical) bounds.right else bounds.bottom,
                    separating = fold.isSeparating,
                )
            }
        }
    }
    val fold by folds.collectAsStateWithLifecycle(initialValue = null)
    // Keep phones and closed covers in portrait. Opening a fold can change the display in place.
    val phone = LocalConfiguration.current.smallestScreenWidthDp < 600 && fold == null && !isInMultiWindowMode
    LaunchedEffect(phone) {
        requestedOrientation = if (phone) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    WorkoutTrackerTheme { content(fold) }
}

/** Recovery needs just one page, with its actions on the same side as the restore dialog. */
@Composable
internal fun MainActivity.RecoveryWindow(content: @Composable () -> Unit) = MainWindow { fold ->
    MomentumWindow(fold) {
        val split = LocalPaneSplit.current?.takeIf { it.atFold }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val page = if (split == null) Modifier.widthIn(max = PageWidth) else lastPane(split)
            Box(page.fillMaxSize()) { content() }
        }
    }
}
