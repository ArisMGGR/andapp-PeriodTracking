package com.arismggr.periodtracking.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.customview.widget.ExploreByTouchHelper;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.DayEntry;
import com.arismggr.periodtracking.data.Prediction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A month grid (Monday first). Period days are markers in the chosen shape and colour (darker for
 * heavier flow), predicted days have a dashed outline, the fertile window is shaded and days with details get a dot.
 * Tap a day to open it; swipe left or right to change month.
 */
public class CalendarMonthView extends View {

    public interface Listener {
        void onDayClick(String date);

        /** +1 for the next month, -1 for the previous one. */
        void onSwipe(int delta);
    }

    private final float density = getResources().getDisplayMetrics().density;
    private final float headerHeight = 28 * density;
    /** Room above each day's circle for its cycle day number. */
    private final float cycleDayHeight = 14 * density;
    private final float cellHeight = 52 * density + cycleDayHeight;
    private final float circleRadius = 20 * density;
    private final float borderWidth = 2 * density;
    private final float swipeDistance = 50 * density;

    /** Period marker in the user's chosen shape, about as wide as the day circle (20 path units -> 38dp). */
    private Path markerUnit = Appearance.shape("heart");
    private final Path marker = new Path();
    private final Matrix markerMatrix = new Matrix();
    private final float markerScale = 38 * density / 20f;
    private Appearance.Palette palette = Appearance.palette("red");

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint weekdayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cycleDayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int year;
    private int month; // 0-11
    private String today = Dates.todayKey();
    private Map<String, DayEntry> entries = Collections.emptyMap();
    private Prediction prediction;
    private String[] weekdayNames = new String[7];
    private final List<String> cells = new ArrayList<>(); // null for blank cells
    private Listener listener;

    private final GestureDetector gestures;
    private final DayAccessibility accessibility;

    public CalendarMonthView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(borderWidth);
        strokePaint.setColor(color(R.color.today));
        dashedPaint.setStyle(Paint.Style.STROKE);
        dashedPaint.setStrokeWidth(borderWidth);
        dashedPaint.setColor(palette.medium);
        dashedPaint.setPathEffect(new DashPathEffect(new float[]{4 * density, 3 * density}, 0));
        dayPaint.setTextAlign(Paint.Align.CENTER);
        dayPaint.setTextSize(getResources().getDimension(R.dimen.font_body));
        weekdayPaint.setTextAlign(Paint.Align.CENTER);
        weekdayPaint.setTextSize(getResources().getDimension(R.dimen.font_small));
        weekdayPaint.setColor(color(R.color.text_muted));
        cycleDayPaint.setTextAlign(Paint.Align.CENTER);
        cycleDayPaint.setTextSize(getResources().getDimension(R.dimen.font_tiny));
        cycleDayPaint.setColor(color(R.color.text_muted));

        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(@NonNull MotionEvent e) {
                int index = cellAt(e.getX(), e.getY());
                if (index >= 0 && cells.get(index) != null && listener != null) {
                    playSoundEffect(android.view.SoundEffectConstants.CLICK);
                    listener.onDayClick(cells.get(index));
                }
                return true;
            }

            @Override
            public boolean onFling(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float vx, float vy) {
                if (e1 == null || listener == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) >= swipeDistance && Math.abs(dx) > Math.abs(dy) * 2) {
                    listener.onSwipe(dx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });

