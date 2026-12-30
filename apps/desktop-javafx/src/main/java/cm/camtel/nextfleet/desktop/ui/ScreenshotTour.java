package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.NextfleetDesktopApp;
import cm.camtel.nextfleet.desktop.data.DemoFleetGateway;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * Parcours automatique de recette visuelle (REC-11, REC-UX-01) : enchaîne les écrans réellement exécutés,
 * enregistre des captures 1440×900 et des GIF des animations. Aucun écran n'est fabriqué pour la capture.
 */
public final class ScreenshotTour {

    private final NextfleetDesktopApp app;
    private final Path dir;
    private final Deque<Consumer<Runnable>> steps = new ArrayDeque<>();

    public ScreenshotTour(NextfleetDesktopApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    /**
     * Parcours de recette « Haute tension » : chaque écran refait est capturé en clair PUIS en sombre
     * ({@code NN-ecran-clair.png}, {@code NN-ecran-sombre.png}). {@code lot} : « accueil » (lancement, connexion,
     * accueil), « ecrans » (rubriques du gestionnaire), « profils » (autres profils, dialogues), sinon tout.
     */
    public void start(String lot) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        boolean all = lot == null || lot.isBlank() || "tout".equals(lot);
        add(() -> { });
        if (all || "accueil".equals(lot)) accueil();
        if (all || "ecrans".equals(lot)) ecrans();
        if (all || "profils".equals(lot)) profils();
        // lots de la CI (job DEB) : 4x gestion de parc dans le parcours complet ; 2x carte 3D (Chromium intégré) à part
        if (all || "lot3".equals(lot)) lot3();
        if ("lot2".equals(lot)) lot2();
        add(Platform::exit);
        next();
    }

    /** Ancien point d'entrée : parcours complet. */
    public void start() {
        start(null);
    }

    private void accueil() {
        add(() -> app.scene().setRoot(Splash.create(() -> { })));
        pause(300);
        add(() -> shot("00-lancement"));
        add(() -> app.showLogin(null));
        both("01-connexion", () -> { });
        add(() -> ((LoginView) app.scene().getRoot()).forgotForTest());
        add(() -> shot("01b-connexion-mot-de-passe-oublie-clair"));
        add(() -> app.showLogin("Votre session a expiré. Reconnectez-vous pour continuer."));
        add(() -> {
            LoginView v = (LoginView) app.scene().getRoot();
            v.prefill("gestionnaire", "faux");
            v.submitForTest();
        });
        add(() -> shot("01c-connexion-refusee-clair"));
        add(() -> app.showLogin(null));
        add(() -> login("gestionnaire"));
        pause(600);
        both("02-accueil", () -> shell().show(AppShell.Section.OVERVIEW));
    }

