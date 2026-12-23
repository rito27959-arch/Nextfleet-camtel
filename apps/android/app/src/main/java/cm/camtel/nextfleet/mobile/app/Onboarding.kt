package cm.camtel.nextfleet.mobile.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.content.ContextCompat
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor

/** Réponse à une demande d'autorisation, dans le récit. */
private enum class Ask { TO_ASK, GRANTED, LATER, NOT_NEEDED }

private class IntroPage(val eyebrow: String, val title: String, val body: String)

private val Pages = listOf(
    IntroPage("01 · Missions", "Une mission, un départ net.",
        "Ouvrez la mission autorisée, faites le contrôle avant départ et relevez le compteur. Tout part de là."),
    IntroPage("02 · Localisation", "Le GPS ne roule qu'en mission.",
        "Position lue seulement entre « Démarrer » et « Clôturer » une mission autorisée, avec une notification visible. Avant, après : rien."),
    IntroPage("03 · Carburant", "Le plein, sans papier.",
        "Demandez un bon, attendez sa validation, puis saisissez le plein avec la photo du reçu."),
    IntroPage("04 · Messages", "Chaque mission a sa conversation.",
        "Seuls ses participants la lisent : vous, le gestionnaire, l'atelier. Des notifications vous préviennent d'un nouveau message."),
)

/**
 * Prise en main (4 pages), direction « Haute tension ».
 *
 *  - Une seule tuile héros, fixe, À LA PLACE EXACTE de la tuile finale du lancement (même forme : grand coin en haut
 *    à droite, comme l'icône N-trajet) : elle se transforme d'une page à l'autre (élément partagé). L'aplat de la page
 *    suivante entre par la droite avec un bord en demi-pilule qui suit le doigt, le grand coin tourne d'un angle de la
 *    tuile au suivant, et chaque illustration est découpée par son aplat.
 *  - Parallaxe au glissement : illustrations à 0,55×, titre et texte en retard l'un sur l'autre.
 *  - Indicateur expressif : la trajectoire pointillée devient pleine à mesure qu'on avance (pointillé = GPS éteint,
 *    plein = parcouru), une pilule s'étire entre les étapes, le numéro de page roule comme un compteur.
 *  - Une seule action mandarine par vue ; les autorisations sont demandées DANS le récit, après l'explication :
 *    notifications à la page Messages avec « Plus tard ». La localisation est seulement EXPLIQUÉE à la page GPS :
 *    la demande système n'a lieu qu'au démarrage d'une mission autorisée (règle NF-70).
 *  - « Passer » à tout moment. Retour système = page précédente.
 *  - Animations réduites : pas de parallaxe, pas de balayage (changement net à mi-geste), illustrations à leur état final.
 */
