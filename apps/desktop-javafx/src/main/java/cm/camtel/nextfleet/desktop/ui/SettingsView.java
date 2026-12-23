package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.Models.NotificationKind;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Réglages — listes groupées inset à la manière de Réglages iOS : tuiles colorées, interrupteurs, contrôle segmenté,
 * valeurs secondaires alignées à droite, en-têtes et pieds de groupe explicatifs.
 * Seules des préférences d'interface sont modifiables ici ; les paramètres métier (NF-03) arrivent au lot 2.
 */
public final class SettingsView extends ScrollPane {

    public SettingsView(FleetGateway gateway, Session session, AppShell shell) {
        setFitToWidth(true);
        VBox col = new VBox(26);

        // ---- Compte : tuile indigo (avatar, nom, profil) et déconnexion
        cm.camtel.nextfleet.domain.security.Role primary = session.primaryRole();
        String role = primary == null ? "—" : primary.label;
        StackPane avatar = Ui.avatar(AppShell.initials(session.displayName()), 1);
        VBox who = new VBox(2, Ui.label(session.displayName(), "title2"), Ui.label(role + " · " + session.login(), "tile-caption"));
        HBox head = new HBox(16, avatar, who, Ui.spacer());
        head.setAlignment(Pos.CENTER_LEFT);
        Button out = new Button("Se déconnecter");
        out.getStyleClass().add("btn-on-dark");
        out.setOnAction(e -> shell.confirmLogout());
        head.getChildren().add(out);
        if (!gateway.isDemo()) {
            Button pwd = new Button("Mot de passe", Icons.icon(Icons.KEY, 16));
            pwd.getStyleClass().add("btn-glass");
            pwd.setOnAction(e -> passwordSheet(shell));
            head.getChildren().add(1 + head.getChildren().indexOf(who) + 1, pwd);
        }
        VBox account = new VBox(head);
        account.getStyleClass().addAll("nf-tile", "nf-tile-indigo");
        col.getChildren().add(account);

        // ---- Apparence : thème Auto (selon l'heure) / Clair / Sombre, réduction des animations
        List<Theme.Mode> modes = List.of(Theme.Mode.AUTO, Theme.Mode.CLAIR, Theme.Mode.SOMBRE);
        Controls.Segmented theme = new Controls.Segmented(modes.stream().map(m -> m.label).toList(),
                modes.indexOf(shell.theme().mode()), i -> shell.theme().setMode(modes.get(i)));
        // le thème peut changer ailleurs (bouton de la barre, mode Auto) : le contrôle suit
        javafx.collections.ListChangeListener<String> follow = ch -> theme.reflect(modes.indexOf(shell.theme().mode()));
        sceneProperty().addListener((o, a, sc) -> {
            if (a != null && a.getRoot() != null) a.getRoot().getStyleClass().removeListener(follow);
            if (sc != null && sc.getRoot() != null) sc.getRoot().getStyleClass().addListener(follow);
        });
        Controls.Switch motion = new Controls.Switch(Motion.isReduced(), "Réduire les animations", Motion::setReduced);
        col.getChildren().add(Ui.insetGroup("Apparence", List.of(
                Ui.listRow(Ui.symbolTile(Icons.MOON, "tile-indigo"), "Thème", null, theme, null),
                Ui.listRow(Ui.symbolTile(Icons.MOTION, "tile-rose"), "Réduire les animations", null, motion, null)),
                "Auto : clair de 6 h à 18 h 30 (heure de Douala), sombre ensuite ; le choix est retenu sur ce poste. "
                        + "Avec la réduction des animations, chaque écran s'affiche directement dans son état final."));

        // ---- Notifications
        col.getChildren().add(Ui.insetGroup("Notifications", List.of(
                notifRow(NotificationKind.ECHEANCE, "Échéances", Icons.CALENDAR, "tile-orange"),
                notifRow(NotificationKind.ENTRETIEN, "Entretiens", Icons.WRENCH, "tile-red"),
                notifRow(NotificationKind.CARBURANT, "Carburant", Icons.FUEL, "tile-blue"),
                Ui.listRow(Ui.symbolTile(Icons.BELL, "tile-gray"), "Seuil d'alerte des échéances", "30 jours", null, null)),
                "Le seuil de 30 jours reprend l'ancien NexFleet ; il reste à approuver par le métier (NF-11). "
                        + "Les notifications ne contiennent aucune donnée personnelle sensible."));

        // ---- Vos droits : puces compactes (le serveur revérifie chaque action)
        if (primary != null) {
            javafx.scene.layout.FlowPane perms = new javafx.scene.layout.FlowPane(8, 8);
            for (cm.camtel.nextfleet.domain.security.Permission p : session.permissions()) {
                Label l = Jetons.puce(p.label, "ok");
                perms.getChildren().add(l);
            }
            HBox roleRow = new HBox(12, RoleUi.symbol(primary), Ui.label(primary.label, "title3"));
            roleRow.setAlignment(Pos.CENTER_LEFT);
            VBox rights = new VBox(14, roleRow, perms);
            rights.getStyleClass().add("card");
            Label foot = Ui.label(primary.summary + " Le serveur vérifie chaque action, quel que soit l'affichage.", "section-footer");
            foot.setWrapText(true);
            col.getChildren().add(new VBox(Ui.label("Vos droits", "section-header"), rights, foot));
        }

        // ---- Données et à propos
        col.getChildren().add(Ui.insetGroup("Données", List.of(
                Ui.listRow(Ui.symbolTile(Icons.SHIELD, gateway.isDemo() ? "tile-orange" : "tile-green"), "Environnement",
                        gateway.isDemo() ? "Démonstration (données fictives)" : "Serveur NexFleet", null, null),
                Ui.listRow(Ui.symbolTile(Icons.LOCK, "tile-navy"), "Serveur",
                        gateway instanceof cm.camtel.nextfleet.desktop.data.HttpFleetGateway h ? h.base().getHost() : "Aucun (données locales)", null, null)),
                gateway.isDemo() ? "Données fictives, refusées en production (NF-04)." : null));
        HBox about = new HBox(16, Brand.camtelLogo(44, true), new VBox(2, Brand.lockup("brand-wordmark-sm", 28, true),
                Ui.label("Version " + cm.camtel.nextfleet.desktop.AppVersion.CURRENT + " · Cahier des charges V4.0 · polices Inter et Bricolage Grotesque (SIL OFL 1.1)",
                        "footnote", "muted")));
        about.setAlignment(Pos.CENTER_LEFT);
        about.getStyleClass().add("card");
        col.getChildren().add(new VBox(Ui.label("À propos", "section-header"), about));

        VBox content = new VBox(18, Ui.label("Réglages", "large-title"), col);
        content.getStyleClass().add("content");
        content.setMaxWidth(820);
        StackPane center = new StackPane(content);
        center.setAlignment(Pos.TOP_CENTER);
        setContent(center);
        Motion.stagger(col.getChildren());
    }

