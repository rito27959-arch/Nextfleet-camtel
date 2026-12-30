package cm.camtel.nextfleet.desktop.ui;

import cm.camtel.nextfleet.desktop.data.FleetGateway.GatewayException;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import cm.camtel.nextfleet.designsystem.illustrations.NfIllustrations;
import javafx.animation.Animation;
import javafx.scene.Group;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.InputStream;
import java.util.Map;

/**
 * États hors ligne, serveur injoignable, liste vide, aucun message, recherche sans résultat, erreur et accès refusé :
 * composition centrée — illustration « Haute tension » (240–320 px), titre en Bricolage, texte en Inter, une action
 * en pilule (mandarine : c'est alors la seule action de la vue). Les illustrations vectorielles et leurs textes viennent
 * du design system ({@code design-system/illustrations} : {@link NfIllustrations}, {@code illustrations.json}).
 */
public final class Etats {

    private Etats() { }

    /** État → illustration du design system ({@link NfIllustrations.Etat}) et textes par défaut. */
    public enum Kind {
        HORS_LIGNE(NfIllustrations.Etat.HORS_LIGNE, "danger"),
        SERVEUR(NfIllustrations.Etat.SERVEUR_INJOIGNABLE, "danger"),
        VIDE(NfIllustrations.Etat.LISTE_VIDE, "info"),
        MESSAGES(NfIllustrations.Etat.AUCUN_MESSAGE, "info"),
        RECHERCHE(NfIllustrations.Etat.RECHERCHE_VIDE, "info"),
        ERREUR(NfIllustrations.Etat.ERREUR_INATTENDUE, "warning"),
        REFUS(NfIllustrations.Etat.ACCES_REFUSE, "warning");

        final NfIllustrations.Etat illu;
        final String tone;

        Kind(NfIllustrations.Etat illu, String tone) {
            this.illu = illu;
            this.tone = tone;
        }
    }

    private static final String JSON = "/cm/camtel/nextfleet/desktop/ds/illustrations/illustrations.json";
    private static Map<String, Map<String, String>> texts;

    /** Textes de l'illustrateur (titre, texte bureau, action) par identifiant d'état. */
    private static synchronized Map<String, String> textsOf(Kind k) {
        if (texts == null) {
            texts = new java.util.HashMap<>();
            try (InputStream in = Etats.class.getResourceAsStream(JSON)) {
                if (in != null) {
                    com.fasterxml.jackson.databind.JsonNode root = new com.fasterxml.jackson.databind.ObjectMapper().readTree(in);
                    for (com.fasterxml.jackson.databind.JsonNode n : root.path("illustrations")) {
                        Map<String, String> m = new java.util.HashMap<>();
                        m.put("titre", n.path("titre").asText(""));
                        m.put("texte", n.path("texte_bureau").asText(n.path("texte").asText("")));
                        m.put("action", n.path("action").path("libelle").asText(""));
                        texts.put(n.path("id").asText(), m);
                    }
                }
            } catch (Exception ignored) {
                // textes passés par l'écran
            }
        }
        return texts.getOrDefault(k.illu.id, Map.of());
    }