    private void ecrans() {
        if (!(app.scene().getRoot() instanceof AppShell)) {
            add(() -> app.showLogin(null));
            add(() -> login("gestionnaire"));
        }
        both("03-carte-suivi", () -> {
            FleetTrackingView.setPrefer3d(false);
            shell().show(AppShell.Section.TRACKING);
        });
        both("04-missions", () -> shell().show(AppShell.Section.MISSIONS));
        both("05-planning-reservations", () -> shell().show(AppShell.Section.BOOKINGS));
        add(() -> find(ReservationsView.class).newForTest());
        add(() -> shot("05b-planning-nouvelle-reservation-clair"));
        add(app::toggleTheme);
        add(() -> shot("05b-planning-nouvelle-reservation-sombre"));
        add(app::toggleTheme);
        add(() -> shell().closeSheet());
        both("06-echeances", () -> shell().show(AppShell.Section.DUE));
        both("07-parc-vehicules", () -> shell().show(AppShell.Section.VEHICLES));
        add(() -> find(VehiclesView.class).selectFirstForTest());
        pause(2600);   // la fiche charge quatre listes (latence de démonstration)
        add(() -> shot("07b-parc-fiche-vehicule-clair"));
        add(app::toggleTheme);
        add(() -> shot("07b-parc-fiche-vehicule-sombre"));
        add(app::toggleTheme);
        // bas de la fiche : consommation plein-à-plein et pneumatiques
        add(() -> find(Vehicle360View.class).setVvalue(1));
        pause(900);
        add(() -> shot("07d-parc-fiche-consommation-pneus-clair"));
        add(app::toggleTheme);
        add(() -> shot("07d-parc-fiche-consommation-pneus-sombre"));
        add(app::toggleTheme);
        add(() -> shell().show(AppShell.Section.VEHICLES));
        add(() -> find(VehiclesView.class).openFormForTest());
        add(() -> find(VehicleFormView.class).fillInvalidForTest());
        add(() -> shot("07c-parc-formulaire-vehicule-clair"));
        add(() -> shell().closeSheet());
        both("08-parc-conducteurs", () -> shell().show(AppShell.Section.DRIVERS));
        both("09-parc-carburant", () -> shell().show(AppShell.Section.FUEL));
        both("10-parc-sinistres", () -> shell().show(AppShell.Section.INCIDENTS));
        add(() -> find(IncidentsView.class).openFirstForTest());
        add(() -> shot("10b-parc-sinistre-detail-clair"));
        add(app::toggleTheme);
        add(() -> shot("10b-parc-sinistre-detail-sombre"));
        add(app::toggleTheme);
        add(() -> shell().closeSheet());
        both("11-parc-amendes", () -> shell().show(AppShell.Section.FINES));
        both("12-atelier-entretiens", () -> shell().show(AppShell.Section.MAINTENANCE));
        both("13-atelier-preventif", () -> shell().show(AppShell.Section.PREVENTIVE));
        both("14-atelier-vidanges", () -> shell().show(AppShell.Section.OIL));
        both("15-atelier-magasin", () -> shell().show(AppShell.Section.STOCK));
        both("16-analyses", () -> shell().show(AppShell.Section.ANALYTICS));
        add(() -> find(AnalyticsView.class).tab(1));
        pause(1200);   // les compteurs (odomètres) finissent de rouler
        add(() -> shot("16b-analyses-cout-complet-clair"));
        add(app::toggleTheme);
        add(() -> shot("16b-analyses-cout-complet-sombre"));
        add(app::toggleTheme);
        // consommation et santé de la flotte (déplacées de l'ancien tableau de bord vers Analyses)
        add(() -> find(AnalyticsView.class).tab(4));
        pause(900);
        both("16c-analyses-consommation", () -> { });
        add(() -> find(AnalyticsView.class).tab(0));
        pause(1500);
        add(() -> find(AnalyticsView.class).setVvalue(0.42));
        pause(500);
        both("16d-analyses-sante-flotte", () -> { });
        both("17-couts", () -> shell().show(AppShell.Section.COSTS));
        both("18-rapports", () -> shell().show(AppShell.Section.REPORTS));
        both("19-messages", () -> shell().show(AppShell.Section.MESSAGES));
        both("20-assistant", () -> shell().show(AppShell.Section.ASSISTANT));
        add(() -> find(AssistantView.class).askForTest("Coût des véhicules CE 3205 KJ, LT 5520 CE et CE 4401 LT ce mois-ci ?"));
        add(() -> shot("20b-assistant-reponse-clair"));
        both("21-reglages", () -> shell().show(AppShell.Section.SETTINGS));
        both("21b-reglages-emetteurs-gps", () -> shell().show(AppShell.Section.TRACKERS));
        add(() -> shell().openSearch("lt"));
        add(() -> shot("22-recherche-ctrl-k-clair"));
        add(app::toggleTheme);
        add(() -> shot("22-recherche-ctrl-k-sombre"));
        add(app::toggleTheme);
        add(() -> shell().closeSearch());
        add(() -> shell().openNotificationCenter());
        add(() -> shot("23-notifications-clair"));
        add(app::toggleTheme);
        add(() -> shot("23-notifications-sombre"));
        add(app::toggleTheme);
        add(() -> shell().closeSheet());
        add(() -> shell().confirmLogout());
        add(() -> shot("24-dialogue-deconnexion-clair"));
        add(app::toggleTheme);
        add(() -> shot("24-dialogue-deconnexion-sombre"));
        add(app::toggleTheme);
        add(() -> app.scene().getRoot().lookupAll(".alert-button").stream().findFirst()
                .ifPresent(b -> ((javafx.scene.control.Button) b).fire()));
        add(() -> shell().toasts().success("Réservation validée", "LT 5520 CE · remise des clés demain 07:30 (fictif)."));
        pause(200);
        add(() -> shot("25-toast-clair"));
        // hors ligne avec des données affichées : elles restent, grisées, sous un bandeau daté (revue DA §4.5)
        add(() -> shell().show(AppShell.Section.VEHICLES));
        pause(900);
        add(() -> ((DemoFleetGateway) app.gateway()).setNetworkDown(true));
        both("26-etat-hors-ligne-donnees-perimees", () -> find(VehiclesView.class).reloadForTest());
        // hors ligne sans aucune donnée (premier chargement) : composition illustrée
        add(() -> cm.camtel.nextfleet.desktop.data.ViewCache.invalidate());
        both("26b-etat-hors-ligne", () -> shell().show(AppShell.Section.VEHICLES));
        add(() -> ((DemoFleetGateway) app.gateway()).setNetworkDown(false));
        // états illustrés : recherche sans résultat, liste vide
        both("27-etat-recherche-sans-resultat", () -> shell().openVehicles("ZZ 0000 ZZ (fictif)"));
        add(() -> shell().openVehicles(null));
        pause(800);
        both("28-etat-liste-vide", () -> find(VehiclesView.class).filterForTest(cm.camtel.nextfleet.desktop.data.Models.VehicleStatus.ARCHIVED));
    }

