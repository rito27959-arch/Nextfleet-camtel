package cm.camtel.nextfleet.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lot 3 « gestion de parc » sur PostgreSQL/PostGIS réel : réservation de pool (validation par un tiers, conflit de
 * créneau, détails masqués aux non-concernés, remise et retour des clés), sinistre (véhicule arrêté puis remis en service,
 * clôture avec coût), contravention (conducteur retrouvé par la réservation, doublon d'avis), magasin (stock jamais
 * négatif, droits de l'atelier), entretien préventif (échéance calculée) et analyses (coût complet, utilisation).
 */
@SpringBootTest(properties = "nextfleet.environment=TEST")
@AutoConfigureMockMvc
@Testcontainers
class FleetOpsIntegrationTest {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"))
            .withInitScript("test-extensions.sql");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper mapper;

    static final String YDE = "00000000-0000-0000-0000-0000000000a1";
    static final String DLA = "00000000-0000-0000-0000-0000000000a2";
    static final String VEH = "00000000-0000-0000-0000-0000000000b1";

    private void seed() {
        jdbc.update("INSERT INTO app_environment(kind) VALUES ('TEST')");
        jdbc.update("INSERT INTO organisation_unit(id, code, name, is_demo) VALUES (?::uuid,'YDE','Yaoundé',true),(?::uuid,'DLA','Douala',true)", YDE, DLA);
        String h = encoder.encode("Mot-de-passe-test-1");
        user("00000000-0000-0000-0000-000000000001", "gestionnaire.yde", YDE, h, "FLEET_MANAGER");
        user("00000000-0000-0000-0000-000000000002", "chef.parc.yde", YDE, h, "FLEET_MANAGER");
        user("00000000-0000-0000-0000-000000000003", "conducteur.yde", YDE, h, "DRIVER");
        user("00000000-0000-0000-0000-000000000005", "atelier.yde", YDE, h, "MAINTENANCE");
        user("00000000-0000-0000-0000-000000000006", "controleur.yde", YDE, h, "CONTROLLER");
        user("00000000-0000-0000-0000-000000000004", "gestionnaire.dla", DLA, h, "FLEET_MANAGER");
        jdbc.update("""
                INSERT INTO vehicle(id, registration, make, model, model_year, org_unit_id, tank_capacity_l, category, is_demo)
                VALUES (?::uuid,'CE 4401 LT','Toyota','Hilux',2014,?::uuid,80,'Pick-up',true)""", VEH, YDE);
        jdbc.update("""
                INSERT INTO driver(id, user_id, staff_number, full_name, org_unit_id, is_demo)
                VALUES ('00000000-0000-0000-0000-0000000000c1','00000000-0000-0000-0000-000000000003','MAT-1','Conducteur Yaoundé',?::uuid,true)""", YDE);
        jdbc.update("""
                INSERT INTO vehicle_odometer(vehicle_id, read_at, value_km, source) VALUES (?::uuid, now() - interval '200 days', 40000, 'IMPORT')""", VEH);
    }

    private void user(String id, String login, String org, String hash, String role) {
        jdbc.update("INSERT INTO app_user(id, login, display_name, org_unit_id, password_hash, is_demo) VALUES (?::uuid,?,?,?::uuid,?,true)",
                id, login, login, org, hash);
        jdbc.update("INSERT INTO user_role_grant(user_id, role_code, scope_org_id) VALUES (?::uuid,?,?::uuid)", id, role, org);
    }

    private String login(String login) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + login + "\",\"password\":\"Mot-de-passe-test-1\",\"clientKind\":\"DESKTOP\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("token").asText();
    }

    private ResultActions postJson(String token, String url, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions getJson(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private JsonNode body(ResultActions r) throws Exception {
        return mapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Lot 3 : réservations, sinistres, contraventions, magasin, entretien préventif, analyses")
    void fleetOperations() throws Exception {
        seed();
        String driver = login("conducteur.yde");
        String manager = login("gestionnaire.yde");
        String chief = login("chef.parc.yde");
        String workshop = login("atelier.yde");
        String controller = login("controleur.yde");
        String dla = login("gestionnaire.dla");

        // ---------------------------------------------------------------- réservation de pool
        Instant start = Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        Instant end = start.plus(6, ChronoUnit.HOURS);
        getJson(driver, "/api/v1/bookings/availability?start=" + start + "&end=" + end).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].free").value(true)).andExpect(jsonPath("$[0].seats").value(5));
        JsonNode b = body(postJson(driver, "/api/v1/bookings", """
                {"vehicleId":"%s","start":"%s","end":"%s","purpose":"Réunion à Mbalmayo","destination":"Mbalmayo","passengers":2}"""
                .formatted(VEH, start, end)).andExpect(status().isCreated()));
        String bookingId = b.get("id").asText();
        assertThat(b.get("status").asText()).isEqualTo("DEMANDEE");
        assertThat(b.get("driverName").asText()).isEqualTo("Conducteur Yaoundé");
        assertThat(b.get("reference").asText()).startsWith("RES-");

        // le conducteur ne valide pas ; un autre périmètre non plus
        postJson(driver, "/api/v1/bookings/" + bookingId + "/decision", "{\"approve\":true}").andExpect(status().isForbidden());
        postJson(dla, "/api/v1/bookings/" + bookingId + "/decision", "{\"approve\":true}").andExpect(status().isForbidden());
        // refus sans motif impossible
        postJson(manager, "/api/v1/bookings/" + bookingId + "/decision", "{\"approve\":false}").andExpect(status().isBadRequest());
        postJson(manager, "/api/v1/bookings/" + bookingId + "/decision", "{\"approve\":true,\"note\":\"OK\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROUVEE"));

        // créneau déjà pris : la seconde demande est refusée avant même la validation
        postJson(chief, "/api/v1/bookings", """
                {"vehicleId":"%s","start":"%s","end":"%s","purpose":"Visite de chantier"}"""
                .formatted(VEH, start.plus(2, ChronoUnit.HOURS), end.plus(2, ChronoUnit.HOURS)))
                .andExpect(status().isConflict());
        getJson(driver, "/api/v1/bookings/availability?start=" + start + "&end=" + end)
                .andExpect(jsonPath("$[0].free").value(false));

        // le contrôleur voit le créneau occupé, pas l'objet ni la destination
        JsonNode seen = body(getJson(controller, "/api/v1/bookings").andExpect(status().isOk()));
        assertThat(seen).hasSize(1);
        assertThat(seen.get(0).get("detailsHidden").asBoolean()).isTrue();
        assertThat(seen.get(0).path("purpose").isMissingNode() || seen.get(0).path("purpose").isNull()).isTrue();
        assertThat(seen.get(0).get("requestedBy").asText()).isEqualTo("Réservé");
        // Douala ne voit rien de Yaoundé
        assertThat(body(getJson(dla, "/api/v1/bookings"))).isEmpty();

        // remise des clés (compteur qui recule refusé), puis retour
        postJson(manager, "/api/v1/bookings/" + bookingId + "/handover", "{\"odometerKm\":39000,\"fuelPct\":80}").andExpect(status().isBadRequest());
        postJson(manager, "/api/v1/bookings/" + bookingId + "/handover", "{\"odometerKm\":45000,\"fuelPct\":80}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REMISE"));

        // contravention pendant la réservation : le conducteur est retrouvé automatiquement
        Instant offence = Instant.now();
        getJson(manager, "/api/v1/fines/driver-at?vehicleId=" + VEH + "&at=" + offence).andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RESERVATION"));
        JsonNode fine = body(postJson(manager, "/api/v1/fines", """
                {"vehicleId":"%s","offenceAt":"%s","offence":"Excès de vitesse","noticeNumber":"PV-2026-001","amountXaf":25000,"place":"Nsimalen"}"""
                .formatted(VEH, offence)).andExpect(status().isCreated()));
        assertThat(fine.get("driverSource").asText()).isEqualTo("RESERVATION");
        assertThat(fine.get("driverName").asText()).isEqualTo("Conducteur Yaoundé");
        postJson(manager, "/api/v1/fines", """
                {"vehicleId":"%s","offenceAt":"%s","offence":"Excès de vitesse","noticeNumber":"PV-2026-001","amountXaf":25000}"""
                .formatted(VEH, offence)).andExpect(status().isConflict());
        postJson(driver, "/api/v1/fines", """
                {"vehicleId":"%s","offenceAt":"%s","offence":"Stationnement","amountXaf":5000}""".formatted(VEH, offence))
                .andExpect(status().isForbidden());
        // le conducteur voit la contravention qui lui est attribuée
        assertThat(body(getJson(driver, "/api/v1/fines"))).hasSize(1);
        postJson(manager, "/api/v1/fines/" + fine.get("id").asText() + "/status", "{\"status\":\"PAYEE\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAYEE"));

        postJson(manager, "/api/v1/bookings/" + bookingId + "/return", "{\"odometerKm\":44000,\"fuelPct\":40}").andExpect(status().isBadRequest());
        postJson(manager, "/api/v1/bookings/" + bookingId + "/return", "{\"odometerKm\":45120,\"fuelPct\":40,\"note\":\"RAS\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RETOURNEE"))
                .andExpect(jsonPath("$.distanceKm").value(120.0));

        // ---------------------------------------------------------------- sinistre
        JsonNode inc = body(postJson(driver, "/api/v1/incidents", """
                {"vehicleId":"%s","kind":"DOMMAGE","severity":"MOYEN","description":"Pare-choc arrière enfoncé en marche arrière",
                 "vehicleDrivable":false}""".formatted(VEH)).andExpect(status().isCreated()));
        String incId = inc.get("id").asText();
        assertThat(inc.get("reference").asText()).startsWith("SIN-");
        assertThat(inc.get("driverName").asText()).isEqualTo("Conducteur Yaoundé");
        assertThat(jdbc.queryForObject("SELECT status FROM vehicle WHERE id = ?::uuid", String.class, VEH)).isEqualTo("OUT_OF_SERVICE");
        // tiers sans coordonnées refusé
        postJson(driver, "/api/v1/incidents", """
                {"vehicleId":"%s","kind":"ACCIDENT","severity":"GRAVE","description":"Accrochage avec un taxi au carrefour",
                 "thirdParty":true,"vehicleDrivable":true}""".formatted(VEH)).andExpect(status().isBadRequest());
        // le conducteur n'instruit pas
        postJson(driver, "/api/v1/incidents/" + incId, "{\"status\":\"EN_EXPERTISE\"}").andExpect(status().isForbidden());
        postJson(manager, "/api/v1/incidents/" + incId, "{\"status\":\"EN_EXPERTISE\",\"insurerClaimRef\":\"ASS-77\",\"estimatedCostXaf\":60000}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EN_EXPERTISE"));
        postJson(manager, "/api/v1/incidents/" + incId, "{\"status\":\"CLOS\"}").andExpect(status().isBadRequest());
        postJson(manager, "/api/v1/incidents/" + incId, "{\"status\":\"CLOS\",\"finalCostXaf\":50000,\"insurerPaidXaf\":60000}")
                .andExpect(status().isBadRequest());
        postJson(manager, "/api/v1/incidents/" + incId, "{\"status\":\"CLOS\",\"finalCostXaf\":50000,\"insurerPaidXaf\":20000,\"responsibility\":\"CAMTEL\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.netCostXaf").value(30000));
        assertThat(jdbc.queryForObject("SELECT status FROM vehicle WHERE id = ?::uuid", String.class, VEH)).isEqualTo("AVAILABLE");

        // ---------------------------------------------------------------- magasin
        postJson(manager, "/api/v1/parts", "{\"reference\":\"FH-90915\",\"label\":\"Filtre à huile\",\"category\":\"FILTRE\"}")
                .andExpect(status().isForbidden());
        JsonNode part = body(postJson(workshop, "/api/v1/parts",
                "{\"reference\":\"FH-90915\",\"label\":\"Filtre à huile Hilux\",\"category\":\"FILTRE\",\"minQuantity\":4}")
                .andExpect(status().isCreated()));
        String partId = part.get("id").asText();
        postJson(workshop, "/api/v1/parts", "{\"reference\":\"fh 90915\",\"label\":\"Doublon\",\"category\":\"FILTRE\"}").andExpect(status().isConflict());
        postJson(workshop, "/api/v1/parts/" + partId + "/movements", "{\"kind\":\"ENTREE\",\"quantity\":5,\"unitCostXaf\":7500}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.quantity").value(5.0));
        postJson(workshop, "/api/v1/parts/" + partId + "/movements", "{\"kind\":\"SORTIE\",\"quantity\":7,\"vehicleId\":\"" + VEH + "\"}")
                .andExpect(status().isConflict());
        postJson(workshop, "/api/v1/parts/" + partId + "/movements", "{\"kind\":\"SORTIE\",\"quantity\":2,\"vehicleId\":\"" + VEH + "\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.quantity").value(3.0)).andExpect(jsonPath("$.belowMin").value(true));
        assertThat(body(getJson(workshop, "/api/v1/parts/" + partId + "/movements"))).hasSize(2);

        // ---------------------------------------------------------------- entretien préventif
        JsonNode plan = body(postJson(manager, "/api/v1/service-plans", """
                {"vehicleId":"%s","task":"Vidange moteur","categoryCode":"VIDANGE","everyKm":10000,"everyMonths":6,"lastDoneKm":30000,
                 "lastDoneOn":"2026-01-15"}""".formatted(VEH)).andExpect(status().isCreated()));
        assertThat(plan.get("state").asText()).isEqualTo("EN_RETARD");
        assertThat(plan.get("remainingKm").asDouble()).isEqualTo(-5120.0);
        postJson(manager, "/api/v1/service-plans/" + plan.get("id").asText() + "/done", "{\"odometerKm\":45150}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("A_JOUR"));
        postJson(driver, "/api/v1/service-plans", """
                {"vehicleId":"%s","task":"Filtre à air","everyKm":20000}""".formatted(VEH)).andExpect(status().isForbidden());

        // ---------------------------------------------------------------- analyses
        JsonNode costs = body(getJson(controller, "/api/v1/analytics/costs?months=12").andExpect(status().isOk()));
        assertThat(costs).hasSize(1);
        assertThat(costs.get(0).get("incidentsXaf").asDouble()).isEqualTo(30000.0);
        assertThat(costs.get(0).get("finesXaf").asDouble()).isEqualTo(25000.0);
        assertThat(costs.get(0).get("partsXaf").asDouble()).isEqualTo(15000.0);
        assertThat(body(getJson(driver, "/api/v1/analytics/costs"))).isEmpty();
        JsonNode util = body(getJson(manager, "/api/v1/analytics/utilization?days=30").andExpect(status().isOk()));
        assertThat(util.get(0).get("bookings").asInt()).isEqualTo(1);
        JsonNode repl = body(getJson(manager, "/api/v1/analytics/replacement").andExpect(status().isOk()));
        assertThat(repl.get(0).get("ageYears").asInt()).isGreaterThanOrEqualTo(10);
        assertThat(repl.get(0).get("recommendation").asText()).isIn("A_SURVEILLER", "A_REMPLACER");
        getJson(manager, "/api/v1/analytics/driving?days=30").andExpect(status().isOk());

        // traçabilité : chaque étape est journalisée
        Integer audited = jdbc.queryForObject("""
                SELECT count(*) FROM audit_event WHERE object_type IN ('vehicle_booking','vehicle_incident','traffic_fine','part','service_plan')""",
                Integer.class);
        assertThat(audited).isGreaterThanOrEqualTo(12);
    }
}
