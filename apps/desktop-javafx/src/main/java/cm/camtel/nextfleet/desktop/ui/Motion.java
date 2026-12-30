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
import cm.camtel.nextfleet.designsystem.NfJetons;
import javafx.util.Duration;

import java.util.List;
import java.util.function.DoubleFunction;

/**
 * Système de mouvement NexFleet, branché sur les jetons « motion.* » du design system : durées, courbes et ressorts
 * (amortissement 0,8). Transitions interrompables ; aucune animation si « Réduire les animations » est actif.
 * Avec la réduction de mouvement active, l'état final est appliqué immédiatement : aucune information n'attend une animation.
 */
public final class Motion {

    private Motion() { }

    private static volatile boolean reduced;

    /** Décélération (jeton motion.easing.decelerate). */
    public static final Interpolator EASE_OUT = NfJetons.MOTION_EASING_DECELERATE;
    /** Courbe standard (jeton motion.easing.standard). */
    public static final Interpolator EASE_IN_OUT = NfJetons.MOTION_EASING_STANDARD;

    /**
     * Ressort amorti calculé depuis les jetons (rapport d'amortissement, raideur ; masse 1) et rapporté à la durée de
     * l'animation : léger dépassement puis stabilisation, sans oscillation visible.
     */
    public static Interpolator spring(double dampingRatio, double stiffness, Duration over) {
        double zeta = Math.min(0.999, dampingRatio);
        double omega = Math.sqrt(stiffness);
        double seconds = over.toSeconds();
        double wd = omega * Math.sqrt(1 - zeta * zeta);
        return new Interpolator() {
            @Override
            protected double curve(double t) {
                if (t >= 1) return 1;
                double x = t * seconds;
                return 1 - Math.exp(-zeta * omega * x) * (Math.cos(wd * x) + (zeta * omega / wd) * Math.sin(wd * x));
            }
        };
    }

    /** Ressort standard (feuilles, tuiles, indicateurs) : jetons motion.spring.standard sur 450 ms. */
    public static final Interpolator SPRING = spring(NfJetons.MOTION_SPRING_STANDARD_DAMPING_RATIO,
            NfJetons.MOTION_SPRING_STANDARD_STIFFNESS, NfJetons.MOTION_DURATION_LONG);
    /** Ressort doux (compteurs, grandes surfaces) : jetons motion.spring.gentle sur 700 ms. */
    public static final Interpolator SPRING_GENTLE = spring(NfJetons.MOTION_SPRING_GENTLE_DAMPING_RATIO,
            NfJetons.MOTION_SPRING_GENTLE_STIFFNESS, NfJetons.MOTION_DURATION_EXTRA_LONG);

