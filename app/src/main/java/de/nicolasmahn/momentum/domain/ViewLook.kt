package de.nicolasmahn.momentum.domain

import de.nicolasmahn.momentum.domain.activity.DefaultActivityHue
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.canCreateSubstances
import de.nicolasmahn.momentum.domain.settings.hasActivityLook

/**
 * What a view is called and how it looks, under the ID it is stored by: a tracker configuration's stable ID. A settings page sets them on its Look part and
 * wears them in its frame, so one frame and one Save serve every such view, whatever else its
 * configuration holds.
 */
interface ViewLook {
    val id: String
    val label: String
    val icon: ViewIcon
    val hue: ViewHue
}

/** Share the palette across kinds, breaking ties in picker order even after every color is used. */
internal fun AppState.starterHue(visibility: FeatureVisibilitySettings): ViewHue {
    val uses = buildList {
        checklists.mapTo(this) { it.hue }
        loggedViews.mapTo(this) { it.hue }
        if (visibility.hasActivityLook(activity)) add(activity?.hue ?: DefaultActivityHue)
        if (!visibility.canCreateSubstances(substances)) add(substances.hue)
    }.groupingBy { it }.eachCount()
    return ViewHue.starters.minBy { uses[it] ?: 0 }
}
