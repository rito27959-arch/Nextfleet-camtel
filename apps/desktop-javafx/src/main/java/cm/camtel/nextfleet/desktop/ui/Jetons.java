package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.designsystem.NfJetons;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

/**
 * Pont entre le code Java et le design system « Haute tension » (design-system/build/javafx).
 *
 * <p>Le Java n'écrit jamais une couleur : il nomme un jeton. Pour le CSS (styles en ligne, traits d'icônes), on passe
 * la variable « looked-up » ({@code -nf-color-…}) ; pour le dessin sur Canvas (fond de carte, traînées), on lit la
 * valeur du jeton dans {@link NfJetons.Couleur} selon le thème actif de la scène.
 */
public final class Jetons {

    private Jetons() { }

    // ---------------------------------------------------------------- variables CSS (couleurs sémantiques)

    public static final String TEXTE = "-nf-color-text-primary";
    public static final String TEXTE_2 = "-nf-color-text-secondary";
    public static final String TEXTE_3 = "-nf-color-text-tertiary";
    public static final String ACCENT = "-nf-color-action-accent";
    public static final String SUR_ACCENT = "-nf-color-action-on-accent";
    public static final String SUR_ACCENT_CONTENEUR = "-nf-color-action-on-accent-container";
    public static final String INVERSE_TEXTE = "-nf-color-inverse-text";
    public static final String SUCCES = "-nf-color-status-success-content";
    public static final String ATTENTION = "-nf-color-status-warning-content";
    public static final String DANGER = "-nf-color-status-danger-content";
    public static final String INFO = "-nf-color-status-info-content";
    public static final String SUR_INDIGO = "-nf-color-expressive-on-indigo";
    public static final String SUR_APLAT = "-nf-color-expressive-on-citron";

    // ---------------------------------------------------------------- thème

    /** Vrai si la scène du nœud est en thème sombre (classe {@code dark} sur la racine). */
    public static boolean sombre(Node n) {
        if (n == null || n.getScene() == null) return false;
        Parent root = n.getScene().getRoot();
        return root != null && root.getStyleClass().contains(NfJetons.CLASSE_SOMBRE);
    }

    /** Valeur d'un jeton de couleur pour le thème actif du nœud (dessin Canvas uniquement). */
    public static Color couleur(NfJetons.Couleur c, Node contexte) {
        return c.valeur(sombre(contexte));
    }

    // ---------------------------------------------------------------- statuts : forme + libellé (● ◆ ▲ ■)

    /** Ton d'interface (« ok », « warning », « danger », « info », « neutral ») → statut du design system. */
    public static NfJetons.Statut statut(String ton) {
        return switch (ton == null ? "" : ton) {
            case "ok", "success", "good" -> NfJetons.Statut.SUCCESS;
            case "warning", "warn", "soon" -> NfJetons.Statut.WARNING;
            case "danger", "bad", "critical" -> NfJetons.Statut.DANGER;
            case "info" -> NfJetons.Statut.INFO;
            default -> null;
        };
    }

    /**
     * Forme de statut (cercle, losange, triangle, carré) dessinée depuis le chemin SVG du jeton ; la couleur vient du
     * CSS ({@code .nf-forme.nf-statut-…}). Ton neutre : anneau creux.
     */
    public static Region forme(String ton, double taille) {
        NfJetons.Statut s = statut(ton);
        Region r = new Region();
        SVGPath p = new SVGPath();
        p.setContent(s == null ? "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 7a5 5 0 1 1 0 10a5 5 0 1 1 0-10z" : s.cheminSvg);
        p.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        r.setShape(p);
        r.setScaleShape(true);
        r.setMinSize(taille, taille);
        r.setPrefSize(taille, taille);
        r.setMaxSize(taille, taille);
        r.getStyleClass().addAll("nf-forme", s == null ? "nf-statut-neutral" : s.classeCss());
        return r;
    }

    /** Glyphe texte du statut (● ◆ ▲ ■), pour les libellés courts et l'accessibilité. */
    public static String glyphe(String ton) {
        NfJetons.Statut s = statut(ton);
        return s == null ? "○" : s.glyphe;
    }

    /** Puce de statut : conteneur + forme + libellé (jamais la couleur seule). */
    public static Label puce(String libelle, String ton) {
        Label l = new Label(libelle, forme(ton, 10));
        NfJetons.Statut s = statut(ton);
        l.getStyleClass().addAll("pill", "pill-" + (ton == null ? "neutral" : ton), s == null ? "nf-statut-neutral" : s.classeCss());
        l.setGraphicTextGap(7);
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.setAccessibleText("Statut : " + libelle);
        return l;
    }
}
