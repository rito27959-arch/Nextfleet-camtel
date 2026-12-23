// FICHIER GÉNÉRÉ — NE PAS MODIFIER À LA MAIN.
// Source : design-system/directions/haute-tension/*.tokens.json (W3C DTCG 2025.10)
// Régénérer : node design-system/scripts/generer.mjs
@file:Suppress("unused")

package cm.camtel.nextfleet.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Familles de polices. Par défaut : les polices OFL embarquées (res/font générées, R du module designsystem).
 */
@Immutable
data class NfFonts(
    val text: FontFamily = FontFamily(Font(R.font.nf_inter_regular, FontWeight(400)), Font(R.font.nf_inter_medium, FontWeight(500)), Font(R.font.nf_inter_semibold, FontWeight(600)), Font(R.font.nf_inter_bold, FontWeight(700))),
    val display: FontFamily = FontFamily(Font(R.font.nf_bricolage_condensed_bold, FontWeight(700)), Font(R.font.nf_bricolage_condensed_extrabold, FontWeight(800))),
    val mono: FontFamily = FontFamily.Monospace,
)

/** Tous les styles typographiques NexFleet (échelle + styles spéciaux : chiffres tabulaires, plaques, conduite). */
@Immutable
data class NfTextStyles(
    /** Affiche, chiffre de tuile. */
    val displayLarge: TextStyle,
    val display: TextStyle,
    /** Titre éditorial (« Lundi matin, 07:42 »). */
    val headline: TextStyle,
    val titleLarge: TextStyle,
    val title: TextStyle,
    val bodyLarge: TextStyle,
    /** Corps : Inter 500. */
    val body: TextStyle,
    /** Étiquette : Inter 700. */
    val label: TextStyle,
    val caption: TextStyle,
    /** Chiffres tabulaires (montants, kilométrages). */
    val numeric: TextStyle,
    /** Plaques d’immatriculation. */
    val plate: TextStyle,
    /** Instruction de conduite. */
    val driving: TextStyle,
    /** Chiffre héros d’une tuile (bento). */
    val hero: TextStyle,
    /** Vitesse en conduite (Bricolage condensé). */
    val speed: TextStyle,
)

fun nfTextStyles(fonts: NfFonts = NfFonts()): NfTextStyles = NfTextStyles(
    displayLarge = TextStyle(fontFamily = fonts.display, fontSize = 96.sp, lineHeight = 105.6.sp, fontWeight = FontWeight(800), letterSpacing = -2.sp),
    display = TextStyle(fontFamily = fonts.display, fontSize = 72.sp, lineHeight = 79.2.sp, fontWeight = FontWeight(800), letterSpacing = -1.5.sp),
    headline = TextStyle(fontFamily = fonts.display, fontSize = 46.sp, lineHeight = 50.6.sp, fontWeight = FontWeight(700), letterSpacing = -1.sp),
    titleLarge = TextStyle(fontFamily = fonts.display, fontSize = 30.sp, lineHeight = 34.5.sp, fontWeight = FontWeight(700), letterSpacing = -0.5.sp),
    title = TextStyle(fontFamily = fonts.text, fontSize = 22.sp, lineHeight = 27.94.sp, fontWeight = FontWeight(700), letterSpacing = -0.2.sp),
    bodyLarge = TextStyle(fontFamily = fonts.text, fontSize = 17.sp, lineHeight = 24.99.sp, fontWeight = FontWeight(500), letterSpacing = 0.sp),
    body = TextStyle(fontFamily = fonts.text, fontSize = 15.sp, lineHeight = 22.05.sp, fontWeight = FontWeight(500), letterSpacing = 0.sp),
    label = TextStyle(fontFamily = fonts.text, fontSize = 14.sp, lineHeight = 18.06.sp, fontWeight = FontWeight(700), letterSpacing = 0.1.sp),
    caption = TextStyle(fontFamily = fonts.text, fontSize = 13.sp, lineHeight = 17.94.sp, fontWeight = FontWeight(500), letterSpacing = 0.1.sp),
    numeric = TextStyle(fontFamily = fonts.text, fontSize = 17.sp, lineHeight = 23.97.sp, fontWeight = FontWeight(600), letterSpacing = 0.sp, fontFeatureSettings = "tnum, lnum"),
    plate = TextStyle(fontFamily = fonts.mono, fontSize = 18.sp, lineHeight = 23.94.sp, fontWeight = FontWeight(700), letterSpacing = 1.sp),
    driving = TextStyle(fontFamily = fonts.display, fontSize = 34.sp, lineHeight = 38.08.sp, fontWeight = FontWeight(800), letterSpacing = -0.5.sp),
    hero = TextStyle(fontFamily = fonts.display, fontSize = 96.sp, lineHeight = 105.6.sp, fontWeight = FontWeight(800), letterSpacing = -2.sp, fontFeatureSettings = "tnum, lnum"),
    speed = TextStyle(fontFamily = fonts.display, fontSize = 150.sp, lineHeight = 165.sp, fontWeight = FontWeight(800), letterSpacing = -4.sp, fontFeatureSettings = "tnum, lnum"),
)

