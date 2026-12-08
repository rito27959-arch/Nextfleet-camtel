package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Écran de lancement « à la Apple » (≈ 2,4 s) : noir profond, une lueur bleue s'ouvre, les quatre pétales de
 * l'emblème s'assemblent en ressort en tournant, une onde de lumière s'étend, « NexFleet » monte, un reflet balaie
 * le mot, puis tout s'avance vers l'utilisateur et s'efface. Sans animations système : emblème fixe, 0,5 s.
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val glow = remember { Animatable(0f) }
    val petals = remember { Animatable(0f) }
    val spin = remember { Animatable(-60f) }
    val ring = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val sweep = remember { Animatable(-0.3f) }
    val exit = remember { Animatable(0f) }
    val logo = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!motionEnabled()) {
            petals.snapTo(1f); spin.snapTo(0f); word.snapTo(1f); glow.snapTo(1f); logo.snapTo(1f)
            delay(500); onDone(); return@LaunchedEffect
        }
        launch { glow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        // le logo officiel CAMTEL se pose d'abord, en ressort, puis l'emblème NexFleet s'assemble dessous
        launch { logo.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        delay(420)
        listOf(
            async { petals.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessVeryLow)) },
            async { spin.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow)) },
            async { delay(380); ring.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) },
            async { delay(520); word.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) },
            async { delay(900); sweep.animateTo(1.3f, tween(900, easing = FastOutSlowInEasing)) },
        ).awaitAll()
        delay(120)
        exit.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .graphicsLayer { val s = 1f + exit.value * 0.35f; scaleX = s; scaleY = s; alpha = 1f - exit.value },
        contentAlignment = Alignment.Center,
    ) {
        // lueur bleue qui s'ouvre derrière l'emblème
        Canvas(Modifier.fillMaxSize()) {
            val r = size.maxDimension * (0.25f + 0.45f * glow.value)
            drawRect(Brush.radialGradient(listOf(Nf.BlueDeep.copy(alpha = 0.85f * glow.value), Nf.Ink.copy(alpha = 0.6f * glow.value), Color.Black),
                center = Offset(size.width / 2, size.height * 0.44f), radius = r))
        }
        BrandBackdrop(Modifier.fillMaxSize().alpha(0.55f * word.value), seed = 3, count = 7, gradient = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier.padding(bottom = 40.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = logo.value.coerceIn(0f, 1f); scaleX = 0.6f + 0.4f * logo.value; scaleY = 0.6f + 0.4f * logo.value }) {
                CamtelLogo(96.dp)
                Text("Une solution CAMTEL", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 10.dp))
            }
            Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(130.dp)) {
                    // onde de lumière
                    val k = ring.value
                    if (k > 0f) drawCircle(Nf.SkySoft.copy(alpha = 0.55f * (1f - k)), radius = size.minDimension * (0.25f + 0.5f * k),
                        style = Stroke(width = 2.dp.toPx() * (1.5f - k)))
                    nexfleetEmblem(center, size.minDimension * 0.62f, petals.value, spin.value)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = word.value; translationY = (1f - word.value) * 18.dp.toPx() }) {
                Text("NexFleet", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Inter,
                    modifier = Modifier.drawWithContent {
                        drawContent()
                        // reflet qui balaie le mot
                        val x = size.width * sweep.value
                        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                            start = Offset(x - 60f, 0f), end = Offset(x + 60f, size.height)))
                    })
                Text("Gestion de flotte · CAMTEL", color = Nf.OnDarkMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("Gestion de flotte · Business Unit Transport", color = Color.White.copy(alpha = 0.45f * word.value), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp).scale(1f))
    }
}
