package de.nicolasmahn.momentum.feature.logactivity.route

import android.content.Context
import android.util.Log
import android.view.View
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.nicolasmahn.momentum.BuildConfig
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RoutePoint
import java.util.Locale
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point

/**
 * A route drawn in the view's accent over a dark map of where it went, framed to show all of it.
 * A ring marks where it started. Where it ends stands a flag once it is [finished], and a dot
 * while it is still recorded: that end is where the person is now.
 *
 * The map only shows; it takes no gestures, because it sits in a screen that scrolls, and a map
 * that swallowed the scroll would trap the thumb. The tiles come from Momentum's own map server
 * ([BuildConfig.MAP_TILES_URL]); the style and its fonts ship with the app. Without a connection
 * the route still draws, on an empty ground.
 */
@Composable
internal fun RouteMap(
    route: Route,
    finished: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
    testTag: String = "activity_route_map",
) {
    // MapLibre fixes its pixel ratio when the native view is created. Replace the view and its
    // style together if the cover and inner display have different densities.
    key(LocalDensity.current.density) { RouteMapContent(route, finished, modifier, height, testTag) }
}

@Composable
private fun RouteMapContent(route: Route, finished: Boolean, modifier: Modifier, height: Dp, testTag: String) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = MapColors(
        route = LocalViewColors.current.accent.toArgb(),
        ground = MaterialTheme.colorScheme.background.toArgb(),
        flag = MaterialTheme.colorScheme.onSurface.toArgb(),
    )
    val language = currentLocale().language
    val mapView = remember { routeMapView(context) }
    if (mapView == null) {
        // No map on this phone (or in a test on the PC): the space stays, so nothing under it moves.
        Box(modifier.fillMaxWidth().height(height).testTag(testTag))
        return
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    var creditHeight by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        mapView.onCreate(null)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView, language, colors) {
        mapView.getMapAsync { loaded ->
            loaded.uiSettings.setAllGesturesEnabled(false)
            loaded.uiSettings.isAttributionEnabled = false
            loaded.uiSettings.isLogoEnabled = false
            loaded.uiSettings.isCompassEnabled = false
            map = loaded
            // The style being replaced is gone once setStyle runs; nothing may touch it meanwhile.
            style = null
            loaded.setStyle(Style.Builder().fromJson(styleJson(context, language))) { loadedStyle ->
                loadedStyle.addRoute(context, colors)
                style = loadedStyle
            }
        }
    }

    LaunchedEffect(style, route, finished) {
        val loadedStyle = style ?: return@LaunchedEffect
        loadedStyle.getSourceAs<GeoJsonSource>(RouteSource)?.setGeoJson(route.feature())
        loadedStyle.getSourceAs<GeoJsonSource>(MarksSource)?.setGeoJson(route.marks(finished))
    }

    // Paused and saved routes get no new points to refit the camera after a fold.
    LaunchedEffect(map, style, route, mapSize, creditHeight) {
        val loadedMap = map ?: return@LaunchedEffect
        if (style != null && mapSize != IntSize.Zero) frame(loadedMap, route, context, creditHeight)
    }

    Box(modifier.clip(RoundedCornerShape(12.dp))) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .onSizeChanged { mapSize = it }
                .testTag(testTag),
        )
        if (route.isEmpty) {
            // Before the first fix the map has nowhere to be and would show the whole world:
            // a plain ground stands in its place until the phone knows where it is.
            Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
        } else {
            MapCredit(Modifier.align(Alignment.BottomEnd).onSizeChanged { creditHeight = it.height })
        }
    }
}

/**
 * The map's data is OpenStreetMap's, whose licence asks for this line on the map, leading to it.
 * It sits small in a corner, as on any map, on a little ground of its own so it reads over
 * whatever the map draws there.
 */
@Composable
private fun MapCredit(modifier: Modifier = Modifier) {
    val credit = stringResource(R.string.activity_route_map_attribution)
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url(OpenStreetMapCopyright, TextLinkStyles(SpanStyle(color = quiet)))) { append(credit) }
        },
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .padding(6.dp)
            .background(MaterialTheme.colorScheme.background.copy(alpha = CreditGroundAlpha), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .testTag("activity_route_map_credit"),
    )
}

/** The colors the route is drawn in: all three are baked into the style when it loads. */
private data class MapColors(val route: Int, val ground: Int, val flag: Int)

