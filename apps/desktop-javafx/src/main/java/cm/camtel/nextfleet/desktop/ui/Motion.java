package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.util.Duration;

import java.util.List;
import java.util.function.DoubleFunction;

/**
 * Système de mouvement NexFleet (cahier V4 chap. 40 : 180–280 ms, transitions interrompables, réduction de mouvement).
 * Courbes inspirées des interfaces iOS : décélération douce et ressort critique légèrement amorti.
 * Avec la réduction de mouvement active, l'état final est appliqué immédiatement : aucune information n'attend une animation.
 */
public final class Motion {

    private Motion() { }

    private static volatile boolean reduced;

    /** Décélération « ease-out » proche de cubic-bezier(0.2, 0.8, 0.2, 1). */
    public static final Interpolator EASE_OUT = Interpolator.SPLINE(0.2, 0.8, 0.2, 1.0);
    /** Accélération-décélération standard. */
    public static final Interpolator EASE_IN_OUT = Interpolator.SPLINE(0.4, 0.0, 0.2, 1.0);

    /** Ressort amorti (rapport d'amortissement ≈ 0,72) : léger dépassement puis stabilisation, sans oscillation visible. */
    public static final Interpolator SPRING = new Interpolator() {
        @Override
        protected double curve(double t) {
            if (t >= 1) return 1;
            double zeta = 0.72;
            double omega = 11.0;
            double wd = omega * Math.sqrt(1 - zeta * zeta);
            return 1 - Math.exp(-zeta * omega * t) * (Math.cos(wd * t) + (zeta * omega / wd) * Math.sin(wd * t));
        }
    };

    public static final Duration FAST = Duration.millis(180);
    public static final Duration BASE = Duration.millis(240);
    public static final Duration SLOW = Duration.millis(280);

    /** Vrai pendant une mise à jour silencieuse (données rafraîchies en arrière-plan) : rien ne doit bouger. */
    private static boolean quiet;

    public static boolean isReduced() {
        return reduced || quiet;
    }

    /** Exécute une mise à jour d'interface sans animation (fil JavaFX). */
    public static void quietly(Runnable r) {
        boolean before = quiet;
        quiet = true;
        try {
            r.run();
        } finally {
            quiet = before;
        }
    }

    public static void setReduced(boolean value) {
        reduced = value;
    }

    /** Entrée d'un écran : fondu + montée de 12 px. */
    public static void enter(Node n) {
        enter(n, Duration.ZERO, 12);
    }

    public static void enter(Node n, Duration delay, double rise) {
        if (isReduced()) {
            n.setOpacity(1);
            n.setTranslateY(0);
            return;
        }
        n.setOpacity(0);
        n.setTranslateY(rise);
        FadeTransition f = new FadeTransition(BASE, n);
        f.setToValue(1);
        f.setInterpolator(EASE_OUT);
        TranslateTransition t = new TranslateTransition(SLOW, n);
        t.setToY(0);
        t.setInterpolator(EASE_OUT);
        ParallelTransition p = new ParallelTransition(f, t);
        p.setDelay(delay);
        p.play();
    }

    /** Apparition échelonnée (40 ms entre éléments, plafonnée pour ne jamais dépasser ~0,5 s au total). */
    public static void stagger(List<? extends Node> nodes) {
        int i = 0;
        for (Node n : nodes) {
            enter(n, Duration.millis(Math.min(i, 8) * 35.0), 10);
            i++;
        }
    }

