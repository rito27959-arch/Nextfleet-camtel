package cm.camtel.nextfleet.mobile.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingService
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

const val NOTICE = "NOTICE-GPS-v1"

/**
 * Cycle de vie d'une mission côté téléphone, partagé par l'accueil, la liste des missions et la conduite.
 * RÈGLE : la localisation ne démarre QU'APRÈS l'information explicite (notice versionnée), le relevé du compteur
 * et les autorisations Android, pour une mission AUTORISÉE ; elle s'arrête à la clôture. Rien d'autre ne l'allume.
 */
@Stable
class MissionFlow internal constructor(private val scope: CoroutineScope, private val ctx: android.content.Context) {
    var missions by mutableStateOf<List<Models.Mission>?>(null)
    var error by mutableStateOf<String?>(null)
    /** Erreur complète (type) pour choisir l'état illustré. */
    var failure by mutableStateOf<Throwable?>(null)
    var reloads by mutableIntStateOf(0)
    var starting by mutableStateOf<Models.Mission?>(null)
    var finishing by mutableStateOf<Models.Mission?>(null)
    var finishingFromDrive by mutableStateOf(false)
    var pendingStart by mutableStateOf<Pair<Models.Mission, Double?>?>(null)
    var alert by mutableStateOf<Pair<String, String>?>(null)
    var busy by mutableStateOf(false)
    internal var askPermissions: (Array<String>) -> Unit = {}
    /** Appelé quand la mission vient de démarrer (moment « le GPS s'allume »). */
    var onStarted: (Models.Mission) -> Unit = {}
    /** Bilan de la dernière mission bouclée (moment « Mission bouclée »), null sinon. */
    var loop by mutableStateOf<MissionLoop?>(null)
    private var startKm: Double? = null

    val active: Models.Mission? get() = missions?.firstOrNull { it.status == Models.MissionStatus.ACTIVE }
    val authorized: List<Models.Mission> get() = missions?.filter { it.status == Models.MissionStatus.AUTHORIZED }.orEmpty()

    fun reload() { reloads++ }

    /**
     * Mission en cours connue de l'appareil (TrackingState) : sert de repli quand la liste des missions ne se charge
     * pas (réseau, serveur), pour que le conducteur puisse TOUJOURS ouvrir la conduite et terminer.
     */
    val tracked: Models.Mission? get() {
        val st = TrackingState.of(ctx)
        if (!st.active() || st.missionId() == null) return null
        return Models.Mission(st.missionId(), st.reference() ?: "Mission en cours", null, null, null, "", null, null, null,
            Models.MissionStatus.ACTIVE, null, st.startedAt(), null, st.deviceId(), null)
    }

    /** Mission en cours : celle du serveur, sinon celle de l'appareil. */
    val running: Models.Mission? get() = active ?: tracked

    /** La mission « du jour » : celle en cours, sinon la prochaine autorisée. */
    val today: Models.Mission? get() = running ?: authorized.minByOrNull { it.plannedStart ?: java.time.Instant.MAX }

    internal fun doStart(m: Models.Mission, km: Double?) {
        busy = true
        scope.launch {
            val st = TrackingState.of(ctx)
            io { it.start(m.id, NOTICE, st.deviceId(), km) }.onSuccess { r ->
                st.begin(r.mission.id, r.mission.reference, r.mission.startedAt, r.missionToken, r.gatewayUrl, NexFleetApp.get().repository().isDemo)
                TrackingService.start(ctx)
                startKm = km
                reload()
                onStarted(r.mission)
            }.onFailure { alert = "Démarrage impossible" to it.readable() }
            busy = false
        }
    }

    /** Après la notice et le compteur : autorisations Android, puis démarrage (et GPS) seulement si accordées. */
    fun confirmStart(m: Models.Mission, km: Double?) {
        starting = null
        pendingStart = m to km
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        askPermissions(perms.toTypedArray())
    }

    internal fun onPermissions(granted: Map<String, Boolean>) {
        val p = pendingStart
        pendingStart = null
        val ok = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true || granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (p != null && ok) doStart(p.first, p.second)
        else if (p != null) alert = "Localisation refusée" to
            "La mission ne peut pas démarrer sans localisation. Vous pouvez l'autoriser dans les réglages Android de NexFleet."
    }

    fun requestFinish(m: Models.Mission, fromDrive: Boolean = false) {
        finishingFromDrive = fromDrive
        finishing = m
    }

