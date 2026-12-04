import assert from 'node:assert/strict';
import { test } from 'node:test';

import { addDays, diffDays, isDateKey, weekdayMondayFirst } from '../src/data/dates';
import { findPeriods, predict } from '../src/data/prediction';
import { emptyEntry, type Entries } from '../src/data/types';

/** Logs `length` period days starting at each given date. */
function logPeriods(starts: string[], length = 5): Entries {
  const entries: Entries = {};
  for (const start of starts) {
    for (let d = 0; d < length; d++) {
      const date = addDays(start, d);
      entries[date] = { ...emptyEntry(date), period: true, flow: 'medium' };
    }
  }
  return entries;
}

test('date helpers handle month ends, leap years and DST', () => {
  assert.equal(addDays('2026-01-31', 1), '2026-02-01');
  assert.equal(addDays('2028-02-28', 1), '2028-02-29');
  assert.equal(addDays('2026-03-28', 2), '2026-03-30'); // EU DST change on 29 March
  assert.equal(diffDays('2026-10-24', '2026-10-26'), 2); // EU DST change on 25 October
  assert.equal(weekdayMondayFirst('2026-11-30'), 0); // a Monday
  assert.equal(weekdayMondayFirst('2026-11-29'), 6); // a Sunday
  assert.ok(isDateKey('2026-02-28'));
  assert.ok(!isDateKey('2026-02-30'));
  assert.ok(!isDateKey('hello'));
});

test('consecutive days form one period, a one-day gap is allowed', () => {
  const entries = logPeriods(['2026-01-01'], 3);
  entries['2026-01-05'] = { ...emptyEntry('2026-01-05'), period: true, flow: 'light' }; // gap on the 4th
  const periods = findPeriods(entries);
  assert.equal(periods.length, 1);
  assert.deepEqual(periods[0], { start: '2026-01-01', end: '2026-01-05', length: 5 });
});

test('no data: no prediction, default averages', () => {
  const p = predict({}, '2026-11-29');
  assert.equal(p.nextStart, null);
  assert.equal(p.avgCycle, 28);
  assert.equal(p.avgPeriod, 5);
  assert.ok(p.usingDefaults);
  assert.equal(p.predictedDays.size, 0);
});

test('one period: predicts with the default 28-day cycle', () => {
  const p = predict(logPeriods(['2026-11-10']), '2026-11-29');
  assert.equal(p.nextStart, '2026-12-08');
  assert.ok(p.usingDefaults);
  assert.ok(p.predictedDays.has('2026-12-08'));
  assert.ok(p.predictedDays.has('2026-12-12'));
  assert.ok(!p.predictedDays.has('2026-12-13'));
});

test('averages the logged cycles and marks the fertile window', () => {
  // Cycles of 30, 30 and 30 days.
  const p = predict(logPeriods(['2026-08-01', '2026-08-31', '2026-09-30', '2026-10-30']), '2026-11-05');
  assert.equal(p.avgCycle, 30);
  assert.equal(p.avgPeriod, 5);
  assert.ok(!p.usingDefaults);
  assert.equal(p.nextStart, '2026-11-29');
  // Ovulation 14 days before the next period, fertile window ±3 days.
  assert.ok(p.ovulationDays.has('2026-11-15'));
  assert.ok(p.fertileDays.has('2026-11-12'));
  assert.ok(p.fertileDays.has('2026-11-18'));
  assert.ok(!p.fertileDays.has('2026-11-19'));
});

test('ignores implausible cycle lengths (missed logging)', () => {
  // A 90-day gap between the first two periods, then 28-day cycles.
  const p = predict(logPeriods(['2026-03-01', '2026-05-30', '2026-06-27', '2026-07-25']), '2026-08-01');
  assert.equal(p.avgCycle, 28);
});

test('late period: the prediction moves to today', () => {
  const p = predict(logPeriods(['2026-09-01', '2026-09-29']), '2026-11-01');
  // Expected 2026-10-27, now 5 days late.
  assert.equal(p.nextStart, '2026-11-01');
});

test('logging stopped long ago: no prediction', () => {
  const p = predict(logPeriods(['2025-01-01', '2025-01-29']), '2026-11-29');
  assert.equal(p.nextStart, null);
});

test('logged period days are never shown as predicted', () => {
  // A 28-day cycle, then a long period still going on today: the late prediction moves to today,
  // which is itself a logged period day.
  const entries = logPeriods(['2026-09-01']);
  Object.assign(entries, logPeriods(['2026-09-29'], 40));
  const p = predict(entries, '2026-11-07');
  assert.equal(p.nextStart, '2026-11-07'); // the prediction does overlap logged days
  for (const date of Object.keys(entries)) assert.ok(!p.predictedDays.has(date));
});

test('an ongoing period is left out of the average period length', () => {
  const entries = logPeriods(['2026-10-01'], 7); // finished, 7 days
  Object.assign(entries, logPeriods(['2026-10-29'], 2)); // ongoing
  const p = predict(entries, '2026-10-30');
  assert.equal(p.avgPeriod, 7);
});
