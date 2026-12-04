import * as Notifications from 'expo-notifications';
import { Platform } from 'react-native';

import { addDays, diffDays, toLocalDate, type DateKey } from '../data/dates';
import type { Settings } from '../data/types';
import { translate, type Language } from '../i18n/strings';

const CHANNEL_ID = 'period-reminders';

Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowBanner: true,
    shouldShowList: true,
    shouldPlaySound: false,
    shouldSetBadge: false,
  }),
});

export async function ensureNotificationPermission(): Promise<boolean> {
  const current = await Notifications.getPermissionsAsync();
  if (current.granted) return true;
  if (!current.canAskAgain) return false;
  const asked = await Notifications.requestPermissionsAsync();
  return asked.granted;
}

// Calls run one after another: overlapping cancel/schedule steps could leave an old reminder scheduled.
let queue: Promise<void> = Promise.resolve();

/**
 * Replaces any scheduled reminder with one for the next predicted period.
 * Called whenever the logged days or the reminder settings change.
 */
export function scheduleReminder(nextStart: DateKey | null, settings: Settings, lang: Language): Promise<void> {
  const run = queue.then(() => replaceReminder(nextStart, settings, lang));
  queue = run.catch(() => {});
  return run;
}

async function replaceReminder(nextStart: DateKey | null, settings: Settings, lang: Language): Promise<void> {
  await Notifications.cancelAllScheduledNotificationsAsync();
  if (!settings.reminderEnabled || !nextStart) return;

  const granted = (await Notifications.getPermissionsAsync()).granted;
  if (!granted) return;

  if (Platform.OS === 'android') {
    await Notifications.setNotificationChannelAsync(CHANNEL_ID, {
      name: translate(lang, 'channelName'),
      importance: Notifications.AndroidImportance.DEFAULT,
      lightColor: '#d32f2f',
    });
  }

  const reminderDay = addDays(nextStart, -settings.reminderDaysBefore);
  const when = toLocalDate(reminderDay, settings.reminderHour);
  if (when.getTime() <= Date.now()) return; // too late for this cycle

  const daysLeft = diffDays(reminderDay, nextStart);
  const body =
    daysLeft === 0
      ? translate(lang, 'reminderBodyToday')
      : daysLeft === 1
        ? translate(lang, 'reminderBodyTomorrow')
        : translate(lang, 'reminderBody', { n: daysLeft });

  await Notifications.scheduleNotificationAsync({
    content: { title: translate(lang, 'reminderTitle'), body },
    trigger: { type: Notifications.SchedulableTriggerInputTypes.DATE, date: when, channelId: CHANNEL_ID },
  });
}
