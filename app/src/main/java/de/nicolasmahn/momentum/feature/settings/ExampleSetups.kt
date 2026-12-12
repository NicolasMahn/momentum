package de.nicolasmahn.momentum.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.feature.mo.FriendPortrait
import de.nicolasmahn.momentum.feature.mo.MoFriend
import de.nicolasmahn.momentum.feature.mo.rememberMoClock

/** Only the selection is remembered. The words become editable tracker content on creation. */
internal data class ExampleSetup(val views: List<ExampleView>)

internal sealed class ExampleView(val label: String) {
    class Checklist(label: String, val items: List<String>) : ExampleView(label)
    class Measurement(label: String, val unit: String) : ExampleView(label)
    class Questions(label: String, val prompt: String, val answers: List<String>) : ExampleView(label)
    class Timer(label: String, val minutes: Int) : ExampleView(label)
}

internal enum class Example(val title: Int, val friend: MoFriend) {
    Jonas(R.string.example_jonas, MoFriend.Jonas),
    Lena(R.string.example_lena, MoFriend.Lena),
    Mara(R.string.example_mara, MoFriend.Mara),
    ;

    fun views(text: (Int) -> String): List<ExampleView> = when (this) {
        Jonas -> listOf(
            ExampleView.Checklist(text(R.string.example_evening), listOf(text(R.string.example_brush), text(R.string.example_floss))),
            ExampleView.Measurement(text(R.string.example_weight), text(R.string.example_kg)),
            ExampleView.Timer(text(R.string.example_reading), 180),
        )
        Lena -> listOf(
            ExampleView.Timer(text(R.string.example_study), 600),
            ExampleView.Checklist(text(R.string.example_revision), listOf(text(R.string.example_cards), text(R.string.example_quiz))),
            ExampleView.Questions(text(R.string.example_focus), text(R.string.example_study_day), DefaultAnswerLabels.map(text)),
        )
        Mara -> listOf(
            ExampleView.Checklist(text(R.string.example_practice), listOf(text(R.string.example_scales), text(R.string.example_piece))),
            ExampleView.Timer(text(R.string.example_piano), 90),
            ExampleView.Questions(text(R.string.example_progress), text(R.string.example_session), DefaultAnswerLabels.map(text)),
        )
    }
}

@Composable
internal fun ExampleSetups(onCreate: (ExampleSetup) -> Boolean, onRunning: (() -> Unit)?) {
    var selected by rememberSaveable { mutableStateOf<Example?>(null) }
    val resources = LocalResources.current
    val example = selected
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (example == null) {
            val clock = rememberMoClock()
            Example.entries.forEach { option ->
                SettingsLinkRow(
                    leading = { FriendPortrait(option.friend, Modifier.size(64.dp), clock) },
                    title = stringResource(option.title),
                    summary = option.views(resources::getString).joinToString(" · ") { it.label },
                    onClick = { selected = option },
                    testTag = "example_${option.name}",
                )
            }
            // Activity has its own visibility write. Open its editable draft and use the normal save and retry.
            if (onRunning != null) SettingsLinkRow(
                leading = { FriendPortrait(MoFriend.Sam, Modifier.size(64.dp), clock) },
                title = stringResource(R.string.example_sam),
                summary = stringResource(R.string.example_running),
                onClick = onRunning,
                testTag = "example_Sam",
            )
        } else {
            BackHandler { selected = null }
            val views = example.views(resources::getString)
            var included by rememberSaveable { mutableStateOf(List(views.size) { true }) }
            var failed by rememberSaveable { mutableStateOf(false) }
            Text(stringResource(example.title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.examples_edit_later), style = MaterialTheme.typography.bodyMedium)
            views.forEachIndexed { index, view ->
                MomentumCheckboxRow(
                    checked = included[index],
                    onCheckedChange = { checked ->
                        included = included.toMutableList().apply { set(index, checked) }
                        failed = false
                    },
                    testTag = "example_view_$index",
                ) {
                    Column {
                        Text(view.label, style = MaterialTheme.typography.titleMedium)
                        Text(view.detail(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val chosen = views.filterIndexed { index, _ -> included[index] }
            MomentumButton(
                text = stringResource(R.string.examples_create, chosen.size),
                enabled = chosen.isNotEmpty(),
                onClick = { failed = !onCreate(ExampleSetup(chosen)) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "example_create",
            )
            val error = stringResource(R.string.settings_error_view)
            ReservedMessage(if (failed) error else null, reserving = listOf(error))
            MomentumButton(
                text = stringResource(R.string.app_back),
                onClick = { selected = null },
                variant = MomentumButtonVariant.Quiet,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ExampleView.detail(): String = when (this) {
    is ExampleView.Checklist -> items.joinToString(" · ")
    is ExampleView.Measurement -> stringResource(R.string.examples_measurement, unit)
    is ExampleView.Questions -> prompt
    is ExampleView.Timer -> pluralStringResource(R.plurals.examples_week, minutes, minutes)
}
