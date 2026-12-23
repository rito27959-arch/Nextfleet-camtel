package cm.camtel.nextfleet.mobile.app

import android.app.Activity
import android.content.Context
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import cm.camtel.nextfleet.designsystem.NfTheme
import cm.camtel.nextfleet.designsystem.NfTokens
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.ZoneId

/*
 * Thème NexFleet, direction « 03 · Haute tension ». Toutes les valeurs viennent du design system GÉNÉRÉ
 * (module :designsystem → design-system/build/android) : aucune couleur ni taille n'est écrite ici ni dans les écrans.
 *  - clair / sombre hors conduite : « Auto » suit l'heure de Douala (clair de 6 h à 18 h 30), ou choix manuel (Profil) ;
 *  - conduite : « Nuit » forcée (jetons color.driving.*), quel que soit le thème, et aucune animation ;
 *  - « réduire les animations » (réglage Android) coupe ressorts, compteurs qui roulent et fonds animés.
 */

val DOUALA: ZoneId = ZoneId.of("Africa/Douala")

enum class ThemeChoice(val label: String, val detail: String) {
    AUTO("Auto", "Clair de 6 h à 18 h 30, sombre ensuite"),
    CLAIR("Clair", "Papier crème, toute la journée"),
    SOMBRE("Sombre", "Encre, toute la journée"),
}

/** « Auto » : clair de 6 h 00 à 18 h 29, sombre le reste du temps. */
fun autoDark(now: LocalTime): Boolean = now.isBefore(LocalTime.of(6, 0)) || !now.isBefore(LocalTime.of(18, 30))

/** Choix d'apparence, mémorisé sur l'appareil (préférences « nexfleet-ui », clé « theme »). */
@Stable
class ThemeState(initial: ThemeChoice, private val save: (ThemeChoice) -> Unit) {
    var choice by mutableStateOf(initial)
        private set

    fun select(c: ThemeChoice) {
        choice = c
        save(c)
    }

    companion object {
        fun load(ctx: Context): ThemeState {
            val prefs = ctx.getSharedPreferences("nexfleet-ui", Context.MODE_PRIVATE)
            val c = ThemeChoice.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeChoice.AUTO
            return ThemeState(c) { prefs.edit().putString("theme", it.name).apply() }
        }
    }
}

val LocalThemeState = staticCompositionLocalOf { ThemeState(ThemeChoice.AUTO) {} }
/** Vrai sur l'écran de conduite : palette Nuit, cibles de 76 dp, aucune animation. */
val LocalDriving = staticCompositionLocalOf { false }
/** Vrai si l'utilisateur a demandé de réduire les animations (ou en recette, pour des captures stables). */
val LocalReduceMotion = staticCompositionLocalOf { false }
/** Thème effectivement affiché (sombre ?) — utile aux rares dessins qui choisissent une variante. */
val LocalDark = staticCompositionLocalOf { false }

@Composable
fun NexFleetTheme(state: ThemeState, forceDark: Boolean? = null, clock: () -> LocalTime = { LocalTime.now(DOUALA) }, content: @Composable () -> Unit) {
    var now by remember { mutableStateOf(clock()) }
    LaunchedEffect(state.choice) {
        while (state.choice == ThemeChoice.AUTO) { delay(60_000); now = clock() }
    }
    val dark = forceDark ?: when (state.choice) {
        ThemeChoice.AUTO -> autoDark(now)
        ThemeChoice.CLAIR -> false
        ThemeChoice.SOMBRE -> true
    }
    NfTheme(dark = dark) {
        CompositionLocalProvider(LocalThemeState provides state, LocalDark provides dark,
            LocalReduceMotion provides (LocalReduceMotion.current || !motionEnabled())) {
            SystemBars(lightIcons = dark)
            content()
        }
    }
}

/** Icônes de la barre d'état claires sur fond sombre (encre, Nuit), foncées sur papier crème. */
@Composable
fun SystemBars(lightIcons: Boolean) {
    val view = LocalView.current
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    if (view.isInEditMode) return
    SideEffect {
        val c = WindowCompat.getInsetsController(activity.window, view)
        c.isAppearanceLightStatusBars = !lightIcons
        c.isAppearanceLightNavigationBars = !lightIcons
    }
}

/** Les animations système sont-elles actives ? (réglage d'accessibilité « Supprimer les animations ») */
fun motionEnabled(): Boolean = android.animation.ValueAnimator.areAnimatorsEnabled()

/**
 * Texte de conduite : Inter 700 à la taille du jeton title-large (30 sp). Le contrat impose au moins 24 px en conduite
 * (tailleConduiteMinPx) : AUCUN texte de l'écran de conduite n'est plus petit.
 */
val NfDrivingText: androidx.compose.ui.text.TextStyle
    @Composable get() = cm.camtel.nextfleet.designsystem.Nf.type.title.copy(
        fontSize = cm.camtel.nextfleet.designsystem.Nf.type.titleLarge.fontSize,
        lineHeight = cm.camtel.nextfleet.designsystem.Nf.type.titleLarge.lineHeight)

/** Le mouvement est-il permis ici ? Jamais en conduite, jamais si « réduire les animations ». */
@Composable
fun motionOn(): Boolean = !LocalDriving.current && !LocalReduceMotion.current

/** Ressorts de la direction (amortissement 0,8), coupés net quand le mouvement n'est pas permis. */
object NfMotion {
    fun <T> standard(): FiniteAnimationSpec<T> =
        spring(NfTokens.Motion.Spring.Standard.dampingRatio, NfTokens.Motion.Spring.Standard.stiffness)

    fun <T> gentle(): FiniteAnimationSpec<T> =
        spring(NfTokens.Motion.Spring.Gentle.dampingRatio, NfTokens.Motion.Spring.Gentle.stiffness)

    fun <T> snappy(): FiniteAnimationSpec<T> =
        spring(NfTokens.Motion.Spring.Snappy.dampingRatio, NfTokens.Motion.Spring.Snappy.stiffness)

    /** Compteurs qui « roulent » : durée extra-longue, courbe « emphasized ». */
    fun <T> roll(): FiniteAnimationSpec<T> = tween(NfTokens.Motion.Duration.extraLong, easing = NfTokens.Motion.Easing.emphasized)

    fun <T> fade(): FiniteAnimationSpec<T> = tween(NfTokens.Motion.Duration.medium, easing = NfTokens.Motion.Easing.standard)
}

/** Spécification de mouvement filtrée : [spec] si le mouvement est permis, sinon instantané. */
@Composable
fun <T> nfSpec(spec: FiniteAnimationSpec<T> = NfMotion.standard()): AnimationSpec<T> = if (motionOn()) spec else snap()
