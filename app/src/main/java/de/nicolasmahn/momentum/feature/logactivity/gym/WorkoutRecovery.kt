package de.nicolasmahn.momentum.feature.logactivity.gym

import android.content.Context
import androidx.core.content.edit
import de.nicolasmahn.momentum.core.time.nowMillis
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.persistence.json.array
import de.nicolasmahn.momentum.persistence.json.decimalNumber
import de.nicolasmahn.momentum.persistence.json.objects
import de.nicolasmahn.momentum.persistence.json.optLongOrNull
import de.nicolasmahn.momentum.persistence.json.parseObject
import de.nicolasmahn.momentum.persistence.json.putOptional
import de.nicolasmahn.momentum.persistence.json.recordDateKey
import de.nicolasmahn.momentum.persistence.json.text
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration

/**
 * Removing the task also removes Android's saved instance state. Keep just the open editor on
 * this phone, outside records and backups, as with a running timer. Only a recent interruption
 * takes over an ordinary launch. Its age is independent of the date being edited.
 */
internal class WorkoutRecovery(context: Context, private val now: () -> Long = ::nowMillis) {
    private val preferences = context.applicationContext.getSharedPreferences("workout_runtime", Context.MODE_PRIVATE)

    fun read(state: AppState, recentOnly: Boolean = false): OpenWorkout? = runCatching {
        if (recentOnly && now() - preferences.getLong("when", 0) !in 0..ResumeWindowMillis) return null
        preferences.getString("draft", null)?.let { state.restoreWorkout(it) }
    }.getOrNull()

    fun write(snapshot: String) = preferences.edit {
        putString("draft", snapshot)
        putLong("when", now())
    }

    fun clear() = preferences.edit { clear() }
}

private val ResumeWindowMillis = Duration.ofHours(6).toMillis()

/** The same small snapshot serves both Android recreation and a fresh launch. */
internal fun OpenWorkout.snapshot(): String = JSONObject()
    .put("activity", activity.id)
    .put("day", day.id)
    .put("dateKey", dateKey)
    .putOptional("session", session?.id)
    .putOptional("timestamp", session?.timestampMillis)
    .putOptional("minutes", session?.durationMinutes)
    .put("duration", durationText)
    .put("recordedChanges", recordedChanges)
    .putOptional("exercise", exerciseId)
    .put("columns", JSONObject(columns))
    .putOptional("editing", when (val edit = editing) {
        is ExerciseEdit.Weight -> JSONObject().put("part", "weight").putOptional("weight", edit.weight).putOptional("step", edit.step)
        is ExerciseEdit.Reps -> JSONObject().put("part", "reps").put("sets", edit.sets).put("from", edit.reps.first).put("to", edit.reps.last)
        null -> null
    })
    .put("changes", JSONObject().apply {
        changedSets.forEach { (id, sets) ->
            put(id, JSONArray().apply {
                sets.forEach { set -> put(JSONObject().putOptional("kg", set.weightKg).put("reps", set.reps)) }
            })
        }
    })
    .toString()

/** A missing plan, a different recording or damaged temporary data must never block startup. */
internal fun AppState.restoreWorkout(snapshot: String): OpenWorkout? = runCatching {
    val saved = parseObject(snapshot)
    val dateKey = saved.recordDateKey()
    val activity = this.activity?.activity(saved.text("activity"))?.takeUnless { it.removed } ?: return null
    val day = activity.day(saved.text("day"))?.takeUnless { it.removed } ?: return null
    val session = sessionFor(activity, day, dateKey)
    if (session?.id != saved.opt("session") || session?.timestampMillis != saved.optLongOrNull("timestamp") ||
        session?.durationMinutes != saved.opt("minutes")) return null

    val exercises = sessionExercises(activity, day, dateKey).associateBy { it.id }
    val selected = exercises[saved.opt("exercise") as? String]
    val columns = saved.getJSONObject("columns")
    val changes = saved.getJSONObject("changes")
    val changedSets = changes.keys().asSequence().associateWith { id ->
        val exercise = exercises.getValue(id)
        val sets = changes.array(id).objects()
        require(sets.size == exercise.rows)
        val draft = sets.map { set ->
            val kg = set.opt("kg")?.let(::decimalNumber)
            val reps = decimalNumber(set.get("reps"))
            require((kg == null || kg.isFinite()) && reps.isFinite() && reps >= 0)
            SetDraft(kg, reps)
        }
        // A plan may drop the weight column while a draft waits. A weight nobody can see
        // may only be one the recorded exercise already had.
        if (!exercise.weighted && draft.any { it.weightKg != null }) {
            val original = createDraft(activity, day, listOf(exercise), this, dateKey).getValue(id)
            require(draft.map { it.weightKg } == original.sets.map { it.weightKg })
        }
        draft
    }
    OpenWorkout(
        activity = activity,
        day = day,
        dateKey = dateKey,
        session = session,
        exerciseId = selected?.id,
        columns = columns.keys().asSequence().filter(exercises::containsKey).associateWith { columns.getInt(it) },
        editing = selected?.let { saved.optJSONObject("editing")?.editFor(it) },
        changedSets = changedSets,
        durationText = saved.text("duration"),
        recordedChanges = saved.getBoolean("recordedChanges"),
    )
}.getOrNull()

private fun JSONObject.editFor(exercise: SessionExercise): ExerciseEdit? = when (text("part")) {
    "weight" -> if (exercise.weighted) ExerciseEdit.Weight(opt("weight") as? String, opt("step") as? String) else null
    "reps" -> if (exercise.configured?.removed == false) ExerciseEdit.Reps(getInt("sets"), getInt("from")..getInt("to")) else null
    else -> null
}
