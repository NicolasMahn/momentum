package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.ui.neutralViewColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import de.nicolasmahn.momentum.core.ui.LocalDaysOff
import de.nicolasmahn.momentum.core.ui.daysOffText
import de.nicolasmahn.momentum.core.ui.glyph
import de.nicolasmahn.momentum.core.text.resolve
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.formatDate
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.core.ui.CalendarWeekdayHeader
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.domain.mo.MoDayMark
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.theme.MomentumRampStep
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.feature.logactivity.lookOf
import de.nicolasmahn.momentum.feature.mo.drawFreezeCube
import de.nicolasmahn.momentum.feature.mo.drawPassToken
import de.nicolasmahn.momentum.feature.mo.drawSpentCoin
import de.nicolasmahn.momentum.feature.mo.drawStreakCoin
import de.nicolasmahn.momentum.domain.holiday.DayOff
import java.util.Locale

/**
 * The streak over the range, one Monday-to-Sunday week per row, drawn with the objects the streak
 * is made of: the coin for a kept day, the ice cube for a day a freeze saved, the task's own token
 * for a day a token saved, a plain token where the token was no task's of Mo's, and the cold coin
 * for a miss.
 */
@Composable
internal fun StreakCalendarGrid(
    calendar: StreakCalendar,
    rowHeight: Dp,
    description: String,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    val looks = tokenLooks(calendar.days.flatMap { it.tokens }.distinct(), LocalTrackerIdentity.current)
    val neutral = neutralViewColors
    val quiet = MaterialTheme.colorScheme.outlineVariant
    val open = MaterialTheme.colorScheme.onSurfaceVariant
    val ghost = MaterialTheme.colorScheme.outline.copy(alpha = GhostAlpha)
    val ring = MaterialTheme.colorScheme.background

    WeekGrid(
        days = calendar.days,
        dateKey = StreakCalendarDay::dateKey,
        upcoming = { it.mark == MoDayMark.Upcoming },
        rowHeight = rowHeight,
        description = description,
        reveal = reveal,
        modifier = modifier.testTag("statistics_streak_calendar"),
    ) { day ->
        when (day.mark) {
            MoDayMark.Upcoming -> drawGhost(ghost)
            // A sick day also wears its mark in the corner, as every calendar draws it.
            MoDayMark.NothingDue, MoDayMark.Sick -> drawQuietDot(quiet)
            MoDayMark.Open -> inObjectSquare {
                drawCircle(open, radius = size.minDimension * 0.36f, style = Stroke(width = 1.5.dp.toPx()))
            }
            MoDayMark.Perfect -> inObjectSquare { drawStreakCoin() }
            MoDayMark.Frozen -> inObjectSquare { drawFreezeCube() }
            // The miss that ended a streak is the event; the ones after it only stay cold, smaller.
            MoDayMark.Missed -> inObjectSquare(if (day.restart) 1f else StayedColdScale) { drawSpentCoin() }
            MoDayMark.Protected -> inObjectSquare {
                val first = day.tokens.firstOrNull()?.let(looks::getValue)
                if (first == null) {
                    // A token of a view Mo does not watch, a made one's or Substances', protected it: a plain one.
                    drawPassToken(neutral, stamp = null)
                } else {
                    // The icon would only blur into the hexagon's face at the smallest rows.
                    drawPassToken(first.colors, first.stamp.takeIf { size.minDimension >= MinimumStampedToken.toPx() })
                    drawExtraTokens(day.tokens.drop(1).map { looks.getValue(it).colors.accent }, ring)
                }
            }
        }
    }
}

/**
 * The days something active was recorded, each in the color of what was done first and marked with
 * its icon, as the Activity screen's own calendar has it, and a dot when there was more. The
 * activities listed under it wear the same color and icon, so they are its key.
 */
