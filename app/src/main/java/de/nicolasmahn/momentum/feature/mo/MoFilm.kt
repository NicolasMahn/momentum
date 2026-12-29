package de.nicolasmahn.momentum.feature.mo

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.BiasAlignment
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
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.acts.AtHisLevel
import de.nicolasmahn.momentum.feature.mo.acts.MoScene
import de.nicolasmahn.momentum.feature.mo.acts.MoVariant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * The leap with which he takes a level: Mo in the round, on the app's own plain ground. It plays once, and [AtHisLevel] goes on
 * from its last picture, drawn and alive.
 */
internal data class MoFilm(@param:RawRes val file: Int) {
    /** What every film has in common: he begins as he stands on Home, and lands at the same moment. */
    companion object {
        @get:DrawableRes
        val First = R.drawable.mo_level_first

        /** When he has the floor back, and what he brings lands beside him. */
        val Landing = 4.45.seconds

        /** Its size in pixels, how large he is in it at its end, and where the floor under him is. */
        const val WIDTH = 816f
        const val HEIGHT = 1264f
        const val UNIT = 2.05f
        const val FLOOR = 1062f
    }
}

/** The film of the moment this level is reached. The higher the level, the more fire burns on around him when he has landed. */
internal val MoLevel.film: MoFilm
    get() = when (this) {
        MoLevel.Spark -> MoFilm(R.raw.mo_level_spark)
        MoLevel.Flicker -> MoFilm(R.raw.mo_level_flicker)
        MoLevel.Ember -> MoFilm(R.raw.mo_level_ember)
        MoLevel.Flame -> MoFilm(R.raw.mo_level_flame)
        MoLevel.Fire -> MoFilm(R.raw.mo_level_fire)
        MoLevel.Blaze -> MoFilm(R.raw.mo_level_blaze)
        MoLevel.Inferno -> MoFilm(R.raw.mo_level_inferno)
    }

/**
 * He leaps to [level] and stands there from then on, as large as his place allows. While he has not [landed] the film starts at
 * its beginning, also when the app comes back from the background; after that he simply stands there. So he does at once without
 * animations, and as soon as it turns out that a phone cannot play the film.
 */
@Composable
internal fun MoFilmed(level: MoLevel, landed: Boolean, onLanded: () -> Unit, modifier: Modifier = Modifier) {
    val animated = platformAnimationsEnabled()
    var leaps by remember(level) { mutableStateOf(!landed) }
    if (!animated) leaps = false
    LaunchedEffect(leaps) { if (!leaps) onLanded() }
    var running by remember(level) { mutableStateOf(false) }
    // He comes in over his picture before that goes, or his body would dim for a moment. Both share this time, one after the other.
    val handedOver = remember(level) { Animatable(if (leaps) 0f else 1f) }
    LaunchedEffect(leaps, running) { if (!leaps) if (running) handedOver.animateTo(1f, tween(HandOverMillis, easing = LinearEasing)) else handedOver.snapTo(1f) }
    val shows by remember(handedOver) { derivedStateOf { handedOver.value < 1f } }
    val ground = MaterialTheme.colorScheme.background
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.aspectRatio(MoFilm.WIDTH / MoFilm.HEIGHT)) {
            if (shows) Box(Modifier.fillMaxSize().drawWithContent { drawContent(); edgesInto(ground); drawRect(ground, alpha = secondHalf(handedOver.value)) }) {
                FilmScreen(level.film, landed, onRunning = { running = it }, onLanded = onLanded, onOver = { leaps = false })
                // A screen without a film on it is empty or black, so a picture stands in front of it until one runs. Nobody sees the film begin.
                val picture = remember { Animatable(1f) }
                LaunchedEffect(running) { if (running) picture.animateTo(0f, tween(HandOverMillis)) else picture.snapTo(1f) }
                val stands by remember { derivedStateOf { picture.value > 0f } }
                if (stands) {
                    Image(
                        painter = painterResource(MoFilm.First),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = picture.value }.testTag("mo_film_waits"),
                    )
                }
            }
            if (!leaps) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = firstHalf(handedOver.value) }.testTag("mo_at_his_level"), contentAlignment = AsInTheFilm) {
                    Mo(remember(level) { MoLook(MoState.Blazing, scene = MoScene(AtHisLevel(level), MoVariant.Plain)) }, Modifier.fillMaxWidth(BOX_WIDTH * MoFilm.UNIT / MoFilm.WIDTH))
                }
            }
        }
    }
}

private fun firstHalf(share: Float) = (2f * share).coerceAtMost(1f)

private fun secondHalf(share: Float) = (2f * share - 1f).coerceAtLeast(0f)

/** Puts his box where he stands on the floor of the film. */
private val AsInTheFilm = run {
    val height = BOX_HEIGHT * MoFilm.UNIT
    val top = MoFilm.FLOOR + FLOOR_MARGIN * MoFilm.UNIT - height
    BiasAlignment(horizontalBias = 0f, verticalBias = 2f * top / (MoFilm.HEIGHT - height) - 1f)
}

/** Where the film runs, until it is [onOver] or cannot be played. It rests while the app is out of sight, and one in which he has [landed] by then is over. */
@Composable
private fun FilmScreen(film: MoFilm, landed: Boolean, onRunning: (Boolean) -> Unit, onLanded: () -> Unit, onOver: () -> Unit) {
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
                onOver()
            }
        }
        val surface = Surface(texture)
        try {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (!hasLanded) {
                    var isOver = false
                    try {
                        film.play(context, surface) { shown ->
                            onRunning(true)
                            if (shown >= MoFilm.Landing && !hasLanded) onLanded()
                        }
                        isOver = true
                    } finally {
                        // What it showed last stays on the screen for him to take over from. A film that was cut short begins again.
                        if (!isOver) onRunning(false)
                    }
                }
                onOver()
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

private const val HandOverMillis = 260
private val ScreenPatience = 3.seconds

/** The share of a film's width that is nothing but ground on every side. */
private const val EdgeShare = 0.03f
