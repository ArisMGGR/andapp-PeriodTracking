package com.arismggr.periodtracking;

import android.app.Application;

import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.service.Reminders;
import com.arismggr.periodtracking.ui.AppLock;

public class PeriodApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppLock.register(this);
        // Keep the scheduled reminder in step with the logged days and the settings.
        AppStore.get(this).addListener(() -> Reminders.schedule(this));
        Reminders.schedule(this);
    }
}
