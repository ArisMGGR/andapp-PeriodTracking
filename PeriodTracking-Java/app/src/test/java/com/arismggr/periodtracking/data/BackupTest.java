package com.arismggr.periodtracking.data;

import static org.junit.Assert.assertEquals;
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
                + "\"settings\":{\"reminderHour\":99,\"language\":\"fr\",\"customMoods\":[{\"id\":\"no-prefix\",\"label\":\"x\"}]}}";
        Backup.Data data = Backup.parse(text);
        assertEquals(Collections.singleton("2026-03-01"), data.entries.keySet());
        DayEntry e = data.entries.get("2026-03-01");
        assertNull(e.flow); // flow without a period is dropped
        assertEquals(Collections.singletonList("a"), e.symptoms);
        assertTrue(e.moods.isEmpty());
        assertEquals(new Settings().reminderHour, data.settings.reminderHour);
        assertEquals(Settings.LANGUAGE_SYSTEM, data.settings.language);
        assertTrue(data.settings.customMoods.isEmpty());
    }
}
