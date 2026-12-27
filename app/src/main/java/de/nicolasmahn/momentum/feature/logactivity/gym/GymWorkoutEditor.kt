package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.formatMetricNumber
import de.nicolasmahn.momentum.core.format.formatSignedMetric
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
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumTextField
import de.nicolasmahn.momentum.core.ui.ReportUnsavedWork
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.RepsASet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.routine.SetsAnExercise
import de.nicolasmahn.momentum.feature.settings.ActivitySettingsDraft
import de.nicolasmahn.momentum.feature.settings.NumberStepper
import kotlinx.coroutines.delay

/**
 * [activity]'s workout of [selectedDay], a day of its routine, on [dateKey]: one exercise at a time,
 * with the screen to itself, and behind it the list of all exercises.
 *
 * A new workout opens on its first exercise, a recorded one on the list. One tap records the
 * exercise as its table shows it and goes on to the next one not done, or to the list after the
 * last. Back leads from an exercise to the list, and from there it is the caller's: nothing is
 * left to finish, as every exercise done is stored. Numbers changed but not recorded stay while
 * the workout is open, and [onUnsavedChange] says whether there are any.
 */
@Composable
internal fun GymWorkoutEditor(
    configuration: ActivityConfiguration,
    activity: ListedActivity,
    selectedDay: String,
    dateKey: String,
    state: AppState,
    onStateChange: (AppState) -> Boolean,
    onUnsavedChange: (Boolean) -> Unit,
    /** What the page on screen is called, for the header: the exercise, or the day over its list. */
    onTitleChange: (String) -> Unit,
    /** Another page shows, for whoever scrolls this one. */
    onPageChange: () -> Unit = {},
    /** The field for how long it took, where Activity asks for it. It stands under the list. */
    durationField: (@Composable () -> Unit)? = null,
) {
    val day = activity.day(selectedDay) ?: return
    val focusManager = LocalFocusManager.current
    // As the workout opened: a set recorded meanwhile, or a plan changed elsewhere, moves nothing under the person's hands.
    var exercises by remember(activity.id, day.id, dateKey) { mutableStateOf(state.sessionExercises(activity, day, dateKey)) }
    var opened by remember(activity.id, day.id, dateKey) { mutableStateOf(createDraft(activity, day, exercises, state, dateKey)) }
    // The sets of each exercise whose numbers were changed and not recorded yet.
    var changed by rememberSaveable(activity.id, day.id, dateKey, stateSaver = ChangedSetsSaver) { mutableStateOf(emptyMap()) }
    var place by rememberSaveable(activity.id, day.id, dateKey) {
        mutableIntStateOf(if (state.sessionFor(activity, day, dateKey) == null && exercises.isNotEmpty()) 0 else TheList)
    }
    var editing by remember(place) { mutableStateOf<PlanPart?>(null) }
    var error by remember(activity.id, day.id, dateKey) { mutableStateOf<Int?>(null) }
    // The filled button stays under the thumb while the page changes, so the second tap of a double
    // tap would record an exercise nobody did. It rests for a moment after each use.
    var resting by remember { mutableStateOf(false) }
    LaunchedEffect(resting) {
        if (resting) {
            delay(RestMillis)
            resting = false
        }
    }

    fun draftOf(id: String): ExerciseDraft = opened.getValue(id).let { asOpened -> changed[id]?.let { asOpened.copy(sets = it) } ?: asOpened }

    fun change(id: String, draft: ExerciseDraft) {
        error = null
        changed = if (draft.sets == opened.getValue(id).sets) changed - id else changed + (id to draft.sets)
    }

    fun goTo(next: Int) {
        focusManager.clearFocus()
        error = null
        place = next
        onPageChange()
    }

    ReportUnsavedWork(changed.isNotEmpty(), onUnsavedChange)

    val exercise = exercises.getOrNull(place)
    val title = exercise?.label ?: day.label
    LaunchedEffect(title) { onTitleChange(title) }

    BackHandler(enabled = exercise != null) { if (editing != null) editing = null else goTo(TheList) }

    if (exercise == null) {
        WorkoutOverview(exercises, opened, configuration.weightUnit, durationField, onOpen = ::goTo)
        return
    }

    val draft = draftOf(exercise.id)
    val plan = exercise.changeablePlan

    /** Records the exercise as the table shows it and goes on, or says why it cannot. */
    fun record(onWeightMissing: () -> Unit) {
        if (resting) return
        if (draft.lacksWeight(exercise.weighted)) {
            onWeightMissing()
            error = R.string.activity_gym_weight_missing
            return
        }
        val done = draft.doneSets
        // Unchanged sets are handed over too: the caller may hold minutes that wait for a recorded set.
        val updated = if (done == draft.recorded) state else state.withReplacedWorkoutSets(activity, day, exercise, done, todayKey = dateKey)
        if (!onStateChange(updated)) {
            error = R.string.activity_gym_save_failed
            return
        }
        // Left out altogether, the exercise is still to do, and its wheels stay on none.
        if (done.isNotEmpty()) opened = opened + (exercise.id to ExerciseDraft.of(done, exercise.rows))
        else if (draft.recorded.isNotEmpty()) opened = opened + (exercise.id to draft.copy(recorded = emptyList()))
        changed = changed - exercise.id
        resting = true
        goTo((place + 1..exercises.lastIndex).firstOrNull { opened.getValue(exercises[it].id).recorded.isEmpty() } ?: TheList)
    }

    /** Stores [numbers] as the plan's for this exercise, for every later workout, and shows them here. */
    fun savePlan(numbers: RoutineExercise): Boolean {
        val stored = state.withPlan(numbers) ?: return false
        if (stored != state && !onStateChange(stored)) return false
        val rows = maxOf(numbers.sets, draft.recorded.size)
        val shown = draft.withRows(rows)
        exercises = exercises.map { if (it.id == exercise.id) it.copy(rows = rows, configured = numbers) else it }
        opened = opened + (exercise.id to opened.getValue(exercise.id).withRows(rows))
        change(exercise.id, shown)
        return true
    }

    fun closePlan() {
        focusManager.clearFocus()
        editing = null
        resting = true
    }

    key(exercise.id) {
        when (editing) {
            PlanPart.Weight -> WeightEditor(
                weightKg = draft.weightKg,
                plan = plan,
                unit = stringResource(configuration.weightUnit.symbol),
                testTag = "workout_${exercise.id}",
                onSave = { kg, stepKg ->
                    val numbers = plan?.weight?.let { plan.copy(weight = it.copy(stepKg = stepKg)) }
                    val stored = numbers == null || numbers == plan || savePlan(numbers)
                    if (stored) {
                        if (kg != null && kg != draft.weightKg) change(exercise.id, draftOf(exercise.id).withWeight(kg))
                        closePlan()
                    }
                    stored
                },
            )
            PlanPart.Reps -> RepsEditor(plan = requireNotNull(plan), testTag = "workout_${exercise.id}", onSave = { numbers -> savePlan(numbers).also { if (it) closePlan() } })
            null -> ExercisePage(
                exercise = exercise,
                draft = draft,
                last = remember(state.sessions, exercises, dateKey) { lastSets(state, exercises, dateKey) }.getValue(exercise.id),
                increaseWeight = remember(state.sessions, exercises, dateKey) {
                    latestWorkoutSummaries(state.copy(sessions = state.sessions.filter { it.dateKey < dateKey }), exercises)
                }.let { shouldIncreaseWeight(it[exercise.id], exercise) },
                unit = configuration.weightUnit,
                error = error,
                onChange = { change(exercise.id, it) },
                onEdit = {
                    error = null
                    editing = it
                },
                onDone = ::record,
            )
        }
    }
}

