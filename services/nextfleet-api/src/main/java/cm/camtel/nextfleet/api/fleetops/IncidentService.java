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
import java.sql.Array;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.blank;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.sql;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.ts;

/**
 * Sinistres et dommages : déclaration (conducteur, atelier, gestionnaire) avec photos, conducteur retrouvé à partir de la
 * mission ou de la réservation en cours au moment des faits, véhicule mis hors service s'il n'est plus roulant ; instruction
 * par le gestionnaire (expertise, déclaration à l'assureur, réparation reliée à un ordre d'intervention, clôture avec coût
 * final et part remboursée).
 */
@Service
public class IncidentService {

    public record IncidentView(UUID id, String reference, UUID vehicleId, String registration, String vehicleLabel, String kind,
                               String severity, Instant occurredAt, String place, String description, boolean injuries,
                               boolean thirdParty, String thirdPartyInfo, String policeReportRef, boolean vehicleDrivable,
                               String status, String insurerClaimRef, BigDecimal estimatedCostXaf, BigDecimal finalCostXaf,
                               BigDecimal insurerPaidXaf, BigDecimal netCostXaf, String responsibility, UUID driverId, String driverName,
                               String driverSource, UUID maintenanceOrderId, List<UUID> photoFileIds, String declaredBy,
                               Instant createdAt, String closingNote, List<String> nextStatuses) { }

    public record IncidentCreate(UUID vehicleId, String kind, String severity, Instant occurredAt, String place,
                                 String description, boolean injuries, boolean thirdParty, String thirdPartyInfo,
                                 String policeReportRef, Boolean vehicleDrivable, UUID driverId, List<UUID> photoFileIds) { }

    public record IncidentUpdate(String status, String insurerClaimRef, BigDecimal estimatedCostXaf, BigDecimal finalCostXaf,
                                 BigDecimal insurerPaidXaf, String responsibility, String closingNote, boolean createWorkOrder) { }

    static final Map<String, Set<String>> NEXT = Map.of(
            "DECLARE", Set.of("EN_EXPERTISE", "EN_REPARATION", "CLOS", "CLASSE_SANS_SUITE"),
            "EN_EXPERTISE", Set.of("EN_REPARATION", "CLOS", "CLASSE_SANS_SUITE"),
            "EN_REPARATION", Set.of("CLOS"),
            "CLOS", Set.of(),
            "CLASSE_SANS_SUITE", Set.of());

    private static final List<String> KINDS = List.of("ACCIDENT", "DOMMAGE", "BRIS_DE_GLACE", "VOL", "VANDALISME", "AUTRE");
    private static final List<String> SEVERITIES = List.of("MINEUR", "MOYEN", "GRAVE");
    private static final List<String> RESP = List.of("NON_DETERMINEE", "CAMTEL", "TIERS", "PARTAGEE");

