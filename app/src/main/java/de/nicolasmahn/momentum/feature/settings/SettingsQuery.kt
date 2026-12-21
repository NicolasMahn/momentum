package de.nicolasmahn.momentum.feature.settings

import java.text.Normalizer
import kotlin.math.abs

/**
 * Each word must match somewhere in the same section. This lets "colour reading" combine a
 * control and a tracker name without combining unrelated controls on different tabs.
 */
internal class SettingsQuery(text: String) {
    private val words = text.foldForSearch().split(' ').distinct()
    private val scores = mutableMapOf<String, IntArray>()

    /** Labels run from the page title to individual controls. [field] is the most specific hit. */
    data class Match(val score: Int, val field: Int)

    fun match(fields: List<String>): Match? {
        val best = IntArray(words.size)
        var field = 0
        var coverage = 0
        fields.forEachIndexed { index, label ->
            // The same controls occur on many trackers. Score each label once per keystroke.
            val hits = scores.getOrPut(label) {
                val tokens = label.foldForSearch().split(' ')
                IntArray(words.size) { i -> tokens.maxOf { token -> wordScore(words[i], token) } }
            }
            var addsWord = false
            var improves = false
            var matches = 0
            hits.forEachIndexed { i, score ->
                if (score > 0) matches++
                if (score > best[i]) {
                    if (best[i] == 0) addsWord = true
                    best[i] = score
                    improves = true
                }
            }
            // A new word can point from a tracker to its control. A better match for just
            // “goal” in “Clear goal” must not displace a label covering “weekly goal”.
            if (addsWord || matches > coverage || (matches == coverage && improves)) {
                field = index
                coverage = matches
            }
        }
        if (best.any { it == 0 }) return null
        return Match(best.sum(), field)
    }
}

private val Marks = Regex("\\p{M}+")
private val Separators = Regex("[^\\p{L}\\p{N}\\p{So}%]+")

private fun String.foldForSearch(): String {
    val folded = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Marks, "")
        .replace("ß", "ss")
    // A symbol can be a tracker's entire name.
    return folded.replace(Separators, " ").trim().ifEmpty { folded.trim() }
}

private fun wordScore(word: String, token: String): Int = when {
    word.isEmpty() -> 0
    token == word -> 5
    token.startsWith(word) -> 4
    word in token -> 3
    word.length < 4 || word.length > 48 -> 0
    else -> {
        val limit = if (word.length >= 8) 2 else 1
        val distance = editDistance(word, token, limit)
        if (distance <= limit) 3 - distance else 0
    }
}

/** Bounded optimal string alignment distance. Swapping two adjacent letters costs one edit. */
private fun editDistance(a: String, b: String, limit: Int): Int {
    if (abs(a.length - b.length) > limit) return limit + 1
    var before = IntArray(b.length + 1)
    var previous = IntArray(b.length + 1) { it }
    var row = IntArray(b.length + 1)
    for (i in 1..a.length) {
        row[0] = i
        var minimum = i
        for (j in 1..b.length) {
            val substitution = if (a[i - 1] == b[j - 1]) 0 else 1
            row[j] = minOf(previous[j] + 1, row[j - 1] + 1, previous[j - 1] + substitution)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                row[j] = minOf(row[j], before[j - 2] + 1)
            }
            minimum = minOf(minimum, row[j])
        }
        if (minimum > limit) return limit + 1
        val spare = before
        before = previous
        previous = row
        row = spare
    }
    return previous.last()
}
