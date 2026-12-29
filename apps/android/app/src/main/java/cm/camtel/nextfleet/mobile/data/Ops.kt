package cm.camtel.nextfleet.mobile.data

import cm.camtel.nextfleet.domain.security.Permission
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Fonctions de terrain au-delà des missions : vidanges, entretiens prévus, échéances et papiers, sinistres, amendes,
 * réservations, interventions d'atelier. Une seule interface, deux implémentations :
 *  - [RemoteOps] : les routes EXISTANTES de l'API (services/nextfleet-api), aucune n'est inventée (docs/android/COUVERTURE.md) ;
 *  - [DemoOps]  : données fictives cohérentes avec DemoRepository, MÊMES règles d'accès que le serveur.
 * Le serveur reste juge des droits ; l'application ne fait que masquer ce qui serait refusé.
 */

class OilStatus(val vehicleId: String, val registration: String, val model: String, val currentKm: Double?, val lastDoneOn: LocalDate?,
                val lastKm: Double?, val oilLabel: String?, val nextDueKm: Double?, val nextDueOn: LocalDate?, val remainingKm: Double?,
                val daysLeft: Long?, val state: String) {
    /** EN_RETARD, A_PREVOIR, AUCUNE, SANS_INTERVALLE, A_JOUR → libellé. */
    val stateLabel: String get() = when (state) {
        "EN_RETARD" -> "En retard"; "A_PREVOIR" -> "À prévoir"; "AUCUNE" -> "Aucune vidange enregistrée"
        "SANS_INTERVALLE" -> "Sans intervalle"; else -> "À jour"
    }
}

class OilChange(val id: String, val vehicleId: String, val registration: String, val doneOn: LocalDate, val odometerKm: Double,
                val oilLabel: String?, val oilLiters: Double?, val filters: List<String>, val nextDueKm: Double?, val nextDueOn: LocalDate?,
                val costXaf: Double?, val garageLabel: String?, val author: String?)

class OilChangeInput(val vehicleId: String, val doneOn: LocalDate, val odometerKm: Double, val oilLabel: String?, val oilLiters: Double?,
                     val oilFilter: Boolean, val airFilter: Boolean, val fuelFilter: Boolean, val intervalKm: Int?, val intervalMonths: Int?,
                     val costXaf: Double?, val garageLabel: String?)

class ServicePlan(val id: String, val vehicleId: String, val registration: String, val task: String, val nextDueKm: Double?,
                  val nextDueOn: LocalDate?, val remainingKm: Double?, val daysLeft: Long?, val state: String, val progressPct: Int)

class VehicleDoc(val id: String, val docType: String, val reference: String?, val validUntil: LocalDate?)

class Incident(val id: String, val reference: String, val vehicleId: String, val registration: String, val kind: String, val severity: String,
               val occurredAt: Instant, val place: String?, val description: String?, val status: String, val driverName: String?) {
    val statusLabel: String get() = when (status) {
        "DECLARE" -> "Déclaré"; "EN_EXPERTISE" -> "En expertise"; "EN_REPARATION" -> "En réparation"; "CLOS" -> "Clos"
        "CLASSE_SANS_SUITE" -> "Classé sans suite"; else -> status
    }
}

class IncidentInput(val vehicleId: String, val kind: String, val severity: String, val occurredAt: Instant, val place: String,
                    val description: String, val injuries: Boolean, val thirdParty: Boolean, val thirdPartyInfo: String?,
                    val policeReportRef: String?, val vehicleDrivable: Boolean, val photoFileIds: List<String>)

class Fine(val id: String, val registration: String, val offenceAt: Instant, val place: String?, val offence: String, val noticeNumber: String?,
           val amountXaf: Double, val dueOn: LocalDate?, val status: String, val paidOn: LocalDate?, val chargedToDriver: Boolean,
           val driverName: String?, val overdue: Boolean) {
    val statusLabel: String get() = when (status) {
        "A_PAYER" -> "À payer"; "PAYEE" -> "Payée"; "CONTESTEE" -> "Contestée"; "ANNULEE" -> "Annulée"; else -> status
    }
}

