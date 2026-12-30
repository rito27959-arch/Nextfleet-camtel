package cm.camtel.nextfleet.mobile.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens

/*
 * Illustrations maison de la prise en main : aplats de jetons, trait encre, trajectoire pointillée (point plein →
 * anneau), aucun personnage, aucun logo tiers, aucune image (tout est dessiné, net à toute densité).
 * Chaque page reçoit [e] (0 → 1, en ressort) : sa petite mise en scène à l'arrivée sur la page.
 * Elles sont décoratives : le sens est porté par le titre et le texte de la page (TalkBack les ignore).
 */

// ------------------------------------------------------------------ pick-up (même silhouette que les illustrations d'états)

/** Pick-up de profil, roues au sol en bas de [r]. */
fun DrawScope.pickup(r: Rect, body: Color, window: Color, wheel: Color, hub: Color) {
    val w = r.width; val h = r.height
    fun x(f: Float) = r.left + w * f
    fun y(f: Float) = r.top + h * f
    // benne + châssis
    drawRoundRect(body, Offset(x(0f), y(0.42f)), Size(w * 0.62f, h * 0.34f), CornerRadius(h * 0.08f))
    // cabine au pare-brise incliné
    val cab = Path().apply {
        moveTo(x(0.50f), y(0.76f)); lineTo(x(0.50f), y(0.16f))
        quadraticTo(x(0.50f), y(0.06f), x(0.60f), y(0.06f))
        lineTo(x(0.74f), y(0.06f)); quadraticTo(x(0.80f), y(0.06f), x(0.83f), y(0.14f))
        lineTo(x(0.90f), y(0.38f)); lineTo(x(0.97f), y(0.42f))
        quadraticTo(x(1f), y(0.44f), x(1f), y(0.50f)); lineTo(x(1f), y(0.68f))
        quadraticTo(x(1f), y(0.76f), x(0.94f), y(0.76f)); close()
    }
    drawPath(cab, body)
    val win = Path().apply {
        moveTo(x(0.58f), y(0.38f)); lineTo(x(0.58f), y(0.18f)); quadraticTo(x(0.58f), y(0.14f), x(0.62f), y(0.14f))
        lineTo(x(0.74f), y(0.14f)); lineTo(x(0.81f), y(0.38f)); close()
    }
    drawPath(win, window)
    // ligne de caisse
    drawLine(window, Offset(x(0.06f), y(0.52f)), Offset(x(0.40f), y(0.52f)), h * 0.05f, StrokeCap.Round)
    for (cx in listOf(0.20f, 0.80f)) {
        drawCircle(wheel, h * 0.20f, Offset(x(cx), y(0.78f)))
        drawCircle(hub, h * 0.075f, Offset(x(cx), y(0.78f)))
    }
}

/** Cadenas (conversation fermée aux seuls participants). */
fun DrawScope.padlock(r: Rect, body: Color, shackle: Color, ink: Color) {
    val w = r.width; val h = r.height
    drawArc(shackle, 180f, 180f, false, Offset(r.left + w * 0.2f, r.top), Size(w * 0.6f, h * 0.7f), style = Stroke(w * 0.13f))
    drawLine(shackle, Offset(r.left + w * 0.2f, r.top + h * 0.35f), Offset(r.left + w * 0.2f, r.top + h * 0.5f), w * 0.13f)
    drawLine(shackle, Offset(r.left + w * 0.8f, r.top + h * 0.35f), Offset(r.left + w * 0.8f, r.top + h * 0.5f), w * 0.13f)
    drawRoundRect(body, Offset(r.left, r.top + h * 0.42f), Size(w, h * 0.58f), CornerRadius(w * 0.2f))
    drawRoundRect(ink, Offset(r.left, r.top + h * 0.42f), Size(w, h * 0.58f), CornerRadius(w * 0.2f), style = Stroke(w * 0.06f))
    drawCircle(ink, w * 0.1f, Offset(r.center.x, r.top + h * 0.66f))
    drawLine(ink, Offset(r.center.x, r.top + h * 0.66f), Offset(r.center.x, r.top + h * 0.84f), w * 0.09f, StrokeCap.Round)
}

