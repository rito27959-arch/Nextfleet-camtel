// FICHIER GÉNÉRÉ — NE PAS MODIFIER À LA MAIN.
// Source : design-system/directions/haute-tension/*.tokens.json (W3C DTCG 2025.10)
// Régénérer : node design-system/scripts/generer.mjs
package cm.camtel.nextfleet.designsystem;

import javafx.animation.Interpolator;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** Jetons NexFleet pour le code JavaFX (ce que le CSS JavaFX ne peut pas porter : dimensions, mouvement, statuts). */
public final class NfJetons {
    private NfJetons() {}

    public static final String DIRECTION = "haute-tension";
    public static final boolean PROVISOIRE = false;
    /** Classe CSS à ajouter à la racine de la scène pour le thème sombre. */
    public static final String CLASSE_SOMBRE = "dark";

    public static final double SPACE_0 = 0;
    public static final double SPACE_1 = 4;
    public static final double SPACE_2 = 8;
    public static final double SPACE_3 = 12;
    public static final double SPACE_4 = 16;
    public static final double SPACE_5 = 20;
    public static final double SPACE_6 = 24;
    public static final double SPACE_8 = 32;
    public static final double SPACE_10 = 40;
    public static final double SPACE_12 = 48;
    public static final double SPACE_16 = 64;
    public static final double RADIUS_NONE = 0;
    public static final double RADIUS_SM = 8;
    public static final double RADIUS_MD = 14;
    public static final double RADIUS_LG = 20;
    public static final double RADIUS_XL = 30;
    public static final double RADIUS_XXL = 38;
    public static final double RADIUS_FULL = 999;
    public static final double RADIUS_TILE_TOP_START = 28;
    public static final double RADIUS_TILE_TOP_END = 28;
    public static final double RADIUS_TILE_BOTTOM_END = 80;
    public static final double RADIUS_TILE_BOTTOM_START = 28;
    public static final double SIZE_TARGET_STANDARD = 48;
    public static final double SIZE_TARGET_FIELD = 64;
    public static final double SIZE_TARGET_DRIVING = 76;
    public static final double SIZE_ICON_SM = 16;
    public static final double SIZE_ICON_MD = 20;
    public static final double SIZE_ICON_LG = 24;
    public static final double SIZE_ICON_XL = 32;
    public static final double SIZE_BORDER_HAIRLINE = 1;
    public static final double SIZE_BORDER_FOCUS = 3;
    public static final double MATERIAL_GLASS_BLUR = 0;
    public static final Duration MOTION_DURATION_INSTANT = Duration.millis(90);
    public static final Duration MOTION_DURATION_SHORT = Duration.millis(160);
    public static final Duration MOTION_DURATION_MEDIUM = Duration.millis(280);
    public static final Duration MOTION_DURATION_LONG = Duration.millis(450);
    public static final Duration MOTION_DURATION_EXTRA_LONG = Duration.millis(700);
    public static final double MOTION_SPRING_STANDARD_DAMPING_RATIO = 0.8;
    public static final double MOTION_SPRING_STANDARD_STIFFNESS = 380;
    public static final double MOTION_SPRING_GENTLE_DAMPING_RATIO = 0.8;
    public static final double MOTION_SPRING_GENTLE_STIFFNESS = 200;
    public static final double MOTION_SPRING_SNAPPY_DAMPING_RATIO = 0.8;
    public static final double MOTION_SPRING_SNAPPY_STIFFNESS = 1400;
    public static final Interpolator MOTION_EASING_STANDARD = Interpolator.SPLINE(0.2, 0, 0, 1);
    public static final Interpolator MOTION_EASING_DECELERATE = Interpolator.SPLINE(0.05, 0.7, 0.1, 1);
    public static final Interpolator MOTION_EASING_ACCELERATE = Interpolator.SPLINE(0.3, 0, 0.8, 0.15);
    public static final Interpolator MOTION_EASING_EMPHASIZED = Interpolator.SPLINE(0.3, 0, 0, 1);
    public static final int FONT_WEIGHT_REGULAR = 400;
    public static final int FONT_WEIGHT_MEDIUM = 500;
    public static final int FONT_WEIGHT_SEMIBOLD = 600;
    public static final int FONT_WEIGHT_BOLD = 700;
    public static final int FONT_WEIGHT_EXTRABOLD = 800;

    /** Polices embarquées (dossier polices/ à côté des feuilles ; aussi déclarées en @font-face dans nexfleet-jetons.css). */
    public static final String[] POLICES = { "nf_inter_regular.ttf", "nf_inter_medium.ttf", "nf_inter_semibold.ttf", "nf_inter_bold.ttf", "nf_bricolage_condensed_bold.ttf", "nf_bricolage_condensed_extrabold.ttf" };

