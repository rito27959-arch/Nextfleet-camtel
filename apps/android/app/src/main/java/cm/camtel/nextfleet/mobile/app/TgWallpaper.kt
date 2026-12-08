/*
 * NexFleet — fond animé des conversations, à quatre couleurs.
 *
 * Portage en Kotlin de l'algorithme de dégradé « mouvant » de Telegram pour Android
 * (TMessagesProj/jni/image.cpp, fonctions gatherPositions et Java_org_telegram_messenger_Utilities_generateGradient,
 * commit 4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7), © Nikolai Kudashov et contributeurs de Telegram,
 * sous licence GNU GPL v2 ou ultérieure. Ce fichier, et l'application Android NexFleet qui l'inclut, sont
 * distribués sous GNU GPL v3 ou ultérieure (voir apps/android/LICENSE et THIRD_PARTY.md).
 * Modifications NexFleet : réécriture en Kotlin, couleurs CAMTEL, rendu Compose, trame de motifs originale.
 */
package cm.camtel.nextfleet.mobile.app

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val POSITIONS = arrayOf(
    0.80f to 0.10f, 0.60f to 0.20f, 0.35f to 0.25f, 0.25f to 0.60f,
    0.20f to 0.90f, 0.40f to 0.80f, 0.65f to 0.75f, 0.75f to 0.40f,
)

private fun gather(phase: Int): Array<Pair<Float, Float>> = Array(4) { i ->
    var pos = phase + i * 2
    while (pos >= 8) pos -= 8
    val p = POSITIONS[pos]
    p.first to (1f - p.second)
}

/** Remplit [bmp] (petite image, agrandie au dessin) : 4 couleurs placées sur 8 positions, tourbillon central. */
fun generateGradient(bmp: Bitmap, phase: Int, progress: Float, colors: IntArray) {
    val w = bmp.width
    val h = bmp.height
    var prevPhase = phase + 1
    if (prevPhase > 7) prevPhase = 0
    val previous = gather(prevPhase)
    val current = gather(phase)
    val px = IntArray(w * h)
    for (y in 0 until h) {
        val directY = y.toFloat() / h
        val cy = directY - 0.5f
        val cy2 = cy * cy
        for (x in 0 until w) {
            val cx = x.toFloat() / w - 0.5f
            val centerDistance = sqrt(cx * cx + cy2)
            val swirl = 0.35f * centerDistance
            val theta = swirl * swirl * 0.8f * 8.0f
            val s = sin(theta)
            val c = cos(theta)
            val pixelX = max(0f, min(1f, 0.5f + cx * c - cy * s))
            val pixelY = max(0f, min(1f, 0.5f + cx * s + cy * c))
            var sum = 0f
            var r = 0f
            var g = 0f
            var b = 0f
            for (i in 0 until 4) {
                val colorX = previous[i].first + (current[i].first - previous[i].first) * progress
                val colorY = previous[i].second + (current[i].second - previous[i].second) * progress
                val dx = pixelX - colorX
                val dy = pixelY - colorY
                var d = max(0f, 0.9f - sqrt(dx * dx + dy * dy))
                d = d * d * d * d
                sum += d
                val col = colors[i]
                r += d * ((col shr 16) and 0xFF) / 255f
                g += d * ((col shr 8) and 0xFF) / 255f
                b += d * (col and 0xFF) / 255f
            }
            px[y * w + x] = (0xFF shl 24) or ((r / sum * 255f).toInt() shl 16) or ((g / sum * 255f).toInt() shl 8) or (b / sum * 255f).toInt()
        }
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
}

private val LIGHT = intArrayOf(0xFFD6E9FF.toInt(), 0xFFB9E6FA.toInt(), 0xFFE8F1FF.toInt(), 0xFFC9DCFF.toInt())
private val DARK = intArrayOf(0xFF0B2447.toInt(), 0xFF003F7A.toInt(), 0xFF061830.toInt(), 0xFF00608C.toInt())

/**
 * Fond de conversation : dégradé à 4 couleurs CAMTEL qui « tourne » d'une position à chaque nouveau message
 * ([turns]), comme dans Telegram, et une trame discrète de petits emblèmes et itinéraires (dessin NexFleet).
 */
@Composable
fun ChatWallpaper(turns: Int, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DARK else LIGHT
    val bmp = remember { Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888) }
    var phase by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(turns, dark) {
        if (turns > 0 && motionEnabled()) {
            phase = (phase + 7) % 8
            progress.snapTo(0f)
            progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) {
                generateGradient(bmp, phase, value, colors); frame++
            }
        } else {
            generateGradient(bmp, phase, 1f, colors); frame++
        }
    }
    Canvas(modifier) {
        frame.let { } // relecture à chaque image générée
        drawImage(bmp.asImageBitmap(), srcOffset = IntOffset.Zero, srcSize = IntSize(bmp.width, bmp.height),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low)
        // trame NexFleet : petits pétales en quinconce, très discrets
        val step = 74f * density
        val tint = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFF0B2447).copy(alpha = 0.06f)
        var row = 0
        var y = step / 2
        while (y < size.height + step) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width + step) {
                rotate(if ((row + (x / step).toInt()) % 2 == 0) 0f else 45f, Offset(x, y)) {
                    drawCircle(tint, 3.2f * density, Offset(x - 6 * density, y))
                    drawCircle(tint, 3.2f * density, Offset(x + 6 * density, y))
                    drawCircle(tint, 3.2f * density, Offset(x, y - 6 * density))
                    drawCircle(tint, 3.2f * density, Offset(x, y + 6 * density))
                }
                x += step
            }
            y += step * 0.8f
            row++
        }
    }
}
