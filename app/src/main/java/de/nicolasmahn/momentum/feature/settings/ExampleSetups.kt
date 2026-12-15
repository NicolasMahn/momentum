package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.LoggedViewKind
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ScheduleEveningTime
import de.nicolasmahn.momentum.domain.checklist.StarterCheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.viewRefOrNull
import de.nicolasmahn.momentum.feature.mo.FriendPortrait
import de.nicolasmahn.momentum.feature.mo.MoFriend
import de.nicolasmahn.momentum.feature.mo.rememberMoClock

/** An editor in an example only changes the draft. The overview owns the final save. */
internal val LocalExampleDraft = staticCompositionLocalOf { false }

internal class ExamplePreview(
    val example: Example,
    val state: AppState,
    val selectedCount: Int,
    val onBack: () -> Unit,
    val onChange: (AppState) -> Boolean,
    val onConfirm: () -> Boolean,
)

/** Use the live configuration so an edited unit, goal or item is reflected immediately. */
@Composable
internal fun ExamplePreview.detail(ref: TrackerRef): String? = when (val key = ref.viewRefOrNull()) {
    is ViewRef.Checklist -> state.checklists.find { it.id == key.id }?.items
        ?.filter { it.until == null }?.joinToString(" · ") { it.label }?.ifBlank { null }
    is ViewRef.Logged -> when (key.view.kind) {
        LoggedViewKind.Measurement -> state.measurements.find { it.id == ref.id }?.unit?.takeIf { it.isNotBlank() }
            ?.let { stringResource(R.string.examples_measurement, it) }
        LoggedViewKind.Questions -> state.questions.find { it.id == ref.id }?.questions?.firstOrNull()?.text
        LoggedViewKind.Time -> state.time.find { it.id == ref.id }?.goal?.current
            ?.let { pluralStringResource(R.plurals.examples_week, it, it) }
    }
    else -> null
}

internal sealed class ExampleView(val label: String, val icon: ViewIcon) {
    class Checklist(label: String, icon: ViewIcon, val items: List<String>, val at: CheckpointTime = StarterCheckpointTime) :
        ExampleView(label, icon)
    class Measurement(label: String, val unit: String) : ExampleView(label, ViewIcon.Scale)
    class Questions(label: String, icon: ViewIcon, val prompt: String, val answers: List<String>) : ExampleView(label, icon)
    class Timer(label: String, icon: ViewIcon, val minutes: Int) : ExampleView(label, icon)
    class Strength(label: String, val sport: String, val routine: (NamedActivityIds) -> Routine) : ExampleView(label, ViewIcon.Dumbbell)
}

internal enum class Example(val topic: Int, val title: Int, val friend: MoFriend) {
    Jonas(R.string.example_habits, R.string.example_jonas, MoFriend.Jonas),
    Lena(R.string.example_exams, R.string.example_lena, MoFriend.Lena),
    Mara(R.string.example_instrument_practice, R.string.example_mara, MoFriend.Mara),
    Sam(R.string.example_strength, R.string.example_sam, MoFriend.Sam),
    ;

    fun views(text: (Int) -> String): List<ExampleView> = when (this) {
        Jonas -> listOf(
            ExampleView.Checklist(
                text(R.string.example_evening), ViewIcon.Toothbrush,
                listOf(text(R.string.example_brush), text(R.string.example_floss)),
                at = ScheduleEveningTime,
            ),
            ExampleView.Measurement(text(R.string.example_weight), text(R.string.example_kg)),
            ExampleView.Timer(text(R.string.example_reading), ViewIcon.Book, 180),
        )
        Lena -> listOf(
            ExampleView.Checklist(text(R.string.example_revision), ViewIcon.Journal, listOf(text(R.string.example_cards), text(R.string.example_quiz))),
            ExampleView.Questions(text(R.string.example_focus), ViewIcon.Mind, text(R.string.example_study_day), DefaultAnswerLabels.map(text)),
            ExampleView.Timer(text(R.string.example_study), ViewIcon.Study, 600),
        )
        Mara -> listOf(
            ExampleView.Checklist(text(R.string.example_practice), ViewIcon.Calendar, listOf(text(R.string.example_scales), text(R.string.example_piece))),
            ExampleView.Questions(text(R.string.example_progress), ViewIcon.Star, text(R.string.example_session), DefaultAnswerLabels.map(text)),
            ExampleView.Timer(text(R.string.example_practice_time), ViewIcon.Music, 90),
        )
        Sam -> listOf(
            ExampleView.Strength(text(R.string.example_strength), text(R.string.builtin_gym)) { ids ->
                beginnerRoutine(ids, text)
            },
        )
    }
}

@Composable
internal fun ExampleChoices(onChoose: (Example) -> Unit, offerActivity: Boolean) {
    val resources = LocalResources.current
    val clock = rememberMoClock()
    Example.entries.forEach { option ->
        if (option == Example.Sam && !offerActivity) return@forEach
        SettingsLinkRow(
            leading = { FriendPortrait(option.friend, Modifier.size(64.dp), clock) },
            title = stringResource(option.topic),
            summary = if (option == Example.Sam) stringResource(R.string.example_full_body)
                else option.views(resources::getString).joinToString(" · ") { it.label },
            onClick = { onChoose(option) },
            testTag = "example_${option.name}",
        )
    }
}