@Composable
internal fun ActivityCalendarGrid(
    days: List<ActivityCalendarDay>,
    configuration: ActivityConfiguration,
    rowHeight: Dp,
    description: String,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    val looks = days.flatMap { it.kinds }.distinct().associateWith { configuration.lookOf(it.mark) }
    val glyphs = looks.mapValues { (_, look) -> rememberVectorPainter(look.icon) }
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val ghost = MaterialTheme.colorScheme.outline.copy(alpha = GhostAlpha)

    WeekGrid(
        days = days,
        dateKey = ActivityCalendarDay::dateKey,
        upcoming = ActivityCalendarDay::upcoming,
        rowHeight = rowHeight,
        description = description,
        reveal = reveal,
        modifier = modifier.testTag("statistics_activity_calendar"),
    ) { day ->
        val kind = day.kinds.firstOrNull()
        when {
            day.upcoming -> drawGhost(ghost)
            kind == null -> drawCell(empty)
            else -> {
                val look = looks.getValue(kind)
                drawCell(look.containerColor)
                drawGlyph(glyphs.getValue(kind), look.contentColor)
                if (day.kinds.size > 1) {
                    drawCircle(
                        look.contentColor,
                        radius = size.height * 0.08f,
                        center = Offset(size.width - size.height * 0.2f, size.height * 0.2f),
                    )
                }
            }
        }
    }
}

/** What a day of a [DayCalendarGrid] looks like. */
internal sealed interface DayLook {
    /** The day asked nothing, came before the first record or is still to come. */
    data object Nothing : DayLook

    /** The day passed without a record, which is neither done nor not done. */
    data object NotLogged : DayLook

    /** How much of what the day asked was done: the cell is full up to that share. */
    data class Done(val share: Float) : DayLook

    /** The day asked for it and went without. */
    data object Skipped : DayLook

    /** The one answer of several the day was given, in that answer's color. */
    data class Answered(val step: MomentumRampStep) : DayLook

    /** A day logged with nothing: full, as a day everything was done on. */
    data object None : DayLook

    /** A logged day with a dot in the color of each thing logged. */
    data class Logged(val dots: List<Color>) : DayLook
}

internal data class DayOfCalendar(val dateKey: String, val look: DayLook, val upcoming: Boolean)

/** The window's days, each looking as [lookOn] says of its date key; the days after today look like nothing. */
internal fun CalendarWeeksWindow.calendarDays(lookOn: (String) -> DayLook): List<DayOfCalendar> =
    dateKeys.map { key -> (key in visibleDateKeys).let { happened -> DayOfCalendar(key, if (happened) lookOn(key) else DayLook.Nothing, upcoming = !happened) } }

/**
 * One thing over the range, day by day, in the grounds and marks the view's own calendar uses. A
 * month's cells are large enough to say their dates, as every other calendar's do.
 */
