package cm.camtel.nextfleet.mobile.app

import android.app.Activity
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import cm.camtel.nextfleet.designsystem.NfTokens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.tracking.TrackingBus
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import cm.camtel.nextfleet.mobile.ui.FieldActivity
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Conduite — « Nuit » forcée (jetons color.driving.*, quel que soit le thème), AUCUNE animation, cibles de 76 dp,
 * texte ≥ 7:1. De haut en bas : pastilles d'état (GPS toujours visible), la seule surface citron (« regarde ici » :
 * cap et mission), carte MapLibre aux couleurs Nuit, vitesse de 150 sp, trois chiffres, bon carburant en rose,
 * « ! » (signaler un problème) et « Arrivé à … → ».
 * Les positions viennent UNIQUEMENT du service de mission (TrackingBus) : hors mission, rien n'est lu ni affiché.
 */
@Composable
fun DriveScreen(flow: MissionFlow, demo: Boolean, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val state = remember(flow.reloads) { TrackingState.of(ctx) }
    val active = state.active() || demo
    CompositionLocalProvider(LocalDriving provides true) {
        SystemBars(lightIcons = true)
        Box(Modifier.fillMaxSize().background(Nf.colors.drivingBackground)) {
            if (!active) Locked(flow, onExit) else ActiveDrive(flow, state, demo, onExit)
        }
    }
}

