package cm.camtel.nextfleet.desktop.ui;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;

/**
 * Seul motif décoratif de la direction (revue DA, §2.2) : la <b>trajectoire pointillée</b>, symbole du GPS éteint
 * hors mission. Un trajet d'exemple (aucune donnée réelle) relie un départ ○ à une arrivée ■ ; à l'ouverture, les
 * points se posent un à un. Couleurs par CSS ({@code .trajectoire}), aucune animation si elles sont réduites.
 */
public final class Trajectoire extends Pane {

    private final Polyline line = new Polyline();
    private final Circle start = new Circle(7);
    private final Rectangle end = new Rectangle(14, 14);
    private final double[] pts;

    /** @param pts points normalisés (x, y dans [0, 1]) du trajet décoratif */
    public Trajectoire(double... pts) {
        this.pts = pts;
        getStyleClass().add("trajectoire");
        line.getStyleClass().add("trajectoire-ligne");
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        start.getStyleClass().add("trajectoire-depart");
        end.getStyleClass().add("trajectoire-arrivee");
        getChildren().addAll(line, start, end);
        setMouseTransparent(true);
        setMinSize(0, 0);
        if (!Motion.isReduced()) {
            line.setStrokeDashOffset(60);
            line.setOpacity(0);
            Timeline t = new Timeline(new KeyFrame(Motion.EXTRA_LONG,
                    new KeyValue(line.strokeDashOffsetProperty(), 0, Motion.EASE_OUT),
                    new KeyValue(line.opacityProperty(), 1, Motion.EASE_OUT)));
            t.setDelay(Motion.BASE);
            t.play();
        }
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth(), h = getHeight();
        Double[] p = new Double[pts.length];
        for (int i = 0; i < pts.length; i += 2) {
            p[i] = pts[i] * w;
            p[i + 1] = pts[i + 1] * h;
        }
        line.getPoints().setAll(p);
        start.setCenterX(p[0]);
        start.setCenterY(p[1]);
        end.setX(p[p.length - 2] - 7);
        end.setY(p[p.length - 1] - 7);
    }
}
