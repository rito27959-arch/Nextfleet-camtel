package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.Page;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Models.VehicleStatus;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Écran 03 — Liste des véhicules : recherche, filtres, pagination, fiche latérale (écran 10, partiel). */
public final class VehiclesView extends BorderPane {

    private static final int PAGE_SIZE = 10;

    private final FleetGateway gateway;
    private final Session session;
    private final TextField search = new TextField();
    private final ToggleGroup filters = new ToggleGroup();
    /** Scores de santé (échéances à 30 jours + statut), calculés dès que les échéances sont reçues. */
    private final java.util.Map<java.util.UUID, Health.Score> health = new java.util.concurrent.ConcurrentHashMap<>();
    private java.util.List<cm.camtel.nextfleet.desktop.data.Models.DueItem> dues;
    private final TableView<Vehicle> table = VehicleTable.create(false, v -> dues == null ? null
            : health.computeIfAbsent(v.id(), id -> Health.of(v, dues, 0)));
    private final VBox body = new VBox(12);
    private final Label pageInfo = Ui.label("", "muted", "t-12");
    private final Button prev = new Button("Précédent");
    private final Button next = new Button("Suivant");
    private final PauseTransition debounce = new PauseTransition(Duration.millis(250));
    private VehicleStatus status;
    private String direction;
    private final javafx.scene.control.ComboBox<String> directionBox = new javafx.scene.control.ComboBox<>();
    private int page;
    private long total;

    private final AppShell shell;
    private final StackPane layers = new StackPane();
    /** Bande « bento » des états du parc ; chaque tuile filtre la liste. */
    private final HBox band = new HBox(12);
    private final java.util.Map<VehicleStatus, ToggleButton> chipOf = new java.util.EnumMap<>(VehicleStatus.class);
    private ToggleButton allChip;
    private Node overlay;

    public VehiclesView(FleetGateway gateway, Session session, String initialQuery, AppShell shell) {
        this.gateway = gateway;
        this.session = session;
        this.shell = shell;
        VBox content = new VBox(16, header(), band, toolbar(), body);
        content.getStyleClass().add("content");
        // la page défile : la bande d'états et la liste complète restent lisibles à 900 px de haut
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(content);
        scroll.setFitToWidth(true);
        Motion.smoothScroll(scroll);
        layers.getChildren().add(scroll);
        setCenter(layers);

        prev.getStyleClass().add("btn-secondary");
        next.getStyleClass().add("btn-secondary");
        prev.setOnAction(e -> { page--; load(); });
        next.setOnAction(e -> { page++; load(); });
        // une ligne ouvre la fiche 360° pleine page (navigation « push ») ; sans coquille, la feuille latérale
        table.getSelectionModel().selectedItemProperty().addListener((o, a, v) -> {
            if (v == null) return;
            if (shell != null) javafx.application.Platform.runLater(() -> shell.openVehicle(v));
            else openSheet(v);
        });
        if (initialQuery != null) search.setText(initialQuery);
        Ui.async(() -> gateway.vehicles(null, null, 0, 500).items(), this::renderBand, err -> band.setManaged(false));
        Ui.async(() -> gateway.dueDates(30), list -> {
            dues = list;
            health.clear();
            table.refresh();
        }, err -> { });
        debounce.setOnFinished(e -> { page = 0; load(); });
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        load();
    }

