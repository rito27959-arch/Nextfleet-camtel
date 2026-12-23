package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Analyses de pilotage (Geotab, Fleetio « Analytics », Samsara « Safety ») : utilisation du parc, coût complet de
 * possession et coût au kilomètre, aide au renouvellement, conduite. Les indicateurs viennent du serveur ; un véhicule
 * sans donnée suffisante est signalé comme tel au lieu d'afficher une valeur inventée.
 */
final class AnalyticsView extends ScrollPane {

    private final AppShell shell;
    private final VBox col;
    private int tab;

    AnalyticsView(AppShell shell) {
        this.shell = shell;
        col = Console.page(this);
        if (!shell.session().can(Permission.COST_READ)) tab = 3;
        render();
    }

    private Node header() {
        return Console.header("Analyses", "Utilisation, coût complet, renouvellement et conduite — calculés sur les données réelles du parc.");
    }

    private void render() {
        boolean cost = shell.session().can(Permission.COST_READ);
        boolean gps = shell.session().can(Permission.GPS_READ);
        List<String> labels = new ArrayList<>();
        List<Integer> map = new ArrayList<>();
        if (shell.session().can(Permission.VEHICLE_READ)) { labels.add("Utilisation"); map.add(0); }
        if (cost) { labels.add("Coût complet"); map.add(1); labels.add("Renouvellement"); map.add(2); }
        if (gps) { labels.add("Conduite"); map.add(3); }
        if (shell.session().can(Permission.VEHICLE_READ)) { labels.add("Consommation"); map.add(4); }
        if (!map.contains(tab)) tab = map.isEmpty() ? 0 : map.get(0);
        HBox tabs = Console.tabs(labels, null, map.indexOf(tab), i -> {
            tab = map.get(i);
            render();
        });
        VBox body = new VBox(16, Ui.skeleton(-1, 92), Ui.skeleton(-1, 360));
        col.getChildren().setAll(header(), tabs, body);
        switch (tab) {
            case 1 -> Ui.load("an-cost", () -> shell.gateway().parc().costs(12), l -> fill(body, costs(l)), e -> fail(body, e), () -> { });
            case 2 -> Ui.load("an-repl", () -> shell.gateway().parc().replacement(), l -> fill(body, replacement(l)), e -> fail(body, e), () -> { });
            case 3 -> Ui.load("an-drive", () -> shell.gateway().parc().driving(30, 100), l -> fill(body, driving(l)), e -> fail(body, e), () -> { });
            case 4 -> Ui.load("an-conso", () -> shell.gateway().dashboard(), d -> fill(body, consumption(d)), e -> fail(body, e), () -> { });
            default -> Ui.load("an-util", () -> shell.gateway().parc().utilization(30), l -> {
                fill(body, utilization(l));
                fragile(body);
            }, e -> fail(body, e), () -> { });
        }
    }

    private void fill(VBox body, List<Node> nodes) {
        body.getChildren().setAll(nodes);
        Motion.stagger(body.getChildren());
    }

    private void fail(VBox body, GatewayException e) {
        body.getChildren().setAll(Ui.errorBanner(e, this::render));
    }

    // ------------------------------------------------------------------ utilisation

