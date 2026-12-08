package cm.camtel.nextfleet.desktop.map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Fond de carte vectoriel « nuit » du Cameroun, embarqué et donc disponible HORS LIGNE : frontière nationale,
 * frontières voisines, régions, grands axes et routes, fleuves, lacs, villes. Données Natural Earth 1:10 m
 * (domaine public), extraites par tools/ et simplifiées (≈ 120 Ko). Précision de l'ordre du kilomètre : suffisante pour
 * situer un véhicule à l'échelle du pays ou d'une région, pas pour la navigation à la rue (les tuiles « Plan » le
 * permettent quand un serveur de tuiles est configuré).
 */
public final class VectorBasemap {

    /** Projection géographique → écran fournie par la carte qui dessine. */
    @FunctionalInterface
    public interface Projector {
        /** @return {x, y} en pixels de la zone de dessin */
        double[] project(double lat, double lon);
    }

    private record City(String name, double lat, double lon, long pop) { }

    private static volatile VectorBasemap instance;

    private final List<double[]> cameroon = new ArrayList<>();
    private final List<double[]> borders = new ArrayList<>();
    private final List<double[]> regions = new ArrayList<>();
    private final List<double[]> major = new ArrayList<>();
    private final List<double[]> minor = new ArrayList<>();
    private final List<double[]> rivers = new ArrayList<>();
    private final List<double[]> lakes = new ArrayList<>();
    private final List<City> cities = new ArrayList<>();

    /** Chargé une fois, à la première carte ; {@code null} si la ressource manque (la carte reste utilisable). */
    public static VectorBasemap get() {
        if (instance == null) {
            synchronized (VectorBasemap.class) {
                if (instance == null) instance = load();
            }
        }
        return instance;
    }

    private static VectorBasemap load() {
        try (InputStream in = VectorBasemap.class.getResourceAsStream("/cm/camtel/nextfleet/desktop/map/cameroun-basemap.json")) {
            if (in == null) return null;
            JsonNode root = new ObjectMapper().readTree(in);
            VectorBasemap b = new VectorBasemap();
            read(root.path("cameroon"), b.cameroon);
            read(root.path("borders"), b.borders);
            read(root.path("regions"), b.regions);
            read(root.path("roads").path("major"), b.major);
            read(root.path("roads").path("minor"), b.minor);
            read(root.path("rivers"), b.rivers);
            read(root.path("lakes"), b.lakes);
            for (JsonNode c : root.path("cities")) {
                b.cities.add(new City(c.path("n").asText(), c.path("lat").asDouble(), c.path("lon").asDouble(), c.path("pop").asLong()));
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    /** Chaque ligne est stockée à plat : lon0, lat0, lon1, lat1… */
    private static void read(JsonNode arr, List<double[]> out) {
        for (JsonNode line : arr) {
            double[] flat = new double[line.size() * 2];
            int i = 0;
            for (JsonNode p : line) {
                flat[i++] = p.get(0).asDouble();
                flat[i++] = p.get(1).asDouble();
            }
            out.add(flat);
        }
    }

    // ------------------------------------------------------------------ rendu

    private static final Color BG_CENTER = Color.web("#0A1C38");
    private static final Color BG_EDGE = Color.web("#040B18");
    private static final Color LAND = Color.web("#0C2244");
    private static final Color BORDER = Color.web("#2BB3F3");

    /**
     * Dessine le fond sur toute la zone. {@code detail} : 0 (pays entier) à 1 (région) — règle la densité des
     * routes secondaires et des noms de villes.
     */
    public void draw(GraphicsContext g, Projector p, double w, double h, double detail) {
        g.setFill(new RadialGradient(0, 0, w * 0.5, h * 0.45, Math.max(w, h) * 0.8, false, CycleMethod.NO_CYCLE,
                new Stop(0, BG_CENTER), new Stop(1, BG_EDGE)));
        g.fillRect(0, 0, w, h);

        // trame de points fine (lecture des distances, effet « écran de contrôle »)
        g.setFill(Color.rgb(120, 170, 255, 0.06));
        for (double y = 12; y < h; y += 24) for (double x = 12; x < w; x += 24) g.fillRect(x, y, 1.2, 1.2);

        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);

        // territoire : remplissage et lisière lumineuse
        for (double[] ring : cameroon) {
            path(g, p, ring);
            g.setFill(LAND);
            g.fill();
        }
        stroke(g, p, cameroon, BORDER.deriveColor(0, 1, 1, 0.10), 9);
        stroke(g, p, cameroon, BORDER.deriveColor(0, 1, 1, 0.55), 1.4);
        stroke(g, p, borders, Color.rgb(120, 160, 210, 0.22), 1);
        g.setLineDashes(4, 5);
        stroke(g, p, regions, Color.rgb(120, 170, 230, 0.16), 1);
        g.setLineDashes((double[]) null);

        for (double[] ring : lakes) {
            path(g, p, ring);
            g.setFill(Color.rgb(30, 110, 220, 0.20));
            g.fill();
        }
        stroke(g, p, rivers, Color.rgb(40, 130, 240, 0.28), 1.1);

        // routes : secondaires discrètes, grands axes en néon
        if (detail > 0.15) stroke(g, p, minor, Color.rgb(140, 190, 255, 0.10 + 0.16 * detail), 1);
        stroke(g, p, major, Color.rgb(43, 179, 243, 0.10), 6);
        stroke(g, p, major, Color.rgb(150, 215, 255, 0.55), 1.3);

        // villes
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        long minPop = detail > 0.6 ? 0 : detail > 0.3 ? 60_000 : 250_000;
        for (City c : cities) {
            if (c.pop < minPop) continue;
            double[] q = p.project(c.lat, c.lon);
            if (q[0] < -80 || q[1] < -20 || q[0] > w + 80 || q[1] > h + 20) continue;
            boolean big = c.pop >= 1_000_000;
            double r = big ? 4 : c.pop >= 250_000 ? 3 : 2.2;
            g.setFill(new RadialGradient(0, 0, q[0], q[1], r * 4, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(120, 200, 255, 0.35)), new Stop(1, Color.rgb(120, 200, 255, 0))));
            g.fillOval(q[0] - r * 4, q[1] - r * 4, r * 8, r * 8);
            g.setFill(Color.rgb(220, 238, 255, 0.95));
            g.fillOval(q[0] - r, q[1] - r, r * 2, r * 2);
            g.setFont(Font.font("Inter", big ? FontWeight.BOLD : FontWeight.SEMI_BOLD, big ? 13 : 11));
            g.setFill(Color.rgb(200, 222, 248, big ? 0.92 : 0.70));
            g.fillText(c.name, q[0] + r + 5, q[1]);
        }
    }

    private static void path(GraphicsContext g, Projector p, double[] flat) {
        g.beginPath();
        for (int i = 0; i < flat.length; i += 2) {
            double[] q = p.project(flat[i + 1], flat[i]);
            if (i == 0) g.moveTo(q[0], q[1]);
            else g.lineTo(q[0], q[1]);
        }
        g.closePath();
    }

    private static void stroke(GraphicsContext g, Projector p, List<double[]> lines, Color c, double width) {
        g.setStroke(c);
        g.setLineWidth(width);
        for (double[] flat : lines) {
            g.beginPath();
            for (int i = 0; i < flat.length; i += 2) {
                double[] q = p.project(flat[i + 1], flat[i]);
                if (i == 0) g.moveTo(q[0], q[1]);
                else g.lineTo(q[0], q[1]);
            }
            g.stroke();
        }
    }
}
