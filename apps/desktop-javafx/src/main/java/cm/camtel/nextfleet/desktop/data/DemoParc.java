package cm.camtel.nextfleet.desktop.data;

import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.domain.security.Permission;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Lot 3 en démonstration : données FICTIVES de formation, mêmes règles que le serveur (valideur ≠ demandeur, créneau
 * libre, compteur qui ne recule pas, stock jamais négatif, clôture de sinistre avec coût final). Les montants et
 * indicateurs sont inventés pour la formation et ne décrivent aucun véhicule réel.
 */
final class DemoParc implements ParcGateway {

    private static final ZoneId DOUALA = ZoneId.of("Africa/Douala");

    private final Clock clock;
    private final List<Vehicle> vehicles;
    private final List<Models.Driver> drivers;
    private final Supplier<Session> session;
    private final Runnable pause;

    private final List<Parc.Booking> bookings = new CopyOnWriteArrayList<>();
    private final List<Parc.Incident> incidents = new CopyOnWriteArrayList<>();
    private final List<Parc.Fine> fines = new CopyOnWriteArrayList<>();
    private final List<Parc.Part> parts = new CopyOnWriteArrayList<>();
    private final Map<UUID, List<Parc.Movement>> movements = new ConcurrentHashMap<>();
    private final List<Parc.Plan> plans = new CopyOnWriteArrayList<>();
    private final Map<UUID, String> requesters = new ConcurrentHashMap<>();
    private long movementSeq = 1;

    /** Référence de la démonstration : {carburant, atelier et vidanges} sur 12 mois, pour que les analyses égalent l'écran Coûts. */
    private Supplier<BigDecimal[]> reference = () -> null;

    void reference(Supplier<BigDecimal[]> r) {
        this.reference = r;
    }

    DemoParc(Clock clock, List<Vehicle> vehicles, List<Models.Driver> drivers, Supplier<Session> session, Runnable pause) {
        this.clock = clock;
        this.vehicles = vehicles;
        this.drivers = drivers;
        this.session = session;
        this.pause = pause;
        seed();
    }

    // ================================================================ réservations

    @Override
    public List<Parc.Booking> bookings(Instant from, Instant to, boolean mine) {
        pause.run();
        Session s = need(Permission.VEHICLE_READ, Permission.BOOKING_REQUEST, Permission.BOOKING_APPROVE);
        boolean approver = s.can(Permission.BOOKING_APPROVE);
        return bookings.stream()
                .filter(b -> from == null || b.end().isAfter(from))
                .filter(b -> to == null || b.start().isBefore(to))
                .filter(b -> !mine || s.displayName().equals(requesters.get(b.id())))
                .map(b -> view(b, s, approver))
                .sorted(Comparator.comparing(Parc.Booking::start)).toList();
    }

    @Override
    public List<Parc.Availability> availability(Instant start, Instant end) {
        pause.run();
        need(Permission.BOOKING_REQUEST, Permission.BOOKING_APPROVE);
        List<Parc.Availability> out = new ArrayList<>();
        for (Vehicle v : active()) {
            String reason = switch (v.status()) {
                case MAINTENANCE -> "À l'atelier";
                case OUT_OF_SERVICE -> "Hors service";
                default -> null;
            };
            if (reason == null) {
                Optional<Parc.Booking> busy = bookings.stream().filter(b -> b.vehicleId().equals(v.id()) && engaged(b)
                        && b.start().isBefore(end) && b.end().isAfter(start)).findFirst();
                if (busy.isPresent()) reason = "Réservé (" + busy.get().reference() + ")";
            }
            out.add(new Parc.Availability(v.id(), v.registration(), v.label(), v.category(), seats(v.category()), reason == null, reason,
                    v.odometerKm()));
        }
        return out;
    }

    @Override
    public Parc.Booking book(Parc.BookingDraft d) {
        pause.run();
        Session s = need(Permission.BOOKING_REQUEST);
        Vehicle v = vehicle(d.vehicleId());
        if (d.start() == null || d.end() == null || !d.end().isAfter(d.start())) throw bad("La fin doit suivre le début.");
        if (Duration.between(d.start(), d.end()).toDays() > 31) throw bad("Une réservation dure au plus 31 jours.");
        if (d.start().isBefore(clock.instant().minus(1, ChronoUnit.HOURS))) throw bad("Le créneau est déjà passé.");
        if (d.purpose() == null || d.purpose().strip().length() < 3) throw bad("Objet du déplacement obligatoire.");
        if (v.status() == Models.VehicleStatus.MAINTENANCE || v.status() == Models.VehicleStatus.OUT_OF_SERVICE) {
            throw conflict("Ce véhicule est indisponible.");
        }
        conflictCheck(v.id(), d.start(), d.end(), null);
        String driverName = d.driverId() == null ? matchingDriver(s.displayName()) : drivers.stream()
                .filter(x -> x.id().equals(d.driverId())).map(Models.Driver::fullName).findFirst().orElse(null);
        Parc.Booking b = new Parc.Booking(UUID.randomUUID(), ref("RES", bookings.size() + 1), v.id(), v.registration(), v.label(),
                d.start(), d.end(), "DEMANDEE", d.purpose().strip(), blank(d.destination()), d.passengers(), s.displayName(), true,
                d.driverId(), driverName, null, null, null, null, null, null, null, null, null, false, null, false, false);
        requesters.put(b.id(), s.displayName());
        bookings.add(b);
        return view(b, s, s.can(Permission.BOOKING_APPROVE));
    }

    @Override
    public Parc.Booking decide(UUID id, boolean approve, String note) {
        pause.run();
        Session s = need(Permission.BOOKING_APPROVE);
        Parc.Booking b = booking(id);
        if (s.displayName().equals(requesters.get(id))) {
            throw new GatewayException(GatewayException.Kind.FORBIDDEN, "Une réservation est validée par une autre personne que son demandeur.");
        }
        if (!"DEMANDEE".equals(b.status())) throw conflict("Cette réservation a déjà été traitée.");
        if (approve) conflictCheck(b.vehicleId(), b.start(), b.end(), id);
        else if (note == null || note.strip().length() < 5) throw bad("Motif du refus obligatoire (5 caractères au moins).");
        return replace(b, with(b, approve ? "APPROUVEE" : "REFUSEE", s.displayName(), blank(note)), s);
    }

    @Override
    public Parc.Booking cancelBooking(UUID id, String reason) {
        pause.run();
        Session s = requireSession();
        Parc.Booking b = booking(id);
        if (!s.displayName().equals(requesters.get(id)) && !s.can(Permission.BOOKING_APPROVE)) throw forbidden();
        if (!"DEMANDEE".equals(b.status()) && !"APPROUVEE".equals(b.status())) throw conflict("Seule une réservation demandée ou validée peut être annulée.");
        if (reason == null || reason.strip().length() < 5) throw bad("Motif d'annulation obligatoire (5 caractères au moins).");
        return replace(b, with(b, "ANNULEE", b.decidedBy(), "Annulée : " + reason.strip()), s);
    }