        accessibility = new DayAccessibility();
        ViewCompat.setAccessibilityDelegate(this, accessibility);
    }

    private int color(int res) {
        return ContextCompat.getColor(getContext(), res);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setWeekdayNames(String[] names) {
        weekdayNames = names;
        invalidate();
    }

    public void setMonth(int year, int month) {
        this.year = year;
        this.month = month;
        cells.clear();
        int blanks = Dates.weekdayMondayFirst(Dates.toKey(year, month, 1));
        for (int i = 0; i < blanks; i++) cells.add(null);
        for (int d = 1; d <= Dates.daysInMonth(year, month); d++) cells.add(Dates.toKey(year, month, d));
        while (cells.size() % 7 != 0) cells.add(null);
        requestLayout();
        invalidate();
        accessibility.invalidateRoot();
    }

    /** The marker colour and shape picked in Settings. */
    public void setAppearance(String colorId, String shapeId) {
        palette = Appearance.palette(colorId);
        markerUnit = Appearance.shape(shapeId);
        dashedPaint.setColor(palette.medium);
        invalidate();
    }

    public void setData(Map<String, DayEntry> entries, Prediction prediction, String today) {
        this.entries = entries;
        this.prediction = prediction;
        this.today = today;
        invalidate();
        accessibility.invalidateRoot();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int rows = Math.max(1, cells.size() / 7);
        int height = (int) Math.ceil(headerHeight + rows * cellHeight);
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    private float cellWidth() {
        return getWidth() / 7f;
    }

    private int cellAt(float x, float y) {
        if (y < headerHeight) return -1;
        int col = (int) (x / cellWidth());
        int row = (int) ((y - headerHeight) / cellHeight);
        int index = row * 7 + col;
        return col >= 0 && col < 7 && index < cells.size() ? index : -1;
    }

    private void cellBounds(int index, Rect out) {
        int col = index % 7;
        int row = index / 7;
        float w = cellWidth();
        out.set((int) (col * w), (int) (headerHeight + row * cellHeight), (int) ((col + 1) * w), (int) (headerHeight + (row + 1) * cellHeight));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float w = cellWidth();

        // Weekday names
        float weekdayBaseline = headerHeight / 2 - (weekdayPaint.ascent() + weekdayPaint.descent()) / 2 - 4 * density;
        for (int i = 0; i < 7; i++) {
            if (weekdayNames[i] != null) canvas.drawText(weekdayNames[i], (i + 0.5f) * w, weekdayBaseline, weekdayPaint);
        }

        float inner = circleRadius - borderWidth / 2;
        for (int i = 0; i < cells.size(); i++) {
            String date = cells.get(i);
            if (date == null) continue;
            float cx = (i % 7 + 0.5f) * w;
            float rowTop = headerHeight + (i / 7) * cellHeight;
            float cy = rowTop + cycleDayHeight + 3 * density + circleRadius;

            int cycleDay = prediction != null ? prediction.cycleDay(date) : 0;
            if (cycleDay > 0) {
                float baseline = rowTop + cycleDayHeight / 2 - (cycleDayPaint.ascent() + cycleDayPaint.descent()) / 2 + density;
                canvas.drawText(String.valueOf(cycleDay), cx, baseline, cycleDayPaint);
            }

            DayEntry entry = entries.get(date);
            boolean isPeriod = entry != null && entry.period;
            boolean isToday = date.equals(today);
            boolean isFertile = prediction != null && prediction.fertileDays.contains(date);
            boolean isOvulation = prediction != null && prediction.ovulationDays.contains(date);
            boolean isPredicted = prediction != null && prediction.predictedDays.contains(date);

            if (isFertile && !isPeriod) {
                fillPaint.setColor(isOvulation ? palette.ovulation() : palette.fertile());
                canvas.drawCircle(cx, cy, circleRadius, fillPaint);
            }
            if (isPredicted) canvas.drawCircle(cx, cy, inner, dashedPaint);
            if (isPeriod) {
                fillPaint.setColor(palette.flow(entry.flow));
                markerMatrix.setScale(markerScale, markerScale);
                markerMatrix.postTranslate(cx, cy);
                markerUnit.transform(markerMatrix, marker);
                canvas.drawPath(marker, fillPaint);
            }
            if (isToday) canvas.drawCircle(cx, cy, inner, strokePaint);

            dayPaint.setColor(color(isPeriod ? R.color.on_accent : R.color.text));
            dayPaint.setTypeface(isPeriod || isToday ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            String number = String.valueOf(Integer.parseInt(date.substring(8)));
            canvas.drawText(number, cx, cy - (dayPaint.ascent() + dayPaint.descent()) / 2, dayPaint);

            if (entry != null && entry.hasDetails()) {
                fillPaint.setColor(color(R.color.text_muted));
                float dotRadius = 2.5f * density;
                canvas.drawCircle(cx, cy + circleRadius + 2 * density + dotRadius, dotRadius, fillPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = gestures.onTouchEvent(event);
        if (event.getAction() == MotionEvent.ACTION_UP) performClick();
        return handled || super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        return accessibility.dispatchHoverEvent(event) || super.dispatchHoverEvent(event);
    }

    /** Lets screen readers (TalkBack) move through and open individual days. */
    private final class DayAccessibility extends ExploreByTouchHelper {
        private final Rect bounds = new Rect();

        DayAccessibility() {
            super(CalendarMonthView.this);
        }

        @Override
        protected int getVirtualViewAt(float x, float y) {
            int index = cellAt(x, y);
            return index >= 0 && cells.get(index) != null ? index : INVALID_ID;
        }

        @Override
        protected void getVisibleVirtualViews(List<Integer> ids) {
            for (int i = 0; i < cells.size(); i++) if (cells.get(i) != null) ids.add(i);
        }

        @Override
        @SuppressWarnings("deprecation")
        protected void onPopulateNodeForVirtualView(int id, @NonNull AccessibilityNodeInfoCompat node) {
            String date = id < cells.size() ? cells.get(id) : null;
            if (date == null) {
                node.setContentDescription("");
                node.setBoundsInParent(new Rect(0, 0, 1, 1));
                return;
            }
            StringBuilder text = new StringBuilder(Labels.dayTitle(getContext(), date));
            DayEntry entry = entries.get(date);
            if (entry != null && entry.period) {
                text.append(", ").append(getContext().getString(R.string.legend_period))
                        .append(" (").append(Labels.flow(getContext(), entry.flow)).append(")");
            } else if (prediction != null && prediction.predictedDays.contains(date)) {
                text.append(", ").append(getContext().getString(R.string.legend_predicted));
            }
            if (prediction != null && prediction.fertileDays.contains(date)) {
                text.append(", ").append(getContext().getString(R.string.legend_fertile));
            }
            if (entry != null && entry.hasDetails()) text.append(", ").append(getContext().getString(R.string.legend_note));
            int cycleDay = prediction != null ? prediction.cycleDay(date) : 0;
            if (cycleDay > 0) text.append(", ").append(getContext().getString(R.string.cycle_day, cycleDay));
            node.setContentDescription(text.toString());
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK);
            cellBounds(id, bounds);
            node.setBoundsInParent(bounds);
        }

        @Override
        protected boolean onPerformActionForVirtualView(int id, int action, @Nullable Bundle arguments) {
            if (action == AccessibilityNodeInfoCompat.ACTION_CLICK && id < cells.size() && cells.get(id) != null && listener != null) {
                listener.onDayClick(cells.get(id));
                return true;
            }
            return false;
        }
    }
}
