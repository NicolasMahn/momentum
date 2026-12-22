package de.nicolasmahn.momentum.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import de.nicolasmahn.momentum.core.text.UiText

internal val LocalSettingToReveal = staticCompositionLocalOf<SettingReveal?> { null }

/** When the user changes tabs and comes back, the editor controls its own scroll position. */
internal class SettingReveal(val label: UiText, val level: ActivitiesLevel) {
    val id = (label as? UiText.Resource)?.id
    private var pending = true

    suspend fun reveal(item: BringIntoViewRequester) {
        if (!pending) return
        pending = false
        item.bringIntoView()
    }
}

/** Reveal a result below the fold without focusing a text field or opening the keyboard. */
@Composable
internal fun Modifier.revealSetting(@StringRes vararg labels: Int): Modifier {
    val requested = LocalSettingToReveal.current ?: return this
    if (requested.id == null || requested.id !in labels) return this
    return reveal(requested)
}

@Composable
internal fun Modifier.revealSetting(label: UiText): Modifier {
    val requested = LocalSettingToReveal.current ?: return this
    return if (requested.label == label) reveal(requested) else this
}

@Composable
internal fun Modifier.revealNamedSetting(name: String?): Modifier {
    val requested = LocalSettingToReveal.current ?: return this
    val target = requested.label as? UiText.Verbatim ?: return this
    return if (target.value == name) reveal(requested) else this
}

@Composable
private fun Modifier.reveal(requested: SettingReveal): Modifier {
    val item = remember { BringIntoViewRequester() }
    LaunchedEffect(requested) { requested.reveal(item) }
    return bringIntoViewRequester(item)
}
