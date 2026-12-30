package cm.camtel.nextfleet.desktop.map3d;

/**
 * Journal lisible des erreurs du fil AWT (Chromium intégré). La recette CI du paquet .deb montrait des lignes
 * « Exception in thread "AWT-EventQueue-0" » sans aucune trace : le gestionnaire par défaut écrit l'en-tête puis
 * délègue à {@code printStackTrace}, dont la sortie était perdue. Ce gestionnaire écrit tout d'un bloc (classe,
 * message, causes, 12 premières lignes de pile) et ne laisse jamais une erreur d'écriture masquer l'erreur d'origine.
 */
public final class AwtErrors {

    private AwtErrors() { }

    private static volatile boolean installed;

    private static final Thread.UncaughtExceptionHandler AWT = (t, e) -> log("Erreur non gérée sur " + t.getName(), e);

    /**
     * Installe le gestionnaire pour les fils AWT ; les autres fils gardent le comportement précédent. Le gestionnaire
     * est aussi posé sur le fil AWT courant lui-même (prioritaire sur le gestionnaire global, qu'une bibliothèque peut
     * remplacer après nous). À rappeler après le démarrage de Chromium : le fil AWT peut avoir été recréé.
     */
    public static synchronized void install() {
        java.awt.EventQueue.invokeLater(() -> Thread.currentThread().setUncaughtExceptionHandler(AWT));
        if (installed) return;
        installed = true;
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            if (t.getName().startsWith("AWT-EventQueue")) log("Erreur non gérée sur " + t.getName(), e);
            else if (previous != null) previous.uncaughtException(t, e);
            else log("Erreur non gérée sur " + t.getName(), e);
        });
    }

    public static void log(String context, Throwable e) {
        StringBuilder sb = new StringBuilder(context).append(" : ");
        try {
            Throwable c = e;
            int depth = 0;
            while (c != null && depth < 5) {
                if (depth > 0) sb.append("\n  causé par : ");
                sb.append(c.getClass().getName());
                String m = safeMessage(c);
                if (m != null) sb.append(" — ").append(m);
                StackTraceElement[] st = c.getStackTrace();
                for (int i = 0; i < Math.min(12, st.length); i++) sb.append("\n    at ").append(st[i]);
                c = c.getCause() == c ? null : c.getCause();
                depth++;
            }
        } catch (Throwable inner) {
            sb.append(" [trace illisible : ").append(inner.getClass().getName()).append(']');
        }
        System.err.println(sb);
        System.err.flush();
    }

    private static String safeMessage(Throwable t) {
        try {
            return t.getMessage();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
