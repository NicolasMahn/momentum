package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.formatMetricNumber
import de.nicolasmahn.momentum.core.format.parseMetricNumber
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.core.ui.GoalBars
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonLabel
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumPopOutGroup
import de.nicolasmahn.momentum.core.ui.MomentumRemoveButton
import de.nicolasmahn.momentum.core.ui.MomentumStepPopOut
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.StepRefusal
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft
import kotlinx.coroutines.delay

/**
 * [activity]'s workout of [selectedDay], a day of its routine, on [dateKey]: one exercise at a time,
 * with the screen to itself, and behind it the list of all exercises, which finishes the workout.
 *
 * A new workout opens on its first exercise. One tap records all its open sets as they show and
 * goes on to the next exercise; a set can also be recorded alone. A recorded workout opens on the list. Back leads from a set to the list, and from there out. A set is
 * stored the moment it is done, so leaving loses nothing; a correction to a done set is stored as
 * it is made. [onPlaceChange] says that another page shows, for whoever scrolls this one.
 */
@Composable
internal fun GymWorkoutEditor(
    configuration: ActivityConfiguration,
    activity: ListedActivity,
    selectedDay: String,
    dateKey: String,
    durationMinutes: Int?,
    durationIsValid: Boolean,
    state: AppState,
    onStateChange: (AppState) -> Boolean,
    /** The finished session's ID, or null where it holds no set. */
    onFinished: (sessionId: String?) -> Unit,
    onPlaceChange: () -> Unit = {},
    /** The field for how long it took, where Activity asks for it: it stands above Finish, which stores it. */
    durationField: (@Composable () -> Unit)? = null,
) {
    val day = activity.day(selectedDay) ?: return
    val locale = currentLocale()
    val focusManager = LocalFocusManager.current
    // The exercises as the session had them when the workout opened, with the draft: a set saved or
    // a step changed meanwhile changes neither the sets, their order nor what is typed.
    val exercises = remember(activity.id, day.id, dateKey) { state.sessionExercises(activity, day, dateKey) }
    var draft by remember(activity.id, day.id, dateKey) { mutableStateOf(createDraft(activity, day, exercises, state, dateKey, locale)) }
    // Null is the list of all exercises.
    var place by rememberSaveable(activity.id, day.id, dateKey, stateSaver = PlaceSaver) {
        mutableStateOf(if (state.sessionFor(activity, day, dateKey) == null && exercises.isNotEmpty()) draft.placeIn(exercises, 0) else null)
    }
    var error by remember(activity.id, day.id, dateKey) { mutableStateOf<Int?>(null) }

    // The buttons that record stay under the thumb while the page changes, so the second tap of a
    // double tap would record sets nobody did. They rest for a moment after each recording.
    var resting by remember { mutableStateOf(false) }
    LaunchedEffect(resting) {
        if (resting) {
            delay(RestAfterRecordingMillis)
            resting = false
        }
    }

    fun goTo(next: SetPlace?) {
        focusManager.clearFocus()
        error = null
        place = next
        onPlaceChange()
    }

    /** Stores [candidate]'s done sets of [exercise] and shows it, or keeps the draft and says why not. */
    fun store(candidate: WorkoutDraft, exercise: SessionExercise): Boolean {
        val sets = candidate.recordedSets(exercise.id)
        val stored = sets == draft.recordedSets(exercise.id) || onStateChange(
            state.withReplacedWorkoutSets(activity = activity, day = day, exercise = exercise, sets = sets, todayKey = dateKey),
        )
        error = if (stored) null else R.string.activity_gym_save_set_failed
        if (stored) draft = candidate
        return stored
    }

    /** Shows [candidate]; where its set at [index] is a done one, the correction is stored with it. */
    fun change(candidate: WorkoutDraft, exercise: SessionExercise, index: Int) {
        val set = candidate.sets(exercise.id)[index]
        val corrected = set.takeIf { it.recorded != null }?.toLoggedSetOrNull(exercise.weighted, locale)
        error = null
        if (corrected == null || !store(candidate.withSet(exercise.id, index) { it.copy(recorded = corrected) }, exercise)) draft = candidate
    }

    /** Says which number the set at [at] still needs. */
    fun askFor(at: SetPlace, exercise: SessionExercise) {
        if (at != place) goTo(at)
        error = if (draft.sets(exercise.id)[at.set].lacksWeight(exercise.weighted)) R.string.activity_gym_weight_missing else R.string.activity_gym_reps_missing
    }

    /** Records [candidate]'s sets of [exercise] and goes on to [next]. */
    fun record(candidate: WorkoutDraft, exercise: SessionExercise, next: SetPlace?) {
        if (resting || !store(candidate, exercise)) return
        resting = true
        goTo(next)
    }

    fun finish() {
        if (resting) return
        if (!durationIsValid) {
            error = R.string.activity_gym_finish_duration_invalid
            return
        }
        if (exercises.all { draft.recordedSets(it.id).isEmpty() }) {
            error = R.string.activity_gym_finish_no_sets
            return
        }
        // The sets are stored already; a workout finished untouched writes nothing.
        val finished = state.withWorkoutDuration(activity, day, dateKey, durationMinutes)
        if (finished == state || onStateChange(finished)) {
            error = null
            onFinished(finished.sessionFor(activity, day, dateKey)?.id)
        } else {
            error = R.string.activity_gym_finish_failed
        }
    }

    BackHandler(enabled = place != null) { goTo(null) }

    val open = place?.takeIf { at -> exercises.getOrNull(at.exercise)?.let { at.set < draft.sets(it.id).size } == true }
    if (open == null) {
        WorkoutOverview(
            exercises = exercises,
            draft = draft,
            unit = configuration.weightUnit,
            error = error,
            durationField = durationField,
            onOpen = { goTo(draft.placeIn(exercises, it)) },
            onFinish = ::finish,
        )
        return
    }

    val exercise = exercises[open.exercise]
    val last = remember(state.sessions, exercises, dateKey) { lastSets(state, exercises, dateKey) }
    val summaries = remember(state.sessions, exercises, dateKey) {
        latestWorkoutSummaries(state.copy(sessions = state.sessions.filter { it.dateKey < dateKey }), exercises)
    }
    key(exercise.id) {
        SetPage(
            exercise = exercise,
            sets = draft.sets(exercise.id),
            index = open.set,
            openSets = draft.openSets(exercise, locale),
            next = draft.nextExercise(exercises, open.exercise)?.let { exercises[it.exercise].label },
            last = last.getValue(exercise.id),
            increaseWeight = shouldIncreaseWeight(summaries[exercise.id], exercise),
            // The step as stored now, not as the workout opened with it.
            stepKg = exercise.configured?.weight?.let { state.activity?.routineExercise(exercise.id)?.weight?.stepKg ?: it.stepKg },
            unit = configuration.weightUnit,
            error = error,
            onSelect = { goTo(SetPlace(open.exercise, it)) },
            onWeight = { change(draft.withWeight(exercise.id, open.set, it), exercise, open.set) },
            onReps = { text -> change(draft.withSet(exercise.id, open.set) { it.copy(repsText = text) }, exercise, open.set) },
            onSaveStep = { typed -> state.savingStep(exercise.id, typed, onStateChange) },
            onExerciseDone = {
                val done = draft.withAllDone(exercise, locale)
                if (done != null) {
                    record(done, exercise, draft.nextExercise(exercises, open.exercise))
                } else {
                    val lacking = draft.sets(exercise.id).indexOfFirst { it.recorded == null && it.toLoggedSetOrNull(exercise.weighted, locale) == null }
                    askFor(SetPlace(open.exercise, lacking), exercise)
                }
            },
            onSetDone = {
                val done = draft.sets(exercise.id)[open.set].toLoggedSetOrNull(exercise.weighted, locale)
                if (done != null) {
                    record(draft.withSet(exercise.id, open.set) { it.copy(recorded = done) }, exercise, draft.nextOpen(exercises, open))
                } else {
                    askFor(open, exercise)
                }
            },
            onNext = { goTo(draft.nextOpen(exercises, open)) },
            onRemove = { store(draft.withSet(exercise.id, open.set) { it.copy(recorded = null) }, exercise) },
            onAll = { goTo(null) },
        )
    }
}

