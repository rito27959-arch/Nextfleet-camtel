package cm.camtel.nextfleet.mobile.app

import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cm.camtel.nextfleet.mobile.tracking.TrackingBus
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Conduite (reprise du tableau de bord de BikeTrackd, MIT) : carte 3D « CAMTEL nuit » qui suit le véhicule avec sa
 * traînée, compteur à arc lumineux, voyants (GPS, réseau, batterie) et statistiques de la mission.
 * Les positions viennent UNIQUEMENT du service de mission (TrackingBus) : hors mission, rien n'est lu ni affiché.
 */
@Composable
fun DriveScreen(demo: Boolean) {
    val ctx = LocalContext.current
    val state = remember { TrackingState.of(ctx) }
    val active = state.active() || demo
    Box(Modifier.fillMaxSize().background(Color(0xFF040B18))) {
        if (!active) Locked() else ActiveDrive(state, demo)
    }
}

@Composable
private fun ActiveDrive(state: TrackingState, demo: Boolean) {
    val ctx = LocalContext.current
    run {
        val trail = remember { mutableStateListOf<DoubleArray>() }
        var speed by remember { mutableFloatStateOf(0f) }
        var bearing by remember { mutableFloatStateOf(0f) }
        var accuracy by remember { mutableDoubleStateOf(99.0) }
        var maxSpeed by remember { mutableFloatStateOf(0f) }
        var distance by remember { mutableDoubleStateOf(0.0) }
        var lastFix by remember { mutableLongStateOf(0L) }
        var points by remember { mutableIntStateOf(TrackingBus.last().points) }
        var pending by remember { mutableIntStateOf(TrackingBus.last().pending) }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        val onFix: (Double, Double, Double?, Double?, Double, Long) -> Unit = { lat, lon, mps, brg, acc, t ->
            trail.lastOrNull()?.let { distance += haversine(it[0], it[1], lat, lon) }
            trail.add(doubleArrayOf(lat, lon))
            if (trail.size > 400) trail.removeAt(0)
            speed = ((mps ?: 0.0) * 3.6).toFloat()
            if (speed > maxSpeed) maxSpeed = speed
            if (brg != null) bearing = brg.toFloat()
            accuracy = acc
            lastFix = t
        }
        DisposableEffect(Unit) {
            val l = TrackingBus.FixListener { lat, lon, mps, brg, acc, t -> onFix(lat, lon, mps, brg, acc, t) }
            val s = TrackingBus.Listener { st -> points = st.points; pending = st.pending }
            TrackingBus.registerFixes(l)
            TrackingBus.register(s)
            onDispose { TrackingBus.unregisterFixes(l); TrackingBus.unregister(s) }
        }
        LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
        if (demo && !state.active()) {
            // Démonstration uniquement (APK de débogage, données fictives) : trajet simulé Yaoundé → Mbalmayo
            LaunchedEffect(Unit) {
                var k = 0
                while (true) {
                    val f = k / 600.0
                    val lat = 3.8667 - 0.35 * f + 0.004 * sin(k / 9.0)
                    val lon = 11.5167 - 0.02 * f + 0.004 * cos(k / 13.0)
                    val sp = 14.0 + 6.0 * sin(k / 20.0)
                    onFix(lat, lon, sp, 190.0 + 20 * sin(k / 15.0), 6.0, System.currentTimeMillis())
                    k++; delay(700)
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                DriveMap(trail, bearing, Modifier.fillMaxSize())
                // fondu de la carte vers le tableau de bord
                Box(Modifier.fillMaxWidth().height(120.dp).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF040B18)))))
                Row(Modifier.statusBarsPadding().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val fresh = now - lastFix < 15_000
                    Light("GPS", if (lastFix == 0L) Nf.Red else if (!fresh) Nf.Orange else if (accuracy > 30) Nf.Orange else Nf.Green, blinking = !fresh)
                    Light("RÉSEAU", if (pending > 50) Nf.Orange else Nf.Green)
                    val bat = battery(ctx)
                    Light("BAT $bat%", if (bat in 0..15) Nf.Red else if (bat in 16..30) Nf.Orange else Nf.Green, blinking = bat in 0..15)
                    if (demo && !state.active()) Light("DÉMO", Nf.Orange)
                }
            }
            Dashboard(speed, maxSpeed, distance, state.startedAt()?.toEpochMilli(), now, points, pending)
        }
    }
}

