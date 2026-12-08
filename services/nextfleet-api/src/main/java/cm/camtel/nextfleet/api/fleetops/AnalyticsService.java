package cm.camtel.nextfleet.api.fleetops;

import cm.camtel.nextfleet.api.identity.AccessService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.ts;

/**
 * Analyses de pilotage inspirées des leaders (Fleetio, Geotab, Samsara), calculées sur les données réelles de NexFleet :
 * <ul>
 *   <li>taux d'utilisation (jours d'usage par missions démarrées et réservations remises, véhicules dormants) ;</li>
 *   <li>coût complet de possession et coût au kilomètre (carburant, atelier, vidanges, sinistres, amendes, pièces) ;</li>
 *   <li>aide au renouvellement (âge, kilométrage, coût au km, immobilisation, sinistres graves) — seuils indicatifs ;</li>
 *   <li>conduite (vitesse, freinages et accélérations brusques) calculée UNIQUEMENT sur les points GPS des missions.</li>
 * </ul>
 * Aucune valeur n'est inventée : un indicateur sans donnée suffisante est renvoyé vide (null).
 */
@Service
public class AnalyticsService {

    public record Utilization(UUID vehicleId, String registration, String label, String direction, String vehicleStatus, int days,
                              int daysUsed, int utilizationPct, int missions, int bookings, BigDecimal hoursUsed, BigDecimal kmInPeriod,
                              Instant lastUsedAt, Long idleDays, String level) { }

    public record VehicleCost(UUID vehicleId, String registration, String label, String direction, BigDecimal fuelXaf,
                              BigDecimal maintenanceXaf, BigDecimal incidentsXaf, BigDecimal finesXaf, BigDecimal partsXaf,
                              BigDecimal totalXaf, BigDecimal km, BigDecimal costPerKm, BigDecimal fleetMedianCostPerKm,
                              Integer costPerKmIndex) { }

    public record Replacement(UUID vehicleId, String registration, String label, String direction, Integer ageYears,
                              BigDecimal currentKm, BigDecimal costPerKm12m, BigDecimal maintenance12mXaf, int immobilisedDays12m,
                              int seriousIncidents24m, int score, String recommendation, List<String> reasons) { }

    public record DriverBehaviour(UUID driverId, String driverName, int missions, BigDecimal km, BigDecimal maxSpeedKmh,
                                  int speedingEpisodes, int harshBrakes, int harshAccels, Integer score, String level) { }

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final OpsSupport ops;

    public AnalyticsService(NamedParameterJdbcTemplate jdbc, AccessService access, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.ops = ops;
    }

    // ---------------------------------------------------------------- utilisation

    static final String UTILIZATION_SQL = """
            WITH win AS (SELECT now() - make_interval(days => :d) AS f, now() AS t),
            usage AS (
                SELECT m.vehicle_id, tstzrange(m.started_at, coalesce(m.finished_at, now())) AS r, 'M' AS src
                  FROM mission m WHERE m.started_at IS NOT NULL AND m.status IN ('ACTIVE','FINISHED')
                UNION ALL
                SELECT b.vehicle_id, tstzrange(b.handed_over_at, coalesce(b.returned_at, now())), 'B'
                  FROM vehicle_booking b WHERE b.handed_over_at IS NOT NULL
            ),
            inwin AS (SELECT u.vehicle_id, u.r * tstzrange(w.f, w.t) AS r, u.src FROM usage u, win w WHERE u.r && tstzrange(w.f, w.t))
            SELECT v.id, v.registration, v.make || ' ' || v.model, v.direction, v.status,
                   (SELECT count(DISTINCT dd) FROM inwin i,
                           generate_series((lower(i.r) AT TIME ZONE 'Africa/Douala')::date,
                                           (upper(i.r) AT TIME ZONE 'Africa/Douala')::date, interval '1 day') dd
                     WHERE i.vehicle_id = v.id),
                   (SELECT count(*) FROM inwin i WHERE i.vehicle_id = v.id AND i.src = 'M'),
                   (SELECT count(*) FROM inwin i WHERE i.vehicle_id = v.id AND i.src = 'B'),
                   (SELECT round((extract(epoch FROM sum(upper(i.r) - lower(i.r))) / 3600)::numeric, 1) FROM inwin i WHERE i.vehicle_id = v.id),
                   (SELECT max(o.value_km) FILTER (WHERE o.read_at <= w.t)
                           - coalesce(max(o.value_km) FILTER (WHERE o.read_at <= w.f), min(o.value_km) FILTER (WHERE o.read_at > w.f))
                      FROM vehicle_odometer o, win w WHERE o.vehicle_id = v.id),
                   (SELECT max(upper(u.r)) FROM usage u WHERE u.vehicle_id = v.id)
              FROM vehicle v
             WHERE v.org_unit_id IN (:s) AND v.archived_at IS NULL
             ORDER BY v.registration_normalized""";

