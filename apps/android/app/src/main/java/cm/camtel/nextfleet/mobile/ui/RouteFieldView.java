package cm.camtel.nextfleet.mobile.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Fond animé des bandeaux de marque (même dessin que RouteField sur le bureau) : itinéraires courbes discrets et
 * comètes lumineuses qui les parcourent. Purement décoratif, aucune donnée réelle. Fixe si les animations du système
 * sont désactivées ; le rendu s'arrête quand la vue est détachée.
 */
public final class RouteFieldView extends View {

    private final float[][] pts;
    private final float[] speed, phase;
    private final int[] color;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long start = System.nanoTime();
    private boolean running;

    public RouteFieldView(Context c, long seed, int count) {
        super(c);
        Random r = new Random(seed);
        int[] palette = {0xFF2BB3F3, 0xFF5CC8FF, 0xFF1F7AE0, Color.WHITE};
        pts = new float[count][8];
        speed = new float[count];
        phase = new float[count];
        color = new int[count];
        for (int i = 0; i < count; i++) {
            float[] p = pts[i];
            if (r.nextFloat() < 0.6f) { p[0] = -0.1f; p[1] = r.nextFloat(); p[6] = 1.1f; p[7] = r.nextFloat(); }
            else { p[0] = r.nextFloat(); p[1] = -0.1f; p[6] = r.nextFloat(); p[7] = 1.1f; }
            p[2] = r.nextFloat(); p[3] = r.nextFloat(); p[4] = r.nextFloat(); p[5] = r.nextFloat();
            speed[i] = 0.035f + r.nextFloat() * 0.06f;
            phase[i] = r.nextFloat();
            color[i] = palette[r.nextInt(palette.length)];
        }
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.BUTT);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = ValueAnimator.areAnimatorsEnabled();
        postInvalidateOnAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    private static float bez(float[] p, int o, float u) {
        float a = 1 - u;
        return a * a * a * p[o] + 3 * a * a * u * p[o + 2] + 3 * a * u * u * p[o + 4] + u * u * u * p[o + 6];
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float t = running ? (System.nanoTime() - start) / 1e9f : 4f;
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < pts.length; i++) {
            float[] p = pts[i];
            int base = color[i] & 0x00FFFFFF;
            line.setStrokeWidth(1.2f * d);
            line.setColor(0x1A000000 | base);
            float px = bez(p, 0, 0) * w, py = bez(p, 1, 0) * h;
            for (int k = 1; k <= 40; k++) {
                float u = k / 40f, x = bez(p, 0, u) * w, y = bez(p, 1, u) * h;
                c.drawLine(px, py, x, y, line);
                px = x; py = y;
            }
            float u = (phase[i] + t * speed[i]) % 1f, tail = 0.2f;
            int steps = 22;
            float qx = Float.NaN, qy = Float.NaN;
            for (int k = 0; k <= steps; k++) {
                float uu = u - tail + tail * k / steps;
                if (uu < 0) { qx = Float.NaN; continue; }
                float x = bez(p, 0, uu) * w, y = bez(p, 1, uu) * h;
                if (!Float.isNaN(qx)) {
                    float f = (float) k / steps;
                    line.setColor(((int) (190 * f * f) << 24) | base);
                    line.setStrokeWidth((1.2f + 2f * f) * d);
                    c.drawLine(qx, qy, x, y, line);
                }
                qx = x; qy = y;
            }
            float hx = bez(p, 0, u) * w, hy = bez(p, 1, u) * h, rr = 12 * d;
            dot.setShader(new RadialGradient(hx, hy, rr, 0x8C000000 | base, base, Shader.TileMode.CLAMP));
            c.drawCircle(hx, hy, rr, dot);
            dot.setShader(null);
            dot.setColor(Color.WHITE);
            c.drawCircle(hx, hy, 2.2f * d, dot);
        }
        if (running) postInvalidateOnAnimation();
    }
}