    /**
     * États du parc en tuiles à chiffre héros (coins asymétriques) : en mission en aplat indigo, entretien requis en
     * aplat mandarine ; un clic applique le filtre correspondant.
     */
    private void renderBand(java.util.List<Vehicle> all) {
        band.getChildren().clear();
        Object[][] spec = {
                {null, "Parc actif", "nf-tile-indigo", "info"},
                {VehicleStatus.ON_MISSION, "En déplacement", "nf-tile-paper", "info"},
                {VehicleStatus.IN_SERVICE, "En service", "nf-tile-paper", "ok"},
                {VehicleStatus.AVAILABLE, "Disponibles", "nf-tile-paper", "ok"},
                {VehicleStatus.MAINTENANCE, "Entretien requis", "nf-tile-paper", "warning"},
                {VehicleStatus.OUT_OF_SERVICE, "Hors service", "nf-tile-paper", "neutral"}};
        for (Object[] sp : spec) {
            VehicleStatus st = (VehicleStatus) sp[0];
            long n = st == null ? all.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).count()
                    : all.stream().filter(v -> v.status() == st).count();
            // même forme et même ton que la puce du tableau (une seule table statut → forme : VehicleStatus.tone)
            HBox kick = new HBox(8, Jetons.forme(st == null ? (String) sp[3] : st.tone, 12), Ui.label((String) sp[1], "tile-kicker"));
            kick.setAlignment(Pos.CENTER_LEFT);
            VBox t = new VBox(2, kick, Ui.spacer(), Motion.odometer(String.valueOf(n), "tile-hero-sm"));
            t.getStyleClass().addAll("nf-tile", "nf-tile-strip", (String) sp[2]);
            t.setMinHeight(128);
            t.setPrefWidth(180);
            t.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(t, javafx.scene.layout.Priority.ALWAYS);
            t.setAccessibleText(sp[1] + " : " + n);
            t.setOnMouseClicked(e -> {
                ToggleButton c = st == null ? allChip : chipOf.get(st);
                if (c != null) c.fire();
            });
            Motion.cardHover(t);
            band.getChildren().add(t);
        }
        Motion.stagger(band.getChildren());
    }

    private Node header() {
        VBox titles = new VBox(4, Ui.label("Votre flotte", "large-title"),
                Ui.label("Chaque véhicule, son état, son conducteur et sa prochaine échéance.", "page-sub"));
        HBox h = new HBox(titles, Ui.spacer());
        h.setAlignment(Pos.BOTTOM_LEFT);
        Button add = new Button("Nouveau véhicule", Icons.icon(Icons.PLUS, 15));
        add.getStyleClass().add("btn-action");
        if (session.can(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE)) {
            add.setOnAction(e -> openForm());
            h.getChildren().add(add);
        } else {
            add.setDisable(true);
            h.getChildren().add(DashboardView.wrapTooltip(add, "Réservé au gestionnaire de flotte (vehicle:write)."));
        }
        return h;
    }

    private Node toolbar() {
        search.setPromptText("Plaque, modèle, direction…");
        search.getStyleClass().add("search-field");
        search.setPrefWidth(340);
        search.setMinWidth(320);   // l'invite « Plaque, modèle, direction… » reste entière
        search.setAccessibleText("Rechercher un véhicule");
        StackPane sbox = new StackPane(search, Icons.icon(Icons.SEARCH, 16));
        StackPane.setAlignment(sbox.getChildren().get(1), Pos.CENTER_LEFT);
        sbox.getChildren().get(1).setTranslateX(12);
        sbox.getChildren().get(1).setMouseTransparent(true);
        // pastilles d'état sur une rangée qui passe à la ligne : le filtre actif est toujours visible
        javafx.scene.layout.FlowPane chips = new javafx.scene.layout.FlowPane(8, 8);
        chips.setAlignment(Pos.CENTER_LEFT);
        allChip = addChip(chips, "Tous", null);
        allChip.setSelected(true);
        addChip(chips, "En service", VehicleStatus.IN_SERVICE);
        addChip(chips, "En déplacement", VehicleStatus.ON_MISSION);
        addChip(chips, "Disponible", VehicleStatus.AVAILABLE);
        addChip(chips, "Entretien", VehicleStatus.MAINTENANCE);
        addChip(chips, "Hors service", VehicleStatus.OUT_OF_SERVICE);
        addChip(chips, "Archivés", VehicleStatus.ARCHIVED);
        directionBox.setPromptText("Toutes les directions");
        directionBox.setAccessibleText("Filtrer par direction");
        directionBox.setMinWidth(215);
        directionBox.setVisible(false);
        directionBox.setManaged(false);
        directionBox.setOnAction(e -> {
            String v = directionBox.getValue();
            String next = v == null || v.startsWith("Toutes") ? null : v;
            if (java.util.Objects.equals(next, direction)) return;
            direction = next;
            page = 0;
            load();
        });
        Ui.async(gateway::directions, l -> {
            if (l.isEmpty()) return;
            directionBox.getItems().setAll(l);
            directionBox.getItems().add(0, "Toutes les directions");
            directionBox.setVisible(true);
            directionBox.setManaged(true);
        }, err -> { });
        HBox fields = new HBox(16, sbox, directionBox);
        fields.setAlignment(Pos.CENTER_LEFT);
        return new VBox(12, fields, chips);
    }

    private ToggleButton addChip(javafx.scene.layout.Pane box, String label, VehicleStatus s) {
        ToggleButton b = new ToggleButton(label);
        b.getStyleClass().add("chip");
        b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        b.setToggleGroup(filters);
        b.setOnAction(e -> {
            if (!b.isSelected()) b.setSelected(true);   // un filtre est toujours actif
            status = s;
            page = 0;
            load();
        });
        b.setAccessibleText("Filtrer : " + label);
        if (s != null) chipOf.put(s, b);
        box.getChildren().add(b);
        return b;
    }

    private void load() {
        String q = search.getText();
        VehicleStatus st = status;
        String dir = direction;
        int p = page;
        // un tableau déjà affiché reste en place pendant le rechargement (pas de squelette) : hors ligne, il est gardé, grisé
        boolean shown = body.lookup(".table-view") != null;
        Ui.load("vehicles:" + q + ":" + st + ":" + dir + ":" + p, () -> gateway.vehicles(q, st, dir, p, PAGE_SIZE), this::render, this::fail, shown ? null : () -> {
            VBox sk = new VBox(8);
            for (int i = 0; i < 6; i++) sk.getChildren().add(Ui.skeleton(-1, 40));
            sk.getStyleClass().add("card");
            body.getChildren().setAll(sk);
        });
    }

    private void render(Page<Vehicle> r) {
        total = r.total();
        loadedAt = java.time.Instant.now();
        if (r.items().isEmpty()) {
            boolean searched = !search.getText().isBlank();
            boolean filtered = searched || status != null || direction != null;
            if (!searched && status != null) {
                // filtre d'état sans recherche : une liste vide, pas une recherche infructueuse
                ToggleButton chip = chipOf.get(status);
                String etat = chip == null ? "ce filtre" : "le filtre « " + chip.getText() + " »";
                body.getChildren().setAll(Ui.statePanel(Icons.CAR, "Aucun véhicule dans cet état",
                        "Aucun véhicule de votre périmètre ne correspond à " + etat + " aujourd'hui."));
            } else {
                body.getChildren().setAll(Ui.statePanel(filtered ? Icons.SEARCH : Icons.CAR,
                        filtered ? "Aucun véhicule ne correspond" : "Aucun véhicule dans votre périmètre",
                        filtered ? "Modifiez la recherche ou le filtre." : "Les véhicules de votre entité apparaîtront ici."));
            }
            return;
        }
        table.setItems(FXCollections.observableArrayList(r.items()));
        table.setFixedCellSize(52);
        table.setPrefHeight(52 * r.items().size() + 42);
        long from = (long) r.page() * r.size() + 1;
        long to = from + r.items().size() - 1;
        pageInfo.setText(from + "–" + to + " sur " + total + " véhicule" + (total > 1 ? "s" : ""));
        prev.setDisable(page == 0);
        next.setDisable(to >= total);
        HBox pager = new HBox(10, pageInfo, Ui.spacer(), prev, next);
        pager.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(8, table, pager);
        card.getStyleClass().add("card");
        body.getChildren().setAll(card);
    }

    private java.time.Instant loadedAt;

    private void fail(GatewayException e) {
        // hors ligne avec des données déjà affichées : on les garde, grisées, sous un bandeau daté (jamais une page vide)
        if (e.kind() == GatewayException.Kind.NETWORK && loadedAt != null && !body.getChildren().isEmpty()
                && !body.getChildren().get(0).getStyleClass().contains("stale-banner") && body.lookup(".table-view") != null) {
            body.getChildren().forEach(n -> {
                n.setOpacity(0.45);
                n.setDisable(true);
            });
            body.getChildren().add(0, Etats.horsLigne(loadedAt, this::load));
            return;
        }
        if (e.kind() == GatewayException.Kind.NETWORK && !body.getChildren().isEmpty()
                && body.getChildren().get(0).getStyleClass().contains("stale-banner")) return;   // déjà signalé
        body.getChildren().setAll(Ui.errorBanner(e, this::load));
    }

    /** Recette : relance le chargement (comme « Réessayer »). */
    public void reloadForTest() {
        load();
    }

    /** Ouvre directement la fiche d'un véhicule (depuis la recherche globale). */
    void openVehicle(Vehicle v) {
        openSheet(v);
    }

    private void openSheet(Vehicle v) {
        VehicleSheet sheet = new VehicleSheet(v, gateway, shell, () -> {
            closeOverlay();
            table.getSelectionModel().clearSelection();
        }, session.can(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_ARCHIVE) ? () -> confirmArchive(v) : null);
        showOverlay(sheet, 420);
    }

    private void openForm() {
        VehicleFormView form = new VehicleFormView(gateway, created -> {
            closeOverlay();
            search.setText(created.registration());
            if (shell != null) shell.toasts().success("Véhicule enregistré", created.registration() + " · " + created.label());
        }, this::closeOverlay);
        showOverlay(form, 460);
    }

    /**
     * Archivage confirmé par une alerte (HIG : action délibérée → bouton « Archiver » en style normal, préféré ;
     * Annuler à gauche). En cas de conflit de version, l'erreur est expliquée par une seconde alerte.
     */
    private void confirmArchive(Vehicle v) {
        StackPane host = shell;
        AlertDialog.show(host, Ui.symbolTile(Icons.DOC, "tile-orange"), "Archiver " + v.registration() + " ?",
                "Le véhicule disparaîtra du parc actif. Son historique et ses pièces restent consultables.",
                java.util.List.of(AlertDialog.Action.cancel("Annuler"), AlertDialog.Action.preferred("Archiver", () ->
                        Ui.async(() -> gateway.archiveVehicle(v.id(), v.version(), "Archivage depuis la fiche véhicule"), a -> {
                            closeOverlay();
                            shell.toasts().show(Ui.symbolTile(Icons.CHECK, "tile-green"), "Véhicule archivé",
                                    a.registration() + " a été retiré du parc actif.", null);
                            load();
                        }, err -> AlertDialog.show(host, null, "Archivage impossible", err.getMessage(),
                                java.util.List.of(AlertDialog.Action.preferred("OK", () -> { })))))));
    }

    /** Feuille latérale sur voile : glisse depuis la droite avec un ressort ; clic sur le voile ou Échap pour fermer. */
    private void showOverlay(javafx.scene.layout.Region panel, double width) {
        if (overlay != null) layers.getChildren().remove(overlay);
        javafx.scene.layout.Region scrim = new javafx.scene.layout.Region();
        scrim.getStyleClass().add("scrim");
        scrim.setOnMouseClicked(e -> {
            closeOverlay();
            table.getSelectionModel().clearSelection();
        });
        panel.setMaxWidth(width);
        panel.setPrefWidth(width);
        StackPane o = new StackPane(scrim, panel);
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        o.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) closeOverlay();
        });
        overlay = o;
        layers.getChildren().add(o);
        Motion.enter(scrim, javafx.util.Duration.ZERO, 0);
        Motion.slideInFromRight(panel, width);
        panel.requestFocus();
    }

    private void closeOverlay() {
        Node o = overlay;
        if (o == null) return;
        overlay = null;
        Node panel = ((StackPane) o).getChildren().get(1);
        Motion.slideOutToRight(panel, 460, () -> layers.getChildren().remove(o));
        javafx.animation.FadeTransition f = new javafx.animation.FadeTransition(Motion.FAST, ((StackPane) o).getChildren().get(0));
        f.setToValue(0);
        if (!Motion.isReduced()) f.play();
    }

    /** Pour la recette automatisée : sélectionne le premier véhicule affiché. */
    /** Recette : applique un filtre d'état comme un clic sur sa pastille. */
    public void filterForTest(VehicleStatus s) {
        ToggleButton b = chipOf.get(s);
        if (b != null) b.fire();
    }

    public void selectFirstForTest() {
        if (!table.getItems().isEmpty()) table.getSelectionModel().select(0);
    }

    public void archiveFirstForTest() {
        if (!table.getItems().isEmpty()) confirmArchive(table.getItems().get(0));
    }

    public void openFormForTest() {
        openForm();
    }
}
