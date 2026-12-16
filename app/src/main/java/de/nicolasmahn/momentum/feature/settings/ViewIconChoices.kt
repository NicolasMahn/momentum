package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.feature.checklist.vector

/*
 * The order each kind's icon picker offers the catalogue in: the icons that suit the kind first,
 * two rows of them, which is all the picker shows before More, then the rest in catalogue order.
 */

/** A checklist's things to do once a day. */
internal val ChecklistIcons = suitedFirst(
    ViewIcon.Checklist, ViewIcon.Medication, ViewIcon.Toothbrush, ViewIcon.Water,
    ViewIcon.Shower, ViewIcon.Spa, ViewIcon.Plant, ViewIcon.Cleaning,
)

/** A schedule's times of the day. */
internal val ScheduleIcons = suitedFirst(
    ViewIcon.Schedule, ViewIcon.Medication, ViewIcon.Sun, ViewIcon.Sleep,
    ViewIcon.Toothbrush, ViewIcon.Food, ViewIcon.Coffee, ViewIcon.Calendar,
)

/** What a measurement measures. */
internal val MeasurementIcons = suitedFirst(
    ViewIcon.Ruler, ViewIcon.Scale, ViewIcon.Pulse, ViewIcon.Heart,
    ViewIcon.Water, ViewIcon.Sleep, ViewIcon.Mood, ViewIcon.Savings,
)

/** What questions ask about. */
internal val QuestionsIcons = suitedFirst(
    ViewIcon.Journal, ViewIcon.Mood, ViewIcon.Mind, ViewIcon.Heart,
    ViewIcon.Sleep, ViewIcon.Food, ViewIcon.Star, ViewIcon.Sun,
)

/** What a timer times. */
internal val TimeIcons = suitedFirst(
    ViewIcon.Timer, ViewIcon.Book, ViewIcon.Meditation, ViewIcon.Music,
    ViewIcon.Study, ViewIcon.Language, ViewIcon.Art, ViewIcon.Journal,
)

/**
 * Activity's own icon and each activity's, sport first: hardly anyone gives an activity a
 * checklist's icon. Then meditation, then the rest.
 */
internal val ActivityIcons = suitedFirst(
    ViewIcon.Dumbbell, ViewIcon.Bouldering, ViewIcon.Bicycle, ViewIcon.Running, ViewIcon.Walk, ViewIcon.Hiking, ViewIcon.Swimming, ViewIcon.Ball,
    ViewIcon.Tennis, ViewIcon.Basketball, ViewIcon.Rowing, ViewIcon.Skiing, ViewIcon.MartialArts, ViewIcon.Golf, ViewIcon.Skateboarding, ViewIcon.Kayaking,
    ViewIcon.Meditation,
)

/** What a person tracks or stays away from: the view's own flask, then what the commonest single substances look like. */
internal val SubstanceIcons = suitedFirst(
    ViewIcon.Science, ViewIcon.Drink, ViewIcon.Smoking, ViewIcon.Coffee,
    ViewIcon.Sweets, ViewIcon.Medication, ViewIcon.Bolt, ViewIcon.Spa,
)

private fun suitedFirst(vararg suited: ViewIcon): List<ViewIcon> = suited.toList() + (ViewIcon.entries - suited.toSet())

/** The button stays beside the name. The grid belongs in the scrolling part of its editor. */
@Composable
internal fun ViewIconButton(
    icon: ViewIcon,
    testTag: String,
    expanded: Boolean,
    label: String = stringResource(R.string.setup_home_icons),
    size: Dp = 64.dp,
    onClick: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val current = stringResource(icon.labelRes)
    MomentumButton(
        onClick = {
            focus.clearFocus()
            onClick()
        },
        variant = MomentumButtonVariant.Secondary,
        modifier = Modifier.size(size),
        contentPadding = PaddingValues(0.dp),
        faceModifier = Modifier.semantics { stateDescription = current },
        testTag = testTag,
    ) {
        Icon(
            imageVector = icon.vector,
            contentDescription = stringResource(
                if (expanded) R.string.core_disclosure_hide else R.string.core_disclosure_show,
                label,
            ),
            modifier = Modifier.size(if (size < 64.dp) 26.dp else 30.dp),
        )
        Icon(
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}
