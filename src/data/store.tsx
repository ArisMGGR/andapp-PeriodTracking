import AsyncStorage from '@react-native-async-storage/async-storage';
import { useLocales } from 'expo-localization';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { AppState } from 'react-native';

import { parseEntries, parseSettings } from './backup';
import { todayKey, type DateKey } from './dates';
import { predict, type Prediction } from './prediction';
import { DEFAULT_SETTINGS, isEmptyEntry, type CustomTag, type DayEntry, type Entries, type Settings } from './types';
import { STRINGS, translate, type Language, type StringKey, type Strings } from '../i18n/strings';

const ENTRIES_KEY = 'periodtracking.entries.v1';
const SETTINGS_KEY = 'periodtracking.settings.v1';

type TagKind = 'symptom' | 'mood';

interface AppContextValue {
  loaded: boolean;
  entries: Entries;
  settings: Settings;
  today: DateKey;
  prediction: Prediction;
  lang: Language;
  strings: Strings;
  t: (key: StringKey, values?: Record<string, string | number>) => string;
  tagLabel: (kind: TagKind, id: string) => string;
  saveEntry: (entry: DayEntry) => void;
  clearEntry: (date: DateKey) => void;
  updateSettings: (patch: Partial<Settings>) => void;
  /** Creates a custom tag (or finds one with the same name) and returns its id. */
  addCustomTag: (kind: TagKind, label: string) => string | null;
  removeCustomTag: (kind: TagKind, id: string) => void;
  replaceAll: (entries: Entries, settings: Settings) => void;
  deleteAll: () => void;
}

const AppContext = createContext<AppContextValue | null>(null);

function makeTagId(label: string): string {
  return `custom:${Date.now().toString(36)}-${label.trim().toLowerCase().replace(/\s+/g, '-').slice(0, 20)}`;
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [loaded, setLoaded] = useState(false);
  const [entries, setEntries] = useState<Entries>({});
  const [settings, setSettings] = useState<Settings>(DEFAULT_SETTINGS);
  const [today, setToday] = useState(todayKey());
  const locales = useLocales();

  // Set when saved data could not be read and could not be copied aside: saving would destroy it.
  const saveBlocked = useRef(false);

  // Load once at startup.
  useEffect(() => {
    (async () => {
      let raw: readonly [string, string | null][] = [];
      try {
        raw = await AsyncStorage.multiGet([ENTRIES_KEY, SETTINGS_KEY]);
        const [rawEntries, rawSettings] = raw;
        if (rawEntries[1]) setEntries(parseEntries(JSON.parse(rawEntries[1])));
        if (rawSettings[1]) setSettings(parseSettings(JSON.parse(rawSettings[1])));
      } catch (e) {
        console.error('Failed to load saved data', e);
        // Keep the unreadable data under separate keys so the next save cannot overwrite it.
        const copies = raw.filter(([, v]) => v !== null).map(([k, v]) => [`${k}.unreadable`, v as string] as [string, string]);
        try {
          if (copies.length > 0) await AsyncStorage.multiSet(copies);
        } catch (copyError) {
          console.error('Failed to keep a copy of the unreadable data', copyError);
          saveBlocked.current = true;
        }
      } finally {
        setLoaded(true);
      }
    })();
  }, []);

  // Save whenever something changes (only after the first load, so we never overwrite with empty data).
  const firstSave = useRef(true);
  useEffect(() => {
    if (!loaded) return;
    if (firstSave.current) {
      firstSave.current = false;
      return;
    }
    if (saveBlocked.current) return;
    AsyncStorage.multiSet([
      [ENTRIES_KEY, JSON.stringify(entries)],
      [SETTINGS_KEY, JSON.stringify(settings)],
    ]).catch((e) => console.error('Failed to save data', e));
  }, [loaded, entries, settings]);

  // Refresh "today" when the app comes back to the foreground (e.g. after midnight).
  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') setToday(todayKey());
    });
    return () => sub.remove();
  }, []);

  const lang: Language =
    settings.language === 'system' ? (locales[0]?.languageCode === 'el' ? 'el' : 'en') : settings.language;
  const strings = STRINGS[lang];
  const t = useCallback((key: StringKey, values?: Record<string, string | number>) => translate(lang, key, values), [lang]);

  const tagLabel = useCallback(
    (kind: TagKind, id: string) => {
      if (id.startsWith('custom:')) {
        const list = kind === 'symptom' ? settings.customSymptoms : settings.customMoods;
        return list.find((tag) => tag.id === id)?.label ?? id;
      }
      const key = `${kind}_${id}` as keyof Strings;
      const value = strings[key];
      return typeof value === 'string' ? value : id;
    },
    [settings.customSymptoms, settings.customMoods, strings],
  );

  const prediction = useMemo(() => predict(entries, today), [entries, today]);

  const saveEntry = useCallback((entry: DayEntry) => {
    setEntries((prev) => {
      const next = { ...prev };
      const clean: DayEntry = { ...entry, flow: entry.period ? entry.flow : null, note: entry.note.trimEnd() };
      if (isEmptyEntry(clean)) delete next[entry.date];
      else next[entry.date] = clean;
      return next;
    });
  }, []);

  const clearEntry = useCallback((date: DateKey) => {
    setEntries((prev) => {
      const next = { ...prev };
      delete next[date];
      return next;
    });
  }, []);

  const updateSettings = useCallback((patch: Partial<Settings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const addCustomTag = useCallback(
    (kind: TagKind, label: string): string | null => {
      const trimmed = label.trim();
      if (!trimmed) return null;
      const field = kind === 'symptom' ? 'customSymptoms' : 'customMoods';
      const existing = settings[field].find((tag) => tag.label.toLowerCase() === trimmed.toLowerCase());
      if (existing) return existing.id;
      const tag: CustomTag = { id: makeTagId(trimmed), label: trimmed };
      setSettings((prev) => ({ ...prev, [field]: [...prev[field], tag] }));
      return tag.id;
    },
    [settings],
  );

  const removeCustomTag = useCallback((kind: TagKind, id: string) => {
    const field = kind === 'symptom' ? 'customSymptoms' : 'customMoods';
    const entryField = kind === 'symptom' ? 'symptoms' : 'moods';
    setSettings((prev) => ({ ...prev, [field]: prev[field].filter((tag) => tag.id !== id) }));
    setEntries((prev) => {
      const next: Entries = {};
      for (const [date, e] of Object.entries(prev)) {
        const updated = { ...e, [entryField]: e[entryField].filter((x) => x !== id) };
        if (!isEmptyEntry(updated)) next[date] = updated;
      }
      return next;
    });
  }, []);

  const replaceAll = useCallback((newEntries: Entries, newSettings: Settings) => {
    setEntries(newEntries);
    setSettings(newSettings);
  }, []);

  const deleteAll = useCallback(() => {
    setEntries({});
    setSettings(DEFAULT_SETTINGS);
  }, []);

  const value: AppContextValue = {
    loaded,
    entries,
    settings,
    today,
    prediction,
    lang,
    strings,
    t,
    tagLabel,
    saveEntry,
    clearEntry,
    updateSettings,
    addCustomTag,
    removeCustomTag,
    replaceAll,
    deleteAll,
  };

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
