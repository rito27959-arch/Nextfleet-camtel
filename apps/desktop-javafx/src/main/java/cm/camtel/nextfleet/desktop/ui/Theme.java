package cm.camtel.nextfleet.desktop.ui;

import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Thème clair / sombre. Par défaut « Auto » : clair de 6 h à 18 h 30 (heure de Douala), sombre le reste du temps ;
 * l'utilisateur peut imposer Clair ou Sombre dans Réglages (choix retenu sur le poste).
 */
public final class Theme {

    private Theme() { }

    public enum Mode {
        AUTO("Auto"), CLAIR("Clair"), SOMBRE("Sombre");

        public final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    /** Début et fin de la plage claire en mode Auto. */
    public static final LocalTime JOUR = LocalTime.of(6, 0);
    public static final LocalTime NUIT = LocalTime.of(18, 30);

    /** Règle pure (testée) : sombre avant 6 h et à partir de 18 h 30. */
    public static boolean darkAt(LocalTime t) {
        return t.isBefore(JOUR) || !t.isBefore(NUIT);
    }

    public static boolean darkNow() {
        return darkAt(LocalTime.now(ZoneId.of("Africa/Douala")));
    }

    /** Contrôle du thème offert à la coquille (implémenté par l'application). */
    public interface Control {
        boolean isDark();

        Mode mode();

        void setMode(Mode mode);

        /** Bascule rapide (barre d'outils) : passe en mode manuel, sur le thème opposé. */
        void toggle();
    }
}
