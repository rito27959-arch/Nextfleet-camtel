// FICHIER GÉNÉRÉ — NE PAS MODIFIER À LA MAIN.
// Source : design-system/directions/haute-tension/*.tokens.json (W3C DTCG 2025.10)
// Régénérer : node design-system/scripts/generer.mjs
@file:Suppress("unused", "MemberVisibilityCanBePrivate")

package cm.camtel.nextfleet.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Couleurs sémantiques d'un thème (une propriété par jeton color.*). */
@Immutable
data class NfColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSunken: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val separator: Color,
    val borderControl: Color,
    /** Anneau de focus (le citron sur crème ne fait que 1,05:1). */
    val focus: Color,
    val actionAccent: Color,
    val actionAccentPressed: Color,
    val actionOnAccent: Color,
    val actionAccentContainer: Color,
    val actionOnAccentContainer: Color,
    val statusSuccessContent: Color,
    val statusSuccessContainer: Color,
    val statusSuccessOnContainer: Color,
    val statusWarningContent: Color,
    /** Mandarine en aplat ; texte en encre. */
    val statusWarningContainer: Color,
    val statusWarningOnContainer: Color,
    val statusDangerContent: Color,
    val statusDangerContainer: Color,
    val statusDangerOnContainer: Color,
    val statusInfoContent: Color,
    val statusInfoContainer: Color,
    val statusInfoOnContainer: Color,
    val inverseSurface: Color,
    val inverseText: Color,
    val inverseAccent: Color,
    val scrim: Color,
    val shadow: Color,
    val materialGlass: Color,
    val mapLand: Color,
    val mapWater: Color,
    val mapRoad: Color,
    val mapLabel: Color,
    val mapRoute: Color,
    val mapVehicle: Color,
    val mapVehicleOutline: Color,
    val mapGeofence: Color,
    /** Nuit forcée, quel que soit le thème. */
    val drivingBackground: Color,
    val drivingSurface: Color,
    val drivingText: Color,
    val drivingTextSecondary: Color,
    /** Pilule d’action de conduite (aplat). */
    val drivingAction: Color,
    val drivingOnAction: Color,
    /** La seule surface citron de l’écran : l’instruction. */
    val drivingHighlight: Color,
    val drivingOnHighlight: Color,
    val drivingMapLand: Color,
    val drivingMapRoute: Color,
    /** Aplat d’action. Jamais porteur de texte sur crème. */
    val expressiveMandarine: Color,
    val expressiveOnMandarine: Color,
    /** Une seule surface citron par écran. */
    val expressiveCitron: Color,
    val expressiveOnCitron: Color,
    /** Aplat secondaire (bon carburant, « ! »). */
    val expressiveRose: Color,
    val expressiveOnRose: Color,
    /** Aplat de tuile. */
    val expressiveIndigo: Color,
    val expressiveOnIndigo: Color,
)

/** Ombre DTCG. [elevation] est une approximation (flou / 2) pour les API Compose qui n'acceptent qu'une élévation. */
@Immutable
data class NfShadow(val color: Color, val offsetX: Dp, val offsetY: Dp, val blur: Dp, val spread: Dp) {
    val elevation: Dp get() = blur / 2
}

/** Sens d'un statut : jamais la couleur seule — une forme (chemin SVG 24×24) et un libellé. */
@Immutable
data class NfStatusMeta(val key: String, val label: String, val shape: String, val glyph: String, val svgPath: String)

/** Valeurs qui dépendent du thème clair/sombre. */
@Immutable
data class NfThemeValues(
    val colors: NfColors,
    val elevation0: NfShadow,
    val elevation1: NfShadow,
    val elevation2: NfShadow,
    val elevation3: NfShadow,
    val materialGlassOpacity: Float,
)

object NfTokens {
    /** Direction artistique d'origine des valeurs. */
    const val DIRECTION: String = "haute-tension"
    /** Vrai tant que la direction est le thème de démonstration provisoire. */
    const val PROVISOIRE: Boolean = false

