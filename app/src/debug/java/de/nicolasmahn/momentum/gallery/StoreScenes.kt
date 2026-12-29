package de.nicolasmahn.momentum.gallery

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityLabels
import de.nicolasmahn.momentum.domain.activity.BoulderingActivityId
import de.nicolasmahn.momentum.domain.activity.EnglishActivityLabels
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.defaultActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.JoggingActivityId
import de.nicolasmahn.momentum.domain.activity.routine.GymLabels
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.DayRecord
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.rulesOn
import de.nicolasmahn.momentum.domain.checklist.setDayRecord
import de.nicolasmahn.momentum.domain.checklist.ticks
import de.nicolasmahn.momentum.domain.measurement.MeasurementBank
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.TrackerMoPolicy
import de.nicolasmahn.momentum.domain.mo.moMood
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.time.DefaultWeeklyGoalMinutes
import de.nicolasmahn.momentum.domain.time.addTimeMinutes
import de.nicolasmahn.momentum.feature.logactivity.RecordActivityResult
import de.nicolasmahn.momentum.feature.logactivity.gym.planned
import de.nicolasmahn.momentum.feature.logactivity.gym.withSavedWorkoutSet
import de.nicolasmahn.momentum.feature.logactivity.recordActivity
import de.nicolasmahn.momentum.feature.measurement.replaceMeasurementDay
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.round
import kotlin.random.Random

/** The moments the pictures on Google Play show, each a history that leaves Mo in that state today. */
internal enum class StoreScene(val title: String) {
    Hot("Store picture: Mo is hot"),
    Cold("Store picture: Mo is cold"),
    Forgiven("Store picture: a freeze saved yesterday"),
}

/** What the pictures leave out: the made-up person tracks no substances. */
internal val StoreVisibility = FeatureVisibilitySettings(disabledFeatures = setOf(DashboardFeature.Substances))

private const val StoreHistoryDayCount = 75
private const val MorningsId = "chk_store_mornings"

private val GermanExerciseNames = mapOf(
    "bench_press" to "Bankdrücken", "back_squat" to "Kniebeugen", "row" to "Rudern", "lateral_raises" to "Seitheben",
    "triceps_pushdowns" to "Trizepsdrücken", "pull_ups" to "Klimmzüge", "dips" to "Dips", "bulgarian_split_squat" to "Bulgarische Kniebeugen",
    "preacher_hammer_curls" to "Hammercurls", "barbell_deadlift" to "Kreuzheben", "overhead_press" to "Schulterdrücken",
    "face_pulls" to "Face Pulls", "hamstrings" to "Beinbeuger",
)

/** The words of the made-up setup, in the language the pictures are taken in. */
internal data class StoreWords(val mornings: String, val items: List<String>, val weight: String, val reading: String, val activity: ActivityLabels) {
    companion object {
        val English = StoreWords("Mornings", listOf("Brush teeth", "Stretch", "Vitamins"), "Weight", "Reading", EnglishActivityLabels)
        val German = StoreWords("Morgens", listOf("Zähne putzen", "Dehnen", "Vitamine"), "Gewicht", "Lesen", ActivityLabels(
            activity = "Aktivität", bouldering = "Bouldern", cycling = "Radfahren", jogging = "Laufen",
            gym = GymLabels(gym = "Krafttraining", dayA = "Tag A", dayB = "Tag B", dayC = "Tag C", exercise = GermanExerciseNames::getValue),
        ))
    }
}

internal fun storeHistory(todayKey: String, scene: StoreScene, words: StoreWords): AppState = when (scene) {
    StoreScene.Hot -> storeHistory(todayKey, words, emptyDays = emptySet())
    // What a missed day costs depends on its weekday, so the days are left empty until he is cold.
    StoreScene.Cold -> (1..StoreHistoryDayCount).asSequence()
        .map { storeHistory(todayKey, words, emptyDays = (0 until it).toSet()) }
        .first { moMood(it, StoreVisibility, LocalDate.parse(todayKey)).state == MoState.Cold }
    // The earlier missed day uses up the token every bank starts with, so yesterday costs a freeze.
    StoreScene.Forgiven -> storeHistory(todayKey, words, emptyDays = setOf(0, 1, 20))
}