/** What the plan asks of the exercise, where the workout may change it: not of one removed from the plan or never in it. */
private val SessionExercise.changeablePlan: RoutineExercise? get() = configured?.takeUnless { it.removed }

/** The list's place, before the first exercise. */
private const val TheList = -1

private enum class PlanPart { Weight, Reps }

/** Changed sets as text, so what a person dialled outlives the activity. */
private val ChangedSetsSaver = listSaver<Map<String, List<SetDraft>>, String>(
    save = { changed -> changed.flatMap { (id, sets) -> listOf(id, sets.joinToString(";") { "${it.weightKg ?: ""}|${it.reps}" }) } },
    restore = { saved ->
        saved.chunked(2).associate { (id, sets) ->
            id to sets.split(";").map { set -> set.split("|").let { (weight, reps) -> SetDraft(weight.toDoubleOrNull(), reps.toDouble()) } }
        }
    },
)

/** One exercise: its table, what of the plan can be changed here, and the one button that records it. */
@Composable
private fun ExercisePage(
    exercise: SessionExercise,
    draft: ExerciseDraft,
    last: List<LoggedSet>,
    increaseWeight: Boolean,
    unit: WeightUnit,
    @StringRes error: Int?,
    onChange: (ExerciseDraft) -> Unit,
    onEdit: (PlanPart) -> Unit,
    onDone: (onWeightMissing: () -> Unit) -> Unit,
) {
    val locale = currentLocale()
    val symbol = stringResource(unit.symbol)
    val plan = exercise.changeablePlan
    // A weight never chosen is the one number that has to be, so it is the first asked for.
    var open by remember { mutableIntStateOf(if (draft.lacksWeight(exercise.weighted)) WeightColumn else 0) }

    @Composable
    fun inUnit(kg: Double) = stringResource(R.string.activity_gym_weight, formatMetricNumber(kg, locale), symbol)
    fun number(value: Double) = formatMetricNumber(value, locale)

    val stepKg = plan?.weight?.stepKg ?: StepOutsideThePlan
    val lastKg = last.firstOrNull()?.weightKg
    val nextKg = lastKg?.takeIf { increaseWeight }?.let { steppedWeight(it, stepKg, 1) }
    // The wheel keeps the numbers it opened with, or they would move under a finger turning it.
    val aroundKg = remember(stepKg) { draft.weightKg ?: 0.0 }
    val weights = remember(aroundKg, stepKg, nextKg) { wheelWeights(aroundKg, stepKg, nextKg) }

    Column(Modifier.fillMaxWidth().testTag("workout_exercise_page"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SetTable(
            weight = if (!exercise.weighted) null else WheelColumn(
                header = symbol,
                spoken = stringResource(R.string.activity_gym_weight_column),
                spokenValue = draft.weightKg?.let { inUnit(it) } ?: stringResource(R.string.activity_gym_weight_missing),
                values = weights,
                value = draft.weightKg,
                text = ::number,
                note = draft.weightKg?.let { kg -> lastKg?.takeIf { it != kg }?.let { formatSignedMetric(kg - it, locale) } },
                testTag = "workout_${exercise.id}_weight",
                onValue = { onChange(draft.withWeight(it)) },
                hint = nextKg?.takeIf { next -> draft.weightKg.let { it == null || it < next } },
                spokenHint = nextKg?.let { stringResource(R.string.activity_gym_increase_weight, inUnit(it)) },
            ),
            sets = draft.sets.mapIndexed { index, set ->
                val before = last.getOrNull(index)?.reps
                WheelColumn(
                    header = (index + 1).toString(),
                    spoken = stringResource(R.string.activity_gym_set_number, index + 1),
                    spokenValue = if (set.reps == 0.0) stringResource(R.string.activity_gym_set_left_out) else repsText(number(set.reps), one = set.reps == 1.0),
                    values = remember(index) { wheelReps(RepsASet.last, set.reps) },
                    value = set.reps,
                    text = { if (it == 0.0) NoNumber else number(it) },
                    note = when {
                        set.reps == 0.0 -> null
                        // Recorded with a weight of its own, which the table's one column cannot show.
                        exercise.weighted && set.weightKg != null && set.weightKg != draft.weightKg -> inUnit(set.weightKg)
                        before != null && before != set.reps -> formatSignedMetric(set.reps - before, locale)
                        else -> null
                    },
                    testTag = "workout_${exercise.id}_reps_$index",
                    onValue = { onChange(draft.withReps(index, it)) },
                    aimedFor = { plan != null && it >= plan.reps.first && it <= plan.reps.last },
                )
            },
            open = open,
            onOpen = { open = it },
        )

        // One above the other where large text leaves no room for both.
        BoxWithConstraints {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                maxItemsInEachRow = if (maxWidth < 280.dp * LocalDensity.current.fontScale) 1 else 2,
            ) {
                if (exercise.weighted) EditButton(
                    text = if (plan != null) stringResource(R.string.activity_gym_step, inUnit(stepKg)) else symbol,
                    spoken = stringResource(R.string.activity_gym_edit_weight),
                    testTag = "workout_${exercise.id}_edit_weight",
                    onClick = { onEdit(PlanPart.Weight) },
                )
                if (plan != null) EditButton(
                    text = repsText(plan.reps.asText(), one = false),
                    spoken = stringResource(R.string.activity_gym_edit_reps),
                    testTag = "workout_${exercise.id}_edit_reps",
                    onClick = { onEdit(PlanPart.Reps) },
                )
            }
        }

        FinishedButton("workout_exercise_done") { onDone { open = WeightColumn } }
        ReservedMessage(text = error?.let { stringResource(it) }, testTag = "workout_error")
    }
}

