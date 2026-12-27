package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.AxisDate
import de.nicolasmahn.momentum.core.ui.AxisNumber
import de.nicolasmahn.momentum.core.ui.BarChart
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.axisNumbers
import de.nicolasmahn.momentum.core.ui.barPlace
import de.nicolasmahn.momentum.core.ui.countingSteps
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import kotlin.math.roundToInt

/**
 * One workout, built as a recorded route's page is: how much of it was done, how that sits beside
 * the workouts of the same routine day before it, and every exercise next to the same exercise of
 * one of them. That is the one before it until a bar of another is touched.
 */
@Composable
internal fun WorkoutPage(
    state: AppState,
    session: WorkoutSession,
    /** Removes the workout and leaves the page; false where that could not be stored. */
    onRemove: () -> Boolean,
    /** Opens the statistics of its activity; null where the page was opened from there. */
    onOpenActivity: (() -> Unit)?,
    /** Closes a workout that was just finished; null where the page was opened to look at one. */
    onDone: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val rules = state.activityRules
    val label = rules.activityLabel(session.activityId, session.activityId)
    val history = remember(state.sessions, rules, session.activityId) { WorkoutHistory(state, session.activityId) }
    val exercises = remember(history, session) { history.exercisesOf(session) }
    val recent = remember(history, session) { history.upTo(session).takeLast(ShownWorkouts) }
    var picked by remember(session.id) { mutableStateOf<Int?>(null) }
    val other = picked ?: (recent.lastIndex - 1).takeIf { it >= 0 }
    var removeFailed by remember(session.id) { mutableStateOf(false) }

    MomentumPanes(
        modifier = modifier.testTag("workout_page"),
        verticalPadding = 12.dp,
        spacing = 18.dp,
        leading = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = dateText(session.dateKey).resolve(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MomentumRemoveButton(
                        description = stringResource(R.string.activity_entry_remove, label),
                        onRemove = { removeFailed = !onRemove() },
                        testTag = "workout_remove",
                        resetKey = session.id,
                        variant = MomentumButtonVariant.Quiet,
                    )
                }
                Text(
                    text = exercises.countText().resolve(),
                    modifier = Modifier.testTag("workout_exercises"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                ReservedMessage(
                    text = if (removeFailed) stringResource(R.string.activity_entry_remove_failed) else null,
                    testTag = "workout_message",
                )
                Text(text = session.amountText().resolve(), style = MaterialTheme.typography.titleMedium)
            }
            if (recent.size > 1) RecentWorkouts(history, recent, picked) { picked = it.takeUnless { touched -> touched == recent.lastIndex } }
        },
    ) {
        ExerciseColumns(exercises, session, other?.let(recent::get), history, rules.weightUnit)
        if (onOpenActivity != null) MomentumNumberCard(
            title = label,
            value = pluralStringResource(R.plurals.activity_workouts_since, history.sessions.size, history.sessions.size, dateText(history.sessions.first().dateKey, DateStyle.DayMonth).resolve()),
            onClick = onOpenActivity,
            testTag = "workout_open_activity",
        )
        if (onDone != null) {
            MomentumButton(text = stringResource(R.string.activity_route_done), onClick = onDone, modifier = Modifier.fillMaxWidth(), testTag = "workout_done")
        }
    }
}

/** How many exercises each of the last workouts of this routine day had; touching one compares with it. */
@Composable
private fun RecentWorkouts(history: WorkoutHistory, recent: List<WorkoutSession>, picked: Int?, onPick: (Int?) -> Unit) {
    val exercises = recent.map { history.exercisesOf(it) }
    val other = picked ?: (recent.lastIndex - 1)
    // The chart is one element for TalkBack, so what a finger picks on it is a named action there.
    val comparisons = recent.indices.filter { it != other && it != recent.lastIndex }.reversed().map { index ->
        CustomAccessibilityAction(stringResource(R.string.activity_workout_compare, dateText(recent[index].dateKey, DateStyle.DayMonth).resolve())) { onPick(index); true }
    }
    val axis = axisNumbers(0.0, exercises.maxOf { it.size }.toDouble(), countingSteps(1.0))
    BarChart(
        values = exercises.map { all -> all.count { !it.skipped }.toDouble() },
        axis = axis.map { AxisNumber(it, it.roundToInt().toString()) },
        dates = recent.mapIndexed { index, session -> AxisDate(barPlace(index, recent.size), dateText(session.dateKey, DateStyle.DayMonth).resolve()) },
        description = recent.indices.reversed().map { listOf(dateText(recent[it].dateKey, DateStyle.DayMonth), exercises[it].countText()).joinedBy(": ") }.joinedBy(", ").resolve(),
        selected = other,
        onSelect = onPick,
        modifier = Modifier.testTag("workout_recent").semantics { customActions = comparisons },
        height = RecentChartHeight,
        kept = recent.lastIndex,
    )
}

/** Every exercise of this workout beside the [other] one's, each under its date. */
@Composable
private fun ExerciseColumns(exercises: List<WorkoutExercise>, session: WorkoutSession, other: WorkoutSession?, history: WorkoutHistory, unit: WeightUnit) {
    val before = remember(history, other) { other?.let(history::exercisesOf).orEmpty().associateBy { it.id } }

    @Composable
    fun columns(own: @Composable (Modifier) -> Unit, theirs: @Composable (Modifier) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        own(Modifier.weight(1f))
        if (other != null) theirs(Modifier.weight(1f))
    }
    Column(Modifier.testTag("workout_columns"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (other != null) columns(
            own = { Text(text = dateText(session.dateKey, DateStyle.DayMonth).resolve(), modifier = it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LocalViewColors.current.label) },
            theirs = {
                Text(
                    text = dateText(other.dateKey, DateStyle.DayMonth).resolve(),
                    modifier = it.testTag("workout_other_date"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        exercises.forEach { exercise ->
            Column(Modifier.testTag("workout_exercise_${exercise.id}").semantics(mergeDescendants = true) {}) {
                Text(text = exercise.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                columns(
                    own = { SetsText(exercise.setsText(unit).resolve(), it) },
                    theirs = { SetsText(before[exercise.id].setsText(unit).resolve(), it, MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
        }
    }
}

/**
 * An exercise's sets, "25 kg × 10 · 9 · 9". Where one line does not hold them they take two even
 * ones, neither beginning with a sign nor leaving the last set alone.
 */
@Composable
internal fun SetsText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) = Text(
    text = text.replace(" ·", "\u00A0·").replace(" ×", "\u00A0×"),
    modifier = modifier,
    style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
    color = color,
)

/** "4 of 6 exercises". */
internal fun List<WorkoutExercise>.countText(): UiText = pluralText(R.plurals.activity_exercises_of, size, count { !it.skipped }, size)

/** "9 sets · 75 min", as far as it is known. */
internal fun WorkoutSession.amountText(): UiText = listOfNotNull(
    pluralText(R.plurals.activity_sets, totalLoggedSets),
    durationMinutes?.let { uiText(R.string.activity_duration_minutes, it) },
).joinedBy(" · ")

/** The sets on one line; a workout that asked for the exercise and went without it says so, one that never asked says nothing. */
private fun WorkoutExercise?.setsText(unit: WeightUnit): UiText = when {
    this == null -> UiText.Verbatim("–")
    skipped -> uiText(R.string.activity_exercise_skipped)
    else -> formatExerciseSets(sets, unit)
}

private const val ShownWorkouts = 8
private val RecentChartHeight = 110.dp
