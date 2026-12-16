package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.feature.logactivity.gym.GymInfoPill

/**
 * Says that GPS recording is still being tried out, beside its name where a person switches it on
 * and where a recording starts. It goes, with its string, once recording has been tested on real
 * runs.
 */
@Composable
internal fun RouteBetaPill(modifier: Modifier = Modifier) {
    val colors = LocalViewColors.current
    GymInfoPill(
        text = stringResource(R.string.activity_route_beta),
        containerColor = colors.container,
        contentColor = colors.onContainer,
        modifier = modifier,
    )
}
