package com.arismggr.periodtracking.ui;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.arismggr.periodtracking.data.Settings;

import java.util.Locale;

/** The app's language: the phone's language, or English / Greek chosen in Settings. */
public final class LocaleHelper {
    private LocaleHelper() {}

    private static LocaleListCompat toLocales(String language) {
        return Settings.LANGUAGE_SYSTEM.equals(language)
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(language);
    }

    /** Switches the app's language. Open screens are recreated in the new language. */
    public static void apply(String language) {
        AppCompatDelegate.setApplicationLocales(toLocales(language));
    }

    /** Applies the saved language if the app is not already using it (e.g. after importing a backup). */
    public static void sync(String language) {
        String current = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        if (!current.equals(toLocales(language).toLanguageTags())) apply(language);
    }

    /** A context whose resources use the given language (for notifications, which have no activity). */
    public static Context localized(Context context, String language) {
        if (Settings.LANGUAGE_SYSTEM.equals(language)) return context;
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(language));
        return context.createConfigurationContext(config);
    }
}
