package de.nicolasmahn.momentum.feature.mo

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.feature.mo.acts.bodyKind
import kotlin.random.Random

/** The proportions of the box [drawMo] fills; give Mo a height and he takes the matching width. */
internal const val MoAspectRatio = 320f / 432f

/**
 * Mo, alive. His idle motion never ends, and it is only ever drawn: the clock is read in the draw
 * phase, so a frame redraws him without recomposing or measuring anything.
 */
@Composable
internal fun Mo(
    look: MoLook,
    modifier: Modifier = Modifier,
    /** How far off the floor he is right now, in pixels. Read while drawing, so a leap redraws and nothing else. */
    lift: DrawScope.() -> Float = { 0f },
    /**
     * A new value starts his time over, so that what he begins then begins at its first moment.
     * He stays the same node: a screen reader resting on him is not thrown off.
     */
    restart: Any? = null,
) {
    val ground = MaterialTheme.colorScheme.background
    // It outlives a restart: his fire burns on while he turns to something else.
    val life = remember { MoLife(seed = Random.nextInt()) }
    val now by rememberUpdatedState(look)
    val seconds = rememberMoClock(restart) { at, passed -> life.pass(passed, now.temperAt(at).pace) }
    Canvas(modifier.aspectRatio(MoAspectRatio).tapped { at -> now.tapped(life, at, seconds.floatValue) }) {
        drawMo(look, seconds.floatValue, ground, lift(), life)
    }
}

/**
 * Lets somebody tap him. It is a game and no control: it does nothing but amuse, so nothing announces it and a screen reader
 * passes over it. Where animations are off he is a picture and feels nothing.
 */
@Composable
private fun Modifier.tapped(onTap: (Offset) -> Boolean): Modifier {
    if (!platformAnimationsEnabled()) return this
    val haptics = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    return pointerInput(Unit) {
        awaitEachGesture {
            val finger = awaitFirstDown()
            // A finger that sets out to scroll is not meant for him. One that rests on him he feels without waiting for it to be lifted.
            val scrolls = withTimeoutOrNull(RESTS_MILLIS) { waitForUpOrCancellation() == null } ?: false
            if (!scrolls && tap(finger.position / (size.height / BOX_HEIGHT))) haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
    }
}

/** A finger that has not moved for so long is no longer about to scroll. */
private const val RESTS_MILLIS = 100L

/** Has [life] feel a tap at [at] in his box, [t] seconds into what he does, and says whether it met him and not the air beside him. */
internal fun MoLook.tapped(life: MoLife, at: Offset, t: Float): Boolean {
    val pose = poseAt(if (frozen) 0f else t)
    val point = designPoint(state, at)
    val (spot, onHim) = spotAt(point, pose)
    life.tap(spot, mannerIn(pose), onHim, state.bodyKind()) { pose?.toWorld(it, MoBodies.of(state.bodyKind())) ?: it }
    return spot != MoSpotTouched.Beside
}

/**
 * Seconds since he appeared, or since [restart] last changed. With system animations off it stays 0, which is his resting pose.
 * [onPassed] hears before each frame what time it is and how much of it has passed since the last one. The time in which
 * nobody saw him, with the app in the background, counts as next to none.
 */
@Composable
internal fun rememberMoClock(restart: Any? = null, onPassed: (seconds: Float, passed: Float) -> Unit = { _, _ -> }): FloatState {
    val seconds = remember(restart) { mutableFloatStateOf(0f) }
    val passes by rememberUpdatedState(onPassed)
    if (platformAnimationsEnabled()) {
        LaunchedEffect(seconds) {
            // The infinite variant lets a Compose test cancel it, exactly like an infinite transition;
            // a plain frame loop would keep every screen with Mo on it from ever becoming idle.
            val start = withInfiniteAnimationFrameNanos { it }
            while (true) withInfiniteAnimationFrameNanos {
                val now = (it - start) / 1_000_000_000f
                passes(now, (now - seconds.floatValue).coerceIn(0f, LONGEST_FRAME))
                seconds.floatValue = now
            }
        }
    }
    return seconds
}

/** In seconds. */
private const val LONGEST_FRAME = 0.1f
