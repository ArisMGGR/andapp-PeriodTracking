package com.arismggr.periodtracking.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.Prediction;
import com.arismggr.periodtracking.data.Settings;

import java.time.LocalDate;

public class CalendarFragment extends StoreFragment {
    private static final String STATE_YEAR = "year";
    private static final String STATE_MONTH = "month";

    private int year;
    private int month; // 0-11

    private TextView status;
    private TextView monthTitle;
    private TextView todayLink;
    private CalendarMonthView calendar;
    private TextView legendPeriod;
    private TextView legendPredicted;
    private TextView legendFertile;

    public CalendarFragment() {
        super(R.layout.fragment_calendar);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        LocalDate today = LocalDate.now();
        year = savedInstanceState != null ? savedInstanceState.getInt(STATE_YEAR) : today.getYear();
        month = savedInstanceState != null ? savedInstanceState.getInt(STATE_MONTH) : today.getMonthValue() - 1;

        status = view.findViewById(R.id.status);
        monthTitle = view.findViewById(R.id.month_title);
        todayLink = view.findViewById(R.id.today_link);
        calendar = view.findViewById(R.id.calendar);
        legendPeriod = view.findViewById(R.id.legend_period);
        legendPredicted = view.findViewById(R.id.legend_predicted);
        legendFertile = view.findViewById(R.id.legend_fertile);

        calendar.setWeekdayNames(getResources().getStringArray(R.array.weekdays_short));
        calendar.setListener(new CalendarMonthView.Listener() {
            @Override
            public void onDayClick(String date) {
                startActivity(new Intent(requireContext(), DayActivity.class).putExtra(DayActivity.EXTRA_DATE, date));
            }

            @Override
            public void onSwipe(int delta) {
                changeMonth(delta);
            }
        });
        view.findViewById(R.id.prev_month).setOnClickListener(v -> changeMonth(-1));
        view.findViewById(R.id.next_month).setOnClickListener(v -> changeMonth(1));
        view.findViewById(R.id.month_title_wrap).setOnClickListener(v -> {
            LocalDate now = LocalDate.now();
            year = now.getYear();
            month = now.getMonthValue() - 1;
            refresh();
        });
        refresh();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_YEAR, year);
        outState.putInt(STATE_MONTH, month);
    }

    private void changeMonth(int delta) {
        int m = month + delta;
        year += Math.floorDiv(m, 12);
        month = Math.floorMod(m, 12);
        refresh();
    }

    @Override
    protected void refresh() {
        String today = Dates.todayKey();
        Prediction prediction = store().prediction();
        status.setText(statusText(prediction, today));

        String[] months = getResources().getStringArray(R.array.months);
        monthTitle.setText(months[month] + " " + year);
        boolean isCurrentMonth = today.startsWith(Dates.toKey(year, month, 1).substring(0, 7));
        todayLink.setVisibility(isCurrentMonth ? View.GONE : View.VISIBLE);

        applyAppearance(store().settings());
        calendar.setMonth(year, month);
        calendar.setData(store().entries(), prediction, today);
    }

    /** Status banner, calendar markers and legend in the colour and shape picked in Settings. */
    private void applyAppearance(Settings settings) {
        Appearance.Palette palette = Appearance.palette(settings.markerColor);
        status.setBackgroundTintList(ColorStateList.valueOf(palette.medium));
        calendar.setAppearance(settings.markerColor, settings.markerShape);

        int swatch = Math.round(16 * getResources().getDisplayMetrics().density);
        int dot = Math.round(14 * getResources().getDisplayMetrics().density);
        float d = getResources().getDisplayMetrics().density;
        legendPeriod.setCompoundDrawablesRelativeWithIntrinsicBounds(
                new MarkerDrawable(settings.markerShape, palette.medium, swatch), null, null, null);
        GradientDrawable predicted = new GradientDrawable();
        predicted.setShape(GradientDrawable.OVAL);
        predicted.setSize(dot, dot);
        predicted.setStroke(Math.round(2 * d), palette.medium, 3 * d, 2 * d);
        legendPredicted.setCompoundDrawablesRelativeWithIntrinsicBounds(predicted, null, null, null);
        GradientDrawable fertile = new GradientDrawable();
        fertile.setShape(GradientDrawable.OVAL);
        fertile.setSize(dot, dot);
        fertile.setColor(palette.fertile());
        legendFertile.setCompoundDrawablesRelativeWithIntrinsicBounds(fertile, null, null, null);
    }

    private String statusText(Prediction p, String today) {
        Prediction.Period last = p.periods.isEmpty() ? null : p.periods.get(p.periods.size() - 1);
        if (last != null && Dates.diffDays(last.start, today) >= 0 && Dates.diffDays(last.end, today) <= 0) {
            return getString(R.string.period_day, Dates.diffDays(last.start, today) + 1);
        }
        if (last == null || p.nextStart == null) return getString(R.string.no_data);
        int lateBy = Dates.diffDays(Dates.addDays(last.start, p.avgCycle), today);
        if (lateBy > 0) return getResources().getQuantityString(R.plurals.period_late, lateBy, lateBy);
        int daysLeft = Dates.diffDays(today, p.nextStart);
        if (daysLeft == 0) return getString(R.string.next_period_today);
        if (daysLeft == 1) return getString(R.string.next_period_tomorrow);
        return getString(R.string.next_period_in, daysLeft);
    }
}