@Composable
fun Onboarding(initialPage: Int = 0, initialOffset: Float = 0f, onDone: () -> Unit) {
    val c = Nf.colors
    val motion = motionOn()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage, initialOffset) { Pages.size }
    val pos: () -> Float = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, Pages.lastIndex.toFloat()) }

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    var location by rememberSaveable {
        // Règle NF-70 : la localisation n'est jamais demandée avant le démarrage d'une mission autorisée.
        // La prise en main l'explique seulement ; la demande système a lieu au premier départ.
        mutableStateOf(if (has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)) Ask.GRANTED else Ask.LATER)
    }
    var notifications by rememberSaveable {
        mutableStateOf(
            if (Build.VERSION.SDK_INT < 33) Ask.NOT_NEEDED
            else if (has(Manifest.permission.POST_NOTIFICATIONS)) Ask.GRANTED else Ask.TO_ASK,
        )
    }

    fun go(page: Int) {
        scope.launch {
            if (motion) pager.animateScrollToPage(page, animationSpec = spring(NfTokens.Motion.Spring.Gentle.dampingRatio, NfTokens.Motion.Spring.Gentle.stiffness))
            else pager.scrollToPage(page)
        }
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        location = if (r.values.any { it }) Ask.GRANTED else Ask.LATER
        go(2)
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        notifications = if (ok) Ask.GRANTED else Ask.LATER
    }

    // mise en scène de chaque page : à l'ouverture, la page de départ joue sa scène en ressort ; les autres pages
    // la jouent AU DOIGT (elle avance avec le geste, recule si l'on revient), puis restent dans leur état final.
    val enter = remember { List(Pages.size) { Animatable(if (motion) 0f else 1f) } }
    val odo = remember { Animatable(if (motion) 60_980f else 61_204f) }
    val litres = remember { Animatable(if (motion) 0f else 40f) }
    LaunchedEffect(pager.settledPage, motion) {
        val p = pager.settledPage
        if (!motion) return@LaunchedEffect
        if (enter[p].value == 0f) {
            if (p == initialPage) launch { enter[p].animateTo(1f, spring(NfTokens.Motion.Spring.Gentle.dampingRatio, NfTokens.Motion.Spring.Gentle.stiffness)) }
            else enter[p].snapTo(1f)
        }
        if (p == 0 && odo.value < 61_204f) launch { odo.animateTo(61_204f, NfMotion.roll()) }
        if (p == 2 && litres.value < 40f) launch { litres.animateTo(40f, NfMotion.roll()) }
    }
    val scene: (Int) -> () -> Float = { i ->
        { maxOf(enter[i].value, if (i == initialPage) 0f else (1f - abs(pos() - i)).coerceIn(0f, 1f)) }
    }

    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)) {
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val g = introGeom(maxWidth, maxHeight, top, bottom)
        val compact = maxHeight < 800.dp
        val tiles = listOf(c.expressiveIndigo, c.expressiveCitron, c.expressiveRose, c.inverseSurface)

        // ---------------------------------------------------------- la tuile héros partagée
        Box(
            Modifier.offset(g.left, g.top).size(g.width, g.height).clearAndSetSemantics { }
                .drawBehind {
                    val w = wipe(pos(), motion)
                    drawPath(heroPath(w), tiles[w.a])
                    if (w.f > 0f) clipPath(heroPath(w)) { drawPath(wipePath(w.f), tiles[w.b]) }
                },
        ) {
            for (i in Pages.indices) {
                Box(
                    Modifier.matchParentSize()
                        .drawWithContent {
                            val w = wipe(pos(), motion)
                            when (i) {
                                w.a -> clipPath(heroPath(w)) {
                                    if (w.f > 0f) clipPath(wipePath(w.f), ClipOp.Difference) { this@drawWithContent.drawContent() }
                                    else this@drawWithContent.drawContent()
                                }
                                w.b -> if (w.f > 0f) clipPath(heroPath(w)) { clipPath(wipePath(w.f)) { this@drawWithContent.drawContent() } }
                            }
                        }
                        .graphicsLayer {
                            val d = pos() - i
                            alpha = if (abs(d) < 1f) 1f else 0f
                            translationX = if (motion) -d * size.width * 0.45f else 0f
                        },
                ) {
                    when (i) {
                        0 -> IntroArtMission(scene(0)) { odo.value }
                        1 -> IntroArtGps(scene(1))
                        2 -> IntroArtFuel(scene(2)) { maxOf(litres.value, scene(2)() * 40f) }   // les litres roulent aussi au doigt
                        else -> IntroArtMessages(scene(3))
                    }
                }
            }
        }

        // ---------------------------------------------------------- barre, textes (glissables), commandes
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().height(IntroBarHeight).padding(start = Space.s6, end = Space.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IntroIcon(Target.standard * 0.75f)
                Spacer(Modifier.width(Space.s3))
                Text("NexFleet", style = Nf.type.title, color = c.textPrimary, modifier = Modifier.weight(1f))
                if (pager.currentPage < Pages.lastIndex) TextLink("Passer", color = c.textSecondary, onClick = onDone)
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { i ->
                PageText(i, pager, g.height, compact, motion,
                    status = when (i) {
                        1 -> location
                        3 -> notifications
                        else -> null
                    })
            }
            Controls(pager, pos, motion,
                location = location, notifications = notifications,
                onNext = { go(pager.currentPage + 1) },
                onLater = {
                    when (pager.currentPage) {
                        1 -> { location = Ask.LATER; go(2) }
                        3 -> { notifications = Ask.LATER }
                    }
                },
                onAskLocation = { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                onAskNotifications = { if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                onDone = onDone,
            )
        }
    }
}

// ------------------------------------------------------------------ balayage de la tuile héros

/** Position continue → page a (sortante), page b (entrante), fraction f. Animations réduites : bascule nette. */
private class Wipe(val a: Int, val b: Int, val f: Float)

private fun wipe(pos: Float, motion: Boolean): Wipe {
    val a = floor(pos).toInt().coerceIn(0, Pages.lastIndex)
    val b = (a + 1).coerceAtMost(Pages.lastIndex)
    val raw = if (b == a) 0f else pos - a
    // zone morte de 3 % : le léger dépassement du ressort (amortissement 0,8 ≈ 1,5 %) ne laisse pas voir la page voisine
    val f = ((raw - 0.03f) / 0.94f).coerceIn(0f, 1f)
    return if (motion) Wipe(a, b, f) else Wipe(if (raw >= 0.5f) b else a, b, 0f)
}

/**
 * Tuile 28/80 dont le grand coin TOURNE d'une page à l'autre, au fil du geste : haut droit (page 1, comme l'icône et
 * la fin du lancement), bas droit, bas gauche, haut gauche.
 */
private fun DrawScope.heroPath(w: Wipe): Path {
    val (s, big) = tileRadii()
    fun r(page: Int, corner: Int) = if ((page + 1) % 4 == corner) big else s   // coins : 0 hg, 1 hd, 2 bd, 3 bg
    fun c(corner: Int) = lerp(r(w.a, corner), r(w.b, corner), w.f)
    return tilePath(Rect(Offset.Zero, size), c(0), c(1), c(2), c(3))
}

/** L'aplat entrant : une demi-pilule (rayon = demi-hauteur de la tuile) qui arrive de la droite. */
private fun DrawScope.wipePath(f: Float): Path {
    val h = size.height
    val left = lerp(size.width, -h / 2f, f)
    return Path().apply { addRoundRect(RoundRect(Rect(left, -1f, size.width + h, h + 1f), CornerRadius(h / 2f))) }
}

// ------------------------------------------------------------------ textes de page (parallaxe)

@Composable
private fun PageText(i: Int, pager: PagerState, tileH: androidx.compose.ui.unit.Dp, compact: Boolean, motion: Boolean, status: Ask?) {
    val c = Nf.colors
    val p = Pages[i]
    fun Modifier.lag(k: Float) = graphicsLayer {
        val d = (pager.currentPage - i) + pager.currentPageOffsetFraction
        if (motion) translationX = d * size.width * k
        alpha = 1f - (abs(d) * 2.2f).coerceIn(0f, 1f)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.s6)) {
        Spacer(Modifier.height(tileH + Space.s5))
        Text(p.eyebrow, style = Nf.type.label, color = c.textSecondary, modifier = Modifier.lag(0.10f))
        Spacer(Modifier.height(Space.s1))
        Text(p.title, style = if (compact) Nf.type.titleLarge else Nf.type.headline.copy(fontSize = Nf.type.headline.fontSize * 0.86f,
            lineHeight = Nf.type.headline.lineHeight * 0.86f),
            color = c.textPrimary, modifier = Modifier.lag(0.22f).semantics { heading() })
        Spacer(Modifier.height(Space.s2))
        Text(p.body, style = if (compact) Nf.type.body else Nf.type.bodyLarge, color = c.textSecondary, modifier = Modifier.lag(0.40f))
        when (status) {
            Ask.GRANTED -> StatusChip(Statut.CONFORME, if (i == 1) "Localisation autorisée" else "Notifications activées",
                Modifier.padding(top = Space.s3).lag(0.5f))
            Ask.LATER -> StatusChip(Statut.INFO, if (i == 1) "Demandée au 1er départ en mission" else "Plus tard : réglable dans Android",
                Modifier.padding(top = Space.s3).lag(0.5f))
            else -> {}
        }
    }
}

