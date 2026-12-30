package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Entretien préventif (Fleetio « Service Reminders ») : programmes par véhicule au kilomètre et/ou à la durée, échéance
 * calculée, usure de l'intervalle, réalisation enregistrée avec le relevé du compteur. Modèles courants proposés.
 */
final class PreventiveView extends ScrollPane {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE);
    private static final List<String> STATES = List.of("EN_RETARD", "A_PREVOIR", "JAMAIS_FAIT", "A_JOUR");

    private final AppShell shell;
    private final VBox col;
    private List<Parc.Plan> all = List.of();
    private int tab;

    PreventiveView(AppShell shell) {
        this.shell = shell;
        col = Console.page(this);
        load();
    }

    private void load() {
        Ui.load("plans", () -> shell.gateway().parc().plans(null), list -> {
                    all = list;
                    render();
                }, err -> col.getChildren().setAll(header(), Ui.errorBanner(err, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 92), Ui.skeleton(-1, 380)));
    }

    private boolean canWrite() {
        return shell.session().can(Permission.MAINTENANCE_WRITE) || shell.session().can(Permission.VEHICLE_WRITE);
    }

    private Node header() {
        List<Node> a = new ArrayList<>();
        if (canWrite()) a.add(Views.filled("Nouveau programme", Icons.PLUS, this::add));
        return Console.header("Entretien préventif", "Programmes au kilomètre ou à la durée ; l'échéance suivante est calculée, jamais saisie.",
                a.toArray(Node[]::new));
    }

    private void render() {
        int[] n = new int[4];
        for (Parc.Plan p : all) n[STATES.indexOf(p.state())]++;
        int compliance = all.isEmpty() ? 100 : (int) Math.round(100.0 * n[3] / all.size());
        HBox strip = Console.strip(
                Console.kpi("En retard", String.valueOf(n[0]), null, n[0] > 0 ? Console.delta("à planifier", false) : null, "Échéance dépassée", null),
                Console.kpi("À prévoir", String.valueOf(n[1]), null, null, "Moins de 1 000 km ou 30 jours", null),
                Console.kpi("Jamais réalisés", String.valueOf(n[2]), null, null, "Dernière réalisation inconnue", null),
                Console.kpi("Conformité du parc", compliance + " %", null, null, all.size() + " programmes actifs",
                        Console.gauge(compliance, compliance >= 80 ? "ok" : compliance >= 50 ? "warn" : "bad", 150)));
        HBox tabs = Console.tabs(List.of("À traiter", "Tous les programmes"), List.of(n[0] + n[1] + n[2], all.size()), tab, i -> {
            tab = i;
            render();
        });
        List<Parc.Plan> list = tab == 0 ? all.stream().filter(p -> !"A_JOUR".equals(p.state())).toList() : all;
        double[] w = {170, -1, 180, 300, 130};
        VBox g = new VBox(Console.gridHead(new String[]{"Véhicule", "Tâche · périodicité", "Usure de l'intervalle", "Échéance", "État"}, w));
        for (Parc.Plan p : list) {
            String tone = switch (p.state()) {
                case "EN_RETARD", "JAMAIS_FAIT" -> "bad";
                case "A_PREVOIR" -> "warn";
                default -> "ok";
            };
            Label pct = Ui.label(p.progressPct() + " %", "footnote");
            HBox wear = new HBox(8, Console.gauge(p.progressPct(), tone, 130), pct);
            wear.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            g.getChildren().add(Console.gridRow(new Node[]{
                    Console.twoLines(p.registration(), p.vehicleLabel()),
                    Console.twoLines(p.task(), period(p)),
                    wear,
                    Console.twoLines(due(p), last(p)),
                    Views.pill(Parc.planState(p.state()), "bad".equals(tone) ? "danger" : "warn".equals(tone) ? "warning" : "ok")}, w, () -> open(p)));
        }
        if (list.isEmpty()) g.getChildren().add(Ui.statePanel(Icons.CHECK, "Tout est à jour", "Aucun entretien préventif en retard ni à prévoir."));
        g.getStyleClass().add("panel");
        col.getChildren().setAll(header(), strip, tabs, g);
        Motion.stagger(col.getChildren());
    }

    private static String period(Parc.Plan p) {
        String km = p.everyKm() == null ? null : String.format(Locale.FRANCE, "%,d km", p.everyKm()).replace(' ', ' ');
        String mo = p.everyMonths() == null ? null : p.everyMonths() + " mois";
        return "Tous les " + (km != null && mo != null ? km + " ou " + mo : km != null ? km : mo);
    }

    private static String due(Parc.Plan p) {
        List<String> parts = new ArrayList<>();
        if (p.remainingKm() != null) parts.add(p.remainingKm().signum() < 0 ? "dépassé de " + Console.km(p.remainingKm().negate())
                : "dans " + Console.km(p.remainingKm()));
        if (p.daysLeft() != null) parts.add(p.daysLeft() < 0 ? "en retard de " + (-p.daysLeft()) + " j" : "dans " + p.daysLeft() + " j");
        return parts.isEmpty() ? "À planifier" : String.join(" · ", parts);
    }

    private static String last(Parc.Plan p) {
        if (p.lastDoneOn() == null && p.lastDoneKm() == null) return "Jamais réalisé";
        return "Fait " + (p.lastDoneOn() == null ? "" : "le " + p.lastDoneOn().format(DAY)) + (p.lastDoneKm() == null ? "" : " à " + Console.km(p.lastDoneKm()));
    }

    private void open(Parc.Plan p) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[]{"Véhicule", p.registration() + " · " + p.vehicleLabel()});
        f.add(new String[]{"Tâche", p.task()});
        f.add(new String[]{"Périodicité", period(p)});
        f.add(new String[]{"Dernière réalisation", last(p)});
        f.add(new String[]{"Compteur actuel", Console.km(p.currentKm())});
        f.add(new String[]{"Prochaine échéance", (p.nextDueKm() == null ? "" : Console.km(p.nextDueKm()))
                + (p.nextDueOn() == null ? "" : (p.nextDueKm() == null ? "" : " ou ") + p.nextDueOn().format(DAY))});
        f.add(new String[]{"État", Parc.planState(p.state()) + " · " + due(p)});
        List<Button> actions = new ArrayList<>();
        if (canWrite()) {
            Button done = new Button("Marquer comme réalisé…");
            done.getStyleClass().add("btn-filled");
            done.setMaxWidth(Double.MAX_VALUE);
            done.setOnAction(e -> markDone(p));
            actions.add(done);
            Button stop = new Button("Désactiver le programme…");
            stop.getStyleClass().add("btn-destructive");
            stop.setMaxWidth(Double.MAX_VALUE);
            stop.setOnAction(e -> deactivate(p));
            actions.add(stop);
        }
        shell.openSheet(Views.detailSheet(shell, p.task(), p.registration(), f, actions), 460);
    }

    /** Désactivation (POST /api/v1/service-plans/{id}/deactivate) : le programme ne génère plus d'échéance ; l'historique reste. */
    private void deactivate(Parc.Plan p) {
        AlertDialog.show(shell, Ui.symbolTile(Icons.SHIELD, "tile-gray"), "Désactiver « " + p.task() + " » ?",
                p.registration() + " : ce programme ne produira plus de rappel. Les réalisations passées restent dans l'historique.",
                List.of(AlertDialog.Action.cancel("Annuler"), AlertDialog.Action.destructive("Désactiver", () ->
                        Ui.async(() -> {
                            shell.gateway().parc().deactivatePlan(p.id());
                            return p;
                        }, r -> {
                            shell.closeSheet();
                            shell.toasts().success("Programme désactivé", r.registration() + " · " + r.task());
                            cm.camtel.nextfleet.desktop.data.ViewCache.invalidate();
                            load();
                        }, err -> shell.toasts().info("Désactivation impossible", err.getMessage())))));
    }

    private void markDone(Parc.Plan p) {
        DatePicker day = FormSheet.date(LocalDate.now(Views.DOUALA));
        TextField km = FormSheet.text("Kilométrage au compteur");
        if (p.currentKm() != null) km.setText(p.currentKm().stripTrailingZeros().toPlainString());
        FormSheet s = new FormSheet("Réalisé · " + p.task(), "Enregistrer", shell::closeSheet)
                .intro("Le prochain rappel est recalculé à partir de cette réalisation.")
                .row("Date *", day, "Kilométrage", km);
        s.onSubmit(() -> shell.gateway().parc().planDone(p.id(), FormSheet.day(day, "Date", true), FormSheet.dec(km, "Kilométrage", false)), r -> {
            shell.closeSheet();
            shell.toasts().success("Entretien enregistré", r.registration() + " · " + r.task() + " — prochain " + due(r));
            load();
        });
        shell.openSheet(s, 460);
    }

    private void add() {
        Ui.async(() -> new Object[]{shell.gateway().vehicles(null, null, 0, 500).items(), shell.gateway().parc().planTemplates()}, r -> {
            @SuppressWarnings("unchecked") List<Vehicle> vehicles = (List<Vehicle>) r[0];
            @SuppressWarnings("unchecked") List<Parc.PlanTemplate> templates = (List<Parc.PlanTemplate>) r[1];
            ComboBox<Vehicle> v = FormSheet.combo(vehicles);
            v.setConverter(new javafx.util.StringConverter<>() {
                @Override public String toString(Vehicle x) { return x == null ? "" : x.registration() + " · " + x.label(); }
                @Override public Vehicle fromString(String s) { return null; }
            });
            ComboBox<Parc.PlanTemplate> tpl = FormSheet.combo(templates);
            tpl.setPromptText("Partir d'un modèle (facultatif)");
            TextField task = FormSheet.text("Ex. courroie de distribution");
            TextField everyKm = FormSheet.text("km");
            TextField everyMo = FormSheet.text("mois");
            DatePicker lastOn = FormSheet.date(null);
            TextField lastKm = FormSheet.text("km au compteur");
            tpl.valueProperty().addListener((o, a, t) -> {
                if (t == null) return;
                task.setText(t.task());
                everyKm.setText(t.everyKm() == null ? "" : String.valueOf(t.everyKm()));
                everyMo.setText(t.everyMonths() == null ? "" : String.valueOf(t.everyMonths()));
            });
            FormSheet s = new FormSheet("Nouveau programme", "Créer", shell::closeSheet)
                    .field("Véhicule *", v)
                    .field("Modèle", tpl)
                    .field("Tâche *", task)
                    .row("Tous les (km)", everyKm, "ou tous les (mois)", everyMo)
                    .section("Dernière réalisation")
                    .row("Date", lastOn, "Kilométrage", lastKm)
                    .footer("Valeurs indicatives : adaptez-les au carnet d'entretien du constructeur.");
            s.onSubmit(() -> {
                Vehicle veh = FormSheet.pick(v, "Véhicule");
                String cat = tpl.getValue() == null ? null : tpl.getValue().categoryCode();
                return shell.gateway().parc().addPlan(new Parc.PlanDraft(veh.id(), FormSheet.req(task, "Tâche"), cat,
                        FormSheet.integer(everyKm, "Kilomètres"), FormSheet.integer(everyMo, "Mois"), lastOn.getValue(), FormSheet.dec(lastKm, "Kilométrage", false)));
            }, p -> {
                shell.closeSheet();
                shell.toasts().success("Programme créé", p.registration() + " · " + p.task() + " — " + Parc.planState(p.state()));
                load();
            });
            shell.openSheet(s, 500);
        }, err -> shell.toasts().info("Action impossible", err.getMessage()));
    }
}