    /** Remplit les variables des textes ({heure}, {jour}, {code}, {role}, {requete}, {n}). */
    private static String fill(String s, String requete) {
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(java.time.ZoneId.of("Africa/Douala"));
        return s.replace("{heure}", now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
                .replace("{jour}", now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.FRANCE)))
                .replace("{code}", "NF-" + Integer.toHexString(now.getSecond() * 977 + now.getMinute() * 61).toUpperCase(java.util.Locale.ROOT))
                .replace("{role}", "actuel").replace("{requete}", requete == null ? "" : requete).replace("{n}", "0");
    }

    private static String insecables(String s) {
        return s == null ? null : s.replaceAll(" ([:;!?»])", "\u00a0$1").replace("« ", "«\u00a0");
    }

    private static String pick(Map<String, String> m, String key, String def) {
        String v = m.get(key);
        return v == null || v.isBlank() ? def : v;
    }

    /** État illustré pour une erreur du serveur (réseau, droits, erreur). Textes de l'illustrateur + détail technique. */
    public static Region erreur(GatewayException e, Runnable retry) {
        Kind k = switch (e.kind()) {
            case NETWORK -> Kind.HORS_LIGNE;
            case FORBIDDEN, UNAUTHORIZED -> Kind.REFUS;
            default -> Kind.ERREUR;
        };
        String text = switch (k) {
            case HORS_LIGNE -> fill("La connexion au serveur NexFleet est coupée depuis {heure}. Rien n'est perdu : la page se remplit dès le retour du réseau.", null);
            case REFUS -> e.getMessage();
            default -> null;
        };
        return etat(k, null, text, e.kind() == GatewayException.Kind.FORBIDDEN ? null : retry);
    }

    /**
     * Bandeau « données périmées » (revue DA §4.5) : la page garde ses dernières données, grisées, et dit depuis quand
     * le poste est hors ligne et de quand datent les données. « Réessayer » en encre (la mandarine reste à l'action de la vue).
     */
    public static Region horsLigne(java.time.Instant dataAt, Runnable retry) {
        java.time.format.DateTimeFormatter hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        java.time.ZoneId dla = java.time.ZoneId.of("Africa/Douala");
        String since = java.time.ZonedDateTime.now(dla).format(hm);
        Label t = Ui.label("Hors ligne depuis " + since + (dataAt == null ? "" : " · données de " + dataAt.atZone(dla).format(hm)), "stale-title");
        Label d = Ui.label("Les dernières données connues restent affichées ; elles seront mises à jour au retour du réseau.", "stale-text");
        d.setWrapText(true);
        javafx.scene.layout.VBox text = new javafx.scene.layout.VBox(2, t, d);
        javafx.scene.layout.HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);
        Button b = new Button("Réessayer", Icons.icon(Icons.RESTORE, 16));
        b.getStyleClass().add("btn-ink");
        b.setOnAction(e -> retry.run());
        b.setMinWidth(Region.USE_PREF_SIZE);
        javafx.scene.layout.HBox h = new javafx.scene.layout.HBox(14, Jetons.forme("danger", 14), text, b);
        h.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        h.getStyleClass().add("stale-banner");
        h.setAccessibleText(t.getText());
        return h;
    }

    /** État illustré ; {@code title}/{@code text} remplacent les textes de l'illustrateur s'ils sont fournis. */
    public static Region etat(Kind k, String title, String text, Runnable action) {
        Map<String, String> m = textsOf(k);
        Label t = Ui.label(title != null ? title : fill(pick(m, "titre", "Information"), null), "etat-title");
        t.setWrapText(true);
        Label d = Ui.label(text != null ? text : fill(pick(m, "texte", ""), null), "etat-text");
        d.setWrapText(true);
        d.setMaxWidth(480);
        d.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        t.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        d.setAlignment(javafx.geometry.Pos.CENTER);
        t.setAlignment(javafx.geometry.Pos.CENTER);
        // typographie française : espace insécable avant « : ; ! ? »
        t.setText(insecables(t.getText()));
        d.setText(insecables(d.getText()));
        StackPane art = new StackPane();
        art.getStyleClass().add("etat-illustration");
        VBox box = new VBox(14, art, t, d);
        if (action != null) {
            String act = k == Kind.HORS_LIGNE || k == Kind.SERVEUR || k == Kind.ERREUR ? pick(m, "action", "Réessayer") : "Réessayer";
            Button b = new Button(act, Icons.icon(Icons.RESTORE, 16));
            b.getStyleClass().add("btn-primary");
            b.setOnAction(e -> action.run());
            Motion.pressable(b);
            VBox.setMargin(b, new javafx.geometry.Insets(8, 0, 0, 0));
            box.getChildren().add(b);
        }
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("etat");
        box.setMaxWidth(Double.MAX_VALUE);
        box.setAccessibleText(t.getText() + ". " + d.getText());
        // illustration vectorielle du design system, redessinée au changement de thème, animée si permis
        Animation[] anim = {null};
        Runnable draw = () -> {
            if (anim[0] != null) anim[0].stop();
            NfIllustrations.reduireAnimations = Motion.isReduced();
            boolean dark = Jetons.sombre(box);
            Group g = NfIllustrations.creer(k.illu, dark, 280);
            art.getChildren().setAll(g);
            anim[0] = NfIllustrations.animer((Group) g.getChildren().get(0), k.illu);
            if (anim[0] != null) anim[0].play();
        };
        draw.run();
        javafx.collections.ListChangeListener<String> onTheme = ch -> draw.run();
        box.sceneProperty().addListener((o, a, sc) -> {
            if (a != null && a.getRoot() != null) a.getRoot().getStyleClass().removeListener(onTheme);
            if (sc != null && sc.getRoot() != null) {
                sc.getRoot().getStyleClass().addListener(onTheme);
                draw.run();
            } else if (anim[0] != null) {
                anim[0].stop();
            }
        });
        Motion.enter(box);
        return box;
    }
}
