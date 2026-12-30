package cm.camtel.nextfleet.mobile.app

import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.Modifier
import cm.camtel.nextfleet.designsystem.Nf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.FixesForCapture
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Recette visuelle sur JVM (Robolectric, rendu natif + Roborazzi), sans émulateur : chaque écran refait, en mode
 * démonstration, dans les thèmes clair et sombre ; l'écran de conduite est rendu depuis les deux thèmes pour montrer
 * que la palette Nuit est forcée. Les PNG vont dans -Pnf.captures (par défaut work/captures-android).
 *
 * Limite : le moteur natif MapLibre ne se charge pas sur JVM ; les cartes y sont rendues par l'aperçu schématique
 * (le repli de l'application), pas par MapLibre.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class CapturesTest(private val theme: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf<Any>("clair"), arrayOf<Any>("sombre"))
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = File(System.getProperty("nf.captures") ?: "build/captures-android").also { it.mkdirs() }
    private val dark get() = theme == "sombre"

    private fun settle(ms: Long = 2400) {
        // attente généreuse : les lectures du dépôt passent par Dispatchers.IO (fils réels)
        repeat(12) {
            Thread.sleep(120)
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(ms / 12)
        }
        rule.waitForIdle()
    }

    /**
     * Capture d'un écran. Les encarts système d'un vrai téléphone sont INJECTÉS (barre d'état 24 dp, barre de navigation
     * gestuelle 24 dp) et une fausse barre d'état (heure, réseau, batterie) et une poignée gestuelle sont dessinées
     * par-dessus, uniquement dans la capture : tout contenu qui passerait dessous se verrait.
     */
    private fun shot(name: String, night: Boolean = false, before: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.setContent {
            // mouvement coupé (état final rendu directement) : les illustrations animées en boucle (AVD) ne laisseraient jamais
            // Compose au repos, et la capture doit être stable
            CompositionLocalProvider(LocalMapsEnabled provides false, LocalInlineDialogs provides true, LocalReduceMotion provides true) {
                NexFleetTheme(ThemeState(ThemeChoice.AUTO) {}, forceDark = dark) {
                    Box(Modifier.fillMaxSize().background(Nf.colors.background)) {
                        content()
                        FakeSystemBars(if (night) Nf.colors.drivingText else Nf.colors.textPrimary)
                    }
                }
            }
        }
        rule.runOnUiThread {
            val w = rule.activity.window
            WindowCompat.setDecorFitsSystemWindows(w, false)
            val d = rule.activity.resources.displayMetrics.density
            val top = (24 * d).toInt(); val bottom = (24 * d).toInt()
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, top, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                .setVisible(WindowInsetsCompat.Type.statusBars(), true)
                .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(w.decorView, insets)
        }
        settle()
        before()
        settle()
        rule.onRoot().captureRoboImage(File(out, "$name-$theme.png").path)
    }

    @Composable
    private fun FakeSystemBars(color: androidx.compose.ui.graphics.Color) {
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                // heure réelle de la recette (Douala) : cohérente avec « Bonjour / Bonsoir » et les horaires des données
                Text(java.time.LocalTime.now(DOUALA).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), style = Nf.type.label, color = color)
                Spacer(Modifier.weight(1f))
                Text("4G · 81 %", style = Nf.type.label, color = color)
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).width(108.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }

    private fun login(who: String): Session {
        FixesForCapture.status(0, 0)   // le bus de collecte est statique : aucun reste d'un test précédent
        val app = NexFleetApp.get()
        app.logout()
        val s = app.repository(true, "").login(who, "demo".toCharArray())
        app.setSession(s)
        return s
    }

    /** Démarre réellement m-015 dans le dépôt de démonstration et marque la mission active (sans lancer le service). */
    private fun startMission(): Session {
        val s = login("conducteur")
        val repo = NexFleetApp.get().repository()
        val st = TrackingState.of(ApplicationProvider.getApplicationContext())
        val r = repo.start("m-015", NOTICE, st.deviceId(), 61204.0)
        st.begin(r.mission.id, r.mission.reference, r.mission.startedAt.minusSeconds(43 * 60), r.missionToken, r.gatewayUrl, true)
        return s
    }

    private fun drive() {
        val t0 = System.currentTimeMillis()
        for (k in 0..40) {
            val f = k / 40.0
            // positions cohérentes avec la vitesse (≈ 18 m/s) : 445 m toutes les 25 s ; le compteur filtre les sauts
            FixesForCapture.post(3.8667 + 0.16 * f + 0.004 * Math.sin(k / 5.0), 11.5167 - 0.012 * f + 0.006 * Math.cos(k / 7.0),
                17.8, 350.0, t0 + k * 25_000L)
        }
    }

    @Composable
    private fun home(s: Session, tab: Tab, thread: String? = null) {
        HomeScreen(s, tab, {}, thread, {}, onLogout = {}, onReplayOnboarding = {}, demoDrive = false)
    }

    // ------------------------------------------------------------------ lancement, prise en main, connexion

    @Test fun lancement() = shot("01-lancement") { SplashScreen {} }

    @Test fun priseEnMain1() = shot("02a-prise-en-main") { Onboarding(0) {} }

    @Test fun priseEnMain2() = shot("02b-prise-en-main-gps") { Onboarding(1) {} }

    @Test fun priseEnMain3() = shot("02c-prise-en-main-carburant") { Onboarding(2) {} }

    @Test fun priseEnMain4() = shot("02d-prise-en-main-messages") { Onboarding(3) {} }

    @Test fun connexion() = shot("03a-connexion") { LoginScreen {} }

    @Test fun connexionDemo() = shot("03b-connexion-demo") { LoginScreen(initialDemo = true) {} }

    // ------------------------------------------------------------------ conducteur

    @Test fun accueilConducteur() {
        val s = login("conducteur")
        shot("04a-accueil-conducteur") { home(s, Tab.HOME) }
    }

    @Test fun accueilConducteurEnMission() {
        val s = startMission()
        shot("04b-accueil-en-mission") { home(s, Tab.HOME) }
    }

    @Test fun dialogueDemarrage() {
        val s = login("conducteur")
        var flow: MissionFlow? = null
        shot("04c-dialogue-demarrage", before = { flow?.let { f -> f.starting = f.authorized.first() } }) {
            val f = rememberMissionFlow(s, false); flow = f
            DriverHome(s, f, {}, {}, { _, _ -> })
            MissionFlowDialogs(f)
        }
    }

    @Test fun conduite() {
        val s = startMission()
        shot("05a-conduite", night = true, before = { drive() }) { home(s, Tab.DRIVE) }
    }

    @Test fun conduiteArrivee() {
        val s = startMission()
        var flow: MissionFlow? = null
        shot("05b-conduite-dialogue-arrivee", night = true, before = { drive(); flow?.let { f -> f.requestFinish(f.active!!, fromDrive = true) } }) {
            val f = rememberMissionFlow(s, false); flow = f
            DriveScreen(f, demo = false, onExit = {})
            MissionFlowDialogs(f)
        }
    }

    @Test fun conduiteVerrouillee() {
        val s = login("conducteur")
        shot("05c-conduite-gps-eteint", night = true) { home(s, Tab.DRIVE) }
    }

    @Test fun departMission() {
        login("conducteur")
        shot("04d-moment-depart-gps", night = true, before = { rule.mainClock.autoAdvance = false; rule.mainClock.advanceTimeBy(200) }) {
            DepartureTransition("Obala") {}
        }
    }

    @Test fun missionBouclee() {
        startMission()
        val repo = NexFleetApp.get().repository()
        val m = repo.finish("m-015", 61248.0)
        shot("05d-moment-mission-bouclee") { MissionLoopScreen(MissionLoop(m.with(m.status, m.startedAt?.minusSeconds(52 * 60), m.finishedAt, m.deviceId), 44.0, 386)) {} }
    }

    @Test fun ticketCarburant() {
        login("conducteur")
        val bon = NexFleetApp.get().repository().fuelOrders().first { it.usable() }
        shot("10c-ticket-carburant") { FuelTicket(bon, true, {}, {}) }
    }

    // ------------------------------------------------------------------ états illustrés (design-system/illustrations)

    @Composable
    private fun withBar(s: Session, tab: Tab, content: @Composable () -> Unit) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            NfNavigationBar(tabsFor(s, false), tab, {})
        }
    }

    private fun failing(kind: cm.camtel.nextfleet.mobile.data.Repository.RepositoryException.Kind, msg: String) =
        cm.camtel.nextfleet.mobile.data.Repository.RepositoryException(kind, msg)

    @Test fun etatHorsLigne() {
        val s = login("conducteur")
        var flow: MissionFlow? = null
        shot("12a-etat-hors-ligne", before = { flow?.apply { missions = null; failure = failing(cm.camtel.nextfleet.mobile.data.Repository.RepositoryException.Kind.NETWORK, "Réseau indisponible"); error = "Réseau indisponible" } }) {
            val f = rememberMissionFlow(s, false); flow = f
            withBar(s, Tab.HOME) { DriverHome(s, f, {}, {}, { _, _ -> }) }
        }
    }

    /** B2 : mission en cours et missions illisibles : la mission et « Ouvrir la conduite » restent, l'erreur passe en bandeau. */
    @Test fun etatHorsLigneEnMission() {
        val s = startMission()
        var flow: MissionFlow? = null
        shot("12i-etat-erreur-pendant-mission", before = { flow?.apply { missions = null; failure = failing(cm.camtel.nextfleet.mobile.data.Repository.RepositoryException.Kind.SERVER, "HTTP 503"); error = "HTTP 503" } }) {
            val f = rememberMissionFlow(s, false); flow = f
            withBar(s, Tab.HOME) { DriverHome(s, f, {}, {}, { _, _ -> }) }
        }
    }

    @Test fun etatServeurInjoignable() {
        val s = login("conducteur")
        var flow: MissionFlow? = null
        shot("12b-etat-serveur-injoignable", before = { flow?.apply { missions = null; failure = failing(cm.camtel.nextfleet.mobile.data.Repository.RepositoryException.Kind.SERVER, "HTTP 503"); error = "HTTP 503" } }) {
            val f = rememberMissionFlow(s, false); flow = f
            withBar(s, Tab.MISSIONS) { MissionsScreen(s, f, {}, {}) }
        }
    }

    @Test fun etatSynchro() {
        val s = startMission()
        shot("12c-etat-synchro-en-attente", before = { FixesForCapture.status(412, 3) }) { home(s, Tab.HOME) }
    }

    @Test fun etatAucuneMission() {
        val s = login("conducteur")
        var flow: MissionFlow? = null
        shot("12d-etat-aucune-mission", before = { flow?.missions = emptyList() }) {
            val f = rememberMissionFlow(s, false); flow = f
            withBar(s, Tab.HOME) { DriverHome(s, f, {}, {}, { _, _ -> }) }
        }
    }

    @Test fun etatAucunMessage() {
        val s = login("conducteur")
        shot("12e-etat-aucun-message") { withBar(s, Tab.MESSAGES) { MessagesScreen(null, {}, seed = emptyList()) } }
    }

    @Test fun etatRechercheVide() {
        val s = login("gestionnaire")
        val list = NexFleetApp.get().repository().conversations()
        shot("12f-etat-recherche-vide") { withBar(s, Tab.MESSAGES) { MessagesScreen(null, {}, seed = list, initialQuery = "CE 7320") } }
    }

    @Test fun etatErreur() {
        val s = login("conducteur")
        var flow: MissionFlow? = null
        shot("12g-etat-erreur", before = { flow?.apply { missions = null; failure = failing(cm.camtel.nextfleet.mobile.data.Repository.RepositoryException.Kind.VALIDATION, "Réponse illisible"); error = "Réponse illisible" } }) {
            val f = rememberMissionFlow(s, false); flow = f
            withBar(s, Tab.MISSIONS) { MissionsScreen(s, f, {}, {}) }
        }
    }

    @Test fun etatAccesRefuse() {
        // l'auditeur n'a pas la messagerie : refus RÉEL du dépôt de démonstration
        val s = login("auditeur")
        shot("12h-etat-acces-refuse") { withBar(s, Tab.HOME) { MessagesScreen(null, {}) } }
    }

    // ------------------------------------------------------------------ fonctions de terrain (vidange, sinistre…)

    @Test fun vehiculeEtVidange() {
        val s = login("conducteur")
        shot("13a-vehicule-vidange") { VehicleSheet(s, "CE 7302 RT", {}) }
    }

    @Test fun declarerVidange() {
        val s = login("maintenance")
        shot("13b-declarer-vidange") { OilChangeSheet(s, "LT 5520 CE", {}, mapOf("km" to "88 412", "litres" to "5", "cost" to "39 000", "garage" to "Garage central")) }
    }

    @Test fun sinistres() {
        val s = login("conducteur")
        shot("13c-sinistres") { IncidentSheet(s, "CE 7302 RT", {}) }
    }

    @Test fun declarerSinistre() {
        val s = login("conducteur")
        shot("13d-declarer-sinistre") {
            IncidentSheet(s, "CE 7302 RT", {}, mapOf("place" to "Carrefour Warda, Yaoundé", "description" to "Rétroviseur gauche arraché par un taxi en stationnement.",
                "third" to "Taxi LT 2231 AB, assurance Activa", "photos" to "retroviseur.jpg,taxi.jpg"), startWithForm = true)
        }
    }

    @Test fun amendes() {
        val s = login("conducteur")
        shot("13e-amendes") { FinesSheet(s) {} }
    }

    @Test fun reservations() {
        val s = login("conducteur")
        shot("13f-reservations") { BookingSheet(s, {}) }
    }

    @Test fun reserver() {
        val s = login("conducteur")
        shot("13g-reserver-vehicule") { BookingSheet(s, {}, initialForm = true) }
    }

    @Test fun demandeIntervention() {
        val s = login("conducteur")
        shot("13h-demande-intervention") { WorkRequestSheet(s, "CE 7302 RT", {}, mapOf("category" to "FREINAGE", "title" to "Bruit au freinage, roue avant gauche")) }
    }

    @Test fun atelierInterventions() {
        val s = login("maintenance")
        shot("13i-atelier-interventions") { WorkOrdersSheet(s) {} }
    }

    @Test fun accueilMaintenance() {
        val s = login("maintenance")
        shot("13j-accueil-maintenance") { home(s, Tab.HOME) }
    }

    @Test fun connexionSessionExpiree() = shot("03c-connexion-session-expiree") {
        LoginScreen(initialLogin = "felix.kamga", notice = "Session expirée, reconnectez-vous.") {}
    }

    /** Icône du lanceur (icône adaptative réelle de l'APK) rendue sur le fond, avec le masque rond d'un lanceur. */
    @Test fun iconeLanceur() = shot("00-icone-lanceur") {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val d = remember { androidx.core.content.ContextCompat.getDrawable(ctx, cm.camtel.nextfleet.mobile.R.mipmap.ic_launcher)!! }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(192.dp).clip(androidx.compose.foundation.shape.CircleShape)) {
                drawIntoCanvas { cv ->
                    d.setBounds(0, 0, size.width.toInt(), size.height.toInt()); d.draw(cv.nativeCanvas)
                }
            }
        }
    }

    @Test fun missionsConducteur() {
        val s = login("conducteur")
        shot("07a-missions-conducteur") { home(s, Tab.MISSIONS) }
    }

    // ------------------------------------------------------------------ gestionnaire

    @Test fun gestionnaire() {
        val s = login("gestionnaire")
        shot("06a-gestionnaire") { home(s, Tab.HOME) }
    }

    @Test
    @Config(qualifiers = "w393dp-h1560dp-xhdpi")
    fun gestionnaireComplet() {
        val s = login("gestionnaire")
        shot("06b-gestionnaire-vue-flotte-page-entiere") { home(s, Tab.HOME) }
    }

    @Test fun missionsGestionnaire() {
        val s = login("gestionnaire")
        shot("07b-missions-gestionnaire") { home(s, Tab.MISSIONS) }
    }

    // ------------------------------------------------------------------ messages, profil, carburant, assistant

    @Test fun messages() {
        val s = login("gestionnaire")
        shot("08a-messages") { home(s, Tab.MESSAGES) }
    }

    @Test fun conversation() {
        val s = login("gestionnaire")
        shot("08b-conversation") { home(s, Tab.MESSAGES, thread = "conv-014") }
    }

    @Test fun profil() {
        val s = login("conducteur")
        shot("09a-profil") { home(s, Tab.PROFILE) }
    }

    @Test fun licences() {
        login("conducteur")
        shot("09b-dialogue-licences") { LicencesDialog {} }
    }

    @Test fun bonCarburant() {
        login("conducteur")
        shot("10a-carburant-bon") {
            FuelScreen(FuelMode.ORDER, "CE 7302 RT", mapOf("liters" to "40", "amount" to "33600", "reason" to "Mission Obala")) {}
        }
    }

    @Test fun pleinCarburant() {
        login("conducteur")
        shot("10b-carburant-plein") {
            FuelScreen(FuelMode.FILL, "CE 7302 RT", mapOf("liters" to "38", "price" to "840", "km" to "61248", "receipt" to "R-20261222-07")) {}
        }
    }

    @Test fun assistant() {
        val s = login("gestionnaire")
        shot("11a-assistant") { home(s, Tab.ASSISTANT) }
    }

    @Test fun assistantReponse() {
        login("gestionnaire")
        val json = JSONObject(NexFleetApp.get().repository().askAssistantJson("Quelles missions sont en cours ?"))
        shot("11b-assistant-reponse") { AssistantScreen(listOf(Exchange("Quelles missions sont en cours ?", json, null))) }
    }
}
