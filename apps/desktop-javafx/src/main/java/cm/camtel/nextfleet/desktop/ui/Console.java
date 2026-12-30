package cm.camtel.nextfleet.desktop.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Briques de la « console » NexFleet (design v5) : page large, en-tête, bande d'indicateurs, panneaux, onglets
 * soulignés, grilles de données, jauges et notes. Une seule logique visuelle pour tous les écrans du lot 3.
 */
final class Console {

    private static final Locale FR = Locale.FRANCE;

    private Console() { }

    /** Page défilante large (1360 px) ; renvoie la colonne à remplir. */
    static VBox page(ScrollPane host) {
        VBox col = new VBox(18);
        col.getStyleClass().add("content");
        col.setMaxWidth(1360);
        StackPane center = new StackPane(col);
        center.setAlignment(Pos.TOP_CENTER);
        host.setFitToWidth(true);
        host.setContent(center);
        return col;
    }

    static HBox header(String title, String subtitle, Node... actions) {
        Label t = Ui.label(title, "large-title");
        t.setMinWidth(Region.USE_PREF_SIZE);
        Label s = Ui.label(subtitle, "page-sub");
        s.setWrapText(true);
        VBox text = new VBox(3, t, s);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox h = new HBox(8);
        h.getStyleClass().add("page-header");
        h.getChildren().add(text);
        h.getChildren().addAll(actions);
        return h;
    }

    /** Indicateur : libellé, grand chiffre (+ unité), variation ou note, mini-courbe facultative. */
    static VBox kpi(String label, String value, String unit, Node badge, String foot, Node spark) {
        Label l = Ui.label(label, "kpi-label");
        // chiffre héros : compteur qui roule (odomètre), en Bricolage condensé
        HBox v = Motion.odometer(value, "kpi-figure");
        HBox fig = new HBox(5, v);
        fig.setAlignment(Pos.BASELINE_LEFT);
        if (unit != null) fig.getChildren().add(Ui.label(unit, "kpi-unit-small"));
        l.setMinWidth(0);
        HBox top = new HBox(8, l, Ui.spacer());
        top.setAlignment(Pos.CENTER_LEFT);
        v.setMinWidth(Region.USE_PREF_SIZE);
        VBox k = new VBox(4, top, fig);
        // la variation a sa propre ligne : ni le libellé ni le chiffre ne sont tronqués
        if (badge != null) {
            if (badge instanceof Region r) r.setMinWidth(Region.USE_PREF_SIZE);
            HBox b = new HBox(badge);
            k.getChildren().add(b);
        }
        if (spark != null) {
            k.getChildren().add(spark);
            VBox.setMargin(spark, new Insets(2, 0, 0, 0));
        }
        if (foot != null) k.getChildren().add(Ui.label(foot, "kpi-foot"));
        k.getStyleClass().add("kpi");
        k.setMinWidth(150);
        HBox.setHgrow(k, Priority.ALWAYS);
        k.setMaxWidth(Double.MAX_VALUE);
        return k;
    }

    /** Bande d'indicateurs neutres (surface, chiffre 46 px) : l'urgence est portée par la forme et la couleur du contenu. */
    static HBox strip(Node... k) {
        HBox h = new HBox(12, k);
        h.getStyleClass().add("kpi-strip");
        for (Node n : k) HBox.setHgrow(n, Priority.ALWAYS);
        return h;
    }

    /** Variation : « +12 % » en vert si c'est une bonne nouvelle, en rouge sinon. */
    /** Écart signalé sous un indicateur : puce avec forme (● bon, ◆ à surveiller), jamais la couleur seule. */
    static Label delta(String text, boolean good) {
        return Jetons.puce(text, good ? "ok" : "warning");
    }

    static Label neutral(String text) {
        return Ui.label(text, "delta-flat");
    }

    /** Panneau titré (titre, sous-titre, accessoires à droite) avec un corps. */
    static VBox panel(String title, String subtitle, Node body, Node... accessories) {
        VBox t = new VBox(1, Ui.label(title, "panel-title"));
        if (subtitle != null) t.getChildren().add(Ui.label(subtitle, "panel-sub"));
        HBox head = new HBox(10, t, Ui.spacer());
        head.getChildren().addAll(accessories);
        head.getStyleClass().add("panel-head");
        VBox p = new VBox(head);
        if (body != null) {
            p.getChildren().add(body);
            VBox.setVgrow(body, Priority.ALWAYS);
        }
        p.getStyleClass().add("panel");
        return p;
    }

