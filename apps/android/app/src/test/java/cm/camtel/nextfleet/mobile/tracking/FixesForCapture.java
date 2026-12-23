package cm.camtel.nextfleet.mobile.tracking;

/** Recette visuelle : injecte des positions comme le ferait le service de mission (même canal, TrackingBus). */
public final class FixesForCapture {
    private FixesForCapture() { }

    /** Statut de collecte (positions envoyées / en attente), comme le publierait le service. */
    public static void status(int points, int pending) {
        TrackingBus.post(new TrackingBus.Status(true, points, pending, points, 0, null));
    }

    public static void post(double lat, double lon, double speedMps, double bearing, long timeMs) {
        TrackingBus.postFix(lat, lon, speedMps, bearing, 6.0, timeMs);
    }
}
