import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import * as SystemUI from 'expo-system-ui';
import { useEffect, useState } from 'react';
import { AppState, View } from 'react-native';

import { LockGate } from '../components/LockGate';
import { AppProvider, useApp } from '../data/store';
import { ensureNotificationPermission, scheduleReminder } from '../services/reminders';
import { colors } from '../theme';

SystemUI.setBackgroundColorAsync(colors.bg).catch(() => {});

/** Keeps the scheduled reminder in step with the prediction and settings. */
function ReminderSync() {
  const { loaded, prediction, settings, lang, updateSettings } = useApp();
  const { nextStart } = prediction;
  const [permissionChecked, setPermissionChecked] = useState(false);

  // Reminders are on by default, but Android 13+ needs the notification permission first:
  // ask once at launch, and turn reminders off if the user does not allow them.
  useEffect(() => {
    if (!loaded || permissionChecked) return;
    if (!settings.reminderEnabled) {
      setPermissionChecked(true);
      return;
    }
    ensureNotificationPermission()
      .then((granted) => {
        if (!granted) updateSettings({ reminderEnabled: false });
      })
      .catch((e) => console.error('Failed to ask for notification permission', e))
      .finally(() => setPermissionChecked(true));
    // Only once, after the saved settings are loaded.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loaded]);

  // Coming back to the foreground schedules again: the notification permission may have been
  // granted meanwhile (e.g. in the prompt shown after an import), which changes no setting.
  const [foregroundCount, setForegroundCount] = useState(0);
  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') setForegroundCount((n) => n + 1);
    });
    return () => sub.remove();
  }, []);

  useEffect(() => {
    if (!loaded || !permissionChecked) return;
    scheduleReminder(nextStart, settings, lang).catch((e) => console.error('Failed to schedule reminder', e));
    // Re-run only when a field that affects the reminder changes, not on every settings edit.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loaded, permissionChecked, nextStart, settings.reminderEnabled, settings.reminderDaysBefore, settings.reminderHour, lang, foregroundCount]);
  return null;
}

function Root() {
  const { loaded } = useApp();
  if (!loaded) return <View style={{ flex: 1, backgroundColor: colors.bg }} />;
  return (
    <LockGate>
      <ReminderSync />
      <Stack
        screenOptions={{
          headerStyle: { backgroundColor: colors.bg },
          headerTintColor: colors.text,
          headerTitleStyle: { color: colors.text },
          contentStyle: { backgroundColor: colors.bg },
        }}
      >
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
        <Stack.Screen name="day/[date]" options={{ title: '', presentation: 'modal' }} />
      </Stack>
    </LockGate>
  );
}

export default function RootLayout() {
  return (
    <AppProvider>
      <StatusBar style="light" />
      <Root />
    </AppProvider>
  );
}
