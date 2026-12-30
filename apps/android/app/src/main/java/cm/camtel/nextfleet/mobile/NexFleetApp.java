package cm.camtel.nextfleet.mobile;

import android.app.Application;
import android.graphics.Typeface;

import cm.camtel.nextfleet.mobile.data.DemoRepository;
import cm.camtel.nextfleet.mobile.data.RemoteRepository;
import cm.camtel.nextfleet.mobile.data.Repository;
import cm.camtel.nextfleet.mobile.data.ServerConfig;
import cm.camtel.nextfleet.mobile.data.Session;
import cm.camtel.nextfleet.mobile.data.SessionStore;
import cm.camtel.nextfleet.mobile.tracking.TrackingState;

/**
 * Application NexFleet Android (terrain) : session, dépôt de données (démonstration ou serveur), polices.
 * Le serveur reste la seule source de vérité ; l'application ne lit jamais la base directement.
 */
public final class NexFleetApp extends Application {

    private static NexFleetApp instance;
    private Repository repository;
    private Session session;
    private Typeface regular;
    private Typeface semibold;
    private Typeface display;

    @Override
    public void onCreate() {
        super.onCreate();
        cm.camtel.nextfleet.mobile.ui.Ui.loadPreferences(this);
        instance = this;
        // polices embarquées du design system (OFL-1.1), communes à Compose et aux écrans Java
        regular = getResources().getFont(cm.camtel.nextfleet.designsystem.R.font.nf_inter_medium);
        semibold = getResources().getFont(cm.camtel.nextfleet.designsystem.R.font.nf_inter_bold);
        display = getResources().getFont(cm.camtel.nextfleet.designsystem.R.font.nf_bricolage_condensed_bold);
        restoreSession();
    }

    // ------------------------------------------------------------------ session gardée entre deux lancements

    private SessionStore sessions;

    public SessionStore sessions() {
        if (sessions == null) sessions = SessionStore.of(this);
        return sessions;
    }

    /**
     * Au lancement, AVANT tout écran : reprend la session chiffrée (si elle existe) et reconstruit le dépôt. La
     * revalidation par le serveur (GET /api/v1/me) est faite ensuite, en arrière-plan, par l'écran d'accueil.
     */
    void restoreSession() {
        try {
            SessionStore.Saved saved = sessions().load();
            if (saved == null) return;
            if (!saved.session.demo && !ServerConfig.valid(saved.apiUrl)) { sessions().clearAll(); return; }
            Repository r = repository(saved.session.demo, saved.apiUrl);
            r.restore(saved.session);
            session = saved.session;
        } catch (RuntimeException e) {
            session = null;
        }
    }

    /** Session refusée par le serveur (401, expiration) : effacée, l'identifiant reste proposé. Mission conservée. */
    public void expireSession() {
        Repository r = repository;
        if (r != null) r.restore(null);
        session = null;
        sessions().expire();
    }

    public static NexFleetApp get() {
        return instance;
    }

    /** Dépôt selon le mode choisi à la connexion : démonstration (données fictives) ou serveur NexFleet. */
    public Repository repository(boolean demo, String apiUrl) {
        if (repository == null || repository.isDemo() != demo
                || (!demo && !apiUrl.equals(((RemoteRepository) repository).apiUrl()))) {
            repository = demo ? new DemoRepository() : new RemoteRepository(apiUrl);
        }
        return repository;
    }

    public Repository repository() {
        return repository;
    }

    public Session session() {
        return session;
    }

    public void setSession(Session s) {
        session = s;
        if (s != null) {
            String url = repository instanceof RemoteRepository ? ((RemoteRepository) repository).apiUrl() : "";
            sessions().save(s, url);
        }
    }

    public void logout() {
        if (repository != null) {
            try {
                repository.logout();
            } catch (RuntimeException ignored) {
                // déconnexion locale même si le serveur est injoignable
            }
        }
        TrackingState.of(this).clearSession();
        session = null;
        sessions().clearAll();   // déconnexion volontaire : effacement complet (jeton et identifiant)
    }

    public Typeface regular() {
        return regular;
    }

    public Typeface semibold() {
        return semibold;
    }

    public Typeface display() {
        return display;
    }
}
