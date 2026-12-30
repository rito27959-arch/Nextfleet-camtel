package cm.camtel.nextfleet.desktop;

import cm.camtel.nextfleet.desktop.data.DemoFleetGateway;
import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import cm.camtel.nextfleet.desktop.data.Ops;
import cm.camtel.nextfleet.desktop.data.Prod;
import cm.camtel.nextfleet.desktop.ui.AppShell;
import cm.camtel.nextfleet.desktop.ui.AppShell.Section;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fonctions ajoutées pour couvrir l'API (docs/bureau/COUVERTURE.md) : vidanges complètes, contrôles, pneumatiques,
 * écarts, désactivation d'un programme préventif. La passerelle de démonstration applique les règles du serveur.
 */
class CoverageFeaturesTest {

    private final DemoFleetGateway gw = new DemoFleetGateway(Clock.systemUTC(), Duration.ZERO);

    private Session as(String login) {
        return gw.login(login, "demo".toCharArray());
    }

    private UUID firstVehicle() {
        return gw.vehicles(null, null, 0, 50).items().get(0).id();
    }

    @Test
    void oilChangeKeepsAllFluidsAndRefusesCostOnLinkedOrder() {
        as("maintenance");
        UUID v = firstVehicle();
        Prod.OilChange o = gw.addOilChange(new Prod.OilChangeDraft(v, LocalDate.now(), new BigDecimal("12600"), "15W40", new BigDecimal("7"),
                true, false, false, true, true, true, 5000, 6, new BigDecimal("52000"), "Atelier central", null));
        assertTrue(o.filters().containsAll(List.of("Huile de boîte", "Liquide de refroidissement", "Lave-glace")));
        assertEquals(new BigDecimal("17600"), o.nextDueKm(), "prochaine vidange = compteur + intervalle km");
        assertEquals(LocalDate.now().plusMonths(6), o.nextDueOn(), "prochaine vidange = date + intervalle mois");
        UUID order = gw.workOrders(false).stream().filter(w -> w.status().open()).findFirst().orElseThrow().id();
        GatewayException e = assertThrows(GatewayException.class, () -> gw.addOilChange(new Prod.OilChangeDraft(v, LocalDate.now(),
                new BigDecimal("12700"), null, null, true, false, false, false, false, false, 5000, 6, new BigDecimal("1000"), null, order)));
        assertEquals(GatewayException.Kind.VALIDATION, e.kind(), "coût porté par l'ordre : pas de double comptage");
        assertThrows(GatewayException.class, () -> gw.addOilChange(new Prod.OilChangeDraft(v, LocalDate.now().plusDays(5), new BigDecimal("12800"),
                null, null, true, false, false, 5000, 6, null, null)), "date future refusée");
    }

    @Test
    void inspectionResultAndDefectOpensWorkRequest() {
        as("maintenance");
        UUID v = firstVehicle();
        List<Prod.InspectionPoint> points = gw.inspectionPoints();
        assertFalse(points.isEmpty());
        List<Prod.InspectionItem> items = new ArrayList<>();
        for (Prod.InspectionPoint p : points) items.add(new Prod.InspectionItem(p.code(), "OK", false, null));
        assertEquals("CONFORME", gw.addInspection(new Prod.InspectionDraft(v, "PERIODIQUE", null, null, null, items)).result());
        items.set(0, new Prod.InspectionItem(points.get(0).code(), "DEFAUT", true, null));
        assertThrows(GatewayException.class, () -> gw.addInspection(new Prod.InspectionDraft(v, "PERIODIQUE", null, null, null, items)),
                "un défaut doit être décrit");
        items.set(0, new Prod.InspectionItem(points.get(0).code(), "DEFAUT", true, "Bruit au freinage"));
        long before = gw.workOrders(false).size();
        assertEquals("NON_CONFORME", gw.addInspection(new Prod.InspectionDraft(v, "INOPINE", null, null, null, items)).result());
        assertEquals(before + 1, gw.workOrders(false).size(), "le défaut ouvre une demande d'intervention");
        gw.addInspection(new Prod.InspectionDraft(v, "INOPINE", null, null, null, items));
        assertEquals(before + 1, gw.workOrders(false).size(), "pas de doublon tant que la demande est ouverte");
    }

    @Test
    void tireMountRequiresSizeAndListsMountedTires() {
        as("maintenance");
        UUID v = firstVehicle();
        int n = gw.tires(v).size();
        assertThrows(GatewayException.class, () -> gw.addTireEvent(new Prod.TireEvent(null, null, null, null, v, "MONTAGE", "AVG", "BON", null, null, null)));
        assertEquals(n + 1, gw.addTireEvent(new Prod.TireEvent(null, null, null, "265/65 R17", v, "MONTAGE", "AVG", "BON", null, null, null)).size());
        UUID t = gw.tires(v).get(0).tireId();
        assertEquals(n, gw.addTireEvent(new Prod.TireEvent(t, null, null, null, v, "DEMONTAGE", null, null, null, null, null)).size());
    }

    @Test
    void anomalyReviewFollowsServerTransitionsAndRights() {
        as("controleur");
        Ops.Anomaly a = gw.anomalies("A_VERIFIER").get(0);
        assertThrows(GatewayException.class, () -> gw.reviewAnomaly(a.id(), "ANOMALIE_CONFIRMEE", "Confirmé"), "passage non permis");
        assertThrows(GatewayException.class, () -> gw.reviewAnomaly(a.id(), "EN_ANALYSE", "ok"), "motif trop court");
        gw.reviewAnomaly(a.id(), "EN_ANALYSE", "Relevé demandé au conducteur");
        Ops.Anomaly after = gw.anomalies(null).stream().filter(x -> x.id().equals(a.id())).findFirst().orElseThrow();
        assertEquals("EN_ANALYSE", after.status());
        assertEquals(a.reviews().size() + 1, after.reviews().size(), "historique en ajout seul");
        as("conducteur");
        assertThrows(GatewayException.class, () -> gw.anomalies(null), "un conducteur ne consulte pas les écarts");
    }

    @Test
    void newScreensRespectProfiles() {
        assertTrue(AppShell.visibleFor(Section.ANOMALIES, as("controleur")));
        assertFalse(AppShell.visibleFor(Section.ANOMALIES, as("conducteur")));
        assertTrue(AppShell.visibleFor(Section.INSPECTIONS, as("maintenance")));
        assertFalse(AppShell.visibleFor(Section.INSPECTIONS, as("conducteur")));
        assertTrue(AppShell.visibleFor(Section.TRACKERS, as("gestionnaire")));
        assertFalse(AppShell.visibleFor(Section.TRACKERS, as("admin")), "aucune donnée métier pour l'administrateur technique");
    }

    @Test
    void servicePlanCanBeDeactivated() {
        as("gestionnaire");
        List<cm.camtel.nextfleet.desktop.data.Parc.Plan> plans = gw.parc().plans(null);
        assertFalse(plans.isEmpty());
        gw.parc().deactivatePlan(plans.get(0).id());
        assertEquals(plans.size() - 1, gw.parc().plans(null).size());
    }
}
