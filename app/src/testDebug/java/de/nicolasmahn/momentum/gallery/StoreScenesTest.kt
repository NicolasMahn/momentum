package de.nicolasmahn.momentum.gallery

import de.nicolasmahn.momentum.domain.mo.MoDayMark
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.moMood
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The store's pictures can be taken on any day: what a day costs depends on its weekday, what they show must not. */
class StoreScenesTest {
    private fun everyWeekday(scene: StoreScene, shown: (MoMood) -> Any) = List(7) { LocalDate.of(2026, 12, 28).plusDays(it.toLong()) }
        .associate { today -> today.dayOfWeek to shown(moMood(storeHistory(today.toString(), scene, StoreWords.English), StoreVisibility, today)) }

    private fun assertEveryWeekday(expected: Any, shown: Map<*, Any>) = assertEquals(shown.mapValues { expected }, shown)

    @Test
    fun hotShowsAnUnbrokenStreak() = assertEveryWeekday(MoState.Blazing to 75, everyWeekday(StoreScene.Hot) { it.state to it.streak.days })

    @Test
    fun coldShowsHimCold() = assertEveryWeekday(MoState.Cold, everyWeekday(StoreScene.Cold) { it.state })

    @Test
    fun forgivenShowsAFreezeThatSavedYesterday() = assertEveryWeekday(
        MoDayMark.Frozen to 72,
        everyWeekday(StoreScene.Forgiven) { mood -> mood.streak.history.last { it.mark != MoDayMark.Open }.mark to mood.streak.days },
    )
}