class Booking(val id: String, val reference: String, val vehicleId: String, val registration: String, val vehicleLabel: String?,
              val start: Instant, val end: Instant, val status: String, val purpose: String?, val destination: String?, val decisionNote: String?) {
    val statusLabel: String get() = when (status) {
        "DEMANDEE" -> "Demandée"; "APPROUVEE" -> "Validée"; "REFUSEE" -> "Refusée"; "REMISE" -> "Clés remises"
        "RENDUE" -> "Rendue"; "ANNULEE" -> "Annulée"; else -> status
    }
    val cancellable: Boolean get() = status == "DEMANDEE" || status == "APPROUVEE"
}

class Availability(val vehicleId: String, val registration: String, val label: String?, val seats: Int?, val free: Boolean, val reason: String?)

class BookingInput(val vehicleId: String, val start: Instant, val end: Instant, val purpose: String, val destination: String?, val passengers: Int?)

class WorkOrder(val id: String, val vehicleId: String, val registration: String, val vehicleLabel: String?, val categoryLabel: String?,
                val title: String, val status: String, val odometerKm: Double?, val costXaf: Double?, val workDone: String?,
                val requestedBy: String?, val createdAt: Instant?, val version: Long) {
    val statusLabel: String get() = when (status) {
        "DEMANDE" -> "Demandée"; "QUALIFIEE" -> "Qualifiée"; "PLANIFIEE" -> "Planifiée"; "EN_COURS" -> "En cours"
        "CLOTUREE" -> "Clôturée"; "ANNULEE" -> "Annulée"; else -> status
    }
    /** Prochaine étape proposée sur mobile (le reste se fait au bureau). */
    val next: String? get() = when (status) { "DEMANDE" -> "QUALIFIEE"; "QUALIFIEE", "PLANIFIEE" -> "EN_COURS"; "EN_COURS" -> "CLOTUREE"; else -> null }
}

class WorkClose(val odometerKm: Double, val workDone: String, val costXaf: Double, val proofFileId: String)

interface OpsApi {
    fun oilStatus(): List<OilStatus>
    fun oilChanges(vehicleId: String): List<OilChange>
    fun addOilChange(c: OilChangeInput): OilChange
    fun servicePlans(vehicleId: String): List<ServicePlan>
    fun documents(vehicleId: String): List<VehicleDoc>
    fun dueDates(vehicleId: String): List<Models.DueRef>
    fun incidents(): List<Incident>
    fun declareIncident(c: IncidentInput): Incident
    fun fines(): List<Fine>
    fun bookings(): List<Booking>
    fun availability(start: Instant, end: Instant): List<Availability>
    fun book(c: BookingInput): Booking
    fun cancelBooking(id: String, reason: String): Booking
    fun workOrders(): List<WorkOrder>
    fun transition(o: WorkOrder, to: String, close: WorkClose? = null): WorkOrder
    fun categories(): List<Models.Category>
    fun requestWork(vehicleId: String, categoryCode: String, title: String): String
    fun upload(purpose: String, vehicleId: String, name: String, bytes: ByteArray): String
}

object Ops {
    fun of(repo: Repository): OpsApi = when (repo) {
        is RemoteRepository -> RemoteOps(repo)
        is DemoRepository -> DemoOps.forRepository(repo)
        else -> throw Repository.demoOnly("Cette fonction")
    }
}

// ------------------------------------------------------------------ JSON

private fun JSONObject.str(k: String): String? = if (isNull(k) || !has(k)) null else optString(k).ifBlank { null }
private fun JSONObject.num(k: String): Double? = if (isNull(k) || !has(k)) null else optDouble(k).takeIf { !it.isNaN() }
private fun JSONObject.day(k: String): LocalDate? = str(k)?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
private fun JSONObject.at(k: String): Instant? = str(k)?.let { runCatching { Instant.parse(it) }.getOrNull() }
private fun JSONObject.long(k: String): Long? = if (isNull(k) || !has(k)) null else optLong(k)
private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
private fun q(v: String) = URLEncoder.encode(v, "UTF-8")

