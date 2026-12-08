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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.blank;

/**
 * Entretien préventif : programmes par véhicule (« courroie tous les 100 000 km ou 60 mois »). L'échéance suivante est
 * calculée à partir de la dernière réalisation et du kilométrage courant : EN_RETARD, A_PREVOIR (≤ 1 000 km ou ≤ 30 jours),
 * A_JOUR, JAMAIS_FAIT. Marquer une tâche réalisée enregistre aussi le relevé kilométrique.
 */
@Service
public class ServicePlanService {

    public record PlanView(UUID id, UUID vehicleId, String registration, String vehicleLabel, String direction, String task,
                           String categoryCode, Integer everyKm, Integer everyMonths, LocalDate lastDoneOn, BigDecimal lastDoneKm,
                           BigDecimal currentKm, BigDecimal nextDueKm, LocalDate nextDueOn, BigDecimal remainingKm, Long daysLeft,
                           String state, int progressPct) { }

    public record PlanCreate(UUID vehicleId, String task, String categoryCode, Integer everyKm, Integer everyMonths,
                             LocalDate lastDoneOn, BigDecimal lastDoneKm) { }

    public record Done(LocalDate doneOn, BigDecimal odometerKm) { }

    /** Modèles proposés à la création (valeurs indicatives courantes, à adapter aux carnets constructeur). */
    public record Template(String task, String categoryCode, Integer everyKm, Integer everyMonths) { }

    public static final List<Template> TEMPLATES = List.of(
            new Template("Vidange moteur et filtre à huile", "VIDANGE", 10000, 6),
            new Template("Filtre à air", "MOTEUR", 20000, 12),
            new Template("Filtre à carburant", "POMPES", 40000, 24),
            new Template("Plaquettes de frein (contrôle)", "FREINAGE", 20000, 12),
            new Template("Liquide de frein", "FREINAGE", null, 24),
            new Template("Courroie de distribution", "MOTEUR", 100000, 60),
            new Template("Permutation des pneus", "PNEUMATIQUE", 10000, null),
            new Template("Batterie (contrôle)", "BATTERIE", null, 12),
            new Template("Climatisation (recharge)", "ELECTRICITE", null, 24));

