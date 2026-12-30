package cm.camtel.nextfleet.mobile.app

import android.app.Activity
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import cm.camtel.nextfleet.designsystem.NfTokens
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingBus
import cm.camtel.nextfleet.mobile.ui.FieldActivity
import cm.camtel.nextfleet.mobile.ui.PapersActivity
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE).withZone(DOUALA)
val WHEN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.FRANCE).withZone(DOUALA)

fun today(): String = DAY.format(LocalDate.now(DOUALA)).replaceFirstChar { it.titlecase(Locale.FRANCE) }
/** Rôle réel, en clair (et non la description longue de la matrice des habilitations). */
fun roleLabel(s: Session): String = when (s.primaryRole()?.name) {
    "DRIVER" -> "Conducteur"
    "FLEET_MANAGER" -> "Gestionnaire de flotte"
    "MAINTENANCE" -> "Maintenance"
    "CONTROLLER" -> "Contrôleur"
    "AUDITOR" -> "Auditeur"
    "ADMIN" -> "Administrateur technique"
    else -> s.primaryRole()?.label ?: ""
}

fun firstName(s: Session) = s.displayName.substringBefore(' ').substringBefore('(')
fun greeting(): String = if (LocalTime.now(DOUALA).hour < 18) "Bonjour" else "Bonsoir"

/** État du GPS, TOUJOURS affiché : actif seulement pendant une mission démarrée. */
@Composable
fun GpsChip(flow: MissionFlow, modifier: Modifier = Modifier) {
    val a = flow.running
    if (a != null) StatusChip(Statut.CONFORME, "GPS actif", modifier)
    else StatusChip(Statut.INFO, "GPS éteint", modifier)
}

/**
 * Accueil conducteur, composé pour tenir dans la première vue : la mission du jour (tuile indigo, destination en
 * 96 sp, trajectoire pointillée, pas-à-pas Contrôle → Départ → Arrivée), l'étape en cours en citron, l'unique action
 * en mandarine, puis le ticket carburant (rose) et les papiers. Le reste (plein, panne, chiffres) suit en défilant.
 */
