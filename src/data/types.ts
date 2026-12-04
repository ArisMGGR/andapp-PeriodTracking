import type { DateKey } from './dates';

export type Flow = 'light' | 'medium' | 'heavy';

export interface DayEntry {
  date: DateKey;
  period: boolean;
  flow: Flow | null;
  symptoms: string[]; // tag ids (built-in ids or "custom:...")
  moods: string[];
  note: string;
}

export interface CustomTag {
  id: string; // always starts with "custom:"
  label: string;
}

export type LanguageSetting = 'system' | 'en' | 'el';

export interface Settings {
  language: LanguageSetting;
  lockEnabled: boolean;
  reminderEnabled: boolean;
  reminderDaysBefore: number;
  reminderHour: number;
  customSymptoms: CustomTag[];
  customMoods: CustomTag[];
}

export const DEFAULT_SETTINGS: Settings = {
  language: 'system',
  lockEnabled: false,
  reminderEnabled: true,
  reminderDaysBefore: 2,
  reminderHour: 9,
  customSymptoms: [],
  customMoods: [],
};

export const BUILT_IN_SYMPTOMS = [
  'cramps',
  'headache',
  'bloating',
  'acne',
  'tenderBreasts',
  'backPain',
  'fatigue',
  'nausea',
] as const;

export const BUILT_IN_MOODS = ['happy', 'calm', 'sad', 'irritable', 'anxious', 'energetic'] as const;

export type Entries = Record<DateKey, DayEntry>;

export function emptyEntry(date: DateKey): DayEntry {
  return { date, period: false, flow: null, symptoms: [], moods: [], note: '' };
}

/** An entry with nothing in it does not need to be stored. */
export function isEmptyEntry(e: DayEntry): boolean {
  return !e.period && e.symptoms.length === 0 && e.moods.length === 0 && e.note.trim() === '';
}
