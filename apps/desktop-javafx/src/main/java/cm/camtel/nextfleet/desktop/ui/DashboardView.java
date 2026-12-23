package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.DashboardData;
import cm.camtel.nextfleet.desktop.data.Models.DueItem;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Models.VehicleStatus;
import cm.camtel.nextfleet.desktop.data.Ops;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.desktop.map.TileMapView;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Accueil du gestionnaire (NF-20), composé pour tenir entier à 1440 × 900 (maquette cible de la revue DA) :
 * <ul>
 *   <li>titre éditorial (« Mardi après-midi, 16:40 ») et phrase de synthèse chiffrée, dans la rangée d'outils ;</li>
 *   <li>colonnes 1–8 : la carte de suivi réelle (positions des seules missions autorisées), quatre indicateurs
 *       neutres, la frise des réservations du jour avec le trait « maintenant » ;</li>
 *   <li>colonnes 9–12 : la tuile héros indigo « En mission » et la seule surface citron « À traiter », avec les
 *       actions directes classées par urgence (▲ ◆ ■).</li>
 * </ul>
 * Une seule action mandarine (« Suivre » sur l'alerte de la carte). Ouverture signature, une fois par session :
 * titre mot à mot, compteurs qui roulent, repères qui tombent par urgence, citron en dernier.
 */
public final class DashboardView extends ScrollPane {

    private static final Locale FR = Locale.FRANCE;
    private static final ZoneId DOUALA = ZoneId.of("Africa/Douala");
    /** L'ouverture animée n'est jouée qu'une fois par session. */
    private static boolean opened;

    private final FleetGateway gateway;
    private final Session session;
    private final AppShell shell;
    private final VBox root = new VBox(16);
    private final boolean signature;

    public DashboardView(FleetGateway gateway, Session session, AppShell shell) {
        this.gateway = gateway;
        this.session = session;
        this.shell = shell;
        setFitToWidth(true);
        root.getStyleClass().addAll("content", "dash");
        setContent(root);
        signature = !opened && !Motion.isReduced();
        opened = true;
        shell.setHead(head(-1, 0, 0));
        load();
    }

    private void load() {
        boolean live = shell.visible(AppShell.Section.TRACKING);
        Instant dayStart = java.time.LocalDate.now(DOUALA).atStartOfDay(DOUALA).toInstant();
        Ui.load("dashboard", Ui.all(gateway::dashboard,
                        () -> safe(() -> gateway.dueDates(30)),
                        () -> session.can(Permission.VEHICLE_WRITE) || session.can(Permission.MAINTENANCE_WRITE) ? safe(() -> gateway.workOrders(true)) : List.of(),
                        () -> session.can(Permission.FUEL_ORDER_APPROVE) ? safe(gateway::fuelOrders) : List.of(),
                        () -> session.can(Permission.MISSION_MANAGE) ? safe(gateway::missions) : List.of(),
                        () -> safe(() -> gateway.vehicles(null, null, 0, 500).items()),
                        () -> session.can(Permission.VEHICLE_READ) ? safe(() -> gateway.parc().utilization(30)) : List.of(),
                        () -> session.can(Permission.INCIDENT_MANAGE) || session.can(Permission.COST_READ) ? safe(() -> gateway.parc().incidents(true)) : List.of(),
                        () -> session.can(Permission.BOOKING_APPROVE) || session.can(Permission.BOOKING_REQUEST)
                                ? safe(() -> gateway.parc().bookings(dayStart, dayStart.plus(java.time.Duration.ofDays(1)), false)) : List.of(),
                        // positions : seulement pour un profil autorisé au suivi ; le serveur ne renvoie que les
                        // véhicules en mission autorisée (aucune position hors mission)
                        () -> live ? safe(gateway::fleetLive) : List.of()),
                this::render, this::fail, () -> root.getChildren().setAll(skeleton()));
    }

    /** Une source refusée (droits) ou indisponible ne bloque pas l'accueil : elle est simplement absente. */
    private static <T> List<T> safe(java.util.function.Supplier<List<T>> s) {
        try {
            return s.get();
        } catch (GatewayException e) {
            return List.of();
        }
    }

    private void fail(GatewayException e) {
        root.getChildren().setAll(Etats.erreur(e, this::load));
    }

    // ------------------------------------------------------------------ en-tête éditorial

    /** Titre (mot à mot à l'ouverture) et phrase de synthèse chiffrée. */
    private Node head(int pending, long urgent, int onMission) {
        HBox title = new HBox(14);
        title.setAlignment(Pos.BASELINE_LEFT);
        String[] words = AppShell.editorialNow().split(" ");
        for (int i = 0; i < words.length; i++) {
            Label w = Ui.label(words[i], "editorial-title");
            title.getChildren().add(w);
            if (signature && pending >= 0) {
                w.setOpacity(0);
                w.setTranslateY(8);
                Timeline t = new Timeline(new KeyFrame(Motion.BASE,
                        new KeyValue(w.opacityProperty(), 1, Motion.EMPHASIZED), new KeyValue(w.translateYProperty(), 0, Motion.EMPHASIZED)));
                t.setDelay(Duration.millis(60L * i));
                t.play();
            }
        }
        title.setAccessibleText(AppShell.editorialNow());
        String first = session.displayName().replaceAll("\\s*\\(.*\\)", "").trim().split("\\s+")[0];
        TextFlow sub = new TextFlow();
        sub.getStyleClass().add("editorial-sub");
        Text hello = new Text((AppShell.greeting().equals("BONSOIR") ? "Bonsoir " : "Bonjour ") + first + " — ");
        if (pending < 0) {
            sub.getChildren().addAll(hello, new Text("préparation de votre journée…"));
        } else {
            Text strong = new Text(pending == 0 ? "rien à traiter" : pending + (pending > 1 ? " éléments à traiter" : " élément à traiter"));
            strong.getStyleClass().add("strong");
            String rest = (urgent > 0 ? ", dont " + urgent + (urgent > 1 ? " urgents" : " urgent") : "") + ". "
                    + (shell.visible(AppShell.Section.TRACKING) ? onMission + (onMission > 1 ? " véhicules" : " véhicule") + " en mission." : "");
            sub.getChildren().addAll(hello, strong, new Text(rest));
        }
        sub.getChildren().forEach(n -> n.getStyleClass().add("editorial-sub-text"));
        return new VBox(2, title, sub);
    }

    private Node skeleton() {
        Region map = Ui.skeleton(-1, 400);
        VBox left = new VBox(16, map, Ui.skeleton(-1, 132), Ui.skeleton(-1, 176));
        HBox.setHgrow(left, Priority.ALWAYS);
        VBox right = new VBox(16, Ui.skeleton(-1, 224), Ui.skeleton(-1, 500));
        right.setPrefWidth(365);
        right.setMinWidth(365);
        return new HBox(24, left, right);
    }

    // ------------------------------------------------------------------ rendu

    @SuppressWarnings("unchecked")
    private void render(Object[] r) {
        DashboardData d = (DashboardData) r[0];
        List<DueItem> dues = (List<DueItem>) r[1];
        List<cm.camtel.nextfleet.desktop.data.Prod.WorkOrder> works = (List<cm.camtel.nextfleet.desktop.data.Prod.WorkOrder>) r[2];
        List<cm.camtel.nextfleet.desktop.data.Prod.FuelOrder> fuels = (List<cm.camtel.nextfleet.desktop.data.Prod.FuelOrder>) r[3];
        List<Ops.Mission> missions = (List<Ops.Mission>) r[4];
        List<Vehicle> vehicles = (List<Vehicle>) r[5];
        List<Parc.Utilization> util = (List<Parc.Utilization>) r[6];
        List<Parc.Incident> incidents = (List<Parc.Incident>) r[7];
        List<Parc.Booking> today = (List<Parc.Booking>) r[8];
        List<Ops.VehicleLive> live = (List<Ops.VehicleLive>) r[9];

        List<Attention.Item> items = Attention.build(dues, works, fuels, missions, session.can(Permission.FUEL_ORDER_APPROVE),
                session.can(Permission.MISSION_MANAGE), Instant.now());
        long urgent = items.stream().filter(i -> i.rank() == Attention.Rank.CRITICAL).count();
        int onMission = shell.visible(AppShell.Section.TRACKING) ? live.size()
                : (int) vehicles.stream().filter(v -> v.status() == VehicleStatus.ON_MISSION).count();
        shell.setHead(head(items.size(), urgent, onMission));
        shell.setTodoCount(items.size());

        // colonnes 1–8 : carte, indicateurs neutres, frise des réservations
        Node map = shell.visible(AppShell.Section.TRACKING) ? mapCard(live, vehicles.size()) : fleetCard(vehicles);
        Node strip = kpis(d, vehicles, util, incidents);
        Node frise = bookings(today);
        VBox left = new VBox(16, map, strip, frise);
        // la carte absorbe la hauteur libre (frise courte ou vide) : la colonne finit avec la tuile citron
        VBox.setVgrow(map, Priority.ALWAYS);
        if (map instanceof Region mr) mr.setMaxHeight(Double.MAX_VALUE);
        HBox.setHgrow(left, Priority.ALWAYS);
        left.setMinWidth(560);

        // colonnes 9–12 : héros indigo, puis la seule surface citron « À traiter »
        Node hero = missionTile(missions, vehicles, onMission);
        Node todo = todoTile(items, vehicles, urgent);
        VBox right = new VBox(16, hero, todo);
        VBox.setVgrow(todo, Priority.ALWAYS);
        right.setPrefWidth(365);
        right.setMinWidth(340);
        right.setMaxWidth(380);

        HBox grid = new HBox(24, left, right);
        root.getChildren().setAll(grid);
        if (signature) {
            Motion.stagger(List.of(map, strip, frise, hero));
            // la surface citron arrive en dernier, avec un léger dépassement de ressort
            todo.setOpacity(0);
            todo.setScaleX(0.94);
            todo.setScaleY(0.94);
            Timeline t = new Timeline(new KeyFrame(Motion.LONG, new KeyValue(todo.opacityProperty(), 1, Motion.EASE_OUT),
                    new KeyValue(todo.scaleXProperty(), 1, Motion.SPRING), new KeyValue(todo.scaleYProperty(), 1, Motion.SPRING)));
            t.setDelay(Duration.millis(420));
            t.play();
        }
    }

    // ------------------------------------------------------------------ carte de suivi (positions réelles du serveur)

    static int urgency(Ops.VehicleLive v) {
        return switch (v.state()) {
            case A_VERIFIER -> 0;
            case EN_MOUVEMENT -> 1;
            case ARRET -> 2;
            case SIGNAL_ANCIEN -> 3;
        };
    }

    private Node mapCard(List<Ops.VehicleLive> live, int fleetSize) {
        TileMapView map = new TileMapView(FleetTrackingView.tiles());
        map.setControlsVisible(false);
        map.setMinHeight(360);
        map.setPrefHeight(372);
        List<Ops.VehicleLive> ordered = live.stream().sorted(Comparator.comparingInt(DashboardView::urgency)).toList();
        int k = 0;
        for (Ops.VehicleLive v : ordered) {
            Node m = FleetTrackingView.shapeMarker(v, false, true);
            m.setOnMouseClicked(e -> shell.show(AppShell.Section.TRACKING));
            map.putMarker(v.vehicleId(), v.lat(), v.lon(), m, false);
            if (signature) {   // les repères tombent par ordre d'urgence
                m.setOpacity(0);
                m.setTranslateY(-24);
                Timeline t = new Timeline(new KeyFrame(Motion.LONG, new KeyValue(m.translateYProperty(), 0, Motion.SPRING),
                        new KeyValue(m.opacityProperty(), 1, Motion.EASE_OUT)));
                t.setDelay(Duration.millis(260 + 90L * k++));
                t.play();
            }
        }
        StackPane card = new StackPane(map);
        card.getStyleClass().add("dash-map");
        if (!live.isEmpty()) {
            javafx.application.Platform.runLater(() -> map.fit(live.stream().map(v -> new double[]{v.lat(), v.lon()}).toList(), 110, 70, 90, 60));
            Ops.VehicleLive focus = ordered.get(0);
            boolean check = focus.state() == Ops.LiveState.A_VERIFIER;
            StackPane badge = new StackPane(FleetTrackingView.liveShape(focus.state(), 16));
            badge.getStyleClass().addAll("map-alert-badge", check ? "map-alert-check" : "map-alert-info");
            String speed = focus.speedKmh() == null ? "" : " · " + Math.round(focus.speedKmh()) + " km/h";
            Label t1 = Ui.label(focus.registration() + speed, "map-alert-title");
            Label t2 = Ui.label((check ? focus.openAnomalies() + " constat" + (focus.openAnomalies() > 1 ? "s" : "") + " à vérifier"
                    : focus.stateLabel()) + " · " + focus.driverName() + " · " + focus.missionRef(), "map-alert-sub");
            Button follow = new Button("Suivre");
            follow.getStyleClass().add("btn-action");
            follow.setOnAction(e -> shell.show(AppShell.Section.TRACKING));
            Motion.pressable(follow);
            HBox pill = new HBox(14, badge, new VBox(1, t1, t2), follow);
            pill.setAlignment(Pos.CENTER_LEFT);
            pill.getStyleClass().add("map-alert");
            pill.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            StackPane.setAlignment(pill, Pos.TOP_LEFT);
            StackPane.setMargin(pill, new Insets(20));
            card.getChildren().add(pill);
        }
        Button full = new Button("Ouvrir le suivi", Icons.icon(Icons.ARROW_RIGHT, 16));
        full.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        full.getStyleClass().add("map-open");
        full.setOnAction(e -> shell.show(AppShell.Section.TRACKING));
        StackPane.setAlignment(full, Pos.TOP_RIGHT);
        StackPane.setMargin(full, new Insets(24));
        card.getChildren().add(full);

        // légende : vocabulaire de formes et contrainte GPS rendue visible
        HBox legend = new HBox(16);
        legend.setAlignment(Pos.CENTER_LEFT);
        legend.getStyleClass().add("map-legend");
        Object[][] st = {{Ops.LiveState.EN_MOUVEMENT, "en route"}, {Ops.LiveState.ARRET, "à l'arrêt"},
                {Ops.LiveState.A_VERIFIER, "à vérifier"}, {Ops.LiveState.SIGNAL_ANCIEN, "signal ancien"}};
        for (Object[] o : st) {
            Ops.LiveState s = (Ops.LiveState) o[0];
            long n = live.stream().filter(v -> v.state() == s).count();
            if (n == 0 && s == Ops.LiveState.SIGNAL_ANCIEN) continue;
            HBox it = new HBox(7, FleetTrackingView.liveShape(s, 12), Ui.label(n + " " + o[1], "map-legend-item"));
            it.setAlignment(Pos.CENTER_LEFT);
            legend.getChildren().add(it);
        }
        int off = Math.max(0, fleetSize - live.size());
        legend.getChildren().add(Ui.label(off + " hors mission : non localisé" + (off > 1 ? "s" : ""), "map-legend-note"));
        legend.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(legend, Pos.BOTTOM_LEFT);
        StackPane.setMargin(legend, new Insets(20));
        card.getChildren().add(legend);
        Ui.rounded(card, 38);
        card.setAccessibleText("Carte de suivi : " + live.size() + " véhicule" + (live.size() > 1 ? "s" : "") + " en mission");
        return card;
    }

    /** Profil sans suivi GPS : la place de la carte montre l'état du parc (aucune position affichée). */
    private Node fleetCard(List<Vehicle> vehicles) {
        HBox row = new HBox(12);
        for (VehicleStatus s : List.of(VehicleStatus.IN_SERVICE, VehicleStatus.ON_MISSION, VehicleStatus.AVAILABLE, VehicleStatus.MAINTENANCE)) {
            long n = vehicles.stream().filter(v -> v.status() == s).count();
            VBox t = new VBox(4, Jetons.puce(s.label, s.tone), Motion.odometer(String.valueOf(n), "kpi-figure"));
            t.getStyleClass().add("dash-fleet-cell");
            HBox.setHgrow(t, Priority.ALWAYS);
            t.setMaxWidth(Double.MAX_VALUE);
            row.getChildren().add(t);
        }
        Label note = Ui.label("Le suivi des positions est réservé aux profils autorisés ; aucune position n'est affichée ici.", "footnote", "muted");
        note.setWrapText(true);
        VBox card = new VBox(16, Ui.label("État du parc", "title2"), row, note);
        card.getStyleClass().add("card");
        card.setPrefHeight(400);
        card.setOnMouseClicked(e -> shell.show(AppShell.Section.VEHICLES));
        return card;
    }

    // ------------------------------------------------------------------ tuiles héros

    /** Héros indigo : véhicules en mission / parc, histogramme des départs par heure en pilules (heure courante en rose). */
    private Node missionTile(List<Ops.Mission> missions, List<Vehicle> vehicles, int onMission) {
        int[] perHour = new int[13];
        for (Ops.Mission m : missions) {
            Instant at = m.startedAt() != null ? m.startedAt() : m.plannedStart();
            if (at == null) continue;
            int h = at.atZone(DOUALA).getHour();
            if (h >= 6 && h <= 18) perHour[h - 6]++;
        }
        int peak = 0;
        for (int i = 1; i < perHour.length; i++) if (perHour[i] > perHour[peak]) peak = i;
        int nowIdx = Math.max(0, Math.min(12, java.time.LocalTime.now(DOUALA).getHour() - 6));
        HBox bars = new HBox(6);
        bars.setAlignment(Pos.BOTTOM_RIGHT);
        int max = java.util.Arrays.stream(perHour).max().orElse(0);
        for (int i = 0; i < perHour.length; i++) {
            Region b = new Region();
            b.getStyleClass().add("pill-bar");
            if (i == nowIdx) b.getStyleClass().add("pill-bar-now");
            double h = max == 0 ? 10 : 10 + 46.0 * perHour[i] / max;
            b.setMinSize(10, h);
            b.setPrefSize(10, h);
            b.setMaxSize(10, h);
            bars.getChildren().add(b);
            if (signature) Motion.stretchY(b, Duration.millis(160 + 30L * i));
        }
        HBox top = new HBox(Ui.label("En mission", "tile-kicker"), Ui.spacer(), bars);
        top.setAlignment(Pos.TOP_LEFT);
        HBox fig = new HBox(4, Motion.odometer(String.valueOf(onMission), "tile-hero"), Ui.label("/" + vehicles.size(), "tile-hero-of"));
        fig.setAlignment(Pos.BASELINE_LEFT);
        int pct = vehicles.isEmpty() ? 0 : Math.round(100f * onMission / vehicles.size());
        Label cap = Ui.label("véhicules" + (max > 0 ? " · pic de départs à " + String.format("%02d", peak + 6) + " h" : "") + " · " + pct + " % du parc", "tile-caption");
        VBox t = new VBox(0, top, Ui.spacer(), fig, cap);
        t.getStyleClass().addAll("nf-tile", "nf-tile-indigo", "nf-tile-hero");
        t.setMinHeight(224);
        t.setPrefHeight(224);
        t.setOnMouseClicked(e -> shell.show(shell.visible(AppShell.Section.TRACKING) ? AppShell.Section.TRACKING : AppShell.Section.VEHICLES));
        t.setAccessibleText(onMission + " véhicules en mission sur " + vehicles.size());
        Motion.cardHover(t);
        return t;
    }

    /** La seule surface citron : « À traiter », classé par urgence, actions directes (boutons encre). */
    private Node todoTile(List<Attention.Item> items, List<Vehicle> vehicles, long urgent) {
        Label kicker = Ui.label("À traiter · classé par urgence", "tile-kicker");
        HBox fig = new HBox(Motion.odometer(String.valueOf(items.size()), "tile-hero"), Ui.spacer());
        fig.setAlignment(Pos.BOTTOM_LEFT);
        if (urgent > 0) {
            Label u = new Label(urgent + (urgent > 1 ? " urgents" : " urgent"), Jetons.forme("danger", 12));
            u.getStyleClass().add("todo-urgent");
            u.setGraphicTextGap(7);
            fig.getChildren().add(u);
            HBox.setMargin(u, new Insets(0, 0, 18, 0));
        }
        VBox list = new VBox(0);
        int shown = 0;
        for (Attention.Item it : items) {
            if (shown++ == 3) break;
            list.getChildren().add(todoRow(it, vehicles));
        }
        if (items.isEmpty()) list.getChildren().add(Ui.label("Tout est à jour : aucun document expiré, aucune demande en attente.", "tile-caption"));
        VBox t = new VBox(4, kicker, fig, list, Ui.spacer());
        if (items.size() > 3) {
            int more = items.size() - 3;
            Button all = new Button("Voir les " + more + " autre" + (more > 1 ? "s" : ""), Icons.icon(Icons.ARROW_RIGHT, 18));
            all.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            all.getStyleClass().add("todo-more");
            all.setMaxWidth(Double.MAX_VALUE);
            all.setOnAction(e -> shell.show(AppShell.Section.DUE));
            t.getChildren().add(all);
        }
        t.getStyleClass().addAll("nf-tile", "nf-tile-citron", "todo-tile");
        t.setAccessibleText(items.size() + " éléments à traiter, dont " + urgent + " urgents");
        return t;
    }

    private Node todoRow(Attention.Item it, List<Vehicle> vehicles) {
        String tone = switch (it.rank()) {
            case CRITICAL -> "danger";
            case HIGH -> "warning";
            default -> "info";
        };
        Region shape = Jetons.forme(tone, 14);
        shape.getStyleClass().add("todo-shape");
        Label t = Ui.label(it.title(), "todo-title");
        Label why = Ui.label(it.when() + " · " + it.why(), "todo-why");
        // titres et motifs entiers, sur deux lignes au plus (jamais de troncature au milieu d'un nom)
        t.setMinWidth(0);
        why.setMinWidth(0);
        t.setWrapText(true);
        why.setWrapText(true);
        t.setMaxHeight(Region.USE_PREF_SIZE);
        why.setMaxHeight(36);   // motif : deux lignes au plus, le détail complet est dans l'infobulle
        javafx.scene.control.Tooltip.install(why, new javafx.scene.control.Tooltip(it.when() + " · " + it.why()));
        VBox text = new VBox(1, t, why);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button act = new Button(shortAction(it.action()));
        act.getStyleClass().add("todo-action");
        act.setMinWidth(Region.USE_PREF_SIZE);
        act.getStyleClass().add("todo-action-fixed");   // même largeur pour Voir, Ouvrir, Valider
        act.setOnAction(e -> open(it, vehicles));
        act.setTooltip(new javafx.scene.control.Tooltip(it.action()));
        Motion.pressable(act);
        HBox row = new HBox(12, shape, text, act);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("todo-row");
        row.setOnMouseClicked(e -> open(it, vehicles));
        row.setAccessibleText(Jetons.statut(tone).libelle + " : " + it.title() + ". " + it.why() + ". Action : " + it.action());
        return row;
    }

    /** Verbe court du bouton (« Voir les échéances » → « Voir », « Ouvrir le véhicule » → « Ouvrir »). */
    static String shortAction(String a) {
        String w = a.split(" ")[0];
        return w.length() < 3 ? a : w;
    }

    private void open(Attention.Item it, List<Vehicle> vehicles) {
        switch (it.target()) {
            case VEHICLE -> vehicles.stream().filter(v -> v.registration().replaceAll("[^A-Za-z0-9]", "")
                            .equalsIgnoreCase(it.ref().replaceAll("[^A-Za-z0-9]", ""))).findFirst()
                    .ifPresentOrElse(shell::openVehicle, () -> shell.openVehicles(it.ref()));
            case DUE -> shell.show(AppShell.Section.DUE);
            case MAINTENANCE -> shell.show(shell.visible(AppShell.Section.MAINTENANCE) ? AppShell.Section.MAINTENANCE : AppShell.Section.WORKSHOP);
            case FUEL -> shell.show(AppShell.Section.FUEL);
            case MISSION -> shell.openMission(java.util.UUID.fromString(it.ref()));
        }
    }

    // ------------------------------------------------------------------ indicateurs neutres

    private HBox kpis(DashboardData d, List<Vehicle> vehicles, List<Parc.Utilization> util, List<Parc.Incident> incidents) {
        int total = vehicles.isEmpty() ? d.totalVehicles() : vehicles.size();
        int avail = vehicles.isEmpty() ? d.activeVehicles() : (int) vehicles.stream().filter(v -> v.status() == VehicleStatus.AVAILABLE
                || v.status() == VehicleStatus.IN_SERVICE || v.status() == VehicleStatus.ON_MISSION).count();
        int pct = total == 0 ? 0 : Math.round(100f * avail / total);
        List<Node> k = new ArrayList<>();
        k.add(kpi("Disponibilité", String.valueOf(pct), "%", new Label(avail + " véhicules sur " + total), () -> shell.show(AppShell.Section.VEHICLES)));
        BigDecimal cost = d.monthCostXaf();
        String costTxt = cost == null ? "—" : Ui.decimal(cost.divide(BigDecimal.valueOf(1_000_000), 1, java.math.RoundingMode.HALF_UP), 1);
        k.add(kpi("Coûts du mois", costTxt, "M FCFA", trend(d.costTrendPercent(), "vs " + java.time.YearMonth.now().minusMonths(1).getMonth()
                        .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.FRANCE)),
                shell.visible(AppShell.Section.COSTS) ? () -> shell.show(AppShell.Section.COSTS) : null));
        if (!util.isEmpty()) {
            int u = (int) Math.round(util.stream().mapToInt(Parc.Utilization::utilizationPct).average().orElse(0));
            long low = util.stream().filter(x -> "SOUS_UTILISE".equals(x.level())).count();
            k.add(kpi("Utilisation 30 j", String.valueOf(u), "%", new Label(low + " sous-utilisé" + (low > 1 ? "s" : "")),
                    shell.visible(AppShell.Section.ANALYTICS) ? () -> shell.show(AppShell.Section.ANALYTICS) : null));
        } else {
            k.add(kpi("Consommation", d.avgConsumption() == null ? "—" : Ui.decimal(d.avgConsumption(), 1), "L/100 km",
                    trend(d.consumptionTrendPercent(), "sur un mois"), null));
        }
        long serious = incidents.stream().filter(i -> "GRAVE".equals(i.severity())).count();
        Label sev = serious > 0 ? new Label(serious + " grave" + (serious > 1 ? "s" : ""), Jetons.forme("danger", 12)) : new Label("aucun grave");
        if (serious > 0) sev.getStyleClass().add("kpi-danger");
        k.add(kpi("Sinistres ouverts", String.valueOf(incidents.size()), null, sev,
                shell.visible(AppShell.Section.INCIDENTS) ? () -> shell.show(AppShell.Section.INCIDENTS) : null));
        HBox h = new HBox(16);
        h.getChildren().setAll(k);
        k.forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        return h;
    }

    private static Label trend(BigDecimal p, String suffix) {
        if (p == null) return new Label("tendance indisponible");
        boolean down = p.signum() < 0;
        Label l = new Label(Ui.decimal(p.abs(), 0) + " % " + suffix, Icons.icon(down ? Icons.ARROW_DOWN : Icons.ARROW_UP, 14));
        l.getStyleClass().add(down ? "kpi-good" : "kpi-bad");   // un coût qui baisse est une bonne nouvelle
        return l;
    }

    private VBox kpi(String label, String value, String unit, Label foot, Runnable onClick) {
        HBox fig = new HBox(6, Motion.odometer(value, "kpi-figure"));
        fig.setAlignment(Pos.BASELINE_LEFT);
        if (unit != null) fig.getChildren().add(Ui.label(unit, "kpi-unit"));
        foot.getStyleClass().add("kpi-foot");
        foot.setGraphicTextGap(6);
        VBox t = new VBox(2, Ui.label(label, "kpi-title"), Ui.spacer(), fig, foot);
        t.getStyleClass().addAll("kpi", "dash-kpi");
        t.setMinHeight(144);
        t.setPrefHeight(144);
        t.setPrefWidth(170);
        t.setMinWidth(150);
        t.setMaxWidth(Double.MAX_VALUE);
        if (onClick != null) {
            t.getStyleClass().add("clickable-tile");
            t.setOnMouseClicked(e -> onClick.run());
        }
        t.setAccessibleText(label + " : " + value + (unit == null ? "" : " " + unit) + ", " + foot.getText());
        return t;
    }

    // ------------------------------------------------------------------ frise des réservations du jour

    private Node bookings(List<Parc.Booking> list) {
        List<Parc.Booking> rows = list.stream().filter(b -> !"REFUSEE".equals(b.status()) && !"ANNULEE".equals(b.status()))
                .sorted(Comparator.comparing(Parc.Booking::start)).limit(4).toList();
        long out = list.stream().filter(b -> "REMISE".equals(b.status())).count();
        HBox head = new HBox(Ui.label("Réservations du jour", "title3"), Ui.spacer(),
                Ui.label(rows.size() + " véhicule" + (rows.size() > 1 ? "s" : "") + " de pool · " + out + " clé" + (out > 1 ? "s" : "") + " dehors", "footnote", "muted"));
        head.setAlignment(Pos.CENTER_LEFT);
        double h0 = 7, h1 = 19;
        Pane track = new Pane();
        double th = 28 * Math.max(1, rows.size()) + 20;
        track.setMinHeight(th);
        track.setPrefHeight(th);
        VBox plates = new VBox(4);
        plates.setMinWidth(104);
        DateTimeFormatter hm = DateTimeFormatter.ofPattern("HH:mm", FR);
        for (Parc.Booking b : rows) {
            Label p = Ui.label(b.registration(), "frise-plate");
            p.setMinHeight(24);
            plates.getChildren().add(p);
        }
        Runnable layout = () -> {
            track.getChildren().clear();
            double w = track.getWidth();
            if (w <= 0) return;
            double nowH = hours(Instant.now());
            double nowX = nowH >= h0 && nowH <= h1 ? w * (nowH - h0) / (h1 - h0) : -1000;
            for (int hh = (int) h0; hh <= h1; hh += 2) {
                double x = w * (hh - h0) / (h1 - h0);
                javafx.scene.shape.Line g = new javafx.scene.shape.Line(x, 0, x, th - 20);
                g.getStyleClass().add("viz-grid");
                track.getChildren().add(g);
                // l'heure courante remplace la graduation qu'elle chevaucherait
                if (Math.abs(x - nowX) < 52) continue;
                Label l = Ui.label(String.format("%02d", hh), "viz-axis");
                l.relocate(Math.min(w - 18, Math.max(0, x - 8)), th - 18);
                track.getChildren().add(l);
            }
            int i = 0;
            for (Parc.Booking b : rows) {
                double s = hours(b.start()), e = hours(b.end());
                double x0 = w * (Math.max(h0, s) - h0) / (h1 - h0), x1 = w * (Math.min(h1, e) - h0) / (h1 - h0);
                String who = (b.driverName() == null ? b.requestedBy() : b.driverName()) + " · " + switch (b.status()) {
                    case "REMISE" -> "clés remises " + hm.format((b.handedOverAt() == null ? b.start() : b.handedOverAt()).atZone(DOUALA));
                    case "RETOURNEE" -> "rendue";
                    case "DEMANDEE" -> "à valider";
                    default -> "à venir " + hm.format(b.start().atZone(DOUALA));
                };
                Label bar = new Label(who);
                bar.getStyleClass().addAll("frise-bar", "bar-" + b.status());
                bar.setMinWidth(0);
                bar.resizeRelocate(x0, i * 28, Math.max(28, x1 - x0), 24);
                track.getChildren().add(bar);
                i++;
            }
            double now = hours(Instant.now());
            if (now >= h0 && now <= h1) {
                double x = w * (now - h0) / (h1 - h0);
                Region line = new Region();
                line.getStyleClass().add("gantt-now");
                line.resizeRelocate(x - 1, 0, 2, th - 20);
                Label t = Ui.label(hm.format(Instant.now().atZone(DOUALA)), "frise-now");
                t.relocate(Math.min(w - 44, x + 5), th - 19);
                track.getChildren().addAll(line, t);
            }
        };
        track.widthProperty().addListener((o, a, b) -> layout.run());
        HBox.setHgrow(track, Priority.ALWAYS);
        Node body = rows.isEmpty() ? Ui.label("Aucune réservation aujourd'hui.", "footnote", "muted") : new HBox(12, plates, track);
        VBox card = new VBox(12, head, body);
        card.getStyleClass().addAll("card", "frise");
        card.setOnMouseClicked(e -> shell.show(AppShell.Section.BOOKINGS));
        return card;
    }

    private static double hours(Instant i) {
        java.time.ZonedDateTime z = i.atZone(DOUALA);
        java.time.LocalDate today = java.time.LocalDate.now(DOUALA);
        if (z.toLocalDate().isBefore(today)) return 0;
        if (z.toLocalDate().isAfter(today)) return 24;
        return z.getHour() + z.getMinute() / 60.0;
    }

    static Node wrapTooltip(Node disabledControl, String text) {
        // Un contrôle désactivé ne reçoit pas les survols : l'infobulle est portée par un conteneur.
        StackPane p = new StackPane(disabledControl);
        javafx.scene.control.Tooltip.install(p, new javafx.scene.control.Tooltip(text));
        return p;
    }

    static String capitalize(String s) {
        return s == null || s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
