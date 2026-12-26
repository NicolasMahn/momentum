package de.nicolasmahn.momentum.core.format

import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.uiText

/** A length of time in words short enough for a number on its own: "45 min", "2 h", "2 h 10 min". */
fun durationText(minutes: Int): UiText {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> uiText(R.string.core_duration_minutes, rest)
        rest == 0 -> uiText(R.string.core_duration_hours, hours)
        else -> uiText(R.string.core_duration_hours_minutes, hours, rest)
    }
}
