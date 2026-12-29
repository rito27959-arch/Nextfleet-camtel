package cm.camtel.nextfleet.mobile.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE)

/** Titre éditorial de la direction : « Lundi matin, 07:42 ». */
fun editorialNow(now: LocalDateTime = LocalDateTime.now(DOUALA)): String {
    val part = when (now.hour) { in 5..11 -> "matin"; in 12..17 -> "après-midi"; else -> "soir" }
    return WEEKDAY.format(now).replaceFirstChar { it.titlecase(Locale.FRANCE) } + " " + part + ", " + HOUR.format(now.atZone(DOUALA))
}

/** État de flotte calculé par le serveur → statut (forme + libellé). */
fun Models.VehicleLive.statut(): Statut = when (state) {
    "EN_MOUVEMENT" -> Statut.CONFORME
    "A_VERIFIER" -> Statut.ATTENTION
    else -> Statut.INFO
}

private sealed interface ToValidate {
    val key: String
    class Fuel(val o: Models.FuelOrder) : ToValidate { override val key = "f" + o.id }
    class Mission(val m: Models.Mission) : ToValidate { override val key = "m" + m.id }
}

/**
 * Accueil gestionnaire : chiffre héros « en mission » (tuile indigo et mini-histogramme des vitesses), « À valider »
 * (la seule surface citron), puis la vue flotte — carte et liste des véhicules en mission, mise à jour toutes les 10 s.
 */
