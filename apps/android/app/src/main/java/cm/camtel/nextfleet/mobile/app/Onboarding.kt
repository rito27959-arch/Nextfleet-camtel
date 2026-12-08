package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

private data class Page(val title: String, val body: String, val art: DrawScope.(Float) -> Unit)

/**
 * Présentation au premier lancement (4 pages, balayage horizontal) : ce que fait l'application et, surtout, la
 * promesse de confidentialité — la localisation ne s'active qu'entre le démarrage et la clôture d'une mission.
 */
@Composable
fun Onboarding(onDone: () -> Unit) {
    val pages = listOf(
        Page("Vos missions,\nen un geste", "Missions autorisées, départ, arrivée et kilométrage : tout se fait depuis votre téléphone.") { t -> artMissions(t) },
        Page("Le GPS ne s'allume\nqu'en mission", "Votre position n'est enregistrée qu'entre le démarrage et la clôture d'une mission autorisée. Jamais avant, jamais après.") { t -> artPrivacy(t) },
        Page("Toute l'équipe,\nau même endroit", "Échangez avec le gestionnaire et l'atelier dans la conversation de chaque mission.") { t -> artChat(t) },
        Page("Carburant et compteur,\nsans papier", "Demandez un bon, saisissez un plein avec la photo du reçu, relevez le compteur au départ et à l'arrivée.") { t -> artGauge(t) },
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val loop = rememberInfiniteTransition(label = "art")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val time = if (motionEnabled()) t else 0.3f

    Box(Modifier.fillMaxSize()) {
        BrandBackdrop(Modifier.fillMaxSize(), seed = 11, count = 6)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CamtelLogo(40.dp)
                Text("   NexFleet", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (pager.currentPage < pages.lastIndex) {
                    Text("Passer", color = Nf.OnDarkMuted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.pressable(onDone).padding(8.dp))
                }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val offset = ((pager.currentPage - i) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp).graphicsLayer { alpha = 1f - offset * 0.8f; translationX = offset * 40f },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(16.dp))
                    Canvas(Modifier.size(260.dp)) { pages[i].art(this, time) }
                    Spacer(Modifier.height(28.dp))
                    Text(pages[i].title, color = Color.White, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text(pages[i].body, color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val w by animateDpAsState(if (pager.currentPage == i) 26.dp else 8.dp, label = "dot")
                    val c by animateColorAsState(if (pager.currentPage == i) Color.White else Color.White.copy(alpha = 0.3f), label = "dotc")
                    Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(w).clip(RoundedCornerShape(4.dp)).background(c))
                }
            }
            PrimaryButton(if (pager.currentPage == pages.lastIndex) "Commencer" else "Suivant",
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 18.dp)) {
                if (pager.currentPage == pages.lastIndex) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
        }
    }
}

// ------------------------------------------------------------------ illustrations (dessinées, aucune image externe)

private fun DrawScope.glassCard(topLeft: Offset, size: Size, alpha: Float = 1f) {
    drawRoundRect(Color.White.copy(alpha = 0.10f * alpha), topLeft, size, CornerRadius(22.dp.toPx()))
    drawRoundRect(Color.White.copy(alpha = 0.22f * alpha), topLeft, size, CornerRadius(22.dp.toPx()), style = Stroke(1.dp.toPx()))
}

private fun DrawScope.artMissions(t: Float) {
    val w = size.width
    for (k in 0..2) {
        val y = size.height * (0.18f + k * 0.24f) + sin((t * 2 * PI + k).toFloat()) * 4.dp.toPx()
        glassCard(Offset(w * 0.08f + k * 10f, y), Size(w * 0.84f - k * 20f, size.height * 0.2f), 1f - k * 0.25f)
        drawRoundRect(Nf.SkySoft.copy(alpha = 0.9f - k * 0.25f), Offset(w * 0.15f + k * 10f, y + 18.dp.toPx()), Size(w * 0.35f, 9.dp.toPx()), CornerRadius(5.dp.toPx()))
        drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(w * 0.15f + k * 10f, y + 36.dp.toPx()), Size(w * 0.5f, 7.dp.toPx()), CornerRadius(4.dp.toPx()))
        drawCircle(if (k == 0) Nf.Green else Nf.SkySoft, 6.dp.toPx(), Offset(w * 0.78f - k * 10f, y + 24.dp.toPx()))
    }
}