@Composable
private fun FinishedButton(testTag: String, onClick: () -> Unit) =
    MomentumButton(text = stringResource(R.string.activity_gym_finished), onClick = onClick, modifier = Modifier.fillMaxWidth(), testTag = testTag)

/** What the plan says now, on the button that changes it. */
@Composable
private fun RowScope.EditButton(text: String, spoken: String, testTag: String, onClick: () -> Unit) {
    MomentumButton(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        variant = MomentumButtonVariant.Secondary,
        testTag = testTag,
        faceModifier = Modifier.semantics { contentDescription = "$spoken, $text" },
    ) {
        MomentumButtonLabel(text)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

/**
 * The weight typed, for one the wheel is far from or steps over, and the step the wheel turns by,
 * which is the plan's. [onSave] answers whether the plan took it.
 */
@Composable
private fun WeightEditor(weightKg: Double?, plan: RoutineExercise?, unit: String, testTag: String, onSave: (weightKg: Double?, stepKg: Double) -> Boolean) {
    val locale = currentLocale()
    val shownWeight = weightKg?.let { formatMetricNumber(it, locale) }.orEmpty()
    val shownStep = plan?.weight?.let { formatMetricNumber(it.stepKg, locale) }
    var weight by rememberSaveable { mutableStateOf(shownWeight) }
    var step by rememberSaveable { mutableStateOf(shownStep.orEmpty()) }
    var refused by remember { mutableStateOf(false) }
    // A number left as it was shown stays exactly that number, though the field shows it rounded.
    val typedWeight = if (weight == shownWeight) weightKg else parseMetricNumber(weight)
    val typedStep = if (plan?.weight == null) StepOutsideThePlan else if (step == shownStep) plan.weight.stepKg else ActivitySettingsDraft.typedStepKg(step)
    val weightRefused = typedWeight == null && weight.isNotBlank()
    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MomentumTextField(
            value = weight,
            onValueChange = { weight = it },
            label = stringResource(R.string.activity_gym_weight_in, unit),
            error = if (weightRefused) stringResource(R.string.activity_gym_weight_invalid) else null,
            modifier = Modifier.fillMaxWidth(),
            testTag = "${testTag}_weight_field",
            keyboardOptions = decimal,
        )
        if (shownStep != null) MomentumTextField(
            value = step,
            onValueChange = { step = it },
            label = stringResource(R.string.activity_gym_step_in, unit),
            error = if (typedStep == null) stringResource(R.string.activity_settings_step_invalid, unit) else null,
            modifier = Modifier.fillMaxWidth(),
            testTag = "${testTag}_step_field",
            keyboardOptions = decimal,
        )
        FinishedButton("workout_edit_done") { if (!weightRefused && typedStep != null) refused = !onSave(typedWeight, typedStep) }
        ReservedMessage(text = if (refused) stringResource(R.string.activity_gym_save_failed) else null, testTag = "workout_error")
    }
}

/** How many sets the plan asks for and the reps each aims for. [onSave] answers whether the plan took them. */
@Composable
private fun RepsEditor(plan: RoutineExercise, testTag: String, onSave: (RoutineExercise) -> Boolean) {
    var sets by rememberSaveable { mutableIntStateOf(plan.sets) }
    var from by rememberSaveable { mutableIntStateOf(plan.reps.first) }
    var to by rememberSaveable { mutableIntStateOf(plan.reps.last) }
    var refused by remember { mutableStateOf(false) }

    @Composable
    fun Stepper(@StringRes label: Int, value: Int, range: IntRange, tag: String, onChange: (Int) -> Unit) =
        NumberStepper(label = stringResource(label), value = value, range = range, valueText = value.toString(), testTag = "${testTag}_$tag", onChange = { onChange(it); true })
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Stepper(R.string.activity_settings_sets, sets, SetsAnExercise, "sets") { sets = it }
        Stepper(R.string.activity_settings_reps_from, from, RepsASet.first..to, "reps_from") { from = it }
        Stepper(R.string.activity_settings_reps_to, to, from..RepsASet.last, "reps_to") { to = it }
        FinishedButton("workout_edit_done") { refused = !onSave(plan.copy(sets = sets, reps = from..to)) }
        ReservedMessage(text = if (refused) stringResource(R.string.activity_gym_save_failed) else null, testTag = "workout_error")
    }
}