/** A place as one number, so the page a person was on outlives the activity; the list is −1. */
private val PlaceSaver = Saver<SetPlace?, Int>(
    save = { it?.let { place -> place.exercise * PlacesAnExercise + place.set } ?: -1 },
    restore = { if (it < 0) null else SetPlace(it / PlacesAnExercise, it % PlacesAnExercise) },
)

private const val PlacesAnExercise = 1_000

/**
 * One set, large enough to read and press mid-workout. The exercise's sets stand as tiles, done or
 * open, and lead to each other; the numbers are typed or stepped; and the one filled button records
 * every set still open, spelled out on it, since it takes the numbers of sets that are not on screen.
 */
@Composable
private fun SetPage(
    exercise: SessionExercise,
    sets: List<SetDraft>,
    index: Int,
    /** What the exercise's button records, or null while a set lacks a number. */
    openSets: List<LoggedSet>?,
    /** The exercise after this one, or null where the list with Finish is next. */
    next: String?,
    last: List<LoggedSet>,
    increaseWeight: Boolean,
    stepKg: Double?,
    unit: WeightUnit,
    @StringRes error: Int?,
    onSelect: (Int) -> Unit,
    onWeight: (String) -> Unit,
    onReps: (String) -> Unit,
    onSaveStep: (String) -> StepRefusal?,
    onExerciseDone: () -> Unit,
    onSetDone: () -> Unit,
    onNext: () -> Unit,
    onRemove: () -> Unit,
    onAll: () -> Unit,
) {
    val locale = currentLocale()
    val focusManager = LocalFocusManager.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val set = sets[index]
    val weightUnit = stringResource(unit.symbol)
    val configured = exercise.configured
    val openCount = sets.count { it.recorded == null }

    Column(Modifier.fillMaxWidth().testTag("workout_set_page"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            text = exercise.label,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.headlineMedium,
        )

        MomentumTileGrid(items = sets.indices.toList(), columns = sets.size.coerceIn(3, MostTilesInARow)) { at, tile ->
            val done = sets[at].recorded
            val name = stringResource(R.string.activity_gym_set_number, at + 1)
            MomentumChoiceTile(
                label = (at + 1).toString(),
                selected = at == index,
                onClick = { onSelect(at) },
                modifier = tile,
                icon = if (done != null) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                spoken = listOfNotNull(name, done?.let { setsText(listOf(it), unit).resolve() }).joinToString(", "),
                testTag = "workout_${exercise.id}_set_$at",
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (exercise.weighted) Column {
                NumberEntry(
                    value = set.weightText,
                    label = weightUnit,
                    error = if (error == R.string.activity_gym_weight_missing) stringResource(error, weightUnit) else null,
                    lessLabel = R.string.activity_gym_weight_less,
                    moreLabel = R.string.activity_gym_weight_more,
                    onValueChange = onWeight,
                    // An exercise the routine never knew has no step, so its weight is only typed.
                    onStep = stepKg?.let { step -> { direction -> onWeight(steppedNumber(set.weightText, direction * step, locale)) } },
                    imeAction = ImeAction.Next,
                    testTag = "workout_${exercise.id}_weight",
                    index = index,
                )
                val before = (last.getOrNull(index) ?: last.lastOrNull())?.weightKg
                if (stepKg != null) WeightStep(formatMetricNumber(stepKg, locale), weightUnit, onSaveStep, testTag = "workout_${exercise.id}_step") {
                    if (increaseWeight && before != null) IncreaseWeight(
                        before = before,
                        step = stepKg,
                        current = parseMetricNumber(set.weightText),
                        unit = weightUnit,
                        onIncrease = { onWeight(formatMetricNumber(it, locale)) },
                        testTag = "workout_${exercise.id}_increase",
                    )
                }
            }
            NumberEntry(
                value = set.repsText,
                label = configured?.let { pluralStringResource(R.plurals.activity_gym_reps, it.reps.last, repsRange(it.reps)) }
                    ?: stringResource(R.string.activity_gym_reps_field),
                error = if (error == R.string.activity_gym_reps_missing) stringResource(error) else null,
                lessLabel = R.string.activity_gym_reps_less,
                moreLabel = R.string.activity_gym_reps_more,
                onValueChange = onReps,
                onStep = { direction -> onReps(steppedNumber(set.repsText, direction.toDouble(), locale, least = 1.0)) },
                imeAction = ImeAction.Done,
                onDone = { focusManager.clearFocus() },
                testTag = "workout_${exercise.id}_reps",
                index = index,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val numbers = openSets?.takeIf { it.isNotEmpty() }?.let { setsText(it, unit).resolve() }.orEmpty()
                val spokenDone = listOf(pluralStringResource(R.plurals.activity_gym_sets_done, openCount, openCount), numbers).filter { it.isNotEmpty() }.joinToString(", ")
                if (set.recorded == null) MomentumButton(
                    onClick = onExerciseDone,
                    modifier = Modifier.weight(1f),
                    testTag = "workout_exercise_done",
                    faceModifier = Modifier.semantics { contentDescription = spokenDone },
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                    if (openSets != null) {
                        Spacer(Modifier.width(10.dp))
                        MomentumButtonLabel(numbers)
                    }
                } else SpokenButton(
                    spoken = stringResource(R.string.activity_gym_next),
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = onNext,
                    testTag = "workout_next",
                )
                if (set.recorded != null) MomentumRemoveButton(
                    description = stringResource(R.string.activity_gym_set_remove, index + 1),
                    onRemove = onRemove,
                    testTag = "workout_set_remove",
                    resetKey = index,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (set.recorded == null && openCount > 1) SpokenButton(
                    spoken = stringResource(R.string.activity_gym_set_only, index + 1),
                    icon = Icons.Rounded.Check,
                    text = (index + 1).toString(),
                    onClick = onSetDone,
                    variant = MomentumButtonVariant.Secondary,
                    testTag = "workout_set_done",
                )
                SpokenButton(
                    spoken = stringResource(R.string.activity_gym_all_exercises),
                    icon = Icons.AutoMirrored.Rounded.List,
                    onClick = onAll,
                    variant = MomentumButtonVariant.Secondary,
                    testTag = "workout_all_exercises",
                )
            }
            val following = next ?: stringResource(R.string.activity_gym_finish)
            val spokenNext = stringResource(R.string.activity_gym_then, following)
            Row(
                modifier = Modifier.fillMaxWidth().testTag("workout_then").clearAndSetSemantics { contentDescription = spokenNext },
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp), tint = quiet)
                Text(text = following, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge, color = quiet)
            }
            ReservedMessage(
                text = error?.takeUnless { it == R.string.activity_gym_weight_missing || it == R.string.activity_gym_reps_missing }?.let { stringResource(it) },
                testTag = "workout_save_error_${exercise.id}",
            )
        }
    }
}

