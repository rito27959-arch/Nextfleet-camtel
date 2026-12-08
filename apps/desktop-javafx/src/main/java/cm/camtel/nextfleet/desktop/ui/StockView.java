package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Parc;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Magasin de l'atelier (Fleetio « Parts & Inventory ») : stock par pièce, valeur, consommation sur 90 jours, alertes de
 * réapprovisionnement, entrées / sorties / ajustements tracés. Le stock ne devient jamais négatif (règle de la base).
 */
final class StockView extends ScrollPane {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRANCE);

    private final AppShell shell;
    private final VBox col;
    private List<Parc.Part> all = List.of();
    private String query = "";
    private boolean lowOnly;

    StockView(AppShell shell) {
        this.shell = shell;
        col = Console.page(this);
        load();
    }

    private void load() {
        Ui.load("parts", () -> shell.gateway().parc().parts(null), list -> {
                    all = list;
                    render();
                }, err -> col.getChildren().setAll(header(), Ui.errorBanner(err, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 92), Ui.skeleton(-1, 360)));
    }

    private Node header() {
        List<Node> a = new ArrayList<>();
        if (shell.session().can(Permission.STOCK_WRITE)) a.add(Views.filled("Nouvelle pièce", Icons.PLUS, this::addPart));
        return Console.header("Magasin", "Pièces détachées et consommables de l'atelier : stock, valeur, sorties vers les véhicules et seuils d'alerte.",
                a.toArray(Node[]::new));
    }

    private void render() {
        BigDecimal value = all.stream().filter(p -> p.stockValueXaf() != null).map(Parc.Part::stockValueXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
        long low = all.stream().filter(Parc.Part::belowMin).count();
        long empty = all.stream().filter(p -> p.quantity().signum() == 0).count();
        Map<String, BigDecimal> byCat = new LinkedHashMap<>();
        for (Parc.Part p : all) if (p.stockValueXaf() != null) byCat.merge(Parc.partCategory(p.category()), p.stockValueXaf(), BigDecimal::add);
        List<Viz.Segment> segs = new ArrayList<>();
        int c = 0;
        for (var e : byCat.entrySet().stream().sorted((a, b) -> b.getValue().compareTo(a.getValue())).limit(5).toList()) {
            segs.add(new Viz.Segment(e.getKey(), e.getValue().doubleValue(), Viz.PALETTE[c++ % Viz.PALETTE.length]));
        }
        HBox strip = Console.strip(
                Console.kpi("Valeur du stock", Console.compact(value), "F CFA", null, all.size() + " références", null),
                Console.kpi("À réapprovisionner", String.valueOf(low), null, low > 0 ? Console.delta("sous le seuil", false) : Console.neutral("OK"),
                        "Stock ≤ seuil minimal", null),
                Console.kpi("En rupture", String.valueOf(empty), null, null, "Quantité nulle", null),
                Console.kpi("Répartition de la valeur", "", null, null, null, Viz.legend(segs.stream().limit(3).toList())));
        ((VBox) strip.getChildren().get(3)).getChildren().add(1, Viz.stackedBar(segs, segs.stream().mapToDouble(Viz.Segment::value).sum(), 220, 10));

        TextField search = new TextField(query);
        search.setPromptText("Référence ou désignation");
        search.setPrefWidth(280);
        search.textProperty().addListener((o, a, b) -> {
            query = b == null ? "" : b.strip().toLowerCase(Locale.FRANCE);
            renderGridOnly();
        });
        javafx.scene.control.ToggleButton lowBtn = new javafx.scene.control.ToggleButton("À réapprovisionner");
        lowBtn.getStyleClass().add("chip");
        lowBtn.setSelected(lowOnly);
        lowBtn.setOnAction(e -> {
            lowOnly = lowBtn.isSelected();
            renderGridOnly();
        });
        HBox tools = new HBox(10, search, lowBtn);
        tools.setAlignment(Pos.CENTER_LEFT);
        col.getChildren().setAll(header(), strip, tools, grid());
        Motion.stagger(col.getChildren());
    }

    private void renderGridOnly() {
        col.getChildren().set(col.getChildren().size() - 1, grid());
    }

    private Node grid() {
        double[] w = {-1, 150, 170, 120, 130, 120};
        VBox g = new VBox(Console.gridHead(new String[]{"Pièce", "Famille", "Stock", "Dernier prix", "Valeur", "Sorties 90 j"}, w));
        List<Parc.Part> list = all.stream().filter(p -> !lowOnly || p.belowMin())
                .filter(p -> query.isEmpty() || p.label().toLowerCase(Locale.FRANCE).contains(query) || p.reference().toLowerCase(Locale.FRANCE).contains(query))
                .toList();
        for (Parc.Part p : list) {
            double max = Math.max(p.minQuantity().doubleValue() * 3, p.quantity().doubleValue());
            double pct = max <= 0 ? 0 : 100 * p.quantity().doubleValue() / max;
            String tone = p.quantity().signum() == 0 ? "bad" : p.belowMin() ? "warn" : "ok";
            Label qty = Ui.label(Console.num(p.quantity()) + " " + p.unit() + (p.minQuantity().signum() > 0 ? "  /  seuil " + Console.num(p.minQuantity()) : ""),
                    "footnote");
            VBox stock = new VBox(4, qty, Console.gauge(pct, tone, 140));
            g.getChildren().add(Console.gridRow(new Node[]{
                    Console.twoLines(p.label(), p.reference() + (p.location() == null ? "" : " · " + p.location())),
                    Ui.label(Parc.partCategory(p.category()), "grid-cell"), stock,
                    Ui.label(p.lastUnitCostXaf() == null ? "—" : Console.xaf(p.lastUnitCostXaf()), "grid-cell"),
                    Ui.label(p.stockValueXaf() == null ? "—" : Console.xaf(p.stockValueXaf()), "grid-strong"),
                    Ui.label(Console.num(p.consumed90d()) + " " + p.unit(), "grid-cell")}, w, () -> open(p)));
        }
        if (list.isEmpty()) g.getChildren().add(Ui.statePanel(Icons.BOX, "Aucune pièce", "Ajoutez les références du magasin de l'atelier."));
        g.getStyleClass().add("panel");
        return g;
    }

    private void open(Parc.Part p) {
        Ui.async(() -> shell.gateway().parc().movements(p.id()), moves -> {
            List<String[]> facts = new ArrayList<>();
            facts.add(new String[]{"Référence", p.reference()});
            facts.add(new String[]{"Famille", Parc.partCategory(p.category())});
            facts.add(new String[]{"Stock", Console.num(p.quantity()) + " " + p.unit() + (p.belowMin() ? " — à réapprovisionner" : "")});
            facts.add(new String[]{"Seuil minimal", Console.num(p.minQuantity()) + " " + p.unit()});
            facts.add(new String[]{"Emplacement", p.location()});
            facts.add(new String[]{"Fournisseur", p.supplier()});
            facts.add(new String[]{"Dernier prix d'achat", p.lastUnitCostXaf() == null ? null : Console.xaf(p.lastUnitCostXaf())});
            int i = 0;
            for (Parc.Movement m : moves) {
                if (i++ >= 8) break;
                String q = (m.quantity().signum() > 0 ? "+" : "") + Console.num(m.quantity()) + " " + p.unit();
                facts.add(new String[]{kind(m.kind()) + " · " + m.at().atZone(Views.DOUALA).format(WHEN),
                        q + (m.vehicle() == null ? "" : " → " + m.vehicle()) + (m.note() == null ? "" : " · " + m.note())});
            }
            List<Button> actions = new ArrayList<>();
            if (shell.session().can(Permission.STOCK_WRITE)) {
                actions.add(btn("Entrée en stock…", "btn-filled", () -> move(p, "ENTREE")));
                actions.add(btn("Sortie vers un véhicule…", "btn-secondary", () -> move(p, "SORTIE")));
                actions.add(btn("Ajustement d'inventaire…", "btn-secondary", () -> move(p, "AJUSTEMENT")));
            }
            shell.openSheet(Views.detailSheet(shell, p.label(), moves.isEmpty() ? "Aucun mouvement." : "Derniers mouvements en bas de la fiche.",
                    facts, actions), 480);
        }, err -> shell.toasts().info("Mouvements indisponibles", err.getMessage()));
    }

    private void move(Parc.Part p, String kind) {
        Ui.async(() -> "SORTIE".equals(kind) ? shell.gateway().vehicles(null, null, 0, 500).items() : List.<Vehicle>of(), vehicles -> {
            TextField qty = FormSheet.text("Quantité (" + p.unit() + ")");
            TextField cost = FormSheet.text("Prix unitaire (F CFA)");
            if (p.lastUnitCostXaf() != null) cost.setText(p.lastUnitCostXaf().toPlainString());
            ComboBox<Vehicle> v = FormSheet.combo(vehicles);
            v.setConverter(new javafx.util.StringConverter<>() {
                @Override public String toString(Vehicle x) { return x == null ? "" : x.registration() + " · " + x.label(); }
                @Override public Vehicle fromString(String s) { return null; }
            });
            TextField note = FormSheet.text("ENTREE".equals(kind) ? "Bon de commande, facture…" : "AJUSTEMENT".equals(kind)
                    ? "Motif obligatoire (inventaire, casse…)" : "Intervention, remarque");
            FormSheet s = new FormSheet(kind(kind) + " · " + p.reference(), "Enregistrer", shell::closeSheet)
                    .intro("Stock actuel : " + Console.num(p.quantity()) + " " + p.unit()
                            + ("AJUSTEMENT".equals(kind) ? ". Quantité signée : -2 retire deux unités." : "."))
                    .field("Quantité *", qty);
            if ("ENTREE".equals(kind)) s.field("Prix unitaire *", cost);
            if ("SORTIE".equals(kind)) s.field("Véhicule *", v);
            s.field("ENTREE".equals(kind) ? "Référence d'achat" : "AJUSTEMENT".equals(kind) ? "Motif *" : "Note", note);
            s.onSubmit(() -> {
                BigDecimal q;
                String raw = qty.getText() == null ? "" : qty.getText().strip().replace(',', '.');
                try {
                    q = new BigDecimal(raw);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Quantité : nombre attendu.");
                }
                return shell.gateway().parc().move(p.id(), new Parc.MovementDraft(kind, q,
                        "ENTREE".equals(kind) ? FormSheet.dec(cost, "Prix unitaire", true) : null, null,
                        "SORTIE".equals(kind) ? FormSheet.pick(v, "Véhicule").id() : null, FormSheet.opt(note)));
            }, r -> {
                shell.closeSheet();
                shell.toasts().success(kind(kind) + " enregistrée", r.label() + " · stock " + Console.num(r.quantity()) + " " + r.unit());
                load();
            });
            shell.openSheet(s, 470);
        }, err -> shell.toasts().info("Action impossible", err.getMessage()));
    }

    private void addPart() {
        TextField ref = FormSheet.text("Ex. FH-90915");
        TextField label = FormSheet.text("Ex. filtre à huile Toyota Hilux");
        ComboBox<String> cat = FormSheet.combo(Parc.PART_CATEGORIES);
        cat.setConverter(IncidentsView.conv(Parc::partCategory));
        cat.setValue("FILTRE");
        ComboBox<String> unit = FormSheet.combo(List.of("pièce", "litre", "kit", "jeu", "mètre"));
        unit.setValue("pièce");
        TextField min = FormSheet.text("Seuil d'alerte");
        TextField loc = FormSheet.text("Ex. étagère A1");
        FormSheet s = new FormSheet("Nouvelle pièce", "Créer", shell::closeSheet)
                .row("Référence *", ref, "Famille *", cat)
                .field("Désignation *", label)
                .row("Unité", unit, "Seuil minimal", min)
                .field("Emplacement", loc)
                .footer("La quantité commence à zéro : enregistrez ensuite une entrée en stock avec son prix.");
        s.onSubmit(() -> shell.gateway().parc().addPart(new Parc.PartDraft(null, FormSheet.req(ref, "Référence"), FormSheet.req(label, "Désignation"),
                cat.getValue(), unit.getValue(), FormSheet.dec(min, "Seuil", false), FormSheet.opt(loc), null)), r -> {
            shell.closeSheet();
            shell.toasts().success("Pièce créée", r.reference() + " · " + r.label());
            load();
        });
        shell.openSheet(s, 480);
    }

    private static String kind(String k) {
        return switch (k) {
            case "ENTREE" -> "Entrée";
            case "SORTIE" -> "Sortie";
            default -> "Ajustement";
        };
    }

    private static Button btn(String t, String cls, Runnable r) {
        Button b = new Button(t);
        b.getStyleClass().add(cls);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> r.run());
        return b;
    }
}