@Composable
private fun Locked() {
    Box(Modifier.fillMaxSize()) {
        BrandBackdrop(Modifier.fillMaxSize(), seed = 21, count = 5)
        Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppGlyph(84.dp)
            Spacer(Modifier.height(24.dp))
            Text("Le GPS est éteint", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("La conduite s'affiche pendant une mission démarrée. En dehors, aucune position n'est lue ni envoyée.",
                color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun Light(label: String, color: Color, blinking: Boolean = false) {
    var on by remember { mutableStateOf(true) }
    if (blinking && motionEnabled()) LaunchedEffect(Unit) { while (true) { delay(550); on = !on } }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color(0xD9081428)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Dot(if (on || !blinking) color else color.copy(alpha = 0.25f), 8.dp)
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

/** Compteur : arc 270° en dégradé (vert → orange → rouge au-delà de 90 km/h), aiguille lumineuse, grand chiffre. */
@Composable
private fun Dashboard(speed: Float, maxSpeed: Float, distanceM: Double, startedMs: Long?, now: Long, points: Int, pending: Int) {
    val shown by animateFloatAsState(speed, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), label = "speed")
    val scale = 120f
    val p = (shown / scale).coerceIn(0f, 1f)
    val color = when {
        shown >= 90 -> Nf.Red
        shown >= 60 -> Nf.Orange
        else -> Nf.SkySoft
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFF040B18)).padding(horizontal = 18.dp).padding(bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 16.dp.toPx()
                val r = size.minDimension / 2 - stroke
                val tl = Offset(center.x - r, center.y - r)
                val sz = Size(r * 2, r * 2)
                drawArc(Color.White.copy(alpha = 0.07f), 135f, 270f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                // graduations
                for (i in 0..12) {
                    val a = Math.toRadians(135.0 + 270.0 * i / 12)
                    val r1 = r - stroke * 1.1f
                    val r2 = r1 - if (i % 3 == 0) 10.dp.toPx() else 5.dp.toPx()
                    drawLine(Color.White.copy(alpha = if (i % 3 == 0) 0.45f else 0.18f),
                        Offset(center.x + r1 * cos(a).toFloat(), center.y + r1 * sin(a).toFloat()),
                        Offset(center.x + r2 * cos(a).toFloat(), center.y + r2 * sin(a).toFloat()), strokeWidth = 2.dp.toPx())
                }
                if (p > 0.001f) {
                    drawArc(color.copy(alpha = 0.22f), 135f, 270f * p, false, tl, sz, style = Stroke(stroke * 2.2f, cap = StrokeCap.Round))
                    drawArc(Brush.sweepGradient(listOf(Nf.Sky, Nf.BlueBright, color, Nf.Sky), center), 135f, 270f * p, false, tl, sz,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                    val a = Math.toRadians(135.0 + 270.0 * p)
                    val head = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
                    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.8f), Color.Transparent), head, 22.dp.toPx()), 22.dp.toPx(), head)
                    drawCircle(Color.White, 6.dp.toPx(), head)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shown.toInt().toString(), color = Color.White, fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 72.sp)
                Text("km/h", color = Nf.OnDarkMuted, style = MaterialTheme.typography.labelLarge)
            }
        }
        val secs = if (startedMs == null) 0 else ((now - startedMs) / 1000).coerceAtLeast(0)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(String.format(java.util.Locale.FRANCE, "%.1f", distanceM / 1000), "km", "Parcourus", Modifier.weight(1f), dark = true)
            StatTile("%d:%02d".format(secs / 3600, (secs / 60) % 60), "", "En mission", Modifier.weight(1f), dark = true)
            StatTile(maxSpeed.toInt().toString(), "km/h", "Vitesse max", Modifier.weight(1f), dark = true)
        }
        Spacer(Modifier.height(8.dp))
        Text("$points positions enregistrées" + (if (pending > 0) " · $pending en attente d'envoi" else " · toutes envoyées"),
            color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun battery(ctx: android.content.Context): Int {
    val bm = ctx.getSystemService(android.content.Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
    return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}

private fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = (lat2 - lat1) * PI / 180
    val dLon = (lon2 - lon1) * PI / 180
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * PI / 180) * cos(lat2 * PI / 180) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * asin(sqrt(a))
}