    @Transactional(readOnly = true)
    public List<Utilization> utilization(int days) {
        int d = Math.max(7, Math.min(365, days));
        List<UUID> scope = ops.scope("vehicle:read");
        if (scope.isEmpty()) return List.of();
        Instant now = Instant.now();
        List<Utilization> l = jdbc.query(UTILIZATION_SQL, new MapSqlParameterSource("d", d).addValue("s", scope), (rs, i) -> {
            int used = Math.min(d, rs.getInt(6));
            int pct = Math.round(used * 100f / d);
            Instant last = ts(rs.getTimestamp(11));
            Long idle = last == null ? null : Math.max(0, java.time.Duration.between(last, now).toDays());
            String status = rs.getString(5);
            String level = ("MAINTENANCE".equals(status) || "OUT_OF_SERVICE".equals(status)) ? "IMMOBILISE"
                    : pct >= 80 ? "INTENSIF" : pct < 25 ? "SOUS_UTILISE" : "NORMAL";
            BigDecimal km = rs.getBigDecimal(10);
            return new Utilization(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), status, d, used, pct,
                    rs.getInt(7), rs.getInt(8), rs.getBigDecimal(9) == null ? BigDecimal.ZERO : rs.getBigDecimal(9),
                    km == null || km.signum() < 0 ? null : km, last, idle, level);
        });
        return l.stream().sorted(Comparator.comparingInt(Utilization::utilizationPct)).toList();
    }

    // ---------------------------------------------------------------- coût complet

    static final String COST_SQL = """
            WITH win AS (SELECT (now() AT TIME ZONE 'Africa/Douala')::date - make_interval(months => :m) AS f)
            SELECT v.id, v.registration, v.make || ' ' || v.model, v.direction,
                   coalesce(sum(e.amount_xaf) FILTER (WHERE e.kind = 'FUEL'), 0),
                   coalesce(sum(e.amount_xaf) FILTER (WHERE e.kind NOT IN ('FUEL','SINISTRE','AMENDE','PIECES')), 0),
                   coalesce(sum(e.amount_xaf) FILTER (WHERE e.kind = 'SINISTRE'), 0),
                   coalesce(sum(e.amount_xaf) FILTER (WHERE e.kind = 'AMENDE'), 0),
                   coalesce(sum(e.amount_xaf) FILTER (WHERE e.kind = 'PIECES'), 0),
                   (SELECT max(o.value_km) - coalesce(max(o.value_km) FILTER (WHERE o.read_at <= w2.f), min(o.value_km) FILTER (WHERE o.read_at > w2.f))
                      FROM vehicle_odometer o, win w2 WHERE o.vehicle_id = v.id)
              FROM vehicle v
              CROSS JOIN win w
              LEFT JOIN v_tco_entry e ON e.vehicle_id = v.id AND e.occurred_on >= w.f
             WHERE v.org_unit_id IN (:s) AND v.archived_at IS NULL
             GROUP BY v.id, v.registration, v.make, v.model, v.direction""";

    @Transactional(readOnly = true)
    public List<VehicleCost> costs(int months) {
        int m = Math.max(1, Math.min(60, months));
        List<UUID> scope = ops.scope("cost:read");
        if (scope.isEmpty()) return List.of();
        List<Object[]> raw = jdbc.query(COST_SQL, new MapSqlParameterSource("m", m).addValue("s", scope), (rs, i) -> new Object[]{
                rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBigDecimal(5), rs.getBigDecimal(6),
                rs.getBigDecimal(7), rs.getBigDecimal(8), rs.getBigDecimal(9), rs.getBigDecimal(10)});
        List<BigDecimal> perKm = new ArrayList<>();
        for (Object[] r : raw) {
            BigDecimal total = sum(r);
            BigDecimal km = (BigDecimal) r[9];
            if (km != null && km.compareTo(BigDecimal.valueOf(100)) >= 0 && total.signum() > 0) perKm.add(total.divide(km, 0, RoundingMode.HALF_UP));
        }
        BigDecimal median = median(perKm);
        List<VehicleCost> out = new ArrayList<>();
        for (Object[] r : raw) {
            BigDecimal total = sum(r);
            BigDecimal km = (BigDecimal) r[9];
            BigDecimal cpk = km != null && km.compareTo(BigDecimal.valueOf(100)) >= 0 ? total.divide(km, 0, RoundingMode.HALF_UP) : null;
            Integer index = cpk != null && median != null && median.signum() > 0
                    ? cpk.multiply(BigDecimal.valueOf(100)).divide(median, 0, RoundingMode.HALF_UP).intValue() : null;
            out.add(new VehicleCost((UUID) r[0], (String) r[1], (String) r[2], (String) r[3], (BigDecimal) r[4], (BigDecimal) r[5],
                    (BigDecimal) r[6], (BigDecimal) r[7], (BigDecimal) r[8], total, km, cpk, median, index));
        }
        out.sort(Comparator.comparing(VehicleCost::totalXaf).reversed());
        return out;
    }

    // ---------------------------------------------------------------- renouvellement

    static final String REPLACEMENT_SQL = """
            SELECT v.id, v.registration, v.make || ' ' || v.model, v.direction,
                   CASE WHEN v.acquired_on IS NOT NULL THEN extract(year FROM age(current_date, v.acquired_on))::int
                        WHEN v.model_year IS NOT NULL THEN extract(year FROM current_date)::int - v.model_year END,
                   (SELECT value_km FROM vehicle_odometer o WHERE o.vehicle_id = v.id ORDER BY counter_epoch DESC, read_at DESC LIMIT 1),
                   (SELECT coalesce(sum(e.amount_xaf), 0) FROM v_tco_entry e
                     WHERE e.vehicle_id = v.id AND e.kind IN ('MAINTENANCE','OIL','PIECES') AND e.occurred_on >= current_date - 365),
                   (SELECT coalesce(sum(
                           extract(epoch FROM (least(coalesce(mo.immobilised_to, now()), now())
                                              - greatest(mo.immobilised_from, now() - interval '365 days'))) / 86400), 0)::int
                      FROM maintenance_order mo WHERE mo.vehicle_id = v.id AND mo.immobilised_from IS NOT NULL
                       AND coalesce(mo.immobilised_to, now()) > now() - interval '365 days'),
                   (SELECT count(*) FROM vehicle_incident i WHERE i.vehicle_id = v.id AND i.severity = 'GRAVE'
                       AND i.occurred_at > now() - interval '24 months')::int
              FROM vehicle v
             WHERE v.org_unit_id IN (:s) AND v.archived_at IS NULL""";

    @Transactional(readOnly = true)
    public List<Replacement> replacement() {
        List<UUID> scope = ops.scope("cost:read");
        if (scope.isEmpty()) return List.of();
        java.util.Map<UUID, VehicleCost> cost = new java.util.HashMap<>();
        for (VehicleCost c : costs(12)) cost.put(c.vehicleId(), c);
        List<Replacement> out = jdbc.query(REPLACEMENT_SQL, new MapSqlParameterSource("s", scope), (rs, i) -> {
            UUID id = rs.getObject(1, UUID.class);
            Integer age = (Integer) rs.getObject(5);
            BigDecimal km = rs.getBigDecimal(6);
            BigDecimal maint = rs.getBigDecimal(7);
            int immo = rs.getInt(8);
            int grave = rs.getInt(9);
            VehicleCost c = cost.get(id);
            BigDecimal cpk = c == null ? null : c.costPerKm();
            Integer index = c == null ? null : c.costPerKmIndex();
            int score = 0;
            List<String> reasons = new ArrayList<>();
            if (age != null && age >= 10) { score += 40; reasons.add(age + " ans (≥ 10)"); }
            else if (age != null && age >= 7) { score += 25; reasons.add(age + " ans (≥ 7)"); }
            if (km != null && km.compareTo(BigDecimal.valueOf(300000)) >= 0) { score += 35; reasons.add("plus de 300 000 km"); }
            else if (km != null && km.compareTo(BigDecimal.valueOf(200000)) >= 0) { score += 20; reasons.add("plus de 200 000 km"); }
            if (index != null && index >= 150) { score += 20; reasons.add("coût au km " + index + " % de la médiane du parc"); }
            if (immo >= 30) { score += 15; reasons.add(immo + " jours d'immobilisation sur 12 mois"); }
            if (grave > 0) { score += 10; reasons.add(grave + " sinistre(s) grave(s) en 24 mois"); }
            score = Math.min(100, score);
            String reco = score >= 60 ? "A_REMPLACER" : score >= 35 ? "A_SURVEILLER" : "CONSERVER";
            if (age == null && km == null) reasons.add("âge et kilométrage inconnus : renseignez-les pour une évaluation fiable");
            return new Replacement(id, rs.getString(2), rs.getString(3), rs.getString(4), age, km, cpk, maint, immo, grave, score, reco, reasons);
        });
        return out.stream().sorted(Comparator.comparingInt(Replacement::score).reversed()).toList();
    }

    // ---------------------------------------------------------------- conduite (points GPS de mission uniquement)

    static final String DRIVING_SQL = """
            WITH pts AS (
                SELECT m.driver_id, p.mission_id, p.recorded_at, p.position, p.speed_mps,
                       lag(p.position) OVER w AS prev_pos, lag(p.speed_mps) OVER w AS prev_speed, lag(p.recorded_at) OVER w AS prev_at
                  FROM location_point p JOIN mission m ON m.id = p.mission_id
                 WHERE m.org_unit_id IN (:s) AND p.recorded_at > now() - make_interval(days => :d)
                   AND p.quality_state IN ('VALID','UNQUALIFIED')
                WINDOW w AS (PARTITION BY p.mission_id ORDER BY p.recorded_at)
            ),
            seg AS (
                SELECT driver_id, mission_id, speed_mps,
                       CASE WHEN prev_pos IS NULL THEN 0 ELSE ST_Distance(position, prev_pos) END AS dist_m,
                       extract(epoch FROM recorded_at - prev_at) AS dt,
                       speed_mps - prev_speed AS dv,
                       (speed_mps * 3.6 > :limit) AND coalesce(prev_speed * 3.6 <= :limit, true) AS speeding_start
                  FROM pts
            )
            SELECT d.id, d.full_name, count(DISTINCT s.mission_id)::int,
                   round((sum(s.dist_m) / 1000)::numeric, 1),
                   round((max(s.speed_mps) * 3.6)::numeric, 0),
                   count(*) FILTER (WHERE s.speeding_start)::int,
                   count(*) FILTER (WHERE s.dt BETWEEN 1 AND 10 AND s.dv / s.dt < -3.5)::int,
                   count(*) FILTER (WHERE s.dt BETWEEN 1 AND 10 AND s.dv / s.dt > 3.0)::int
              FROM seg s JOIN driver d ON d.id = s.driver_id
             GROUP BY d.id, d.full_name""";

    @Transactional(readOnly = true)
    public List<DriverBehaviour> driving(int days, int speedLimitKmh) {
        int d = Math.max(7, Math.min(365, days));
        int limit = Math.max(50, Math.min(130, speedLimitKmh));
        List<UUID> scope = ops.scope("gps:read");
        if (scope.isEmpty()) return List.of();
        List<DriverBehaviour> l = jdbc.query(DRIVING_SQL, new MapSqlParameterSource("s", scope).addValue("d", d).addValue("limit", limit),
                (rs, i) -> {
                    BigDecimal km = rs.getBigDecimal(4);
                    int speeding = rs.getInt(6);
                    int brakes = rs.getInt(7);
                    int accels = rs.getInt(8);
                    Integer score = null;
                    String level = "DONNEES_INSUFFISANTES";
                    if (km != null && km.compareTo(BigDecimal.valueOf(10)) >= 0) {
                        double per100 = 100.0 / km.doubleValue();
                        double s = 100 - speeding * per100 * 8 - brakes * per100 * 4 - accels * per100 * 3;
                        score = (int) Math.max(0, Math.min(100, Math.round(s)));
                        level = score >= 85 ? "EXEMPLAIRE" : score >= 70 ? "BON" : score >= 50 ? "A_ACCOMPAGNER" : "A_RISQUE";
                    }
                    return new DriverBehaviour(rs.getObject(1, UUID.class), rs.getString(2), rs.getInt(3), km, rs.getBigDecimal(5),
                            speeding, brakes, accels, score, level);
                });
        return l.stream().sorted(Comparator.comparing((DriverBehaviour b) -> b.score() == null ? 1000 : b.score())).toList();
    }

    // ---------------------------------------------------------------- utilitaires

    private static BigDecimal sum(Object[] r) {
        BigDecimal t = BigDecimal.ZERO;
        for (int i = 4; i <= 8; i++) if (r[i] != null) t = t.add((BigDecimal) r[i]);
        return t;
    }

    static BigDecimal median(List<BigDecimal> l) {
        if (l.isEmpty()) return null;
        List<BigDecimal> s = l.stream().sorted().toList();
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : s.get(n / 2 - 1).add(s.get(n / 2)).divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
    }
}
