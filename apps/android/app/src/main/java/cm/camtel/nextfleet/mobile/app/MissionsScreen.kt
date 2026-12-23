package cm.camtel.nextfleet.mobile.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.Session
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_NUM = DateTimeFormatter.ofPattern("d", Locale.FRANCE).withZone(DOUALA)
private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.FRANCE).withZone(DOUALA)

/** Statut d'une mission : forme + libellé (jamais la couleur seule). */
fun Models.MissionStatus.statut(): Pair<Statut, String> = when (this) {
    Models.MissionStatus.ACTIVE -> Statut.CONFORME to "En cours"
    Models.MissionStatus.AUTHORIZED -> Statut.INFO to "Autorisée"
    Models.MissionStatus.DRAFT -> Statut.ATTENTION to "À autoriser"
    Models.MissionStatus.FINISHED -> Statut.INFO to "Terminée"
    Models.MissionStatus.CANCELLED -> Statut.ALERTE to "Annulée"
}

/**
 * Missions : en cours, à démarrer (conducteur affecté), à autoriser (gestionnaire), historique. Démarrage et clôture
 * passent par [MissionFlow] (notice GPS, compteur, autorisations Android).
 */
@Composable
fun MissionsScreen(session: Session, flow: MissionFlow, onDrive: () -> Unit, onThread: (String) -> Unit) {
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    var authorizing by remember { mutableStateOf<Models.Mission?>(null) }
    var busy by remember { mutableStateOf(false) }
    val list = flow.missions
    val active = flow.running
    val drives = session.can(Permission.MISSION_DRIVE)
    val drafts = list?.filter { it.status == Models.MissionStatus.DRAFT }.orEmpty()
    val history = list?.filter { it.status == Models.MissionStatus.FINISHED || it.status == Models.MissionStatus.CANCELLED }.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.s5, end = Space.s5, bottom = barClearance())) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = Space.s4, bottom = Space.s2)) {
                Text(if (drives) "Vos missions" else "Missions du périmètre", style = Nf.type.label, color = c.textSecondary)
                Text("Missions", style = Nf.type.headline, color = c.textPrimary)
                if (drives) GpsChip(flow, Modifier.padding(top = Space.s2))
            }
        }
        if (list == null && flow.error == null) item { Loading() }
        if (flow.error != null && active != null) item { ErrorBanner(flow) }
        if (flow.error != null && active == null) item {
            val f = flow.failure
            EtatIllustre(f?.etat() ?: cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.ErreurInattendue, vars = mapOf("code" to (f?.code() ?: "E-0"), "role" to (roleLabel(session))),
                onAction = { flow.reload() })
        }
        if (active != null) {
            item { SectionTitle("En cours") }
            item {
                MissionCard(active, session, onClick = if (drives) onDrive else null) {
                    if (drives) PillButton("Conduite", kind = PillKind.ACTION, onClick = onDrive)
                }
            }
        }
        if (flow.authorized.isNotEmpty()) item { SectionTitle("À démarrer", trailing = "${flow.authorized.size}") }
        items(flow.authorized, key = { "a" + it.id }) { m ->
            MissionCard(m, session) {
                if (drives && active == null) PillButton("Démarrer", kind = PillKind.ACTION) { flow.starting = m }
            }
        }
        if (drafts.isNotEmpty() && session.can(Permission.MISSION_MANAGE)) {
            item { SectionTitle("À autoriser", trailing = "${drafts.size}") }
            items(drafts, key = { "d" + it.id }) { m ->
                MissionCard(m, session) { PillButton("Autoriser", kind = PillKind.ACCENT) { authorizing = m } }
            }
        }
        if (list != null && active == null && flow.authorized.isEmpty() && drafts.isEmpty()) {
            item {
                EtatIllustre(cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.ListeVide,
                    vars = mapOf("jour" to java.time.format.DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE).format(java.time.LocalDate.now(DOUALA))))
            }
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("Historique") }
            items(history, key = { "h" + it.id }) { m -> MissionCard(m, session, onClick = m.conversationId?.let { id -> { onThread(id) } }) {} }
        }
    }
    authorizing?.let { m ->
        NfDialog("Autoriser ${m.reference} ?", onDismiss = { authorizing = null }, confirm = "Autoriser la mission", busy = busy,
            statut = Statut.ATTENTION,
            body = "${m.driverName ?: "Le conducteur affecté"} pourra la démarrer avec ${m.registration}. Son GPS ne s'allumera qu'à ce démarrage.",
            onConfirm = {
                busy = true
                scope.launch {
                    io { it.authorizeMission(m.id) }.onSuccess { authorizing = null; flow.reload() }
                        .onFailure { authorizing = null; flow.alert = "Autorisation impossible" to it.readable() }
                    busy = false
                }
            })
    }
}

/** Carte de mission : bloc date, destination, référence · plaque, conducteur (gestionnaire), statut forme + libellé. */
@Composable
fun MissionCard(m: Models.Mission, session: Session, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    val c = Nf.colors
    NfCard(modifier.fillMaxWidth().padding(vertical = Space.s1), onClick = onClick) {
        Row(Modifier.padding(Space.s4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
            val at = m.startedAt ?: m.plannedStart
            Column(Modifier.size(Target.field).clip(RoundedCornerShape(Radius.md)).background(c.surfaceSunken),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(if (at != null) DAY_NUM.format(at) else "—", style = Nf.type.titleLarge, color = c.textPrimary)
                if (at != null) Text(MONTH.format(at).trimEnd('.'), style = Nf.type.caption, color = c.textSecondary)
            }
            Column(Modifier.weight(1f)) {
                Text(m.destination ?: m.purpose ?: m.reference, style = Nf.type.title, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(m.reference + " · " + m.registration, style = Nf.type.caption, color = c.textSecondary, maxLines = 2)
                if (!session.can(Permission.MISSION_DRIVE) && m.driverName != null) {
                    Text(m.driverName, style = Nf.type.caption, color = c.textSecondary, maxLines = 1)
                }
                Spacer(Modifier.height(Space.s2))
                val (s, label) = m.status.statut()
                StatusChip(s, label)
                // action sur sa propre ligne, alignée à droite : la puce n'est jamais écrasée
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { trailing() }
            }
        }
    }
}
