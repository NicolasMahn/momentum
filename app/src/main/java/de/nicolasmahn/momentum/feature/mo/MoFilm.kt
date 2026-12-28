package de.nicolasmahn.momentum.feature.mo

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.domain.mo.MoLevel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * A moment that was filmed and is not drawn: Mo in the round, on the app's own plain ground. It tells its story once and then
 * goes round from [LoopFrom], where the file has to have a picture that needs none before it.
 */
internal data class MoFilm(
    @param:RawRes val file: Int,
    /** The first picture of its loop. */
    @param:DrawableRes val loop: Int,
    /** The whole moment in one picture: for a phone without animations, and for one that cannot play the film. */
    @param:DrawableRes val still: Int,
) {
    /** What every film has in common: he begins as he stands on Home, and lands and comes round at the same moment. */
    companion object {
        @get:DrawableRes
        val First = R.drawable.mo_level_first

        /** When he has the floor back, and what he brings lands beside him. */
        val Landing = 4.45.seconds
        val LoopFrom = 6.1.seconds
        const val AspectRatio = 816f / 1264f
    }
}

/** The film of the moment this level is reached. The higher the level, the more fire burns on around him when he has landed. */
internal val MoLevel.film: MoFilm
    get() = when (this) {
        MoLevel.Spark -> MoFilm(R.raw.mo_level_spark, R.drawable.mo_level_spark_loop, R.drawable.mo_level_spark_still)
        MoLevel.Flicker -> MoFilm(R.raw.mo_level_flicker, R.drawable.mo_level_flicker_loop, R.drawable.mo_level_flicker_still)
        MoLevel.Ember -> MoFilm(R.raw.mo_level_ember, R.drawable.mo_level_ember_loop, R.drawable.mo_level_ember_still)
        MoLevel.Flame -> MoFilm(R.raw.mo_level_flame, R.drawable.mo_level_flame_loop, R.drawable.mo_level_flame_still)
        MoLevel.Fire -> MoFilm(R.raw.mo_level_fire, R.drawable.mo_level_fire_loop, R.drawable.mo_level_fire_still)
        MoLevel.Blaze -> MoFilm(R.raw.mo_level_blaze, R.drawable.mo_level_blaze_loop, R.drawable.mo_level_blaze_still)
        MoLevel.Inferno -> MoFilm(R.raw.mo_level_inferno, R.drawable.mo_level_inferno_loop, R.drawable.mo_level_inferno_still)
    }

/**
 * [film] as large as its place allows. While he has not [landed] it starts at its beginning, also when the app comes back from
 * the background; after that only its loop is left to show.
 */
@Composable
internal fun MoFilmed(film: MoFilm, landed: Boolean, onLanded: () -> Unit, modifier: Modifier = Modifier) {
    var unplayable by remember(film) { mutableStateOf(false) }
    val plays = platformAnimationsEnabled() && !unplayable
    LaunchedEffect(plays) { if (!plays) onLanded() }
    var running by remember(film) { mutableStateOf(false) }
    val ground = MaterialTheme.colorScheme.background
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.aspectRatio(MoFilm.AspectRatio).drawWithContent { drawContent(); edgesInto(ground) }) {
            if (plays) {
                FilmScreen(
                    film = film,
                    landed = landed,
                    onRunning = { running = it },
                    onLanded = onLanded,
                    onUnplayable = { unplayable = true },
                )
            }
            // A screen without a film on it is empty or black, so a picture stands in front of it whenever none runs. Nobody sees the film begin.
            val showing = plays && running
            val picture = remember(film, showing) { Animatable(1f) }
            LaunchedEffect(picture) { if (showing) picture.animateTo(0f, tween(HandOverMillis)) }
            val stands by remember(picture) { derivedStateOf { picture.value > 0f } }
            if (stands) {
                val shown = when {
                    !plays -> film.still
                    landed -> film.loop
                    else -> MoFilm.First
                }
                Image(
                    painter = painterResource(shown),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = picture.value }.testTag(if (plays) "mo_film_waits" else "mo_film_still"),
                )
            }
        }
    }
}

/** Where the film runs. It rests while the app is out of sight. */
@Composable
private fun FilmScreen(film: MoFilm, landed: Boolean, onRunning: (Boolean) -> Unit, onLanded: () -> Unit, onUnplayable: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val hasLanded by rememberUpdatedState(landed)
    var screen by remember { mutableStateOf<SurfaceTexture?>(null) }
    // Read here and not inside the effect: one that was launched without a screen would find it there later and play a second time.
    val texture = screen
    LaunchedEffect(film, texture) {
        if (texture == null) {
            // It comes with the first drawing. A window drawn without the graphics chip never gets one.
            return@LaunchedEffect lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                delay(ScreenPatience)
                onUnplayable()
            }
        }
        val surface = Surface(texture)
        try {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    film.play(context, surface, from = if (hasLanded) MoFilm.LoopFrom else Duration.ZERO) { shown ->
                        onRunning(true)
                        if (shown >= MoFilm.Landing && !hasLanded) onLanded()
                    }
                    onUnplayable()
                } finally {
                    onRunning(false)
                }
            }
        } finally {
            surface.release()
            texture.release()
        }
    }
    AndroidView(
        factory = {
            TextureView(it).apply {
                // The words under him say what happened; to a screen reader he is as silent as when he is drawn.
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        screen = texture
                    }

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        screen = null
                        // The decoder may be drawing on it this very moment, so it is let go where the film ends.
                        return false
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/** Lets the edges run out into the [ground]: phones differ by a shade in the colours of a film, and along a straight line one sees it. */
private fun DrawScope.edgesInto(ground: Color) {
    val broad = size.width * EdgeShare
    val clear = ground.copy(alpha = 0f)
    val across = Size(size.width, broad)
    val down = Size(broad, size.height)
    val right = Offset(size.width - broad, 0f)
    val bottom = Offset(0f, size.height - broad)
    drawRect(Brush.verticalGradient(listOf(ground, clear), startY = 0f, endY = broad), size = across)
    drawRect(Brush.verticalGradient(listOf(clear, ground), startY = bottom.y, endY = size.height), bottom, across)
    drawRect(Brush.horizontalGradient(listOf(ground, clear), startX = 0f, endX = broad), size = down)
    drawRect(Brush.horizontalGradient(listOf(clear, ground), startX = right.x, endX = size.width), right, down)
}

private const val HandOverMillis = 150
private val ScreenPatience = 3.seconds

/** The share of a film's width that is nothing but ground on every side. */
private const val EdgeShare = 0.03f
