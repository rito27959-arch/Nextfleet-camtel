package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.desktop.data.Prod;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Sinistres et dommages (Fleetio « Issues », Samsara « Incident Center ») : tableau par étape (déclaré → expertise →
 * réparation → clos), déclaration avec photos et tiers, instruction par le gestionnaire (assureur, coûts, ordre de
 * réparation, clôture). Le véhicule non roulant est mis hors service jusqu'à la clôture.
 */
final class IncidentsView extends ScrollPane {

    private static final Locale FR = Locale.FRANCE;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", FR);
    private static final List<String> COLUMNS = List.of("DECLARE", "EN_EXPERTISE", "EN_REPARATION", "CLOS");

    private final AppShell shell;
    private final VBox col;
    private List<Parc.Incident> all = List.of();

    IncidentsView(AppShell shell) {
        this.shell = shell;
        col = Console.page(this);
        load();
    }

    private void load() {
        Ui.load("incidents", () -> shell.gateway().parc().incidents(false), list -> {
                    all = list;
                    render();
                }, err -> col.getChildren().setAll(header(), Ui.errorBanner(err, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 92), Ui.skeleton(-1, 380)));
    }

    private Node header() {
        List<Node> a = new ArrayList<>();
        if (shell.session().can(Permission.INCIDENT_DECLARE)) a.add(Views.filled("Déclarer un sinistre", Icons.PLUS, this::declare));
        return Console.header("Sinistres", "Accidents, dommages, bris de glace et vols : déclaration, expertise, réparation et clôture avec coût.",
                a.toArray(Node[]::new));
    }

