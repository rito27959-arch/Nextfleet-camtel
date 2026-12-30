package cm.camtel.nextfleet.desktop.data;

import cm.camtel.nextfleet.desktop.data.Models.Alert;
import cm.camtel.nextfleet.desktop.data.Models.AlertKind;
import cm.camtel.nextfleet.desktop.data.Models.DashboardData;
import cm.camtel.nextfleet.desktop.data.Models.MonthlyConsumption;
import cm.camtel.nextfleet.desktop.data.Models.Page;
import cm.camtel.nextfleet.desktop.data.Models.Session;
import cm.camtel.nextfleet.desktop.data.Models.Vehicle;
import cm.camtel.nextfleet.desktop.data.Models.VehicleDraft;
import cm.camtel.nextfleet.desktop.data.Models.VehicleStatus;
import cm.camtel.nextfleet.domain.fleet.RegistrationNumber;
import cm.camtel.nextfleet.domain.fuel.ConsumptionResult;
import cm.camtel.nextfleet.domain.fuel.FuelFillRecord;
import cm.camtel.nextfleet.domain.fuel.FullToFullConsumptionCalculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Passerelle de DÉMONSTRATION : données entièrement fictives, générées de façon déterministe.
 * Elle n'est jamais utilisable en production (NF-04) : l'interface affiche en permanence le badge « DÉMO ».
 * La consommation du tableau de bord est réellement calculée par la méthode plein-à-plein du noyau métier
 * sur des pleins fictifs ; les autres indicateurs sont dérivés des mêmes données.
 */
public final class DemoFleetGateway implements FleetGateway {

    public static final ZoneId DOUALA = ZoneId.of("Africa/Douala");
    private static final String DEMO_PASSWORD = "demo";

    private final Clock clock;
    private final Duration latency;
    private final List<Vehicle> vehicles = new CopyOnWriteArrayList<>();
    private final List<Models.Driver> drivers = new CopyOnWriteArrayList<>();
    private final Map<UUID, List<FuelFillRecord>> fills = new LinkedHashMap<>();
    private final Map<UUID, BigDecimal> monthCostByVehicle = new LinkedHashMap<>();
    private final Map<UUID, BigDecimal> previousMonthCostByVehicle = new LinkedHashMap<>();
    private final FullToFullConsumptionCalculator calculator = new FullToFullConsumptionCalculator();
    private volatile Session session;
    private volatile boolean networkDown;

    public DemoFleetGateway(Clock clock, Duration latency) {
        this.clock = clock;
        this.latency = latency;
        seed();
    }

    /** Simule une coupure réseau pour démontrer l'état d'erreur (recette REC-UX-01). */
    public void setNetworkDown(boolean down) {
        this.networkDown = down;
    }

    @Override
    public boolean isDemo() {
        return true;
    }

    @Override
    public Session login(String login, char[] password) {
        pause();
        String l = login == null ? "" : login.strip().toLowerCase(Locale.ROOT);
        boolean ok = DEMO_PASSWORD.equals(new String(password));
        java.util.Arrays.fill(password, '\0');
        String[] account = DemoOperations.ACCOUNTS.get(l);
        if (!ok || account == null) {
            throw new GatewayException(GatewayException.Kind.UNAUTHORIZED, "Identifiants invalides ou compte indisponible.");
        }
        List<String> roles = List.of(account[1]);
        String name = account[0];
        session = new Session("demo-" + UUID.randomUUID(), name, l, roles, true);
        ops().record(session, "LOGIN", "Session", "Connexion au poste bureau (démo)");
        return session;
    }

    @Override
    public void logout() {
        if (session != null) ops().record(session, "LOGOUT", "Session", "Session révoquée");
        session = null;
    }

