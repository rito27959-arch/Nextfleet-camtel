package cm.camtel.nextfleet.mobile.ui

import androidx.compose.ui.graphics.toArgb
import cm.camtel.nextfleet.designsystem.NfTokens

/**
 * Pont vers les écrans Java hérités (Vues Android : contrôle, panne, papiers, mot de passe, pièce jointe) : les
 * couleurs de [Ui] viennent des jetons GÉNÉRÉS du design system (thème clair), jamais de valeurs écrites à la main.
 */
object NfLegacy {
    private val c = NfTokens.Light.colors
    @JvmField val BACKGROUND = c.background.toArgb()
    @JvmField val SURFACE = c.surface.toArgb()
    @JvmField val SUNKEN = c.surfaceSunken.toArgb()
    @JvmField val TEXT = c.textPrimary.toArgb()
    @JvmField val MUTED = c.textSecondary.toArgb()
    @JvmField val TERTIARY = c.textTertiary.toArgb()
    @JvmField val SEPARATOR = c.separator.toArgb()
    @JvmField val ACCENT = c.actionAccent.toArgb()
    @JvmField val ON_ACCENT = c.actionOnAccent.toArgb()
    @JvmField val ACCENT_CONTAINER = c.actionAccentContainer.toArgb()
    @JvmField val ON_ACCENT_CONTAINER = c.actionOnAccentContainer.toArgb()
    @JvmField val DANGER = c.statusDangerContent.toArgb()
    @JvmField val WARNING = c.statusWarningContent.toArgb()
    @JvmField val WARNING_CONTAINER = c.statusWarningContainer.toArgb()
    @JvmField val WARNING_ON_CONTAINER = c.statusWarningOnContainer.toArgb()
    @JvmField val SUCCESS = c.statusSuccessContent.toArgb()
    @JvmField val INFO = c.statusInfoContent.toArgb()
    @JvmField val NIGHT = c.drivingBackground.toArgb()
    @JvmField val INVERSE = c.inverseSurface.toArgb()
    @JvmField val INVERSE_TEXT = c.inverseText.toArgb()
    @JvmField val SCRIM = c.scrim.toArgb()
    @JvmField val MANDARINE = c.expressiveMandarine.toArgb()
    @JvmField val ON_MANDARINE = c.expressiveOnMandarine.toArgb()
}
