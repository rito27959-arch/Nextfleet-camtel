package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfStatusMeta
import cm.camtel.nextfleet.designsystem.NfTokens
import cm.camtel.nextfleet.designsystem.toPath
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Composants de la direction « Haute tension » : pilules pour les actions, tuiles à coins asymétriques (28/28/80/28)
 * qui changent de forme à l'appui, statuts toujours en forme + libellé, chiffres géants qui « roulent ».
 * Uniquement des jetons : couleurs (MaterialTheme / Nf.colors), tailles (NfTokens), typographie (Nf.type).
 */

val Space = NfTokens.Space
val Radius = NfTokens.Radius
val TileRadius = NfTokens.Radius.Tile
val Target = NfTokens.Size.Target
val IconSize = NfTokens.Size.Icon

val PillShape = RoundedCornerShape(Radius.full)

/** Tuile à coins asymétriques de la direction (28/28/80/28). [mirror] place le grand coin en bas à gauche. */
fun tileShape(mirror: Boolean = false, big: Dp = TileRadius.bottomEnd) = if (!mirror) RoundedCornerShape(
    topStart = TileRadius.topStart, topEnd = TileRadius.topEnd, bottomEnd = big, bottomStart = TileRadius.bottomStart,
) else RoundedCornerShape(
    topStart = TileRadius.topStart, topEnd = TileRadius.topEnd, bottomEnd = TileRadius.bottomStart, bottomStart = big,
)

private val FR: NumberFormat = NumberFormat.getIntegerInstance(Locale.FRANCE)

/** 1 842 300 (espaces fines insécables à la française). */
fun groupFr(v: Long): String = FR.format(v)

/** Ressort à l'appui (écrans à l'arrêt seulement) ; en conduite ou mouvement réduit : aucun effet. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, enabled: Boolean = true, label: String? = null, role: Role = Role.Button): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && motionOn()) 0.96f else 1f, nfSpec(NfMotion.snappy()), label = "appui")
    return this.scale(s).clickable(interactionSource = source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

// ------------------------------------------------------------------ boutons en pilule

enum class PillKind { ACCENT, ACTION, QUIET, INVERSE, DANGER, ON_DARK }

internal data class PillColors(val bg: Color, val fg: Color)

@Composable
internal fun pillColors(kind: PillKind, enabled: Boolean): PillColors {
    val c = Nf.colors
    val driving = LocalDriving.current
    // conduite (palette Nuit, 7:1) : l'action est la mandarine ÉCLAIRCIE de nuit (driving.action, encre dessus 7,47:1),
    // jamais la mandarine des écrans à l'arrêt (5,96:1)
    if (driving) {
        if (!enabled) return PillColors(c.drivingSurface, c.drivingTextSecondary)
        return when (kind) {
            PillKind.ACTION -> PillColors(c.drivingAction, c.drivingOnAction)
            else -> PillColors(c.drivingSurface, c.drivingText)
        }
    }
    if (!enabled) return PillColors(c.surfaceSunken, c.textTertiary)
    return when (kind) {
        PillKind.ACCENT -> PillColors(c.actionAccent, c.actionOnAccent)
        PillKind.ACTION -> PillColors(c.expressiveMandarine, c.expressiveOnMandarine)
        // sombre : surface élevée (la surface creusée ne se distingue pas du fond, 1,06:1)
        PillKind.QUIET -> PillColors(if (LocalDark.current) c.surfaceElevated else c.surfaceSunken, c.textPrimary)
        PillKind.INVERSE -> PillColors(c.inverseSurface, c.inverseText)
        PillKind.DANGER -> PillColors(c.statusDangerContainer, c.statusDangerOnContainer)
        PillKind.ON_DARK -> PillColors(c.drivingSurface, c.drivingText)
    }
}

/**
 * Action en pilule. Mandarine ([PillKind.ACTION]) = aplat sous de l'encre, jamais du texte mandarine.
 * Hauteur minimale : cible standard (48 dp), terrain (64 dp) ou conduite (76 dp).
 */