/** Pompe à carburant. */
fun DrawScope.pump(r: Rect, body: Color, screen: Color, ink: Color) {
    val w = r.width; val h = r.height
    drawRoundRect(body, Offset(r.left, r.top), Size(w * 0.66f, h), CornerRadius(w * 0.14f, w * 0.14f))
    drawRoundRect(screen, Offset(r.left + w * 0.12f, r.top + h * 0.12f), Size(w * 0.42f, h * 0.24f), CornerRadius(w * 0.06f))
    val hose = Path().apply {
        moveTo(r.left + w * 0.66f, r.top + h * 0.30f)
        cubicTo(r.left + w * 1.02f, r.top + h * 0.30f, r.left + w * 0.98f, r.top + h * 0.78f, r.left + w * 0.86f, r.top + h * 0.82f)
    }
    drawPath(hose, ink, style = Stroke(w * 0.09f, cap = StrokeCap.Round))
    drawRoundRect(ink, Offset(r.left + w * 0.78f, r.top + h * 0.14f), Size(w * 0.18f, h * 0.18f), CornerRadius(w * 0.05f))
    drawRect(ink, Offset(r.left - w * 0.08f, r.top + h * 0.97f), Size(w * 0.82f, h * 0.05f))
}

// ------------------------------------------------------------------ page 1 : la mission (aplat indigo)

private val P1Route = IntroRoute(listOf(Offset(0.47f, 0.80f), Offset(0.62f, 0.80f), Offset(0.70f, 0.70f), Offset(0.90f, 0.66f))).sample(9)

@Composable
fun BoxScope.IntroArtMission(e: () -> Float, odo: () -> Float) {
    val c = Nf.colors
    val on = c.expressiveOnIndigo
    Column(Modifier.padding(Space.s6)) {
        Text("MIS-2026-015 · CE 7302 RT", style = Nf.type.label, color = on)
        Text("Obala", style = Nf.type.display, color = on)
        Spacer(Modifier.height(Space.s2))
        Row(
            Modifier.clip(PillShape).background(c.surface).padding(start = Space.s4, end = Space.s4, top = Space.s1, bottom = Space.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IntroOdometer(odo, 5, Nf.type.titleLarge.copy(fontFeatureSettings = "tnum"), c.textPrimary, spoken = "61 204 kilomètres")
            Text(" km", style = Nf.type.label, color = c.textSecondary)
        }
    }
    // contrôle avant départ : trois points cochés tour à tour
    Column(Modifier.align(Alignment.TopEnd).padding(top = Space.s6, end = Space.s6), verticalArrangement = Arrangement.spacedBy(Space.s2),
        horizontalAlignment = Alignment.End) {
        listOf("Pneus", "Feux", "Papiers").forEachIndexed { k, label ->
            Row(
                Modifier.graphicsLayer {
                    val p = popCurve((e() * 4f - k * 0.6f - 0.4f))
                    alpha = p.coerceIn(0f, 1f); scaleX = p; scaleY = p
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                }.clip(PillShape).background(c.expressiveOnIndigo).padding(horizontal = Space.s3, vertical = Space.s1),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
            ) {
                StatusShape(Statut.CONFORME, NfTokens.Light.colors.statusSuccessContent)
                Text(label, style = Nf.type.label, color = inkOnWhite())
            }
        }
    }
    // route, pick-up qui entre en ressort et trajectoire jusqu'à l'arrivée
    val inkWheel = inkColor()
    Canvas(Modifier.matchParentSize()) {
        val w = size.width; val h = size.height
        drawLine(on, Offset(w * 0.06f, h * 0.88f), Offset(w * 0.94f, h * 0.88f), 2.dp.toPx(), StrokeCap.Round)
        drawRoute(P1Route, Rect(0f, 0f, w, h), on, ((e() - 0.35f) / 0.65f).coerceIn(0f, 1f), IntroDot.toPx(), startDot = false)
        val dx = (1f - e()) * -w * 0.55f
        pickup(Rect(w * 0.06f + dx, h * 0.66f, w * 0.46f + dx, h * 0.88f), on, c.expressiveIndigo, inkWheel, on)
    }
}

// ------------------------------------------------------------------ page 2 : le GPS (aplat citron, « regarde ici »)

@Composable
fun BoxScope.IntroArtGps(e: () -> Float) {
    val c = Nf.colors
    val ink = c.expressiveOnCitron
    Column(Modifier.padding(Space.s6)) {
        Text("Votre position", style = Nf.type.label, color = ink)
        Text("GPS", style = Nf.type.display, color = ink)
    }
    Column(Modifier.align(Alignment.TopEnd).padding(Space.s6), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        GpsPill("Hors mission", "éteint", Statut.INFO, filled = false)
        GpsPill("En mission", "allumé", Statut.CONFORME, filled = true)
    }
    Canvas(Modifier.matchParentSize()) {
        val w = size.width; val h = size.height
        val y = h * 0.80f
        val dot = IntroDot.toPx()
        val a = w * 0.30f; val b = w * 0.74f
        // avant : pointillé (GPS éteint)
        var x = w * 0.07f
        while (x < a - dot * 3) { drawCircle(ink, dot, Offset(x, y)); x += dot * 4.4f }
        // pendant la mission : trait plein, tracé à l'arrivée sur la page
        val p = ((e() - 0.15f) / 0.75f).coerceIn(0f, 1f)
        drawLine(ink, Offset(a, y), Offset(a + (b - a) * p, y), dot * 2.2f, StrokeCap.Round)
        // après : pointillé de nouveau
        x = b + dot * 4f
        while (x < w * 0.94f) { drawCircle(ink, dot, Offset(x, y)); x += dot * 4.4f }
        // jalons « Démarrer » / « Clôturer »
        for (m in listOf(a, b)) {
            drawLine(ink, Offset(m, y - h * 0.11f), Offset(m, y + h * 0.02f), dot * 0.9f, StrokeCap.Round)
            drawCircle(ink, dot * 2.2f, Offset(m, y - h * 0.11f))
        }
        val tx = a + (b - a) * p
        pickup(Rect(tx - w * 0.15f, y - h * 0.135f, tx + w * 0.005f, y + h * 0.012f), c.expressiveIndigo, c.expressiveCitron, ink, c.expressiveCitron)
    }
    // légendes sous la ligne, à l'abri du grand coin (en bas à droite sur cette page)
    Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = Space.s6, end = Space.s12, bottom = Space.s3)) {
        Text("avant", style = Nf.type.caption, color = ink, modifier = Modifier.weight(0.22f))
        Text("Démarrer → Clôturer", style = Nf.type.label, color = ink, modifier = Modifier.weight(0.6f))
        Text("après", style = Nf.type.caption, color = ink)
    }
}

