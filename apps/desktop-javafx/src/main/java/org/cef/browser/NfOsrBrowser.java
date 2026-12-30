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

    // Ces méthodes sont appelées par le code natif de Chromium sur le fil AWT : une exception qui en sortirait serait
    // décrite par JNI sans trace (« Exception in thread "AWT-EventQueue-0" » seul dans le journal). Chacune est donc
    // fermée par un try/catch qui journalise lisiblement, et rien de propre au GLCanvas de JCEF n'est appelé.

    @Override
    public Rectangle getViewRect(CefBrowser browser) {
        return view;
    }

    @Override
    public Point getScreenPoint(CefBrowser browser, Point viewPoint) {
        return viewPoint == null ? new Point() : new Point(viewPoint);
    }

    @Override
    public boolean getScreenInfo(CefBrowser browser, CefScreenInfo info) {
        try {
            info.Set(scale, 32, 8, false, view, view);
            return true;
        } catch (Throwable t) {
            cm.camtel.nextfleet.desktop.map3d.AwtErrors.log("Carte 3D (getScreenInfo)", t);
            return false;
        }
    }

    @Override
    public void onPaint(CefBrowser browser, boolean popup, Rectangle[] dirtyRects, ByteBuffer buffer, int width, int height) {
        try {
            FrameSink s = sink;
            if (!popup && s != null) s.frame(buffer, width, height);
        } catch (Throwable t) {
            cm.camtel.nextfleet.desktop.map3d.AwtErrors.log("Carte 3D (onPaint)", t);
        }
    }

    /** Pas de menus déroulants natifs dans la page 3D : rien à dessiner, et surtout pas via le GLCanvas de JCEF. */
    @Override
    public void onPopupShow(CefBrowser browser, boolean show) { }

    @Override
    public void onPopupSize(CefBrowser browser, Rectangle size) { }

    /** Glisser-déposer natif désactivé (la carte se déplace par les événements souris relayés depuis JavaFX). */
    @Override
    public boolean startDragging(CefBrowser browser, org.cef.callback.CefDragData dragData, int mask, int x, int y) {
        return false;
    }

    @Override
    public void updateDragCursor(CefBrowser browser, int operation) { }

    @Override
    public boolean onCursorChange(CefBrowser browser, int cursorType) {
        return true;
    }
}