@Composable
fun PillButton(
    text: String, modifier: Modifier = Modifier, kind: PillKind = PillKind.ACCENT, height: Dp = Target.standard,
    enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null, trailingArrow: Boolean = false,
    style: TextStyle? = null, onClick: () -> Unit,
) {
    val col = pillColors(kind, enabled)
    Row(
        modifier.heightIn(min = height).clip(PillShape).background(col.bg)
            .pressable(onClick, enabled && !busy).padding(horizontal = Space.s6),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(color = col.fg, strokeWidth = NfTokens.Size.Border.focus, modifier = Modifier.size(IconSize.lg))
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = col.fg, modifier = Modifier.size(IconSize.lg))
                Spacer(Modifier.width(Space.s2))
            }
            Text(text, color = col.fg, style = style ?: if (LocalDriving.current) NfDrivingText
                else if (height >= Target.field) Nf.type.title.copy(fontSize = Nf.type.bodyLarge.fontSize * 1.18f) else Nf.type.label,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailingArrow) {
                Spacer(Modifier.width(Space.s2))
                Arrow(col.fg, Modifier.size(IconSize.lg))
            }
        }
    }
}

/** Bouton rond (icône seule) — toujours un nom pour TalkBack. */
@Composable
fun RoundButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = Target.standard,
                bg: Color = Nf.colors.surfaceSunken, fg: Color = Nf.colors.textPrimary, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.size(size).clip(CircleShape).background(bg).pressable(onClick, enabled).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(IconSize.lg)) }
}

/** Lien texte (cible ≥ 48 dp), en indigo d'action. */
@Composable
fun TextLink(text: String, modifier: Modifier = Modifier, color: Color = Nf.colors.actionAccent, onClick: () -> Unit) {
    Box(modifier.heightIn(min = Target.standard).clip(PillShape).pressable(onClick).padding(horizontal = Space.s2),
        contentAlignment = Alignment.CenterStart) {
        Text(text, color = color, style = Nf.type.label)
    }
}

