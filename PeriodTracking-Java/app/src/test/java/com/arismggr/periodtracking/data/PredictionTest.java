package com.arismggr.periodtracking.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class PredictionTest {

    /** Logs {@code length} period days starting at each given date. */
    private static Map<String, DayEntry> logPeriods(int length, String... starts) {
        Map<String, DayEntry> entries = new TreeMap<>();
        for (String start : starts) {
            for (int d = 0; d < length; d++) {
                DayEntry e = new DayEntry(Dates.addDays(start, d));
                e.period = true;
                e.flow = DayEntry.FLOW_MEDIUM;
                entries.put(e.date, e);
            }
        }
        return entries;
    }

    @Test
    public void dateHelpersHandleMonthEndsLeapYearsAndDst() {
        assertEquals("2026-02-01", Dates.addDays("2026-01-31", 1));
        assertEquals("2028-02-29", Dates.addDays("2028-02-28", 1));
        assertEquals("2026-03-30", Dates.addDays("2026-03-28", 2)); // EU DST change on 29 March
        assertEquals(2, Dates.diffDays("2026-10-24", "2026-10-26")); // EU DST change on 25 October
        assertEquals(0, Dates.weekdayMondayFirst("2026-11-30")); // a Monday
        assertEquals(6, Dates.weekdayMondayFirst("2026-11-29")); // a Sunday
        assertTrue(Dates.isDateKey("2026-02-28"));
        assertFalse(Dates.isDateKey("2026-02-30"));
        assertFalse(Dates.isDateKey("hello"));
        assertEquals("2026-03-05", Dates.toKey(2026, 2, 5));
        assertEquals(29, Dates.daysInMonth(2028, 1));
    }

    @Test
    public void consecutiveDaysFormOnePeriodAndAOneDayGapIsAllowed() {
        Map<String, DayEntry> entries = logPeriods(3, "2026-01-01");
        DayEntry gap = new DayEntry("2026-01-05"); // gap on the 4th
        gap.period = true;
        gap.flow = DayEntry.FLOW_LIGHT;
        entries.put(gap.date, gap);
        List<Prediction.Period> periods = Prediction.findPeriods(entries);
        assertEquals(1, periods.size());
        assertEquals("2026-01-01", periods.get(0).start);
        assertEquals("2026-01-05", periods.get(0).end);
        assertEquals(5, periods.get(0).length);
    }

    @Test
    public void noDataGivesNoPredictionAndDefaultAverages() {
        Prediction p = Prediction.predict(new TreeMap<>(), "2026-11-29");
        assertNull(p.nextStart);
        assertEquals(28, p.avgCycle);
        assertEquals(5, p.avgPeriod);
        assertTrue(p.usingDefaults);
        assertTrue(p.predictedDays.isEmpty());
    }

    @Test
    public void onePeriodPredictsWithTheDefaultCycle() {
        Prediction p = Prediction.predict(logPeriods(5, "2026-11-10"), "2026-11-29");
        assertEquals("2026-12-08", p.nextStart);
        assertTrue(p.usingDefaults);
        assertTrue(p.predictedDays.contains("2026-12-08"));
        assertTrue(p.predictedDays.contains("2026-12-12"));
        assertFalse(p.predictedDays.contains("2026-12-13"));
    }

    @Test
    public void averagesTheLoggedCyclesAndMarksTheFertileWindow() {
        // Cycles of 30, 30 and 30 days.
        Prediction p = Prediction.predict(logPeriods(5, "2026-08-01", "2026-08-31", "2026-09-30", "2026-10-30"), "2026-11-05");
        assertEquals(30, p.avgCycle);
        assertEquals(5, p.avgPeriod);
        assertFalse(p.usingDefaults);
        assertEquals("2026-11-29", p.nextStart);
        // Ovulation 14 days before the next period, fertile window ±3 days.
        assertTrue(p.ovulationDays.contains("2026-11-15"));
        assertTrue(p.fertileDays.contains("2026-11-12"));
        assertTrue(p.fertileDays.contains("2026-11-18"));
        assertFalse(p.fertileDays.contains("2026-11-19"));
    }

    @Test
    public void ignoresImplausibleCycleLengths() {
        // A 90-day gap between the first two periods, then 28-day cycles.
        Prediction p = Prediction.predict(logPeriods(5, "2026-03-01", "2026-05-30", "2026-06-27", "2026-07-25"), "2026-08-01");
        assertEquals(28, p.avgCycle);
    }

    @Test
    public void latePeriodMovesThePredictionToToday() {
        Prediction p = Prediction.predict(logPeriods(5, "2026-09-01", "2026-09-29"), "2026-11-01");
        // Expected 2026-10-27, now 5 days late.
        assertEquals("2026-11-01", p.nextStart);
        assertEquals(5, p.daysLate);
    }

    @Test
    public void aPeriodLoggedOnAFutureDateIsTheNextPeriod() {
        Prediction p = Prediction.predict(logPeriods(5, "2026-09-01", "2026-09-29", "2026-10-25"), "2026-10-10");
        assertEquals("2026-10-25", p.nextStart);
        assertEquals("2026-09-29", p.current.start);
        assertEquals(12, p.cycleDay("2026-10-10"));
        assertTrue(p.predictedDays.contains("2026-11-21")); // 27 days after the logged one

        // Overdue (expected 2026-10-27), but one is logged two days ahead: not late, count down to it.
        Prediction overdue = Prediction.predict(logPeriods(5, "2026-09-01", "2026-09-29", "2026-11-03"), "2026-11-01");
        assertEquals("2026-11-03", overdue.nextStart);
        assertEquals(0, overdue.daysLate);

        Prediction onlyFuture = Prediction.predict(logPeriods(5, "2026-11-10"), "2026-11-01");
        assertEquals("2026-11-10", onlyFuture.nextStart);
        assertNull(onlyFuture.current);
    }

    @Test
    public void loggingStoppedLongAgoGivesNoPrediction() {
        Prediction p = Prediction.predict(logPeriods(5, "2025-01-01", "2025-01-29"), "2026-11-29");
        assertNull(p.nextStart);
    }

    @Test
    public void loggedPeriodDaysAreNeverShownAsPredicted() {
        // A 28-day cycle, then a long period still going on today: the late prediction moves to today,
        // which is itself a logged period day.
        Map<String, DayEntry> entries = logPeriods(5, "2026-09-01");
        entries.putAll(logPeriods(40, "2026-09-29"));
        Prediction p = Prediction.predict(entries, "2026-11-07");
        assertEquals("2026-11-07", p.nextStart); // the prediction does overlap logged days
        for (String date : entries.keySet()) assertFalse(p.predictedDays.contains(date));
    }

    @Test
    public void cycleDayCountsFromEachPeriodStart() {
        // Cycles of 30 days; next period predicted on 2026-11-29.
        Prediction p = Prediction.predict(logPeriods(5, "2026-08-01", "2026-08-31", "2026-09-30", "2026-10-30"), "2026-11-05");
        assertEquals(0, p.cycleDay("2026-07-31")); // before the first logged period
        assertEquals(1, p.cycleDay("2026-08-01"));
        assertEquals(30, p.cycleDay("2026-08-30"));
        assertEquals(1, p.cycleDay("2026-08-31"));
        assertEquals(7, p.cycleDay("2026-11-05"));
        assertEquals(30, p.cycleDay("2026-11-28"));
        assertEquals(1, p.cycleDay("2026-11-29")); // predicted period
        assertEquals(2, p.cycleDay("2026-11-30"));
        assertEquals(1, p.cycleDay("2026-12-29")); // the predicted period after that
    }

    @Test
    public void cycleDayKeepsCountingWhileLateAndStopsAfterLongGaps() {
        Prediction late = Prediction.predict(logPeriods(5, "2026-09-01", "2026-09-29"), "2026-11-01");
        assertEquals(33, late.cycleDay("2026-10-31")); // late: still counting the current cycle
        assertEquals(1, late.cycleDay("2026-11-01")); // predicted from today

        // A 90-day gap with nothing logged: no number for the days past 60.
        Prediction gap = Prediction.predict(logPeriods(5, "2026-03-01", "2026-05-30"), "2026-06-01");
        assertEquals(60, gap.cycleDay("2026-04-29"));
        assertEquals(0, gap.cycleDay("2026-04-30"));
        assertEquals(1, gap.cycleDay("2026-05-30"));

        Prediction stopped = Prediction.predict(logPeriods(5, "2025-01-01"), "2026-11-29");
        assertEquals(0, stopped.cycleDay("2026-11-29"));
    }

    @Test
    public void averagesOnlyTheLastSixCycles() {
        // Cycles of 40, 40, then six of 28: all eight average 31, the last six average 28.
        Prediction p = Prediction.predict(logPeriods(5, "2026-01-01", "2026-02-10", "2026-03-22", "2026-04-19",
                "2026-05-17", "2026-06-14", "2026-07-12", "2026-08-09", "2026-09-06"), "2026-09-20");
        assertEquals(28, p.avgCycle);
    }

    @Test
    public void loggedPeriodDaysAreNeverShownAsFertile() {
        // 21-day cycles and 7-day periods: the fertile window (10-17 to 10-23) overlaps the last logged period.
        Prediction p = Prediction.predict(logPeriods(7, "2026-09-01", "2026-09-22", "2026-10-13"), "2026-10-25");
        assertEquals("2026-11-03", p.nextStart);
        assertTrue(p.ovulationDays.contains("2026-10-20"));
        assertTrue(p.fertileDays.contains("2026-10-20"));
        for (String date : new String[]{"2026-10-17", "2026-10-18", "2026-10-19"}) assertFalse(p.fertileDays.contains(date));
    }

    @Test
    public void noFertileWindowWhenOvulationFallsOnTheLoggedPeriod() {
        // 21-day cycles and 8-day periods: the estimated ovulation (10-20) is the last logged period day.
        Prediction p = Prediction.predict(logPeriods(8, "2026-09-01", "2026-09-22", "2026-10-13"), "2026-10-25");
        assertFalse(p.ovulationDays.contains("2026-10-20"));
        for (String date : new String[]{"2026-10-21", "2026-10-22", "2026-10-23"}) assertFalse(p.fertileDays.contains(date));
    }

    @Test
    public void anOngoingPeriodIsLeftOutOfTheAveragePeriodLength() {
        Map<String, DayEntry> entries = logPeriods(7, "2026-10-01"); // finished, 7 days
        entries.putAll(logPeriods(2, "2026-10-29")); // ongoing
        Prediction p = Prediction.predict(entries, "2026-10-30");
        assertEquals(7, p.avgPeriod);
    }
}
