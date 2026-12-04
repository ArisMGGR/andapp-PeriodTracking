import * as DocumentPicker from 'expo-document-picker';
import { File, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';

import { BackupError, parseBackup, serializeBackup } from '../data/backup';
import { todayKey } from '../data/dates';
import type { Entries, Settings } from '../data/types';

export class SharingUnavailableError extends Error {}

/** Backups are small; anything far bigger is not one of ours (same limit as the Java app). */
const MAX_BACKUP_BYTES = 20 * 1024 * 1024;

/** Writes a backup JSON file and opens the Android share sheet (save to Drive, Files, email…). */
export async function exportBackup(entries: Entries, settings: Settings, dialogTitle: string): Promise<void> {
  if (!(await Sharing.isAvailableAsync())) throw new SharingUnavailableError();
  // The file stays in the app's private cache: the receiving app may still be reading it after
  // the share sheet closes. Older exports are removed here so only the latest one is kept.
  for (const item of Paths.cache.list()) {
    if (item instanceof File && item.name.startsWith('period-tracking-backup-')) item.delete();
  }
  const file = new File(Paths.cache, `period-tracking-backup-${todayKey()}.json`);
  file.create();
  await file.write(serializeBackup(entries, settings));
  await Sharing.shareAsync(file.uri, { mimeType: 'application/json', dialogTitle });
}

/** Lets the user pick a backup file. Returns null if they cancel. Throws BackupError if the file is invalid. */
export async function pickBackup(): Promise<{ entries: Entries; settings: Settings } | null> {
  const result = await DocumentPicker.getDocumentAsync({
    type: ['application/json', 'text/plain', 'application/octet-stream'],
    copyToCacheDirectory: true,
    multiple: false,
  });
  if (result.canceled || !result.assets?.[0]) return null;
  const file = new File(result.assets[0].uri);
  try {
    const size = result.assets[0].size;
    if (size !== undefined && size > MAX_BACKUP_BYTES) throw new BackupError('tooLarge');
    return parseBackup(await file.text());
  } finally {
    if (file.exists) file.delete();
  }
}
