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

    /** Filtre d'état de la liste (null = tous). */
    private Ops.LiveState filter;
    private final HBox chips = new HBox(8);
    private final Label offMission = Ui.label("", "track-off-title");

    /**
     * Suivi en direct (maquette cible de la revue DA) : colonne de navigation repliée à 72 px, puis trois colonnes —
     * liste des véhicules en mission classés par urgence (296 px), carte (640 px et plus), fiche complète avec ses
     * actions (320 px). Les filtres d'état reprennent le vocabulaire de formes ● ■ ◆ ○ ; l'encart « hors mission »
     * rend visible la règle : aucune position n'est collectée en dehors d'une mission autorisée.
     */
    public FleetTrackingView(AppShell shell) {
        this.shell = shell;
        getStyleClass().addAll("content", "tracking");
        setSpacing(24);
        map = new TileMapView(tiles());

        // en-tête dans la rangée d'outils : titre, filtres d'état avec leurs comptes, accès aux missions
        chips.setAlignment(Pos.CENTER_LEFT);
        Label title = Ui.label("Suivi en direct", "editorial-title");
        title.setMinWidth(Region.USE_PREF_SIZE);
        chips.setMinWidth(Region.USE_PREF_SIZE);
        HBox head = new HBox(20, title, chips);
        head.setAlignment(Pos.CENTER_LEFT);
        shell.setHead(head);

        // colonne 1 : recherche, liste par urgence, encart « hors mission »
        search.setPromptText("Plaque, conducteur, mission");
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((o, a, b) -> renderList());
        StackPane sbox = new StackPane(search, Icons.icon(Icons.SEARCH, 16));
        StackPane.setAlignment(sbox.getChildren().get(1), Pos.CENTER_LEFT);
        sbox.getChildren().get(1).setTranslateX(14);
        sbox.getChildren().get(1).setMouseTransparent(true);
        sbox.getStyleClass().add("search-box");
        // légende de colonne et état de connexion : la pastille passe à la ligne plutôt que de tronquer la légende
        Label capText = Ui.label("EN MISSION · PAR URGENCE", "track-caption");
        capText.setMinWidth(Region.USE_PREF_SIZE);
        connection.setMinWidth(Region.USE_PREF_SIZE);
        javafx.scene.layout.FlowPane cap = new javafx.scene.layout.FlowPane(8, 6, capText, connection);
        cap.setAlignment(Pos.CENTER_LEFT);
        ScrollPane listScroll = new ScrollPane(list);
        listScroll.setFitToWidth(true);
        listScroll.getStyleClass().add("track-list");
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        offMission.setWrapText(true);
        Label offText = Ui.label("Aucune position collectée en dehors d'une mission autorisée.", "track-off-text");
        offText.setWrapText(true);
        HBox off = new HBox(12, Icons.icon(Icons.LOCK, 18), new VBox(2, offMission, offText));
        off.getStyleClass().add("track-off");
        VBox left = new VBox(14, sbox, cap, listScroll, off);
        left.setMinWidth(296);
        left.setPrefWidth(296);
        left.setMaxWidth(296);

        // colonne 3 : fiche complète, actions comprises (défilement si la fenêtre est basse)
        panel.getStyleClass().add("tracking-panel");
        ScrollPane panelScroll = new ScrollPane(panel);
        panelScroll.setFitToWidth(true);
        panelScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        panelScroll.getStyleClass().addAll("track-sheet");
        panelScroll.setMinWidth(336);
        panelScroll.setPrefWidth(336);
        panelScroll.setMaxWidth(336);
        Ui.rounded(panelScroll, 30);

        // colonne 2 : carte (2D vectorielle ou 3D si disponible)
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
            map3d.setPadding(70, 70, 70, 70);
            Platform.runLater(map3d::startWhenShown);   // Chromium n'est lancé qu'à la première vue 3D
        }
        modeSwitch.getStyleClass().add("map-style-switch");
        modeSwitch.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(modeSwitch, Pos.TOP_LEFT);
        StackPane.setMargin(modeSwitch, new Insets(16));
        renderModeSwitch();
        center.getChildren().add(modeSwitch);
        center.getStyleClass().add("tracking-stage");
        Ui.rounded(center, 38);
        HBox.setHgrow(center, Priority.ALWAYS);
        center.setMinWidth(480);

        getChildren().addAll(left, center, panelScroll);
        showEmptyPanel();
        if (shell.gateway().isDemo()) {
            connection.setText("Démonstration");
            setChip("live-chip-demo");
        }
        Ui.async(() -> shell.gateway().vehicles(null, null, 0, 500).total(), n -> {
            fleetSize = n;
            renderOff();
        }, err -> { });
        load();

        sceneProperty().addListener((o, a, s) -> {
            if (s == null) stop();
        });
    }

    private long fleetSize = -1;

    private void renderOff() {
        if (fleetSize < 0) {
            offMission.setText("Hors mission");
            return;
        }
        long off = Math.max(0, fleetSize - vehicles.size());
        offMission.setText(off + " véhicule" + (off > 1 ? "s" : "") + " hors mission");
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


    /** Filtres d'état avec leurs comptes (formes ● ■ ◆ ○) ; « Missions » ouvre la liste des missions. */
    private void renderLegend() {
        chips.getChildren().clear();
        chips.getChildren().add(filterChip(null, "Tous · " + vehicles.size()));
        for (Ops.LiveState st : Ops.LiveState.values()) {
            long n = vehicles.values().stream().filter(v -> v.state() == st).count();
            if (n == 0 && st == Ops.LiveState.SIGNAL_ANCIEN) continue;
            chips.getChildren().add(filterChip(st, st.label + " · " + n));
        }
        if (shell.visible(AppShell.Section.MISSIONS)) {
            Button m = new Button("Missions", Icons.icon(Icons.ARROW_RIGHT, 14));
            m.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            m.getStyleClass().add("subnav-pill");
            m.setMinWidth(Region.USE_PREF_SIZE);
            m.setOnAction(e -> shell.show(AppShell.Section.MISSIONS));
            chips.getChildren().add(m);
        }
    }

    private javafx.scene.control.ToggleButton filterChip(Ops.LiveState st, String text) {
        javafx.scene.control.ToggleButton b = new javafx.scene.control.ToggleButton(text, st == null ? null : liveShape(st, 12));
        b.getStyleClass().add("chip");
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setSelected(filter == st);
        b.setGraphicTextGap(8);
        b.setOnAction(e -> {
            filter = st;
            renderLegend();
            renderList();
        });
        return b;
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
            map.fit(vehicles.values().stream().map(v -> new double[]{v.lat(), v.lon()}).toList(), 70, 70, 70, 70);
            if (map3d != null) {
                push3d();
                map3d.fitAll();
            }
        }
        renderOff();
        if (selected == null && !vehicles.isEmpty()) select(byUrgency().get(0).vehicleId(), false);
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

    /** Traînée : l'itinéraire (jeton map.route) ; un véhicule à vérifier garde le tracé d'alerte (map.geofence). */
    private static cm.camtel.nextfleet.designsystem.NfJetons.Couleur trailColor(Ops.LiveState st) {
        return switch (st) {
            case A_VERIFIER -> cm.camtel.nextfleet.designsystem.NfJetons.Couleur.MAP_GEOFENCE;
            case SIGNAL_ANCIEN -> cm.camtel.nextfleet.designsystem.NfJetons.Couleur.MAP_LABEL;
            default -> cm.camtel.nextfleet.designsystem.NfJetons.Couleur.MAP_ROUTE;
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

    /** Véhicules classés par urgence : à vérifier, en mouvement (plus rapide d'abord), à l'arrêt, signal ancien. */
    private List<Ops.VehicleLive> byUrgency() {
        return vehicles.values().stream().sorted(java.util.Comparator.comparingInt(DashboardView::urgency)
                .thenComparing(v -> -(v.speedKmh() == null ? 0 : v.speedKmh()))).toList();
    }

    private void renderList() {
        String q = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        list.getChildren().clear();
        if (vehicles.isEmpty()) {
            list.getChildren().add(Etats.etat(Etats.Kind.VIDE, "Aucun véhicule en mission",
                    "Les positions n'existent que pendant une mission démarrée par son conducteur.", null));
            return;
        }
        for (Ops.VehicleLive v : byUrgency()) {
            if (filter != null && v.state() != filter) continue;
            String hay = (v.registration() + " " + v.driverName() + " " + v.missionRef() + " " + v.destination()).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            Node dot = liveShape(v.state(), 14);
            Label reg = Ui.label(v.registration(), "tracking-reg");
            Label sub = Ui.label(v.driverName() + " → " + v.destination(), "track-sub");
            sub.setWrapText(true);
            VBox text = new VBox(2, reg, sub);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);
            boolean moving = v.speedKmh() != null && v.state() == Ops.LiveState.EN_MOUVEMENT;
            Label speed = Ui.label(moving ? String.valueOf(Math.round(v.speedKmh())) : "0", "tracking-speed");
            VBox speedBox = new VBox(-4, speed, Ui.label("km/h", "tracking-speed-unit"));
            speedBox.setAlignment(Pos.CENTER_RIGHT);
            speedBox.setMinWidth(Region.USE_PREF_SIZE);
            HBox row = new HBox(14, dot, text, speedBox);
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
    /**
     * Repère d'état sur la carte (planche direction 03) : forme pleine en encre bordée de blanc (jetons map.vehicle et
     * map.vehicle-outline) — ● en mouvement, ■ à l'arrêt, ◆ à vérifier (aplat mandarine), ○ signal ancien —
     * et, si demandé, l'étiquette « immatriculation · vitesse » en pilule encre.
     */
    /** Forme d'état seule (listes, compteurs) : même code que sur la carte. */
    /**
     * Seule correspondance « état de flotte → forme » de l'application (légende, liste, marqueurs, puces, bandeaux) :
     * ● en mouvement, ■ à l'arrêt, ◆ à vérifier, ○ signal ancien.
     */
    static String livePath(Ops.LiveState st) {
        return switch (st) {
            case EN_MOUVEMENT -> cm.camtel.nextfleet.designsystem.NfJetons.Statut.SUCCESS.cheminSvg;
            case ARRET -> cm.camtel.nextfleet.designsystem.NfJetons.Statut.INFO.cheminSvg;
            case A_VERIFIER -> cm.camtel.nextfleet.designsystem.NfJetons.Statut.WARNING.cheminSvg;
            case SIGNAL_ANCIEN -> "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z M12 7a5 5 0 1 1 0 10a5 5 0 1 1 0-10z";
        };
    }

    /** Puce d'état de flotte : forme d'état et libellé sur surface neutre. */
    static Label livePill(Ops.LiveState st, String label) {
        Label l = new Label(label, liveShape(st, 10));
        l.getStyleClass().addAll("pill", "live-pill");
        l.setGraphicTextGap(7);
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.setAccessibleText("État : " + label);
        return l;
    }

    static Node liveShape(Ops.LiveState st, double size) {
        String path = livePath(st);
        Region r = new Region();
        SVGPath sp = new SVGPath();
        sp.setContent(path);
        sp.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        r.setShape(sp);
        r.setMinSize(size, size);
        r.setMaxSize(size, size);
        r.getStyleClass().addAll("live-glyph", st.styleClass);
        return r;
    }

    static Node shapeMarker(Ops.VehicleLive v, boolean sel, boolean withTag) {
        String path = livePath(v.state());
        double size = (v.state() == Ops.LiveState.A_VERIFIER ? 24 : 18) + (sel ? 6 : 0);
        Region shape = new Region();
        SVGPath sp = new SVGPath();
        sp.setContent(path);
        sp.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        shape.setShape(sp);
        shape.setMinSize(size, size);
        shape.setMaxSize(size, size);
        shape.getStyleClass().addAll("live-shape", v.state().styleClass);
        Circle halo = new Circle(sel ? 22 : 14);
        halo.getStyleClass().addAll("live-halo");
        StackPane pin = new StackPane(halo, shape);
        pin.setMinSize(48, 48);
        pin.setMaxSize(48, 48);
        VBox box = new VBox(-8, pin);
        box.setAlignment(Pos.CENTER);
        box.setPickOnBounds(false);
        if (withTag) {
            Label reg = Ui.label(v.registration(), "live-tag-reg");
            HBox tag = new HBox(6, reg);
            if (v.state() == Ops.LiveState.EN_MOUVEMENT && v.speedKmh() != null) tag.getChildren().add(Ui.label(Math.round(v.speedKmh()) + " km/h", "live-tag-speed"));
            tag.setAlignment(Pos.CENTER);
            tag.getStyleClass().add("live-tag");
            tag.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            box.getChildren().add(tag);
        }
        if (sel) box.getStyleClass().add("live-selected");
        box.setAccessibleText(v.registration() + " : " + v.stateLabel());
        return box;
    }

    private Node marker(Ops.VehicleLive v) {
        Node box = shapeMarker(v, v.vehicleId().equals(selected), true);
        box.setOnMouseClicked(e -> select(v.vehicleId(), false));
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
        if (center) map.fit(List.of(new double[]{v.lat(), v.lon()}), 70, 70, 70, 70);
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
        panel.getChildren().setAll(Etats.etat(Etats.Kind.VIDE, "Sélectionnez un véhicule",
                "Sa mission, sa vitesse et son dernier signal s'affichent ici.", null));
    }

    /** Fiche complète : exception active (citron), plaque, vitesse, chiffres, faits, actions visibles. */
    private void renderPanel(Ops.VehicleLive v) {
        List<Node> nodes = new ArrayList<>();
        if (v.openAnomalies() > 0) {   // l'exception active est la seule surface citron de l'écran
            Label t = Ui.label("À vérifier : " + v.openAnomalies() + (v.openAnomalies() > 1 ? " constats ouverts" : " constat ouvert"), "track-alert-title");
            t.setWrapText(true);
            Label d = Ui.label("Mission " + v.missionRef() + " · " + v.destination(), "track-alert-text");
            HBox alert = new HBox(12, Jetons.forme("warning", 22), new VBox(2, t, d));
            alert.setAlignment(Pos.CENTER_LEFT);
            alert.getStyleClass().addAll("nf-tile-citron", "track-alert");
            nodes.add(alert);
        }
        Label plate = Ui.label(v.registration(), "track-plate");
        plate.setMinWidth(Region.USE_PREF_SIZE);
        HBox top = new HBox(10, plate, Ui.spacer(), livePill(v.state(), v.stateLabel()));
        top.setAlignment(Pos.CENTER_LEFT);
        nodes.add(top);
        nodes.add(Ui.label(v.vehicleLabel() + (v.category().isBlank() ? "" : " · " + v.category()), "track-model"));
        // la vitesse ne bouge que lorsque la valeur change (pas d'animation sur une donnée en direct)
        HBox speed = new HBox(6, Ui.label(v.speedKmh() == null ? "0" : String.valueOf(Math.round(v.speedKmh())), "track-speed"),
                Ui.label("km/h", "track-speed-unit"));
        speed.setAlignment(Pos.BASELINE_LEFT);
        nodes.add(speed);
        long minutes = v.startedAt() == null ? -1 : Duration.between(v.startedAt(), "FINISHED".equals(v.missionStatus()) && v.recordedAt() != null
                ? v.recordedAt() : Instant.now()).toMinutes();
        HBox stats = new HBox(8,
                bigStat(v.distanceKm() == null ? "—" : String.format(Locale.FRANCE, "%.0f", v.distanceKm()), "km", "parcourus"),
                bigStat(minutes < 0 ? "—" : (minutes / 60) + "h" + String.format("%02d", minutes % 60), "", "en mission"),
                bigStat(v.startedAt() == null ? "—" : HM.format(v.startedAt()), "", "départ"));
        nodes.add(stats);
        VBox facts = new VBox(0,
                fact("Conducteur", v.driverName()),
                fact("Mission", v.missionRef()),
                fact("Destination", v.destination()),
                fact("Dernier signal", v.recordedAt() == null ? "—" : Ui.relativeTime(v.recordedAt(), Instant.now()) + " · ± " + Math.round(v.accuracyM()) + " m"));
        nodes.add(facts);
        Button mission = new Button("Ouvrir la mission", Icons.icon(Icons.ROUTE, 18));
        mission.getStyleClass().addAll("btn-action", "btn-large");
        mission.setMaxWidth(Double.MAX_VALUE);
        mission.setOnAction(e -> {
            try {
                shell.openMission(java.util.UUID.fromString(v.missionId()));
            } catch (IllegalArgumentException ex) {
                shell.show(AppShell.Section.MISSIONS);
            }
        });
        Button recenter = new Button("Centrer");
        recenter.getStyleClass().add("btn-outline");
        recenter.setMaxWidth(Double.MAX_VALUE);
        recenter.setOnAction(e -> map.fit(List.of(new double[]{v.lat(), v.lon()}), 70, 70, 70, 70));
        Button all = new Button("Toute la flotte");
        all.getStyleClass().add("btn-outline");
        all.setMaxWidth(Double.MAX_VALUE);
        all.setOnAction(e -> map.fit(vehicles.values().stream().map(x -> new double[]{x.lat(), x.lon()}).toList(), 70, 70, 70, 70));
        HBox.setHgrow(recenter, Priority.ALWAYS);
        HBox.setHgrow(all, Priority.ALWAYS);
        nodes.add(mission);
        nodes.add(new HBox(8, recenter, all));
        Label note = Ui.label(v.state() == Ops.LiveState.SIGNAL_ANCIEN && !"FINISHED".equals(v.missionStatus())
                ? "Signal interrompu : zone sans réseau, téléphone éteint ou application fermée. Ce n'est pas, en soi, une anomalie."
                : "Position collectée uniquement pendant la mission autorisée, avec l'accord du conducteur.", "track-note");
        note.setWrapText(true);
        nodes.add(note);
        panel.getChildren().setAll(nodes);
        if (!Motion.isReduced()) Motion.enter(stats);
    }

    private static Node fact(String k, String v) {
        Label val = Ui.label(v == null ? "—" : v, "track-fact-value");
        val.setWrapText(true);
        val.setTextAlignment(javafx.scene.text.TextAlignment.RIGHT);
        val.setMinWidth(0);
        Label key = Ui.label(k, "track-fact-key");
        key.setMinWidth(Region.USE_PREF_SIZE);
        HBox h = new HBox(12, key, Ui.spacer(), val);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("track-fact");
        return h;
    }

    private static Node bigStat(String value, String unit, String label) {
        Label v = Ui.label(value, "tracking-stat-value");
        Label u = Ui.label(unit, "tracking-stat-unit");
        HBox top = new HBox(3, v, u);
        top.setAlignment(Pos.BASELINE_LEFT);
        VBox b = new VBox(2, top, Ui.label(label, "tracking-stat-label"));
        b.getStyleClass().add("tracking-stat");
        b.setMinWidth(0);
        top.setMinWidth(0);
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }
}
