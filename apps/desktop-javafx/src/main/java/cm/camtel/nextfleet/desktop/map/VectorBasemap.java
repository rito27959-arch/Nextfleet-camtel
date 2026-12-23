package cm.camtel.nextfleet.desktop.map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import cm.camtel.nextfleet.designsystem.NfJetons;
import javafx.scene.paint.Color;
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

    /**
     * Couleurs du fond, lues dans les jetons {@code color.map.*} du design system pour le thème actif (la carte se
     * redessine quand le thème change). Les variantes atténuées sont dérivées des jetons, jamais inventées.
     */
    public record Palette(Color land, Color water, Color road, Color label) {
        public static Palette of(boolean dark) {
            return new Palette(NfJetons.Couleur.MAP_LAND.valeur(dark), NfJetons.Couleur.MAP_WATER.valeur(dark),
                    NfJetons.Couleur.MAP_ROAD.valeur(dark), NfJetons.Couleur.MAP_LABEL.valeur(dark));
        }
    }

    /**
     * Dessine le fond sur toute la zone (direction « Haute tension » : terre lavande pâle, rues blanches épaisses,
     * eau claire, étiquettes en encre secondaire). {@code detail} : 0 (pays entier) à 1 (région) — règle la densité
     * des routes secondaires et des noms de villes.
     */
    public void draw(GraphicsContext g, Projector p, double w, double h, double detail, Palette c) {
        draw(g, p, w, h, detail, c, java.util.List.of());
    }

    /**
     * @param avoid rectangles {x, y, largeur, hauteur} occupés par les marqueurs et leurs étiquettes : un nom de ville qui
     *              les toucherait n'est pas dessiné (on masque la ville sous un véhicule, jamais l'inverse)
     */
    public void draw(GraphicsContext g, Projector p, double w, double h, double detail, Palette c, java.util.List<double[]> avoid) {
        // hors du pays : terre légèrement plus sourde ; le Cameroun ressort en aplat
        g.setFill(c.land().interpolate(c.label(), 0.10));
        g.fillRect(0, 0, w, h);

        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);

        for (double[] ring : cameroon) {
            path(g, p, ring);
            g.setFill(c.land());
            g.fill();
        }
        stroke(g, p, cameroon, c.label().deriveColor(0, 1, 1, 0.45), 1.6);
        stroke(g, p, borders, c.label().deriveColor(0, 1, 1, 0.25), 1);
        g.setLineDashes(4, 6);
        stroke(g, p, regions, c.label().deriveColor(0, 1, 1, 0.22), 1);
        g.setLineDashes((double[]) null);

        for (double[] ring : lakes) {
            path(g, p, ring);
            g.setFill(c.water());
            g.fill();
        }
        stroke(g, p, rivers, c.water(), 2.2 + 2 * detail);

        // routes : secondaires fines, grands axes épais (rues blanches de la planche)
        if (detail > 0.15) stroke(g, p, minor, c.road(), 1.5 + 2 * detail);
        stroke(g, p, major, c.road(), 4 + 5 * detail);

        // villes
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        long minPop = detail > 0.6 ? 0 : detail > 0.3 ? 60_000 : 250_000;
        for (City city : cities) {
            if (city.pop < minPop) continue;
            double[] q = p.project(city.lat, city.lon);
            if (q[0] < -80 || q[1] < -20 || q[0] > w + 80 || q[1] > h + 20) continue;
            boolean big = city.pop >= 1_000_000;
            double r = big ? 4 : city.pop >= 250_000 ? 3 : 2.2;
            double labelW = city.name.length() * (big ? 8.6 : 7.4) + r + 6;
            if (hits(avoid, q[0] - r - 4, q[1] - 11, labelW + r + 8, 22)) continue;
            g.setFill(c.label());
            g.fillRect(q[0] - r, q[1] - r, r * 2, r * 2);
            g.setFont(Font.font(big ? "NF Inter" : "NF Inter SemiBold", big ? FontWeight.BOLD : FontWeight.NORMAL, big ? 14 : 12));
            g.setFill(c.label());
            g.fillText(city.name, q[0] + r + 6, q[1]);
        }
    }

    private static boolean hits(java.util.List<double[]> rects, double x, double y, double w, double h) {
        for (double[] r : rects) {
            if (x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1]) return true;
        }
        return false;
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