@Composable
private fun ActiveDrive(flow: MissionFlow, state: TrackingState, demo: Boolean, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val c = Nf.colors
    val trail = remember { mutableStateListOf<DoubleArray>() }
    var speed by remember { mutableFloatStateOf(0f) }
    var bearing by remember { mutableFloatStateOf(0f) }
    var accuracy by remember { mutableDoubleStateOf(99.0) }
    var distance by remember { mutableDoubleStateOf(0.0) }
    var lastFix by remember { mutableLongStateOf(0L) }
    var points by remember { mutableIntStateOf(TrackingBus.last().points) }
    var pending by remember { mutableIntStateOf(TrackingBus.last().pending) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var bon by remember { mutableStateOf<Models.FuelOrder?>(null) }
    val onFix: (Double, Double, Double?, Double?, Double, Long) -> Unit = { lat, lon, mps, brg, acc, t ->
        trail.lastOrNull()?.let { distance += haversine(it[0], it[1], lat, lon) }
        trail.add(doubleArrayOf(lat, lon))
        if (trail.size > 400) trail.removeAt(0)
        speed = ((mps ?: 0.0) * 3.6).toFloat()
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
    val mission = flow.active
    LaunchedEffect(mission?.registration) {
        io { it.fuelOrders().toList() }.onSuccess { l -> bon = l.firstOrNull { it.usable() && it.registration == mission?.registration } ?: l.firstOrNull { it.usable() } }
    }
    if (demo && !state.active()) {
        // Démonstration uniquement (APK de débogage, données fictives) : trajet simulé Yaoundé → Mbalmayo
        LaunchedEffect(Unit) {
            var k = 0
            while (true) {
                val f = k / 600.0
                onFix(3.8667 - 0.35 * f + 0.004 * sin(k / 9.0), 11.5167 - 0.02 * f + 0.004 * cos(k / 13.0),
                    14.0 + 6.0 * sin(k / 20.0), 190.0 + 20 * sin(k / 15.0), 6.0, System.currentTimeMillis())
                k++; delay(700)
            }
        }
    }
    val fresh = now - lastFix < 15_000
    val destination = mission?.destination ?: state.reference() ?: "destination"
    val started = state.startedAt()?.toEpochMilli() ?: mission?.startedAt?.toEpochMilli()
    val secs = if (started == null) 0 else ((now - started) / 1000).coerceAtLeast(0)
    val activity = ctx as Activity

    var maxSpeed by remember { mutableFloatStateOf(0f) }
    if (speed > maxSpeed) maxSpeed = speed
    val bat = remember(now / 60_000) { battery(ctx) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = Space.s4, vertical = Space.s2),
        verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        // 1. pastilles d'état — le GPS est toujours visible
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            when {
                lastFix == 0L -> StatusChip(Statut.ATTENTION, "GPS · recherche", driving = true)
                !fresh || accuracy > 30 -> StatusChip(Statut.ATTENTION, "GPS · faible", driving = true)
                else -> StatusChip(Statut.CONFORME, "GPS · mission", driving = true)
            }
            Spacer(Modifier.weight(1f))
            if (pending > 0) OutlineChip("Hors ligne · $pending en file")
            else if (demo && !state.active()) OutlineChip("Démonstration")
        }
        // 2. la seule surface citron : le cap réel du véhicule et la destination de la mission
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.drivingHighlight).padding(Space.s4)
            .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
            Box(Modifier.size(Target.driving).clip(RoundedCornerShape(Radius.lg)).background(c.drivingOnHighlight), contentAlignment = Alignment.Center) {
                // flèche orientée selon le cap GPS (nord en haut)
                Arrow(c.drivingHighlight, Modifier.size(IconSize.xl + Space.s2), angle = bearing - 90f)
            }
            Column(Modifier.weight(1f)) {
                Text(destination, style = Nf.type.headline, color = c.drivingOnHighlight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Cap ${cardinal(bearing)} · ${mission?.reference ?: state.reference() ?: ""}", style = Nf.type.title.copy(fontSize = Nf.type.bodyLarge.fontSize * 1.12f),
                    color = c.drivingOnHighlight, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // 3. carte Nuit (prend toute la hauteur libre : pas de vide)
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(Radius.xl)).background(c.drivingMapLand)) {
            NfMap(drivingPalette(), Modifier.fillMaxSize(), trail = trail, bearing = bearing, follow = true)
        }
        // 4. vitesse — Bricolage condensé 150 sp, chiffres tabulaires, sans animation
        Row(verticalAlignment = Alignment.Bottom) {
            Text(speed.toInt().toString(), style = Nf.type.speed.copy(lineHeight = Nf.type.speed.fontSize, lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                androidx.compose.ui.text.style.LineHeightStyle.Alignment.Bottom, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)),
                color = c.drivingText, modifier = Modifier.semantics { contentDescription = "${speed.toInt()} kilomètres heure" })
            Spacer(Modifier.width(Space.s2))
            Text("km/h", style = Nf.type.title, color = c.drivingTextSecondary, modifier = Modifier.padding(bottom = Space.s4))
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = Space.s4)) {
                Text(maxSpeed.toInt().toString(), style = Nf.type.titleLarge, color = c.drivingText)
                Text("max. du trajet", style = Nf.type.caption, color = c.drivingTextSecondary)
            }
        }
        // 5. trois chiffres utiles au conducteur
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            DriveStat(String.format(Locale.FRANCE, "%.1f", distance / 1000), "km", "parcourus", Modifier.weight(1f))
            DriveStat("%d:%02d".format(secs / 3600, (secs / 60) % 60), "", "en route", Modifier.weight(1f))
            DriveStat(if (bat >= 0) bat.toString() else "—", if (bat >= 0) "%" else "", "batterie", Modifier.weight(1f))
        }
        // 6. bon carburant actif (rose, le ticket du conducteur)
        bon?.let { b ->
            Row(Modifier.fillMaxWidth().heightIn(min = Target.standard).clip(RoundedCornerShape(Radius.lg)).background(c.expressiveRose)
                .padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                Text("Bon carburant actif", style = Nf.type.body, color = c.expressiveOnRose, modifier = Modifier.weight(1f))
                Text("${b.orderNumber} · ${groupFr(Math.round(b.authorizedLiters - b.deliveredLiters))} L", style = Nf.type.title.copy(fontSize = Nf.type.bodyLarge.fontSize),
                    color = c.expressiveOnRose, maxLines = 1)
            }
        }
        // 7. actions de 76 dp
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Target.driving).clip(CircleShape).background(c.expressiveRose)
                .pressable({ activity.startActivity(FieldActivity.open(activity, FieldActivity.WORK)) }, label = "Signaler un problème")
                .semantics { contentDescription = "Signaler un problème" }, contentAlignment = Alignment.Center) {
                Text("!", style = Nf.type.titleLarge, color = c.expressiveOnRose)
            }
            PillButton("Arrivé à $destination", Modifier.weight(1f), kind = PillKind.ACTION, height = Target.driving, trailingArrow = true,
                enabled = mission != null || demo, style = Nf.type.title) {
                mission?.let { flow.requestFinish(it, fromDrive = true) }
            }
        }
    }
}

