package cm.camtel.nextfleet.mobile.app

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Availability
import cm.camtel.nextfleet.mobile.data.Booking
import cm.camtel.nextfleet.mobile.data.BookingInput
import cm.camtel.nextfleet.mobile.data.Fine
import cm.camtel.nextfleet.mobile.data.Incident
import cm.camtel.nextfleet.mobile.data.IncidentInput
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.OilChange
import cm.camtel.nextfleet.mobile.data.OilChangeInput
import cm.camtel.nextfleet.mobile.data.OilStatus
import cm.camtel.nextfleet.mobile.data.Ops
import cm.camtel.nextfleet.mobile.data.OpsApi
import cm.camtel.nextfleet.mobile.data.ServicePlan
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.data.VehicleDoc
import cm.camtel.nextfleet.mobile.data.WorkClose
import cm.camtel.nextfleet.mobile.data.WorkOrder
import cm.camtel.nextfleet.mobile.data.docLabel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Fonctions de terrain (feuilles plein écran ouvertes depuis l'accueil) : véhicule (vidange, entretiens prévus,
 * échéances, papiers), déclaration de vidange (atelier), sinistre avec photos, amendes, réservation de véhicule,
 * demande d'intervention, interventions de l'atelier. Toutes passent par [OpsApi] : routes existantes de l'API, ou
 * données fictives en démonstration. Mêmes jetons que le reste de l'app.
 */

enum class Sheet(val title: String) {
    VEHICULE("Véhicule et entretien"), VIDANGE("Déclarer une vidange"), SINISTRE("Déclarer un sinistre"), AMENDES("Mes amendes"),
    RESERVATION("Réserver un véhicule"), PANNE("Demande d'intervention"), ATELIER("Mes interventions"),
}

/** Ce que le profil peut ouvrir (le serveur reste juge ; on masque seulement ce qui serait refusé). */
fun Session.sheets(): List<Sheet> = buildList {
    if (can(Permission.VEHICLE_READ) || can(Permission.MAINTENANCE_WRITE)) add(Sheet.VEHICULE)
    if (can(Permission.MAINTENANCE_WRITE)) add(Sheet.ATELIER)
    if (can(Permission.MAINTENANCE_WRITE) || can(Permission.VEHICLE_WRITE) || can(Permission.MISSION_DRIVE)) add(Sheet.PANNE)
    if (can(Permission.INCIDENT_DECLARE)) add(Sheet.SINISTRE)
    if (can(Permission.BOOKING_REQUEST)) add(Sheet.RESERVATION)
    if (can(Permission.MISSION_DRIVE) || can(Permission.FINE_MANAGE) || can(Permission.COST_READ)) add(Sheet.AMENDES)
}

private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)
private val DT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.FRANCE).withZone(DOUALA)
fun day(d: LocalDate?): String = d?.let { DAY_FMT.format(it) } ?: "—"
fun km(v: Double?): String = v?.let { groupFr(Math.round(it)) + " km" } ?: "—"
fun fcfa(v: Double?): String = v?.let { groupFr(Math.round(it)) + " FCFA" } ?: "—"
private fun num(s: String): Double? = s.replace(" ", "").replace(" ", "").replace(" ", "").replace(',', '.').toDoubleOrNull()

/** Feuille plein écran : titre, fermeture, contenu défilant, action principale (mandarine) en bas. */
@Composable
fun OpsSheet(title: String, onClose: () -> Unit, action: String? = null, actionEnabled: Boolean = true, busy: Boolean = false,
             onAction: () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    val c = Nf.colors
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s5, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Nf.type.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            RoundButton(Icons.Filled.Close, "Fermer", onClick = onClose)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.s5).padding(bottom = Space.s6)) { content() }
        if (action != null) PillButton(action, Modifier.fillMaxWidth().padding(horizontal = Space.s5).navigationBarsPadding().padding(bottom = Space.s3),
            kind = PillKind.ACTION, height = Target.field, enabled = actionEnabled, busy = busy, trailingArrow = true, onClick = onAction)
        else Spacer(Modifier.navigationBarsPadding())
    }
}

/** Charge une liste par [OpsApi] avec état illustré en cas d'erreur. */
@Composable
private fun <T> rememberLoad(key: Any?, load: (OpsApi) -> T): Triple<T?, Throwable?, () -> Unit> {
    var data by remember(key) { mutableStateOf<T?>(null) }
    var err by remember(key) { mutableStateOf<Throwable?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(key, tick) {
        io { load(Ops.of(it)) }.onSuccess { data = it; err = null }.onFailure { err = it }
    }
    return Triple(data, err, { tick++ })
}

@Composable
private fun ErrorState(e: Throwable, session: Session, retry: () -> Unit) {
    EtatIllustre(e.etat(), vars = mapOf("code" to e.code(), "role" to roleLabel(session)), onAction = retry)
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    NfCard(modifier.fillMaxWidth().padding(vertical = Space.s1)) { Column(Modifier.padding(Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s1)) { content() } }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = Nf.type.body, color = Nf.colors.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = Nf.type.label, color = Nf.colors.textPrimary)
    }
}

/** Photo(s) choisie(s) : nom + octets (10 Mo maximum chacune). */
private fun readPhoto(ctx: android.content.Context, uri: Uri): Pair<String, ByteArray>? {
    val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { cur ->
        val i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cur.moveToFirst() && i >= 0) cur.getString(i) else null
    } ?: "photo.jpg"
    val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    return if (bytes.size <= 10 * 1024 * 1024) name to bytes else null
}

