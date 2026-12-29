package cm.camtel.nextfleet.mobile.app

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import cm.camtel.nextfleet.mobile.data.Repository
import cm.camtel.nextfleet.mobile.data.SessionGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Models
import cm.camtel.nextfleet.mobile.tracking.TrackingService
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import cm.camtel.nextfleet.mobile.ui.AppUpdater

/**
 * Activité unique de l'application NexFleet (Jetpack Compose) : lancement animé → présentation (premier lancement)
 * → connexion → accueil à onglets. Le service de localisation n'est démarré que pour une mission en cours.
 *
 * Recette visuelle (CI, APK de DÉBOGAGE uniquement) : extras {@code captureDemoLogin}, {@code captureTab},
 * {@code captureThread}, {@code captureScreen} (splash, onboarding, login) et {@code captureDrive}.
 */
class MainActivity : ComponentActivity() {

    private enum class Stage { SPLASH, ONBOARDING, LOGIN, HOME }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(cm.camtel.nextfleet.mobile.R.style.Theme_NexFleet)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TrackingService.createChannel(this)
        val prefs = getSharedPreferences("nexfleet-ui", MODE_PRIVATE)
        val debug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val auto = if (debug) intent.getStringExtra("captureDemoLogin") else null
        val captureScreen = if (debug) intent.getStringExtra("captureScreen") else null
        if (auto != null && Models.demoLogins().contains(auto)) {
            NexFleetApp.get().logout()
            NexFleetApp.get().setSession(NexFleetApp.get().repository(true, "").login(auto, "demo".toCharArray()))
        }
        val initialTab = Tab.entries.getOrElse(if (debug) intent.getIntExtra("captureTab", 0) else 0) { Tab.HOME }
        val initialThread = if (debug) intent.getStringExtra("captureThread") else null
        val demoDrive = debug && intent.getBooleanExtra("captureDrive", false)
        val autoStart = debug && intent.getBooleanExtra("captureStartMission", false)
        val initialFuel = if (debug) FuelMode.entries.firstOrNull { it.name == intent.getStringExtra("captureFuel") } else null
        val initialSheet = if (debug) Sheet.entries.firstOrNull { it.name == intent.getStringExtra("captureSheet") } else null
        val start = when {
            captureScreen == "onboarding" -> Stage.ONBOARDING
            captureScreen == "login" -> Stage.LOGIN
            auto != null -> Stage.HOME
            else -> Stage.SPLASH
        }

        val themeState = ThemeState.load(this)
        val sessions = NexFleetApp.get().sessions()
        // session restaurée au lancement (NexFleetApp.onCreate) : revalidée en arrière-plan, jamais bloquante
        val restored = auto == null && NexFleetApp.get().session() != null
        val passwordChanged = intent.getBooleanExtra("passwordChanged", false)
        setContent {
            NexFleetTheme(themeState) {
                var stage by rememberSaveable { mutableStateOf(start) }
                var tab by rememberSaveable { mutableStateOf(initialTab) }
                var thread by rememberSaveable { mutableStateOf(initialThread) }
                // motif affiché sur la connexion (expiration, nouveau mot de passe) et identifiant prérempli
                var loginNotice by remember { mutableStateOf(if (passwordChanged) "Mot de passe changé, reconnectez-vous." else if (sessions.consumeExpired()) EXPIRED_NOTICE else null) }
                val lastLogin = remember(loginNotice) { sessions.lastLogin() }
                if (restored) LaunchedEffect(Unit) {
                    val s = NexFleetApp.get().session() ?: return@LaunchedEffect
                    val r = withContext(Dispatchers.IO) {
                        SessionGuard.revalidate({ NexFleetApp.get().repository()?.me() ?: throw Repository.RepositoryException(
                            Repository.RepositoryException.Kind.UNAUTHORIZED, "Session expirée") }, s)
                    }
                    when (r.outcome) {
                        SessionGuard.Outcome.VALID -> NexFleetApp.get().setSession(r.session)
                        SessionGuard.Outcome.EXPIRED -> { NexFleetApp.get().expireSession(); SessionEvents.expired = true }
                        SessionGuard.Outcome.OFFLINE -> Unit   // hors ligne : on garde la session et l'état local
                    }
                }
                val expired = SessionEvents.expired
                LaunchedEffect(expired) {
                    if (expired) {
                        SessionEvents.expired = false
                        sessions.consumeExpired()
                        loginNotice = EXPIRED_NOTICE
                        if (stage == Stage.HOME) stage = Stage.LOGIN
                    }
                }
                fun afterSplash() {
                    stage = when {
                        !prefs.getBoolean("onboarded", false) -> Stage.ONBOARDING
                        NexFleetApp.get().session() != null -> Stage.HOME
                        else -> Stage.LOGIN
                    }
                }
                val motion = motionOn()
                AnimatedContent(stage, transitionSpec = {
                    if (motion) (fadeIn(NfMotion.fade()) + scaleIn(NfMotion.standard(), initialScale = 0.96f)) togetherWith fadeOut(NfMotion.fade())
                    else fadeIn(snap()) togetherWith fadeOut(snap())
                }, label = "stage") { s ->
                    when (s) {
                        Stage.SPLASH -> SplashScreen { if (captureScreen == "splash") Unit else afterSplash() }
                        Stage.ONBOARDING -> Onboarding(onDone = {
                            prefs.edit().putBoolean("onboarded", true).apply()
                            stage = if (NexFleetApp.get().session() != null) Stage.HOME else Stage.LOGIN
                        })
                        Stage.LOGIN -> LoginScreen(initialLogin = lastLogin ?: "", notice = loginNotice, onLogged = { session ->
                            loginNotice = null
                            if (session.mustChangePassword) {
                                startActivity(android.content.Intent(this@MainActivity, cm.camtel.nextfleet.mobile.ui.ChangePasswordActivity::class.java)
                                    .putExtra("forced", true))
                            }
                            stage = Stage.HOME
                        })
                        Stage.HOME -> {
                            val session = NexFleetApp.get().session()
                            if (session == null) LoginScreen(initialLogin = lastLogin ?: "", notice = loginNotice, onLogged = { loginNotice = null; stage = Stage.HOME })
                            else HomeScreen(session, tab, { tab = it }, thread, { thread = it },
                                onLogout = { NexFleetApp.get().logout(); stage = Stage.LOGIN },
                                onReplayOnboarding = { stage = Stage.ONBOARDING }, demoDrive = demoDrive, autoStart = autoStart, initialFuel = initialFuel,
                                initialSheet = initialSheet)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val EXPIRED_NOTICE = "Session expirée, reconnectez-vous."
    }

    override fun onResume() {
        super.onResume()
        TrackingService.drain(this)   // points de la mission précédente encore en tampon
        if (TrackingState.of(this).active() && NexFleetApp.get().session() != null) TrackingService.start(this)
        AppUpdater.check(this)
    }
}
