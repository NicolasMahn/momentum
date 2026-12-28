package de.nicolasmahn.momentum.gallery

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.mo.MoLevel
import de.nicolasmahn.momentum.domain.mo.MoLevelArrival
import de.nicolasmahn.momentum.domain.mo.MoNeglect
import de.nicolasmahn.momentum.domain.mo.MoProp
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.Mo
import de.nicolasmahn.momentum.feature.mo.MoAtHisBest
import de.nicolasmahn.momentum.feature.mo.MoLevelTakeover
import de.nicolasmahn.momentum.feature.mo.MoLook
import de.nicolasmahn.momentum.feature.mo.MoNeglectedDrawing
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import java.time.LocalDate

/** Where Mo is tried on a phone, alone on the whole window, so that nothing beside him costs a frame. */
internal enum class MoPage(val title: String) {
    Acts("Mo · Act by act"),
    Levels("Mo · Level by level"),
}

@Composable
internal fun MoPageScreen(page: MoPage) = when (page) {
    MoPage.Acts -> MoActByAct()
    MoPage.Levels -> MoLevelByLevel()
}

/** One thing he can be seen as: an act, or a look he has without one. */
private class MoTurn(val group: String, val id: String, val states: List<MoState>, val look: (state: MoState, day: Int) -> MoLook)

private val MoTurns: List<MoTurn> = buildList {
    fun plain(id: String, states: List<MoState> = MoState.entries.reversed(), look: (MoState) -> MoLook) = add(MoTurn("Without an act", id, states) { state, _ -> look(state) })
    val burning = listOf(MoState.Blazing, MoState.Steady, MoState.Dimming)
    plain("as he is") { MoLook(it) }
    plain("angry", burning) { MoLook(it, angry = true) }
    plain("frozen", MoState.entries.reversed() - MoState.Husk) { MoLook(it, frozen = true) }
    plain("at his best", burning - MoState.Dimming) { MoLook(it, thriving = MoAtHisBest.thriving) }
    MoNeglect.entries.forEach { neglect ->
        plain("teeth, ${neglect.name}", MoState.entries.reversed() - MoState.Husk) { MoLook(it, neglect = listOf(MoNeglectedDrawing(MoProp.LostTeeth, neglect))) }
    }
    MoActBook.sortedWith(compareBy({ it.occasion }, { it.id })).forEach { act ->
        add(MoTurn(act.occasion.name, act.id, act.states()) { state, day -> MoActMoment(state, seed = day, seconds = 0f).look(act) })
    }
}

/**
 * Every act there is, one after the other. The upper row jumps to the first act of an occasion, the lower one chooses among the
 * states the act is made for, and another day is another of its variants.
 */
@Composable
private fun MoActByAct() {
    var at by rememberSaveable { mutableIntStateOf(0) }
    var day by rememberSaveable { mutableIntStateOf(1) }
    var chosen by rememberSaveable { mutableStateOf(MoState.Steady) }
    val turn = MoTurns[at]
    val state = chosen.takeIf { it in turn.states } ?: turn.states.first()
    fun step(by: Int) {
        at = Math.floorMod(at + by, MoTurns.size)
    }
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chips(MoTurns.map { it.group }.distinct(), selected = turn.group, name = { it }) { group -> at = MoTurns.indexOfFirst { it.group == group } }
        Text(turn.id, style = MaterialTheme.typography.titleMedium)
        Text("${at + 1} of ${MoTurns.size} · day $day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Mo(remember(turn, state, day) { turn.look(state, day) }, restart = Triple(at, state, day))
        }
        Chips(turn.states, selected = state, name = { it.name }) { chosen = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MomentumButton("Back", onClick = { step(-1) }, modifier = Modifier.weight(1f), variant = MomentumButtonVariant.Secondary)
            MomentumButton("Other day", onClick = { day++ }, modifier = Modifier.weight(1f), variant = MomentumButtonVariant.Quiet)
            MomentumButton("Next", onClick = { step(1) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(name(it)) }) }
    }
}

/** The moment in the window Home has, with the film of one level after the other. Either of its buttons goes on to the next. */
@Composable
private fun MoLevelByLevel() {
    var round by rememberSaveable { mutableIntStateOf(0) }
    val level = MoLevel.entries[round % MoLevel.entries.size]
    val reachedOn = LocalDate.parse("2026-11-12")
    MomentumWindow {
        key(round) {
            MoLevelTakeover(MoLevelArrival(level, reachedOn, runStart = reachedOn.minusDays(level.days - 1L)), level.days, onShare = { round++ }, onDone = { round++ })
        }
    }
}

@Preview
@Composable
private fun MoActByActPreview() = WorkoutTrackerTheme { MoActByAct() }
