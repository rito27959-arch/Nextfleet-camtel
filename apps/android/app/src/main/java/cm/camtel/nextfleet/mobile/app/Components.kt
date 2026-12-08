package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Effet de pression « ressort » commun aux boutons et cartes (comme iOS). */
@Composable
fun Modifier.pressable(onClick: () -> Unit, enabled: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "press")
    return this.scale(s).clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

/** Bouton principal : capsule en dégradé bleu CAMTEL avec halo. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .height(56.dp)
            .shadow(if (enabled) 14.dp else 0.dp, RoundedCornerShape(28.dp), ambientColor = Nf.Blue, spotColor = Nf.Blue)
            .clip(RoundedCornerShape(28.dp))
            .background(if (enabled) Nf.primary else Brush.verticalGradient(listOf(Color(0xFFB8C4D6), Color(0xFFA6B3C7))))
            .pressable(onClick, enabled && !busy),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
        else Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/** Bouton secondaire : capsule teintée. */
@Composable
fun TintedButton(text: String, modifier: Modifier = Modifier, color: Color = Nf.Blue, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(color.copy(alpha = 0.10f))
            .pressable(onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, style = MaterialTheme.typography.labelLarge) }
}

/** Carte blanche à grand rayon, ombre douce bleutée. */
@Composable
fun NfCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val base = modifier
        .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x330A285A), spotColor = Color(0x330A285A))
        .clip(RoundedCornerShape(24.dp))
        .background(MaterialTheme.colorScheme.surface)
    Box(if (onClick != null) base.pressable(onClick) else base) { content() }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, style = MaterialTheme.typography.labelMedium,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
fun StatTile(value: String, unit: String, label: String, modifier: Modifier = Modifier, dark: Boolean = false) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (dark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (dark) Color(0x2678B4FF) else Color.Transparent, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold),
                color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface)
            if (unit.isNotEmpty()) Text(unit, style = MaterialTheme.typography.labelMedium, color = if (dark) Nf.SkySoft else Nf.Blue,
                modifier = Modifier.padding(bottom = 3.dp))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (dark) Nf.OnDarkMuted else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ligne de réglage / d'information : pastille colorée, titre, valeur. */
@Composable
fun InfoRow(title: String, value: String?, tint: Color, glyph: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.pressable(onClick) else it }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(tint), contentAlignment = Alignment.Center) {
            Text(glyph, color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RowScope.Spacer1() = Box(Modifier.weight(1f))

/** Emblème NexFleet : quatre pétales en X (même tracé que le bureau), en dégradé bleu. */
fun DrawScope.nexfleetEmblem(center: Offset, sizePx: Float, progress: Float = 1f, rotation: Float = 0f) {
    val s = sizePx / 24f
    val petals = listOf(
        floatArrayOf(12f, 10.6f, 9.2f, 7.2f, 7.6f, 3.8f, 5.4f, 4.6f, 3.2f, 5.4f, 4.2f, 8.8f, 9.8f, 12f),
        floatArrayOf(12f, 10.6f, 14.8f, 7.2f, 16.4f, 3.8f, 18.6f, 4.6f, 20.8f, 5.4f, 19.8f, 8.8f, 14.2f, 12f),
        floatArrayOf(12f, 13.4f, 9.2f, 16.8f, 7.6f, 20.2f, 5.4f, 19.4f, 3.2f, 18.6f, 4.2f, 15.2f, 9.8f, 12f),
        floatArrayOf(12f, 13.4f, 14.8f, 16.8f, 16.4f, 20.2f, 18.6f, 19.4f, 20.8f, 18.6f, 19.8f, 15.2f, 14.2f, 12f),
    )
    rotate(rotation, center) {
        petals.forEachIndexed { i, p ->
            val k = ((progress * 1.6f) - i * 0.15f).coerceIn(0f, 1f)
            if (k <= 0f) return@forEachIndexed
            val path = Path().apply {
                fun x(v: Float) = center.x + (v - 12f) * s * k
                fun y(v: Float) = center.y + (v - 12f) * s * k
                moveTo(x(p[0]), y(p[1]))
                cubicTo(x(p[2]), y(p[3]), x(p[4]), y(p[5]), x(p[6]), y(p[7]))
                cubicTo(x(p[8]), y(p[9]), x(p[10]), y(p[11]), x(p[12]), y(p[13]))
                close()
            }
            drawPath(path, Brush.linearGradient(listOf(if (i % 3 == 0) Nf.SkySoft else Color(0xFF2B8CF0), Nf.BlueBright),
                start = Offset(center.x - sizePx / 2, center.y - sizePx / 2), end = Offset(center.x + sizePx / 2, center.y + sizePx / 2)), alpha = k)
        }
    }
}

@Composable
fun Emblem(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { nexfleetEmblem(center, this.size.minDimension) }
}

@Composable
fun AppGlyph(size: Dp = 72.dp) {
    Box(
        Modifier.size(size).shadow(16.dp, RoundedCornerShape(size * 0.27f), spotColor = Nf.Blue)
            .clip(RoundedCornerShape(size * 0.27f)).background(Brush.linearGradient(listOf(Nf.Navy, Nf.Blue))),
        contentAlignment = Alignment.Center,
    ) { Emblem(size * 0.62f) }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/**
 * Logo OFFICIEL CAMTEL (fichier publié sur camtel.cm, jamais redessiné ni recoloré) sur pastille blanche, pour les
 * fonds sombres de marque.
 */
@Composable
fun CamtelLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).shadow(12.dp, RoundedCornerShape(size * 0.28f), spotColor = Color(0x66000000))
            .clip(RoundedCornerShape(size * 0.28f)).background(Color.White).padding(size * 0.1f),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(cm.camtel.nextfleet.mobile.R.drawable.camtel_logo),
            contentDescription = "CAMTEL", modifier = Modifier.size(size * 0.8f),
        )
    }
}
