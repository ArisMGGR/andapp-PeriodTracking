package com.arismggr.periodtracking.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.Prediction;
import com.arismggr.periodtracking.data.Settings;

import java.time.LocalTime;
import java.util.Random;

/**
 * The first tab: the chosen character says hello, and a big marker counts the days to the next
 * period.
 */
public class HomeFragment extends StoreFragment {
    private static final Random RANDOM = new Random();
    /** Picks the character's line. Static, so the line only changes when the app is opened again. */
    private static int line = RANDOM.nextInt(1000);
    private static int lineChosenAt;

    private View root;

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        // Tapping the character makes it do a little hop.
        view.findViewById(R.id.character).setOnClickListener(v -> {
            v.animate().cancel();
            v.setTranslationY(0);
            v.animate().translationY(-24 * getResources().getDisplayMetrics().density).setDuration(140)
                    .withEndAction(() -> v.animate().translationY(0).setDuration(180).start())
                    .start();
        });
        refresh();
    }

    private TextView text(int id) {
        return root.findViewById(id);
    }

    @Override
    protected void refresh() {
        Settings settings = store().settings();
        showGreeting(settings);
        showCountdown(store().prediction(), Dates.todayKey(), settings);
    }

    private void showGreeting(Settings settings) {
        int hour = LocalTime.now().getHour();
        boolean morning = hour >= 5 && hour < 12;
        boolean afternoon = hour >= 12 && hour < 18;
        String hello = getString(morning ? R.string.good_morning : afternoon ? R.string.good_afternoon : R.string.good_evening);
        Appearance.Character character = Appearance.character(settings.character);
        boolean hasCharacter = character.picture != 0;
        root.findViewById(R.id.character_group).setVisibility(hasCharacter ? View.VISIBLE : View.GONE);
        text(R.id.greeting_plain).setVisibility(hasCharacter ? View.GONE : View.VISIBLE);
        if (hasCharacter) {
            ImageView picture = root.findViewById(R.id.character);
            picture.setImageResource(character.picture);
            picture.setContentDescription(getString(character.name));
            String[] lines = getResources().getStringArray(morning ? R.array.morning_lines
                    : afternoon ? R.array.afternoon_lines : R.array.evening_lines);
            String sound = character.sound != 0 ? getString(character.sound) + " " : "";
            text(R.id.greeting).setText(sound + hello + "\n" + pickLine(lines));
        } else {
            text(R.id.greeting_plain).setText(hello);
        }
    }

    /** The same line until the app is opened again, then a different one. */
    private static String pickLine(String[] lines) {
        if (lineChosenAt != AppLock.timesReopened()) {
            lineChosenAt = AppLock.timesReopened();
            line += 1 + RANDOM.nextInt(lines.length - 1);
        }
        return lines[Math.floorMod(line, lines.length)];
    }

    private void showCountdown(Prediction p, String today, Settings settings) {
        Appearance.Palette palette = Appearance.palette(settings.markerColor);
        int size = Math.round(190 * getResources().getDisplayMetrics().density);
        root.findViewById(R.id.countdown_marker).setBackground(new MarkerDrawable(settings.markerShape, palette.medium, size));

        String number;
        String label;
        String detail = "";
        Prediction.Period last = p.current;
        if (last != null && Dates.diffDays(last.end, today) <= 0) {
            int day = Dates.diffDays(last.start, today) + 1;
            number = String.valueOf(day);
            label = getString(R.string.home_period_day);
            detail = getResources().getQuantityString(R.plurals.home_period_usually, p.avgPeriod, p.avgPeriod);
        } else if (p.nextStart == null) {
            number = "?";
            label = getString(R.string.home_no_data);
        } else {
            int daysLeft = Dates.diffDays(today, p.nextStart);
            if (p.daysLate > 0) {
                number = String.valueOf(p.daysLate);
                label = getResources().getQuantityString(R.plurals.home_days_late, p.daysLate);
            } else if (daysLeft == 0) {
                number = "0";
                label = getString(R.string.next_period_today);
            } else {
                number = String.valueOf(daysLeft);
                label = getResources().getQuantityString(R.plurals.home_days_left, daysLeft);
                detail = getString(R.string.home_expected_on, Labels.date(requireContext(), p.nextStart));
            }
            int cycleDay = p.cycleDay(today);
            if (cycleDay > 0 && p.daysLate == 0) {
                String cycle = getString(R.string.cycle_day, cycleDay);
                detail = detail.isEmpty() ? cycle : detail + " · " + cycle;
            }
        }
        text(R.id.countdown_number).setText(number);
        text(R.id.countdown_number).setTextSize(number.length() > 2 ? 44 : 56);
        text(R.id.countdown_label).setText(label);
        text(R.id.countdown_detail).setText(detail);
        text(R.id.countdown_detail).setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.countdown_marker).setContentDescription(number + " " + label);
    }
}
