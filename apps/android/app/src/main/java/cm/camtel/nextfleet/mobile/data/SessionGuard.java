package cm.camtel.nextfleet.mobile.data;

/**
 * Revalidation d'une session restaurée au lancement (GET /api/v1/me). Hors ligne, la session et l'état local sont
 * GARDÉS (on ne déconnecte pas un conducteur sans réseau) ; un refus d'authentification (401, session expirée côté
 * serveur : NF_SESSION_TTL, 8 h par défaut) l'efface et renvoie à la connexion.
 */
public final class SessionGuard {

    public enum Outcome { VALID, EXPIRED, OFFLINE }

    /** Résultat : l'issue et, si VALID, la session à jour (nom, rôles, mot de passe provisoire). */
    public static final class Result {
        public final Outcome outcome;
        public final Session session;

        Result(Outcome outcome, Session session) {
            this.outcome = outcome;
            this.session = session;
        }
    }

    public interface Me {
        Session me();
    }

    private SessionGuard() { }

    public static Result revalidate(Me me, Session current) {
        try {
            Session fresh = me.me();
            return new Result(Outcome.VALID, fresh == null ? current : fresh);
        } catch (Repository.RepositoryException e) {
            if (e.kind == Repository.RepositoryException.Kind.UNAUTHORIZED) return new Result(Outcome.EXPIRED, null);
            // réseau, serveur en panne, réponse illisible : rien ne prouve que la session est morte
            return new Result(Outcome.OFFLINE, current);
        }
    }
}
