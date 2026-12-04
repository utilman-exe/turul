package com.zalexdev.stryker.utils;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.zalexdev.stryker.R;

/**
 * Operator HUD panel: draws a hairline border and four L-shaped corner brackets
 * around its content (surveillance-console framing). Fill is set via the normal
 * background; this view only adds the border + brackets on top of its children.
 */
public class HudFrame extends FrameLayout {

    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bracketPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float bracketLen;
    private float borderWidth;

    public HudFrame(Context c) { this(c, null); }
    public HudFrame(Context c, @Nullable AttributeSet a) { this(c, a, 0); }

    public HudFrame(Context c, @Nullable AttributeSet a, int defStyle) {
        super(c, a, defStyle);
        int borderColor = ContextCompat.getColor(c, R.color.hud_hairline);
        int bracketColor = ContextCompat.getColor(c, R.color.hud_accent);
        bracketLen = dp(10);
        borderWidth = dp(1);
        if (a != null) {
            TypedArray t = c.obtainStyledAttributes(a, R.styleable.HudFrame);
            borderColor = t.getColor(R.styleable.HudFrame_hudBorderColor, borderColor);
            bracketColor = t.getColor(R.styleable.HudFrame_hudBracketColor, bracketColor);
            bracketLen = t.getDimension(R.styleable.HudFrame_hudBracketLength, bracketLen);
            borderWidth = t.getDimension(R.styleable.HudFrame_hudBorderWidth, borderWidth);
            t.recycle();
        }
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(borderColor);
        borderPaint.setStrokeWidth(borderWidth);
        bracketPaint.setStyle(Paint.Style.STROKE);
        bracketPaint.setColor(bracketColor);
        bracketPaint.setStrokeWidth(dp(2));
        setWillNotDraw(false);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        float i = borderWidth / 2f;
        float w = getWidth(), h = getHeight();
        // hairline border
        canvas.drawRect(i, i, w - i, h - i, borderPaint);
        // corner brackets
        float b = bracketLen;
        // top-left
        canvas.drawLine(0, i, b, i, bracketPaint);
        canvas.drawLine(i, 0, i, b, bracketPaint);
        // top-right
        canvas.drawLine(w - b, i, w, i, bracketPaint);
        canvas.drawLine(w - i, 0, w - i, b, bracketPaint);
        // bottom-left
        canvas.drawLine(0, h - i, b, h - i, bracketPaint);
        canvas.drawLine(i, h - b, i, h, bracketPaint);
        // bottom-right
        canvas.drawLine(w - b, h - i, w, h - i, bracketPaint);
        canvas.drawLine(w - i, h - b, w - i, h, bracketPaint);
    }
}