    /** Changement de mot de passe en libre-service ; les autres sessions de l'utilisateur sont fermées par le serveur. */
    private static void passwordSheet(AppShell shell) {
        javafx.scene.control.PasswordField current = new javafx.scene.control.PasswordField();
        javafx.scene.control.PasswordField next = new javafx.scene.control.PasswordField();
        javafx.scene.control.PasswordField confirm = new javafx.scene.control.PasswordField();
        FormSheet f = new FormSheet("Mot de passe", "Enregistrer", shell::closeSheet)
                .intro("12 caractères au moins, lettres et chiffres ou symboles. Vos autres sessions ouvertes seront fermées.")
                .field("Mot de passe actuel *", current).field("Nouveau mot de passe *", next).field("Confirmation *", confirm);
        f.onSubmit(() -> {
            if (!next.getText().equals(confirm.getText())) throw new IllegalArgumentException("Les deux saisies du nouveau mot de passe diffèrent.");
            if (next.getText().length() < 12) throw new IllegalArgumentException("Le nouveau mot de passe doit contenir au moins 12 caractères.");
            shell.gateway().changePassword(current.getText().toCharArray(), next.getText().toCharArray());
            return true;
        }, ok -> {
            shell.closeSheet();
            shell.toasts().success("Mot de passe modifié", "Utilisez-le dès votre prochaine connexion.");
        });
        shell.openSheet(f, 420);
    }

    private static Node notifRow(NotificationKind k, String title, String icon, String tile) {
        Controls.Switch sw = new Controls.Switch(Preferences.notificationsEnabled(k), "Notifications " + title,
                on -> Preferences.setNotificationsEnabled(k, on));
        return Ui.listRow(Ui.symbolTile(icon, tile), title, null, sw, null);
    }
}
