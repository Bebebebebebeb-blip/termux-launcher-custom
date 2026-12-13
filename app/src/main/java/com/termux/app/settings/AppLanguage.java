package com.termux.app.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * The interface language, picked in Settings → Language: Russian or English, for now.
 *
 * <p>AppCompat owns applying the choice: {@link AppCompatDelegate#setApplicationLocales}
 * recreates every AppCompat activity under the new locale on every API level (the framework's
 * per-app language service only exists from API 33). The pin itself is kept in a small store of
 * our own and handed back to AppCompat at startup by {@link #restore} — this app's AppCompat
 * (1.6.1) has no auto-store switch, and below API 33 there is no framework store to delegate
 * to, so the restore is what makes a picked language survive the process. Nothing else tracks
 * the locale: the resources simply resolve in the chosen language.
 *
 * <p>Until a choice is stored, the system locale stands in as the choice the row shows: a device
 * already in Russian opens on Russian, everything else on English. Picking either pins it.
 */
public final class AppLanguage {

    /** Store and resource-tag value for the Russian choice. */
    public static final String CHOICE_RUSSIAN = "ru";
    /** Store and resource-tag value for the English choice. */
    public static final String CHOICE_ENGLISH = "en";

    /** The pin's own store: written only when the user picks, never from the shown default. */
    private static final String STORE = "app_language_choice";
    private static final String KEY_CHOICE = "choice";

    private AppLanguage() {
    }

    /**
     * Hands a previously pinned choice back to AppCompat; the application calls it once during
     * startup, before any activity exists, so the first frames already wear the picked language.
     * No pin, or a pin AppCompat already holds, is a no-op.
     */
    public static void restore(@NonNull Context context) {
        SharedPreferences store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        String stored = normalizeChoice(store.getString(KEY_CHOICE, null));
        if (store.getString(KEY_CHOICE, null) == null) return;
        if (!stored.equals(appCompatChoice())) applyToAppCompat(stored);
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
        String pinned = appCompatChoice();
        return pinned != null ? pinned
            : choiceForLanguageTag(Locale.getDefault().getLanguage());
    }

    /**
     * Pins {@code choice}: recorded in the store first (so the very next process restores it
     * even if this one dies on the recreate), then handed to AppCompat, which recreates the
     * visible activities under it.
     */
    public static void applyChoice(@NonNull Context context, @NonNull String choice) {
        String normalized = normalizeChoice(choice);
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putString(KEY_CHOICE, normalized).commit();
        applyToAppCompat(normalized);
    }

    private static void applyToAppCompat(@NonNull String choice) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(normalizeChoice(choice)));
    }

    /** The choice AppCompat itself currently holds, or null when it holds none. */
    @Nullable
    private static String appCompatChoice() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (locales.isEmpty()) return null;
        Locale locale = locales.get(0);
        return locale != null ? choiceForLanguageTag(locale.getLanguage()) : null;
    }
}
