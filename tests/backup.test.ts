import assert from 'node:assert/strict';
import { test } from 'node:test';

import { BackupError, parseBackup, serializeBackup } from '../src/data/backup';
import { DEFAULT_SETTINGS, type Entries, type Settings } from '../src/data/types';

const entries: Entries = {
  '2026-11-01': { date: '2026-11-01', period: true, flow: 'heavy', symptoms: ['cramps', 'custom:abc-x'], moods: ['sad'], note: 'Ουφ' },
  '2026-11-05': { date: '2026-11-05', period: false, flow: null, symptoms: [], moods: [], note: 'just a note' },
};
const settings: Settings = {
  ...DEFAULT_SETTINGS,
  language: 'el',
  reminderDaysBefore: 3,
  customSymptoms: [{ id: 'custom:abc-x', label: 'Dizzy' }],
};

test('export then import gives back the same data', () => {
  const restored = parseBackup(serializeBackup(entries, settings));
  assert.deepEqual(restored.entries, entries);
  assert.deepEqual(restored.settings, settings);
});

test('rejects files that are not backups from this app', () => {
  assert.throws(() => parseBackup('not json'), BackupError);
  assert.throws(() => parseBackup('{"hello": 1}'), BackupError);
  assert.throws(() => parseBackup(JSON.stringify({ app: 'app-PeriodTracking', version: 99 })), /newerVersion/);
});

test('drops invalid entries and fixes bad fields', () => {
  const text = JSON.stringify({
    app: 'app-PeriodTracking',
    version: 1,
    entries: [
      { date: '2026-02-30', period: true },
      { date: '2026-03-01', period: false, flow: 'heavy', symptoms: ['a', 5], moods: 'x' },
      'garbage',
    ],
    settings: { reminderHour: 99, language: 'fr', customMoods: [{ id: 'no-prefix', label: 'x' }] },
  });
  const { entries: e, settings: s } = parseBackup(text);
  assert.deepEqual(Object.keys(e), ['2026-03-01']);
  assert.equal(e['2026-03-01'].flow, null); // flow without a period is dropped
  assert.deepEqual(e['2026-03-01'].symptoms, ['a']);
  assert.deepEqual(e['2026-03-01'].moods, []);
  assert.equal(s.reminderHour, DEFAULT_SETTINGS.reminderHour);
  assert.equal(s.language, 'system');
  assert.deepEqual(s.customMoods, []);
});