    /** Onglets soulignés (style console) ; renvoie la barre, l'action reçoit l'indice choisi. */
    static HBox tabs(List<String> labels, List<Integer> counts, int selected, Consumer<Integer> onSelect) {
        HBox bar = new HBox();
        bar.getStyleClass().add("tabs");
        ToggleGroup g = new ToggleGroup();
        for (int i = 0; i < labels.size(); i++) {
            int idx = i;
            ToggleButton b = new ToggleButton(labels.get(i));
            b.getStyleClass().add("tab-link");
            b.setToggleGroup(g);
            if (counts != null && counts.get(i) != null) {
                Label c = Ui.label(String.valueOf(counts.get(i)), "tab-count");
                b.setGraphic(c);
                b.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
                b.setGraphicTextGap(7);
            }
            b.setSelected(i == selected);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                onSelect.accept(idx);
            });
            bar.getChildren().add(b);
        }
        // soulignement qui glisse de l'onglet précédent vers l'onglet choisi
        bar.getStyleClass().add("tabs-sliding");
        Region line = new Region();
        line.getStyleClass().add("tab-underline");
        line.setManaged(false);
        line.setMouseTransparent(true);
        bar.getChildren().add(line);
        String key = String.join("|", labels);
        Integer from = LAST_TAB.getOrDefault(key, selected);
        LAST_TAB.put(key, selected);
        bar.layoutBoundsProperty().addListener(new javafx.beans.value.ChangeListener<>() {
            boolean done;

            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends javafx.geometry.Bounds> o, javafx.geometry.Bounds a, javafx.geometry.Bounds b) {
                if (done || b.getWidth() <= 0 || selected < 0 || selected >= labels.size()) return;
                done = true;
                Node start = bar.getChildren().get(Math.max(0, Math.min(labels.size() - 1, from)));
                Node end = bar.getChildren().get(selected);
                double y = b.getHeight() - 2;
                line.resizeRelocate(0, y, 1, 2);
                line.setTranslateX(start.getBoundsInParent().getMinX());
                line.setScaleX(1);
                double w0 = start.getBoundsInParent().getWidth();
                double w1 = end.getBoundsInParent().getWidth();
                line.resize(w0, 2);
                if (Motion.isReduced() || from == selected) {
                    line.resize(w1, 2);
                    line.setTranslateX(end.getBoundsInParent().getMinX());
                    return;
                }
                javafx.beans.property.DoubleProperty w = new javafx.beans.property.SimpleDoubleProperty(w0);
                w.addListener((ob, x, nw) -> line.resize(nw.doubleValue(), 2));
                new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.millis(420),
                        new javafx.animation.KeyValue(line.translateXProperty(), end.getBoundsInParent().getMinX(), Motion.EMPHASIZED),
                        new javafx.animation.KeyValue(w, w1, Motion.EMPHASIZED))).play();
            }
        });
        return bar;
    }

    private static final java.util.Map<String, Integer> LAST_TAB = new java.util.concurrent.ConcurrentHashMap<>();

    /** En-tête de grille : libellés et largeurs (≤ 0 = extensible). */
    static HBox gridHead(String[] labels, double[] widths) {
        HBox h = new HBox(12);
        h.getStyleClass().add("grid-head");
        for (int i = 0; i < labels.length; i++) h.getChildren().add(cell(Ui.label(labels[i]), widths[i]));
        return h;
    }

    static HBox gridRow(Node[] cells, double[] widths, Runnable onClick) {
        HBox r = new HBox(12);
        r.getStyleClass().add("grid-row");
        for (int i = 0; i < cells.length; i++) r.getChildren().add(cell(cells[i], widths[i]));
        if (onClick != null) {
            r.getStyleClass().add("clickable");
            r.setOnMouseClicked(e -> onClick.run());
        }
        return r;
    }

    private static Node cell(Node n, double w) {
        if (w > 0) {
            StackPane box = new StackPane(n);
            box.setAlignment(Pos.CENTER_LEFT);
            box.setMinWidth(w);
            box.setPrefWidth(w);
            box.setMaxWidth(w);
            return box;
        }
        StackPane box = new StackPane(n);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMinWidth(80);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** Deux lignes : texte principal + secondaire. */
    static VBox twoLines(String main, String sub) {
        Label a = Ui.label(main, "grid-strong");
        a.setWrapText(true);
        VBox v = new VBox(1, a);
        if (sub != null && !sub.isBlank()) {
            Label b = Ui.label(sub, "footnote", "muted");
            b.setWrapText(true);
            b.setMinWidth(0);
            v.getChildren().add(b);
        }
        a.setMinWidth(0);
        return v;
    }

    /** Jauge horizontale 0–100 (tons : ok, warn, bad, info). */
    static StackPane gauge(double pct, String tone, double width) {
        Region track = new Region();
        track.getStyleClass().add("gauge-track");
        Region fill = new Region();
        fill.getStyleClass().addAll("gauge-fill", tone);
        double p = Math.max(0, Math.min(100, pct));
        track.setPrefSize(width, 6);
        track.setMaxHeight(6);
        fill.setMaxHeight(6);
        double target = Math.max(p > 0 ? 4 : 0, width * p / 100);
        fill.setMaxWidth(target);
        Motion.growWidth(fill, target, javafx.util.Duration.millis(180));
        StackPane s = new StackPane(track, fill);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        s.setMaxWidth(width);
        s.setPrefWidth(width);
        return s;
    }

    static Label score(Integer v) {
        Label l = new Label(v == null ? "—" : String.valueOf(v));
        l.getStyleClass().addAll("score-badge", v == null ? "score-mid" : v >= 70 ? "score-good" : v >= 50 ? "score-mid" : "score-bad");
        Motion.pop(l, javafx.util.Duration.millis(220));
        return l;
    }

    // ------------------------------------------------------------------ formats

    static String xaf(BigDecimal v) {
        if (v == null) return "—";
        NumberFormat f = NumberFormat.getIntegerInstance(FR);
        return f.format(v.setScale(0, RoundingMode.HALF_UP)) + " FCFA";
    }

    static String compact(BigDecimal v) {
        if (v == null) return "—";
        double d = v.doubleValue();
        if (Math.abs(d) >= 1_000_000) return String.format(FR, "%.1f M", d / 1_000_000).replace(".0 M", " M");
        if (Math.abs(d) >= 10_000) return String.format(FR, "%.0f k", d / 1000);
        return NumberFormat.getIntegerInstance(FR).format(Math.round(d));
    }

    static String km(BigDecimal v) {
        return v == null ? "—" : NumberFormat.getIntegerInstance(FR).format(v.setScale(0, RoundingMode.HALF_UP)) + " km";
    }

    static String num(BigDecimal v) {
        if (v == null) return "—";
        return v.stripTrailingZeros().scale() <= 0 ? NumberFormat.getIntegerInstance(FR).format(v) : v.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
