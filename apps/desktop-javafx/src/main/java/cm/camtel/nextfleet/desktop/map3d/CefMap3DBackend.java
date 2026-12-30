package cm.camtel.nextfleet.desktop.map3d;

import me.friwi.jcefmaven.CefAppBuilder;
import me.friwi.jcefmaven.MavenCefAppHandlerAdapter;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.browser.CefMessageRouter;
import org.cef.browser.NfOsrBrowser;
import org.cef.callback.CefQueryCallback;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.handler.CefMessageRouterHandlerAdapter;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.List;
import java.util.function.Consumer;

/**
 * Carte 3D par Chromium intégré (JCEF via jcefmaven, rendu hors écran). Chargé par réflexion depuis
 * {@link Map3DBackend#load()} : ce fichier n'est compilé qu'avec la dépendance jcefmaven (build Maven).
 *
 * <p>Les bibliothèques Chromium sont embarquées dans l'installateur et extraites dans {@code ~/.nexfleet/jcef} ;
 * aucun téléchargement n'est tenté (liste de miroirs vide).
 */
public final class CefMap3DBackend implements Map3DBackend {

    private static CefApp app;
    private CefClient client;
    private NfOsrBrowser browser;
    private int[] pixels = new int[0];

    private static volatile Throwable initFailure;

    /** Appelée au démarrage sous Linux (avant GTK/JavaFX) : construit CefApp une fois pour toutes. */
    public static void preinit() {
        AwtErrors.install();
        try {
            app();
        } catch (Throwable t) {
            initFailure = t;
            System.err.println("Carte 3D : Chromium non initialisé — " + describe(t));
        }
    }

    static String describe(Throwable t) {
        Throwable c = t;
        while ((c instanceof java.lang.reflect.InvocationTargetException || c.getCause() != null && c.getMessage() == null) && c.getCause() != null) c = c.getCause();
        return c.getClass().getSimpleName() + (c.getMessage() == null ? "" : " — " + c.getMessage());
    }

    private static synchronized CefApp app() throws Exception {
        if (initFailure != null) throw new IllegalStateException(describe(initFailure), initFailure);
        if (app == null) {
            File home = new File(System.getProperty("user.home"), ".nexfleet");
            CefAppBuilder b = new CefAppBuilder();
            b.setInstallDir(new File(home, "jcef"));
            b.setMirrors(List.of());
            b.getCefSettings().windowless_rendering_enabled = true;
            b.getCefSettings().root_cache_path = new File(home, "jcef-cache").getAbsolutePath();
            b.getCefSettings().locale = "fr-FR";
            // WebGL : processeur graphique si possible, sinon rendu logiciel (postes sans pilote 3D, CI)
            // --no-first-run : depuis Chromium 151, le premier lancement sous Linux attend l'acceptation d'un contrat
            // (code de sortie 28, « EULA refused ») ; une application intégrée n'affiche pas cet écran.
            b.addJcefArgs("--no-first-run", "--no-default-browser-check", "--ignore-gpu-blocklist", "--enable-unsafe-swiftshader", "--enable-webgl");
            b.setAppHandler(new MavenCefAppHandlerAdapter() { });
            app = b.build();
        }
        return app;
    }