@Composable
fun DriverHome(session: Session, flow: MissionFlow, onDrive: () -> Unit, onThread: (String) -> Unit, onFuel: (FuelMode, String?) -> Unit,
               onTicket: (Models.FuelOrder) -> Unit = {}, onMissions: () -> Unit = {}, onSheet: (Sheet, String?) -> Unit = { _, _ -> }) {
    val c = Nf.colors
    val activity = androidx.activity.compose.LocalActivity.current
    // positions en attente d'envoi (service de mission) : état « synchro en attente »
    var pending by remember { mutableIntStateOf(TrackingBus.last().pending) }
    DisposableEffect(Unit) {
        val l = TrackingBus.Listener { s -> pending = s.pending }
        TrackingBus.register(l)
        onDispose { TrackingBus.unregister(l) }
    }
    var orders by remember { mutableStateOf<List<Models.FuelOrder>>(emptyList()) }
    LaunchedEffect(flow.reloads) {
        if (session.can(Permission.FUEL_FILL_CREATE) || session.can(Permission.FUEL_ORDER_CREATE)) {
            io { it.fuelOrders().toList() }.onSuccess { orders = it.filter { o -> o.usable() } }
        }
    }
    val drives = session.can(Permission.MISSION_DRIVE)
    val mission = flow.today
    val active = flow.running
    val registration = mission?.registration?.takeIf { it.isNotBlank() }
    val bon = orders.firstOrNull { it.registration == registration } ?: orders.firstOrNull()
    val canCheck = drives || session.can(Permission.MAINTENANCE_WRITE)
    // une seule surface citron : si l'illustration « synchro » (citron) est affichée, le contrôle passe en surface
    val synchro = pending > 0

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.s5, end = Space.s5, bottom = barClearance()),
        verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = Space.s3)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(today(), style = Nf.type.body, color = c.textSecondary, modifier = Modifier.weight(1f))
                    if (drives) GpsChip(flow)
                }
                Text("${greeting()} ${firstName(session)}", style = Nf.type.headline.copy(fontSize = Nf.type.titleLarge.fontSize * 1.25f,
                    lineHeight = Nf.type.titleLarge.lineHeight * 1.25f), color = c.textPrimary, maxLines = 1)
            }
        }
        if (drives) {
            // erreur de chargement pendant une mission : bandeau AU-DESSUS, la mission et ses actions restent là
            if (flow.error != null && active != null) item { ErrorBanner(flow) }
            when {
                flow.missions == null && flow.error == null && active == null -> item { Loading() }
                flow.error != null && active == null -> item {
                    val f = flow.failure
                    EtatIllustre(f?.etat() ?: cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.ErreurInattendue,
                        vars = mapOf("code" to (f?.code() ?: "E-0"), "role" to (roleLabel(session))), onAction = { flow.reload() })
                }
                mission == null -> item {
                    EtatIllustre(cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.ListeVide,
                        vars = mapOf("jour" to java.time.format.DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE).format(LocalDate.now(DOUALA))),
                        onAction = onMissions)
                }
                else -> {
                    if (synchro) item {
                        val ctx = LocalContext.current
                        EtatIllustre(cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.SynchroEnAttente, vars = mapOf("n" to pending.toString()),
                            onAction = { cm.camtel.nextfleet.mobile.tracking.TrackingService.drain(ctx) }, actionKind = PillKind.QUIET)
                    }
                    item { MissionHero(mission!!, step = if (active != null) 3 else 1, onThread = onThread) }
                    if (active == null) {
                        if (canCheck) item {
                            StepTile("Étape 1 · à faire maintenant", "Contrôle du véhicule", "Pneus, feux, niveaux · 2 min", FxIcons.check, citron = !synchro) {
                                activity?.let { a -> a.startActivity(FieldActivity.open(a, FieldActivity.CHECK)) }
                            }
                        }
                        item { StartPill("Démarrer la mission", "Étape 2 · le GPS s'allume à cet instant") { flow.starting = mission } }
                    } else {
                        item { StartPill("Ouvrir la conduite", "Étape 3 · GPS actif jusqu'à l'arrivée", onClick = onDrive) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                                if (active.conversationId != null) PillButton("Messages", Modifier.weight(1f), kind = PillKind.QUIET, height = Target.field) { onThread(active.conversationId) }
                                PillButton("Terminer", Modifier.weight(1f), kind = PillKind.QUIET, height = Target.field) { flow.requestFinish(active) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                if (session.can(Permission.FUEL_ORDER_CREATE) || session.can(Permission.FUEL_FILL_CREATE)) {
                    // le ticket du conducteur : rose
                    Column(Modifier.weight(1f).heightIn(min = Target.driving + Space.s5).clip(RoundedCornerShape(Radius.lg)).background(c.expressiveRose)
                        .pressable({ if (bon != null) onTicket(bon) else onFuel(FuelMode.ORDER, registration) },
                            label = if (bon != null) "Afficher le ticket carburant" else "Demander un bon carburant")
                        .padding(horizontal = Space.s4, vertical = Space.s3)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Bon carburant", style = Nf.type.label, color = c.expressiveOnRose, modifier = Modifier.weight(1f))
                            Fx(FxIcons.ticket, IconSize.xl)
                        }
                        if (bon != null) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                RollingNumber(Math.round(bon.authorizedLiters - bon.deliveredLiters), Nf.type.display.copy(fontSize = Nf.type.headline.fontSize,
                                    lineHeight = Nf.type.headline.lineHeight), c.expressiveOnRose)
                                Text(" L", style = Nf.type.title, color = c.expressiveOnRose, modifier = Modifier.padding(bottom = Space.s1))
                            }
                            Text(bon.orderNumber, style = Nf.type.caption, color = c.expressiveOnRose, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Spacer(Modifier.height(Space.s3))
                            Text("Demander un bon", style = Nf.type.title, color = c.expressiveOnRose)
                        }
                    }
                }
                if (registration != null) {
                    Column(Modifier.weight(1f).heightIn(min = Target.driving + Space.s5).clip(RoundedCornerShape(Radius.lg)).background(c.surface)
                        .pressable({ activity?.let { a -> a.startActivity(PapersActivity.open(a, registration)) } }, label = "Papiers du véhicule")
                        .padding(horizontal = Space.s4, vertical = Space.s3)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Papiers", style = Nf.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                            Fx(FxIcons.papers, IconSize.xl)
                        }
                        Spacer(Modifier.height(Space.s1))
                        Plate(registration, bg = c.surfaceSunken, style = Nf.type.plate.copy(fontSize = Nf.type.body.fontSize))
                        Spacer(Modifier.height(Space.s1))
                        Text("Assurance, vignette, carte grise", style = Nf.type.caption, color = c.textSecondary)
                    }
                }
            }
        }
        item { SectionTitle("Sur le terrain") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                if (session.can(Permission.FUEL_FILL_CREATE)) ShortcutRow(FxIcons.fuel, "Saisir un plein", "Compteur, litres et photo du reçu") { onFuel(FuelMode.FILL, registration) }
                if (session.can(Permission.FUEL_ORDER_CREATE)) ShortcutRow(FxIcons.ticket, "Demander un bon carburant", "Soumis à validation") { onFuel(FuelMode.ORDER, registration) }
                val sheets = session.sheets()
                if (Sheet.ATELIER in sheets) ShortcutRow(FxIcons.missions, "Mes interventions", "Qualifier, démarrer, clôturer") { onSheet(Sheet.ATELIER, registration) }
                if (Sheet.VEHICULE in sheets) ShortcutRow(FxIcons.gear, "Vidange et entretien", "Prochaine vidange, échéances, papiers") { onSheet(Sheet.VEHICULE, registration) }
                if (Sheet.PANNE in sheets) ShortcutRow(FxIcons.repair, "Signaler une panne", "Transmis à l'atelier") { onSheet(Sheet.PANNE, registration) }
                if (Sheet.SINISTRE in sheets) ShortcutRow(FxIcons.bell, "Déclarer un sinistre", "Accident, dommage, vol — avec photos") { onSheet(Sheet.SINISTRE, registration) }
                if (Sheet.RESERVATION in sheets) ShortcutRow(FxIcons.calendar, "Réserver un véhicule", "Déplacement hors mission") { onSheet(Sheet.RESERVATION, registration) }
                if (Sheet.AMENDES in sheets) ShortcutRow(FxIcons.papers, "Mes amendes", "Contraventions qui vous sont attribuées") { onSheet(Sheet.AMENDES, registration) }
                if (canCheck && (!drives || active != null)) ShortcutRow(FxIcons.check, "Contrôle du véhicule", "Avant chaque départ") {
                    activity?.let { a -> a.startActivity(FieldActivity.open(a, FieldActivity.CHECK)) }
                }
            }
        }
        if (drives && flow.missions != null) {
            val done = flow.missions!!.count { it.status == Models.MissionStatus.FINISHED }
            item { SectionTitle("Vos chiffres") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    Counter("à démarrer", flow.authorized.size.toLong(), Modifier.weight(1f))
                    Counter(if (done > 1) "terminées" else "terminée", done.toLong(), Modifier.weight(1f))
                }
            }
        }
    }
}

