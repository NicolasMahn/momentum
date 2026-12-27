package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTileRow
import de.nicolasmahn.momentum.core.ui.ShareBar
import de.nicolasmahn.momentum.core.ui.ViewColors

/** How far back a page looks. Every page wears it at its top and changes the one range they share. */
@Composable
internal fun RangeChoice(range: StatisticsRange, onRangeChange: (StatisticsRange) -> Unit) {
    MomentumChoiceTileRow {
        StatisticsRange.entries.forEach { option ->
            MomentumChoiceTile(
                label = stringResource(option.label),
                selected = option == range,
                onClick = { onRangeChange(option) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                testTag = "statistics_range_${option.name.lowercase()}",
            )
        }
    }
}

/** What a page answers, large, and the line that puts it in place, if it needs one: one element for TalkBack. */
@Composable
internal fun AnswerHeadline(answer: StatisticsAnswer) = Answer(answer, Modifier.testTag("statistics_answer"))

/**
 * The headline over a chart. While one of its bars or points is [touched] it says that one, in the
 * room both take, so the chart under it stays where the finger is. [longest] is an answer a touch
 * can give that may take more lines than those.
 */
@Composable
internal fun AnswerHeadline(answer: StatisticsAnswer, touched: StatisticsAnswer?, longest: StatisticsAnswer? = null) {
    Box {
        longest?.let { Answer(it, Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }) }
        // One line of each, for whichever of the two has none.
        Answer(StatisticsAnswer(UiText.Verbatim(""), UiText.Verbatim("")), Modifier.clearAndSetSemantics { })
        Answer(answer, if (touched == null) Modifier.testTag("statistics_answer") else Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { })
        if (touched != null) Answer(touched, Modifier.testTag("statistics_answer"))
    }
}

@Composable
private fun Answer(answer: StatisticsAnswer, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = answer.value.resolve(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = LocalViewColors.current.label,
        )
        answer.line?.let { MutedText(it.resolve(), MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading)) }
    }
}

@Composable
internal fun MutedText(text: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelLarge) =
    Text(text = text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)

/**
 * One of the things a page counts, by name and by how often, with a bar as long as its share of
 * the days it was asked for. Choosing it shows its days in the calendar under the rows.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CountRow(
    name: String,
    count: String,
    share: Float,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    colors: ViewColors = LocalViewColors.current,
    icon: ImageVector? = null,
    note: String? = null,
) {
    MomentumCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        selected = selected,
        role = Role.RadioButton,
        testTag = testTag,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = colors.accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Where the two do not fit beside each other the count goes under the name, which keeps its words whole.
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = name, modifier = Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(text = count, style = MaterialTheme.typography.bodyLarge)
                }
                ShareBar(share, colors.accent)
                if (note != null) MutedText(note)
            }
        }
    }
}

/** A calendar's key. The calendar's description already says all of it, so it stays silent. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarKey(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@Composable
internal fun DrawnKeyItem(text: String, draw: DrawScope.() -> Unit) =
    KeyItem(text = text, symbol = { Canvas(Modifier.size(KeySymbolSize)) { draw() } })

@Composable
internal fun KeyItem(text: String, symbol: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        symbol()
        MutedText(text, MaterialTheme.typography.labelMedium)
    }
}

/**
 * A row is a week, so a longer range gets lower rows to stay a screen rather than a long scroll:
 * square cells for a month, lower ones for a quarter, and a strip for the year.
 */
internal val StatisticsRange.calendarRowHeight: Dp
    get() = when (this) {
        StatisticsRange.FourWeeks -> 36.dp
        StatisticsRange.ThreeMonths -> 26.dp
        StatisticsRange.Year -> 14.dp
    }

internal val KeySymbolSize = 18.dp

/** Between two [CountRow]s. */
internal val RowSpacing = 8.dp
