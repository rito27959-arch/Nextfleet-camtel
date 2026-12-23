package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.List;

/**
 * Graphiques dessinés en formes JavaFX (aucune bibliothèque) : barres empilées horizontales, colonnes en pilules,
 * anneau, mini-courbe. Les couleurs sont des classes CSS ({@code viz-c0…5}, {@code viz-col}, {@code viz-spark}) qui
 * pointent vers les aplats du design system ; chaque série a sa légende (la couleur n'est jamais la seule
 * information : valeurs et libellés sont toujours écrits).
 */
final class Viz {

    /** Palette catégorielle : classes CSS (indigo, mandarine, rose, vert, encre, encre tertiaire). */
    static final String[] PALETTE = {"viz-c0", "viz-c1", "viz-c2", "viz-c3", "viz-c4", "viz-c5"};

    private Viz() { }

    /** Série : libellé, valeur, classe de couleur ({@link #PALETTE}). */
    record Segment(String label, double value, String style) { }

    /** Légende horizontale. */
    static HBox legend(List<Segment> s) {
        HBox h = new HBox(14);
        h.setAlignment(Pos.CENTER_LEFT);
        for (Segment g : s) {
            Region dot = new Region();
            dot.getStyleClass().addAll("legend-dot", g.style());
            HBox item = new HBox(6, dot, Ui.label(g.label(), "legend-label"));
            item.setAlignment(Pos.CENTER_LEFT);
            h.getChildren().add(item);
        }
        return h;
    }

    /** Barre empilée horizontale proportionnelle à {@code max} (comparaison entre lignes). */
    static Node stackedBar(List<Segment> segs, double max, double width, double height) {
        HBox bar = new HBox(1.5);
        bar.setMaxWidth(width);
        bar.setPrefWidth(width);
        bar.setMinHeight(height);
        bar.setMaxHeight(height);
        double total = segs.stream().mapToDouble(Segment::value).sum();
        double scaled = max <= 0 ? 0 : width * total / max;
        for (Segment g : segs) {
            if (g.value() <= 0) continue;
            Region r = new Region();
            double w = Math.max(2, scaled * g.value() / Math.max(1e-9, total));
            r.setPrefWidth(w);
            r.setMinWidth(w);
            r.setMaxWidth(w);
            r.getStyleClass().addAll("viz-seg", g.style());
            Motion.growWidth(r, w, javafx.util.Duration.millis(160 + 70L * bar.getChildren().size()));
            r.setMinWidth(0);
            Tooltip.install(r, new Tooltip(g.label() + " : " + Console.compact(java.math.BigDecimal.valueOf(g.value())) + " FCFA"));
            bar.getChildren().add(r);
        }
        StackPane host = new StackPane(bar);
        host.setAlignment(Pos.CENTER_LEFT);
        host.setPrefWidth(width);
        return host;
    }

    /**
     * Barres verticales avec étiquettes d'axe ; la barre {@code highlight} prend la couleur d'accent, les autres une
     * teinte claire (lecture « Flighty » : on voit d'abord ce qui compte).
     */
    static Node columns(List<String> labels, List<Double> values, int highlight, String unit, double height) {
        double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        HBox cols = new HBox(10);
        cols.setAlignment(Pos.BOTTOM_CENTER);
        cols.setPrefHeight(height);
        for (int i = 0; i < values.size(); i++) {
            double v = values.get(i);
            Region bar = new Region();
            double h = max <= 0 ? 2 : Math.max(3, (height - 38) * v / max);
            bar.setMinHeight(h);
            bar.setPrefHeight(h);
            bar.setMaxHeight(h);
            bar.setPrefWidth(28);
            bar.setMaxWidth(36);
            boolean hi = i == highlight;
            bar.getStyleClass().add("viz-col");
            if (hi) bar.getStyleClass().add("viz-col-hi");
            Tooltip.install(bar, new Tooltip(labels.get(i) + " : " + format(v) + (unit == null ? "" : " " + unit)));
            Label val = Ui.label(format(v), "viz-value");
            if (!hi) val.getStyleClass().add("muted");
            Label lab = Ui.label(labels.get(i), "viz-axis");
            VBox c = new VBox(4, val, bar, lab);
            c.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(c, Priority.ALWAYS);
            c.setMaxWidth(Double.MAX_VALUE);
            grow(bar, h);
            cols.getChildren().add(c);
        }
        return cols;
    }

