package cm.camtel.nextfleet.desktop.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Gestion de parc (lot 3) : réservations de pool, sinistres, contraventions, magasin, entretien préventif, analyses.
 * Miroir exact des réponses de l'API (mêmes noms de champs, lus par {@link JsonRecords}).
 */
public final class Parc {

    private Parc() { }

    // ---------------------------------------------------------------- réservations

    public record Booking(UUID id, String reference, UUID vehicleId, String registration, String vehicleLabel, Instant start,
                          Instant end, String status, String purpose, String destination, Integer passengers, String requestedBy,
                          boolean mine, UUID driverId, String driverName, String decidedBy, String decisionNote, Instant handedOverAt,
                          BigDecimal odometerOutKm, Integer fuelOutPct, Instant returnedAt, BigDecimal odometerInKm, Integer fuelInPct,
                          String returnNote, boolean damageReported, BigDecimal distanceKm, boolean canDecide, boolean detailsHidden) { }

    public record BookingDraft(UUID vehicleId, Instant start, Instant end, String purpose, String destination, Integer passengers,
                               UUID driverId) { }

    public record Availability(UUID vehicleId, String registration, String label, String category, Integer seats, boolean free,
                               String reason, BigDecimal lastKm) { }

    // ---------------------------------------------------------------- sinistres

    public record Incident(UUID id, String reference, UUID vehicleId, String registration, String vehicleLabel, String kind,
                           String severity, Instant occurredAt, String place, String description, boolean injuries,
                           boolean thirdParty, String thirdPartyInfo, String policeReportRef, boolean vehicleDrivable, String status,
                           String insurerClaimRef, BigDecimal estimatedCostXaf, BigDecimal finalCostXaf, BigDecimal insurerPaidXaf,
                           BigDecimal netCostXaf, String responsibility, UUID driverId, String driverName, String driverSource,
                           UUID maintenanceOrderId, List<UUID> photoFileIds, String declaredBy, Instant createdAt, String closingNote,
                           List<String> nextStatuses) { }

    public record IncidentDraft(UUID vehicleId, String kind, String severity, Instant occurredAt, String place, String description,
                                boolean injuries, boolean thirdParty, String thirdPartyInfo, String policeReportRef,
                                Boolean vehicleDrivable, UUID driverId, List<UUID> photoFileIds) { }

    public record IncidentUpdate(String status, String insurerClaimRef, BigDecimal estimatedCostXaf, BigDecimal finalCostXaf,
                                 BigDecimal insurerPaidXaf, String responsibility, String closingNote, boolean createWorkOrder) { }

    // ---------------------------------------------------------------- contraventions

    public record Fine(UUID id, UUID vehicleId, String registration, Instant offenceAt, String place, String offence,
                       String noticeNumber, BigDecimal amountXaf, LocalDate dueOn, String status, LocalDate paidOn,
                       boolean chargedToDriver, UUID driverId, String driverName, String driverSource, String note, UUID fileId,
                       String recordedBy, boolean overdue) { }

    public record FineDraft(UUID vehicleId, Instant offenceAt, String place, String offence, String noticeNumber,
                            BigDecimal amountXaf, LocalDate dueOn, UUID driverId, String note, UUID fileId) { }

    public record DriverAtTime(UUID driverId, String driverName, String source, String evidence) { }

    // ---------------------------------------------------------------- magasin

    public record Part(UUID id, String reference, String label, String category, String unit, BigDecimal quantity,
                       BigDecimal minQuantity, boolean belowMin, String location, String supplier, BigDecimal lastUnitCostXaf,
                       BigDecimal stockValueXaf, BigDecimal consumed90d, Instant lastMovementAt, UUID orgUnitId) { }

    public record PartDraft(UUID orgUnitId, String reference, String label, String category, String unit, BigDecimal minQuantity,
                            String location, UUID supplierId) { }

    public record Movement(long id, String kind, BigDecimal quantity, BigDecimal unitCostXaf, String vehicle, UUID maintenanceOrderId,
                           String orderTitle, String note, String author, Instant at) { }

    public record MovementDraft(String kind, BigDecimal quantity, BigDecimal unitCostXaf, UUID maintenanceOrderId, UUID vehicleId,
                                String note) { }

    // ---------------------------------------------------------------- entretien préventif

    public record Plan(UUID id, UUID vehicleId, String registration, String vehicleLabel, String direction, String task,
                       String categoryCode, Integer everyKm, Integer everyMonths, LocalDate lastDoneOn, BigDecimal lastDoneKm,
                       BigDecimal currentKm, BigDecimal nextDueKm, LocalDate nextDueOn, BigDecimal remainingKm, Long daysLeft,
                       String state, int progressPct) { }

    public record PlanDraft(UUID vehicleId, String task, String categoryCode, Integer everyKm, Integer everyMonths,
                            LocalDate lastDoneOn, BigDecimal lastDoneKm) { }

