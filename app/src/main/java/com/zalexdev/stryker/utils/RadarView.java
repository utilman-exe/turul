package com.zalexdev.stryker.utils;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.List;

/**
 * Operator HUD radar: concentric rings + a continuously rotating sweep, plotting the
 * actual networks found nearby. Each blip is placed by signal strength — the stronger
 * the signal, the closer to the centre — at a stable bearing per network, so the dots
 * read as a real proximity map rather than decoration. Monochrome; an "alert" blip
 * (open network) draws in the critical signal colour. Feed it with {@link #setNetworks(List)}.
 */
public class RadarView extends View {

    /** One network on the radar. */
    public static final class Blip {
        /** 0 = at the centre (strongest), 1 = at the outer ring (weakest). */
        public final float radiusFrac;
        /** Bearing in degrees; keep it stable per network so blips don't jump between scans. */
        public final float angleDeg;
        /** True for an open network (drawn in the critical colour). */
        public final boolean alert;

        public Blip(float radiusFrac, float angleDeg, boolean alert) {
            this.radiusFrac = Math.max(0f, Math.min(1f, radiusFrac));
            this.angleDeg = angleDeg;
            this.alert = alert;
        }

        /**
         * Build a blip from a signal reading: {@code nearDbm} maps to the centre,
         * {@code farDbm} to the outer ring, with a stable bearing derived from {@code key}.
         */
        public static Blip fromSignal(int rssi, int nearDbm, int farDbm, String key, boolean alert) {
            float span = (float) (nearDbm - farDbm); // positive
            float frac = span == 0f ? 0f : (nearDbm - rssi) / span; // 0 near .. 1 far
            if (frac < 0f) frac = 0f; else if (frac > 1f) frac = 1f;
            float radiusFrac = 0.1f + frac * 0.85f;
            float angle = (key == null ? 0 : (key.hashCode() & 0x7fffffff)) % 360;
            return new Blip(radiusFrac, angle, alert);
        }
    }

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint alert = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint sweep;
    private float angle = 0f;

    private float[] bx = new float[0], by = new float[0], bsize = new float[0];
    private boolean[] ba = new boolean[0];

    public RadarView(Context c) { this(c, null); }
    public RadarView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(dp(1));
        ring.setColor(0x24FFFFFF);
        line.setStrokeWidth(dp(1.4f));
        line.setColor(0xCCFFFFFF);
        blip.setColor(0xFFFFFFFF);
        alert.setColor(0xFFFF5A5A);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    /** Clear all blips (e.g. before a scan has run). */
    public void clear() {
        bx = new float[0]; by = new float[0]; bsize = new float[0]; ba = new boolean[0];
        invalidate();
    }

    /** Plot the given networks, nearest (strongest) toward the centre. */
    public void setNetworks(@Nullable List<Blip> nets) {
        if (nets == null || nets.isEmpty()) { clear(); return; }
        int n = Math.min(nets.size(), 18);
        bx = new float[n]; by = new float[n]; bsize = new float[n]; ba = new boolean[n];
        for (int i = 0; i < n; i++) {
            Blip b = nets.get(i);
            double rad = Math.toRadians(b.angleDeg);
            bx[i] = (float) (Math.cos(rad) * b.radiusFrac);
            by[i] = (float) (Math.sin(rad) * b.radiusFrac);
            ba[i] = b.alert;
            // Stronger (smaller radiusFrac) reads a touch larger.
            bsize[i] = dp(2f) + (1f - b.radiusFrac) * dp(1.6f);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float rad = Math.min(w, h) / 2f - dp(2);
        if (sweep == null) {
            sweep = new Paint(Paint.ANTI_ALIAS_FLAG);
            sweep.setShader(new SweepGradient(cx, cy,
                    new int[]{0x00FFFFFF, 0x00FFFFFF, 0x33FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.72f, 0.97f, 1f}));
        }
        canvas.drawCircle(cx, cy, rad, ring);
        canvas.drawCircle(cx, cy, rad * 0.66f, ring);
        canvas.drawCircle(cx, cy, rad * 0.33f, ring);

        canvas.save();
        canvas.rotate(angle, cx, cy);
        canvas.drawCircle(cx, cy, rad, sweep);
        canvas.drawLine(cx, cy, cx, cy - rad, line);
        canvas.restore();

        for (int i = 0; i < bx.length; i++) {
            float x = cx + bx[i] * rad, y = cy + by[i] * rad;
            canvas.drawCircle(x, y, bsize[i], ba[i] ? alert : blip);
        }

        angle += 1.6f;
        if (angle >= 360f) angle -= 360f;
        postInvalidateOnAnimation();
    }
}
