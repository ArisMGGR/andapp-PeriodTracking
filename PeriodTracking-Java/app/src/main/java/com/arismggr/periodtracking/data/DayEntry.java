package com.arismggr.periodtracking.data;

import java.util.ArrayList;
import java.util.List;

/** Everything logged for one calendar day. */
public final class DayEntry {
    public static final String FLOW_LIGHT = "light";
    public static final String FLOW_MEDIUM = "medium";
    public static final String FLOW_HEAVY = "heavy";
    public static final String[] FLOWS = {FLOW_LIGHT, FLOW_MEDIUM, FLOW_HEAVY};

    public String date;
    public boolean period;
    /** One of {@link #FLOWS}, or null when there is no period. */
    public String flow;
    /** Tag ids: built-in ids or "custom:..." ids. */
    public List<String> symptoms = new ArrayList<>();
    public List<String> moods = new ArrayList<>();
    public String note = "";

    public DayEntry(String date) {
        this.date = date;
    }

    public DayEntry copy() {
        DayEntry e = new DayEntry(date);
        e.period = period;
        e.flow = flow;
        e.symptoms = new ArrayList<>(symptoms);
        e.moods = new ArrayList<>(moods);
        e.note = note;
        return e;
    }

    /** An entry with nothing in it does not need to be stored. */
    public boolean isEmpty() {
        return !period && symptoms.isEmpty() && moods.isEmpty() && note.trim().isEmpty();
    }

    /** True if the day has a note or tags (shown as a dot on the calendar). */
    public boolean hasDetails() {
        return !note.trim().isEmpty() || !symptoms.isEmpty() || !moods.isEmpty();
    }

    public static boolean isFlow(Object value) {
        for (String f : FLOWS) if (f.equals(value)) return true;
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DayEntry)) return false;
        DayEntry e = (DayEntry) o;
        return date.equals(e.date) && period == e.period && java.util.Objects.equals(flow, e.flow)
                && symptoms.equals(e.symptoms) && moods.equals(e.moods) && note.equals(e.note);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(date, period, flow, symptoms, moods, note);
    }
}
