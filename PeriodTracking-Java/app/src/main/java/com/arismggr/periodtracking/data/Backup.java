package com.arismggr.periodtracking.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The JSON format used for backup files and for the app's own storage.
 * It is the same format the earlier React Native version of the app wrote, so old backups still import.
 */
public final class Backup {
    public static final String APP_ID = "app-PeriodTracking";
    public static final int VERSION = 1;

    private Backup() {}

    public static final class Data {
        public final TreeMap<String, DayEntry> entries;
        public final Settings settings;

        Data(TreeMap<String, DayEntry> entries, Settings settings) {
            this.entries = entries;
            this.settings = settings;
        }
    }

    /** Thrown when a file is not a backup from this app. {@link #reason} is "notJson", "wrongApp" or "newerVersion". */
    public static final class BackupException extends Exception {
        public final String reason;

        public BackupException(String reason) {
            super(reason);
            this.reason = reason;
        }
    }

    // ----- Writing -----

    public static String serialize(Map<String, DayEntry> entries, Settings settings, Instant now) {
        try {
            JSONObject file = new JSONObject();
            file.put("app", APP_ID);
            file.put("version", VERSION);
            file.put("exportedAt", now.toString());
            file.put("entries", entriesToJson(entries));
            file.put("settings", settingsToJson(settings));
            return file.toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Entries as a JSON array sorted by date. */
    public static JSONArray entriesToJson(Map<String, DayEntry> entries) throws JSONException {
        JSONArray list = new JSONArray();
        for (DayEntry e : new TreeMap<>(entries).values()) {
            JSONObject o = new JSONObject();
            o.put("date", e.date);
            o.put("period", e.period);
            o.put("flow", e.flow == null ? JSONObject.NULL : e.flow);
            o.put("symptoms", new JSONArray(e.symptoms));
            o.put("moods", new JSONArray(e.moods));
            o.put("note", e.note);
            list.put(o);
        }
        return list;
    }

    public static JSONObject settingsToJson(Settings s) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("language", s.language);
        o.put("lockEnabled", s.lockEnabled);
        o.put("reminderEnabled", s.reminderEnabled);
        o.put("reminderDaysBefore", s.reminderDaysBefore);
        o.put("reminderHour", s.reminderHour);
        o.put("customSymptoms", tagsToJson(s.customSymptoms));
        o.put("customMoods", tagsToJson(s.customMoods));
        o.put("markerColor", s.markerColor);
        o.put("markerShape", s.markerShape);
        o.put("character", s.character);
        o.put("heartUnlocked", s.heartUnlocked);
        o.put("catUnlocked", s.catUnlocked);
        return o;
    }

    private static JSONArray tagsToJson(List<Settings.CustomTag> tags) throws JSONException {
        JSONArray list = new JSONArray();
        for (Settings.CustomTag t : tags) list.put(new JSONObject().put("id", t.id).put("label", t.label));
        return list;
    }

    // ----- Reading (lenient: bad fields are fixed or dropped) -----

    /** Parses a backup file's text. */
    public static Data parse(String text) throws BackupException {
        Object data;
        try {
            data = new org.json.JSONTokener(text).nextValue();
        } catch (JSONException e) {
            throw new BackupException("notJson");
        }
        if (!(data instanceof JSONObject) || !APP_ID.equals(((JSONObject) data).opt("app"))) {
            throw new BackupException("wrongApp");
        }
        JSONObject file = (JSONObject) data;
        Object version = file.opt("version");
        if (!(version instanceof Number) || ((Number) version).doubleValue() > VERSION) {
            throw new BackupException("newerVersion");
        }
        return new Data(parseEntries(file.opt("entries")), parseSettings(file.opt("settings")));
    }

    /** Accepts a list of entries or an object keyed by date. */
    public static TreeMap<String, DayEntry> parseEntries(Object raw) {
        List<Object> list = new ArrayList<>();
        if (raw instanceof JSONArray) {
            JSONArray a = (JSONArray) raw;
            for (int i = 0; i < a.length(); i++) list.add(a.opt(i));
        } else if (raw instanceof JSONObject) {
            JSONObject o = (JSONObject) raw;
            for (Iterator<String> it = o.keys(); it.hasNext(); ) list.add(o.opt(it.next()));
        }
        TreeMap<String, DayEntry> entries = new TreeMap<>();
        for (Object item : list) {
            DayEntry e = parseEntry(item);
            if (e != null) entries.put(e.date, e);
        }
        return entries;
    }

    private static DayEntry parseEntry(Object raw) {
        if (!(raw instanceof JSONObject)) return null;
        JSONObject r = (JSONObject) raw;
        Object date = r.opt("date");
        if (!Dates.isDateKey(date)) return null;
        DayEntry e = new DayEntry((String) date);
        e.period = Boolean.TRUE.equals(r.opt("period"));
        Object flow = r.opt("flow");
        e.flow = e.period && DayEntry.isFlow(flow) ? (String) flow : null;
        e.symptoms = stringList(r.opt("symptoms"));
        e.moods = stringList(r.opt("moods"));
        Object note = r.opt("note");
        e.note = note instanceof String ? (String) note : "";
        return e;
    }

    private static List<String> stringList(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof JSONArray) {
            JSONArray a = (JSONArray) value;
            for (int i = 0; i < a.length(); i++) if (a.opt(i) instanceof String) out.add((String) a.opt(i));
        }
        return out;
    }

