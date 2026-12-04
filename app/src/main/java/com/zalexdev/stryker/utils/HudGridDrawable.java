package com.zalexdev.stryker.utils;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.zalexdev.stryker.R;

/**
 * Operator HUD background: solid {@code hud_base} with a faint repeating hairline grid.
 * A grid cannot be expressed as a pure-XML drawable, so this is applied in code via
 * {@link #apply(View)} on shell screen roots.
 */
public class HudGridDrawable extends Drawable {

    private final Paint bg = new Paint();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float cell;

    public HudGridDrawable(Context c) {
        bg.setColor(ContextCompat.getColor(c, R.color.hud_base));
        line.setColor(ContextCompat.getColor(c, R.color.hud_grid));
        line.setStrokeWidth(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1,
                c.getResources().getDisplayMetrics()));
        cell = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 26,
                c.getResources().getDisplayMetrics());
    }

    /** Convenience: set this drawable as the view's background. */
    public static void apply(View v) {
        v.setBackground(new HudGridDrawable(v.getContext()));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        android.graphics.Rect b = getBounds();
        canvas.drawRect(b, bg);
        for (float x = b.left; x <= b.right; x += cell) {
            canvas.drawLine(x, b.top, x, b.bottom, line);
        }
        for (float y = b.top; y <= b.bottom; y += cell) {
            canvas.drawLine(b.left, y, b.right, y, line);
        }
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
