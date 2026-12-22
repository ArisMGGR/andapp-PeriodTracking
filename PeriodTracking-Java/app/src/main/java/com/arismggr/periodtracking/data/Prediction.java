package com.arismggr.periodtracking.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Logged periods, cycle averages and the predicted next periods and fertile windows. */
public final class Prediction {
    public static final int DEFAULT_CYCLE_LENGTH = 28;
    public static final int DEFAULT_PERIOD_LENGTH = 5;
    /** How many recent cycles the averages use. */
    private static final int CYCLES_TO_AVERAGE = 6;
    /** Cycles outside this range are treated as gaps in logging, not real cycles. */
    private static final int MIN_CYCLE = 15;
    private static final int MAX_CYCLE = 60;
    /** Period days at most this far apart belong to the same period (allows one unlogged day). */
    private static final int MAX_GAP_IN_PERIOD = 2;
    /** Ovulation is estimated this many days before the next period. */
    private static final int LUTEAL_PHASE = 14;
    private static final int FERTILE_DAYS_EACH_SIDE = 3;
    /** How many future cycles to draw on the calendar. */
    private static final int CYCLES_TO_PREDICT = 3;

    public static final class Period {
        public final String start;
        public String end;
        public int length;

        public Period(String start, String end, int length) {
            this.start = start;
            this.end = end;
            this.length = length;
        }
    }

    /** Logged periods, oldest first. */
    public List<Period> periods = new ArrayList<>();
    /** Days between consecutive period starts, oldest first. */
    public List<Integer> cycleLengths = new ArrayList<>();
    public int avgCycle;
    public int avgPeriod;
    /** No cycle of 15-60 days logged yet: the default cycle length is used. */
    public boolean usingDefaults;
    /** The latest logged period that has started by today, or null. */
    public Period current;
    /** Start of the next period: one already logged on a future date, or the predicted one. Null when there is neither. */
    public String nextStart;
    /** Days since the period was expected, or 0 when it is not late. */
    public int daysLate;
    /** Start of the first period that is predicted, not logged. Null when there is nothing to predict from. */
    private String predictedStart;
    public Set<String> predictedDays = new HashSet<>();
    public Set<String> fertileDays = new HashSet<>();
    public Set<String> ovulationDays = new HashSet<>();

    /**
     * Day of the cycle for a date: 1 on the first day of a period (logged or predicted), counting up
     * until the next one. Returns 0 when there is no meaningful number: before the first logged
     * period, or more than {@link #MAX_CYCLE} days after a period start with nothing logged since.
     */
    public int cycleDay(String date) {
        if (periods.isEmpty()) return 0;
        // From the first predicted period on, the predicted cycles repeat every avgCycle days.
        if (predictedStart != null && Dates.diffDays(predictedStart, date) >= 0) {
            return Dates.diffDays(predictedStart, date) % avgCycle + 1;
        }
        // Otherwise count from the latest logged period that started on or before the date.
        for (int i = periods.size() - 1; i >= 0; i--) {
            int day = Dates.diffDays(periods.get(i).start, date) + 1;
            if (day >= 1) return day <= MAX_CYCLE ? day : 0;
        }
        return 0;
    }

    public static List<Period> findPeriods(Map<String, DayEntry> entries) {
        List<String> days = new ArrayList<>();
        for (DayEntry e : entries.values()) if (e.period) days.add(e.date);
        Collections.sort(days);
        List<Period> periods = new ArrayList<>();
        for (String day : days) {
            Period last = periods.isEmpty() ? null : periods.get(periods.size() - 1);
            if (last != null && Dates.diffDays(last.end, day) <= MAX_GAP_IN_PERIOD) {
                last.end = day;
                last.length = Dates.diffDays(last.start, day) + 1;
            } else {
                periods.add(new Period(day, day, 1));
            }
        }
        return periods;
    }

    private static int average(List<Integer> values) {
        double sum = 0;
        for (int v : values) sum += v;
        return (int) Math.round(sum / values.size());
    }

    private static <T> List<T> lastN(List<T> list, int n) {
        return new ArrayList<>(list.subList(Math.max(0, list.size() - n), list.size()));
    }

    public static Prediction predict(Map<String, DayEntry> entries, String today) {
        Prediction p = new Prediction();
        p.periods = findPeriods(entries);
        for (int i = 1; i < p.periods.size(); i++) {
            p.cycleLengths.add(Dates.diffDays(p.periods.get(i - 1).start, p.periods.get(i).start));
        }

        List<Integer> validCycles = new ArrayList<>();
        for (int c : p.cycleLengths) if (c >= MIN_CYCLE && c <= MAX_CYCLE) validCycles.add(c);
        validCycles = lastN(validCycles, CYCLES_TO_AVERAGE);
        p.usingDefaults = validCycles.isEmpty();
        p.avgCycle = p.usingDefaults ? DEFAULT_CYCLE_LENGTH : average(validCycles);

        // A period still in progress (ends today or yesterday) is not finished, so leave it out of the average.
        List<Integer> finished = new ArrayList<>();
        for (Period period : p.periods) if (Dates.diffDays(period.end, today) > 1) finished.add(period.length);
        finished = lastN(finished, CYCLES_TO_AVERAGE);
        p.avgPeriod = finished.isEmpty() ? DEFAULT_PERIOD_LENGTH : average(finished);

        Period lastPeriod = p.periods.isEmpty() ? null : p.periods.get(p.periods.size() - 1);
        if (lastPeriod != null) {
            String upcoming = null; // the first period logged on a future date
            for (Period period : p.periods) {
                if (Dates.diffDays(period.start, today) >= 0) p.current = period;
                else if (upcoming == null) upcoming = period.start;
            }

            String predictedStart = Dates.addDays(lastPeriod.start, p.avgCycle);
            // If the predicted day has already passed with no period logged, the period is late:
            // keep predicting from today rather than showing a date in the past.
            int lateBy = Dates.diffDays(predictedStart, today);
            if (lateBy > MAX_CYCLE) {
                predictedStart = null; // logging stopped long ago: no meaningful prediction
            } else if (lateBy > 0) {
                predictedStart = today;
                p.daysLate = lateBy;
            }
            p.predictedStart = predictedStart;
            p.nextStart = upcoming != null ? upcoming : predictedStart;

            // Each predicted period gets its period days and, before it, the fertile window of that cycle.
            List<String> cycleStarts = new ArrayList<>();
            if (predictedStart != null) {
                for (int i = 0; i < CYCLES_TO_PREDICT; i++) cycleStarts.add(Dates.addDays(predictedStart, i * p.avgCycle));
            }
            for (String start : cycleStarts) {
                for (int d = 0; d < p.avgPeriod; d++) p.predictedDays.add(Dates.addDays(start, d));
            }
            for (String start : cycleStarts) {
                String ovulation = Dates.addDays(start, -LUTEAL_PHASE);
                if (Dates.diffDays(lastPeriod.end, ovulation) <= 0) continue; // would overlap the logged period
                p.ovulationDays.add(ovulation);
                for (int d = -FERTILE_DAYS_EACH_SIDE; d <= FERTILE_DAYS_EACH_SIDE; d++) {
                    p.fertileDays.add(Dates.addDays(ovulation, d));
                }
            }
        }

        // Logged period days always win over predictions.
        for (DayEntry e : entries.values()) {
            if (e.period) {
                p.predictedDays.remove(e.date);
                p.fertileDays.remove(e.date);
                p.ovulationDays.remove(e.date);
            }
        }
        return p;
    }
}
