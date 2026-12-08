package cm.camtel.nextfleet.api.fleetops;

import cm.camtel.nextfleet.api.audit.AuditService;
import cm.camtel.nextfleet.api.common.ApiExceptionHandler.NotFoundException;
import cm.camtel.nextfleet.api.identity.AccessService;
import cm.camtel.nextfleet.api.identity.AuthenticatedUser;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.blank;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.sql;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.ts;

/**
 * Réservation des véhicules de pool (motor pool) : demande → validation par un autre que le demandeur → remise des clés
 * (kilométrage et carburant au départ) → retour (kilométrage, carburant, dommages). Un véhicule n'est jamais engagé deux
 * fois sur la même période (contrainte d'exclusion en base) ni réservé pendant une mission autorisée ou en cours.
 * Les détails d'une réservation (objet, destination, demandeur) ne sont visibles que de son demandeur et des valideurs :
 * les autres voient seulement le créneau occupé.
 */
@Service
public class BookingService {

    public record BookingView(UUID id, String reference, UUID vehicleId, String registration, String vehicleLabel,
                              Instant start, Instant end, String status, String purpose, String destination, Integer passengers,
                              String requestedBy, boolean mine, UUID driverId, String driverName, String decidedBy, String decisionNote,
                              Instant handedOverAt, BigDecimal odometerOutKm, Integer fuelOutPct, Instant returnedAt,
                              BigDecimal odometerInKm, Integer fuelInPct, String returnNote, boolean damageReported,
                              BigDecimal distanceKm, boolean canDecide, boolean detailsHidden) { }

    public record BookingCreate(UUID vehicleId, Instant start, Instant end, String purpose, String destination,
                                Integer passengers, UUID driverId) { }

    public record Decision(boolean approve, String note) { }

    public record Handover(BigDecimal odometerKm, Integer fuelPct) { }

    public record Return(BigDecimal odometerKm, Integer fuelPct, String note, boolean damage) { }

    public record Availability(UUID vehicleId, String registration, String label, String category, Integer seats,
                               boolean free, String reason, BigDecimal lastKm) { }

