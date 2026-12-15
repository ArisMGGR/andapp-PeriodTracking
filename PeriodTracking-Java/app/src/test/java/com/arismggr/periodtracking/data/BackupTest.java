package com.arismggr.periodtracking.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

public class BackupTest {

    private static Map<String, DayEntry> sampleEntries() {
        Map<String, DayEntry> entries = new TreeMap<>();
        DayEntry a = new DayEntry("2026-11-01");
        a.period = true;
        a.flow = DayEntry.FLOW_HEAVY;
        a.symptoms = Arrays.asList("cramps", "custom:abc-x");
        a.moods = Collections.singletonList("sad");
        a.note = "Ουφ";
        DayEntry b = new DayEntry("2026-11-05");
        b.note = "just a note";
        entries.put(a.date, a);
        entries.put(b.date, b);
        return entries;
    }

    private static Settings sampleSettings() {
        Settings s = new Settings();
        s.language = Settings.LANGUAGE_EL;
        s.reminderDaysBefore = 3;
        s.customSymptoms.add(new Settings.CustomTag("custom:abc-x", "Dizzy"));
        s.markerColor = "teal";
        s.markerShape = "star";
        s.character = "none";
        return s;
    }

    @Test
    public void exportThenImportGivesBackTheSameData() throws Exception {
        Backup.Data restored = Backup.parse(Backup.serialize(sampleEntries(), sampleSettings(), Instant.now()));
        assertEquals(sampleEntries(), restored.entries);
        assertEquals(sampleSettings(), restored.settings);
    }

    private static void assertRejected(String text, String reason) {
        try {
            Backup.parse(text);
            fail("Expected a BackupException for " + text);
        } catch (Backup.BackupException e) {
            if (reason != null) assertEquals(reason, e.reason);
        }
    }

    @Test
    public void rejectsFilesThatAreNotBackupsFromThisApp() {
        assertRejected("not json", null);
        assertRejected("", null);
        assertRejected("{\"hello\": 1}", "wrongApp");
        assertRejected("{\"app\": \"app-PeriodTracking\", \"version\": 99}", "newerVersion");
    }

    @Test
    public void dropsInvalidEntriesAndFixesBadFields() throws Exception {
        String text = "{\"app\":\"app-PeriodTracking\",\"version\":1,"
                + "\"entries\":[{\"date\":\"2026-02-30\",\"period\":true},"
                + "{\"date\":\"2026-03-01\",\"period\":false,\"flow\":\"heavy\",\"symptoms\":[\"a\",5],\"moods\":\"x\"},"
                + "\"garbage\"],"
                + "\"settings\":{\"reminderHour\":99,\"language\":\"fr\",\"markerShape\":\"square\",\"markerColor\":3,\"customMoods\":[{\"id\":\"no-prefix\",\"label\":\"x\"}]}}";
        Backup.Data data = Backup.parse(text);
        assertEquals(Collections.singleton("2026-03-01"), data.entries.keySet());
        DayEntry e = data.entries.get("2026-03-01");
        assertNull(e.flow); // flow without a period is dropped
        assertEquals(Collections.singletonList("a"), e.symptoms);
        assertTrue(e.moods.isEmpty());
        assertEquals(new Settings().reminderHour, data.settings.reminderHour);
        assertEquals(Settings.LANGUAGE_SYSTEM, data.settings.language);
        assertTrue(data.settings.customMoods.isEmpty());
        assertEquals(new Settings().markerShape, data.settings.markerShape);
        assertEquals(new Settings().markerColor, data.settings.markerColor);
    }

    @Test
    public void oldBackupsWithoutAppearanceGetTheDefaults() throws Exception {
        Backup.Data data = Backup.parse("{\"app\":\"app-PeriodTracking\",\"version\":1,\"settings\":{}}");
        assertEquals("red", data.settings.markerColor);
        assertEquals("circle", data.settings.markerShape);
        assertEquals("none", data.settings.character);
    }

    @Test
    public void heartAndCatPickedBeforeTheLockAreReset() throws Exception {
        Backup.Data data = Backup.parse("{\"app\":\"app-PeriodTracking\",\"version\":1,"
                + "\"settings\":{\"markerShape\":\"heart\",\"character\":\"black_cat\"}}");
        assertEquals("circle", data.settings.markerShape);
        assertEquals("none", data.settings.character);
        assertFalse(data.settings.heartUnlocked);
        assertFalse(data.settings.catUnlocked);
    }

    @Test
    public void unlockedHeartAndCatSurviveARoundTrip() throws Exception {
        Settings s = new Settings();
        s.heartUnlocked = true;
        s.catUnlocked = true;
        s.markerShape = "heart";
        s.character = "black_cat";
        Backup.Data data = Backup.parse(Backup.serialize(new TreeMap<>(), s, Instant.EPOCH));
        assertEquals(s, data.settings);
    }

    @Test
    public void passwordsIgnoreCaseAndSpaces() {
        String hash = Settings.hashPassword("sample");
        assertTrue(Settings.passwordMatches(" Sample ", hash));
        assertTrue(Settings.passwordMatches("SAMPLE", hash));
        assertFalse(Settings.passwordMatches("samples", hash));
        assertFalse(Settings.passwordMatches("", hash));
        assertFalse(Settings.passwordMatches(null, hash));
    }

    @Test
    public void storedPasswordsAreSha256Hex() {
        assertTrue(Settings.HEART_PASSWORD.matches("[0-9a-f]{64}"));
        assertTrue(Settings.CAT_PASSWORD.matches("[0-9a-f]{64}"));
        assertFalse(Settings.HEART_PASSWORD.equals(Settings.CAT_PASSWORD));
    }
}
