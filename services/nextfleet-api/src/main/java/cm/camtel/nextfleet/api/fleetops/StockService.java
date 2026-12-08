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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static cm.camtel.nextfleet.api.fleetops.OpsSupport.blank;
import static cm.camtel.nextfleet.api.fleetops.OpsSupport.ts;

/**
 * Magasin de l'atelier : pièces détachées par entité, entrées (achat, avec coût unitaire), sorties (vers un véhicule ou
 * un ordre d'intervention), ajustements d'inventaire motivés. Le stock est la somme des mouvements, jamais négatif
 * (garanti par la base) ; une pièce sous son seuil minimal est signalée « à réapprovisionner ».
 */
@Service
public class StockService {

    public record PartView(UUID id, String reference, String label, String category, String unit, BigDecimal quantity,
                           BigDecimal minQuantity, boolean belowMin, String location, String supplier, BigDecimal lastUnitCostXaf,
                           BigDecimal stockValueXaf, BigDecimal consumed90d, Instant lastMovementAt, UUID orgUnitId) { }

    public record PartCreate(UUID orgUnitId, String reference, String label, String category, String unit,
                             BigDecimal minQuantity, String location, UUID supplierId) { }

    public record MovementCreate(String kind, BigDecimal quantity, BigDecimal unitCostXaf, UUID maintenanceOrderId,
                                 UUID vehicleId, String note) { }

    public record MovementView(long id, String kind, BigDecimal quantity, BigDecimal unitCostXaf, String vehicle,
                               UUID maintenanceOrderId, String orderTitle, String note, String author, Instant at) { }

    private static final List<String> CATEGORIES = List.of("FILTRE", "HUILE", "FREINAGE", "PNEUMATIQUE", "BATTERIE", "ECLAIRAGE",
            "SUSPENSION", "MOTEUR", "CARROSSERIE", "AUTRE");
    private static final List<String> UNITS = List.of("pièce", "litre", "kit", "jeu", "mètre");

