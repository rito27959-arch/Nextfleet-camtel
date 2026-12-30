package cm.camtel.nextfleet.desktop.map3d;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Carte 3D dans JavaFX : la page MapLibre (bâtiments, relief, ciel) tourne dans Chromium hors écran ; chaque image
 * est copiée dans une {@link WritableImage} affichée par une {@link ImageView}, et la souris est relayée à Chromium
 * (glisser = déplacer, clic droit glissé = incliner/tourner, molette = zoom). Les panneaux JavaFX se posent dessus.
 */
public final class Map3DView extends StackPane {

    /** Véhicule à afficher (positions déjà filtrées par droits côté serveur). */
    public record Vehicle(String id, String registration, double lat, double lon, Double speedKmh, Double bearing, String state, String stateLabel) { }

    private final Map3DBackend backend;
    private final ImageView image = new ImageView();
    private final Label status = new Label("Chargement de la carte 3D…");
    private final Object lock = new Object();
    private int[] staging = new int[0];
    private int sw, sh;
    private volatile boolean pending;
    private WritableImage pixels;
    private boolean ready;
    private final java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
    private Consumer<String> onSelect = id -> { };
    private Consumer<String> onFailure = msg -> { };
    private MouseButton pressed;

    private Map3DView(Map3DBackend backend) {
        this.backend = backend;
        getStyleClass().add("map3d");
        setMinSize(200, 200);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        image.setPreserveRatio(false);
        image.fitWidthProperty().bind(widthProperty());
        image.fitHeightProperty().bind(heightProperty());
        status.getStyleClass().add("map3d-status");
        StackPane.setAlignment(status, Pos.CENTER);
        getChildren().addAll(image, status);

        setOnMousePressed(e -> { pressed = e.getButton(); send(java.awt.event.MouseEvent.MOUSE_PRESSED, e); });
        setOnMouseReleased(e -> { send(java.awt.event.MouseEvent.MOUSE_RELEASED, e); pressed = null; });
        setOnMouseDragged(e -> send(java.awt.event.MouseEvent.MOUSE_DRAGGED, e));
        setOnMouseMoved(e -> send(java.awt.event.MouseEvent.MOUSE_MOVED, e));
        setOnScroll(e -> backend.wheel((int) e.getX(), (int) e.getY(), e.getDeltaY()));
        setAccessibleText("Carte 3D : glisser pour déplacer, clic droit glissé pour incliner et tourner, molette pour zoomer");
    }

    /** null si Chromium intégré n'est pas disponible sur ce poste. */
    public static Map3DView create() {
        Map3DBackend b = Map3DBackend.load();
        return b == null ? null : new Map3DView(b);
    }

    public boolean isReady() {
        return ready;
    }

    public void onSelect(Consumer<String> c) {
        onSelect = c;
    }

    public void onFailure(Consumer<String> c) {
        onFailure = c;
    }

    private boolean started;

    /**
     * Lance Chromium à la première apparition de la vue (une vue 3D masquée, carte 2D préférée, ne crée aucun
     * navigateur), puis suit le thème de l'application : style jour ou sombre selon la classe « dark » de la racine.
     */
    public void startWhenShown() {
        javafx.collections.ListChangeListener<String> themeWatch = c -> setDark(isDarkScene());
        sceneProperty().addListener((o, a, sc) -> {
            if (a != null) a.getRoot().getStyleClass().removeListener(themeWatch);
            if (sc != null) {
                sc.getRoot().getStyleClass().addListener(themeWatch);
                setDark(isDarkScene());
            }
        });
        if (getScene() != null) getScene().getRoot().getStyleClass().addListener(themeWatch);
        dark = isDarkScene();
        if (isVisible()) start();
        else visibleProperty().addListener((o, a, v) -> { if (v) start(); });
    }

    private boolean isDarkScene() {
        return getScene() != null && getScene().getRoot() != null
                && getScene().getRoot().getStyleClass().contains(cm.camtel.nextfleet.designsystem.NfJetons.CLASSE_SOMBRE);
    }

    /** Lance Chromium (une fois la vue dimensionnée). */
    public void start() {
        if (started) return;
        started = true;
        String url;
        try {
            url = Map3DPage.url(cm.camtel.nextfleet.desktop.ui.Motion.isReduced(), dark);
        } catch (java.io.IOException e) {
            fail("Page 3D introuvable : " + e.getMessage());
            return;
        }
        int w = (int) Math.max(400, getWidth()), h = (int) Math.max(300, getHeight());
        AwtErrors.install();
        backend.start(url, w, h, this::frame, () -> Platform.runLater(this::markReady),
                msg -> Platform.runLater(() -> message(msg)), err -> Platform.runLater(() -> fail(err)));
        widthProperty().addListener((o, a, b) -> backend.resize((int) getWidth(), (int) getHeight()));
        heightProperty().addListener((o, a, b) -> backend.resize((int) getWidth(), (int) getHeight()));
        sceneProperty().addListener((o, a, s) -> { if (s == null) backend.close(); });
    }

