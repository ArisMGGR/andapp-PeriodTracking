import { addDays, diffDays, type DateKey } from './dates';
import type { Entries } from './types';

export const DEFAULT_CYCLE_LENGTH = 28;
export const DEFAULT_PERIOD_LENGTH = 5;
/** How many recent cycles the averages use. */
const CYCLES_TO_AVERAGE = 6;
/** Cycles outside this range are treated as gaps in logging, not real cycles. */
const MIN_CYCLE = 15;
const MAX_CYCLE = 60;
/** Period days at most this far apart belong to the same period (allows one unlogged day). */
const MAX_GAP_IN_PERIOD = 2;
/** Ovulation is estimated this many days before the next period. */
const LUTEAL_PHASE = 14;
const FERTILE_DAYS_EACH_SIDE = 3;
/** How many future cycles to draw on the calendar. */
const CYCLES_TO_PREDICT = 3;

export interface Period {
  start: DateKey;
  end: DateKey;
  length: number;
}

export interface Prediction {
  periods: Period[]; // logged periods, oldest first
  cycleLengths: number[]; // lengths between consecutive period starts, oldest first
  avgCycle: number;
  avgPeriod: number;
  usingDefaults: boolean; // no cycle of 15-60 days logged yet: the default cycle length is used
  nextStart: DateKey | null;
  predictedDays: Set<DateKey>;
  fertileDays: Set<DateKey>;
  ovulationDays: Set<DateKey>;
}

export function findPeriods(entries: Entries): Period[] {
  const days = Object.values(entries)
    .filter((e) => e.period)
    .map((e) => e.date)
    .sort();
  const periods: Period[] = [];
  for (const day of days) {
    const last = periods[periods.length - 1];
    if (last && diffDays(last.end, day) <= MAX_GAP_IN_PERIOD) {
      last.end = day;
      last.length = diffDays(last.start, day) + 1;
    } else {
      periods.push({ start: day, end: day, length: 1 });
    }
  }
  return periods;
}

function average(values: number[]): number {
  return Math.round(values.reduce((a, b) => a + b, 0) / values.length);
}

export function predict(entries: Entries, today: DateKey): Prediction {
  const periods = findPeriods(entries);
  const cycleLengths: number[] = [];
  for (let i = 1; i < periods.length; i++) {
    cycleLengths.push(diffDays(periods[i - 1].start, periods[i].start));
  }

  const validCycles = cycleLengths.filter((c) => c >= MIN_CYCLE && c <= MAX_CYCLE).slice(-CYCLES_TO_AVERAGE);
  const usingDefaults = validCycles.length === 0;
  const avgCycle = usingDefaults ? DEFAULT_CYCLE_LENGTH : average(validCycles);
  // A period still in progress (ends today or yesterday) is not finished, so leave it out of the average.
  const finished = periods.filter((p) => diffDays(p.end, today) > 1).slice(-CYCLES_TO_AVERAGE);
  const avgPeriod = finished.length === 0 ? DEFAULT_PERIOD_LENGTH : average(finished.map((p) => p.length));

  const predictedDays = new Set<DateKey>();
  const fertileDays = new Set<DateKey>();
  const ovulationDays = new Set<DateKey>();
  let nextStart: DateKey | null = null;

  const lastPeriod = periods[periods.length - 1];
  if (lastPeriod) {
    nextStart = addDays(lastPeriod.start, avgCycle);
    // If the predicted day has already passed with no period logged, the period is late:
    // keep predicting from today rather than showing a date in the past.
    const lateBy = diffDays(nextStart, today);
    if (lateBy > MAX_CYCLE) {
      nextStart = null; // logging stopped long ago: no meaningful prediction
    } else if (lateBy > 0) {
      nextStart = today;
    }

    // Each predicted period gets its period days and, before it, the fertile window of that cycle.
    const cycleStarts: DateKey[] = [];
    if (nextStart) {
      for (let i = 0; i < CYCLES_TO_PREDICT; i++) cycleStarts.push(addDays(nextStart, i * avgCycle));
    }
    for (const start of cycleStarts) {
      for (let d = 0; d < avgPeriod; d++) predictedDays.add(addDays(start, d));
    }
    for (const start of cycleStarts) {
      const ovulation = addDays(start, -LUTEAL_PHASE);
      if (diffDays(lastPeriod.end, ovulation) <= 0) continue; // would overlap the logged period
      ovulationDays.add(ovulation);
      for (let d = -FERTILE_DAYS_EACH_SIDE; d <= FERTILE_DAYS_EACH_SIDE; d++) fertileDays.add(addDays(ovulation, d));
    }
  }

  // Logged period days always win over predictions.
  for (const e of Object.values(entries)) {
    if (e.period) {
      predictedDays.delete(e.date);
      fertileDays.delete(e.date);
      ovulationDays.delete(e.date);
    }
  }

  return { periods, cycleLengths, avgCycle, avgPeriod, usingDefaults, nextStart, predictedDays, fertileDays, ovulationDays };
}
