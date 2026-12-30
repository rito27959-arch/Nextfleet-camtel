import cm.camtel.nextfleet.designsystem.illustrations.NfIllustrations;
import cm.camtel.nextfleet.designsystem.illustrations.NfIllustrations.Etat;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/** Rend chaque illustration JavaFX à 640 × 480 et la compare au PNG @2x issu du SVG ; capture des images d'animation. */
public class RenduJavaFX extends Application {
    static File sortie;
    static File png;

    public static void main(String[] a) {
        sortie = new File(a[0]);
        png = new File(a[1]);
        sortie.mkdirs();
        launch(a);
    }

    @Override
    public void start(Stage stage) throws Exception {
        int echecs = 0;
        double pire = 0;
        for (boolean sombre : new boolean[]{false, true}) {
            for (Etat e : Etat.values()) {
                Group g = NfIllustrations.creer(e, sombre, 640);
                BufferedImage img = rendre(g, sombre);
                ImageIO.write(img, "png", new File(sortie, e.id + (sombre ? "-sombre" : "-clair") + ".png"));
                BufferedImage ref = ImageIO.read(new File(png, (sombre ? "sombre/" : "clair/") + e.id + "@2x.png"));
                double ecart = ecart(img, ref, sombre);
                pire = Math.max(pire, ecart);
                if (ecart > 0.01) { echecs++; System.out.println("ÉCART " + e.id + " " + ecart); }
            }
        }
        System.out.printf("JavaFX : 16 rendus, pire écart avec le PNG = %.4f %% des pixels%n", pire * 100);

        // animation : images à différents instants (Timeline.jumpTo)
        for (Etat e : new Etat[]{Etat.HORS_LIGNE, Etat.SYNCHRO_EN_ATTENTE}) {
            Group g = NfIllustrations.creer(e, false, 320);
            Group interne = (Group) g.getChildren().get(0);
            Animation an = NfIllustrations.animer(interne, e);
            if (an == null) { System.out.println("ÉCHEC : pas d'animation pour " + e.id); echecs++; continue; }
            Timeline t = (Timeline) an;
            new Scene(new Group(g));
            double total = t.getCycleDuration().toMillis();
            for (int i = 0; i < 8; i++) {
                double ms = total * i / 8;
                t.playFrom(Duration.millis(ms));
                t.pause();
                t.jumpTo(Duration.millis(ms));
                BufferedImage img = rendre(g, false);
                ImageIO.write(img, "png", new File(sortie, "anim-" + e.id + "-" + i + ".png"));
            }
            t.stop();
            NfIllustrations.reinitialiser(g);
            System.out.println("Animation " + e.id + " : cycle " + total + " ms, " + t.getKeyFrames().size() + " images clés");
        }
        NfIllustrations.reduireAnimations = true;
        if (NfIllustrations.animer(NfIllustrations.creer(Etat.HORS_LIGNE, false), Etat.HORS_LIGNE) != null) {
            System.out.println("ÉCHEC : animation non coupée quand reduireAnimations = true"); echecs++;
        } else System.out.println("Animations réduites : animer() renvoie null, image fixe affichée");
        System.out.println(echecs == 0 ? "OK" : "ÉCHECS " + echecs);
        Platform.exit();
        if (echecs > 0) System.exit(1);
    }

    static BufferedImage rendre(Group g, boolean sombre) {
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.web(sombre ? "#17120E" : "#FBF4E8"));
        sp.setViewport(new javafx.geometry.Rectangle2D(0, 0, g.getBoundsInParent().getMaxX() > 400 ? 640 : 320,
                g.getBoundsInParent().getMaxX() > 400 ? 480 : 240));
        WritableImage w = g.snapshot(sp, null);
        return SwingFXUtils.fromFXImage(w, null);
    }

    /** Part des pixels dont l'écart dépasse 48/255 après composition des deux images sur le même fond. */
    static double ecart(BufferedImage a, BufferedImage b, boolean sombre) {
        int fond = sombre ? 0x17120E : 0xFBF4E8;
        int n = 0, tot = a.getWidth() * a.getHeight();
        for (int y = 0; y < a.getHeight(); y++)
            for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getRGB(x, y), q = sur(b.getRGB(x, y), fond);
                int d = Math.max(Math.abs(((p >> 16) & 255) - ((q >> 16) & 255)),
                        Math.max(Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)), Math.abs((p & 255) - (q & 255))));
                if (d > 48) n++;
            }
        return n / (double) tot;
    }

    static int sur(int argb, int fond) {
        double al = ((argb >>> 24) & 255) / 255.0;
        int r = (int) Math.round(((argb >> 16) & 255) * al + ((fond >> 16) & 255) * (1 - al));
        int g = (int) Math.round(((argb >> 8) & 255) * al + ((fond >> 8) & 255) * (1 - al));
        int b = (int) Math.round((argb & 255) * al + (fond & 255) * (1 - al));
        return (r << 16) | (g << 8) | b;
    }
}
