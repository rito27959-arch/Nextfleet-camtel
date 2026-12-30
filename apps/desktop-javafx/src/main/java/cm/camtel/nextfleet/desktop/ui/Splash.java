package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * Écran de lancement (≈ 1,4 s), direction « Haute tension » : aplat indigo et trajectoire pointillée ({@link Trajectoire}),
 * le mot-symbole NexFleet monte lettre à lettre en ressort (Bricolage condensé, 150 px), le disque citron — seule
 * surface citron de l'écran — se pose en débordant du coin, une pilule crème se remplit en guise de chargement.
 * Le logo officiel CAMTEL est posé sur sa pastille. Avec la réduction des animations : image fixe, 0,4 s.
 */
public final class Splash {

    private Splash() { }

    public static Parent create(Runnable onDone) {
        StackPane root = new StackPane();
        root.getStyleClass().add("splash-root");
        // seul décor de la direction : une trajectoire pointillée, sous le texte (jamais dessus)
        Trajectoire field = new Trajectoire(0.08, 0.86, 0.22, 0.78, 0.36, 0.82, 0.52, 0.74, 0.66, 0.79, 0.80, 0.70, 0.90, 0.74);

        // disque citron (repère graphique, sans texte) et pastille rose, en débordement des bords
        Circle citron = new Circle(150);
        citron.getStyleClass().add("login-citron");
        citron.setManaged(false);
        Pane deco = new Pane(citron);
        deco.setMouseTransparent(true);
        deco.widthProperty().addListener((o, a, w) -> citron.relocate(w.doubleValue() - 230, -90));

        // mot-symbole : chaque lettre dans sa propre étiquette pour l'entrée échelonnée
        HBox word = new HBox(0);
        word.setAlignment(Pos.BASELINE_CENTER);
        String text = "NexFleet";
        for (int i = 0; i < text.length(); i++) {
            Label l = Ui.label(String.valueOf(text.charAt(i)), "splash-letter", i < 3 ? "splash-nex" : "splash-fleet");
            word.getChildren().add(l);
        }
        Rectangle wordClip = new Rectangle();
        wordClip.widthProperty().bind(word.widthProperty());
        wordClip.heightProperty().bind(word.heightProperty());
        word.setClip(wordClip);
        word.setAccessibleText("NexFleet");
        Label tag = Ui.label("Gestion de flotte — votre parc, en un regard.", "splash-tag");

        // chargement : pilule mandarine qui se remplit dans son rail
        Region rail = new Region();
        rail.getStyleClass().add("splash-rail");
        rail.setMinSize(260, 12);
        rail.setMaxSize(260, 12);
        Region fill = new Region();
        fill.getStyleClass().add("splash-fill");
        fill.setMinSize(12, 12);
        fill.setMaxSize(12, 12);
        StackPane bar = new StackPane(rail, fill);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        bar.setMaxSize(260, 12);

        // glyphe de l'icône d'application (fond déjà indigo : sans tuile)
        Node glyphe = Brand.icone(96, false);
        VBox center = new VBox(18, glyphe, word, tag, bar);
        center.setAlignment(Pos.CENTER);
        VBox.setMargin(bar, new Insets(18, 0, 0, 0));

        Node camtel = Brand.camtelLogo(52, true);
        Label by = Ui.label("Une solution CAMTEL · version " + cm.camtel.nextfleet.desktop.AppVersion.CURRENT, "splash-by");
        HBox foot = new HBox(14, camtel, by);
        foot.setAlignment(Pos.CENTER_LEFT);
        foot.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(foot, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(foot, new Insets(0, 40, 36, 0));

        root.getChildren().addAll(field, deco, center, foot);

        if (Motion.isReduced()) {
            fill.setMaxWidth(260);
            fill.setMinWidth(260);
            PauseTransition p = new PauseTransition(Duration.millis(400));
            p.setOnFinished(e -> onDone.run());
            p.play();
            return root;
        }

        // états initiaux
        ParallelTransition in = new ParallelTransition();
        for (int i = 0; i < word.getChildren().size(); i++) {
            Node l = word.getChildren().get(i);
            l.setTranslateY(150);
            Timeline t = new Timeline(new KeyFrame(Motion.EXTRA_LONG, new KeyValue(l.translateYProperty(), 0, Motion.SPRING)));
            t.setDelay(Duration.millis(60 + 45 * i));
            in.getChildren().add(t);
        }
        glyphe.setScaleX(0.6);
        glyphe.setScaleY(0.6);
        glyphe.setOpacity(0);
        in.getChildren().add(new Timeline(new KeyFrame(Motion.LONG, new KeyValue(glyphe.opacityProperty(), 1, Motion.EASE_OUT)),
                new KeyFrame(Motion.EXTRA_LONG, new KeyValue(glyphe.scaleXProperty(), 1, Motion.SPRING),
                        new KeyValue(glyphe.scaleYProperty(), 1, Motion.SPRING))));
        tag.setOpacity(0);
        FadeTransition tf = new FadeTransition(Motion.BASE, tag);
        tf.setToValue(1);
        tf.setDelay(Duration.millis(520));
        in.getChildren().add(tf);
        citron.setScaleX(0);
        citron.setScaleY(0);
        in.getChildren().add(new Timeline(new KeyFrame(Motion.EXTRA_LONG,
                new KeyValue(citron.scaleXProperty(), 1, Motion.SPRING), new KeyValue(citron.scaleYProperty(), 1, Motion.SPRING))));
        Timeline load = new Timeline(new KeyFrame(Duration.millis(1100),
                new KeyValue(fill.maxWidthProperty(), 260, Motion.EMPHASIZED), new KeyValue(fill.minWidthProperty(), 260, Motion.EMPHASIZED)));
        load.setDelay(Duration.millis(200));
        in.getChildren().add(load);

        SequentialTransition all = new SequentialTransition(in, new PauseTransition(Duration.millis(160)));
        all.setOnFinished(e -> onDone.run());
        all.play();
        return root;
    }
}