// ------------------------------------------------------------------ commandes : indicateur + action unique

@Composable
private fun Controls(
    pager: PagerState, pos: () -> Float, motion: Boolean, location: Ask, notifications: Ask,
    onNext: () -> Unit, onLater: () -> Unit, onAskLocation: () -> Unit, onAskNotifications: () -> Unit, onDone: () -> Unit,
) {
    val c = Nf.colors
    val page = pager.currentPage
    val asking = (page == 1 && location == Ask.TO_ASK) || (page == 3 && notifications == Ask.TO_ASK)
    Column(Modifier.fillMaxWidth().padding(start = Space.s6, end = Space.s6, bottom = Space.s4)) {
        Row(Modifier.fillMaxWidth().height(Target.standard), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Page ${page + 1} sur ${Pages.size}" },
                verticalAlignment = Alignment.Bottom) {
                Text("0", style = Nf.type.titleLarge.copy(fontFeatureSettings = "tnum"), color = c.textPrimary)
                IntroOdometer({ pos() + 1f }, 1, Nf.type.titleLarge.copy(fontFeatureSettings = "tnum"), c.textPrimary, spoken = "${page + 1}")
                Text(" / 0${Pages.size}", style = Nf.type.label, color = c.textSecondary, modifier = Modifier.padding(bottom = Space.s1))
            }
            Spacer(Modifier.width(Space.s4))
            RouteIndicator(pos, Modifier.weight(1f).height(Space.s6))
            if (asking) {
                Spacer(Modifier.width(Space.s2))
                TextLink("Plus tard", color = c.actionAccent, onClick = onLater)
            }
        }
        Spacer(Modifier.height(Space.s2))
        val (label, action) = when {
            page == 1 && location == Ask.TO_ASK -> "Autoriser la localisation" to onAskLocation
            page == 3 && notifications == Ask.TO_ASK -> "Activer les notifications" to onAskNotifications
            page == Pages.lastIndex -> "Commencer" to onDone
            else -> "Suivant" to onNext
        }
        PillButton(label, Modifier.fillMaxWidth(), kind = PillKind.ACTION, height = Target.field, trailingArrow = true, onClick = action)
    }
}