class RemoteOps(private val r: RemoteRepository) : OpsApi {
    private fun get(path: String) = JSONArray(r.api("GET", path, null, null)).objects()
    private fun post(path: String, body: JSONObject?, ifMatch: String? = null) = JSONObject(r.api("POST", path, body?.toString(), ifMatch))

    override fun oilStatus() = get("/api/v1/oil-changes/status").map {
        OilStatus(it.getString("vehicleId"), it.optString("registration"), it.optString("model"), it.num("currentKm"), it.day("lastDoneOn"),
            it.num("lastKm"), it.str("oilLabel"), it.num("nextDueKm"), it.day("nextDueOn"), it.num("remainingKm"), it.long("daysLeft"),
            it.optString("state", "AUCUNE"))
    }

    private fun oil(o: JSONObject) = OilChange(o.getString("id"), o.getString("vehicleId"), o.optString("registration"), o.day("doneOn")!!,
        o.num("odometerKm") ?: 0.0, o.str("oilLabel"), o.num("oilLiters"),
        o.optJSONArray("filters")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
        o.num("nextDueKm"), o.day("nextDueOn"), o.num("costXaf"), o.str("garageLabel"), o.str("author"))

    override fun oilChanges(vehicleId: String) = get("/api/v1/oil-changes?vehicleId=${q(vehicleId)}").map(::oil)

    override fun addOilChange(c: OilChangeInput): OilChange = oil(post("/api/v1/oil-changes", JSONObject()
        .put("vehicleId", c.vehicleId).put("doneOn", c.doneOn.toString()).put("odometerKm", c.odometerKm)
        .put("oilLabel", c.oilLabel).put("oilLiters", c.oilLiters).put("oilFilter", c.oilFilter).put("airFilter", c.airFilter)
        .put("fuelFilter", c.fuelFilter).put("transmissionOil", false).put("coolant", false).put("washerFluid", false)
        .put("intervalKm", c.intervalKm).put("intervalMonths", c.intervalMonths).put("costXaf", c.costXaf).put("garageLabel", c.garageLabel)))

    override fun servicePlans(vehicleId: String) = get("/api/v1/service-plans?vehicleId=${q(vehicleId)}").map {
        ServicePlan(it.getString("id"), it.getString("vehicleId"), it.optString("registration"), it.optString("task"), it.num("nextDueKm"),
            it.day("nextDueOn"), it.num("remainingKm"), it.long("daysLeft"), it.optString("state"), it.optInt("progressPct"))
    }

    override fun documents(vehicleId: String) = get("/api/v1/vehicles/${q(vehicleId)}/documents").map {
        VehicleDoc(it.getString("id"), it.optString("docType"), it.str("reference"), it.day("validUntil"))
    }

    override fun dueDates(vehicleId: String): List<Models.DueRef> = r.vehicleDueDates(vehicleId)

    private fun incident(o: JSONObject) = Incident(o.getString("id"), o.optString("reference"), o.getString("vehicleId"), o.optString("registration"),
        o.optString("kind"), o.optString("severity"), o.at("occurredAt") ?: Instant.EPOCH, o.str("place"), o.str("description"),
        o.optString("status"), o.str("driverName"))

    override fun incidents() = get("/api/v1/incidents").map(::incident)

    override fun declareIncident(c: IncidentInput) = incident(post("/api/v1/incidents", JSONObject()
        .put("vehicleId", c.vehicleId).put("kind", c.kind).put("severity", c.severity).put("occurredAt", c.occurredAt.toString())
        .put("place", c.place).put("description", c.description).put("injuries", c.injuries).put("thirdParty", c.thirdParty)
        .put("thirdPartyInfo", c.thirdPartyInfo).put("policeReportRef", c.policeReportRef).put("vehicleDrivable", c.vehicleDrivable)
        .put("photoFileIds", JSONArray(c.photoFileIds))))