/** Flèche « → » dessinée (même trait partout, aucune police d'icônes). */
@Composable
fun Arrow(color: Color, modifier: Modifier = Modifier, angle: Float = 0f) {
    Canvas(modifier) {
        val w = size.minDimension
        val stroke = w * 0.13f
        rotate(angle) {
            val y = size.height / 2
            drawLine(color, Offset(w * 0.12f, y), Offset(w * 0.86f, y), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(w * 0.56f, y - w * 0.3f), Offset(w * 0.88f, y), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(w * 0.56f, y + w * 0.3f), Offset(w * 0.88f, y), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

// ------------------------------------------------------------------ statuts : forme + libellé, jamais la couleur seule

enum class Statut(val meta: NfStatusMeta) {
    CONFORME(NfTokens.Status.success), ATTENTION(NfTokens.Status.warning), ALERTE(NfTokens.Status.danger), INFO(NfTokens.Status.info),
}

private data class StatusColors(val content: Color, val container: Color, val onContainer: Color)

@Composable
private fun statusColors(s: Statut): StatusColors {
    val c = Nf.colors
    return when (s) {
        Statut.CONFORME -> StatusColors(c.statusSuccessContent, c.statusSuccessContainer, c.statusSuccessOnContainer)
        Statut.ATTENTION -> StatusColors(c.statusWarningContent, c.statusWarningContainer, c.statusWarningOnContainer)
        Statut.ALERTE -> StatusColors(c.statusDangerContent, c.statusDangerContainer, c.statusDangerOnContainer)
        Statut.INFO -> StatusColors(c.statusInfoContent, c.statusInfoContainer, c.statusInfoOnContainer)
    }
}

/** Forme du statut (chemin SVG 24×24 du design system). */
fun DrawScope.statusShape(meta: NfStatusMeta, color: Color) {
    val path: Path = meta.toPath()
    val k = size.minDimension / 24f
    translate((size.width - 24f * k) / 2, (size.height - 24f * k) / 2) { scale(k, k, Offset.Zero) { drawPath(path, color) } }
}

@Composable
fun StatusShape(s: Statut, color: Color, modifier: Modifier = Modifier.size(IconSize.sm)) {
    Canvas(modifier) { statusShape(s.meta, color) }
}

/**
 * Puce de statut : forme + libellé. [filled] = conteneur du statut (aplat) ; sinon forme colorée sur le fond.
 * [driving] : palette Nuit (texte crème ≥ 7:1), la forme porte le sens.
 */
@Composable
fun StatusChip(s: Statut, label: String = s.meta.label, modifier: Modifier = Modifier, filled: Boolean = true, driving: Boolean = false) {
    val col = statusColors(s)
    val c = Nf.colors
    // « attention » : glyphe ◆ et texte sur surface neutre — la mandarine est réservée à l'action principale
    val neutral = filled && s == Statut.ATTENTION
    val bg = when { driving -> c.drivingSurface; neutral -> c.surfaceSunken; filled -> col.container; else -> Color.Transparent }
    val fg = when { driving -> c.drivingText; neutral -> c.textPrimary; filled -> col.onContainer; else -> c.textPrimary }
    val shape = when { driving -> c.drivingText; neutral -> col.content; filled -> col.onContainer; else -> col.content }
    Row(
        modifier.clip(PillShape).background(bg)
            .padding(horizontal = if (filled || driving) Space.s3 else Space.s0, vertical = Space.s1)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        StatusShape(s, shape, Modifier.size(if (driving) IconSize.md else IconSize.sm))
        Text(label, color = fg, style = if (driving) NfDrivingText else Nf.type.label, maxLines = if (driving) 1 else 2,
            overflow = TextOverflow.Ellipsis)
    }
}

// ------------------------------------------------------------------ surfaces

/** Carte mate (pas de verre, pas d'ombre) : surface, rayon 20. */
@Composable
fun NfCard(modifier: Modifier = Modifier, color: Color = Nf.colors.surface, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(Radius.lg),
           onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(shape).background(color).let { if (onClick != null) it.pressable(onClick) else it }) { content() }
}

/**
 * Tuile en aplat qui change de forme à l'appui (morphing M3 Expressive) : le grand coin passe de 80 à 28 dp en
 * ressort. Immobile en conduite et si les animations sont réduites.
 */
@Composable
fun MorphTile(color: Color, modifier: Modifier = Modifier, mirror: Boolean = false, onClick: (() -> Unit)? = null,
              label: String? = null, content: @Composable BoxScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val big by animateDpAsState(if (pressed && motionOn()) TileRadius.topStart else TileRadius.bottomEnd, nfSpec(NfMotion.standard()), label = "morph")
    val shape = tileShape(mirror, big)
    Box(
        modifier.clip(shape).background(color)
            .let { if (onClick != null) it.clickable(source, null, onClickLabel = label, role = Role.Button, onClick = onClick) else it },
    ) { content() }
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = Nf.colors.separator) {
    Box(modifier.fillMaxWidth().height(NfTokens.Size.Border.hairline).background(color))
}

// ------------------------------------------------------------------ texte

/** En-tête éditorial d'écran : sur-titre (étiquette) puis titre Bricolage condensé (46 sp). */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, eyebrow: String? = null, color: Color = Nf.colors.textPrimary,
                eyebrowColor: Color = Nf.colors.textSecondary, style: TextStyle = Nf.type.headline) {
    Column(modifier) {
        if (eyebrow != null) Text(eyebrow, color = eyebrowColor, style = Nf.type.label)
        Text(title, color = color, style = style, modifier = Modifier.semantics { heading() })
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = Space.s8, bottom = Space.s3), verticalAlignment = Alignment.Bottom) {
        Text(text, style = Nf.type.title, color = Nf.colors.textPrimary, modifier = Modifier.weight(1f).semantics { heading() })
        if (trailing != null) Text(trailing, style = Nf.type.caption, color = Nf.colors.textSecondary)
    }
}

/**
 * Chiffre qui « roule » de 0 à [value] à l'arrivée (700 ms, courbe emphasized) ; affiché d'emblée en conduite
 * ou si les animations sont réduites.
 */
@Composable
fun RollingNumber(value: Long, style: TextStyle, color: Color, modifier: Modifier = Modifier, format: (Long) -> String = ::groupFr) {
    val motion = motionOn()
    val anim = remember { Animatable(if (motion) 0f else value.toFloat()) }
    LaunchedEffect(value, motion) {
        if (motion) anim.animateTo(value.toFloat(), NfMotion.roll()) else anim.snapTo(value.toFloat())
    }
    Text(format(anim.value.roundToInt().toLong()), style = style, color = color, modifier = modifier.semantics { contentDescription = format(value) })
}

// ------------------------------------------------------------------ saisie

/**
 * Champ de saisie : étiquette au-dessus (toujours visible), surface, liseré « contrôle », anneau de focus de 3 dp
 * (indigo en clair, citron en sombre). Hauteur ≥ 48 dp.
 */
@Composable
fun NfField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, placeholder: String? = null,
    type: KeyboardType = KeyboardType.Text, ime: ImeAction = ImeAction.Next, secret: Boolean = false, error: String? = null,
    singleLine: Boolean = true, onDone: () -> Unit = {}, textStyle: TextStyle = Nf.type.bodyLarge, trailing: (@Composable () -> Unit)? = null,
) {
    val c = Nf.colors
    val night = LocalDriving.current
    // en conduite (palette Nuit) : texte crème et lavande, ≥ 7:1 ; anneau citron
    val fieldBg = if (night) c.drivingBackground else c.surface
    val fg = if (night) c.drivingText else c.textPrimary
    val labelColor = if (night) c.drivingTextSecondary else c.textSecondary
    val hint = if (night) c.drivingTextSecondary else c.textTertiary
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ring = when { error != null -> c.statusDangerContent; focused -> if (night) c.drivingHighlight else c.focus
        night -> c.drivingTextSecondary; else -> c.borderControl }
    val width = if (focused || error != null) NfTokens.Size.Border.focus else NfTokens.Size.Border.hairline
    Column(modifier) {
        val ts = if (night) NfDrivingText else textStyle
        Text(label, style = if (night) NfDrivingText else Nf.type.label, color = labelColor, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
        BasicTextField(
            value, onChange, singleLine = singleLine, interactionSource = source,
            textStyle = ts.copy(color = fg), cursorBrush = SolidColor(if (night) c.drivingHighlight else c.focus),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onDone() }, onGo = { onDone() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = Target.standard + Space.s2)
                        .clip(RoundedCornerShape(Radius.md)).background(fieldBg).border(width, ring, RoundedCornerShape(Radius.md))
                        .padding(horizontal = Space.s4, vertical = Space.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) Text(placeholder, style = ts, color = hint, maxLines = 1)
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
        if (error != null) {
            Row(Modifier.padding(start = Space.s1, top = Space.s2), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                StatusShape(Statut.ALERTE, c.statusDangerContent)
                Text(error, style = Nf.type.caption, color = c.statusDangerContent)
            }
        }
    }
}

/** Liste déroulante présentée comme un champ (étiquette au-dessus, valeur, chevron). */
@Composable
fun <T> NfPicker(label: String, items: List<T>, selected: T?, text: (T) -> String, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    val c = Nf.colors
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(start = Space.s1, bottom = Space.s2))
        Box {
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = Target.standard + Space.s2).clip(RoundedCornerShape(Radius.md))
                    .background(c.surface).border(NfTokens.Size.Border.hairline, c.borderControl, RoundedCornerShape(Radius.md))
                    .pressable({ open = true }, label = label).padding(horizontal = Space.s4, vertical = Space.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (selected == null && items.isEmpty()) "—" else text(selected ?: items.first()), style = Nf.type.bodyLarge,
                    color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary,
                    modifier = Modifier.size(IconSize.lg))
            }
            DropdownMenu(open, { open = false }, containerColor = c.surfaceElevated, shape = RoundedCornerShape(Radius.lg)) {
                items.forEach { item ->
                    DropdownMenuItem(text = { Text(text(item), style = Nf.type.body, color = c.textPrimary) },
                        onClick = { onPick(item); open = false }, modifier = Modifier.heightIn(min = Target.standard))
                }
            }
        }
    }
}