@Composable
fun FieldSheet(sheet: Sheet, session: Session, preferredRegistration: String?, onClose: (String?) -> Unit) {
    when (sheet) {
        Sheet.VEHICULE -> VehicleSheet(session, preferredRegistration, onClose)
        Sheet.VIDANGE -> OilChangeSheet(session, preferredRegistration, onClose)
        Sheet.SINISTRE -> IncidentSheet(session, preferredRegistration, onClose)
        Sheet.AMENDES -> FinesSheet(session) { onClose(null) }
        Sheet.RESERVATION -> BookingSheet(session, onClose)
        Sheet.PANNE -> WorkRequestSheet(session, preferredRegistration, onClose)
        Sheet.ATELIER -> WorkOrdersSheet(session) { onClose(null) }
    }
}

// ------------------------------------------------------------------ véhicule : vidange, entretiens, échéances, papiers

private class VehicleData(val oil: OilStatus?, val history: List<OilChange>, val plans: List<ServicePlan>, val docs: List<VehicleDoc>,
                          val dues: List<Models.DueRef>)

@Composable
fun VehicleSheet(session: Session, preferredRegistration: String?, onClose: (String?) -> Unit, initialOil: Boolean = false) {
    val c = Nf.colors
    val (status, statusErr, retry) = rememberLoad(Unit) { it.oilStatus() }
    var vehicleId by remember { mutableStateOf<String?>(null) }
    var declaring by remember { mutableStateOf(initialOil) }
    LaunchedEffect(status) {
        if (vehicleId == null) vehicleId = (status?.firstOrNull { it.registration == preferredRegistration } ?: status?.firstOrNull())?.vehicleId
    }
    val (data, dataErr, reload) = rememberLoad(vehicleId to declaring) { ops ->
        val id = vehicleId ?: return@rememberLoad null
        VehicleData(ops.oilStatus().firstOrNull { it.vehicleId == id }, ops.oilChanges(id), runCatching { ops.servicePlans(id) }.getOrDefault(emptyList()),
            runCatching { ops.documents(id) }.getOrDefault(emptyList()), runCatching { ops.dueDates(id) }.getOrDefault(emptyList()))
    }
    if (declaring) {
        OilChangeSheet(session, status?.firstOrNull { it.vehicleId == vehicleId }?.registration ?: preferredRegistration, onClose = { msg ->
            declaring = false; reload(); if (msg != null) retry()
        })
        return
    }
    OpsSheet(Sheet.VEHICULE.title, { onClose(null) },
        action = if (session.can(Permission.MAINTENANCE_WRITE) && vehicleId != null) "Déclarer une vidange faite" else null, onAction = { declaring = true }) {
        when {
            statusErr != null -> ErrorState(statusErr, session, retry)
            status == null -> Loading()
            status.isEmpty() -> EtatIllustre(NfEtatIllustration.ListeVide, vars = mapOf("jour" to "jour"))
            else -> {
                NfPicker("Véhicule", status, status.firstOrNull { it.vehicleId == vehicleId }, { it.registration + " · " + it.model }, Modifier.fillMaxWidth()) {
                    vehicleId = it.vehicleId
                }
                Spacer(Modifier.height(Space.s4))
                val d = data
                when {
                    dataErr != null -> ErrorState(dataErr, session, reload)
                    d == null -> Loading()
                    else -> VehicleContent(d)
                }
            }
        }
    }
}