@Composable
private fun GpsPill(left: String, right: String, s: Statut, filled: Boolean) {
    val c = Nf.colors
    // pilule pleine : aplat indigo + blanc ; pilule vide : simple liseré encre sur le citron (jamais de texte citron)
    val fg = if (filled) c.expressiveOnIndigo else c.expressiveOnCitron
    Row(
        Modifier.clip(PillShape)
            .then(if (filled) Modifier.background(c.expressiveIndigo)
                  else Modifier.border(NfTokens.Size.Border.hairline * 1.5f, c.expressiveOnCitron, PillShape))
            .padding(horizontal = Space.s3, vertical = Space.s1),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        StatusShape(s, fg)
        Text("$left · $right", style = Nf.type.label, color = fg)
    }
}

// ------------------------------------------------------------------ page 3 : bon carburant (aplat rose)

@Composable
fun BoxScope.IntroArtFuel(e: () -> Float, litres: () -> Float) {
    val c = Nf.colors
    val ink = c.expressiveOnRose
    Canvas(Modifier.matchParentSize()) {
        val w = size.width; val h = size.height
        pump(Rect(w * 0.70f, h * 0.38f, w * 0.90f, h * 0.84f), c.expressiveIndigo, c.expressiveOnIndigo, ink)
    }
    // le bon : billet blanc à encoches, qui se pose en ressort
    Box(
        Modifier.align(Alignment.CenterStart).padding(start = Space.s6).width(Target.driving * 2.7f)
            .graphicsLayer {
                val v = e()
                rotationZ = -5f + (1f - v) * -10f
                translationY = (1f - v) * 60.dp.toPx()
                alpha = (v * 3f).coerceIn(0f, 1f)
            },
    ) {
        Column(
            Modifier.clip(RoundedCornerShape(Radius.lg)).background(c.surface).padding(Space.s5),
        ) {
            Text("Bon carburant", style = Nf.type.label, color = c.textSecondary)
            Row(verticalAlignment = Alignment.Bottom) {
                IntroOdometer(litres, 2, Nf.type.hero, c.textPrimary, spoken = "40 litres")
                Text(" L", style = Nf.type.titleLarge, color = c.textPrimary, modifier = Modifier.padding(bottom = Space.s5))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                Box(Modifier.clip(RoundedCornerShape(Radius.sm)).background(c.inverseSurface).padding(horizontal = Space.s2, vertical = 2.dp)) {
                    Text("CE 7302 RT", style = Nf.type.plate.copy(fontSize = Nf.type.label.fontSize), color = c.inverseText)
                }
            }
        }
        // tampon de validation, posé en ressort après le billet
        StatusChip(Statut.CONFORME, "Validé", Modifier.align(Alignment.TopEnd)
            .graphicsLayer {
                val p = popCurve(e() * 2.2f - 1.1f)
                translationX = 18.dp.toPx(); translationY = -14.dp.toPx()
                rotationZ = 9f; alpha = p.coerceIn(0f, 1f); scaleX = 0.6f + 0.4f * p; scaleY = 0.6f + 0.4f * p
            })
        // encoches de billet
        Canvas(Modifier.matchParentSize()) {
            val y = size.height * 0.62f
            drawCircle(c.expressiveRose, 8.dp.toPx(), Offset(0f, y))
            drawCircle(c.expressiveRose, 8.dp.toPx(), Offset(size.width, y))
        }
    }
}