    public static final double MATERIAL_GLASS_OPACITY_CLAIR = 1;
    public static final double MATERIAL_GLASS_OPACITY_SOMBRE = 1;

    /** Statut : forme (chemin SVG 24×24) + libellé ; la couleur n'est qu'un renfort. */
    public enum Statut {
        SUCCESS("success", "Conforme", "cercle", "●", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z"),
        WARNING("warning", "Attention", "losange", "◆", "M12 1L23 12L12 23L1 12z"),
        DANGER("danger", "Alerte", "triangle", "▲", "M12 2L23 21H1z"),
        INFO("info", "Information", "carré", "■", "M4 4H20V20H4z");

        public final String cle, libelle, forme, glyphe, cheminSvg;
        Statut(String cle, String libelle, String forme, String glyphe, String cheminSvg) {
            this.cle = cle; this.libelle = libelle; this.forme = forme; this.glyphe = glyphe; this.cheminSvg = cheminSvg;
        }
        /** Classe CSS de la puce (voir nexfleet-composants.css). */
        public String classeCss() { return "nf-statut-" + cle; }
    }

    /** Couleurs sémantiques : nom de jeton, variable CSS, valeurs claire et sombre. */
    public enum Couleur {
        BACKGROUND("color.background", "-nf-color-background", "#FBF4E8", "#17120E"),
        SURFACE("color.surface", "-nf-color-surface", "#FFFFFF", "#221B16"),
        SURFACE_ELEVATED("color.surface-elevated", "-nf-color-surface-elevated", "#FFFFFF", "#2D251F"),
        SURFACE_SUNKEN("color.surface-sunken", "-nf-color-surface-sunken", "#F2E8D6", "#0E0B08"),
        TEXT_PRIMARY("color.text.primary", "-nf-color-text-primary", "#17120E", "#FBF4E8"),
        TEXT_SECONDARY("color.text.secondary", "-nf-color-text-secondary", "#5E554C", "#CFC4B6"),
        TEXT_TERTIARY("color.text.tertiary", "-nf-color-text-tertiary", "#6A6056", "#A3978A"),
        SEPARATOR("color.separator", "-nf-color-separator", "#17120E1F", "#FBF4E824"),
        BORDER_CONTROL("color.border.control", "-nf-color-border-control", "#5E554C", "#A3978A"),
        FOCUS("color.focus", "-nf-color-focus", "#3A1FD1", "#E3FF3B"),
        ACTION_ACCENT("color.action.accent", "-nf-color-action-accent", "#3A1FD1", "#A99CFF"),
        ACTION_ACCENT_PRESSED("color.action.accent-pressed", "-nf-color-action-accent-pressed", "#2A12A8", "#C9C0FF"),
        ACTION_ON_ACCENT("color.action.on-accent", "-nf-color-action-on-accent", "#FFFFFF", "#17120E"),
        ACTION_ACCENT_CONTAINER("color.action.accent-container", "-nf-color-action-accent-container", "#E4DEFF", "#3A1FD1"),
        ACTION_ON_ACCENT_CONTAINER("color.action.on-accent-container", "-nf-color-action-on-accent-container", "#120A3D", "#FFFFFF"),
        STATUS_SUCCESS_CONTENT("color.status.success.content", "-nf-color-status-success-content", "#127D61", "#74ECBA"),
        STATUS_SUCCESS_CONTAINER("color.status.success.container", "-nf-color-status-success-container", "#B2E8AD", "#1E4E42"),
        STATUS_SUCCESS_ON_CONTAINER("color.status.success.on-container", "-nf-color-status-success-on-container", "#17120E", "#FBF4E8"),
        STATUS_WARNING_CONTENT("color.status.warning.content", "-nf-color-status-warning-content", "#3F2101", "#FEB37A"),
        STATUS_WARNING_CONTAINER("color.status.warning.container", "-nf-color-status-warning-container", "#FF5A1F", "#733C12"),
        STATUS_WARNING_ON_CONTAINER("color.status.warning.on-container", "-nf-color-status-warning-on-container", "#17120E", "#FBF4E8"),
        STATUS_DANGER_CONTENT("color.status.danger.content", "-nf-color-status-danger-content", "#C41E3A", "#F66D7B"),
        STATUS_DANGER_CONTAINER("color.status.danger.container", "-nf-color-status-danger-container", "#F3B9CE", "#44071C"),
        STATUS_DANGER_ON_CONTAINER("color.status.danger.on-container", "-nf-color-status-danger-on-container", "#17120E", "#FBF4E8"),
        STATUS_INFO_CONTENT("color.status.info.content", "-nf-color-status-info-content", "#3A1FD1", "#A097F4"),
        STATUS_INFO_CONTAINER("color.status.info.container", "-nf-color-status-info-container", "#B5BAF5", "#352980"),
        STATUS_INFO_ON_CONTAINER("color.status.info.on-container", "-nf-color-status-info-on-container", "#17120E", "#FBF4E8"),
        INVERSE_SURFACE("color.inverse.surface", "-nf-color-inverse-surface", "#17120E", "#FBF4E8"),
        INVERSE_TEXT("color.inverse.text", "-nf-color-inverse-text", "#FBF4E8", "#17120E"),
        INVERSE_ACCENT("color.inverse.accent", "-nf-color-inverse-accent", "#A99CFF", "#3A1FD1"),
        SCRIM("color.scrim", "-nf-color-scrim", "#17120E80", "#00000099"),
        SHADOW("color.shadow", "-nf-color-shadow", "#17120E1A", "#00000080"),
        MATERIAL_GLASS("color.material.glass", "-nf-color-material-glass", "#FFFFFF", "#221B16"),
        MAP_LAND("color.map.land", "-nf-color-map-land", "#ECE8FF", "#1F1838"),
        MAP_WATER("color.map.water", "-nf-color-map-water", "#BFE6F0", "#12304A"),
        MAP_ROAD("color.map.road", "-nf-color-map-road", "#FFFFFF", "#3A3058"),
        MAP_LABEL("color.map.label", "-nf-color-map-label", "#5E554C", "#CFC4B6"),
        MAP_ROUTE("color.map.route", "-nf-color-map-route", "#3A1FD1", "#A99CFF"),
        MAP_VEHICLE("color.map.vehicle", "-nf-color-map-vehicle", "#17120E", "#FBF4E8"),
        MAP_VEHICLE_OUTLINE("color.map.vehicle-outline", "-nf-color-map-vehicle-outline", "#FFFFFF", "#17120E"),
        MAP_GEOFENCE("color.map.geofence", "-nf-color-map-geofence", "#C41E3A", "#F66D7B"),
        DRIVING_BACKGROUND("color.driving.background", "-nf-color-driving-background", "#120A3D", "#120A3D"),
        DRIVING_SURFACE("color.driving.surface", "-nf-color-driving-surface", "#1B104B", "#1B104B"),
        DRIVING_TEXT("color.driving.text", "-nf-color-driving-text", "#FBF4E8", "#FBF4E8"),
        DRIVING_TEXT_SECONDARY("color.driving.text-secondary", "-nf-color-driving-text-secondary", "#A99CFF", "#A99CFF"),
        DRIVING_ACTION("color.driving.action", "-nf-color-driving-action", "#FF8048", "#FF8048"),
        DRIVING_ON_ACTION("color.driving.on-action", "-nf-color-driving-on-action", "#17120E", "#17120E"),
        DRIVING_HIGHLIGHT("color.driving.highlight", "-nf-color-driving-highlight", "#E3FF3B", "#E3FF3B"),
        DRIVING_ON_HIGHLIGHT("color.driving.on-highlight", "-nf-color-driving-on-highlight", "#17120E", "#17120E"),
        DRIVING_MAP_LAND("color.driving.map-land", "-nf-color-driving-map-land", "#2A1C8A", "#2A1C8A"),
        DRIVING_MAP_ROUTE("color.driving.map-route", "-nf-color-driving-map-route", "#E3FF3B", "#E3FF3B"),
        EXPRESSIVE_MANDARINE("color.expressive.mandarine", "-nf-color-expressive-mandarine", "#FF5A1F", "#FF5A1F"),
        EXPRESSIVE_ON_MANDARINE("color.expressive.on-mandarine", "-nf-color-expressive-on-mandarine", "#17120E", "#17120E"),
        EXPRESSIVE_CITRON("color.expressive.citron", "-nf-color-expressive-citron", "#E3FF3B", "#E3FF3B"),
        EXPRESSIVE_ON_CITRON("color.expressive.on-citron", "-nf-color-expressive-on-citron", "#17120E", "#17120E"),
        EXPRESSIVE_ROSE("color.expressive.rose", "-nf-color-expressive-rose", "#FFB3D9", "#FFB3D9"),
        EXPRESSIVE_ON_ROSE("color.expressive.on-rose", "-nf-color-expressive-on-rose", "#17120E", "#17120E"),
        EXPRESSIVE_INDIGO("color.expressive.indigo", "-nf-color-expressive-indigo", "#3A1FD1", "#3A1FD1"),
        EXPRESSIVE_ON_INDIGO("color.expressive.on-indigo", "-nf-color-expressive-on-indigo", "#FFFFFF", "#FFFFFF");

        public final String jeton, variableCss, clair, sombre;
        Couleur(String jeton, String variableCss, String clair, String sombre) {
            this.jeton = jeton; this.variableCss = variableCss; this.clair = clair; this.sombre = sombre;
        }
        public Color valeur(boolean sombreActif) { return Color.web(sombreActif ? sombre : clair); }
    }
}