@Composable
private fun VehicleContent(d: VehicleData) {
    val c = Nf.colors
    val o = d.oil
    // vidange : la tuile héros (indigo), km restants en grand, état en forme + libellé
    MorphTile(c.expressiveIndigo, Modifier.fillMaxWidth()) {
        Fx(FxIcons.repair, Target.field, Modifier.align(Alignment.TopEnd).padding(Space.s5))
        Column(Modifier.padding(Space.s5)) {
            Text("Prochaine vidange", style = Nf.type.label, color = c.expressiveOnIndigo)
            val rem = o?.remainingKm
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (rem == null) "—" else groupFr(Math.round(kotlin.math.abs(rem))), style = Nf.type.hero, color = c.expressiveOnIndigo)
                Text(if (rem == null) "" else if (rem < 0) " km de retard" else " km", style = Nf.type.title, color = c.expressiveOnIndigo,
                    modifier = Modifier.padding(bottom = Space.s5))
            }
            Text(listOfNotNull(o?.nextDueKm?.let { "à " + km(it) }, o?.nextDueOn?.let { "ou le " + day(it) }).joinToString(" ").ifEmpty { "Aucun intervalle connu" },
                style = Nf.type.body, color = c.expressiveOnIndigo)
            Spacer(Modifier.height(Space.s3))
            val st = when (o?.state) { "EN_RETARD" -> Statut.ALERTE; "A_PREVOIR" -> Statut.ATTENTION; "A_JOUR" -> Statut.CONFORME; else -> Statut.INFO }
            Row(Modifier.clip(PillShape).background(c.surface).padding(horizontal = Space.s3, vertical = Space.s1),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                StatusShape(st, statusContent(st))
                Text(o?.stateLabel ?: "Inconnue", style = Nf.type.label, color = c.textPrimary)
            }
        }
    }
    Spacer(Modifier.height(Space.s3))
    Card {
        Line("Compteur actuel", km(o?.currentKm))
        Line("Dernière vidange", (o?.lastDoneOn?.let { day(it) } ?: "—") + (o?.lastKm?.let { " · " + km(it) } ?: ""))
        if (o?.oilLabel != null) Line("Huile", o.oilLabel)
    }
    SectionTitle("Historique des vidanges", trailing = if (d.history.isEmpty()) null else "${d.history.size}")
    if (d.history.isEmpty()) NoticeCard(Statut.INFO, "Aucune vidange enregistrée", "L'atelier enregistre chaque vidange avec le compteur.")
    d.history.forEach { h ->
        Card {
            Text(day(h.doneOn) + " · " + km(h.odometerKm), style = Nf.type.title, color = Nf.colors.textPrimary)
            Text(listOfNotNull(h.oilLabel, h.oilLiters?.let { String.format(Locale.FRANCE, "%.1f L", it) }).joinToString(" · ").ifEmpty { "Huile non précisée" },
                style = Nf.type.body, color = Nf.colors.textSecondary)
            if (h.filters.isNotEmpty()) Text(h.filters.joinToString(" · "), style = Nf.type.caption, color = Nf.colors.textSecondary)
            Text(listOfNotNull(h.garageLabel, h.costXaf?.let { fcfa(it) }, h.author).joinToString(" · "), style = Nf.type.caption, color = Nf.colors.textTertiary)
        }
    }
    if (d.plans.isNotEmpty()) {
        SectionTitle("Entretiens prévus")
        d.plans.forEach { p ->
            Card {
                Text(p.task, style = Nf.type.title, color = Nf.colors.textPrimary)
                val st = when (p.state) { "EN_RETARD" -> Statut.ALERTE; "A_PREVOIR" -> Statut.ATTENTION; else -> Statut.CONFORME }
                StatusChip(st, when (p.state) { "EN_RETARD" -> "En retard"; "A_PREVOIR" -> "À prévoir"; else -> "À jour" })
                Text(listOfNotNull(p.remainingKm?.let { "dans " + km(it) }, p.nextDueOn?.let { "le " + day(it) }).joinToString(" ou "),
                    style = Nf.type.caption, color = Nf.colors.textSecondary)
            }
        }
    }
    SectionTitle("Échéances et papiers")
    if (d.dues.isEmpty() && d.docs.isEmpty()) NoticeCard(Statut.INFO, "Aucun papier enregistré")
    d.dues.sortedBy { it.daysLeft }.forEach { due ->
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(due.label, style = Nf.type.title, color = Nf.colors.textPrimary, modifier = Modifier.weight(1f))
                when (due.level) {
                    "EXPIRE" -> StatusChip(Statut.ALERTE, "Expiré")
                    "A_ECHEANCE" -> StatusChip(Statut.ATTENTION, "J-${due.daysLeft}")
                    else -> StatusChip(Statut.CONFORME, "À jour")
                }
            }
            Text("Valable jusqu'au " + day(due.dueOn), style = Nf.type.caption, color = Nf.colors.textSecondary)
        }
    }
    d.docs.filter { doc -> d.dues.none { it.kind == doc.docType } }.forEach { doc ->
        Card {
            Text(docLabel(doc.docType), style = Nf.type.title, color = Nf.colors.textPrimary)
            Text(listOfNotNull(doc.reference, doc.validUntil?.let { "jusqu'au " + day(it) }).joinToString(" · ").ifEmpty { "Sans échéance" },
                style = Nf.type.caption, color = Nf.colors.textSecondary)
        }
    }
}

// ------------------------------------------------------------------ vidange (atelier : maintenance:write)

