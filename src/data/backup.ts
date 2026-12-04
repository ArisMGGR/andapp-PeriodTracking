import { isDateKey } from './dates';
import { DEFAULT_SETTINGS, type CustomTag, type DayEntry, type Entries, type Flow, type Settings } from './types';

export const BACKUP_APP_ID = 'app-PeriodTracking';
export const BACKUP_VERSION = 1;

export interface BackupFile {
  app: typeof BACKUP_APP_ID;
  version: number;
  exportedAt: string;
  entries: DayEntry[];
  settings: Settings;
}

export function serializeBackup(entries: Entries, settings: Settings, now = new Date()): string {
  const file: BackupFile = {
    app: BACKUP_APP_ID,
    version: BACKUP_VERSION,
    exportedAt: now.toISOString(),
    entries: Object.values(entries).sort((a, b) => a.date.localeCompare(b.date)),
    settings,
  };
  return JSON.stringify(file, null, 2);
}

export class BackupError extends Error {}

const FLOWS: Flow[] = ['light', 'medium', 'heavy'];

function stringArray(value: unknown): string[] {
  return Array.isArray(value) ? value.filter((v): v is string => typeof v === 'string') : [];
}

function parseEntry(raw: unknown): DayEntry | null {
  if (typeof raw !== 'object' || raw === null) return null;
  const r = raw as Record<string, unknown>;
  if (!isDateKey(r.date)) return null;
  const period = r.period === true;
  return {
    date: r.date,
    period,
    flow: period && FLOWS.includes(r.flow as Flow) ? (r.flow as Flow) : null,
    symptoms: stringArray(r.symptoms),
    moods: stringArray(r.moods),
    note: typeof r.note === 'string' ? r.note : '',
  };
}

function parseTags(value: unknown): CustomTag[] {
  if (!Array.isArray(value)) return [];
  return value.filter(
    (t): t is CustomTag =>
      typeof t === 'object' && t !== null && typeof t.id === 'string' && t.id.startsWith('custom:') && typeof t.label === 'string',
  );
}

export function parseSettings(raw: unknown): Settings {
  if (typeof raw !== 'object' || raw === null) return { ...DEFAULT_SETTINGS };
  const r = raw as Record<string, unknown>;
  const int = (v: unknown, min: number, max: number, fallback: number) =>
    typeof v === 'number' && Number.isInteger(v) && v >= min && v <= max ? v : fallback;
  return {
    language: r.language === 'en' || r.language === 'el' ? r.language : 'system',
    lockEnabled: r.lockEnabled === true,
    reminderEnabled: typeof r.reminderEnabled === 'boolean' ? r.reminderEnabled : DEFAULT_SETTINGS.reminderEnabled,
    reminderDaysBefore: int(r.reminderDaysBefore, 0, 7, DEFAULT_SETTINGS.reminderDaysBefore),
    reminderHour: int(r.reminderHour, 0, 23, DEFAULT_SETTINGS.reminderHour),
    customSymptoms: parseTags(r.customSymptoms),
    customMoods: parseTags(r.customMoods),
  };
}

export function parseEntries(raw: unknown): Entries {
  const list = Array.isArray(raw) ? raw : typeof raw === 'object' && raw !== null ? Object.values(raw) : [];
  const entries: Entries = {};
  for (const item of list) {
    const e = parseEntry(item);
    if (e) entries[e.date] = e;
  }
  return entries;
}

/** Parses a backup file's text. Throws BackupError if it is not a backup from this app. */
export function parseBackup(text: string): { entries: Entries; settings: Settings } {
  let data: unknown;
  try {
    // Some editors save UTF-8 with a byte order mark; the Java app's parser skips it too.
    data = JSON.parse(text.replace(/^\uFEFF/, ''));
  } catch {
    throw new BackupError('notJson');
  }
  if (typeof data !== 'object' || data === null || (data as BackupFile).app !== BACKUP_APP_ID) {
    throw new BackupError('wrongApp');
  }
  const file = data as Partial<BackupFile>;
  if (typeof file.version !== 'number' || file.version > BACKUP_VERSION) {
    throw new BackupError('newerVersion');
  }
  return { entries: parseEntries(file.entries), settings: parseSettings(file.settings) };
}
