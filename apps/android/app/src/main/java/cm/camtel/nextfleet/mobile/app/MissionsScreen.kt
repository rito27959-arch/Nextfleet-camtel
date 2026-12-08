package cm.camtel.nextfleet.mobile.app

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingBus
import cm.camtel.nextfleet.mobile.tracking.TrackingService
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import cm.camtel.nextfleet.mobile.ui.FieldActivity
import cm.camtel.nextfleet.mobile.ui.PapersActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val NOTICE = "NOTICE-GPS-v1"
private val WHEN = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.FRANCE).withZone(ZoneId.of("Africa/Douala"))

/**
 * Missions : la mission en cours en grand (bandeau animé, chrono, points envoyés), puis les missions autorisées et
 * les actions terrain (bon carburant, plein, panne, contrôle, papiers) selon les droits du compte.
 * Démarrage : information explicite sur la localisation + relevé du compteur, puis autorisations Android.
 */
@Composable
fun MissionsScreen(session: Session, onDrive: () -> Unit, onThread: (String) -> Unit, autoStart: Boolean = false, onFuel: (FuelMode, String?) -> Unit = { _, _ -> }) {
    val ctx = LocalContext.current
    val activity = ctx as Activity
    val scope = rememberCoroutineScope()
    var missions by remember { mutableStateOf<List<Models.Mission>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var starting by remember { mutableStateOf<Models.Mission?>(null) }
    var finishing by remember { mutableStateOf<Models.Mission?>(null) }
    var pendingStart by remember { mutableStateOf<Pair<Models.Mission, Double?>?>(null) }
    var alert by remember { mutableStateOf<Pair<String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        io { it.missions() }.onSuccess { missions = it.toList(); error = null }.onFailure { error = it.readable() }
    }

    fun doStart(m: Models.Mission, km: Double?) {
        busy = true
        scope.launch {
            val st = TrackingState.of(ctx)
            io { it.start(m.id, NOTICE, st.deviceId(), km) }.onSuccess { r ->
                st.begin(r.mission.id, r.mission.reference, r.mission.startedAt, r.missionToken, r.gatewayUrl, NexFleetApp.get().repository().isDemo)
                TrackingService.start(ctx)
                reload++
            }.onFailure { alert = "Démarrage impossible" to it.readable() }
            busy = false
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val p = pendingStart
        pendingStart = null
        val ok = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true || granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (p != null && ok) doStart(p.first, p.second)
        else if (p != null) alert = "Localisation refusée" to "La mission ne peut pas démarrer sans localisation. Vous pouvez l'autoriser dans les réglages Android de NexFleet."
    }

    // Recette automatisée (APK de débogage, démonstration) : démarre la première mission autorisée, comme le ferait le
    // conducteur après avoir lu la notice ; la localisation suit le vrai chemin (service, GPS du téléphone ou de l'émulateur).
    LaunchedEffect(missions, autoStart) {
        val l = missions ?: return@LaunchedEffect
        if (!autoStart || TrackingState.of(ctx).active()) return@LaunchedEffect
        l.firstOrNull { it.status == Models.MissionStatus.AUTHORIZED }?.let { doStart(it, 61204.0) }
    }

    val list = missions
    val active = list?.firstOrNull { it.status == Models.MissionStatus.ACTIVE }
    val authorized = list?.filter { it.status == Models.MissionStatus.AUTHORIZED }.orEmpty()
    val others = list?.filter { it.status != Models.MissionStatus.ACTIVE && it.status != Models.MissionStatus.AUTHORIZED }.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 120.dp)) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 18.dp, bottom = 8.dp, start = 4.dp)) {
                Text(greeting() + ", " + session.displayName.substringBefore(' ').substringBefore('('), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Missions", style = MaterialTheme.typography.headlineLarge)
            }
        }
        if (list == null && error == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = Nf.Blue) } }
        error?.let { e ->
            item {
                NfCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(e, color = Nf.RedText, style = MaterialTheme.typography.bodyMedium)
                        TintedButton("Réessayer") { reload++ }
                    }
                }
            }
        }
        if (active != null) item { ActiveHero(active, onDrive, onThread, onFinish = { finishing = active }) }
        if (list != null && active == null && authorized.isEmpty()) {
            item {
                NfCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Column(Modifier.padding(22.dp)) {
                        Text("Aucune mission à démarrer", style = MaterialTheme.typography.titleMedium)
                        Text("Les missions autorisées par votre gestionnaire apparaissent ici.", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (authorized.isNotEmpty()) item { SectionTitle("À démarrer") }
        items(authorized, key = { it.id }) { m ->
            MissionCard(m, trailing = {
                if (session.can(Permission.MISSION_DRIVE) && active == null) TintedButton("Démarrer") { starting = m }
            })
        }
        item { FieldTiles(session, active?.registration ?: authorized.firstOrNull()?.registration, activity) { onFuel(it, active?.registration ?: authorized.firstOrNull()?.registration) } }
        if (others.isNotEmpty()) item { SectionTitle("Historique") }
        items(others, key = { it.id }) { m -> MissionCard(m, trailing = {}) }
    }

    starting?.let { m ->
        OdometerDialog(
            title = "Démarrer ${m.reference} ?",
            body = "La position du téléphone sera enregistrée uniquement pendant cette mission, jusqu'à sa clôture. Une notification reste affichée tant que la localisation est active. Notice $NOTICE.",
            confirm = "Démarrer", busy = busy,
            onDismiss = { starting = null },
        ) { km ->
            starting = null
            pendingStart = m to km
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            permissions.launch(perms.toTypedArray())
        }
    }
    finishing?.let { m ->
        OdometerDialog(
            title = "Terminer ${m.reference} ?",
            body = "La localisation s'arrête immédiatement. Plus aucune position ne sera acceptée pour cette mission.",
            confirm = "Terminer", busy = busy, onDismiss = { finishing = null },
        ) { km ->
            busy = true
            scope.launch {
                io { it.finish(m.id, km) }.onSuccess {
                    TrackingState.of(ctx).end()
                    TrackingService.stop(ctx)
                    TrackingService.drain(ctx)
                    finishing = null
                    reload++
                }.onFailure { alert = "Clôture impossible" to it.readable() }
                busy = false
            }
        }
    }
    alert?.let { (t, b) ->
        AlertDialog(onDismissRequest = { alert = null }, confirmButton = { TextButton({ alert = null }) { Text("OK") } },
            title = { Text(t) }, text = { Text(b) })
    }
}

private fun greeting(): String {
    val h = java.time.LocalTime.now(ZoneId.of("Africa/Douala")).hour
    return if (h < 18) "Bonjour" else "Bonsoir"
}

@Composable
private fun ActiveHero(m: Models.Mission, onDrive: () -> Unit, onThread: (String) -> Unit, onFinish: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var points by remember { mutableIntStateOf(TrackingBus.last().points) }
    var pending by remember { mutableIntStateOf(TrackingBus.last().pending) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    DisposableEffect(Unit) {
        val l = TrackingBus.Listener { s -> points = s.points; pending = s.pending }
        TrackingBus.register(l)
        onDispose { TrackingBus.unregister(l) }
    }
    val started = m.startedAt
    val elapsed = if (started == null) 0L else Duration.between(started, Instant.ofEpochMilli(now)).seconds.coerceAtLeast(0)
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).shadow(22.dp, RoundedCornerShape(30.dp), spotColor = Nf.Blue)
            .clip(RoundedCornerShape(30.dp)).height(250.dp),
    ) {
        BrandBackdrop(Modifier.matchParentSize(), seed = 9, count = 5)
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Dot(Nf.Green, 9.dp)
                Text("EN COURS · GPS ACTIF", color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(10.dp))
            Text(m.reference + " · " + m.registration, color = Nf.OnDarkMuted, style = MaterialTheme.typography.labelMedium)
            Text(m.destination ?: m.purpose ?: "", color = Color.White, style = MaterialTheme.typography.headlineMedium, maxLines = 2)
            Spacer(Modifier.height(6.dp))
            Text("%d:%02d:%02d".format(elapsed / 3600, (elapsed / 60) % 60, elapsed % 60) + "  ·  $points points" +
                if (pending > 0) " · $pending en attente" else "", color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroButton("Conduite", Modifier.weight(1f), filled = true, onClick = onDrive)
                if (m.conversationId != null) HeroButton("Messages", Modifier.weight(1f)) { onThread(m.conversationId) }
                HeroButton("Terminer", Modifier.weight(1f), onClick = onFinish)
            }
        }
    }
}