@Composable
fun OilChangeSheet(session: Session, preferredRegistration: String?, onClose: (String?) -> Unit, initial: Map<String, String> = emptyMap()) {
    val scope = rememberCoroutineScope()
    val (status, err, retry) = rememberLoad(Unit) { it.oilStatus() }
    var v by remember { mutableStateOf<OilStatus?>(null) }
    LaunchedEffect(status) { if (v == null) v = status?.firstOrNull { it.registration == preferredRegistration } ?: status?.firstOrNull() }
    var kmS by remember { mutableStateOf(initial["km"] ?: "") }
    var oilS by remember { mutableStateOf(initial["oil"] ?: "5W30 synthétique") }
    var litres by remember { mutableStateOf(initial["litres"] ?: "") }
    var cost by remember { mutableStateOf(initial["cost"] ?: "") }
    var garage by remember { mutableStateOf(initial["garage"] ?: "") }
    var interval by remember { mutableStateOf("10000") }
    var months by remember { mutableStateOf("6") }
    var oilFilter by remember { mutableStateOf(true) }
    var airFilter by remember { mutableStateOf(false) }
    var fuelFilter by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun submit() {
        val vv = v ?: return
        val k = num(kmS)
        if (k == null || k <= 0) { error = "Compteur : indiquez le kilométrage relevé."; return }
        if (vv.lastKm != null && k < vv.lastKm) { error = "Le compteur est inférieur à la dernière vidange (" + km(vv.lastKm) + ")."; return }
        busy = true; error = null
        scope.launch {
            io { Ops.of(it).addOilChange(OilChangeInput(vv.vehicleId, LocalDate.now(DOUALA), k, oilS.trim().ifBlank { null }, num(litres), oilFilter,
                airFilter, fuelFilter, num(interval)?.toInt(), num(months)?.toInt(), num(cost), garage.trim().ifBlank { null })) }
                .onSuccess { onClose("Vidange enregistrée pour ${it.registration} : prochaine à ${km(it.nextDueKm)}.") }
                .onFailure { error = it.readable() }
            busy = false
        }
    }
    OpsSheet(Sheet.VIDANGE.title, { onClose(null) }, action = "Enregistrer la vidange", actionEnabled = v != null, busy = busy, onAction = { submit() }) {
        if (err != null) { ErrorState(err, session, retry); return@OpsSheet }
        if (status == null) { Loading(); return@OpsSheet }
        Text("Relevé du jour. La prochaine échéance est calculée avec l'intervalle (km et mois).", style = Nf.type.body, color = Nf.colors.textSecondary)
        Spacer(Modifier.height(Space.s4))
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            NfPicker("Véhicule", status, v, { it.registration + " · " + it.model }, Modifier.fillMaxWidth()) { v = it }
            NfField(kmS, { kmS = it }, "Compteur (km)", Modifier.fillMaxWidth(), placeholder = v?.currentKm?.let { groupFr(Math.round(it)) }, type = KeyboardType.Number)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                NfField(oilS, { oilS = it }, "Huile", Modifier.weight(1.4f))
                NfField(litres, { litres = it }, "Litres", Modifier.weight(1f), placeholder = "6,5", type = KeyboardType.Decimal)
            }
            NfSwitchRow("Filtre à huile changé", oilFilter) { oilFilter = it }
            NfSwitchRow("Filtre à air changé", airFilter) { airFilter = it }
            NfSwitchRow("Filtre à carburant changé", fuelFilter) { fuelFilter = it }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                NfField(interval, { interval = it }, "Intervalle (km)", Modifier.weight(1f), type = KeyboardType.Number)
                NfField(months, { months = it }, "ou (mois)", Modifier.weight(1f), type = KeyboardType.Number)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                NfField(cost, { cost = it }, "Montant (FCFA)", Modifier.weight(1f), placeholder = "48 500", type = KeyboardType.Number)
                NfField(garage, { garage = it }, "Garage", Modifier.weight(1f), placeholder = "Garage central")
            }
            Text("La facture se joint à l'intervention d'atelier (l'API ne prend pas de pièce jointe sur la vidange seule).",
                style = Nf.type.caption, color = Nf.colors.textSecondary)
        }
        error?.let { Spacer(Modifier.height(Space.s4)); NoticeCard(Statut.ALERTE, it) }
    }
}

// ------------------------------------------------------------------ sinistre (incident:declare), avec photos

private val KINDS = listOf("ACCIDENT" to "Accident", "DOMMAGE" to "Dommage", "BRIS_DE_GLACE" to "Bris de glace", "VOL" to "Vol",
    "VANDALISME" to "Vandalisme", "AUTRE" to "Autre")
private val SEVERITIES = listOf("MINEUR" to "Mineur", "MOYEN" to "Moyen", "GRAVE" to "Grave")

