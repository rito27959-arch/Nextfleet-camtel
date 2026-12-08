package cm.camtel.nextfleet.api.fleetops;

import cm.camtel.nextfleet.api.audit.AuditService;
import cm.camtel.nextfleet.api.common.ApiExceptionHandler.NotFoundException;
import cm.camtel.nextfleet.api.files.FileService;
import cm.camtel.nextfleet.api.identity.AccessService;
import cm.camtel.nextfleet.api.identity.AuthenticatedUser;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.blank;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.sql;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.ts;

/**
 * Contraventions : l'avis est rattaché au véhicule ; NexFleet retrouve qui conduisait à l'heure de l'infraction
 * (mission démarrée, réservation remise, affectation du véhicule) — le gestionnaire peut corriger. Suivi du paiement,
 * de la contestation et de l'imputation éventuelle au conducteur.
 */
@Service
public class FineService {

    public record FineView(UUID id, UUID vehicleId, String registration, Instant offenceAt, String place, String offence,
                           String noticeNumber, BigDecimal amountXaf, LocalDate dueOn, String status, LocalDate paidOn,
                           boolean chargedToDriver, UUID driverId, String driverName, String driverSource, String note,
                           UUID fileId, String recordedBy, boolean overdue) { }

    public record FineCreate(UUID vehicleId, Instant offenceAt, String place, String offence, String noticeNumber,
                             BigDecimal amountXaf, LocalDate dueOn, UUID driverId, String note, UUID fileId) { }

    public record FineStatus(String status, LocalDate paidOn, Boolean chargedToDriver, String note) { }

    public record DriverAtTime(UUID driverId, String driverName, String source, String evidence) { }