    @Override
    public DashboardData dashboard() {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.COST_READ);
        YearMonth current = YearMonth.now(clock.withZone(DOUALA));
        List<Vehicle> vehicles = this.vehicles.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).toList();
        int active = (int) vehicles.stream().filter(v -> v.status() == VehicleStatus.IN_SERVICE
                || v.status() == VehicleStatus.ON_MISSION || v.status() == VehicleStatus.AVAILABLE).count();
        LocalDate today = LocalDate.now(clock.withZone(DOUALA));
        int upcoming = (int) vehicles.stream().filter(v -> v.nextMaintenance() != null
                && !v.nextMaintenance().isAfter(today.plusDays(30))).count();

        List<MonthlyConsumption> series = monthlySeries(current);
        BigDecimal last = series.isEmpty() ? null : series.get(series.size() - 1).litersPer100Km();
        BigDecimal prev = series.size() < 2 ? null : series.get(series.size() - 2).litersPer100Km();
        // coûts du mois : même source que l'écran Coûts (aucune contradiction entre l'accueil et Analyses › Coûts)
        BigDecimal cost = monthTotal(current);
        BigDecimal prevCost = monthTotal(current.minusMonths(1));

        List<Vehicle> recent = vehicles.stream().sorted(Comparator.comparing(Vehicle::registration)).limit(5).toList();
        return new DashboardData(active, vehicles.size(), upcoming, 2, last, trend(last, prev),
                "Moyenne flotte, méthode plein-à-plein (périodes fiables uniquement)", cost, trend(cost, prevCost),
                current, series, alerts(today), recent, clock.instant());
    }

    private BigDecimal monthTotal(YearMonth ym) {
        return prod().costs(ym.getYear()).months().stream().filter(m -> m.month() == ym.getMonthValue())
                .map(Prod.CostMonth::totalXaf).findFirst().orElse(BigDecimal.ZERO);
    }

    /** Direction et site fictifs (codes au format CAMTEL) selon la ville de rattachement du véhicule de démonstration. */
    private static String[] demoPlacement(String city) {
        return switch (city) {
            case "Yaoundé" -> new String[]{"DRCT", "CTT Yaoundé"};
            case "Douala" -> new String[]{"DRLT", "CTT Douala"};
            case "Bafoussam" -> new String[]{"RRNOT", "CTT Bafoussam"};
            case "Kribi", "Ebolowa" -> new String[]{"RRENT", "CTT " + city};
            default -> new String[]{"DG", "Garage siège"};
        };
    }

    @Override
    public Page<Vehicle> vehicles(String query, VehicleStatus status, int page, int size) {
        return vehicles(query, status, null, page, size);
    }

    @Override
    public List<String> directions() {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        return vehicles.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).map(Vehicle::direction)
                .filter(d -> d != null && !d.isBlank()).distinct().sorted().toList();
    }

    @Override
    public Vehicle editVehicle(Vehicle v, Prod.VehicleEdit e) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE);
        Vehicle cur = vehicles.stream().filter(x -> x.id().equals(v.id())).findFirst()
                .orElseThrow(() -> new GatewayException(GatewayException.Kind.NOT_FOUND, "Véhicule introuvable."));
        if (cur.version() != v.version()) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Le véhicule a été modifié par un autre utilisateur. Rechargez-le avant de recommencer.");
        }
        if (e.reason() == null || e.reason().strip().length() < 5) throw new GatewayException(GatewayException.Kind.VALIDATION, "Indiquez le motif (5 caractères au moins).");
        String dir = e.direction() == null || e.direction().isBlank() ? cur.direction() : e.direction().strip();
        String site = e.siteLabel() == null || e.siteLabel().isBlank() ? cur.siteLabel() : e.siteLabel().strip();
        Vehicle after = new Vehicle(cur.id(), cur.registration(), cur.make(), cur.model(), cur.modelYear(), cur.energy(),
                e.status() == null ? cur.status() : e.status(), cur.driverName(), cur.fuelLevelPercent(), site, cur.odometerKm(),
                cur.tankCapacityLiters(), cur.nextMaintenance(), cur.category(), cur.version() + 1, dir, site);
        vehicles.replaceAll(x -> x.id().equals(cur.id()) ? after : x);
        ops().record(s, "VEHICLE_UPDATED", cur.registration(), (dir == null ? "" : dir) + (site == null ? "" : " · " + site) + " — " + e.reason().strip());
        return after;
    }

    @Override
    public Page<Vehicle> vehicles(String query, VehicleStatus status, String direction, int page, int size) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        String qn = q.replaceAll("[^a-z0-9]", "").toUpperCase(Locale.ROOT);
        List<Vehicle> filtered = vehicles.stream()
                .filter(v -> status == VehicleStatus.ARCHIVED ? v.status() == VehicleStatus.ARCHIVED
                        : v.status() != VehicleStatus.ARCHIVED && (status == null || v.status() == status))
                .filter(v -> direction == null || direction.isBlank() || direction.equals(v.direction()))
                .filter(v -> q.isEmpty()
                        || (!qn.isEmpty() && RegistrationNumber.of(v.registration()).normalized().contains(qn))
                        || v.label().toLowerCase(Locale.ROOT).contains(q)
                        || (v.driverName() != null && v.driverName().toLowerCase(Locale.ROOT).contains(q))
                        || (v.placement() != null && v.placement().toLowerCase(Locale.ROOT).contains(q)))
                .sorted(Comparator.comparing(Vehicle::registration))
                .toList();
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        return new Page<>(filtered.subList(from, to), page, size, filtered.size());
    }

    @Override
    public Vehicle vehicle(UUID id) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        return vehicles.stream().filter(v -> v.id().equals(id)).findFirst()
                .orElseThrow(() -> new GatewayException(GatewayException.Kind.NOT_FOUND, "Véhicule introuvable."));
    }

    @Override
    public Vehicle createVehicle(VehicleDraft d) {
        pause();
        Session s = requireSession();
        if (!s.can(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE)) {
            throw new GatewayException(GatewayException.Kind.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.");
        }
        RegistrationNumber reg = RegistrationNumber.of(d.registration());
        boolean exists = vehicles.stream().anyMatch(v -> RegistrationNumber.of(v.registration()).sameVehicleAs(reg));
        if (exists) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Cette immatriculation existe déjà (y compris archivée).");
        }
        Vehicle v = new Vehicle(UUID.randomUUID(), reg.raw().toUpperCase(Locale.ROOT), d.make(), d.model(), d.modelYear(),
                d.energy(), VehicleStatus.AVAILABLE, null, null, d.siteLabel(), null, d.tankCapacityLiters(), null, d.category(), 0,
                d.direction(), d.siteLabel());
        vehicles.add(v);
        ops().record(s, "VEHICLE_CREATED", v.registration(), v.label());
        return v;
    }

    // ------------------------------------------------------------------ données fictives

    private void seed() {
        Object[][] rows = {
                {"CE 4401 LT", "Toyota", "Hilux", 2022, VehicleStatus.IN_SERVICE, "J. Nguema", 18, "Yaoundé", 42850, 80, 12, "Pick-up"},
                {"LT 5520 CE", "Renault", "Duster", 2021, VehicleStatus.ON_MISSION, "A. Mbarga", 72, "Douala", 61200, 50, 64, "SUV"},
                {"BK 7280 LT", "Toyota", "Prado", 2020, VehicleStatus.MAINTENANCE, "S. Fone", 65, "Yaoundé", 98400, 87, 2, "SUV"},
                {"CE 1188 LT", "Peugeot", "301", 2019, VehicleStatus.IN_SERVICE, "M. Fotsing", 41, "Bafoussam", 112300, 50, 21, "Berline"},
                {"LT 7710 CE", "Mitsubishi", "L200", 2018, VehicleStatus.OUT_OF_SERVICE, "P. Tchoua", 0, "Atelier CAMTEL", 154900, 75, null, "Pick-up"},
                {"CE 3205 KJ", "Toyota", "Land Cruiser", 2023, VehicleStatus.IN_SERVICE, "R. Etoa", 55, "Yaoundé", 22100, 130, 95, "4x4"},
                {"LT 9120 AC", "Nissan", "Navara", 2021, VehicleStatus.AVAILABLE, null, 90, "Douala", 51700, 80, 40, "Pick-up"},
                {"CE 4210 MK", "Toyota", "Hiace", 2020, VehicleStatus.ON_MISSION, "L. Abena", 33, "Kribi", 133500, 70, 18, "Minibus"},
                {"OU 1180 PL", "Hyundai", "Tucson", 2022, VehicleStatus.IN_SERVICE, "C. Ngono", 60, "Bafoussam", 38800, 62, 77, "SUV"},
                {"CE 9021 BC", "Suzuki", "Jimny", 2024, VehicleStatus.AVAILABLE, null, null, "Yaoundé", 8400, 40, 150, "4x4"},
                {"LT 6603 QP", "Toyota", "Corolla", 2019, VehicleStatus.IN_SERVICE, "E. Ondoa", 47, "Douala", 99000, 50, 9, "Berline"},
                {"CE 7302 RT", "Isuzu", "D-Max", 2021, VehicleStatus.ON_MISSION, "F. Kamga", 28, "Ebolowa", 70500, 76, 33, "Pick-up"},
        };
        LocalDate today = LocalDate.now(clock.withZone(DOUALA));
        int i = 0;
        for (Object[] r : rows) {
            UUID id = UUID.nameUUIDFromBytes(("demo-" + r[0]).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Integer daysToMaint = (Integer) r[10];
            String[] place = demoPlacement((String) r[7]);
            vehicles.add(new Vehicle(id, (String) r[0], (String) r[1], (String) r[2], (Integer) r[3], "DIESEL",
                    (VehicleStatus) r[4], (String) r[5], (Integer) r[6], (String) r[7],
                    BigDecimal.valueOf((Integer) r[8]), BigDecimal.valueOf((Integer) r[9]),
                    daysToMaint == null ? null : today.plusDays(daysToMaint), (String) r[11], 1, place[0], place[1]));
            seedFills(id, i++, BigDecimal.valueOf((Integer) r[8]));
        }
        String[][] people = {
                {"Jean Nguema", "MAT-0412", "CE 4401 LT", "Yaoundé", "40", "620"},
                {"Alain Mbarga", "MAT-0388", "LT 5520 CE", "Douala", "210", "15"},
                {"Serge Fone", "MAT-0275", "BK 7280 LT", "Yaoundé", "-6", "300"},
                {"Martin Fotsing", "MAT-0517", "CE 1188 LT", "Bafoussam", "18", "-30"},
                {"Paul Tchoua", "MAT-0109", "LT 7710 CE", "Douala", "400", "800"},
                {"René Etoa", "MAT-0623", "CE 3205 KJ", "Yaoundé", "95", "130"},
                {"Lucie Abena", "MAT-0731", "CE 4210 MK", "Kribi", "27", "540"},
                {"Claire Ngono", "MAT-0802", "OU 1180 PL", "Bafoussam", "365", "720"},
                {"Éric Ondoa", "MAT-0455", "LT 6603 QP", "Douala", "150", "60"},
                {"Félix Kamga", "MAT-0690", "CE 7302 RT", "Ebolowa", "12", "410"},
                {"Brice Atangana", "MAT-0911", null, "Yaoundé", "700", null},
        };
        for (String[] p : people) {
            drivers.add(new Models.Driver(UUID.nameUUIDFromBytes(("drv-" + p[1]).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    p[0], p[1], "6 99 00 " + p[1].substring(4, 6) + " " + p[1].substring(6), "CM-" + p[1].substring(4) + "-B",
                    List.of("B", p[1].endsWith("2") || p[1].endsWith("8") ? "C" : "B1"),
                    today.plusDays(Long.parseLong(p[4])), p[5] == null ? null : today.plusDays(Long.parseLong(p[5])), p[2], p[3]));
        }
    }

    /** Pleins fictifs sur 7 mois : un plein complet toutes les ~2 semaines, parfois un partiel intermédiaire. */
    private void seedFills(UUID id, int index, BigDecimal odometerNow) {
        Instant now = clock.instant();
        List<FuelFillRecord> list = new ArrayList<>();
        int periods = (int) Math.min(15, odometerNow.longValue() / 700);   // un véhicule récent a moins d'historique
        BigDecimal km = odometerNow.subtract(BigDecimal.valueOf(periods * 600L));
        // Consommation cible légèrement décroissante dans le temps, différente par véhicule.
        double base = 9.4 + (index % 4) * 0.35;
        BigDecimal monthCost = BigDecimal.ZERO, prevMonthCost = BigDecimal.ZERO;
        YearMonth current = YearMonth.now(clock.withZone(DOUALA));
        for (int p = 0; p <= periods; p++) {
            Instant at = now.minus((long) (periods - p) * 14, ChronoUnit.DAYS).minus(index * 3L, ChronoUnit.HOURS);
            double target = base - p * 0.07;
            int distance = 520 + ((p * 37 + index * 11) % 160);
            BigDecimal liters = p == 0 ? BigDecimal.valueOf(45)
                    : BigDecimal.valueOf(target * distance / 100.0).setScale(2, RoundingMode.HALF_UP);
            if (p > 0) {
                km = km.add(BigDecimal.valueOf(distance));
                if (p % 3 == 0) {   // plein partiel intermédiaire : inclus dans la période suivante
                    BigDecimal part = liters.multiply(BigDecimal.valueOf(0.4)).setScale(2, RoundingMode.HALF_UP);
                    list.add(new FuelFillRecord(id + "-P" + p + "a", at.minus(4, ChronoUnit.DAYS),
                            km.subtract(BigDecimal.valueOf(distance / 2)), part, false));
                    liters = liters.subtract(part);
                }
            }
            // Le véhicule n°5 a un relevé manquant : la période correspondante doit être « insuffisante ».
            BigDecimal odo = (index == 4 && p == periods - 1) ? null : km;
            list.add(new FuelFillRecord(id + "-P" + p, at, odo, liters, true));
            YearMonth ym = YearMonth.from(at.atZone(DOUALA));
            BigDecimal cost = liters.multiply(BigDecimal.valueOf(840));   // prix fictif XAF/L
            if (ym.equals(current)) monthCost = monthCost.add(cost);
            if (ym.equals(current.minusMonths(1))) prevMonthCost = prevMonthCost.add(cost);
        }
        fills.put(id, list);
        // Coûts du mois : carburant fictif + entretien fictif forfaitaire par véhicule
        monthCostByVehicle.put(id, monthCost.add(BigDecimal.valueOf(index % 3 == 0 ? 210_000 : 95_000)));
        previousMonthCostByVehicle.put(id, prevMonthCost.add(BigDecimal.valueOf(index % 3 == 0 ? 260_000 : 110_000)));
    }

    /** Moyenne mensuelle des périodes plein-à-plein CALCULÉES se terminant dans le mois (6 derniers mois). */
    List<MonthlyConsumption> monthlySeries(YearMonth current) {
        Map<YearMonth, List<BigDecimal>> byMonth = new LinkedHashMap<>();
        Map<YearMonth, Integer> insufficient = new LinkedHashMap<>();
        for (int m = 5; m >= 0; m--) {
            byMonth.put(current.minusMonths(m), new ArrayList<>());
            insufficient.put(current.minusMonths(m), 0);
        }
        for (List<FuelFillRecord> list : fills.values()) {
            Map<String, Instant> at = new LinkedHashMap<>();
            list.forEach(f -> at.put(f.id(), f.filledAt()));
            for (ConsumptionResult r : calculator.allPeriods(list)) {
                if (!r.isCalculated()) {
                    continue;
                }
                YearMonth ym = YearMonth.from(at.get(r.endFillId()).atZone(DOUALA));
                if (byMonth.containsKey(ym)) byMonth.get(ym).add(r.litersPer100Km());
            }
            // périodes insuffisantes : comptées pour la note de qualité
            List<ConsumptionResult> all = calculator.allPeriods(list);
            for (ConsumptionResult r : all) {
                if (r.isCalculated()) continue;
                list.stream().filter(f -> f.odometerKm() == null).findFirst().ifPresent(f -> {
                    YearMonth ym = YearMonth.from(f.filledAt().atZone(DOUALA));
                    insufficient.computeIfPresent(ym, (k, v) -> v + 1);
                });
            }
        }
        List<MonthlyConsumption> out = new ArrayList<>();
        byMonth.forEach((ym, values) -> {
            if (values.isEmpty()) {
                out.add(new MonthlyConsumption(ym, null, "Données insuffisantes"));
            } else {
                BigDecimal avg = sum(values).divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
                int ins = insufficient.get(ym);
                out.add(new MonthlyConsumption(ym, avg, ins > 0 ? ins + " période(s) exclue(s) faute de relevé" : "Fiable"));
            }
        });
        return out;
    }

    private List<Alert> alerts(LocalDate today) {
        List<Alert> out = new ArrayList<>();
        vehicles.stream().filter(v -> v.nextMaintenance() != null && !v.nextMaintenance().isAfter(today.plusDays(15)))
                .sorted(Comparator.comparing(Vehicle::nextMaintenance)).limit(1)
                .forEach(v -> out.add(new Alert(AlertKind.MAINTENANCE, "Entretien à prévoir",
                        v.registration() + " · " + v.label(), dueLabel(today, v.nextMaintenance()), "danger")));
        vehicles.stream().filter(v -> v.fuelLevelPercent() != null && v.fuelLevelPercent() > 0 && v.fuelLevelPercent() < 20)
                .limit(1).forEach(v -> out.add(new Alert(AlertKind.FUEL_LOW, "Niveau de carburant bas",
                        v.registration() + " · Réservoir déclaré à " + v.fuelLevelPercent() + " %", "Hier", "warning")));
        // Échéance documentaire la plus proche : issue de la même source que l'écran Échéances (NF-11)
        dueDates(30).stream().filter(d -> d.vehicle() && d.level() != Models.DueLevel.A_JOUR).findFirst()
                .ifPresent(d -> out.add(new Alert(AlertKind.INSURANCE, d.kind().label + (d.level() == Models.DueLevel.EXPIRE
                        ? " expirée" : " à renouveler"), d.subject() + " · " + d.subjectDetail(), dueLabel(today, d.dueOn()),
                        d.level() == Models.DueLevel.EXPIRE ? "danger" : "info")));
        return out;
    }

    // ------------------------------------------------------------------ notifications (NF-24, démo)

    private final java.util.Set<String> readIds = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public List<Models.NotificationItem> notifications() {
        require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        Instant now = clock.instant();
        List<Models.NotificationItem> out = new ArrayList<>();
        int i = 0;
        for (Models.DueItem d : dueDates(30)) {
            if (d.level() == Models.DueLevel.A_JOUR) continue;
            String id = "due-" + d.kind() + "-" + d.subject();
            String title = d.kind().label + (d.level() == Models.DueLevel.EXPIRE ? " expiré" : " à renouveler");
            if (d.kind() == Models.DueKind.ASSURANCE || d.kind() == Models.DueKind.VIGNETTE || d.kind() == Models.DueKind.CNI) {
                title = d.kind().label + (d.level() == Models.DueLevel.EXPIRE ? " expirée" : " à renouveler");
            }
            String body = d.level() == Models.DueLevel.EXPIRE
                    ? d.subject() + " : échéance dépassée depuis " + (-d.daysLeft()) + " jour" + (d.daysLeft() < -1 ? "s." : ".")
                    : d.subject() + " : échéance le " + d.dueOn().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)) + ".";
            out.add(new Models.NotificationItem(id, Models.NotificationKind.ECHEANCE, title, body,
                    now.minus(Duration.ofMinutes(7L + i * 97L)), readIds.contains(id),
                    d.vehicle() ? "VEHICLES" : "DRIVERS", d.subject()));
            i++;
        }
        vehicles.stream().filter(v -> v.status() == VehicleStatus.MAINTENANCE).forEach(v -> out.add(new Models.NotificationItem(
                "maint-" + v.registration(), Models.NotificationKind.ENTRETIEN, "Entretien requis",
                v.registration() + " (" + v.label() + ") est signalé en entretien.", now.minus(Duration.ofHours(3)),
                readIds.contains("maint-" + v.registration()), "VEHICLES", v.registration())));
        vehicles.stream().filter(v -> v.fuelLevelPercent() != null && v.fuelLevelPercent() > 0 && v.fuelLevelPercent() < 20)
                .forEach(v -> out.add(new Models.NotificationItem("fuel-" + v.registration(), Models.NotificationKind.CARBURANT,
                        "Niveau de carburant bas", v.registration() + " : niveau déclaré à " + v.fuelLevelPercent() + " %.",
                        now.minus(Duration.ofHours(26)), readIds.contains("fuel-" + v.registration()), "VEHICLES", v.registration())));
        out.add(new Models.NotificationItem("sys-demo", Models.NotificationKind.SYSTEME, "Mode démonstration",
                "Les données affichées sont fictives et ne sont jamais envoyées en production.", now.minus(Duration.ofDays(3)),
                readIds.contains("sys-demo"), null, null));
        out.sort(Comparator.comparing(Models.NotificationItem::at).reversed());
        return out;
    }

    @Override
    public void markNotificationsRead(java.util.Collection<String> ids) {
        readIds.addAll(ids);
    }

    @Override
    public Vehicle archiveVehicle(UUID id, long expectedVersion, String reason) {
        pause();
        Session s = requireSession();
        if (!s.can(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_ARCHIVE)) {
            throw new GatewayException(GatewayException.Kind.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.");
        }
        Vehicle v = vehicle(id);
        if (v.version() != expectedVersion) {
            throw new GatewayException(GatewayException.Kind.CONFLICT,
                    "Le véhicule a été modifié par un autre utilisateur. Rechargez-le avant de recommencer.");
        }
        Vehicle archived = new Vehicle(v.id(), v.registration(), v.make(), v.model(), v.modelYear(), v.energy(),
                VehicleStatus.ARCHIVED, v.driverName(), v.fuelLevelPercent(), v.lastKnownPlace(), v.odometerKm(),
                v.tankCapacityLiters(), v.nextMaintenance(), v.category(), v.version() + 1, v.direction(), v.siteLabel());
        vehicles.replaceAll(x -> x.id().equals(id) ? archived : x);
        ops().record(s, "VEHICLE_ARCHIVED", v.registration(), "Motif : " + reason);
        return archived;
    }

    @Override
    public Vehicle updateVehicle(Vehicle v, Prod.VehicleUpdate u) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE);
        Vehicle cur = vehicle(v.id());
        if (cur.version() != v.version()) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Le véhicule a été modifié par un autre utilisateur. Rechargez-le avant de recommencer.");
        }
        if (u.reason() == null || u.reason().strip().length() < 5) throw new GatewayException(GatewayException.Kind.VALIDATION, "Indiquez le motif (5 caractères au moins).");
        String reg = u.registration() == null || u.registration().isBlank() ? cur.registration() : u.registration().strip().toUpperCase(Locale.ROOT);
        String norm = reg.replaceAll("[^A-Z0-9]", "");
        if (vehicles.stream().anyMatch(x -> !x.id().equals(cur.id()) && x.registration().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "").equals(norm))) {
            throw new GatewayException(GatewayException.Kind.CONFLICT, "Cette immatriculation existe déjà (y compris archivée).");
        }
        String site = blankOr(u.siteLabel(), cur.siteLabel());
        Vehicle after = new Vehicle(cur.id(), reg, blankOr(u.make(), cur.make()), blankOr(u.model(), cur.model()),
                u.modelYear() == null ? cur.modelYear() : u.modelYear(), blankOr(u.energy(), cur.energy()),
                u.status() == null || u.status() == VehicleStatus.ARCHIVED ? cur.status() : u.status(), cur.driverName(), cur.fuelLevelPercent(),
                site, u.odometerKm() == null ? cur.odometerKm() : u.odometerKm(), u.tankCapacityLiters() == null ? cur.tankCapacityLiters() : u.tankCapacityLiters(), cur.nextMaintenance(),
                blankOr(u.category(), cur.category()), cur.version() + 1, blankOr(u.direction(), cur.direction()), site);
        vehicles.replaceAll(x -> x.id().equals(cur.id()) ? after : x);
        ops().record(s, "VEHICLE_UPDATED", after.registration(), "Motif : " + u.reason().strip());
        return after;
    }

    private static String blankOr(String v, String fallback) {
        return v == null || v.isBlank() ? fallback : v.strip();
    }

    @Override
    public Vehicle restoreVehicle(Vehicle v, String reason) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_ARCHIVE);
        Vehicle cur = vehicle(v.id());
        if (cur.status() != VehicleStatus.ARCHIVED) throw new GatewayException(GatewayException.Kind.VALIDATION, "Ce véhicule n'est pas archivé.");
        Vehicle after = new Vehicle(cur.id(), cur.registration(), cur.make(), cur.model(), cur.modelYear(), cur.energy(), VehicleStatus.AVAILABLE,
                cur.driverName(), cur.fuelLevelPercent(), cur.lastKnownPlace(), cur.odometerKm(), cur.tankCapacityLiters(), cur.nextMaintenance(),
                cur.category(), cur.version() + 1, cur.direction(), cur.siteLabel());
        vehicles.replaceAll(x -> x.id().equals(cur.id()) ? after : x);
        ops().record(s, "VEHICLE_RESTORED", cur.registration(), "Motif : " + reason);
        return after;
    }

    @Override
    public Prod.OilChange updateOilChange(UUID id, Prod.OilChangeEdit d, String reason) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().updateOil(id, d, s.displayName());
    }

    @Override
    public void deleteOilChange(UUID id, String reason) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        prod().deleteOil(id);
    }

    @Override
    public Prod.WorkOrder updateWork(Prod.WorkOrder w, String title, String categoryCode, String garageLabel, String reason) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().update(w, title, categoryCode, garageLabel);
    }

    // ------------------------------------------------------------------ conducteurs et échéances (parité ancien NexFleet)

    @Override
    public List<Models.Driver> drivers(String query) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.DRIVER_READ);
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return drivers.stream().filter(d -> q.isEmpty() || d.fullName().toLowerCase(Locale.ROOT).contains(q)
                        || d.staffNumber().toLowerCase(Locale.ROOT).contains(q))
                .sorted(Comparator.comparing(Models.Driver::fullName)).toList();
    }

    @Override
    public List<Models.DueItem> dueDates(int thresholdDays) {
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        boolean people = s.can(cm.camtel.nextfleet.domain.security.Permission.DRIVER_READ);   // permis et CNI : données personnelles réservées
        LocalDate today = LocalDate.now(clock.withZone(DOUALA));
        List<Models.DueItem> out = new ArrayList<>();
        for (Vehicle v : vehicles) {
            if (v.status() == VehicleStatus.ARCHIVED) continue;
            out.addAll(vehicleDue(v, today, thresholdDays));
        }
        for (Models.Driver d : people ? drivers : List.<Models.Driver>of()) {
            out.add(due(Models.DueKind.PERMIS, d.fullName(), "Permis " + d.licenseNumber(), false, d.licenseExpiresOn(), today, thresholdDays));
            if (d.idCardExpiresOn() != null) {
                out.add(due(Models.DueKind.CNI, d.fullName(), "Matricule " + d.staffNumber(), false, d.idCardExpiresOn(), today, thresholdDays));
            }
        }
        out.sort(Comparator.comparing(Models.DueItem::dueOn).thenComparing(Models.DueItem::subject));
        return out;
    }

    @Override
    public List<Models.DueItem> vehicleDueDates(UUID vehicleId) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ);
        LocalDate today = LocalDate.now(clock.withZone(DOUALA));
        return vehicle(vehicleId) == null ? List.of() : vehicleDue(vehicle(vehicleId), today, 30);
    }

    private List<Models.DueItem> vehicleDue(Vehicle v, LocalDate today, int threshold) {
        int h = Math.abs(v.registration().hashCode());
        List<Models.DueItem> out = new ArrayList<>();
        out.add(due(Models.DueKind.ASSURANCE, v.registration(), v.label(), true, today.plusDays((h % 240) - 20), today, threshold));
        out.add(due(Models.DueKind.VIGNETTE, v.registration(), v.label(), true, today.plusDays(((h / 7) % 300) - 8), today, threshold));
        out.add(due(Models.DueKind.CONTROLE_TECHNIQUE, v.registration(), v.label(), true, today.plusDays(((h / 13) % 200) + 3), today, threshold));
        return out;
    }

    private static Models.DueItem due(Models.DueKind k, String subject, String detail, boolean vehicle, LocalDate on,
                                      LocalDate today, int threshold) {
        long days = ChronoUnit.DAYS.between(today, on);
        Models.DueLevel level = days < 0 ? Models.DueLevel.EXPIRE : days <= threshold ? Models.DueLevel.A_ECHEANCE : Models.DueLevel.A_JOUR;
        return new Models.DueItem(k, subject, detail, vehicle, on, days, level);
    }

    private static String dueLabel(LocalDate today, LocalDate due) {
        long d = ChronoUnit.DAYS.between(today, due);
        return d <= 0 ? "Aujourd'hui" : d == 1 ? "Demain" : "Dans " + d + " jours";
    }

    private static BigDecimal trend(BigDecimal cur, BigDecimal prev) {
        if (cur == null || prev == null || prev.signum() == 0) return null;
        return cur.subtract(prev).multiply(BigDecimal.valueOf(100)).divide(prev, 0, RoundingMode.HALF_UP);
    }

    private static BigDecimal sum(java.util.Collection<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ------------------------------------------------------------------ lot 2 (démo) : délégation à DemoOperations

    private volatile DemoOperations ops;

    private DemoOperations ops() {
        DemoOperations o = ops;
        if (o == null) {
            synchronized (this) {
                if (ops == null) ops = new DemoOperations(this, clock);
                o = ops;
            }
        }
        return o;
    }

    List<Vehicle> allVehicles() {
        return List.copyOf(vehicles);
    }

    List<FuelFillRecord> fillsOf(UUID id) {
        return fills.getOrDefault(id, List.of());
    }

    @Override
    public List<Ops.Mission> missions() {
        pause();
        return ops().missions(requireSession());
    }

    @Override
    public List<Ops.VehicleLive> fleetLive() {
        return ops().fleetLive(requireSession());
    }

    @Override
    public List<cm.camtel.nextfleet.domain.gps.GpsFix> missionTrack(UUID missionId) {
        pause();
        return ops().track(requireSession(), missionId);
    }

    @Override
    public Ops.Mission startMission(UUID missionId, String noticeVersion) {
        pause();
        return ops().start(requireSession(), missionId, noticeVersion);
    }

    @Override
    public Ops.Mission finishMission(UUID missionId) {
        pause();
        return ops().finish(requireSession(), missionId);
    }

    @Override
    public List<Ops.Conversation> conversations() {
        pause();
        return ops().conversations(requireSession());
    }

    @Override
    public List<Ops.ChatLine> messages(String conversationId) {
        pause();
        return ops().messages(requireSession(), conversationId);
    }

    @Override
    public Ops.ChatLine sendMessage(String conversationId, String clientMessageId, String body) {
        pause();
        return ops().send(requireSession(), conversationId, clientMessageId, body);
    }

    @Override
    public void markConversationRead(String conversationId) {
        ops().markRead(requireSession(), conversationId);
    }

    @Override
    public cm.camtel.nextfleet.domain.assistant.AssistantActivation.State assistantState() {
        requireSession();
        return ops().assistantState();
    }

    @Override
    public cm.camtel.nextfleet.domain.assistant.FleetAssistant.Answer askAssistant(String question) {
        pause();
        return ops().ask(requireSession(), question);
    }

    @Override
    public cm.camtel.nextfleet.domain.assistant.AssistantActivation.State decideAssistant(boolean enable, String reviewRef,
                                                                                         String approvedBy, String reason) {
        pause();
        return ops().decide(requireSession(), enable, reviewRef, approvedBy, reason);
    }

    @Override
    public List<cm.camtel.nextfleet.domain.assistant.AssistantActivation.State> assistantDecisions() {
        return ops().decisions(requireSession());
    }

    @Override
    public List<Ops.UserAccount> users() {
        pause();
        return ops().users(requireSession());
    }

    @Override
    public List<Ops.AuditEntry> auditTrail() {
        pause();
        return ops().audit(requireSession());
    }

    // ------------------------------------------------------------------ production (données fictives de formation)

    private DemoProduction prod;
    private DemoParc parc;

    @Override
    public ParcGateway parc() {
        if (parc == null) {
            parc = new DemoParc(clock, vehicles, drivers, () -> session, this::pause);
            parc.reference(() -> {
                Prod.CostSummary y = prod().costs(LocalDate.now(clock.withZone(DOUALA)).getYear());
                return new BigDecimal[]{y.fuelXaf(), y.maintenanceXaf().add(y.oilXaf())};
            });
        }
        return parc;
    }

    private DemoProduction prod() {
        if (prod == null) prod = new DemoProduction(clock, vehicles);
        return prod;
    }

    private Session requireAny(cm.camtel.nextfleet.domain.security.Permission... ps) {
        Session s = requireSession();
        for (cm.camtel.nextfleet.domain.security.Permission p : ps) if (s.can(p)) return s;
        throw new GatewayException(GatewayException.Kind.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.");
    }

    @Override
    public List<Prod.Category> maintenanceCategories() {
        pause();
        return prod().categories;
    }

    @Override
    public List<Prod.WorkOrder> workOrders(boolean openOnly) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ, cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().orders.stream().filter(o -> !openOnly || o.status().open()).toList();
    }

    @Override
    public Prod.WorkOrder requestWork(UUID vehicleId, String categoryCode, String title) {
        pause();
        Session s = requireAny(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE, cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE,
                cm.camtel.nextfleet.domain.security.Permission.MISSION_DRIVE);
        return prod().request(vehicleId, categoryCode, title, s.displayName());
    }

    @Override
    public Prod.WorkOrder transitionWork(UUID orderId, long version, Prod.WorkTransition t) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().transition(orderId, version, t, s.displayName());
    }

    @Override
    public List<Prod.OilChange> oilChanges() {
        pause();
        return prod().oils;
    }

    // ------------------------------------------------------------------ contrôles et pneumatiques (fictifs, règles du serveur)

    private static final List<Prod.InspectionPoint> POINTS = List.of(
            new Prod.InspectionPoint("FREINS", 1, "Freins", "Pédale ferme, pas de bruit ni de déport"),
            new Prod.InspectionPoint("PNEUMATIQUES", 2, "Pneumatiques", "Usure, pression, entailles"),
            new Prod.InspectionPoint("ECLAIRAGE", 3, "Éclairage et signalisation", "Feux, clignotants, stop"),
            new Prod.InspectionPoint("NIVEAUX", 4, "Niveaux", "Huile, refroidissement, lave-glace"),
            new Prod.InspectionPoint("BATTERIE", 5, "Batterie", "Démarrage, cosses"),
            new Prod.InspectionPoint("CARROSSERIE", 6, "Carrosserie et vitrage", "Chocs, pare-brise"),
            new Prod.InspectionPoint("SECOURS", 7, "Roue de secours et outillage", "Cric, triangle, gilet"),
            new Prod.InspectionPoint("DOCUMENTS", 8, "Documents de bord", "Carte grise, assurance, visite technique"));

    private List<Prod.Inspection> inspections;
    private final Map<UUID, List<Prod.Tire>> tireStore = new LinkedHashMap<>();

    private List<Prod.Inspection> inspectionStore() {
        if (inspections == null) {
            inspections = new ArrayList<>();
            List<Vehicle> vs = this.vehicles.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).toList();
            Instant now = clock.instant();
            if (vs.size() > 3) {
                inspections.add(seedInspection(vs.get(0), "AVANT_MISSION", now.minus(Duration.ofHours(6)), "Jean Nguema (fictif)",
                        Map.of("PNEUMATIQUES", "A_SURVEILLER"), Map.of("PNEUMATIQUES", "Usure avant gauche proche du témoin (fictif).")));
                inspections.add(seedInspection(vs.get(3), "PERIODIQUE", now.minus(Duration.ofDays(3)), "Atelier central (fictif)", Map.of(), Map.of()));
                inspections.add(seedInspection(vs.get(1), "AVANT_MISSION", now.minus(Duration.ofDays(5)), "Martin Fotsing (fictif)",
                        Map.of("FREINS", "DEFAUT"), Map.of("FREINS", "Bruit métallique au freinage (fictif).")));
            }
        }
        return inspections;
    }

    private Prod.Inspection seedInspection(Vehicle v, String kind, Instant at, String author, Map<String, String> states, Map<String, String> comments) {
        List<Prod.InspectionItem> items = new ArrayList<>();
        for (Prod.InspectionPoint p : POINTS) {
            String st = states.getOrDefault(p.code(), "OK");
            items.add(new Prod.InspectionItem(p.code(), st, "DEFAUT".equals(st) && "FREINS".equals(p.code()), comments.get(p.code())));
        }
        return new Prod.Inspection(UUID.randomUUID(), v.id(), v.registration(), kind, at, v.odometerKm(), result(items), null, author, items);
    }

    private static String result(List<Prod.InspectionItem> items) {
        boolean critical = items.stream().anyMatch(i -> "DEFAUT".equals(i.state()) && i.critical());
        boolean reserve = items.stream().anyMatch(i -> !"OK".equals(i.state()));
        return critical ? "NON_CONFORME" : reserve ? "RESERVES" : "CONFORME";
    }

    @Override
    public List<Prod.InspectionPoint> inspectionPoints() {
        pause();
        return POINTS;
    }

    @Override
    public List<Prod.Inspection> inspections(UUID vehicleId) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ, cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return inspectionStore().stream().filter(i -> vehicleId == null || vehicleId.equals(i.vehicleId()))
                .sorted(Comparator.comparing(Prod.Inspection::inspectedAt).reversed()).toList();
    }

    @Override
    public Prod.Inspection addInspection(Prod.InspectionDraft d) {
        pause();
        Session s = requireAny(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE, cm.camtel.nextfleet.domain.security.Permission.MISSION_DRIVE);
        if (!List.of("PERIODIQUE", "AVANT_MISSION", "APRES_MISSION", "INOPINE").contains(d.kind())) {
            throw new GatewayException(GatewayException.Kind.VALIDATION, "Type de contrôle inconnu.");
        }
        if (d.items() == null || d.items().isEmpty()) throw new GatewayException(GatewayException.Kind.VALIDATION, "Renseignez au moins un point de contrôle.");
        for (Prod.InspectionItem it : d.items()) {
            if ("DEFAUT".equals(it.state()) && (it.comment() == null || it.comment().isBlank())) {
                String label = POINTS.stream().filter(p -> p.code().equals(it.pointCode())).map(Prod.InspectionPoint::label).findFirst().orElse(it.pointCode());
                throw new GatewayException(GatewayException.Kind.VALIDATION, "Décrivez le défaut constaté (" + label + ").");
            }
        }
        Vehicle v = this.vehicles.stream().filter(x -> x.id().equals(d.vehicleId())).findFirst()
                .orElseThrow(() -> new GatewayException(GatewayException.Kind.NOT_FOUND, "Véhicule introuvable ou archivé."));
        Prod.Inspection i = new Prod.Inspection(UUID.randomUUID(), v.id(), v.registration(), d.kind(), d.inspectedAt() == null ? clock.instant() : d.inspectedAt(),
                d.odometerKm(), result(d.items()), d.notes(), s.displayName(), List.copyOf(d.items()));
        inspectionStore().add(0, i);
        // comme le serveur : chaque défaut ouvre sa demande d'intervention, sauf doublon déjà ouvert
        for (Prod.InspectionItem it : d.items()) {
            if (!"DEFAUT".equals(it.state())) continue;
            String label = POINTS.stream().filter(p -> p.code().equals(it.pointCode())).map(Prod.InspectionPoint::label).findFirst().orElse(it.pointCode());
            String prefix = "Défaut au contrôle : " + label;
            boolean dup = prod().orders.stream().anyMatch(o -> o.vehicleId().equals(v.id()) && o.title().startsWith(prefix) && o.status().open());
            if (dup) continue;
            String cat = switch (it.pointCode()) {
                case "FREINS" -> "FREINAGE";
                case "PNEUMATIQUES", "SECOURS" -> "PNEUMATIQUE";
                case "NIVEAUX" -> "MOTEUR";
                default -> "AUTRE";
            };
            prod().request(v.id(), cat, prefix + (it.critical() ? " (critique)" : "") + " — " + it.comment().strip(), s.displayName());
        }
        return i;
    }

    private List<Prod.Tire> tireList(UUID vehicleId) {
        return tireStore.computeIfAbsent(vehicleId, id -> {
            List<Prod.Tire> l = new ArrayList<>();
            LocalDate since = LocalDate.now(clock.withZone(DOUALA)).minusMonths(7);
            String[] pos = {"AVG", "AVD", "ARG", "ARD", "SECOURS"};
            for (int k = 0; k < pos.length; k++) {
                l.add(new Prod.Tire(UUID.randomUUID(), "PN-" + id.toString().substring(0, 4).toUpperCase(Locale.ROOT) + "-" + (k + 1) + " (fictif)",
                        "Marque générique (fictif)", "265/65 R17", pos[k], k == 0 ? "A_SURVEILLER" : "BON", since));
            }
            return l;
        });
    }

    @Override
    public List<Prod.Tire> tires(UUID vehicleId) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ, cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return List.copyOf(tireList(vehicleId));
    }

    @Override
    public List<Prod.Tire> addTireEvent(Prod.TireEvent e) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        if (!List.of("MONTAGE", "PERMUTATION", "DEMONTAGE", "REMPLACEMENT", "CONTROLE").contains(e.kind())) {
            throw new GatewayException(GatewayException.Kind.VALIDATION, "Opération inconnue.");
        }
        List<Prod.Tire> l = tireList(e.vehicleId());
        LocalDate on = e.occurredOn() == null ? LocalDate.now(clock.withZone(DOUALA)) : e.occurredOn();
        if (e.tireId() == null) {
            if (!"MONTAGE".equals(e.kind())) throw new GatewayException(GatewayException.Kind.VALIDATION, "Pneu inconnu : seul un montage peut créer un pneu.");
            if (e.size() == null || e.size().isBlank()) throw new GatewayException(GatewayException.Kind.VALIDATION, "Dimension du pneu obligatoire (ex. 265/65 R17).");
            l.add(new Prod.Tire(UUID.randomUUID(), e.serial(), e.brand(), e.size().strip(), e.position(), e.condition(), on));
        } else {
            for (int k = 0; k < l.size(); k++) {
                Prod.Tire t = l.get(k);
                if (!t.tireId().equals(e.tireId())) continue;
                if ("DEMONTAGE".equals(e.kind()) || "REMPLACEMENT".equals(e.kind())) l.remove(k);
                else l.set(k, new Prod.Tire(t.tireId(), t.serial(), t.brand(), t.size(), e.position() == null || e.position().isBlank() ? t.position() : e.position(),
                        e.condition() == null || e.condition().isBlank() ? t.condition() : e.condition(), on));
                break;
            }
        }
        return List.copyOf(l);
    }

    // ------------------------------------------------------------------ écarts (données fictives, règles du serveur)

    private List<Ops.Anomaly> anomalies;

    private List<Ops.Anomaly> anomalyStore() {
        if (anomalies == null) {
            anomalies = new ArrayList<>();
            List<Vehicle> vs = this.vehicles.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).toList();
            Instant now = clock.instant();
            String r0 = vs.isEmpty() ? null : vs.get(Math.min(4, vs.size() - 1)).registration();
            String r1 = vs.isEmpty() ? null : vs.get(Math.min(2, vs.size() - 1)).registration();
            String r2 = vs.isEmpty() ? null : vs.get(Math.min(7, vs.size() - 1)).registration();
            anomalies.add(new Ops.Anomaly(UUID.randomUUID(), "CARBURANT_CAPACITE", 1, "ELEVEE", "FIABLE",
                    "Plein de 78 L déclaré pour un réservoir de 70 L (fictif)", "{\"litres\":78,\"reservoir\":70}", "A_VERIFIER", r0, null,
                    now.minus(Duration.ofHours(5)), new ArrayList<>()));
            anomalies.add(new Ops.Anomaly(UUID.randomUUID(), "KM_GPS_COMPTEUR", 2, "MOYENNE", "PARTIELLE",
                    "Écart de 64 km entre le compteur relevé et la trace de mission (fictif)", "{\"compteur\":182,\"gps\":118}", "EN_ANALYSE", r1,
                    "Paul Essomba (démo)", now.minus(Duration.ofDays(2)), new ArrayList<>(List.of(new Ops.AnomalyReview("Paul Essomba (démo)",
                    "A_VERIFIER", "EN_ANALYSE", "Relevé photo demandé au conducteur (fictif).", now.minus(Duration.ofDays(1)))))));
            anomalies.add(new Ops.Anomaly(UUID.randomUUID(), "PLEIN_HORS_MISSION", 1, "FAIBLE", "FIABLE",
                    "Plein enregistré un dimanche, hors mission autorisée (fictif)", "{\"jour\":\"dimanche\"}", "JUSTIFIE", r2,
                    "Paul Essomba (démo)", now.minus(Duration.ofDays(9)), new ArrayList<>(List.of(new Ops.AnomalyReview("Paul Essomba (démo)",
                    "A_VERIFIER", "JUSTIFIE", "Astreinte réseau validée par la direction (fictif).", now.minus(Duration.ofDays(8)))))));
        }
        return anomalies;
    }

    @Override
    public ConsumptionResult vehicleConsumption(UUID vehicleId) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ, cm.camtel.nextfleet.domain.security.Permission.FUEL_FILL_CREATE);
        return calculator.latest(fills.getOrDefault(vehicleId, List.of()));
    }

    @Override
    public List<Ops.Tracker> trackers() {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.GPS_READ, cm.camtel.nextfleet.domain.security.Permission.ADMIN_SETTINGS);   // comme le serveur
        Instant now = clock.instant();
        List<Vehicle> vs = this.vehicles.stream().filter(v -> v.status() != VehicleStatus.ARCHIVED).toList();
        List<Ops.Tracker> out = new ArrayList<>();
        String[][] phones = {{"AND-7F3K", "Téléphone de mission 1 (fictif)", "0"}, {"AND-2B9Q", "Téléphone de mission 2 (fictif)", "1"},
                {"AND-91XC", "Téléphone de mission 3 (fictif)", "2"}, {"AND-DEMO", "Téléphone de démonstration", "3"}};
        for (String[] p : phones) {
            int i = Integer.parseInt(p[2]);
            boolean recent = i < 2;
            out.add(new Ops.Tracker(p[0], "PHONE", p[1], vs.isEmpty() ? null : vs.get(Math.min(i, vs.size() - 1)).registration(),
                    now.minus(Duration.ofDays(30 + i * 7L)), false, "Démonstration (sans Traccar)", null,
                    recent ? now.minus(Duration.ofSeconds(8 + i * 20L)) : now.minus(Duration.ofDays(2 + i))));
        }
        return out;
    }

    @Override
    public Ops.LiveStatus liveStatus() {
        pause();
        return new Ops.LiveStatus(true, 1, false, 120);
    }

    @Override
    public List<Ops.Anomaly> anomalies(String status) {
        pause();
        require(cm.camtel.nextfleet.domain.security.Permission.ANOMALY_READ);
        return anomalyStore().stream().filter(a -> status == null || status.equals(a.status()))
                .sorted(Comparator.comparingInt((Ops.Anomaly a) -> switch (a.status()) {
                    case "A_VERIFIER" -> 0;
                    case "EN_ANALYSE" -> 1;
                    default -> 2;
                }).thenComparing(Ops.Anomaly::detectedAt, Comparator.reverseOrder())).toList();
    }

    @Override
    public void reviewAnomaly(UUID id, String status, String comment) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.ANOMALY_REVIEW);
        if (comment == null || comment.strip().length() < 5) {
            throw new GatewayException(GatewayException.Kind.VALIDATION, "Motif obligatoire (5 caractères au moins).");
        }
        List<Ops.Anomaly> store = anomalyStore();
        for (int i = 0; i < store.size(); i++) {
            Ops.Anomaly a = store.get(i);
            if (!a.id().equals(id)) continue;
            if (!Ops.ANOMALY_NEXT.getOrDefault(a.status(), List.of()).contains(status)) {
                throw new GatewayException(GatewayException.Kind.VALIDATION, "Passage de " + a.status() + " à " + status + " non permis.");
            }
            List<Ops.AnomalyReview> rv = new ArrayList<>(a.reviews());
            rv.add(new Ops.AnomalyReview(s.displayName(), a.status(), status, comment.strip(), clock.instant()));
            store.set(i, new Ops.Anomaly(a.id(), a.ruleId(), a.ruleVersion(), a.severity(), a.dataQuality(), a.summary(), a.evidence(), status,
                    a.registration(), a.assignedTo() == null ? s.displayName() : a.assignedTo(), a.detectedAt(), rv));
            return;
        }
        throw new GatewayException(GatewayException.Kind.NOT_FOUND, "Écart introuvable.");
    }

    @Override
    public List<Prod.OilStatus> oilStatus(String direction) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.VEHICLE_READ, cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().oilStatus(direction == null || direction.isBlank() ? null : direction);
    }

    @Override
    public Prod.OilChange addOilChange(Prod.OilChangeDraft d) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.MAINTENANCE_WRITE);
        return prod().addOil(d, s.displayName());
    }

    @Override
    public List<Prod.Supplier> suppliers() {
        pause();
        return prod().suppliers;
    }

    @Override
    public List<Prod.FuelOrder> fuelOrders() {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.FUEL_ORDER_CREATE, cm.camtel.nextfleet.domain.security.Permission.FUEL_ORDER_APPROVE,
                cm.camtel.nextfleet.domain.security.Permission.FUEL_FILL_CREATE, cm.camtel.nextfleet.domain.security.Permission.COST_READ);
        return prod().fuelOrders;
    }

    @Override
    public List<Prod.FuelFill> fuelFills() {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.FUEL_ORDER_CREATE, cm.camtel.nextfleet.domain.security.Permission.FUEL_ORDER_APPROVE,
                cm.camtel.nextfleet.domain.security.Permission.FUEL_FILL_CREATE, cm.camtel.nextfleet.domain.security.Permission.COST_READ);
        return prod().fills;
    }

    @Override
    public void approveFuelOrder(UUID orderId, String comment) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.FUEL_ORDER_APPROVE);
        prod().fuelOrders.replaceAll(o -> o.id().equals(orderId) ? new Prod.FuelOrder(o.id(), o.orderNumber(), o.vehicleId(), o.registration(),
                o.supplierName(), o.requestedBy(), s.displayName(), o.authorizedLiters(), o.authorizedAmountXaf(), o.deliveredLiters(),
                o.deliveredAmountXaf(), o.validUntil(), Prod.FuelOrderStatus.APPROVED, o.reason(), o.createdAt(), o.mine(), o.version() + 1) : o);
    }

    @Override
    public Prod.CostSummary costs(int year) {
        pause();
        requireAny(cm.camtel.nextfleet.domain.security.Permission.COST_READ, cm.camtel.nextfleet.domain.security.Permission.VEHICLE_WRITE);
        return prod().costs(year);
    }

    @Override
    public List<Prod.ReportInfo> reports() {
        pause();
        return requireSession().can(cm.camtel.nextfleet.domain.security.Permission.REPORT_EXPORT) ? DemoProduction.REPORTS : List.of();
    }

    @Override
    public byte[] exportReport(String code, LocalDate from, LocalDate to) {
        return exportReport(code, from, to, null, null, "csv");
    }

    @Override
    public byte[] exportReport(String code, LocalDate from, LocalDate to, String direction, UUID vehicleId, String format) {
        pause();
        Session s = require(cm.camtel.nextfleet.domain.security.Permission.REPORT_EXPORT);
        return prod().report(code, from, to, direction == null || direction.isBlank() ? null : direction, vehicleId, format, s.displayName());
    }

    private Session require(cm.camtel.nextfleet.domain.security.Permission p) {
        Session s = requireSession();
        if (!s.can(p)) throw new GatewayException(GatewayException.Kind.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.");
        return s;
    }

    private Session requireSession() {
        Session s = session;
        if (s == null) throw new GatewayException(GatewayException.Kind.UNAUTHORIZED, "Session expirée. Reconnectez-vous.");
        return s;
    }

    private void pause() {
        if (networkDown) {
            throw new GatewayException(GatewayException.Kind.NETWORK,
                    "Serveur injoignable. Vérifiez la connexion réseau ; aucune donnée n'a été modifiée.");
        }
        if (!latency.isZero()) {
            try {
                Thread.sleep(latency.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
