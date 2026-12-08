package cm.camtel.nextfleet.desktop.ui;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;

import java.io.InputStream;

/**
 * Identité CAMTEL — point unique pour les couleurs dessinées en Java (les jetons CSS vivent dans nextfleet.css,
 * section « CHARTE CAMTEL ») et pour l'emplacement du logo officiel.
 *
 * <p>Le bleu est une <b>estimation</b> faite à partir de supports publics : aucune valeur officielle (hex, police)
 * n'est publiée par CAMTEL. Pour l'aligner sur la charte réelle, modifier ces constantes et le bloc de jetons CSS.
 *
 * <p>Le logo CAMTEL n'est jamais redessiné : on charge le fichier officiel déposé dans
 * {@code resources/cm/camtel/nextfleet/desktop/brand/} ({@code camtel-logo.png} sur fond clair,
 * {@code camtel-logo-blanc.png} sur fond sombre). Tant qu'il est absent, un simple mot « CAMTEL » en texte le remplace.
 */
public final class Brand {

    private Brand() { }

    /** Bleu CAMTEL estimé (boutons, sélection). */
    public static final Color BLUE = Color.web("#0057B8");
    /** Bleu vif (survol, dégradés). */
    public static final Color BLUE_BRIGHT = Color.web("#1F7AE0");
    /** Cyan OFFICIEL CAMTEL, relevé sur le logo publié sur camtel.cm (#00AEEF). */
    public static final Color SKY = Color.web("#00AEEF");
    /** Bleu nuit profond (barre latérale, écrans de marque). */
    public static final Color DEEP = Color.web("#0B2447");
    /** Encre (le plus sombre). */
    public static final Color INK = Color.web("#061830");

    /** Dégradé de signature : encre → bleu CAMTEL, en CSS. */
    public static final String HERO_GRADIENT =
            "linear-gradient(from 0% 0% to 100% 100%, #061830 0%, #0B2447 38%, #0047A0 78%, #0B6BD3 100%)";

    private static final String DIR = "/cm/camtel/nextfleet/desktop/brand/";

    /** Logo officiel CAMTEL s'il a été déposé, sinon le mot « CAMTEL » (texte, pas un dessin du logo). */
    public static Node camtelLogo(double height, boolean onDark) {
        // image rééchantillonnée à la taille d'affichage (×2 pour les écrans haute densité) : un simple
        // redimensionnement de l'ImageView crénèle fortement ce logo fin
        double px = Math.ceil(height * 2);
        Image img = load(onDark ? "camtel-logo-blanc.png" : "camtel-logo.png", px);
        if (img == null && onDark) img = load("camtel-logo.png", px);
        if (img != null) {
            ImageView v = new ImageView(img);
            v.setPreserveRatio(true);
            v.setSmooth(true);
            v.setFitHeight(height);
            v.setAccessibleText("CAMTEL");
            if (!onDark || load("camtel-logo-blanc.png", 0) != null) return v;
            // logo officiel (cyan et gris) posé sur une pastille blanche quand le fond est sombre : jamais recoloré
            javafx.scene.layout.StackPane tile = new javafx.scene.layout.StackPane(v);
            tile.getStyleClass().add("camtel-logo-tile");
            double pad = Math.max(4, height * 0.14);
            tile.setStyle("-fx-padding: " + pad + "; -fx-background-radius: " + (height * 0.32) + ";");
            tile.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
            return tile;
        }
        Label word = new Label("CAMTEL");
        word.getStyleClass().addAll("camtel-wordmark", onDark ? "on-dark" : "on-light");
        word.setStyle("-fx-font-size: " + Math.round(height * 0.62) + "px;");
        return word;
    }

    /** Vrai lorsque le fichier officiel est présent dans l'application. */
    public static boolean hasOfficialLogo() {
        return Brand.class.getResource(DIR + "camtel-logo.png") != null;
    }

    private static Image load(String name, double size) {
        try (InputStream in = Brand.class.getResourceAsStream(DIR + name)) {
            if (in == null) return null;
            Image i = size > 0 ? new Image(in, size, size, true, true) : new Image(in);
            return i.isError() ? null : i;
        } catch (Exception e) {
            return null;
        }
    }
}
