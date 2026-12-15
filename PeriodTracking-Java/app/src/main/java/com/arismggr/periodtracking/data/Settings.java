package com.arismggr.periodtracking.data;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Settings {
    public static final String LANGUAGE_SYSTEM = "system";
    public static final String LANGUAGE_EN = "en";
    public static final String LANGUAGE_EL = "el";

    /** Ids of the period marker colours, shapes and home-page characters (see ui.Appearance). */
    public static final String[] MARKER_COLORS = {"red", "pink", "purple", "blue", "teal", "orange"};
    public static final String[] MARKER_SHAPES = {"heart", "circle", "star", "flower", "drop"};
    public static final String[] CHARACTERS = {"none", "black_cat"};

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
    public String markerColor = "red";
    public String markerShape = "circle";
    public String character = "none";
    /** The heart marker and the black cat are locked behind a password until unlocked once. */
    public boolean heartUnlocked = false;
    public boolean catUnlocked = false;

    /**
     * SHA-256 (lower-case hex) of the passwords for the locked appearance options, so the
     * passwords themselves are not in the source. Typed text is trimmed and lower-cased first.
     */
    public static final String HEART_PASSWORD =
            "851cfc3d60d379af774e1e92dbd0648dd2f512ef1894ccd182ec5e05239b6f50";
    public static final String CAT_PASSWORD =
            "7db9fb780c3486879b3e7bdb2149abd60dd50d357407fcbe04a9fc8de626d635";

    /** True if {@code typed} (ignoring case and surrounding spaces) hashes to {@code passwordHash}. */
    public static boolean passwordMatches(String typed, String passwordHash) {
        if (typed == null || passwordHash == null) return false;
        byte[] actual = hashPassword(typed).getBytes(StandardCharsets.US_ASCII);
        byte[] expected = passwordHash.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actual, expected);
    }

    /** SHA-256 of the trimmed, lower-cased text, as lower-case hex. */
    static String hashPassword(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }

    /** Picks that are still locked are swapped for the defaults. */
    public void dropLockedChoices() {
        if ("heart".equals(markerShape) && !heartUnlocked) markerShape = "circle";
        if ("black_cat".equals(character) && !catUnlocked) character = "none";
    }

    public Settings copy() {
        Settings s = new Settings();
        s.language = language;
        s.lockEnabled = lockEnabled;
        s.reminderEnabled = reminderEnabled;
        s.reminderDaysBefore = reminderDaysBefore;
        s.reminderHour = reminderHour;
        s.customSymptoms = new ArrayList<>(customSymptoms);
        s.customMoods = new ArrayList<>(customMoods);
        s.markerColor = markerColor;
        s.markerShape = markerShape;
        s.character = character;
        s.heartUnlocked = heartUnlocked;
        s.catUnlocked = catUnlocked;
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
                && customSymptoms.equals(s.customSymptoms) && customMoods.equals(s.customMoods)
                && markerColor.equals(s.markerColor) && markerShape.equals(s.markerShape) && character.equals(s.character)
                && heartUnlocked == s.heartUnlocked && catUnlocked == s.catUnlocked;
    }

    @Override
    public int hashCode() {
        return Objects.hash(language, lockEnabled, reminderEnabled, reminderDaysBefore, reminderHour, customSymptoms, customMoods,
                markerColor, markerShape, character, heartUnlocked, catUnlocked);
    }
}