/** Raccourci : icône 3D, titre, détail, flèche. */
@Composable
fun ShortcutRow(fx: Int, title: String, detail: String, onClick: () -> Unit) {
    val c = Nf.colors
    Row(Modifier.fillMaxWidth().heightIn(min = Target.field).clip(RoundedCornerShape(Radius.lg)).background(c.surface).pressable(onClick, label = title)
        .padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        FxBadge(fx)
        Column(Modifier.weight(1f)) {
            Text(title, style = Nf.type.bodyLarge.copy(fontWeight = NfTokens.Font.Weight.bold), color = c.textPrimary)
            Text(detail, style = Nf.type.caption, color = c.textSecondary)
        }
        Arrow(c.textSecondary, Modifier.size(IconSize.md))
    }
}

/** L'étape en cours : la seule surface citron de l'écran. */
@Composable
private fun StepTile(eyebrow: String, title: String, detail: String, fx: Int, citron: Boolean = true, onClick: () -> Unit) {
    val c = Nf.colors
    val bg = if (citron) c.expressiveCitron else c.surface
    val fg = if (citron) c.expressiveOnCitron else c.textPrimary
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(bg).pressable(onClick, label = title)
        .padding(start = Space.s5, end = Space.s4, top = Space.s3, bottom = Space.s3), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, style = Nf.type.label, color = fg)
            Text(title, style = Nf.type.title, color = fg)
            Text(detail, style = Nf.type.body, color = fg)
        }
        // flèche neutre (et non une coche verte, qui se lirait « fait » sur une étape à faire)
        Box(Modifier.size(Target.field).clip(CircleShape).background(fg), contentAlignment = Alignment.Center) {
            Arrow(bg, Modifier.size(IconSize.lg))
        }
    }
}

