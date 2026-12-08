package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Repository
import cm.camtel.nextfleet.mobile.data.ServerConfig
import cm.camtel.nextfleet.mobile.data.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connexion : bandeau de marque animé, emblème, champs groupés dans une carte, bouton en dégradé. Message d'échec
 * générique et secousse en cas de refus. Le mode démonstration (formation, données fictives) apparaît après sept
 * touches sur l'emblème, comme dans l'ancienne application.
 */
@Composable
fun LoginScreen(onLogged: (Session) -> Unit) {
    val ctx = LocalContext.current
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(ServerConfig.url(ctx)) }
    var demo by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    var editServer by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var forgot by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun attempt() {
        val url = server.trim().trimEnd('/')
        if (login.isBlank() || password.isEmpty()) { error = "Renseignez l'identifiant et le mot de passe."; return }
        if (!demo && !ServerConfig.valid(url)) { error = "Indiquez l'adresse HTTPS du serveur NexFleet."; editServer = true; return }
        if (!demo) ServerConfig.save(ctx, url)
        busy = true; error = null
        val l = login.trim(); val p = password.toCharArray()
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { NexFleetApp.get().repository(demo, url).login(l, p) }
            }
            busy = false; password = ""
            r.onSuccess { s -> NexFleetApp.get().setSession(s); onLogged(s) }
                .onFailure { e ->
                    val network = e is Repository.RepositoryException && e.kind == Repository.RepositoryException.Kind.NETWORK
                    error = if (network) e.readable() else "Identifiant ou mot de passe incorrect."
                    for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(55))
                }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).imePadding()) {
        Box(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
            BrandBackdrop(Modifier.matchParentSize(), seed = 5, count = 7)
            Column(Modifier.statusBarsPadding().padding(26.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.pressable({ if (++taps >= 7) demo = true })) { AppGlyph(68.dp) }
                    Spacer(Modifier.weight(1f))
                    CamtelLogo(64.dp)
                }
                Spacer(Modifier.height(26.dp))
                Text("Bienvenue", color = Color.White, style = MaterialTheme.typography.displayLarge)
                Spacer(Modifier.height(6.dp))
                Text("Missions, carburant, messages et suivi du parc CAMTEL.", color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Column(Modifier.padding(horizontal = 22.dp).shakeX(shake.value).navigationBarsPadding()) {
            Spacer(Modifier.height(22.dp))
            if (demo) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp)) {
                    listOf(false to "Serveur", true to "Démonstration").forEach { (d, label) ->
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (demo == d) MaterialTheme.colorScheme.surface else Color.Transparent)
                            .pressable({ demo = d }).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            NfCard(Modifier.fillMaxWidth()) {
                Column {
                    Field(login, { login = it }, "Identifiant", KeyboardType.Text, ImeAction.Next)
                    Box(Modifier.fillMaxWidth().padding(start = 18.dp).height(1.dp).background(Nf.Separator))
                    Field(password, { password = it }, "Mot de passe", KeyboardType.Password, ImeAction.Done, secret = true, onDone = { attempt() })
                }
            }
            AnimatedVisibility(error != null) {
                Text(error ?: "", color = Nf.RedText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp, start = 6.dp))
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(if (busy) "Connexion…" else "Se connecter", Modifier.fillMaxWidth(), busy = busy) { attempt() }
            Spacer(Modifier.height(10.dp))
            Text("Mot de passe oublié ?", color = Nf.Blue, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.pressable({ forgot = true }).padding(10.dp))
            if (!demo) {
                val host = android.net.Uri.parse(server).host ?: "non configuré"
                if (editServer) {
                    NfCard(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Field(server, { server = it }, "https://serveur-nexfleet", KeyboardType.Uri, ImeAction.Done, onDone = { editServer = false })
                    }
                } else {
                    Text("Serveur : $host · Modifier", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.pressable({ editServer = true }).padding(10.dp))
                }
            } else {
                Text("Mode démonstration : données fictives, rien n'est envoyé. Comptes : conducteur, gestionnaire, maintenance, controleur — mot de passe « demo ».",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
            Text("Compte remis par l'administrateur NexFleet de votre direction.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            Spacer(Modifier.height(30.dp))
        }
    }
    if (forgot) {
        AlertDialog(onDismissRequest = { forgot = false }, confirmButton = { TextButton({ forgot = false }) { Text("OK") } },
            title = { Text("Mot de passe oublié") },
            text = { Text("Contactez l'administrateur NexFleet de votre direction : il vous remet un mot de passe provisoire, que vous remplacez à la première connexion.") })
    }
}

private fun Modifier.shakeX(x: Float): Modifier = this.graphicsLayer { translationX = x }

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, type: KeyboardType, ime: ImeAction, secret: Boolean = false, onDone: () -> Unit = {}) {
    TextField(
        value = value, onValueChange = onChange, singleLine = true, placeholder = { Text(label) },
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().border(0.dp, Color.Transparent),
    )
}