/** The route's own layers over the map's: its line, then its start and its end on top. */
private fun Style.addRoute(context: Context, colors: MapColors) {
    addSource(GeoJsonSource(RouteSource))
    addSource(GeoJsonSource(MarksSource))
    val flag = requireNotNull(AppCompatResources.getDrawable(context, R.drawable.ic_route_finish)).mutate()
    flag.setTint(colors.flag)
    addImage(FinishImage, flag.toBitmap())
    addLayer(
        LineLayer(RouteLayer, RouteSource).withProperties(
            PropertyFactory.lineColor(colors.route),
            PropertyFactory.lineWidth(4.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    // A ring: the start is where the line comes out of.
    addLayer(
        CircleLayer(StartLayer, MarksSource).withFilter(marked(StartMark)).withProperties(
            PropertyFactory.circleRadius(5f),
            PropertyFactory.circleColor(colors.ground),
            PropertyFactory.circleStrokeColor(colors.route),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
    addLayer(
        CircleLayer(NowLayer, MarksSource).withFilter(marked(NowMark)).withProperties(
            PropertyFactory.circleRadius(6f),
            PropertyFactory.circleColor(colors.route),
            PropertyFactory.circleStrokeColor(colors.flag),
            PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )
    addLayer(
        SymbolLayer(FinishLayer, MarksSource).withFilter(marked(FinishMark)).withProperties(
            PropertyFactory.iconImage(FinishImage),
            // The foot of the flag's pole stands on the point.
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM_LEFT),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

private fun marked(mark: String): Expression = Expression.eq(Expression.get(MarkProperty), Expression.literal(mark))

/** The map's view, or null where MapLibre's native part cannot start: a phone without its processor's build, or a test on the PC. */
private fun routeMapView(context: Context): MapView? = runCatching {
    MapLibre.getInstance(context)
    // A texture, not a surface, so the map scrolls with the screen and is clipped like any view.
    MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
        // TalkBack would read MapLibre's own English hint about dragging, which this map does not take;
        // the numbers beside it say what it shows.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
}.onFailure { Log.w("RouteMap", "The map cannot start here", it) }.getOrNull()

/** The app's style in the label language closest to [language], pointed at the map server. */
private fun styleJson(context: Context, language: String): String {
    val file = if (language == Locale.GERMAN.language) "map/style-de.json" else "map/style-en.json"
    return context.assets.open(file).bufferedReader().use { it.readText() }.replace(TilesPlaceholder, BuildConfig.MAP_TILES_URL)
}

private fun Route.feature(): Feature =
    Feature.fromGeometry(MultiLineString.fromLngLats(stretches.map { stretch -> stretch.map { Point.fromLngLat(it.longitude, it.latitude) } }))

/** Where the route starts and where it ends, each named for the layer that draws it; none before the first point. */
private fun Route.marks(finished: Boolean): FeatureCollection {
    val all = points
    if (all.isEmpty()) return FeatureCollection.fromFeatures(emptyList())
    return FeatureCollection.fromFeatures(listOf(all.first().marked(StartMark), all.last().marked(if (finished) FinishMark else NowMark)))
}

private fun RoutePoint.marked(mark: String): Feature =
    Feature.fromGeometry(Point.fromLngLat(longitude, latitude)).apply { addStringProperty(MarkProperty, mark) }

/** All of the route in view; a route of one point, or none yet, is shown close up around where it is. */
private fun frame(map: MapLibreMap, route: Route, context: Context, creditHeight: Int) {
    val points = route.points.map { LatLng(it.latitude, it.longitude) }
    val density = context.resources.displayMetrics.density
    val padding = (FramePaddingDp * density).toInt()
    // The attribution can wrap to several lines. Leave the dot and its outline above it.
    val bottom = maxOf(padding, creditHeight + (MarkerClearanceDp * density).toInt())
    when {
        points.isEmpty() -> Unit
        points.distinct().size == 1 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(points.first(), CloseZoom))
        else -> {
            val bounds = LatLngBounds.Builder().includes(points).build()
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding, padding, padding, bottom))
            // A short route framed edge to edge would show a single block; streets around it say more.
            if (map.cameraPosition.zoom > CloseZoom) map.moveCamera(CameraUpdateFactory.zoomTo(CloseZoom))
        }
    }
}

private const val OpenStreetMapCopyright = "https://www.openstreetmap.org/copyright"
private const val RouteSource = "momentum-route"
private const val RouteLayer = "momentum-route-line"
private const val MarksSource = "momentum-route-marks"
private const val StartLayer = "momentum-route-start"
private const val NowLayer = "momentum-route-now"
private const val FinishLayer = "momentum-route-finish"
private const val FinishImage = "momentum-route-finish-flag"
private const val MarkProperty = "mark"
private const val StartMark = "start"
private const val NowMark = "now"
private const val FinishMark = "finish"
private const val CreditGroundAlpha = 0.72f
private const val TilesPlaceholder = "{tiles}"
/** Room around the route for its marks: the flag stands taller than the line is wide. */
private const val FramePaddingDp = 36
private const val MarkerClearanceDp = 10
private const val CloseZoom = 16.0
