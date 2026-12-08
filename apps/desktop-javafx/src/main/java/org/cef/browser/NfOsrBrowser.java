package org.cef.browser;

import org.cef.CefClient;
import org.cef.handler.CefScreenInfo;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.nio.ByteBuffer;

/**
 * Navigateur Chromium rendu HORS ÉCRAN pour un affichage dans JavaFX (NexFleet, carte 3D du bureau).
 *
 * <p>Le rendu hors écran de JCEF dessine normalement dans un {@code GLCanvas} AWT, impossible à intégrer dans une
 * scène JavaFX. Cette sous-classe (même paquet, pour accéder aux méthodes protégées de JCEF) court-circuite OpenGL :
 * chaque image BGRA fournie par Chromium est remise telle quelle à un {@link FrameSink}, qui la copie dans une
 * image JavaFX. La taille de la vue et les événements de souris viennent de JavaFX.
 */
public final class NfOsrBrowser extends CefBrowserOsr {

    /** Reçoit chaque image (tampon BGRA prémultiplié, valable uniquement pendant l'appel). */
    public interface FrameSink {
        void frame(ByteBuffer bgra, int width, int height);
    }

    private volatile Rectangle view = new Rectangle(0, 0, 800, 600);
    private volatile double scale = 1.0;
    private volatile FrameSink sink;

    public NfOsrBrowser(CefClient client, String url) {
        super(client, url, false, null, null);
    }

    public void setFrameSink(FrameSink s) {
        sink = s;
    }

    /** Nouvelle taille de la vue (pixels logiques) et facteur d'échelle de l'écran. */
    public void resizeView(int width, int height, double deviceScale) {
        view = new Rectangle(0, 0, Math.max(1, width), Math.max(1, height));
        scale = deviceScale <= 0 ? 1.0 : deviceScale;
        wasResized(view.width, view.height);
    }

    public void mouse(MouseEvent e) {
        sendMouseEvent(e);
    }

    public void wheel(MouseWheelEvent e) {
        sendMouseWheelEvent(e);
    }

    /** Composant AWT servant de source aux événements synthétiques (jamais affiché). */
    public Component eventSource() {
        return getUIComponent();
    }

    @Override
    public Rectangle getViewRect(CefBrowser browser) {
        return view;
    }

    @Override
    public Point getScreenPoint(CefBrowser browser, Point viewPoint) {
        return new Point(viewPoint);
    }

    @Override
    public boolean getScreenInfo(CefBrowser browser, CefScreenInfo info) {
        info.Set(scale, 32, 8, false, view, view);
        return true;
    }

    @Override
    public void onPaint(CefBrowser browser, boolean popup, Rectangle[] dirtyRects, ByteBuffer buffer, int width, int height) {
        FrameSink s = sink;
        if (!popup && s != null) s.frame(buffer, width, height);
    }

    @Override
    public boolean onCursorChange(CefBrowser browser, int cursorType) {
        return true;
    }
}
