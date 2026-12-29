package cm.camtel.nextfleet.mobile.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.NavigationBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingState

/** Onglets. L'ordre des valeurs est celui des extras de recette « captureTab » (0 = accueil). Icônes 3D Fluent. */
enum class Tab(val label: String, val fx: Int) {
    HOME("Accueil", FxIcons.home),
    DRIVE("Conduite", FxIcons.drive),
    MESSAGES("Messages", FxIcons.messages),
    ASSISTANT("Assistant", FxIcons.assistant),
    PROFILE("Profil", FxIcons.profile),
    MISSIONS("Missions", FxIcons.missions),
}

/** Onglets visibles selon les droits (le serveur contrôle de toute façon chaque appel). */
fun tabsFor(session: Session, driveAvailable: Boolean): List<Tab> = buildList {
    add(Tab.HOME)
    if (session.can(Permission.MISSION_DRIVE) || session.can(Permission.MISSION_MANAGE) || session.can(Permission.GPS_READ)) add(Tab.MISSIONS)
    // « Conduite » n'est pas une destination : c'est un mode ouvert par la mission (accueil, missions)
    if (session.can(Permission.CHAT_USE)) add(Tab.MESSAGES)
    if (session.can(Permission.ASSISTANT_USE)) add(Tab.ASSISTANT)
    add(Tab.PROFILE)
}

/** Profil « gestionnaire » : accueil « à valider + vue flotte ». */
fun Session.isManager(): Boolean = can(Permission.MISSION_MANAGE) || can(Permission.GPS_READ) || can(Permission.FUEL_ORDER_APPROVE)

/**
 * Respiration sous le contenu des onglets. La barre de navigation est ANCRÉE (le contenu s'arrête au-dessus d'elle) et
 * porte elle-même l'encart de la navigation système : aucun contenu ne passe dessous.
 */
@Composable
fun barClearance(): Dp = Space.s6

/**
 * Accueil à onglets : contenu plein écran, barre d'onglets flottante en pilules (encre sur crème, crème sur encre ;
 * l'onglet actif est une pilule au ton du fond). En conduite active, la barre disparaît : l'écran de conduite a ses
 * propres pilules de 76 dp.
 */