    /**
     * Lot 2 (CI, poste avec Chromium intégré) : missions et carte en direct, carte 3D si disponible, messagerie,
     * assistant et profils. Captures numérotées 2x, attendues par la CI dans deb-shots2/.
     */
    private void lot2() {
        add(() -> app.showLogin(null));
        add(() -> shot("20-connexion-six-profils"));
        add(() -> login("gestionnaire"));
        record("anim-07-trace-mission-en-direct", () -> shell().show(AppShell.Section.MISSIONS), 28, 50);
        pause(600);
        add(() -> shot("21-missions-carte-en-direct"));
        add(() -> find(MissionsView.class).selectReference("MIS-2026-012"));
        add(() -> shot("21b-mission-terminee"));
        add(() -> { var n = app.scene().getRoot().lookup(".map-card"); if (n instanceof TrackMap t) t.seek(0.55); });
        add(() -> shot("21e-relecture-trajet"));
        add(() -> find(MissionsView.class).selectReference("MIS-2026-014"));
        add(app::toggleTheme);
        add(() -> shot("21c-missions-sombre"));
        add(app::toggleTheme);
        add(() -> FleetTrackingView.setPrefer3d(false));
        add(() -> shell().show(AppShell.Section.TRACKING));
        pause(800);
        add(() -> shot("21d-suivi-gps-flotte"));
        // carte 3D : seulement si disponible sur ce poste ; tuiles et relief chargés par le réseau
        add(() -> FleetTrackingView.setPrefer3d(true));
        add(() -> shell().show(AppShell.Section.TRACKING));
        pause(25_000);
        add(() -> { if (FleetTrackingView.has3d(app.scene().getRoot())) shot("21f-suivi-gps-3d"); });
        add(app::toggleTheme);
        pause(8_000);   // le style sombre recharge le fond
        add(() -> { if (FleetTrackingView.has3d(app.scene().getRoot())) shot("21f-suivi-gps-3d-sombre"); });
        add(app::toggleTheme);
        pause(6_000);
        add(() -> find(FleetTrackingView.class).flyToFirstForTest());
        waitFor3dIdle(45_000);   // vol de 3,2 s puis chargement des tuiles et du relief au point d'arrivée
        add(() -> { if (FleetTrackingView.has3d(app.scene().getRoot())) shot("21g-suivi-gps-3d-vehicule"); });
        add(() -> FleetTrackingView.setPrefer3d(false));
        add(() -> shell().show(AppShell.Section.CATALOGUE));
        pause(800);
        add(() -> shot("23-catalogue-3d"));
        add(() -> shell().show(AppShell.Section.MESSAGES));
        add(() -> shot("22-messages"));
        add(() -> find(MessagesView.class).typeAndSendForTest("Bien noté, merci Alain. Bonne fin de route."));
        add(() -> shot("22b-message-envoye"));
        add(() -> ((DemoFleetGateway) app.gateway()).setNetworkDown(true));
        add(() -> find(MessagesView.class).typeAndSendForTest("Peux-tu m'appeler à l'arrivée ?"));
        add(() -> shot("22c-message-non-envoye"));
        add(() -> ((DemoFleetGateway) app.gateway()).setNetworkDown(false));
        add(app::toggleTheme);
        add(() -> shot("22d-messages-sombre"));
        add(app::toggleTheme);
        add(() -> shell().show(AppShell.Section.ASSISTANT));
        add(() -> shot("23-assistant"));
        add(() -> find(AssistantView.class).askForTest("Coût des véhicules CE 3205 KJ, LT 5520 CE et CE 4401 LT ce mois-ci ?"));
        add(() -> find(AssistantView.class).openSourcesForTest());
        add(() -> shot("23b-assistant-reponse-sources"));
        add(() -> find(AssistantView.class).askForTest("Supprime le véhicule CE 3205 KJ"));
        add(() -> shot("23c-assistant-refus-ecriture"));
        add(() -> app.showLogin(null));
        add(() -> login("conducteur"));
        add(() -> shot("24-conducteur-mes-missions"));
        record("anim-08-alerte-localisation", () -> find(DriverHomeView.class).startForTest(), 14, 40);
        add(() -> shot("24b-alerte-information-localisation"));
        add(() -> app.scene().getRoot().lookupAll(".alert-button").stream()
                .filter(b -> ((javafx.scene.control.Button) b).getText().equals("Démarrer")).findFirst()
                .ifPresent(b -> ((javafx.scene.control.Button) b).fire()));
        pause(600);
        add(() -> shot("24c-conducteur-mission-en-cours"));
        add(() -> app.showLogin(null));
        add(() -> login("maintenance"));
        add(() -> shot("25-maintenance-atelier"));
        add(() -> app.showLogin(null));
        add(() -> login("controleur"));
        add(() -> shell().show(AppShell.Section.MISSIONS));
        add(() -> shot("26-controleur-trajets"));
        add(() -> app.showLogin(null));
        add(() -> login("admin"));
        add(() -> shot("27-admin-comptes-roles"));
        add(() -> find(UsersView.class).showTab(1));
        add(() -> shot("27b-admin-matrice-habilitations"));
        add(() -> find(UsersView.class).showTab(2));
        add(() -> shot("27c-admin-activation-assistant"));
        add(() -> app.showLogin(null));
        add(() -> login("auditeur"));
        add(() -> shell().show(AppShell.Section.AUDIT));
        add(() -> shot("28-auditeur-journal-chaine"));
        add(() -> shell().show(AppShell.Section.SETTINGS));
        add(() -> shot("29-auditeur-reglages-droits"));
    }

