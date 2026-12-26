package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTileRow
import de.nicolasmahn.momentum.core.ui.ValueBar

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

/** What a page answers, large, and the line that puts it in place: one element for TalkBack. */
@Composable
internal fun AnswerHeadline(answer: StatisticsAnswer, note: UiText? = null) {
    Column(Modifier.testTag("statistics_answer").semantics(mergeDescendants = true) {}) {
        Text(
            text = answer.value.resolve(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = LocalViewColors.current.label,
        )
        listOfNotNull(answer.line, note).forEach { MutedText(it.resolve(), MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
internal fun MutedText(text: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelLarge) =
    Text(text = text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A chart or a list right under the words that say what it shows. */
@Composable
internal fun Captioned(caption: String, spacing: Dp = 4.dp, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        MutedText(caption)
        content()
    }
}

/** Facts under one another: what each is on the left, its value on the right with a quiet word such as when. */
@Composable
internal fun FactLines(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FactLine(name: String, value: String, note: String? = null, strongName: Boolean = false) {
    // A long name and its value take a line each rather than squeezing one another.
    FlowRow(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (strongName) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (note != null) MutedText(note, MaterialTheme.typography.bodyMedium)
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

/** A plain patch of [color] for a key. */
@Composable
internal fun KeyPatch(color: Color) = Box(Modifier.size(KeyPatchSize).background(color, RoundedCornerShape(4.dp)))

/**
 * The bars of a chart of weeks. A few weeks each say their Monday; more say only where the chart
 * begins and that it ends with this week.
 */
@Composable
internal fun <T> List<WeekAmount<T>>.valueBars(value: (T) -> Double, text: @Composable (T) -> String): List<ValueBar> {
    val thisWeek = stringResource(R.string.statistics_axis_this_week)
    return mapIndexed { index, week ->
        ValueBar(
            value = value(week.amount),
            valueText = if (week.started) text(week.amount) else null,
            label = when {
                week.running -> thisWeek
                size <= LabelledWeeks || index == 0 -> dateText(week.mondayKey, DateStyle.DayMonth).resolve()
                else -> null
            },
            running = week.running,
        )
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

private const val LabelledWeeks = 6
internal val KeySymbolSize = 18.dp
private val KeyPatchSize = 14.dp