@Composable
private fun HeroButton(text: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Box(modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (filled) Color.White else Color.White.copy(alpha = 0.14f)).pressable(onClick),
        contentAlignment = Alignment.Center) {
        Text(text, color = if (filled) Nf.Blue else Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun MissionCard(m: Models.Mission, trailing: @Composable () -> Unit) {
    NfCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Nf.Navy, Nf.Blue))), contentAlignment = Alignment.Center) {
                Emblem(26.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(m.destination ?: m.purpose ?: m.reference, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(m.reference + " · " + m.registration, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val at = m.startedAt ?: m.plannedStart
                if (at != null) Text(WHEN.format(at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Pill(m.status.label, when (m.status) {
                    Models.MissionStatus.ACTIVE -> Nf.GreenText
                    Models.MissionStatus.AUTHORIZED -> Nf.Blue
                    Models.MissionStatus.CANCELLED -> Nf.RedText
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                })
            }
            trailing()
        }
    }
}

@Composable
private fun FieldTiles(session: Session, registration: String?, activity: Activity, onFuel: (FuelMode) -> Unit) {
    data class T(val label: String, val sub: String, val color: Color, val glyph: String, val go: () -> Unit)
    val tiles = buildList {
        if (session.can(Permission.FUEL_ORDER_CREATE)) add(T("Bon carburant", "demander un bon", Color(0xFF1A6FD6), "⛽") { onFuel(FuelMode.ORDER) })
        if (session.can(Permission.FUEL_FILL_CREATE)) add(T("Saisir un plein", "compteur et reçu", Color(0xFF16A34A), "＋") { onFuel(FuelMode.FILL) })
        if (session.can(Permission.MISSION_DRIVE) || session.can(Permission.MAINTENANCE_WRITE)) add(T("Signaler une panne", "à l'atelier", Color(0xFFE8692A), "!") {
            activity.startActivity(FieldActivity.open(activity, FieldActivity.WORK)) })
        if (session.can(Permission.MISSION_DRIVE) || session.can(Permission.MAINTENANCE_WRITE)) add(T("Contrôle", "avant départ", Color(0xFF5B3FD6), "✓") {
            activity.startActivity(FieldActivity.open(activity, FieldActivity.CHECK)) })
        if (registration != null) add(T("Papiers", registration, Color(0xFF0B2447), "▤") {
            activity.startActivity(PapersActivity.open(activity, registration)) })
    }
    if (tiles.isEmpty()) return
    Column {
        SectionTitle("Sur le terrain")
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    NfCard(Modifier.weight(1f).height(118.dp), onClick = t.go) {
                        Column(Modifier.padding(16.dp)) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(t.color), contentAlignment = Alignment.Center) {
                                Text(t.glyph, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(t.label, style = MaterialTheme.typography.titleMedium)
                            Text(t.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Confirmation avec relevé du compteur (facultatif ; le serveur refuse un kilométrage qui recule). */
@Composable
fun OdometerDialog(title: String, body: String, confirm: String, busy: Boolean, onDismiss: () -> Unit, onConfirm: (Double?) -> Unit) {
    var km by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(body, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(km, { km = it.filter { c -> c.isDigit() || c == ',' || c == '.' }; err = null }, singleLine = true,
                    label = { Text("Compteur (km) — facultatif") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = err != null, supportingText = { err?.let { Text(it) } })
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val v = km.replace(',', '.').trim()
                if (v.isEmpty()) onConfirm(null)
                else v.toDoubleOrNull()?.takeIf { it in 0.0..3_000_000.0 }?.let(onConfirm) ?: run { err = "Kilométrage invalide" }
            }) { Text(if (busy) "…" else confirm) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}
