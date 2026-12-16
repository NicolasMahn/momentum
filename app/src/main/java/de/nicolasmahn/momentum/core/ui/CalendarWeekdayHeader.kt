package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.time.CalendarWeekdays
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.time.calendarWeekdayShortLabel
import androidx.compose.ui.res.stringResource
import java.time.format.TextStyle

internal val CalendarGap = 6.dp

@Composable
internal fun CalendarWeekdayHeader(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = MaterialTheme.typography.labelSmall.fontSize,
) {
    val locale = currentLocale()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CalendarGap),
    ) {
        CalendarWeekdays.forEach { weekday ->
            val fullName = weekday.getDisplayName(TextStyle.FULL, locale)
            Text(
                text = stringResource(calendarWeekdayShortLabel(weekday)),
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = fullName },
                style = MaterialTheme.typography.labelSmall,
                fontSize = fontSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
