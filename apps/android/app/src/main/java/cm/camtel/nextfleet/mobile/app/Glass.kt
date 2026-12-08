package cm.camtel.nextfleet.mobile.app

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Verre dépoli « à la Telegram / iOS » : le contenu de l'écran est enregistré une fois dans un calque ([Backdrop]) ;
 * une barre posée dessus en redessine la partie située sous elle, floutée (Android 12+, RenderEffect), puis la teinte.
 * Sans RenderEffect (Android 8 à 11) : teinte plus opaque, même rendu général.
 */
class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** À placer sur le conteneur du contenu à flouter. */
fun Modifier.backdropSource(b: Backdrop): Modifier = this
    .onGloballyPositioned { b.origin = it.boundsInRoot().topLeft }
    .drawWithContent {
        b.layer.record { this@drawWithContent.drawContent() }
        drawLayer(b.layer)
    }

val blurSupported: Boolean = Build.VERSION.SDK_INT >= 31

/** Fond de verre : flou du contenu situé dessous, teinte, liseré lumineux. */
@Composable
fun GlassBackground(b: Backdrop, shape: Shape, tint: Color, modifier: Modifier = Modifier, radius: Float = 28f, edge: Color = Color(0x33FFFFFF)) {
    var me by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .onGloballyPositioned { me = it.boundsInRoot().topLeft }
            .clip(shape)
            .then(if (blurSupported) Modifier.graphicsLayer {
                renderEffect = BlurEffect(radius * density / 2.6f, radius * density / 2.6f, TileMode.Clamp)
                clip = true
                this.shape = shape
            } else Modifier)
            .drawBehind {
                translate(b.origin.x - me.x, b.origin.y - me.y) { drawLayer(b.layer) }
            },
    )
    Box(modifier.clip(shape).background(if (blurSupported) tint else tint.copy(alpha = (tint.alpha + 0.25f).coerceAtMost(0.97f))).border(1.dp, edge, shape))
}

/** Raccourci : un Box au contenu au-dessus d'un fond de verre de même taille. */
@Composable
fun GlassBox(b: Backdrop, shape: Shape, tint: Color, modifier: Modifier = Modifier, edge: Color = Color(0x33FFFFFF), content: @Composable () -> Unit) {
    Box(modifier) {
        GlassBackground(b, shape, tint, Modifier.matchParentSize(), edge = edge)
        content()
    }
}