    override fun fines() = get("/api/v1/fines").map {
        Fine(it.getString("id"), it.optString("registration"), it.at("offenceAt") ?: Instant.EPOCH, it.str("place"), it.optString("offence"),
            it.str("noticeNumber"), it.num("amountXaf") ?: 0.0, it.day("dueOn"), it.optString("status"), it.day("paidOn"),
            it.optBoolean("chargedToDriver"), it.str("driverName"), it.optBoolean("overdue"))
    }

    private fun booking(o: JSONObject) = Booking(o.getString("id"), o.optString("reference"), o.getString("vehicleId"), o.optString("registration"),
        o.str("vehicleLabel"), o.at("start") ?: Instant.EPOCH, o.at("end") ?: Instant.EPOCH, o.optString("status"), o.str("purpose"),
        o.str("destination"), o.str("decisionNote"))

    override fun bookings() = get("/api/v1/bookings?mine=true").map(::booking)

    override fun availability(start: Instant, end: Instant) = get("/api/v1/bookings/availability?start=${q(start.toString())}&end=${q(end.toString())}").map {
        Availability(it.getString("vehicleId"), it.optString("registration"), it.str("label"), if (it.isNull("seats")) null else it.optInt("seats"),
            it.optBoolean("free"), it.str("reason"))
    }

    override fun book(c: BookingInput) = booking(post("/api/v1/bookings", JSONObject().put("vehicleId", c.vehicleId)
        .put("start", c.start.toString()).put("end", c.end.toString()).put("purpose", c.purpose).put("destination", c.destination)
        .put("passengers", c.passengers)))

    override fun cancelBooking(id: String, reason: String) = booking(post("/api/v1/bookings/${q(id)}/cancel", JSONObject().put("reason", reason)))

    private fun order(o: JSONObject) = WorkOrder(o.getString("id"), o.getString("vehicleId"), o.optString("registration"), o.str("vehicleLabel"),
        o.str("categoryLabel"), o.optString("title"), o.optString("status"), o.num("odometerKm"), o.num("costXaf"), o.str("workDone"),
        o.str("requestedBy"), o.at("createdAt"), o.optLong("version"))

    override fun workOrders() = get("/api/v1/maintenance-orders?open=true").map(::order)

    override fun transition(o: WorkOrder, to: String, close: WorkClose?) = order(post("/api/v1/maintenance-orders/${q(o.id)}/transition",
        JSONObject().put("status", to).apply {
            if (close != null) put("odometerKm", close.odometerKm).put("workDone", close.workDone).put("costXaf", close.costXaf)
                .put("proofFileId", close.proofFileId)
        }, o.version.toString()))

    override fun categories(): List<Models.Category> = r.maintenanceCategories()
    override fun requestWork(vehicleId: String, categoryCode: String, title: String): String = r.requestWork(vehicleId, categoryCode, title)
    override fun upload(purpose: String, vehicleId: String, name: String, bytes: ByteArray): String = r.upload(purpose, vehicleId, name, bytes)
}

// ------------------------------------------------------------------ démonstration (données fictives, mêmes règles)

class DemoOps private constructor(private val repo: DemoRepository) : OpsApi {
    companion object {
        @Volatile private var last: DemoOps? = null
        fun forRepository(r: DemoRepository): DemoOps = last?.takeIf { it.repo === r } ?: DemoOps(r).also { last = it }
    }