    val Light: NfThemeValues = NfThemeValues(
        colors = NfColors(
            background = Color(0xFFFBF4E8),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFFFFFFF),
            surfaceSunken = Color(0xFFF2E8D6),
            textPrimary = Color(0xFF17120E),
            textSecondary = Color(0xFF5E554C),
            textTertiary = Color(0xFF6A6056),
            separator = Color(0x1F17120E),
            borderControl = Color(0xFF5E554C),
            focus = Color(0xFF3A1FD1),
            actionAccent = Color(0xFF3A1FD1),
            actionAccentPressed = Color(0xFF2A12A8),
            actionOnAccent = Color(0xFFFFFFFF),
            actionAccentContainer = Color(0xFFE4DEFF),
            actionOnAccentContainer = Color(0xFF120A3D),
            statusSuccessContent = Color(0xFF127D61),
            statusSuccessContainer = Color(0xFFB2E8AD),
            statusSuccessOnContainer = Color(0xFF17120E),
            statusWarningContent = Color(0xFF3F2101),
            statusWarningContainer = Color(0xFFFF5A1F),
            statusWarningOnContainer = Color(0xFF17120E),
            statusDangerContent = Color(0xFFC41E3A),
            statusDangerContainer = Color(0xFFF3B9CE),
            statusDangerOnContainer = Color(0xFF17120E),
            statusInfoContent = Color(0xFF3A1FD1),
            statusInfoContainer = Color(0xFFB5BAF5),
            statusInfoOnContainer = Color(0xFF17120E),
            inverseSurface = Color(0xFF17120E),
            inverseText = Color(0xFFFBF4E8),
            inverseAccent = Color(0xFFA99CFF),
            scrim = Color(0x8017120E),
            shadow = Color(0x1A17120E),
            materialGlass = Color(0xFFFFFFFF),
            mapLand = Color(0xFFECE8FF),
            mapWater = Color(0xFFBFE6F0),
            mapRoad = Color(0xFFFFFFFF),
            mapLabel = Color(0xFF5E554C),
            mapRoute = Color(0xFF3A1FD1),
            mapVehicle = Color(0xFF17120E),
            mapVehicleOutline = Color(0xFFFFFFFF),
            mapGeofence = Color(0xFFC41E3A),
            drivingBackground = Color(0xFF120A3D),
            drivingSurface = Color(0xFF1B104B),
            drivingText = Color(0xFFFBF4E8),
            drivingTextSecondary = Color(0xFFA99CFF),
            drivingAction = Color(0xFFFF8048),
            drivingOnAction = Color(0xFF17120E),
            drivingHighlight = Color(0xFFE3FF3B),
            drivingOnHighlight = Color(0xFF17120E),
            drivingMapLand = Color(0xFF2A1C8A),
            drivingMapRoute = Color(0xFFE3FF3B),
            expressiveMandarine = Color(0xFFFF5A1F),
            expressiveOnMandarine = Color(0xFF17120E),
            expressiveCitron = Color(0xFFE3FF3B),
            expressiveOnCitron = Color(0xFF17120E),
            expressiveRose = Color(0xFFFFB3D9),
            expressiveOnRose = Color(0xFF17120E),
            expressiveIndigo = Color(0xFF3A1FD1),
            expressiveOnIndigo = Color(0xFFFFFFFF),
        ),
        elevation0 = NfShadow(color = Color(0x1A17120E), offsetX = 0.dp, offsetY = 0.dp, blur = 0.dp, spread = 0.dp),
        elevation1 = NfShadow(color = Color(0x1A17120E), offsetX = 0.dp, offsetY = 1.dp, blur = 2.dp, spread = 0.dp),
        elevation2 = NfShadow(color = Color(0x1A17120E), offsetX = 0.dp, offsetY = 6.dp, blur = 16.dp, spread = 0.dp),
        elevation3 = NfShadow(color = Color(0x1A17120E), offsetX = 0.dp, offsetY = 16.dp, blur = 40.dp, spread = 0.dp),
        materialGlassOpacity = 1f,
    )

    val Dark: NfThemeValues = NfThemeValues(
        colors = NfColors(
            background = Color(0xFF17120E),
            surface = Color(0xFF221B16),
            surfaceElevated = Color(0xFF2D251F),
            surfaceSunken = Color(0xFF0E0B08),
            textPrimary = Color(0xFFFBF4E8),
            textSecondary = Color(0xFFCFC4B6),
            textTertiary = Color(0xFFA3978A),
            separator = Color(0x24FBF4E8),
            borderControl = Color(0xFFA3978A),
            focus = Color(0xFFE3FF3B),
            actionAccent = Color(0xFFA99CFF),
            actionAccentPressed = Color(0xFFC9C0FF),
            actionOnAccent = Color(0xFF17120E),
            actionAccentContainer = Color(0xFF3A1FD1),
            actionOnAccentContainer = Color(0xFFFFFFFF),
            statusSuccessContent = Color(0xFF74ECBA),
            statusSuccessContainer = Color(0xFF1E4E42),
            statusSuccessOnContainer = Color(0xFFFBF4E8),
            statusWarningContent = Color(0xFFFEB37A),
            statusWarningContainer = Color(0xFF733C12),
            statusWarningOnContainer = Color(0xFFFBF4E8),
            statusDangerContent = Color(0xFFF66D7B),
            statusDangerContainer = Color(0xFF44071C),
            statusDangerOnContainer = Color(0xFFFBF4E8),
            statusInfoContent = Color(0xFFA097F4),
            statusInfoContainer = Color(0xFF352980),
            statusInfoOnContainer = Color(0xFFFBF4E8),
            inverseSurface = Color(0xFFFBF4E8),
            inverseText = Color(0xFF17120E),
            inverseAccent = Color(0xFF3A1FD1),
            scrim = Color(0x99000000),
            shadow = Color(0x80000000),
            materialGlass = Color(0xFF221B16),
            mapLand = Color(0xFF1F1838),
            mapWater = Color(0xFF12304A),
            mapRoad = Color(0xFF3A3058),
            mapLabel = Color(0xFFCFC4B6),
            mapRoute = Color(0xFFA99CFF),
            mapVehicle = Color(0xFFFBF4E8),
            mapVehicleOutline = Color(0xFF17120E),
            mapGeofence = Color(0xFFF66D7B),
            drivingBackground = Color(0xFF120A3D),
            drivingSurface = Color(0xFF1B104B),
            drivingText = Color(0xFFFBF4E8),
            drivingTextSecondary = Color(0xFFA99CFF),
            drivingAction = Color(0xFFFF8048),
            drivingOnAction = Color(0xFF17120E),
            drivingHighlight = Color(0xFFE3FF3B),
            drivingOnHighlight = Color(0xFF17120E),
            drivingMapLand = Color(0xFF2A1C8A),
            drivingMapRoute = Color(0xFFE3FF3B),
            expressiveMandarine = Color(0xFFFF5A1F),
            expressiveOnMandarine = Color(0xFF17120E),
            expressiveCitron = Color(0xFFE3FF3B),
            expressiveOnCitron = Color(0xFF17120E),
            expressiveRose = Color(0xFFFFB3D9),
            expressiveOnRose = Color(0xFF17120E),
            expressiveIndigo = Color(0xFF3A1FD1),
            expressiveOnIndigo = Color(0xFFFFFFFF),
        ),
        elevation0 = NfShadow(color = Color(0x80000000), offsetX = 0.dp, offsetY = 0.dp, blur = 0.dp, spread = 0.dp),
        elevation1 = NfShadow(color = Color(0x80000000), offsetX = 0.dp, offsetY = 1.dp, blur = 2.dp, spread = 0.dp),
        elevation2 = NfShadow(color = Color(0x80000000), offsetX = 0.dp, offsetY = 6.dp, blur = 16.dp, spread = 0.dp),
        elevation3 = NfShadow(color = Color(0x80000000), offsetX = 0.dp, offsetY = 16.dp, blur = 40.dp, spread = 0.dp),
        materialGlassOpacity = 1f,
    )

    object Space {
        val s0: Dp = 0.dp
        val s1: Dp = 4.dp
        val s2: Dp = 8.dp
        val s3: Dp = 12.dp
        val s4: Dp = 16.dp
        val s5: Dp = 20.dp
        val s6: Dp = 24.dp
        val s8: Dp = 32.dp
        val s10: Dp = 40.dp
        val s12: Dp = 48.dp
        val s16: Dp = 64.dp
    }
    object Radius {
        val none: Dp = 0.dp
        val sm: Dp = 8.dp
        val md: Dp = 14.dp
        /** Rayon de la direction (20). */
        val lg: Dp = 20.dp
        /** Rayon de la direction (30). */
        val xl: Dp = 30.dp
        /** Rayon de la direction (38). */
        val xxl: Dp = 38.dp
        /** Pilules (actions). */
        val full: Dp = 999.dp
        object Tile {
            val topStart: Dp = 28.dp
            val topEnd: Dp = 28.dp
            val bottomEnd: Dp = 80.dp
            val bottomStart: Dp = 28.dp
        }
    }
    object Size {
        object Target {
            /** Cible minimale (≥ 48 dp). */
            val standard: Dp = 48.dp
            /** Actions de mission (64 à 80 dp). */
            val field: Dp = 64.dp
            /** Pilules de conduite (76 dp). */
            val driving: Dp = 76.dp
        }
        object Icon {
            val sm: Dp = 16.dp
            val md: Dp = 20.dp
            val lg: Dp = 24.dp
            val xl: Dp = 32.dp
        }
        object Border {
            val hairline: Dp = 1.dp
            val focus: Dp = 3.dp
        }
    }
    object Material {
        object Glass {
            /** Pas de verre dans cette direction (aplats mats). */
            val blur: Dp = 0.dp
        }
    }
    object Motion {
        object Duration {
            const val instant: Int = 90
            const val short: Int = 160
            const val medium: Int = 280
            const val long: Int = 450
            /** Compteurs qui « roulent ». */
            const val extraLong: Int = 700
        }
        object Spring {
            object Standard {
                const val dampingRatio: Float = 0.8f
                const val stiffness: Float = 380f
            }
            object Gentle {
                const val dampingRatio: Float = 0.8f
                const val stiffness: Float = 200f
            }
            object Snappy {
                const val dampingRatio: Float = 0.8f
                const val stiffness: Float = 1400f
            }
        }
        object Easing {
            val standard: CubicBezierEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
            val decelerate: CubicBezierEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
            val accelerate: CubicBezierEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
            val emphasized: CubicBezierEasing = CubicBezierEasing(0.3f, 0f, 0f, 1f)
        }
    }
    object Font {
        object Weight {
            val regular: FontWeight = FontWeight(400)
            val medium: FontWeight = FontWeight(500)
            val semibold: FontWeight = FontWeight(600)
            val bold: FontWeight = FontWeight(700)
            val extrabold: FontWeight = FontWeight(800)
        }
    }

    object Status {
        val success: NfStatusMeta = NfStatusMeta(key = "success", label = "Conforme", shape = "cercle", glyph = "●", svgPath = "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z")
        val warning: NfStatusMeta = NfStatusMeta(key = "warning", label = "Attention", shape = "losange", glyph = "◆", svgPath = "M12 1L23 12L12 23L1 12z")
        val danger: NfStatusMeta = NfStatusMeta(key = "danger", label = "Alerte", shape = "triangle", glyph = "▲", svgPath = "M12 2L23 21H1z")
        val info: NfStatusMeta = NfStatusMeta(key = "info", label = "Information", shape = "carré", glyph = "■", svgPath = "M4 4H20V20H4z")
        val all: List<NfStatusMeta> = listOf(success, warning, danger, info)
    }

    /** Accès par nom de jeton (diagnostic, tests, outils). */
    fun colorByName(colors: NfColors, name: String): Color? = when (name) {
        "color.background" -> colors.background
        "color.surface" -> colors.surface
        "color.surface-elevated" -> colors.surfaceElevated
        "color.surface-sunken" -> colors.surfaceSunken
        "color.text.primary" -> colors.textPrimary
        "color.text.secondary" -> colors.textSecondary
        "color.text.tertiary" -> colors.textTertiary
        "color.separator" -> colors.separator
        "color.border.control" -> colors.borderControl
        "color.focus" -> colors.focus
        "color.action.accent" -> colors.actionAccent
        "color.action.accent-pressed" -> colors.actionAccentPressed
        "color.action.on-accent" -> colors.actionOnAccent
        "color.action.accent-container" -> colors.actionAccentContainer
        "color.action.on-accent-container" -> colors.actionOnAccentContainer
        "color.status.success.content" -> colors.statusSuccessContent
        "color.status.success.container" -> colors.statusSuccessContainer
        "color.status.success.on-container" -> colors.statusSuccessOnContainer
        "color.status.warning.content" -> colors.statusWarningContent
        "color.status.warning.container" -> colors.statusWarningContainer
        "color.status.warning.on-container" -> colors.statusWarningOnContainer
        "color.status.danger.content" -> colors.statusDangerContent
        "color.status.danger.container" -> colors.statusDangerContainer
        "color.status.danger.on-container" -> colors.statusDangerOnContainer
        "color.status.info.content" -> colors.statusInfoContent
        "color.status.info.container" -> colors.statusInfoContainer
        "color.status.info.on-container" -> colors.statusInfoOnContainer
        "color.inverse.surface" -> colors.inverseSurface
        "color.inverse.text" -> colors.inverseText
        "color.inverse.accent" -> colors.inverseAccent
        "color.scrim" -> colors.scrim
        "color.shadow" -> colors.shadow
        "color.material.glass" -> colors.materialGlass
        "color.map.land" -> colors.mapLand
        "color.map.water" -> colors.mapWater
        "color.map.road" -> colors.mapRoad
        "color.map.label" -> colors.mapLabel
        "color.map.route" -> colors.mapRoute
        "color.map.vehicle" -> colors.mapVehicle
        "color.map.vehicle-outline" -> colors.mapVehicleOutline
        "color.map.geofence" -> colors.mapGeofence
        "color.driving.background" -> colors.drivingBackground
        "color.driving.surface" -> colors.drivingSurface
        "color.driving.text" -> colors.drivingText
        "color.driving.text-secondary" -> colors.drivingTextSecondary
        "color.driving.action" -> colors.drivingAction
        "color.driving.on-action" -> colors.drivingOnAction
        "color.driving.highlight" -> colors.drivingHighlight
        "color.driving.on-highlight" -> colors.drivingOnHighlight
        "color.driving.map-land" -> colors.drivingMapLand
        "color.driving.map-route" -> colors.drivingMapRoute
        "color.expressive.mandarine" -> colors.expressiveMandarine
        "color.expressive.on-mandarine" -> colors.expressiveOnMandarine
        "color.expressive.citron" -> colors.expressiveCitron
        "color.expressive.on-citron" -> colors.expressiveOnCitron
        "color.expressive.rose" -> colors.expressiveRose
        "color.expressive.on-rose" -> colors.expressiveOnRose
        "color.expressive.indigo" -> colors.expressiveIndigo
        "color.expressive.on-indigo" -> colors.expressiveOnIndigo
        else -> null
    }

    val colorNames: List<String> = listOf(
        "color.background",
        "color.surface",
        "color.surface-elevated",
        "color.surface-sunken",
        "color.text.primary",
        "color.text.secondary",
        "color.text.tertiary",
        "color.separator",
        "color.border.control",
        "color.focus",
        "color.action.accent",
        "color.action.accent-pressed",
        "color.action.on-accent",
        "color.action.accent-container",
        "color.action.on-accent-container",
        "color.status.success.content",
        "color.status.success.container",
        "color.status.success.on-container",
        "color.status.warning.content",
        "color.status.warning.container",
        "color.status.warning.on-container",
        "color.status.danger.content",
        "color.status.danger.container",
        "color.status.danger.on-container",
        "color.status.info.content",
        "color.status.info.container",
        "color.status.info.on-container",
        "color.inverse.surface",
        "color.inverse.text",
        "color.inverse.accent",
        "color.scrim",
        "color.shadow",
        "color.material.glass",
        "color.map.land",
        "color.map.water",
        "color.map.road",
        "color.map.label",
        "color.map.route",
        "color.map.vehicle",
        "color.map.vehicle-outline",
        "color.map.geofence",
        "color.driving.background",
        "color.driving.surface",
        "color.driving.text",
        "color.driving.text-secondary",
        "color.driving.action",
        "color.driving.on-action",
        "color.driving.highlight",
        "color.driving.on-highlight",
        "color.driving.map-land",
        "color.driving.map-route",
        "color.expressive.mandarine",
        "color.expressive.on-mandarine",
        "color.expressive.citron",
        "color.expressive.on-citron",
        "color.expressive.rose",
        "color.expressive.on-rose",
        "color.expressive.indigo",
        "color.expressive.on-indigo",
    )
}
