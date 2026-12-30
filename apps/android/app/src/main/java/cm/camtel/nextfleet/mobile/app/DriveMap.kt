package cm.camtel.nextfleet.mobile.app

import android.os.Bundle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import cm.camtel.nextfleet.designsystem.toPath
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.cos

private const val TRAIL = "nf-trail"
private const val ME = "nf-me"
private const val FLEET = "nf-fleet"

/**
 * Carte stylée par les jetons du design system : le style vectoriel embarqué (« style-camtel-nuit.json », tuiles
 * OpenFreeMap / OpenStreetMap) est rechargé puis REPEINT couche par couche avec [MapPalette] — jetons color.map.*
 * hors conduite, color.driving.* en conduite. Aucune couleur du style d'origine ne reste visible.
 */
data class MapPalette(
    val land: Color, val water: Color, val road: Color, val roadMinor: Color, val label: Color, val labelHalo: Color,
    val building: Color, val route: Color, val vehicle: Color, val vehicleOutline: Color, val geofence: Color, val stopped: Color,
    /** Couleurs DISTINCTES d'« attention » (◆) et d'« alerte » (▲) : la forme porte le sens, la couleur le confirme. */
    val attention: Color = geofence, val alert: Color = geofence,
)

/** Palette « Nuit » de conduite (jetons color.driving.*), identique en clair et en sombre. */
@Composable
fun drivingPalette(): MapPalette {
    val c = Nf.colors
    return MapPalette(
        land = c.drivingMapLand, water = c.drivingBackground, road = c.drivingTextSecondary, roadMinor = c.drivingSurface,
        label = c.drivingText, labelHalo = c.drivingBackground, building = c.drivingSurface, route = c.drivingMapRoute,
        // le véhicule en crème : la seule mandarine de la conduite est la pilule d'action (driving.action)
        vehicle = c.drivingText, vehicleOutline = c.drivingBackground, geofence = c.drivingTextSecondary, stopped = c.drivingText,
    )
}

/** Palette du thème courant (jetons color.map.*). */
@Composable
fun themePalette(): MapPalette {
    val c = Nf.colors
    return MapPalette(
        land = c.mapLand, water = c.mapWater, road = c.mapRoad, roadMinor = c.mapRoad, label = c.mapLabel, labelHalo = c.mapRoad,
        building = c.surfaceSunken, route = c.mapRoute, vehicle = c.mapVehicle, vehicleOutline = c.mapVehicleOutline,
        geofence = c.mapGeofence, stopped = c.mapVehicle, attention = c.statusWarningContent, alert = c.statusDangerContent,
    )
}

/** Véhicule de la vue flotte : position, libellé (plaque + état) et statut (forme). */
class MapMarker(val id: String, val lat: Double, val lon: Double, val label: String, val statut: Statut)

/**
 * Faux en recette JVM (Robolectric) : le moteur natif MapLibre ne peut pas s'y charger. La carte est alors remplacée
 * par l'aperçu schématique — le même qui sert de repli si le moteur échoue sur un téléphone.
 */
val LocalMapsEnabled = staticCompositionLocalOf { true }

/**
 * Carte NexFleet. [follow] : caméra qui suit la dernière position de [trail] (conduite) — déplacement instantané,
 * jamais animé. Sinon cadrage sur [markers] (vue flotte).
 */
