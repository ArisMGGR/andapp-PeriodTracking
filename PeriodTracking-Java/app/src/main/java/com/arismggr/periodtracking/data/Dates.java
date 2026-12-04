package com.arismggr.periodtracking.data;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

/**
 * Calendar dates are stored as "YYYY-MM-DD" strings ("date keys"): local dates with no time zone,
 * so daylight-saving changes never shift a day.
 */
public final class Dates {
    private static final Pattern KEY_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private Dates() {}

    /** @param month 0-11 */
    public static String toKey(int year, int month, int day) {
        return LocalDate.of(year, month + 1, day).toString();
    }

    public static String todayKey() {
        return LocalDate.now().toString();
    }

    public static LocalDate parse(String key) {
        return LocalDate.parse(key);
    }

    public static boolean isDateKey(Object value) {
        if (!(value instanceof String) || !KEY_PATTERN.matcher((String) value).matches()) return false;
        try {
            LocalDate.parse((String) value); // strict: rejects 2026-02-30
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static String addDays(String key, int days) {
        return parse(key).plusDays(days).toString();
    }

    /** Whole days from {@code a} to {@code b} (positive when b is later). */
    public static int diffDays(String a, String b) {
        return (int) ChronoUnit.DAYS.between(parse(a), parse(b));
    }

    /** @param month 0-11 */
    public static int daysInMonth(int year, int month) {
        return YearMonth.of(year, month + 1).lengthOfMonth();
    }

    /** Day of week with Monday = 0 ... Sunday = 6. */
    public static int weekdayMondayFirst(String key) {
        return parse(key).getDayOfWeek().getValue() - 1;
    }
}
