package cm.camtel.nextfleet.designsystem.illustrations;

// Généré par design-system/illustrations/source/genere.py : ne pas modifier à la main.
// Illustrations d'états NexFleet (direction « 03 · Haute tension ») en SVGPath JavaFX : nettes à toute
// taille et à tout facteur d'échelle d'écran, sans dépendance. Rôles de couleur (clair/sombre) : socle=#F2E8D6/#2D251F, masse=#17120E/#0E0B08, trait=#17120E/#FBF4E8, blanc=#FFFFFF/#FBF4E8, indigo=#3A1FD1/#3A1FD1, route=#3A1FD1/#A99CFF, rose=#FFB3D9/#FFB3D9, citron=#E3FF3B/#E3FF3B.

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.util.Duration;

public final class NfIllustrations {
    private NfIllustrations() {}

    /** Largeur et hauteur natives (viewBox). Mettre à l'échelle avec {@link #creer(Etat, boolean, double)}. */
    public static final double LARGEUR = 320, HAUTEUR = 240;

    public enum Etat {
        HORS_LIGNE("hors-ligne"),
        SERVEUR_INJOIGNABLE("serveur-injoignable"),
        SYNCHRO_EN_ATTENTE("synchro-en-attente"),
        LISTE_VIDE("liste-vide"),
        AUCUN_MESSAGE("aucun-message"),
        RECHERCHE_VIDE("recherche-vide"),
        ERREUR_INATTENDUE("erreur-inattendue"),
        ACCES_REFUSE("acces-refuse");
        public final String id;
        Etat(String id) { this.id = id; }
        /** Chemin de la PNG de repli dans les ressources (si l'on préfère une Image) : 2x choisi par JavaFX sur écran HiDPI. */
        public String png(boolean sombre) { return "/cm/camtel/nextfleet/desktop/illustrations/" + (sombre ? "sombre/" : "clair/") + id + ".png"; }
    }

    private static final Color[] CLAIR = {Color.web("#F2E8D6"), Color.web("#17120E"), Color.web("#17120E"), Color.web("#FFFFFF"), Color.web("#3A1FD1"), Color.web("#3A1FD1"), Color.web("#FFB3D9"), Color.web("#E3FF3B")};
    private static final Color[] SOMBRE = {Color.web("#2D251F"), Color.web("#0E0B08"), Color.web("#FBF4E8"), Color.web("#FBF4E8"), Color.web("#3A1FD1"), Color.web("#A99CFF"), Color.web("#FFB3D9"), Color.web("#E3FF3B")};

    /** Illustration à sa taille native (320 × 240). Décorative : le titre de l'état porte le sens. */
    public static Group creer(Etat etat, boolean sombre) {
        Color[] c = sombre ? SOMBRE : CLAIR;
        Group g = switch (etat) {
            case HORS_LIGNE -> hors_ligne(c);
            case SERVEUR_INJOIGNABLE -> serveur_injoignable(c);
            case SYNCHRO_EN_ATTENTE -> synchro_en_attente(c);
            case LISTE_VIDE -> liste_vide(c);
            case AUCUN_MESSAGE -> aucun_message(c);
            case RECHERCHE_VIDE -> recherche_vide(c);
            case ERREUR_INATTENDUE -> erreur_inattendue(c);
            case ACCES_REFUSE -> acces_refuse(c);
        };
        g.getStyleClass().add("nf-illustration");
        g.setAccessibleText(null);
        g.setFocusTraversable(false);
        return g;
    }

    /** Illustration mise à l'échelle pour une largeur donnée (ex. 240 dans un panneau, 320 en plein écran). */
    public static Group creer(Etat etat, boolean sombre, double largeur) {
        Group g = creer(etat, sombre);
        double k = largeur / LARGEUR;
        g.getTransforms().add(0, new Scale(k, k, 0, 0));
        return new Group(g);
    }

    /**
     * Animation légère en boucle (hors-ligne, synchro) ou {@code null}. Retourne {@code null} aussi si les animations
     * sont réduites : afficher alors l'image fixe. Appeler {@code play()} quand l'état est visible, {@code stop()}
     * puis {@link #reinitialiser(Node)} quand il disparaît.
     */
    public static Animation animer(Group illu, Etat etat) {
        if (animationsReduites()) return null;
        Timeline t = switch (etat) {
            case HORS_LIGNE -> anime_hors_ligne(illu);
            case SYNCHRO_EN_ATTENTE -> anime_synchro_en_attente(illu);
            default -> null;
        };
        if (t != null) t.setCycleCount(Animation.INDEFINITE);
        return t;
    }

    /**
     * « Réduire les animations » : préférence de l'app (à brancher sur le réglage utilisateur), ou
     * {@code -Dnexfleet.animations.reduites=true}. JavaFX n'expose pas le réglage du système.
     */
    public static volatile boolean reduireAnimations = Boolean.getBoolean("nexfleet.animations.reduites");

    public static boolean animationsReduites() { return reduireAnimations; }