    private static final String SELECT = """
            SELECT p.id, p.reference, p.label, p.category, p.unit, coalesce(s.qty, 0), p.min_quantity, p.location, sp.name,
                   p.last_unit_cost_xaf, coalesce(s.out90, 0), s.last_at, p.org_unit_id
              FROM part p
              LEFT JOIN supplier sp ON sp.id = p.supplier_id
              LEFT JOIN LATERAL (SELECT sum(quantity) AS qty,
                                        -sum(quantity) FILTER (WHERE kind = 'SORTIE' AND created_at > now() - interval '90 days') AS out90,
                                        max(created_at) AS last_at
                                   FROM part_movement WHERE part_id = p.id) s ON true
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccessService access;
    private final AuditService audit;
    private final OpsSupport ops;

    public StockService(NamedParameterJdbcTemplate jdbc, AccessService access, AuditService audit, OpsSupport ops) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.ops = ops;
    }

    @Transactional(readOnly = true)
    public List<PartView> parts(String query, boolean belowMinOnly) {
        List<UUID> scope = ops.scope("stock:write", "maintenance:write", "cost:read");
        if (scope.isEmpty()) return List.of();
        String q = blank(query);
        List<PartView> l = jdbc.query(SELECT + """
                 WHERE p.org_unit_id IN (:s) AND p.archived_at IS NULL
                   AND (CAST(:q AS text) IS NULL OR p.label ILIKE '%' || CAST(:q AS text) || '%'
                        OR p.reference_normalized LIKE '%' || upper(regexp_replace(CAST(:q AS text), '[^A-Za-z0-9]', '', 'g')) || '%')
                 ORDER BY p.category, p.label""",
                new MapSqlParameterSource("s", scope).addValue("q", q), (rs, i) -> map(rs));
        return belowMinOnly ? l.stream().filter(PartView::belowMin).toList() : l;
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public PartView create(PartCreate c) {
        AuthenticatedUser me = access.currentUser();
        List<UUID> scope = access.scopeFor("stock:write");
        UUID org = c.orgUnitId();
        if (scope.isEmpty()) access.require("stock:write", me.orgUnitId(), "part", "new");   // 403 journalisé
        if (org == null) {
            if (scope.size() != 1) throw new IllegalArgumentException("Précisez l'entité du magasin.");
            org = scope.get(0);
        }
        access.require("stock:write", org, "part", "new");
        if (c.reference() == null || c.reference().replaceAll("[^A-Za-z0-9]", "").length() < 2) {
            throw new IllegalArgumentException("Référence obligatoire (2 caractères alphanumériques au moins).");
        }
        if (c.label() == null || c.label().strip().length() < 2) throw new IllegalArgumentException("Désignation obligatoire.");
        String cat = c.category() == null ? "AUTRE" : c.category();
        if (!CATEGORIES.contains(cat)) throw new IllegalArgumentException("Famille de pièce inconnue.");
        String unit = c.unit() == null ? "pièce" : c.unit();
        if (!UNITS.contains(unit)) throw new IllegalArgumentException("Unité inconnue.");
        BigDecimal min = c.minQuantity() == null ? BigDecimal.ZERO : c.minQuantity();
        if (min.signum() < 0) throw new IllegalArgumentException("Seuil minimal négatif refusé.");
        UUID id = jdbc.queryForObject("""
                INSERT INTO part(org_unit_id, reference, label, category, unit, min_quantity, location, supplier_id)
                VALUES (:o, :r, :l, :c, :u, :m, :loc, :sup) RETURNING id""",
                new MapSqlParameterSource("o", org).addValue("r", c.reference().strip()).addValue("l", c.label().strip())
                        .addValue("c", cat).addValue("u", unit).addValue("m", min).addValue("loc", blank(c.location()))
                        .addValue("sup", c.supplierId()), UUID.class);
        PartView v = find(id);
        audit.record(me.userId(), "CREATE", "part", id.toString(), null, null, v);
        return v;
    }

    @Transactional(readOnly = true, noRollbackFor = AccessDeniedException.class)
    public List<MovementView> movements(UUID partId) {
        UUID org = orgOf(partId);
        ops.requireAny(org, "part", partId.toString(), "stock:write", "maintenance:write", "cost:read");
        return jdbc.query("""
                SELECT m.id, m.kind, m.quantity, m.unit_cost_xaf, v.registration, m.maintenance_order_id, mo.title, m.note,
                       u.display_name, m.created_at
                  FROM part_movement m
                  JOIN app_user u ON u.id = m.author_id
                  LEFT JOIN vehicle v ON v.id = m.vehicle_id
                  LEFT JOIN maintenance_order mo ON mo.id = m.maintenance_order_id
                 WHERE m.part_id = :p ORDER BY m.created_at DESC, m.id DESC LIMIT 300""",
                new MapSqlParameterSource("p", partId), (rs, i) -> new MovementView(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3),
                        rs.getBigDecimal(4), rs.getString(5), rs.getObject(6, UUID.class), rs.getString(7), rs.getString(8),
                        rs.getString(9), ts(rs.getTimestamp(10))));
    }

    /** Entrée (quantité positive + coût), sortie (quantité positive, enregistrée en négatif) ou ajustement signé et motivé. */
    @Transactional(noRollbackFor = AccessDeniedException.class)
    public PartView move(UUID partId, MovementCreate c) {
        AuthenticatedUser me = access.currentUser();
        UUID org = orgOf(partId);
        access.require("stock:write", org, "part", partId.toString());
        String kind = c.kind() == null ? "" : c.kind();
        BigDecimal q = c.quantity();
        if (q == null || q.signum() == 0) throw new IllegalArgumentException("Quantité obligatoire.");
        BigDecimal stored;
        switch (kind) {
            case "ENTREE" -> {
                if (q.signum() < 0) throw new IllegalArgumentException("Une entrée est positive.");
                if (c.unitCostXaf() == null || c.unitCostXaf().signum() < 0) throw new IllegalArgumentException("Coût unitaire d'achat obligatoire.");
                stored = q;
            }
            case "SORTIE" -> {
                if (c.vehicleId() == null && c.maintenanceOrderId() == null) {
                    throw new IllegalArgumentException("Une sortie part vers un véhicule ou une intervention.");
                }
                stored = q.abs().negate();
            }
            case "AJUSTEMENT" -> {
                OpsSupport.reason(c.note(), "Motif de l'ajustement");
                stored = q;
            }
            default -> throw new IllegalArgumentException("Mouvement inconnu (ENTREE, SORTIE, AJUSTEMENT).");
        }
        UUID vehicle = c.vehicleId();
        if (c.maintenanceOrderId() != null) {
            List<Map<String, Object>> o = jdbc.queryForList("""
                    SELECT mo.vehicle_id, v.org_unit_id, mo.status FROM maintenance_order mo JOIN vehicle v ON v.id = mo.vehicle_id WHERE mo.id = :id""",
                    new MapSqlParameterSource("id", c.maintenanceOrderId()));
            if (o.isEmpty() || !org.equals(o.get(0).get("org_unit_id"))) throw new IllegalArgumentException("Intervention inconnue dans cette entité.");
            if ("ANNULEE".equals(o.get(0).get("status"))) throw new IllegalStateException("Intervention annulée.");
            vehicle = (UUID) o.get(0).get("vehicle_id");
        } else if (vehicle != null && !org.equals(ops.vehicleOrg(vehicle))) {
            throw new IllegalArgumentException("Véhicule d'une autre entité.");
        }
        jdbc.update("""
                INSERT INTO part_movement(part_id, kind, quantity, unit_cost_xaf, maintenance_order_id, vehicle_id, note, author_id)
                VALUES (:p, :k, :q, :c, :mo, :v, :n, :me)""",
                new MapSqlParameterSource("p", partId).addValue("k", kind).addValue("q", stored).addValue("c", c.unitCostXaf())
                        .addValue("mo", c.maintenanceOrderId()).addValue("v", vehicle).addValue("n", blank(c.note())).addValue("me", me.userId()));
        PartView after = find(partId);
        audit.record(me.userId(), "STOCK_" + kind, "part", partId.toString(), blank(c.note()), null,
                Map.of("quantity", stored, "stock", after.quantity()));
        return after;
    }

    private UUID orgOf(UUID partId) {
        List<UUID> l = jdbc.queryForList("SELECT org_unit_id FROM part WHERE id = :id AND archived_at IS NULL",
                new MapSqlParameterSource("id", partId), UUID.class);
        if (l.isEmpty()) throw new NotFoundException("Pièce introuvable.");
        return l.get(0);
    }

    private PartView find(UUID id) {
        List<PartView> l = jdbc.query(SELECT + " WHERE p.id = :id", new MapSqlParameterSource("id", id), (rs, i) -> map(rs));
        if (l.isEmpty()) throw new NotFoundException("Pièce introuvable.");
        return l.get(0);
    }

    private static PartView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        BigDecimal qty = rs.getBigDecimal(6);
        BigDecimal min = rs.getBigDecimal(7);
        BigDecimal cost = rs.getBigDecimal(10);
        return new PartView(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), qty, min,
                min.signum() > 0 && qty.compareTo(min) <= 0, rs.getString(8), rs.getString(9), cost,
                cost == null ? null : cost.multiply(qty), rs.getBigDecimal(11), ts(rs.getTimestamp(12)), rs.getObject(13, UUID.class));
    }
}
