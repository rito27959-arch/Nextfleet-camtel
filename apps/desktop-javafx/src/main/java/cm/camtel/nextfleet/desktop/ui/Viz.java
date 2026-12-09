package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.Interpolator;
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
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.List;

/**
 * Graphiques de la console, dessinés en formes JavaFX (aucune bibliothèque) : barres empilées horizontales, barres
 * verticales, anneau, mini-courbe. Palette fixe et lisible en clair comme en sombre ; chaque série a sa légende
 * (la couleur n'est jamais la seule information : valeurs et libellés sont toujours écrits).
 */
final class Viz {

    /** Palette catégorielle (bleu CAMTEL, cyan de signature, ambre, violet, rose, ardoise). */
    static final String[] PALETTE = {"#0057B8", "#00AEEF", "#F59E0B", "#7C5CFF", "#E5484D", "#94A3B8"};

    private Viz() { }

    record Segment(String label, double value, String color) { }

    /** Légende horizontale. */
    static HBox legend(List<Segment> s) {
        HBox h = new HBox(14);
        h.setAlignment(Pos.CENTER_LEFT);
        for (Segment g : s) {
            Region dot = new Region();
            dot.getStyleClass().add("legend-dot");
            dot.setStyle("-fx-background-color: " + g.color() + ";");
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
            r.setStyle("-fx-background-color: " + g.color() + "; -fx-background-radius: 3;");
            Motion.growWidth(r, w, javafx.util.Duration.millis(160 + 70L * bar.getChildren().size()));
            r.setMinWidth(0);
            Tooltip.install(r, new Tooltip(g.label() + " : " + Console.compact(java.math.BigDecimal.valueOf(g.value())) + " F"));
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
            bar.setPrefWidth(26);
            bar.setMaxWidth(34);
            boolean hi = i == highlight;
            bar.setStyle("-fx-background-radius: 5 5 2 2; -fx-background-color: "
                    + (hi ? "linear-gradient(to top, #0057B8, #1F7AE0)" : "rgba(0, 87, 184, 0.20)") + ";");
            Tooltip.install(bar, new Tooltip(labels.get(i) + " : " + format(v) + (unit == null ? "" : " " + unit)));
            Label val = Ui.label(hi ? format(v) : "", "viz-value");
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
        Circle track = new Circle(size / 2, size / 2, radius, Color.TRANSPARENT);
        track.setStroke(Color.web("#94A3B8", 0.18));
        track.setStrokeWidth(12);
        p.getChildren().add(track);
        for (Segment g : segs) {
            if (g.value() <= 0 || total <= 0) continue;
            double extent = -360 * g.value() / total;
            Arc a = new Arc(size / 2, size / 2, radius, radius, start, extent + (Math.abs(extent) > 4 ? 1.6 : 0));
            a.setType(ArcType.OPEN);
            a.setFill(Color.TRANSPARENT);
            a.setStroke(Color.web(g.color()));
            a.setStrokeWidth(12);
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
        Label v = Ui.label(centerValue, "kpi-figure");
        v.setStyle("-fx-font-size: 20px;");
        VBox c = new VBox(0, v, Ui.label(centerLabel, "kpi-foot"));
        c.setAlignment(Pos.CENTER);
        return new StackPane(p, c);
    }

    /** Mini-courbe (tendance) sur la largeur donnée. */
    static Node spark(List<Double> values, double width, double height, String color) {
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
        area.setFill(Color.web(color, 0.10));
        line.setStroke(Color.web(color));
        line.setStrokeWidth(1.8);
        line.setFill(null);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        double lx = (values.size() - 1) * step;
        double ly = height - 2 - (values.get(values.size() - 1) - min) / span * (height - 4);
        Circle end = new Circle(lx, ly, 2.6, Color.web(color));
        p.getChildren().addAll(area, line, end);
        Motion.drawOn(p, width, height, javafx.util.Duration.millis(200));
        return p;
    }

    /** Ligne verticale de repère (ex. « maintenant » sur un planning). */
    static Line rule(double x, double h, String color) {
        Line l = new Line(x, 0, x, h);
        l.setStroke(Color.web(color));
        l.setStrokeWidth(2);
        return l;
    }

    static Rectangle block(double w, double h, String color, double arc) {
        Rectangle r = new Rectangle(w, h, Color.web(color));
        r.setArcWidth(arc);
        r.setArcHeight(arc);
        return r;
    }

    private static void grow(Region bar, double target) {
        if (Motion.isReduced()) return;
        bar.setMinHeight(2);
        bar.setPrefHeight(2);
        bar.setMaxHeight(2);
        Timeline t = new Timeline(new KeyFrame(Duration.millis(520),
                new KeyValue(bar.minHeightProperty(), target, Interpolator.SPLINE(0.2, 0.8, 0.2, 1)),
                new KeyValue(bar.prefHeightProperty(), target, Interpolator.SPLINE(0.2, 0.8, 0.2, 1)),
                new KeyValue(bar.maxHeightProperty(), target, Interpolator.SPLINE(0.2, 0.8, 0.2, 1))));
        t.setDelay(Duration.millis(120));
        t.play();
    }

    private static String format(double v) {
        return Console.compact(java.math.BigDecimal.valueOf(v));
    }
}
