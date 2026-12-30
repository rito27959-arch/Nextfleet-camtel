package cm.camtel.nextfleet.desktop;

import cm.camtel.nextfleet.desktop.data.DemoFleetGateway;
import cm.camtel.nextfleet.desktop.data.FleetGateway;
import cm.camtel.nextfleet.desktop.data.HttpFleetGateway;
import cm.camtel.nextfleet.desktop.ui.AppShell;
import cm.camtel.nextfleet.desktop.ui.ChangePasswordView;
import cm.camtel.nextfleet.desktop.ui.LoginView;
import cm.camtel.nextfleet.desktop.ui.ScreenshotTour;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/**
 * Client NexFleet Windows / Linux (JavaFX).
 * <pre>
 *   (sans option)                     serveur NexFleet : adresse choisie à la connexion ou livrée avec l'application
 *   --api=https://serveur/            impose l'adresse du serveur (HTTPS obligatoire hors localhost)
 *   --demo                            mode démonstration (formation), données fictives, badge DÉMO
 *   --dark / --light                  impose le thème (sinon : choix enregistré, ou Auto selon l'heure)
 *   --screenshot=DOSSIER              parcours automatique et captures PNG (recette visuelle)
 * </pre>
 */
public class NextfleetDesktopApp extends Application implements cm.camtel.nextfleet.desktop.ui.Theme.Control {

    private Stage stage;
    private Scene scene;
    private FleetGateway gateway;
    private boolean dark;
    private cm.camtel.nextfleet.desktop.ui.Theme.Mode themeMode = cm.camtel.nextfleet.desktop.ui.Theme.Mode.AUTO;
    private javafx.animation.Timeline autoTheme;
    private java.util.prefs.Preferences prefs;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Map<String, String> args = getParameters().getNamed();
        boolean demo = getParameters().getUnnamed().contains("--demo");
        // préférences du poste (thème, fenêtre) ; ignorées pendant un parcours de captures pour rester reproductible
        boolean remember = args.get("screenshot") == null;
        prefs = remember ? java.util.prefs.Preferences.userNodeForPackage(NextfleetDesktopApp.class) : null;
        // thème : option de lancement, sinon choix enregistré, sinon Auto (clair 6 h – 18 h 30). Parcours de captures : clair.
        if (getParameters().getUnnamed().contains("--dark")) themeMode = cm.camtel.nextfleet.desktop.ui.Theme.Mode.SOMBRE;
        else if (getParameters().getUnnamed().contains("--light") || !remember) themeMode = cm.camtel.nextfleet.desktop.ui.Theme.Mode.CLAIR;
        else {
            try {
                themeMode = cm.camtel.nextfleet.desktop.ui.Theme.Mode.valueOf(prefs.get("theme", "AUTO"));
            } catch (IllegalArgumentException e) {
                themeMode = cm.camtel.nextfleet.desktop.ui.Theme.Mode.AUTO;
            }
        }
        dark = resolveDark();
        cm.camtel.nextfleet.desktop.ui.Motion.setReduced(getParameters().getUnnamed().contains("--reduce-motion"));
        cm.camtel.nextfleet.desktop.ui.FleetTrackingView.configureTiles(args.get("tiles"));
        String shots = args.get("screenshot");
        gateway = demo
                ? new DemoFleetGateway(Clock.systemUTC(), shots != null ? Duration.ZERO : Duration.ofMillis(350))
                : new HttpFleetGateway(serverUri(args.get("api")));

