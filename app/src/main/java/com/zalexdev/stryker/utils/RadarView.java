package com.zalexdev.stryker.utils;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Operator HUD radar: concentric rings + a continuously rotating sweep, with a few blips.
 * Monochrome; a blip can be flagged "alert" (open network) to draw it in the critical signal color.
 * Purely decorative/live-feel — {@link #setBlips(int, int)} seeds how many dots and how many alerts.
 */
public class RadarView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint alert = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint sweep;
    private float angle = 0f;
    private int blips = 5;
    private int alerts = 1;
    private final Random rnd = new Random(42);
    private float[] bx = new float[0], by = new float[0];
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
        seed();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    public void setBlips(int count, int alertCount) {
        this.blips = Math.max(0, Math.min(count, 12));
        this.alerts = Math.max(0, Math.min(alertCount, blips));
        seed();
        invalidate();
    }

    private void seed() {
        bx = new float[blips]; by = new float[blips]; ba = new boolean[blips];
        for (int i = 0; i < blips; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double r = 0.25 + rnd.nextDouble() * 0.7; // fraction of radius
            bx[i] = (float) (Math.cos(ang) * r);
            by[i] = (float) (Math.sin(ang) * r);
            ba[i] = i < alerts;
        }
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

        for (int i = 0; i < blips; i++) {
            float x = cx + bx[i] * rad, y = cy + by[i] * rad;
            canvas.drawCircle(x, y, dp(2.4f), ba[i] ? alert : blip);
        }

        angle += 1.6f;
        if (angle >= 360f) angle -= 360f;
        postInvalidateOnAnimation();
    }
}
