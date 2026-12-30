import cm.camtel.nextfleet.designsystem.NfJetons;
import javafx.application.Platform;
import javafx.css.CssParser;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vérification JavaFX du CSS GÉNÉRÉ :
 *  1. les deux feuilles se chargent sans erreur d'analyse (CssParser.errorsProperty) ;
 *  2. aucune variable non résolue ni avertissement CSS pendant l'application des styles (journal « javafx.css ») ;
 *  3. chaque couleur -nf-color-… résolue par JavaFX = valeur source (build/resolu/jetons-*.json), clair et sombre ;
 *  4. tailles rendues des cibles (boutons, champs) ≥ jetons ;
 *  5. capture PNG du catalogue (clair | sombre).
 * Usage : java CatalogueFx <build> <capture.png>
 */
public class CatalogueFx {
    static final List<String> echecs = new ArrayList<>();
    static final List<String> journalCss = Collections.synchronizedList(new ArrayList<>());
    static int verifs = 0;

    static void verifier(boolean ok, String msg) { verifs++; if (!ok) echecs.add(msg); }

    static Map<String, String> lireJsonPlat(Path f) throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        Matcher x = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(\"([^\"]*)\"|[-0-9.]+)").matcher(Files.readString(f));
        while (x.find()) m.put(x.group(1), x.group(3) != null ? x.group(3) : x.group(2));
        return m;
    }

    public static void main(String[] args) throws Exception {
        Path build = Path.of(args[0]);
        File png = new File(args[1]);
        String jetons = build.resolve("javafx/nexfleet-jetons.css").toUri().toString();
        String composants = build.resolve("javafx/nexfleet-composants.css").toUri().toString();
        Map<String, String> clair = lireJsonPlat(build.resolve("resolu/jetons-clair.json"));
        Map<String, String> sombre = lireJsonPlat(build.resolve("resolu/jetons-sombre.json"));
        for (String k : Files.readString(build.resolve("resolu/jetons-clair.json")).split("\n")) {
            Matcher m = Pattern.compile("\"police\\.typography\\.([a-z-]+)\"").matcher(k);
            if (m.find()) STYLES.add(m.group(1));
        }
        Matcher ma = Pattern.compile("^\\.nf-aplat-([a-z-]+) \\{", Pattern.MULTILINE).matcher(Files.readString(build.resolve("javafx/nexfleet-composants.css")));
        while (ma.find()) APLATS.add(ma.group(1));

        Handler h = new Handler() {
            @Override public void publish(LogRecord r) { if (r.getLevel().intValue() >= Level.WARNING.intValue()) journalCss.add(r.getLoggerName() + " : " + r.getMessage()); }
            @Override public void flush() {}
            @Override public void close() {}
        };
        for (String nom : List.of("javafx.css", "javafx.scene.CssStyleHelper", "")) Logger.getLogger(nom).addHandler(h);

        CountDownLatch fin = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                // 1. analyse
                CssParser.errorsProperty().clear();
                for (String u : List.of(jetons, composants)) new CssParser().parse(new java.net.URL(u));
                for (CssParser.ParseError e : CssParser.errorsProperty()) echecs.add("analyse CSS : " + e);
                verifs++;

                WritableImage a = rendre(false, jetons, composants, clair);
                WritableImage b = rendre(true, jetons, composants, sombre);
                WritableImage cd = conduite(jetons, composants, clair);
                for (CssParser.ParseError e : CssParser.errorsProperty()) if (!echecs.contains("analyse CSS : " + e)) echecs.add("CSS (application) : " + e);

                BufferedImage ia = SwingFXUtils.fromFXImage(a, null), ib = SwingFXUtils.fromFXImage(b, null), ic = SwingFXUtils.fromFXImage(cd, null);
                BufferedImage tout = new BufferedImage(ia.getWidth() + ib.getWidth() + ic.getWidth(), Math.max(Math.max(ia.getHeight(), ib.getHeight()), ic.getHeight()), BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics g = tout.getGraphics();
                g.setColor(java.awt.Color.GRAY); g.fillRect(0, 0, tout.getWidth(), tout.getHeight());
                g.drawImage(ia, 0, 0, null);
                g.drawImage(ib, ia.getWidth(), 0, null);
                g.drawImage(ic, ia.getWidth() + ib.getWidth(), 0, null);
                png.getParentFile().mkdirs();
                ImageIO.write(tout, "png", png);
            } catch (Throwable t) {
                t.printStackTrace();
                echecs.add("exception : " + t);
            } finally {
                fin.countDown();
            }
        });
        fin.await();
        for (String j : journalCss) echecs.add("journal CSS : " + j);

        System.out.println("JavaFX " + System.getProperty("javafx.runtime.version") + " — " + verifs + " vérifications, " + echecs.size() + " échec(s)");
        new LinkedHashSet<>(echecs).forEach(e -> System.out.println("  ÉCHEC " + e));
        if (echecs.isEmpty()) System.out.println("  capture : " + png);
        Platform.exit();
        System.exit(echecs.isEmpty() ? 0 : 1);
    }

    static Label l(String texte, String... classes) { Label x = new Label(texte); x.getStyleClass().addAll(classes); return x; }

    static Node puce(NfJetons.Statut s) {
        HBox p = new HBox();
        p.getStyleClass().addAll("nf-puce", s.classeCss());
        Region forme = new Region();
        forme.getStyleClass().add("nf-puce-forme");
        p.getChildren().addAll(forme, l(s.libelle, "nf-puce-libelle"));
        p.setMaxWidth(Region.USE_PREF_SIZE);
        return p;
    }

    static SVGPath trace(String d, String style) { SVGPath p = new SVGPath(); p.setContent(d); p.setStyle(style); return p; }

    static WritableImage rendre(boolean sombre, String jetons, String composants, Map<String, String> attendu) {
        String theme = sombre ? "sombre" : "clair";
        VBox racine = new VBox(12);
        racine.getStyleClass().add("nf-racine");
        racine.setPadding(new Insets(24));
        racine.setPrefWidth(560);
        if (sombre) racine.getStyleClass().add(NfJetons.CLASSE_SOMBRE);

        racine.getChildren().add(l("JavaFX — thème " + theme + " · direction " + NfJetons.DIRECTION + (NfJetons.PROVISOIRE ? " (PROVISOIRE)" : ""), "nf-type-title-large", "nf-texte-primaire"));

        Button b1 = new Button("Valider"); b1.getStyleClass().add("nf-bouton");
        Button b2 = new Button("Annuler"); b2.getStyleClass().add("nf-bouton-secondaire");
        Button b3 = new Button("Désactivé"); b3.getStyleClass().add("nf-bouton"); b3.setDisable(true);
        Button bt = new Button("Démarrer la mission"); bt.getStyleClass().add("nf-bouton-terrain");
        racine.getChildren().addAll(l("Boutons", "nf-type-label", "nf-texte-secondaire"), new HBox(8, b1, b2, b3), bt);

        TextField champ = new TextField(); champ.setPromptText("ex. 124 500"); champ.getStyleClass().add("nf-champ");
        TextField champ2 = new TextField("CE 123 AB"); champ2.getStyleClass().add("nf-champ");
        racine.getChildren().addAll(l("Kilométrage", "nf-champ-libelle"), champ, l("Immatriculation", "nf-champ-libelle"), champ2);

        HBox puces = new HBox(8);
        for (NfJetons.Statut s : NfJetons.Statut.values()) puces.getChildren().add(puce(s));
        racine.getChildren().addAll(l("Statuts (forme + libellé)", "nf-type-label", "nf-texte-secondaire"), puces);

        VBox carte = new VBox();
        carte.getStyleClass().add("nf-carte");
        Label plaque = l("LT 482 CE", "nf-plaque");
        HBox entete = new HBox(12, plaque, puce(NfJetons.Statut.WARNING));
        Region sep = new Region(); sep.getStyleClass().add("nf-separateur");
        carte.getChildren().addAll(entete, l("Toyota Hilux — Direction Centre", "nf-type-title", "nf-texte-primaire"),
                l("Vidange dans 1 240 km · dernier plein 62,40 L", "nf-type-body", "nf-texte-secondaire"),
                l("Mis à jour il y a 4 min", "nf-type-caption", "nf-texte-tertiaire"), sep, l("Ouvrir la fiche", "nf-type-label", "nf-texte-accent"));
        VBox carte2 = new VBox(l("27 véhicules actifs", "nf-type-headline", "nf-texte-primaire"));
        carte2.getStyleClass().addAll("nf-carte", "nf-carte-elevee");
        racine.getChildren().addAll(l("Cartes", "nf-type-label", "nf-texte-secondaire"), carte, carte2);

        // Verre posé sur une « carte » dessinée avec les couleurs de carte
        Pane geo = new Pane();
        geo.setPrefSize(512, 170);
        geo.setStyle("-fx-background-color: -nf-color-map-land; -fx-background-radius: 16;");
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(512, 170); clip.setArcWidth(32); clip.setArcHeight(32);
        geo.setClip(clip); geo.setMinSize(512, 170); geo.setMaxSize(512, 170);
        geo.getChildren().addAll(
                trace("M0 130 C80 110 120 160 200 140 S330 100 512 120 V170 H0Z", "-fx-fill: -nf-color-map-water;"),
                trace("M-10 40 L520 90 M120 -10 L170 180 M330 -10 L290 180", "-fx-stroke: -nf-color-map-road; -fx-stroke-width: 12; -fx-fill: transparent;"),
                trace("M260 15 L380 22 L370 80 L270 76Z", "-fx-stroke: -nf-color-map-geofence; -fx-stroke-width: 3; -fx-stroke-dash-array: 8 5; -fx-fill: transparent;"),
                trace("M20 30 L130 55 L160 95 L300 105 L420 50", "-fx-stroke: -nf-color-map-route; -fx-stroke-width: 5; -fx-fill: transparent; -fx-stroke-line-cap: round;"),
                trace("M300 96 a9 9 0 1 0 0.1 0z", "-fx-fill: -nf-color-map-vehicle; -fx-stroke: -nf-color-map-vehicle-outline; -fx-stroke-width: 3;"));
        VBox verre = new VBox(2, l("Mission M-2041", "nf-type-title", "nf-texte-primaire"), l("Douala → Édéa · 63 km restants", "nf-type-body", "nf-texte-secondaire"));
        verre.getStyleClass().add("nf-verre");
        verre.setLayoutX(16); verre.setLayoutY(90); verre.setPrefWidth(480);
        geo.getChildren().add(verre);
        racine.getChildren().addAll(l("Verre sur carte (sans flou : non pris en charge par JavaFX)", "nf-type-label", "nf-texte-secondaire"), geo);

        Button bc = new Button("Arrivé"); bc.getStyleClass().add("nf-bouton-conduite");
        VBox conduite = new VBox(l("Tourner à droite dans 300 m", "nf-conduite-texte"), l("N3 — Édéa · 41 km", "nf-conduite-texte-secondaire"), bc);
        conduite.getStyleClass().add("nf-conduite");
        racine.getChildren().addAll(l("Mode conduite", "nf-type-label", "nf-texte-secondaire"), conduite);

        // Aplats (tuiles « bento ») : le texte posé dessus vient du jeton on-…
        FlowPane bento = new FlowPane(12, 12);
        bento.setPrefWrapLength(512);
        int nTuile = 0;
        for (String a : APLATS) {
            if (a.startsWith("driving-") || a.startsWith("status-")) continue;
            VBox t = new VBox(l(a, "nf-type-label"), l(String.valueOf(new int[]{37, 5, 12, 148}[nTuile++ % 4]), "nf-type-" + (attendu.containsKey("police.typography.hero") ? "hero" : "display")));
            t.getStyleClass().addAll("nf-aplat-" + a, "nf-tuile");
            t.setPrefSize(250, 150);
            bento.getChildren().add(t);
        }
        if (!bento.getChildren().isEmpty()) racine.getChildren().addAll(l("Aplats", "nf-type-label", "nf-texte-secondaire"), bento);

        VBox typo = new VBox(2);
        Map<String, Label> styles = new LinkedHashMap<>();
        for (String s : STYLES) {
            Label x = l(s + " — " + (s.equals("plate") ? "LT 482 CE" : s.equals("numeric") ? "1 234 567,89" : s.equals("speed") || s.equals("hero") ? "64" : "Flotte CAMTEL"), "nf-type-" + s, "nf-texte-primaire");
            typo.getChildren().add(x);
            styles.put(s, x);
        }
        racine.getChildren().addAll(l("Typographie", "nf-type-label", "nf-texte-secondaire"), typo);

        // Sondes : une région par couleur, fond = variable
        Pane sondes = new Pane();
        Map<String, Region> parJeton = new LinkedHashMap<>();
        for (NfJetons.Couleur c : NfJetons.Couleur.values()) {
            Region r = new Region();
            r.setStyle("-fx-background-color: " + c.variableCss + ";");
            sondes.getChildren().add(r);
            parJeton.put(c.jeton, r);
        }
        sondes.setManaged(false); sondes.setVisible(false);
        racine.getChildren().add(sondes);

        Scene scene = new Scene(racine);
        scene.getStylesheets().addAll(jetons, composants);
        racine.applyCss();
        racine.layout();

        // 3. couleurs résolues par JavaFX = source
        verifier(parJeton.size() == attendu.keySet().stream().filter(k -> k.startsWith("color.")).count(), theme + " : nombre de couleurs Java ≠ source");
        for (var e : parJeton.entrySet()) {
            Background bg = e.getValue().getBackground();
            String att = attendu.get(e.getKey());
            if (bg == null || bg.getFills().isEmpty() || !(bg.getFills().get(0).getFill() instanceof Color)) { verifier(false, theme + " : " + e.getKey() + " non résolue par JavaFX"); continue; }
            Color c = (Color) bg.getFills().get(0).getFill(), a = Color.web(att);
            boolean ok = Math.abs(c.getRed() - a.getRed()) < 0.003 && Math.abs(c.getGreen() - a.getGreen()) < 0.003 && Math.abs(c.getBlue() - a.getBlue()) < 0.003 && Math.abs(c.getOpacity() - a.getOpacity()) < 0.003;
            verifier(ok, theme + " : " + e.getKey() + " = " + c + " ≠ " + att);
        }
        // 4. tailles rendues
        double std = Double.parseDouble(attendu.get("size.target.standard")), ter = Double.parseDouble(attendu.get("size.target.field")), cond = Double.parseDouble(attendu.get("size.target.driving"));
        verifier(b1.getHeight() >= std && b1.getHeight() >= 48, theme + " : bouton " + b1.getHeight() + " < " + std);
        verifier(b2.getHeight() >= std, theme + " : bouton secondaire " + b2.getHeight() + " < " + std);
        verifier(bt.getHeight() >= ter && bt.getHeight() >= 56, theme + " : bouton terrain " + bt.getHeight() + " < " + ter);
        verifier(bc.getHeight() >= cond && bc.getHeight() >= 76, theme + " : bouton conduite " + bc.getHeight() + " < " + cond);
        verifier(champ.getHeight() >= std, theme + " : champ " + champ.getHeight() + " < " + std);
        System.out.printf("  [%s] hauteurs rendues : bouton %.0f, terrain %.0f, conduite %.0f, champ %.0f px%n", theme, b1.getHeight(), bt.getHeight(), bc.getHeight(), champ.getHeight());
        // les formes de statut sont bien appliquées (une forme par statut)
        for (Node p : puces.getChildren()) {
            Region forme = (Region) ((HBox) p).getChildren().get(0);
            verifier(forme.getShape() != null, theme + " : forme absente pour " + p.getStyleClass());
        }

        // polices : chaque style rendu avec la face embarquée attendue (pas de repli système)
        for (var e : styles.entrySet()) {
            String att = attendu.get("police.typography." + e.getKey());
            if (att == null) continue;
            String obt = e.getValue().getFont().getName();
            verifier(att.equals(obt), theme + " : typography." + e.getKey() + " rendu en « " + obt + " » au lieu de « " + att + " »");
        }

        SnapshotParameters sp = new SnapshotParameters();
        return racine.snapshot(sp, null);
    }

    static List<String> STYLES = new ArrayList<>(), APLATS = new ArrayList<>();

    /** Écran de conduite (jetons color.driving.*, identiques dans les deux thèmes). */
    static WritableImage conduite(String jetons, String composants, Map<String, String> attendu) {
        VBox ecran = new VBox(12);
        ecran.getStyleClass().addAll("nf-racine", "nf-conduite");
        ecran.setPrefWidth(420);
        HBox puces = new HBox(8, puce(NfJetons.Statut.SUCCESS), puce(NfJetons.Statut.WARNING));
        VBox instruction = new VBox(l("400 m", "nf-type-driving"), l("Route d'Obala", "nf-type-label"));
        instruction.getStyleClass().add("nf-conduite-instruction");
        Pane carte = new Pane();
        carte.getStyleClass().add("nf-conduite-carte");
        carte.setPrefSize(372, 150); carte.setMinSize(372, 150); carte.setMaxSize(372, 150);
        javafx.scene.shape.Rectangle clipC = new javafx.scene.shape.Rectangle(372, 150); clipC.setArcWidth(48); clipC.setArcHeight(48); carte.setClip(clipC);
        carte.getChildren().addAll(
                trace("M0 40 L372 60 M100 0 L130 150 M280 0 L260 150", "-fx-stroke: -nf-color-driving-text-secondary; -fx-opacity: 0.35; -fx-stroke-width: 3; -fx-fill: transparent;"),
                trace("M186 150 L186 100 Q190 70 300 40", "-fx-stroke: -nf-color-driving-map-route; -fx-stroke-width: 9; -fx-fill: transparent; -fx-stroke-line-cap: round;"),
                trace("M186 101 a11 11 0 1 0 0.1 0z", "-fx-fill: -nf-color-driving-action; -fx-stroke: -nf-color-driving-background; -fx-stroke-width: 3;"));
        Label vitesse = l("64", "nf-conduite-vitesse");
        HBox ligneVitesse = new HBox(12, vitesse, l("km/h", "nf-conduite-texte-secondaire"));
        ligneVitesse.setAlignment(javafx.geometry.Pos.BOTTOM_LEFT);
        HBox trio = new HBox(8);
        for (String[] c : new String[][]{{"38 km", "restant"}, {"08:21", "arrivée"}, {"62 %", "réservoir"}}) {
            VBox cse = new VBox(l(c[0], "nf-type-title"), l(c[1], "nf-type-caption", "nf-conduite-texte-secondaire"));
            cse.getStyleClass().add("nf-conduite-surface");
            cse.setPrefWidth(118);
            trio.getChildren().add(cse);
        }
        String rose = APLATS.contains("expressive-rose") ? "nf-aplat-expressive-rose" : "nf-conduite-surface";
        VBox bon = new VBox(l("Bon carburant actif", "nf-type-caption"), l("BC-0412 · 40 L", "nf-type-title"));
        bon.getStyleClass().add(rose);
        Button alerte = new Button("!"); alerte.getStyleClass().addAll("nf-bouton-conduite", "nf-pilule");
        if (APLATS.contains("expressive-rose")) alerte.getStyleClass().add("nf-aplat-expressive-rose");
        Button arrive = new Button("Arrivé à Obala →"); arrive.getStyleClass().addAll("nf-bouton-conduite", "nf-pilule");
        HBox actions = new HBox(12, alerte, arrive);
        HBox.setHgrow(arrive, Priority.ALWAYS); arrive.setMaxWidth(Double.MAX_VALUE);
        ecran.getChildren().addAll(l("Conduite — Nuit forcée", "nf-type-label", "nf-conduite-texte-secondaire"), puces, instruction, carte, ligneVitesse, trio, bon, actions);
        Scene scene = new Scene(ecran);
        scene.getStylesheets().addAll(jetons, composants);
        ecran.applyCss(); ecran.layout();
        double cond = Double.parseDouble(attendu.get("size.target.driving"));
        verifier(alerte.getHeight() >= cond && arrive.getHeight() >= cond, "conduite : pilules " + alerte.getHeight() + "/" + arrive.getHeight() + " < " + cond);
        String attV = attendu.get("police.typography.speed");
        if (attV != null) verifier(attV.equals(vitesse.getFont().getName()), "conduite : vitesse rendue en « " + vitesse.getFont().getName() + " » au lieu de « " + attV + " »");
        System.out.printf("  [conduite] pilules %.0f px, vitesse %s %.0f px%n", arrive.getHeight(), vitesse.getFont().getName(), vitesse.getFont().getSize());
        return ecran.snapshot(new SnapshotParameters(), null);
    }
}
