package cm.camtel.nextfleet.api.fleetops;

import cm.camtel.nextfleet.api.common.ApiExceptionHandler.NotFoundException;
import cm.camtel.nextfleet.api.identity.AccessService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Outils communs aux fonctions de gestion de parc (réservations, sinistres, amendes, stock, plans, analyses). */
@Component
public class OpsSupport {

    public static final ZoneId DOUALA = ZoneId.of("Africa/Douala");

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;

    public OpsSupport(NamedParameterJdbcTemplate jdbc, AccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    /** Union des entités où l'utilisateur détient au moins une des permissions. */
    public List<UUID> scope(String... permissions) {
        Set<UUID> s = new LinkedHashSet<>();
        for (String p : permissions) s.addAll(access.scopeFor(p));
        return new ArrayList<>(s);
    }

    /** Exige l'une des permissions sur l'entité ; sinon 403 journalisé sur la première. */
    public void requireAny(UUID org, String type, String id, String... permissions) {
        for (String p : permissions) if (access.scopeFor(p).contains(org)) return;
        access.require(permissions[0], org, type, id);
    }

    /** Entité d'un véhicule actif (non archivé). */
    public UUID vehicleOrg(UUID vehicleId) {
        if (vehicleId == null) throw new IllegalArgumentException("Véhicule obligatoire.");
        List<UUID> l = jdbc.queryForList("SELECT org_unit_id FROM vehicle WHERE id = :v AND archived_at IS NULL",
                new MapSqlParameterSource("v", vehicleId), UUID.class);
        if (l.isEmpty()) throw new NotFoundException("Véhicule introuvable ou archivé.");
        return l.get(0);
    }

    /** Dernier kilométrage connu (relevé le plus récent de l'époque de compteur courante). */
    public BigDecimal lastKm(UUID vehicleId) {
        List<BigDecimal> l = jdbc.queryForList("""
                SELECT value_km FROM vehicle_odometer WHERE vehicle_id = :v
                 ORDER BY counter_epoch DESC, read_at DESC LIMIT 1""", new MapSqlParameterSource("v", vehicleId), BigDecimal.class);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Ajoute un relevé saisi ; refuse un compteur qui recule ou un saut invraisemblable (> 5 000 km). */
    public void recordOdometer(UUID vehicleId, BigDecimal km, UUID author, String justification) {
        if (km == null) return;
        if (km.signum() < 0) throw new IllegalArgumentException("Kilométrage invalide.");
        BigDecimal last = lastKm(vehicleId);
        if (last != null && km.compareTo(last) < 0) {
            throw new IllegalArgumentException("Le compteur ne peut pas reculer : dernier relevé " + last.stripTrailingZeros().toPlainString() + " km.");
        }
        if (last != null && km.subtract(last).compareTo(BigDecimal.valueOf(5000)) > 0) {
            throw new IllegalArgumentException("Écart de plus de 5 000 km avec le dernier relevé (" + last.stripTrailingZeros().toPlainString()
                    + " km) : vérifiez la saisie.");
        }
        jdbc.update("""
                INSERT INTO vehicle_odometer(vehicle_id, read_at, value_km, source, author_id, justification)
                VALUES (:v, now(), :km, 'SAISIE', :a, :j)""",
                new MapSqlParameterSource("v", vehicleId).addValue("km", km).addValue("a", author).addValue("j", justification));
    }

    /** Fiche conducteur liée au compte (null si le compte n'est pas un conducteur). */
    public UUID driverOfUser(UUID userId) {
        List<UUID> l = jdbc.queryForList("SELECT id FROM driver WHERE user_id = :u AND archived_at IS NULL",
                new MapSqlParameterSource("u", userId), UUID.class);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Référence lisible et unique par jour : PREFIXE-AAAAMMJJ-0001. */
    public String nextReference(String prefix, String table) {
        return jdbc.queryForObject("SELECT :p || '-' || to_char(now() AT TIME ZONE 'Africa/Douala', 'YYYYMMDD') || '-' || "
                        + "lpad((count(*) + 1)::text, 4, '0') FROM " + table
                        + " WHERE reference LIKE :p || '-' || to_char(now() AT TIME ZONE 'Africa/Douala', 'YYYYMMDD') || '-%'",
                new MapSqlParameterSource("p", prefix), String.class);
    }

    public static String blank(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    public static Instant ts(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    public static Timestamp sql(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }

    public static void reason(String r, String what) {
        if (r == null || r.strip().length() < 5) throw new IllegalArgumentException(what + " obligatoire (5 caractères au moins).");
    }
}