@Composable
fun IncidentSheet(session: Session, preferredRegistration: String?, onClose: (String?) -> Unit, initial: Map<String, String> = emptyMap(),
                  startWithForm: Boolean = false) {
    val c = Nf.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(startWithForm) }
    val (list, err, retry) = rememberLoad(form) { it.incidents() }
    var vehicles by remember { mutableStateOf<List<Models.VehicleRef>>(emptyList()) }
    LaunchedEffect(Unit) { io { it.vehicles().toList() }.onSuccess { vehicles = it } }
    var vehicle by remember { mutableStateOf<Models.VehicleRef?>(null) }
    LaunchedEffect(vehicles) { if (vehicle == null) vehicle = vehicles.firstOrNull { it.registration == preferredRegistration } ?: vehicles.firstOrNull() }
    var kind by remember { mutableStateOf(initial["kind"] ?: "ACCIDENT") }
    var severity by remember { mutableStateOf(initial["severity"] ?: "MINEUR") }
    var place by remember { mutableStateOf(initial["place"] ?: "") }
    var desc by remember { mutableStateOf(initial["description"] ?: "") }
    var injuries by remember { mutableStateOf(false) }
    var third by remember { mutableStateOf(initial["third"] != null) }
    var thirdInfo by remember { mutableStateOf(initial["third"] ?: "") }
    var police by remember { mutableStateOf("") }
    var drivable by remember { mutableStateOf(true) }
    var photos by remember { mutableStateOf<List<Pair<String, ByteArray>>>(initial["photos"]?.split(',')?.filter { it.isNotBlank() }?.map { it to ByteArray(0) } ?: emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val read = uris.take(6 - photos.size).mapNotNull { readPhoto(ctx, it) }
        if (read.size < uris.size.coerceAtMost(6 - photos.size)) error = "Une photo est illisible ou trop lourde (10 Mo maximum)."
        photos = photos + read
    }
    fun submit() {
        val v = vehicle ?: return
        if (place.trim().length < 3) { error = "Lieu : indiquez où cela s'est passé."; return }
        if (desc.trim().length < 10) { error = "Décrivez ce qui s'est passé (10 caractères au moins)."; return }
        busy = true; error = null
        scope.launch {
            io { r ->
                val ops = Ops.of(r)
                val ids = photos.filter { it.second.isNotEmpty() }.map { (n, b) -> ops.upload("INCIDENT", v.id, n, b) }
                ops.declareIncident(IncidentInput(v.id, kind, severity, Instant.now(), place.trim(), desc.trim(), injuries, third,
                    thirdInfo.trim().ifBlank { null }, police.trim().ifBlank { null }, drivable, ids))
            }.onSuccess { onClose("Sinistre ${it.reference} déclaré. Le gestionnaire du parc est prévenu.") }.onFailure { error = it.readable() }
            busy = false
        }
    }
    if (!form) {
        OpsSheet("Sinistres", { onClose(null) }, action = if (session.can(Permission.INCIDENT_DECLARE)) "Déclarer un sinistre" else null, onAction = { form = true }) {
            Text("Accident, dommage, bris de glace, vol : déclarez-le tout de suite, avec des photos. Le suivi (expertise, réparation) est fait par le parc.",
                style = Nf.type.body, color = c.textSecondary)
            Spacer(Modifier.height(Space.s3))
            when {
                err != null -> ErrorState(err, session, retry)
                list == null -> Loading()
                list.isEmpty() -> EtatIllustre(NfEtatIllustration.ListeVide, vars = mapOf("jour" to "jour"))
                else -> list.forEach { IncidentCard(it) }
            }
        }
        return
    }
    OpsSheet(Sheet.SINISTRE.title, { if (startWithForm) onClose(null) else form = false }, action = "Envoyer la déclaration", actionEnabled = vehicle != null,
        busy = busy, onAction = { submit() }) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(c.statusDangerContainer).padding(Space.s4),
            horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
            StatusShape(Statut.ALERTE, c.statusDangerOnContainer, Modifier.size(IconSize.md))
            Text("Blessés ou danger : appelez d'abord les secours (117 police, 118 pompiers). La déclaration vient ensuite.",
                style = Nf.type.body, color = c.statusDangerOnContainer)
        }
        Spacer(Modifier.height(Space.s4))
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            NfPicker("Véhicule", vehicles, vehicle, { it.registration + " · " + it.label }, Modifier.fillMaxWidth()) { vehicle = it }
            NfPicker("Nature", KINDS, KINDS.first { it.first == kind }, { it.second }, Modifier.fillMaxWidth()) { kind = it.first }
            Column {
                Text("Gravité", style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
                Segmented(SEVERITIES, SEVERITIES.first { it.first == severity }, { it.second }) { severity = it.first }
            }
            NfField(place, { place = it }, "Lieu", Modifier.fillMaxWidth(), placeholder = "Carrefour, route, ville")
            NfField(desc, { desc = it }, "Ce qui s'est passé", Modifier.fillMaxWidth(), singleLine = false)
            NfSwitchRow("Personnes blessées", injuries) { injuries = it }
            NfSwitchRow("Autre véhicule ou tiers impliqué", third) { third = it }
            if (third) NfField(thirdInfo, { thirdInfo = it }, "Tiers (plaque, assurance, contact)", Modifier.fillMaxWidth())
            NfField(police, { police = it }, "N° de constat ou de PV (facultatif)", Modifier.fillMaxWidth())
            NfSwitchRow("Le véhicule peut rouler", drivable) { drivable = it }
            SectionTitle("Photos", trailing = "${photos.size} / 6")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                photos.forEachIndexed { i, (n, _) ->
                    Box(Modifier.size(Target.driving + Space.s4).clip(RoundedCornerShape(Radius.md)).background(c.surfaceSunken).padding(Space.s2)) {
                        Text(n, style = Nf.type.caption, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text("Retirer", style = Nf.type.label, color = c.actionAccent, modifier = Modifier.align(Alignment.BottomStart)
                            .pressable({ photos = photos.filterIndexed { k, _ -> k != i } }, label = "Retirer la photo $n"))
                    }
                }
            }
            if (photos.size < 6) PillButton("Ajouter des photos", Modifier.fillMaxWidth(), kind = PillKind.QUIET, icon = Icons.Filled.Add) { picker.launch("image/*") }
        }
        error?.let { Spacer(Modifier.height(Space.s4)); NoticeCard(Statut.ALERTE, it) }
    }
}

@Composable
private fun IncidentCard(i: Incident) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(KINDS.firstOrNull { it.first == i.kind }?.second ?: i.kind, style = Nf.type.title, color = Nf.colors.textPrimary, modifier = Modifier.weight(1f))
            StatusChip(if (i.status == "CLOS" || i.status == "CLASSE_SANS_SUITE") Statut.CONFORME else Statut.INFO, i.statusLabel)
        }
        Text(i.reference + " · " + i.registration + " · " + DT_FMT.format(i.occurredAt), style = Nf.type.caption, color = Nf.colors.textSecondary)
        if (i.place != null) Text(i.place, style = Nf.type.body, color = Nf.colors.textPrimary)
        if (i.description != null) Text(i.description, style = Nf.type.caption, color = Nf.colors.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

// ------------------------------------------------------------------ amendes (conducteur : les siennes)

@Composable
fun FinesSheet(session: Session, onClose: () -> Unit) {
    val c = Nf.colors
    val (list, err, retry) = rememberLoad(Unit) { it.fines() }
    OpsSheet(if (session.can(Permission.FINE_MANAGE) || session.can(Permission.COST_READ)) "Amendes du parc" else Sheet.AMENDES.title, onClose) {
        when {
            err != null -> ErrorState(err, session, retry)
            list == null -> Loading()
            list.isEmpty() -> NoticeCard(Statut.CONFORME, "Aucune amende", "Les contraventions qui vous sont attribuées apparaissent ici.")
            else -> {
                val due = list.filter { it.status == "A_PAYER" }.sumOf { it.amountXaf }
                MorphTile(if (due > 0) c.expressiveRose else c.surface, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.s5)) {
                        Text("Reste à payer", style = Nf.type.label, color = if (due > 0) c.expressiveOnRose else c.textPrimary)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(groupFr(Math.round(due)), style = Nf.type.display, color = if (due > 0) c.expressiveOnRose else c.textPrimary)
                            Text(" FCFA", style = Nf.type.title, color = if (due > 0) c.expressiveOnRose else c.textPrimary, modifier = Modifier.padding(bottom = Space.s3))
                        }
                        Text("Le paiement et la contestation se font auprès du gestionnaire du parc.", style = Nf.type.caption,
                            color = if (due > 0) c.expressiveOnRose else c.textSecondary)
                    }
                }
                Spacer(Modifier.height(Space.s3))
                list.forEach { FineCard(it) }
            }
        }
    }
}