    private static final String SELECT = """
            SELECT f.id, f.vehicle_id, v.registration, f.offence_at, f.place, f.offence, f.notice_number, f.amount_xaf, f.due_on,
                   f.status, f.paid_on, f.charged_to_driver, f.driver_id, d.full_name, f.driver_source, f.note, f.file_id,
                   u.display_name, f.org_unit_id
              FROM traffic_fine f
              JOIN vehicle v ON v.id = f.vehicle_id
              JOIN app_user u ON u.id = f.recorded_by
              LEFT JOIN driver d ON d.id = f.driver_id
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final AuditService audit;
    private final FileService files;
    private final OpsSupport ops;

    public FineService(NamedParameterJdbcTemplate jdbc, AccessService access, AuditService audit, FileService files, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.files = files;
        this.ops = ops;
    }

    @Transactional(readOnly = true)
    public List<FineView> list(String status, UUID vehicleId) {
        AuthenticatedUser me = access.currentUser();
        List<UUID> scope = ops.scope("fine:manage", "cost:read");
        UUID myDriver = ops.driverOfUser(me.userId());
        if (scope.isEmpty() && myDriver == null) return List.of();
        // un conducteur voit les contraventions qui lui sont attribuées
        return jdbc.query(SELECT + """
                 WHERE (f.org_unit_id IN (:s) OR (CAST(:d AS uuid) IS NOT NULL AND f.driver_id = :d))
                   AND (CAST(:st AS text) IS NULL OR f.status = :st)
                   AND (CAST(:v AS uuid) IS NULL OR f.vehicle_id = :v)
                 ORDER BY CASE f.status WHEN 'A_PAYER' THEN 0 WHEN 'CONTESTEE' THEN 1 ELSE 2 END, f.offence_at DESC LIMIT 500""",
                new MapSqlParameterSource("s", scope.isEmpty() ? List.of(new UUID(0, 0)) : scope).addValue("d", myDriver)
                        .addValue("st", blank(status)).addValue("v", vehicleId), (rs, i) -> map(rs));
    }

    /** Qui conduisait ce véhicule à cet instant ? Mission, puis réservation, puis affectation. */
    @Transactional(readOnly = true, noRollbackFor = AccessDeniedException.class)
    public DriverAtTime whoDrove(UUID vehicleId, Instant at) {
        UUID org = ops.vehicleOrg(vehicleId);
        ops.requireAny(org, "vehicle", vehicleId.toString(), "fine:manage", "incident:manage");
        return resolve(vehicleId, at == null ? Instant.now() : at);
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public FineView create(FineCreate c) {
        AuthenticatedUser me = access.currentUser();
        UUID org = ops.vehicleOrg(c.vehicleId());
        access.require("fine:manage", org, "traffic_fine", "new");
        if (c.offenceAt() == null) throw new IllegalArgumentException("Date et heure de l'infraction obligatoires.");
        if (c.offenceAt().isAfter(Instant.now())) throw new IllegalArgumentException("L'infraction ne peut pas être future.");
        if (c.offence() == null || c.offence().strip().length() < 3) throw new IllegalArgumentException("Nature de l'infraction obligatoire.");
        if (c.amountXaf() == null || c.amountXaf().signum() <= 0) throw new IllegalArgumentException("Montant obligatoire.");
        if (c.fileId() != null) files.requireAttachable(c.fileId(), "FINE", org);
        DriverAtTime who;
        if (c.driverId() != null) {
            Integer ok = jdbc.queryForObject("SELECT count(*) FROM driver WHERE id = :d AND org_unit_id = :o",
                    new MapSqlParameterSource("d", c.driverId()).addValue("o", org), Integer.class);
            if (ok == null || ok == 0) throw new IllegalArgumentException("Conducteur inconnu dans cette entité.");
            who = new DriverAtTime(c.driverId(), null, "SAISIE", null);
        } else {
            who = resolve(c.vehicleId(), c.offenceAt());
        }
        UUID id = jdbc.queryForObject("""
                INSERT INTO traffic_fine(vehicle_id, org_unit_id, driver_id, driver_source, offence_at, place, offence, notice_number,
                                         amount_xaf, due_on, note, file_id, recorded_by)
                VALUES (:v, :o, :d, :src, :at, :pl, :off, :num, :amt, :due, :n, :f, :me) RETURNING id""",
                new MapSqlParameterSource("v", c.vehicleId()).addValue("o", org).addValue("d", who.driverId()).addValue("src", who.source())
                        .addValue("at", sql(c.offenceAt())).addValue("pl", blank(c.place())).addValue("off", c.offence().strip())
                        .addValue("num", blank(c.noticeNumber())).addValue("amt", c.amountXaf()).addValue("due", c.dueOn())
                        .addValue("n", blank(c.note())).addValue("f", c.fileId()).addValue("me", me.userId()), UUID.class);
        FineView v = find(id);
        audit.record(me.userId(), "CREATE", "traffic_fine", id.toString(), null, null, v);
        return v;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public FineView setStatus(UUID id, FineStatus s) {
        AuthenticatedUser me = access.currentUser();
        FineView before = find(id);
        UUID org = jdbc.queryForObject("SELECT org_unit_id FROM traffic_fine WHERE id = :id", new MapSqlParameterSource("id", id), UUID.class);
        access.require("fine:manage", org, "traffic_fine", id.toString());
        String to = blank(s.status()) == null ? before.status() : s.status().strip();
        if (!List.of("A_PAYER", "PAYEE", "CONTESTEE", "ANNULEE").contains(to)) throw new IllegalArgumentException("Statut inconnu.");
        if ("PAYEE".equals(before.status()) && !"PAYEE".equals(to)) throw new IllegalStateException("Une contravention payée ne change plus de statut.");
        LocalDate paid = "PAYEE".equals(to) ? (s.paidOn() != null ? s.paidOn() : LocalDate.now(OpsSupport.DOUALA)) : null;
        boolean charged = s.chargedToDriver() != null ? s.chargedToDriver() : before.chargedToDriver();
        if (charged && before.driverId() == null) throw new IllegalArgumentException("Aucun conducteur identifié : imputation impossible.");
        if (("ANNULEE".equals(to) || "CONTESTEE".equals(to)) && !to.equals(before.status())) OpsSupport.reason(s.note(), "Motif");
        jdbc.update("""
                UPDATE traffic_fine SET status = :st, paid_on = :p, charged_to_driver = :c,
                       note = CASE WHEN CAST(:n AS text) IS NULL THEN note ELSE coalesce(note || ' — ', '') || CAST(:n AS text) END, version = version + 1
                 WHERE id = :id""",
                new MapSqlParameterSource("st", to).addValue("p", paid).addValue("c", charged).addValue("n", blank(s.note())).addValue("id", id));
        FineView after = find(id);
        audit.record(me.userId(), "STATUS_" + to, "traffic_fine", id.toString(), blank(s.note()), before, after);
        return after;
    }

    // ---------------------------------------------------------------- interne

    private DriverAtTime resolve(UUID vehicleId, Instant at) {
        MapSqlParameterSource p = new MapSqlParameterSource("v", vehicleId).addValue("at", sql(at));
        List<Map<String, Object>> m = jdbc.queryForList("""
                SELECT m.driver_id, d.full_name, m.reference FROM mission m JOIN driver d ON d.id = m.driver_id
                 WHERE m.vehicle_id = :v AND m.started_at IS NOT NULL AND m.started_at <= :at
                   AND coalesce(m.finished_at, 'infinity') >= :at ORDER BY m.started_at DESC LIMIT 1""", p);
        if (!m.isEmpty()) return new DriverAtTime((UUID) m.get(0).get("driver_id"), (String) m.get(0).get("full_name"), "MISSION",
                "Mission " + m.get(0).get("reference"));
        List<Map<String, Object>> b = jdbc.queryForList("""
                SELECT b.driver_id, d.full_name, b.reference FROM vehicle_booking b JOIN driver d ON d.id = b.driver_id
                 WHERE b.vehicle_id = :v AND b.status IN ('REMISE','RETOURNEE') AND b.handed_over_at <= :at
                   AND coalesce(b.returned_at, 'infinity') >= :at ORDER BY b.handed_over_at DESC LIMIT 1""", p);
        if (!b.isEmpty()) return new DriverAtTime((UUID) b.get(0).get("driver_id"), (String) b.get(0).get("full_name"), "RESERVATION",
                "Réservation " + b.get(0).get("reference"));
        List<Map<String, Object>> a = jdbc.queryForList("""
                SELECT a.driver_id, d.full_name FROM vehicle_assignment a JOIN driver d ON d.id = a.driver_id
                 WHERE a.vehicle_id = :v AND a.driver_id IS NOT NULL AND a.period @> CAST(:at AS timestamptz) LIMIT 1""", p);
        if (!a.isEmpty()) return new DriverAtTime((UUID) a.get(0).get("driver_id"), (String) a.get(0).get("full_name"), "AFFECTATION",
                "Affectation du véhicule");
        return new DriverAtTime(null, null, "INCONNU", null);
    }

    private FineView find(UUID id) {
        List<Object[]> l = jdbc.query(SELECT + " WHERE f.id = :id", new MapSqlParameterSource("id", id),
                (rs, i) -> new Object[]{map(rs), rs.getObject(19, UUID.class)});
        if (l.isEmpty()) throw new NotFoundException("Contravention introuvable.");
        FineView v = (FineView) l.get(0)[0];
        UUID org = (UUID) l.get(0)[1];
        if (!ops.scope("fine:manage", "cost:read").contains(org)) {
            UUID d = ops.driverOfUser(access.currentUser().userId());
            if (d == null || !d.equals(v.driverId())) access.require("fine:manage", org, "traffic_fine", id.toString());
        }
        return v;
    }

    private static FineView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        LocalDate due = rs.getObject(9, LocalDate.class);
        String status = rs.getString(10);
        return new FineView(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), ts(rs.getTimestamp(4)),
                rs.getString(5), rs.getString(6), rs.getString(7), rs.getBigDecimal(8), due, status, rs.getObject(11, LocalDate.class),
                rs.getBoolean(12), rs.getObject(13, UUID.class), rs.getString(14), rs.getString(15), rs.getString(16),
                rs.getObject(17, UUID.class), rs.getString(18),
                "A_PAYER".equals(status) && due != null && due.isBefore(LocalDate.now(OpsSupport.DOUALA)));
    }
}