/** A button that shows an icon, and at most a number, for what it is [spoken] as. */
@Composable
private fun RowScope.SpokenButton(
    spoken: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    text: String? = null,
    variant: MomentumButtonVariant = MomentumButtonVariant.Primary,
) {
    MomentumButton(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        variant = variant,
        testTag = testTag,
        faceModifier = Modifier.semantics { contentDescription = spoken },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        if (text != null) {
            Spacer(Modifier.width(8.dp))
            MomentumButtonLabel(text)
        }
    }
}

/** One of a set's two numbers: typed in the middle, or changed by the buttons beside it where there is a step ([onStep], −1 or 1). */
@Composable
private fun NumberEntry(
    value: String,
    label: String,
    error: String?,
    @StringRes lessLabel: Int,
    @StringRes moreLabel: Int,
    onValueChange: (String) -> Unit,
    onStep: ((Int) -> Unit)?,
    imeAction: ImeAction,
    testTag: String,
    index: Int,
    onDone: (() -> Unit)? = null,
) {
    @Composable
    fun StepButton(direction: Int) {
        val spoken = stringResource(if (direction < 0) lessLabel else moreLabel)
        MomentumButton(
            onClick = { onStep?.invoke(direction) },
            modifier = Modifier.width(StepButtonWidth).heightIn(min = StepButtonHeight),
            variant = MomentumButtonVariant.Secondary,
            testTag = "${testTag}_${if (direction < 0) "down" else "up"}",
            faceModifier = Modifier.semantics { contentDescription = spoken },
            contentPadding = PaddingValues(0.dp),
        ) { Icon(if (direction < 0) Icons.Rounded.Remove else Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(28.dp)) }
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onStep != null) StepButton(-1)
        ProvideTextStyle(MaterialTheme.typography.displaySmall) {
            MomentumTextField(
                value = value,
                onValueChange = onValueChange,
                label = label,
                error = error,
                modifier = Modifier.weight(1f).padding(bottom = 5.dp),
                testTag = "${testTag}_$index",
                textAlign = TextAlign.Center,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
                keyboardActions = if (onDone != null) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
            )
        }
        if (onStep != null) StepButton(1)
    }
}

