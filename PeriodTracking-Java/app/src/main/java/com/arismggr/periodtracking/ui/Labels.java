package com.arismggr.periodtracking.ui;

import android.content.Context;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.DayEntry;
import com.arismggr.periodtracking.data.Settings;
import com.arismggr.periodtracking.data.TagKind;

import java.time.LocalDate;

/** Turns stored ids and dates into text in the current language. */
public final class Labels {
    private Labels() {}

    public static String tag(Context c, Settings settings, TagKind kind, String id) {
        if (id.startsWith("custom:")) {
            for (Settings.CustomTag tag : settings.customTags(kind)) if (tag.id.equals(id)) return tag.label;
            return id;
        }
        int res = builtInTagRes(kind, id);
        return res != 0 ? c.getString(res) : id;
    }

    private static int builtInTagRes(TagKind kind, String id) {
        if (kind == TagKind.SYMPTOM) {
            switch (id) {
                case "cramps": return R.string.symptom_cramps;
                case "headache": return R.string.symptom_headache;
                case "bloating": return R.string.symptom_bloating;
                case "acne": return R.string.symptom_acne;
                case "tenderBreasts": return R.string.symptom_tender_breasts;
                case "backPain": return R.string.symptom_back_pain;
                case "fatigue": return R.string.symptom_fatigue;
                case "nausea": return R.string.symptom_nausea;
                default: return 0;
            }
        }
        switch (id) {
            case "happy": return R.string.mood_happy;
            case "calm": return R.string.mood_calm;
            case "sad": return R.string.mood_sad;
            case "irritable": return R.string.mood_irritable;
            case "anxious": return R.string.mood_anxious;
            case "energetic": return R.string.mood_energetic;
            default: return 0;
        }
    }

    public static String flow(Context c, String flow) {
        if (DayEntry.FLOW_LIGHT.equals(flow)) return c.getString(R.string.flow_light);
        if (DayEntry.FLOW_HEAVY.equals(flow)) return c.getString(R.string.flow_heavy);
        return c.getString(R.string.flow_medium);
    }

    /** "29 November 2026" */
    public static String date(Context c, String key) {
        LocalDate d = Dates.parse(key);
        String month = c.getResources().getStringArray(R.array.months_in_date)[d.getMonthValue() - 1];
        return d.getDayOfMonth() + " " + month + " " + d.getYear();
    }

    /** "Sunday, 29 November 2026" */
    public static String dayTitle(Context c, String key) {
        String weekday = c.getResources().getStringArray(R.array.weekdays_long)[Dates.weekdayMondayFirst(key)];
        return weekday + ", " + date(c, key);
    }
}