@Composable
fun NfSwitchRow(label: String, checked: Boolean, modifier: Modifier = Modifier, detail: String? = null, onChange: (Boolean) -> Unit) {
    val c = Nf.colors
    Row(modifier.fillMaxWidth().heightIn(min = Target.standard).pressable({ onChange(!checked) }, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = Nf.type.bodyLarge, color = c.textPrimary)
            if (detail != null) Text(detail, style = Nf.type.caption, color = c.textSecondary)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(
            checkedTrackColor = c.actionAccent, checkedThumbColor = c.actionOnAccent, checkedBorderColor = c.actionAccent,
            uncheckedTrackColor = c.surfaceSunken, uncheckedThumbColor = c.borderControl, uncheckedBorderColor = c.borderControl,
        ))
    }
}

/** Sélecteur segmenté en pilules (choix exclusif). */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val c = Nf.colors
    Row(modifier.fillMaxWidth().clip(PillShape).background(c.surfaceSunken).padding(Space.s1)) {
        options.forEach { o ->
            val on = o == selected
            Box(Modifier.weight(1f).heightIn(min = Target.standard).clip(PillShape).background(if (on) c.inverseSurface else Color.Transparent)
                .pressable({ onSelect(o) }, role = Role.RadioButton), contentAlignment = Alignment.Center) {
                Text(label(o), style = Nf.type.label, color = if (on) c.inverseText else c.textPrimary)
            }
        }
    }
}