private fun DrawScope.artPrivacy(t: Float) {
    val c = center
    for (k in 0..2) {
        val p = ((t + k / 3f) % 1f)
        drawCircle(Nf.SkySoft.copy(alpha = 0.5f * (1 - p)), size.minDimension * (0.15f + 0.35f * p), c, style = Stroke(2.dp.toPx()))
    }
    val shield = Path().apply {
        val s = size.minDimension * 0.32f
        moveTo(c.x, c.y - s); cubicTo(c.x + s * 0.6f, c.y - s * 0.75f, c.x + s * 0.85f, c.y - s * 0.7f, c.x + s * 0.85f, c.y - s * 0.55f)
        cubicTo(c.x + s * 0.85f, c.y + s * 0.2f, c.x + s * 0.45f, c.y + s * 0.75f, c.x, c.y + s)
        cubicTo(c.x - s * 0.45f, c.y + s * 0.75f, c.x - s * 0.85f, c.y + s * 0.2f, c.x - s * 0.85f, c.y - s * 0.55f)
        cubicTo(c.x - s * 0.85f, c.y - s * 0.7f, c.x - s * 0.6f, c.y - s * 0.75f, c.x, c.y - s); close()
    }
    drawPath(shield, Brush.verticalGradient(listOf(Nf.BlueBright, Nf.BlueDeep)))
    drawPath(shield, Color.White.copy(alpha = 0.35f), style = Stroke(1.5.dp.toPx()))
    val pin = size.minDimension * 0.1f
    drawCircle(Color.White, pin, Offset(c.x, c.y - pin * 0.4f))
    drawCircle(Nf.BlueDeep, pin * 0.42f, Offset(c.x, c.y - pin * 0.4f))
}

private fun DrawScope.artChat(t: Float) {
    val w = size.width
    val bubbles = listOf(Triple(0.08f, 0.16f, false), Triple(0.30f, 0.36f, true), Triple(0.08f, 0.58f, false), Triple(0.36f, 0.76f, true))
    bubbles.forEachIndexed { i, (x, y, mine) ->
        val appear = ((t * 1.6f - i * 0.25f)).coerceIn(0f, 1f)
        if (appear <= 0f) return@forEachIndexed
        val tl = Offset(w * x, size.height * y + (1 - appear) * 20f)
        val sz = Size(w * 0.56f, size.height * 0.15f)
        if (mine) drawRoundRect(Brush.linearGradient(listOf(Color(0xFF2079E3), Nf.Blue), tl, tl + Offset(sz.width, sz.height)), tl, sz, CornerRadius(20.dp.toPx()), alpha = appear)
        else glassCard(tl, sz, appear)
        drawRoundRect(Color.White.copy(alpha = 0.6f * appear), tl + Offset(16.dp.toPx(), sz.height / 2 - 4.dp.toPx()), Size(sz.width * 0.6f, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
    }
}

private fun DrawScope.artGauge(t: Float) {
    val r = size.minDimension * 0.4f
    val sweep = 270f
    drawArc(Color.White.copy(alpha = 0.12f), 135f, sweep, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(14.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    val v = 0.25f + 0.55f * ((sin(t * 2 * PI) + 1) / 2).toFloat()
    drawArc(Brush.sweepGradient(listOf(Nf.Sky, Nf.BlueBright, Nf.Sky), center), 135f, sweep * v, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2),
        style = Stroke(14.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    val a = Math.toRadians((135f + sweep * v).toDouble())
    drawCircle(Color.White, 9.dp.toPx(), Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat()))
}
