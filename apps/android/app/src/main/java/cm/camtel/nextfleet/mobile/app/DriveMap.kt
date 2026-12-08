package cm.camtel.nextfleet.mobile.app

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val TRAIL = "nf-trail"
private const val ME = "nf-me"

/**
 * Carte de conduite MapLibre : style 3D « CAMTEL nuit » embarqué (bâtiments extrudés, ombrage du relief, routes
 * lumineuses ; tuiles OpenFreeMap / OpenStreetMap), caméra inclinée à 60° qui suit le véhicule dans son sens de marche,
 * traînée cyan. Aucune position autre que celles du service de mission.
 */
@Composable
fun DriveMap(trail: SnapshotStateList<DoubleArray>, bearing: Float, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember { mutableStateOf<Pair<MapLibreMap, Style>?>(null) }
    val view = remember {
        MapLibre.getInstance(ctx)
        MapView(ctx).apply {
            onCreate(Bundle())
            getMapAsync { map ->
                map.uiSettings.isAttributionEnabled = true
                map.uiSettings.isLogoEnabled = false
                map.uiSettings.isCompassEnabled = false
                map.cameraPosition = CameraPosition.Builder().target(LatLng(3.8667, 11.5167)).zoom(12.5).tilt(55.0).build()
                map.setStyle(Style.Builder().fromUri("asset://style-camtel-nuit.json")) { style ->
                    style.addSource(GeoJsonSource(TRAIL))
                    style.addSource(GeoJsonSource(ME))
                    style.addLayer(LineLayer("nf-trail-glow", TRAIL).withProperties(
                        PropertyFactory.lineColor("#2BB3F3"), PropertyFactory.lineWidth(14f), PropertyFactory.lineBlur(8f),
                        PropertyFactory.lineOpacity(0.55f), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)))
                    style.addLayer(LineLayer("nf-trail-line", TRAIL).withProperties(
                        PropertyFactory.lineColor("#9FF0FF"), PropertyFactory.lineWidth(4f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)))
                    style.addLayer(CircleLayer("nf-me-halo", ME).withProperties(
                        PropertyFactory.circleRadius(22f), PropertyFactory.circleColor("#2EE58B"), PropertyFactory.circleOpacity(0.25f),
                        PropertyFactory.circleBlur(0.6f)))
                    style.addLayer(CircleLayer("nf-me", ME).withProperties(
                        PropertyFactory.circleRadius(8f), PropertyFactory.circleColor("#2EE58B"),
                        PropertyFactory.circleStrokeColor("#FFFFFF"), PropertyFactory.circleStrokeWidth(3f)))
                    holder.value = map to style
                }
            }
        }
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onResume()
        onDispose {
            lifecycle.removeObserver(obs)
            view.onPause(); view.onStop(); view.onDestroy()
        }
    }
    AndroidView({ view }, modifier)

    val size = trail.size
    LaunchedEffect(size, holder.value) {
        val (map, style) = holder.value ?: return@LaunchedEffect
        val last = trail.lastOrNull() ?: return@LaunchedEffect
        val pts = trail.map { Point.fromLngLat(it[1], it[0]) }
        val trailSource = style.getSource(TRAIL) as? GeoJsonSource
        if (pts.size > 1) trailSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts)))
        (style.getSource(ME) as? GeoJsonSource)?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(last[1], last[0])))
        val cam = CameraPosition.Builder().target(LatLng(last[0], last[1])).zoom(16.2).tilt(60.0).bearing(bearing.toDouble()).build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 900)
    }
}