// ------------------------------------------------------------------ dialogues

/**
 * Dialogue de la direction : surface élevée, rayon 38, titre Bricolage, actions en pilules empilées (la principale
 * en bas, à portée du pouce). [driving] : palette Nuit et pilules de 76 dp (dialogue ouvert depuis la conduite).
 */
@Composable
fun NfDialog(
    title: String, onDismiss: () -> Unit, confirm: String, onConfirm: () -> Unit, modifier: Modifier = Modifier,
    body: String? = null, statut: Statut? = null, dismiss: String? = "Annuler", confirmKind: PillKind = PillKind.ACCENT,
    busy: Boolean = false, driving: Boolean = false, content: @Composable ColumnScope.() -> Unit = {},
) {
    val card: @Composable () -> Unit = {
        DialogCard(title, modifier, body, statut, driving) {
            content()
            Spacer(Modifier.height(Space.s6))
            val h = if (driving) Target.driving else Target.field
            PillButton(confirm, Modifier.fillMaxWidth(), kind = if (driving) PillKind.ACTION else confirmKind, height = h, busy = busy, onClick = onConfirm)
            if (dismiss != null) {
                Spacer(Modifier.height(Space.s2))
                PillButton(dismiss, Modifier.fillMaxWidth(), kind = if (driving) PillKind.ON_DARK else PillKind.QUIET,
                    height = if (driving) Target.driving else Target.standard, onClick = onDismiss)
            }
        }
    }
    val provided: @Composable () -> Unit = { androidx.compose.runtime.CompositionLocalProvider(LocalDriving provides (driving || LocalDriving.current)) { card() } }
    // conduite : plein écran Nuit (le véhicule est à l'arrêt), jamais une feuille posée sur la conduite
    val shown: @Composable () -> Unit = if (driving) {
        { Box(Modifier.fillMaxSize().background(Nf.colors.drivingBackground).systemBarsPadding(), contentAlignment = Alignment.Center) { provided() } }
    } else provided
    if (LocalInlineDialogs.current) {
        // recette JVM : le dialogue est dessiné dans la fenêtre de l'écran, sur son voile
        Box(Modifier.fillMaxSize().background(Nf.colors.scrim), contentAlignment = Alignment.Center) { shown() }
    } else {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = !driving)) { shown() }
    }
}

