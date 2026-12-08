package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Ops;
import cm.camtel.nextfleet.desktop.map.TileMapView;
import cm.camtel.nextfleet.desktop.map.TileSource;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Suivi GPS de la flotte : liste des véhicules en mission, carte en direct, panneau de mission. Les positions
 * arrivent par le canal temps réel du serveur (déjà filtré par droits) ; l'état (en mouvement, à l'arrêt, signal
 * ancien, à vérifier) est celui calculé par le serveur et se dégrade seul quand le signal vieillit. La couleur est
 * toujours doublée d'un libellé ; une perte de signal n'est jamais présentée comme une panne ou une faute.
 */
public final class FleetTrackingView extends HBox {

    private static volatile TileSource tiles;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE).withZone(ZoneId.of("Africa/Douala"));

    private final AppShell shell;
    private final TileMapView map;
    /** Carte 3D (Chromium intégré) ; null si indisponible sur ce poste : la carte 2D reste seule. */
    private cm.camtel.nextfleet.desktop.map3d.Map3DView map3d;
    private static boolean prefer3d = true;
    private final HBox modeSwitch = new HBox();
    private boolean failed3d;
    private final VBox list = new VBox(4);
    private final VBox panel = new VBox(14);
    private final Label connection = Ui.label("Connexion…", "live-chip");
    private final TextField search = new TextField();
    private final Map<String, Ops.VehicleLive> vehicles = new LinkedHashMap<>();
    /** Positions récentes par véhicule (traînées lumineuses), issues de la trace de mission puis du temps réel. */
    private final Map<String, List<double[]>> history = new LinkedHashMap<>();
    private final javafx.scene.layout.TilePane legendRow = new javafx.scene.layout.TilePane(6, 6);
    private String selected;
    private boolean fitted;
    private AutoCloseable subscription;
    private javafx.animation.Timeline refresh;

    /** Source de tuiles partagée (paramètre --tiles= ou NF_TILE_URL). */
    public static void configureTiles(String override) {
        tiles = TileSource.fromEnvironment(override);
    }

    static TileSource tiles() {
        if (tiles == null) configureTiles(null);
        return tiles;
    }

    public FleetTrackingView(AppShell shell) {
        this.shell = shell;
        getStyleClass().addAll("content", "tracking");
        setSpacing(16);
        map = new TileMapView(tiles());

        search.setPromptText("Immatriculation, conducteur, mission");
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((o, a, b) -> renderList());
        VBox titles = new VBox(8, Ui.label("Suivi GPS", "large-title"), connection, legend());
        ScrollPane listScroll = new ScrollPane(list);
        listScroll.setFitToWidth(true);
        listScroll.getStyleClass().add("split-list");
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        // Comme Plans sur Mac : carte plein cadre, liste et fiche en panneaux de verre posés dessus
        VBox left = new VBox(12, titles, search, listScroll);
        left.getStyleClass().add("map-glass-panel");
        left.setPrefWidth(312);
        left.setMaxWidth(312);
        StackPane.setAlignment(left, Pos.TOP_LEFT);
        StackPane.setMargin(left, new Insets(14));

        panel.getStyleClass().add("tracking-panel");
        ScrollPane panelScroll = new ScrollPane(panel);
        panelScroll.setFitToWidth(true);
        panelScroll.getStyleClass().add("split-list");
        VBox right = new VBox(panelScroll);
        right.getStyleClass().add("map-glass-panel");
        right.setPrefWidth(372);
        right.setMaxWidth(372);
        right.setMaxHeight(Region.USE_PREF_SIZE);
        panelScroll.setPrefViewportHeight(560);
        StackPane.setAlignment(right, Pos.TOP_RIGHT);
        StackPane.setMargin(right, new Insets(14));

        StackPane center = new StackPane(map);
        map3d = cm.camtel.nextfleet.desktop.map3d.Map3DView.create();
        if (map3d != null) {
            center.getChildren().add(map3d);
            map3d.setVisible(prefer3d);
            map3d.onSelect(id -> select(id, false));
            map3d.onFailure(msg -> {
                System.err.println("Carte 3D indisponible : " + msg);
                failed3d = true;
                map3d.setVisible(false);
                renderModeSwitch();
                shell.toasts().info("Carte 3D indisponible", msg + " — la carte 2D reste affichée.");
            });
            map3d.setPadding(70, 400, 70, 340);
            Platform.runLater(map3d::start);
        }
        modeSwitch.getStyleClass().add("map-style-switch");
        modeSwitch.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(modeSwitch, Pos.BOTTOM_CENTER);
        StackPane.setMargin(modeSwitch, new Insets(0, 0, 44, 0));
        renderModeSwitch();
        center.getChildren().addAll(left, right, modeSwitch);
        center.getStyleClass().add("tracking-stage");
        HBox.setHgrow(center, Priority.ALWAYS);
        center.setMinWidth(600);
        setPadding(new Insets(4, 22, 22, 4));

        getChildren().addAll(center);
        showEmptyPanel();
        if (shell.gateway().isDemo()) {
            connection.setText("Démonstration · positions simulées");
            setChip("live-chip-demo");
        }
        load();

        sceneProperty().addListener((o, a, s) -> {
            if (s == null) stop();
        });
    }

    /** Parcours de captures : carte 2D ou 3D à l'ouverture suivante. */
    static void setPrefer3d(boolean v) {
        prefer3d = v;
    }

    /** Vrai si une carte 3D est affichée et prête dans cette scène. */
    static boolean has3d(javafx.scene.Node root) {
        javafx.scene.Node n = root.lookup(".map3d");
        return n != null && n.isVisible() && ((cm.camtel.nextfleet.desktop.map3d.Map3DView) n).isReady();
    }

    void flyToFirstForTest() {
        if (!vehicles.isEmpty()) select(vehicles.keySet().iterator().next(), true);
    }

    private void renderModeSwitch() {
        modeSwitch.getChildren().clear();
        boolean three = map3d != null && map3d.isVisible();
        for (String label : List.of("2D", "3D")) {
            Button b = new Button(label);
            b.getStyleClass().add("map-style-button");
            boolean on = label.equals("3D") == three;
            if (on) b.getStyleClass().add("selected");
            if (label.equals("3D")) b.setDisable(failed3d);
            b.setAccessibleText(label.equals("3D") ? "Carte 3D (bâtiments et relief)" : "Carte 2D");
            b.setOnAction(e -> {
                if (map3d == null) return;
                prefer3d = label.equals("3D");
                map3d.setVisible(prefer3d);
                renderModeSwitch();
            });
            modeSwitch.getChildren().add(b);
        }
        modeSwitch.setVisible(map3d != null);
    }


    /** Compteurs par état, en tête de carte : la couleur est toujours doublée du libellé et du nombre. */
    private Node legend() {
        legendRow.getStyleClass().add("fleet-counters");
        renderLegend();
        return legendRow;
    }

    private void renderLegend() {
        legendRow.getChildren().clear();
        for (Ops.LiveState st : Ops.LiveState.values()) {
            long n = vehicles.values().stream().filter(v -> v.state() == st).count();
            Circle c = new Circle(4.5);
            c.getStyleClass().addAll("live-dot-shape", st.styleClass);
            Label count = Ui.label(String.valueOf(n), "fleet-counter-value");
            HBox top = new HBox(7, c, count);
            top.setAlignment(Pos.CENTER_LEFT);
            VBox chip = new VBox(1, top, Ui.label(st.label, "fleet-counter-label"));
            chip.setPrefWidth(135);
            chip.getStyleClass().add("fleet-counter");
            if (n == 0) chip.setOpacity(0.55);
            legendRow.getChildren().add(chip);
        }
    }

    // ------------------------------------------------------------------ données

    private void load() {
        Ui.async(() -> shell.gateway().fleetLive(), this::apply, err -> {
            list.getChildren().setAll(Ui.errorBanner(err, this::load));
            connection.setText("Indisponible");
            setChip("live-chip-off");
        });
    }

    private void apply(List<Ops.VehicleLive> data) {
        Set<String> keep = new HashSet<>();
        for (Ops.VehicleLive v : data) {
            vehicles.put(v.vehicleId(), v);
            keep.add(v.vehicleId());
        }
        vehicles.keySet().retainAll(keep);
        history.keySet().retainAll(keep);
        loadHistories();
        renderList();
        renderMarkers(false);
        if (!fitted && !vehicles.isEmpty()) {
            fitted = true;
            map.fit(vehicles.values().stream().map(v -> new double[]{v.lat(), v.lon()}).toList(), 40, 400, 80, 340);
            if (map3d != null) {
                push3d();
                map3d.fitAll();
            }
        }
        if (selected == null && !vehicles.isEmpty()) select(vehicles.keySet().iterator().next(), false);
        else if (selected != null && vehicles.containsKey(selected)) renderPanel(vehicles.get(selected));
        if (subscription == null) startLive();
    }

    /** Traînées : on part de la trace réelle de chaque mission (limitée aux 15 premiers véhicules, 60 derniers points). */
    private void loadHistories() {
        int n = 0;
        for (Ops.VehicleLive v : vehicles.values()) {
            if (history.containsKey(v.vehicleId()) || n++ >= 15) continue;
            history.put(v.vehicleId(), new ArrayList<>(List.of(new double[]{v.lat(), v.lon()})));
            try {
                java.util.UUID mission = java.util.UUID.fromString(v.missionId());
                Ui.async(() -> shell.gateway().missionTrack(mission), fixes -> {
                    List<double[]> pts = new ArrayList<>();
                    for (var f : fixes) pts.add(new double[]{f.latitude(), f.longitude()});
                    if (pts.size() > 60) pts = new ArrayList<>(pts.subList(pts.size() - 60, pts.size()));
                    history.put(v.vehicleId(), pts);
                    drawTrail(v.vehicleId());
                }, err -> { });
            } catch (IllegalArgumentException ignored) {
                // mission sans identifiant valide : pas de traînée
            }
        }
        map.keepTrails(vehicles.keySet());
    }

    private void drawTrail(String id) {
        Ops.VehicleLive v = vehicles.get(id);
        if (v == null) return;
        map.setTrail(id, history.getOrDefault(id, List.of()), trailColor(v.state()));
        if (map3d != null) map3d.setTrail(id, history.getOrDefault(id, List.of()));
    }

    private static javafx.scene.paint.Color trailColor(Ops.LiveState st) {
        return switch (st) {
            case EN_MOUVEMENT -> javafx.scene.paint.Color.web("#2BB3F3");
            case ARRET -> javafx.scene.paint.Color.web("#5C9DFF");
            case SIGNAL_ANCIEN -> javafx.scene.paint.Color.web("#8A97AB");
            case A_VERIFIER -> javafx.scene.paint.Color.web("#FF9F43");
        };
    }

    private void startLive() {
        subscription = shell.gateway().subscribeLive(e -> Platform.runLater(() -> onEvent(e)), up -> Platform.runLater(() -> {
            if (shell.gateway().isDemo()) {
                connection.setText(up ? "Démonstration · positions simulées" : "Démonstration interrompue");
                setChip(up ? "live-chip-demo" : "live-chip-off");
            } else {
                connection.setText(up ? "En direct" : "Reconnexion au serveur…");
                setChip(up ? "live-chip-on" : "live-chip-off");
            }
        }));
        // les états (signal ancien, mission terminée) évoluent même sans nouvelle position
        refresh = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(30), ev -> load()));
        refresh.setCycleCount(javafx.animation.Animation.INDEFINITE);
        refresh.play();
    }

    private void setChip(String cls) {
        connection.getStyleClass().removeAll("live-chip-on", "live-chip-off", "live-chip-demo");
        connection.getStyleClass().add(cls);
    }

    private void onEvent(Ops.LiveEvent e) {
        Ops.VehicleLive v = vehicles.get(e.vehicleId());
        if (v == null) {   // nouveau véhicule en mission : la carte complète arrive par l'API
            load();
            return;
        }
        long age = e.recordedAt() == null ? 0 : Math.max(0, Duration.between(e.recordedAt(), Instant.now()).getSeconds());
        Ops.LiveState st = v.openAnomalies() > 0 ? Ops.LiveState.A_VERIFIER
                : age > 120 ? Ops.LiveState.SIGNAL_ANCIEN
                : e.speedKmh() != null && e.speedKmh() >= 5.4 ? Ops.LiveState.EN_MOUVEMENT : Ops.LiveState.ARRET;
        Ops.VehicleLive nv = new Ops.VehicleLive(v.vehicleId(), v.registration(), v.vehicleLabel(), v.category(), v.missionId(),
                v.missionRef(), v.missionStatus(), v.driverName(), v.origin(), v.destination(), e.lat(), e.lon(), v.accuracyM(),
                e.speedKmh(), v.bearingDeg(), e.recordedAt(), age, st, st.label, v.startedAt(), v.distanceKm(), v.openAnomalies());
        vehicles.put(v.vehicleId(), nv);
        List<double[]> h = history.computeIfAbsent(nv.vehicleId(), k -> new ArrayList<>());
        h.add(new double[]{nv.lat(), nv.lon()});
        if (h.size() > 60) h.remove(0);
        drawTrail(nv.vehicleId());
        map.putMarker(nv.vehicleId(), nv.lat(), nv.lon(), marker(nv), true);
        push3d();
        renderList();
        if (nv.vehicleId().equals(selected)) {
            renderPanel(nv);
            trackCache.computeIfPresent(nv.vehicleId(), (k, pts) -> {
                List<double[]> copy = new ArrayList<>(pts);
                copy.add(new double[]{nv.lat(), nv.lon()});
                map.setTrack(copy);
                return copy;
            });
        }
    }

    private void stop() {
        if (refresh != null) refresh.stop();
        if (subscription != null) {
            try {
                subscription.close();
            } catch (Exception ignored) {
                // déjà fermé
            }
            subscription = null;
        }
    }

    // ------------------------------------------------------------------ rendu

    private void renderList() {
        String q = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        list.getChildren().clear();
        if (vehicles.isEmpty()) {
            list.getChildren().add(Ui.statePanel(Icons.LOCATION, "Aucun véhicule en mission",
                    "Les positions n'existent que pendant une mission démarrée par son conducteur."));
            return;
        }
        for (Ops.VehicleLive v : vehicles.values()) {
            String hay = (v.registration() + " " + v.driverName() + " " + v.missionRef() + " " + v.destination()).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            Circle dot = new Circle(5);
            dot.getStyleClass().addAll("live-dot-shape", "live-dot-glow", v.state().styleClass);
            Label reg = Ui.label(v.registration(), "tracking-reg");
            Label sub = Ui.label(v.driverName() + " · " + v.missionRef(), "footnote", "muted");
            Label state = Ui.label(v.stateLabel(), "caption2", v.state().styleClass + "-text");
            VBox text = new VBox(2, reg, sub, state);
            boolean moving = v.speedKmh() != null && v.state() == Ops.LiveState.EN_MOUVEMENT;
            Label speed = Ui.label(moving ? String.valueOf(Math.round(v.speedKmh())) : "—", "tracking-speed");
            VBox speedBox = new VBox(-2, speed, Ui.label("km/h", "tracking-speed-unit"));
            speedBox.setAlignment(Pos.CENTER_RIGHT);
            HBox row = new HBox(12, dot, text, Ui.spacer(), speedBox);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("tracking-row");
            if (v.vehicleId().equals(selected)) row.getStyleClass().add("tracking-row-selected");
            row.setOnMouseClicked(ev -> select(v.vehicleId(), true));
            row.setAccessibleText(v.registration() + ", " + v.stateLabel());
            list.getChildren().add(row);
        }
    }

    private void renderMarkers(boolean animate) {
        for (Ops.VehicleLive v : vehicles.values()) {
            map.putMarker(v.vehicleId(), v.lat(), v.lon(), marker(v), animate);
            drawTrail(v.vehicleId());
        }
        map.removeMarkersExcept(vehicles.keySet());
        renderLegend();
        push3d();
    }

    /**
     * Repère de véhicule : cœur à la couleur de l'état cerclé de blanc, onde qui se propage tant que le véhicule
     * roule, faisceau de cap dégradé, étiquette « immatriculation · vitesse ». L'animation s'arrête dès que le repère
     * est remplacé (il quitte la scène).
     */
    private Node marker(Ops.VehicleLive v) {
        boolean sel = v.vehicleId().equals(selected);
        boolean moving = v.state() == Ops.LiveState.EN_MOUVEMENT;
        Circle wave = new Circle(10);
        wave.getStyleClass().addAll("live-wave", v.state().styleClass);
        Circle halo = new Circle(sel ? 17 : 13);
        halo.getStyleClass().addAll("live-halo", v.state().styleClass);
        Circle dot = new Circle(sel ? 8 : 6.5);
        dot.getStyleClass().addAll("live-marker", v.state().styleClass);
        Circle bounds = new Circle(34);
        bounds.setFill(javafx.scene.paint.Color.TRANSPARENT);
        bounds.setMouseTransparent(true);
        StackPane pin = new StackPane(bounds, wave, halo);
        if (moving && v.bearingDeg() != null) {
            SVGPath cone = new SVGPath();
            cone.setContent("M0 0 L-11 -30 A32 32 0 0 1 11 -30 Z");
            cone.getStyleClass().add("live-cone");
            Circle cb = new Circle(32);
            cb.setFill(javafx.scene.paint.Color.TRANSPARENT);
            javafx.scene.Group heading = new javafx.scene.Group(cb, cone);
            heading.setRotate(v.bearingDeg());
            heading.setMouseTransparent(true);
            pin.getChildren().add(heading);
        }
        pin.getChildren().add(dot);
        if (moving && !Motion.isReduced()) {
            javafx.animation.Timeline t = new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.ZERO, new javafx.animation.KeyValue(wave.radiusProperty(), 8),
                            new javafx.animation.KeyValue(wave.opacityProperty(), 0.7)),
                    new javafx.animation.KeyFrame(javafx.util.Duration.millis(1800), new javafx.animation.KeyValue(wave.radiusProperty(), 32, Motion.EASE_OUT),
                            new javafx.animation.KeyValue(wave.opacityProperty(), 0)));
            t.setCycleCount(javafx.animation.Animation.INDEFINITE);
            pin.sceneProperty().addListener((o, a, sc) -> {
                if (sc == null) t.stop();
                else t.play();
            });
        } else {
            wave.setOpacity(0);
        }
        Label reg = Ui.label(v.registration(), "live-tag-reg");
        HBox tag = new HBox(6, reg);
        if (moving && v.speedKmh() != null) tag.getChildren().add(Ui.label(Math.round(v.speedKmh()) + " km/h", "live-tag-speed"));
        tag.setAlignment(Pos.CENTER);
        tag.getStyleClass().add("live-tag");
        tag.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox box = new VBox(-12, pin, tag);
        box.setAlignment(Pos.CENTER);
        box.setPickOnBounds(false);
        if (sel) box.getStyleClass().add("live-selected");
        box.setOnMouseClicked(e -> select(v.vehicleId(), false));
        box.setAccessibleText(v.registration() + " : " + v.stateLabel());
        return box;
    }

    private final Map<String, List<double[]>> trackCache = new LinkedHashMap<>();

    private void push3d() {
        if (map3d == null) return;
        List<cm.camtel.nextfleet.desktop.map3d.Map3DView.Vehicle> list = new ArrayList<>();
        for (Ops.VehicleLive v : vehicles.values()) {
            list.add(new cm.camtel.nextfleet.desktop.map3d.Map3DView.Vehicle(v.vehicleId(), v.registration(), v.lat(), v.lon(),
                    v.speedKmh(), v.bearingDeg(), v.state().name(), v.stateLabel()));
        }
        map3d.setVehicles(list);
        if (selected != null) map3d.select(selected, false);
    }

    private void select(String id, boolean center) {
        selected = id;
        Ops.VehicleLive v = vehicles.get(id);
        if (v == null) return;
        renderList();
        renderMarkers(false);
        renderPanel(v);
        if (center) map.fit(List.of(new double[]{v.lat(), v.lon()}), 40, 400, 80, 340);
        if (map3d != null) map3d.select(id, center);
        try {
            java.util.UUID mission = java.util.UUID.fromString(v.missionId());
            Ui.async(() -> shell.gateway().missionTrack(mission), fixes -> {
                if (!id.equals(selected)) return;
                List<double[]> pts = fixes.stream().map(f -> new double[]{f.latitude(), f.longitude()}).toList();
                trackCache.put(id, pts);
                map.setTrack(pts);
                if (map3d != null) map3d.setTrack(pts);
            }, err -> map.setTrack(List.of()));
        } catch (IllegalArgumentException e) {
            map.setTrack(List.of());
        }
    }

    private void showEmptyPanel() {
        panel.getChildren().setAll(Ui.statePanel(Icons.ROUTE, "Sélectionnez un véhicule", "Sa mission, sa vitesse et son dernier signal s'affichent ici."));
    }

    private void renderPanel(Ops.VehicleLive v) {
        Label pill = Ui.label(v.stateLabel(), "pill", v.state().styleClass + "-pill");
        VBox head = new VBox(6, Ui.label(v.registration(), "tracking-title"), Ui.label(v.vehicleLabel() + (v.category().isBlank() ? "" : " · " + v.category()),
                "body", "muted"), pill);
        long minutes = v.startedAt() == null ? -1 : Duration.between(v.startedAt(), "FINISHED".equals(v.missionStatus()) && v.recordedAt() != null
                ? v.recordedAt() : Instant.now()).toMinutes();
        HBox stats = new HBox(8,
                bigStat(v.speedKmh() == null ? "—" : String.valueOf(Math.round(v.speedKmh())), "km/h", "Vitesse"),
                bigStat(v.distanceKm() == null ? "—" : String.format(Locale.FRANCE, "%.1f", v.distanceKm()), "km", "Parcourus"),
                bigStat(minutes < 0 ? "—" : (minutes / 60) + "h" + String.format("%02d", minutes % 60), "", "En mission"));
        List<Node> rows = new ArrayList<>();
        rows.add(Ui.listRow(Ui.symbolTile(Icons.ROUTE, "tile-navy"), "Mission", v.missionRef(), null, null));
        rows.add(Ui.listRow(Ui.symbolTile(Icons.USER, "tile-blue"), "Conducteur", v.driverName(), null, null));
        rows.add(Ui.listRow(Ui.symbolTile(Icons.MAP_PIN, "tile-mint"), "Destination", v.destination(), null, null));
        if (v.startedAt() != null) {
            rows.add(Ui.listRow(Ui.symbolTile(Icons.CLOCK, "tile-orange"), "Départ", HM.format(v.startedAt()), null, null));
        }
        rows.add(Ui.listRow(Ui.symbolTile(Icons.LOCATION, "tile-gray"), "Dernier signal",
                (v.recordedAt() == null ? "—" : Ui.relativeTime(v.recordedAt(), Instant.now()) + " · ± " + Math.round(v.accuracyM()) + " m"), null, null));
        if (v.openAnomalies() > 0) {
            rows.add(Ui.listRow(Ui.symbolTile(Icons.SHIELD, "tile-orange"), "À vérifier",
                    v.openAnomalies() + (v.openAnomalies() > 1 ? " constats ouverts" : " constat ouvert"), null, null));
        }
        VBox group = Ui.insetGroup(null, rows, v.state() == Ops.LiveState.SIGNAL_ANCIEN && !"FINISHED".equals(v.missionStatus())
                ? "Signal interrompu : zone sans réseau, téléphone éteint ou application fermée. Ce n'est pas, en soi, une anomalie."
                : "Positions collectées uniquement pendant la mission, avec l'accord du conducteur.");
        Button mission = new Button("Voir la mission");
        mission.getStyleClass().addAll("btn-secondary", "btn-small");
        mission.setOnAction(e -> shell.show(AppShell.Section.MISSIONS));
        Button recenter = new Button("Centrer");
        recenter.getStyleClass().addAll("btn-secondary", "btn-small");
        recenter.setOnAction(e -> map.fit(List.of(new double[]{v.lat(), v.lon()}), 40, 400, 80, 340));
        HBox actions = new HBox(8, recenter, mission);
        mission.getStyleClass().removeAll("btn-secondary");
        mission.getStyleClass().add("btn-primary");
        panel.getChildren().setAll(head, stats, group, actions);
        Motion.enter(stats);
    }

    private static Node bigStat(String value, String unit, String label) {
        Label v = Ui.label(value, "tracking-stat-value");
        Label u = Ui.label(unit, "tracking-stat-unit");
        HBox top = new HBox(3, v, u);
        top.setAlignment(Pos.BASELINE_LEFT);
        VBox b = new VBox(2, top, Ui.label(label, "tracking-stat-label"));
        b.getStyleClass().add("tracking-stat");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }
}
