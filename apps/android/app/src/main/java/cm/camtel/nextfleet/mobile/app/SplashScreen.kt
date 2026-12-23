package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lancement « Haute tension » : la trajectoire se trace et devient l'icône N-trajet (chorégraphie de 1,2 s, poster
 * tenu jusqu'à 1,85 s, puis la main passe à la prise en main).
 *
 *  0 ms     image IDENTIQUE à l'écran système Android 12+ (avant-plan de l'icône adaptative sur disque indigo de 160 dp)
 *           et au fond de fenêtre Android 8–11 : aucun saut au passage système → Compose.
 *  60 ms    le disque se déploie en ressort (amortissement 0,8) jusqu'à la tuile héros, à la place exacte de la tuile de
 *           la prise en main ; le grand coin (haut droit) reste concentrique à l'anneau, comme sur l'icône.
 *  60–240   le petit N s'efface dans le mouvement, le point de départ mandarine reste et grandit ;
 *  140–700  le N se retrace en POINTILLÉS (GPS éteint), 21 points en ressort ;
 *  680 ms   l'anneau citron d'arrivée s'ouvre ;
 *  760–1160 les points fusionnent en trait plein jusqu'à l'anneau : le N-trajet est soudé (le poster finit sur l'icône) ;
 *  520 ms   « Nex » puis « Fleet » montent de leur masque (Bricolage condensé 96 sp) ; 900 ms l'accroche ;
 *  1060 ms  le logo officiel CAMTEL arrive sur sa tuile blanche (fondu + translation, jamais déformé).
 *
 * Aucune action sur cette vue : la mandarine n'y est que le point de départ du glyphe (couleur de l'icône validée).
 * Animations réduites (ou conduite) : poster final fixe, rendu à 600 ms. Tout est lu au dessin : aucune recomposition
 * par image, aucun flou.
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val c = Nf.colors
    val motion = motionOn()
    val s = if (motion) 0f else 1f
    val grow = remember { Animatable(s) }
    val small = remember { Animatable(1f - s) }
    val start = remember { Animatable(s) }
    val dotted = remember { Animatable(s) }
    val ring = remember { Animatable(s) }
    val solid = remember { Animatable(s) }
    val nex = remember { Animatable(s) }
    val fleet = remember { Animatable(s) }
    val tag = remember { Animatable(s) }
    val brand = remember { Animatable(s) }
    LaunchedEffect(Unit) {
        if (!motion) { delay(600); onDone(); return@LaunchedEffect }
        launch { delay(60); grow.animateTo(1f, spring(NfTokens.Motion.Spring.Gentle.dampingRatio, NfTokens.Motion.Spring.Gentle.stiffness)) }
        launch { delay(60); small.animateTo(0f, tween(180, easing = NfTokens.Motion.Easing.accelerate)) }
        launch { delay(140); start.animateTo(1f, NfMotion.standard()) }
        launch { delay(140); dotted.animateTo(1f, tween(560, easing = LinearEasing)) }
        launch { delay(680); ring.animateTo(1f, tween(NfTokens.Motion.Duration.long, easing = LinearEasing)) }
        launch { delay(760); solid.animateTo(1f, tween(400, easing = NfTokens.Motion.Easing.emphasized)) }
        launch { delay(520); nex.animateTo(1f, NfMotion.standard()) }
        launch { delay(610); fleet.animateTo(1f, NfMotion.standard()) }
        launch { delay(900); tag.animateTo(1f, NfMotion.standard()) }
        launch { delay(1060); brand.animateTo(1f, NfMotion.gentle()) }
        delay(1850)
        onDone()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.background)
            .semantics { contentDescription = "NexFleet, une solution CAMTEL. La flotte CAMTEL, en mouvement." },
    ) {
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val g = introGeom(maxWidth, maxHeight, top, bottom)
        val compact = maxHeight < 760.dp
        val word = if (compact) Nf.type.display else Nf.type.displayLarge
        val indigo = c.expressiveIndigo
        val cream = NfTokens.Light.colors.background      // trait de l'icône : crème constante (palette papier.creme)
        val citron = c.expressiveCitron; val mandarine = c.expressiveMandarine

        // la tuile et le glyphe : du disque de l'écran système à la tuile héros, le N se retrace puis se soude
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val t = grow.value
            val tc = t.coerceIn(0f, 1f)
            val center = Offset(size.width / 2, size.height / 2)
            // écran système : disque de 160 dp, avant-plan 108 → 240 dp, glyphe translaté (8,956 ; 9,3959) × 0,087977
            val k = 240.dp.toPx() / 108f
            val o0 = center + Offset((-54f + 8.9560f) * k, (-54f + 9.3959f) * k)
            val s0 = 0.087977f * k
            val disc = Rect(center - Offset(80.dp.toPx(), 80.dp.toPx()), androidx.compose.ui.geometry.Size(160.dp.toPx(), 160.dp.toPx()))
            // tuile héros : anneau concentrique au grand coin (80 dp), N haut de 62 % de la tuile
            val to = Rect(g.left.toPx(), g.top.toPx(), (g.left + g.width).toPx(), g.bottom.toPx())
            val (small28, big80) = tileRadii()
            val s1 = to.height * 0.62f / 406f
            val ringAt = Offset(to.right - big80, to.top + big80)
            val o1 = ringAt - NTrajet.ring * s1
            val r = lerpRect(disc, to, t)
            val round = 80.dp.toPx()
            drawPath(tilePath(r, lerp(round, small28, tc), lerp(round, big80, tc), lerp(round, small28, tc), lerp(round, small28, tc)), indigo)
            val o = Offset(lerp(o0.x, o1.x, t), lerp(o0.y, o1.y, t))
            val sc = lerp(s0, s1, t)
            // le N d'origine (complet) s'efface ; le nouveau se retrace en pointillés puis se soude
            drawNTrajet(o, sc, cream, citron, mandarine, alpha = small.value, start = 0f)
            drawNTrajet(o, sc, cream, citron, mandarine, dotted = dotted.value, solid = solid.value,
                start = maxOf(start.value, small.value), ring = maxOf(ring.value, small.value))
        }

        // mot-symbole et promesse
        Column(Modifier.offset(y = g.bottom + Space.s4).padding(horizontal = Space.s6)) {
            // les deux lignes du mot-symbole se serrent (interligne d'affiche), l'accroche garde son air
            Column(verticalArrangement = Arrangement.spacedBy(-Space.s6)) {
                RiseText("Nex", word, c.textPrimary, { nex.value })
                RiseText("Fleet", word, c.textPrimary, { fleet.value })
            }
            Spacer(Modifier.height(Space.s3))
            Text("La flotte CAMTEL, en mouvement.", style = Nf.type.bodyLarge, color = c.textSecondary,
                modifier = Modifier.graphicsLayer { alpha = tag.value.coerceIn(0f, 1f); translationY = (1f - tag.value) * 12.dp.toPx() })
        }

        // logo officiel CAMTEL, sur sa tuile blanche (fondu + translation uniquement)
        Row(
            Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(Space.s6)
                .graphicsLayer { alpha = brand.value.coerceIn(0f, 1f); translationY = (1f - brand.value) * 24.dp.toPx() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            CamtelLogo(Target.field)
            Column {
                Text("Une solution CAMTEL", style = Nf.type.label, color = c.textPrimary)
                Text("Gestion de flotte · Business Unit Transport", style = Nf.type.caption, color = c.textSecondary)
            }
        }
    }
}
