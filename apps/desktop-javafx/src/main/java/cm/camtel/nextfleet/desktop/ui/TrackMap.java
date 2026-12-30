package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.domain.gps.GpsFix;
import cm.camtel.nextfleet.domain.gps.TrackAnalyzer;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracé d'une mission sur fond neutre quadrillé (projection équirectangulaire corrigée de la latitude).
 * Aucun fond cartographique n'est chargé : le serveur de tuiles (interne ou OpenStreetMap selon licence) est une
 * décision DSIR ; la carte l'indique au lieu d'afficher une fausse géographie.
 * Repères : départ (anneau vert), position en direct (point bleu qui respire) ou arrivée (point bleu nuit),
 * arrêts détectés (orange), échelle en kilomètres, nord.
 */
final class TrackMap extends StackPane {

    private final Pane canvas = new Pane();
    private final Label status = Ui.label("", "map-chip");
    private final Region scaleBar = new Region();
    private final Label scaleLabel = Ui.label("", "map-note");
    private List<GpsFix> fixes = List.of();
    private List<TrackAnalyzer.Stop> stops = List.of();
    private boolean live;
    private boolean animateNext = true;
    private Animation pulse;
    /** Points projetés de la trace (pixels), pour la relecture. */
    private List<double[]> projected = List.of();
    private final javafx.beans.property.DoubleProperty replay = new javafx.beans.property.SimpleDoubleProperty(-1);
    private Timeline replayAnim;
    private final HBox replayBar = new HBox(12);
    private final Button playButton = new Button();
    private final Region scrubTrack = new Region();
    private final Region scrubFill = new Region();
    private final Circle scrubThumb = new Circle(7);
    private final Label replayTime = Ui.label("", "replay-time");
    private final Circle replayDot = new Circle(9);
    private final Polyline replayTrail = new Polyline();

