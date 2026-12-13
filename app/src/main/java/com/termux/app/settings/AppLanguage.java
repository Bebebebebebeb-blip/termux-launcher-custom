package com.termux.app.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * The interface language, picked in Settings → Language: Russian or English, for now.
 *
 * <p>AppCompat owns the choice: {@link #enableAutoStore()} lets it persist the pinned locale,
 * and {@link AppCompatDelegate#setApplicationLocales} recreates every AppCompat activity under
 * the new locale on every API level. The framework's per-app language service only exists from
 * API 33; below it AppCompat's own storage is what {@code attachBaseContext} reads on the way
 * back up. Nothing else in the app tracks the locale: the resources simply resolve in the chosen
 * language, and a fresh process re-reads the same store.
 *
 * <p>Until a choice is stored, the system locale stands in as the choice the row shows: a device
 * already in Russian opens on Russian, everything else on English. Picking either pins it.
 */
public final class AppLanguage {

    /** Store and resource-tag value for the Russian choice. */
    public static final String CHOICE_RUSSIAN = "ru";
    /** Store and resource-tag value for the English choice. */
    public static final String CHOICE_ENGLISH = "en";

    private AppLanguage() {
    }

    /**
     * Lets AppCompat persist a pinned choice and reapply it in the next process. This matters
     * below API 33, where there is no framework per-app language store for AppCompat to delegate
     * to; the application calls it once during startup.
     */
    public static void enableAutoStore() {
        AppCompatDelegate.setAutoStoreLocales(true);
    }

    /** The choice a stored value or a locale language tag names: Russian only when it says so. */
    @NonNull
    public static String choiceForLanguageTag(@Nullable String languageTag) {
        if (languageTag != null
            && (CHOICE_RUSSIAN.equals(languageTag) || languageTag.startsWith("ru-")
                || languageTag.startsWith("ru_"))) {
            return CHOICE_RUSSIAN;
        }
        return CHOICE_ENGLISH;
    }

    /** A stored choice held to the two the picker offers. */
    @NonNull
    public static String normalizeChoice(@Nullable String choice) {
        return CHOICE_RUSSIAN.equals(choice) ? CHOICE_RUSSIAN : CHOICE_ENGLISH;
    }

    /**
     * The choice in force: the pinned per-app locale when there is one, else the device locale
     * read the same way — the row shows what the interface is actually drawn in.
     */
    @NonNull
    public static String currentChoice() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (!locales.isEmpty()) {
            Locale locale = locales.get(0);
            if (locale != null) return choiceForLanguageTag(locale.getLanguage());
        }
        return choiceForLanguageTag(Locale.getDefault().getLanguage());
    }

    /** Pins {@code choice} as the app locale; AppCompat recreates the visible activities. */
    public static void applyChoice(@NonNull String choice) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(normalizeChoice(choice)));
    }
}