@Composable
private fun FineCard(f: Fine) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fcfa(f.amountXaf), style = Nf.type.title, color = Nf.colors.textPrimary, modifier = Modifier.weight(1f))
            when {
                f.status == "A_PAYER" && f.overdue -> StatusChip(Statut.ALERTE, "En retard")
                f.status == "A_PAYER" -> StatusChip(Statut.ATTENTION, "À payer")
                f.status == "CONTESTEE" -> StatusChip(Statut.INFO, "Contestée")
                else -> StatusChip(Statut.CONFORME, f.statusLabel)
            }
        }
        Text(f.offence, style = Nf.type.body, color = Nf.colors.textPrimary)
        Text(listOfNotNull(f.registration, DT_FMT.format(f.offenceAt), f.place).joinToString(" · "), style = Nf.type.caption, color = Nf.colors.textSecondary)
        Text(listOfNotNull(f.noticeNumber, f.dueOn?.let { "échéance " + day(it) }, if (f.chargedToDriver) "à votre charge" else null).joinToString(" · "),
            style = Nf.type.caption, color = Nf.colors.textTertiary)
    }
}

// ------------------------------------------------------------------ réservation de véhicule (booking:request)

private val HOURS = listOf(7, 8, 10, 13, 15)
private val DURATIONS = listOf(2 to "2 h", 4 to "4 h", 10 to "Journée")