    /** Lot 3 (CI) : gestion de parc, captures numérotées 4x (réservations, sinistres, amendes, préventif, analyses, magasin). */
    private void lot3() {
        add(() -> app.showLogin(null));
        add(() -> login("gestionnaire"));
        add(() -> shell().show(AppShell.Section.BOOKINGS));
        pause(600);
        add(() -> shot("40-reservations-planning"));
        add(() -> find(ReservationsView.class).tab(1));
        add(() -> shot("40b-reservations-a-valider"));
        add(() -> find(ReservationsView.class).newForTest());
        add(() -> shot("40c-nouvelle-reservation"));
        add(() -> shell().closeSheet());
        add(() -> shell().show(AppShell.Section.INCIDENTS));
        add(() -> shot("41-sinistres"));
        add(() -> find(IncidentsView.class).openFirstForTest());
        add(() -> shot("41b-sinistre-detail"));
        add(() -> shell().closeSheet());
        add(() -> shell().show(AppShell.Section.FINES));
        add(() -> shot("42-contraventions"));
        add(() -> shell().show(AppShell.Section.PREVENTIVE));
        add(() -> shot("43-entretien-preventif"));
        add(() -> shell().show(AppShell.Section.ANALYTICS));
        pause(800);
        add(() -> shot("44-analyses-utilisation"));
        for (int i = 1; i <= 3; i++) {
            int t = i;
            add(() -> find(AnalyticsView.class).tab(t));
            pause(900);
            add(() -> shot("44" + (char) ('a' + t) + "-analyses-" + switch (t) {
                case 1 -> "cout-complet";
                case 2 -> "renouvellement";
                default -> "conduite";
            }));
        }
        add(app::toggleTheme);
        add(() -> find(AnalyticsView.class).tab(1));
        pause(900);
        add(() -> shot("44e-analyses-sombre"));
        add(() -> shell().show(AppShell.Section.BOOKINGS));
        pause(600);
        add(() -> shot("40d-reservations-sombre"));
        add(app::toggleTheme);
        add(() -> shell().show(AppShell.Section.STOCK));
        add(() -> shot("45-magasin"));
    }

