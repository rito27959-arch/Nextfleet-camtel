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

    /** {@code tone} : aplat du design system qui porte l'autocollant (classe CSS sticker-…). */
    private record S(String code, String emoji, String label, String tone) { }

    private static final S[] ALL = {
            new S("en-route", "🚙", "En route", "indigo"),
            new S("arrive", "✅", "Arrivé", "success"),
            new S("plein", "⛽", "Plein fait", "mandarine"),
            new S("panne", "🛠️", "Panne", "danger"),
            new S("recu", "👍", "Bien reçu", "info"),
            new S("position", "📍", "Je suis ici", "rose"),
            new S("retard", "⏱️", "En retard", "mandarine"),
            new S("merci", "🙏", "Merci", "rose"),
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
        disc.getStyleClass().addAll("sticker-disc", "sticker-" + s.tone);
        Label e = new Label(s.emoji);
        e.getStyleClass().add("sticker-emoji");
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