    @Override
    public Parc.Booking handover(UUID id, BigDecimal km, Integer fuel) {
        pause.run();
        Session s = need(Permission.BOOKING_APPROVE);
        Parc.Booking b = booking(id);
        if (!"APPROUVEE".equals(b.status())) throw conflict("Les clés se remettent pour une réservation validée.");
        Vehicle v = vehicle(b.vehicleId());
        if (km == null) throw bad("Kilométrage au départ obligatoire.");
        if (v.odometerKm() != null && km.compareTo(v.odometerKm()) < 0) {
            throw bad("Le compteur ne peut pas reculer : dernier relevé " + v.odometerKm().toPlainString() + " km.");
        }
        Parc.Booking n = new Parc.Booking(b.id(), b.reference(), b.vehicleId(), b.registration(), b.vehicleLabel(), b.start(), b.end(),
                "REMISE", b.purpose(), b.destination(), b.passengers(), b.requestedBy(), b.mine(), b.driverId(), b.driverName(),
                b.decidedBy(), b.decisionNote(), clock.instant(), km, fuel, null, null, null, null, false, null, false, false);
        return replace(b, n, s);
    }

    @Override
    public Parc.Booking giveBack(UUID id, BigDecimal km, Integer fuel, String note, boolean damage) {
        pause.run();
        Session s = need(Permission.BOOKING_APPROVE);
        Parc.Booking b = booking(id);
        if (!"REMISE".equals(b.status())) throw conflict("Ce véhicule n'a pas été remis.");
        if (km == null) throw bad("Kilométrage au retour obligatoire.");
        if (km.compareTo(b.odometerOutKm()) < 0) throw bad("Le kilométrage au retour est inférieur à celui du départ.");
        if (damage && (note == null || note.strip().length() < 5)) throw bad("Décrivez le dommage constaté (5 caractères au moins).");
        Parc.Booking n = new Parc.Booking(b.id(), b.reference(), b.vehicleId(), b.registration(), b.vehicleLabel(), b.start(), b.end(),
                "RETOURNEE", b.purpose(), b.destination(), b.passengers(), b.requestedBy(), b.mine(), b.driverId(), b.driverName(),
                b.decidedBy(), b.decisionNote(), b.handedOverAt(), b.odometerOutKm(), b.fuelOutPct(), clock.instant(), km, fuel,
                blank(note), damage, km.subtract(b.odometerOutKm()), false, false);
        return replace(b, n, s);
    }

    // ================================================================ sinistres

    @Override
    public List<Parc.Incident> incidents(boolean openOnly) {
        pause.run();
        need(Permission.VEHICLE_READ, Permission.INCIDENT_MANAGE, Permission.INCIDENT_DECLARE);
        List<String> order = List.of("DECLARE", "EN_EXPERTISE", "EN_REPARATION", "CLOS", "CLASSE_SANS_SUITE");
        return incidents.stream().filter(i -> !openOnly || !i.status().startsWith("CL"))
                .sorted(Comparator.comparingInt((Parc.Incident i) -> order.indexOf(i.status()))
                        .thenComparing(Parc.Incident::occurredAt, Comparator.reverseOrder())).toList();
    }

    @Override
    public Parc.Incident declare(Parc.IncidentDraft d) {
        pause.run();
        Session s = need(Permission.INCIDENT_DECLARE);
        Vehicle v = vehicle(d.vehicleId());
        if (d.description() == null || d.description().strip().length() < 10) throw bad("Décrivez les faits (10 caractères au moins).");
        if (d.thirdParty() && (d.thirdPartyInfo() == null || d.thirdPartyInfo().strip().length() < 3)) {
            throw bad("Coordonnées du tiers obligatoires (nom, immatriculation, assureur).");
        }
        boolean drivable = d.vehicleDrivable() == null || d.vehicleDrivable();
        Instant at = d.occurredAt() == null ? clock.instant() : d.occurredAt();
        String driver = matchingDriver(s.displayName());
        if (driver == null) driver = v.driverName();
        Parc.Incident i = incident(UUID.randomUUID(), ref("SIN", incidents.size() + 1), v, d.kind(), d.severity(), at, blank(d.place()),
                d.description().strip(), d.injuries(), d.thirdParty(), blank(d.thirdPartyInfo()), blank(d.policeReportRef()), drivable,
                "DECLARE", null, null, null, null, "NON_DETERMINEE", driver, "SAISIE", s.displayName(), null);
        incidents.add(0, i);
        return i;
    }