// ------------------------------------------------------------------ page 4 : messages par mission (aplat encre inverse)

@Composable
fun BoxScope.IntroArtMessages(e: () -> Float) {
    val c = Nf.colors
    Row(Modifier.padding(Space.s6), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("MIS-2026-015", style = Nf.type.label, color = c.inverseText)
            Text("3 participants", style = Nf.type.caption, color = c.inverseText)
        }
        Canvas(Modifier.size(Target.standard * 0.9f)) {
            padlock(Rect(Offset.Zero, size), c.expressiveRose, c.inverseText, c.expressiveOnRose)
        }
    }
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = Space.s5, end = Space.s5, bottom = Space.s5),
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        Bubble(0, e, "Mission autorisée, vous pouvez partir.", c.background, c.textPrimary, start = true, who = "Gestionnaire")
        Bubble(1, e, "Départ confirmé, compteur 61\u202F204\u00A0km.", c.expressiveIndigo, c.expressiveOnIndigo, start = false, who = null)
        Bubble(2, e, "Le véhicule est attendu à 14\u00A0h.", c.background, c.textPrimary, start = true, who = "Atelier")
    }
}

@Composable
private fun Bubble(k: Int, e: () -> Float, text: String, bg: Color, fg: Color, start: Boolean, who: String?) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd) {
        Column(
            Modifier.widthIn(max = Target.driving * 3.1f).graphicsLayer {
                val p = popCurve(e() * 3.2f - k * 0.7f)
                alpha = p.coerceIn(0f, 1f); scaleX = p; scaleY = p
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (start) 0f else 1f, 1f)
            }.clip(
                RoundedCornerShape(
                    topStart = Radius.lg, topEnd = Radius.lg,
                    bottomStart = if (start) Radius.sm * 0.5f else Radius.lg, bottomEnd = if (start) Radius.lg else Radius.sm * 0.5f,
                ),
            ).background(bg).padding(horizontal = Space.s4, vertical = Space.s2),
        ) {
            if (who != null) Text(who, style = Nf.type.caption, color = fg)
            Text(text, style = Nf.type.body, color = fg)
        }
    }
}

/** Encre (jeton on-mandarine/on-citron/on-rose = encre) : pour les traits sur aplats clairs, dans les deux thèmes. */
@Composable
private fun inkColor(): Color = Nf.colors.expressiveOnCitron

/** Texte sur pilule blanche (expressive.on-indigo = blanc) : l'encre, quel que soit le thème. */
@Composable
private fun inkOnWhite(): Color = Nf.colors.expressiveOnCitron