/** Vrai en recette sur JVM (captures) : dialogues dessinés dans la fenêtre principale. */
val LocalInlineDialogs = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Corps de dialogue réutilisable (aussi rendu seul dans les captures). */
@Composable
fun DialogCard(title: String, modifier: Modifier = Modifier, body: String? = null, statut: Statut? = null, driving: Boolean = false,
               content: @Composable ColumnScope.() -> Unit) {
    val c = Nf.colors
    Column(
        modifier.padding(Space.s5).fillMaxWidth().clip(RoundedCornerShape(Radius.xxl))
            .background(if (driving) c.drivingSurface else c.surfaceElevated).padding(Space.s6),
    ) {
        if (statut != null) {
            StatusChip(statut, driving = driving)
            Spacer(Modifier.height(Space.s4))
        }
        Text(title, style = Nf.type.titleLarge, color = if (driving) c.drivingText else c.textPrimary, modifier = Modifier.semantics { heading() })
        if (body != null) {
            Spacer(Modifier.height(Space.s3))
            Text(body, style = if (driving) NfDrivingText else Nf.type.body, color = if (driving) c.drivingTextSecondary else c.textSecondary)
        }
        content()
    }
}

// ------------------------------------------------------------------ états vides, erreurs, chargement

@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(Space.s10), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Nf.colors.actionAccent, strokeWidth = NfTokens.Size.Border.focus)
    }
}

@Composable
fun NoticeCard(statut: Statut, title: String, body: String? = null, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val c = Nf.colors
    NfCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.s5), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            StatusChip(statut)
            Text(title, style = Nf.type.title, color = c.textPrimary)
            if (body != null) Text(body, style = Nf.type.body, color = c.textSecondary)
            if (action != null) PillButton(action, kind = PillKind.QUIET, onClick = onAction)
        }
    }
}

/** Ligne de réglage : titre, valeur, chevron si elle s'ouvre. */
@Composable
fun InfoRow(title: String, value: String?, modifier: Modifier = Modifier, fx: Int? = null, onClick: (() -> Unit)? = null) {
    val c = Nf.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = Target.field).let { if (onClick != null) it.pressable(onClick) else it }
            .padding(horizontal = Space.s5),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        if (fx != null) Fx(fx, IconSize.xl)
        Text(title, style = Nf.type.bodyLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = Nf.type.body, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
        if (onClick != null) Arrow(c.textSecondary, Modifier.size(IconSize.md))
    }
}

// ------------------------------------------------------------------ marque

/**
 * Logo OFFICIEL CAMTEL (fichier du projet, jamais redessiné ni recoloré), toujours sur papier blanc
 * (jeton palette papier.blanc = surface claire), quel que soit le thème.
 */
@Composable
fun CamtelLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(Radius.md)).background(NfTokens.Light.colors.surface).padding(size / 10),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(cm.camtel.nextfleet.mobile.R.drawable.camtel_logo), contentDescription = "CAMTEL", modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Monogramme NexFleet « NF » en Bricolage condensé, sur tuile indigo à coin asymétrique (remplace l'ancien emblème
 * en X, qui se lisait « fermer »).
 */
@Composable
fun AppGlyph(size: Dp, modifier: Modifier = Modifier) {
    val c = Nf.colors
    Box(modifier.size(size).clip(RoundedCornerShape(topStart = size * 0.3f, topEnd = size * 0.3f, bottomStart = size * 0.3f, bottomEnd = size * 0.5f))
        .background(c.expressiveIndigo), contentAlignment = Alignment.Center) {
        Text("NF", style = if (size >= Target.field) Nf.type.titleLarge else Nf.type.title.copy(fontFamily = Nf.type.titleLarge.fontFamily),
            color = c.expressiveOnIndigo)
    }
}