    /** Anneau de répartition avec total au centre. */
    static StackPane donut(List<Segment> segs, double radius, String centerValue, String centerLabel) {
        Pane p = new Pane();
        double total = segs.stream().mapToDouble(Segment::value).sum();
        double start = 90;
        double size = radius * 2 + 16;
        p.setPrefSize(size, size);
        p.setMinSize(size, size);
        Circle track = new Circle(size / 2, size / 2, radius);
        track.getStyleClass().add("viz-track");
        track.setStrokeWidth(16);
        p.getChildren().add(track);
        for (Segment g : segs) {
            if (g.value() <= 0 || total <= 0) continue;
            double extent = -360 * g.value() / total;
            Arc a = new Arc(size / 2, size / 2, radius, radius, start, extent + (Math.abs(extent) > 4 ? 1.6 : 0));
            a.setType(ArcType.OPEN);
            a.getStyleClass().addAll("viz-arc", g.style());
            a.setStrokeWidth(16);
            a.setStrokeLineCap(StrokeLineCap.BUTT);
            Tooltip.install(a, new Tooltip(g.label() + " : " + Math.round(100 * g.value() / total) + " %"));
            p.getChildren().add(a);
            if (!Motion.isReduced()) {
                double len = a.getLength();
                a.setLength(0);
                Timeline t = new Timeline(new KeyFrame(Duration.millis(520), new KeyValue(a.lengthProperty(), len, Motion.EMPHASIZED)));
                t.setDelay(Duration.millis(160 + 260 * (start - 90) / -360.0 * 2.2));
                t.play();
            }
            start += extent;
        }
        Label v = Ui.label(centerValue, "viz-donut-center");
        Label l = Ui.label(centerLabel, "kpi-foot");
        // le centre reste dans le trou de l'anneau (rayon intérieur moins une marge)
        double inner = 2 * (radius - 8) - 12;
        l.setMaxWidth(inner);
        l.setWrapText(true);
        l.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        v.setMaxWidth(inner);
        VBox c = new VBox(0, v, l);
        c.setAlignment(Pos.CENTER);
        c.setMaxSize(inner, inner);
        return new StackPane(p, c);
    }

    /** Mini-courbe (tendance) sur la largeur donnée ; couleurs : classes viz-spark (jetons d'accent). */
    static Node spark(List<Double> values, double width, double height) {
        Pane p = new Pane();
        p.setPrefSize(width, height);
        p.setMinSize(width, height);
        p.setMaxSize(width, height);
        if (values == null || values.size() < 2) return p;
        double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double span = Math.max(1e-9, max - min);
        double step = width / (values.size() - 1);
        javafx.scene.shape.Polyline line = new javafx.scene.shape.Polyline();
        javafx.scene.shape.Polygon area = new javafx.scene.shape.Polygon();
        area.getPoints().addAll(0d, height);
        for (int i = 0; i < values.size(); i++) {
            double x = i * step;
            double y = height - 2 - (values.get(i) - min) / span * (height - 4);
            line.getPoints().addAll(x, y);
            area.getPoints().addAll(x, y);
        }
        area.getPoints().addAll(width, height);
        area.getStyleClass().add("viz-spark-area");
        line.getStyleClass().add("viz-spark");
        line.setStrokeWidth(2.4);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        double lx = (values.size() - 1) * step;
        double ly = height - 2 - (values.get(values.size() - 1) - min) / span * (height - 4);
        Circle end = new Circle(lx, ly, 4);
        end.getStyleClass().add("viz-spark-end");
        p.getChildren().addAll(area, line, end);
        Motion.drawOn(p, width, height, javafx.util.Duration.millis(200));
        return p;
    }

    /** Ligne verticale de repère (ex. « maintenant » sur un planning) : aplat mandarine. */
    static Line rule(double x, double h) {
        Line l = new Line(x, 0, x, h);
        l.getStyleClass().add("viz-rule");
        l.setStrokeWidth(3);
        return l;
    }

    private static void grow(Region bar, double target) {
        if (Motion.isReduced()) return;
        bar.setMinHeight(2);
        bar.setPrefHeight(2);
        bar.setMaxHeight(2);
        Timeline t = new Timeline(new KeyFrame(Motion.EXTRA_LONG,
                new KeyValue(bar.minHeightProperty(), target, Motion.SPRING_GENTLE),
                new KeyValue(bar.prefHeightProperty(), target, Motion.SPRING_GENTLE),
                new KeyValue(bar.maxHeightProperty(), target, Motion.SPRING_GENTLE)));
        t.setDelay(Duration.millis(120));
        t.play();
    }

    private static String format(double v) {
        if (Math.abs(v) < 100 && v != Math.rint(v)) return String.format(java.util.Locale.FRANCE, "%.1f", v);
        return Console.compact(java.math.BigDecimal.valueOf(v));
    }
}
