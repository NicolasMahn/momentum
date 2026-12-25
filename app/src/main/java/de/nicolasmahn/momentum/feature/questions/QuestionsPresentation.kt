package de.nicolasmahn.momentum.feature.questions

import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkOnSurfaceVariant
import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkSurfaceLowest
import de.nicolasmahn.momentum.core.ui.theme.MomentumRampStep
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.questions.Question
import de.nicolasmahn.momentum.feature.checklist.momentumHue
import de.nicolasmahn.momentum.feature.checklist.ramp

/**
 * The color of each answer, in the order of the answers: the one the person gave it, or else its
 * place on the view's own ramp ([rampStep]), so a question nobody colored reads as one scale.
 *
 * This is the one place an answer becomes a color. Every question's tiles wear it and the calendar
 * paints a day with it, so choosing an answer to the first question shows the color that day gets.
 */
internal fun Question.answerSteps(viewHue: ViewHue): List<MomentumRampStep> =
    answers.mapIndexed { index, answer -> answer.hue?.answerStep ?: rampStep(viewHue, index, answers.size) }

/** What an answer of this color of its own wears: the hue at its most vivid, so hues are told apart at a glance. */
internal val ViewHue.answerStep: MomentumRampStep
    get() = momentumHue.let { MomentumRampStep(fill = it.face, ink = it.ink) }

/**
 * The color of the answer at [index] of the [count] its question has while it follows its view.
 * The order of the answers is an ordinal scale, not a judgement: it stays inside the view's own hue
 * and only climbs in brightness, so a later answer reads as "more" of the same thing. The answers
 * are spread over the ramp's five steps, two taking the first and the last.
 */
internal fun rampStep(hue: ViewHue, index: Int, count: Int): MomentumRampStep {
    val ramp = hue.ramp
    return ramp[(index * ramp.lastIndex + (count - 1) / 2) / (count - 1)]
}

/**
 * "Not sure" is an answer, not a gap, so it owns a color too: one neutral grey, clearly lighter
 * than an untouched day, shared by the calendar day and the tile's swatch. Grey keeps it outside
 * the ramp, because not knowing is not a place on the scale.
 */
internal val NotSureStep = MomentumRampStep(
    fill = MomentumDarkOnSurfaceVariant,
    ink = MomentumDarkSurfaceLowest,
)
