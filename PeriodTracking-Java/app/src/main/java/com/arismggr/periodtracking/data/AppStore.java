package com.arismggr.periodtracking.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The app's data: logged days and settings, kept in memory and saved to the app's private
 * SharedPreferences on every change. Screens listen for changes with {@link #addListener}.
 * All methods must be called on the main thread.
 */
public final class AppStore {
    private static final String TAG = "AppStore";
    private static final String PREFS = "periodtracking";
    private static final String ENTRIES_KEY = "entries.v1";
    private static final String SETTINGS_KEY = "settings.v1";
    private static final String PET_KEY = "pet.v1";

    private static AppStore instance;

    private final SharedPreferences prefs;
    private TreeMap<String, DayEntry> entries = new TreeMap<>();
    private Settings settings = new Settings();
    private Pet pet;
    private final List<Runnable> listeners = new ArrayList<>();

    /** Set when saved data could not be read and could not be copied aside: saving would destroy it. */
    private boolean saveBlocked;

    private Prediction cachedPrediction;
    private String cachedPredictionDay;

    public static synchronized AppStore get(Context context) {
        if (instance == null) instance = new AppStore(context.getApplicationContext());
        return instance;
    }

    private AppStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String rawEntries = prefs.getString(ENTRIES_KEY, null);
        String rawSettings = prefs.getString(SETTINGS_KEY, null);
        try {
            if (rawEntries != null) entries = Backup.parseEntries(new JSONArray(rawEntries));
            if (rawSettings != null) settings = Backup.parseSettings(new JSONObject(rawSettings));
        } catch (JSONException e) {
            Log.e(TAG, "Failed to load saved data", e);
            // Keep the unreadable data under separate keys so the next save cannot overwrite it.
            SharedPreferences.Editor copy = prefs.edit();
            if (rawEntries != null) copy.putString(ENTRIES_KEY + ".unreadable", rawEntries);
            if (rawSettings != null) copy.putString(SETTINGS_KEY + ".unreadable", rawSettings);
            if (!copy.commit()) saveBlocked = true;
        }
        String rawPet = prefs.getString(PET_KEY, null);
        pet = loadPet(rawPet);
        if (rawPet == null) savePet(); // so a new pet's bars keep draining from now, across restarts
        if (rawSettings != null && lockedChoiceWasReset(rawSettings)) changed(); // save the reset
    }

    /** True if the stored settings picked the heart or the cat before they were unlocked. */
    private boolean lockedChoiceWasReset(String raw) {
        try {
            JSONObject o = new JSONObject(raw);
            return !settings.markerShape.equals(o.optString("markerShape", settings.markerShape))
                    || !settings.character.equals(o.optString("character", settings.character));
        } catch (JSONException e) {
            return false;
        }
    }

    private static Pet loadPet(String raw) {
        long now = System.currentTimeMillis();
        try {
            return raw != null ? Pet.fromJson(new JSONObject(raw), now) : Pet.fresh(now);
        } catch (JSONException e) {
            return Pet.fresh(now);
        }
    }

    // ----- Reading -----

    public Map<String, DayEntry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    /** A copy of the day's entry, or an empty one. */
    public DayEntry entry(String date) {
        DayEntry e = entries.get(date);
        return e != null ? e.copy() : new DayEntry(date);
    }

    /** A copy of the settings; change them with {@link #updateSettings}. */
    public Settings settings() {
        return settings.copy();
    }

    /** The prediction for today's date (recomputed after a change or when the date changes). */
    public Prediction prediction() {
        String today = Dates.todayKey();
        if (cachedPrediction == null || !today.equals(cachedPredictionDay)) {
            cachedPrediction = Prediction.predict(entries, today);
            cachedPredictionDay = today;
        }
        return cachedPrediction;
    }

    // ----- The home-page character -----

    public interface PetEditor {
        void edit(Pet pet);
    }

    /** The character's state; read it, change it with {@link #updatePet}. */
    public Pet pet() {
        return pet;
    }

    public void updatePet(PetEditor editor) {
        editor.edit(pet);
        savePet();
        for (Runnable l : new ArrayList<>(listeners)) l.run();
    }

    private void savePet() {
        try {
            prefs.edit().putString(PET_KEY, pet.toJson().toString()).apply();
        } catch (JSONException e) {
            Log.e(TAG, "Failed to save pet", e);
        }
    }

    // ----- Changing -----

    public interface SettingsEditor {
        void edit(Settings s);
    }

    public void saveEntry(DayEntry entry) {
        DayEntry clean = entry.copy();
        if (!clean.period) clean.flow = null;
        clean.note = clean.note.replaceAll("\\s+$", "");
        if (clean.equals(entries.get(clean.date)) || (clean.isEmpty() && !entries.containsKey(clean.date))) return;
        if (clean.isEmpty()) entries.remove(clean.date);
        else entries.put(clean.date, clean);
        changed();
    }

    public void clearEntry(String date) {
        if (entries.remove(date) != null) changed();
    }

    public void updateSettings(SettingsEditor editor) {
        Settings next = settings.copy();
        editor.edit(next);
        if (next.equals(settings)) return;
        settings = next;
        changed();
    }

    /** Creates a custom tag (or finds one with the same name) and returns its id, or null for an empty label. */
    public String addCustomTag(TagKind kind, String label) {
        String trimmed = label.trim();
        if (trimmed.isEmpty()) return null;
        for (Settings.CustomTag tag : settings.customTags(kind)) {
            if (tag.label.equalsIgnoreCase(trimmed)) return tag.id;
        }
        Settings.CustomTag tag = new Settings.CustomTag(makeTagId(trimmed), trimmed);
        updateSettings(s -> s.customTags(kind).add(tag));
        return tag.id;
    }

    /** Deletes a custom tag and removes it from every day. */
    public void removeCustomTag(TagKind kind, String id) {
        settings.customTags(kind).removeIf(tag -> tag.id.equals(id));
        TreeMap<String, DayEntry> next = new TreeMap<>();
        for (DayEntry e : entries.values()) {
            DayEntry updated = e.copy();
            (kind == TagKind.SYMPTOM ? updated.symptoms : updated.moods).remove(id);
            if (!updated.isEmpty()) next.put(updated.date, updated);
        }
        entries = next;
        changed();
    }

    public void replaceAll(Map<String, DayEntry> newEntries, Settings newSettings) {
        entries = new TreeMap<>(newEntries);
        settings = newSettings.copy();
        settings.dropLockedChoices();
        changed();
    }

    public void deleteAll() {
        entries = new TreeMap<>();
        settings = new Settings();
        changed();
    }

    // ----- Listeners -----

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private void changed() {
        cachedPrediction = null;
        if (saveBlocked) {
            for (Runnable l : new ArrayList<>(listeners)) l.run();
            return;
        }
        try {
            prefs.edit()
                    .putString(ENTRIES_KEY, Backup.entriesToJson(entries).toString())
                    .putString(SETTINGS_KEY, Backup.settingsToJson(settings).toString())
                    .apply();
        } catch (JSONException e) {
            Log.e(TAG, "Failed to save data", e);
        }
        for (Runnable l : new ArrayList<>(listeners)) l.run();
    }

    private static String makeTagId(String label) {
        String slug = label.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "-");
        if (slug.length() > 20) slug = slug.substring(0, 20);
        return "custom:" + Long.toString(System.currentTimeMillis(), 36) + "-" + slug;
    }
}
