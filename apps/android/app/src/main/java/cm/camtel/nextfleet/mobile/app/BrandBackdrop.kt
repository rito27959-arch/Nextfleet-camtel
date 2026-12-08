package cm.camtel.nextfleet.mobile.app

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.random.Random

/** Les animations système sont-elles actives ? (réglage d'accessibilité « Supprimer les animations ») */
fun motionEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

private class Route(val p: FloatArray, val speed: Float, val phase: Float, val color: Color, val width: Float) {
    fun at(u: Float): Offset {
        val a = 1 - u
        return Offset(
            a * a * a * p[0] + 3 * a * a * u * p[2] + 3 * a * u * u * p[4] + u * u * u * p[6],
            a * a * a * p[1] + 3 * a * a * u * p[3] + 3 * a * u * u * p[5] + u * u * u * p[7],
        )
    }
}

/**
 * Fond de marque animé (même dessin que le bureau) : dégradé encre → bleu CAMTEL, trame de points, itinéraires
 * courbes parcourus par des comètes lumineuses. Purement décoratif ; image fixe si les animations sont coupées.
 */
@Composable
fun BrandBackdrop(modifier: Modifier = Modifier, seed: Int = 7, count: Int = 8, gradient: Boolean = true) {
    val routes = remember(seed, count) {
        val r = Random(seed)
        val palette = listOf(Nf.Sky, Nf.SkySoft, Color(0xFF1F7AE0), Color.White)
        List(count) {
            val h = r.nextFloat() < 0.6f
            val p = FloatArray(8)
            if (h) { p[0] = -0.1f; p[1] = r.nextFloat(); p[6] = 1.1f; p[7] = r.nextFloat() }
            else { p[0] = r.nextFloat(); p[1] = -0.1f; p[6] = r.nextFloat(); p[7] = 1.1f }
            p[2] = r.nextFloat(); p[3] = r.nextFloat(); p[4] = r.nextFloat(); p[5] = r.nextFloat()
            Route(p, 0.035f + r.nextFloat() * 0.06f, r.nextFloat(), palette[r.nextInt(palette.size)], 1f + r.nextFloat() * 1.4f)
        }
    }
    var t by remember { mutableFloatStateOf(4f) }
    LaunchedEffect(Unit) {
        if (!motionEnabled()) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> t = (now - start) / 1e9f }
        }
    }
    Canvas(modifier) {
        if (gradient) drawRect(Nf.hero)
        drawGrid()
        routes.forEach { drawRoute(it, t) }
    }
}

private fun DrawScope.drawGrid() {
    val step = 26.dp2px(this)
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) {
            drawCircle(Color.White.copy(alpha = 0.06f), radius = 1.2f, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

private fun Int.dp2px(s: DrawScope): Float = this * s.density

private fun DrawScope.drawRoute(r: Route, t: Float) {
    fun px(o: Offset) = Offset(o.x * size.width, o.y * size.height)
    var prev = px(r.at(0f))
    for (k in 1..40) {
        val q = px(r.at(k / 40f))
        drawLine(r.color.copy(alpha = 0.10f), prev, q, strokeWidth = r.width * density)
        prev = q
    }
    val u = (r.phase + t * r.speed) % 1f
    val tail = 0.2f
    var last: Offset? = null
    for (k in 0..22) {
        val uu = u - tail + tail * k / 22f
        if (uu < 0f) { last = null; continue }
        val q = px(r.at(uu))
        last?.let {
            val f = k / 22f
            drawLine(r.color.copy(alpha = 0.75f * f * f), it, q, strokeWidth = (r.width + 2.2f * f) * density, cap = StrokeCap.Butt)
        }
        last = q
    }
    val head = px(r.at(u))
    drawCircle(Brush.radialGradient(listOf(r.color.copy(alpha = 0.55f), Color.Transparent), center = head, radius = 14 * density), 14 * density, head)
    drawCircle(Color.White, 2.4f * density, head)
}
