package com.arismggr.periodtracking.ui;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.service.Reminders;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** The four tabs: home, calendar, stats and settings. */
public class MainActivity extends LockableActivity {
    /** The notification permission is checked once per app start. */
    private static boolean notificationsChecked;

    private MaterialToolbar toolbar;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) AppStore.get(this).updateSettings(s -> s.reminderEnabled = false);
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.sync(this);
        setContentView(R.layout.activity_main);
        Ui.applyInsets(findViewById(R.id.root));
        toolbar = findViewById(R.id.toolbar);

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        nav.setOnItemReselectedListener(item -> {});
        if (savedInstanceState == null) showTab(R.id.nav_home);
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        // The selected tab is restored here, after onCreate.
        setTitleFor(((BottomNavigationView) findViewById(R.id.bottom_nav)).getSelectedItemId());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The date may have changed while the app was in the background.
        Reminders.schedule(this);
        checkNotificationPermission();
    }

    /**
     * Reminders are on by default, but Android 13+ needs the notification permission first:
     * ask once (after the lock screen), and turn reminders off if the user does not allow them.
     */
    private void checkNotificationPermission() {
        if (notificationsChecked || AppLock.needsUnlock(this)) return;
        notificationsChecked = true;
        AppStore store = AppStore.get(this);
        if (!store.settings().reminderEnabled || Reminders.canNotify(this)) return;
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        else store.updateSettings(s -> s.reminderEnabled = false);
    }

    private static String tagFor(int itemId) {
        if (itemId == R.id.nav_stats) return "stats";
        if (itemId == R.id.nav_settings) return "settings";
        if (itemId == R.id.nav_calendar) return "calendar";
        return "home";
    }

    private static Fragment create(String tag) {
        switch (tag) {
            case "stats": return new StatsFragment();
            case "settings": return new SettingsFragment();
            case "calendar": return new CalendarFragment();
            default: return new HomeFragment();
        }
    }

    private void showTab(int itemId) {
        String selected = tagFor(itemId);
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (String tag : new String[]{"home", "calendar", "stats", "settings"}) {
            Fragment f = fm.findFragmentByTag(tag);
            if (tag.equals(selected)) {
                if (f == null) tx.add(R.id.fragment_container, create(tag), tag);
                else tx.show(f);
            } else if (f != null) {
                tx.hide(f);
            }
        }
        tx.commit();
        setTitleFor(itemId);
    }

    private void setTitleFor(int itemId) {
        if (itemId == R.id.nav_stats) toolbar.setTitle(R.string.tab_stats);
        else if (itemId == R.id.nav_settings) toolbar.setTitle(R.string.tab_settings);
        else if (itemId == R.id.nav_calendar) toolbar.setTitle(R.string.tab_calendar);
        else toolbar.setTitle(R.string.app_name);
    }
}