    public record PlanTemplate(String task, String categoryCode, Integer everyKm, Integer everyMonths) {
        @Override
        public String toString() {
            String p = everyKm != null && everyMonths != null ? everyKm / 1000 + " 000 km ou " + everyMonths + " mois"
                    : everyKm != null ? everyKm / 1000 + " 000 km" : everyMonths + " mois";
            return task + " — " + p;
        }
    }

    // ---------------------------------------------------------------- analyses

    public record Utilization(UUID vehicleId, String registration, String label, String direction, String vehicleStatus, int days,
                              int daysUsed, int utilizationPct, int missions, int bookings, BigDecimal hoursUsed, BigDecimal kmInPeriod,
                              Instant lastUsedAt, Long idleDays, String level) { }

    public record VehicleCost(UUID vehicleId, String registration, String label, String direction, BigDecimal fuelXaf,
                              BigDecimal maintenanceXaf, BigDecimal incidentsXaf, BigDecimal finesXaf, BigDecimal partsXaf,
                              BigDecimal totalXaf, BigDecimal km, BigDecimal costPerKm, BigDecimal fleetMedianCostPerKm,
                              Integer costPerKmIndex) { }

    public record Replacement(UUID vehicleId, String registration, String label, String direction, Integer ageYears,
                              BigDecimal currentKm, BigDecimal costPerKm12m, BigDecimal maintenance12mXaf, int immobilisedDays12m,
                              int seriousIncidents24m, int score, String recommendation, List<String> reasons) { }

    public record DriverBehaviour(UUID driverId, String driverName, int missions, BigDecimal km, BigDecimal maxSpeedKmh,
                                  int speedingEpisodes, int harshBrakes, int harshAccels, Integer score, String level) { }

    // ---------------------------------------------------------------- libellés

    public static String bookingStatus(String s) {
        return switch (s == null ? "" : s) {
            case "DEMANDEE" -> "Demandée";
            case "APPROUVEE" -> "Validée";
            case "REFUSEE" -> "Refusée";
            case "ANNULEE" -> "Annulée";
            case "REMISE" -> "Clés remises";
            case "RETOURNEE" -> "Rendue";
            default -> s;
        };
    }

    public static String incidentStatus(String s) {
        return switch (s == null ? "" : s) {
            case "DECLARE" -> "Déclaré";
            case "EN_EXPERTISE" -> "En expertise";
            case "EN_REPARATION" -> "En réparation";
            case "CLOS" -> "Clos";
            case "CLASSE_SANS_SUITE" -> "Classé sans suite";
            default -> s;
        };
    }

    public static String incidentKind(String s) {
        return switch (s == null ? "" : s) {
            case "ACCIDENT" -> "Accident";
            case "DOMMAGE" -> "Dommage";
            case "BRIS_DE_GLACE" -> "Bris de glace";
            case "VOL" -> "Vol";
            case "VANDALISME" -> "Vandalisme";
            default -> "Autre";
        };
    }

    public static String severity(String s) {
        return switch (s == null ? "" : s) {
            case "MINEUR" -> "Mineur";
            case "MOYEN" -> "Moyen";
            case "GRAVE" -> "Grave";
            default -> s;
        };
    }

    public static String fineStatus(String s) {
        return switch (s == null ? "" : s) {
            case "A_PAYER" -> "À payer";
            case "PAYEE" -> "Payée";
            case "CONTESTEE" -> "Contestée";
            case "ANNULEE" -> "Annulée";
            default -> s;
        };
    }

    public static String driverSource(String s) {
        return switch (s == null ? "" : s) {
            case "MISSION" -> "d'après la mission";
            case "RESERVATION" -> "d'après la réservation";
            case "AFFECTATION" -> "d'après l'affectation";
            case "SAISIE" -> "indiqué à la saisie";
            default -> "conducteur non identifié";
        };
    }

    public static String planState(String s) {
        return switch (s == null ? "" : s) {
            case "EN_RETARD" -> "En retard";
            case "A_PREVOIR" -> "À prévoir";
            case "JAMAIS_FAIT" -> "Jamais réalisé";
            case "A_JOUR" -> "À jour";
            default -> s;
        };
    }

    public static String partCategory(String s) {
        return switch (s == null ? "" : s) {
            case "FILTRE" -> "Filtres";
            case "HUILE" -> "Huiles et fluides";
            case "FREINAGE" -> "Freinage";
            case "PNEUMATIQUE" -> "Pneumatiques";
            case "BATTERIE" -> "Batteries";
            case "ECLAIRAGE" -> "Éclairage";
            case "SUSPENSION" -> "Suspension";
            case "MOTEUR" -> "Moteur";
            case "CARROSSERIE" -> "Carrosserie";
            default -> "Autres";
        };
    }

    public static final List<String> PART_CATEGORIES = List.of("FILTRE", "HUILE", "FREINAGE", "PNEUMATIQUE", "BATTERIE", "ECLAIRAGE",
            "SUSPENSION", "MOTEUR", "CARROSSERIE", "AUTRE");
    public static final List<String> INCIDENT_KINDS = List.of("ACCIDENT", "DOMMAGE", "BRIS_DE_GLACE", "VOL", "VANDALISME", "AUTRE");
}