    /** Compteur animé de 0 à la valeur finale (les KPI de l'ancien produit) ; texte final exact garanti. */
    public static void countUp(Label label, double target, DoubleFunction<String> format) {
        String finalText = format.apply(target);
        label.setAccessibleText(finalText);
        if (isReduced() || target == 0) {
            label.setText(finalText);
            return;
        }
        DoubleProperty v = new SimpleDoubleProperty(0);
        v.addListener((o, a, b) -> label.setText(format.apply(b.doubleValue())));
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(720), new KeyValue(v, target, EASE_OUT)));
        tl.setOnFinished(e -> label.setText(finalText));
        label.setText(format.apply(0));
        tl.play();
    }

    /** Anime une propriété numérique (jauge, anneau, barre). */
    public static void animate(DoubleProperty p, double to, Duration d, Duration delay) {
        if (isReduced()) {
            p.set(to);
            return;
        }
        Timeline tl = new Timeline(new KeyFrame(d, new KeyValue(p, to, EASE_OUT)));
        tl.setDelay(delay);
        tl.play();
    }

    /** Effet de pression tactile : légère réduction puis retour en ressort. */
    public static void pressable(Node n) {
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> scale(n, 0.97, FAST, EASE_OUT));
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> scale(n, 1.0, SLOW, SPRING));
    }

    /** Survol d'une carte : soulèvement de 2 px. */
    public static void hoverLift(Node n) {
        n.setOnMouseEntered(e -> lift(n, -2));
        n.setOnMouseExited(e -> lift(n, 0));
    }

    private static void lift(Node n, double y) {
        if (isReduced()) return;
        TranslateTransition t = new TranslateTransition(FAST, n);
        t.setToY(y);
        t.setInterpolator(EASE_OUT);
        t.play();
    }

    private static void scale(Node n, double s, Duration d, Interpolator i) {
        if (isReduced()) return;
        ScaleTransition t = new ScaleTransition(d, n);
        t.setToX(s);
        t.setToY(s);
        t.setInterpolator(i);
        t.play();
    }

    /** Panneau latéral qui glisse depuis la droite avec un ressort (feuille iOS). */
    public static void slideInFromRight(Node n, double distance) {
        if (isReduced()) {
            n.setTranslateX(0);
            n.setOpacity(1);
            return;
        }
        n.setTranslateX(distance);
        n.setOpacity(0.4);
        TranslateTransition t = new TranslateTransition(Duration.millis(420), n);
        t.setToX(0);
        t.setInterpolator(SPRING);
        FadeTransition f = new FadeTransition(FAST, n);
        f.setToValue(1);
        new ParallelTransition(t, f).play();
    }

    public static void slideOutToRight(Node n, double distance, Runnable after) {
        if (isReduced()) {
            after.run();
            return;
        }
        TranslateTransition t = new TranslateTransition(FAST, n);
        t.setToX(distance);
        t.setInterpolator(Interpolator.EASE_IN);
        FadeTransition f = new FadeTransition(FAST, n);
        f.setToValue(0);
        ParallelTransition p = new ParallelTransition(t, f);
        p.setOnFinished(e -> after.run());
        p.play();
    }

    /** Respiration douce (squelettes de chargement, échéance expirée). Arrêtée si la réduction de mouvement est active. */
    public static Animation pulse(Node n, double min, Duration period) {
        Timeline tl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(n.opacityProperty(), 1.0, EASE_IN_OUT)),
                new KeyFrame(period.divide(2), new KeyValue(n.opacityProperty(), min, EASE_IN_OUT)),
                new KeyFrame(period, new KeyValue(n.opacityProperty(), 1.0, EASE_IN_OUT)));
        tl.setCycleCount(Animation.INDEFINITE);
        if (!isReduced()) tl.play();
        n.sceneProperty().addListener((o, a, s) -> {
            if (s == null) tl.stop();
        });
        return tl;
    }

    /**
     * Défilement fluide à la molette : chaque cran prolonge une glissade décélérée (260 ms) au lieu d'un saut sec.
     * Laisse intacts les pavés tactiles (déjà fluides, avec inertie système) et les listes imbriquées
     * (tableaux, zones de texte, autres panneaux défilants), qui gardent leur propre défilement.
     */
    public static void smoothScroll(javafx.scene.control.ScrollPane sp) {
        if (sp.getProperties().containsKey("nf-smooth")) return;
        sp.getProperties().put("nf-smooth", true);
        double[] target = {-1};
        Timeline tl = new Timeline();
        tl.setOnFinished(e -> target[0] = -1);
        sp.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> {
            if (isReduced() || e.getDeltaY() == 0 || e.isInertia() || e.getTouchCount() > 0 || e.isShortcutDown()) return;
            for (Node n = e.getTarget() instanceof Node t ? t : null; n != null && n != sp; n = n.getParent()) {
                if (n instanceof javafx.scene.control.ScrollPane || n instanceof javafx.scene.control.ListView
                        || n instanceof javafx.scene.control.TableView || n instanceof javafx.scene.control.TextArea) return;
            }
            Node content = sp.getContent();
            if (content == null) return;
            double range = content.getLayoutBounds().getHeight() - sp.getViewportBounds().getHeight();
            if (range <= 1) return;
            double span = sp.getVmax() - sp.getVmin();
            double from = target[0] >= 0 ? target[0] : sp.getVvalue();
            double to = Math.max(sp.getVmin(), Math.min(sp.getVmax(), from - e.getDeltaY() * 2.2 / range * span));
            target[0] = to;
            tl.stop();
            tl.getKeyFrames().setAll(new KeyFrame(Duration.millis(260), new KeyValue(sp.vvalueProperty(), to, EASE_OUT)));
            tl.play();
            e.consume();
        });
    }

    /** Glissement vertical vers une position (indicateur de navigation latérale). */
    public static void slideTo(Node n, double y) {
        if (isReduced() || n.getOpacity() == 0) {
            n.setTranslateY(y);
            n.setOpacity(1);
            return;
        }
        TranslateTransition t = new TranslateTransition(Duration.millis(360), n);
        t.setToY(y);
        t.setInterpolator(SPRING);
        t.play();
    }

    // ================================================================== console (design v5) : mouvements signature

    /** Courbe « émphatique » (départ vif, longue arrivée) — même famille que les transitions des grandes interfaces. */
    public static final Interpolator EMPHASIZED = Interpolator.SPLINE(0.05, 0.7, 0.1, 1.0);

    /**
     * Transition d'écran directionnelle : le nouvel écran arrive du bas (ou du haut si l'on remonte dans la
     * navigation), légèrement agrandi puis posé à l'échelle 1 ; l'ancien recule et s'efface. 420 ms.
     */
    public static void pageIn(Node n, int direction) {
        if (isReduced()) {
            n.setOpacity(1);
            n.setTranslateY(0);
            n.setScaleX(1);
            n.setScaleY(1);
            return;
        }
        n.setOpacity(0);
        n.setTranslateY(22 * direction);
        n.setScaleX(0.985);
        n.setScaleY(0.985);
        Timeline t = new Timeline(new KeyFrame(Duration.millis(440),
                new KeyValue(n.opacityProperty(), 1, EASE_OUT),
                new KeyValue(n.translateYProperty(), 0, EMPHASIZED),
                new KeyValue(n.scaleXProperty(), 1, EMPHASIZED),
                new KeyValue(n.scaleYProperty(), 1, EMPHASIZED)));
        t.setDelay(Duration.millis(30));
        t.play();
    }

    public static void pageOut(Node n, int direction, Runnable after) {
        if (isReduced()) {
            after.run();
            return;
        }
        Timeline t = new Timeline(new KeyFrame(Duration.millis(170),
                new KeyValue(n.opacityProperty(), 0, EASE_IN_OUT),
                new KeyValue(n.translateYProperty(), -10 * direction, EASE_IN_OUT),
                new KeyValue(n.scaleXProperty(), 0.99, EASE_IN_OUT),
                new KeyValue(n.scaleYProperty(), 0.99, EASE_IN_OUT)));
        t.setOnFinished(e -> after.run());
        t.play();
    }

    /**
     * Compteur sur un texte déjà formaté (« 83 % », « 1,9 M », « 8,9 ») : seule la partie numérique défile, préfixe et
     * suffixe restent ; le texte final est exactement celui fourni. Les textes sans nombre sont laissés tels quels.
     */
    public static void countText(Label label, String finalText, Duration delay) {
        label.setText(finalText);
        if (isReduced() || finalText == null) return;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\D*?)(\\d[\\d\\u202f\\u00a0 ]*(?:,\\d+)?)(.*)$").matcher(finalText);
        if (!m.matches()) return;
        String pre = m.group(1), num = m.group(2), post = m.group(3);
        String digits = num.replaceAll("[\\u202f\\u00a0 ]", "").replace(',', '.');
        double target;
        try {
            target = Double.parseDouble(digits);
        } catch (NumberFormatException e) {
            return;
        }
        int decimals = digits.contains(".") ? digits.length() - digits.indexOf('.') - 1 : 0;
        boolean grouped = num.matches(".*\\d[\\u202f\\u00a0 ]\\d.*");
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(java.util.Locale.FRANCE);
        f.setMinimumFractionDigits(decimals);
        f.setMaximumFractionDigits(decimals);
        f.setGroupingUsed(grouped);
        DoubleProperty v = new SimpleDoubleProperty(0);
        v.addListener((o, a, b) -> label.setText(pre + f.format(b.doubleValue()) + post));
        label.setText(pre + f.format(0) + post);
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(900), new KeyValue(v, target, EMPHASIZED)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> label.setText(finalText));
        tl.play();
    }

    /** Une largeur (jauge, barre) qui se remplit depuis la gauche. */
    public static void growWidth(javafx.scene.layout.Region r, double target, Duration delay) {
        if (isReduced()) return;
        r.setMaxWidth(0);
        r.setPrefWidth(0);
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(820),
                new KeyValue(r.maxWidthProperty(), target, EMPHASIZED),
                new KeyValue(r.prefWidthProperty(), target, EMPHASIZED)));
        tl.setDelay(delay);
        tl.play();
    }

    /** Tracé qui se dessine de gauche à droite (courbes, mini-courbes) grâce à un masque qui s'ouvre. */
    public static void drawOn(Node n, double width, double height, Duration delay) {
        if (isReduced()) return;
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(0, -4, 0, height + 8);
        n.setClip(clip);
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(1100), new KeyValue(clip.widthProperty(), width + 6, EMPHASIZED)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> n.setClip(null));
        tl.play();
    }

    /** Apparition « pop » (pastilles, notes) : 0,6 → 1 avec ressort. */
    public static void pop(Node n, Duration delay) {
        if (isReduced()) return;
        n.setScaleX(0.6);
        n.setScaleY(0.6);
        n.setOpacity(0);
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(520),
                new KeyValue(n.scaleXProperty(), 1, SPRING), new KeyValue(n.scaleYProperty(), 1, SPRING),
                new KeyValue(n.opacityProperty(), 1, EASE_OUT)));
        tl.setDelay(delay);
        tl.play();
    }

    /** Barre qui s'étire depuis son bord gauche (planning). */
    public static void stretchX(Node n, Duration delay) {
        if (isReduced()) return;
        javafx.scene.transform.Scale sc = new javafx.scene.transform.Scale(0, 1, 0, 0);
        n.getTransforms().add(sc);
        n.setOpacity(0);
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(640),
                new KeyValue(sc.xProperty(), 1, EMPHASIZED), new KeyValue(n.opacityProperty(), 1, EASE_OUT)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> n.getTransforms().remove(sc));
        tl.play();
    }

    /** Carte qui se soulève au survol avec une ombre plus profonde. */
    public static void cardHover(javafx.scene.layout.Region n) {
        javafx.scene.effect.DropShadow sh = new javafx.scene.effect.DropShadow(javafx.scene.effect.BlurType.GAUSSIAN,
                javafx.scene.paint.Color.rgb(16, 24, 40, 0.0), 18, 0, 0, 8);
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            if (isReduced()) return;
            n.setEffect(sh);
            new Timeline(new KeyFrame(Duration.millis(200), new KeyValue(n.translateYProperty(), -3, EASE_OUT),
                    new KeyValue(sh.colorProperty(), javafx.scene.paint.Color.rgb(16, 24, 40, 0.14), EASE_OUT))).play();
        });
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            if (isReduced()) return;
            Timeline t = new Timeline(new KeyFrame(Duration.millis(240), new KeyValue(n.translateYProperty(), 0, EASE_OUT),
                    new KeyValue(sh.colorProperty(), javafx.scene.paint.Color.rgb(16, 24, 40, 0.0), EASE_OUT)));
            t.setOnFinished(x -> n.setEffect(null));
            t.play();
        });
    }
}
