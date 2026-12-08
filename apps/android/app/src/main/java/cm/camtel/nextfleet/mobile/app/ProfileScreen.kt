package cm.camtel.nextfleet.mobile.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.mobile.data.ServerConfig
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import cm.camtel.nextfleet.mobile.ui.ChangePasswordActivity

/** Profil : identité et rôle, serveur, version, mot de passe, présentation, licences, déconnexion. */
@Composable
fun ProfileScreen(session: Session, onLogout: () -> Unit, onReplayOnboarding: () -> Unit) {
    val ctx = LocalContext.current
    var licences by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
        Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
            BrandBackdrop(Modifier.matchParentSize(), seed = 17, count = 6)
            Column(Modifier.statusBarsPadding().padding(24.dp)) {
                val initials = session.displayName.split(' ').filter { it.isNotBlank() && it[0].isLetter() }.take(2).joinToString("") { it.take(1) }.uppercase()
                Box(Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Nf.SkySoft, Nf.BlueDeep))), contentAlignment = Alignment.Center) {
                    Text(initials, color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(14.dp))
                Text(session.displayName, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text((session.primaryRole()?.label ?: "") + " · CAMTEL", color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Column(Modifier.padding(horizontal = 18.dp)) {
            SectionTitle("Compte")
            NfCard(Modifier.fillMaxWidth()) {
                Column {
                    InfoRow("Identifiant", session.login, Nf.Blue, "@")
                    InfoRow("Serveur", if (session.demo) "Démonstration" else android.net.Uri.parse(ServerConfig.url(ctx)).host, Color(0xFF16A34A), "⌂")
                    if (!session.demo) InfoRow("Changer le mot de passe", null, Color(0xFF5B3FD6), "•") {
                        ctx.startActivity(Intent(ctx, ChangePasswordActivity::class.java))
                    }
                }
            }
            SectionTitle("Localisation")
            NfCard(Modifier.fillMaxWidth()) {
                Column {
                    InfoRow("Collecte GPS", if (TrackingState.of(ctx).active()) "Active (mission)" else "Éteinte", Color(0xFF0B2447), "◎")
                    InfoRow("Émetteur", TrackingState.of(ctx).deviceId(), Color(0xFF8A97AB), "#")
                }
            }
            Text("Les positions ne sont enregistrées qu'entre le démarrage et la clôture d'une mission autorisée (notice $NOTICE).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp))
            SectionTitle("Application")
            NfCard(Modifier.fillMaxWidth()) {
                Column {
                    InfoRow("Version", version, Nf.Blue, "v")
                    InfoRow("Revoir la présentation", null, Color(0xFF2B8CF0), "▶", onReplayOnboarding)
                    InfoRow("Licences", null, Color(0xFF8A97AB), "©") { licences = true }
                }
            }
            Spacer(Modifier.height(18.dp))
            TintedButton("Se déconnecter", Modifier.fillMaxWidth(), color = Nf.RedText) { confirmLogout = true }
        }
    }
    if (licences) {
        AlertDialog(onDismissRequest = { licences = false }, confirmButton = { TextButton({ licences = false }) { Text("Fermer") } },
            title = { Text("Licences") },
            text = {
                Text(
                    "Interface de conduite et compteur inspirés de BikeTrackd — © 2026 Higor Silva, licence MIT " +
                        "(« Permission is hereby granted, free of charge… » ; texte complet dans le dépôt NexFleet, THIRD_PARTY.md).\n\n" +
                        "Cartes : MapLibre Native (BSD-2) ; données © contributeurs OpenStreetMap (ODbL) via OpenMapTiles / OpenFreeMap ; " +
                        "relief : Terrain Tiles (AWS Open Data, Mapzen).\n\nPolices : Inter (SIL OFL 1.1).",
                    style = MaterialTheme.typography.bodySmall,
                )
            })
    }
    if (confirmLogout) {
        AlertDialog(onDismissRequest = { confirmLogout = false },
            confirmButton = { TextButton({ confirmLogout = false; onLogout() }) { Text("Se déconnecter", color = Nf.RedText) } },
            dismissButton = { TextButton({ confirmLogout = false }) { Text("Annuler") } },
            title = { Text("Se déconnecter ?") },
            text = { Text(if (TrackingState.of(ctx).active()) "Une mission est en cours : la localisation continue jusqu'à sa clôture." else "Vous devrez saisir à nouveau votre mot de passe.") })
    }
}