    TrackMap() {
        getStyleClass().addAll("map-card", "map-night");
        setMinHeight(300);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(32);
        clip.setArcHeight(32);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        canvas.setManaged(false);   // le tracé suit la taille de la carte sans jamais l'agrandir

        scaleBar.getStyleClass().add("map-scale-bar");
        VBox scale = new VBox(4, scaleLabel, scaleBar);
        scale.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(scale, Pos.BOTTOM_LEFT);
        StackPane.setMargin(scale, new Insets(0, 0, 16, 18));

        Label north = Ui.label("N", "map-chip");
        StackPane.setAlignment(north, Pos.TOP_RIGHT);
        StackPane.setMargin(north, new Insets(14, 14, 0, 0));
        StackPane.setAlignment(status, Pos.TOP_LEFT);
        StackPane.setMargin(status, new Insets(14, 0, 0, 14));

        Label note = Ui.label("Fond : Natural Earth (domaine public) · précision ≈ 1 km", "map-note");
        StackPane.setAlignment(note, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(note, new Insets(0, 16, 14, 0));

        // relecture du trajet (missions terminées) : lecture/pause, curseur temporel, heure et vitesse à l'instant
        playButton.getStyleClass().add("replay-play");
        playButton.setGraphic(Icons.icon(Icons.PLAY, 14));
        playButton.setAccessibleText("Relire le trajet");
        playButton.setOnAction(e -> toggleReplay());
        // curseur sur mesure : piste fine, remplissage accent, pouce blanc ; clic ou glissé pour se placer
        double sw = 260;
        scrubTrack.getStyleClass().add("scrub-track");
        scrubTrack.setPrefSize(sw, 4);
        scrubTrack.setMaxSize(sw, 4);
        scrubFill.getStyleClass().add("scrub-fill");
        scrubFill.setMaxHeight(4);
        scrubFill.setPrefHeight(4);
        scrubThumb.getStyleClass().add("scrub-thumb");
        scrubThumb.setManaged(false);
        Pane scrub = new Pane(scrubTrack, scrubFill, scrubThumb);
        scrub.setPrefSize(sw, 18);
        scrub.setMinSize(sw, 18);
        scrub.setMaxSize(sw, 18);
        scrubTrack.relocate(0, 7);
        scrubFill.relocate(0, 7);
        scrubThumb.setCenterY(9);
        javafx.event.EventHandler<javafx.scene.input.MouseEvent> seekAt = e -> {
            if (replayAnim != null) replayAnim.pause();
            playButton.setGraphic(Icons.icon(Icons.PLAY, 14));
            replay.set(Math.max(0, Math.min(1, e.getX() / sw)));
        };
        scrub.setOnMousePressed(seekAt);
        scrub.setOnMouseDragged(seekAt);
        scrub.setCursor(javafx.scene.Cursor.HAND);
        replay.addListener((o, a, b) -> {
            double t = Math.max(0, b.doubleValue());
            scrubFill.setPrefWidth(sw * t);
            scrubFill.resize(sw * t, 4);
            scrubThumb.setCenterX(sw * t);
            placeReplay(b.doubleValue());
        });
        replayTime.setMinWidth(150);
        Label title = Ui.label("Relecture", "replay-title");
        replayBar.getChildren().addAll(playButton, title, scrub, replayTime);
        replayBar.setAlignment(Pos.CENTER_LEFT);
        replayBar.getStyleClass().addAll("glass", "replay-bar");
        replayBar.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(replayBar, Pos.BOTTOM_CENTER);
        StackPane.setMargin(replayBar, new Insets(0, 0, 44, 0));
        replayBar.setVisible(false);
        replayDot.getStyleClass().add("marker-replay");
        replayTrail.getStyleClass().add("track-replay");
        replayDot.setVisible(false);
        replayTrail.setVisible(false);

        getChildren().addAll(canvas, scale, north, status, note, replayBar);
        widthProperty().addListener((o, a, b) -> redraw(false));
        // fond vectoriel en jetons map.* : redessiné quand le thème (classe « dark » de la racine) change
        javafx.collections.ListChangeListener<String> onTheme = ch -> redraw(false);
        sceneProperty().addListener((o, a, sc) -> {
            if (a != null && a.getRoot() != null) a.getRoot().getStyleClass().removeListener(onTheme);
            if (sc != null && sc.getRoot() != null) sc.getRoot().getStyleClass().addListener(onTheme);
        });
        heightProperty().addListener((o, a, b) -> redraw(false));
        setAccessibleText("Carte du trajet de la mission");
    }

    /** Vue 3D (Chromium intégré) superposée pendant une mission EN COURS ; la relecture des missions terminées reste en 2D. */
    private cm.camtel.nextfleet.desktop.map3d.Map3DView map3d;
    private boolean map3dTried;

    private void update3d() {
        if (!live || fixes.isEmpty()) {
            if (map3d != null) map3d.setVisible(false);
            return;
        }
        if (map3d == null && !map3dTried) {
            map3dTried = true;
            map3d = cm.camtel.nextfleet.desktop.map3d.Map3DView.create();
            if (map3d != null) {
                getChildren().add(1, map3d);
                map3d.setPadding(70, 60, 60, 60);
                map3d.onFailure(msg -> map3d.setVisible(false));
                javafx.application.Platform.runLater(map3d::startWhenShown);
            }
        }
        if (map3d == null) return;
        map3d.setVisible(true);
        Object key = fixes.get(0).recordedAt();
        if (!key.equals(track3dKey)) {
            track3dKey = key;
            animateNext3d = true;
        }
        List<double[]> pts = new ArrayList<>();
        for (GpsFix f : fixes) pts.add(new double[]{f.latitude(), f.longitude()});
        GpsFix last = fixes.get(fixes.size() - 1);
        map3d.setTrack(pts);
        map3d.setVehicles(List.of(new cm.camtel.nextfleet.desktop.map3d.Map3DView.Vehicle("mission", "Position actuelle", last.latitude(), last.longitude(),
                last.speedMps() == null ? null : last.speedMps() * 3.6, null, "EN_MOUVEMENT", "En mouvement")));
        if (animateNext3d) {
            animateNext3d = false;
            map3d.fitTrack();
        }
    }

    private boolean animateNext3d = true;
    private Object track3dKey;

    void setTrack(List<GpsFix> fixes, List<TrackAnalyzer.Stop> stops, boolean live, String statusText) {
        boolean first = this.fixes.isEmpty() && animateNext;
        this.fixes = List.copyOf(fixes);
        this.stops = List.copyOf(stops);
        this.live = live;
        boolean canReplay = !live && fixes.size() >= 2;
        replayBar.setVisible(canReplay);
        if (!canReplay) stopReplay();
        status.setText(statusText);
        status.setGraphic(live ? liveDot() : null);
        status.setGraphicTextGap(6);
        redraw(first && !fixes.isEmpty());
        if (!fixes.isEmpty()) animateNext = false;
        update3d();
    }

    private static Circle liveDot() {
        Circle c = new Circle(4);
        c.getStyleClass().add("live-dot");
        Motion.pulse(c, 0.35, Duration.millis(1200));
        return c;
    }

    private void redraw(boolean animate) {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.resize(w, h);
        if (pulse != null) pulse.stop();
        canvas.getChildren().clear();
        cm.camtel.nextfleet.desktop.map.VectorBasemap vb = cm.camtel.nextfleet.desktop.map.VectorBasemap.get();
        javafx.scene.canvas.Canvas base = new javafx.scene.canvas.Canvas(w, h);
        canvas.getChildren().add(base);
        if (vb == null) {
            for (double x = 0; x < w; x += 44) canvas.getChildren().add(gridLine(x, 0, x, h));
            for (double y = 0; y < h; y += 44) canvas.getChildren().add(gridLine(0, y, w, y));
        }
        if (fixes.isEmpty()) {
            if (vb != null) {   // vue d'ensemble du pays en attendant les premières positions
                double k0 = Math.cos(Math.toRadians(7.0));
                double sc = Math.min(w / (9.0 * k0), h / 11.5);
                vb.draw(base.getGraphicsContext2D(), (lat, lon) -> new double[]{w / 2 + (lon - 12.6) * k0 * sc, h / 2 - (lat - 7.2) * sc}, w, h, 0,
                        cm.camtel.nextfleet.desktop.map.VectorBasemap.Palette.of(Jetons.sombre(this)));
            }
            Label empty = Ui.label("Aucune position · la collecte ne commence qu'au démarrage de la mission", "map-note");
            empty.layoutXProperty().bind(widthProperty().subtract(empty.widthProperty()).divide(2));
            empty.layoutYProperty().bind(heightProperty().divide(2).subtract(8));
            canvas.getChildren().add(empty);
            scaleLabel.setText("");
            scaleBar.setPrefWidth(0);
            return;
        }
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE, minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;
        for (GpsFix f : fixes) {
            minLat = Math.min(minLat, f.latitude());
            maxLat = Math.max(maxLat, f.latitude());
            minLon = Math.min(minLon, f.longitude());
            maxLon = Math.max(maxLon, f.longitude());
        }
        double k = Math.cos(Math.toRadians((minLat + maxLat) / 2));
        // emprise minimale ≈ 1 km : un trajet qui commence n'est pas zoomé à l'absurde
        double spanX = Math.max(0.009, (maxLon - minLon) * k);
        double spanY = Math.max(0.009, maxLat - minLat);
        minLon -= (spanX / k - (maxLon - minLon)) / 2;
        maxLat += (spanY - (maxLat - minLat)) / 2;
        double pad = 64;
        double bottom = replayBar.isVisible() ? 110 : pad;   // la barre de relecture ne masque pas la trace
        double scale = Math.min((w - 2 * pad) / spanX, (h - pad - bottom) / spanY);
        double offX = (w - spanX * scale) / 2;
        double offY = pad + (h - pad - bottom - spanY * scale) / 2;
        final double fMinLon = minLon, fMaxLat = maxLat;
        java.util.function.BiFunction<Double, Double, double[]> project = (lat, lon) ->
                new double[]{offX + (lon - fMinLon) * k * scale, offY + (fMaxLat - lat) * scale};
        if (vb != null) {
            // départ et position courante : les noms de ville qui les toucheraient sont omis
            List<double[]> avoid = new ArrayList<>();
            for (GpsFix f : List.of(fixes.get(0), fixes.get(fixes.size() - 1))) {
                double[] q = project.apply(f.latitude(), f.longitude());
                avoid.add(new double[]{q[0] - 20, q[1] - 20, 40, 40});
            }
            vb.draw(base.getGraphicsContext2D(), (lat, lon) -> project.apply(lat, lon), w, h, 1,
                    cm.camtel.nextfleet.desktop.map.VectorBasemap.Palette.of(Jetons.sombre(this)), avoid);
        }

        Polyline halo = new Polyline();
        Polyline line = new Polyline();
        halo.getStyleClass().add("track-halo");
        line.getStyleClass().add("track-line");
        List<Double> pts = new ArrayList<>();
        double length = 0;
        double[] prev = null;
        for (GpsFix f : fixes) {
            double[] p = project.apply(f.latitude(), f.longitude());
            pts.add(p[0]);
            pts.add(p[1]);
            if (prev != null) length += Math.hypot(p[0] - prev[0], p[1] - prev[1]);
            prev = p;
        }
        halo.getPoints().setAll(pts);
        line.getPoints().setAll(pts);
        canvas.getChildren().addAll(halo, line);
        List<double[]> proj = new ArrayList<>();
        for (int i = 0; i + 1 < pts.size(); i += 2) proj.add(new double[]{pts.get(i), pts.get(i + 1)});
        projected = proj;
        if (animate && !Motion.isReduced() && length > 0) {
            for (Polyline pl : List.of(halo, line)) {
                pl.getStrokeDashArray().setAll(length, length);
                pl.setStrokeDashOffset(length);
                new Timeline(new KeyFrame(Duration.millis(1100), new KeyValue(pl.strokeDashOffsetProperty(), 0, Motion.EASE_OUT))).play();
            }
        }

        for (TrackAnalyzer.Stop s : stops) {
            double[] p = project.apply(s.latitude(), s.longitude());
            Circle c = new Circle(p[0], p[1], 6);
            c.getStyleClass().add("marker-stop");
            javafx.scene.control.Tooltip.install(c, new javafx.scene.control.Tooltip("Arrêt de " + s.duration().toMinutes() + " min"));
            canvas.getChildren().add(c);
        }
        double[] a = project.apply(fixes.get(0).latitude(), fixes.get(0).longitude());
        Circle start = new Circle(a[0], a[1], 7);
        start.getStyleClass().add("marker-start");
        canvas.getChildren().add(start);
        GpsFix lastFix = fixes.get(fixes.size() - 1);
        double[] b = project.apply(lastFix.latitude(), lastFix.longitude());
        if (live) {
            Circle haloDot = new Circle(b[0], b[1], 18);
            haloDot.getStyleClass().add("marker-live-halo");
            Circle dot = new Circle(b[0], b[1], 8);
            dot.getStyleClass().add("marker-live");
            canvas.getChildren().addAll(haloDot, dot);
            if (!Motion.isReduced()) {
                pulse = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(haloDot.radiusProperty(), 10), new KeyValue(haloDot.opacityProperty(), 0.9)),
                        new KeyFrame(Duration.millis(1600), new KeyValue(haloDot.radiusProperty(), 24, Motion.EASE_OUT),
                                new KeyValue(haloDot.opacityProperty(), 0)));
                pulse.setCycleCount(Animation.INDEFINITE);
                pulse.play();
            }
        } else {
            Circle end = new Circle(b[0], b[1], 7);
            end.getStyleClass().add("marker-end");
            canvas.getChildren().add(end);
        }

