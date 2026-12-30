package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Prod;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Contrôles de véhicule (avant mission, périodiques, inopinés) : historique, détail point par point, et saisie au
 * bureau (maintenance:write). Le résultat est calculé par le serveur ; chaque défaut ouvre une demande d'intervention.
 * Routes : GET /api/v1/inspection-points, GET et POST /api/v1/inspections.
 */
final class InspectionsView extends ScrollPane {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRANCE);
    private static final ZoneId DLA = ZoneId.of("Africa/Douala");

    private final AppShell shell;
    private final VBox col;
    private List<Prod.Inspection> all = List.of();
    private Map<String, String> labels = new HashMap<>();
    private List<Prod.InspectionPoint> points = List.of();
    private String result;   // filtre : null = tous

    InspectionsView(AppShell shell) {
        this.shell = shell;
        col = Views.page(this);
        load();
    }

    private void load() {
        Ui.load("inspections", Ui.all(() -> shell.gateway().inspections(null), () -> shell.gateway().inspectionPoints()), r -> {
            @SuppressWarnings("unchecked") List<Prod.Inspection> l = (List<Prod.Inspection>) r[0];
            @SuppressWarnings("unchecked") List<Prod.InspectionPoint> p = (List<Prod.InspectionPoint>) r[1];
            all = l;
            points = p;
            labels = new HashMap<>();
            for (Prod.InspectionPoint x : p) labels.put(x.code(), x.label());
            render();
        }, e -> col.getChildren().setAll(header(), Ui.errorBanner(e, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 120), Ui.skeleton(-1, 320)));
    }

    private Node header() {
        List<Node> actions = new ArrayList<>();
        if (shell.session().can(Permission.MAINTENANCE_WRITE)) actions.add(Views.filled("Saisir un contrôle", Icons.PLUS, this::sheet));
        return Views.header("Contrôles", "Contrôles avant mission (téléphone du conducteur), périodiques ou inopinés : chaque défaut ouvre une demande d'intervention.",
                actions.toArray(Node[]::new));
    }

    private void render() {
        long ok = all.stream().filter(i -> "CONFORME".equals(i.result())).count();
        long res = all.stream().filter(i -> "RESERVES".equals(i.result())).count();
        long ko = all.stream().filter(i -> "NON_CONFORME".equals(i.result())).count();
        HBox tiles = Views.tiles(tile(ko, "Non conformes", "summary-expire", "NON_CONFORME"), tile(res, "Avec réserves", "summary-soon", "RESERVES"),
                tile(ok, "Conformes", "summary-ok", "CONFORME"), Views.tile(String.valueOf(all.size()), "Contrôles enregistrés", "summary-ok"));
        List<Prod.Inspection> shown = all.stream().filter(i -> result == null || result.equals(i.result())).toList();
        Node body;
        if (shown.isEmpty()) {
            body = Ui.statePanel(Icons.CHECK, "Aucun contrôle", "Les contrôles faits sur le téléphone de mission ou saisis ici apparaîtront ici.");
        } else {
            List<Node> rows = new ArrayList<>();
            for (Prod.Inspection i : shown) rows.add(row(i));
            body = Ui.insetGroup("Contrôles · " + shown.size(), rows, "Résultat calculé par le serveur : un défaut critique rend le véhicule non conforme.");
        }
        col.getChildren().setAll(header(), tiles, body);
        Motion.stagger(col.getChildren());
    }

    private Node tile(long n, String caption, String cls, String r) {
        VBox t = Views.tile(String.valueOf(n), caption, cls);
        t.getStyleClass().add("clickable-tile");
        boolean on = r.equals(result);
        if (on) t.getStyleClass().add("tile-selected");
        t.setOnMouseClicked(e -> {
            result = on ? null : r;
            render();
        });
        return t;
    }

    private Node row(Prod.Inspection i) {
        long issues = i.items().stream().filter(x -> !"OK".equals(x.state())).count();
        Label title = Ui.label(i.registration() + "  ·  " + Prod.inspectionKind(i.kind()), "row-title");
        String detail = issues == 0 ? "Tous les points sont conformes"
                : String.join(", ", i.items().stream().filter(x -> !"OK".equals(x.state()))
                .map(x -> labels.getOrDefault(x.pointCode(), x.pointCode()) + " : " + Prod.itemState(x.state()).toLowerCase(Locale.FRANCE)).toList());
        Label sub = Ui.label(WHEN.format(i.inspectedAt().atZone(DLA)) + "  ·  " + i.author() + "  ·  " + detail, "footnote", "muted");
        sub.setWrapText(true);
        sub.setMinWidth(0);
        VBox text = new VBox(3, title, sub);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox r = new HBox(14, Jetons.forme(Prod.inspectionTone(i.result()), 14), text, Jetons.puce(Prod.inspectionResult(i.result()), Prod.inspectionTone(i.result())));
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().addAll("list-row", "clickable-row");
        r.setOnMouseClicked(e -> open(i));
        return r;
    }

    private void open(Prod.Inspection i) {
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{"Résultat", Prod.inspectionResult(i.result())});
        facts.add(new String[]{"Type", Prod.inspectionKind(i.kind())});
        facts.add(new String[]{"Date", WHEN.format(i.inspectedAt().atZone(DLA))});
        facts.add(new String[]{"Kilométrage", i.odometerKm() == null ? null : Views.km(i.odometerKm())});
        facts.add(new String[]{"Contrôlé par", i.author()});
        for (Prod.InspectionItem x : i.items()) {
            facts.add(new String[]{labels.getOrDefault(x.pointCode(), x.pointCode()),
                    Prod.itemState(x.state()) + (x.critical() ? " (critique)" : "") + (x.comment() == null || x.comment().isBlank() ? "" : " — " + x.comment())});
        }
        facts.add(new String[]{"Remarques", i.notes()});
        shell.openSheet(Views.detailSheet(shell, i.registration() + " · " + Prod.inspectionKind(i.kind()), null, facts, List.of()), 460);
    }

    /** Saisie au bureau : un état par point (OK, à surveiller, défaut) ; un défaut demande une description. */
    private void sheet() {
        Ui.async(() -> shell.gateway().vehicles(null, null, 0, 500).items(), vehicles -> {
            ComboBox<Vehicle> vehicle = FormSheet.combo(vehicles);
            vehicle.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(Vehicle v) {
                    return v == null ? "" : v.registration() + " · " + v.label();
                }

                @Override
                public Vehicle fromString(String s) {
                    return null;
                }
            });
            ComboBox<String> kind = FormSheet.combo(List.of("PERIODIQUE", "INOPINE", "AVANT_MISSION", "APRES_MISSION"));
            kind.setValue("PERIODIQUE");
            kind.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(String k) {
                    return k == null ? "" : Prod.inspectionKind(k);
                }

                @Override
                public String fromString(String s) {
                    return null;
                }
            });
            TextField km = FormSheet.text("Kilométrage au compteur");
            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(8);
            List<Object[]> controls = new ArrayList<>();
            int row = 0;
            for (Prod.InspectionPoint p : points) {
                Label name = Ui.label(p.label(), "row-title");
                name.setWrapText(true);
                name.setMinWidth(0);
                Controls.Segmented state = new Controls.Segmented(List.of("OK", "À surveiller", "Défaut"), 0, x -> { });
                CheckBox critical = FormSheet.check("Critique", false);
                critical.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                TextField comment = FormSheet.text(p.hint() == null ? "Commentaire" : p.hint());
                grid.add(name, 0, row);
                grid.add(state, 1, row);
                grid.add(critical, 2, row);
                grid.add(comment, 0, row + 1, 3, 1);
                controls.add(new Object[]{p.code(), state, critical, comment});
                row += 2;
            }
            javafx.scene.layout.ColumnConstraints c0 = new javafx.scene.layout.ColumnConstraints();
            c0.setHgrow(Priority.ALWAYS);
            c0.setMinWidth(100);
            grid.getColumnConstraints().addAll(c0, new javafx.scene.layout.ColumnConstraints(), new javafx.scene.layout.ColumnConstraints());
            TextArea notes = FormSheet.area("Remarques (facultatif)");
            FormSheet f = new FormSheet("Contrôle de véhicule", "Enregistrer", shell::closeSheet)
                    .intro("Le résultat (conforme, avec réserves, non conforme) est calculé à l'enregistrement ; chaque défaut ouvre une demande d'intervention.")
                    .field("Véhicule *", vehicle).row("Type *", kind, "Kilométrage", km).node(grid).field("Remarques", notes);
            f.onSubmit(() -> {
                List<Prod.InspectionItem> items = new ArrayList<>();
                for (Object[] c : controls) {
                    int s = ((Controls.Segmented) c[1]).selected();
                    String st = s == 2 ? "DEFAUT" : s == 1 ? "A_SURVEILLER" : "OK";
                    items.add(new Prod.InspectionItem((String) c[0], st, s == 2 && ((CheckBox) c[2]).isSelected(), FormSheet.opt((TextField) c[3])));
                }
                return shell.gateway().addInspection(new Prod.InspectionDraft(FormSheet.pick(vehicle, "Véhicule").id(), kind.getValue(), null,
                        FormSheet.dec(km, "Kilométrage", false), notes.getText(), items));
            }, (Prod.Inspection i) -> {
                shell.closeSheet();
                long defects = i.items().stream().filter(x -> "DEFAUT".equals(x.state())).count();
                shell.toasts().success("Contrôle enregistré", i.registration() + " · " + Prod.inspectionResult(i.result())
                        + (defects > 0 ? " · " + defects + " demande" + (defects > 1 ? "s" : "") + " d'intervention ouverte" + (defects > 1 ? "s" : "") : ""));
                cm.camtel.nextfleet.desktop.data.ViewCache.invalidate();
                load();
            });
            shell.openSheet(f, 560);
        }, err -> shell.toasts().info("Véhicules indisponibles", err.getMessage()));
    }

    /** Recette : ouvre la saisie. */
    void openFormForTest() {
        sheet();
    }

    /** Recette : ouvre le premier contrôle non conforme (ou le premier). */
    void openFirstForTest() {
        all.stream().filter(i -> !"CONFORME".equals(i.result())).findFirst().or(() -> all.stream().findFirst()).ifPresent(this::open);
    }
}