    private void profils() {
        add(() -> app.showLogin(null));
        add(() -> login("conducteur"));
        both("30-conducteur-mes-missions", () -> { });
        add(() -> app.showLogin(null));
        add(() -> login("maintenance"));
        both("31-maintenance-atelier", () -> { });
        // contrôles de véhicule : liste, détail, saisie
        both("35-atelier-controles", () -> shell().show(AppShell.Section.INSPECTIONS));
        add(() -> find(InspectionsView.class).openFirstForTest());
        pause(500);
        both("35b-atelier-controle-detail", () -> { });
        add(() -> shell().closeSheet());
        add(() -> find(InspectionsView.class).openFormForTest());
        pause(1200);
        both("35c-atelier-controle-saisie", () -> { });
        add(() -> shell().closeSheet());
        // vidange : saisie complète (liquides, intervalles, intervention liée)
        add(() -> shell().show(AppShell.Section.OIL));
        pause(900);
        add(() -> find(OilView.class).openSheetForTest());
        pause(1400);
        both("36-atelier-vidange-saisie", () -> { });
        add(() -> shell().closeSheet());
        add(() -> app.showLogin(null));
        add(() -> login("controleur"));
        both("32-controleur-accueil", () -> { });
        // écarts : liste à instruire, fiche, instruction motivée
        both("38-suivi-ecarts", () -> shell().show(AppShell.Section.ANOMALIES));
        add(() -> find(AnomaliesView.class).openFirstForTest());
        pause(500);
        both("38b-suivi-ecart-fiche", () -> { });
        add(() -> app.scene().getRoot().lookupAll(".side-sheet .btn-secondary").stream().findFirst()
                .ifPresent(b -> ((javafx.scene.control.Button) b).fire()));
        pause(500);
        add(() -> { if (app.isDark()) app.toggleTheme(); });
        pause(400);
        add(() -> shot("38c-suivi-ecart-instruction-clair"));
        add(() -> shell().closeSheet());
        add(() -> app.showLogin(null));
        add(() -> login("admin"));
        both("33-admin-comptes", () -> { });
        add(() -> find(UsersView.class).showTab(1));
        add(() -> shot("33b-admin-habilitations-clair"));
        add(() -> app.showLogin(null));
        add(() -> login("auditeur"));
        both("34-audit-journal", () -> shell().show(AppShell.Section.AUDIT));
    }

    /** Affiche un écran, le capture en clair, bascule en sombre, le capture, puis revient au clair. */
    private void both(String name, Runnable show) {
        add(show);
        pause(400);
        add(() -> shot(name + "-clair"));
        add(app::toggleTheme);
        add(() -> shot(name + "-sombre"));
        add(app::toggleTheme);
    }