        canvas.getChildren().addAll(replayTrail, replayDot);
        placeReplay(replay.get());

        // échelle : 1, 2, 5, 10, 20 km… autour de 110 px
        double metersPerPx = 1 / scale * 111_320;
        double target = 110 * metersPerPx;
        double[] nice = {200, 500, 1000, 2000, 5000, 10_000, 20_000, 50_000};
        double chosen = nice[0];
        for (double n : nice) if (n <= target) chosen = n;
        scaleBar.setPrefWidth(chosen / metersPerPx);
        scaleBar.setMinWidth(chosen / metersPerPx);
        scaleLabel.setText(chosen >= 1000 ? (int) (chosen / 1000) + " km" : (int) chosen + " m");
    }

    private static Line gridLine(double x1, double y1, double x2, double y2) {
        Line l = new Line(x1, y1, x2, y2);
        l.getStyleClass().add("map-grid");
        return l;
    }

    /** Ligne d'information sous la carte (utilisée par les vues Missions et Mes missions). */
    static HBox legend() {
        HBox h = new HBox(16, item("marker-start", "Départ"), item("marker-live", "Position en direct"),
                item("marker-end", "Arrivée"), item("marker-stop", "Arrêt ≥ 5 min"));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static HBox item(String cls, String text) {
        Circle c = new Circle(5);
        c.getStyleClass().add(cls);
        HBox h = new HBox(6, c, Ui.label(text, "footnote", "muted"));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    // ------------------------------------------------------------------ relecture du trajet

    /** Place la relecture à une fraction donnée (curseur, parcours de captures). */
    void seek(double t) {
        replay.set(Math.max(0, Math.min(1, t)));
    }

    private void toggleReplay() {
        if (replayAnim != null && replayAnim.getStatus() == Animation.Status.RUNNING) {
            replayAnim.pause();
            playButton.setGraphic(Icons.icon(Icons.PLAY, 14));
            return;
        }
        double from = replay.get() < 0 || replay.get() >= 0.999 ? 0 : replay.get();
        // durée de relecture proportionnelle à la mission, bornée entre 8 et 24 s
        long missionSec = java.time.Duration.between(fixes.get(0).recordedAt(), fixes.get(fixes.size() - 1).recordedAt()).getSeconds();
        double total = Math.max(8, Math.min(24, missionSec / 240.0));
        replay.set(from);
        replayAnim = new Timeline(new KeyFrame(Duration.seconds(total * (1 - from)), new KeyValue(replay, 1, javafx.animation.Interpolator.LINEAR)));
        replayAnim.setOnFinished(e -> playButton.setGraphic(Icons.icon(Icons.PLAY, 14)));
        replayAnim.play();
        playButton.setGraphic(Icons.icon(Icons.STOP, 13));
    }

    private void stopReplay() {
        if (replayAnim != null) replayAnim.stop();
        replay.set(-1);
        playButton.setGraphic(Icons.icon(Icons.PLAY, 14));
    }

    /** Place le repère de relecture à la fraction t du TEMPS de la mission (pas de la distance : les arrêts se voient). */
    private void placeReplay(double t) {
        if (t < 0 || projected.size() < 2 || fixes.size() != projected.size()) {
            replayDot.setVisible(false);
            replayTrail.setVisible(false);
            if (t < 0) replayTime.setText("Glissez ou lancez la lecture");
            return;
        }
        long t0 = fixes.get(0).recordedAt().toEpochMilli();
        long t1 = fixes.get(fixes.size() - 1).recordedAt().toEpochMilli();
        long at = t0 + Math.round((t1 - t0) * Math.min(1, t));
        int i = 0;
        while (i + 1 < fixes.size() && fixes.get(i + 1).recordedAt().toEpochMilli() <= at) i++;
        double x, y;
        GpsFix cur = fixes.get(i);
        if (i + 1 < fixes.size()) {
            long a = cur.recordedAt().toEpochMilli(), b = fixes.get(i + 1).recordedAt().toEpochMilli();
            double f = b == a ? 0 : (double) (at - a) / (b - a);
            x = projected.get(i)[0] + (projected.get(i + 1)[0] - projected.get(i)[0]) * f;
            y = projected.get(i)[1] + (projected.get(i + 1)[1] - projected.get(i)[1]) * f;
        } else {
            x = projected.get(i)[0];
            y = projected.get(i)[1];
        }
        List<Double> trail = new ArrayList<>();
        for (int k = 0; k <= i; k++) {
            trail.add(projected.get(k)[0]);
            trail.add(projected.get(k)[1]);
        }
        trail.add(x);
        trail.add(y);
        replayTrail.getPoints().setAll(trail);
        replayDot.setCenterX(x);
        replayDot.setCenterY(y);
        replayDot.setVisible(true);
        replayTrail.setVisible(true);
        String hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm").format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.of("Africa/Douala")));
        Double sp = cur.speedMps();
        replayTime.setText(hm + (sp == null ? "" : " · " + Math.round(sp * 3.6) + " km/h"));
    }
}
