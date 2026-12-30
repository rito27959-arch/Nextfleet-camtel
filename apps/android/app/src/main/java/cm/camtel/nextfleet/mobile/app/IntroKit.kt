package cm.camtel.nextfleet.mobile.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow

/*
 * Boîte à outils du lancement et de la prise en main (direction « 03 · Haute tension »).
 * Tout ce qui bouge ici est lu dans des lambdas de dessin ou de graphicsLayer : une image d'animation ne recompose
 * rien, aucun flou, aucun calque hors écran (téléphones d'entrée de gamme). Seuls les jetons du design system sont
 * utilisés (couleurs passées par l'appelant depuis Nf.colors, tailles NfTokens).
 */

/**
 * Icône « N-trajet » (design-system/icone/source/nexfleet-icone.svg, cadre 1024) : un trait crème part d'un point plein
 * mandarine (départ), monte, traverse la diagonale du N et se soude à l'anneau citron (arrivée) ; tuile indigo dont le
 * grand coin (haut droit) est concentrique à l'anneau. Coordonnées recopiées de la source, jamais redessinées.
 */
object NTrajet {
    val path = listOf(Offset(346f, 708f), Offset(346f, 302f), Offset(682f, 708f), Offset(682f, 478f))
    val ring = Offset(682f, 342f)
    const val STROKE = 128f
    const val RING_R = 72f
    const val RING_W = 64f
    const val DOT_R = 70f
    val tile = Rect(64f, 64f, 960f, 960f)
    const val TILE_R = 160f
    const val TILE_BIG = 278f

    /** Longueurs cumulées du trajet (unités de la source). */
    private val acc: FloatArray = FloatArray(path.size).also { a ->
        for (k in 1 until path.size) a[k] = a[k - 1] + (path[k] - path[k - 1]).getDistance()
    }
    val length: Float get() = acc.last()

    /** Point à la fraction [t] (0..1) de la longueur du trajet. */
    fun at(t: Float): Offset {
        val d = t.coerceIn(0f, 1f) * length
        var k = 1
        while (k < path.size - 1 && acc[k] < d) k++
        val f = ((d - acc[k - 1]) / (acc[k] - acc[k - 1])).coerceIn(0f, 1f)
        return Offset(lerp(path[k - 1].x, path[k].x, f), lerp(path[k - 1].y, path[k].y, f))
    }

    /** Trajet tronqué à la fraction [t]. */
    fun trimmed(t: Float, map: (Offset) -> Offset): Path = Path().apply {
        val d = t.coerceIn(0f, 1f) * length
        val a = map(path[0]); moveTo(a.x, a.y)
        for (k in 1 until path.size) {
            if (acc[k] <= d) { val b = map(path[k]); lineTo(b.x, b.y) } else {
                val f = (d - acc[k - 1]) / (acc[k] - acc[k - 1])
                val b = map(Offset(lerp(path[k - 1].x, path[k].x, f), lerp(path[k - 1].y, path[k].y, f))); lineTo(b.x, b.y)
                break
            }
        }
    }
}

/**
 * Dessine le glyphe N-trajet, l'unité de la source valant [scale] px et son origine (0, 0) étant à [origin].
 *  [dotted] 0..1 : trace en POINTILLÉS (GPS éteint), point par point, en ressort ;
 *  [solid] 0..1 : les points fusionnent en trait plein, du départ vers l'arrivée (GPS en mission) ;
 *  [start] / [ring] 0..1 : apparition en ressort du point de départ et de l'anneau d'arrivée ; [alpha] global.
 * Avec dotted = solid = start = ring = 1, le dessin est celui de l'icône, à l'identique.
 */