    private static final String SELECT = """
            SELECT i.id, i.reference, i.vehicle_id, v.registration, v.make || ' ' || v.model, i.kind, i.severity, i.occurred_at, i.place,
                   i.description, i.injuries, i.third_party, i.third_party_info, i.police_report_ref, i.vehicle_drivable, i.status,
                   i.insurer_claim_ref, i.estimated_cost_xaf, i.final_cost_xaf, i.insurer_paid_xaf, i.responsibility, i.driver_id,
                   d.full_name, i.maintenance_order_id, i.photo_file_ids, u.display_name, i.created_at, i.closing_note, i.org_unit_id,
                   CASE WHEN i.mission_id IS NOT NULL THEN 'MISSION' WHEN i.booking_id IS NOT NULL THEN 'RESERVATION'
                        WHEN i.driver_id IS NOT NULL THEN 'SAISIE' ELSE 'INCONNU' END
              FROM vehicle_incident i
              JOIN vehicle v ON v.id = i.vehicle_id
              JOIN app_user u ON u.id = i.declared_by
              LEFT JOIN driver d ON d.id = i.driver_id
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final AuditService audit;
    private final FileService files;
    private final OpsSupport ops;

    public IncidentService(NamedParameterJdbcTemplate jdbc, AccessService access, AuditService audit, FileService files, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.files = files;
        this.ops = ops;
    }

    @Transactional(readOnly = true)
    public List<IncidentView> list(String status, UUID vehicleId, boolean openOnly) {
        AuthenticatedUser me = access.currentUser();
        List<UUID> scope = ops.scope("vehicle:read", "incident:manage");
        UUID myDriver = ops.driverOfUser(me.userId());
        // un conducteur sans lecture du parc voit au moins ce qu'il a déclaré ou ce qui le concerne
        return jdbc.query(SELECT + """
                 WHERE (i.org_unit_id IN (:s) OR i.declared_by = :me OR (CAST(:d AS uuid) IS NOT NULL AND i.driver_id = :d))
                   AND (CAST(:st AS text) IS NULL OR i.status = :st)
                   AND (CAST(:v AS uuid) IS NULL OR i.vehicle_id = :v)
                   AND (NOT :open OR i.status NOT IN ('CLOS','CLASSE_SANS_SUITE'))
                 ORDER BY CASE i.status WHEN 'DECLARE' THEN 0 WHEN 'EN_EXPERTISE' THEN 1 WHEN 'EN_REPARATION' THEN 2 ELSE 3 END,
                          i.occurred_at DESC LIMIT 500""",
                new MapSqlParameterSource("s", scope.isEmpty() ? List.of(new UUID(0, 0)) : scope).addValue("me", me.userId())
                        .addValue("d", myDriver).addValue("st", blank(status)).addValue("v", vehicleId).addValue("open", openOnly),
                (rs, i) -> map(rs));
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public IncidentView declare(IncidentCreate c) {
        AuthenticatedUser me = access.currentUser();
        UUID org = ops.vehicleOrg(c.vehicleId());
        access.require("incident:declare", org, "vehicle_incident", "new");
        if (c.kind() == null || !KINDS.contains(c.kind())) throw new IllegalArgumentException("Nature du sinistre inconnue.");
        if (c.severity() == null || !SEVERITIES.contains(c.severity())) throw new IllegalArgumentException("Gravité inconnue.");
        if (c.description() == null || c.description().strip().length() < 10) {
            throw new IllegalArgumentException("Décrivez les faits (10 caractères au moins).");
        }
        Instant at = c.occurredAt() != null ? c.occurredAt() : Instant.now();
        if (at.isAfter(Instant.now().plus(Duration.ofMinutes(30)))) throw new IllegalArgumentException("La date des faits ne peut pas être future.");
        if (c.thirdParty() && (c.thirdPartyInfo() == null || c.thirdPartyInfo().strip().length() < 3)) {
            throw new IllegalArgumentException("Coordonnées du tiers obligatoires (nom, immatriculation, assureur).");
        }
        boolean drivable = c.vehicleDrivable() == null || c.vehicleDrivable();
        List<UUID> photos = c.photoFileIds() == null ? List.of() : c.photoFileIds();
        if (photos.size() > 10) throw new IllegalArgumentException("10 photos au plus.");
        for (UUID f : photos) files.requireAttachable(f, "INCIDENT", org);

        // qui conduisait : mission en cours, sinon réservation remise, sinon conducteur indiqué, sinon le déclarant s'il conduit
        UUID missionId = null, bookingId = null, driver = null;
        List<Map<String, Object>> m = jdbc.queryForList("""
                SELECT id, driver_id FROM mission WHERE vehicle_id = :v AND started_at IS NOT NULL AND started_at <= :at
                   AND coalesce(finished_at, 'infinity') >= :at AND status IN ('ACTIVE','FINISHED') ORDER BY started_at DESC LIMIT 1""",
                new MapSqlParameterSource("v", c.vehicleId()).addValue("at", sql(at)));
        if (!m.isEmpty()) {
            missionId = (UUID) m.get(0).get("id");
            driver = (UUID) m.get(0).get("driver_id");
        } else {
            List<Map<String, Object>> b = jdbc.queryForList("""
                    SELECT id, driver_id FROM vehicle_booking WHERE vehicle_id = :v AND status IN ('REMISE','RETOURNEE')
                       AND handed_over_at <= :at AND coalesce(returned_at, 'infinity') >= :at ORDER BY handed_over_at DESC LIMIT 1""",
                    new MapSqlParameterSource("v", c.vehicleId()).addValue("at", sql(at)));
            if (!b.isEmpty()) {
                bookingId = (UUID) b.get(0).get("id");
                driver = (UUID) b.get(0).get("driver_id");
            }
        }
        if (driver == null) driver = c.driverId() != null ? c.driverId() : ops.driverOfUser(me.userId());

        String ref = ops.nextReference("SIN", "vehicle_incident");
        UUID id = jdbc.queryForObject("""
                INSERT INTO vehicle_incident(reference, vehicle_id, org_unit_id, driver_id, mission_id, booking_id, kind, severity, occurred_at,
                                             place, description, injuries, third_party, third_party_info, police_report_ref, vehicle_drivable,
                                             responsibility, photo_file_ids, declared_by)
                VALUES (:r, :v, :o, :d, :m, :b, :k, :sev, :at, :pl, :desc, :inj, :tp, :tpi, :pr, :drv, 'NON_DETERMINEE', :ph, :me)
                RETURNING id""",
                new MapSqlParameterSource("r", ref).addValue("v", c.vehicleId()).addValue("o", org).addValue("d", driver)
                        .addValue("m", missionId).addValue("b", bookingId).addValue("k", c.kind()).addValue("sev", c.severity())
                        .addValue("at", sql(at)).addValue("pl", blank(c.place())).addValue("desc", c.description().strip())
                        .addValue("inj", c.injuries()).addValue("tp", c.thirdParty()).addValue("tpi", blank(c.thirdPartyInfo()))
                        .addValue("pr", blank(c.policeReportRef())).addValue("drv", drivable)
                        .addValue("ph", photos.toArray(new UUID[0])).addValue("me", me.userId()), UUID.class);
        if (!drivable) {
            jdbc.update("""
                    UPDATE vehicle SET status = 'OUT_OF_SERVICE', version = version + 1, updated_at = now()
                     WHERE id = :v AND status IN ('AVAILABLE','IN_SERVICE')""", new MapSqlParameterSource("v", c.vehicleId()));
        }
        IncidentView v = find(id);
        audit.record(me.userId(), "CREATE", "vehicle_incident", id.toString(), null, null, v);
        return v;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public IncidentView update(UUID id, IncidentUpdate u) {
        AuthenticatedUser me = access.currentUser();
        IncidentView before = find(id);
        UUID org = orgOf(id);
        access.require("incident:manage", org, "vehicle_incident", id.toString());
        String to = blank(u.status()) == null ? before.status() : u.status().strip();
        boolean changing = !to.equals(before.status());
        if (changing && !NEXT.getOrDefault(before.status(), Set.of()).contains(to)) {
            throw new IllegalArgumentException("Passage de « " + label(before.status()) + " » à « " + label(to) + " » non permis.");
        }
        if (!changing && ("CLOS".equals(to) || "CLASSE_SANS_SUITE".equals(to))) throw new IllegalStateException("Ce sinistre est clos.");
        if (u.responsibility() != null && !RESP.contains(u.responsibility())) throw new IllegalArgumentException("Responsabilité inconnue.");
        BigDecimal fin = u.finalCostXaf() != null ? u.finalCostXaf() : before.finalCostXaf();
        BigDecimal paid = u.insurerPaidXaf() != null ? u.insurerPaidXaf() : before.insurerPaidXaf();
        for (BigDecimal b : new BigDecimal[]{u.estimatedCostXaf(), u.finalCostXaf(), u.insurerPaidXaf()}) {
            if (b != null && b.signum() < 0) throw new IllegalArgumentException("Montant négatif refusé.");
        }
        if ("CLOS".equals(to) && fin == null) throw new IllegalArgumentException("Coût final obligatoire pour clore le sinistre.");
        if (fin != null && paid != null && paid.compareTo(fin) > 0) {
            throw new IllegalArgumentException("Le remboursement de l'assureur dépasse le coût final.");
        }
        if ("CLASSE_SANS_SUITE".equals(to)) OpsSupport.reason(u.closingNote(), "Motif du classement");
        boolean closing = "CLOS".equals(to) || "CLASSE_SANS_SUITE".equals(to);

        UUID order = before.maintenanceOrderId();
        if (u.createWorkOrder() && order == null) {
            String cat = "BRIS_DE_GLACE".equals(before.kind()) ? "AUTRE" : "TOLERIE";
            order = jdbc.queryForObject("""
                    INSERT INTO maintenance_order(vehicle_id, category_code, title, requested_by)
                    VALUES (:v, :c, :t, :me) RETURNING id""",
                    new MapSqlParameterSource("v", before.vehicleId()).addValue("c", cat)
                            .addValue("t", "Réparation suite au sinistre " + before.reference()).addValue("me", me.userId()), UUID.class);
            audit.record(me.userId(), "CREATE", "maintenance_order", order.toString(), "Sinistre " + before.reference(), null,
                    Map.of("incident", id.toString()));
        }
        int n = jdbc.update("""
                UPDATE vehicle_incident SET status = :st, insurer_claim_ref = coalesce(:ic, insurer_claim_ref),
                       estimated_cost_xaf = coalesce(:est, estimated_cost_xaf), final_cost_xaf = :fin, insurer_paid_xaf = :paid,
                       responsibility = coalesce(:resp, responsibility), maintenance_order_id = :mo,
                       closing_note = coalesce(:cn, closing_note),
                       closed_by = CASE WHEN :closing THEN :me ELSE closed_by END,
                       closed_at = CASE WHEN :closing THEN now() ELSE closed_at END,
                       version = version + 1
                 WHERE id = :id AND status = :from""",
                new MapSqlParameterSource("st", to).addValue("ic", blank(u.insurerClaimRef())).addValue("est", u.estimatedCostXaf())
                        .addValue("fin", fin).addValue("paid", paid).addValue("resp", u.responsibility()).addValue("mo", order)
                        .addValue("cn", blank(u.closingNote())).addValue("closing", closing).addValue("me", me.userId())
                        .addValue("id", id).addValue("from", before.status()));
        if (n == 0) throw new IllegalStateException("Le sinistre a changé entre-temps ; actualisez.");
        // véhicule remis en service à la clôture s'il avait été arrêté par ce sinistre et qu'aucun autre ne le bloque
        if (closing && !before.vehicleDrivable()) {
            Integer others = jdbc.queryForObject("""
                    SELECT count(*) FROM vehicle_incident WHERE vehicle_id = :v AND id <> :id AND NOT vehicle_drivable
                       AND status NOT IN ('CLOS','CLASSE_SANS_SUITE')""",
                    new MapSqlParameterSource("v", before.vehicleId()).addValue("id", id), Integer.class);
            if (others != null && others == 0) {
                jdbc.update("UPDATE vehicle SET status = 'AVAILABLE', version = version + 1, updated_at = now() WHERE id = :v AND status = 'OUT_OF_SERVICE'",
                        new MapSqlParameterSource("v", before.vehicleId()));
            }
        }
        IncidentView after = find(id);
        audit.record(me.userId(), changing ? "STATUS_" + to : "UPDATE", "vehicle_incident", id.toString(), blank(u.closingNote()), before, after);
        return after;
    }

    // ---------------------------------------------------------------- interne

    private UUID orgOf(UUID id) {
        List<UUID> l = jdbc.queryForList("SELECT org_unit_id FROM vehicle_incident WHERE id = :id", new MapSqlParameterSource("id", id), UUID.class);
        if (l.isEmpty()) throw new NotFoundException("Sinistre introuvable.");
        return l.get(0);
    }

    private IncidentView find(UUID id) {
        List<IncidentView> l = jdbc.query(SELECT + " WHERE i.id = :id", new MapSqlParameterSource("id", id), (rs, i) -> map(rs));
        if (l.isEmpty()) throw new NotFoundException("Sinistre introuvable.");
        IncidentView v = l.get(0);
        AuthenticatedUser me = access.currentUser();
        UUID org = orgOf(id);
        if (!ops.scope("vehicle:read", "incident:manage").contains(org)) {
            UUID declarer = jdbc.queryForObject("SELECT declared_by FROM vehicle_incident WHERE id = :id",
                    new MapSqlParameterSource("id", id), UUID.class);
            UUID d = ops.driverOfUser(me.userId());
            boolean concerned = me.userId().equals(declarer) || (d != null && d.equals(v.driverId()));
            if (!concerned) access.require("vehicle:read", org, "vehicle_incident", id.toString());
        }
        return v;
    }

    private static IncidentView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Array arr = rs.getArray(25);
        List<UUID> photos = arr == null ? List.of() : new ArrayList<>(Arrays.asList((UUID[]) arr.getArray()));
        BigDecimal fin = rs.getBigDecimal(19);
        BigDecimal paid = rs.getBigDecimal(20);
        String status = rs.getString(16);
        return new IncidentView(rs.getObject(1, UUID.class), rs.getString(2), rs.getObject(3, UUID.class), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getString(7), ts(rs.getTimestamp(8)), rs.getString(9), rs.getString(10), rs.getBoolean(11),
                rs.getBoolean(12), rs.getString(13), rs.getString(14), rs.getBoolean(15), status, rs.getString(17),
                rs.getBigDecimal(18), fin, paid, fin == null ? null : fin.subtract(paid == null ? BigDecimal.ZERO : paid),
                rs.getString(21), rs.getObject(22, UUID.class), rs.getString(23), rs.getString(30), rs.getObject(24, UUID.class), photos,
                rs.getString(26), ts(rs.getTimestamp(27)), rs.getString(28),
                NEXT.getOrDefault(status, Set.of()).stream().sorted().toList());
    }

    static String label(String s) {
        if (s == null) return "?";
        return switch (s) {
            case "DECLARE" -> "Déclaré";
            case "EN_EXPERTISE" -> "En expertise";
            case "EN_REPARATION" -> "En réparation";
            case "CLOS" -> "Clos";
            case "CLASSE_SANS_SUITE" -> "Classé sans suite";
            default -> s;
        };
    }
}