    private List<Node> utilization(List<Parc.Utilization> l) {
        int avg = l.isEmpty() ? 0 : (int) Math.round(l.stream().mapToInt(Parc.Utilization::utilizationPct).average().orElse(0));
        long low = l.stream().filter(u -> "SOUS_UTILISE".equals(u.level())).count();
        long high = l.stream().filter(u -> "INTENSIF".equals(u.level())).count();
        BigDecimal km = l.stream().filter(u -> u.kmInPeriod() != null).map(Parc.Utilization::kmInPeriod).reduce(BigDecimal.ZERO, BigDecimal::add);
        HBox strip = Console.strip(
                Console.kpi("Taux d'utilisation moyen", avg + " %", null, null, "Jours d'usage sur 30 jours", Console.gauge(avg, avg < 40 ? "warn" : "info", 160)),
                Console.kpi("Sous-utilisés", String.valueOf(low), "véhicule" + (low > 1 ? "s" : ""), low > 0 ? Console.delta("à réaffecter ?", false) : null,
                        "Moins de 25 % des jours", null),
                Console.kpi("Usage intensif", String.valueOf(high), "véhicule" + (high > 1 ? "s" : ""), null, "80 % des jours ou plus", null),
                Console.kpi("Distance parcourue", Console.compact(km), "km", null, "Relevés du compteur sur 30 jours", null));

        // classement visuel : une barre par véhicule (le plus faible en haut)
        VBox bars = new VBox(6);
        for (Parc.Utilization u : l) {
            Label name = Ui.label(u.registration(), "grid-strong");
            name.setMinWidth(110);
            String tone = "IMMOBILISE".equals(u.level()) ? "bad" : "SOUS_UTILISE".equals(u.level()) ? "warn" : "INTENSIF".equals(u.level()) ? "info" : "ok";
            Node g = Console.gauge(u.utilizationPct(), tone, 360);
            Label v = Ui.label(u.utilizationPct() + " %  ·  " + u.daysUsed() + " j", "footnote", "muted");
            HBox r = new HBox(12, name, g, v);
            r.setAlignment(Pos.CENTER_LEFT);
            bars.getChildren().add(r);
        }
        bars.setPadding(new Insets(4, 16, 16, 16));
        VBox chart = Console.panel("Classement par taux d'utilisation", "30 derniers jours · missions démarrées et réservations remises", bars,
                Viz.legend(List.of(new Viz.Segment("Immobilisé", 0, "viz-bad"), new Viz.Segment("Sous-utilisé", 0, "viz-warn"),
                        new Viz.Segment("Normal", 0, "viz-ok"), new Viz.Segment("Intensif", 0, "viz-info"))));

        double[] w = {170, -1, 110, 110, 120, 140, 130};
        VBox g = new VBox(Console.gridHead(new String[]{"Véhicule", "Direction", "Jours utilisés", "Missions", "Réservations", "Sans usage depuis", "Niveau"}, w));
        for (Parc.Utilization u : l) {
            g.getChildren().add(Console.gridRow(new Node[]{Console.twoLines(u.registration(), u.label()),
                    Ui.label(u.direction() == null ? "—" : u.direction(), "grid-cell"),
                    Ui.label(u.daysUsed() + " / " + u.days(), "grid-cell"), Ui.label(String.valueOf(u.missions()), "grid-cell"),
                    Ui.label(String.valueOf(u.bookings()), "grid-cell"),
                    Ui.label(u.idleDays() == null ? "Jamais utilisé" : u.idleDays() == 0 ? "Aujourd'hui" : u.idleDays() + " j", "grid-cell"),
                    Views.pill(level(u.level()), switch (u.level()) {
                        case "IMMOBILISE" -> "danger";
                        case "SOUS_UTILISE" -> "warning";
                        case "INTENSIF" -> "info";
                        default -> "ok";
                    })}, w, null));
        }
        g.getStyleClass().add("panel");
        return List.of(strip, chart, g);
    }

    // ------------------------------------------------------------------ santé de la flotte (ancien tableau de bord)