    /** Remet l'illustration dans son état fixe (opacités à 1, transformations d'animation neutres). */
    public static void reinitialiser(Node n) {
        if (n instanceof SVGPath && n.getId() != null) n.setOpacity(1);
        Object a = n.getProperties().get("nf.anim");
        if (a instanceof Object[] t) {
            ((Translate) t[0]).setY(0); ((Rotate) t[1]).setAngle(0); ((Scale) t[2]).setX(1); ((Scale) t[2]).setY(1);
        }
        if (n instanceof Parent p) for (Node e : p.getChildrenUnmodifiable()) reinitialiser(e);
    }

    // Ressort de référence (motion.spring.standard : amortissement 0.8, raideur 380) : les courbes ci-dessous sont
    // échantillonnées toutes les 40 ms depuis la même source que l'AnimatedVectorDrawable Android.
    private static void piste(Timeline t, Group illu, String cible, String prop, double[] ech) {
        Node n = trouver(illu, cible);
        if (n == null) return;
        Object[] tr = (Object[]) n.getProperties().get("nf.anim");
        WritableValue<Number> v = switch (prop) {
            case "alpha" -> n.opacityProperty();
            case "translationY" -> ((Translate) tr[0]).yProperty();
            case "rotation" -> ((Rotate) tr[1]).angleProperty();
            default -> null;
        };
        for (int i = 0; i < ech.length; i += 2) {
            Duration d = Duration.millis(ech[i]);
            if ("echelle".equals(prop)) {
                Scale s = (Scale) tr[2];
                t.getKeyFrames().add(new KeyFrame(d, new KeyValue(s.xProperty(), ech[i + 1], Interpolator.LINEAR),
                        new KeyValue(s.yProperty(), ech[i + 1], Interpolator.LINEAR)));
            } else {
                t.getKeyFrames().add(new KeyFrame(d, new KeyValue(v, ech[i + 1], Interpolator.LINEAR)));
            }
        }
    }

    private static Node trouver(Node n, String id) {
        if (id.equals(n.getId())) return n;
        if (n instanceof Parent p) for (Node e : p.getChildrenUnmodifiable()) { Node r = trouver(e, id); if (r != null) return r; }
        return null;
    }

    private static SVGPath chemin(Color[] c, String d, int fond, int trait, double epaisseur, String id) {
        SVGPath p = new SVGPath();
        p.setContent(d);
        p.setFill(fond < 0 ? null : c[fond]);
        if (trait >= 0) {
            p.setStroke(c[trait]);
            p.setStrokeWidth(epaisseur);
            p.setStrokeLineCap(StrokeLineCap.ROUND);
            p.setStrokeLineJoin(StrokeLineJoin.ROUND);
        }
        if (!id.isEmpty()) p.setId(id);
        return p;
    }

    private static Group groupe(String id, double tx, double ty, double rot, double px, double py, double sx, double sy,
                                Node... enfants) {
        Group g = new Group(enfants);
        if (tx != 0 || ty != 0) g.getTransforms().add(new Translate(tx, ty));
        if (rot != 0) g.getTransforms().add(new Rotate(rot, px, py));
        if (sx != 1 || sy != 1) g.getTransforms().add(new Scale(sx, sy, px, py));
        if (!id.isEmpty()) {
            g.setId(id);
            Translate at = new Translate();
            Rotate ar = new Rotate(0, px, py);
            Scale as = new Scale(1, 1, px, py);
            g.getTransforms().addAll(at, ar, as);
            g.getProperties().put("nf.anim", new Object[]{at, ar, as});
        }
        return g;
    }

