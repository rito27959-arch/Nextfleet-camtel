package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.DueItem;
import cm.camtel.nextfleet.desktop.data.Models.DueLevel;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Prod;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Fiche véhicule 360° pleine page : identité, santé expliquée, chiffres clés, échéances et HISTORIQUE UNIFIÉ
 * (interventions, vidanges, pleins) — tout ce qu'un gestionnaire cherche sur un véhicule, sans changer d'écran.
 */
final class Vehicle360View extends ScrollPane {

    /** Événement de l'historique, quelle que soit sa source. */
    record Event(Instant at, String icon, String tone, String title, String detail, String amount, Runnable open) {
        Event(Instant at, String icon, String tone, String title, String detail, String amount) {
            this(at, icon, tone, title, detail, amount, null);
        }
    }

    private final AppShell shell;
    private final Vehicle v;
    private final VBox col;

    Vehicle360View(AppShell shell, Vehicle v) {
        this.shell = shell;
        this.v = v;
        col = Views.page(this);
        col.setMaxWidth(1360);
        load();
    }

    private boolean can(Permission p) {
        return shell.session().can(p);
    }

    private void load() {
        var gw = shell.gateway();
        Ui.load("v360:" + v.id(), Ui.all(
                () -> safe(() -> gw.vehicleDueDates(v.id())),
                () -> can(Permission.VEHICLE_WRITE) || can(Permission.MAINTENANCE_WRITE) ? safe(() -> gw.workOrders(false)) : List.of(),
                () -> can(Permission.VEHICLE_WRITE) || can(Permission.MAINTENANCE_WRITE) ? safe(gw::oilChanges) : List.of(),
                () -> can(Permission.FUEL_ORDER_CREATE) || can(Permission.FUEL_ORDER_APPROVE) || can(Permission.FUEL_FILL_CREATE) ? safe(gw::fuelFills) : List.of()),
                this::render, e -> col.getChildren().setAll(back(), Ui.errorBanner(e, this::load)),
                () -> col.getChildren().setAll(back(), Ui.skeleton(-1, 170), Ui.skeleton(-1, 320)));
    }

    private static <T> List<T> safe(Supplier<List<T>> s) {
        try {
            return s.get();
        } catch (GatewayException e) {
            return List.of();
        }
    }

    private Node back() {
        Button b = new Button("Véhicules", Icons.stroke("M15 6 L9 12 L15 18", 14, "-nf-color-action-accent"));
        b.getStyleClass().add("back-link");
        b.setOnAction(e -> shell.show(AppShell.Section.VEHICLES));
        return b;
    }

    @SuppressWarnings("unchecked")
    private void render(Object[] r) {
        List<DueItem> dues = (List<DueItem>) r[0];
        List<Prod.WorkOrder> works = ((List<Prod.WorkOrder>) r[1]).stream().filter(w -> v.id().equals(w.vehicleId())).toList();
        List<Prod.OilChange> oils = ((List<Prod.OilChange>) r[2]).stream().filter(o -> v.id().equals(o.vehicleId())).toList();
        List<Prod.FuelFill> fills = ((List<Prod.FuelFill>) r[3]).stream().filter(f -> v.id().equals(f.vehicleId())).toList();
        long open = works.stream().filter(w -> w.status() == Prod.WorkStatus.DEMANDE).count();
        Health.Score score = Health.of(v, withSubject(dues), open);

        Node hero = hero(score, dues, works, fills, oils);
        Node health = healthCard(score);
        Node due = dueCard(dues);
        VBox side = new VBox(16, health, consumptionCard(), tiresCard(), due);
        side.setPrefWidth(360);
        side.setMinWidth(340);
        Node history = historyCard(works, oils, fills);
        HBox body = new HBox(16, history, side);
        HBox.setHgrow(history, Priority.ALWAYS);
        col.getChildren().setAll(back(), hero, body);
        Motion.stagger(col.getChildren());
    }

