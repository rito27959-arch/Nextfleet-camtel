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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Exchange(val question: String, val answer: JSONObject?, val error: String?)

private val SUGGESTIONS = listOf(
    "Combien de véhicules sont disponibles ?",
    "Quelles missions sont en cours ?",
    "Consommation de carburant ce mois-ci ?",
)

/**
 * Assistant (lecture seule, mêmes droits et journal que le bureau). Les chiffres de la réponse s'affichent en tuiles
 * bento (46 sp), avec période et sources.
 */
@Composable
fun AssistantScreen(initial: List<Exchange> = emptyList()) {
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(initial) }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(items.size) { if (items.isNotEmpty()) list.scrollToItem(items.size) }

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
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(start = Space.s5, end = Space.s5, bottom = Space.s3)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = Space.s4), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lecture seule", style = Nf.type.label, color = c.textSecondary)
                        Text("Assistant", style = Nf.type.headline, color = c.textPrimary)
                    }
                    Fx(FxIcons.assistant, Target.field)
                }
                Text("Réponses chiffrées, avec période et sources. Il ne modifie jamais NexFleet.", style = Nf.type.body, color = c.textSecondary,
                    modifier = Modifier.padding(top = Space.s2, bottom = Space.s5))
            }
            if (items.isEmpty()) {
                items(SUGGESTIONS) { s ->
                    NfCard(Modifier.fillMaxWidth().padding(vertical = Space.s1), onClick = { ask(s) }) {
                        Row(Modifier.heightIn(min = Target.field).padding(horizontal = Space.s5), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                            Text(s, style = Nf.type.bodyLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
                            Arrow(c.actionAccent, Modifier.size(IconSize.md))
                        }
                    }
                }
            }
            items(items) { e -> ExchangeView(e) }
            if (thinking) item { Text("Recherche dans les données du parc…", style = Nf.type.caption, color = c.textSecondary, modifier = Modifier.padding(Space.s3)) }
        }
        Row(Modifier.padding(start = Space.s5, end = Space.s5, top = Space.s2, bottom = barClearance()).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            Box(Modifier.weight(1f).heightIn(min = Target.standard).clip(PillShape).background(c.surface).padding(horizontal = Space.s5, vertical = Space.s3),
                contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) Text("Votre question sur le parc…", style = Nf.type.bodyLarge, color = c.textTertiary)
                BasicTextField(input, { input = it }, maxLines = 3, textStyle = Nf.type.bodyLarge.copy(color = c.textPrimary), cursorBrush = SolidColor(c.focus),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Question" })
            }
            val can = input.isNotBlank() && !thinking
            RoundButton(Icons.AutoMirrored.Filled.Send, "Envoyer", bg = if (can) c.actionAccent else c.surfaceSunken,
                fg = if (can) c.actionOnAccent else c.textTertiary, enabled = can) { ask(input) }
        }
    }
}

@Composable
private fun ExchangeView(e: Exchange) {
    val c = Nf.colors
    Column(Modifier.fillMaxWidth().padding(vertical = Space.s2)) {
        Text(e.question, color = c.actionOnAccent, style = Nf.type.bodyLarge,
            modifier = Modifier.align(Alignment.End).widthIn(max = Target.driving * 4)
                .clip(RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg, bottomStart = Radius.lg, bottomEnd = Radius.sm))
                .background(c.actionAccent).padding(horizontal = Space.s4, vertical = Space.s3))
        Spacer(Modifier.height(Space.s3))
        NfCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Space.s5), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                val a = e.answer
                if (a == null) StatusChip(Statut.ALERTE, e.error ?: "Réponse illisible.")
                else {
                    if (a.optBoolean("refused")) StatusChip(Statut.ALERTE, "Refusé · lecture seule")
                    Text(a.optString("text"), style = Nf.type.bodyLarge, color = c.textPrimary)
                    val figs = a.optJSONArray("figures")
                    if (figs != null && figs.length() > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                            for (i in 0 until figs.length()) {
                                val f = figs.getJSONObject(i)
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(Radius.md)).background(c.actionAccentContainer).padding(Space.s3)) {
                                    Text(f.optString("value"), style = Nf.type.headline, color = c.actionOnAccentContainer, maxLines = 1)
                                    Text(f.optString("label"), style = Nf.type.caption, color = c.actionOnAccentContainer)
                                }
                            }
                        }
                    }
                    val period = a.optString("period", "")
                    if (period.isNotBlank() && period != "null") Text("Période : $period", style = Nf.type.caption, color = c.textSecondary)
                    val src = a.optJSONArray("sources")
                    if (src != null && src.length() > 0) Text("Sources : " + (0 until src.length()).joinToString(" · ") { src.getJSONObject(it).optString("description") },
                        style = Nf.type.caption, color = c.textSecondary)
                }
            }
        }
    }
}

