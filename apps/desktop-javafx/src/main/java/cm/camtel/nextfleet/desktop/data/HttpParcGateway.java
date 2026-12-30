package cm.camtel.nextfleet.desktop.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static cm.camtel.nextfleet.desktop.data.JsonRecords.body;
import static cm.camtel.nextfleet.desktop.data.JsonRecords.list;
import static cm.camtel.nextfleet.desktop.data.JsonRecords.read;

/** Lot 3 sur le serveur NexFleet (routes /api/v1/bookings, incidents, fines, parts, service-plans, analytics). */
final class HttpParcGateway implements ParcGateway {

    interface Caller {
        JsonNode call(String method, String path, JsonNode body);
    }

    private final Caller http;
    private final ObjectMapper json;

    HttpParcGateway(Caller http, ObjectMapper json) {
        this.http = http;
        this.json = json;
    }

    private static String q(Object v) {
        return URLEncoder.encode(String.valueOf(v), StandardCharsets.UTF_8);
    }

    @Override
    public List<Parc.Booking> bookings(Instant from, Instant to, boolean mine) {
        StringBuilder p = new StringBuilder("/api/v1/bookings?mine=" + mine);
        if (from != null) p.append("&from=").append(q(from));
        if (to != null) p.append("&to=").append(q(to));
        return list(http.call("GET", p.toString(), null), Parc.Booking.class);
    }

    @Override
    public List<Parc.Availability> availability(Instant start, Instant end) {
        return list(http.call("GET", "/api/v1/bookings/availability?start=" + q(start) + "&end=" + q(end), null), Parc.Availability.class);
    }

    @Override
    public Parc.Booking book(Parc.BookingDraft d) {
        return read(http.call("POST", "/api/v1/bookings", body(json, d)), Parc.Booking.class);
    }

    @Override
    public Parc.Booking decide(UUID id, boolean approve, String note) {
        return read(http.call("POST", "/api/v1/bookings/" + id + "/decision", body(json, "approve", approve, "note", note)), Parc.Booking.class);
    }

    @Override
    public Parc.Booking cancelBooking(UUID id, String reason) {
        return read(http.call("POST", "/api/v1/bookings/" + id + "/cancel", body(json, "reason", reason)), Parc.Booking.class);
    }

    @Override
    public Parc.Booking handover(UUID id, BigDecimal odometerKm, Integer fuelPct) {
        return read(http.call("POST", "/api/v1/bookings/" + id + "/handover", body(json, "odometerKm", odometerKm, "fuelPct", fuelPct)),
                Parc.Booking.class);
    }

    @Override
    public Parc.Booking giveBack(UUID id, BigDecimal odometerKm, Integer fuelPct, String note, boolean damage) {
        return read(http.call("POST", "/api/v1/bookings/" + id + "/return",
                body(json, "odometerKm", odometerKm, "fuelPct", fuelPct, "note", note, "damage", damage)), Parc.Booking.class);
    }

    @Override
    public List<Parc.Incident> incidents(boolean openOnly) {
        return list(http.call("GET", "/api/v1/incidents?open=" + openOnly, null), Parc.Incident.class);
    }

    @Override
    public Parc.Incident declare(Parc.IncidentDraft d) {
        return read(http.call("POST", "/api/v1/incidents", body(json, d)), Parc.Incident.class);
    }

    @Override
    public Parc.Incident updateIncident(UUID id, Parc.IncidentUpdate u) {
        return read(http.call("POST", "/api/v1/incidents/" + id, body(json, u)), Parc.Incident.class);
    }

    @Override
    public List<Parc.Fine> fines() {
        return list(http.call("GET", "/api/v1/fines", null), Parc.Fine.class);
    }

    @Override
    public Parc.DriverAtTime driverAt(UUID vehicleId, Instant at) {
        return read(http.call("GET", "/api/v1/fines/driver-at?vehicleId=" + vehicleId + "&at=" + q(at), null), Parc.DriverAtTime.class);
    }

    @Override
    public Parc.Fine addFine(Parc.FineDraft d) {
        return read(http.call("POST", "/api/v1/fines", body(json, d)), Parc.Fine.class);
    }

    @Override
    public Parc.Fine setFineStatus(UUID id, String status, LocalDate paidOn, Boolean chargedToDriver, String note) {
        return read(http.call("POST", "/api/v1/fines/" + id + "/status",
                body(json, "status", status, "paidOn", paidOn, "chargedToDriver", chargedToDriver, "note", note)), Parc.Fine.class);
    }

    @Override
    public List<Parc.Part> parts(String query) {
        String p = query == null || query.isBlank() ? "/api/v1/parts" : "/api/v1/parts?q=" + q(query.strip());
        return list(http.call("GET", p, null), Parc.Part.class);
    }

    @Override
    public Parc.Part addPart(Parc.PartDraft d) {
        return read(http.call("POST", "/api/v1/parts", body(json, d)), Parc.Part.class);
    }

    @Override
    public List<Parc.Movement> movements(UUID partId) {
        return list(http.call("GET", "/api/v1/parts/" + partId + "/movements", null), Parc.Movement.class);
    }

    @Override
    public Parc.Part move(UUID partId, Parc.MovementDraft d) {
        return read(http.call("POST", "/api/v1/parts/" + partId + "/movements", body(json, d)), Parc.Part.class);
    }

    @Override
    public List<Parc.Plan> plans(UUID vehicleId) {
        return list(http.call("GET", "/api/v1/service-plans" + (vehicleId == null ? "" : "?vehicleId=" + vehicleId), null), Parc.Plan.class);
    }

    @Override
    public List<Parc.PlanTemplate> planTemplates() {
        return list(http.call("GET", "/api/v1/service-plans/templates", null), Parc.PlanTemplate.class);
    }

    @Override
    public Parc.Plan addPlan(Parc.PlanDraft d) {
        return read(http.call("POST", "/api/v1/service-plans", body(json, d)), Parc.Plan.class);
    }

    @Override
    public Parc.Plan planDone(UUID id, LocalDate doneOn, BigDecimal odometerKm) {
        return read(http.call("POST", "/api/v1/service-plans/" + id + "/done", body(json, "doneOn", doneOn, "odometerKm", odometerKm)),
                Parc.Plan.class);
    }

    @Override
    public void deactivatePlan(UUID id) {
        http.call("POST", "/api/v1/service-plans/" + id + "/deactivate", null);
    }

    @Override
    public List<Parc.Utilization> utilization(int days) {
        return list(http.call("GET", "/api/v1/analytics/utilization?days=" + days, null), Parc.Utilization.class);
    }

    @Override
    public List<Parc.VehicleCost> costs(int months) {
        return list(http.call("GET", "/api/v1/analytics/costs?months=" + months, null), Parc.VehicleCost.class);
    }

    @Override
    public List<Parc.Replacement> replacement() {
        return list(http.call("GET", "/api/v1/analytics/replacement", null), Parc.Replacement.class);
    }

    @Override
    public List<Parc.DriverBehaviour> driving(int days, int speedLimitKmh) {
        return list(http.call("GET", "/api/v1/analytics/driving?days=" + days + "&speedLimitKmh=" + speedLimitKmh, null),
                Parc.DriverBehaviour.class);
    }
}
