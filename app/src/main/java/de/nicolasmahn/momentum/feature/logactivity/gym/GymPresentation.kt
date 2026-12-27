package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.MomentumButtonColors
import de.nicolasmahn.momentum.core.ui.theme.MomentumReward
import de.nicolasmahn.momentum.core.ui.theme.MomentumTransparent

/** Adding weight is a reward, so its button takes the gold of a completed action; once taken, the gold stays in the words alone. */
internal val IncreaseWeightColors = MomentumButtonColors(
    container = MomentumReward.face,
    content = MomentumReward.ink,
    ledge = MomentumReward.ledge,
    disabledContainer = MomentumTransparent,
    disabledContent = MomentumReward.face,
)

/** A short fact on a pill, in the colors of what it belongs to: a day's place, an exercise's progress, a reward. */
@Composable
internal fun GymInfoPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
