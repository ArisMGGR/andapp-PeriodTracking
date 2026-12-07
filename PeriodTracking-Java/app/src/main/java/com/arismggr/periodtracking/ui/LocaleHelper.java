package com.arismggr.periodtracking.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.arismggr.periodtracking.data.AppStore;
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

    /**
     * Keeps the app's language and the saved setting in step. On Android 13+ the language can also be
     * chosen in Android's own settings: that choice is saved. Otherwise the saved language is applied
     * if the app is not already using it (e.g. after importing a backup).
     */
    public static void sync(Context context) {
        AppStore store = AppStore.get(context);
        String saved = store.settings().language;
        if (Build.VERSION.SDK_INT >= 33) {
            String chosen = systemChoice();
            if (chosen != null) {
                if (!chosen.equals(saved)) store.updateSettings(s -> s.language = chosen);
                return;
            }
        }
        String current = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        if (!current.equals(toLocales(saved).toLanguageTags())) apply(saved);
    }

    /** The app's current language as a Settings language, or null if it is not one the app offers. */
    private static String systemChoice() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (locales.isEmpty()) return Settings.LANGUAGE_SYSTEM;
        Locale first = locales.get(0);
        String language = first != null ? first.getLanguage() : "";
        return Settings.LANGUAGE_EN.equals(language) || Settings.LANGUAGE_EL.equals(language) ? language : null;
    }

    /** A context whose resources use the given language (for notifications, which have no activity). */
    public static Context localized(Context context, String language) {
        if (Settings.LANGUAGE_SYSTEM.equals(language)) return context;
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(language));
        return context.createConfigurationContext(config);
    }
}
