package cm.camtel.nextfleet.api.fleetops;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gestion de parc (lot 3) : réservations de pool, sinistres, contraventions, magasin de pièces, entretien préventif,
 * analyses de pilotage. Chaque route vérifie les droits dans son service (permissions + périmètre d'entité).
 */
@RestController
public class FleetOpsController {

    private final BookingService bookings;
    private final IncidentService incidents;
    private final FineService fines;
    private final StockService stock;
    private final ServicePlanService plans;
    private final AnalyticsService analytics;

    public FleetOpsController(BookingService bookings, IncidentService incidents, FineService fines, StockService stock,
                              ServicePlanService plans, AnalyticsService analytics) {
        this.bookings = bookings;
        this.incidents = incidents;
        this.fines = fines;
        this.stock = stock;
        this.plans = plans;
        this.analytics = analytics;
    }

    // ---------------------------------------------------------------- réservations

    @GetMapping("/api/v1/bookings")
    public List<BookingService.BookingView> bookings(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(required = false) UUID vehicleId,
                                                     @RequestParam(defaultValue = "false") boolean mine) {
        return bookings.list(from, to, status, vehicleId, mine);
    }

    @GetMapping("/api/v1/bookings/availability")
    public List<BookingService.Availability> availability(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
                                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end) {
        return bookings.availability(start, end);
    }

    @PostMapping("/api/v1/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingService.BookingView book(@RequestBody BookingService.BookingCreate c) {
        return bookings.create(c);
    }

    @PostMapping("/api/v1/bookings/{id}/decision")
    public BookingService.BookingView decide(@PathVariable UUID id, @RequestBody BookingService.Decision d) {
        return bookings.decide(id, d);
    }

    @PostMapping("/api/v1/bookings/{id}/cancel")
    public BookingService.BookingView cancelBooking(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        return bookings.cancel(id, body.get("reason"));
    }

    @PostMapping("/api/v1/bookings/{id}/handover")
    public BookingService.BookingView handover(@PathVariable UUID id, @RequestBody BookingService.Handover h) {
        return bookings.handover(id, h);
    }

    @PostMapping("/api/v1/bookings/{id}/return")
    public BookingService.BookingView giveBack(@PathVariable UUID id, @RequestBody BookingService.Return r) {
        return bookings.giveBack(id, r);
    }

    // ---------------------------------------------------------------- sinistres

    @GetMapping("/api/v1/incidents")
    public List<IncidentService.IncidentView> incidents(@RequestParam(required = false) String status,
                                                        @RequestParam(required = false) UUID vehicleId,
                                                        @RequestParam(defaultValue = "false") boolean open) {
        return incidents.list(status, vehicleId, open);
    }

    @PostMapping("/api/v1/incidents")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentService.IncidentView declare(@RequestBody IncidentService.IncidentCreate c) {
        return incidents.declare(c);
    }

    @PostMapping("/api/v1/incidents/{id}")
    public IncidentService.IncidentView updateIncident(@PathVariable UUID id, @RequestBody IncidentService.IncidentUpdate u) {
        return incidents.update(id, u);
    }

    // ---------------------------------------------------------------- contraventions

    @GetMapping("/api/v1/fines")
    public List<FineService.FineView> fines(@RequestParam(required = false) String status, @RequestParam(required = false) UUID vehicleId) {
        return fines.list(status, vehicleId);
    }

    @GetMapping("/api/v1/fines/driver-at")
    public FineService.DriverAtTime driverAt(@RequestParam UUID vehicleId,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant at) {
        return fines.whoDrove(vehicleId, at);
    }

    @PostMapping("/api/v1/fines")
    @ResponseStatus(HttpStatus.CREATED)
    public FineService.FineView addFine(@RequestBody FineService.FineCreate c) {
        return fines.create(c);
    }

    @PostMapping("/api/v1/fines/{id}/status")
    public FineService.FineView fineStatus(@PathVariable UUID id, @RequestBody FineService.FineStatus s) {
        return fines.setStatus(id, s);
    }

    // ---------------------------------------------------------------- magasin

    @GetMapping("/api/v1/parts")
    public List<StockService.PartView> parts(@RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "false") boolean belowMin) {
        return stock.parts(q, belowMin);
    }

    @PostMapping("/api/v1/parts")
    @ResponseStatus(HttpStatus.CREATED)
    public StockService.PartView addPart(@RequestBody StockService.PartCreate c) {
        return stock.create(c);
    }

    @GetMapping("/api/v1/parts/{id}/movements")
    public List<StockService.MovementView> movements(@PathVariable UUID id) {
        return stock.movements(id);
    }

    @PostMapping("/api/v1/parts/{id}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    public StockService.PartView move(@PathVariable UUID id, @RequestBody StockService.MovementCreate c) {
        return stock.move(id, c);
    }

    // ---------------------------------------------------------------- entretien préventif

    @GetMapping("/api/v1/service-plans")
    public List<ServicePlanService.PlanView> plans(@RequestParam(required = false) UUID vehicleId,
                                                   @RequestParam(required = false) String state) {
        return plans.list(vehicleId, state);
    }

    @GetMapping("/api/v1/service-plans/templates")
    public List<ServicePlanService.Template> templates() {
        return ServicePlanService.TEMPLATES;
    }

    @PostMapping("/api/v1/service-plans")
    @ResponseStatus(HttpStatus.CREATED)
    public ServicePlanService.PlanView addPlan(@RequestBody ServicePlanService.PlanCreate c) {
        return plans.create(c);
    }

    @PostMapping("/api/v1/service-plans/{id}/done")
    public ServicePlanService.PlanView planDone(@PathVariable UUID id, @RequestBody ServicePlanService.Done d) {
        return plans.done(id, d);
    }

    @PostMapping("/api/v1/service-plans/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        plans.deactivate(id, body.get("reason"));
    }

    // ---------------------------------------------------------------- analyses

    @GetMapping("/api/v1/analytics/utilization")
    public List<AnalyticsService.Utilization> utilization(@RequestParam(defaultValue = "30") int days) {
        return analytics.utilization(days);
    }

    @GetMapping("/api/v1/analytics/costs")
    public List<AnalyticsService.VehicleCost> costs(@RequestParam(defaultValue = "12") int months) {
        return analytics.costs(months);
    }

    @GetMapping("/api/v1/analytics/replacement")
    public List<AnalyticsService.Replacement> replacement() {
        return analytics.replacement();
    }

    @GetMapping("/api/v1/analytics/driving")
    public List<AnalyticsService.DriverBehaviour> driving(@RequestParam(defaultValue = "30") int days,
                                                          @RequestParam(defaultValue = "100") int speedLimitKmh) {
        return analytics.driving(days, speedLimitKmh);
    }
}