/** Trajectoire pointillée (le seul motif de la marque) : pointillée hors mission, pleine pendant la mission. */
@Composable
fun Trajectory(color: Color, modifier: Modifier = Modifier, solid: Float = 0f) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val n = 12
        val r = NfTokens.Size.Border.focus.toPx() * 1.3f
        for (i in 0..n) {
            val t = i / n.toFloat()
            // courbe montante, de bas-gauche vers haut-droite
            val x = w * (0.04f + 0.86f * t)
            val y = h * (0.92f - 0.8f * (t * t * (3 - 2 * t)))
            if (i < n) {
                val t2 = (i + 1) / n.toFloat()
                val x2 = w * (0.04f + 0.86f * t2); val y2 = h * (0.92f - 0.8f * (t2 * t2 * (3 - 2 * t2)))
                if (t2 <= solid) drawLine(color, Offset(x, y), Offset(x2, y2), r * 1.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            if (t > solid) drawCircle(color, r, Offset(x, y))
        }
        drawCircle(color, r * 3.2f, Offset(w * 0.04f, h * 0.92f))
        drawCircle(color, r * 3.6f, Offset(w * 0.9f, h * 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(r * 1.4f))
    }
}

@Composable
fun Dot(color: Color, size: Dp = Space.s2) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Initiales d'un nom (« Félix Kamga » → « FK »). */
fun initials(name: String): String =
    name.split(' ', '·', '-').filter { it.isNotBlank() && it[0].isLetter() }.take(2).joinToString("") { it.take(1) }.uppercase(Locale.FRANCE)

// ------------------------------------------------------------------ icônes illustratives 3D (Fluent Emoji, MIT)

/**
 * Icône illustrative 3D (Fluent Emoji de Microsoft, licence MIT, res/drawable-nodpi/fx_*.webp, 144 px).
 * [dim] : désaturée et estompée (onglets inactifs). Les glyphes d'interface (retour, fermer, flèches) restent
 * des icônes Material simples.
 */
@Composable
fun Fx(res: Int, size: Dp, modifier: Modifier = Modifier, dim: Boolean = false, description: String? = null) {
    val filter = remember(dim) {
        if (!dim) null else androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.25f) })
    }
    Image(painterResource(res), contentDescription = description, colorFilter = filter, alpha = if (dim) 0.72f else 1f,
        modifier = modifier.size(size))
}

/** Pastille d'icône 3D sur fond doux (tuiles, raccourcis, lignes de réglage). */
@Composable
fun FxBadge(res: Int, size: Dp = Target.standard, bg: Color = Nf.colors.surfaceSunken, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(Radius.md)).background(bg), contentAlignment = Alignment.Center) {
        Fx(res, size * 0.66f)
    }
}

object FxIcons {
    val home = cm.camtel.nextfleet.mobile.R.drawable.fx_house
    val missions = cm.camtel.nextfleet.mobile.R.drawable.fx_clipboard
    val drive = cm.camtel.nextfleet.mobile.R.drawable.fx_automobile
    val messages = cm.camtel.nextfleet.mobile.R.drawable.fx_speech_balloon
    val assistant = cm.camtel.nextfleet.mobile.R.drawable.fx_light_bulb
    val profile = cm.camtel.nextfleet.mobile.R.drawable.fx_person
    val team = cm.camtel.nextfleet.mobile.R.drawable.fx_people
    val fuel = cm.camtel.nextfleet.mobile.R.drawable.fx_fuel_pump
    val ticket = cm.camtel.nextfleet.mobile.R.drawable.fx_ticket
    val check = cm.camtel.nextfleet.mobile.R.drawable.fx_check_mark_button
    val repair = cm.camtel.nextfleet.mobile.R.drawable.fx_hammer_and_wrench
    val papers = cm.camtel.nextfleet.mobile.R.drawable.fx_page_facing_up
    val pin = cm.camtel.nextfleet.mobile.R.drawable.fx_round_pushpin
    val truck = cm.camtel.nextfleet.mobile.R.drawable.fx_delivery_truck
    val bell = cm.camtel.nextfleet.mobile.R.drawable.fx_bell
    val map = cm.camtel.nextfleet.mobile.R.drawable.fx_world_map
    val lock = cm.camtel.nextfleet.mobile.R.drawable.fx_locked
    val antenna = cm.camtel.nextfleet.mobile.R.drawable.fx_satellite_antenna
    val sparkles = cm.camtel.nextfleet.mobile.R.drawable.fx_sparkles
    val gear = cm.camtel.nextfleet.mobile.R.drawable.fx_gear
    val flag = cm.camtel.nextfleet.mobile.R.drawable.fx_chequered_flag
    val calendar = cm.camtel.nextfleet.mobile.R.drawable.fx_calendar
}