    @Override
    public void start(String pageUrl, int width, int height, Frames frames, Runnable onReady, Consumer<String> onMessage, Consumer<String> onError) {
        Thread t = new Thread(() -> {
            try {
                CefApp a = app();
                java.awt.EventQueue.invokeAndWait(() -> {
                    // un client par vue, jamais libéré pendant la session : libérer un client dont un navigateur reçoit
                    // encore des rappels natifs faisait référencer par JCEF des objets Java détruits (exceptions sans
                    // trace sur le fil AWT, « Bad global or local ref » sous -Xcheck:jni)
                    client = a.createClient();
                    CefMessageRouter router = CefMessageRouter.create();
                    router.addHandler(new CefMessageRouterHandlerAdapter() {
                        @Override
                        public boolean onQuery(CefBrowser br, CefFrame frame, long queryId, String request, boolean persistent, CefQueryCallback cb) {
                            try {
                                if ("ready".equals(request)) onReady.run();
                                else onMessage.accept(request);
                                cb.success("");
                            } catch (Throwable t) {
                                AwtErrors.log("Carte 3D (message de la page)", t);
                            }
                            return true;
                        }
                    }, true);
                    client.addMessageRouter(router);
                    client.addLoadHandler(new CefLoadHandlerAdapter() {
                        @Override
                        public void onLoadError(CefBrowser br, CefFrame frame, ErrorCode code, String text, String url) {
                            try {
                                if (frame != null && frame.isMain()) onError.accept("Page 3D : " + text);
                            } catch (Throwable t) {
                                AwtErrors.log("Carte 3D (erreur de chargement)", t);
                            }
                        }
                    });
                    browser = new NfOsrBrowser(client, pageUrl);
                    browser.setFrameSink((ByteBuffer bgra, int w, int h) -> {
                        // BGRA octets (petit-boutiste) == entiers ARGB : copie directe, puis remise à JavaFX
                        IntBuffer ib = bgra.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
                        int n = w * h;
                        int[] px;
                        synchronized (this) {
                            if (pixels.length != n) pixels = new int[n];
                            px = pixels;
                            ib.get(0, px, 0, Math.min(n, ib.remaining()));
                        }
                        frames.frame(px, w, h);
                    });
                    browser.resizeView(width, height, 1.0);
                    browser.createImmediately();
                    browser.setWindowlessFrameRate(60);
                });
            } catch (Throwable e) {
                e.printStackTrace();
                onError.accept("Chromium intégré indisponible : " + describe(e));
            }
        }, "nexfleet-carte-3d");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void resize(int width, int height) {
        NfOsrBrowser b = browser;
        if (b != null) edt("redimensionnement", () -> b.resizeView(width, height, 1.0));
    }

    @Override
    public void mouse(int awtId, int x, int y, int button, int clickCount, boolean shift, boolean ctrl) {
        NfOsrBrowser b = browser;
        if (b == null) return;
        int mods = (shift ? InputEvent.SHIFT_DOWN_MASK : 0) | (ctrl ? InputEvent.CTRL_DOWN_MASK : 0);
        boolean dragging = awtId == MouseEvent.MOUSE_DRAGGED || awtId == MouseEvent.MOUSE_PRESSED;
        if (dragging && button == 1) mods |= InputEvent.BUTTON1_DOWN_MASK;
        if (dragging && button == 3) mods |= InputEvent.BUTTON3_DOWN_MASK;
        int awtButton = button == 1 ? MouseEvent.BUTTON1 : button == 3 ? MouseEvent.BUTTON3 : MouseEvent.NOBUTTON;
        MouseEvent e = new MouseEvent(b.eventSource(), awtId, System.currentTimeMillis(), mods, x, y, clickCount, false, awtButton);
        edt("souris", () -> b.mouse(e));
    }

    @Override
    public void wheel(int x, int y, double deltaY) {
        NfOsrBrowser b = browser;
        if (b == null) return;
        int rot = deltaY > 0 ? -1 : 1;
        MouseWheelEvent e = new MouseWheelEvent(b.eventSource(), MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0, x, y, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, rot);
        edt("molette", () -> b.wheel(e));
    }

    @Override
    public void eval(String javascript) {
        NfOsrBrowser b = browser;
        if (b == null) return;
        try {
            b.executeJavaScript(javascript, "nexfleet://hote", 0);
        } catch (Throwable t) {
            AwtErrors.log("Carte 3D (script)", t);
        }
    }

    @Override
    public void close() {
        NfOsrBrowser b = browser;
        browser = null;
        if (b == null) return;
        // le navigateur est fermé ; son client reste en place (voir start) et disparaît avec CefApp à la sortie
        b.setFrameSink(null);
        edt("fermeture", () -> b.close(true));
    }

    /** Exécute sur le fil AWT ; une erreur est journalisée lisiblement (préfixe « Carte 3D ») au lieu d'être perdue. */
    private static void edt(String what, Runnable r) {
        java.awt.EventQueue.invokeLater(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                AwtErrors.log("Carte 3D (" + what + ")", t);
            }
        });
    }
}
