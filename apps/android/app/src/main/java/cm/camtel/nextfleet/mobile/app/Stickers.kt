package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Aplat de fond d'un autocollant (jetons expressifs et conteneurs de statut). */
enum class Aplat { INDIGO, MANDARINE, ROSE, SUCCES, ALERTE, INFO }

@Composable
private fun Aplat.color(): Color = when (this) {
    Aplat.INDIGO -> Nf.colors.expressiveIndigo
    Aplat.MANDARINE -> Nf.colors.expressiveMandarine
    Aplat.ROSE -> Nf.colors.expressiveRose
    Aplat.SUCCES -> Nf.colors.statusSuccessContainer
    Aplat.ALERTE -> Nf.colors.statusDangerContainer
    Aplat.INFO -> Nf.colors.statusInfoContainer
}

/**
 * Autocollants animés NexFleet (création originale) : pensés pour le terrain — en route, arrivé, plein fait, panne…
 * Un autocollant est un message ordinaire de la forme « :nf:sticker:CODE » : aucun changement côté serveur, et le
 * bureau l'affiche aussi. Chaque autocollant a son mouvement (rebond, balancement, battement, rotation), coupé si les
 * animations sont réduites.
 */
enum class Sticker(val code: String, val emoji: String, val label: String, val aplat: Aplat, val motion: Int) {
    EN_ROUTE("en-route", "🚙", "En route", Aplat.INDIGO, 0),
    ARRIVE("arrive", "✅", "Arrivé", Aplat.SUCCES, 1),
    PLEIN("plein", "⛽", "Plein fait", Aplat.ROSE, 2),
    PANNE("panne", "🛠️", "Panne", Aplat.ALERTE, 3),
    RECU("recu", "👍", "Bien reçu", Aplat.INFO, 1),
    POSITION("position", "📍", "Je suis ici", Aplat.ROSE, 4),
    RETARD("retard", "⏱️", "En retard", Aplat.INFO, 5),
    MERCI("merci", "🙏", "Merci", Aplat.ROSE, 2);

    val body: String get() = PREFIX + code

    companion object {
        const val PREFIX = ":nf:sticker:"
        fun of(body: String?): Sticker? = if (body == null || !body.startsWith(PREFIX)) null else entries.firstOrNull { it.code == body.removePrefix(PREFIX).trim() }
    }
}

@Composable
fun StickerView(s: Sticker, size: Dp, animate: Boolean = true, showLabel: Boolean = true) {
    val loop = rememberInfiniteTransition(label = "sticker")
    val tRaw by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(NfTokens.Motion.Duration.extraLong * 2, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val t = if (animate && motionOn()) tRaw else 0.25f
    val w = sin(t * 2 * PI).toFloat()
    val bg = s.aplat.color()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size)) {
                val r = this.size.minDimension / 2 * 0.86f
                drawCircle(bg, r * (1f + 0.04f * w), center)
            }
            Text(s.emoji, style = Nf.type.display.copy(fontSize = Nf.type.display.fontSize * (size.value / NfTokens.Size.Target.driving.value / 1.6f),
                lineHeight = Nf.type.display.lineHeight * (size.value / NfTokens.Size.Target.driving.value / 1.6f)),
                modifier = Modifier.graphicsLayer {
                    when (s.motion) {
                        0 -> { translationX = w * size.toPx() * 0.06f; rotationZ = w * 4f }
                        1 -> { val k = 1f + 0.12f * abs(w); scaleX = k; scaleY = k }
                        2 -> { translationY = -abs(w) * size.toPx() * 0.07f }
                        3 -> { rotationZ = w * 18f }
                        4 -> { translationY = -abs(w) * size.toPx() * 0.05f }
                        5 -> { rotationZ = t * 360f }
                    }
                })
        }
        if (showLabel) Text(s.label, style = Nf.type.label, color = Nf.colors.textSecondary)
    }
}
