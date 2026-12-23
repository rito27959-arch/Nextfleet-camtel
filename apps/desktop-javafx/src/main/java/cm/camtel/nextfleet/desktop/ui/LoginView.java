package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * Écran 01 — Connexion (NF-01), direction « Haute tension » : à gauche un aplat indigo à coins asymétriques portant
 * l'affiche « Votre flotte, en un regard. » (Bricolage condensé) et le logo officiel CAMTEL ; à droite le formulaire,
 * champs étiquetés, action principale en pilule mandarine avec indicateur d'activité. Message d'échec générique et
 * secousse horizontale en cas de refus.
 */
public final class LoginView extends StackPane {

    private final TextField login = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label error = Ui.label("", "error-text");
    private final Button submit = new Button("Se connecter");
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final VBox form;

    public LoginView(FleetGateway gateway, String notice, Consumer<Session> onLogin) {
        getStyleClass().add("login-root");

        // ---- panneau de marque : aplat indigo à coins asymétriques, typographie d'affiche, réseau en mouvement
        Node wordmark = Brand.lockup("brand-wordmark-md", 30, false);
        VBox pitch = new VBox(-18, Ui.label("Votre flotte,", "login-pitch"), Ui.label("en un regard.", "login-pitch"));
        Label sub = Ui.label("Disponibilité, missions, atelier et coûts du parc automobile CAMTEL — l'essentiel, au même endroit.", "login-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(440);
        HBox chips = new HBox(8, brandChip("Suivi en mission", "chip-cream"), brandChip("Échéances", "chip-cream"),
                brandChip("Coûts", "chip-cream"));
        Label unit = Ui.label("Business Unit Transport", "login-unit");
        HBox camtel = new HBox(14, Brand.camtelLogo(44, true), unit);
        camtel.setAlignment(Pos.CENTER_LEFT);
        VBox brandContent = new VBox(22, wordmark, Ui.spacer(), pitch, sub, chips, Ui.spacer(), camtel);
        brandContent.setPadding(new Insets(44, 48, 44, 48));
        // la seule surface citron de l'écran : un disque qui déborde du coin (repère graphique, sans texte)
        javafx.scene.shape.Circle citron = new javafx.scene.shape.Circle(92);
        citron.getStyleClass().add("login-citron");
        citron.setManaged(false);
        Pane deco = new Pane(citron);
        deco.setMouseTransparent(true);
        deco.widthProperty().addListener((o, x, w) -> citron.relocate(w.doubleValue() - 130, -54));
        StackPane brandPane = new StackPane(new Trajectoire(0.46, 0.06, 0.62, 0.10, 0.70, 0.22, 0.84, 0.25, 0.92, 0.36), deco, brandContent);
        brandPane.getStyleClass().add("login-hero");
        brandPane.setPrefWidth(620);
        brandPane.setMinWidth(420);
        Ui.rounded(brandPane, 38);

        // ---- formulaire
        Label title = Ui.label("Connexion", "login-title");
        Label hint = Ui.label("Utilisez votre compte NexFleet.", "body", "muted");

        login.setPromptText("ex. a.mvondo");
        login.setAccessibleText("Identifiant");
        password.setPromptText("Votre mot de passe");
        password.setAccessibleText("Mot de passe");
        VBox fields = new VBox(12, field("Identifiant", login), field("Mot de passe", password));

        submit.getStyleClass().addAll("btn-action", "btn-large");
        submit.setGraphic(Icons.icon(Icons.ARROW_RIGHT, 18));
        submit.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        spinner.setPrefSize(18, 18);
        spinner.setMaxSize(18, 18);
        spinner.getStyleClass().add("spinner-on-action");
        error.setWrapText(true);
        error.setManaged(false);
        error.setVisible(false);

        Button forgot = new Button("Mot de passe oublié ?");
        forgot.getStyleClass().add("btn-plain");
        forgot.setOnAction(e -> AlertDialog.show(this, Ui.symbolTile(Icons.LOCK, "tile-gray"), "Mot de passe oublié",
                "Contactez l'administrateur NexFleet de votre direction : il vous remet un mot de passe provisoire, "
                        + "que vous remplacez à la première connexion.",
                List.of(AlertDialog.Action.preferred("OK", () -> { }))));

        form = new VBox(12, title, hint, gap(8), fields, error, gap(6), submit, forgot);
        form.setAlignment(Pos.CENTER_LEFT);
        if (notice != null) {
            Label n = Ui.label(notice, "footnote");
            n.setWrapText(true);
            VBox b = new VBox(n);
            b.getStyleClass().add("banner-info");
            noticeBox = b;
            form.getChildren().add(2, b);
        }
        if (gateway.isDemo()) {
            form.getChildren().add(demoAccounts());
        } else if (gateway instanceof cm.camtel.nextfleet.desktop.data.HttpFleetGateway http) {
            form.getChildren().add(3, serverRow(http));
        }
        Label sso = Ui.label(gateway.isDemo() ? "Mode démonstration : données fictives, rien n'est enregistré sur un serveur."
                : "Compte remis par l'administrateur NexFleet de votre direction.", "footnote", "muted");
        sso.setWrapText(true);
        form.getChildren().add(sso);
        form.getStyleClass().add("login-card");
        form.setMaxWidth(400);
        form.setPrefWidth(400);
        form.setMaxHeight(Region.USE_PREF_SIZE);

        javafx.scene.control.ScrollPane formScroll = new javafx.scene.control.ScrollPane(new StackPane(form));
        formScroll.setFitToWidth(true);
        formScroll.setFitToHeight(true);
        formScroll.getStyleClass().add("login-scroll");
        ((StackPane) formScroll.getContent()).setPadding(new Insets(32, 40, 32, 40));
        HBox.setHgrow(formScroll, Priority.ALWAYS);
        StackPane brandHost = new StackPane(brandPane);
        brandHost.setPadding(new Insets(16, 0, 16, 16));
        HBox split = new HBox(brandHost, formScroll);
        getChildren().add(split);

        submit.setOnAction(e -> attempt(gateway, onLogin));
        password.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) attempt(gateway, onLogin);
        });
        Motion.enter(form, Motion.FAST, 18);
        Motion.stagger(List.of(pitch, sub, chips));
        Motion.pop(citron, Motion.BASE);
        Motion.pressable(submit);
    }

    private static VBox field(String label, Node control) {
        Label l = Ui.label(label, "field-label");
        l.setLabelFor(control);
        return new VBox(6, l, control);
    }

    private static Label brandChip(String text, String cls) {
        Label l = new Label(text);
        l.getStyleClass().addAll("brand-chip", cls);
        return l;
    }

    /** Six comptes fictifs, un par profil de la matrice des habilitations ; un clic remplit le formulaire. */
    private Node demoAccounts() {
        String[][] accounts = {{"gestionnaire", "FLEET_MANAGER"}, {"conducteur", "DRIVER"}, {"maintenance", "MAINTENANCE"},
                {"controleur", "CONTROLLER"}, {"admin", "ADMIN"}, {"auditeur", "AUDITOR"}};
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        for (int i = 0; i < accounts.length; i++) {
            cm.camtel.nextfleet.domain.security.Role r = cm.camtel.nextfleet.domain.security.Role.valueOf(accounts[i][1]);
            String login = accounts[i][0];
            Label role = Ui.label(r.label, "role-label");
            Label id = Ui.label(login, "role-summary");
            role.setMinWidth(0);
            role.setWrapText(true);
            VBox text = new VBox(0, role, id);
            text.setMinWidth(0);
            HBox row = new HBox(10, RoleUi.symbol(r), text);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("demo-account");
            row.setMaxWidth(Double.MAX_VALUE);
            row.setOnMouseClicked(e -> {
                prefill(login, "demo");
                submit.requestFocus();
            });
            row.setAccessibleText("Compte de démonstration " + r.label + ", identifiant " + login);
            Motion.pressable(row);
            grid.add(row, i % 2, i / 2);
        }
        javafx.scene.layout.ColumnConstraints c = new javafx.scene.layout.ColumnConstraints();
        c.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c, c);
        Label head = Ui.label("Comptes de démonstration · mot de passe « demo »", "section-header");
        head.setPadding(new Insets(10, 0, 4, 2));
        return new VBox(4, head, grid);
    }

    /** Serveur utilisé, modifiable avant connexion ; l'adresse est vérifiée (réponse « UP ») avant d'être enregistrée. */
    private Node serverRow(cm.camtel.nextfleet.desktop.data.HttpFleetGateway http) {
        boolean unset = cm.camtel.nextfleet.desktop.data.ServerConfig.isUnset(http.base());
        Label where = Ui.label(unset ? "Aucun serveur configuré" : "Serveur : " + http.base().getHost(), "footnote", unset ? "error-text" : "muted");
        Button edit = new Button(unset ? "Configurer" : "Modifier");
        edit.getStyleClass().add("btn-plain");
        HBox line = new HBox(6, Icons.stroke(Icons.LOCK, 12, Jetons.TEXTE_2), where, Ui.spacer(), edit);
        line.setAlignment(Pos.CENTER_LEFT);
        TextField url = new TextField(unset ? "" : http.base().toString());
        url.setPromptText("https://nexfleet.camtel.cm");
        url.setAccessibleText("Adresse du serveur NexFleet");
        Button check = new Button("Vérifier et enregistrer");
        check.getStyleClass().add("btn-tinted");
        Label status = Ui.label("", "footnote", "muted");
        status.setWrapText(true);
        VBox editor = new VBox(8, url, new HBox(10, check, status));
        editor.setManaged(unset);
        editor.setVisible(unset);
        edit.setOnAction(e -> {
            editor.setManaged(!editor.isVisible());
            editor.setVisible(!editor.isVisible());
            if (editor.isVisible()) url.requestFocus();
        });
        check.setOnAction(e -> {
            java.net.URI uri;
            try {
                String raw = url.getText().strip();
                if (!raw.contains("://")) raw = "https://" + raw;
                uri = cm.camtel.nextfleet.desktop.data.HttpFleetGateway.validate(java.net.URI.create(raw));
            } catch (IllegalArgumentException ex) {
                status.setText(ex.getMessage().startsWith("HTTPS") ? "HTTPS obligatoire pour un serveur distant." : "Adresse invalide.");
                return;
            }
            java.net.URI previous = http.base();
            java.net.URI target = uri;
            check.setDisable(true);
            status.setText("Vérification…");
            Ui.async(() -> {
                http.setBase(target);
                if (!http.ping()) {
                    http.setBase(previous);
                    throw new cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException(
                            cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException.Kind.NETWORK, "Aucun serveur NexFleet ne répond à cette adresse.");
                }
                cm.camtel.nextfleet.desktop.data.ServerConfig.save(target.toString());
                return target;
            }, ok -> {
                check.setDisable(false);
                status.setText("");
                where.setText("Serveur : " + ok.getHost());
                where.getStyleClass().setAll("label", "footnote", "muted");
                edit.setText("Modifier");
                editor.setManaged(false);
                editor.setVisible(false);
                login.requestFocus();
            }, err -> {
                check.setDisable(false);
                status.setText(err.getMessage());
            });
        });
        return new VBox(6, line, editor);
    }

    private void attempt(FleetGateway gateway, Consumer<Session> onLogin) {
        clearError();
        if (gateway instanceof cm.camtel.nextfleet.desktop.data.HttpFleetGateway http
                && cm.camtel.nextfleet.desktop.data.ServerConfig.isUnset(http.base())) {
            showError("Indiquez d'abord l'adresse du serveur NexFleet (fournie par la DSIR).");
            shake(form);
            return;
        }
        if (login.getText().isBlank() || password.getText().isEmpty()) {
            showError("Renseignez l'identifiant et le mot de passe.");
            shake(form);
            return;
        }
        setBusy(true);
        String l = login.getText();
        char[] p = password.getText().toCharArray();
        Ui.async(() -> gateway.login(l, p), s -> {
            setBusy(false);
            password.clear();
            onLogin.accept(s);
        }, err -> {
            setBusy(false);
            password.clear();
            showError(err.kind() == GatewayException.Kind.NETWORK ? err.getMessage()
                    : "Identifiant ou mot de passe incorrect.");
            shake(form);
            password.requestFocus();
        });
    }

    public void prefill(String user, String pass) {
        login.setText(user);
        password.setText(pass);
    }

    public void submitForTest() {
        submit.fire();
    }

    /** Pour la recette visuelle : ouvre l'alerte « Mot de passe oublié ». */
    public void forgotForTest() {
        form.getChildren().stream().filter(n -> n instanceof Button b && b.getText().startsWith("Mot de passe"))
                .findFirst().ifPresent(n -> ((Button) n).fire());
    }

    private static void shake(Node n) {
        if (Motion.isReduced()) return;
        javafx.animation.Timeline t = new javafx.animation.Timeline();
        double[] xs = {0, -10, 9, -7, 5, -3, 0};
        for (int i = 0; i < xs.length; i++) {
            t.getKeyFrames().add(new javafx.animation.KeyFrame(javafx.util.Duration.millis(i * 55),
                    new javafx.animation.KeyValue(n.translateXProperty(), xs[i], Motion.EASE_IN_OUT)));
        }
        t.play();
    }

    private void setBusy(boolean busy) {
        submit.setDisable(busy);
        submit.setText(busy ? "Connexion…" : "Se connecter");
        submit.setGraphic(busy ? spinner : Icons.icon(Icons.ARROW_RIGHT, 18));
        login.setDisable(busy);
        password.setDisable(busy);
    }

    private VBox noticeBox;

    private void showError(String m) {
        // un seul message à la fois : l'erreur remplace l'avis d'expiration de session
        if (noticeBox != null) form.getChildren().remove(noticeBox);
        error.setText(m);
        error.setManaged(true);
        error.setVisible(true);
        error.setAccessibleText("Erreur : " + m);
    }

    private void clearError() {
        error.setText("");
        error.setManaged(false);
        error.setVisible(false);
    }

    private static Region gap(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        return r;
    }
}