@Composable
fun ManagerHome(session: Session, flow: MissionFlow, onThread: (String) -> Unit, onSheet: (Sheet) -> Unit = {}) {
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    var fleet by remember { mutableStateOf<List<Models.VehicleLive>?>(null) }
    var fleetError by remember { mutableStateOf<Throwable?>(null) }
    var orders by remember { mutableStateOf<List<Models.FuelOrder>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<ToValidate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    val canFleet = session.can(Permission.MISSION_MANAGE) || session.can(Permission.GPS_READ)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // une seule surface citron : si l'état illustré de la carte en contient, la tuile « À valider » passe en surface
    val citronTile = fleetError?.let { citronFor(ctx, it.etat()) } != true

    LaunchedEffect(Unit) { while (true) { delay(10_000); tick++ } }
    LaunchedEffect(tick, flow.reloads) {
        if (canFleet) io { it.fleetLive().toList() }.onSuccess { fleet = it; fleetError = null }.onFailure { fleetError = it }
        if (session.can(Permission.FUEL_ORDER_APPROVE)) io { it.fuelOrders().toList() }.onSuccess { orders = it }
    }
    val pending: List<ToValidate> = buildList {
        if (session.can(Permission.FUEL_ORDER_APPROVE)) orders.filter { it.status == "SUBMITTED" }.forEach { add(ToValidate.Fuel(it)) }
        if (session.can(Permission.MISSION_MANAGE)) flow.missions.orEmpty().filter { it.status == Models.MissionStatus.DRAFT }.forEach { add(ToValidate.Mission(it)) }
    }
    val live = fleet.orEmpty()
    val moving = live.count { it.state == "EN_MOUVEMENT" }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.s5, end = Space.s5, bottom = barClearance())) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = Space.s4, bottom = Space.s4)) {
                Text("Gestion de flotte · ${firstName(session)}", style = Nf.type.label, color = c.textSecondary)
                Text(editorialNow(), style = Nf.type.titleLarge.copy(fontSize = Nf.type.titleLarge.fontSize * 1.25f, lineHeight = Nf.type.titleLarge.lineHeight * 1.25f), color = c.textPrimary)
            }
        }
        item {
            // une rangée de deux tuiles (132 dp, chiffre 72 sp) : la file « À valider » reste dans la première vue
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                MorphTile(c.expressiveIndigo, Modifier.weight(1f).height(Target.driving * 2)) {
                    Fx(FxIcons.truck, IconSize.xl + Space.s1, Modifier.align(Alignment.TopEnd).padding(Space.s4))
                    Column(Modifier.padding(Space.s4)) {
                        Text("En mission", style = Nf.type.label, color = c.expressiveOnIndigo)
                        RollingNumber(live.size.toLong(), Nf.type.display, c.expressiveOnIndigo)
                        if (fleet == null) Text("chargement…", style = Nf.type.caption, color = c.expressiveOnIndigo)
                        else ShapeCount(Statut.CONFORME, "$moving en mouvement")
                    }
                }
                val vb = if (citronTile) c.expressiveCitron else c.surface
                val vf = if (citronTile) c.expressiveOnCitron else c.textPrimary
                MorphTile(vb, Modifier.weight(1f).height(Target.driving * 2)) {
                    Fx(FxIcons.bell, IconSize.xl + Space.s1, Modifier.align(Alignment.TopEnd).padding(Space.s4))
                    Column(Modifier.padding(Space.s4)) {
                        Text("À valider", style = Nf.type.label, color = vf)
                        RollingNumber(pending.size.toLong(), Nf.type.display, vf)
                        Text("bons et missions", style = Nf.type.caption, color = vf)
                    }
                }
            }
        }
        item { SectionTitle("À valider", trailing = if (pending.isEmpty()) null else "${pending.size}") }
        if (pending.isEmpty()) item { NoticeCard(Statut.CONFORME, "Rien à valider", "Les bons soumis et les missions en brouillon de votre périmètre apparaissent ici.") }
        items(pending, key = { it.key }) { p -> PendingCard(p) { confirm = p } }

        // parc : vidanges et papiers, sinistres, amendes, réservations (selon les droits)
        val sheets = session.sheets()
        if (sheets.isNotEmpty()) {
            item { SectionTitle("Parc") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    if (Sheet.VEHICULE in sheets) ShortcutRow(FxIcons.gear, "Vidanges et entretiens", "Véhicule par véhicule, échéances et papiers") { onSheet(Sheet.VEHICULE) }
                    if (Sheet.SINISTRE in sheets) ShortcutRow(FxIcons.bell, "Sinistres", "Déclarés dans le périmètre") { onSheet(Sheet.SINISTRE) }
                    if (Sheet.AMENDES in sheets) ShortcutRow(FxIcons.papers, "Amendes", "Contraventions du parc") { onSheet(Sheet.AMENDES) }
                    if (Sheet.RESERVATION in sheets) ShortcutRow(FxIcons.calendar, "Réserver un véhicule", "Pour un déplacement hors mission") { onSheet(Sheet.RESERVATION) }
                }
            }
        }
        if (canFleet) {
            item { SectionTitle("Vue flotte", trailing = if (fleet != null) "mise à jour toutes les 10 s" else null) }
            item {
                Box(Modifier.fillMaxWidth().height(Target.driving * 4).clip(RoundedCornerShape(Radius.xl))) {
                    NfMap(themePalette(), Modifier.fillMaxSize(),
                        markers = live.map { MapMarker(it.vehicleId, it.lat, it.lon, it.registration, it.statut()) })
                }
            }
            fleetError?.let { e -> item { EtatIllustre(e.etat(), vars = mapOf("code" to e.code(), "role" to (roleLabel(session))), onAction = { tick++ }) } }
            items(live, key = { "v" + it.vehicleId }) { v -> VehicleRow(v) }
        }
    }

    confirm?.let { p ->
        val (title, body, action) = when (p) {
            is ToValidate.Fuel -> Triple("Valider ${p.o.orderNumber} ?",
                "${groupFr(Math.round(p.o.authorizedLiters))} L pour ${p.o.registration} à ${p.o.supplierName}. Le valideur doit être distinct du demandeur.",
                "Valider le bon")
            is ToValidate.Mission -> Triple("Autoriser ${p.m.reference} ?",
                "${p.m.driverName ?: "Le conducteur affecté"} pourra la démarrer avec ${p.m.registration}. Son GPS ne s'allumera qu'à ce démarrage.",
                "Autoriser la mission")
        }
        NfDialog(title, onDismiss = { confirm = null }, confirm = action, busy = busy, statut = Statut.ATTENTION, body = body, onConfirm = {
            busy = true
            scope.launch {
                val r = when (p) {
                    is ToValidate.Fuel -> io { it.approveFuelOrder(p.o.id) }.map { "Bon ${it.orderNumber} validé." }
                    is ToValidate.Mission -> io { it.authorizeMission(p.m.id) }.map { "Mission ${it.reference} autorisée." }
                }
                busy = false; confirm = null
                r.onSuccess { done = it; tick++; flow.reload() }.onFailure { flow.alert = "Action impossible" to it.readable() }
            }
        })
    }
    done?.let { msg ->
        NfDialog("C'est fait", onDismiss = { done = null }, confirm = "OK", onConfirm = { done = null }, body = msg, statut = Statut.CONFORME, dismiss = null)
    }
}