@Composable
internal fun DayCalendarGrid(
    days: List<DayOfCalendar>,
    range: StatisticsRange,
    description: String,
    testTag: String,
    modifier: Modifier = Modifier,
    rowHeight: Dp = range.calendarRowHeight,
    colors: ViewColors = LocalViewColors.current,
) {
    val outline = MaterialTheme.colorScheme.outline
    val ghost = outline.copy(alpha = GhostAlpha)
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val logged = MaterialTheme.colorScheme.surfaceVariant
    val measurer = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val numbers = remember(numberStyle, range) { if (range == StatisticsRange.FourWeeks) List(31) { measurer.measure("${it + 1}", numberStyle) } else null }

    WeekGrid(
        days = days,
        dateKey = DayOfCalendar::dateKey,
        upcoming = DayOfCalendar::upcoming,
        rowHeight = rowHeight,
        description = description,
        reveal = rememberReveal(range),
        modifier = modifier.testTag(testTag),
    ) { day ->
        val number = numbers?.get(day.dateKey.takeLast(2).toInt() - 1)
        fun say(color: Color, centre: Float = 0.5f) {
            if (number != null) drawText(number, color, Offset((size.width - number.size.width) / 2f, size.height * centre - number.size.height / 2f))
        }
        when (val look = day.look) {
            DayLook.Nothing -> {
                drawGhost(ghost)
                say(quiet.copy(alpha = GhostAlpha))
            }
            DayLook.NotLogged -> {
                drawGhost(outline)
                say(quiet)
            }
            is DayLook.Done -> {
                drawCell(colors.container)
                say(colors.onContainer)
                // Drawn over itself in the ink of the fill, so the number reads on either side of its edge.
                if (look.share > 0f) clipRect(top = size.height * (1f - look.share.coerceAtMost(1f))) {
                    drawCell(colors.accent)
                    say(colors.onAccent)
                }
            }
            DayLook.None -> {
                drawCell(colors.accent)
                say(colors.onAccent)
            }
            DayLook.Skipped -> {
                drawCell(colors.container)
                say(colors.onContainer, centre = MarkedNumberAt)
                val arm = minOf(CrossArm.toPx(), size.height * 0.24f)
                val middle = Offset(size.width / 2f, if (number == null) size.height / 2f else size.height * MarkAt)
                drawLine(colors.onContainer, middle + Offset(-arm, -arm), middle + Offset(arm, arm), CrossStroke.toPx(), StrokeCap.Round)
                drawLine(colors.onContainer, middle + Offset(-arm, arm), middle + Offset(arm, -arm), CrossStroke.toPx(), StrokeCap.Round)
            }
            is DayLook.Answered -> {
                drawCell(look.step.fill)
                say(look.step.ink)
            }
            is DayLook.Logged -> {
                drawCell(logged)
                say(quiet, centre = if (look.dots.isNotEmpty()) MarkedNumberAt else 0.5f)
                val foot = if (number == null) size.height / 2f else size.height * MarkAt
                val radius = minOf(DotRadius.toPx(), size.height * 0.3f)
                val step = minOf(radius * 2.6f, size.width / look.dots.size.coerceAtLeast(1))
                look.dots.forEachIndexed { index, color ->
                    drawCircle(color, radius, Offset(size.width / 2f + step * (index - (look.dots.size - 1) / 2f), foot))
                }
            }
        }
    }
}

/** The days of the substances as a small picture of four rows, for a button: full is a day without, a dot one with a use. */
@Composable
internal fun MiniDays(days: List<SubstanceCalendarDay>, colors: ViewColors, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val logged = MaterialTheme.colorScheme.surfaceVariant
    val use = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier) {
        val gap = 2.dp.toPx()
        val rows = days.chunked(DaysPerWeek)
        val cell = Size((size.width - gap * (DaysPerWeek - 1)) / DaysPerWeek, (size.height - gap * (rows.size - 1)) / rows.size)
        rows.forEachIndexed { row, week ->
            week.forEachIndexed { column, day ->
                if (day.mark == SubstanceDayMark.Nothing) return@forEachIndexed
                val at = Offset(column * (cell.width + gap), row * (cell.height + gap))
                val ground = when (day.mark) {
                    SubstanceDayMark.Without -> colors.accent
                    SubstanceDayMark.NotLogged -> outline.copy(alpha = GhostAlpha)
                    else -> logged
                }
                drawRoundRect(ground, topLeft = at, size = cell, cornerRadius = CornerRadius(2.dp.toPx()))
                if (day.mark == SubstanceDayMark.WithUse) drawCircle(use, radius = cell.minDimension * 0.36f, center = Offset(at.x + cell.width / 2f, at.y + cell.height / 2f))
            }
        }
    }
}

/**
 * Seven columns under the shared weekday header and one row per week, all in one canvas: a year is
 * 364 cells, which as composables would cost far more than it shows. A quiet seam runs through the
 * gaps where one month ends and the next begins, and the month's name sits at its right end, so a
 * month that starts mid-week still reads exactly. Days after today draw no seam. The rows are
 * uncovered from the top by [reveal], so the grid draws in without ever being measured again.
 */
