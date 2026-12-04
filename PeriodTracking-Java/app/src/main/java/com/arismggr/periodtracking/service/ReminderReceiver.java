package com.arismggr.periodtracking.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires at the reminder time scheduled by {@link Reminders#schedule}. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Reminders.show(context);
    }
}
