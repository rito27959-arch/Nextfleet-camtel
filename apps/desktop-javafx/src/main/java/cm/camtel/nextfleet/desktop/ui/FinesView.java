package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Contraventions (Fleetio « Fines », Webfleet) : l'avis est rattaché au véhicule et NexFleet retrouve qui conduisait à
 * l'heure de l'infraction (mission, réservation, affectation). Suivi du paiement, de la contestation, de l'imputation.
 */
final class FinesView extends ScrollPane {

    private static final Locale FR = Locale.FRANCE;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", FR);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", FR);

    private final AppShell shell;
    private final VBox col;
    private List<Parc.Fine> all = List.of();
    private int tab;

    FinesView(AppShell shell) {
        this.shell = shell;
        col = Console.page(this);
        load();
    }

    private void load() {
        Ui.load("fines", () -> shell.gateway().parc().fines(), list -> {
                    all = list;
                    render();
                }, err -> col.getChildren().setAll(header(), Ui.errorBanner(err, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 92), Ui.skeleton(-1, 320)));
    }

    private Node header() {
        List<Node> a = new ArrayList<>();
        if (shell.session().can(Permission.FINE_MANAGE)) a.add(Views.filled("Enregistrer un avis", Icons.PLUS, this::add));
        return Console.header("Contraventions", "Avis reçus pour les véhicules du parc : conducteur identifié, paiement, contestation et imputation.",
                a.toArray(Node[]::new));
    }

    private void render() {
        List<Parc.Fine> due = all.stream().filter(f -> "A_PAYER".equals(f.status())).toList();
        BigDecimal dueAmount = due.stream().map(Parc.Fine::amountXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        long overdue = due.stream().filter(Parc.Fine::overdue).count();
        BigDecimal paid = all.stream().filter(f -> "PAYEE".equals(f.status())).map(Parc.Fine::amountXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        long identified = all.stream().filter(f -> f.driverName() != null).count();
        int pct = all.isEmpty() ? 0 : (int) Math.round(100.0 * identified / all.size());
        HBox strip = Console.strip(
                Console.kpi("À payer", Console.compact(dueAmount), "F CFA", overdue > 0 ? Console.delta(overdue + " en retard", false) : null,
                        due.size() + " avis en attente", null),
                Console.kpi("Payées", Console.compact(paid), "F CFA", null, "Total réglé", null),
                Console.kpi("Contestées", String.valueOf(all.stream().filter(f -> "CONTESTEE".equals(f.status())).count()), null, null,
                        "Recours en cours", null),
                Console.kpi("Conducteur identifié", pct + " %", null, null, "Par mission, réservation ou affectation",
                        Console.gauge(pct, pct >= 80 ? "ok" : "warn", 150)));
        HBox tabs = Console.tabs(List.of("À traiter", "Toutes"), List.of(due.size() + (int) all.stream().filter(f -> "CONTESTEE".equals(f.status())).count(), all.size()),
                tab, i -> {
                    tab = i;
                    render();
                });
        List<Parc.Fine> list = tab == 0 ? all.stream().filter(f -> "A_PAYER".equals(f.status()) || "CONTESTEE".equals(f.status())).toList() : all;
        double[] w = {180, -1, 220, 120, 120, 110};
        VBox grid = new VBox(Console.gridHead(new String[]{"Infraction", "Véhicule · lieu", "Conducteur", "Montant", "Échéance", "Statut"}, w));
        for (Parc.Fine f : list) {
            Label amount = Ui.label(Console.xaf(f.amountXaf()), "grid-strong");
            Label dueOn = Ui.label(f.dueOn() == null ? "—" : f.dueOn().format(DAY), f.overdue() ? "due-danger" : "grid-cell");
            grid.getChildren().add(Console.gridRow(new Node[]{
                    Console.twoLines(f.offence(), f.offenceAt().atZone(Views.DOUALA).format(WHEN)),
                    Console.twoLines(f.registration(), (f.place() == null ? "" : f.place()) + (f.noticeNumber() == null ? "" : " · avis " + f.noticeNumber())),
                    Console.twoLines(f.driverName() == null ? "Non identifié" : f.driverName(), Parc.driverSource(f.driverSource())
                            + (f.chargedToDriver() ? " · imputée" : "")),
                    amount, dueOn, Views.pill(Parc.fineStatus(f.status()), tone(f))}, w, () -> open(f)));
        }
        if (list.isEmpty()) {
            Region p = Ui.statePanel(Icons.TICKET, "Aucune contravention à traiter", "Les avis enregistrés apparaîtront ici.");
            grid.getChildren().add(p);
        }
        grid.getStyleClass().add("panel");
        col.getChildren().setAll(header(), strip, tabs, grid);
        Motion.stagger(col.getChildren());
    }

    private void open(Parc.Fine f) {
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{"Statut", Parc.fineStatus(f.status()) + (f.overdue() ? " (échéance dépassée)" : "")});
        facts.add(new String[]{"Infraction", f.offence()});
        facts.add(new String[]{"Date", f.offenceAt().atZone(Views.DOUALA).format(WHEN)});
        facts.add(new String[]{"Lieu", f.place()});
        facts.add(new String[]{"Véhicule", f.registration()});
        facts.add(new String[]{"Conducteur", f.driverName() == null ? "Non identifié" : f.driverName() + " — " + Parc.driverSource(f.driverSource())});
        facts.add(new String[]{"N° d'avis", f.noticeNumber()});
        facts.add(new String[]{"Montant", Console.xaf(f.amountXaf())});
        facts.add(new String[]{"À payer avant", f.dueOn() == null ? null : f.dueOn().format(DAY)});
        facts.add(new String[]{"Payée le", f.paidOn() == null ? null : f.paidOn().format(DAY)});
        facts.add(new String[]{"Imputée au conducteur", f.chargedToDriver() ? "Oui" : null});
        facts.add(new String[]{"Note", f.note()});
        facts.add(new String[]{"Enregistrée par", f.recordedBy()});
        List<Button> actions = new ArrayList<>();
        if (shell.session().can(Permission.FINE_MANAGE) && !"PAYEE".equals(f.status()) && !"ANNULEE".equals(f.status())) {
            actions.add(action("Marquer payée", "btn-filled", () -> status(f, "PAYEE", null)));
            if (!"CONTESTEE".equals(f.status())) actions.add(action("Contester…", "btn-secondary", () -> withReason(f, "CONTESTEE", "Contester")));
            if (f.driverName() != null && !f.chargedToDriver()) actions.add(action("Imputer au conducteur", "btn-secondary",
                    () -> Ui.async(() -> shell.gateway().parc().setFineStatus(f.id(), f.status(), null, true, null), r -> done("Imputée", r),
                            err -> shell.toasts().info("Action impossible", err.getMessage()))));
            actions.add(action("Annuler l'avis…", "btn-destructive", () -> withReason(f, "ANNULEE", "Annuler l'avis")));
        }
        shell.openSheet(Views.detailSheet(shell, f.offence(), null, facts, actions), 460);
    }

    private void status(Parc.Fine f, String s, String note) {
        Ui.async(() -> shell.gateway().parc().setFineStatus(f.id(), s, null, null, note), r -> done(Parc.fineStatus(s), r),
                err -> shell.toasts().info("Action impossible", err.getMessage()));
    }

    private void withReason(Parc.Fine f, String s, String verb) {
        TextField why = FormSheet.text("Motif (tracé dans le journal)");
        FormSheet sheet = new FormSheet(verb, "Enregistrer", shell::closeSheet).field("Motif *", why);
        sheet.onSubmit(() -> shell.gateway().parc().setFineStatus(f.id(), s, null, null, FormSheet.req(why, "Motif")), r -> done(Parc.fineStatus(s), r));
        shell.openSheet(sheet, 460);
    }

    private void done(String what, Parc.Fine r) {
        shell.closeSheet();
        shell.toasts().success("Contravention · " + what, r.registration() + " · " + Console.xaf(r.amountXaf()));
        load();
    }

    private void add() {
        Ui.async(() -> shell.gateway().vehicles(null, null, 0, 500).items(), vehicles -> {
            ComboBox<Vehicle> v = FormSheet.combo(vehicles);
            v.setConverter(new javafx.util.StringConverter<>() {
                @Override public String toString(Vehicle x) { return x == null ? "" : x.registration() + " · " + x.label(); }
                @Override public Vehicle fromString(String s) { return null; }
            });
            DatePicker day = FormSheet.date(LocalDate.now(Views.DOUALA));
            TextField time = FormSheet.text("HH:MM");
            time.setText("10:00");
            TextField offence = FormSheet.text("Ex. excès de vitesse (92 km/h pour 60)");
            TextField place = FormSheet.text("Lieu de l'infraction");
            TextField number = FormSheet.text("Numéro de l'avis");
            TextField amount = FormSheet.text("Montant (F CFA)");
            DatePicker due = FormSheet.date(LocalDate.now(Views.DOUALA).plusDays(30));
            Label who = Ui.label("Choisissez le véhicule et l'heure : le conducteur sera retrouvé.", "footnote", "muted");
            who.setWrapText(true);
            Runnable resolve = () -> {
                if (v.getValue() == null || day.getValue() == null) return;
                try {
                    var at = ZonedDateTime.of(day.getValue(), LocalTime.parse(time.getText().strip()), Views.DOUALA).toInstant();
                    Ui.async(() -> shell.gateway().parc().driverAt(v.getValue().id(), at), d -> who.setText(d.driverName() == null
                            ? "Conducteur non identifié à cette heure : l'avis restera sans conducteur."
                            : "Conducteur : " + d.driverName() + " — " + Parc.driverSource(d.source()) + (d.evidence() == null ? "" : " (" + d.evidence() + ")")),
                            err -> who.setText(err.getMessage()));
                } catch (RuntimeException e) {
                    who.setText("Heure au format HH:MM.");
                }
            };
            v.valueProperty().addListener((o, a, b) -> resolve.run());
            day.valueProperty().addListener((o, a, b) -> resolve.run());
            time.focusedProperty().addListener((o, a, f) -> { if (!f) resolve.run(); });
            FormSheet s = new FormSheet("Enregistrer un avis", "Enregistrer", shell::closeSheet)
                    .field("Véhicule *", v)
                    .row("Jour *", day, "Heure *", time)
                    .node(who)
                    .field("Infraction *", offence)
                    .field("Lieu", place)
                    .row("N° d'avis", number, "Montant *", amount)
                    .field("À payer avant", due);
            s.onSubmit(() -> {
                Vehicle veh = FormSheet.pick(v, "Véhicule");
                var at = ZonedDateTime.of(FormSheet.day(day, "Jour", true), LocalTime.parse(time.getText().strip()), Views.DOUALA).toInstant();
                return shell.gateway().parc().addFine(new Parc.FineDraft(veh.id(), at, FormSheet.opt(place), FormSheet.req(offence, "Infraction"),
                        FormSheet.opt(number), FormSheet.dec(amount, "Montant", true), due.getValue(), null, null, null));
            }, r -> done("enregistrée", r));
            shell.openSheet(s, 500);
        }, err -> shell.toasts().info("Véhicules indisponibles", err.getMessage()));
    }

    private static Button action(String text, String cls, Runnable r) {
        Button b = new Button(text);
        b.getStyleClass().add(cls);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> r.run());
        return b;
    }

    private static String tone(Parc.Fine f) {
        return switch (f.status()) {
            case "A_PAYER" -> f.overdue() ? "danger" : "warning";
            case "PAYEE" -> "ok";
            case "CONTESTEE" -> "info";
            default -> "neutral";
        };
    }

    @SuppressWarnings("unused")
    private static CheckBox unused() {
        return null;
    }

    @SuppressWarnings("unused")
    private static HBox align(HBox h) {
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }
}
