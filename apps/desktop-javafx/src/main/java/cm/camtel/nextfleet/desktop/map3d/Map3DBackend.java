package cm.camtel.nextfleet.desktop.map3d;

import java.util.function.Consumer;

/**
 * Moteur de la carte 3D vu par l'interface JavaFX. L'implémentation ({@code CefMap3DBackend}, Chromium intégré)
 * est chargée par nom : sans JCEF (plateforme non prise en charge, paquet minimal), {@link #load()} renvoie null
 * et la carte 2D reste affichée.
 */
public interface Map3DBackend extends AutoCloseable {

    /** Image reçue : pixels ARGB prémultipliés (format JavaFX INT_ARGB_PRE), largeur, hauteur. */
    interface Frames {
        void frame(int[] argbPre, int width, int height);
    }

    /** Démarre Chromium et charge la page ; {@code onReady} sur un fil quelconque, {@code onMessage} pour les messages de la page. */
    void start(String pageUrl, int width, int height, Frames frames, Runnable onReady, Consumer<String> onMessage, Consumer<String> onError);

    void resize(int width, int height);

    /** Événement souris (constantes java.awt.event.MouseEvent) ; button 1 = gauche, 3 = droit. */
    void mouse(int awtId, int x, int y, int button, int clickCount, boolean shift, boolean ctrl);

    void wheel(int x, int y, double deltaY);

    void eval(String javascript);

    @Override
    void close();

    /** Initialisation anticipée de Chromium (Linux, avant JavaFX) ; sans effet si JCEF est absent. */
    static void preinit() {
        try {
            Class.forName("cm.camtel.nextfleet.desktop.map3d.CefMap3DBackend").getMethod("preinit").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            System.err.println("Carte 3D : initialisation anticipée impossible — " + e);
        }
    }

    static Map3DBackend load() {
        if (Boolean.getBoolean("nf.no3d")) return null;
        try {
            return (Map3DBackend) Class.forName("cm.camtel.nextfleet.desktop.map3d.CefMap3DBackend").getConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
