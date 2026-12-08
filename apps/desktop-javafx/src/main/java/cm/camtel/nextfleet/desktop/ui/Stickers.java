package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.Animation;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * Autocollants NexFleet envoyés depuis Android (« :nf:sticker:CODE ») : même liste, affichés en grand, avec un léger
 * battement. Le texte brut n'est jamais montré à l'utilisateur.
 */
public final class Stickers {

    public static final String PREFIX = ":nf:sticker:";

    private record S(String code, String emoji, String label, String c1, String c2) { }

    private static final S[] ALL = {
            new S("en-route", "🚙", "En route", "#5CC8FF", "#0057B8"),
            new S("arrive", "✅", "Arrivé", "#6CF0A8", "#12A15A"),
            new S("plein", "⛽", "Plein fait", "#FFC46B", "#E8692A"),
            new S("panne", "🛠️", "Panne", "#FF8A80", "#D32F2F"),
            new S("recu", "👍", "Bien reçu", "#8FD3FF", "#1A6FD6"),
            new S("position", "📍", "Je suis ici", "#FF9EB5", "#D6336C"),
            new S("retard", "⏱️", "En retard", "#FFE082", "#F59E0B"),
            new S("merci", "🙏", "Merci", "#C4B5FD", "#6D28D9"),
    };

    private Stickers() { }

    private static S of(String body) {
        if (body == null || !body.startsWith(PREFIX)) return null;
        String code = body.substring(PREFIX.length()).trim();
        for (S s : ALL) if (s.code.equals(code)) return s;
        return null;
    }

    public static boolean is(String body) {
        return of(body) != null;
    }

    /** Aperçu en une ligne (liste des conversations). */
    public static String preview(String body) {
        S s = of(body);
        return s == null ? body : s.emoji + " Autocollant · " + s.label;
    }

    public static Node view(String body) {
        S s = of(body);
        if (s == null) return new Label(body);
        Circle disc = new Circle(46);
        disc.setStyle("-fx-fill: linear-gradient(from 0% 0% to 100% 100%, " + s.c1 + ", " + s.c2 + ");"
                + "-fx-effect: dropshadow(gaussian, " + s.c1 + ", 18, 0.15, 0, 4);");
        Label e = new Label(s.emoji);
        e.setStyle("-fx-font-size: 40px;");
        StackPane art = new StackPane(disc, e);
        if (!Motion.isReduced()) {
            ScaleTransition t = new ScaleTransition(Duration.millis(900), e);
            t.setFromX(1); t.setFromY(1); t.setToX(1.12); t.setToY(1.12);
            t.setAutoReverse(true);
            t.setCycleCount(Animation.INDEFINITE);
            art.sceneProperty().addListener((o, a, sc) -> { if (sc == null) t.stop(); else t.play(); });
        }
        Label l = Ui.label(s.label, "footnote", "muted");
        VBox box = new VBox(4, art, l);
        box.setAlignment(Pos.CENTER);
        box.setAccessibleText("Autocollant : " + s.label);
        return box;
    }
}
