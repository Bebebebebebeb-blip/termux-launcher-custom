package com.termux.app.themes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The theme picker's cards as pure data: the order they stand in and the search that filters
 * them. The dialog renders these and owns every Android view; this class owns which cards
 * exist and what a query keeps, so both can be pinned by a plain unit test.
 *
 * <p>The order is {@code random} first, then <b>Live video</b>, then the themes. Random stays
 * first so the picker's resting selection — and what Enter applies before anything is typed —
 * is exactly what it was before Live video joined it; the two cards that are not themes stand
 * together at the front, and Live video is one arrow-press from random. Live video needs no
 * theme on disk, so it is the only card when there are no themes.
 */
final class ThemePickerEntries {

    /** What a card does when chosen. */
    enum Kind {
        /** Apply a random theme (re-rolled at choose time; the card previews one). */
        RANDOM,
        /** Pick a video for Home through the system document picker. */
        LIVE_VIDEO,
        /** Apply this card's theme. */
        THEME
    }

    /** One card: its label, what it does, and — for Live video — whether one is set on Home. */
    static final class Entry {
        @NonNull final String label;
        @NonNull final Kind kind;
        /** The theme this card applies or previews; null only for {@link Kind#LIVE_VIDEO}. */
        @Nullable final ThemeStore.Theme theme;
        /** Whether a live video is set on Home now; only meaningful for {@link Kind#LIVE_VIDEO}. */
        final boolean liveVideoSet;

        Entry(@NonNull String label, @NonNull Kind kind, @Nullable ThemeStore.Theme theme,
              boolean liveVideoSet) {
            this.label = label;
            this.kind = kind;
            this.theme = theme;
            this.liveVideoSet = liveVideoSet;
        }

        boolean isLiveVideo() {
            return kind == Kind.LIVE_VIDEO;
        }
    }

    private ThemePickerEntries() {}

    /**
     * Every card, in grid order: random (only when a theme exists to roll), Live video, then
     * {@code themes} in their given order. {@code liveVideoLabel} is the caller's localized
     * "Live video"; {@code liveVideoSet} is whether one is already set on Home.
     */
    @NonNull
    static List<Entry> build(@NonNull List<ThemeStore.Theme> themes,
                             @NonNull String liveVideoLabel, boolean liveVideoSet,
                             @NonNull Random random) {
        List<Entry> entries = new ArrayList<>();
        if (!themes.isEmpty()) {
            entries.add(new Entry("random", Kind.RANDOM,
                themes.get(random.nextInt(themes.size())), false));
        }
        entries.add(new Entry(liveVideoLabel, Kind.LIVE_VIDEO, null, liveVideoSet));
        for (ThemeStore.Theme theme : themes) {
            entries.add(new Entry(theme.name, Kind.THEME, theme, false));
        }
        return entries;
    }

    /**
     * The cards a search keeps: every card for a blank query, else those whose label contains
     * the query, case-insensitively. "live" and "video" both keep the Live video card by its
     * label alone.
     */
    @NonNull
    static List<Entry> filter(@NonNull List<Entry> all, @Nullable String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> kept = new ArrayList<>();
        for (Entry entry : all) {
            if (needle.isEmpty() || entry.label.toLowerCase(Locale.ROOT).contains(needle)) {
                kept.add(entry);
            }
        }
        return kept;
    }
}
