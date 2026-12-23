package cm.camtel.nextfleet.mobile.app

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.lerp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import cm.camtel.nextfleet.mobile.data.Models
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration

/*
 * Moments signature de la direction (à l'arrêt seulement ; état final direct si les animations sont réduites) :
 *  1. « Le GPS s'allume » — la tuile mission se déploie en plein écran et vire au bleu Nuit de la conduite, la
 *     trajectoire pointillée devient pleine point par point (≈ 450 ms, ressort « gentle »), vibration courte ;
 *  3. « Mission bouclée » — bilan : trajectoire pleine, compteurs qui roulent, « GPS éteint à … » ;
 *  4. le ticket carburant — feuille rose plein écran, bords perforés, code lisible à 2 m, luminosité maximale.
 */

/** Départ de mission : du héros indigo à l'écran de conduite. Appelle [onDone] à la fin (≤ 700 ms). */
@Composable
fun DepartureTransition(destination: String, onDone: () -> Unit) {
    val c = Nf.colors
    val motion = motionOn()
    val haptics = LocalHapticFeedback.current
    val p = remember { Animatable(if (motion) 0f else 1f) }
    val line = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (motion) {
            launch { p.animateTo(1f, NfMotion.gentle()) }
            line.animateTo(1f, androidx.compose.animation.core.tween(NfTokens.Motion.Duration.long, easing = NfTokens.Motion.Easing.emphasized))
            delay(NfTokens.Motion.Duration.short.toLong())
        } else delay(NfTokens.Motion.Duration.medium.toLong())
        onDone()
    }
    val k = p.value.coerceIn(0f, 1f)
    val corner = lerp(TileRadius.bottomEnd, Radius.none, k)
    Box(
        Modifier.fillMaxSize().graphicsLayer { val sc = 0.9f + 0.1f * k; scaleX = sc; scaleY = sc }
            .clip(RoundedCornerShape(topStart = lerp(TileRadius.topStart, Radius.none, k), topEnd = lerp(TileRadius.topEnd, Radius.none, k),
                bottomEnd = corner, bottomStart = lerp(TileRadius.bottomStart, Radius.none, k)))
            .background(lerp(c.expressiveIndigo, c.drivingBackground, k)).systemBarsPadding().padding(Space.s5),
    ) {
        Column(Modifier.align(Alignment.Center)) {
            StatusChip(Statut.CONFORME, "GPS · mission", driving = true)
            Spacer(Modifier.height(Space.s4))
            Text(destination, style = Nf.type.hero, color = c.drivingText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Le GPS s'allume. Bonne route.", style = Nf.type.title, color = c.drivingTextSecondary)
            Spacer(Modifier.height(Space.s6))
            Trajectory(c.drivingMapRoute, Modifier.fillMaxWidth().height(Target.driving * 2), solid = line.value)
        }
    }
}

/** « Mission bouclée » : bilan à l'arrêt, valeurs réelles seulement. */
@Composable
fun MissionLoopScreen(loop: MissionLoop, onClose: () -> Unit) {
    val c = Nf.colors
    val m = loop.mission
    val motion = motionOn()
    val dotted = remember { Animatable(if (motion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (motion) { delay(NfTokens.Motion.Duration.extraLong.toLong() + 240); dotted.animateTo(0f, androidx.compose.animation.core.tween(NfTokens.Motion.Duration.medium)) }
    }
    val minutes = if (m.startedAt != null && m.finishedAt != null) Duration.between(m.startedAt, m.finishedAt).toMinutes().coerceAtLeast(0) else null
    Column(Modifier.fillMaxSize().background(c.background).systemBarsPadding().padding(horizontal = Space.s5, vertical = Space.s4)) {
        Text("${m.reference} · ${m.registration}", style = Nf.type.label, color = c.textSecondary)
        Text("Mission bouclée", style = Nf.type.headline, color = c.textPrimary)
        Spacer(Modifier.height(Space.s5))
        MorphTile(c.expressiveIndigo, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Space.s6)) {
                Text("Arrivé à", style = Nf.type.label, color = c.expressiveOnIndigo)
                Text(m.destination ?: m.reference, style = Nf.type.hero, color = c.expressiveOnIndigo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Trajectory(c.expressiveOnIndigo, Modifier.fillMaxWidth().height(Target.driving), solid = dotted.value)
            }
        }
        Spacer(Modifier.height(Space.s3))
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            if (minutes != null) LoopFigure(minutes, "min de mission", Modifier.weight(1f))
            loop.km?.let { LoopFigure(Math.round(it), "km au compteur", Modifier.weight(1f)) }
            LoopFigure(loop.points.toLong(), "positions", Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().clip(PillShape).background(c.surfaceSunken).padding(horizontal = Space.s4, vertical = Space.s3),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            StatusShape(Statut.INFO, c.textPrimary)
            Text("GPS éteint" + (m.finishedAt?.let { " à " + HOUR.format(it) } ?: "") + " · plus aucune position n'est lue.",
                style = Nf.type.body, color = c.textPrimary)
        }
        Spacer(Modifier.height(Space.s4))
        PillButton("Terminé", Modifier.fillMaxWidth(), kind = PillKind.ACTION, height = Target.field, onClick = onClose)
    }
}

@Composable
private fun LoopFigure(value: Long, label: String, modifier: Modifier) {
    val c = Nf.colors
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(Radius.lg)).background(c.surface).padding(Space.s4)) {
        RollingNumber(value, Nf.type.headline, c.textPrimary)
        Text(label, style = Nf.type.caption, color = c.textSecondary)
    }
}

