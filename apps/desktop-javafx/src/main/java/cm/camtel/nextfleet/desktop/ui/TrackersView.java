package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.Ops;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Supervision des émetteurs GPS (téléphones de mission, boîtiers) et du temps réel : dernier point accepté, état vu
 * par Traccar. Aucune position n'est affichée ici. Routes : GET /api/v1/fleet/trackers, GET /api/v1/fleet/live/status.
 */
final class TrackersView extends ScrollPane {

    private final AppShell shell;
    private final VBox col;

    TrackersView(AppShell shell) {
        this.shell = shell;
        col = Views.page(this);
        load();
    }

    private void load() {
        Ui.load("trackers", Ui.all(() -> shell.gateway().trackers(), () -> shell.gateway().liveStatus()), r -> {
            @SuppressWarnings("unchecked") List<Ops.Tracker> l = (List<Ops.Tracker>) r[0];
            render(l, (Ops.LiveStatus) r[1]);
        }, e -> col.getChildren().setAll(header(), Ui.errorBanner(e, this::load)),
                () -> col.getChildren().setAll(header(), Ui.skeleton(-1, 120), Ui.skeleton(-1, 320)));
    }

    private Node header() {
        return Views.header("Émetteurs GPS", "Téléphones de mission et boîtiers : dernier point reçu et état du relais. "
                + "Un émetteur ne transmet que pendant une mission autorisée.");
    }

    private void render(List<Ops.Tracker> list, Ops.LiveStatus st) {
        Instant now = Instant.now();
        long live = list.stream().filter(t -> !t.disabled() && t.lastAcceptedAt() != null
                && Duration.between(t.lastAcceptedAt(), now).getSeconds() <= st.liveThresholdSeconds()).count();
        long off = list.stream().filter(Ops.Tracker::disabled).count();
        HBox tiles = Views.tiles(
                Views.tile(String.valueOf(live), "Transmettent (moins de " + st.liveThresholdSeconds() / 60 + " min)", "summary-ok"),
                Views.tile(String.valueOf(list.size() - live - off), "Silencieux (hors mission ou sans réseau)", "summary-ok"),
                Views.tile(String.valueOf(off), "Désactivés", "summary-ok"),
                Views.tile(String.valueOf(st.liveClients()), "Écrans connectés au temps réel", "summary-ok"));
        List<Node> chips = new ArrayList<>(List.of(
                Jetons.puce(st.databaseFeed() ? "Flux de positions actif" : "Flux de positions interrompu", st.databaseFeed() ? "ok" : "danger"),
                Jetons.puce(st.traccarConfigured() ? "Relais Traccar configuré" : "Relais Traccar non configuré", st.traccarConfigured() ? "ok" : "neutral")));
        HBox state = new HBox(8);
        state.getChildren().setAll(chips);
        List<Node> rows = new ArrayList<>();
        for (Ops.Tracker t : list) rows.add(row(t, now, st.liveThresholdSeconds()));
        Node body = list.isEmpty() ? Ui.statePanel(Icons.LOCATION, "Aucun émetteur enregistré", "Les téléphones de mission s'enregistrent à leur premier démarrage de mission.")
                : Ui.insetGroup("Émetteurs · " + list.size(), rows, "Les positions restent dans le suivi en direct, limitées aux missions autorisées.");
        col.getChildren().setAll(header(), tiles, state, body);
        Motion.stagger(col.getChildren());
    }

    private Node row(Ops.Tracker t, Instant now, int threshold) {
        boolean recent = t.lastAcceptedAt() != null && Duration.between(t.lastAcceptedAt(), now).getSeconds() <= threshold;
        String tone = t.disabled() ? "neutral" : recent ? "ok" : "warning";
        String stateLabel = t.disabled() ? "Désactivé" : recent ? "Transmet" : "Silencieux";
        Label title = Ui.label(t.label() + "  ·  " + t.uniqueId(), "row-title");
        title.setMinWidth(0);
        String last = t.lastAcceptedAt() == null ? "aucun point reçu" : "dernier point " + Ui.relativeTime(t.lastAcceptedAt(), now);
        Label sub = Ui.label(String.join("  ·  ", List.of("PHONE".equals(t.kind()) ? "Téléphone" : "Boîtier",
                t.registration() == null ? "sans véhicule attitré" : t.registration(), last,
                t.traccarStatus() == null ? "état Traccar inconnu" : "Traccar : " + t.traccarStatus())), "footnote", "muted");
        sub.setWrapText(true);
        sub.setMinWidth(0);
        VBox text = new VBox(3, title, sub);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox r = new HBox(14, Jetons.forme(tone, 14), text, Jetons.puce(stateLabel, tone));
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("list-row");
        return r;
    }
}