    /** Les échéances du véhicule portent sa plaque comme sujet, pour le calcul de santé. */
    private List<DueItem> withSubject(List<DueItem> dues) {
        return dues.stream().map(d -> new DueItem(d.kind(), v.registration(), d.subjectDetail(), true, d.dueOn(), d.daysLeft(), d.level())).toList();
    }

    // ------------------------------------------------------------------ en-tête

    private Node hero(Health.Score score, List<DueItem> dues, List<Prod.WorkOrder> works, List<Prod.FuelFill> fills, List<Prod.OilChange> oils) {
        Label over = Ui.label((v.category() == null ? "Véhicule" : v.category()).toUpperCase(java.util.Locale.FRANCE)
                + (v.modelYear() == null ? "" : "  ·  " + v.modelYear()), "overline");
        Label plate = Ui.label(v.registration(), "v360-plate");
        Label model = Ui.label(v.label(), "v360-model");
        HBox pills = new HBox(8, Ui.statusPill(v.status()));
        VBox id = new VBox(4, over, plate, model, pills);
        VBox.setMargin(pills, new javafx.geometry.Insets(6, 0, 0, 0));

        StackPane ring = Health.ring(score, 62, 12, 40);
        VBox ringBox = new VBox(8, ring, Ui.label("Santé · " + score.label(), "v360-ring-label"));
        ringBox.setAlignment(Pos.CENTER);

        LocalDate next = dues.stream().filter(d -> d.level() != DueLevel.A_JOUR || d.daysLeft() <= 60)
                .map(DueItem::dueOn).min(Comparator.naturalOrder()).orElse(v.nextMaintenance());
        BigDecimal spend = works.stream().filter(w -> w.status() == Prod.WorkStatus.CLOTUREE && w.costXaf() != null)
                .map(Prod.WorkOrder::costXaf).reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(fills.stream().map(Prod.FuelFill::amountXaf).reduce(BigDecimal.ZERO, BigDecimal::add))
                .add(oils.stream().map(Prod.OilChange::costXaf).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add));
        long openWorks = works.stream().filter(w -> w.status() != Prod.WorkStatus.CLOTUREE).count();
        HBox stats = new HBox(16,
                Console.kpi("Kilométrage", v.odometerKm() == null ? "—" : Views.num(v.odometerKm()),
                        v.odometerKm() == null ? null : "km", null, null, null),
                Console.kpi("Prochaine échéance", next == null ? "—" : Views.day(next), null, null,
                        next == null ? null : relative(next), null),
                Console.kpi("Dépenses cumulées", spend.signum() == 0 ? "—" : Ui.compactXaf(spend), spend.signum() == 0 ? null : "FCFA",
                        null, "Interventions clôturées, vidanges et carburant", null),
                Console.kpi("Interventions en cours", String.valueOf(openWorks), null, null,
                        openWorks == 0 ? "Aucune demande ouverte" : "Demandées ou planifiées", null));
        stats.getStyleClass().add("v360-stats");

