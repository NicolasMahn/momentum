package de.nicolasmahn.momentum.app

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.feature.statistics.StatisticsPage

/**
 * The places a person came through to the open page of Statistics, oldest first. Its pages are
 * reached from the list, from a view's own screen and from one another, so Back retraces the way
 * instead of following a fixed parent. Everywhere else the trail is empty.
 */
internal data class StatisticsTrail(val places: List<NavigationTarget> = emptyList()) {
    /** The trail once the app is at [to], having been at [from]. */
    fun going(from: NavigationTarget, to: NavigationTarget): StatisticsTrail {
        val seen = places.indexOfLast { it.isAt(to) }
        return when {
            seen >= 0 -> StatisticsTrail(places.take(seen))
            to.isAt(from) -> this
            to.normalized().statisticsPage == null -> StatisticsTrail()
            else -> StatisticsTrail(places + from)
        }
    }

    /** Where Back leads: the last place that still opens, else the list of statistics. */
    fun back(opens: (NavigationTarget) -> Boolean): NavigationTarget =
        places.lastOrNull(opens) ?: NavigationTarget(AppDestination.Statistics)

    companion object {
        val Saver: Saver<StatisticsTrail, Any> = listSaver(
            save = { trail ->
                trail.places.flatMap { place ->
                    listOf(place.screen.name, place.tracker?.type?.value.orEmpty(), place.tracker?.id.orEmpty(), place.statisticsPage?.key.orEmpty(), place.loggedDateKey.orEmpty())
                }
            },
            restore = { values ->
                StatisticsTrail(
                    values.chunked(SavedPlaceSize).map { (screen, trackerType, trackerId, page, dateKey) ->
                        NavigationTarget(
                            AppDestination.Home,
                            tracker = if (trackerType.isEmpty() || trackerId.isEmpty()) null else TrackerRef(TrackerTypeId(trackerType), trackerId),
                            statisticsPage = page.ifEmpty { null }?.let(StatisticsPage::fromKey),
                            loggedDateKey = dateKey.ifEmpty { null },
                        ).atSavedScreen(screen)
                    },
                )
            },
        )

        private const val SavedPlaceSize = 5
    }
}
