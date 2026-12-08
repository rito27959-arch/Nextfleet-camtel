package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fond animé « réseau en mouvement » des écrans de marque : trame de points façon carte, itinéraires courbes et
 * comètes lumineuses qui les parcourent en laissant une traîne qui s'efface (à la manière des TripsLayer de
 * deck.gl), relais qui pulsent aux extrémités. Purement décoratif : aucune donnée réelle n'est représentée.
 *
 * <p>Le rendu s'arrête dès que le nœud quitte la scène ; avec la réduction de mouvement, une seule image fixe.
 */
public final class RouteField extends Region {

    private record Route(double[] p, double speed, double phase, Color color, double width) {
        double[] at(double u) {
            double a = 1 - u;
            double x = a * a * a * p[0] + 3 * a * a * u * p[2] + 3 * a * u * u * p[4] + u * u * u * p[6];
            double y = a * a * a * p[1] + 3 * a * a * u * p[3] + 3 * a * u * u * p[5] + u * u * u * p[7];
            return new double[]{x, y};
        }
    }

    private final Canvas canvas = new Canvas();
    private final List<Route> routes = new ArrayList<>();
    private final double density;
    private double left;
    private final AnimationTimer timer;
    private long t0 = -1;
    private double lastT;

    /** @param seed graine (même graine = même dessin), @param count nombre d'itinéraires, @param density trame (0 = aucune) */
    public RouteField(long seed, int count, double density) {
        this.density = density;
        getChildren().add(canvas);
        setMouseTransparent(true);
        setMinSize(0, 0);
        Random r = new Random(seed);
        Color[] palette = {Color.web("#2BB3F3"), Color.web("#5CC8FF"), Color.web("#1F7AE0"), Color.WHITE};
        for (int i = 0; i < count; i++) {
            boolean horizontal = r.nextDouble() < 0.6;
            double[] p = new double[8];
            if (horizontal) {
                p[0] = -0.1; p[1] = r.nextDouble();
                p[6] = 1.1; p[7] = r.nextDouble();
            } else {
                p[0] = r.nextDouble(); p[1] = -0.1;
                p[6] = r.nextDouble(); p[7] = 1.1;
            }
            p[2] = r.nextDouble(); p[3] = r.nextDouble();
            p[4] = r.nextDouble(); p[5] = r.nextDouble();
            routes.add(new Route(p, 0.035 + r.nextDouble() * 0.06, r.nextDouble(),
                    palette[r.nextInt(palette.length)], 1.0 + r.nextDouble() * 1.4));
        }
        timer = new AnimationTimer() {
            @Override public void handle(long now) {
                if (t0 < 0) t0 = now;
                lastT = (now - t0) / 1e9;
                draw(lastT);
            }
        };
        sceneProperty().addListener((o, a, s) -> {
            if (s == null) timer.stop();
            else if (!Motion.isReduced()) timer.start();
        });
    }

    /** Réserve la partie gauche (fraction de largeur) au texte : les itinéraires n'occupent que la droite. */
    public RouteField keepLeftClear(double fraction) {
        this.left = fraction;
        return this;
    }

    @Override protected void layoutChildren() {
        double w = getWidth(), h = getHeight();
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
            draw(Motion.isReduced() ? 4.0 : lastT);
        }
    }

    private void draw(double t) {
        double w = canvas.getWidth(), h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);

        // trame de points (évoque une carte, sans en être une)
        if (density > 0) {
            double step = 26 / density;
            g.setFill(Color.rgb(255, 255, 255, 0.07));
            for (double y = step / 2; y < h; y += step)
                for (double x = step / 2; x < w; x += step) g.fillOval(x - 0.9, y - 0.9, 1.8, 1.8);
        }

        g.setLineCap(StrokeLineCap.ROUND);
        for (Route rt : routes) {
            // itinéraire entier, très discret
            g.setStroke(rt.color.deriveColor(0, 1, 1, 0.10));
            g.setLineWidth(rt.width);
            g.beginPath();
            double[] s = px(rt.at(0), w, h);
            g.moveTo(s[0], s[1]);
            for (int k = 1; k <= 48; k++) {
                double[] q = px(rt.at(k / 48.0), w, h);
                g.lineTo(q[0], q[1]);
            }
            g.stroke();

            // comète et sa traîne
            double u = (rt.phase + t * rt.speed) % 1.0;
            double tail = 0.20;
            int steps = 26;
            double[] prev = null;
            g.setLineCap(StrokeLineCap.BUTT);
            for (int k = 0; k <= steps; k++) {
                double uu = u - tail + tail * k / steps;
                if (uu < 0) { prev = null; continue; }
                double[] q = px(rt.at(uu), w, h);
                if (prev != null) {
                    double f = (double) k / steps;
                    g.setStroke(rt.color.deriveColor(0, 1, 1, 0.75 * f * f));
                    g.setLineWidth(rt.width + 2.2 * f);
                    g.strokeLine(prev[0], prev[1], q[0], q[1]);
                }
                prev = q;
            }
            g.setLineCap(StrokeLineCap.ROUND);
            double[] head = px(rt.at(u), w, h);
            glow(g, head[0], head[1], 14, rt.color, 0.55);
            g.setFill(Color.WHITE);
            g.fillOval(head[0] - 2.4, head[1] - 2.4, 4.8, 4.8);
        }

        // relais : anneaux qui pulsent
        for (int i = 0; i < routes.size(); i += 2) {
            Route rt = routes.get(i);
            double[] q = px(rt.at(0.5), w, h);
            double ph = (t * 0.6 + i * 0.37) % 1.0;
            g.setStroke(Color.rgb(92, 200, 255, 0.45 * (1 - ph)));
            g.setLineWidth(1.2);
            double rr = 4 + 18 * ph;
            g.strokeOval(q[0] - rr, q[1] - rr, rr * 2, rr * 2);
            g.setFill(Color.rgb(160, 225, 255, 0.85));
            g.fillOval(q[0] - 2, q[1] - 2, 4, 4);
        }
    }

    private double[] px(double[] n, double w, double h) {
        return new double[]{(left + n[0] * (1 - left)) * w, n[1] * h};
    }

    private static void glow(GraphicsContext g, double x, double y, double r, Color c, double a) {
        g.setFill(new RadialGradient(0, 0, x, y, r, false, CycleMethod.NO_CYCLE,
                new Stop(0, c.deriveColor(0, 1, 1, a)), new Stop(1, c.deriveColor(0, 1, 1, 0))));
        g.fillOval(x - r, y - r, r * 2, r * 2);
    }
}