/**
 * The next weight, offered under the last one: a tap loads it. Once the set holds more than last
 * time, the same place says so with that weight and nothing is left to press.
 */
@Composable
private fun IncreaseWeight(before: Double, step: Double, current: Double?, unit: String, onIncrease: (Double) -> Unit, testTag: String) {
    val locale = currentLocale()
    val raised = current != null && current > before
    val number = formatMetricNumber(if (raised) current else before + step, locale)
    val weight = stringResource(R.string.activity_gym_weight, number, unit)
    val spoken = if (raised) weight else stringResource(R.string.activity_gym_increase_weight, weight)
    MomentumButton(
        onClick = { onIncrease(before + step) },
        colors = IncreaseWeightColors,
        enabled = !raised,
        raised = !raised,
        testTag = testTag,
        faceModifier = Modifier.semantics { contentDescription = spoken },
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(if (raised) Icons.Rounded.Check else Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        MomentumButtonLabel(number)
    }
}

/** What the weight's two buttons add and take, which a tap changes in place, with what else belongs to the weight [beside] it. */
@Composable
private fun WeightStep(step: String, unit: String, onSave: (String) -> StepRefusal?, testTag: String, beside: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val change = stringResource(R.string.core_step_edit)
    MomentumPopOutGroup {
        MomentumStepPopOut(
            open = open,
            onClose = { open = false },
            step = step,
            unit = unit,
            label = stringResource(R.string.measurement_settings_step),
            invalidMessage = stringResource(R.string.activity_settings_step_invalid, unit),
            onSave = onSave,
            testTag = testTag,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) {
                beside()
                MomentumButton(onClick = { open = true }, variant = MomentumButtonVariant.Quiet, testTag = testTag) {
                    MomentumButtonLabel(stringResource(R.string.activity_gym_step, step))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Edit, contentDescription = change, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Every exercise of the workout with what was done of it. A tap opens it, in any order, and Finish ends the workout. */
@Composable
private fun WorkoutOverview(
    exercises: List<SessionExercise>,
    draft: WorkoutDraft,
    unit: WeightUnit,
    @StringRes error: Int?,
    durationField: (@Composable () -> Unit)?,
    onOpen: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    val colors = LocalViewColors.current
    Column(Modifier.fillMaxWidth().testTag("workout_overview"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        exercises.forEachIndexed { index, exercise ->
            val done = draft.recordedSets(exercise.id)
            val asked = exercise.configured
            MomentumNumberCard(
                title = exercise.label,
                value = when {
                    done.isNotEmpty() -> setsText(done, unit).resolve()
                    asked != null -> pluralStringResource(R.plurals.activity_gym_reps, asked.reps.last, repsRange(asked.reps))
                    else -> stringResource(R.string.activity_gym_exercise_not_in_plan)
                },
                onClick = { onOpen(index) },
                testTag = "workout_open_${exercise.id}",
                // One bar for each set, full once it is done.
                picture = { size -> GoalBars(draft.sets(exercise.id).map { if (it.recorded != null) 1f else 0f }, colors, size) },
            )
        }
        durationField?.invoke()
        MomentumButton(
            text = stringResource(R.string.activity_gym_finish),
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth(),
            testTag = "finish_workout",
        )
        ReservedMessage(text = error?.let { stringResource(it) }, testTag = "finish_workout_error")
    }
}

private fun repsRange(reps: IntRange): String = if (reps.first == reps.last) "${reps.first}" else "${reps.first}–${reps.last}"

/** Sets on one line; without a weight the reps are named, since bare numbers say nothing. */
private fun setsText(sets: List<LoggedSet>, unit: WeightUnit): UiText {
    val text = formatExerciseSets(sets, unit)
    return if (sets.any { it.weightKg != null }) text else pluralText(R.plurals.activity_gym_reps, if (sets.size == 1 && sets.single().reps == 1.0) 1 else 2, text)
}

private const val RestAfterRecordingMillis = 700L
private const val MostTilesInARow = 5
private val StepButtonWidth = 76.dp

/** As tall as the field beside it, with the ledge under it. */
private val StepButtonHeight = 81.dp

/**
 * [typed] stored as the step of the routine's exercise [exerciseId] through [store], or why not.
 * The step is a rule of the routine, the same number Settings shows, so it counts for every later
 * workout; it judges no day, so the habit day it is applied on changes nothing.
 */
private fun AppState.savingStep(exerciseId: String, typed: String, store: (AppState) -> Boolean): StepRefusal? {
    val stepKg = ActivitySettingsDraft.typedStepKg(typed) ?: return StepRefusal.Invalid
    val exercise = activity?.routineExercise(exerciseId) ?: return StepRefusal.NotStored
    if (exercise.removed) return StepRefusal.NotStored
    val weight = exercise.weight ?: return StepRefusal.NotStored
    val edit = ActivityEdit.SetExerciseNumbers(exerciseId, exercise.sets, exercise.reps, weight.copy(stepKg = stepKg), exercise.startReps)
    val updated = applyingActivityEdits(listOf(edit), currentHabitDate())
    return if (updated == this || store(updated)) null else StepRefusal.NotStored
}