/** Typography Material 3 alimentée par les styles NexFleet. */
fun nfTypography(s: NfTextStyles = nfTextStyles()): Typography = Typography(
    displayLarge = s.displayLarge,
    displayMedium = s.display,
    displaySmall = s.headline,
    headlineLarge = s.headline,
    headlineMedium = s.titleLarge,
    headlineSmall = s.titleLarge,
    titleLarge = s.titleLarge,
    titleMedium = s.title,
    titleSmall = s.label,
    bodyLarge = s.bodyLarge,
    bodyMedium = s.body,
    bodySmall = s.caption,
    labelLarge = s.label,
    labelMedium = s.label,
    labelSmall = s.caption,
)

/** Formes Material 3 alimentées par les rayons. */
val NfShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(NfTokens.Radius.sm),
    small = RoundedCornerShape(NfTokens.Radius.md),
    medium = RoundedCornerShape(NfTokens.Radius.lg),
    large = RoundedCornerShape(NfTokens.Radius.xl),
    extraLarge = RoundedCornerShape(NfTokens.Radius.xxl),
)

fun nfLightColorScheme(c: NfColors = NfTokens.Light.colors): ColorScheme = lightColorScheme(
    primary = c.actionAccent,
    onPrimary = c.actionOnAccent,
    primaryContainer = c.actionAccentContainer,
    onPrimaryContainer = c.actionOnAccentContainer,
    inversePrimary = c.inverseAccent,
    secondary = c.textSecondary,
    onSecondary = c.surface,
    secondaryContainer = c.surfaceSunken,
    onSecondaryContainer = c.textPrimary,
    tertiary = c.statusInfoContent,
    onTertiary = c.surface,
    tertiaryContainer = c.statusInfoContainer,
    onTertiaryContainer = c.statusInfoOnContainer,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceSunken,
    onSurfaceVariant = c.textSecondary,
    surfaceTint = c.actionAccent,
    inverseSurface = c.inverseSurface,
    inverseOnSurface = c.inverseText,
    error = c.statusDangerContent,
    onError = c.surface,
    errorContainer = c.statusDangerContainer,
    onErrorContainer = c.statusDangerOnContainer,
    outline = c.borderControl,
    outlineVariant = c.separator,
    scrim = c.scrim,
    surfaceBright = c.surfaceElevated,
    surfaceDim = c.surfaceSunken,
    surfaceContainerLowest = c.surface,
    surfaceContainerLow = c.background,
    surfaceContainer = c.surface,
    surfaceContainerHigh = c.surfaceElevated,
    surfaceContainerHighest = c.surfaceSunken,
)

fun nfDarkColorScheme(c: NfColors = NfTokens.Dark.colors): ColorScheme = darkColorScheme(
    primary = c.actionAccent,
    onPrimary = c.actionOnAccent,
    primaryContainer = c.actionAccentContainer,
    onPrimaryContainer = c.actionOnAccentContainer,
    inversePrimary = c.inverseAccent,
    secondary = c.textSecondary,
    onSecondary = c.surface,
    secondaryContainer = c.surfaceSunken,
    onSecondaryContainer = c.textPrimary,
    tertiary = c.statusInfoContent,
    onTertiary = c.surface,
    tertiaryContainer = c.statusInfoContainer,
    onTertiaryContainer = c.statusInfoOnContainer,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceSunken,
    onSurfaceVariant = c.textSecondary,
    surfaceTint = c.actionAccent,
    inverseSurface = c.inverseSurface,
    inverseOnSurface = c.inverseText,
    error = c.statusDangerContent,
    onError = c.surface,
    errorContainer = c.statusDangerContainer,
    onErrorContainer = c.statusDangerOnContainer,
    outline = c.borderControl,
    outlineVariant = c.separator,
    scrim = c.scrim,
    surfaceBright = c.surfaceElevated,
    surfaceDim = c.surfaceSunken,
    surfaceContainerLowest = c.surface,
    surfaceContainerLow = c.background,
    surfaceContainer = c.surface,
    surfaceContainerHigh = c.surfaceElevated,
    surfaceContainerHighest = c.surfaceSunken,
)

val LocalNfTheme = staticCompositionLocalOf { NfTokens.Light }
val LocalNfTextStyles = staticCompositionLocalOf { nfTextStyles() }

/** Thème NexFleet : MaterialTheme (couleurs, typographie, formes) + valeurs étendues (statuts, carte, conduite, verre). */
@Composable
fun NfTheme(
    dark: Boolean = isSystemInDarkTheme(),
    fonts: NfFonts = NfFonts(),
    content: @Composable () -> Unit,
) {
    val values = if (dark) NfTokens.Dark else NfTokens.Light
    val styles = nfTextStyles(fonts)
    CompositionLocalProvider(LocalNfTheme provides values, LocalNfTextStyles provides styles) {
        MaterialTheme(
            colorScheme = if (dark) nfDarkColorScheme(values.colors) else nfLightColorScheme(values.colors),
            typography = nfTypography(styles),
            shapes = NfShapes,
            content = content,
        )
    }
}

/** Accès courts depuis une composable : Nf.colors.textPrimary, Nf.type.plate… */
object Nf {
    val colors: NfColors
        @Composable @ReadOnlyComposable get() = LocalNfTheme.current.colors
    val values: NfThemeValues
        @Composable @ReadOnlyComposable get() = LocalNfTheme.current
    val type: NfTextStyles
        @Composable @ReadOnlyComposable get() = LocalNfTextStyles.current
}

/** Forme du statut en Path Compose (repère 24×24). */
fun NfStatusMeta.toPath(): Path = PathParser().parsePathString(svgPath).toPath()