/**
 * A person who keeps a small, ordinary setup, except on [emptyDays], counted back from today. The
 * banks fill so slowly that a freeze, not a token, saves a missed day.
 */
private fun storeHistory(todayKey: String, words: StoreWords, emptyDays: Set<Int>): AppState {
    val clock = DemoDayClock(todayKey)
    val random = Random(seed = 5)
    val slowBank = ChecklistRewards(maxPasses = 1, everyKeptDays = StoreHistoryDayCount * 2)
    val mornings = ChecklistConfiguration(
        id = MorningsId,
        label = words.mornings,
        icon = ViewIcon.Sun,
        hue = ViewHue.Teal,
        mo = TrackerMoPolicy(enabled = true),
        checkpoints = listOf(Checkpoint("morning", CheckpointTime.AfterWake(30), remind = false)),
        rewards = slowBank,
        items = words.items.mapIndexed { index, label -> ChecklistItem("itm_store_$index", label) },
    )
    val weight = sampleWeightMeasurement(words.weight).copy(rewards = MeasurementBank.Standard(slowBank))
    val activity = defaultActivityConfiguration(words.activity)
    val gym = requireNotNull(activity.activity(GymActivityId))
    val routine = requireNotNull(gym.routine)
    var state = AppState(checklists = listOf(mornings), measurements = listOf(weight), time = listOf(sampleReadingTime(words.reading)), activity = activity)
    var sessions = 0
    for (daysAgo in (StoreHistoryDayCount - 1) downTo 0) {
        if (daysAgo in emptyDays) continue
        val dateKey = clock.dateKey(daysAgo)
        state = setDayRecord(state, mornings, dateKey, DayRecord(mornings.rulesOn(LocalDate.parse(dateKey)).ticks), clock.millis(daysAgo, 7))
        val trend = 75.8 - 2.4 * (StoreHistoryDayCount - daysAgo) / StoreHistoryDayCount
        state = replaceMeasurementDay(state, weight.id, dateKey, clock.millis(daysAgo, 7), round((trend + random.nextDouble(-0.45, 0.45)) * 10) / 10)
        // The history can start late in a week, whose goal it still has to reach.
        val minutes = if (daysAgo == StoreHistoryDayCount - 1) DefaultWeeklyGoalMinutes else listOf(15, 20, 25, 30).random(random)
        state = state.copy(timeLogs = addTimeMinutes(state.timeLogs, DemoReadingId, dateKey, minutes, clock.millis(daysAgo, 21)))
        val sport = when (clock.dayOfWeek(daysAgo)) {
            DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY -> null
            DayOfWeek.TUESDAY, DayOfWeek.THURSDAY -> JoggingActivityId to random.nextInt(28, 47)
            DayOfWeek.SATURDAY -> BoulderingActivityId to random.nextInt(80, 120)
            // A day of rest, but today counts toward the streak only with something recorded.
            DayOfWeek.SUNDAY -> if (daysAgo == 0) JoggingActivityId to random.nextInt(28, 47) else continue
        }
        if (sport != null) {
            val result = recordActivity(
                state, requireNotNull(activity.activity(sport.first)).label, dateKey, durationMinutes = sport.second, notes = null,
                newEntryId = "store-$dateKey", timestampMillis = clock.millis(daysAgo, 18),
            )
            state = (result as RecordActivityResult.Success).state
            continue
        }
        val day = routine.retainedDays[sessions % routine.retainedDays.size]
        val block = sessions++ / 6
        day.retainedExercises.forEach { exercise ->
            val start = requireNotNull(exercise.weight)
            repeat(exercise.sets) { index ->
                val set = LoggedSet(requireNotNull(start.startKg) + block * start.stepKg, random.nextInt(exercise.reps.first, exercise.reps.last + 1).toDouble())
                state = state.withSavedWorkoutSet(gym, day, exercise.planned, index, set, todayKey = dateKey, timestampMillis = clock.millis(daysAgo, 18))
            }
        }
    }
    return state
}