@Composable
fun HomeScreen(
    session: Session, tab: Tab, onTab: (Tab) -> Unit, openThread: String?, onOpenThread: (String?) -> Unit,
    onLogout: () -> Unit, onReplayOnboarding: () -> Unit, demoDrive: Boolean, autoStart: Boolean = false, initialFuel: FuelMode? = null,
    initialSheet: Sheet? = null,
) {
    // fonctions de terrain (vidange, sinistre, amendes, réservation, panne, atelier) : feuille plein écran
    var sheet by remember { mutableStateOf<Pair<Sheet, String?>?>(initialSheet?.let { it to null }) }
    val ctx = LocalContext.current
    val c = Nf.colors
    val flow = rememberMissionFlow(session, autoStart)
    var fuel by remember { mutableStateOf<Pair<FuelMode, String?>?>(initialFuel?.let { it to null }) }
    var done by remember { mutableStateOf<String?>(null) }
    var ticket by remember { mutableStateOf<cm.camtel.nextfleet.mobile.data.Models.FuelOrder?>(null) }
    var departing by remember { mutableStateOf<String?>(null) }
    // moment « le GPS s'allume » : la tuile mission se déploie vers la conduite
    flow.onStarted = { m -> departing = m.destination ?: m.reference }
    val tracking = remember(flow.reloads, flow.missions) { TrackingState.of(ctx).active() }
    val driveActive = tracking || demoDrive
    val tabs = tabsFor(session, driveActive)
    val current = if (tab in tabs || tab == Tab.DRIVE) tab else Tab.HOME
    val driving = current == Tab.DRIVE
    if (current != Tab.HOME) BackHandler { onTab(Tab.HOME) }
    val motion = motionOn()

    val showBar = !(driving && driveActive) && !(current == Tab.MESSAGES && openThread != null)
    // pastille de la messagerie : non-lus, relus toutes les 15 s (seulement si le profil a la messagerie)
    var unread by remember { mutableLongStateOf(0L) }
    if (session.can(Permission.CHAT_USE)) LaunchedEffect(session, openThread) {
        while (true) {
            io { r -> r.conversations().sumOf { it.unread } }.onSuccess { unread = it }
            delay(15_000)
        }
    }
    var offline by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(session) {
        while (true) { offline = runCatching { cm.camtel.nextfleet.mobile.NexFleetApp.get().repository()?.offlineSince() }.getOrNull(); delay(15_000) }
    }
    Box(Modifier.fillMaxSize().background(if (driving) c.drivingBackground else c.background)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(current, transitionSpec = {
                    if (motion) fadeIn(NfMotion.fade()) togetherWith fadeOut(NfMotion.fade()) else fadeIn(androidx.compose.animation.core.snap()) togetherWith fadeOut(androidx.compose.animation.core.snap())
                }, label = "onglet") { t ->
                    when (t) {
                        Tab.HOME -> if (session.isManager()) ManagerHome(session, flow, onThread = { onOpenThread(it); onTab(Tab.MESSAGES) },
                            onSheet = { sheet = it to null })
                            else DriverHome(session, flow, onDrive = { onTab(Tab.DRIVE) }, onThread = { onOpenThread(it); onTab(Tab.MESSAGES) },
                                onFuel = { m, reg -> fuel = m to reg }, onTicket = { ticket = it }, onMissions = { onTab(Tab.MISSIONS) },
                                onSheet = { sh, reg -> sheet = sh to reg })
                        Tab.MISSIONS -> MissionsScreen(session, flow, onDrive = { onTab(Tab.DRIVE) }, onThread = { onOpenThread(it); onTab(Tab.MESSAGES) })
                        Tab.DRIVE -> DriveScreen(flow, demoDrive, onExit = { onTab(Tab.HOME) }, onProblem = { reg -> sheet = Sheet.PANNE to reg })
                        Tab.MESSAGES -> MessagesScreen(openThread, onOpenThread, onHome = { onTab(Tab.HOME) })
                        Tab.ASSISTANT -> AssistantScreen()
                        Tab.PROFILE -> ProfileScreen(session, onLogout, onReplayOnboarding)
                    }
                }
                // fondu au-dessus de la barre : le contenu qui défile ne s'arrête pas net contre elle
                if (showBar && !driving) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(Space.s10)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, c.background))))
            }
            // hors-ligne : les données affichées sont celles du stockage local (Repository.offlineSince)
            offline?.let { since -> OfflineStrip(since) }
            if (showBar) NfNavigationBar(tabs, if (current == Tab.DRIVE) Tab.HOME else current, onTab, night = driving,
                badges = mapOf(Tab.MESSAGES to unread))
        }
        AnimatedVisibility(ticket != null, enter = androidx.compose.animation.scaleIn(NfMotion.snappy(), initialScale = 0.9f) + fadeIn(NfMotion.fade()),
            exit = fadeOut(NfMotion.fade())) {
            val t = ticket
            if (t != null) {
                BackHandler { ticket = null }
                FuelTicket(t, session.can(Permission.FUEL_FILL_CREATE), onFill = { ticket = null; fuel = FuelMode.FILL to t.registration }, onClose = { ticket = null })
            }
        }
        departing?.let { d -> DepartureTransition(d) { departing = null; onTab(Tab.DRIVE) } }
        flow.loop?.let { l -> BackHandler { flow.loop = null }; MissionLoopScreen(l) { flow.loop = null } }
        AnimatedVisibility(sheet != null,
            enter = slideInVertically(NfMotion.standard()) { it } + fadeIn(NfMotion.fade()),
            exit = slideOutVertically(NfMotion.standard()) { it } + fadeOut(NfMotion.fade())) {
            val sh = sheet
            if (sh != null) FieldSheet(sh.first, session, sh.second ?: flow.today?.registration) { msg -> sheet = null; if (msg != null) done = msg }
        }
        AnimatedVisibility(fuel != null,
            enter = slideInVertically(NfMotion.standard()) { it } + fadeIn(NfMotion.fade()),
            exit = slideOutVertically(NfMotion.standard()) { it } + fadeOut(NfMotion.fade())) {
            val f = fuel
            if (f != null) FuelScreen(f.first, f.second) { msg -> fuel = null; done = msg }
        }
    }
    MissionFlowDialogs(flow, onFinished = { if (current == Tab.DRIVE) onTab(Tab.HOME) })
    done?.let { msg ->
        NfDialog("C'est fait", onDismiss = { done = null }, confirm = "OK", onConfirm = { done = null }, body = msg,
            statut = Statut.CONFORME, dismiss = null)
    }
}