/** L'unique action de la vue : pilule mandarine de 64 dp à deux lignes. */
@Composable
private fun StartPill(title: String, detail: String, onClick: () -> Unit) {
    val c = Nf.colors
    Row(Modifier.fillMaxWidth().heightIn(min = Target.field).clip(PillShape).background(c.expressiveMandarine).pressable(onClick, label = title)
        .padding(start = Space.s6, end = Space.s2, top = Space.s2, bottom = Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Nf.type.title, color = c.expressiveOnMandarine)
            Text(detail, style = Nf.type.body, color = c.expressiveOnMandarine)
        }
        Box(Modifier.size(Target.standard).clip(CircleShape).background(c.expressiveOnMandarine), contentAlignment = Alignment.Center) {
            Arrow(c.expressiveMandarine, Modifier.size(IconSize.lg))
        }
    }
}

/** Mission du jour : destination en 96 sp, trajectoire (pointillée avant départ, pleine en mission), pas-à-pas. */
@Composable
fun MissionHero(m: Models.Mission, step: Int, onThread: (String) -> Unit = {}) {
    val c = Nf.colors
    val on = c.expressiveOnIndigo
    MorphTile(c.expressiveIndigo, Modifier.fillMaxWidth()) {
        if (m.destination != null) Trajectory(on, Modifier.align(Alignment.TopEnd).padding(top = Space.s10, end = Space.s5).size(width = Target.driving * 1.6f, height = Target.driving),
            solid = if (step >= 3) 1f else 0f)
        Column(Modifier.padding(start = Space.s5, end = Space.s5, top = Space.s4, bottom = Space.s5)) {
            Text((if (step >= 3) "EN COURS · " else "MISSION DU JOUR · ") + m.reference, style = Nf.type.label, color = on)
            val dest = m.destination ?: m.reference
            // repli (mission connue du seul appareil) : pas de destination, la référence en titre simple
            Text(dest, style = when { m.destination == null -> Nf.type.headline; dest.length <= 6 -> Nf.type.hero; else -> Nf.type.display },
                color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m.purpose != null) Text(m.purpose, style = Nf.type.body, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(Space.s3))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                if (m.registration.isNotBlank()) Plate(m.registration)
                Column {
                    val at = m.startedAt ?: m.plannedStart
                    if (at != null) Text((if (m.startedAt != null) "Parti à " else "Départ ") + HOUR.format(at), style = Nf.type.label, color = on)
                    if (m.origin != null) Text("de " + m.origin, style = Nf.type.caption, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(Space.s3))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                listOf("Contrôle", "Départ", "Arrivée").forEachIndexed { i, label ->
                    val n = i + 1
                    val current = n == step
                    val done = n < step
                    Row(Modifier.weight(1f).heightIn(min = Space.s8).clip(PillShape)
                        .background(if (current) on else Color.Transparent)
                        .border(NfTokens.Size.Border.hairline * 1.5f, if (current) on else c.drivingTextSecondary, PillShape)
                        .padding(horizontal = Space.s2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(if (done) "✓ " else "$n ", style = Nf.type.label, color = if (current) c.expressiveIndigo else on)
                        Text(label, style = Nf.type.label, color = if (current) c.expressiveIndigo else on, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Bandeau d'erreur compact (forme ▲ + titre de l'état illustré + Réessayer), quand la vue doit rester utilisable. */
@Composable
fun ErrorBanner(flow: MissionFlow) {
    val c = Nf.colors
    val ctx = LocalContext.current
    val etat = flow.failure?.etat() ?: cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.ErreurInattendue
    val t = EtatsTextes.of(ctx, etat)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(c.statusDangerContainer).padding(start = Space.s4, end = Space.s2, top = Space.s2, bottom = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        StatusShape(Statut.ALERTE, c.statusDangerOnContainer, Modifier.size(IconSize.md))
        Column(Modifier.weight(1f)) {
            Text(t?.titre ?: "Données indisponibles", style = Nf.type.label, color = c.statusDangerOnContainer)
            Text("La mission en cours reste accessible.", style = Nf.type.caption, color = c.statusDangerOnContainer)
        }
        TextLink("Réessayer", color = c.statusDangerOnContainer) { flow.reload() }
    }
}

@Composable
fun Counter(label: String, value: Long, modifier: Modifier = Modifier, bg: Color = Nf.colors.surface, fg: Color = Nf.colors.textPrimary) {
    Column(modifier.clip(RoundedCornerShape(Radius.lg)).background(bg).padding(horizontal = Space.s5, vertical = Space.s4)) {
        RollingNumber(value, Nf.type.display, fg)
        Text(label, style = Nf.type.label, color = fg)
    }
}

/** Petite tuile d'action sur surface : forme de statut, titre, sous-titre, flèche. */
@Composable
fun SmallTile(title: String, sub: String, statut: Statut, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Nf.colors
    NfCard(modifier.heightIn(min = Target.driving * 2), onClick = onClick) {
        Column(Modifier.padding(Space.s5)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusShape(statut, statusContent(statut), Modifier.size(IconSize.lg))
                Spacer(Modifier.weight(1f))
                Arrow(c.textSecondary, Modifier.size(IconSize.md))
            }
            Spacer(Modifier.height(Space.s6))
            Text(title, style = Nf.type.title, color = c.textPrimary)
            Text(sub, style = Nf.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun statusContent(s: Statut): Color = when (s) {
    Statut.CONFORME -> Nf.colors.statusSuccessContent
    Statut.ATTENTION -> Nf.colors.statusWarningContent
    Statut.ALERTE -> Nf.colors.statusDangerContent
    Statut.INFO -> Nf.colors.statusInfoContent
}

/** Plaque d'immatriculation : chasse fixe, sur pilule papier. */
@Composable
fun Plate(text: String, modifier: Modifier = Modifier, bg: Color = Nf.colors.surface, style: androidx.compose.ui.text.TextStyle = Nf.type.plate) {
    val c = Nf.colors
    Text(text, style = style, maxLines = 1, softWrap = false, color = c.textPrimary, modifier = modifier.clip(RoundedCornerShape(Radius.sm)).background(bg)
        .padding(horizontal = Space.s3, vertical = Space.s1))
}