    private val zone = ZoneId.of("Africa/Douala")
    /** Horaire fictif lisible : [days] jours depuis aujourd'hui, à [hour] h pile (heure de Douala). */
    private fun at(days: Long, hour: Int): Instant = LocalDate.now(zone).plusDays(days).atTime(hour, 0).atZone(zone).toInstant()
    private val today get() = LocalDate.now(zone)
    private fun s(): Session = repo.current() ?: throw Repository.RepositoryException(Repository.RepositoryException.Kind.UNAUTHORIZED, "Session expirée, reconnectez-vous.")
    private fun need(vararg p: Permission) { if (p.none { s().can(it) }) throw Repository.RepositoryException(Repository.RepositoryException.Kind.FORBIDDEN, "Cette action n'est pas ouverte à votre profil.") }
    private fun bad(m: String): Nothing = throw Repository.RepositoryException(Repository.RepositoryException.Kind.VALIDATION, m)

    private class V(val id: String, val reg: String, val model: String, val km: Double, val driver: String?)
    private val vehicles = listOf(V("veh-7302", "CE 7302 RT", "Isuzu D-Max", 61_204.0, "conducteur"), V("veh-5520", "LT 5520 CE", "Renault Duster", 88_410.0, "mbarga"),
        V("veh-4210", "CE 4210 MK", "Toyota Hilux", 142_870.0, "abena"))

    private val oil = mutableListOf(
        OilChange("oc-1", "veh-7302", "CE 7302 RT", today.minusMonths(4), 52_350.0, "5W30 synthétique", 6.5, listOf("Filtre à huile"), 62_350.0,
            today.plusMonths(2), 48_500.0, "Garage central (fictif)", "Atelier central"),
        OilChange("oc-0", "veh-7302", "CE 7302 RT", today.minusMonths(10), 42_180.0, "5W30 synthétique", 6.5, listOf("Filtre à huile", "Filtre à air"),
            52_180.0, today.minusMonths(4), 61_000.0, "Garage central (fictif)", "Atelier central"),
        OilChange("oc-2", "veh-5520", "LT 5520 CE", today.minusMonths(7), 77_900.0, "10W40", 5.0, listOf("Filtre à huile"), 87_900.0,
            today.minusMonths(1), 39_000.0, "Garage central (fictif)", "Atelier central"))

    private fun scoped(): List<V> {
        val me = s()
        val all = me.can(Permission.MISSION_MANAGE) || me.can(Permission.MAINTENANCE_WRITE) || me.can(Permission.GPS_READ)
        if (all) return vehicles
        need(Permission.VEHICLE_READ)
        return vehicles.filter { it.driver == me.login }
    }