@Composable
fun NfMap(palette: MapPalette, modifier: Modifier = Modifier, trail: List<DoubleArray> = emptyList(), bearing: Float = 0f,
          markers: List<MapMarker> = emptyList(), follow: Boolean = false) {
    val ctx = LocalContext.current
    val enabled = LocalMapsEnabled.current
    val available = remember(enabled) { enabled && runCatching { MapLibre.getInstance(ctx); true }.getOrDefault(false) }
    if (!available) {
        SchematicMap(palette, trail, markers, modifier)
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val textSize = Nf.type.caption.fontSize.value
    val boundsPad = with(androidx.compose.ui.platform.LocalDensity.current) { Space.s16.roundToPx() }
    val holder = remember { mutableStateOf<Pair<MapLibreMap, Style>?>(null) }
    val view = remember {
        MapView(ctx).apply {
            onCreate(Bundle())
            getMapAsync { map ->
                map.uiSettings.isAttributionEnabled = true
                map.uiSettings.isLogoEnabled = false
                map.uiSettings.isCompassEnabled = false
                map.uiSettings.isRotateGesturesEnabled = !follow
                map.cameraPosition = CameraPosition.Builder().target(LatLng(3.8667, 11.5167)).zoom(if (follow) 14.0 else 7.0)
                    .tilt(if (follow) 55.0 else 0.0).build()
                map.setStyle(Style.Builder().fromUri("asset://style-camtel-nuit.json")) { style ->
                    repaint(style, palette, threeD = follow)
                    style.addSource(GeoJsonSource(TRAIL))
                    style.addSource(GeoJsonSource(ME))
                    style.addSource(GeoJsonSource(FLEET))
                    style.addLayer(LineLayer("nf-trail-line", TRAIL).withProperties(
                        PropertyFactory.lineColor(palette.route.toArgb()), PropertyFactory.lineWidth(Space.s2.value),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)))
                    style.addLayer(CircleLayer("nf-me", ME).withProperties(
                        PropertyFactory.circleRadius(Space.s3.value), PropertyFactory.circleColor(palette.vehicle.toArgb()),
                        PropertyFactory.circleStrokeColor(palette.vehicleOutline.toArgb()), PropertyFactory.circleStrokeWidth(NfTokens.Size.Border.focus.value)))
                    // pastille claire puis GLYPHE de statut (● ■ ◆ ▲) : le statut ne repose jamais sur la seule couleur
                    style.addLayer(CircleLayer("nf-fleet-dot", FLEET).withProperties(
                        PropertyFactory.circleRadius(Space.s4.value), PropertyFactory.circleColor(palette.vehicleOutline.toArgb()),
                        PropertyFactory.circleStrokeWidth(NfTokens.Size.Border.hairline.value), PropertyFactory.circleStrokeColor(palette.label.toArgb())))
                    style.addLayer(SymbolLayer("nf-fleet-glyph", FLEET).withProperties(
                        PropertyFactory.textField(Expression.get("glyph")), PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                        PropertyFactory.textSize(Space.s5.value), PropertyFactory.textAllowOverlap(true), PropertyFactory.textIgnorePlacement(true),
                        PropertyFactory.textColor(Expression.match(Expression.get("statut"), Expression.color(palette.stopped.toArgb()),
                            Expression.stop(Statut.CONFORME.name, Expression.color(palette.route.toArgb())),
                            Expression.stop(Statut.ATTENTION.name, Expression.color(palette.attention.toArgb())),
                            Expression.stop(Statut.ALERTE.name, Expression.color(palette.alert.toArgb()))))))
                    style.addLayer(SymbolLayer("nf-fleet-label", FLEET).withProperties(
                        PropertyFactory.textField(Expression.get("label")), PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                        PropertyFactory.textSize(textSize), PropertyFactory.textOffset(arrayOf(0f, 1.4f)), PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                        PropertyFactory.textColor(palette.label.toArgb()), PropertyFactory.textHaloColor(palette.labelHalo.toArgb()),
                        PropertyFactory.textHaloWidth(NfTokens.Size.Border.focus.value)))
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
        if (pts.size > 1) (style.getSource(TRAIL) as? GeoJsonSource)?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts)))
        (style.getSource(ME) as? GeoJsonSource)?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(last[1], last[0])))
        if (follow) {
            // conduite : aucune animation, la caméra se place directement
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder().target(LatLng(last[0], last[1])).zoom(16.0).tilt(55.0).bearing(bearing.toDouble()).build()))
        }
    }
    val key = markers.joinToString { it.id + it.lat + it.lon + it.statut }
    LaunchedEffect(key, holder.value) {
        val (map, style) = holder.value ?: return@LaunchedEffect
        if (markers.isEmpty()) return@LaunchedEffect
        val features = markers.map { m ->
            Feature.fromGeometry(Point.fromLngLat(m.lon, m.lat)).apply { addStringProperty("label", m.label); addStringProperty("statut", m.statut.name)
                addStringProperty("glyph", m.statut.meta.glyph) }
        }
        (style.getSource(FLEET) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(features))
        if (markers.size == 1) map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(markers[0].lat, markers[0].lon), 11.0))
        else map.moveCamera(CameraUpdateFactory.newLatLngBounds(
            LatLngBounds.Builder().includes(markers.map { LatLng(it.lat, it.lon) }).build(), boundsPad))
    }
}

/** Repeint le style vectoriel embarqué avec la palette des jetons (couches connues du style partagé). */
private fun repaint(style: Style, p: MapPalette, threeD: Boolean) {
    fun set(id: String, vararg v: PropertyValue<*>) { style.getLayer(id)?.setProperties(*v) }
    fun hide(id: String) = set(id, PropertyFactory.visibility(Property.NONE))
    set("background", PropertyFactory.backgroundColor(p.land.toArgb()))
    listOf("landcover-wood", "landcover-grass", "park", "hillshade", "boundary-country-glow", "road-major-glow").forEach(::hide)
    set("landuse-urban", PropertyFactory.fillColor(p.building.toArgb()), PropertyFactory.fillOpacity(0.5f))
    set("water", PropertyFactory.fillColor(p.water.toArgb()))
    set("waterway", PropertyFactory.lineColor(p.water.toArgb()))
    set("aeroway", PropertyFactory.lineColor(p.roadMinor.toArgb()))
    set("rail", PropertyFactory.lineColor(p.roadMinor.toArgb()))
    listOf("boundary-region", "boundary-country").forEach { set(it, PropertyFactory.lineColor(p.label.toArgb()), PropertyFactory.lineOpacity(0.35f)) }
    set("road-minor", PropertyFactory.lineColor(p.roadMinor.toArgb()))
    set("road-secondary", PropertyFactory.lineColor(p.road.toArgb()))
    set("road-major", PropertyFactory.lineColor(p.road.toArgb()))
    if (threeD) set("building-3d", PropertyFactory.fillExtrusionColor(p.building.toArgb()), PropertyFactory.fillExtrusionOpacity(0.8f))
    else hide("building-3d")
    listOf("road-label", "water-label", "place-village", "place-town", "place-city", "place-country").forEach {
        set(it, PropertyFactory.textColor(p.label.toArgb()), PropertyFactory.textHaloColor(p.labelHalo.toArgb()))
    }
}