    private static final String SELECT = """
            SELECT sp.id, sp.vehicle_id, v.registration, v.make || ' ' || v.model, v.direction, sp.task, sp.category_code,
                   sp.every_km, sp.every_months, sp.last_done_on, sp.last_done_km, km.value_km
              FROM service_plan sp
              JOIN vehicle v ON v.id = sp.vehicle_id
              LEFT JOIN LATERAL (SELECT value_km FROM vehicle_odometer o WHERE o.vehicle_id = v.id
                                  ORDER BY counter_epoch DESC, read_at DESC LIMIT 1) km ON true
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final AuditService audit;
    private final OpsSupport ops;

    public ServicePlanService(NamedParameterJdbcTemplate jdbc, AccessService access, AuditService audit, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.ops = ops;
    }

    @Transactional(readOnly = true)
    public List<PlanView> list(UUID vehicleId, String state) {
        List<UUID> scope = ops.scope("vehicle:read", "maintenance:write");
        if (scope.isEmpty()) return List.of();
        List<String> order = List.of("EN_RETARD", "A_PREVOIR", "JAMAIS_FAIT", "A_JOUR");
        return jdbc.query(SELECT + """
                 WHERE sp.active AND v.archived_at IS NULL AND v.org_unit_id IN (:s)
                   AND (CAST(:v AS uuid) IS NULL OR sp.vehicle_id = :v)""",
                        new MapSqlParameterSource("s", scope).addValue("v", vehicleId), (rs, i) -> map(rs))
                .stream()
                .filter(p -> blank(state) == null || p.state().equals(state))
                .sorted(Comparator.comparingInt((PlanView p) -> order.indexOf(p.state())).thenComparing(p -> -p.progressPct()))
                .toList();
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public PlanView create(PlanCreate c) {
        AuthenticatedUser me = access.currentUser();
        UUID org = ops.vehicleOrg(c.vehicleId());
        ops.requireAny(org, "service_plan", "new", "maintenance:write", "vehicle:write");
        if (c.task() == null || c.task().strip().length() < 3) throw new IllegalArgumentException("Tâche obligatoire.");
        if (c.everyKm() == null && c.everyMonths() == null) throw new IllegalArgumentException("Indiquez une périodicité en km ou en mois.");
        if (c.everyKm() != null && (c.everyKm() < 100 || c.everyKm() > 500000)) throw new IllegalArgumentException("Périodicité en km invalide.");
        if (c.everyMonths() != null && (c.everyMonths() < 1 || c.everyMonths() > 120)) throw new IllegalArgumentException("Périodicité en mois invalide.");
        if (c.lastDoneOn() != null && c.lastDoneOn().isAfter(LocalDate.now(OpsSupport.DOUALA))) {
            throw new IllegalArgumentException("La dernière réalisation ne peut pas être future.");
        }
        UUID id = jdbc.queryForObject("""
                INSERT INTO service_plan(vehicle_id, task, category_code, every_km, every_months, last_done_on, last_done_km, created_by)
                VALUES (:v, :t, :c, :km, :m, :ld, :lk, :me) RETURNING id""",
                new MapSqlParameterSource("v", c.vehicleId()).addValue("t", c.task().strip()).addValue("c", blank(c.categoryCode()))
                        .addValue("km", c.everyKm()).addValue("m", c.everyMonths()).addValue("ld", c.lastDoneOn())
                        .addValue("lk", c.lastDoneKm()).addValue("me", me.userId()), UUID.class);
        PlanView v = find(id);
        audit.record(me.userId(), "CREATE", "service_plan", id.toString(), null, null, v);
        return v;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public PlanView done(UUID id, Done d) {
        AuthenticatedUser me = access.currentUser();
        PlanView before = find(id);
        UUID org = ops.vehicleOrg(before.vehicleId());
        ops.requireAny(org, "service_plan", id.toString(), "maintenance:write", "vehicle:write");
        LocalDate on = d.doneOn() != null ? d.doneOn() : LocalDate.now(OpsSupport.DOUALA);
        if (on.isAfter(LocalDate.now(OpsSupport.DOUALA))) throw new IllegalArgumentException("Date future refusée.");
        BigDecimal km = d.odometerKm() != null ? d.odometerKm() : before.currentKm();
        // une réalisation antérieure (km inférieur au dernier relevé) ne crée pas de relevé : le compteur ne recule jamais
        if (d.odometerKm() != null && (before.currentKm() == null || d.odometerKm().compareTo(before.currentKm()) > 0)) ops.recordOdometer(before.vehicleId(), d.odometerKm(), me.userId(), "Entretien préventif : " + before.task());
        jdbc.update("UPDATE service_plan SET last_done_on = :on, last_done_km = :km, version = version + 1 WHERE id = :id",
                new MapSqlParameterSource("on", on).addValue("km", km).addValue("id", id));
        PlanView after = find(id);
        audit.record(me.userId(), "DONE", "service_plan", id.toString(), null, before, after);
        return after;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public void deactivate(UUID id, String why) {
        AuthenticatedUser me = access.currentUser();
        PlanView before = find(id);
        ops.requireAny(ops.vehicleOrg(before.vehicleId()), "service_plan", id.toString(), "maintenance:write", "vehicle:write");
        OpsSupport.reason(why, "Motif");
        jdbc.update("UPDATE service_plan SET active = false, version = version + 1 WHERE id = :id", new MapSqlParameterSource("id", id));
        audit.record(me.userId(), "DEACTIVATE", "service_plan", id.toString(), why.strip(), before, null);
    }

    private PlanView find(UUID id) {
        List<PlanView> l = jdbc.query(SELECT + " WHERE sp.id = :id AND sp.active", new MapSqlParameterSource("id", id), (rs, i) -> map(rs));
        if (l.isEmpty()) throw new NotFoundException("Plan d'entretien introuvable.");
        PlanView p = l.get(0);
        UUID org = ops.vehicleOrg(p.vehicleId());
        ops.requireAny(org, "service_plan", id.toString(), "vehicle:read", "maintenance:write");
        return p;
    }

    static PlanView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Integer everyKm = (Integer) rs.getObject(8);
        Integer everyMonths = rs.getObject(9) == null ? null : ((Number) rs.getObject(9)).intValue();
        LocalDate lastOn = rs.getObject(10, LocalDate.class);
        BigDecimal lastKm = rs.getBigDecimal(11);
        BigDecimal current = rs.getBigDecimal(12);
        LocalDate today = LocalDate.now(OpsSupport.DOUALA);
        BigDecimal nextKm = everyKm != null && lastKm != null ? lastKm.add(BigDecimal.valueOf(everyKm)) : null;
        LocalDate nextOn = everyMonths != null && lastOn != null ? lastOn.plusMonths(everyMonths) : null;
        BigDecimal remaining = nextKm != null && current != null ? nextKm.subtract(current) : null;
        Long days = nextOn == null ? null : ChronoUnit.DAYS.between(today, nextOn);
        String state;
        if (lastOn == null && lastKm == null) state = "JAMAIS_FAIT";
        else if ((remaining != null && remaining.signum() < 0) || (days != null && days < 0)) state = "EN_RETARD";
        else if ((remaining != null && remaining.compareTo(BigDecimal.valueOf(1000)) <= 0) || (days != null && days <= 30)) state = "A_PREVOIR";
        else state = "A_JOUR";
        // usure de l'intervalle (0 → 100 %), la plus avancée des deux périodicités
        double pct = 0;
        if (everyKm != null && lastKm != null && current != null) {
            pct = Math.max(pct, current.subtract(lastKm).doubleValue() / everyKm * 100);
        }
        if (everyMonths != null && lastOn != null) {
            long total = ChronoUnit.DAYS.between(lastOn, lastOn.plusMonths(everyMonths));
            pct = Math.max(pct, ChronoUnit.DAYS.between(lastOn, today) * 100.0 / Math.max(1, total));
        }
        if ("JAMAIS_FAIT".equals(state)) pct = 100;
        return new PlanView(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getString(7), everyKm, everyMonths, lastOn, lastKm, current, nextKm, nextOn, remaining, days, state,
                (int) Math.max(0, Math.min(100, Math.round(pct))));
    }
}