    private void markReady() {
        ready = true;
        status.setVisible(false);
        while (!queue.isEmpty()) backend.eval(queue.poll());
    }

    private void fail(String msg) {
        status.setText(msg);
        onFailure.accept(msg);
    }

    private void message(String msg) {
        if (msg.startsWith("select:")) onSelect.accept(msg.substring(7));
        else if ("idle".equals(msg)) idle = true;
    }

    private boolean dark;
    private volatile boolean idle;

    /** Fond et tuiles chargés depuis le dernier mouvement de caméra (recette, indicateur de chargement). */
    public boolean isIdle() {
        return idle;
    }

    /** Thème de l'application : style jour ou sombre (jetons map.* du design system). */
    public void setDark(boolean on) {
        if (on == dark) return;
        dark = on;
        if (started) js("nf.setTheme(" + q(on ? "sombre" : "jour") + ");");
    }

    private void js(String code) {
        if (ready) backend.eval(code);
        else queue.add(code);
    }

    private void send(int id, MouseEvent e) {
        int button = e.getButton() == MouseButton.PRIMARY || pressed == MouseButton.PRIMARY ? 1
                : e.getButton() == MouseButton.SECONDARY || pressed == MouseButton.SECONDARY ? 3 : 0;
        backend.mouse(id, (int) e.getX(), (int) e.getY(), button, Math.max(1, e.getClickCount()), e.isShiftDown(), e.isControlDown());
        e.consume();
    }

    // ------------------------------------------------------------------ images

    private void frame(int[] px, int w, int h) {
        synchronized (lock) {
            if (staging.length != px.length) staging = new int[px.length];
            System.arraycopy(px, 0, staging, 0, px.length);
            sw = w;
            sh = h;
        }
        if (!pending) {
            pending = true;
            Platform.runLater(this::present);
        }
    }

    private void present() {
        pending = false;
        synchronized (lock) {
            if (sw <= 0 || sh <= 0) return;
            if (pixels == null || (int) pixels.getWidth() != sw || (int) pixels.getHeight() != sh) {
                pixels = new WritableImage(sw, sh);
                image.setImage(pixels);
            }
            if (staging.length >= sw * sh) {
                pixels.getPixelWriter().setPixels(0, 0, sw, sh, PixelFormat.getIntArgbPreInstance(), staging, 0, sw);
            }
        }
    }

    // ------------------------------------------------------------------ API de la page

    public void setVehicles(List<Vehicle> list) {
        StringBuilder sb = new StringBuilder("nf.setVehicles([");
        for (int i = 0; i < list.size(); i++) {
            Vehicle v = list.get(i);
            if (i > 0) sb.append(',');
            sb.append("{id:").append(q(v.id())).append(",registration:").append(q(v.registration()))
                    .append(",lat:").append(num(v.lat())).append(",lon:").append(num(v.lon()))
                    .append(",speed:").append(v.speedKmh() == null ? "null" : num(v.speedKmh()))
                    .append(",bearing:").append(v.bearing() == null ? "null" : num(v.bearing()))
                    .append(",state:").append(q(v.state())).append(",stateLabel:").append(q(v.stateLabel())).append('}');
        }
        js(sb.append("]);").toString());
    }

    public void setTrail(String id, List<double[]> latLons) {
        js("nf.setTrail(" + q(id) + "," + coords(latLons) + ");");
    }

    public void setTrack(List<double[]> latLons) {
        js("nf.setTrack(" + coords(latLons) + ");");
    }

    public void select(String id, boolean fly) {
        if (fly) idle = false;
        js("nf.select(" + q(id) + "," + fly + ");");
    }

    public void fitTrack() {
        js("nf.fitTrack();");
    }

    public void fitAll() {
        js("nf.fitAll();");
    }

    public void setPadding(double top, double right, double bottom, double left) {
        js("nf.setPadding(" + num(top) + "," + num(right) + "," + num(bottom) + "," + num(left) + ");");
    }

    public void zoomBy(double d) {
        js("nf.zoomBy(" + num(d) + ");");
    }

    public void tilt() {
        js("nf.tilt();");
    }

    public void resetNorth() {
        js("nf.resetNorth();");
    }

    private static String coords(List<double[]> pts) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < pts.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('[').append(num(pts.get(i)[0])).append(',').append(num(pts.get(i)[1])).append(']');
        }
        return sb.append(']').toString();
    }

    private static String num(double d) {
        return Double.isFinite(d) ? String.format(Locale.ROOT, "%.6f", d) : "0";
    }

    /** Chaîne JavaScript sûre (échappement complet, y compris </script> et séparateurs de ligne). */
    static String q(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c < 0x20 || c == '<' || c == '>' || c == ' ' || c == ' ') sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        return sb.append('"').toString();
    }
}
