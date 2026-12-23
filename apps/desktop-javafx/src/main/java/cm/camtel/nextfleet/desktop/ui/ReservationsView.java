package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Réservations des véhicules de pool (fleetster, Fleetio « Motor Pool ») : planning hebdomadaire par véhicule, demandes à
 * valider par un autre que le demandeur, remise et retour des clés avec kilométrage et carburant. Les détails d'une
 * réservation d'autrui sont masqués par le serveur aux personnes non concernées.
 */
final class ReservationsView extends ScrollPane {

    private static final Locale FR = Locale.FRANCE;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d", FR);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm", FR);
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", FR);
    private static final double LEFT = 210;
    private static final double ROW = 52;

    private final AppShell shell;
    private final VBox col;
    private LocalDate monday;
    private int tab;
    private List<Parc.Booking> bookings = List.of();
    private List<Vehicle> vehicles = List.of();

    ReservationsView(AppShell shell) {
        this.shell = shell;
        LocalDate today = LocalDate.now(Views.DOUALA);
        this.monday = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        col = Console.page(this);
        load();
    }

    private void load() {
        Instant from = monday.minusDays(7).atStartOfDay(Views.DOUALA).toInstant();
        Instant to = monday.plusDays(21).atStartOfDay(Views.DOUALA).toInstant();
        Ui.load("bookings-" + monday, Ui.all(() -> shell.gateway().parc().bookings(from, to, false),
                        () -> shell.gateway().vehicles(null, null, 0, 500).items()),
                r -> {
                    @SuppressWarnings("unchecked") List<Parc.Booking> b = (List<Parc.Booking>) r[0];
                    @SuppressWarnings("unchecked") List<Vehicle> v = (List<Vehicle>) r[1];
                    bookings = b;
                    vehicles = v.stream().filter(x -> x.status() != cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.ARCHIVED).toList();
                    render();
                },
                err -> col.getChildren().setAll(header(), Ui.errorBanner(err, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 92), Ui.skeleton(-1, 420)));
    }

    private Node header() {
        List<Node> actions = new ArrayList<>();
        if (shell.session().can(Permission.BOOKING_REQUEST)) actions.add(Views.filled("Nouvelle réservation", Icons.PLUS, () -> openNew(null, null)));
        return Console.header("Réservations", "Véhicules de pool : demandes, validation par un tiers, remise et retour des clés.",
                actions.toArray(Node[]::new));
    }

    private void render() {
        Instant now = Instant.now();
        Instant weekStart = monday.atStartOfDay(Views.DOUALA).toInstant();
        Instant weekEnd = monday.plusDays(7).atStartOfDay(Views.DOUALA).toInstant();
        long pending = bookings.stream().filter(Parc.Booking::canDecide).count();
        long out = bookings.stream().filter(b -> "REMISE".equals(b.status())).count();
        List<Parc.Booking> week = bookings.stream().filter(b -> b.start().isBefore(weekEnd) && b.end().isAfter(weekStart)
                && !"REFUSEE".equals(b.status()) && !"ANNULEE".equals(b.status())).toList();
        double bookedHours = week.stream().mapToDouble(b -> hours(max(b.start(), weekStart), min(b.end(), weekEnd))).sum();
        int pool = Math.max(1, vehicles.size());
        int occupancy = (int) Math.round(100 * bookedHours / (pool * 5 * 10.0));   // 5 jours ouvrés × 10 h
        long mine = bookings.stream().filter(Parc.Booking::mine).count();

        HBox strip = Console.strip(
                Console.kpi("À valider", String.valueOf(pending), null, pending > 0 ? Jetons.puce("À valider", "warning") : null,
                        "Demandes d'autres agents", null),
                Console.kpi("Clés remises", String.valueOf(out), "véhicule" + (out > 1 ? "s" : ""), null, "Actuellement en circulation", null),
                Console.kpi("Cette semaine", String.valueOf(week.size()), "réservation" + (week.size() > 1 ? "s" : ""), null,
                        "Du " + monday.format(DateTimeFormatter.ofPattern("d MMM", FR)) + " au " + monday.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM", FR)), null),
                Console.kpi("Occupation du pool", Math.min(100, occupancy) + " %", null, null, "Heures réservées / heures ouvrées",
                        Console.gauge(Math.min(100, occupancy), occupancy > 85 ? "warn" : "info", 150)));

        HBox tabs = Console.tabs(List.of("Planning", "À valider", "Mes réservations", "Historique"),
                java.util.Arrays.asList(week.size(), (int) pending, (int) mine, null), tab, i -> {
                    tab = i;
                    render();
                });
        Node body = switch (tab) {
            case 1 -> listPanel(bookings.stream().filter(Parc.Booking::canDecide).toList(),
                    "Aucune demande en attente", "Les nouvelles demandes de réservation apparaîtront ici.");
            case 2 -> listPanel(bookings.stream().filter(Parc.Booking::mine).sorted((a, b) -> b.start().compareTo(a.start())).toList(),
                    "Aucune réservation à votre nom", "Réservez un véhicule disponible depuis le planning.");
            case 3 -> listPanel(bookings.stream().filter(b -> b.end().isBefore(now) || "RETOURNEE".equals(b.status())
                            || "REFUSEE".equals(b.status()) || "ANNULEE".equals(b.status()))
                    .sorted((a, b) -> b.start().compareTo(a.start())).toList(), "Pas encore d'historique", "");
            default -> gantt(now);
        };
        col.getChildren().setAll(header(), strip, tabs, body);
        Motion.stagger(col.getChildren());
    }

    // ------------------------------------------------------------------ planning (Gantt)

    private Node gantt(Instant now) {
        Button prev = new Button(null, Icons.stroke(Icons.CHEVRON_LEFT, 14, "-nf-color-text-primary"));
        Button next = new Button(null, Icons.stroke(Icons.CHEVRON_RIGHT, 14, "-nf-color-text-primary"));
        Button today = new Button("Aujourd'hui");
        for (Button b : new Button[]{prev, next, today}) b.getStyleClass().add("btn-secondary");
        prev.setAccessibleText("Semaine précédente");
        next.setAccessibleText("Semaine suivante");
        prev.setOnAction(e -> { monday = monday.minusWeeks(1); load(); });
        next.setOnAction(e -> { monday = monday.plusWeeks(1); load(); });
        today.setOnAction(e -> {
            LocalDate d = LocalDate.now(Views.DOUALA);
            monday = d.minusDays(d.getDayOfWeek().getValue() - 1L);
            load();
        });
        String range = monday.format(DateTimeFormatter.ofPattern("d MMMM", FR)) + " – " + monday.plusDays(6).format(DateTimeFormatter.ofPattern("d MMMM yyyy", FR));
        HBox nav = new HBox(6, prev, next, today);
        nav.setAlignment(Pos.CENTER_RIGHT);
        HBox legend = Viz.legend(List.of(new Viz.Segment("Demandée", 0, "bar-DEMANDEE"), new Viz.Segment("Validée", 0, "bar-APPROUVEE"),
                new Viz.Segment("Clés remises", 0, "bar-REMISE"), new Viz.Segment("Rendue", 0, "bar-RETOURNEE")));

        GanttGrid grid = new GanttGrid(now);
        // légende sur sa propre ligne : rose = clés dehors, contour = à venir, pointillé = à valider, sable = rendue
        for (Node n : nav.getChildren()) ((javafx.scene.layout.Region) n).setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        legend.setPadding(new Insets(0, 24, 12, 24));
        VBox body = new VBox(legend, grid);
        VBox panel = Console.panel(range, "Plage ouvrée 7 h – 19 h. Cliquez sur une réservation pour la traiter, sur une case libre pour réserver.",
                body, nav);
        return panel;
    }

    /** Grille hebdomadaire : une ligne par véhicule, une colonne par jour, barres positionnées à l'heure près. */
    private final class GanttGrid extends VBox {
        GanttGrid(Instant now) {
            getStyleClass().add("gantt");
            HBox head = new HBox();
            head.getStyleClass().add("gantt-head");
            Label vh = Ui.label("Véhicule", "gantt-day");
            vh.setMinWidth(LEFT);
            vh.setPadding(new Insets(8, 16, 8, 16));
            head.getChildren().add(vh);
            LocalDate today = LocalDate.now(Views.DOUALA);
            for (int d = 0; d < 7; d++) {
                LocalDate day = monday.plusDays(d);
                Label l = Ui.label(cap(day.format(DAY)), "gantt-day");
                if (day.equals(today)) l.getStyleClass().add("today");
                l.setMaxWidth(Double.MAX_VALUE);
                l.setPadding(new Insets(8, 8, 8, 8));
                HBox.setHgrow(l, Priority.ALWAYS);
                l.setMinWidth(60);
                head.getChildren().add(l);
            }
            getChildren().add(head);
            Map<UUID, List<Parc.Booking>> byVehicle = new LinkedHashMap<>();
            for (Vehicle v : vehicles) byVehicle.put(v.id(), new ArrayList<>());
            for (Parc.Booking b : bookings) byVehicle.computeIfAbsent(b.vehicleId(), k -> new ArrayList<>()).add(b);
            for (Vehicle v : vehicles) getChildren().add(row(v, byVehicle.getOrDefault(v.id(), List.of()), now));
        }

        private Node row(Vehicle v, List<Parc.Booking> list, Instant now) {
            HBox plate = new HBox(6, Ui.label(v.registration(), "gantt-vehicle"));
            plate.setAlignment(Pos.CENTER_LEFT);
            VBox who = new VBox(1, plate, Ui.label(v.label() + (v.category() == null ? "" : " · " + v.category()), "gantt-model"));
            who.setMinWidth(LEFT);
            who.setMaxWidth(LEFT);
            who.setPadding(new Insets(0, 16, 0, 16));
            who.setAlignment(Pos.CENTER_LEFT);
            boolean unavailable = v.status() == cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.MAINTENANCE
                    || v.status() == cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.OUT_OF_SERVICE;
            if (unavailable) plate.getChildren().add(Views.pill(v.status() == cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.MAINTENANCE
                    ? "Atelier" : "Hors service", "neutral"));

            Pane lane = new Pane();
            lane.setMinHeight(ROW);
            lane.setPrefHeight(ROW);
            HBox.setHgrow(lane, Priority.ALWAYS);
            lane.setMinWidth(420);
            Instant ws = monday.atStartOfDay(Views.DOUALA).toInstant();
            double weekSecs = Duration.ofDays(7).toSeconds();
            lane.widthProperty().addListener((o, a, w) -> layoutLane(lane, list, ws, weekSecs, now, unavailable));
            lane.setUserData(v.id());
            HBox r = new HBox(who, lane);
            r.getStyleClass().add("gantt-row");
            r.setMinHeight(ROW);
            return r;
        }

        private void layoutLane(Pane lane, List<Parc.Booking> list, Instant ws, double weekSecs, Instant now, boolean unavailable) {
            double w = lane.getWidth();
            lane.getChildren().clear();
            double dayW = w / 7;
            for (int d = 0; d < 7; d++) {
                Region cell = new Region();
                cell.setLayoutX(d * dayW);
                cell.resize(dayW, ROW);
                LocalDate day = monday.plusDays(d);
                if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) cell.getStyleClass().add("gantt-weekend");
                cell.setStyle("-fx-border-color: transparent transparent transparent -nf-color-separator; -fx-border-width: 0 0 0 1;");
                if (!unavailable && shell.session().can(Permission.BOOKING_REQUEST) && !day.isBefore(LocalDate.now(Views.DOUALA))) {
                    cell.setCursor(javafx.scene.Cursor.HAND);
                    cell.setOnMouseClicked(e -> openNew(lane.getUserData() instanceof UUID u ? u : null, day));
                }
                lane.getChildren().add(cell);
            }
            for (Parc.Booking b : list) {
                double x0 = Math.max(0, x(b.start(), dayW));
                double x1 = Math.min(w, x(b.end(), dayW));
                if (x1 <= 0 || x0 >= w || x1 - x0 < 1) continue;
                // libellé choisi pour tenir entier dans la barre (jamais tronqué) : nom et destination, nom, initiale et
                // nom, initiales ; le détail complet reste dans l'infobulle et la fiche
                String who = b.driverName() != null ? b.driverName() : b.requestedBy();
                double room = Math.max(18, x1 - x0 - 4) - 26;
                String label = b.detailsHidden() ? fit(room, "Réservé", "R.")
                        : fit(room, who + (b.destination() == null ? "" : " → " + b.destination()), who, shortName(who), initials(who));
                Label text = new Label(label);
                text.setMinWidth(0);
                HBox bar = new HBox(text);
                bar.setAlignment(Pos.CENTER_LEFT);
                bar.getStyleClass().addAll("gantt-bar", "bar-" + b.status());
                bar.setLayoutX(x0 + 2);
                bar.setLayoutY(9);
                bar.resize(Math.max(18, x1 - x0 - 4), ROW - 18);
                bar.setPrefSize(Math.max(18, x1 - x0 - 4), ROW - 18);
                bar.setMaxSize(Math.max(18, x1 - x0 - 4), ROW - 18);
                Tooltip.install(bar, new Tooltip(b.reference() + " · " + Parc.bookingStatus(b.status()) + "\n"
                        + cap(b.start().atZone(Views.DOUALA).format(FULL)) + " → " + b.end().atZone(Views.DOUALA).format(FULL)
                        + (b.purpose() == null ? "" : "\n" + b.purpose())));
                bar.setOnMouseClicked(e -> {
                    e.consume();
                    openDetail(b);
                });
                lane.getChildren().add(bar);
                // première mise en page seulement : les barres s'étirent depuis leur début, ligne après ligne
                if (!lane.getProperties().containsKey("animated")) {
                    Motion.stretchX(bar, javafx.util.Duration.millis(220 + 45L * rowIndex(lane) + 30L * list.indexOf(b)));
                }
            }
            if (now.isAfter(ws) && now.isBefore(ws.plus(7, ChronoUnit.DAYS))) {
                Region line = new Region();
                line.getStyleClass().add("gantt-now");
                double x = x(now, dayW);
                line.setLayoutX(x);
                line.resize(2, ROW);
                line.setMouseTransparent(true);
                lane.getChildren().add(line);
                if (!Motion.isReduced()) Motion.pulse(line, 0.35, javafx.util.Duration.millis(1800));
            }
            lane.getProperties().put("animated", true);
        }
    }

    private static final javafx.scene.text.Font BAR_FONT = javafx.scene.text.Font.font("NF Inter", javafx.scene.text.FontWeight.BOLD, 13);

    /** Premier libellé qui tient dans {@code room} pixels ; aucun si même le plus court déborde. */
    static String fit(double room, String... candidates) {
        for (String c : candidates) {
            if (c == null || c.isBlank()) continue;
            javafx.scene.text.Text t = new javafx.scene.text.Text(c);
            t.setFont(BAR_FONT);
            if (t.getLayoutBounds().getWidth() <= room) return c;
        }
        return "";
    }

    /** « Jean Nguema » → « J. Nguema ». */
    static String shortName(String n) {
        if (n == null) return "";
        String[] p = n.trim().split("\\s+");
        return p.length < 2 ? n : p[0].charAt(0) + ". " + p[p.length - 1];
    }

    /** « Jean Nguema » → « JN ». */
    static String initials(String n) {
        if (n == null || n.isBlank()) return "";
        StringBuilder b = new StringBuilder();
        for (String w : n.trim().split("\\s+")) if (!w.isEmpty() && Character.isLetter(w.charAt(0))) b.append(Character.toUpperCase(w.charAt(0)));
        return b.length() > 3 ? b.substring(0, 3) : b.toString();
    }

    private static int rowIndex(Pane lane) {
        javafx.scene.Parent row = lane.getParent();
        if (row == null || row.getParent() == null) return 0;
        return Math.max(0, ((javafx.scene.layout.Pane) row.getParent()).getChildren().indexOf(row) - 1);
    }

    /** Position horizontale : chaque jour montre la plage ouvrée 7 h – 19 h (les nuits sont repliées). */
    private double x(Instant t, double dayW) {
        ZonedDateTime z = t.atZone(Views.DOUALA);
        long day = ChronoUnit.DAYS.between(monday, z.toLocalDate());
        if (day < 0) return -1;
        if (day > 6) return 7 * dayW + 1;
        double h = z.getHour() + z.getMinute() / 60.0;
        double f = Math.max(0, Math.min(1, (h - DAY_START) / (DAY_END - DAY_START)));
        return day * dayW + f * dayW;
    }

    private static final double DAY_START = 7;
    private static final double DAY_END = 19;

    // ------------------------------------------------------------------ listes

    private Node listPanel(List<Parc.Booking> list, String emptyTitle, String emptyText) {
        if (list.isEmpty()) {
            Region p = Ui.statePanel(Icons.CALENDAR, emptyTitle, emptyText);
            p.getStyleClass().add("panel");
            p.setPadding(new Insets(40));
            return p;
        }
        double[] w = {150, -1, 230, 130, 220};
        VBox rows = new VBox(Console.gridHead(new String[]{"Référence", "Véhicule · objet", "Créneau", "Statut", ""}, w));
        for (Parc.Booking b : list) {
            HBox act = new HBox(6);
            act.setAlignment(Pos.CENTER_RIGHT);
            if (b.canDecide()) {
                Button ok = new Button("Valider");
                ok.getStyleClass().addAll("btn-filled", "btn-small");
                ok.setOnAction(e -> decide(b, true, null));
                Button no = new Button("Refuser");
                no.getStyleClass().addAll("btn-secondary", "btn-small");
                no.setOnAction(e -> refuse(b));
                act.getChildren().addAll(ok, no);
            } else {
                Button open = new Button("Ouvrir");
                open.getStyleClass().addAll("btn-secondary", "btn-small");
                open.setOnAction(e -> openDetail(b));
                act.getChildren().add(open);
            }
            String slot = cap(b.start().atZone(Views.DOUALA).format(FULL)) + "\n→ " + b.end().atZone(Views.DOUALA).format(FULL);
            Label s = Ui.label(slot, "footnote");
            s.setWrapText(true);
            rows.getChildren().add(Console.gridRow(new Node[]{
                    Console.twoLines(b.reference(), b.requestedBy()),
                    Console.twoLines(b.registration() + " · " + b.vehicleLabel(), b.purpose() == null ? "Détails réservés au demandeur et aux valideurs" : b.purpose()
                            + (b.destination() == null ? "" : " → " + b.destination())),
                    s, Views.pill(Parc.bookingStatus(b.status()), tone(b.status())), act}, w, () -> openDetail(b)));
        }
        VBox p = new VBox(rows);
        p.getStyleClass().add("panel");
        return p;
    }

    // ------------------------------------------------------------------ actions

    private void openNew(UUID vehicleId, LocalDate day) {
        if (!shell.session().can(Permission.BOOKING_REQUEST)) return;
        LocalDate d = day == null ? LocalDate.now(Views.DOUALA).plusDays(1) : day;
        DatePicker startDay = FormSheet.date(d);
        ComboBox<LocalTime> startH = hours(LocalTime.of(8, 0));
        DatePicker endDay = FormSheet.date(d);
        ComboBox<LocalTime> endH = hours(LocalTime.of(17, 0));
        ComboBox<Parc.Availability> vehicle = FormSheet.combo(List.of());
        vehicle.setPromptText("Choisissez d'abord le créneau");
        vehicle.setCellFactory(lv -> availabilityCell());
        vehicle.setButtonCell(availabilityCell());
        Label status = Ui.label("", "footnote", "muted");
        TextField purpose = FormSheet.text("Ex. réunion au site de Mbalmayo");
        TextField destination = FormSheet.text("Ville, site ou quartier");
        TextField passengers = FormSheet.text("0");
        Runnable refresh = () -> {
            Instant s = at(startDay.getValue(), startH.getValue());
            Instant e = at(endDay.getValue(), endH.getValue());
            if (s == null || e == null || !e.isAfter(s)) {
                status.setText("Le retour doit suivre le départ.");
                return;
            }
            status.setText("Recherche des véhicules libres…");
            Ui.async(() -> shell.gateway().parc().availability(s, e), list -> {
                vehicle.getItems().setAll(list);
                long free = list.stream().filter(Parc.Availability::free).count();
                status.setText(free + " véhicule" + (free > 1 ? "s" : "") + " libre" + (free > 1 ? "s" : "") + " sur " + list.size() + " pour ce créneau.");
                list.stream().filter(a -> a.free() && (vehicleId == null || a.vehicleId().equals(vehicleId))).findFirst().ifPresent(vehicle::setValue);
            }, err -> status.setText(err.getMessage()));
        };
        for (var c : List.of(startDay.valueProperty(), endDay.valueProperty())) c.addListener((o, a, b) -> refresh.run());
        startH.valueProperty().addListener((o, a, b) -> refresh.run());
        endH.valueProperty().addListener((o, a, b) -> refresh.run());

        FormSheet sheet = new FormSheet("Nouvelle réservation", "Demander", shell::closeSheet)
                .intro("La demande est validée par un gestionnaire autre que vous. Les clés sont remises avec un relevé du compteur.")
                .row("Départ — jour *", startDay, "heure", startH)
                .row("Retour — jour *", endDay, "heure", endH)
                .field("Véhicule *", vehicle)
                .node(status)
                .field("Objet du déplacement *", purpose)
                .row("Destination", destination, "Passagers", passengers);
        sheet.onSubmit(() -> {
            Parc.Availability a = FormSheet.pick(vehicle, "Véhicule");
            if (!a.free()) throw new IllegalArgumentException("Ce véhicule n'est pas libre : " + a.reason() + ".");
            return shell.gateway().parc().book(new Parc.BookingDraft(a.vehicleId(), at(startDay.getValue(), startH.getValue()),
                    at(endDay.getValue(), endH.getValue()), FormSheet.req(purpose, "Objet"), FormSheet.opt(destination),
                    FormSheet.integer(passengers, "Passagers"), null));
        }, b -> {
            shell.closeSheet();
            shell.toasts().success("Réservation demandée", b.reference() + " · " + b.registration() + " — en attente de validation.");
            load();
        });
        shell.openSheet(sheet, 500);
        refresh.run();
    }

    private void openDetail(Parc.Booking b) {
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{"Statut", Parc.bookingStatus(b.status())});
        facts.add(new String[]{"Véhicule", b.registration() + " · " + b.vehicleLabel()});
        facts.add(new String[]{"Départ", cap(b.start().atZone(Views.DOUALA).format(FULL))});
        facts.add(new String[]{"Retour prévu", cap(b.end().atZone(Views.DOUALA).format(FULL))});
        facts.add(new String[]{"Demandeur", b.requestedBy()});
        facts.add(new String[]{"Conducteur", b.driverName()});
        facts.add(new String[]{"Objet", b.purpose()});
        facts.add(new String[]{"Destination", b.destination()});
        facts.add(new String[]{"Passagers", b.passengers() == null ? null : String.valueOf(b.passengers())});
        facts.add(new String[]{"Décision", b.decidedBy() == null ? null : b.decidedBy() + (b.decisionNote() == null ? "" : " — " + b.decisionNote())});
        if (b.handedOverAt() != null) facts.add(new String[]{"Clés remises", cap(b.handedOverAt().atZone(Views.DOUALA).format(FULL))
                + " · " + Console.km(b.odometerOutKm()) + (b.fuelOutPct() == null ? "" : " · carburant " + b.fuelOutPct() + " %")});
        if (b.returnedAt() != null) facts.add(new String[]{"Retour", cap(b.returnedAt().atZone(Views.DOUALA).format(FULL))
                + " · " + Console.km(b.odometerInKm()) + (b.fuelInPct() == null ? "" : " · carburant " + b.fuelInPct() + " %")});
        if (b.distanceKm() != null) facts.add(new String[]{"Distance parcourue", Console.km(b.distanceKm())});
        if (b.returnNote() != null) facts.add(new String[]{"Remarques au retour", b.returnNote() + (b.damageReported() ? " (dommage signalé)" : "")});
        List<Button> actions = new ArrayList<>();
        boolean approver = shell.session().can(Permission.BOOKING_APPROVE);
        if (b.canDecide()) {
            actions.add(button("Valider", "btn-filled", () -> decide(b, true, null)));
            actions.add(button("Refuser…", "btn-destructive", () -> refuse(b)));
        }
        if (approver && "APPROUVEE".equals(b.status())) actions.add(button("Remettre les clés…", "btn-filled", () -> handover(b)));
        if (approver && "REMISE".equals(b.status())) actions.add(button("Enregistrer le retour…", "btn-filled", () -> giveBack(b)));
        if ((b.mine() || approver) && ("DEMANDEE".equals(b.status()) || "APPROUVEE".equals(b.status()))) {
            actions.add(button("Annuler la réservation…", "btn-destructive", () -> cancel(b)));
        }
        shell.openSheet(Views.detailSheet(shell, b.reference(), b.detailsHidden()
                ? "Créneau occupé. Les détails sont réservés au demandeur et aux valideurs." : null, facts, actions), 460);
    }

    private void decide(Parc.Booking b, boolean approve, String note) {
        Ui.async(() -> shell.gateway().parc().decide(b.id(), approve, note), r -> {
            shell.closeSheet();
            shell.toasts().success(approve ? "Réservation validée" : "Réservation refusée", r.reference() + " · " + r.registration());
            load();
        }, err -> shell.toasts().info("Action impossible", err.getMessage()));
    }

    private void refuse(Parc.Booking b) {
        TextField why = FormSheet.text("Ex. véhicule réservé à la direction ce jour-là");
        FormSheet s = new FormSheet("Refuser " + b.reference(), "Refuser", shell::closeSheet).destructive()
                .intro("Le demandeur verra ce motif. La décision est tracée dans le journal d'audit.")
                .field("Motif du refus *", why);
        s.onSubmit(() -> shell.gateway().parc().decide(b.id(), false, FormSheet.req(why, "Motif")), r -> {
            shell.closeSheet();
            shell.toasts().success("Réservation refusée", r.reference());
            load();
        });
        shell.openSheet(s, 460);
    }

    private void cancel(Parc.Booking b) {
        TextField why = FormSheet.text("Ex. réunion reportée");
        FormSheet s = new FormSheet("Annuler " + b.reference(), "Annuler la réservation", shell::closeSheet).destructive()
                .field("Motif *", why);
        s.onSubmit(() -> shell.gateway().parc().cancelBooking(b.id(), FormSheet.req(why, "Motif")), r -> {
            shell.closeSheet();
            shell.toasts().success("Réservation annulée", r.reference());
            load();
        });
        shell.openSheet(s, 460);
    }

    private void handover(Parc.Booking b) {
        Vehicle v = vehicles.stream().filter(x -> x.id().equals(b.vehicleId())).findFirst().orElse(null);
        TextField km = FormSheet.text(v != null && v.odometerKm() != null ? Console.num(v.odometerKm()) : "Kilométrage au compteur");
        if (v != null && v.odometerKm() != null) km.setText(v.odometerKm().stripTrailingZeros().toPlainString());
        TextField fuel = FormSheet.text("Ex. 75");
        if (v != null && v.fuelLevelPercent() != null) fuel.setText(String.valueOf(v.fuelLevelPercent()));
        FormSheet s = new FormSheet("Remise des clés · " + b.registration(), "Remettre", shell::closeSheet)
                .intro("Relevez le compteur et la jauge devant le conducteur. Le compteur ne peut pas reculer.")
                .row("Kilométrage au départ *", km, "Carburant (%)", fuel);
        s.onSubmit(() -> shell.gateway().parc().handover(b.id(), FormSheet.dec(km, "Kilométrage", true), FormSheet.integer(fuel, "Carburant")), r -> {
            shell.closeSheet();
            shell.toasts().success("Clés remises", r.registration() + " · " + Console.km(r.odometerOutKm()));
            load();
        });
        shell.openSheet(s, 460);
    }

    private void giveBack(Parc.Booking b) {
        TextField km = FormSheet.text("Au moins " + Console.km(b.odometerOutKm()));
        TextField fuel = FormSheet.text("Ex. 40");
        TextField note = FormSheet.text("État, propreté, remarques");
        var damage = FormSheet.check("Dommage constaté au retour", false);
        FormSheet s = new FormSheet("Retour · " + b.registration(), "Enregistrer", shell::closeSheet)
                .intro("Départ : " + Console.km(b.odometerOutKm()) + (b.fuelOutPct() == null ? "" : " · carburant " + b.fuelOutPct() + " %")
                        + ". Un dommage pourra être déclaré en sinistre avec photos.")
                .row("Kilométrage au retour *", km, "Carburant (%)", fuel)
                .field("Remarques", note)
                .node(damage);
        s.onSubmit(() -> shell.gateway().parc().giveBack(b.id(), FormSheet.dec(km, "Kilométrage", true), FormSheet.integer(fuel, "Carburant"),
                FormSheet.opt(note), damage.isSelected()), r -> {
            shell.closeSheet();
            shell.toasts().success("Véhicule rendu", r.registration() + " · " + Console.km(r.distanceKm()) + " parcourus");
            load();
            if (r.damageReported() && shell.visible(AppShell.Section.INCIDENTS)) shell.show(AppShell.Section.INCIDENTS);
        });
        shell.openSheet(s, 480);
    }

    // ------------------------------------------------------------------ utilitaires

    private static Button button(String text, String cls, Runnable r) {
        Button b = new Button(text);
        b.getStyleClass().add(cls);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> r.run());
        return b;
    }

    private static javafx.scene.control.ListCell<Parc.Availability> availabilityCell() {
        return new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(Parc.Availability a, boolean empty) {
                super.updateItem(a, empty);
                if (empty || a == null) {
                    setText(null);
                    setDisable(false);
                    return;
                }
                setText(a.registration() + " · " + a.label() + (a.seats() == null ? "" : " · " + a.seats() + " places")
                        + (a.free() ? "" : " — " + a.reason()));
                setDisable(!a.free());
                setOpacity(a.free() ? 1 : 0.5);
            }
        };
    }

    private static ComboBox<LocalTime> hours(LocalTime initial) {
        List<LocalTime> l = new ArrayList<>();
        for (int h = 6; h <= 21; h++) {
            l.add(LocalTime.of(h, 0));
            l.add(LocalTime.of(h, 30));
        }
        ComboBox<LocalTime> c = FormSheet.combo(l);
        c.setValue(initial);
        c.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(LocalTime t) {
                return t == null ? "" : t.format(HOUR);
            }

            @Override
            public LocalTime fromString(String s) {
                return LocalTime.parse(s, HOUR);
            }
        });
        return c;
    }

    private static Instant at(LocalDate d, LocalTime t) {
        if (d == null || t == null) return null;
        return ZonedDateTime.of(d, t, Views.DOUALA).toInstant();
    }

    private static String tone(String s) {
        return switch (s) {
            case "DEMANDEE" -> "warning";
            case "APPROUVEE", "REMISE" -> "info";
            case "RETOURNEE" -> "ok";
            case "REFUSEE" -> "danger";
            default -> "neutral";
        };
    }

    private static double hours(Instant a, Instant b) {
        return Math.max(0, Duration.between(a, b).toMinutes() / 60.0);
    }

    private static Instant max(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    static String cap(String s) {
        return s == null || s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    @SuppressWarnings("unused")
    private static BigDecimal zero() {
        return BigDecimal.ZERO;
    }

    /** Recette visuelle : onglet donné. */
    void tab(int i) {
        tab = i;
        render();
    }

    void newForTest() {
        openNew(null, LocalDate.now(Views.DOUALA).plusDays(1));
    }
}