    private static final String SELECT = """
            SELECT b.id, b.reference, b.vehicle_id, v.registration, v.make || ' ' || v.model, lower(b.period), upper(b.period),
                   b.status, b.purpose, b.destination, b.passengers, rq.display_name, b.requested_by, b.driver_id, d.full_name,
                   dc.display_name, b.decision_note, b.handed_over_at, b.odometer_out_km, b.fuel_out_pct, b.returned_at,
                   b.odometer_in_km, b.fuel_in_pct, b.return_note, b.damage_reported, b.org_unit_id
              FROM vehicle_booking b
              JOIN vehicle v ON v.id = b.vehicle_id
              JOIN app_user rq ON rq.id = b.requested_by
              LEFT JOIN driver d ON d.id = b.driver_id
              LEFT JOIN app_user dc ON dc.id = b.decided_by
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final AuditService audit;
    private final OpsSupport ops;

    public BookingService(NamedParameterJdbcTemplate jdbc, AccessService access, AuditService audit, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.ops = ops;
    }

    @Transactional(readOnly = true)
    public List<BookingView> list(Instant from, Instant to, String status, UUID vehicleId, boolean mineOnly) {
        AuthenticatedUser me = access.currentUser();
        List<UUID> scope = ops.scope("vehicle:read", "booking:request", "booking:approve");
        if (scope.isEmpty()) return List.of();
        List<UUID> approver = access.scopeFor("booking:approve");
        Instant f = from != null ? from : Instant.now().minus(Duration.ofDays(30));
        Instant t = to != null ? to : f.plus(Duration.ofDays(90));
        return jdbc.query(SELECT + """
                 WHERE b.org_unit_id IN (:s) AND b.period && tstzrange(:f, :t)
                   AND (CAST(:st AS text) IS NULL OR b.status = :st)
                   AND (CAST(:v AS uuid) IS NULL OR b.vehicle_id = :v)
                   AND (NOT :mine OR b.requested_by = :me)
                 ORDER BY lower(b.period) LIMIT 1000""",
                new MapSqlParameterSource("s", scope).addValue("f", sql(f)).addValue("t", sql(t)).addValue("st", blank(status))
                        .addValue("v", vehicleId).addValue("mine", mineOnly).addValue("me", me.userId()),
                (rs, i) -> map(rs, me.userId(), approver));
    }

    /** Véhicules réservables sur un créneau, avec la raison quand ils ne le sont pas. */
    @Transactional(readOnly = true)
    public List<Availability> availability(Instant start, Instant end) {
        checkPeriod(start, end, false);
        List<UUID> scope = ops.scope("booking:request", "booking:approve");
        if (scope.isEmpty()) return List.of();
        return jdbc.query("""
                SELECT v.id, v.registration, v.make || ' ' || v.model, v.category, v.status,
                       (SELECT b.reference FROM vehicle_booking b WHERE b.vehicle_id = v.id AND b.status IN ('APPROUVEE','REMISE')
                           AND b.period && tstzrange(:s, :e) LIMIT 1),
                       (SELECT m.reference FROM mission m WHERE m.vehicle_id = v.id AND m.status IN ('AUTHORIZED','ACTIVE')
                           AND tstzrange(m.planned_start, m.planned_end) && tstzrange(:s, :e) LIMIT 1),
                       (SELECT value_km FROM vehicle_odometer o WHERE o.vehicle_id = v.id ORDER BY counter_epoch DESC, read_at DESC LIMIT 1)
                  FROM vehicle v
                 WHERE v.org_unit_id IN (:sc) AND v.archived_at IS NULL
                 ORDER BY v.registration_normalized""",
                new MapSqlParameterSource("s", sql(start)).addValue("e", sql(end)).addValue("sc", scope), (rs, i) -> {
                    String vStatus = rs.getString(5);
                    String booking = rs.getString(6);
                    String mission = rs.getString(7);
                    String reason = null;
                    if ("MAINTENANCE".equals(vStatus)) reason = "À l'atelier";
                    else if ("OUT_OF_SERVICE".equals(vStatus)) reason = "Hors service";
                    else if (booking != null) reason = "Réservé (" + booking + ")";
                    else if (mission != null) reason = "En mission (" + mission + ")";
                    String cat = rs.getString(4);
                    return new Availability(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), cat, seats(cat),
                            reason == null, reason, rs.getBigDecimal(8));
                });
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public BookingView create(BookingCreate c) {
        AuthenticatedUser me = access.currentUser();
        UUID org = ops.vehicleOrg(c.vehicleId());
        access.require("booking:request", org, "vehicle_booking", "new");
        checkPeriod(c.start(), c.end(), true);
        if (c.purpose() == null || c.purpose().strip().length() < 3) throw new IllegalArgumentException("Objet du déplacement obligatoire.");
        if (c.passengers() != null && (c.passengers() < 0 || c.passengers() > 60)) throw new IllegalArgumentException("Nombre de passagers invalide.");
        String vStatus = jdbc.queryForObject("SELECT status FROM vehicle WHERE id = :v", new MapSqlParameterSource("v", c.vehicleId()), String.class);
        if ("MAINTENANCE".equals(vStatus) || "OUT_OF_SERVICE".equals(vStatus)) {
            throw new IllegalStateException("Ce véhicule est indisponible (" + ("MAINTENANCE".equals(vStatus) ? "à l'atelier" : "hors service") + ").");
        }
        conflicts(c.vehicleId(), c.start(), c.end(), null);
        UUID driver = c.driverId();
        if (driver != null) {
            Integer ok = jdbc.queryForObject("SELECT count(*) FROM driver WHERE id = :d AND org_unit_id = :o AND archived_at IS NULL",
                    new MapSqlParameterSource("d", driver).addValue("o", org), Integer.class);
            if (ok == null || ok == 0) throw new IllegalArgumentException("Conducteur inconnu dans cette entité.");
        } else {
            driver = ops.driverOfUser(me.userId());
        }
        String ref = ops.nextReference("RES", "vehicle_booking");
        UUID id = jdbc.queryForObject("""
                INSERT INTO vehicle_booking(reference, vehicle_id, org_unit_id, requested_by, driver_id, period, purpose, destination, passengers)
                VALUES (:r, :v, :o, :me, :d, tstzrange(:s, :e, '[)'), :p, :dest, :n) RETURNING id""",
                new MapSqlParameterSource("r", ref).addValue("v", c.vehicleId()).addValue("o", org).addValue("me", me.userId())
                        .addValue("d", driver).addValue("s", sql(c.start())).addValue("e", sql(c.end()))
                        .addValue("p", c.purpose().strip()).addValue("dest", blank(c.destination())).addValue("n", c.passengers()), UUID.class);
        BookingView v = find(id);
        audit.record(me.userId(), "CREATE", "vehicle_booking", id.toString(), null, null, v);
        return v;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public BookingView decide(UUID id, Decision d) {
        AuthenticatedUser me = access.currentUser();
        Row r = row(id);
        access.require("booking:approve", r.org, "vehicle_booking", id.toString());
        if (r.requestedBy.equals(me.userId())) {
            throw new AccessDeniedException("Une réservation est validée par une autre personne que son demandeur.");
        }
        if (!"DEMANDEE".equals(r.status)) throw new IllegalStateException("Cette réservation a déjà été traitée.");
        BookingView before = find(id);
        if (d.approve()) {
            conflicts(before.vehicleId(), before.start(), before.end(), id);
            update(id, "DEMANDEE", "status = 'APPROUVEE', decided_by = :me, decided_at = now(), decision_note = :n",
                    new MapSqlParameterSource("me", me.userId()).addValue("n", blank(d.note())));
        } else {
            OpsSupport.reason(d.note(), "Motif du refus");
            update(id, "DEMANDEE", "status = 'REFUSEE', decided_by = :me, decided_at = now(), decision_note = :n",
                    new MapSqlParameterSource("me", me.userId()).addValue("n", d.note().strip()));
        }
        BookingView after = find(id);
        audit.record(me.userId(), d.approve() ? "APPROVE" : "REJECT", "vehicle_booking", id.toString(), blank(d.note()), before, after);
        return after;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public BookingView cancel(UUID id, String why) {
        AuthenticatedUser me = access.currentUser();
        Row r = row(id);
        if (!r.requestedBy.equals(me.userId())) access.require("booking:approve", r.org, "vehicle_booking", id.toString());
        if (!"DEMANDEE".equals(r.status) && !"APPROUVEE".equals(r.status)) {
            throw new IllegalStateException("Seule une réservation demandée ou validée peut être annulée.");
        }
        OpsSupport.reason(why, "Motif d'annulation");
        BookingView before = find(id);
        update(id, r.status, "status = 'ANNULEE', decision_note = coalesce(decision_note || ' — ', '') || :n",
                new MapSqlParameterSource("n", "Annulée : " + why.strip()));
        BookingView after = find(id);
        audit.record(me.userId(), "CANCEL", "vehicle_booking", id.toString(), why.strip(), before, after);
        return after;
    }

    /** Remise des clés : kilométrage et niveau de carburant au départ. */
    @Transactional(noRollbackFor = AccessDeniedException.class)
    public BookingView handover(UUID id, Handover h) {
        AuthenticatedUser me = access.currentUser();
        Row r = row(id);
        access.require("booking:approve", r.org, "vehicle_booking", id.toString());
        if (!"APPROUVEE".equals(r.status)) throw new IllegalStateException("Les clés se remettent pour une réservation validée.");
        if (h.odometerKm() == null) throw new IllegalArgumentException("Kilométrage au départ obligatoire.");
        pct(h.fuelPct());
        BookingView before = find(id);
        ops.recordOdometer(before.vehicleId(), h.odometerKm(), me.userId(), "Remise des clés " + before.reference());
        update(id, "APPROUVEE", "status = 'REMISE', handed_over_at = now(), handed_over_by = :me, odometer_out_km = :km, fuel_out_pct = :f",
                new MapSqlParameterSource("me", me.userId()).addValue("km", h.odometerKm()).addValue("f", h.fuelPct()));
        BookingView after = find(id);
        audit.record(me.userId(), "HANDOVER", "vehicle_booking", id.toString(), null, before, after);
        return after;
    }

    /** Retour du véhicule : kilométrage (jamais inférieur au départ), carburant, remarques, dommages constatés. */
    @Transactional(noRollbackFor = AccessDeniedException.class)
    public BookingView giveBack(UUID id, Return ret) {
        AuthenticatedUser me = access.currentUser();
        Row r = row(id);
        access.require("booking:approve", r.org, "vehicle_booking", id.toString());
        if (!"REMISE".equals(r.status)) throw new IllegalStateException("Ce véhicule n'a pas été remis.");
        BookingView before = find(id);
        if (ret.odometerKm() == null) throw new IllegalArgumentException("Kilométrage au retour obligatoire.");
        if (ret.odometerKm().compareTo(before.odometerOutKm()) < 0) {
            throw new IllegalArgumentException("Le kilométrage au retour est inférieur à celui du départ ("
                    + before.odometerOutKm().stripTrailingZeros().toPlainString() + " km).");
        }
        pct(ret.fuelPct());
        if (ret.damage() && (ret.note() == null || ret.note().strip().length() < 5)) {
            throw new IllegalArgumentException("Décrivez le dommage constaté (5 caractères au moins).");
        }
        ops.recordOdometer(before.vehicleId(), ret.odometerKm(), me.userId(), "Retour " + before.reference());
        update(id, "REMISE", """
                status = 'RETOURNEE', returned_at = now(), odometer_in_km = :km, fuel_in_pct = :f, return_note = :n, damage_reported = :dmg""",
                new MapSqlParameterSource("km", ret.odometerKm()).addValue("f", ret.fuelPct()).addValue("n", blank(ret.note()))
                        .addValue("dmg", ret.damage()));
        BookingView after = find(id);
        audit.record(me.userId(), "RETURN", "vehicle_booking", id.toString(), blank(ret.note()), before, after);
        return after;
    }

    // ---------------------------------------------------------------- interne

    private record Row(UUID org, UUID requestedBy, String status) { }

    private Row row(UUID id) {
        List<Row> l = jdbc.query("SELECT org_unit_id, requested_by, status FROM vehicle_booking WHERE id = :id",
                new MapSqlParameterSource("id", id), (rs, i) -> new Row(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3)));
        if (l.isEmpty()) throw new NotFoundException("Réservation introuvable.");
        return l.get(0);
    }

    private void update(UUID id, String expected, String set, MapSqlParameterSource p) {
        int n = jdbc.update("UPDATE vehicle_booking SET " + set + ", version = version + 1 WHERE id = :id AND status = :expected",
                p.addValue("id", id).addValue("expected", expected));
        if (n == 0) throw new IllegalStateException("La réservation a changé entre-temps ; actualisez.");
    }

    private BookingView find(UUID id) {
        AuthenticatedUser me = access.currentUser();
        List<UUID> approver = access.scopeFor("booking:approve");
        List<BookingView> l = jdbc.query(SELECT + " WHERE b.id = :id", new MapSqlParameterSource("id", id),
                (rs, i) -> map(rs, me.userId(), approver));
        if (l.isEmpty()) throw new NotFoundException("Réservation introuvable.");
        return l.get(0);
    }

    private void conflicts(UUID vehicleId, Instant start, Instant end, UUID self) {
        List<String> b = jdbc.queryForList("""
                SELECT reference FROM vehicle_booking WHERE vehicle_id = :v AND status IN ('APPROUVEE','REMISE')
                   AND period && tstzrange(:s, :e, '[)') AND (CAST(:self AS uuid) IS NULL OR id <> :self) LIMIT 1""",
                new MapSqlParameterSource("v", vehicleId).addValue("s", sql(start)).addValue("e", sql(end)).addValue("self", self), String.class);
        if (!b.isEmpty()) throw new IllegalStateException("Ce véhicule est déjà réservé sur ce créneau (" + b.get(0) + ").");
        List<String> m = jdbc.queryForList("""
                SELECT reference FROM mission WHERE vehicle_id = :v AND status IN ('AUTHORIZED','ACTIVE')
                   AND tstzrange(planned_start, planned_end) && tstzrange(:s, :e, '[)') LIMIT 1""",
                new MapSqlParameterSource("v", vehicleId).addValue("s", sql(start)).addValue("e", sql(end)), String.class);
        if (!m.isEmpty()) throw new IllegalStateException("Ce véhicule est engagé dans la mission " + m.get(0) + " sur ce créneau.");
    }

    private static void checkPeriod(Instant start, Instant end, boolean forCreation) {
        if (start == null || end == null) throw new IllegalArgumentException("Début et fin obligatoires.");
        if (!end.isAfter(start)) throw new IllegalArgumentException("La fin doit suivre le début.");
        if (Duration.between(start, end).compareTo(Duration.ofDays(31)) > 0) throw new IllegalArgumentException("Une réservation dure au plus 31 jours.");
        if (forCreation && start.isBefore(Instant.now().minus(Duration.ofHours(1)))) {
            throw new IllegalArgumentException("Le créneau est déjà passé.");
        }
    }

    private static void pct(Integer p) {
        if (p != null && (p < 0 || p > 100)) throw new IllegalArgumentException("Niveau de carburant entre 0 et 100 %.");
    }

    private static Integer seats(String category) {
        if (category == null) return null;
        return switch (category) {
            case "Minibus" -> 15;
            case "Moto" -> 2;
            case "Camion", "Fourgon" -> 3;
            default -> 5;
        };
    }

    private static BookingView map(java.sql.ResultSet rs, UUID me, List<UUID> approverScope) throws java.sql.SQLException {
        UUID requester = rs.getObject(13, UUID.class);
        UUID org = rs.getObject(26, UUID.class);
        boolean mine = me.equals(requester);
        boolean approver = approverScope.contains(org);
        boolean hide = !mine && !approver;
        BigDecimal out = rs.getBigDecimal(19);
        BigDecimal in = rs.getBigDecimal(22);
        String status = rs.getString(8);
        return new BookingView(rs.getObject(1, UUID.class), rs.getString(2), rs.getObject(3, UUID.class), rs.getString(4), rs.getString(5),
                ts(rs.getTimestamp(6)), ts(rs.getTimestamp(7)), status,
                hide ? null : rs.getString(9), hide ? null : rs.getString(10), hide ? null : (Integer) rs.getObject(11),
                hide ? "Réservé" : rs.getString(12), mine, hide ? null : rs.getObject(14, UUID.class), hide ? null : rs.getString(15),
                hide ? null : rs.getString(16), hide ? null : rs.getString(17), ts(rs.getTimestamp(18)), out,
                (Integer) rs.getObject(20), ts(rs.getTimestamp(21)), in, (Integer) rs.getObject(23), hide ? null : rs.getString(24),
                rs.getBoolean(25), out != null && in != null ? in.subtract(out) : null,
                approver && !mine && "DEMANDEE".equals(status), hide);
    }
}
