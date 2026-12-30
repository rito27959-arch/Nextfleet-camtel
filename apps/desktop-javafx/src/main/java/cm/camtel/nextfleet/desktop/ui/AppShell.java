package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.Models.DueLevel;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static cm.camtel.nextfleet.domain.security.Permission.*;

/**
 * Coquille de l'application bureau, direction « Haute tension » : une barre supérieure avec le mot-symbole, la
 * navigation compacte en pilules (Aujourd'hui, Carte, Planning, Parc, Atelier, Analyses, Réglages), la recherche
 * universelle (Ctrl K), les notifications et le compte. Chaque rubrique regroupe plusieurs écrans, présentés en
 * onglets-pilules sous la barre. Les droits (RoleUi / permissions) décident de ce qui est visible ; le serveur
 * revérifie chaque appel.
 */
public final class AppShell extends StackPane {

    public enum Section {
        MY_MISSIONS("Mes missions", Icons.ROUTE), WORKSHOP("Interventions", Icons.WRENCH), USERS("Comptes et rôles", Icons.USERS),
        OVERVIEW("Tableau de bord", Icons.HOME), TRACKING("Suivi en direct", Icons.LOCATION), MISSIONS("Missions", Icons.ROUTE), MESSAGES("Messages", Icons.BUBBLE),
        ASSISTANT("Assistant", Icons.SPARK), VEHICLES("Véhicules", Icons.CAR), DUE("Échéances", Icons.CALENDAR), OIL("Vidanges", Icons.DROP),
        DRIVERS("Conducteurs", Icons.USER), CATALOGUE("Catalogue 3D", Icons.CUBE), AUDIT("Journal d'audit", Icons.LIST), MAINTENANCE("Interventions", Icons.WRENCH),
        FUEL("Carburant", Icons.FUEL), COSTS("Coûts", Icons.CHART), REPORTS("Rapports", Icons.REPORT),
        BOOKINGS("Réservations", Icons.KEY), INCIDENTS("Sinistres", Icons.ALERT), FINES("Amendes", Icons.TICKET),
        STOCK("Magasin", Icons.BOX), PREVENTIVE("Préventif", Icons.SHIELD), ANALYTICS("Analyses", Icons.BARS_UP),
        ANOMALIES("Écarts", Icons.ALERT), INSPECTIONS("Contrôles", Icons.CHECK), TRACKERS("Émetteurs GPS", Icons.LOCATION),
        SETTINGS("Préférences", Icons.GEAR);

        final String label;
        final String icon;