    private static Group hors_ligne(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M35 194H257A5 5 0 0 1 262 199V199A5 5 0 0 1 257 204H35A5 5 0 0 1 30 199V199A5 5 0 0 1 35 194Z", 3, -1, 0, ""),
            groupe("vehicule", 0, 0, 0, 0, 0, 1, 1,
                chemin(c, "M48 150H164A10 10 0 0 1 174 160V170A10 10 0 0 1 164 180H48A10 10 0 0 1 38 170V160A10 10 0 0 1 48 150Z", 4, -1, 0, ""),
                chemin(c, "M102 156V128Q102 118 112 118H136Q144 118 149 125L166 150V156Z", 4, -1, 0, ""),
                chemin(c, "M112 146V131Q112 126 117 126H135Q139 126 142 130L153 146Z", 3, -1, 0, ""),
                chemin(c, "M168.5 156H172.5A3.5 3.5 0 0 1 176 159.5V159.5A3.5 3.5 0 0 1 172.5 163H168.5A3.5 3.5 0 0 1 165 159.5V159.5A3.5 3.5 0 0 1 168.5 156Z", 3, -1, 0, ""),
                chemin(c, "M48.5 160H87.5A2.5 2.5 0 0 1 90 162.5V162.5A2.5 2.5 0 0 1 87.5 165H48.5A2.5 2.5 0 0 1 46 162.5V162.5A2.5 2.5 0 0 1 48.5 160Z", 3, -1, 0, ""),
                chemin(c, "M53 181a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
                chemin(c, "M62.5 181a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 3, -1, 0, ""),
                chemin(c, "M129 181a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
                chemin(c, "M138.5 181a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 3, -1, 0, "")),
            chemin(c, "M180.6 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM193.1 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM205.6 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "trace"),
            chemin(c, "M223.5 184a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", -1, 2, 3.4, ""),
            chemin(c, "M246 196L260 86", -1, 2, 6, ""),
            chemin(c, "M286 196L272 86", -1, 2, 6, ""),
            chemin(c, "M246.25 194L282.18 166L253.38 138L275.31 112L259.75 88", -1, 2, 3.6, ""),
            chemin(c, "M266 92L266 56", -1, 2, 5, ""),
            chemin(c, "M254.5 70H254.5A4.5 4.5 0 0 1 259 74.5V91.5A4.5 4.5 0 0 1 254.5 96H254.5A4.5 4.5 0 0 1 250 91.5V74.5A4.5 4.5 0 0 1 254.5 70Z", 1, -1, 0, ""),
            chemin(c, "M277.5 70H277.5A4.5 4.5 0 0 1 282 74.5V91.5A4.5 4.5 0 0 1 277.5 96H277.5A4.5 4.5 0 0 1 273 91.5V74.5A4.5 4.5 0 0 1 277.5 70Z", 1, -1, 0, ""),
            chemin(c, "M279.98 35.08a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM282.2 44a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM279.98 52.92a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM246.42 52.92a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM244.2 44a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM246.42 35.08a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0Z", 2, -1, 0, "ondes_1"),
            chemin(c, "M289.69 29.92a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM293.2 44a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM289.69 58.08a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM236.71 58.08a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM233.2 44a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0ZM236.71 29.92a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0Z", 2, -1, 0, "ondes_2"),
            groupe("balise", 0, 0, 0, 266, 44, 1, 1,
                chemin(c, "M255.5 44a10.5 10.5 0 1 0 21 0a10.5 10.5 0 1 0 -21 0Z", 7, 1, 3.2, ""),
                chemin(c, "M262.1 42.4H269.9A1.6 1.6 0 0 1 271.5 44V44A1.6 1.6 0 0 1 269.9 45.6H262.1A1.6 1.6 0 0 1 260.5 44V44A1.6 1.6 0 0 1 262.1 42.4Z", 1, -1, 0, "")));
    }

    private static Group serveur_injoignable(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M58 92H84A18 18 0 0 1 102 110V178A18 18 0 0 1 84 196H58A18 18 0 0 1 40 178V110A18 18 0 0 1 58 92Z", 4, -1, 0, ""),
            chemin(c, "M58 104H84A9 9 0 0 1 93 113V159A9 9 0 0 1 84 168H58A9 9 0 0 1 49 159V113A9 9 0 0 1 58 104Z", 3, -1, 0, ""),
            chemin(c, "M65 178H77A3 3 0 0 1 80 181V181A3 3 0 0 1 77 184H65A3 3 0 0 1 62 181V181A3 3 0 0 1 65 178Z", 3, -1, 0, ""),
            chemin(c, "M67.6 84a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM71.66 72.2a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM77.78 61.31a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM85.77 51.72a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM95.31 43.67a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM106.04 37.28a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM117.6 32.56a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM129.72 29.52a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM142.14 28.19a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM154.62 28.66a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "trace"),
            chemin(c, "M166.61 32.06a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", -1, 2, 3.4, "fin"),
            chemin(c, "M196 52H244A20 20 0 0 1 264 72V176A20 20 0 0 1 244 196H196A20 20 0 0 1 176 176V72A20 20 0 0 1 196 52Z", 1, -1, 0, ""),
            chemin(c, "M195 70H229A3 3 0 0 1 232 73V73A3 3 0 0 1 229 76H195A3 3 0 0 1 192 73V73A3 3 0 0 1 195 70Z", 3, -1, 0, ""),
            chemin(c, "M195 82H213A3 3 0 0 1 216 85V85A3 3 0 0 1 213 88H195A3 3 0 0 1 192 85V85A3 3 0 0 1 195 82Z", 3, -1, 0, ""),
            chemin(c, "M177.5 100H262.5A1.5 1.5 0 0 1 264 101.5V101.5A1.5 1.5 0 0 1 262.5 103H177.5A1.5 1.5 0 0 1 176 101.5V101.5A1.5 1.5 0 0 1 177.5 100Z", 0, -1, 0, ""),
            chemin(c, "M195 112H229A3 3 0 0 1 232 115V115A3 3 0 0 1 229 118H195A3 3 0 0 1 192 115V115A3 3 0 0 1 195 112Z", 3, -1, 0, ""),
            chemin(c, "M195 124H213A3 3 0 0 1 216 127V127A3 3 0 0 1 213 130H195A3 3 0 0 1 192 127V127A3 3 0 0 1 195 124Z", 3, -1, 0, ""),
            chemin(c, "M177.5 142H262.5A1.5 1.5 0 0 1 264 143.5V143.5A1.5 1.5 0 0 1 262.5 145H177.5A1.5 1.5 0 0 1 176 143.5V143.5A1.5 1.5 0 0 1 177.5 142Z", 0, -1, 0, ""),
            chemin(c, "M195 154H229A3 3 0 0 1 232 157V157A3 3 0 0 1 229 160H195A3 3 0 0 1 192 157V157A3 3 0 0 1 195 154Z", 3, -1, 0, ""),
            chemin(c, "M195 166H213A3 3 0 0 1 216 169V169A3 3 0 0 1 213 172H195A3 3 0 0 1 192 169V169A3 3 0 0 1 195 166Z", 3, -1, 0, ""),
            chemin(c, "M188.5 194H197.5A4.5 4.5 0 0 1 202 198.5V198.5A4.5 4.5 0 0 1 197.5 203H188.5A4.5 4.5 0 0 1 184 198.5V198.5A4.5 4.5 0 0 1 188.5 194Z", 1, -1, 0, ""),
            chemin(c, "M242.5 194H251.5A4.5 4.5 0 0 1 256 198.5V198.5A4.5 4.5 0 0 1 251.5 203H242.5A4.5 4.5 0 0 1 238 198.5V198.5A4.5 4.5 0 0 1 242.5 194Z", 1, -1, 0, ""),
            groupe("etiquette", 0, 0, 8, 258, 66, 1, 1,
                chemin(c, "M258 66L268 84", -1, 3, 3, ""),
                chemin(c, "M260 84H282A12 12 0 0 1 294 96V120A22 22 0 0 1 272 142H260A12 12 0 0 1 248 130V96A12 12 0 0 1 260 84Z", 6, 1, 3, ""),
                chemin(c, "M265 100H265A3 3 0 0 1 268 103V123A3 3 0 0 1 265 126H265A3 3 0 0 1 262 123V103A3 3 0 0 1 265 100Z", 1, -1, 0, ""),
                chemin(c, "M277 100H277A3 3 0 0 1 280 103V123A3 3 0 0 1 277 126H277A3 3 0 0 1 274 123V103A3 3 0 0 1 277 100Z", 1, -1, 0, "")));
    }

    private static Group synchro_en_attente(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M86 30H138A24 24 0 0 1 162 54V178A24 24 0 0 1 138 202H86A24 24 0 0 1 62 178V54A24 24 0 0 1 86 30Z", 1, -1, 0, ""),
            chemin(c, "M86 44H138A15 15 0 0 1 153 59V175A15 15 0 0 1 138 190H86A15 15 0 0 1 71 175V59A15 15 0 0 1 86 44Z", 3, -1, 0, ""),
            chemin(c, "M100.5 35H123.5A2.5 2.5 0 0 1 126 37.5V37.5A2.5 2.5 0 0 1 123.5 40H100.5A2.5 2.5 0 0 1 98 37.5V37.5A2.5 2.5 0 0 1 100.5 35Z", 0, -1, 0, ""),
            groupe("saisie_1", 0, 0, 0, 0, 0, 1, 1,
                chemin(c, "M90 54H134A11 11 0 0 1 145 65V79A11 11 0 0 1 134 90H90A11 11 0 0 1 79 79V65A11 11 0 0 1 90 54Z", 7, -1, 0, ""),
                chemin(c, "M91 64H119A3 3 0 0 1 122 67V67A3 3 0 0 1 119 70H91A3 3 0 0 1 88 67V67A3 3 0 0 1 91 64Z", 1, -1, 0, ""),
                chemin(c, "M91 75H105A3 3 0 0 1 108 78V78A3 3 0 0 1 105 81H91A3 3 0 0 1 88 78V78A3 3 0 0 1 91 75Z", 1, -1, 0, "")),
            groupe("saisie_2", 0, 0, 0, 0, 0, 1, 1,
                chemin(c, "M90 98H134A11 11 0 0 1 145 109V123A11 11 0 0 1 134 134H90A11 11 0 0 1 79 123V109A11 11 0 0 1 90 98Z", 4, -1, 0, ""),
                chemin(c, "M91 108H119A3 3 0 0 1 122 111V111A3 3 0 0 1 119 114H91A3 3 0 0 1 88 111V111A3 3 0 0 1 91 108Z", 3, -1, 0, ""),
                chemin(c, "M91 119H105A3 3 0 0 1 108 122V122A3 3 0 0 1 105 125H91A3 3 0 0 1 88 122V122A3 3 0 0 1 91 119Z", 3, -1, 0, "")),
            groupe("saisie_3", 0, 0, 0, 0, 0, 1, 1,
                chemin(c, "M90 142H134A11 11 0 0 1 145 153V167A11 11 0 0 1 134 178H90A11 11 0 0 1 79 167V153A11 11 0 0 1 90 142Z", 0, -1, 0, ""),
                chemin(c, "M91 152H119A3 3 0 0 1 122 155V155A3 3 0 0 1 119 158H91A3 3 0 0 1 88 155V155A3 3 0 0 1 91 152Z", 1, -1, 0, ""),
                chemin(c, "M91 163H105A3 3 0 0 1 108 166V166A3 3 0 0 1 105 169H91A3 3 0 0 1 88 166V166A3 3 0 0 1 91 163Z", 1, -1, 0, "")),
            chemin(c, "M215 84H279A19 19 0 0 1 298 103V103A19 19 0 0 1 279 122H215A19 19 0 0 1 196 103V103A19 19 0 0 1 215 84Z", 3, -1, 0, ""),
            chemin(c, "M206 86a22 22 0 1 0 44 0a22 22 0 1 0 -44 0Z", 3, -1, 0, ""),
            chemin(c, "M231 76a27 27 0 1 0 54 0a27 27 0 1 0 -54 0Z", 3, -1, 0, ""),
            chemin(c, "M267 92a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 3, -1, 0, ""),
            chemin(c, "M239 92a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
            groupe("aiguille", 0, 0, 0, 254, 92, 1, 1,
                chemin(c, "M254 92L254 82.5", -1, 3, 3.4, "")),
            chemin(c, "M254 92L260 95", -1, 3, 3.4, ""),
            chemin(c, "M166.6 156a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_1"),
            chemin(c, "M179.04 154.97a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_2"),
            chemin(c, "M191.02 151.49a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_3"),
            chemin(c, "M201.73 145.12a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_4"),
            chemin(c, "M210.26 136.05a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_5"),
            chemin(c, "M216.19 125.07a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "flux_6"));
    }

    private static Group liste_vide(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M32 196H144A4 4 0 0 1 148 200V200A4 4 0 0 1 144 204H32A4 4 0 0 1 28 200V200A4 4 0 0 1 32 196Z", 3, -1, 0, ""),
            groupe("calendrier", 0, 0, 4, 204, 128, 1, 1,
                chemin(c, "M148 58H260A22 22 0 0 1 282 80V150A48 48 0 0 1 234 198H148A22 22 0 0 1 126 176V80A22 22 0 0 1 148 58Z", 3, -1, 0, ""),
                chemin(c, "M148 58H260A22 22 0 0 1 282 80V96A0 0 0 0 1 282 96H126A0 0 0 0 1 126 96V80A22 22 0 0 1 148 58Z", 4, -1, 0, ""),
                chemin(c, "M163.5 44H163.5A5.5 5.5 0 0 1 169 49.5V66.5A5.5 5.5 0 0 1 163.5 72H163.5A5.5 5.5 0 0 1 158 66.5V49.5A5.5 5.5 0 0 1 163.5 44Z", 1, -1, 0, ""),
                chemin(c, "M245.5 44H245.5A5.5 5.5 0 0 1 251 49.5V66.5A5.5 5.5 0 0 1 245.5 72H245.5A5.5 5.5 0 0 1 240 66.5V49.5A5.5 5.5 0 0 1 245.5 44Z", 1, -1, 0, ""),
                chemin(c, "M146.6 118a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM173.6 118a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM200.6 118a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM227.6 118a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM254.6 118a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM146.6 142a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM173.6 142a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM227.6 142a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM254.6 142a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM146.6 166a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM173.6 166a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM200.6 166a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM227.6 166a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM254.6 166a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 1, -1, 0, ""),
                groupe("jour", 0, 0, 0, 204, 142, 1, 1,
                    chemin(c, "M191 142a13 13 0 1 0 26 0a13 13 0 1 0 -26 0Z", 7, 1, 3.2, ""))),
            groupe("vehicule_repos", 30, 196, 0, 0, 0, 0.62, 0.62,
                groupe("vehicule", 0, 0, 0, 0, 0, 1, 1,
                    chemin(c, "M10 -46H126A10 10 0 0 1 136 -36V-26A10 10 0 0 1 126 -16H10A10 10 0 0 1 0 -26V-36A10 10 0 0 1 10 -46Z", 4, -1, 0, ""),
                    chemin(c, "M64 -40V-68Q64 -78 74 -78H98Q106 -78 111 -71L128 -46V-40Z", 4, -1, 0, ""),
                    chemin(c, "M74 -50V-65Q74 -70 79 -70H97Q101 -70 104 -66L115 -50Z", 3, -1, 0, ""),
                    chemin(c, "M130.5 -40H134.5A3.5 3.5 0 0 1 138 -36.5V-36.5A3.5 3.5 0 0 1 134.5 -33H130.5A3.5 3.5 0 0 1 127 -36.5V-36.5A3.5 3.5 0 0 1 130.5 -40Z", 3, -1, 0, ""),
                    chemin(c, "M10.5 -36H49.5A2.5 2.5 0 0 1 52 -33.5V-33.5A2.5 2.5 0 0 1 49.5 -31H10.5A2.5 2.5 0 0 1 8 -33.5V-33.5A2.5 2.5 0 0 1 10.5 -36Z", 3, -1, 0, ""),
                    chemin(c, "M15 -15a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
                    chemin(c, "M24.5 -15a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 3, -1, 0, ""),
                    chemin(c, "M91 -15a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
                    chemin(c, "M100.5 -15a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 3, -1, 0, ""))));
    }

    private static Group aucun_message(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M206 50H250A34 34 0 0 1 284 84V124A6 6 0 0 1 278 130H206A34 34 0 0 1 172 96V84A34 34 0 0 1 206 50Z", 6, -1, 0, ""),
            chemin(c, "M268.6 140a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM267.88 152.44a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM263.79 164.21a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM256.56 174.35a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM246.72 181.98a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "trace"),
            chemin(c, "M231.83 185.88a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", -1, 2, 3.4, ""),
            chemin(c, "M84 96H172A44 44 0 0 1 216 140V158A44 44 0 0 1 172 202H46A6 6 0 0 1 40 196V140A44 44 0 0 1 84 96Z", 4, -1, 0, ""),
            chemin(c, "M87 149a9 9 0 1 0 18 0a9 9 0 1 0 -18 0Z", 3, -1, 0, "point_1"),
            chemin(c, "M119 149a9 9 0 1 0 18 0a9 9 0 1 0 -18 0Z", 3, -1, 0, "point_2"),
            chemin(c, "M151 149a9 9 0 1 0 18 0a9 9 0 1 0 -18 0Z", 3, -1, 0, "point_3"));
    }

    private static Group recherche_vide(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M34 158C92 148 122 194 196 178S268 136 288 138", -1, 3, 13, ""),
            chemin(c, "M118 58C126 108 110 160 122 206", -1, 3, 13, ""),
            chemin(c, "M168 108a42 42 0 1 0 84 0a42 42 0 1 0 -84 0Z", 3, -1, 0, ""),
            chemin(c, "M63.26 134.49a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM72.58 142.76a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM83.79 148.19a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM96.01 150.72a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM108.49 150.65a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM120.76 148.36a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM132.49 144.07a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM143.33 137.87a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM152.77 129.71a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM159.9 119.5a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM166.55 108.99a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM177.09 102.56a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM189.46 102.27a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 5, -1, 0, "trace"),
            chemin(c, "M205.5 116a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", -1, 5, 3.4, "fin"),
            chemin(c, "M240 140L272 172", -1, 1, 20, ""),
            chemin(c, "M168 108a42 42 0 1 0 84 0a42 42 0 1 0 -84 0Z", -1, 1, 12, ""),
            chemin(c, "M62 128C55 119 46 111 46 100A16 16 0 1 1 78 100C78 111 69 119 62 128Z", 6, 1, 3, ""),
            chemin(c, "M56.5 100a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 1, -1, 0, ""));
    }

    private static Group erreur_inattendue(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M35 196H277A5 5 0 0 1 282 201V201A5 5 0 0 1 277 206H35A5 5 0 0 1 30 201V201A5 5 0 0 1 35 196Z", 3, -1, 0, ""),
            groupe("vehicule", 0, 0, -4, 210, 181, 1, 1,
                chemin(c, "M114 150H230A10 10 0 0 1 240 160V170A10 10 0 0 1 230 180H114A10 10 0 0 1 104 170V160A10 10 0 0 1 114 150Z", 4, -1, 0, ""),
                chemin(c, "M168 156V128Q168 118 178 118H202Q210 118 215 125L232 150V156Z", 4, -1, 0, ""),
                chemin(c, "M178 146V131Q178 126 183 126H201Q205 126 208 130L219 146Z", 3, -1, 0, ""),
                chemin(c, "M234.5 156H238.5A3.5 3.5 0 0 1 242 159.5V159.5A3.5 3.5 0 0 1 238.5 163H234.5A3.5 3.5 0 0 1 231 159.5V159.5A3.5 3.5 0 0 1 234.5 156Z", 3, -1, 0, ""),
                chemin(c, "M114.5 160H153.5A2.5 2.5 0 0 1 156 162.5V162.5A2.5 2.5 0 0 1 153.5 165H114.5A2.5 2.5 0 0 1 112 162.5V162.5A2.5 2.5 0 0 1 114.5 160Z", 3, -1, 0, ""),
                chemin(c, "M126 174H142A10 10 0 0 1 152 184V186A10 10 0 0 1 142 196H126A10 10 0 0 1 116 186V184A10 10 0 0 1 126 174Z", 1, -1, 0, ""),
                chemin(c, "M130.5 182H137.5A3.5 3.5 0 0 1 141 185.5V185.5A3.5 3.5 0 0 1 137.5 189H130.5A3.5 3.5 0 0 1 127 185.5V185.5A3.5 3.5 0 0 1 130.5 182Z", 3, -1, 0, ""),
                chemin(c, "M195 181a15 15 0 1 0 30 0a15 15 0 1 0 -30 0Z", 1, -1, 0, ""),
                chemin(c, "M204.5 181a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0Z", 3, -1, 0, "")),
            groupe("triangle", 0, 0, 0, 60, 196, 1, 1,
                chemin(c, "M60 120L88 170H32Z", 6, 1, 4.4, ""),
                chemin(c, "M60 140L70 158H50Z", 1, -1, 0, ""),
                chemin(c, "M46 170L40 196", -1, 1, 4.4, ""),
                chemin(c, "M74 170L80 196", -1, 1, 4.4, "")),
            groupe("secours", 0, 0, 0, 272, 174, 1, 1,
                chemin(c, "M251 174a21 21 0 1 0 42 0a21 21 0 1 0 -42 0Z", 1, -1, 0, ""),
                chemin(c, "M264 174a8 8 0 1 0 16 0a8 8 0 1 0 -16 0Z", 3, -1, 0, "")));
    }

    private static Group acces_refuse(Color[] c) {
        return new Group(
            chemin(c, "M44 40H276A28 28 0 0 1 304 68V152A72 72 0 0 1 232 224H44A28 28 0 0 1 16 196V68A28 28 0 0 1 44 40Z", 0, -1, 0, "socle"),
            chemin(c, "M35 196H281A5 5 0 0 1 286 201V201A5 5 0 0 1 281 206H35A5 5 0 0 1 30 201V201A5 5 0 0 1 35 196Z", 3, -1, 0, ""),
            chemin(c, "M66 96H90A14 14 0 0 1 104 110V192A4 4 0 0 1 100 196H56A4 4 0 0 1 52 192V110A14 14 0 0 1 66 96Z", 4, -1, 0, ""),
            chemin(c, "M53 88H103A7 7 0 0 1 110 95V95A7 7 0 0 1 103 102H53A7 7 0 0 1 46 95V95A7 7 0 0 1 53 88Z", 1, -1, 0, ""),
            chemin(c, "M65 150H91A3 3 0 0 1 94 153V153A3 3 0 0 1 91 156H65A3 3 0 0 1 62 153V153A3 3 0 0 1 65 150Z", 3, -1, 0, ""),
            chemin(c, "M65 162H79A3 3 0 0 1 82 165V165A3 3 0 0 1 79 168H65A3 3 0 0 1 62 165V165A3 3 0 0 1 65 162Z", 3, -1, 0, ""),
            chemin(c, "M184 150V116A12 12 0 0 1 208 116V150", -1, 1, 6, ""),
            chemin(c, "M101 112H287A9 9 0 0 1 296 121V121A9 9 0 0 1 287 130H101A9 9 0 0 1 92 121V121A9 9 0 0 1 101 112Z", 1, -1, 0, ""),
            chemin(c, "M126 112H150A0 0 0 0 1 150 112V130A0 0 0 0 1 150 130H126A0 0 0 0 1 126 130V112A0 0 0 0 1 126 112Z", 3, -1, 0, ""),
            chemin(c, "M174 112H198A0 0 0 0 1 198 112V130A0 0 0 0 1 198 130H174A0 0 0 0 1 174 130V112A0 0 0 0 1 174 112Z", 3, -1, 0, ""),
            chemin(c, "M222 112H246A0 0 0 0 1 246 112V130A0 0 0 0 1 246 130H222A0 0 0 0 1 222 130V112A0 0 0 0 1 222 112Z", 3, -1, 0, ""),
            chemin(c, "M95 121a5 5 0 1 0 10 0a5 5 0 1 0 -10 0Z", 3, -1, 0, ""),
            groupe("cadenas", 0, 0, 0, 196, 121, 1, 1,
                chemin(c, "M186 140H206A12 12 0 0 1 218 152V166A12 12 0 0 1 206 178H186A12 12 0 0 1 174 166V152A12 12 0 0 1 186 140Z", 6, 1, 3, ""),
                chemin(c, "M191.2 155a4.8 4.8 0 1 0 9.6 0a4.8 4.8 0 1 0 -9.6 0Z", 1, -1, 0, ""),
                chemin(c, "M196 156H196A2 2 0 0 1 198 158V166A2 2 0 0 1 196 168H196A2 2 0 0 1 194 166V158A2 2 0 0 1 196 156Z", 1, -1, 0, "")),
            chemin(c, "M280.6 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM268.1 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM255.6 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0ZM243.1 184a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0Z", 2, -1, 0, "trace"),
            chemin(c, "M225.5 184a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", -1, 2, 3.4, ""));
    }

    private static Timeline anime_hors_ligne(Group illu) {
        Timeline t = new Timeline();
        piste(t, illu, "ondes_1", "alpha", new double[]{0, 0.22, 80, 0.22, 120, 0.3419, 160, 0.7567, 200, 0.9047, 240, 0.9714, 280, 0.9972, 320, 0.9912, 360, 0.8781, 400, 0.6831, 440, 0.5515, 480, 0.4633, 520, 0.3997, 560, 0.352, 600, 0.3153, 640, 0.287, 680, 0.2651, 720, 0.2486, 760, 0.2365, 800, 0.228, 840, 0.2228, 880, 0.2203, 920, 0.22, 2400, 0.22});
        piste(t, illu, "ondes_2", "alpha", new double[]{0, 0.22, 320, 0.22, 360, 0.61, 400, 0.8458, 440, 0.9447, 480, 0.9882, 520, 1.0, 560, 0.9555, 600, 0.775, 640, 0.61, 680, 0.5035, 720, 0.4291, 760, 0.3742, 800, 0.3324, 840, 0.3002, 880, 0.2753, 920, 0.2563, 960, 0.242, 1000, 0.2318, 1040, 0.225, 1080, 0.2212, 1120, 0.22, 2400, 0.22});
        piste(t, illu, "balise", "echelle", new double[]{0, 1.0, 40, 1.0319, 80, 1.0834, 120, 1.1235, 160, 1.1471, 200, 1.1581, 240, 1.1619, 280, 1.1624, 320, 1.1617, 360, 1.161, 400, 1.1604, 440, 1.1601, 480, 1.16, 520, 1.1501, 560, 1.102, 600, 1.0544, 640, 1.0228, 680, 1.0062, 720, 0.9994, 760, 0.9976, 800, 0.9979, 840, 0.9987, 880, 0.9993, 920, 0.9997, 960, 0.9999, 1000, 1.0, 2400, 1.0});
        return t;
    }

    private static Timeline anime_synchro_en_attente(Group illu) {
        Timeline t = new Timeline();
        piste(t, illu, "saisie_1", "translationY", new double[]{0, 0.0, 40, -0.8256, 80, -2.4257, 120, -4.011, 160, -5.2651, 200, -6.1282, 240, -6.6561, 280, -6.9401, 320, -7.0673, 360, -7.105, 400, -7.0987, 440, -7.0759, 480, -7.0511, 520, -7.0306, 560, -7.016, 600, -7.0069, 640, -7.0017, 680, -6.9993, 720, -6.9985, 760, -6.9984, 800, -6.9988, 840, -6.9991, 880, -6.9995, 920, -6.7594, 960, -5.4076, 1000, -3.7519, 1040, -2.3128, 1080, -1.2564, 1120, -0.5715, 1160, -0.1772, 1200, 0.0186, 1240, 0.094, 1280, 0.1052, 1320, 0.0882, 1360, 0.0632, 1400, 0.0401, 1440, 0.0226, 1480, 0.0108, 1520, 0.0039, 1560, 0.0003, 1600, -0.0013, 1640, -0.0016, 1680, -0.0014, 1720, -0.0011, 1760, -0.0007, 1800, -0.0004, 1840, -0.0002, 1880, -0.0001, 1920, -0.0, 2800, 0.0});
        piste(t, illu, "aiguille", "rotation", new double[]{0, 0.0, 40, 0.6648, 80, 2.9052, 120, 7.1845, 160, 14.1042, 200, 24.3535, 240, 38.4606, 280, 56.25, 320, 76.4316, 360, 97.128, 400, 116.9003, 440, 135.0959, 480, 151.5925, 520, 166.5006, 560, 180.0, 600, 192.2731, 640, 203.4826, 680, 213.767, 720, 223.2423, 760, 232.0052, 800, 240.1364, 840, 247.7041, 880, 254.7655, 920, 261.3698, 960, 267.5588, 1000, 273.369, 1040, 278.8317, 1080, 283.9747, 1120, 288.8221, 1160, 293.3954, 1200, 297.7138, 1240, 301.7942, 1280, 305.6519, 1320, 309.3007, 1360, 312.753, 1400, 316.0201, 1440, 319.1123, 1480, 322.0388, 1520, 324.8085, 1560, 327.429, 1600, 329.9077, 1640, 332.2513, 1680, 334.4659, 1720, 336.5574, 1760, 338.5311, 1800, 340.3918, 1840, 342.1444, 1880, 343.793, 1920, 345.3419, 1960, 346.7947, 2000, 348.155, 2040, 349.4262, 2080, 350.6115, 2120, 351.7138, 2160, 352.736, 2200, 353.6806, 2240, 354.5503, 2280, 355.3475, 2320, 356.0743, 2360, 356.7329, 2400, 357.3255, 2440, 357.8538, 2480, 358.3198, 2520, 358.7253, 2560, 359.0718, 2600, 359.3611, 2640, 359.5947, 2680, 359.774, 2720, 359.9004, 2760, 359.9753, 2800, 360.0});
        piste(t, illu, "flux_1", "alpha", new double[]{0, 0.22, 80, 0.22, 120, 0.4193, 160, 0.827, 200, 0.9524, 240, 0.9956, 280, 0.9801, 320, 0.7467, 360, 0.5441, 400, 0.4291, 440, 0.355, 480, 0.3043, 520, 0.2693, 560, 0.2457, 600, 0.2306, 640, 0.2225, 680, 0.22, 2800, 0.22});
        piste(t, illu, "flux_2", "alpha", new double[]{0, 0.22, 240, 0.22, 280, 0.4193, 320, 0.827, 360, 0.9524, 400, 0.9956, 440, 0.9801, 480, 0.7467, 520, 0.5441, 560, 0.4291, 600, 0.355, 640, 0.3043, 680, 0.2693, 720, 0.2457, 760, 0.2306, 800, 0.2225, 840, 0.22, 2800, 0.22});
        piste(t, illu, "flux_3", "alpha", new double[]{0, 0.22, 400, 0.22, 440, 0.4193, 480, 0.827, 520, 0.9524, 560, 0.9956, 600, 0.9801, 640, 0.7467, 680, 0.5441, 720, 0.4291, 760, 0.355, 800, 0.3043, 840, 0.2693, 880, 0.2457, 920, 0.2306, 960, 0.2225, 1000, 0.22, 2800, 0.22});
        piste(t, illu, "flux_4", "alpha", new double[]{0, 0.22, 560, 0.22, 600, 0.4193, 640, 0.827, 680, 0.9524, 720, 0.9956, 760, 0.9801, 800, 0.7467, 840, 0.5441, 880, 0.4291, 920, 0.355, 960, 0.3043, 1000, 0.2693, 1040, 0.2457, 1080, 0.2306, 1120, 0.2225, 1160, 0.22, 2800, 0.22});
        piste(t, illu, "flux_5", "alpha", new double[]{0, 0.22, 720, 0.22, 760, 0.4193, 800, 0.827, 840, 0.9524, 880, 0.9956, 920, 0.9801, 960, 0.7467, 1000, 0.5441, 1040, 0.4291, 1080, 0.355, 1120, 0.3043, 1160, 0.2693, 1200, 0.2457, 1240, 0.2306, 1280, 0.2225, 1320, 0.22, 2800, 0.22});
        piste(t, illu, "flux_6", "alpha", new double[]{0, 0.22, 880, 0.22, 920, 0.4193, 960, 0.827, 1000, 0.9524, 1040, 0.9956, 1080, 0.9801, 1120, 0.7467, 1160, 0.5441, 1200, 0.4291, 1240, 0.355, 1280, 0.3043, 1320, 0.2693, 1360, 0.2457, 1400, 0.2306, 1440, 0.2225, 1480, 0.22, 2800, 0.22});
        return t;
    }

}
