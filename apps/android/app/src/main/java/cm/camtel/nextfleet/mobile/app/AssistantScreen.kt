package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Exchange(val question: String, val answer: JSONObject?, val error: String?)

private val SUGGESTIONS = listOf(
    "Combien de véhicules sont disponibles ?",
    "Quelles missions sont en cours ?",
    "Consommation de carburant ce mois-ci ?",
)

/**
 * Assistant (lecture seule, mêmes droits et journal que le bureau) avec « Nexi », personnage original NexFleet :
 * une sphère de lumière bleue qui cligne des yeux, réfléchit (orbites) et se réjouit quand une réponse arrive.
 */
@Composable
fun AssistantScreen() {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Exchange>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(items.size) { if (items.isNotEmpty()) list.animateScrollToItem(items.size) }

    fun ask(q: String) {
        if (q.isBlank() || thinking) return
        thinking = true; input = ""
        scope.launch {
            val r = io { it.askAssistantJson(q.trim()) }
            items = items + Exchange(q.trim(), r.getOrNull()?.let { runCatching { JSONObject(it) }.getOrNull() }, r.exceptionOrNull()?.readable())
            thinking = false
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 12.dp)) {
            item {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Nexi(if (thinking) Mood.THINKING else if (items.lastOrNull()?.answer != null) Mood.HAPPY else Mood.IDLE, 150.dp)
                    Text("Assistant", style = MaterialTheme.typography.headlineLarge)
                    Text("Réponses chiffrées avec période et sources. Lecture seule : il ne modifie jamais NexFleet.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            if (items.isEmpty()) {
                items(SUGGESTIONS) { s ->
                    NfCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { ask(s) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Nf.primary), contentAlignment = Alignment.Center) { Text("✦", color = Color.White) }
                            Text(s, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            items(items) { e ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(e.question, color = Color.White, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)).background(Nf.primary).padding(horizontal = 14.dp, vertical = 9.dp))
                    Spacer(Modifier.height(8.dp))
                    NfCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val a = e.answer
                            if (a == null) Text(e.error ?: "Réponse illisible.", color = Nf.RedText)
                            else {
                                if (a.optBoolean("refused")) Pill("Refusé · lecture seule", Nf.RedText)
                                Text(a.optString("text"), style = MaterialTheme.typography.bodyLarge)
                                val figs = a.optJSONArray("figures")
                                if (figs != null) for (i in 0 until figs.length()) {
                                    val f = figs.getJSONObject(i)
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Nf.Blue.copy(alpha = 0.07f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(f.optString("label"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(f.optString("value"), style = MaterialTheme.typography.titleMedium, color = Nf.Blue)
                                    }
                                }
                                val period = a.optString("period", "")
                                if (period.isNotBlank() && period != "null") Text("Période : $period", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val src = a.optJSONArray("sources")
                                if (src != null && src.length() > 0) Text("Sources : " + (0 until src.length()).joinToString(" · ") { src.getJSONObject(it).optString("description") },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 104.dp, top = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NfCard(Modifier.weight(1f)) {
                TextField(input, { input = it }, placeholder = { Text("Posez une question sur le parc…") }, maxLines = 3, modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            }
            Box(Modifier.size(50.dp).clip(CircleShape).background(Nf.primary).pressable({ ask(input) }, input.isNotBlank() && !thinking), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer", tint = Color.White)
            }
        }
    }
}

enum class Mood { IDLE, THINKING, HAPPY }

/** « Nexi » : personnage original (sphère de lumière, yeux, reflets), dessiné et animé en Compose. */
@Composable
fun Nexi(mood: Mood, size: Dp) {
    val loop = rememberInfiniteTransition(label = "nexi")
    val tRaw by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val t = if (motionEnabled()) tRaw else 0.2f
    Canvas(Modifier.size(size)) {
        val c = center
        val r = this.size.minDimension * 0.3f
        val bob = sin(t * 2 * PI).toFloat() * r * 0.06f
        val o = Offset(c.x, c.y + bob)
        // halo et anneaux
        drawCircle(Brush.radialGradient(listOf(Nf.Sky.copy(alpha = 0.45f), Color.Transparent), o, r * 2f), r * 2f, o)
        for (k in 0..1) {
            val p = (t * 2 + k * 0.5f) % 1f
            drawCircle(Nf.SkySoft.copy(alpha = 0.35f * (1 - p)), r * (1.05f + 0.6f * p), o, style = Stroke(2f * density))
        }
        // corps
        drawCircle(Brush.radialGradient(listOf(Color(0xFFBFEFFF), Nf.Sky, Nf.Blue, Nf.Navy), Offset(o.x - r * 0.35f, o.y - r * 0.4f), r * 1.5f), r, o)
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.28f, Offset(o.x - r * 0.4f, o.y - r * 0.45f))
        // yeux : clignent ; « heureux » = arcs ; « réfléchit » = regard en haut
        val blink = ((t * 3) % 1f) in 0.92f..0.97f
        val eyeY = o.y - r * (if (mood == Mood.THINKING) 0.18f else 0.05f)
        for (sgn in listOf(-1f, 1f)) {
            val ex = o.x + sgn * r * 0.33f
            when {
                mood == Mood.HAPPY -> drawArc(Color.White, 200f, 140f, false, Offset(ex - r * 0.13f, eyeY - r * 0.1f), Size(r * 0.26f, r * 0.22f),
                    style = Stroke(4f * density, cap = StrokeCap.Round))
                blink -> drawLine(Color.White, Offset(ex - r * 0.1f, eyeY), Offset(ex + r * 0.1f, eyeY), 4f * density, StrokeCap.Round)
                else -> drawRoundRect(Color.White, Offset(ex - r * 0.07f, eyeY - r * 0.14f), Size(r * 0.14f, r * 0.28f),
                    androidx.compose.ui.geometry.CornerRadius(r * 0.07f))
            }
        }
        // réflexion : trois satellites en orbite
        if (mood == Mood.THINKING) for (k in 0..2) {
            val a = (t * 2 * PI * 2 + k * 2 * PI / 3)
            drawCircle(Color.White, 4f * density, Offset(o.x + cos(a).toFloat() * r * 1.35f, o.y + sin(a).toFloat() * r * 0.5f - r * 0.9f))
        }
        // joie : petites étincelles
        if (mood == Mood.HAPPY) for (k in 0..4) {
            val a = k * 2 * PI / 5 + t * 2
            val d = r * (1.3f + 0.15f * sin(t * 10 + k).toFloat())
            drawCircle(Color(0xFFFFE082), 3f * density, Offset(o.x + cos(a).toFloat() * d, o.y + sin(a).toFloat() * d))
        }
    }
}
