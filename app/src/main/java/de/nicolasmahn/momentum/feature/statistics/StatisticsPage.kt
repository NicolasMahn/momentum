package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import java.net.URLDecoder
import java.net.URLEncoder

/** A page below Statistics, each about one thing a person looks at on its own. */
internal sealed interface StatisticsPage {
    /** What one view's records say. */
    data class View(val ref: TrackerRef) : StatisticsPage

    /** One activity over time: jogging, or the gym. */
    data class Activity(val activityId: String) : StatisticsPage

    /** One recorded route, as it was and beside the one before it. */
    data class Recording(
        val entryId: String,
        /** Whether it was opened by finishing the recording, which the page then lets a person close with Done. */
        val justFinished: Boolean = false,
    ) : StatisticsPage

    /** One workout of a routine, exercise by exercise beside the one before it. */
    data class Workout(
        val sessionId: String,
        /** As for a [Recording]: whether finishing the workout opened it. */
        val justFinished: Boolean = false,
    ) : StatisticsPage

    /** The page as saved state holds it, which [fromKey] reads back. */
    val key: String
        get() = when (this) {
            is View -> listOf(ViewKey, ref.type.value, ref.id)
            is Activity -> listOf(ActivityKey, activityId)
            is Recording -> listOf(if (justFinished) FinishedKey else RecordingKey, entryId)
            is Workout -> listOf(if (justFinished) FinishedWorkoutKey else WorkoutKey, sessionId)
        }.joinToString("/") { URLEncoder.encode(it, "UTF-8") }

    companion object {
        /** The page a key names, or null for one no version ever wrote. */
        fun fromKey(key: String): StatisticsPage? {
            val parts = runCatching { key.split("/").map { URLDecoder.decode(it, "UTF-8") } }.getOrNull() ?: return null
            return when (parts.first() to parts.size) {
                ViewKey to 3 -> runCatching { View(TrackerRef(TrackerTypeId(parts[1]), parts[2])) }.getOrNull()
                ActivityKey to 2 -> Activity(parts[1])
                RecordingKey to 2 -> Recording(parts[1])
                FinishedKey to 2 -> Recording(parts[1], justFinished = true)
                WorkoutKey to 2 -> Workout(parts[1])
                FinishedWorkoutKey to 2 -> Workout(parts[1], justFinished = true)
                else -> null
            }
        }

        private const val ViewKey = "view"
        private const val ActivityKey = "activity"
        private const val RecordingKey = "recording"
        private const val FinishedKey = "finished"
        private const val WorkoutKey = "workout"
        private const val FinishedWorkoutKey = "finished_workout"
    }
}