@Composable
fun BookingSheet(session: Session, onClose: (String?) -> Unit, initialForm: Boolean = false) {
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(initialForm) }
    val (mine, err, retry) = rememberLoad(form) { it.bookings() }
    var dayOffset by remember { mutableIntStateOf(1) }
    var hour by remember { mutableIntStateOf(8) }
    var duration by remember { mutableIntStateOf(4) }
    val start = LocalDateTime.of(LocalDate.now(DOUALA).plusDays(dayOffset.toLong()), java.time.LocalTime.of(hour, 0)).atZone(DOUALA).toInstant()
    val end = start.plusSeconds(duration * 3600L)
    val (avail, availErr, _) = rememberLoad(if (form) start to end else null) { if (!form) emptyList<Availability>() else it.availability(start, end) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var purpose by remember { mutableStateOf("") }
    var dest by remember { mutableStateOf("") }
    var pax by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cancelling by remember { mutableStateOf<Booking?>(null) }
    var reason by remember { mutableStateOf("") }

    if (!form) {
        OpsSheet("Réservations", { onClose(null) }, action = "Nouvelle réservation", onAction = { form = true }) {
            Text("Véhicule de pool pour un déplacement hors mission : la demande est validée par le gestionnaire, qui remet les clés.",
                style = Nf.type.body, color = c.textSecondary)
            Spacer(Modifier.height(Space.s3))
            when {
                err != null -> ErrorState(err, session, retry)
                mine == null -> Loading()
                mine.isEmpty() -> NoticeCard(Statut.INFO, "Aucune réservation", "Vos demandes et leur décision apparaissent ici.")
                else -> mine.forEach { b ->
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b.destination ?: b.purpose ?: b.reference, style = Nf.type.title, color = c.textPrimary, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            StatusChip(when (b.status) { "APPROUVEE", "REMISE", "RENDUE" -> Statut.CONFORME; "REFUSEE", "ANNULEE" -> Statut.ALERTE; else -> Statut.ATTENTION }, b.statusLabel)
                        }
                        Text(b.reference + " · " + b.registration, style = Nf.type.caption, color = c.textSecondary)
                        Text(DT_FMT.format(b.start) + " → " + DateTimeFormatter.ofPattern("HH:mm").withZone(DOUALA).format(b.end), style = Nf.type.body, color = c.textPrimary)
                        if (b.decisionNote != null) Text(b.decisionNote, style = Nf.type.caption, color = c.textSecondary)
                        if (b.cancellable) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PillButton("Annuler", kind = PillKind.QUIET) { cancelling = b; reason = "" }
                        }
                    }
                }
            }
        }
        cancelling?.let { b ->
            NfDialog("Annuler ${b.reference} ?", onDismiss = { cancelling = null }, confirm = "Annuler la réservation", dismiss = "Garder", busy = busy,
                confirmKind = PillKind.DANGER, onConfirm = {
                    busy = true
                    scope.launch {
                        io { Ops.of(it).cancelBooking(b.id, reason) }.onSuccess { cancelling = null; retry() }.onFailure { error = it.readable() }
                        busy = false
                    }
                }) {
                Spacer(Modifier.height(Space.s4))
                NfField(reason, { reason = it }, "Motif", Modifier.fillMaxWidth(), placeholder = "Déplacement reporté", error = error)
            }
        }
        return
    }
    fun submit() {
        val v = chosen ?: run { error = "Choisissez un véhicule libre."; return }
        if (purpose.trim().length < 3) { error = "Objet du déplacement obligatoire."; return }
        busy = true; error = null
        scope.launch {
            io { Ops.of(it).book(BookingInput(v, start, end, purpose.trim(), dest.trim().ifBlank { null }, num(pax)?.toInt())) }
                .onSuccess { onClose("Réservation ${it.reference} envoyée pour validation.") }.onFailure { error = it.readable() }
            busy = false
        }
    }
    OpsSheet(Sheet.RESERVATION.title, { if (initialForm) onClose(null) else form = false }, action = "Envoyer la demande", actionEnabled = chosen != null,
        busy = busy, onAction = { submit() }) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            Column {
                Text("Jour", style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
                Segmented(listOf(0, 1, 2, 3), dayOffset, { when (it) { 0 -> "Auj."; 1 -> "Demain"; else -> DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)
                    .format(LocalDate.now(DOUALA).plusDays(it.toLong())) } }) { dayOffset = it; chosen = null }
            }
            Column {
                Text("Départ", style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
                Segmented(HOURS, hour, { "${it} h" }) { hour = it; chosen = null }
            }
            Column {
                Text("Durée", style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
                Segmented(DURATIONS, DURATIONS.first { it.first == duration }, { it.second }) { duration = it.first; chosen = null }
            }
            SectionTitle("Véhicules", trailing = DT_FMT.format(start))
            when {
                availErr != null -> NoticeCard(Statut.ALERTE, availErr.readable())
                avail == null -> Loading()
                else -> avail.forEach { a ->
                    val on = chosen == a.vehicleId
                    Row(Modifier.fillMaxWidth().heightIn(min = Target.field).clip(RoundedCornerShape(Radius.lg))
                        .background(if (on) c.actionAccentContainer else c.surface)
                        .pressable({ if (a.free) chosen = a.vehicleId }, enabled = a.free, label = a.registration).padding(Space.s4),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                        Column(Modifier.weight(1f)) {
                            Plate(a.registration, bg = c.surfaceSunken, style = Nf.type.plate.copy(fontSize = Nf.type.body.fontSize))
                            Text(listOfNotNull(a.label, a.seats?.let { "$it places" }, if (a.free) null else a.reason).joinToString(" · "), style = Nf.type.caption,
                                color = if (on) c.actionOnAccentContainer else c.textSecondary)
                        }
                        // puce courte : le motif détaillé est sous la plaque (la plaque n'est jamais écrasée)
                        if (a.free) StatusChip(Statut.CONFORME, if (on) "Choisi" else "Libre") else StatusChip(Statut.INFO, "Pris")
                    }
                }
            }
            NfField(purpose, { purpose = it }, "Objet du déplacement", Modifier.fillMaxWidth(), placeholder = "Réunion, livraison…")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                NfField(dest, { dest = it }, "Destination", Modifier.weight(1.4f), placeholder = "Ville")
                NfField(pax, { pax = it }, "Passagers", Modifier.weight(1f), type = KeyboardType.Number)
            }
        }
        error?.let { Spacer(Modifier.height(Space.s4)); NoticeCard(Statut.ALERTE, it) }
    }
}

// ------------------------------------------------------------------ demande d'intervention (panne)

@Composable
fun WorkRequestSheet(session: Session, preferredRegistration: String?, onClose: (String?) -> Unit, initial: Map<String, String> = emptyMap()) {
    val scope = rememberCoroutineScope()
    var vehicles by remember { mutableStateOf<List<Models.VehicleRef>>(emptyList()) }
    val (cats, err, retry) = rememberLoad(Unit) { it.categories() }
    LaunchedEffect(Unit) { io { it.vehicles().toList() }.onSuccess { vehicles = it } }
    var vehicle by remember { mutableStateOf<Models.VehicleRef?>(null) }
    LaunchedEffect(vehicles) { if (vehicle == null) vehicle = vehicles.firstOrNull { it.registration == preferredRegistration } ?: vehicles.firstOrNull() }
    var cat by remember { mutableStateOf<Models.Category?>(null) }
    LaunchedEffect(cats) { if (cat == null) cat = cats?.firstOrNull { it.code == initial["category"] } ?: cats?.firstOrNull() }
    var title by remember { mutableStateOf(initial["title"] ?: "") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    OpsSheet(Sheet.PANNE.title, { onClose(null) }, action = "Envoyer à l'atelier", actionEnabled = vehicle != null && cat != null, busy = busy, onAction = {
        val v = vehicle; val k = cat
        if (v != null && k != null) {
            if (title.trim().length < 5) { error = "Décrivez la panne (5 caractères au moins)."; return@OpsSheet }
            busy = true; error = null
            scope.launch {
                io { Ops.of(it).requestWork(v.id, k.code, title.trim()) }.onSuccess { onClose("Demande envoyée à l'atelier pour ${v.registration}.") }
                    .onFailure { error = it.readable() }
                busy = false
            }
        }
    }) {
        Text("Bruit, voyant, fuite, pneu : l'atelier qualifie la demande et vous recontacte. Un danger immédiat ? Arrêtez le véhicule.",
            style = Nf.type.body, color = Nf.colors.textSecondary)
        Spacer(Modifier.height(Space.s4))
        if (err != null) { ErrorState(err, session, retry); return@OpsSheet }
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            NfPicker("Véhicule", vehicles, vehicle, { it.registration + " · " + it.label }, Modifier.fillMaxWidth()) { vehicle = it }
            NfPicker("Type de panne", cats.orEmpty(), cat, { it.label }, Modifier.fillMaxWidth()) { cat = it }
            NfField(title, { title = it }, "Ce que vous constatez", Modifier.fillMaxWidth(), singleLine = false, placeholder = "Bruit au freinage, roue avant gauche")
        }
        error?.let { Spacer(Modifier.height(Space.s4)); NoticeCard(Statut.ALERTE, it) }
    }
}

