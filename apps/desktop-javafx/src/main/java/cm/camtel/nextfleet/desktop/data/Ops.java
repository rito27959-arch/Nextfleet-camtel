package cm.camtel.nextfleet.desktop.data;

import cm.camtel.nextfleet.domain.chat.Chat;
import cm.camtel.nextfleet.domain.security.Role;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Objets du lot 2 : missions et GPS, messagerie, comptes et rôles, journal d'audit. */
public final class Ops {

    private Ops() { }

    public enum MissionStatus {
        DRAFT("Brouillon", "neutral"), AUTHORIZED("Autorisée", "info"), ACTIVE("En cours", "ok"),
        FINISHED("Terminée", "neutral"), CANCELLED("Annulée", "neutral");

        public final String label;
        public final String tone;

        MissionStatus(String label, String tone) {
            this.label = label;
            this.tone = tone;
        }
    }

    /**
     * Mission (NF-70 à NF-74). {@code deviceId} = émetteur autorisé pour la collecte (téléphone en phase 1) ;
     * la collecte n'existe qu'entre {@code startedAt} et {@code finishedAt}.
     */
    public record Mission(UUID id, String reference, String purpose, String origin, String destination, String registration,
                          String vehicleLabel, String driverName, String driverLogin, MissionStatus status,
                          Instant plannedStart, Instant plannedEnd, Instant startedAt, Instant finishedAt, String deviceId,
                          String noticeVersion, String conversationId, long version) { }

    public record Conversation(String id, Chat.Kind kind, String title, String subtitle, String lastBody, String lastSender,
                               Instant lastAt, long unread, List<String> participants) { }

    public record ChatLine(long seq, String senderId, String senderName, String body, Instant at, boolean mine,
                           Chat.DeliveryState state, String clientMessageId, List<Prod.Attachment> attachments) {
        public ChatLine(long seq, String senderId, String senderName, String body, Instant at, boolean mine,
                        Chat.DeliveryState state, String clientMessageId) {
            this(seq, senderId, senderName, body, at, mine, state, clientMessageId, List.of());
        }
    }

    public record Grant(Role role, String scope, LocalDate until, boolean delegation) { }

    /** driverStaffNumber : matricule de la fiche conducteur liée au compte (null si aucune). */
    public record UserAccount(String id, String login, String displayName, String orgUnit, List<Grant> grants,
                              String status, Instant lastSeen, String driverStaffNumber) {
        public UserAccount(String id, String login, String displayName, String orgUnit, List<Grant> grants, String status, Instant lastSeen) {
            this(id, login, displayName, orgUnit, grants, status, lastSeen, null);
        }
    }

    /** Événement du journal chaîné (SHA-256 du précédent + contenu) ; jamais le contenu d'un message. */
    public record AuditEntry(long seq, Instant at, String actor, String action, String object, String detail, String hash,
                             String previousHash) { }

    /** États de la carte de flotte, calculés par le serveur (mêmes règles sur bureau et mobile). */
    public enum LiveState {
        EN_MOUVEMENT("En mouvement", "live-moving"), ARRET("À l'arrêt", "live-stopped"),
        SIGNAL_ANCIEN("Signal ancien", "live-stale"), A_VERIFIER("À vérifier", "live-check");

        public final String label;
        public final String styleClass;

        LiveState(String label, String styleClass) {
            this.label = label;
            this.styleClass = styleClass;
        }
    }

    /** Dernière position acceptée d'un véhicule en mission (carte de flotte). */
    public record VehicleLive(String vehicleId, String registration, String vehicleLabel, String category, String missionId,
                              String missionRef, String missionStatus, String driverName, String origin, String destination,
                              double lat, double lon, double accuracyM, Double speedKmh, Double bearingDeg, Instant recordedAt,
                              long ageSeconds, LiveState state, String stateLabel, Instant startedAt, Double distanceKm,
                              int openAnomalies) { }

    /** Position poussée par le canal temps réel. */
    public record LiveEvent(String vehicleId, String registration, String missionRef, double lat, double lon, Double speedKmh,
                            Instant recordedAt) { }

    // ---------------------------------------------------------------- écarts détectés par les règles (NF-44)

    /** Étape d'instruction d'un écart (historique en ajout seul). */
    public record AnomalyReview(String reviewer, String fromStatus, String toStatus, String comment, Instant at) { }

    /**
     * Écart détecté par une règle (GET /api/v1/anomalies). Aucun statut « fraude » : la conclusion reste une décision
     * humaine motivée (POST /api/v1/anomalies/{id}/review).
     */
    public record Anomaly(UUID id, String ruleId, int ruleVersion, String severity, String dataQuality, String summary, String evidence,
                          String status, String registration, String assignedTo, Instant detectedAt, List<AnomalyReview> reviews) { }

    /** Passages permis, identiques au serveur (AnomalyController.NEXT). */
    public static final java.util.Map<String, List<String>> ANOMALY_NEXT = java.util.Map.of(
            "A_VERIFIER", List.of("EN_ANALYSE", "JUSTIFIE", "ERREUR_CORRIGEE"),
            "EN_ANALYSE", List.of("JUSTIFIE", "ERREUR_CORRIGEE", "ANOMALIE_CONFIRMEE"),
            "JUSTIFIE", List.of("EN_ANALYSE"),
            "ERREUR_CORRIGEE", List.of("EN_ANALYSE"),
            "ANOMALIE_CONFIRMEE", List.of("EN_ANALYSE"));

    public static String anomalyStatus(String s) {
        return switch (s == null ? "" : s) {
            case "A_VERIFIER" -> "À vérifier";
            case "EN_ANALYSE" -> "En analyse";
            case "JUSTIFIE" -> "Justifié";
            case "ERREUR_CORRIGEE" -> "Erreur de saisie corrigée";
            case "ANOMALIE_CONFIRMEE" -> "Écart confirmé";
            default -> s;
        };
    }

    /** Ton de statut : à instruire = attention, confirmé = danger, clos = neutre. */
    public static String anomalyTone(String s) {
        return switch (s == null ? "" : s) {
            case "A_VERIFIER", "EN_ANALYSE" -> "warning";
            case "ANOMALIE_CONFIRMEE" -> "danger";
            default -> "neutral";
        };
    }

    /** Action proposée pour un passage. */
    public static String anomalyVerb(String to) {
        return switch (to) {
            case "EN_ANALYSE" -> "Mettre en analyse";
            case "JUSTIFIE" -> "Justifié";
            case "ERREUR_CORRIGEE" -> "Erreur de saisie";
            case "ANOMALIE_CONFIRMEE" -> "Confirmer l'écart";
            default -> anomalyStatus(to);
        };
    }

    /** Émetteur GPS (téléphone de mission ou boîtier) et son état vu par Traccar (GET /api/v1/fleet/trackers). */
    public record Tracker(String uniqueId, String kind, String label, String registration, Instant registeredAt, boolean disabled,
                          String traccarStatus, String traccarLastUpdate, Instant lastAcceptedAt) { }

    /** État des composants temps réel (GET /api/v1/fleet/live/status). */
    public record LiveStatus(boolean databaseFeed, int liveClients, boolean traccarConfigured, int liveThresholdSeconds) { }
}
