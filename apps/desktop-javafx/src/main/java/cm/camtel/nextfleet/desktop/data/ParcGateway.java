package cm.camtel.nextfleet.desktop.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Lot 3 « gestion de parc » : même contrat pour le serveur réel et la démonstration. */
public interface ParcGateway {

    List<Parc.Booking> bookings(Instant from, Instant to, boolean mine);

    List<Parc.Availability> availability(Instant start, Instant end);

    Parc.Booking book(Parc.BookingDraft d);

    Parc.Booking decide(UUID id, boolean approve, String note);

    Parc.Booking cancelBooking(UUID id, String reason);

    Parc.Booking handover(UUID id, BigDecimal odometerKm, Integer fuelPct);

    Parc.Booking giveBack(UUID id, BigDecimal odometerKm, Integer fuelPct, String note, boolean damage);

    List<Parc.Incident> incidents(boolean openOnly);

    Parc.Incident declare(Parc.IncidentDraft d);

    Parc.Incident updateIncident(UUID id, Parc.IncidentUpdate u);

    List<Parc.Fine> fines();

    Parc.DriverAtTime driverAt(UUID vehicleId, Instant at);

    Parc.Fine addFine(Parc.FineDraft d);

    Parc.Fine setFineStatus(UUID id, String status, LocalDate paidOn, Boolean chargedToDriver, String note);

    List<Parc.Part> parts(String query);

    Parc.Part addPart(Parc.PartDraft d);

    List<Parc.Movement> movements(UUID partId);

    Parc.Part move(UUID partId, Parc.MovementDraft d);

    List<Parc.Plan> plans(UUID vehicleId);

    List<Parc.PlanTemplate> planTemplates();

    Parc.Plan addPlan(Parc.PlanDraft d);

    Parc.Plan planDone(UUID id, LocalDate doneOn, BigDecimal odometerKm);

    /** Désactive un programme (POST /api/v1/service-plans/{id}/deactivate) : il ne génère plus d'échéance. */
    void deactivatePlan(UUID id);

    List<Parc.Utilization> utilization(int days);

    List<Parc.VehicleCost> costs(int months);

    List<Parc.Replacement> replacement();

    List<Parc.DriverBehaviour> driving(int days, int speedLimitKmh);
}