        loadFonts();
        scene = new Scene(new javafx.scene.layout.Pane(), 1440, 900);
        // jetons générés par le design system (couleurs, @font-face) puis la feuille unique de l'application
        scene.getStylesheets().add(getClass().getResource("ds/nexfleet-jetons.css").toExternalForm());
        scene.getStylesheets().add(getClass().getResource("nextfleet.css").toExternalForm());
        // mode Auto : le thème suit l'heure (vérifié chaque minute)
        autoTheme = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.minutes(1), e -> {
            if (themeMode == cm.camtel.nextfleet.desktop.ui.Theme.Mode.AUTO && resolveDark() != dark) flipTheme();
        }));
        autoTheme.setCycleCount(javafx.animation.Animation.INDEFINITE);
        autoTheme.play();
        stage.setTitle("NexFleet — CAMTEL" + (demo ? " (démonstration)" : ""));
        // icône d'application « N-trajet » (design-system/icone/bureau/javafx) : barre de titre, Alt+Tab, barre des tâches
        for (int s : new int[] {16, 32, 48, 64, 128, 256}) {
            var in = getClass().getResourceAsStream("brand/icone/nexfleet-" + s + ".png");
            if (in != null) stage.getIcons().add(new javafx.scene.image.Image(in));
        }
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        restoreWindow(stage);
        if (shots == null) {
            // écran de lancement animé, puis fondu vers la connexion
            scene.setRoot(cm.camtel.nextfleet.desktop.ui.Splash.create(() -> showLogin(null)));
            applyTheme();
        } else {
            showLogin(null);
        }
        stage.show();
        if (shots == null && !demo) checkForUpdate();

        if (shots != null) {
            new ScreenshotTour(this, java.nio.file.Path.of(shots)).start(args.get("tour"));
        }
    }

    /** Adresse : --api, sinon choix enregistré, sinon adresse livrée ; à défaut l'écran de connexion la demande. */
    private static URI serverUri(String arg) {
        String url = arg != null && !arg.isBlank() ? arg : cm.camtel.nextfleet.desktop.data.ServerConfig.load();
        if (url == null || url.isBlank()) return URI.create(cm.camtel.nextfleet.desktop.data.ServerConfig.UNSET);
        try {
            return HttpFleetGateway.validate(URI.create(url.strip()));
        } catch (IllegalArgumentException e) {
            return URI.create(cm.camtel.nextfleet.desktop.data.ServerConfig.UNSET);
        }
    }

    public void showLogin(String notice) {
        setRoot(new LoginView(gateway, notice, session -> {
            if (gateway.mustChangePassword()) {
                setRoot(new ChangePasswordView(gateway, true, () -> openShell(session), this::logout));
            } else {
                openShell(session);
            }
        }));
    }

    private void openShell(cm.camtel.nextfleet.desktop.data.Models.Session session) {
        setRoot(new AppShell(gateway, session, this::logout, this));
        if (!gateway.isDemo()) checkForUpdate();   // le serveur choisi à la connexion peut annoncer une version plus récente
    }

    private boolean updateOffered;

    /** Mise à jour automatique : si le serveur annonce une version plus récente, elle se télécharge et s'installe. */
    private void checkForUpdate() {
        if (updateOffered || !(gateway instanceof HttpFleetGateway http)) return;
        URI server = http.base();
        Thread.ofVirtual().start(() -> cm.camtel.nextfleet.desktop.data.Updater.check(server, AppVersion.CURRENT)
                .ifPresent(info -> javafx.application.Platform.runLater(() -> {
                    if (updateOffered) return;
                    updateOffered = true;
                    cm.camtel.nextfleet.desktop.ui.UpdateDialog.show(stage, info, dark);
                })));
    }

    private void logout() {
        gateway.logout();
        showLogin("Vous êtes déconnecté. Votre session a été révoquée.");
    }

    private boolean resolveDark() {
        return switch (themeMode) {
            case CLAIR -> false;
            case SOMBRE -> true;
            case AUTO -> cm.camtel.nextfleet.desktop.ui.Theme.darkNow();
        };
    }

    @Override
    public boolean isDark() {
        return dark;
    }

    @Override
    public cm.camtel.nextfleet.desktop.ui.Theme.Mode mode() {
        return themeMode;
    }

    @Override
    public void setMode(cm.camtel.nextfleet.desktop.ui.Theme.Mode mode) {
        themeMode = mode;
        if (prefs != null) prefs.put("theme", mode.name());
        if (resolveDark() != dark) flipTheme();
    }

    /** Bascule rapide (barre d'outils, parcours de captures) : thème opposé, imposé manuellement. */
    @Override
    public void toggle() {
        toggleTheme();
    }

    public void toggleTheme() {
        themeMode = dark ? cm.camtel.nextfleet.desktop.ui.Theme.Mode.CLAIR : cm.camtel.nextfleet.desktop.ui.Theme.Mode.SOMBRE;
        if (prefs != null) prefs.put("theme", themeMode.name());
        flipTheme();
    }

    /** Changement de thème en fondu enchaîné (durée « medium ») : l'ancien rendu s'efface au-dessus du nouveau. */
    private void flipTheme() {
        Parent root = scene.getRoot();
        if (!cm.camtel.nextfleet.desktop.ui.Motion.isReduced() && root instanceof javafx.scene.layout.Pane pane) {
            javafx.scene.image.ImageView before = new javafx.scene.image.ImageView(scene.snapshot(null));
            before.setManaged(false);
            before.setMouseTransparent(true);
            dark = !dark;
            applyTheme();
            pane.getChildren().add(before);
            javafx.animation.FadeTransition f = new javafx.animation.FadeTransition(cm.camtel.nextfleet.desktop.ui.Motion.BASE, before);
            f.setToValue(0);
            f.setInterpolator(cm.camtel.nextfleet.desktop.ui.Motion.EASE_IN_OUT);
            f.setOnFinished(e -> pane.getChildren().remove(before));
            f.play();
            return;
        }
        dark = !dark;
        applyTheme();
    }

    /** Rouvre la fenêtre à sa dernière place et taille si l'écran correspondant est toujours branché. */
    private void restoreWindow(Stage stage) {
        if (prefs == null) return;
        double w = prefs.getDouble("w", -1), h = prefs.getDouble("h", -1), x = prefs.getDouble("x", Double.NaN), y = prefs.getDouble("y", Double.NaN);
        if (w >= 1100 && h >= 700 && !Double.isNaN(x)
                && !javafx.stage.Screen.getScreensForRectangle(x + 40, y + 40, 100, 100).isEmpty()) {
            stage.setX(x);
            stage.setY(y);
            stage.setWidth(w);
            stage.setHeight(h);
        }
        stage.setMaximized(prefs.getBoolean("max", false));
        stage.setOnCloseRequest(e -> {
            prefs.putBoolean("max", stage.isMaximized());
            if (!stage.isMaximized() && !stage.isIconified()) {
                prefs.putDouble("x", stage.getX());
                prefs.putDouble("y", stage.getY());
                prefs.putDouble("w", stage.getWidth());
                prefs.putDouble("h", stage.getHeight());
            }
        });
    }

    public void setRoot(Parent root) {
        scene.setRoot(root);
        applyTheme();
        cm.camtel.nextfleet.desktop.ui.Motion.enter(root, javafx.util.Duration.ZERO, 0);
    }

    private void applyTheme() {
        Parent root = scene.getRoot();
        root.getStyleClass().remove(cm.camtel.nextfleet.designsystem.NfJetons.CLASSE_SOMBRE);
        if (dark) root.getStyleClass().add(cm.camtel.nextfleet.designsystem.NfJetons.CLASSE_SOMBRE);
    }

    public Scene scene() {
        return scene;
    }

    public Stage stage() {
        return stage;
    }

    public FleetGateway gateway() {
        return gateway;
    }

    /**
     * Polices OFL du design system (Inter, Bricolage Grotesque condensé), aussi déclarées en @font-face dans la feuille
     * de jetons ; chargées ici pour qu'elles soient disponibles avant la feuille (Canvas, premier rendu).
     */
    private void loadFonts() {
        for (String f : cm.camtel.nextfleet.designsystem.NfJetons.POLICES) {
            try (InputStream in = getClass().getResourceAsStream("ds/polices/" + f)) {
                if (in != null) Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {
                // repli sur la police système
            }
        }
    }

    public static void main(String[] args) {
        // dates (sélecteurs, formats) à la française quel que soit le réglage du poste
        java.util.Locale.setDefault(java.util.Locale.FRANCE);
        // Linux : Chromium (carte 3D) doit s'initialiser AVANT GTK, donc avant JavaFX ; ailleurs, au premier usage.
        if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux")
                && java.util.Arrays.stream(args).noneMatch("--no3d"::equals)) {
            cm.camtel.nextfleet.desktop.map3d.Map3DBackend.preinit();
        }
        launch(args);
    }
}