    fun confirmFinish(m: Models.Mission, km: Double?, onDone: () -> Unit = {}) {
        busy = true
        val points = cm.camtel.nextfleet.mobile.tracking.TrackingBus.last().points
        scope.launch {
            io { it.finish(m.id, km) }.onSuccess { done ->
                val from = startKm
                loop = MissionLoop(done, if (km != null && from != null && km >= from) km - from else null, points)
                TrackingState.of(ctx).end()
                TrackingService.stop(ctx)
                TrackingService.drain(ctx)
                finishing = null
                reload()
                onDone()
            }.onFailure { alert = "Clôture impossible" to it.readable() }
            busy = false
        }
    }
}

/** Bilan d'une mission clôturée : uniquement des valeurs connues (aucune estimation). */
class MissionLoop(val mission: Models.Mission, val km: Double?, val points: Int)

@Composable
fun rememberMissionFlow(session: Session, autoStart: Boolean): MissionFlow {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember { MissionFlow(scope, ctx) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { flow.onPermissions(it) }
    flow.askPermissions = { permissions.launch(it) }
    LaunchedEffect(flow.reloads, session) {
        io { it.missions() }.onSuccess { flow.missions = it.toList(); flow.error = null; flow.failure = null }
            .onFailure { flow.error = it.readable(); flow.failure = it }
    }
    // Recette automatisée (APK de débogage, démonstration) : démarre la première mission autorisée, comme le ferait le
    // conducteur après avoir lu la notice ; la localisation suit le vrai chemin (service, GPS du téléphone ou de l'émulateur).
    LaunchedEffect(flow.missions, autoStart) {
        val l = flow.missions ?: return@LaunchedEffect
        if (!autoStart || TrackingState.of(ctx).active()) return@LaunchedEffect
        l.firstOrNull { it.status == Models.MissionStatus.AUTHORIZED }?.let { flow.doStart(it, 61204.0) }
    }
    return flow
}

/** Dialogues du cycle de mission (démarrage avec notice GPS, clôture, erreurs). */
@Composable
fun MissionFlowDialogs(flow: MissionFlow, onFinished: () -> Unit = {}) {
    flow.starting?.let { m ->
        OdometerDialog(
            title = "Démarrer ${m.reference} ?",
            body = "Le GPS s'allume au démarrage et la position du téléphone est enregistrée uniquement pendant cette mission, " +
                "jusqu'à sa clôture. Une notification reste affichée tant que la localisation est active. Notice $NOTICE.",
            confirm = "Démarrer la mission", busy = flow.busy, onDismiss = { flow.starting = null },
        ) { km -> flow.confirmStart(m, km) }
    }
    flow.finishing?.let { m ->
        OdometerDialog(
            title = "Terminer ${m.reference} ?",
            body = "Le GPS s'éteint immédiatement. Plus aucune position ne sera acceptée pour cette mission.",
            statut = if (flow.finishingFromDrive) null else Statut.CONFORME, confirm = if (flow.finishingFromDrive) "Terminer" else "Terminer la mission", busy = flow.busy, driving = flow.finishingFromDrive,
            onDismiss = { flow.finishing = null },
        ) { km -> flow.confirmFinish(m, km, onFinished) }
    }
    flow.alert?.let { (t, b) ->
        NfDialog(t, onDismiss = { flow.alert = null }, confirm = "OK", onConfirm = { flow.alert = null }, body = b, statut = Statut.ALERTE, dismiss = null)
    }
}

/** Confirmation avec relevé du compteur (facultatif ; le serveur refuse un kilométrage qui recule). */
@Composable
fun OdometerDialog(title: String, body: String, confirm: String, busy: Boolean, onDismiss: () -> Unit, statut: Statut? = null,
                   driving: Boolean = false, onConfirm: (Double?) -> Unit) {
    var km by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    fun submit() {
        val v = km.replace(',', '.').replace(" ", "").trim()
        if (v.isEmpty()) onConfirm(null)
        else v.toDoubleOrNull()?.takeIf { it in 0.0..3_000_000.0 }?.let(onConfirm) ?: run { err = "Kilométrage invalide" }
    }
    NfDialog(title, onDismiss = onDismiss, confirm = confirm, onConfirm = { submit() }, body = body, statut = statut, busy = busy,
        confirmKind = PillKind.ACTION, driving = driving) {
        // relevé à l'arrêt seulement (le dialogue de conduite s'ouvre sur « Arrivé », véhicule immobilisé)
        Spacer(Modifier.height(Space.s5))
        NfField(km, { km = it.filter { c -> c.isDigit() || c == ',' || c == '.' || c == ' ' }; err = null }, "Compteur (km) — facultatif",
            placeholder = "ex. 61 204", type = KeyboardType.Decimal, ime = ImeAction.Done, error = err, onDone = { submit() },
            modifier = Modifier.fillMaxWidth())
    }
}