/**
 * Aperçu schématique (repli honnête, pas une fausse carte) : le tracé réel de la mission et les véhicules, projetés
 * sur un fond uni aux couleurs de la carte, avec un quadrillage neutre. Aucune rue n'est inventée.
 */
@Composable
fun SchematicMap(p: MapPalette, trail: List<DoubleArray>, markers: List<MapMarker>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val labelStyle = Nf.type.label.copy(color = p.label)
    val captionStyle = Nf.type.caption
    Box(modifier.background(p.land)) {
        Canvas(Modifier.fillMaxSize()) {
            val hair = NfTokens.Size.Border.hairline.toPx()
            val step = Space.s8.toPx()
            var x = 0f
            while (x < size.width) { drawLine(p.roadMinor, Offset(x, 0f), Offset(x, size.height), hair); x += step }
            var y = 0f
            while (y < size.height) { drawLine(p.roadMinor, Offset(0f, y), Offset(size.width, y), hair); y += step }
            val pts = trail.map { it[0] to it[1] } + markers.map { it.lat to it.lon }
            if (pts.isEmpty()) return@Canvas
            val minLat = pts.minOf { it.first }; val maxLat = pts.maxOf { it.first }
            val minLon = pts.minOf { it.second }; val maxLon = pts.maxOf { it.second }
            val k = cos(Math.toRadians((minLat + maxLat) / 2))
            val spanX = ((maxLon - minLon) * k).coerceAtLeast(0.004); val spanY = (maxLat - minLat).coerceAtLeast(0.004)
            val pad = Space.s12.toPx()
            val scale = minOf((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY).toFloat()
            fun pr(lat: Double, lon: Double) = Offset(
                size.width / 2 + (((lon - (minLon + maxLon) / 2) * k) * scale).toFloat(),
                size.height / 2 - ((lat - (minLat + maxLat) / 2) * scale).toFloat())
            if (trail.size > 1) {
                val path = Path()
                trail.forEachIndexed { i, t -> val o = pr(t[0], t[1]); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
                drawPath(path, p.route, style = Stroke(Space.s2.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val ring = NfTokens.Size.Border.focus.toPx()
            trail.lastOrNull()?.let { t ->
                val o = pr(t[0], t[1])
                drawCircle(p.vehicleOutline, Space.s3.toPx() + ring, o)
                drawCircle(p.vehicle, Space.s3.toPx(), o)
            }
            markers.forEach { m ->
                val o = pr(m.lat, m.lon)
                val col = when (m.statut) { Statut.CONFORME -> p.route; Statut.INFO -> p.stopped; Statut.ATTENTION -> p.attention; Statut.ALERTE -> p.alert }
                val r = Space.s3.toPx()
                drawCircle(p.vehicleOutline, r + ring * 2, o)
                translate(o.x - r, o.y - r) {
                    val sc = 2 * r / 24f
                    scale(sc, sc, Offset.Zero) { drawPath(m.statut.meta.toPath(), col) }
                }
                val t = measurer.measure(m.label, labelStyle)
                val tl = Offset(o.x - t.size.width / 2f, o.y + r + Space.s2.toPx())
                val padX = Space.s2.toPx(); val padY = Space.s1.toPx()
                drawRoundRect(p.labelHalo, tl - Offset(padX, padY), Size(t.size.width + 2 * padX, t.size.height + 2 * padY),
                    CornerRadius(Radius.sm.toPx()))
                drawText(t, topLeft = tl)
            }
        }
        val night = LocalDriving.current
        Text(if (night) "Carte indisponible" else "Aperçu schématique · carte indisponible", style = if (night) NfDrivingText else captionStyle, color = p.label,
            modifier = Modifier.align(Alignment.BottomStart).padding(Space.s3).clip(PillShape).background(p.labelHalo)
                .padding(horizontal = Space.s3, vertical = Space.s1))
    }
}