/** Pastille en contour lavande (7,27:1 sur la surface de nuit) : information secondaire. */
@Composable
private fun OutlineChip(text: String) {
    val c = Nf.colors
    Text(text, style = Nf.type.label, color = c.drivingTextSecondary, maxLines = 1, modifier = Modifier.clip(PillShape)
        .border(NfTokens.Size.Border.hairline * 2, c.drivingTextSecondary, PillShape).padding(horizontal = Space.s3, vertical = Space.s2))
}

private fun cardinal(b: Float): String {
    val names = listOf("nord", "nord-est", "est", "sud-est", "sud", "sud-ouest", "ouest", "nord-ouest")
    return names[(((b % 360 + 360) % 360 + 22.5f) / 45f).toInt() % 8]
}

@Composable
private fun DriveStat(value: String, unit: String, label: String, modifier: Modifier = Modifier) {
    val c = Nf.colors
    Column(modifier.clip(RoundedCornerShape(Radius.lg)).background(c.drivingSurface).padding(horizontal = Space.s3, vertical = Space.s3)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = Nf.type.titleLarge, color = c.drivingText, maxLines = 1)
            if (unit.isNotEmpty()) Text(unit, style = Nf.type.title, color = c.drivingText, maxLines = 1)
        }
        Text(label, style = Nf.type.caption, color = c.drivingTextSecondary, maxLines = 1)
    }
}

/** Hors mission : GPS éteint, rien n'est lu. */
@Composable
private fun Locked(flow: MissionFlow, onExit: () -> Unit) {
    val c = Nf.colors
    val next = flow.authorized.firstOrNull()
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Space.s6).padding(bottom = barClearance()),
        verticalArrangement = Arrangement.Center) {
        StatusChip(Statut.INFO, "GPS éteint", driving = true)
        Spacer(Modifier.height(Space.s6))
        Canvas(Modifier.fillMaxWidth().height(Target.driving * 2)) {
            // tracé en pointillés « en attente » : la route ne s'allume qu'au démarrage
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, size.height * 0.8f)
                cubicTo(size.width * 0.3f, size.height * 0.9f, size.width * 0.45f, size.height * 0.1f, size.width, size.height * 0.25f)
            }
            drawPath(p, c.drivingSurface, style = Stroke(Space.s3.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(Space.s4.toPx(), Space.s4.toPx()))))
            drawCircle(c.drivingTextSecondary, Space.s3.toPx(), Offset(0f, size.height * 0.8f))
        }
        Spacer(Modifier.height(Space.s6))
        Text("Pas de mission, pas de GPS.", style = Nf.type.headline, color = c.drivingText)
        Spacer(Modifier.height(Space.s3))
        Text("La conduite s'affiche pendant une mission démarrée. En dehors, aucune position n'est lue ni envoyée.",
            style = Nf.type.bodyLarge, color = c.drivingTextSecondary)
        Spacer(Modifier.height(Space.s8))
        if (next != null) {
            PillButton("Démarrer ${next.reference}", Modifier.fillMaxWidth(), kind = PillKind.ACTION, height = Target.driving, trailingArrow = true) {
                flow.starting = next
            }
            Spacer(Modifier.height(Space.s3))
        }
        PillButton("Retour à l'accueil", Modifier.fillMaxWidth().heightIn(min = Target.driving), kind = PillKind.ON_DARK, height = Target.driving, onClick = onExit)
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