@Composable
private fun <T> WeekGrid(
    days: List<T>,
    dateKey: (T) -> String,
    upcoming: (T) -> Boolean,
    rowHeight: Dp,
    description: String,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
    drawDay: DrawScope.(T) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val seamColor = MaterialTheme.colorScheme.outline.copy(alpha = SeamAlpha)
    val weeks = remember(days) { days.chunked(DaysPerWeek) }
    val locale = currentLocale()
    val starts = remember(weeks, locale) {
        monthStarts(weeks.map { week -> week.map { day -> dateKey(day).takeUnless { upcoming(day) } } }, locale)
    }
    val labels = remember(starts, labelStyle) { starts.associate { it.row to measurer.measure(it.name, labelStyle) } }
    val density = LocalDensity.current
    val labelColumn = with(density) { (labels.values.maxOfOrNull { it.size.width } ?: 0).toDp() } + LabelGap
    val rowGap = if (rowHeight < CompactRow) CompactRowGap else RowGap
    val dayOff = LocalDaysOff.current
    // The marks are drawn, so the grid also says which days were away or sick.
    val spoken = listOfNotNull(description, daysOffText(days.map(dateKey), dayOff)?.resolve()).joinToString(" ")
    val glyphs = DayOff.entries.associateWith { rememberVectorPainter(it.glyph) }
    val dayOffTint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CalendarWeekdayHeader(Modifier.padding(end = labelColumn))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * weeks.size + rowGap * (weeks.size - 1).coerceAtLeast(0))
                .clearAndSetSemantics { contentDescription = spoken },
        ) {
            val gap = ColumnGap.toPx()
            val gridWidth = size.width - labelColumn.toPx()
            val cellWidth = (gridWidth - gap * (DaysPerWeek - 1)) / DaysPerWeek
            val cellHeight = rowHeight.toPx()
            val rowStep = cellHeight + rowGap.toPx()
            val seam = Stroke(width = SeamWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

            clipRect(bottom = size.height * reveal()) {
                weeks.forEachIndexed { row, week ->
                    val top = row * rowStep
                    week.forEachIndexed { column, day ->
                        val left = column * (cellWidth + gap)
                        inset(left, top, size.width - left - cellWidth, size.height - top - cellHeight) {
                            drawDay(day)
                            dayOff(dateKey(day))?.let { drawDayOffMark(glyphs.getValue(it), dayOffTint) }
                        }
                    }
                }
                starts.forEach { start ->
                    if (start.row > 0 || start.column > 0) {
                        drawPath(seamPath(start, gridWidth, cellWidth + gap, rowStep, gap, rowGap.toPx()), seamColor, style = seam)
                    }
                    labels[start.row]?.takeIf { start.labelled }?.let { text ->
                        val top = start.row * rowStep
                        drawText(text, topLeft = Offset(gridWidth + LabelGap.toPx(), top + (cellHeight - text.size.height) / 2f))
                    }
                }
            }
        }
    }
}

/** The first shown day of a month, where its seam turns, and whether its name is the one its row shows. */
private data class MonthStart(val row: Int, val column: Int, val name: String, val labelled: Boolean)

/**
 * Each month's first shown day: the first day of the grid, then every 1st. A name sits at the right
 * end of its row, so when a month begins in the first row the earlier month gives that row up.
 * Days after today are null and begin nothing.
 */
private fun monthStarts(weeks: List<List<String?>>, locale: Locale): List<MonthStart> {
    val starts = weeks.flatMapIndexed { row, week ->
        week.mapIndexedNotNull { column, key ->
            key?.takeIf { (row == 0 && column == 0) || it.endsWith("-01") }
                ?.let(::parseDateKey)
                ?.let { MonthStart(row, column, formatDate(it, DateStyle.Month, locale), labelled = true) }
        }
    }
    return starts.mapIndexed { index, start -> start.copy(labelled = starts.getOrNull(index + 1)?.row != start.row) }
}

/**
 * The seam above a month's first row from the right edge to its first day, down that day's left
 * side, and along the row's foot back to the left edge. Every line runs in the middle of a gap.
 */
