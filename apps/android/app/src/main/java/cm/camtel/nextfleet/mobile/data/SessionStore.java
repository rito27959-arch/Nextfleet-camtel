package cm.camtel.nextfleet.mobile.data;

import android.content.SharedPreferences;
import android.util.Base64;

import cm.camtel.nextfleet.mobile.tracking.Crypto;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Session gardée entre deux lancements de l'application : jeton opaque, identité et rôles, adresse du serveur, mode
 * démonstration. JAMAIS le mot de passe. Le tout est chiffré (AES-256-GCM) avec une clé non exportable de l'Android
 * Keystore dédiée à cet usage ({@code nexfleet-session-v1}) ; seul l'identifiant de connexion est aussi gardé en clair,
 * pour préremplir l'écran de connexion après expiration.
 *
 * Effacement complet à la déconnexion volontaire et au changement de mot de passe ; à l'expiration (401), la session
 * est effacée mais l'identifiant reste proposé.
 */
public final class SessionStore {

    /** Session restaurée et contexte nécessaire pour reconstruire le dépôt. */
    public static final class Saved {
        public final Session session;
        public final String apiUrl;
        public final long savedAt;

        Saved(Session session, String apiUrl, long savedAt) {
            this.session = session;
            this.apiUrl = apiUrl;
            this.savedAt = savedAt;
        }
    }

    static final String KEY = "session";
    static final String LAST_LOGIN = "dernier_identifiant";
    static final String EXPIRED = "session_expiree";

    private final SharedPreferences prefs;
    private final Crypto.Box box;

    public SessionStore(SharedPreferences prefs, Crypto.Box box) {
        this.prefs = prefs;
        this.box = box;
    }

    public static SessionStore of(android.content.Context c) {
        return new SessionStore(c.getSharedPreferences("nexfleet-session", android.content.Context.MODE_PRIVATE),
                Crypto.keystore("nexfleet-session-v1"));
    }

    public void save(Session s, String apiUrl) {
        try {
            JSONObject o = new JSONObject()
                    .put("v", 1).put("token", s.token).put("login", s.login).put("displayName", s.displayName)
                    .put("roles", new JSONArray(s.roles)).put("demo", s.demo).put("mustChangePassword", s.mustChangePassword)
                    .put("apiUrl", apiUrl == null ? "" : apiUrl).put("savedAt", System.currentTimeMillis());
            byte[] sealed = box.seal(o.toString().getBytes(StandardCharsets.UTF_8));
            prefs.edit().putString(KEY, Base64.encodeToString(sealed, Base64.NO_WRAP)).putString(LAST_LOGIN, s.login)
                    .remove(EXPIRED).apply();
        } catch (JSONException | java.security.GeneralSecurityException | RuntimeException e) {
            // Keystore indisponible : la session reste en mémoire seulement (comportement d'avant) ; rien en clair
            prefs.edit().remove(KEY).apply();
        }
    }

    /** Session enregistrée, ou null (aucune, illisible ou clé perdue : elle est alors effacée). */
    public Saved load() {
        String b = prefs.getString(KEY, null);
        if (b == null) return null;
        try {
            JSONObject o = new JSONObject(new String(box.open(Base64.decode(b, Base64.NO_WRAP)), StandardCharsets.UTF_8));
            List<String> roles = new ArrayList<>();
            JSONArray ra = o.getJSONArray("roles");
            for (int i = 0; i < ra.length(); i++) roles.add(ra.getString(i));
            Session s = new Session(o.getString("token"), o.getString("login"), o.getString("displayName"), roles, o.getBoolean("demo"));
            s.mustChangePassword = o.optBoolean("mustChangePassword", false);
            return new Saved(s, o.optString("apiUrl", ""), o.optLong("savedAt", 0));
        } catch (JSONException | java.security.GeneralSecurityException | RuntimeException e) {
            prefs.edit().remove(KEY).apply();
            return null;
        }
    }

    /** Déconnexion volontaire ou changement de mot de passe : tout est effacé, identifiant compris. */
    public void clearAll() {
        prefs.edit().remove(KEY).remove(LAST_LOGIN).remove(EXPIRED).apply();
    }

    /** Expiration (401) : la session est effacée, l'identifiant reste proposé avec le motif. */
    public void expire() {
        prefs.edit().remove(KEY).putBoolean(EXPIRED, true).apply();
    }

    /** Identifiant à préremplir sur l'écran de connexion (null après une déconnexion volontaire). */
    public String lastLogin() {
        return prefs.getString(LAST_LOGIN, null);
    }

    /** La dernière session a-t-elle expiré (et pas été fermée volontairement) ? Lu une fois, puis oublié. */
    public boolean consumeExpired() {
        boolean e = prefs.getBoolean(EXPIRED, false);
        if (e) prefs.edit().remove(EXPIRED).apply();
        return e;
    }
}