/** Every exercise of the workout with what is recorded of it. A tap opens it, in any order. */
@Composable
private fun WorkoutOverview(
    exercises: List<SessionExercise>,
    opened: Map<String, ExerciseDraft>,
    unit: WeightUnit,
    durationField: (@Composable () -> Unit)?,
    onOpen: (Int) -> Unit,
) {
    val colors = LocalViewColors.current
    Column(Modifier.fillMaxWidth().testTag("workout_overview"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        exercises.forEachIndexed { index, exercise ->
            val draft = opened.getValue(exercise.id)
            val plan = exercise.configured
            MomentumNumberCard(
                title = exercise.label,
                value = when {
                    draft.recorded.isNotEmpty() -> setsText(draft.recorded, unit).resolve()
                    plan != null -> repsText(plan.reps.asText(), one = false)
                    else -> stringResource(R.string.activity_gym_exercise_not_in_plan)
                },
                onClick = { onOpen(index) },
                testTag = "workout_open_${exercise.id}",
                // One bar for each set, full once it is recorded.
                picture = { size -> GoalBars(draft.sets.indices.map { if (it < draft.recorded.size) 1f else 0f }, colors, size) },
            )
        }
        durationField?.invoke()
    }
}

@Composable
private fun repsText(reps: String, one: Boolean): String = pluralStringResource(R.plurals.activity_gym_reps, if (one) 1 else 2, reps)

private fun IntRange.asText(): String = if (first == last) "$first" else "$first–$last"

/** Sets on one line; without a weight the reps are named, since bare numbers say nothing. */
private fun setsText(sets: List<LoggedSet>, unit: WeightUnit): UiText {
    val text = formatExerciseSets(sets, unit)
    return if (sets.any { it.weightKg != null }) text else pluralText(R.plurals.activity_gym_reps, if (sets.size == 1 && sets.single().reps == 1.0) 1 else 2, text)
}

private const val RestMillis = 700L

/** What the wheel turns by for an exercise the routine never knew, which has no step of its own. */
private const val StepOutsideThePlan = 2.5

/**
 * This state with [numbers] as what the routine asks of that exercise, or null where it cannot be
 * changed. They are rules of the routine, the same Settings shows, so they count for every later
 * workout; they judge no day, so the habit day they are applied on changes nothing.
 */
private fun AppState.withPlan(numbers: RoutineExercise): AppState? {
    val stored = activity?.routineExercise(numbers.id)?.takeUnless { it.removed } ?: return null
    if (stored == numbers) return this
    return applyingActivityEdits(listOf(ActivityEdit.SetExerciseNumbers(numbers.id, numbers.sets, numbers.reps, numbers.weight, numbers.startReps)), currentHabitDate())
}