private fun seamPath(start: MonthStart, gridWidth: Float, columnStep: Float, rowStep: Float, gap: Float, rowGap: Float) = Path().apply {
    val above = start.row * rowStep - rowGap / 2f
    val below = above + rowStep
    val turn = start.column * columnStep - gap / 2f
    if (start.column == 0) {
        moveTo(gridWidth, above)
        lineTo(0f, above)
    } else {
        if (start.row == 0) moveTo(turn, 0f) else {
            moveTo(gridWidth, above)
            lineTo(turn, above)
        }
        lineTo(turn, below)
        lineTo(0f, below)
    }
}

/** What a task's token looks like here: the colours and icon it wears on Home. */
private class TokenLook(val colors: ViewColors, val stamp: VectorPainter)

@Composable
private fun tokenLooks(refs: List<TrackerRef>, identityOf: @Composable (TrackerRef) -> ViewIdentity): Map<TrackerRef, TokenLook> {
    // The same order on every composition, so the painters are remembered one to one.
    return refs.associateWith { ref ->
        val identity = identityOf(ref)
        TokenLook(identity.colors, rememberVectorPainter(identity.icon))
    }
}

/** The objects are square; the cell may be wider, so they stand in its middle at its full height. */
private inline fun DrawScope.inObjectSquare(scale: Float = 1f, draw: DrawScope.() -> Unit) {
    val side = size.minDimension * scale
    inset(horizontal = (size.width - side) / 2f, vertical = (size.height - side) / 2f) { draw() }
}

internal fun DrawScope.drawGhost(color: Color) = drawRoundRect(
    color = color,
    cornerRadius = CornerRadius(CellCorner.toPx()),
    style = Stroke(width = 1.dp.toPx()),
    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
    size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
)

private fun DrawScope.drawQuietDot(color: Color) =
    drawCircle(color, radius = size.minDimension * 0.12f)

private fun DrawScope.drawCell(color: Color) =
    drawRoundRect(color, cornerRadius = CornerRadius(CellCorner.toPx()))

private fun DrawScope.drawGlyph(glyph: VectorPainter, tint: Color) {
    val side = size.minDimension * GlyphFraction
    translate(left = (size.width - side) / 2f, top = (size.height - side) / 2f) {
        with(glyph) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
    }
}

/** A declared holiday or sick day, as a small mark in the cell's upper left, as on every other calendar. */
private fun DrawScope.drawDayOffMark(glyph: VectorPainter, tint: Color) {
    val side = size.minDimension * DayOffMarkFraction
    with(glyph) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
}

private const val DayOffMarkFraction = 0.42f

/**
 * The other tasks a day's tokens covered, as dots in their colours on the token's upper right, each
 * cut out of what lies under it so it reads as a mark and not as a stain.
 */
private fun DrawScope.drawExtraTokens(colors: List<Color>, ring: Color) {
    val radius = size.minDimension * 0.14f
    colors.take(MaximumExtraTokens).forEachIndexed { index, color ->
        val centre = Offset(size.width - radius - index * radius * 1.8f, radius)
        drawCircle(ring, radius = radius + 1.dp.toPx(), center = centre)
        drawCircle(color, radius = radius, center = centre)
    }
}

private const val GhostAlpha = 0.28f
private const val GlyphFraction = 0.62f
private const val StayedColdScale = 0.55f
private const val MaximumExtraTokens = 2
private val LabelGap = 8.dp
private val SeamWidth = 1.dp
private const val SeamAlpha = 0.55f
private val ColumnGap = 6.dp
private val RowGap = 6.dp
private val CompactRowGap = 3.dp
private val CompactRow = 20.dp
private val CellCorner = 6.dp
private val MinimumStampedToken = 22.dp
private val DotRadius = 3.5.dp

/** Where a date and the mark under it stand in a cell that is tall enough for both. */
private const val MarkedNumberAt = 0.4f
private const val MarkAt = 0.8f
private val CrossArm = 4.dp
private val CrossStroke = 2.dp