/**
 * Barre de navigation Material 3 (NavigationBar), pleine largeur, ancrée en bas, encart de navigation gestuelle
 * compris. Surface du thème séparée du contenu par un filet de 1 dp (pas d'ombre). Onglet actif : indicateur en pilule
 * 64 × 32 dp au conteneur d'accent, icône remplie ; inactifs : icône au contour. Libellé toujours visible (Inter,
 * étiquette du design system). L'indicateur arrive en ressort (amortissement 0,8), instantané si les animations sont
 * réduites. [night] : palette Nuit sur l'onglet Conduite hors mission (masquée pendant la conduite).
 */
@Composable
fun NfNavigationBar(tabs: List<Tab>, current: Tab, onTab: (Tab) -> Unit, night: Boolean = false, badges: Map<Tab, Long> = emptyMap()) {
    val c = Nf.colors
    // sombre : surface élevée (#2D251F), jamais l'inverse crème ; clair : blanc
    val container = if (night) c.drivingSurface else c.surfaceElevated
    val indicator = if (night) c.drivingAction else c.actionAccentContainer
    val onIndicator = if (night) c.drivingOnAction else c.actionOnAccentContainer
    val active = if (night) c.drivingText else c.textPrimary
    val idle = if (night) c.drivingTextSecondary else c.textSecondary
    Column {
        Hairline(color = if (night) c.drivingBackground else c.separator)
        NavigationBar(containerColor = container, tonalElevation = Space.s0) {
            tabs.forEach { t ->
                val on = t == current
                val k by animateFloatAsState(if (on) 1f else 0f, nfSpec(NfMotion.standard()), label = "indicateur")
                Column(
                    Modifier.weight(1f).height(Target.driving + Space.s1).selectable(on, onClick = { onTab(t) }, role = Role.Tab,
                        interactionSource = remember { MutableInteractionSource() }, indication = null)
                        .semantics { contentDescription = t.label + (badges[t]?.takeIf { it > 0 }?.let { ", $it non lus" } ?: "") },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(width = Target.field, height = Space.s8), contentAlignment = Alignment.Center) {
                        // indicateur : la pilule s'ouvre depuis le centre, en ressort
                        Box(Modifier.size(width = Target.field, height = Space.s8).graphicsLayer { scaleX = 0.4f + 0.6f * k; alpha = k }
                            .clip(PillShape).background(indicator))
                        Fx(t.fx, IconSize.lg + Space.s1, dim = !on)
                        val n = badges[t] ?: 0L
                        if (n > 0) Box(Modifier.align(Alignment.TopEnd).padding(end = Space.s2).heightIn(min = IconSize.sm)
                            .clip(PillShape).background(c.actionAccent).padding(horizontal = Space.s1), contentAlignment = Alignment.Center) {
                            Text(if (n > 99) "99+" else n.toString(), style = Nf.type.caption.copy(fontWeight = NfTokens.Font.Weight.bold, lineHeight = Nf.type.caption.fontSize),
                                color = c.actionOnAccent)
                        }
                    }
                    Spacer(Modifier.height(Space.s1))
                    Text(t.label, style = Nf.type.label, color = if (on) active else idle, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Bandeau hors-ligne (au-dessus de la barre) : depuis quand les données affichées sont locales. */
@Composable
private fun OfflineStrip(since: Long) {
    val c = Nf.colors
    Row(Modifier.fillMaxWidth().background(c.statusInfoContainer).padding(horizontal = Space.s5, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        StatusShape(Statut.INFO, c.statusInfoOnContainer)
        Text("Hors ligne · données de " + HOUR.format(java.time.Instant.ofEpochMilli(since)) + " · mise à jour au retour du réseau",
            style = Nf.type.caption, color = c.statusInfoOnContainer, maxLines = 2)
    }
}