    private void render() {
        long open = all.stream().filter(i -> !i.status().startsWith("CL")).count();
        long serious = all.stream().filter(i -> !i.status().startsWith("CL") && "GRAVE".equals(i.severity())).count();
        long stopped = all.stream().filter(i -> !i.status().startsWith("CL") && !i.vehicleDrivable()).count();
        BigDecimal net = all.stream().filter(i -> i.netCostXaf() != null).map(Parc.Incident::netCostXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = all.stream().filter(i -> i.insurerPaidXaf() != null).map(Parc.Incident::insurerPaidXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        HBox strip = Console.strip(
                Console.kpi("Sinistres ouverts", String.valueOf(open), null, serious > 0 ? Jetons.puce(serious + " grave" + (serious > 1 ? "s" : ""), "danger") : null,
                        "À instruire jusqu'à la clôture", null),
                Console.kpi("Véhicules immobilisés", String.valueOf(stopped), null, null, "Mis hors service par un sinistre", null),
                Console.kpi("Reste à charge", Console.compact(net), "FCFA", null, "Coût final − remboursement assureur", null),
                Console.kpi("Remboursé par l'assureur", Console.compact(paid), "FCFA", null, "Sur les sinistres clos", null));

        HBox board = new HBox(12);
        for (String c : COLUMNS) {
            List<Parc.Incident> items = all.stream().filter(i -> c.equals("CLOS") ? i.status().startsWith("CL") : c.equals(i.status())).toList();
            Label title = Ui.label(Parc.incidentStatus(c).toUpperCase(FR), "kanban-title");
            Label count = Ui.label(String.valueOf(items.size()), "tab-count");
            HBox head = new HBox(8, title, count);
            head.getStyleClass().add("kanban-head");
            VBox column = new VBox(8, head);
            column.getStyleClass().add("kanban-col");
            int n = 0;
            for (Parc.Incident i : items) {
                Node card = card(i);
                column.getChildren().add(card);
                // les cartes tombent en cascade, colonne après colonne
                Motion.enter(card, javafx.util.Duration.millis(260 + 90L * COLUMNS.indexOf(c0(column, i)) + 60L * n++), 14);
            }
            if (items.isEmpty()) {
                Label none = Ui.label("Aucun", "footnote", "muted");
                none.setPadding(new Insets(8, 4, 8, 4));
                column.getChildren().add(none);
            }
            // quatre colonnes de même largeur, quel que soit leur contenu
            column.setMinWidth(200);
            column.setPrefWidth(200);
            column.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(column, Priority.ALWAYS);
            board.getChildren().add(column);
        }
        board.setAlignment(Pos.TOP_LEFT);
        col.getChildren().setAll(header(), strip, board);
        Motion.stagger(col.getChildren());
    }

    private Node card(Parc.Incident i) {
        Region sev = new Region();
        sev.getStyleClass().addAll("sev-bar", "sev-" + i.severity());
        Label ref = Ui.label(i.reference(), "footnote", "muted");
        Label kind = Ui.label(Parc.incidentKind(i.kind()) + " · " + Parc.severity(i.severity()), "grid-strong");
        kind.setWrapText(true);
        Label veh = Ui.label(i.registration() + " · " + i.vehicleLabel(), "footnote");
        veh.setWrapText(true);
        Label desc = Ui.label(i.description(), "footnote", "muted");
        desc.setWrapText(true);
        desc.setMaxHeight(36);
        HBox tags = new HBox(6);
        if (!i.vehicleDrivable() && !i.status().startsWith("CL")) tags.getChildren().add(Views.pill("Immobilisé", "danger"));
        if (i.thirdParty()) tags.getChildren().add(Views.pill("Tiers", "warning"));
        if (i.insurerClaimRef() != null) tags.getChildren().add(Views.pill("Assureur", "info"));
        if (i.netCostXaf() != null) tags.getChildren().add(Views.pill(Console.compact(i.netCostXaf()) + " FCFA", "neutral"));
        Label when = Ui.label(i.occurredAt().atZone(Views.DOUALA).format(WHEN) + (i.driverName() == null ? "" : " · " + i.driverName()), "kpi-foot");
        when.setWrapText(true);   // date et conducteur entiers
        VBox text = new VBox(4, ref, kind, veh, desc, tags, when);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox card = new HBox(10, sev, text);
        card.getStyleClass().add("kanban-card");
        card.setOnMouseClicked(e -> open(i));
        Motion.pressable(card);
        Motion.cardHover(card);
        return card;
    }

    private void open(Parc.Incident i) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[]{"Étape", Parc.incidentStatus(i.status())});
        f.add(new String[]{"Nature", Parc.incidentKind(i.kind()) + " · " + Parc.severity(i.severity())});
        f.add(new String[]{"Véhicule", i.registration() + " · " + i.vehicleLabel() + (i.vehicleDrivable() ? "" : " (non roulant)")});
        f.add(new String[]{"Date des faits", i.occurredAt().atZone(Views.DOUALA).format(WHEN)});
        f.add(new String[]{"Lieu", i.place()});
        f.add(new String[]{"Conducteur", i.driverName() == null ? null : i.driverName() + " — " + Parc.driverSource(i.driverSource())});
        f.add(new String[]{"Faits", i.description()});
        f.add(new String[]{"Blessés", i.injuries() ? "Oui" : null});
        f.add(new String[]{"Tiers", i.thirdPartyInfo()});
        f.add(new String[]{"Procès-verbal", i.policeReportRef()});
        f.add(new String[]{"Dossier assureur", i.insurerClaimRef()});
        f.add(new String[]{"Estimation", i.estimatedCostXaf() == null ? null : Console.xaf(i.estimatedCostXaf())});
        f.add(new String[]{"Coût final", i.finalCostXaf() == null ? null : Console.xaf(i.finalCostXaf())});
        f.add(new String[]{"Remboursé", i.insurerPaidXaf() == null ? null : Console.xaf(i.insurerPaidXaf())});
        f.add(new String[]{"Reste à charge", i.netCostXaf() == null ? null : Console.xaf(i.netCostXaf())});
        f.add(new String[]{"Responsabilité", resp(i.responsibility())});
        f.add(new String[]{"Déclaré par", i.declaredBy()});
        f.add(new String[]{"Note de clôture", i.closingNote()});
        List<Button> actions = new ArrayList<>();
        if (shell.session().can(Permission.INCIDENT_MANAGE) && !i.nextStatuses().isEmpty()) {
            Button b = new Button("Instruire le dossier…");
            b.getStyleClass().add("btn-filled");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> manage(i));
            actions.add(b);
        }
        shell.openSheet(Views.detailSheet(shell, i.reference(), null, f, actions), 470);
    }

    private void declare() {
        Ui.async(() -> shell.gateway().vehicles(null, null, 0, 500).items(), vehicles -> {
            ComboBox<Vehicle> v = FormSheet.combo(vehicles.stream().filter(x -> x.status() != cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.ARCHIVED).toList());
            v.setConverter(new javafx.util.StringConverter<>() {
                @Override public String toString(Vehicle x) { return x == null ? "" : x.registration() + " · " + x.label(); }
                @Override public Vehicle fromString(String s) { return null; }
            });
            ComboBox<String> kind = FormSheet.combo(Parc.INCIDENT_KINDS);
            kind.setConverter(conv(Parc::incidentKind));
            kind.setValue("DOMMAGE");
            ComboBox<String> sev = FormSheet.combo(List.of("MINEUR", "MOYEN", "GRAVE"));
            sev.setConverter(conv(Parc::severity));
            sev.setValue("MINEUR");
            TextField place = FormSheet.text("Ex. carrefour Ndokoti, Douala");
            TextArea desc = FormSheet.area("Que s'est-il passé ? Dégâts visibles, circonstances…");
            CheckBox injuries = FormSheet.check("Il y a des blessés", false);
            CheckBox third = FormSheet.check("Un tiers est impliqué", false);
            TextField thirdInfo = FormSheet.text("Nom, immatriculation et assureur du tiers");
            TextField pv = FormSheet.text("Référence du constat ou du procès-verbal");
            CheckBox drivable = FormSheet.check("Le véhicule peut rouler", true);
            FormSheet.FilePick photo = new FormSheet.FilePick("Joindre une photo");
            FormSheet s = new FormSheet("Déclarer un sinistre", "Déclarer", shell::closeSheet)
                    .intro("Le conducteur est retrouvé automatiquement d'après la mission ou la réservation en cours au moment des faits.")
                    .field("Véhicule *", v)
                    .row("Nature *", kind, "Gravité *", sev)
                    .field("Lieu", place)
                    .field("Description des faits *", desc)
                    .node(injuries).node(third).field("Tiers", thirdInfo).field("Constat / procès-verbal", pv)
                    .node(drivable)
                    .footer("Si le véhicule ne peut plus rouler, il est mis hors service jusqu'à la clôture du sinistre.")
                    .field("Photo des dégâts", photo);
            s.onSubmit(() -> {
                Vehicle veh = FormSheet.pick(v, "Véhicule");
                List<UUID> photos = new ArrayList<>();
                if (photo.path() != null) photos.add(shell.gateway().upload("INCIDENT", veh.id(), photo.path()).id());
                return shell.gateway().parc().declare(new Parc.IncidentDraft(veh.id(), kind.getValue(), sev.getValue(), Instant.now(),
                        FormSheet.opt(place), desc.getText(), injuries.isSelected(), third.isSelected(), FormSheet.opt(thirdInfo),
                        FormSheet.opt(pv), drivable.isSelected(), null, photos));
            }, r -> {
                shell.closeSheet();
                shell.toasts().success("Sinistre déclaré", r.reference() + " · " + r.registration());
                load();
            });
            shell.openSheet(s, 520);
        }, err -> shell.toasts().info("Véhicules indisponibles", err.getMessage()));
    }

    private void manage(Parc.Incident i) {
        ComboBox<String> step = FormSheet.combo(new ArrayList<>(i.nextStatuses()));
        step.setConverter(conv(Parc::incidentStatus));
        step.setPromptText("Garder l'étape « " + Parc.incidentStatus(i.status()) + " »");
        TextField claim = FormSheet.text("Référence du dossier chez l'assureur");
        if (i.insurerClaimRef() != null) claim.setText(i.insurerClaimRef());
        TextField est = FormSheet.text("Estimation (F CFA)");
        if (i.estimatedCostXaf() != null) est.setText(i.estimatedCostXaf().toPlainString());
        TextField fin = FormSheet.text("Coût final (F CFA)");
        TextField paid = FormSheet.text("Remboursement de l'assureur (F CFA)");
        ComboBox<String> resp = FormSheet.combo(List.of("NON_DETERMINEE", "CAMTEL", "TIERS", "PARTAGEE"));
        resp.setConverter(conv(IncidentsView::resp));
        resp.setValue(i.responsibility());
        TextField note = FormSheet.text("Note de clôture (obligatoire pour un classement)");
        CheckBox order = FormSheet.check("Créer l'ordre de réparation à l'atelier", false);
        FormSheet s = new FormSheet("Instruire " + i.reference(), "Enregistrer", shell::closeSheet)
                .field("Étape suivante", step)
                .field("Dossier assureur", claim)
                .row("Estimation", est, "Coût final", fin)
                .row("Remboursé", paid, "Responsabilité", resp)
                .field("Note", note);
        if (i.maintenanceOrderId() == null) s.node(order);
        s.footer("La clôture exige le coût final. Le remboursement ne peut pas dépasser ce coût.");
        s.onSubmit(() -> shell.gateway().parc().updateIncident(i.id(), new Parc.IncidentUpdate(step.getValue(), FormSheet.opt(claim),
                FormSheet.dec(est, "Estimation", false), FormSheet.dec(fin, "Coût final", false), FormSheet.dec(paid, "Remboursement", false),
                resp.getValue(), FormSheet.opt(note), order.isSelected())), r -> {
            shell.closeSheet();
            shell.toasts().success("Sinistre mis à jour", r.reference() + " · " + Parc.incidentStatus(r.status()));
            load();
        });
        shell.openSheet(s, 500);
    }

    private String c0(VBox column, Parc.Incident i) {
        return i.status().startsWith("CL") ? "CLOS" : i.status();
    }

    static String resp(String r) {
        if (r == null) return null;
        return switch (r) {
            case "CAMTEL" -> "CAMTEL (conducteur)";
            case "TIERS" -> "Tiers";
            case "PARTAGEE" -> "Partagée";
            default -> "Non déterminée";
        };
    }

    static javafx.util.StringConverter<String> conv(java.util.function.Function<String, String> f) {
        return new javafx.util.StringConverter<>() {
            @Override public String toString(String s) { return s == null ? "" : f.apply(s); }
            @Override public String fromString(String s) { return s; }
        };
    }

    @SuppressWarnings("unused")
    private static Prod.StoredFile none() {
        return null;
    }

    void openFirstForTest() {
        if (!all.isEmpty()) open(all.get(0));
    }
}
