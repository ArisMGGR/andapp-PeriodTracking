package com.arismggr.periodtracking.service;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.ui.Appearance;
import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.Prediction;
import com.arismggr.periodtracking.data.Settings;
import com.arismggr.periodtracking.ui.LocaleHelper;
import com.arismggr.periodtracking.ui.MainActivity;

import java.time.ZoneId;

/** The notification shown a few days before the next predicted period. */
public final class Reminders {
    private static final String CHANNEL_ID = "period-reminders";
    private static final int NOTIFICATION_ID = 1;

    private Reminders() {}

    /** True if the app may post notifications (Android 13+ asks the user). */
    public static boolean canNotify(Context context) {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    private static PendingIntent alarmIntent(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Replaces any scheduled reminder with one for the next predicted period.
     * Called at startup and whenever the logged days or the settings change.
     */
    public static void schedule(Context context) {
        AppStore store = AppStore.get(context);
        Settings settings = store.settings();
        String nextStart = store.prediction().nextStart;

        AlarmManager alarms = ContextCompat.getSystemService(context, AlarmManager.class);
        if (alarms == null) return;
        PendingIntent pending = alarmIntent(context);
        alarms.cancel(pending);
        if (!settings.reminderEnabled || nextStart == null) return;

        String reminderDay = Dates.addDays(nextStart, -settings.reminderDaysBefore);
        long when = Dates.parse(reminderDay).atTime(settings.reminderHour, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (when <= System.currentTimeMillis()) return; // too late for this cycle

        // Inexact is fine for a reminder, and needs no special permission.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
    }

    /** Posts the reminder (called by {@link ReminderReceiver} when the alarm goes off). */
    static void show(Context context) {
        AppStore store = AppStore.get(context);
        Settings settings = store.settings();
        Prediction prediction = store.prediction();
        if (!settings.reminderEnabled || prediction.nextStart == null || !canNotify(context)) return;
        int daysLeft = Dates.diffDays(Dates.todayKey(), prediction.nextStart);
        if (daysLeft < 0) return;

        Context c = LocaleHelper.localized(context, settings.language);
        String body = daysLeft == 0 ? c.getString(R.string.reminder_body_today)
                : daysLeft == 1 ? c.getString(R.string.reminder_body_tomorrow)
                : c.getString(R.string.reminder_body, daysLeft);

        NotificationManager manager = ContextCompat.getSystemService(context, NotificationManager.class);
        if (manager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, c.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT);
            channel.enableLights(true);
            channel.setLightColor(Appearance.palette(settings.markerColor).medium);
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(Appearance.palette(settings.markerColor).medium)
                .setContentTitle(c.getString(R.string.reminder_title))
                .setContentText(body)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE);

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                || Build.VERSION.SDK_INT < 33) {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
        }
    }
}