        HBox actions = new HBox(10);
        Button detail = new Button("Documents et affectation", Icons.stroke(Icons.DOC, 15, "-nf-color-text-primary"));
        detail.getStyleClass().add("btn-secondary");
        detail.setOnAction(e -> openSheet());
        actions.getChildren().add(detail);
        if (can(Permission.VEHICLE_WRITE)) {
            boolean archived = v.status() == cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.ARCHIVED;
            if (archived && can(Permission.VEHICLE_ARCHIVE)) {
                Button restore = new Button("Restaurer", Icons.stroke(Icons.RESTORE, 15, "-nf-color-action-accent"));
                restore.getStyleClass().add("btn-tinted");
                restore.setOnAction(e -> Corrections.restore(shell, v, shell::openVehicle));
                actions.getChildren().add(restore);
            } else if (!archived) {
                Button edit = new Button("Modifier", Icons.stroke(Icons.PENCIL, 15, "-nf-color-text-primary"));
                edit.getStyleClass().add("btn-secondary");
                edit.setOnAction(e -> Corrections.vehicle(shell, v, after -> shell.openVehicle(after)));
                edit.setTooltip(new javafx.scene.control.Tooltip("Immatriculation, modèle, direction, site, statut… ou archiver"));
                actions.getChildren().add(edit);
            }
        }
        if (can(Permission.REPORT_EXPORT)) {
            Button[] self = new Button[1];
            self[0] = Exports.menuButton("Exporter", format -> {
                LocalDate t = LocalDate.now();
                Exports.report(shell, self[0], self[0], "vidanges", t.minusYears(5), t, null, v.id(), v.registration(), format);
            });
            self[0].setTooltip(new javafx.scene.control.Tooltip("Vidanges de ce véhicule (5 ans) en PDF ou CSV"));
            actions.getChildren().add(self[0]);
        }
        if (shell.visible(AppShell.Section.MAINTENANCE) || shell.visible(AppShell.Section.WORKSHOP)) {
            Button work = Views.filled("Demander une intervention", Icons.WRENCH, () ->
                    shell.show(shell.visible(AppShell.Section.MAINTENANCE) ? AppShell.Section.MAINTENANCE : AppShell.Section.WORKSHOP));
            actions.getChildren().add(work);
        }
        actions.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.layout.FlowPane actionFlow = new javafx.scene.layout.FlowPane(10, 10);
        actionFlow.getChildren().setAll(actions.getChildren());
        String who = v.driverName() == null ? "Non affecté" : v.driverName();
        String where = v.placement() == null ? "Affectation non renseignée" : v.placement();
        Label facts = Ui.label("Conducteur · " + who + "     Direction · site · " + where, "v360-facts");
        facts.setWrapText(true);
        id.getChildren().add(facts);
        HBox.setHgrow(id, Priority.ALWAYS);
        HBox top = new HBox(24, id, ringBox);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().addAll("nf-tile", "nf-tile-indigo", "v360-hero");
        VBox card = new VBox(16, top, actionFlow, stats);
        VBox.setMargin(actionFlow, new javafx.geometry.Insets(0, 0, 0, 4));
        return card;
    }

    private static String relative(LocalDate d) {
        long n = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), d);
        if (n == 0) return "Aujourd'hui";
        return n > 0 ? "Dans " + n + " j" : "Dépassée de " + (-n) + " j";
    }

    /** Correction de la direction et du site d'affectation (vehicle:write), avec motif tracé dans l'historique. */
    private void placementSheet() {
        javafx.scene.control.ComboBox<String> dir = new javafx.scene.control.ComboBox<>();
        dir.setEditable(true);
        dir.setMaxWidth(Double.MAX_VALUE);
        dir.getEditor().setText(v.direction() == null ? "" : v.direction());
        dir.setPromptText("Ex. DRCT");
        Ui.async(() -> shell.gateway().directions(), l -> {
            String keep = dir.getEditor().getText();
            dir.getItems().setAll(l);
            dir.getEditor().setText(keep);
        }, err -> { });
        javafx.scene.control.TextField site = FormSheet.text("Ex. CTT Yaoundé");
        site.setText(v.siteLabel() == null ? "" : v.siteLabel());
        javafx.scene.control.TextField reason = FormSheet.text("Ex. Réaffectation à la direction du Littoral");
        FormSheet f = new FormSheet("Direction et site", "Enregistrer", shell::closeSheet)
                .intro("Direction où le véhicule est en service et site d'affectation. Le motif est conservé dans l'historique du véhicule.")
                .row("Direction", dir, "Site d'affectation", site).field("Motif *", reason);
        f.onSubmit(() -> {
            String d = dir.getEditor().getText() == null ? "" : dir.getEditor().getText().strip().toUpperCase(java.util.Locale.ROOT);
            String r = FormSheet.req(reason, "Motif");
            if (r.length() < 5) throw new IllegalArgumentException("Motif : 5 caractères au moins.");
            if (d.isEmpty() && site.getText().isBlank()) throw new IllegalArgumentException("Indiquez une direction ou un site.");
            return shell.gateway().editVehicle(v, new Prod.VehicleEdit(d, site.getText(), null, r));
        }, (Vehicle after) -> {
            shell.closeSheet();
            shell.toasts().success("Affectation mise à jour", after.registration() + " · " + after.placement());
            shell.openVehicle(after);
        });
        shell.openSheet(f, 460);
    }

    void placementForTest() {
        Corrections.vehicle(shell, v, after -> shell.openVehicle(after));
    }

    private void openSheet() {
        VehicleSheet sheet = new VehicleSheet(v, shell.gateway(), shell, shell::closeSheet, null);
        shell.openSheet(sheet, 440);
    }

    // ------------------------------------------------------------------ santé et échéances

    /** Pneumatiques montés (GET /api/v1/vehicles/{id}/tires) ; opérations par l'atelier (POST /api/v1/tire-events). */
    private Node tiresCard() {
        Label t = Ui.label("Pneumatiques", "title3");
        VBox body = new VBox(6, Ui.skeleton(-1, 40));
        HBox head = new HBox(8, t, Ui.spacer());
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(12, head, body);
        card.getStyleClass().addAll("card", "v360-side-card");
        Runnable[] reload = new Runnable[1];
        reload[0] = () -> Ui.async(() -> shell.gateway().tires(v.id()), list -> {
            body.getChildren().clear();
            if (list.isEmpty()) body.getChildren().add(Ui.label("Aucun pneu enregistré pour ce véhicule.", "footnote", "muted"));
            for (Prod.Tire tr : list) {
                Label pos = Ui.label(tirePosition(tr.position()), "row-title");
                pos.setMinWidth(Region.USE_PREF_SIZE);   // « Arrière gauche » entier
                Label what = Ui.label(String.join(" · ", java.util.stream.Stream.of(tr.size(), tr.brand()).filter(x -> x != null && !x.isBlank()).toList()),
                        "footnote", "muted");
                what.setWrapText(true);
                what.setMinWidth(0);
                HBox.setHgrow(what, Priority.ALWAYS);
                String tone = "A_SURVEILLER".equals(tr.condition()) ? "warning" : "USE".equals(tr.condition()) ? "danger" : "ok";
                HBox r = new HBox(8, pos, what, Jetons.puce(tireCondition(tr.condition()), tone));
                r.setAlignment(Pos.CENTER_LEFT);
                if (can(Permission.MAINTENANCE_WRITE)) {
                    r.getStyleClass().add("clickable-row");
                    r.setOnMouseClicked(e -> tireSheet(tr, reload[0]));
                }
                body.getChildren().add(r);
            }
        }, err -> {
            Label l = Ui.label(err.getMessage(), "footnote", "muted");
            l.setWrapText(true);
            body.getChildren().setAll(l);
        });
        if (can(Permission.MAINTENANCE_WRITE)) {
            Button mount = new Button("Monter un pneu", Icons.icon(Icons.PLUS, 14));
            mount.getStyleClass().addAll("btn-secondary", "btn-small");
            mount.setOnAction(e -> tireSheet(null, reload[0]));
            head.getChildren().add(mount);
        }
        reload[0].run();
        return card;
    }

    static String tirePosition(String p) {
        return switch (p == null ? "" : p) {
            case "AVG" -> "Avant gauche";
            case "AVD" -> "Avant droit";
            case "ARG" -> "Arrière gauche";
            case "ARD" -> "Arrière droit";
            case "SECOURS" -> "Secours";
            default -> p == null || p.isBlank() ? "—" : p;
        };
    }

    static String tireCondition(String c) {
        return switch (c == null ? "" : c) {
            case "BON" -> "Bon état";
            case "A_SURVEILLER" -> "À surveiller";
            case "USE" -> "Usé";
            default -> c == null || c.isBlank() ? "Non renseigné" : c;
        };
    }

    /** Montage (pneu neuf) ou opération sur un pneu monté : permutation, contrôle, démontage, remplacement. */
    private void tireSheet(Prod.Tire tire, Runnable after) {
        List<String> kinds = tire == null ? List.of("MONTAGE") : List.of("CONTROLE", "PERMUTATION", "DEMONTAGE", "REMPLACEMENT");
        javafx.scene.control.ComboBox<String> kind = FormSheet.combo(kinds);
        kind.setValue(kinds.get(0));
        kind.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(String k) {
                return k == null ? "" : switch (k) {
                    case "MONTAGE" -> "Montage d'un pneu";
                    case "CONTROLE" -> "Contrôle (état)";
                    case "PERMUTATION" -> "Permutation (nouvelle position)";
                    case "DEMONTAGE" -> "Démontage";
                    case "REMPLACEMENT" -> "Remplacement (pneu retiré)";
                    default -> k;
                };
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });
        javafx.scene.control.ComboBox<String> position = FormSheet.combo(List.of("AVG", "AVD", "ARG", "ARD", "SECOURS"));
        position.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(String p) {
                return p == null ? "" : tirePosition(p);
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });
        if (tire != null) position.setValue(tire.position());
        javafx.scene.control.ComboBox<String> condition = FormSheet.combo(List.of("BON", "A_SURVEILLER", "USE"));
        condition.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(String c) {
                return c == null ? "" : tireCondition(c);
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });
        condition.setValue(tire == null ? "BON" : tire.condition());
        javafx.scene.control.TextField size = FormSheet.text("Ex. 265/65 R17");
        javafx.scene.control.TextField brand = FormSheet.text("Marque (facultatif)");
        javafx.scene.control.TextField serial = FormSheet.text("N° de série (facultatif)");
        javafx.scene.control.TextField km = FormSheet.text(v.odometerKm() == null ? "Kilométrage" : "Dernier relevé : " + Views.km(v.odometerKm()));
        javafx.scene.control.TextField note = FormSheet.text("Remarque (facultatif)");
        var date = FormSheet.date(Views.today());
        FormSheet f = new FormSheet(tire == null ? "Monter un pneu" : "Pneu · " + tirePosition(tire.position()), "Enregistrer", shell::closeSheet)
                .intro(v.registration() + " — chaque opération est datée et tracée dans le journal d'audit.")
                .field("Opération *", kind).row("Position", position, "État", condition);
        if (tire == null) f.row("Dimension *", size, "Marque", brand).field("N° de série", serial);
        f.row("Date", date, "Kilométrage", km).field("Remarque", note);
        f.onSubmit(() -> shell.gateway().addTireEvent(new Prod.TireEvent(tire == null ? null : tire.tireId(), FormSheet.opt(serial), FormSheet.opt(brand),
                tire == null ? FormSheet.opt(size) : null, v.id(), kind.getValue(), position.getValue(), condition.getValue(),
                FormSheet.day(date, "Date", false), FormSheet.dec(km, "Kilométrage", false), FormSheet.opt(note))), l -> {
            shell.closeSheet();
            shell.toasts().success("Pneumatiques mis à jour", v.registration() + " · " + l.size() + " pneu" + (l.size() > 1 ? "s" : "") + " monté" + (l.size() > 1 ? "s" : ""));
            after.run();
        });
        shell.openSheet(f, 480);
    }

    /** Consommation plein-à-plein de la dernière période calculable (GET /api/v1/vehicles/{id}/consumption). */
    private Node consumptionCard() {
        Label t = Ui.label("Consommation", "title3");
        VBox body = new VBox(6, Ui.skeleton(-1, 40));
        VBox card = new VBox(12, t, body);
        card.getStyleClass().addAll("card", "v360-side-card");
        Ui.async(() -> shell.gateway().vehicleConsumption(v.id()), r -> {
            if (r.isCalculated() && r.litersPer100Km() != null) {
                HBox fig = new HBox(6, Ui.label(Ui.decimal(r.litersPer100Km(), 1), "kpi-figure"), Ui.label("L / 100 km", "kpi-unit-small"));
                fig.setAlignment(javafx.geometry.Pos.BASELINE_LEFT);
                Label how = Ui.label("Plein-à-plein : " + Views.liters(r.litersCounted()) + " sur " + Views.km(r.distanceKm()), "footnote", "muted");
                how.setWrapText(true);
                body.getChildren().setAll(fig, how);
            } else {
                Label why = Ui.label(r.explanation() == null || r.explanation().isBlank()
                        ? "Données insuffisantes : deux pleins complets avec relevé du compteur sont nécessaires." : r.explanation(), "footnote", "muted");
                why.setWrapText(true);
                body.getChildren().setAll(Jetons.puce("Données insuffisantes", "neutral"), why);
            }
        }, err -> {
            Label l = Ui.label(err.getMessage(), "footnote", "muted");
            l.setWrapText(true);
            body.getChildren().setAll(l);
        });
        return card;
    }

    private Node healthCard(Health.Score score) {
        Label t = Ui.label("Santé", "title3");
        VBox list = new VBox(10);
        if (score.reasons().isEmpty()) {
            list.getChildren().add(line(Icons.CHECK, "-nf-color-status-success-content", "Aucun point d'attention", "Documents à jour, aucun entretien en attente."));
        }
        for (String why : score.reasons()) {
            boolean bad = why.contains("expiré") || why.contains("Hors service");
            list.getChildren().add(line(bad ? Icons.CLOSE : Icons.CALENDAR, bad ? "-nf-color-status-danger-content" : "-nf-color-status-warning-content", why, null));
        }
        VBox card = new VBox(14, t, list);
        card.getStyleClass().add("card");
        card.setStyle("-fx-padding: 20 22;");
        return card;
    }

    private static Node line(String icon, String color, String title, String detail) {
        VBox text = new VBox(1, Ui.label(title, "body", "w-600"));
        if (detail != null) text.getChildren().add(Ui.label(detail, "footnote", "muted"));
        ((Label) text.getChildren().get(0)).setWrapText(true);
        HBox h = new HBox(12, Icons.stroke(icon, 16, color), text);
        h.setAlignment(Pos.TOP_LEFT);
        return h;
    }

    private Node dueCard(List<DueItem> dues) {
        Label t = Ui.label("Échéances", "title3");
        VBox list = new VBox(10);
        List<DueItem> sorted = dues.stream().sorted(Comparator.comparing(DueItem::dueOn)).toList();
        for (DueItem d : sorted) {
            VBox what = new VBox(1, Ui.label(d.kind().label, "body", "w-600"), Ui.label(Views.day(d.dueOn()), "footnote", "muted"));
            HBox row = new HBox(10, what, Ui.spacer(), Ui.dueChip(d));
            row.setAlignment(Pos.CENTER_LEFT);
            list.getChildren().add(row);
        }
        if (sorted.isEmpty()) list.getChildren().add(Ui.label("Aucun document enregistré : ajoutez-les depuis « Documents et affectation ».", "footnote", "muted"));
        VBox card = new VBox(14, t, list);
        card.getStyleClass().add("card");
        card.setStyle("-fx-padding: 20 22;");
        return card;
    }

    // ------------------------------------------------------------------ historique unifié

    private Node historyCard(List<Prod.WorkOrder> works, List<Prod.OilChange> oils, List<Prod.FuelFill> fills) {
        List<Event> events = new ArrayList<>();
        for (Prod.WorkOrder w : works) {
            Instant at = w.immobilisedFrom() != null ? w.immobilisedFrom() : w.createdAt();
            events.add(new Event(at, Icons.WRENCH, w.status() == Prod.WorkStatus.CLOTUREE ? "-nf-color-status-success-content" : "-nf-color-status-warning-content",
                    w.categoryLabel() + " · " + w.title(), w.status().label + (w.garageLabel() == null ? "" : " · " + w.garageLabel()),
                    w.costXaf() == null ? null : Views.xaf(w.costXaf())));
        }
        for (Prod.OilChange o : oils) {
            events.add(new Event(o.doneOn().atTime(12, 0).atZone(Views.DOUALA).toInstant(), Icons.GAUGE, "-nf-color-status-info-content",
                    "Vidange" + (o.oilLabel() == null ? "" : " · " + o.oilLabel()),
                    Views.km(o.odometerKm()) + (o.nextDueKm() == null ? "" : " · prochaine à " + Views.km(o.nextDueKm())),
                    o.costXaf() == null ? null : Views.xaf(o.costXaf()),
                    can(Permission.MAINTENANCE_WRITE) ? () -> Corrections.oil(shell, o, () -> shell.openVehicle(v)) : null));
        }
        for (Prod.FuelFill f : fills) {
            events.add(new Event(f.filledAt(), Icons.FUEL, "-nf-color-text-primary", "Plein · " + Views.liters(f.liters()),
                    f.supplierName() + (f.odometerKm() == null ? "" : " · " + Views.km(f.odometerKm())), Views.xaf(f.amountXaf())));
        }
        events.sort(Comparator.comparing(Event::at, Comparator.nullsLast(Comparator.reverseOrder())));
        Label t = Ui.label("Historique", "title3");
        Label count = Ui.label(events.isEmpty() ? "" : events.size() + " événement" + (events.size() > 1 ? "s" : ""), "footnote", "muted");
        HBox head = new HBox(10, t, Ui.spacer(), count);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox list = new VBox(0);
        int i = 0;
        for (Event e : events) {
            if (i == 25) break;
            list.getChildren().add(eventRow(e, i == 0, i == Math.min(events.size(), 25) - 1));
            i++;
        }
        if (events.isEmpty()) {
            list.getChildren().add(Ui.statePanel(Icons.LIST, "Aucun événement",
                    "Les interventions, vidanges et pleins de ce véhicule s'afficheront ici, du plus récent au plus ancien."));
        }
        VBox card = new VBox(14, head, list);
        card.getStyleClass().add("card");
        card.setStyle("-fx-padding: 20 22;");
        return card;
    }

    private static Node eventRow(Event e, boolean first, boolean last) {
        StackPane dot = new StackPane(Icons.stroke(e.icon(), 15, e.tone()));
        dot.getStyleClass().add("timeline-dot");
        dot.setStyle("-fx-background-color: -nf-color-action-accent-container;");
        Region lineTop = new Region();
        lineTop.getStyleClass().add("timeline-line");
        lineTop.setMinHeight(10);
        lineTop.setVisible(!first);
        Region lineBottom = new Region();
        lineBottom.getStyleClass().add("timeline-line");
        VBox.setVgrow(lineBottom, Priority.ALWAYS);
        lineBottom.setVisible(!last);
        VBox rail = new VBox(lineTop, dot, lineBottom);
        rail.setAlignment(Pos.TOP_CENTER);
        rail.setMinWidth(30);
        Label title = Ui.label(e.title(), "row-title");
        title.setMinWidth(0);
        Label detail = Ui.label((e.at() == null ? "" : Views.day(e.at().atZone(Views.DOUALA).toLocalDate()) + " · ") + e.detail(), "footnote", "muted");
        detail.setMinWidth(0);
        VBox text = new VBox(2, title, detail);
        text.setMinWidth(0);
        text.setStyle("-fx-padding: 12 0 14 0;");
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(14, rail, text);
        if (e.amount() != null) {
            Label amount = Ui.label(e.amount(), "body", "w-600");
            amount.setMinWidth(Region.USE_PREF_SIZE);
            amount.setStyle("-fx-padding: 12 0 0 0;");
            row.getChildren().add(amount);
        }
        if (e.open() != null) {
            row.getStyleClass().add("clickable-row");
            row.setOnMouseClicked(ev -> e.open().run());
            javafx.scene.control.Tooltip.install(row, new javafx.scene.control.Tooltip("Modifier ou supprimer"));
        }
        return row;
    }
}