/** Décompte sur tuile indigo : forme du statut + libellé (jamais la couleur seule). */
@Composable
private fun ShapeCount(s: Statut, label: String) {
    val c = Nf.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        StatusShape(s, c.expressiveOnIndigo, Modifier.size(IconSize.sm))
        Text(label, style = Nf.type.caption, color = c.expressiveOnIndigo)
    }
}

@Composable
private fun PendingCard(p: ToValidate, onClick: () -> Unit) {
    val c = Nf.colors
    NfCard(Modifier.fillMaxWidth().padding(vertical = Space.s1)) {
        Row(Modifier.padding(Space.s4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            Column(Modifier.weight(1f)) {
                when (p) {
                    is ToValidate.Fuel -> {
                        Text("Bon · ${groupFr(Math.round(p.o.authorizedLiters))} L", style = Nf.type.title, color = c.textPrimary)
                        Text("${p.o.orderNumber} · ${p.o.registration}", style = Nf.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.o.supplierName, style = Nf.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    is ToValidate.Mission -> {
                        Text(p.m.destination ?: p.m.reference, style = Nf.type.title, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.m.reference} · ${p.m.registration}", style = Nf.type.caption, color = c.textSecondary)
                        if (p.m.driverName != null) Text(p.m.driverName, style = Nf.type.caption, color = c.textSecondary)
                    }
                }
                Spacer(Modifier.height(Space.s2))
                StatusChip(Statut.ATTENTION, if (p is ToValidate.Fuel) "À valider" else "À autoriser")
            }
            PillButton(if (p is ToValidate.Fuel) "Valider" else "Autoriser", kind = PillKind.ACCENT, onClick = onClick)
        }
    }
}

@Composable
private fun VehicleRow(v: Models.VehicleLive) {
    val c = Nf.colors
    NfCard(Modifier.fillMaxWidth().padding(vertical = Space.s1)) {
        Row(Modifier.padding(Space.s4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            Column(Modifier.weight(1f)) {
                Plate(v.registration, bg = c.surfaceSunken)
                Spacer(Modifier.height(Space.s2))
                Text(listOfNotNull(v.driverName, v.destination?.let { "→ $it" }).joinToString(" "), style = Nf.type.body, color = c.textPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(v.missionRef, v.vehicleLabel).joinToString(" · "), style = Nf.type.caption, color = c.textSecondary, maxLines = 1)
                Spacer(Modifier.height(Space.s2))
                StatusChip(v.statut(), v.stateLabel ?: v.statut().meta.label)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(groupFr(Math.round(v.speedKmh ?: 0.0)), style = Nf.type.titleLarge, color = c.textPrimary)
                Text("km/h", style = Nf.type.caption, color = c.textSecondary)
            }
        }
    }
}