    override fun oilStatus(): List<OilStatus> {
        val order = listOf("EN_RETARD", "A_PREVOIR", "AUCUNE", "SANS_INTERVALLE", "A_JOUR")
        return scoped().map { v ->
            val last = oil.filter { it.vehicleId == v.id }.maxByOrNull { it.doneOn }
            val remaining = last?.nextDueKm?.let { it - v.km }
            val days = last?.nextDueOn?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it) }
            val state = when {
                last == null -> "AUCUNE"
                (remaining != null && remaining < 0) || (days != null && days < 0) -> "EN_RETARD"
                (remaining != null && remaining <= 1000) || (days != null && days <= 30) -> "A_PREVOIR"
                else -> "A_JOUR"
            }
            OilStatus(v.id, v.reg, v.model, v.km, last?.doneOn, last?.odometerKm, last?.oilLabel, last?.nextDueKm, last?.nextDueOn, remaining, days, state)
        }.sortedBy { order.indexOf(it.state) }
    }

    override fun oilChanges(vehicleId: String): List<OilChange> {
        if (scoped().none { it.id == vehicleId }) return emptyList()
        return oil.filter { it.vehicleId == vehicleId }.sortedByDescending { it.doneOn }
    }

    override fun addOilChange(c: OilChangeInput): OilChange {
        need(Permission.MAINTENANCE_WRITE)
        if (c.doneOn.isAfter(today.plusDays(1))) bad("La date de vidange ne peut pas être future.")
        val v = vehicles.firstOrNull { it.id == c.vehicleId } ?: bad("Véhicule introuvable.")
        val filters = buildList { if (c.oilFilter) add("Filtre à huile"); if (c.fuelFilter) add("Filtre à carburant"); if (c.airFilter) add("Filtre à air") }
        val o = OilChange("oc-" + (oil.size + 1), v.id, v.reg, c.doneOn, c.odometerKm, c.oilLabel, c.oilLiters, filters,
            c.intervalKm?.let { c.odometerKm + it }, c.intervalMonths?.let { c.doneOn.plusMonths(it.toLong()) }, c.costXaf, c.garageLabel, s().displayName)
        oil.add(0, o)
        return o
    }

    override fun servicePlans(vehicleId: String): List<ServicePlan> {
        val v = scoped().firstOrNull { it.id == vehicleId } ?: return emptyList()
        return listOf(
            ServicePlan("sp-1-${v.id}", v.id, v.reg, "Filtre à air", v.km + 4_200, today.plusMonths(3), 4_200.0, 92, "A_JOUR", 58),
            ServicePlan("sp-2-${v.id}", v.id, v.reg, "Plaquettes de frein avant", v.km + 600, null, 600.0, null, "A_PREVOIR", 94))
    }

    override fun documents(vehicleId: String): List<VehicleDoc> {
        if (scoped().none { it.id == vehicleId }) return emptyList()
        return listOf(VehicleDoc("doc-1", "ASSURANCE", "POL-2026-0457 (fictive)", today.plusDays(186)),
            VehicleDoc("doc-2", "VIGNETTE", "VIG-26-11823", today.plusDays(24)), VehicleDoc("doc-3", "VISITE_TECHNIQUE", "VT-8812", today.minusDays(3)),
            VehicleDoc("doc-4", "CARTE_GRISE", "CG-CE7302RT", null))
    }

    override fun dueDates(vehicleId: String): List<Models.DueRef> = documents(vehicleId).filter { it.validUntil != null }.map { d ->
        val left = java.time.temporal.ChronoUnit.DAYS.between(today, d.validUntil)
        Models.DueRef(d.docType, docLabel(d.docType), d.validUntil, left, if (left < 0) "EXPIRE" else if (left <= 30) "A_ECHEANCE" else "A_JOUR")
    }

    private val incidents = mutableListOf(
        Incident("inc-1", "SIN-DEMO-0004", "veh-7302", "CE 7302 RT", "BRIS_DE_GLACE", "MINEUR", at(-12, 17),
            "Carrefour Warda, Yaoundé", "Impact de gravillon sur le pare-brise, côté passager.", "EN_REPARATION", "Félix Kamga"))
    private val incidentOwner = mutableMapOf("inc-1" to "conducteur")

    override fun incidents(): List<Incident> {
        val me = s()
        return if (me.can(Permission.INCIDENT_MANAGE) || me.can(Permission.MAINTENANCE_WRITE)) incidents.toList()
        else incidents.filter { incidentOwner[it.id] == me.login }
    }

    override fun declareIncident(c: IncidentInput): Incident {
        need(Permission.INCIDENT_DECLARE)
        if (c.description.trim().length < 10) bad("Décrivez ce qui s'est passé (10 caractères au moins).")
        if (c.occurredAt.isAfter(Instant.now().plusSeconds(300))) bad("La date du sinistre ne peut pas être future.")
        val v = vehicles.firstOrNull { it.id == c.vehicleId } ?: bad("Véhicule introuvable.")
        val i = Incident("inc-" + (incidents.size + 1), "SIN-DEMO-%04d".format(incidents.size + 5), v.id, v.reg, c.kind, c.severity, c.occurredAt,
            c.place, c.description, "DECLARE", s().displayName)
        incidents.add(0, i); incidentOwner[i.id] = s().login
        return i
    }

    private val finesData = listOf(
        Fine("fi-1", "CE 7302 RT", at(-9, 11), "Boulevard du 20 Mai, Yaoundé", "Excès de vitesse (68 km/h pour 50)",
            "PV-2026-118734 (fictif)", 25_000.0, today.plusDays(21), "A_PAYER", null, false, "Félix Kamga", false),
        Fine("fi-2", "CE 7302 RT", at(-64, 9), "Nlongkak, Yaoundé", "Stationnement gênant", "PV-2026-096112 (fictif)",
            10_000.0, today.minusDays(34), "PAYEE", today.minusDays(40), true, "Félix Kamga", false))
    private val fineDriver = mapOf("fi-1" to "conducteur", "fi-2" to "conducteur")

    override fun fines(): List<Fine> {
        val me = s()
        // comme le serveur : gestion/coûts → tout le périmètre ; conducteur → ses contraventions seulement
        if (me.can(Permission.FINE_MANAGE) || me.can(Permission.COST_READ)) return finesData
        return finesData.filter { fineDriver[it.id] == me.login }
    }

    private val bookingsData = mutableListOf(
        Booking("bk-1", "RES-DEMO-0012", "veh-4210", "CE 4210 MK", "Toyota Hilux", at(2, 8), at(2, 17),
            "APPROUVEE", "Réunion régionale", "Ebolowa", "Validée par Aline Mvondo"))
    private val bookingOwner = mutableMapOf("bk-1" to "conducteur")

    override fun bookings(): List<Booking> = bookingsData.filter { bookingOwner[it.id] == s().login }

    override fun availability(start: Instant, end: Instant): List<Availability> {
        need(Permission.BOOKING_REQUEST, Permission.BOOKING_APPROVE)
        return vehicles.map { v ->
            val taken = bookingsData.firstOrNull { it.vehicleId == v.id && it.cancellable && it.start < end && start < it.end }
            val atelier = v.id == "veh-5520"
            Availability(v.id, v.reg, v.model, 5, taken == null && !atelier,
                when { atelier -> "En mission (MIS-2026-014)"; taken != null -> "Réservé (${taken.reference})"; else -> null })
        }
    }

    override fun book(c: BookingInput): Booking {
        need(Permission.BOOKING_REQUEST)
        if (!c.end.isAfter(c.start)) bad("La fin doit être après le début.")
        if (c.purpose.trim().length < 3) bad("Objet du déplacement obligatoire.")
        val a = availability(c.start, c.end).firstOrNull { it.vehicleId == c.vehicleId } ?: bad("Véhicule introuvable.")
        if (!a.free) throw Repository.RepositoryException(Repository.RepositoryException.Kind.CONFLICT, "Ce véhicule n'est pas libre sur ce créneau : ${a.reason}.")
        val b = Booking("bk-" + (bookingsData.size + 1), "RES-DEMO-%04d".format(bookingsData.size + 13), a.vehicleId, a.registration, a.label,
            c.start, c.end, "DEMANDEE", c.purpose.trim(), c.destination, null)
        bookingsData.add(0, b); bookingOwner[b.id] = s().login
        return b
    }

    override fun cancelBooking(id: String, reason: String): Booking {
        val b = bookingsData.firstOrNull { it.id == id } ?: bad("Réservation introuvable.")
        if (bookingOwner[id] != s().login) need(Permission.BOOKING_APPROVE)
        if (!b.cancellable) throw Repository.RepositoryException(Repository.RepositoryException.Kind.CONFLICT, "Seule une réservation demandée ou validée peut être annulée.")
        if (reason.trim().length < 5) bad("Motif d'annulation obligatoire (5 caractères au moins).")
        val n = Booking(b.id, b.reference, b.vehicleId, b.registration, b.vehicleLabel, b.start, b.end, "ANNULEE", b.purpose, b.destination, reason.trim())
        bookingsData.replaceAll { if (it.id == id) n else it }
        return n
    }

    private val orders = mutableListOf(
        WorkOrder("mo-1", "veh-5520", "LT 5520 CE", "Renault Duster", "Freinage", "Bruit au freinage, roue avant gauche", "DEMANDE", 88_410.0, null, null,
            "Alain Mbarga", at(0, 7), 1),
        WorkOrder("mo-2", "veh-7302", "CE 7302 RT", "Isuzu D-Max", "Vidange", "Vidange et filtre à huile", "QUALIFIEE", 61_204.0, null, null,
            "Aline Mvondo", at(-1, 14), 2),
        WorkOrder("mo-3", "veh-4210", "CE 4210 MK", "Toyota Hilux", "Électricité", "Phare avant droit hors service", "EN_COURS", 142_870.0, null, null,
            "Lucie Abena", at(-2, 9), 4))

    override fun workOrders(): List<WorkOrder> {
        need(Permission.MAINTENANCE_WRITE)
        return orders.filter { it.status != "CLOTUREE" && it.status != "ANNULEE" }
    }

    override fun transition(o: WorkOrder, to: String, close: WorkClose?): WorkOrder {
        need(Permission.MAINTENANCE_WRITE)
        val cur = orders.firstOrNull { it.id == o.id } ?: bad("Intervention introuvable.")
        if (cur.version != o.version) throw Repository.RepositoryException(Repository.RepositoryException.Kind.CONFLICT, "Cette intervention a été modifiée entre-temps.")
        if (cur.next != to) bad("Passage de « ${cur.statusLabel} » vers cette étape non permis.")
        if (to == "CLOTUREE") {
            need(Permission.MAINTENANCE_VALIDATE)
            if (close == null) bad("Clôture impossible, il manque : kilométrage, travaux réalisés, coût, justificatif.")
            if (close.workDone.isBlank()) bad("Clôture impossible, il manque : travaux réalisés.")
        }
        val n = WorkOrder(cur.id, cur.vehicleId, cur.registration, cur.vehicleLabel, cur.categoryLabel, cur.title, to,
            close?.odometerKm ?: cur.odometerKm, close?.costXaf ?: cur.costXaf, close?.workDone ?: cur.workDone, cur.requestedBy, cur.createdAt, cur.version + 1)
        orders.replaceAll { if (it.id == o.id) n else it }
        return n
    }

    override fun categories() = listOf(Models.Category("FREINAGE", "Freinage"), Models.Category("MOTEUR", "Moteur"), Models.Category("VIDANGE", "Vidange"),
        Models.Category("PNEUMATIQUES", "Pneumatiques"), Models.Category("ELECTRICITE", "Électricité"), Models.Category("CARROSSERIE", "Carrosserie"))

    override fun requestWork(vehicleId: String, categoryCode: String, title: String): String {
        val me = s()
        if (!(me.can(Permission.MAINTENANCE_WRITE) || me.can(Permission.VEHICLE_WRITE) || me.can(Permission.MISSION_DRIVE))) need(Permission.MAINTENANCE_WRITE)
        if (title.trim().length < 5) bad("Décrivez la panne (5 caractères au moins).")
        val v = vehicles.firstOrNull { it.id == vehicleId } ?: bad("Véhicule introuvable.")
        val cat = categories().firstOrNull { it.code == categoryCode }?.label
        val o = WorkOrder("mo-" + (orders.size + 1), v.id, v.reg, v.model, cat, title.trim(), "DEMANDE", v.km, null, null, me.displayName, Instant.now(), 1)
        orders.add(0, o)
        return o.id
    }

    override fun upload(purpose: String, vehicleId: String, name: String, bytes: ByteArray): String = repo.upload(purpose, vehicleId, name, bytes)
}

fun docLabel(t: String): String = when (t) {
    "ASSURANCE" -> "Assurance"; "VIGNETTE" -> "Vignette"; "VISITE_TECHNIQUE" -> "Visite technique"; "CARTE_GRISE" -> "Carte grise"
    "CARTE_BLEUE", "CARTE_ROSE" -> "Carte de circulation"; else -> t.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }
}
