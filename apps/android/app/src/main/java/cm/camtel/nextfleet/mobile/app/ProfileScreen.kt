package cm.camtel.nextfleet.mobile.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.mobile.data.ServerConfig
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import cm.camtel.nextfleet.mobile.ui.ChangePasswordActivity

/** Profil : identité et rôle, apparence (Auto / Clair / Sombre), compte, localisation, application, déconnexion. */
@Composable
fun ProfileScreen(session: Session, onLogout: () -> Unit, onReplayOnboarding: () -> Unit) {
    val ctx = LocalContext.current
    val c = Nf.colors
    val theme = LocalThemeState.current
    var licences by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
    val tracking = TrackingState.of(ctx)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.s5).padding(bottom = barClearance())) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = Space.s4)) {
            // pastille d'initiales indigo, coins asymétriques (la mandarine reste réservée à l'action)
            Box(Modifier.size(Target.driving + Space.s8).clip(tileShape(mirror = true, big = Radius.xxl)).background(c.expressiveIndigo),
                contentAlignment = Alignment.Center) {
                Text(initials(session.displayName), style = Nf.type.titleLarge, color = c.expressiveOnIndigo)
            }
        }
        Spacer(Modifier.height(Space.s4))
        Text(session.displayName, style = Nf.type.headline, color = c.textPrimary)
        Text((roleLabel(session)) + " · CAMTEL", style = Nf.type.bodyLarge, color = c.textSecondary)

        SectionTitle("Apparence")
        Segmented(ThemeChoice.entries, theme.choice, { it.label }) { theme.select(it) }
        Text(theme.choice.detail + ". La conduite reste toujours en mode Nuit.", style = Nf.type.caption, color = c.textSecondary,
            modifier = Modifier.padding(top = Space.s2, start = Space.s1))

        SectionTitle("Compte")
        NfCard(Modifier.fillMaxWidth()) {
            InfoRow("Identifiant", session.login, fx = FxIcons.profile)
            Hairline()
            InfoRow(fx = FxIcons.antenna, title = "Serveur", value = if (session.demo) "Démonstration" else android.net.Uri.parse(ServerConfig.url(ctx)).host)
            if (!session.demo) {
                Hairline()
                InfoRow("Changer le mot de passe", null, fx = FxIcons.lock) { ctx.startActivity(Intent(ctx, ChangePasswordActivity::class.java)) }
            }
        }

        SectionTitle("Localisation")
        NfCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = Target.field).padding(horizontal = Space.s5), verticalAlignment = Alignment.CenterVertically) {
                Fx(FxIcons.pin, IconSize.xl)
                Spacer(Modifier.width(Space.s3))
                Text("Collecte GPS", style = Nf.type.bodyLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
                if (tracking.active()) StatusChip(Statut.CONFORME, "Active · ${tracking.reference() ?: "mission"}")
                else StatusChip(Statut.INFO, "Éteinte")
            }
            Hairline()
            InfoRow("Émetteur", tracking.deviceId(), fx = FxIcons.antenna)
        }
        Text("Les positions ne sont enregistrées qu'entre le démarrage et la clôture d'une mission autorisée (notice $NOTICE).",
            style = Nf.type.caption, color = c.textSecondary, modifier = Modifier.padding(top = Space.s2, start = Space.s1))

        SectionTitle("Application")
        NfCard(Modifier.fillMaxWidth()) {
            InfoRow("Version", version, fx = FxIcons.gear)
            Hairline()
            InfoRow("Revoir la présentation", null, fx = FxIcons.sparkles, onClick = onReplayOnboarding)
            Hairline()
            InfoRow("Licences", null, fx = FxIcons.papers) { licences = true }
        }
        Spacer(Modifier.height(Space.s8))
        PillButton("Se déconnecter", Modifier.fillMaxWidth(), kind = PillKind.DANGER, height = Target.field) { confirmLogout = true }
        Spacer(Modifier.height(Space.s4))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            CamtelLogo(Target.standard)
            Text("NexFleet · une solution CAMTEL", style = Nf.type.caption, color = c.textSecondary)
        }
    }
    if (licences) LicencesDialog { licences = false }
    if (confirmLogout) {
        NfDialog("Se déconnecter ?", onDismiss = { confirmLogout = false }, confirm = "Se déconnecter", confirmKind = PillKind.DANGER,
            statut = if (tracking.active()) Statut.ATTENTION else null,
            body = if (tracking.active()) "Une mission est en cours : la localisation continue jusqu'à sa clôture." else "Vous devrez saisir à nouveau votre mot de passe.",
            onConfirm = { confirmLogout = false; onLogout() })
    }
}

@Composable
fun LicencesDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    // textes COMPLETS embarqués dans l'APK (res/raw, copiés depuis le design system et le dépôt Fluent Emoji)
    val full = remember {
        listOf(
            "Inter — SIL Open Font License 1.1" to cm.camtel.nextfleet.mobile.R.raw.licence_ofl_inter,
            "Bricolage Grotesque — SIL Open Font License 1.1" to cm.camtel.nextfleet.mobile.R.raw.licence_ofl_bricolage,
            "Fluent Emoji (icônes 3D) — licence MIT" to cm.camtel.nextfleet.mobile.R.raw.licence_mit_fluent_emoji,
        ).map { (t, id) -> t to runCatching { ctx.resources.openRawResource(id).bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrDefault("") }
    }
    NfDialog("Licences", onDismiss = onDismiss, confirm = "Fermer", onConfirm = onDismiss, dismiss = null) {
        Spacer(Modifier.height(Space.s3))
        Column(Modifier.heightIn(max = Target.driving * 5).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            listOf(
                "Application NexFleet Android : GNU GPL v3 ou ultérieure.",
                "Cartes : MapLibre Native (BSD-2) ; données © contributeurs OpenStreetMap (ODbL) via OpenMapTiles / OpenFreeMap.",
                "Premières versions de l'écran de conduite inspirées de BikeTrackd — © 2026 Higor Silva, licence MIT (THIRD_PARTY.md).",
                "Logo et marque CAMTEL : propriété de CAMTEL.",
            ).forEach { Text(it, style = Nf.type.caption, color = Nf.colors.textSecondary) }
            full.forEach { (title, text) ->
                Text(title, style = Nf.type.label, color = Nf.colors.textPrimary)
                Text(text.trim(), style = Nf.type.caption, color = Nf.colors.textSecondary)
            }
        }
    }
}