        Section(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    /** Rubriques de la navigation principale ; chacune regroupe des écrans (onglets-pilules). */
    public enum Rubrique {
        AUJOURDHUI("Aujourd'hui", Icons.HOME), CARTE("Suivi en direct", Icons.LOCATION), PLANNING("Planning", Icons.CALENDAR),
        PARC("Parc", Icons.CAR), ATELIER("Atelier", Icons.WRENCH), ANALYSES("Analyses", Icons.BARS_UP),
        MESSAGES("Messages", Icons.BUBBLE), ASSISTANT("Assistant", Icons.SPARK), REGLAGES("Réglages", Icons.GEAR);

        public final String label;
        final String icon;

        Rubrique(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    /** Écrans par rubrique, dans l'ordre des onglets (et des raccourcis Ctrl+1…9). */
    static final Map<Rubrique, List<Section>> RUBRIQUES = new EnumMap<>(Rubrique.class);
    static {
        RUBRIQUES.put(Rubrique.AUJOURDHUI, List.of(Section.OVERVIEW, Section.MY_MISSIONS));
        RUBRIQUES.put(Rubrique.CARTE, List.of(Section.TRACKING, Section.MISSIONS, Section.ANOMALIES));
        RUBRIQUES.put(Rubrique.PLANNING, List.of(Section.BOOKINGS, Section.DUE));
        RUBRIQUES.put(Rubrique.PARC, List.of(Section.VEHICLES, Section.DRIVERS, Section.FUEL, Section.INCIDENTS, Section.FINES, Section.CATALOGUE));
        RUBRIQUES.put(Rubrique.ATELIER, List.of(Section.WORKSHOP, Section.MAINTENANCE, Section.PREVENTIVE, Section.OIL, Section.INSPECTIONS, Section.STOCK));
        RUBRIQUES.put(Rubrique.ANALYSES, List.of(Section.ANALYTICS, Section.COSTS, Section.REPORTS));
        RUBRIQUES.put(Rubrique.MESSAGES, List.of(Section.MESSAGES));
        RUBRIQUES.put(Rubrique.ASSISTANT, List.of(Section.ASSISTANT));
        RUBRIQUES.put(Rubrique.REGLAGES, List.of(Section.SETTINGS, Section.USERS, Section.TRACKERS, Section.AUDIT));
    }

    /** Écrans d'une rubrique, tous profils confondus (règle pure, testée). */
    public static List<Section> screensOf(Rubrique r) {
        return RUBRIQUES.get(r);
    }

    /** Rubrique d'un écran (règle pure, testée). */
    public static Rubrique rubriqueOf(Section s) {
        for (Map.Entry<Rubrique, List<Section>> e : RUBRIQUES.entrySet()) if (e.getValue().contains(s)) return e.getKey();
        return Rubrique.AUJOURDHUI;
    }

    private final FleetGateway gateway;
    private final Session session;
    private final Runnable onLogout;
    private final Theme.Control theme;
    private final StackPane content = new StackPane();
    private final Map<Rubrique, ToggleButton> nav = new EnumMap<>(Rubrique.class);
    private final ToggleGroup group = new ToggleGroup();
    private final HBox subnav = new HBox(6);
    private final Toasts toasts = new Toasts();
    private final CommandPalette palette = new CommandPalette(this);
    private final Label dueBadge = Ui.label("", "nav-count", "nav-count-alert");
    private final Label messagesBadge = Ui.label("", "nav-count");
    private final Label bellBadge = Ui.label("", "notif-badge");
    private final Button themeButton = new Button();
    private Node current;
    private Section currentSection;
    private Node sidePanel;
    private int sectionIndex;
    private int lastSectionIndex;

    public AppShell(FleetGateway gateway, Session session, Runnable onLogout, Theme.Control theme) {
        this.gateway = gateway;
        this.session = session;
        this.onLogout = onLogout;
        this.theme = theme;
        BorderPane frame = new BorderPane();
        frame.getStyleClass().add("app-backdrop");
        frame.setLeft(sidebar());
        subnav.getStyleClass().add("subnav");
        subnav.setAlignment(Pos.CENTER_LEFT);
        HBox toolsRow = new HBox(12, subnav, Ui.spacer(), tools());
        subnav.setMinWidth(Region.USE_PREF_SIZE);
        toolsRow.getStyleClass().add("tools-row");
        toolsRow.setAlignment(Pos.CENTER_LEFT);
        BorderPane main = new BorderPane();
        main.setTop(toolsRow);
        main.setCenter(content);
        frame.setCenter(main);
        getChildren().addAll(frame, toasts.host());
        sceneProperty().addListener((o, a, scene) -> {
            if (scene != null) {
                // raccourcis clavier : Ctrl+K recherche, Ctrl+1…7 rubriques, Ctrl+R actualiser, Ctrl+, réglages
                scene.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), palette::open);
                scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), palette::open);
                scene.getAccelerators().put(new KeyCodeCombination(KeyCode.R, KeyCombination.SHORTCUT_DOWN), this::refresh);
                scene.getAccelerators().put(new KeyCodeCombination(KeyCode.COMMA, KeyCombination.SHORTCUT_DOWN), () -> show(Section.SETTINGS));
                List<Rubrique> order = rubriques();
                KeyCode[] keys = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5,
                        KeyCode.DIGIT6, KeyCode.DIGIT7, KeyCode.DIGIT8, KeyCode.DIGIT9};
                for (int i = 0; i < Math.min(order.size(), keys.length); i++) {
                    Rubrique r = order.get(i);
                    scene.getAccelerators().put(new KeyCodeCombination(keys[i], KeyCombination.SHORTCUT_DOWN), () -> showRubrique(r));
                }
            }
        });
        if (session.can(VEHICLE_READ)) {
            refreshDueBadge();
            refreshBellBadge();
        }
        refreshMessagesBadge();
        show(home());
    }

    // ------------------------------------------------------------------ profils : navigation selon les permissions

    /** Visibilité d'une section pour la session ; le serveur revérifie chaque appel (masquage ≠ sécurité). */
    public boolean visible(Section s) {
        return visibleFor(s, session);
    }

    /** Règle de navigation pure (testée sans interface) : section visible pour une session donnée. */
    public static boolean visibleFor(Section s, Session session) {
        return switch (s) {
            case MY_MISSIONS -> session.can(MISSION_DRIVE) && !session.can(MISSION_MANAGE);
            case WORKSHOP -> session.can(MAINTENANCE_WRITE);
            case USERS -> session.can(ADMIN_USERS);
            case OVERVIEW -> session.can(VEHICLE_READ) && session.can(COST_READ);
            case MISSIONS -> session.can(MISSION_MANAGE) || session.can(GPS_READ);
            case TRACKING -> session.can(MISSION_MANAGE) || session.can(GPS_READ);
            case MESSAGES -> session.can(CHAT_USE);
            case ASSISTANT -> session.can(ASSISTANT_USE);
            case VEHICLES, DUE -> session.can(VEHICLE_READ);
            case OIL -> session.can(VEHICLE_READ) || session.can(MAINTENANCE_WRITE);
            case DRIVERS -> session.can(DRIVER_READ);
            case CATALOGUE -> session.can(VEHICLE_READ) || session.can(MAINTENANCE_WRITE);
            case AUDIT -> session.can(AUDIT_READ);
            case MAINTENANCE -> session.can(VEHICLE_WRITE);
            case FUEL -> session.can(FUEL_ORDER_CREATE) || session.can(FUEL_ORDER_APPROVE) || session.can(FUEL_FILL_CREATE);
            case COSTS -> session.can(COST_READ);
            case REPORTS -> session.can(REPORT_EXPORT);
            case BOOKINGS -> session.can(BOOKING_REQUEST) || session.can(BOOKING_APPROVE);
            case INCIDENTS -> session.can(INCIDENT_DECLARE) || session.can(INCIDENT_MANAGE) || (session.can(VEHICLE_READ) && session.can(COST_READ));
            case FINES -> session.can(FINE_MANAGE) || session.can(COST_READ);
            case STOCK -> session.can(STOCK_WRITE) || session.can(MAINTENANCE_WRITE) || session.can(COST_READ);
            case PREVENTIVE -> session.can(VEHICLE_WRITE) || session.can(MAINTENANCE_WRITE);
            case ANALYTICS -> session.can(COST_READ) || session.can(GPS_READ);
            case ANOMALIES -> session.can(ANOMALY_READ);
            // supervision par le gestionnaire de flotte : la liste porte des immatriculations (donnée métier), donc pas l'administrateur technique
            case TRACKERS -> session.can(GPS_READ) && session.can(MISSION_MANAGE);
            case INSPECTIONS -> session.can(MAINTENANCE_WRITE) || (session.can(VEHICLE_READ) && session.can(VEHICLE_WRITE));
            case SETTINGS -> true;
        };
    }

    /** Sections visibles pour ce profil (hors Réglages), dans l'ordre de déclaration. */
    public List<Section> sections(boolean upcomingOnes) {
        return sectionsFor(session, upcomingOnes);
    }

    /** Tous les modules sont livrés : la liste « à venir » est toujours vide. */
    public static List<Section> sectionsFor(Session session, boolean upcomingOnes) {
        if (upcomingOnes) return List.of();
        return java.util.Arrays.stream(Section.values()).filter(s -> s != Section.SETTINGS && visibleFor(s, session)).toList();
    }

    /** Écrans visibles d'une rubrique pour ce profil. */
    List<Section> sectionsOf(Rubrique r) {
        return RUBRIQUES.get(r).stream().filter(this::visible).toList();
    }

    /** Rubriques ayant au moins un écran visible (les autres disparaissent de la navigation). */
    List<Rubrique> rubriques() {
        return java.util.Arrays.stream(Rubrique.values()).filter(r -> !sectionsOf(r).isEmpty()).toList();
    }

    public Section home() {
        List<Section> l = sections(false);
        return l.isEmpty() ? Section.SETTINGS : l.get(0);
    }

    public Session session() {
        return session;
    }

    public FleetGateway gateway() {
        return gateway;
    }

    public void refreshMessagesBadge() {
        if (!session.can(CHAT_USE)) return;
        Ui.async(gateway::conversations, list -> {
            long n = list.stream().mapToLong(cm.camtel.nextfleet.desktop.data.Ops.Conversation::unread).sum();
            messagesBadge.setText(String.valueOf(n));
            messagesBadge.setVisible(n > 0);
            messagesBadge.setManaged(n > 0);
            messagesBadge.setAccessibleText(n + " messages non lus");
            renderSubnav();
        }, err -> messagesBadge.setVisible(false));
    }

    // ------------------------------------------------------------------ actions partagées (Réglages, alertes, notifications)

    public boolean isDark() {
        return theme.isDark();
    }

    public void setDark(boolean dark) {
        theme.setMode(dark ? Theme.Mode.SOMBRE : Theme.Mode.CLAIR);
        updateThemeButton();
    }

    public Theme.Control theme() {
        return theme;
    }

    /** Déconnexion confirmée par une alerte (titre précis, Annuler à gauche, action à droite). */
    public void confirmLogout() {
        AlertDialog.show(this, Ui.symbolTile(Icons.LOCK, "tile-navy"), "Se déconnecter de NexFleet ?",
                "Votre session sera révoquée sur ce poste.",
                java.util.List.of(AlertDialog.Action.cancel("Annuler"),
                        AlertDialog.Action.preferred("Se déconnecter", onLogout)));
    }

    public void openNotificationCenter() {
        NotificationCenter nc = new NotificationCenter(gateway, this::closeSidePanel, n -> {
            closeSidePanel();
            if (n.targetSection() == null) return;
            String target = n.targetSection().toUpperCase(java.util.Locale.ROOT);
            switch (target) {
                case "VEHICLES" -> openVehicles(n.targetQuery());
                case "FUEL" -> show(Section.FUEL);
                case "WORKSHOP" -> show(visible(Section.WORKSHOP) ? Section.WORKSHOP : Section.MAINTENANCE);
                case "ANOMALIES" -> show(visible(Section.ANOMALIES) ? Section.ANOMALIES : home());
                case "MISSIONS" -> show(visible(Section.MISSIONS) ? Section.MISSIONS : Section.MY_MISSIONS);
                default -> {
                    try {
                        show(Section.valueOf(target));
                    } catch (IllegalArgumentException e) {
                        show(home());
                    }
                }
            }
        }, this::refreshBellBadge);
        showSidePanel(nc, 420);
    }

    /** Feuille latérale (formulaire, détail) décollée des bords ; Échap ou clic sur le voile la ferme. */
    public void openSheet(Region panel, double width) {
        showSidePanel(panel, width);
    }

    public void closeSheet() {
        closeSidePanel();
    }

    private void showSidePanel(Region panel, double width) {
        closeSidePanelNow();
        Region scrim = new Region();
        scrim.getStyleClass().add("scrim");
        scrim.setOnMouseClicked(e -> closeSidePanel());
        panel.setMaxWidth(width);
        panel.setPrefWidth(width);
        panel.getStyleClass().add("side-sheet");
        StackPane layer = new StackPane(scrim, panel);
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        StackPane.setMargin(panel, new Insets(12));
        Ui.rounded(panel, 30);
        layer.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) closeSidePanel();
        });
        sidePanel = layer;
        getChildren().add(getChildren().size() - 1, layer);   // sous les bannières
        Motion.enter(scrim, javafx.util.Duration.ZERO, 0);
        Motion.slideInFromRight(panel, width);
        layer.requestFocus();
    }

    private void closeSidePanel() {
        Node layer = sidePanel;
        if (layer == null) return;
        sidePanel = null;
        Node panel = ((StackPane) layer).getChildren().get(1);
        Motion.slideOutToRight(panel, 420, () -> getChildren().remove(layer));
    }

    private void closeSidePanelNow() {
        if (sidePanel != null) getChildren().remove(sidePanel);
        sidePanel = null;
    }

    private void refreshBellBadge() {
        Ui.async(gateway::notifications, list -> {
            long n = NotificationCenter.unread(list);
            bellBadge.setText(n > 99 ? "99+" : String.valueOf(n));
            bellBadge.setVisible(n > 0);
            bellBadge.setAccessibleText(n + " notifications non lues");
        }, err -> bellBadge.setVisible(false));
    }

    private void refreshDueBadge() {
        Ui.async(() -> gateway.dueDates(30), list -> {
            long n = list.stream().filter(d -> d.level() != DueLevel.A_JOUR).count();
            dueBadge.setText(String.valueOf(n));
            dueBadge.setVisible(n > 0);
            dueBadge.setManaged(n > 0);
            dueBadge.setAccessibleText(n + " échéances à traiter");
            renderSubnav();
        }, err -> dueBadge.setVisible(false));
    }

    public Toasts toasts() {
        return toasts;
    }

    // ------------------------------------------------------------------ colonne de navigation (encre) et outils

    private final VBox side = new VBox();
    private final Node brandFull = Brand.lockup("brand-wordmark-md", 34, true);
    private final Node brandMono = Brand.icone(40, true);

    /**
     * Colonne de navigation de la direction (232 px, encre) : mot-symbole, une pilule par rubrique visible (icône,
     * libellé, compteur), Messages et Assistant séparés, logo officiel CAMTEL en pied. Elle se replie à 72 px
     * (icônes seules, icône d'application seule) sur le suivi en direct, pour laisser la place à la carte.
     */
    private VBox sidebar() {
        Button brand = new Button(null, new StackPane(brandFull, brandMono));
        brand.getStyleClass().add("brand-button");
        brand.setAccessibleText("NexFleet — accueil");
        brand.setOnAction(e -> show(home()));
        brandMono.setVisible(false);
        VBox items = new VBox(6);
        boolean sep = false;
        for (Rubrique r : rubriques()) {
            if (r == Rubrique.REGLAGES) continue;
            if ((r == Rubrique.MESSAGES || r == Rubrique.ASSISTANT) && !sep && !items.getChildren().isEmpty()) {
                Region line = new Region();
                line.getStyleClass().add("side-sep");
                items.getChildren().add(line);
                sep = true;
            }
            items.getChildren().add(navPill(r));
        }
        VBox foot = new VBox(10);
        if (rubriques().contains(Rubrique.REGLAGES)) foot.getChildren().add(navPill(Rubrique.REGLAGES));
        Label unit = Ui.label("Business Unit\nTransport", "side-unit");
        HBox camtel = new HBox(12, Brand.camtelLogo(40, true), unit);
        camtel.setAlignment(Pos.CENTER_LEFT);
        camtel.getStyleClass().add("side-camtel");
        foot.getChildren().add(camtel);
        side.getChildren().setAll(brand, items, Ui.spacer(), foot);
        side.getStyleClass().add("sidebar");
        side.setPrefWidth(232);
        side.setMinWidth(232);
        side.setMaxWidth(232);
        return side;
    }

    /** Repli de la colonne à 72 px (suivi en direct) : icônes seules, libellés en infobulle. */
    private void setCollapsed(boolean collapsed) {
        boolean was = side.getStyleClass().contains("collapsed");
        if (was == collapsed) return;
        side.getStyleClass().remove("collapsed");
        if (collapsed) side.getStyleClass().add("collapsed");
        double w = collapsed ? 72 : 232;
        side.setPrefWidth(w);
        side.setMinWidth(w);
        side.setMaxWidth(w);
        brandFull.setVisible(!collapsed);
        brandMono.setVisible(collapsed);
        for (ToggleButton b : nav.values()) {
            if (b.getProperties().containsKey("full")) {
                b.setGraphic((Node) b.getProperties().get(collapsed ? "compact" : "full"));
            } else {
                b.setContentDisplay(collapsed ? javafx.scene.control.ContentDisplay.GRAPHIC_ONLY : javafx.scene.control.ContentDisplay.LEFT);
            }
        }
        side.lookupAll(".side-unit").forEach(n -> { n.setVisible(!collapsed); n.setManaged(!collapsed); });
    }

    /** Outils en haut à droite : recherche (Ctrl K), mention DÉMO, thème, notifications, compte. */
    private HBox tools() {
        Button search = new Button("Rechercher", Icons.icon(Icons.SEARCH, 16));
        search.getStyleClass().add("search-capsule");
        Label kbd = Ui.label("Ctrl K", "palette-kbd");
        search.setGraphicTextGap(10);
        search.setOnAction(e -> palette.open());
        search.setTooltip(new Tooltip("Recherche universelle (Ctrl+K)"));
        search.setAccessibleText("Recherche universelle, raccourci Contrôle K");
        StackPane searchHost = new StackPane(search, kbd);
        StackPane.setAlignment(kbd, Pos.CENTER_RIGHT);
        StackPane.setMargin(kbd, new Insets(0, 10, 0, 0));
        kbd.setMouseTransparent(true);
        searchHost.setMaxHeight(Region.USE_PREF_SIZE);
        // capsule étroite (en-tête chargé) : loupe et raccourci « Ctrl K », sans le mot « Rechercher »
        search.widthProperty().addListener((o, a, w) -> {
            boolean narrow = w.doubleValue() < 150;
            search.setContentDisplay(narrow ? javafx.scene.control.ContentDisplay.GRAPHIC_ONLY : javafx.scene.control.ContentDisplay.LEFT);
            search.getStyleClass().remove("search-narrow");
            if (narrow) search.getStyleClass().add("search-narrow");
            search.setAlignment(Pos.CENTER_LEFT);
            kbd.setVisible(w.doubleValue() >= 96);
        });
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_RIGHT);
        if (session.can(VEHICLE_READ) || session.can(MISSION_DRIVE) || session.can(MAINTENANCE_WRITE)) bar.getChildren().add(searchHost);
        if (gateway.isDemo()) {
            Label demo = Ui.label("DÉMO · fictif", "badge-demo");
            demo.setTooltip(new Tooltip("Données fictives — environnement de démonstration, séparé de la production (NF-04)."));
            demo.setMinWidth(Region.USE_PREF_SIZE);
            bar.getChildren().add(demo);
        }
        themeButton.getStyleClass().addAll("icon-button", "tool-round");
        themeButton.setOnAction(e -> {
            theme.toggle();
            updateThemeButton();
        });
        updateThemeButton();
        bar.getChildren().add(themeButton);
        if (session.can(VEHICLE_READ)) {
            Button bell = new Button(null, Icons.icon(Icons.BELL, 18));
            bell.getStyleClass().addAll("icon-button", "tool-round");
            bell.setAccessibleText("Notifications");
            bell.setTooltip(new Tooltip("Centre de notifications"));
            bell.setOnAction(e -> openNotificationCenter());
            bellBadge.setVisible(false);
            bellBadge.setMouseTransparent(true);
            StackPane bellBox = new StackPane(bell, bellBadge);
            StackPane.setAlignment(bellBadge, Pos.TOP_RIGHT);
            bellBadge.setTranslateX(4);
            bellBadge.setTranslateY(-2);
            bar.getChildren().add(bellBox);
        }
        StackPane avatar = new StackPane(Ui.label(initials(session.displayName())));
        avatar.getStyleClass().add("avatar");
        Button user = new Button(null, avatar);
        user.getStyleClass().add("account-button");
        user.setTooltip(new Tooltip(session.displayName() + " — compte et réglages"));
        user.setAccessibleText("Compte de " + session.displayName() + ". Ouvrir les réglages.");
        user.setOnAction(e -> show(Section.SETTINGS));
        bar.getChildren().add(user);
        for (Node n : bar.getChildren()) Motion.pressable(n);
        return bar;
    }

    private void updateThemeButton() {
        boolean d = theme.isDark();
        themeButton.setGraphic(Icons.icon(d ? Icons.SUN : Icons.MOON, 18));
        String txt = d ? "Passer au thème clair" : "Passer au thème sombre";
        themeButton.setAccessibleText(txt);
        themeButton.setTooltip(new Tooltip(txt + " (le mode Auto se règle dans Réglages)"));
    }

    private ToggleButton navPill(Rubrique r) {
        ToggleButton b = new ToggleButton();
        b.getStyleClass().add("nav-item");
        b.setToggleGroup(group);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setGraphicTextGap(14);
        b.setAccessibleText("Ouvrir " + r.label);
        b.setTooltip(new Tooltip(r.label));
        b.setOnAction(e -> {
            if (!b.isSelected()) b.setSelected(true);
            showRubrique(r);
        });
        // icône, libellé et compteur (échéances, messages non lus, éléments à traiter) alignés à l'identique
        Label badge = r == Rubrique.PLANNING ? dueBadge : r == Rubrique.MESSAGES ? messagesBadge : r == Rubrique.AUJOURDHUI ? todoBadge : null;
        Label text = Ui.label(r.label, "nav-label");
        text.setMinWidth(Region.USE_PREF_SIZE);
        StackPane ic = new StackPane(Icons.icon(r.icon, 20));
        ic.setMinSize(22, 22);
        // le libellé prend la place libre (pas d'espaceur : un écart de moins, le compteur reste dans la pilule)
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox g = new HBox(12, ic, text);
        if (badge != null) {
            badge.setMinWidth(Region.USE_PREF_SIZE);
            badge.setVisible(false);
            badge.setManaged(false);
            g.getChildren().add(badge);
        }
        g.setAlignment(Pos.CENTER_LEFT);
        g.setMinWidth(0);
        g.setPrefWidth(232 - 32 - 32);
        b.setText(null);
        b.setGraphic(g);
        b.getProperties().put("full", g);
        StackPane compact = new StackPane(Icons.icon(r.icon, 20));
        b.getProperties().put("compact", compact);
        nav.put(r, b);
        return b;
    }

    private final Label todoBadge = Ui.label("", "nav-count");

    /** Compteur « à traiter » de l'accueil, posé par le tableau de bord. */
    void setTodoCount(int n) {
        todoBadge.setText(String.valueOf(n));
        todoBadge.setVisible(n > 0);
        todoBadge.setManaged(n > 0);
    }

    /** Ouvre le premier écran visible de la rubrique. */
    public void showRubrique(Rubrique r) {
        List<Section> l = sectionsOf(r);
        if (!l.isEmpty()) show(l.get(0));
    }

    /**
     * En-tête éditorial posé dans la rangée d'outils (à gauche de la recherche) : l'accueil y place son titre pour
     * rendre au contenu la hauteur d'une ligne. Remplacé à chaque changement d'écran.
     */
    void setHead(Node head) {
        subnav.getChildren().setAll(head);
        subnav.setVisible(true);
        subnav.setManaged(true);
    }

    /** Onglets-pilules de la rubrique courante ; masqués s'il n'y a qu'un écran. */
    private void renderSubnav() {
        if (currentSection == null) return;
        Rubrique r = rubriqueOf(currentSection);
        List<Section> l = sectionsOf(r);
        subnav.getChildren().clear();
        boolean show = l.size() > 1;
        subnav.setVisible(show);
        subnav.setManaged(show);
        if (!show) return;
        for (Section s : l) {
            Button b = new Button(s.label);
            b.getStyleClass().add("subnav-pill");
            b.setMinWidth(Region.USE_PREF_SIZE);
            if (s == currentSection) b.getStyleClass().add("selected");
            if (s == Section.DUE && dueBadge.isVisible()) b.setText(s.label + "  " + dueBadge.getText());
            b.setAccessibleText("Ouvrir " + s.label);
            b.setOnAction(e -> show(s));
            Motion.pressable(b);
            subnav.getChildren().add(b);
        }
    }

    // ------------------------------------------------------------------ navigation

    public void show(Section requested) {
        closeSidePanelNow();
        Section s = visible(requested) ? requested : home();
        select(s);
        Node view = switch (s) {
            case MY_MISSIONS -> new DriverHomeView(this);
            case WORKSHOP, MAINTENANCE -> new WorkOrdersView(this, s);
            case FUEL -> new FuelView(this);
            case COSTS -> new CostsView(this);
            case REPORTS -> new ReportsView(this);
            case USERS -> new UsersView(this);
            case MISSIONS -> new MissionsView(this);
            case TRACKING -> new FleetTrackingView(this);
            case MESSAGES -> new MessagesView(this, null);
            case ASSISTANT -> new AssistantView(this);
            case AUDIT -> new AuditView(this);
            case OVERVIEW -> new DashboardView(gateway, session, this);
            case VEHICLES -> new VehiclesView(gateway, session, null, this);
            case DUE -> new DueDatesView(gateway, this);
            case OIL -> new OilView(this);
            case DRIVERS -> new DriversView(gateway, this);
            case CATALOGUE -> new CatalogueView(this);
            case SETTINGS -> new SettingsView(gateway, session, this);
            case BOOKINGS -> new ReservationsView(this);
            case INCIDENTS -> new IncidentsView(this);
            case FINES -> new FinesView(this);
            case STOCK -> new StockView(this);
            case PREVENTIVE -> new PreventiveView(this);
            case ANALYTICS -> new AnalyticsView(this);
            case ANOMALIES -> new AnomaliesView(this);
            case INSPECTIONS -> new InspectionsView(this);
            case TRACKERS -> new TrackersView(this);
        };
        setContent(view);
    }

    /** Met à jour la pilule active, les onglets de la rubrique et le sens de la transition. */
    private void select(Section s) {
        ToggleButton b = nav.get(rubriqueOf(s));
        if (b != null) b.setSelected(true);
        setCollapsed(s == Section.TRACKING);
        currentSection = s;
        trackOrder(s);
        renderSubnav();
    }

    /** Ouvre la messagerie sur une conversation donnée (depuis une mission). */
    public void openConversation(String conversationId) {
        if (!visible(Section.MESSAGES)) return;
        closeSidePanelNow();
        select(Section.MESSAGES);
        setContent(new MessagesView(this, conversationId));
    }

    public void openVehicles(String query) {
        if (!visible(Section.VEHICLES)) return;
        closeSidePanelNow();
        select(Section.VEHICLES);
        setContent(new VehiclesView(gateway, session, query, this));
    }

    /** Fiche d'un véhicule, ouverte par-dessus la liste filtrée sur son immatriculation. */
    public void openVehicle(cm.camtel.nextfleet.desktop.data.Models.Vehicle v) {
        if (!visible(Section.VEHICLES)) return;
        closeSidePanelNow();
        select(Section.VEHICLES);
        setContent(new Vehicle360View(this, v));
    }

    public void openDriver(String query) {
        if (!visible(Section.DRIVERS)) return;
        closeSidePanelNow();
        select(Section.DRIVERS);
        DriversView dv = new DriversView(gateway, this);
        dv.query(query);
        setContent(dv);
    }

    public void openMission(java.util.UUID id) {
        if (!visible(Section.MISSIONS)) return;
        closeSidePanelNow();
        select(Section.MISSIONS);
        MissionsView mv = new MissionsView(this);
        setContent(mv);
        mv.focus(id);
    }

    public Node currentView() {
        return current;
    }

    public Section currentSection() {
        return currentSection;
    }

    /** Recherche universelle, éventuellement pré-remplie. */
    public void openSearch(String query) {
        if (query == null || query.isEmpty()) palette.open();
        else palette.open(query);
    }

    public void closeSearch() {
        palette.close();
    }

    /** Actualise l'écran courant (Ctrl+R) : données gardées affichées, remplacées dès que le serveur répond. */
    public void refresh() {
        if (palette.isOpen()) return;
        if (currentSection != null) show(currentSection);
    }

    /**
     * Transition entre écrans : l'ancien s'efface pendant que le nouveau monte (ou descend si l'on revient vers une
     * rubrique précédente). L'ancien ne capte plus les clics dès le changement.
     */
    private void setContent(Node view) {
        if (view instanceof javafx.scene.control.ScrollPane sp) Motion.smoothScroll(sp);
        Node old = current;
        current = view;
        if (old == null || Motion.isReduced()) {
            content.getChildren().setAll(view);
            Motion.enter(view, javafx.util.Duration.ZERO, 8);
            return;
        }
        content.getChildren().removeIf(n -> n != old);
        old.setMouseTransparent(true);
        content.getChildren().add(view);
        int dir = lastSectionIndex <= sectionIndex ? 1 : -1;
        Motion.pageOut(old, dir, () -> content.getChildren().remove(old));
        Motion.pageIn(view, dir);
    }

    private void trackOrder(Section s) {
        int i = 0, found = 0;
        for (List<Section> g : RUBRIQUES.values()) for (Section x : g) { if (x == s) found = i; i++; }
        lastSectionIndex = sectionIndex;
        sectionIndex = found;
    }

    /** Titre éditorial du jour (« Lundi matin, 07:42 ») — heure de Douala. */
    static String editorialNow() {
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(ZoneId.of("Africa/Douala"));
        String day = now.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRANCE);
        int h = now.getHour();
        String part = h < 5 ? "nuit" : h < 12 ? "matin" : h < 14 ? "midi" : h < 18 ? "après-midi" : "soir";
        return Character.toUpperCase(day.charAt(0)) + day.substring(1) + " " + part + ", "
                + now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }

    static String greeting() {
        int h = LocalTime.now(ZoneId.of("Africa/Douala")).getHour();
        return h < 5 || h >= 18 ? "BONSOIR" : "BONJOUR";
    }

    static String initials(String name) {
        String[] parts = name.replaceAll("\\(.*\\)", "").trim().split("\\s+");
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (!p.isEmpty() && b.length() < 2) b.append(Character.toUpperCase(p.charAt(0)));
        return b.length() == 0 ? "?" : b.toString();
    }
}