    private static int intIn(Object v, int min, int max, int fallback) {
        if (!(v instanceof Number)) return fallback;
        double d = ((Number) v).doubleValue();
        if (d != Math.rint(d) || d < min || d > max) return fallback;
        return (int) d;
    }

    private static String oneOf(Object v, String[] allowed, String fallback) {
        for (String a : allowed) if (a.equals(v)) return a;
        return fallback;
    }

    private static List<Settings.CustomTag> parseTags(Object value) {
        List<Settings.CustomTag> out = new ArrayList<>();
        if (!(value instanceof JSONArray)) return out;
        JSONArray a = (JSONArray) value;
        for (int i = 0; i < a.length(); i++) {
            if (!(a.opt(i) instanceof JSONObject)) continue;
            JSONObject t = (JSONObject) a.opt(i);
            Object id = t.opt("id");
            Object label = t.opt("label");
            if (id instanceof String && ((String) id).startsWith("custom:") && label instanceof String) {
                out.add(new Settings.CustomTag((String) id, (String) label));
            }
        }
        return out;
    }

    public static Settings parseSettings(Object raw) {
        Settings defaults = new Settings();
        if (!(raw instanceof JSONObject)) return defaults;
        JSONObject r = (JSONObject) raw;
        Settings s = new Settings();
        Object language = r.opt("language");
        s.language = Settings.LANGUAGE_EN.equals(language) || Settings.LANGUAGE_EL.equals(language)
                ? (String) language : Settings.LANGUAGE_SYSTEM;
        s.lockEnabled = Boolean.TRUE.equals(r.opt("lockEnabled"));
        Object reminder = r.opt("reminderEnabled");
        s.reminderEnabled = reminder instanceof Boolean ? (Boolean) reminder : defaults.reminderEnabled;
        s.reminderDaysBefore = intIn(r.opt("reminderDaysBefore"), 0, 7, defaults.reminderDaysBefore);
        s.reminderHour = intIn(r.opt("reminderHour"), 0, 23, defaults.reminderHour);
        s.customSymptoms = parseTags(r.opt("customSymptoms"));
        s.customMoods = parseTags(r.opt("customMoods"));
        s.markerColor = oneOf(r.opt("markerColor"), Settings.MARKER_COLORS, defaults.markerColor);
        s.markerShape = oneOf(r.opt("markerShape"), Settings.MARKER_SHAPES, defaults.markerShape);
        s.character = oneOf(r.opt("character"), Settings.CHARACTERS, defaults.character);
        s.heartUnlocked = Boolean.TRUE.equals(r.opt("heartUnlocked"));
        s.catUnlocked = Boolean.TRUE.equals(r.opt("catUnlocked"));
        s.dropLockedChoices(); // older data picked heart / cat before they were locked
        return s;
    }
}
