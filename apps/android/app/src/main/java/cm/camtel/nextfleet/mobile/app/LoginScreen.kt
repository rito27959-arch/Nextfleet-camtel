package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Repository
import cm.camtel.nextfleet.mobile.data.ServerConfig
import cm.camtel.nextfleet.mobile.data.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connexion : titre éditorial géant, champs à étiquette toujours visible, pilule « Se connecter ». Message d'échec
 * générique et secousse en cas de refus (sauf animations réduites). Le mode démonstration (formation, données
 * fictives) apparaît après sept touches sur la pastille NexFleet, comme dans l'ancienne application.
 */
@Composable
fun LoginScreen(initialDemo: Boolean = false, initialLogin: String = "", notice: String? = null, onLogged: (Session) -> Unit) {
    val ctx = LocalContext.current
    val c = Nf.colors
    var login by remember { mutableStateOf(initialLogin) }
    var password by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(ServerConfig.url(ctx)) }
    var demo by remember { mutableStateOf(initialDemo) }
    var unlocked by remember { mutableStateOf(initialDemo) }
    var taps by remember { mutableIntStateOf(0) }
    var editServer by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var forgot by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val motion = motionOn()

    fun attempt() {
        val url = server.trim().trimEnd('/')
        if (login.isBlank() || password.isEmpty()) { error = "Renseignez l'identifiant et le mot de passe."; return }
        if (!demo && !ServerConfig.valid(url)) { error = "Indiquez l'adresse HTTPS du serveur NexFleet."; editServer = true; return }
        if (!demo) ServerConfig.save(ctx, url)
        busy = true; error = null
        val l = login.trim(); val p = password.toCharArray()
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { NexFleetApp.get().repository(demo, url).login(l, p) } }
            busy = false; password = ""
            r.onSuccess { s -> NexFleetApp.get().setSession(s); onLogged(s) }
                .onFailure { e ->
                    val network = e is Repository.RepositoryException && e.kind == Repository.RepositoryException.Kind.NETWORK
                    error = if (network) e.readable() else "Identifiant ou mot de passe incorrect."
                    if (motion) for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(SHAKE_STEP_MS))
                }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)) {
        val w = maxWidth
        // aplats d'ambiance : disque rose et pilule indigo (aucune surface citron sur cet écran)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = Space.s6)) {
            Spacer(Modifier.height(Space.s5))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.pressable({ if (++taps >= 7) { unlocked = true; demo = true } }, label = "NexFleet")) { AppGlyph(Target.field) }
                Spacer(Modifier.weight(1f))
                CamtelLogo(Target.field)
            }
            Spacer(Modifier.height(Space.s10))
            Text("Bonjour.", style = Nf.type.display, color = c.textPrimary)
            Text("Missions, carburant, messages et suivi du parc CAMTEL.", style = Nf.type.bodyLarge, color = c.textSecondary)
            if (notice != null) {
                Spacer(Modifier.height(Space.s5))
                // motif du retour à la connexion (session expirée, mot de passe changé) : information, pas une erreur
                Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.lg)).background(c.statusInfoContainer)
                    .padding(Space.s4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    StatusShape(Statut.INFO, c.statusInfoOnContainer)
                    Text(notice, style = Nf.type.label, color = c.statusInfoOnContainer)
                }
            }
            Spacer(Modifier.height(Space.s8))
            Column(Modifier.graphicsLayer { translationX = shake.value }, verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                if (unlocked) {
                    Segmented(listOf(false, true), demo, { if (it) "Démonstration" else "Serveur" }) { demo = it }
                }
                NfField(login, { login = it; error = null }, "Identifiant", placeholder = if (demo) "conducteur" else "prenom.nom",
                    modifier = Modifier.fillMaxWidth())
                NfField(password, { password = it; error = null }, "Mot de passe", type = KeyboardType.Password, ime = ImeAction.Done,
                    secret = true, onDone = { attempt() }, error = error, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(Space.s6))
            PillButton(if (busy) "Connexion…" else "Se connecter", Modifier.fillMaxWidth(), height = Target.field, busy = busy,
                trailingArrow = true) { attempt() }
            Spacer(Modifier.height(Space.s2))
            TextLink("Mot de passe oublié ?") { forgot = true }
            if (!demo) {
                val host = android.net.Uri.parse(server).host ?: "non configuré"
                if (editServer) {
                    NfField(server, { server = it }, "Adresse du serveur", placeholder = "https://serveur-nexfleet", type = KeyboardType.Uri,
                        ime = ImeAction.Done, onDone = { editServer = false }, modifier = Modifier.fillMaxWidth().padding(top = Space.s2))
                } else {
                    // nom d'environnement plutôt que l'hôte technique (l'adresse complète reste visible en modification)
                    val env = when { host == "non configuré" -> host; host.contains("prod") -> "production"; else -> "serveur de votre direction" }
                    TextLink("Serveur : $env · Modifier", color = c.textSecondary) { editServer = true }
                }
            } else {
                Row(Modifier.padding(top = Space.s3).clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.lg))
                    .background(c.statusInfoContainer).padding(Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    StatusShape(Statut.INFO, c.statusInfoOnContainer, Modifier.padding(top = Space.s1).size(IconSize.sm))
                    Text("Mode démonstration : données fictives, rien n'est envoyé. Comptes : conducteur, gestionnaire, maintenance, " +
                        "controleur — mot de passe « demo ».", style = Nf.type.caption, color = c.statusInfoOnContainer)
                }
            }
            Text("Compte remis par l'administrateur NexFleet de votre direction.", style = Nf.type.caption, color = c.textSecondary,
                modifier = Modifier.padding(vertical = Space.s6))
        }
    }
    if (forgot) {
        NfDialog("Mot de passe oublié", onDismiss = { forgot = false }, confirm = "J'ai compris", onConfirm = { forgot = false }, dismiss = null,
            statut = Statut.INFO,
            body = "Contactez l'administrateur NexFleet de votre direction : il vous remet un mot de passe provisoire, que vous remplacez à la première connexion.")
    }
}

/** Secousse de refus : demi-durée « instant » par pas. */
private const val SHAKE_STEP_MS = cm.camtel.nextfleet.designsystem.NfTokens.Motion.Duration.instant / 2