    public static final Duration FAST = NfJetons.MOTION_DURATION_SHORT;
    public static final Duration BASE = NfJetons.MOTION_DURATION_MEDIUM;
    public static final Duration SLOW = NfJetons.MOTION_DURATION_MEDIUM;
    public static final Duration LONG = NfJetons.MOTION_DURATION_LONG;
    public static final Duration EXTRA_LONG = NfJetons.MOTION_DURATION_EXTRA_LONG;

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
        n.setTranslateY(rise * 1.6);
        FadeTransition f = new FadeTransition(BASE, n);
        f.setToValue(1);
        f.setInterpolator(EASE_OUT);
        // montée en ressort discret (jetons motion.spring.standard)
        TranslateTransition t = new TranslateTransition(LONG, n);
        t.setToY(0);
        t.setInterpolator(SPRING);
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
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG, new KeyValue(v, target, EASE_OUT)));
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
        TranslateTransition t = new TranslateTransition(LONG, n);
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
            tl.getKeyFrames().setAll(new KeyFrame(BASE, new KeyValue(sp.vvalueProperty(), to, EASE_OUT)));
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
        TranslateTransition t = new TranslateTransition(LONG, n);
        t.setToY(y);
        t.setInterpolator(SPRING);
        t.play();
    }

    // ================================================================== console (design v5) : mouvements signature

    /** Courbe « emphatique » (jeton motion.easing.emphasized). */
    public static final Interpolator EMPHASIZED = NfJetons.MOTION_EASING_EMPHASIZED;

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
        Timeline t = new Timeline(new KeyFrame(LONG,
                new KeyValue(n.opacityProperty(), 1, EASE_OUT),
                new KeyValue(n.translateYProperty(), 0, SPRING),
                new KeyValue(n.scaleXProperty(), 1, SPRING),
                new KeyValue(n.scaleYProperty(), 1, SPRING)));
        t.setDelay(Duration.millis(30));
        t.play();
    }

    public static void pageOut(Node n, int direction, Runnable after) {
        if (isReduced()) {
            after.run();
            return;
        }
        Timeline t = new Timeline(new KeyFrame(FAST,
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
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG, new KeyValue(v, target, EASE_OUT)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> label.setText(finalText));
        tl.play();
    }

    /** Une largeur (jauge, barre) qui se remplit depuis la gauche. */
    public static void growWidth(javafx.scene.layout.Region r, double target, Duration delay) {
        if (isReduced()) return;
        r.setMaxWidth(0);
        r.setPrefWidth(0);
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG,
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
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG, new KeyValue(clip.widthProperty(), width + 6, EMPHASIZED)));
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
        Timeline tl = new Timeline(new KeyFrame(LONG,
                new KeyValue(n.scaleXProperty(), 1, SPRING), new KeyValue(n.scaleYProperty(), 1, SPRING),
                new KeyValue(n.opacityProperty(), 1, EASE_OUT)));
        tl.setDelay(delay);
        tl.play();
    }

    /** Barre qui pousse depuis sa base (mini-histogramme en pilules), en ressort doux. */
    public static void stretchY(Node n, Duration delay) {
        if (isReduced()) return;
        javafx.scene.transform.Scale sc = new javafx.scene.transform.Scale(1, 0, 0, 0);
        n.getTransforms().add(sc);
        n.layoutBoundsProperty().addListener((o, a, b) -> sc.setPivotY(b.getHeight()));
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG, new KeyValue(sc.yProperty(), 1, SPRING_GENTLE)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> n.getTransforms().remove(sc));
        tl.play();
    }

    /** Barre qui s'étire depuis son bord gauche (planning). */
    public static void stretchX(Node n, Duration delay) {
        if (isReduced()) return;
        javafx.scene.transform.Scale sc = new javafx.scene.transform.Scale(0, 1, 0, 0);
        n.getTransforms().add(sc);
        n.setOpacity(0);
        Timeline tl = new Timeline(new KeyFrame(EXTRA_LONG,
                new KeyValue(sc.xProperty(), 1, EMPHASIZED), new KeyValue(n.opacityProperty(), 1, EASE_OUT)));
        tl.setDelay(delay);
        tl.setOnFinished(e -> n.getTransforms().remove(sc));
        tl.play();
    }

    /** Carte qui se soulève au survol (ressort discret ; l'ombre vient du CSS, classe {@code hover-lift}). */
    public static void cardHover(javafx.scene.layout.Region n) {
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            if (isReduced()) return;
            new Timeline(new KeyFrame(FAST, new KeyValue(n.translateYProperty(), -3, EASE_OUT))).play();
        });
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            if (isReduced()) return;
            new Timeline(new KeyFrame(BASE, new KeyValue(n.translateYProperty(), 0, SPRING))).play();
        });
    }

    /**
     * Compteur « qui roule » (odomètre) : chaque chiffre défile verticalement jusqu'à sa valeur, de droite à gauche,
     * comme un compteur mécanique. Les autres caractères (espaces, virgule, unité) restent fixes. Le texte final est
     * exactement celui fourni ; avec la réduction des animations, il s'affiche directement.
     */
    public static javafx.scene.layout.HBox odometer(String text, String... classes) {
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(0);
        row.setAlignment(javafx.geometry.Pos.BASELINE_LEFT);
        row.setAccessibleText(text);
        row.getStyleClass().add("odometer");
        int digits = 0;
        for (char ch : text.toCharArray()) if (Character.isDigit(ch)) digits++;
        int seen = 0;
        for (char ch : text.toCharArray()) {
            Label fixed = new Label(String.valueOf(ch));
            fixed.getStyleClass().addAll(classes);
            if (!Character.isDigit(ch) || isReduced()) {
                row.getChildren().add(fixed);
                continue;
            }
            int d = ch - '0';
            int order = digits - 1 - seen++;   // les unités partent en premier
            // le chiffre final, invisible, donne la taille ; la bande 0…9 0…9 défile dessous, découpée à sa hauteur
            fixed.setOpacity(0);
            javafx.scene.layout.VBox band = new javafx.scene.layout.VBox(0);
            band.setManaged(false);
            for (int k = 0; k < 20; k++) {
                Label l = new Label(String.valueOf(k % 10));
                l.getStyleClass().addAll(classes);
                band.getChildren().add(l);
            }
            javafx.scene.layout.StackPane cell = new javafx.scene.layout.StackPane(fixed, band);
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
            clip.widthProperty().bind(cell.widthProperty());
            clip.heightProperty().bind(cell.heightProperty());
            cell.setClip(clip);
            boolean[] started = {false};
            cell.heightProperty().addListener((o, a, h) -> {
                double hh = h.doubleValue();
                if (hh <= 0) return;
                for (Node n : band.getChildren()) ((Label) n).setMinHeight(hh);
                band.resizeRelocate(0, 0, cell.getWidth(), hh * 20);
                if (started[0]) return;
                started[0] = true;
                band.setTranslateY(0);
                Timeline t = new Timeline(new KeyFrame(EXTRA_LONG.add(Duration.millis(order * 90)),
                        new KeyValue(band.translateYProperty(), -(10 + d) * hh, EMPHASIZED)));
                t.setDelay(Duration.millis(120 + order * 40));
                t.setOnFinished(e -> {
                    fixed.setOpacity(1);
                    band.setVisible(false);
                });
                t.play();
            });
            row.getChildren().add(cell);
        }
        return row;
    }
}
