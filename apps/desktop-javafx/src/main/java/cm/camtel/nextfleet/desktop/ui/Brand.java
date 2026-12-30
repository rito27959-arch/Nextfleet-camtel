package cm.camtel.nextfleet.desktop.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.io.InputStream;

/**
 * Marques affichées par l'application.
 *
 * <p><b>NexFleet</b> : mot-symbole typographique (Bricolage Grotesque condensé, « Fleet » à l'accent), aucun dessin.
 *
 * <p><b>CAMTEL</b> : seul le fichier officiel du projet ({@code resources/…/brand/camtel-logo.png}) est affiché, jamais
 * redessiné ni recoloré. Sur fond sombre, il est posé sur une pastille claire. La direction « Haute tension » n'emploie
 * aucune couleur de la charte CAMTEL : seul le logo porte la marque.
 */
public final class Brand {

    private Brand() { }

    private static final String DIR = "/cm/camtel/nextfleet/desktop/brand/";

    /**
     * Icône d'application « N-trajet » validée (design-system/icone/source/nexfleet-icone.svg), redessinée à l'identique en
     * formes JavaFX sur sa grille 1024 : tuile indigo au grand coin concentrique à l'anneau, trait crème du N, départ
     * mandarine (point plein), arrivée citron (anneau). Couleurs par classes CSS (jetons). Sans tuile : le glyphe seul, pour
     * un fond déjà indigo (lancement, connexion).
     */
    public static Node icone(double taille, boolean tuile) {
        javafx.scene.Group g = new javafx.scene.Group();
        if (tuile) {
            javafx.scene.shape.SVGPath t = new javafx.scene.shape.SVGPath();
            t.setContent("M224,64 H682 A278,278 0 0 1 960,342 V800 A160,160 0 0 1 800,960 H224 A160,160 0 0 1 64,800 V224 A160,160 0 0 1 224,64 Z");
            t.getStyleClass().add("brand-icone-tuile");
            g.getChildren().add(t);
        }
        javafx.scene.shape.SVGPath trajet = new javafx.scene.shape.SVGPath();
        trajet.setContent("M346,708 V302 L682,708 V478");
        trajet.setStrokeWidth(128);
        trajet.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        trajet.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        trajet.getStyleClass().add("brand-icone-trajet");
        javafx.scene.shape.Circle arrivee = new javafx.scene.shape.Circle(682, 342, 72);
        arrivee.setStrokeWidth(64);
        arrivee.getStyleClass().add("brand-icone-arrivee");
        javafx.scene.shape.Circle depart = new javafx.scene.shape.Circle(346, 708, 70);
        depart.getStyleClass().add("brand-icone-depart");
        // cadre invisible : grille 1024 entière avec la tuile ; sans tuile, la boîte du glyphe (trait de 128 compris),
        // pour que {@code taille} soit la hauteur visible du glyphe
        double x0 = tuile ? 0 : 262, y0 = tuile ? 0 : 226, w = tuile ? 1024 : 516, h = tuile ? 1024 : 560;
        javafx.scene.shape.Rectangle cadre = new javafx.scene.shape.Rectangle(x0, y0, w, h);
        cadre.setFill(null);
        cadre.setStroke(null);
        g.getChildren().add(0, cadre);
        g.getChildren().addAll(trajet, arrivee, depart);
        double k = taille / h;
        g.getTransforms().addAll(new javafx.scene.transform.Scale(k, k, 0, 0), new javafx.scene.transform.Translate(-x0, -y0));
        g.setManaged(false);
        javafx.scene.layout.Pane p = new javafx.scene.layout.Pane(g);
        p.setMinSize(w * k, h * k);
        p.setPrefSize(w * k, h * k);
        p.setMaxSize(w * k, h * k);
        p.getStyleClass().add("brand-icone");
        p.setAccessibleText("NexFleet");
        return p;
    }

    /** Icône et mot-symbole côte à côte (barre de navigation, connexion, dialogues). */
    public static Node lockup(String cls, double taille, boolean tuile) {
        Node ic = icone(taille, tuile);
        HBox h = new HBox(10, ic, wordmark(cls));
        h.setAlignment(Pos.CENTER_LEFT);
        h.setMinWidth(Region.USE_PREF_SIZE);
        return h;
    }

    /** Mot-symbole « NexFleet » ; {@code cls} : classe de taille (brand-wordmark-sm, -md, -xl). */
    public static Node wordmark(String cls) {
        Label nex = Ui.label("Nex", "brand-nex");
        Label fleet = Ui.label("Fleet", "brand-fleet");
        HBox h = new HBox(0, nex, fleet);
        h.setAlignment(Pos.BASELINE_LEFT);
        h.getStyleClass().addAll("brand-wordmark", cls);
        h.setAccessibleText("NexFleet");
        h.setMinWidth(Region.USE_PREF_SIZE);
        return h;
    }

    /**
     * Logo officiel CAMTEL ; sur pastille claire si {@code onPlate} (fonds sombres ou colorés). À défaut de fichier,
     * le mot « CAMTEL » en texte (pas un dessin du logo).
     */
    public static Node camtelLogo(double height, boolean onPlate) {
        // image rééchantillonnée à la taille d'affichage (×2 pour les écrans haute densité) : un simple
        // redimensionnement de l'ImageView crénèle fortement ce logo fin
        Image img = load("camtel-logo.png", Math.ceil(height * 2));
        if (img != null) {
            ImageView v = new ImageView(img);
            v.setPreserveRatio(true);
            v.setSmooth(true);
            v.setFitHeight(height);
            v.setAccessibleText("CAMTEL");
            if (!onPlate) return v;
            StackPane tile = new StackPane(v);
            tile.getStyleClass().add("camtel-logo-tile");
            double pad = Math.max(4, Math.round(height * 0.14));
            tile.setPadding(new javafx.geometry.Insets(pad));
            tile.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            return tile;
        }
        Label word = Ui.label("CAMTEL", "camtel-wordmark");
        word.setAccessibleText("CAMTEL");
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