    /** « Santé de la flotte » : note moyenne et les plus fragiles avec leur premier motif (la santé n'est jamais une boîte noire). */
    private void fragile(VBox body) {
        var gw = shell.gateway();
        Ui.async(() -> new Object[]{gw.vehicles(null, null, 0, 500).items(), gw.dueDates(30),
                        shell.session().can(Permission.VEHICLE_WRITE) || shell.session().can(Permission.MAINTENANCE_WRITE) ? gw.workOrders(true) : List.of()},
                r -> {
                    @SuppressWarnings("unchecked") List<cm.camtel.nextfleet.desktop.data.Models.Vehicle> vehicles = (List<cm.camtel.nextfleet.desktop.data.Models.Vehicle>) r[0];
                    @SuppressWarnings("unchecked") List<cm.camtel.nextfleet.desktop.data.Models.DueItem> dues = (List<cm.camtel.nextfleet.desktop.data.Models.DueItem>) r[1];
                    @SuppressWarnings("unchecked") List<cm.camtel.nextfleet.desktop.data.Prod.WorkOrder> works = (List<cm.camtel.nextfleet.desktop.data.Prod.WorkOrder>) r[2];
                    java.util.Map<java.util.UUID, Long> open = new java.util.HashMap<>();
                    for (var w : works) if (w.status() == cm.camtel.nextfleet.desktop.data.Prod.WorkStatus.DEMANDE) open.merge(w.vehicleId(), 1L, Long::sum);
                    List<Health.Score> scores = vehicles.stream().map(v -> Health.of(v, dues, open.getOrDefault(v.id(), 0L))).toList();
                    if (scores.isEmpty()) return;
                    Node card = healthCard(vehicles, scores);
                    body.getChildren().add(Math.min(2, body.getChildren().size()), card);
                    Motion.enter(card);
                }, e -> { });
    }

