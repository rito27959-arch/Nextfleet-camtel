package cm.camtel.nextfleet.mobile.tracking;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.CopyOnWriteArrayList;

/** Diffusion interne (même processus) des événements de collecte vers les écrans, sur le fil d'interface. */
public final class TrackingBus {

    public interface Listener {
        void onTrackingChanged(Status status);
    }

    public static final class Status {
        public final boolean running;
        public final int points, pending, accepted, rejected;
        public final String lastError;

        public Status(boolean running, int points, int pending, int accepted, int rejected, String lastError) {
            this.running = running;
            this.points = points;
            this.pending = pending;
            this.accepted = accepted;
            this.rejected = rejected;
            this.lastError = lastError;
        }
    }

    /** Position de mission acceptée par le service (jamais hors mission) : pour le compteur et la carte de conduite. */
    public interface FixListener {
        void onFix(double lat, double lon, Double speedMps, Double bearing, double accuracyM, long timeMs);
    }

    private static final CopyOnWriteArrayList<FixListener> FIXES = new CopyOnWriteArrayList<>();

    public static void registerFixes(FixListener l) {
        FIXES.add(l);
    }

    public static void unregisterFixes(FixListener l) {
        FIXES.remove(l);
    }

    static void postFix(double lat, double lon, Double speedMps, Double bearing, double accuracyM, long timeMs) {
        MAIN.post(() -> {
            for (FixListener l : FIXES) l.onFix(lat, lon, speedMps, bearing, accuracyM, timeMs);
        });
    }

    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Status last = new Status(false, 0, 0, 0, 0, null);

    private TrackingBus() { }

    public static void register(Listener l) {
        LISTENERS.add(l);
        l.onTrackingChanged(last);
    }

    public static void unregister(Listener l) {
        LISTENERS.remove(l);
    }

    public static Status last() {
        return last;
    }

    static void post(Status s) {
        last = s;
        MAIN.post(() -> {
            for (Listener l : LISTENERS) l.onTrackingChanged(s);
        });
    }
}
