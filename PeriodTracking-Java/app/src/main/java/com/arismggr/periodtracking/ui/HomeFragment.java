package com.arismggr.periodtracking.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.Pet;
import com.arismggr.periodtracking.data.Prediction;
import com.arismggr.periodtracking.data.Settings;

import java.time.LocalTime;
import java.util.Random;

/**
 * The first tab: the chosen character says hello (and can be fed foods dragged from the tray
 * beside it, and put to sleep), with bars for how fed and rested it is; and a big marker counts
 * the days to the next period.
 */
public class HomeFragment extends StoreFragment {
    /** How long the bubble shows "Yum!" before going back to the greeting. */
    private static final long YUM_MILLIS = 2200;
    /** How often the bars are redrawn while the tab is on screen. */
    private static final long TICK_MILLIS = 30_000;

    private View root;
    private final Random random = new Random();
    /** True while the bubble shows "Yum!" after a meal. */
    private boolean sayingYum;
    private final Runnable backToGreeting = () -> {
        sayingYum = false;
        if (getView() != null) showGreeting(store().settings());
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (getView() != null && !isHidden()) refresh();
            root.postDelayed(this, TICK_MILLIS);
        }
    };

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        // Tapping the character wakes it up, or makes it do a little hop.
        view.findViewById(R.id.character).setOnClickListener(v -> {
            if (store().pet().asleep()) {
                store().updatePet(pet -> pet.setAsleep(false, System.currentTimeMillis()));
                return;
            }
            v.animate().cancel();
            v.setTranslationY(0);
            v.animate().translationY(-24 * getResources().getDisplayMetrics().density).setDuration(140)
                    .withEndAction(() -> v.animate().translationY(0).setDuration(180).start())
                    .start();
        });
        view.findViewById(R.id.sleep_button).setOnClickListener(v -> {
            boolean sleep = !store().pet().asleep();
            store().updatePet(pet -> pet.setAsleep(sleep, System.currentTimeMillis()));
        });
        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        root.removeCallbacks(tick);
        root.postDelayed(tick, TICK_MILLIS);
    }

    @Override
    public void onPause() {
        root.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        root.removeCallbacks(backToGreeting);
        root.removeCallbacks(tick);
        super.onDestroyView();
    }

    /** The character ate one food. */
    private void onFed(Appearance.Character character) {
        store().updatePet(pet -> pet.feed(System.currentTimeMillis()));
        sayYum(character);
    }

    /** After a meal the bubble says something happy for a moment. */
    private void sayYum(Appearance.Character character) {
        String[] lines = getResources().getStringArray(R.array.feed_lines);
        String line = lines[random.nextInt(lines.length)];
        text(R.id.greeting).setText(character.sound != 0 ? getString(character.sound) + " " + line : line);
        sayingYum = true;
        root.removeCallbacks(backToGreeting);
        root.postDelayed(backToGreeting, YUM_MILLIS);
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
        String hello = getString(hour >= 5 && hour < 12 ? R.string.good_morning
                : hour >= 12 && hour < 18 ? R.string.good_afternoon : R.string.good_evening);
        Appearance.Character character = Appearance.character(settings.character);
        boolean hasCharacter = character.picture != 0;
        root.findViewById(R.id.character_group).setVisibility(hasCharacter ? View.VISIBLE : View.GONE);
        text(R.id.greeting_plain).setVisibility(hasCharacter ? View.GONE : View.VISIBLE);
        if (hasCharacter) {
            long now = System.currentTimeMillis();
            Pet pet = store().pet();
            boolean asleep = pet.asleep();
            boolean hungry = pet.hungry(now);
            // While hungry the character is drawn sad, with its own mouth for feeding.
            Appearance.Character pose = hungry && character.hungry != null ? character.hungry : character;
            ImageView picture = root.findViewById(R.id.character);
            int image = asleep && character.sleeping != 0 ? character.sleeping : pose.picture;
            if (!Integer.valueOf(image).equals(picture.getTag())) {
                picture.setImageResource(image);
                picture.setTag(image);
            }
            picture.setContentDescription(getString(character.name));

            String line = asleep ? getString(R.string.pet_asleep)
                    : hungry ? getString(R.string.pet_hungry)
                    : pet.sleepy(now) ? getString(R.string.pet_sleepy) : hello;
            if (!sayingYum) {
                text(R.id.greeting).setText(character.sound != 0 && !asleep ? getString(character.sound) + " " + line : line);
            }

            int color = Appearance.palette(settings.markerColor).medium;
            PetBar food = root.findViewById(R.id.food_bar);
            PetBar sleep = root.findViewById(R.id.sleep_bar);
            food.set(pet.food(now), color, hungry);
            sleep.set(pet.energy(now), color, pet.sleepy(now));
            food.setContentDescription(getString(R.string.pet_food, Math.round(pet.food(now) * 100)));
            sleep.setContentDescription(getString(R.string.pet_energy, Math.round(pet.energy(now) * 100)));
            ((TextView) root.findViewById(R.id.sleep_button)).setText(asleep ? R.string.pet_wake : R.string.pet_sleep);

            // No eating while asleep.
            root.findViewById(R.id.food_tray).setVisibility(asleep ? View.GONE : View.VISIBLE);
            FeedingOverlay feeding = root.findViewById(R.id.feeding_overlay);
            feeding.setup(picture, root.findViewById(R.id.food_tray), pose, color, () -> onFed(character));
        } else {
            text(R.id.greeting_plain).setText(hello);
        }
    }

    private void showCountdown(Prediction p, String today, Settings settings) {
        Appearance.Palette palette = Appearance.palette(settings.markerColor);
        int size = Math.round(190 * getResources().getDisplayMetrics().density);
        root.findViewById(R.id.countdown_marker).setBackground(new MarkerDrawable(settings.markerShape, palette.medium, size));

        String number;
        String label;
        String detail = "";
        Prediction.Period last = p.periods.isEmpty() ? null : p.periods.get(p.periods.size() - 1);
        if (last != null && Dates.diffDays(last.start, today) >= 0 && Dates.diffDays(last.end, today) <= 0) {
            int day = Dates.diffDays(last.start, today) + 1;
            number = String.valueOf(day);
            label = getString(R.string.home_period_day);
            detail = getResources().getQuantityString(R.plurals.home_period_usually, p.avgPeriod, p.avgPeriod);
        } else if (last == null || p.nextStart == null) {
            number = "?";
            label = getString(R.string.home_no_data);
        } else {
            int lateBy = Dates.diffDays(Dates.addDays(last.start, p.avgCycle), today);
            int daysLeft = Dates.diffDays(today, p.nextStart);
            if (lateBy > 0) {
                number = String.valueOf(lateBy);
                label = getResources().getQuantityString(R.plurals.home_days_late, lateBy);
            } else if (daysLeft == 0) {
                number = "0";
                label = getString(R.string.next_period_today);
            } else {
                number = String.valueOf(daysLeft);
                label = getResources().getQuantityString(R.plurals.home_days_left, daysLeft);
                detail = getString(R.string.home_expected_on, Labels.date(requireContext(), p.nextStart));
            }
            int cycleDay = p.cycleDay(today);
            if (cycleDay > 0 && lateBy <= 0) {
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
