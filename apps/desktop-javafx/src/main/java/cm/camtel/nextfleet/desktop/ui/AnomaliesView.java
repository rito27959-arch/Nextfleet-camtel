package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Ops;
import cm.camtel.nextfleet.domain.security.Permission;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Écarts détectés par les règles (NF-44) : consultation (anomaly:read) et instruction motivée (anomaly:review).
 * Aucun statut « fraude » : chaque passage est une décision humaine avec motif, conservée dans l'historique.
 * Routes : GET /api/v1/anomalies, POST /api/v1/anomalies/{id}/review.
 */
final class AnomaliesView extends ScrollPane {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.FRANCE);
    private static final ZoneId DLA = ZoneId.of("Africa/Douala");

    private final AppShell shell;
    private final VBox col;
    private List<Ops.Anomaly> all = List.of();
    private String filter;   // null = à instruire (À vérifier + En analyse) ; "*" = tous ; sinon un statut

    AnomaliesView(AppShell shell) {
        this.shell = shell;
        col = Views.page(this);
        load();
    }

    private void load() {
        Ui.load("anomalies", () -> shell.gateway().anomalies(null), l -> {
            all = l;
            render();
        }, e -> col.getChildren().setAll(header(), Ui.errorBanner(e, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 120), Ui.skeleton(-1, 320)));
    }

    private Node header() {
        return Views.header("Écarts", "Écarts détectés par les règles sur le carburant, le kilométrage et les trajets. "
                + "Chaque conclusion est une décision humaine motivée, conservée dans l'historique.");
    }

    private long count(String... st) {
        return all.stream().filter(a -> List.of(st).contains(a.status())).count();
    }

    private void render() {
        HBox tiles = Views.tiles(
                tile(count("A_VERIFIER"), "À vérifier", "summary-soon", "A_VERIFIER"),
                tile(count("EN_ANALYSE"), "En analyse", "summary-soon", "EN_ANALYSE"),
                tile(count("ANOMALIE_CONFIRMEE"), "Écarts confirmés", "summary-expire", "ANOMALIE_CONFIRMEE"),
                tile(count("JUSTIFIE", "ERREUR_CORRIGEE"), "Clos (justifiés ou corrigés)", "summary-ok", "CLOS"));
        List<Ops.Anomaly> shown = all.stream().filter(a -> filter == null ? (a.status().equals("A_VERIFIER") || a.status().equals("EN_ANALYSE"))
                : filter.equals("*") || (filter.equals("CLOS") ? a.status().equals("JUSTIFIE") || a.status().equals("ERREUR_CORRIGEE")
                : filter.equals(a.status()))).toList();
        Controls.Segmented seg = new Controls.Segmented(List.of("À instruire", "Tous · " + all.size()), "*".equals(filter) ? 1 : 0, i -> {
            filter = i == 1 ? "*" : null;
            render();
        });
        Node body;
        if (shown.isEmpty()) {
            body = Ui.statePanel(Icons.CHECK, filter == null ? "Aucun écart à instruire" : "Aucun écart",
                    filter == null ? "Les écarts détectés par les règles apparaîtront ici." : "Aucun écart dans cet état.");
        } else {
            List<Node> rows = new ArrayList<>();
            for (Ops.Anomaly a : shown) rows.add(row(a));
            body = Ui.insetGroup((filter == null ? "À instruire" : "Écarts") + " · " + shown.size(), rows,
                    "Qualité des données : FIABLE, PARTIELLE ou INSUFFISANTE — un écart sur une donnée partielle se vérifie avant toute conclusion.");
        }
        col.getChildren().setAll(header(), tiles, seg, body);
        Motion.stagger(col.getChildren());
    }

    private Node tile(long n, String caption, String cls, String status) {
        VBox t = Views.tile(String.valueOf(n), caption, cls);
        t.getStyleClass().add("clickable-tile");
        boolean on = status.equals(filter);
        if (on) t.getStyleClass().add("tile-selected");
        t.setOnMouseClicked(e -> {
            filter = on ? null : status;
            render();
        });
        return t;
    }

    private Node row(Ops.Anomaly a) {
        Region shape = Jetons.forme(Ops.anomalyTone(a.status()), 14);
        Label title = Ui.label(a.summary(), "row-title");
        title.setWrapText(true);
        title.setMinWidth(0);
        String sub = String.join("  ·  ", List.of(a.registration() == null ? "Sans véhicule" : a.registration(), rule(a),
                "détecté le " + WHEN.format(a.detectedAt().atZone(DLA)),
                a.assignedTo() == null ? "non attribué" : "suivi par " + a.assignedTo()));
        Label s = Ui.label(sub, "footnote", "muted");
        s.setWrapText(true);
        s.setMinWidth(0);
        VBox text = new VBox(3, title, s);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label pill = Jetons.puce(Ops.anomalyStatus(a.status()), Ops.anomalyTone(a.status()));
        HBox r = new HBox(14, shape, text, pill);
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().addAll("list-row", "clickable-row");
        r.setOnMouseClicked(e -> open(a));
        r.setAccessibleText(Ops.anomalyStatus(a.status()) + " : " + a.summary());
        return r;
    }

    private static String rule(Ops.Anomaly a) {
        return "règle " + a.ruleId() + " v" + a.ruleVersion() + " · gravité " + a.severity().toLowerCase(Locale.FRANCE);
    }

    /** Fiche : faits, éléments de preuve, historique, et les seuls passages permis par le serveur. */
    private void open(Ops.Anomaly a) {
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{"Statut", Ops.anomalyStatus(a.status())});
        facts.add(new String[]{"Véhicule", a.registration()});
        facts.add(new String[]{"Règle", a.ruleId() + " (version " + a.ruleVersion() + ")"});
        facts.add(new String[]{"Gravité", a.severity()});
        facts.add(new String[]{"Qualité des données", a.dataQuality()});
        facts.add(new String[]{"Détecté le", WHEN.format(a.detectedAt().atZone(DLA))});
        facts.add(new String[]{"Suivi par", a.assignedTo()});
        facts.add(new String[]{"Éléments", a.evidence()});
        for (Ops.AnomalyReview r : a.reviews()) {
            facts.add(new String[]{WHEN.format(r.at().atZone(DLA)) + " · " + r.reviewer(),
                    Ops.anomalyStatus(r.fromStatus()) + " → " + Ops.anomalyStatus(r.toStatus()) + " : " + r.comment()});
        }
        List<Button> actions = new ArrayList<>();
        if (shell.session().can(Permission.ANOMALY_REVIEW)) {
            for (String to : Ops.ANOMALY_NEXT.getOrDefault(a.status(), List.of())) {
                Button b = new Button(Ops.anomalyVerb(to));
                b.getStyleClass().add(to.equals("ANOMALIE_CONFIRMEE") ? "btn-destructive" : "btn-secondary");
                b.setMaxWidth(Double.MAX_VALUE);
                b.setOnAction(e -> review(a, to));
                actions.add(b);
            }
        }
        shell.openSheet(Views.detailSheet(shell, a.summary(), shell.session().can(Permission.ANOMALY_REVIEW)
                ? "Choisissez la suite à donner ; un motif est demandé et conservé." : "Consultation seule : l'instruction est réservée au contrôle.",
                facts, actions), 460);
    }

    private void review(Ops.Anomaly a, String to) {
        TextArea why = FormSheet.area("Ex. relevé photo du compteur reçu, écart expliqué par une erreur de saisie.");
        FormSheet f = new FormSheet(Ops.anomalyVerb(to), "Enregistrer", shell::closeSheet)
                .intro(a.summary() + " — passage « " + Ops.anomalyStatus(a.status()) + " » → « " + Ops.anomalyStatus(to) + " ».")
                .field("Motif * (5 caractères au moins)", why);
        if (to.equals("ANOMALIE_CONFIRMEE")) f.destructive();
        f.onSubmit(() -> {
            String c = why.getText() == null ? "" : why.getText().strip();
            if (c.length() < 5) throw new cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException(
                    cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException.Kind.VALIDATION, "Indiquez un motif d'au moins 5 caractères.");
            shell.gateway().reviewAnomaly(a.id(), to, c);
            return to;
        }, st -> {
            shell.closeSheet();
            shell.toasts().success("Écart instruit", (a.registration() == null ? "" : a.registration() + " · ") + Ops.anomalyStatus(st));
            cm.camtel.nextfleet.desktop.data.ViewCache.invalidate();
            load();
        });
        shell.openSheet(f, 460);
    }

    /** Recette : ouvre le premier écart affiché. */
    void openFirstForTest() {
        all.stream().filter(a -> a.status().equals("A_VERIFIER")).findFirst().or(() -> all.stream().findFirst()).ifPresent(this::open);
    }
}