// ------------------------------------------------------------------ atelier : mes interventions (maintenance:write)

@Composable
fun WorkOrdersSheet(session: Session, onClose: () -> Unit) {
    val c = Nf.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val (list, err, retry) = rememberLoad(Unit) { it.workOrders() }
    var acting by remember { mutableStateOf<WorkOrder?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var kmS by remember { mutableStateOf("") }
    var work by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) proof = readPhoto(ctx, u) ?: run { error = "Justificatif illisible ou trop lourd (10 Mo maximum)."; null }
    }
    OpsSheet(Sheet.ATELIER.title, onClose) {
        when {
            err != null -> ErrorState(err, session, retry)
            list == null -> Loading()
            list.isEmpty() -> NoticeCard(Statut.CONFORME, "Aucune intervention ouverte", "Les demandes des conducteurs et du parc arrivent ici.")
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    Counter("à qualifier", list.count { it.status == "DEMANDE" }.toLong(), Modifier.weight(1f))
                    Counter("en cours", list.count { it.status == "EN_COURS" }.toLong(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(Space.s3))
                list.forEach { o ->
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(o.title, style = Nf.type.title, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(listOfNotNull(o.registration, o.vehicleLabel, o.categoryLabel).joinToString(" · "), style = Nf.type.caption, color = c.textSecondary)
                        Text(listOfNotNull(o.requestedBy?.let { "par $it" }, o.createdAt?.let { DT_FMT.format(it) }).joinToString(" · "),
                            style = Nf.type.caption, color = c.textTertiary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusChip(if (o.status == "EN_COURS") Statut.CONFORME else if (o.status == "DEMANDE") Statut.ATTENTION else Statut.INFO, o.statusLabel)
                            Spacer(Modifier.weight(1f))
                            val label = when (o.next) { "QUALIFIEE" -> "Qualifier"; "EN_COURS" -> "Démarrer"; "CLOTUREE" -> "Clôturer"; else -> null }
                            if (label != null && (o.next != "CLOTUREE" || session.can(Permission.MAINTENANCE_VALIDATE))) PillButton(label, kind = PillKind.ACCENT) {
                                acting = o; error = null; kmS = o.odometerKm?.let { groupFr(Math.round(it)) } ?: ""; work = ""; cost = ""; proof = null
                            }
                        }
                    }
                }
            }
        }
    }
    acting?.let { o ->
        val closing = o.next == "CLOTUREE"
        NfDialog(if (closing) "Clôturer l'intervention ?" else if (o.next == "EN_COURS") "Démarrer l'intervention ?" else "Qualifier la demande ?",
            onDismiss = { acting = null }, confirm = if (closing) "Clôturer" else "Confirmer", busy = busy, body = o.title + " · " + o.registration,
            onConfirm = {
                val close = if (!closing) null else {
                    val k = num(kmS); val cc = num(cost); val p = proof
                    if (k == null || work.trim().length < 3 || cc == null || p == null) { error = "Clôture : kilométrage, travaux réalisés, coût et justificatif obligatoires."; return@NfDialog }
                    Triple(k, cc, p)
                }
                busy = true; error = null
                scope.launch {
                    io { r ->
                        val ops = Ops.of(r)
                        val wc = close?.let { (k, cc, p) -> WorkClose(k, work.trim(), cc, ops.upload("MAINTENANCE", o.vehicleId, p.first, p.second)) }
                        ops.transition(o, o.next!!, wc)
                    }.onSuccess { acting = null; retry() }.onFailure { error = it.readable() }
                    busy = false
                }
            }) {
            if (closing) {
                Spacer(Modifier.height(Space.s4))
                Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                    NfField(kmS, { kmS = it }, "Compteur (km)", Modifier.fillMaxWidth(), type = KeyboardType.Number)
                    NfField(work, { work = it }, "Travaux réalisés", Modifier.fillMaxWidth(), singleLine = false)
                    NfField(cost, { cost = it }, "Coût (FCFA)", Modifier.fillMaxWidth(), type = KeyboardType.Number)
                    PillButton(proof?.let { "Justificatif : " + it.first } ?: "Joindre la facture (photo)", Modifier.fillMaxWidth(), kind = PillKind.QUIET,
                        icon = if (proof == null) Icons.Filled.Add else null) { picker.launch("image/*") }
                }
            }
            error?.let { Spacer(Modifier.height(Space.s3)); Text(it, style = Nf.type.caption, color = Nf.colors.statusDangerContent) }
        }
    }
}