fun DrawScope.drawNTrajet(
    origin: Offset, scale: Float, cream: Color, citron: Color, mandarine: Color,
    dotted: Float = 1f, solid: Float = 1f, start: Float = 1f, ring: Float = 1f, alpha: Float = 1f,
) {
    if (alpha <= 0f) return
    fun map(o: Offset) = Offset(origin.x + o.x * scale, origin.y + o.y * scale)
    val n = 21
    if (solid < 1f) {
        for (k in 1 until n) {
            val t = k / (n - 1f)
            if (t <= solid) continue
            val p = popCurve((dotted * (n + 2) - k) / 2.5f)
            if (p <= 0f) continue
            drawCircle(cream, NTrajet.STROKE * 0.17f * scale * p, map(NTrajet.at(t)), alpha = alpha)
        }
    }
    if (solid > 0f) {
        drawPath(NTrajet.trimmed(solid, ::map), cream, alpha = alpha,
            style = Stroke(NTrajet.STROKE * scale, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
    if (ring > 0f) {
        val r = popCurve(ring)
        drawCircle(citron, NTrajet.RING_R * scale * r, map(NTrajet.ring), alpha = alpha, style = Stroke(NTrajet.RING_W * scale * r))
    }
    if (start > 0f) drawCircle(mandarine, NTrajet.DOT_R * scale * popCurve(start), map(NTrajet.path[0]), alpha = alpha)
}

/** Icône complète (tuile + glyphe) dans un carré de [size] : en-tête de la prise en main. Couleurs de jetons. */
@Composable
fun IntroIcon(size: Dp, modifier: Modifier = Modifier) {
    val c = Nf.colors
    val cream = NfTokens.Light.colors.background   // palette papier.creme, constante (trait de l'icône)
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val k = this.size.width / 1024f
        val t = NTrajet.tile
        drawPath(tilePath(Rect(t.left * k, t.top * k, t.right * k, t.bottom * k),
            NTrajet.TILE_R * k, NTrajet.TILE_BIG * k, NTrajet.TILE_R * k, NTrajet.TILE_R * k), c.expressiveIndigo)
        drawNTrajet(Offset.Zero, k, cream, c.expressiveCitron, c.expressiveMandarine)
    }
}

/** Hauteur de la barre du haut de la prise en main (cible standard + espace). */
val IntroBarHeight: Dp get() = Target.standard + Space.s2

/**
 * Place de la tuile héros, IDENTIQUE au lancement et à la prise en main : la dernière image du lancement est la
 * première de la prise en main (la tuile ne bouge pas d'un pixel au passage).
 */
data class IntroGeom(val left: Dp, val top: Dp, val width: Dp, val height: Dp) {
    val bottom: Dp get() = top + height
}

fun introGeom(maxWidth: Dp, maxHeight: Dp, insetTop: Dp, insetBottom: Dp): IntroGeom {
    val w = maxWidth - Space.s6 * 2
    val h = minOf(w, (maxHeight - insetTop - insetBottom) * 0.42f)
    return IntroGeom(Space.s6, insetTop + IntroBarHeight, w, h)
}

/** Tuile à coins indépendants (haut gauche, haut droit, bas droit, bas gauche), en px. */
fun tilePath(rect: Rect, tl: Float, tr: Float, br: Float, bl: Float): Path = Path().apply {
    addRoundRect(RoundRect(rect, CornerRadius(tl), CornerRadius(tr), CornerRadius(br), CornerRadius(bl)))
}

/** Rayons des tuiles de la direction (28 / 80) en px. */
fun DrawScope.tileRadii() = TileRadius.topStart.toPx() to TileRadius.bottomEnd.toPx()

fun lerpRect(a: Rect, b: Rect, t: Float) = Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

/** Courbe « ressort » pour les apparitions point par point (dépassement léger, comme un amortissement de 0,8). */
fun popCurve(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    val s = 1.70158f * 0.9f
    val u = t - 1f
    return 1f + (s + 1f) * u * u * u + s * u * u
}

// ------------------------------------------------------------------ trajectoire pointillée (motif de la marque)

/**
 * Trajectoire de la marque : une suite de courbes de Bézier en coordonnées unitaires (0..1 dans la tuile),
 * échantillonnée à pas constant le long de l'arc. Point plein au départ, anneau à l'arrivée (grammaire des
 * illustrations) ; pointillée = GPS éteint, pleine = en mission.
 */
class IntroRoute(private val pts: List<Offset>) {
    /** Échantillonne [n] points régulièrement espacés le long de l'arc. */
    fun sample(n: Int): List<Offset> {
        val fine = ArrayList<Offset>()
        var i = 0
        while (i + 3 < pts.size) {
            val (a, b, c, d) = listOf(pts[i], pts[i + 1], pts[i + 2], pts[i + 3])
            for (k in 0 until 40) fine.add(bez(a, b, c, d, k / 40f))
            i += 3
        }
        fine.add(pts.last())
        val acc = FloatArray(fine.size)
        for (k in 1 until fine.size) acc[k] = acc[k - 1] + hypot(fine[k].x - fine[k - 1].x, fine[k].y - fine[k - 1].y)
        val total = acc.last()
        val out = ArrayList<Offset>(n)
        var j = 0
        for (s in 0 until n) {
            val target = total * s / (n - 1)
            while (j < fine.size - 2 && acc[j + 1] < target) j++
            val seg = (acc[j + 1] - acc[j]).coerceAtLeast(1e-6f)
            val f = ((target - acc[j]) / seg).coerceIn(0f, 1f)
            out.add(Offset(lerp(fine[j].x, fine[j + 1].x, f), lerp(fine[j].y, fine[j + 1].y, f)))
        }
        return out
    }

    private fun bez(a: Offset, b: Offset, c: Offset, d: Offset, t: Float): Offset {
        val u = 1 - t
        return a * (u * u * u) + b * (3 * u * u * t) + c * (3 * u * t * t) + d * (t * t * t)
    }
}

/**
 * Dessine une trajectoire pointillée tracée jusqu'à [progress] (0..1) dans [rect] : chaque point « pousse » en ressort
 * à son tour. [solidUntil] (0..1) : la portion déjà parcourue devient un trait plein (mission en cours).
 */
fun DrawScope.drawRoute(
    points: List<Offset>, rect: Rect, color: Color, progress: Float, dot: Float, solidUntil: Float = 0f,
    startDot: Boolean = true, endRing: Boolean = true,
) {
    val n = points.size
    fun at(k: Int) = Offset(rect.left + points[k].x * rect.width, rect.top + points[k].y * rect.height)
    val reveal = progress * (n + 3)
    val solidN = (solidUntil * (n - 1))
    if (solidUntil > 0f) {
        val p = Path()
        p.moveTo(at(0).x, at(0).y)
        val last = floor(solidN).toInt().coerceAtMost(n - 1)
        for (k in 1..last) p.lineTo(at(k).x, at(k).y)
        if (last < n - 1) {
            val f = solidN - last
            val a = at(last); val b = at(last + 1)
            p.lineTo(lerp(a.x, b.x, f), lerp(a.y, b.y, f))
        }
        drawPath(p, color, style = Stroke(width = dot * 1.9f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
    for (k in 0 until n) {
        val s = popCurve((reveal - k) / 3f)
        if (s <= 0f) continue
        val o = at(k)
        when {
            k == 0 && startDot -> drawCircle(color, dot * 2.3f * s, o)
            k == n - 1 && endRing -> drawCircle(color, dot * 2.6f * s, o, style = Stroke(dot * 1.1f))
            k <= solidN -> {}
            else -> drawCircle(color, dot * s, o)
        }
    }
}

// ------------------------------------------------------------------ compteurs qui roulent

/**
 * Compteur mécanique : chaque chiffre est une colonne 0→9 qui glisse verticalement ([value] continu, lu à chaque
 * image dans graphicsLayer : aucune recomposition). [digits] colonnes, espace fine tous les trois chiffres.
 * Les colonnes de tête inutiles (valeur < 10^k) s'effacent. TalkBack lit [spoken].
 */
@Composable
fun IntroOdometer(value: () -> Float, digits: Int, style: TextStyle, color: Color, spoken: String, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val lineH = with(density) { (if (style.lineHeight.isSp) style.lineHeight else style.fontSize * 1.2f).toDp() }
    Row(modifier.semantics { contentDescription = spoken }, verticalAlignment = Alignment.Top) {
        for (k in digits - 1 downTo 0) {
            Box(
                Modifier.height(lineH).clipToBounds().clearAndSetSemantics { }
                    .graphicsLayer {
                        val v = value().coerceAtLeast(0f)
                        alpha = if (k == 0) 1f else ((v - 10f.pow(k) + 1f) / 1f).coerceIn(0f, 1f)
                    },
            ) {
                Column(
                    Modifier.wrapContentHeight(Alignment.Top, unbounded = true).graphicsLayer {
                        val v = value().coerceAtLeast(0f)
                        val unit = 10f.pow(k)
                        // retenue mécanique : la colonne k ne tourne que pendant le dernier « tour » de la colonne d'en dessous
                        val col = if (k == 0) v % 10f else {
                            val r = v % unit
                            floor(v / unit) % 10f + (r - (unit - 1f)).coerceIn(0f, 1f)
                        }
                        translationY = -col * lineH.toPx()
                    },
                ) {
                    for (d in 0..10) Text((d % 10).toString(), style = style, color = color, modifier = Modifier.height(lineH))
                }
            }
            if (k % 3 == 0 && k > 0) Text("\u202F", style = style, color = color, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** Texte qui « monte » d'un masque (ligne par ligne), [p] 0 → 1 (peut dépasser 1 : ressort). */
@Composable
fun RiseText(text: String, style: TextStyle, color: Color, p: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        Text(text, style = style, color = color, modifier = Modifier.graphicsLayer {
            val v = p()
            translationY = (1f - v) * size.height * 1.05f
            rotationZ = (1f - v.coerceIn(0f, 1f)) * 6f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
        })
    }
}

/** Distance d'une page [i] à la position continue du pager. */
fun pageDistance(pos: Float, i: Int) = abs(pos - i)

/** Épaisseur de référence des points de la trajectoire (bord de focus × 1,3, comme `Trajectory`). */
val IntroDot: Dp get() = NfTokens.Size.Border.focus * 1.3f
