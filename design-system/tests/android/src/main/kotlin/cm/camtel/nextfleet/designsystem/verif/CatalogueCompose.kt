package cm.camtel.nextfleet.designsystem.verif

// Catalogue de vérification : utilise le thème GÉNÉRÉ comme le feraient les écrans (compile = l'API générée est utilisable).
// N'est pas embarqué dans l'application.

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.scale
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfStatusMeta
import cm.camtel.nextfleet.designsystem.NfTheme
import cm.camtel.nextfleet.designsystem.NfTokens
import cm.camtel.nextfleet.designsystem.toPath

@Composable
fun PuceStatut(statut: NfStatusMeta) {
    val c = Nf.colors
    val (contenu, conteneur, texte) = when (statut.key) {
        "success" -> Triple(c.statusSuccessContent, c.statusSuccessContainer, c.statusSuccessOnContainer)
        "warning" -> Triple(c.statusWarningContent, c.statusWarningContainer, c.statusWarningOnContainer)
        "danger" -> Triple(c.statusDangerContent, c.statusDangerContainer, c.statusDangerOnContainer)
        else -> Triple(c.statusInfoContent, c.statusInfoContainer, c.statusInfoOnContainer)
    }
    val forme = statut.toPath()
    Row(
        Modifier.background(conteneur, RoundedCornerShape(NfTokens.Radius.full))
            .heightIn(min = NfTokens.Size.Icon.xl)
            .padding(horizontal = NfTokens.Space.s3, vertical = NfTokens.Space.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NfTokens.Space.s2),
    ) {
        Canvas(Modifier.size(NfTokens.Size.Icon.sm)) {
            scale(size.width / 24f, size.height / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawPath(forme, contenu) }
        }
        Text(statut.label, style = MaterialTheme.typography.labelLarge, color = texte)
    }
}

@Composable
fun CatalogueNexFleet(dark: Boolean) {
    NfTheme(dark = dark) {
        Column(
            Modifier.background(MaterialTheme.colorScheme.background).padding(NfTokens.Space.s6),
            verticalArrangement = Arrangement.spacedBy(NfTokens.Space.s3),
        ) {
            Text("Direction ${NfTokens.DIRECTION}", style = MaterialTheme.typography.titleLarge)
            Button(onClick = {}, modifier = Modifier.heightIn(min = NfTokens.Size.Target.standard)) { Text("Valider") }
            Button(
                onClick = {},
                modifier = Modifier.heightIn(min = NfTokens.Size.Target.driving),
                colors = ButtonDefaults.buttonColors(containerColor = Nf.colors.drivingAction, contentColor = Nf.colors.drivingOnAction),
            ) { Text("Arrivé", style = Nf.type.driving) }
            OutlinedTextField(value = "124 500", onValueChange = {}, label = { Text("Kilométrage") }, textStyle = Nf.type.numeric)
            Row(horizontalArrangement = Arrangement.spacedBy(NfTokens.Space.s2)) { NfTokens.Status.all.forEach { PuceStatut(it) } }
            Card(
                colors = CardDefaults.cardColors(containerColor = Nf.colors.surfaceElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = Nf.values.elevation1.elevation),
            ) {
                Column(Modifier.padding(NfTokens.Space.s4)) {
                    Text("LT 482 CE", style = Nf.type.plate, modifier = Modifier.border(NfTokens.Size.Border.focus, Nf.colors.textPrimary, MaterialTheme.shapes.extraSmall).padding(horizontal = NfTokens.Space.s2))
                    Text("Vidange dans 1 240 km", style = Nf.type.body, color = Nf.colors.textSecondary)
                }
            }
            Text(
                "Verre",
                Modifier.background(Nf.colors.materialGlass.copy(alpha = Nf.values.materialGlassOpacity), MaterialTheme.shapes.large).padding(NfTokens.Space.s4),
            )
        }
    }
}