    /** Attend que la carte 3D signale « idle » (fond et relief chargés), au plus {@code maxMs}. */
    private void waitFor3dIdle(long maxMs) {
        steps.add(done -> {
            long t0 = System.currentTimeMillis();
            javafx.animation.Timeline poll = new javafx.animation.Timeline();
            poll.getKeyFrames().add(new javafx.animation.KeyFrame(Duration.millis(500), e -> {
                javafx.scene.Node n = app.scene().getRoot().lookup(".map3d");
                boolean idle = n instanceof cm.camtel.nextfleet.desktop.map3d.Map3DView v && v.isIdle();
                if (idle || System.currentTimeMillis() - t0 > maxMs) {
                    poll.stop();
                    System.out.println("carte 3D : " + (idle ? "chargée" : "délai dépassé") + " après "
                            + (System.currentTimeMillis() - t0) / 1000 + " s");
                    PauseTransition p = new PauseTransition(Duration.millis(1500));
                    p.setOnFinished(x -> done.run());
                    p.play();
                }
            }));
            poll.setCycleCount(javafx.animation.Animation.INDEFINITE);
            poll.play();
        });
    }

    private void pause(long ms) {
        steps.add(done -> {
            PauseTransition p = new PauseTransition(Duration.millis(ms));
            p.setOnFinished(e -> done.run());
            p.play();
        });
    }

    private void add(Runnable r) {
        steps.add(done -> {
            try {
                r.run();
            } catch (RuntimeException | Error e) {
                // une étape en échec est signalée dans le journal de recette ; le parcours continue
                System.out.println("ÉTAPE EN ÉCHEC : " + e);
                e.printStackTrace(System.out);
            }
            PauseTransition p = new PauseTransition(Duration.millis(1100));
            p.setOnFinished(e -> done.run());
            p.play();
        });
    }

    private void record(String name, Runnable action, int frames, int everyMs) {
        steps.add(done -> {
            GifRecorder rec = new GifRecorder(app.scene(), 0.5);
            rec.record(action, frames, everyMs, () -> {
                try {
                    rec.write(dir.resolve(name + ".gif"), everyMs);
                    System.out.println("animation " + name + ".gif (" + rec.frameCount() + " images)");
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                PauseTransition p = new PauseTransition(Duration.millis(600));
                p.setOnFinished(e -> done.run());
                p.play();
            });
        });
    }

    private void next() {
        Consumer<Runnable> s = steps.poll();
        if (s != null) s.accept(this::next);
    }

    private void login(String user) {
        LoginView v = (LoginView) app.scene().getRoot();
        v.prefill(user, "demo");
        v.submitForTest();
    }

    private AppShell shell() {
        return (AppShell) app.scene().getRoot();
    }

    private <T extends Node> T find(Class<T> type) {
        T t = search(app.scene().getRoot(), type);
        if (t == null) throw new IllegalStateException("Vue absente : " + type.getSimpleName());
        return t;
    }

    private static <T extends Node> T search(Node n, Class<T> type) {
        if (type.isInstance(n)) return type.cast(n);
        if (n instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) {
            T t = search(sp.getContent(), type);
            if (t != null) return t;
        }
        if (n instanceof Parent p) {
            for (Node c : p.getChildrenUnmodifiable()) {
                T t = search(c, type);
                if (t != null) return t;
            }
        }
        return null;
    }

    private void shot(String name) {
        WritableImage img = app.scene().snapshot(null);
        try {
            ImageIO.write(SwingFXUtils.fromFXImage(img, null), "png", dir.resolve(name + ".png").toFile());
            System.out.println("capture " + name + ".png");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Capture de la fenêtre secondaire ouverte (dialogue de mise à jour). */
    private void shotWindow(String name) {
        javafx.stage.Window w = javafx.stage.Window.getWindows().stream().filter(x -> x != app.stage() && x.isShowing())
                .findFirst().orElse(app.stage());
        WritableImage img = w.getScene().snapshot(null);
        try {
            ImageIO.write(SwingFXUtils.fromFXImage(img, null), "png", dir.resolve(name + ".png").toFile());
            System.out.println("capture " + name + ".png");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
