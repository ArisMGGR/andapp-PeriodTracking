// Calendar dates are stored as "YYYY-MM-DD" strings (local, no time zone).
// Arithmetic is done in UTC so daylight-saving changes never shift a day.

export type DateKey = string;

const DAY_MS = 24 * 60 * 60 * 1000;

function pad(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

export function toKey(year: number, month: number, day: number): DateKey {
  return `${year}-${pad(month + 1)}-${pad(day)}`;
}

export function todayKey(now: Date = new Date()): DateKey {
  return toKey(now.getFullYear(), now.getMonth(), now.getDate());
}

export function parseKey(key: DateKey): { year: number; month: number; day: number } {
  const [y, m, d] = key.split('-').map(Number);
  return { year: y, month: m - 1, day: d };
}

export function isDateKey(value: unknown): value is DateKey {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const { year, month, day } = parseKey(value);
  const d = new Date(Date.UTC(year, month, day));
  return d.getUTCFullYear() === year && d.getUTCMonth() === month && d.getUTCDate() === day;
}

function toUtcMs(key: DateKey): number {
  const { year, month, day } = parseKey(key);
  return Date.UTC(year, month, day);
}

function fromUtcMs(ms: number): DateKey {
  const d = new Date(ms);
  return toKey(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate());
}

export function addDays(key: DateKey, days: number): DateKey {
  return fromUtcMs(toUtcMs(key) + days * DAY_MS);
}

/** Whole days from `a` to `b` (positive when b is later). */
export function diffDays(a: DateKey, b: DateKey): number {
  return Math.round((toUtcMs(b) - toUtcMs(a)) / DAY_MS);
}

export function daysInMonth(year: number, month: number): number {
  return new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
}

/** Day of week with Monday = 0 ... Sunday = 6. */
export function weekdayMondayFirst(key: DateKey): number {
  return (new Date(toUtcMs(key)).getUTCDay() + 6) % 7;
}

/** Local Date at the given hour on that calendar day (for notifications). */
export function toLocalDate(key: DateKey, hour = 0, minute = 0): Date {
  const { year, month, day } = parseKey(key);
  return new Date(year, month, day, hour, minute, 0, 0);
}