    @Override
    public Parc.Incident updateIncident(UUID id, Parc.IncidentUpdate u) {
        pause.run();
        need(Permission.INCIDENT_MANAGE);
        Parc.Incident b = incidents.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> notFound("Sinistre introuvable."));
        String to = blank(u.status()) == null ? b.status() : u.status();
        if (!to.equals(b.status()) && !b.nextStatuses().contains(to)) throw bad("Passage non permis.");
        BigDecimal fin = u.finalCostXaf() != null ? u.finalCostXaf() : b.finalCostXaf();
        BigDecimal paid = u.insurerPaidXaf() != null ? u.insurerPaidXaf() : b.insurerPaidXaf();
        if ("CLOS".equals(to) && fin == null) throw bad("Coût final obligatoire pour clore le sinistre.");
        if (fin != null && paid != null && paid.compareTo(fin) > 0) throw bad("Le remboursement de l'assureur dépasse le coût final.");
        if ("CLASSE_SANS_SUITE".equals(to) && (u.closingNote() == null || u.closingNote().strip().length() < 5)) {
            throw bad("Motif du classement obligatoire (5 caractères au moins).");
        }
        Vehicle v = vehicle(b.vehicleId());
        Parc.Incident n = incident(b.id(), b.reference(), v, b.kind(), b.severity(), b.occurredAt(), b.place(), b.description(),
                b.injuries(), b.thirdParty(), b.thirdPartyInfo(), b.policeReportRef(), b.vehicleDrivable(), to,
                u.insurerClaimRef() != null ? u.insurerClaimRef() : b.insurerClaimRef(),
                u.estimatedCostXaf() != null ? u.estimatedCostXaf() : b.estimatedCostXaf(), fin, paid,
                u.responsibility() != null ? u.responsibility() : b.responsibility(), b.driverName(), b.driverSource(), b.declaredBy(),
                u.closingNote() != null ? u.closingNote() : b.closingNote());
        incidents.set(incidents.indexOf(b), n);
        return n;
    }

    // ================================================================ contraventions

    @Override
    public List<Parc.Fine> fines() {
        pause.run();
        need(Permission.FINE_MANAGE, Permission.COST_READ);
        List<String> order = List.of("A_PAYER", "CONTESTEE", "PAYEE", "ANNULEE");
        return fines.stream().sorted(Comparator.comparingInt((Parc.Fine f) -> order.indexOf(f.status()))
                .thenComparing(Parc.Fine::offenceAt, Comparator.reverseOrder())).toList();
    }

    @Override
    public Parc.DriverAtTime driverAt(UUID vehicleId, Instant at) {
        pause.run();
        need(Permission.FINE_MANAGE, Permission.INCIDENT_MANAGE);
        Instant t = at == null ? clock.instant() : at;
        for (Parc.Booking b : bookings) {
            if (b.vehicleId().equals(vehicleId) && b.handedOverAt() != null && !b.handedOverAt().isAfter(t)
                    && (b.returnedAt() == null || !b.returnedAt().isBefore(t)) && b.driverName() != null) {
                return new Parc.DriverAtTime(b.driverId(), b.driverName(), "RESERVATION", "Réservation " + b.reference());
            }
        }
        Vehicle v = vehicle(vehicleId);
        if (v.driverName() != null) {
            String full = drivers.stream().filter(d -> v.registration().equals(d.assignedVehicle())).map(Models.Driver::fullName)
                    .findFirst().orElse(v.driverName());
            return new Parc.DriverAtTime(null, full, "AFFECTATION", "Affectation du véhicule");
        }
        return new Parc.DriverAtTime(null, null, "INCONNU", null);
    }

    @Override
    public Parc.Fine addFine(Parc.FineDraft d) {
        pause.run();
        Session s = need(Permission.FINE_MANAGE);
        Vehicle v = vehicle(d.vehicleId());
        if (d.offenceAt() == null || d.offenceAt().isAfter(clock.instant())) throw bad("Date de l'infraction invalide.");
        if (d.offence() == null || d.offence().strip().length() < 3) throw bad("Nature de l'infraction obligatoire.");
        if (d.amountXaf() == null || d.amountXaf().signum() <= 0) throw bad("Montant obligatoire.");
        if (d.noticeNumber() != null && fines.stream().anyMatch(f -> d.noticeNumber().strip().equalsIgnoreCase(f.noticeNumber()))) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Cet avis de contravention a déjà été enregistré.");
        }
        Parc.DriverAtTime who = driverAt(v.id(), d.offenceAt());
        Parc.Fine f = new Parc.Fine(UUID.randomUUID(), v.id(), v.registration(), d.offenceAt(), blank(d.place()), d.offence().strip(),
                blank(d.noticeNumber()), d.amountXaf(), d.dueOn(), "A_PAYER", null, false, who.driverId(), who.driverName(),
                who.source(), blank(d.note()), null, s.displayName(), d.dueOn() != null && d.dueOn().isBefore(today()));
        fines.add(0, f);
        return f;
    }

    @Override
    public Parc.Fine setFineStatus(UUID id, String status, LocalDate paidOn, Boolean charged, String note) {
        pause.run();
        need(Permission.FINE_MANAGE);
        Parc.Fine f = fines.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> notFound("Contravention introuvable."));
        if ("PAYEE".equals(f.status()) && !"PAYEE".equals(status)) throw conflict("Une contravention payée ne change plus de statut.");
        boolean ch = charged != null ? charged : f.chargedToDriver();
        if (ch && f.driverName() == null) throw bad("Aucun conducteur identifié : imputation impossible.");
        LocalDate paid = "PAYEE".equals(status) ? (paidOn != null ? paidOn : today()) : null;
        Parc.Fine n = new Parc.Fine(f.id(), f.vehicleId(), f.registration(), f.offenceAt(), f.place(), f.offence(), f.noticeNumber(),
                f.amountXaf(), f.dueOn(), status, paid, ch, f.driverId(), f.driverName(), f.driverSource(),
                note == null ? f.note() : (f.note() == null ? note : f.note() + " — " + note), f.fileId(), f.recordedBy(),
                "A_PAYER".equals(status) && f.dueOn() != null && f.dueOn().isBefore(today()));
        fines.set(fines.indexOf(f), n);
        return n;
    }

    // ================================================================ magasin

    @Override
    public List<Parc.Part> parts(String query) {
        pause.run();
        need(Permission.STOCK_WRITE, Permission.MAINTENANCE_WRITE, Permission.COST_READ);
        String q = query == null ? "" : query.strip().toLowerCase(java.util.Locale.ROOT);
        return parts.stream().filter(p -> q.isEmpty() || p.label().toLowerCase(java.util.Locale.ROOT).contains(q)
                        || p.reference().toLowerCase(java.util.Locale.ROOT).contains(q))
                .sorted(Comparator.comparing(Parc.Part::category).thenComparing(Parc.Part::label)).toList();
    }

    @Override
    public Parc.Part addPart(Parc.PartDraft d) {
        pause.run();
        need(Permission.STOCK_WRITE);
        if (d.reference() == null || d.reference().replaceAll("[^A-Za-z0-9]", "").length() < 2) throw bad("Référence obligatoire.");
        if (d.label() == null || d.label().strip().length() < 2) throw bad("Désignation obligatoire.");
        String norm = d.reference().replaceAll("[^A-Za-z0-9]", "").toUpperCase(java.util.Locale.ROOT);
        if (parts.stream().anyMatch(p -> p.reference().replaceAll("[^A-Za-z0-9]", "").equalsIgnoreCase(norm))) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Cette référence de pièce existe déjà dans cette entité.");
        }
        Parc.Part p = new Parc.Part(UUID.randomUUID(), d.reference().strip(), d.label().strip(), d.category() == null ? "AUTRE" : d.category(),
                d.unit() == null ? "pièce" : d.unit(), BigDecimal.ZERO, d.minQuantity() == null ? BigDecimal.ZERO : d.minQuantity(),
                d.minQuantity() != null && d.minQuantity().signum() > 0, blank(d.location()), null, null, null, BigDecimal.ZERO, null, null);
        parts.add(p);
        movements.put(p.id(), new CopyOnWriteArrayList<>());
        return p;
    }

    @Override
    public List<Parc.Movement> movements(UUID partId) {
        pause.run();
        need(Permission.STOCK_WRITE, Permission.MAINTENANCE_WRITE, Permission.COST_READ);
        return List.copyOf(movements.getOrDefault(partId, List.of()));
    }

    @Override
    public Parc.Part move(UUID partId, Parc.MovementDraft d) {
        pause.run();
        Session s = need(Permission.STOCK_WRITE);
        Parc.Part p = parts.stream().filter(x -> x.id().equals(partId)).findFirst().orElseThrow(() -> notFound("Pièce introuvable."));
        if (d.quantity() == null || d.quantity().signum() == 0) throw bad("Quantité obligatoire.");
        BigDecimal q = switch (d.kind()) {
            case "ENTREE" -> {
                if (d.unitCostXaf() == null) throw bad("Coût unitaire d'achat obligatoire.");
                yield d.quantity().abs();
            }
            case "SORTIE" -> {
                if (d.vehicleId() == null && d.maintenanceOrderId() == null) throw bad("Une sortie part vers un véhicule ou une intervention.");
                yield d.quantity().abs().negate();
            }
            default -> {
                if (d.note() == null || d.note().strip().length() < 5) throw bad("Motif de l'ajustement obligatoire (5 caractères au moins).");
                yield d.quantity();
            }
        };
        BigDecimal stock = p.quantity().add(q);
        if (stock.signum() < 0) throw new GatewayException(GatewayException.Kind.CONFLICT, "Stock insuffisant pour cette sortie.");
        String veh = d.vehicleId() == null ? null : vehicle(d.vehicleId()).registration();
        movements.computeIfAbsent(partId, k -> new CopyOnWriteArrayList<>()).add(0, new Parc.Movement(movementSeq++, d.kind(), q,
                d.unitCostXaf(), veh, d.maintenanceOrderId(), null, blank(d.note()), s.displayName(), clock.instant()));
        Parc.Part n = part(p, stock, "ENTREE".equals(d.kind()) ? d.unitCostXaf() : p.lastUnitCostXaf(),
                "SORTIE".equals(d.kind()) ? p.consumed90d().add(q.abs()) : p.consumed90d(), clock.instant());
        parts.set(parts.indexOf(p), n);
        return n;
    }

    // ================================================================ entretien préventif

    @Override
    public List<Parc.Plan> plans(UUID vehicleId) {
        pause.run();
        need(Permission.VEHICLE_READ, Permission.MAINTENANCE_WRITE);
        List<String> order = List.of("EN_RETARD", "A_PREVOIR", "JAMAIS_FAIT", "A_JOUR");
        return plans.stream().filter(p -> vehicleId == null || p.vehicleId().equals(vehicleId))
                .map(p -> plan(p.id(), vehicle(p.vehicleId()), p.task(), p.categoryCode(), p.everyKm(), p.everyMonths(), p.lastDoneOn(), p.lastDoneKm()))
                .sorted(Comparator.comparingInt((Parc.Plan p) -> order.indexOf(p.state())).thenComparing(p -> -p.progressPct())).toList();
    }

    @Override
    public List<Parc.PlanTemplate> planTemplates() {
        return List.of(
                new Parc.PlanTemplate("Vidange moteur et filtre à huile", "VIDANGE", 10000, 6),
                new Parc.PlanTemplate("Filtre à air", "MOTEUR", 20000, 12),
                new Parc.PlanTemplate("Filtre à carburant", "POMPES", 40000, 24),
                new Parc.PlanTemplate("Plaquettes de frein (contrôle)", "FREINAGE", 20000, 12),
                new Parc.PlanTemplate("Liquide de frein", "FREINAGE", null, 24),
                new Parc.PlanTemplate("Courroie de distribution", "MOTEUR", 100000, 60),
                new Parc.PlanTemplate("Permutation des pneus", "PNEUMATIQUE", 10000, null),
                new Parc.PlanTemplate("Batterie (contrôle)", "BATTERIE", null, 12),
                new Parc.PlanTemplate("Climatisation (recharge)", "ELECTRICITE", null, 24));
    }

    @Override
    public Parc.Plan addPlan(Parc.PlanDraft d) {
        pause.run();
        need(Permission.MAINTENANCE_WRITE, Permission.VEHICLE_WRITE);
        if (d.task() == null || d.task().strip().length() < 3) throw bad("Tâche obligatoire.");
        if (d.everyKm() == null && d.everyMonths() == null) throw bad("Indiquez une périodicité en km ou en mois.");
        if (plans.stream().anyMatch(p -> p.vehicleId().equals(d.vehicleId()) && p.task().equalsIgnoreCase(d.task().strip()))) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Ce véhicule a déjà un plan actif pour cette tâche.");
        }
        Parc.Plan p = plan(UUID.randomUUID(), vehicle(d.vehicleId()), d.task().strip(), d.categoryCode(), d.everyKm(), d.everyMonths(),
                d.lastDoneOn(), d.lastDoneKm());
        plans.add(p);
        return p;
    }

    @Override
    public Parc.Plan planDone(UUID id, LocalDate doneOn, BigDecimal km) {
        pause.run();
        need(Permission.MAINTENANCE_WRITE, Permission.VEHICLE_WRITE);
        Parc.Plan p = plans.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> notFound("Plan introuvable."));
        Vehicle v = vehicle(p.vehicleId());
        Parc.Plan n = plan(p.id(), v, p.task(), p.categoryCode(), p.everyKm(), p.everyMonths(), doneOn == null ? today() : doneOn,
                km != null ? km : v.odometerKm());
        plans.set(plans.indexOf(p), n);
        return n;
    }

    @Override
    public void deactivatePlan(UUID id) {
        pause.run();
        need(Permission.MAINTENANCE_WRITE, Permission.VEHICLE_WRITE);
        if (!plans.removeIf(x -> x.id().equals(id))) throw notFound("Plan introuvable.");
    }

    // ================================================================ analyses (valeurs fictives, déterministes)

    @Override
    public List<Parc.Utilization> utilization(int days) {
        pause.run();
        need(Permission.VEHICLE_READ);
        List<Parc.Utilization> out = new ArrayList<>();
        for (Vehicle v : active()) {
            Random r = rnd(v, 1);
            boolean stopped = v.status() == Models.VehicleStatus.MAINTENANCE || v.status() == Models.VehicleStatus.OUT_OF_SERVICE;
            int used = stopped ? r.nextInt(3) : switch (v.category() == null ? "" : v.category()) {
                case "Minibus", "Pick-up" -> 17 + r.nextInt(12);
                case "Berline" -> 6 + r.nextInt(14);
                default -> 3 + r.nextInt(20);
            };
            used = Math.min(days, used);
            int pct = Math.round(used * 100f / days);
            long idle = stopped ? 9 + r.nextInt(20) : r.nextInt(4);
            String level = stopped ? "IMMOBILISE" : pct >= 80 ? "INTENSIF" : pct < 25 ? "SOUS_UTILISE" : "NORMAL";
            out.add(new Parc.Utilization(v.id(), v.registration(), v.label(), v.direction(), v.status().name(), days, used, pct,
                    used / 2 + r.nextInt(3), r.nextInt(4), BigDecimal.valueOf(used * (3 + r.nextInt(5))), BigDecimal.valueOf(used * (40 + r.nextInt(90))),
                    clock.instant().minus(idle, ChronoUnit.DAYS), idle, level));
        }
        out.sort(Comparator.comparingInt(Parc.Utilization::utilizationPct));
        return out;
    }

    @Override
    public List<Parc.VehicleCost> costs(int months) {
        pause.run();
        need(Permission.COST_READ);
        List<Object[]> raw = new ArrayList<>();
        for (Vehicle v : active()) {
            Random r = rnd(v, 2);
            BigDecimal km = BigDecimal.valueOf((6000 + r.nextInt(22000)) * months / 12);
            BigDecimal fuel = km.multiply(BigDecimal.valueOf(0.11 + r.nextDouble() * 0.06)).multiply(BigDecimal.valueOf(840)).setScale(0, RoundingMode.HALF_UP);
            int age = v.modelYear() == null ? 4 : Math.max(1, today().getYear() - v.modelYear());
            BigDecimal maint = BigDecimal.valueOf((180000 + r.nextInt(420000) + age * 90000L) * months / 12);
            BigDecimal inc = incidents.stream().filter(i -> i.vehicleId().equals(v.id()) && i.netCostXaf() != null && "CLOS".equals(i.status()))
                    .map(Parc.Incident::netCostXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal fin = fines.stream().filter(f -> f.vehicleId().equals(v.id()) && "PAYEE".equals(f.status()) && !f.chargedToDriver())
                    .map(Parc.Fine::amountXaf).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal pts = BigDecimal.valueOf(r.nextInt(6) * 15000L);
            raw.add(new Object[]{v, fuel, maint, inc, fin, pts, km});
        }
        // données démo cohérentes : carburant et atelier ramenés aux totaux de l'écran Coûts (même période), et distance
        // déduite des litres (prix fictif 840 FCFA/L, 11 à 17 L/100 km selon le véhicule)
        BigDecimal[] ref = reference.get();
        if (ref != null && !raw.isEmpty()) {
            BigDecimal f0 = raw.stream().map(o -> (BigDecimal) o[1]).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal m0 = raw.stream().map(o -> (BigDecimal) o[2]).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal kf = ref[0].multiply(BigDecimal.valueOf(months)).divide(BigDecimal.valueOf(12), 6, RoundingMode.HALF_UP);
            BigDecimal km0 = ref[1].multiply(BigDecimal.valueOf(months)).divide(BigDecimal.valueOf(12), 6, RoundingMode.HALF_UP);
            for (Object[] o : raw) {
                Random r = rnd((Vehicle) o[0], 2);
                BigDecimal fuel = ((BigDecimal) o[1]).multiply(kf).divide(f0, 0, RoundingMode.HALF_UP);
                o[1] = fuel;
                o[2] = ((BigDecimal) o[2]).multiply(km0).divide(m0, 0, RoundingMode.HALF_UP);
                double lPer100 = 11 + r.nextInt(7);
                o[6] = fuel.divide(BigDecimal.valueOf(840), 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100 / lPer100)).setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ONE);
            }
        }
        List<BigDecimal> perKm = raw.stream().map(o -> total(o).divide((BigDecimal) o[6], 0, RoundingMode.HALF_UP)).sorted().toList();
        BigDecimal median = perKm.isEmpty() ? null : perKm.get(perKm.size() / 2);
        List<Parc.VehicleCost> out = new ArrayList<>();
        for (Object[] o : raw) {
            Vehicle v = (Vehicle) o[0];
            BigDecimal t = total(o);
            BigDecimal cpk = t.divide((BigDecimal) o[6], 0, RoundingMode.HALF_UP);
            out.add(new Parc.VehicleCost(v.id(), v.registration(), v.label(), v.direction(), (BigDecimal) o[1], (BigDecimal) o[2],
                    (BigDecimal) o[3], (BigDecimal) o[4], (BigDecimal) o[5], t, (BigDecimal) o[6], cpk, median,
                    median == null ? null : cpk.multiply(BigDecimal.valueOf(100)).divide(median, 0, RoundingMode.HALF_UP).intValue()));
        }
        out.sort(Comparator.comparing(Parc.VehicleCost::totalXaf).reversed());
        return out;
    }

    @Override
    public List<Parc.Replacement> replacement() {
        pause.run();
        need(Permission.COST_READ);
        Map<UUID, Parc.VehicleCost> c = new ConcurrentHashMap<>();
        costs(12).forEach(x -> c.put(x.vehicleId(), x));
        List<Parc.Replacement> out = new ArrayList<>();
        for (Vehicle v : active()) {
            Integer age = v.modelYear() == null ? null : today().getYear() - v.modelYear();
            BigDecimal km = v.odometerKm();
            Parc.VehicleCost vc = c.get(v.id());
            int immo = v.status() == Models.VehicleStatus.OUT_OF_SERVICE ? 46 : v.status() == Models.VehicleStatus.MAINTENANCE ? 18 : rnd(v, 3).nextInt(8);
            int grave = (int) incidents.stream().filter(i -> i.vehicleId().equals(v.id()) && "GRAVE".equals(i.severity())).count();
            int score = 0;
            List<String> reasons = new ArrayList<>();
            if (age != null && age >= 10) { score += 40; reasons.add(age + " ans (≥ 10)"); }
            else if (age != null && age >= 7) { score += 25; reasons.add(age + " ans (≥ 7)"); }
            if (km != null && km.compareTo(BigDecimal.valueOf(300000)) >= 0) { score += 35; reasons.add("plus de 300 000 km"); }
            else if (km != null && km.compareTo(BigDecimal.valueOf(100000)) >= 0) { score += 20; reasons.add("plus de 100 000 km"); }
            if (vc != null && vc.costPerKmIndex() != null && vc.costPerKmIndex() >= 130) {
                score += 20;
                reasons.add("coût au km " + vc.costPerKmIndex() + " % de la médiane du parc");
            }
            if (immo >= 30) { score += 15; reasons.add(immo + " jours d'immobilisation sur 12 mois"); }
            if (grave > 0) { score += 10; reasons.add(grave + " sinistre(s) grave(s) en 24 mois"); }
            score = Math.min(100, score);
            out.add(new Parc.Replacement(v.id(), v.registration(), v.label(), v.direction(), age, km, vc == null ? null : vc.costPerKm(),
                    vc == null ? null : vc.maintenanceXaf(), immo, grave, score,
                    score >= 60 ? "A_REMPLACER" : score >= 35 ? "A_SURVEILLER" : "CONSERVER", reasons));
        }
        out.sort(Comparator.comparingInt(Parc.Replacement::score).reversed());
        return out;
    }

    @Override
    public List<Parc.DriverBehaviour> driving(int days, int limit) {
        pause.run();
        need(Permission.GPS_READ);
        List<Parc.DriverBehaviour> out = new ArrayList<>();
        for (Models.Driver d : drivers) {
            Random r = new Random(d.fullName().hashCode());
            int missions = 2 + r.nextInt(14);
            BigDecimal km = BigDecimal.valueOf(missions * (35 + r.nextInt(120)));
            int speeding = r.nextInt(r.nextInt(4) == 0 ? 9 : 3);
            int brakes = r.nextInt(6);
            int accels = r.nextInt(5);
            double per100 = 100.0 / km.doubleValue();
            int score = (int) Math.max(0, Math.min(100, Math.round(100 - speeding * per100 * 8 - brakes * per100 * 4 - accels * per100 * 3)));
            String level = score >= 85 ? "EXEMPLAIRE" : score >= 70 ? "BON" : score >= 50 ? "A_ACCOMPAGNER" : "A_RISQUE";
            out.add(new Parc.DriverBehaviour(d.id(), d.fullName(), missions, km, BigDecimal.valueOf(88 + r.nextInt(40)), speeding, brakes, accels,
                    score, level));
        }
        out.sort(Comparator.comparingInt(b -> b.score() == null ? 1000 : b.score()));
        return out;
    }

    // ================================================================ jeu de données fictif

    private void seed() {
        List<Vehicle> v = active();
        if (v.isEmpty()) return;
        LocalDate today = today();
        LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        String[] people = {"Félix Kamga (démo)", "Claire Ngono", "Paul Essomba (démo)", "Jean Nguema", "Rose Etoa", "Luc Abena"};
        List<Vehicle> usable = v.stream().filter(x -> x.status() != Models.VehicleStatus.MAINTENANCE
                && x.status() != Models.VehicleStatus.OUT_OF_SERVICE).toList();
        int dow = today.getDayOfWeek().getValue() - 1;
        Object[][] b = {
                // véhicule, jour (depuis lundi), heure début, durée (h), statut, demandeur, objet, destination
                {0, 0, 8, 9, "RETOURNEE", 3, "Inspection pylône Nkolbisson", "Nkolbisson"},
                {3, 1, 7, 34, "RETOURNEE", 4, "Formation agents Bafoussam", "Bafoussam"},
                {5, 2, 9, 5, "RETOURNEE", 1, "Réunion DG — Mvolyé", "Mvolyé"},
                {6, today.getDayOfWeek().getValue() - 1, 7, 11, "REMISE", 0, "Dépannage fibre Bonabéri", "Bonabéri"},
                {9, today.getDayOfWeek().getValue() - 1, 13, 4, "APPROUVEE", 5, "Visite clients entreprises", "Bastos"},
                {8, today.getDayOfWeek().getValue(), 8, 10, "APPROUVEE", 4, "Audit site Dschang", "Dschang"},
                {0, today.getDayOfWeek().getValue(), 9, 8, "DEMANDEE", 0, "Raccordement Mbalmayo", "Mbalmayo"},
                {10, today.getDayOfWeek().getValue() + 1, 7, 30, "DEMANDEE", 1, "Mission Kribi — câble sous-marin", "Kribi"},
                {11, today.getDayOfWeek().getValue() + 2, 8, 6, "APPROUVEE", 3, "Livraison matériel Ebolowa", "Ebolowa"},
                {3, today.getDayOfWeek().getValue() + 1, 14, 4, "REFUSEE", 2, "Course personnelle", "Centre-ville"},
                {5, today.getDayOfWeek().getValue() + 3, 7, 10, "DEMANDEE", 5, "Salon Promote — stand CAMTEL", "Palais des Congrès"},
                {1, 0, 13, 5, "RETOURNEE", 3, "Livraison routeurs agence Mvan", "Mvan"},
                {2, 1, 8, 9, "RETOURNEE", 1, "Contrôle antennes Mont Fébé", "Mont Fébé"},
                {4, 2, 7, 26, "RETOURNEE", 4, "Mission Ebolowa — pylône", "Ebolowa"},
                {7, dow, 8, 9, "REMISE", 2, "Recette fibre Bonamoussadi", "Bonamoussadi"},
                {9, dow + 1, 9, 30, "APPROUVEE", 5, "Formation commerciale Garoua", "Garoua"},
                {2, dow + 2, 14, 4, "APPROUVEE", 0, "Réunion direction régionale", "Centre administratif"},
                {6, dow + 1, 8, 8, "DEMANDEE", 3, "Inventaire site Obili", "Obili"},
                {4, dow + 4, 9, 6, "APPROUVEE", 1, "Visite partenaires", "Bonanjo"},
        };
        int n = 1;
        for (Object[] r : b) {
            Vehicle veh = usable.get(((Integer) r[0]) % usable.size());
            LocalDateTime st = monday.plusDays((Integer) r[1]).atTime((Integer) r[2], 0);
            Instant start = st.atZone(DOUALA).toInstant();
            Instant end = start.plus((Integer) r[3], ChronoUnit.HOURS);
            String status = (String) r[4];
            String who = people[(Integer) r[5]];
            String driver = matchingDriver(who);
            if (driver == null) driver = drivers.isEmpty() ? null : drivers.get(n % drivers.size()).fullName();
            boolean out = "REMISE".equals(status) || "RETOURNEE".equals(status);
            BigDecimal kmOut = veh.odometerKm() == null ? null : veh.odometerKm().subtract(BigDecimal.valueOf(out && "RETOURNEE".equals(status) ? 180 : 0));
            BigDecimal kmIn = "RETOURNEE".equals(status) && kmOut != null ? kmOut.add(BigDecimal.valueOf(60 + (n * 37) % 240)) : null;
            Parc.Booking bk = new Parc.Booking(UUID.nameUUIDFromBytes(("res-" + n).getBytes()), ref("RES", n), veh.id(), veh.registration(), veh.label(),
                    start, end, status, (String) r[6], (String) r[7], 1 + n % 3, who, false, null, driver,
                    "DEMANDEE".equals(status) ? null : "Aline Mvondo (démo)",
                    "REFUSEE".equals(status) ? "Usage personnel non autorisé (note de service 2026-14)" : null,
                    out ? start.plus(5, ChronoUnit.MINUTES) : null, out ? kmOut : null, out ? 80 - n * 3 : null,
                    "RETOURNEE".equals(status) ? end.minus(20, ChronoUnit.MINUTES) : null, kmIn, "RETOURNEE".equals(status) ? 45 : null,
                    "RETOURNEE".equals(status) ? "RAS" : null, false, kmIn == null ? null : kmIn.subtract(kmOut), false, false);
            requesters.put(bk.id(), who);
            bookings.add(bk);
            n++;
        }

        Instant now = clock.instant();
        Object[][] inc = {
                {1, "ACCIDENT", "MOYEN", 2, "Carrefour Ndokoti", "Accrochage avec un taxi en sortie de rond-point ; pare-choc avant et optique gauche endommagés.",
                        true, "Taxi LT 4821 KJ — M. Ndzana, assuré chez Chanas", "PV-DLA-2026-4471", true, "DECLARE", null, null, null, null, "NON_DETERMINEE"},
                {4, "ACCIDENT", "GRAVE", 19, "Axe Yaoundé–Douala, PK 112", "Sortie de route sous forte pluie, véhicule immobilisé ; aucun blessé.",
                        false, null, "PV-EDEA-2026-118", false, "EN_EXPERTISE", "ASS-2026-0091", 2850000, null, null, "CAMTEL"},
                {2, "BRIS_DE_GLACE", "MINEUR", 9, "Parking CTT Yaoundé", "Pare-brise fissuré par une projection de gravillon.",
                        false, null, null, true, "EN_REPARATION", "ASS-2026-0102", 180000, null, null, "TIERS"},
                {7, "DOMMAGE", "MINEUR", 41, "Site Kribi", "Rétroviseur droit arraché lors d'une manœuvre sur site.",
                        false, null, null, true, "CLOS", null, 65000, 62000, 0, "CAMTEL"},
                {10, "VANDALISME", "MOYEN", 63, "Akwa, Douala", "Vitre arrière brisée pendant le stationnement de nuit ; rien n'a été volé.",
                        false, null, "PV-DLA-2026-3902", true, "CLOS", "ASS-2026-0077", 140000, 152000, 120000, "TIERS"},
        };
        n = 1;
        for (Object[] r : inc) {
            Vehicle veh = v.get(Math.min(v.size() - 1, (Integer) r[0]));
            Instant at = now.minus((Integer) r[3], ChronoUnit.DAYS).minus(3, ChronoUnit.HOURS);
            incidents.add(incident(UUID.nameUUIDFromBytes(("sin-" + n).getBytes()), ref("SIN", n), veh, (String) r[1], (String) r[2], at,
                    (String) r[4], (String) r[5], false, (Boolean) r[6], (String) r[7], (String) r[8], (Boolean) r[9], (String) r[10],
                    (String) r[11], r[12] == null ? null : BigDecimal.valueOf((Integer) r[12]),
                    r[13] == null ? null : BigDecimal.valueOf((Integer) r[13]), r[14] == null ? null : BigDecimal.valueOf((Integer) r[14]),
                    (String) r[15], veh.driverName() == null ? "Jean Nguema" : expand(veh.driverName()), "MISSION", "Aline Mvondo (démo)", null));
            n++;
        }

        Object[][] fi = {
                {1, 3, "Excès de vitesse (92 km/h pour 60)", "Bonabéri", "AV-2026-88123", 25000, 27, "A_PAYER", "RESERVATION"},
                {0, 6, "Stationnement gênant", "Avenue Kennedy", "AV-2026-87710", 10000, 24, "A_PAYER", "AFFECTATION"},
                {7, 12, "Défaut de ceinture (passager)", "Kribi", "AV-2026-86005", 15000, -2, "A_PAYER", "MISSION"},
                {3, 21, "Excès de vitesse (118 km/h pour 90)", "Axe Bafoussam", "AV-2026-84417", 50000, 9, "CONTESTEE", "MISSION"},
                {5, 34, "Franchissement de ligne continue", "Mvan", "AV-2026-80211", 25000, -4, "PAYEE", "AFFECTATION"},
                {10, 50, "Feu rouge", "Douala, Rond-point Deïdo", "AV-2026-77310", 25000, -20, "PAYEE", "RESERVATION"},
        };
        for (Object[] r : fi) {
            Vehicle veh = v.get(Math.min(v.size() - 1, (Integer) r[0]));
            Instant at = now.minus((Integer) r[1], ChronoUnit.DAYS).minus(5, ChronoUnit.HOURS);
            LocalDate due = today.plusDays((Integer) r[6]);
            String status = (String) r[7];
            String driver = veh.driverName() == null ? "Alain Mbarga" : expand(veh.driverName());
            fines.add(new Parc.Fine(UUID.randomUUID(), veh.id(), veh.registration(), at, (String) r[3], (String) r[2], (String) r[4],
                    BigDecimal.valueOf((Integer) r[5]), due, status, "PAYEE".equals(status) ? due.minusDays(3) : null,
                    (Integer) r[5] >= 50000, null, driver, (String) r[8], "CONTESTEE".equals(status) ? "Radar non homologué selon le conducteur" : null,
                    null, "Aline Mvondo (démo)", "A_PAYER".equals(status) && due.isBefore(today)));
        }

        Object[][] pa = {
                {"FH-90915", "Filtre à huile Toyota Hilux / Prado", "FILTRE", "pièce", 4, 3, 7500, "Étagère A1", 9},
                {"FA-17801", "Filtre à air Toyota 2.8 D-4D", "FILTRE", "pièce", 3, 7, 14500, "Étagère A1", 4},
                {"FC-23390", "Filtre à carburant Hilux", "FILTRE", "pièce", 3, 2, 18900, "Étagère A2", 3},
                {"HM-5W30", "Huile moteur 5W-30 (bidon 5 L)", "HUILE", "litre", 40, 85, 4200, "Fûts — zone B", 120},
                {"LF-DOT4", "Liquide de frein DOT 4 (1 L)", "HUILE", "litre", 6, 14, 5200, "Armoire B2", 6},
                {"PF-04465", "Plaquettes de frein avant Hilux", "FREINAGE", "jeu", 4, 5, 38500, "Étagère C1", 7},
                {"DF-43512", "Disque de frein avant Land Cruiser", "FREINAGE", "pièce", 2, 1, 96000, "Étagère C2", 2},
                {"PN-26565", "Pneu 265/65 R17 tout-terrain", "PNEUMATIQUE", "pièce", 8, 12, 118000, "Rack pneus", 10},
                {"PN-19565", "Pneu 195/65 R15 route", "PNEUMATIQUE", "pièce", 4, 3, 54000, "Rack pneus", 6},
                {"BT-95D31", "Batterie 12 V 80 Ah", "BATTERIE", "pièce", 2, 3, 92000, "Local batteries", 2},
                {"AM-H4", "Ampoule H4 12 V", "ECLAIRAGE", "pièce", 10, 26, 2500, "Tiroir D4", 11},
                {"BS-48510", "Bras de suspension avant", "SUSPENSION", "pièce", 1, 0, 145000, "Étagère E1", 1},
        };
        for (Object[] r : pa) {
            UUID id = UUID.nameUUIDFromBytes(("part-" + r[0]).getBytes());
            BigDecimal q = BigDecimal.valueOf((Integer) r[5]);
            BigDecimal cost = BigDecimal.valueOf((Integer) r[6]);
            Parc.Part p = new Parc.Part(id, (String) r[0], (String) r[1], (String) r[2], (String) r[3], q, BigDecimal.valueOf((Integer) r[4]),
                    q.compareTo(BigDecimal.valueOf((Integer) r[4])) <= 0, (String) r[7], "Garage Central Auto (fictif)", cost, cost.multiply(q),
                    BigDecimal.valueOf((Integer) r[8]), now.minus(((Integer) r[8]) % 9 + 1, ChronoUnit.DAYS), null);
            parts.add(p);
            List<Parc.Movement> m = new CopyOnWriteArrayList<>();
            m.add(new Parc.Movement(movementSeq++, "SORTIE", BigDecimal.valueOf(-Math.max(1, (Integer) r[8] / 3)), null, v.get(0).registration(),
                    null, null, "Entretien préventif", "Atelier central (démo)", now.minus(2, ChronoUnit.DAYS)));
            m.add(new Parc.Movement(movementSeq++, "ENTREE", BigDecimal.valueOf((Integer) r[5] + (Integer) r[8]), cost, null, null, null,
                    "Bon de commande BC-2026-1" + (movementSeq * 7 % 100), "Atelier central (démo)", now.minus(26, ChronoUnit.DAYS)));
            movements.put(id, m);
        }

        String[][] tasks = {{"Vidange moteur et filtre à huile", "VIDANGE", "10000", "6"}, {"Plaquettes de frein (contrôle)", "FREINAGE", "20000", "12"},
                {"Courroie de distribution", "MOTEUR", "100000", "60"}, {"Permutation des pneus", "PNEUMATIQUE", "10000", ""},
                {"Batterie (contrôle)", "BATTERIE", "", "12"}, {"Filtre à air", "MOTEUR", "20000", "12"}};
        for (int i = 0; i < v.size(); i++) {
            Vehicle veh = v.get(i);
            BigDecimal cur = veh.odometerKm() == null ? BigDecimal.valueOf(50000) : veh.odometerKm();
            for (int t = 0; t < tasks.length; t++) {
                if ((i + t) % 3 == 2) continue;
                String[] tk = tasks[t];
                Integer km = tk[2].isEmpty() ? null : Integer.valueOf(tk[2]);
                Integer mo = tk[3].isEmpty() ? null : Integer.valueOf(tk[3]);
                Random r = rnd(veh, 10 + t);
                double used = 0.3 + r.nextDouble() * 1.15;   // une partie des tâches dépasse son intervalle
                BigDecimal lastKm = km == null ? null : cur.subtract(BigDecimal.valueOf(Math.round(km * used))).max(BigDecimal.ZERO);
                LocalDate lastOn = mo == null ? today.minusDays(Math.round(120 * used)) : today.minusDays(Math.round(mo * 30.4 * used));
                plans.add(plan(UUID.nameUUIDFromBytes(("plan-" + i + "-" + t).getBytes()), veh, tk[0], tk[1], km, mo, lastOn, lastKm));
            }
        }
    }

    // ================================================================ utilitaires

    private Parc.Plan plan(UUID id, Vehicle v, String task, String cat, Integer everyKm, Integer everyMonths, LocalDate lastOn, BigDecimal lastKm) {
        BigDecimal cur = v.odometerKm();
        BigDecimal nextKm = everyKm != null && lastKm != null ? lastKm.add(BigDecimal.valueOf(everyKm)) : null;
        LocalDate nextOn = everyMonths != null && lastOn != null ? lastOn.plusMonths(everyMonths) : null;
        BigDecimal rem = nextKm != null && cur != null ? nextKm.subtract(cur) : null;
        Long days = nextOn == null ? null : ChronoUnit.DAYS.between(today(), nextOn);
        String state;
        if (lastOn == null && lastKm == null) state = "JAMAIS_FAIT";
        else if ((rem != null && rem.signum() < 0) || (days != null && days < 0)) state = "EN_RETARD";
        else if ((rem != null && rem.compareTo(BigDecimal.valueOf(1000)) <= 0) || (days != null && days <= 30)) state = "A_PREVOIR";
        else state = "A_JOUR";
        double pct = 0;
        if (everyKm != null && lastKm != null && cur != null) pct = Math.max(pct, cur.subtract(lastKm).doubleValue() / everyKm * 100);
        if (everyMonths != null && lastOn != null) {
            long total = ChronoUnit.DAYS.between(lastOn, lastOn.plusMonths(everyMonths));
            pct = Math.max(pct, ChronoUnit.DAYS.between(lastOn, today()) * 100.0 / Math.max(1, total));
        }
        if ("JAMAIS_FAIT".equals(state)) pct = 100;
        return new Parc.Plan(id, v.id(), v.registration(), v.label(), v.direction(), task, cat, everyKm, everyMonths, lastOn, lastKm, cur,
                nextKm, nextOn, rem, days, state, (int) Math.max(0, Math.min(100, Math.round(pct))));
    }

    private Parc.Incident incident(UUID id, String ref, Vehicle v, String kind, String severity, Instant at, String place, String desc,
                                   boolean injuries, boolean thirdParty, String tpi, String police, boolean drivable, String status,
                                   String claim, BigDecimal est, BigDecimal fin, BigDecimal paid, String resp, String driver,
                                   String driverSource, String declaredBy, String closingNote) {
        List<String> next = switch (status) {
            case "DECLARE" -> List.of("CLASSE_SANS_SUITE", "CLOS", "EN_EXPERTISE", "EN_REPARATION");
            case "EN_EXPERTISE" -> List.of("CLASSE_SANS_SUITE", "CLOS", "EN_REPARATION");
            case "EN_REPARATION" -> List.of("CLOS");
            default -> List.of();
        };
        return new Parc.Incident(id, ref, v.id(), v.registration(), v.label(), kind, severity, at, place, desc, injuries, thirdParty, tpi, police,
                drivable, status, claim, est, fin, paid, fin == null ? null : fin.subtract(paid == null ? BigDecimal.ZERO : paid), resp, null,
                driver, driverSource, null, List.of(), declaredBy, at.plus(2, ChronoUnit.HOURS), closingNote, next);
    }

    private Parc.Part part(Parc.Part p, BigDecimal q, BigDecimal cost, BigDecimal consumed, Instant last) {
        return new Parc.Part(p.id(), p.reference(), p.label(), p.category(), p.unit(), q, p.minQuantity(),
                p.minQuantity().signum() > 0 && q.compareTo(p.minQuantity()) <= 0, p.location(), p.supplier(), cost,
                cost == null ? null : cost.multiply(q), consumed, last, p.orgUnitId());
    }

    private Parc.Booking view(Parc.Booking b, Session s, boolean approver) {
        boolean mine = s.displayName().equals(requesters.get(b.id()));
        boolean hide = !mine && !approver;
        return new Parc.Booking(b.id(), b.reference(), b.vehicleId(), b.registration(), b.vehicleLabel(), b.start(), b.end(), b.status(),
                hide ? null : b.purpose(), hide ? null : b.destination(), hide ? null : b.passengers(), hide ? "Réservé" : b.requestedBy(), mine,
                hide ? null : b.driverId(), hide ? null : b.driverName(), hide ? null : b.decidedBy(), hide ? null : b.decisionNote(),
                b.handedOverAt(), b.odometerOutKm(), b.fuelOutPct(), b.returnedAt(), b.odometerInKm(), b.fuelInPct(), hide ? null : b.returnNote(),
                b.damageReported(), b.distanceKm(), approver && !mine && "DEMANDEE".equals(b.status()), hide);
    }

    private Parc.Booking with(Parc.Booking b, String status, String decidedBy, String note) {
        return new Parc.Booking(b.id(), b.reference(), b.vehicleId(), b.registration(), b.vehicleLabel(), b.start(), b.end(), status,
                b.purpose(), b.destination(), b.passengers(), b.requestedBy(), b.mine(), b.driverId(), b.driverName(), decidedBy, note,
                b.handedOverAt(), b.odometerOutKm(), b.fuelOutPct(), b.returnedAt(), b.odometerInKm(), b.fuelInPct(), b.returnNote(),
                b.damageReported(), b.distanceKm(), false, false);
    }

    private Parc.Booking replace(Parc.Booking old, Parc.Booking n, Session s) {
        bookings.set(bookings.indexOf(old), n);
        return view(n, s, s.can(Permission.BOOKING_APPROVE));
    }

    private void conflictCheck(UUID vehicleId, Instant start, Instant end, UUID self) {
        bookings.stream().filter(b -> b.vehicleId().equals(vehicleId) && engaged(b) && !b.id().equals(self)
                        && b.start().isBefore(end) && b.end().isAfter(start)).findFirst()
                .ifPresent(b -> { throw conflict("Ce véhicule est déjà réservé sur ce créneau (" + b.reference() + ")."); });
    }

    private static boolean engaged(Parc.Booking b) {
        return "APPROUVEE".equals(b.status()) || "REMISE".equals(b.status());
    }

    private Parc.Booking booking(UUID id) {
        return bookings.stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow(() -> notFound("Réservation introuvable."));
    }

    private List<Vehicle> active() {
        return vehicles.stream().filter(v -> v.status() != Models.VehicleStatus.ARCHIVED)
                .sorted(Comparator.comparing(Vehicle::registration)).toList();
    }

    private Vehicle vehicle(UUID id) {
        return vehicles.stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow(() -> notFound("Véhicule introuvable ou archivé."));
    }

    /** Fiche conducteur dont le nom correspond au compte (« Félix Kamga (démo) » → Félix Kamga). */
    private String matchingDriver(String displayName) {
        String n = displayName.replaceAll("\\s*\\(.*\\)", "").strip();
        return drivers.stream().map(Models.Driver::fullName).filter(f -> f.equalsIgnoreCase(n)).findFirst().orElse(null);
    }

    /** « J. Nguema » → nom complet de la fiche conducteur correspondante, s'il y en a une. */
    private String expand(String shortName) {
        String last = shortName.substring(shortName.lastIndexOf(' ') + 1);
        return drivers.stream().map(Models.Driver::fullName).filter(f -> f.endsWith(" " + last)).findFirst().orElse(shortName);
    }

    private static Integer seats(String category) {
        if (category == null) return null;
        return switch (category) {
            case "Minibus" -> 15;
            case "Moto" -> 2;
            case "Camion", "Fourgon" -> 3;
            default -> 5;
        };
    }

    private Random rnd(Vehicle v, int salt) {
        return new Random(v.registration().hashCode() * 31L + salt);
    }

    private static BigDecimal total(Object[] o) {
        BigDecimal t = BigDecimal.ZERO;
        for (int i = 1; i <= 5; i++) t = t.add((BigDecimal) o[i]);
        return t;
    }

    private String ref(String prefix, int n) {
        return prefix + "-" + today().toString().replace("-", "") + "-" + String.format("%04d", n);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DOUALA));
    }

    private Session requireSession() {
        Session s = session.get();
        if (s == null) throw new GatewayException(GatewayException.Kind.UNAUTHORIZED, "Session expirée. Reconnectez-vous.");
        return s;
    }

    private Session need(Permission... ps) {
        Session s = requireSession();
        for (Permission p : ps) if (s.can(p)) return s;
        throw forbidden();
    }

    private static GatewayException forbidden() {
        return new GatewayException(GatewayException.Kind.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.");
    }

    private static GatewayException bad(String m) {
        return new GatewayException(GatewayException.Kind.VALIDATION, m);
    }

    private static GatewayException conflict(String m) {
        return new GatewayException(GatewayException.Kind.CONFLICT, m);
    }

    private static GatewayException notFound(String m) {
        return new GatewayException(GatewayException.Kind.NOT_FOUND, m);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
