package com.arismggr.periodtracking.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.arismggr.periodtracking.R;

/** A rounded vertical bar that fills from the bottom: one of the character's needs. */
public class PetBar extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float level = 1;
    private int color;
    private int lowColor;

    public PetBar(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        track.setColor(ContextCompat.getColor(context, R.color.surface_raised));
        lowColor = ContextCompat.getColor(context, R.color.danger);
        color = lowColor;
    }

    /** @param level 0..1; @param low whether to draw it in the warning colour */
    void set(float level, int color, boolean low) {
        this.level = Math.max(0, Math.min(1, level));
        this.color = low ? lowColor : color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        float r = w / 2;
        float left = getPaddingLeft();
        float top = getPaddingTop();
        rect.set(left, top, left + w, top + h);
        canvas.drawRoundRect(rect, r, r, track);
        if (level <= 0) return;
        // Never thinner than a full circle, so a nearly empty bar still reads as a rounded dot.
        float filled = Math.max(w, h * level);
        rect.set(left, top + h - filled, left + w, top + h);
        fill.setColor(color);
        canvas.drawRoundRect(rect, r, r, fill);
    }
}