    private Node healthCard(List<cm.camtel.nextfleet.desktop.data.Models.Vehicle> vehicles, List<Health.Score> scores) {
        Health.Score fleet = new Health.Score(Health.fleet(scores), List.of());
        long critical = scores.stream().filter(x -> x.value() < 50).count();
        long watch = scores.stream().filter(x -> x.value() >= 50 && x.value() < 80).count();
        long good = scores.size() - critical - watch;
        VBox legend = new VBox(8, Jetons.puce(good + " en bon état", "ok"), Jetons.puce(watch + " à surveiller", "warning"),
                Jetons.puce(critical + " critique" + (critical > 1 ? "s" : ""), "danger"));
        HBox mid = new HBox(22, Health.ring(fleet, 48, 10, 28), legend);
        mid.setAlignment(Pos.CENTER_LEFT);
        mid.setMinWidth(Region.USE_PREF_SIZE);
        VBox fragile = new VBox(2);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) if (scores.get(i).value() < 100) order.add(i);
        order.sort(java.util.Comparator.comparingInt(i -> scores.get(i).value()));
        for (int i : order.subList(0, Math.min(4, order.size()))) {
            var v = vehicles.get(i);
            Health.Score vs = scores.get(i);
            Node[] ring = new Node[1];
            Motion.quietly(() -> ring[0] = Health.ring(vs, 17, 3.5, 13));
            Label why = Ui.label(vs.reasons().isEmpty() ? vs.label() : vs.reasons().get(0), "footnote", "muted");
            why.setWrapText(true);
            VBox tx = new VBox(1, Ui.label(v.registration() + " · " + v.label(), "row-title"), why);
            tx.setMinWidth(0);
            HBox.setHgrow(tx, Priority.ALWAYS);
            HBox row = new HBox(12, ring[0], tx);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().addAll("list-row", "clickable-row");
            row.setOnMouseClicked(e -> shell.openVehicle(v));
            fragile.getChildren().add(row);
        }
        VBox right = new VBox(6, Ui.label("LES PLUS FRAGILES", "section-header"), fragile);
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox content = new HBox(40, mid, right);
        content.setPadding(new Insets(4, 16, 16, 16));
        return Console.panel("Santé de la flotte", "Moyenne sur " + vehicles.size() + " véhicules : documents, entretiens et statut", content);
    }

    // ------------------------------------------------------------------ consommation (ancien tableau de bord)

    private List<Node> consumption(cm.camtel.nextfleet.desktop.data.Models.DashboardData d) {
        List<cm.camtel.nextfleet.desktop.data.Models.MonthlyConsumption> s = d.consumptionSeries();
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.FRANCE);
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (var m : s) {
            labels.add(m.month().format(f).replace(".", ""));
            values.add(m.litersPer100Km() == null ? 0 : m.litersPer100Km().doubleValue());   // mois non fiable : colonne vide, pas un zéro réel
        }
        BigDecimal trend = d.consumptionTrendPercent();
        HBox strip = Console.strip(
                Console.kpi("Consommation moyenne", d.avgConsumption() == null ? "—" : Ui.decimal(d.avgConsumption(), 1), "L / 100 km",
                        trend == null ? null : Console.delta((trend.signum() > 0 ? "+" : "") + Ui.decimal(trend, 0) + " % sur un mois", trend.signum() <= 0),
                        d.period() == null ? null : "Période : " + d.period().format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRANCE)), null),
                Console.kpi("Mois à relevé fiable", String.valueOf(s.stream().filter(m -> "Fiable".equals(m.reliability())).count()), "sur " + s.size(),
                        null, "Méthode plein-à-plein", null));
        Node chart = Viz.columns(labels, values, values.size() - 1, "L/100", 220);
        VBox wrap = new VBox(chart);
        wrap.setPadding(new Insets(4, 16, 16, 16));
        Label note = Ui.label(quality(s), "footnote", "muted");
        note.setWrapText(true);
        note.setPadding(new Insets(0, 16, 16, 16));
        VBox panel = Console.panel("Consommation moyenne mensuelle", "Litres aux 100 km, flotte entière", new VBox(wrap, note));
        return List.of(strip, panel);
    }

    private static String quality(List<cm.camtel.nextfleet.desktop.data.Models.MonthlyConsumption> s) {
        return s.stream().filter(m -> !"Fiable".equals(m.reliability()))
                .map(m -> m.month().format(java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.FRANCE)) + " : " + m.reliability().toLowerCase(java.util.Locale.FRANCE))
                .reduce((a, b) -> a + " · " + b)
                .map(x -> "Qualité des données — " + x + ". Un mois sans relevé fiable n'est pas compté.")
                .orElse("Méthode plein-à-plein ; périodes à relevé fiable uniquement.");
    }

    // ------------------------------------------------------------------ coût complet

    private List<Node> costs(List<Parc.VehicleCost> l) {
        BigDecimal total = l.stream().map(Parc.VehicleCost::totalXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fuel = sum(l, Parc.VehicleCost::fuelXaf), maint = sum(l, Parc.VehicleCost::maintenanceXaf), inc = sum(l, Parc.VehicleCost::incidentsXaf),
                fines = sum(l, Parc.VehicleCost::finesXaf), parts = sum(l, Parc.VehicleCost::partsXaf);
        BigDecimal median = l.stream().map(Parc.VehicleCost::fleetMedianCostPerKm).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        Parc.VehicleCost worst = l.stream().filter(c -> c.costPerKmIndex() != null).max(java.util.Comparator.comparing(Parc.VehicleCost::costPerKmIndex)).orElse(null);
        List<Viz.Segment> share = List.of(new Viz.Segment("Carburant", fuel.doubleValue(), Viz.PALETTE[0]),
                new Viz.Segment("Atelier et vidanges", maint.doubleValue(), Viz.PALETTE[1]),
                new Viz.Segment("Sinistres", inc.doubleValue(), Viz.PALETTE[4]),
                new Viz.Segment("Amendes", fines.doubleValue(), Viz.PALETTE[2]),
                new Viz.Segment("Pièces hors atelier", parts.doubleValue(), Viz.PALETTE[3]));
        HBox strip = Console.strip(
                Console.kpi("Coût complet sur 12 mois", Console.compact(total), "FCFA", null, l.size() + " véhicules", null),
                Console.kpi("Coût au km médian", median == null ? "—" : Console.num(median), "FCFA / km", null, "Véhicules avec 100 km ou plus", null),
                Console.kpi("Écart le plus fort", worst == null ? "—" : worst.costPerKmIndex() + " %", null,
                        worst != null && worst.costPerKmIndex() > 130 ? Console.delta(worst.registration(), false) : null, "Du coût au km médian", null),
                Console.kpi("Part du carburant", total.signum() == 0 ? "—" : Math.round(100 * fuel.doubleValue() / total.doubleValue()) + " %", null, null,
                        "Du coût complet", null));

        HBox donutRow = new HBox(28, Viz.donut(share, 80, Console.compact(total), "FCFA · 12 mois"), legendList(share, total));
        donutRow.setAlignment(Pos.CENTER_LEFT);
        donutRow.setPadding(new Insets(4, 16, 16, 16));
        VBox mix = Console.panel("Répartition des dépenses", "Carburant, atelier, sinistres (reste à charge), amendes payées, pièces", donutRow);

        double max = l.stream().mapToDouble(c -> c.totalXaf().doubleValue()).max().orElse(1);
        double[] w = {170, -1, 140, 110, 190};
        VBox g = new VBox(Console.gridHead(new String[]{"Véhicule", "Composition du coût", "Total", "Distance", "Coût au km · écart"}, w));
        for (Parc.VehicleCost c : l) {
            List<Viz.Segment> s = List.of(new Viz.Segment("Carburant", c.fuelXaf().doubleValue(), Viz.PALETTE[0]),
                    new Viz.Segment("Atelier", c.maintenanceXaf().doubleValue(), Viz.PALETTE[1]),
                    new Viz.Segment("Sinistres", c.incidentsXaf().doubleValue(), Viz.PALETTE[4]),
                    new Viz.Segment("Amendes", c.finesXaf().doubleValue(), Viz.PALETTE[2]),
                    new Viz.Segment("Pièces", c.partsXaf().doubleValue(), Viz.PALETTE[3]));
            Node cpk = c.costPerKm() == null ? Ui.label("données insuffisantes", "footnote", "muted")
                    : new HBox(6, Ui.label(Console.num(c.costPerKm()) + " FCFA/km", "grid-strong"), c.costPerKmIndex() == null ? new Label()
                    : c.costPerKmIndex() > 130 ? Console.delta(c.costPerKmIndex() + " %", false) : Console.neutral(c.costPerKmIndex() + " %"));
            g.getChildren().add(Console.gridRow(new Node[]{Console.twoLines(c.registration(), c.label()), Viz.stackedBar(s, max, 380, 12),
                    Ui.label(Console.xaf(c.totalXaf()), "grid-strong"), Ui.label(Console.km(c.km()), "grid-cell"), cpk}, w, null));
        }
        g.getStyleClass().add("panel");
        return List.of(strip, mix, g);
    }

    private static Node legendList(List<Viz.Segment> s, BigDecimal total) {
        VBox v = new VBox(9);
        for (Viz.Segment g : s) {
            javafx.scene.layout.Region dot = new javafx.scene.layout.Region();
            dot.getStyleClass().add("legend-dot");
            dot.getStyleClass().add(g.style());
            Label name = Ui.label(g.label(), "grid-cell");
            name.setMinWidth(170);
            Label val = Ui.label(Console.compact(BigDecimal.valueOf(g.value())) + " FCFA", "grid-strong");
            val.setMinWidth(80);
            double share = total.signum() == 0 ? 0 : 100 * g.value() / total.doubleValue();
            Label pct = Ui.label(total.signum() == 0 ? "" : share > 0 && share < 1 ? "< 1 %" : Math.round(share) + " %", "footnote", "muted");
            HBox r = new HBox(10, dot, name, val, pct);
            r.setAlignment(Pos.CENTER_LEFT);
            v.getChildren().add(r);
        }
        return v;
    }

    // ------------------------------------------------------------------ renouvellement

    private List<Node> replacement(List<Parc.Replacement> l) {
        long replace = l.stream().filter(r -> "A_REMPLACER".equals(r.recommendation())).count();
        long watch = l.stream().filter(r -> "A_SURVEILLER".equals(r.recommendation())).count();
        double age = l.stream().filter(r -> r.ageYears() != null).mapToInt(Parc.Replacement::ageYears).average().orElse(0);
        HBox strip = Console.strip(
                Console.kpi("À remplacer", String.valueOf(replace), null, replace > 0 ? Console.delta("budget à prévoir", false) : null, "Score ≥ 60", null),
                Console.kpi("À surveiller", String.valueOf(watch), null, null, "Score de 35 à 59", null),
                Console.kpi("Âge moyen du parc", String.format(java.util.Locale.FRANCE, "%.1f", age), "ans", null, "Année modèle ou date d'acquisition", null),
                Console.kpi("Barème", "indicatif", null, null, "Seuils à valider par la direction du parc", null));
        FlowPane cards = new FlowPane(12, 12);
        for (Parc.Replacement r : l) {
            Label score = Console.score(100 - r.score());
            score.setTooltip(new javafx.scene.control.Tooltip("Indice de maintien : 100 − score de renouvellement (" + r.score() + ")"));
            VBox reasons = new VBox(3);
            for (String s : r.reasons()) reasons.getChildren().add(Ui.label("• " + s, "footnote", "muted"));
            if (r.reasons().isEmpty()) reasons.getChildren().add(Ui.label("Aucun critère de renouvellement atteint.", "footnote", "muted"));
            String tone = "A_REMPLACER".equals(r.recommendation()) ? "danger" : "A_SURVEILLER".equals(r.recommendation()) ? "warning" : "ok";
            HBox top = new HBox(10, Console.twoLines(r.registration(), r.label()), Ui.spacer(), Views.pill(reco(r.recommendation()), tone));
            top.setAlignment(Pos.CENTER_LEFT);
            HBox figures = new HBox(18,
                    fig(r.ageYears() == null ? "—" : r.ageYears() + " ans", "âge"),
                    fig(Console.km(r.currentKm()), "compteur"),
                    fig(r.costPerKm12m() == null ? "—" : Console.num(r.costPerKm12m()) + " FCFA", "coût / km"),
                    fig(r.immobilisedDays12m() + " j", "immobilisé"));
            Node bar = Console.gauge(r.score(), "A_REMPLACER".equals(r.recommendation()) ? "bad" : "A_SURVEILLER".equals(r.recommendation()) ? "warn" : "ok", 300);
            Label scl = Ui.label("Score " + r.score() + " / 100", "footnote");
            scl.setMinWidth(Label.USE_PREF_SIZE);
            HBox sc = new HBox(10, scl, bar);
            sc.setAlignment(Pos.CENTER_LEFT);
            VBox card = new VBox(10, top, figures, sc, reasons);
            card.getStyleClass().add("panel");
            card.setPadding(new Insets(14, 16, 14, 16));
            card.setPrefWidth(410);
            cards.getChildren().add(card);
        }
        // trois cartes par ligne, largeur suivant la fenêtre
        cards.widthProperty().addListener((o, a, w) -> {
            double cw = Math.max(320, (w.doubleValue() - 24) / 3 - 0.5);
            cards.getChildren().forEach(n -> ((VBox) n).setPrefWidth(cw));
        });
        return List.of(strip, cards);
    }

    private static Node fig(String v, String l) {
        return new VBox(0, Ui.label(v, "grid-strong"), Ui.label(l, "kpi-foot"));
    }

    // ------------------------------------------------------------------ conduite

    private List<Node> driving(List<Parc.DriverBehaviour> l) {
        List<Parc.DriverBehaviour> scored = l.stream().filter(d -> d.score() != null).toList();
        int avg = scored.isEmpty() ? 0 : (int) Math.round(scored.stream().mapToInt(Parc.DriverBehaviour::score).average().orElse(0));
        int speeding = l.stream().mapToInt(Parc.DriverBehaviour::speedingEpisodes).sum();
        long risk = l.stream().filter(d -> "A_RISQUE".equals(d.level()) || "A_ACCOMPAGNER".equals(d.level())).count();
        HBox strip = Console.strip(
                Console.kpi("Score moyen", scored.isEmpty() ? "—" : String.valueOf(avg), "/ 100", null, "Conducteurs avec 10 km ou plus", Console.gauge(avg, avg >= 70 ? "ok" : "warn", 150)),
                Console.kpi("Excès de vitesse", String.valueOf(speeding), "épisodes", null, "Au-delà de 100 km/h, 30 derniers jours", null),
                Console.kpi("À accompagner", String.valueOf(risk), "conducteur" + (risk > 1 ? "s" : ""), null, "Score inférieur à 70", null),
                Console.kpi("Source", "GPS de mission", null, null, "Aucune donnée hors mission autorisée", null));
        double[] w = {-1, 90, 110, 120, 120, 130, 110, 150};
        VBox g = new VBox(Console.gridHead(new String[]{"Conducteur", "Score", "Missions", "Distance", "Vitesse max", "Excès de vitesse",
                "Freinages", "Niveau"}, w));
        for (Parc.DriverBehaviour d : l) {
            g.getChildren().add(Console.gridRow(new Node[]{Ui.label(d.driverName(), "grid-strong"), Console.score(d.score()),
                    Ui.label(String.valueOf(d.missions()), "grid-cell"), Ui.label(Console.km(d.km()), "grid-cell"),
                    Ui.label(d.maxSpeedKmh() == null ? "—" : Console.num(d.maxSpeedKmh()) + " km/h", "grid-cell"),
                    Ui.label(String.valueOf(d.speedingEpisodes()), d.speedingEpisodes() > 2 ? "due-danger" : "grid-cell"),
                    Ui.label(d.harshBrakes() + " / " + d.harshAccels(), "grid-cell"),
                    Views.pill(drive(d.level()), switch (d.level()) {
                        case "EXEMPLAIRE" -> "ok";
                        case "BON" -> "info";
                        case "A_ACCOMPAGNER" -> "warning";
                        case "A_RISQUE" -> "danger";
                        default -> "neutral";
                    })}, w, null));
        }
        g.getStyleClass().add("panel");
        Label note = Ui.label("Freinages : brusques / accélérations brusques. Le score ne sert qu'à l'accompagnement des conducteurs ; il ne remplace "
                + "pas l'avis du responsable et ne repose que sur les positions relevées pendant les missions autorisées.", "footnote", "muted");
        note.setWrapText(true);
        return List.of(strip, g, note);
    }

    // ------------------------------------------------------------------ libellés

    private static BigDecimal sum(List<Parc.VehicleCost> l, java.util.function.Function<Parc.VehicleCost, BigDecimal> f) {
        return l.stream().map(f).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String level(String s) {
        return switch (s) {
            case "IMMOBILISE" -> "Immobilisé";
            case "SOUS_UTILISE" -> "Sous-utilisé";
            case "INTENSIF" -> "Intensif";
            default -> "Normal";
        };
    }

    private static String reco(String s) {
        return switch (s) {
            case "A_REMPLACER" -> "À remplacer";
            case "A_SURVEILLER" -> "À surveiller";
            default -> "Conserver";
        };
    }

    private static String drive(String s) {
        return switch (s) {
            case "EXEMPLAIRE" -> "Exemplaire";
            case "BON" -> "Bon";
            case "A_ACCOMPAGNER" -> "À accompagner";
            case "A_RISQUE" -> "À risque";
            default -> "Données insuffisantes";
        };
    }

    @SuppressWarnings("unused")
    private static HBox grow(HBox h) {
        h.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        return h;
    }

    void tab(int i) {
        tab = i;
        render();
    }
}
