package com.arismggr.periodtracking.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A period marker shape filled with one colour, scaled to fit its bounds. */
final class MarkerDrawable extends Drawable {
    private final Path unit;
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    /** Half the box the shape is fitted into, in path units: at least 11.5, more if the shape reaches further from (0, 0). */
    private final float halfExtent;

    /** @param size intrinsic width and height in pixels (for compound drawables and chip icons) */
    MarkerDrawable(String shapeId, int color, int size) {
        unit = Appearance.shape(shapeId);
        paint.setColor(color);
        this.size = size;
        // The shapes are centred on (0, 0) where the text goes, not on their own middle (the star's
        // and drop's tips reach about 11.9 units up), so fit the furthest point to keep every tip inside.
        RectF b = new RectF();
        unit.computeBounds(b, true);
        halfExtent = Math.max(11.5f, Math.max(Math.max(-b.left, b.right), Math.max(-b.top, b.bottom)));
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        float scale = Math.min(bounds.width(), bounds.height()) / (2 * halfExtent);
        matrix.setScale(scale, scale);
        matrix.postTranslate(bounds.exactCenterX(), bounds.exactCenterY());
        unit.transform(matrix, path);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        canvas.drawPath(path, paint);
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
