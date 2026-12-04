package com.arismggr.periodtracking.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Settings {
    public static final String LANGUAGE_SYSTEM = "system";
    public static final String LANGUAGE_EN = "en";
    public static final String LANGUAGE_EL = "el";

    /** A user-made symptom or mood tag. */
    public static final class CustomTag {
        /** Always starts with "custom:". */
        public final String id;
        public final String label;

        public CustomTag(String id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof CustomTag && id.equals(((CustomTag) o).id) && label.equals(((CustomTag) o).label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, label);
        }
    }

    public String language = LANGUAGE_SYSTEM;
    public boolean lockEnabled = false;
    public boolean reminderEnabled = true;
    public int reminderDaysBefore = 2;
    public int reminderHour = 9;
    public List<CustomTag> customSymptoms = new ArrayList<>();
    public List<CustomTag> customMoods = new ArrayList<>();

    public Settings copy() {
        Settings s = new Settings();
        s.language = language;
        s.lockEnabled = lockEnabled;
        s.reminderEnabled = reminderEnabled;
        s.reminderDaysBefore = reminderDaysBefore;
        s.reminderHour = reminderHour;
        s.customSymptoms = new ArrayList<>(customSymptoms);
        s.customMoods = new ArrayList<>(customMoods);
        return s;
    }

    public List<CustomTag> customTags(TagKind kind) {
        return kind == TagKind.SYMPTOM ? customSymptoms : customMoods;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Settings)) return false;
        Settings s = (Settings) o;
        return language.equals(s.language) && lockEnabled == s.lockEnabled && reminderEnabled == s.reminderEnabled
                && reminderDaysBefore == s.reminderDaysBefore && reminderHour == s.reminderHour
                && customSymptoms.equals(s.customSymptoms) && customMoods.equals(s.customMoods);
    }

    @Override
    public int hashCode() {
        return Objects.hash(language, lockEnabled, reminderEnabled, reminderDaysBefore, reminderHour, customSymptoms, customMoods);
    }
}