/**
 * Indicateur « trajectoire » : 4 étapes sur une route pointillée ; ce qui est parcouru devient plein, une pilule
 * (le véhicule) s'étire entre deux étapes pendant le geste. Lu dans le dessin : aucune recomposition.
 */
@Composable
private fun RouteIndicator(pos: () -> Float, modifier: Modifier) {
    val c = Nf.colors
    val ink = c.textPrimary; val idle = c.borderControl
    Canvas(modifier.clearAndSetSemantics { }) {
        val n = Pages.size
        val dot = IntroDot.toPx()
        val pad = dot * 4f
        val y = size.height / 2
        fun x(t: Float) = pad + (size.width - 2 * pad) * t / (n - 1)
        val p = pos()
        // route pointillée (à venir)
        var xx = x(0f)
        while (xx <= x((n - 1).toFloat())) { if (xx > x(p)) drawCircle(idle, dot * 0.7f, Offset(xx, y)); xx += dot * 3.2f }
        // parcouru : plein
        drawLine(ink, Offset(x(0f), y), Offset(x(p), y), dot * 1.2f, StrokeCap.Round)
        for (k in 0 until n) {
            val done = k <= p + 0.01f
            drawCircle(if (done) ink else idle, dot * 1.6f, Offset(x(k.toFloat()), y))
        }
        // pilule qui s'étire (tête en avance, queue en retard)
        val a = floor(p); val f = p - a
        val head = x(a + (1f - (1f - f) * (1f - f)))
        val tail = x(a + f * f)
        val h = dot * 5f
        drawRoundRect(ink, Offset(minOf(head, tail) - h / 2, y - h / 2),
            androidx.compose.ui.geometry.Size(abs(head - tail) + h, h), CornerRadius(h / 2))
        drawCircle(c.background, dot * 0.9f, Offset(head, y))
    }
}
