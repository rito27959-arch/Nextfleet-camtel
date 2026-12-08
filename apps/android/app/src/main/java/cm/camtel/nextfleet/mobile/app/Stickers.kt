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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Autocollants animés NexFleet (création originale) : pensés pour le terrain — en route, arrivé, plein fait, panne…
 * Un autocollant est un message ordinaire de la forme « :nf:sticker:CODE » : aucun changement côté serveur, et le
 * bureau l'affiche aussi. Chaque autocollant a son mouvement (rebond, balancement, battement, rotation).
 */
enum class Sticker(val code: String, val emoji: String, val label: String, val c1: Color, val c2: Color, val motion: Int) {
    EN_ROUTE("en-route", "🚙", "En route", Color(0xFF5CC8FF), Color(0xFF0057B8), 0),
    ARRIVE("arrive", "✅", "Arrivé", Color(0xFF6CF0A8), Color(0xFF12A15A), 1),
    PLEIN("plein", "⛽", "Plein fait", Color(0xFFFFC46B), Color(0xFFE8692A), 2),
    PANNE("panne", "🛠️", "Panne", Color(0xFFFF8A80), Color(0xFFD32F2F), 3),
    RECU("recu", "👍", "Bien reçu", Color(0xFF8FD3FF), Color(0xFF1A6FD6), 1),
    POSITION("position", "📍", "Je suis ici", Color(0xFFFF9EB5), Color(0xFFD6336C), 4),
    RETARD("retard", "⏱️", "En retard", Color(0xFFFFE082), Color(0xFFF59E0B), 5),
    MERCI("merci", "🙏", "Merci", Color(0xFFC4B5FD), Color(0xFF6D28D9), 2);

    val body: String get() = PREFIX + code

    companion object {
        const val PREFIX = ":nf:sticker:"
        fun of(body: String?): Sticker? = if (body == null || !body.startsWith(PREFIX)) null else entries.firstOrNull { it.code == body.removePrefix(PREFIX).trim() }
    }
}

@Composable
fun StickerView(s: Sticker, size: Dp = 132.dp, animate: Boolean = true, showLabel: Boolean = true) {
    val loop = rememberInfiniteTransition(label = "sticker")
    val tRaw by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val t = if (animate && motionEnabled()) tRaw else 0.25f
    val w = (sin(t * 2 * PI)).toFloat()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size)) {
                val r = this.size.minDimension / 2 * 0.86f
                // halo qui respire + disque en dégradé + reflet
                drawCircle(s.c1.copy(alpha = 0.28f + 0.12f * abs(w)), r * (1.08f + 0.05f * w), center)
                drawCircle(Brush.linearGradient(listOf(s.c1, s.c2), Offset(0f, 0f), Offset(this.size.width, this.size.height)), r, center)
                drawCircle(Color.White.copy(alpha = 0.22f), r * 0.55f, Offset(center.x - r * 0.28f, center.y - r * 0.32f))
                if (s.motion == 4) for (k in 0..1) {
                    val p = (t + k * 0.5f) % 1f
                    drawCircle(Color.White.copy(alpha = 0.6f * (1 - p)), r * (0.4f + 0.7f * p), center, style = androidx.compose.ui.graphics.drawscope.Stroke(3f * density))
                }
            }
            Text(s.emoji, fontSize = (size.value * 0.42f).sp, modifier = Modifier.graphicsLayer {
                when (s.motion) {
                    0 -> { translationX = w * size.toPx() * 0.06f; rotationZ = w * 4f }             // roule
                    1 -> { val k = 1f + 0.12f * abs(w); scaleX = k; scaleY = k }                    // pop
                    2 -> { translationY = -abs(w) * size.toPx() * 0.07f }                           // rebond
                    3 -> { rotationZ = w * 18f }                                                     // clé qui travaille
                    4 -> { translationY = -abs(w) * size.toPx() * 0.05f }                           // repère
                    5 -> { rotationZ = t * 360f }                                                    // chrono
                }
            })
        }
        if (showLabel) Text(s.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