/**
 * Ticket carburant à présenter à la station : feuille rose, bords perforés, numéro du bon en chasse fixe (30 sp),
 * luminosité de l'écran au maximum tant qu'il est affiché.
 */
@Composable
fun FuelTicket(bon: Models.FuelOrder, canFill: Boolean, onFill: () -> Unit, onClose: () -> Unit) {
    val c = Nf.colors
    val activity = androidx.activity.compose.LocalActivity.current
    DisposableEffect(Unit) {
        val w = activity?.window
        val before = w?.attributes?.screenBrightness
        w?.attributes = w?.attributes?.apply { screenBrightness = 1f }
        onDispose { if (w != null && before != null) w.attributes = w.attributes.apply { screenBrightness = before } }
    }
    // fond rose clair : icônes de barre d'état FONCÉES, quel que soit le thème (crème sur rose : 1,51:1)
    SystemBars(lightIcons = false)
    Column(Modifier.fillMaxSize().background(c.expressiveRose).systemBarsPadding().padding(horizontal = Space.s5, vertical = Space.s4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bon carburant", style = Nf.type.titleLarge, color = c.expressiveOnRose, modifier = Modifier.weight(1f))
            RoundButton(androidx.compose.material.icons.Icons.Filled.Close, "Fermer le ticket", bg = c.expressiveOnRose, fg = c.expressiveRose, onClick = onClose)
        }
        Spacer(Modifier.height(Space.s5))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.surface).padding(Space.s6)) {
                Text("À présenter au pompiste", style = Nf.type.label, color = c.textSecondary)
                Spacer(Modifier.height(Space.s3))
                Text(bon.orderNumber, style = Nf.type.plate.copy(fontSize = Nf.type.titleLarge.fontSize, lineHeight = Nf.type.titleLarge.lineHeight),
                    color = c.textPrimary)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(groupFr(Math.round(bon.authorizedLiters - bon.deliveredLiters)), style = Nf.type.hero, color = c.textPrimary)
                    Text(" L", style = Nf.type.titleLarge, color = c.textPrimary, modifier = Modifier.padding(bottom = Space.s5))
                }
                Text("restant sur ${groupFr(Math.round(bon.authorizedLiters))} L autorisés", style = Nf.type.body, color = c.textSecondary)
                Spacer(Modifier.height(Space.s6))
                Perforation(c.expressiveRose)
                Spacer(Modifier.height(Space.s4))
                TicketLine("Véhicule", bon.registration)
                TicketLine("Station", bon.supplierName)
                bon.validUntil?.let { TicketLine("Valable jusqu'au", java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.FRANCE).format(it)) }
                TicketLine("État", bon.statusLabel())
            }
        }
        Spacer(Modifier.height(Space.s4))
        if (canFill) PillButton("Saisir le plein", Modifier.fillMaxWidth(), kind = PillKind.ACTION, height = Target.field, trailingArrow = true, onClick = onFill)
    }
}

@Composable
private fun TicketLine(label: String, value: String) {
    val c = Nf.colors
    Row(Modifier.fillMaxWidth().padding(vertical = Space.s1)) {
        Text(label, style = Nf.type.body, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = Nf.type.label, color = c.textPrimary)
    }
}

/** Ligne de perforation : demi-disques découpés de chaque côté et pointillés. */
@Composable
private fun Perforation(hole: androidx.compose.ui.graphics.Color) {
    val c = Nf.colors
    Canvas(Modifier.fillMaxWidth().height(Space.s6)) {
        val r = Space.s3.toPx()
        val pad = Space.s6.toPx()
        drawCircle(hole, r, Offset(-pad, size.height / 2))
        drawCircle(hole, r, Offset(size.width + pad, size.height / 2))
        var x = 0f
        val dash = Space.s2.toPx()
        while (x < size.width) {
            drawLine(c.separator, Offset(x, size.height / 2), Offset(x + dash, size.height / 2), NfTokens.Size.Border.focus.toPx())
            x += dash * 2
        }
    }
}
