package com.termux.app.themes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The theme picker's cards as pure data: the order they stand in and the search that filters
 * them. The dialog renders these and owns every Android view; this class owns which cards
 * exist and what a query keeps, so both can be pinned by a plain unit test.
 *
 * <p>The order is {@code random} first, then <b>Live video</b>, then any discovered live-video
 * files, then the themes. Random stays first so the picker's resting selection — and what Enter
 * applies before anything is typed — is exactly what it was before Live video joined it; the
 * cards that are not themes stand together at the front, and Live video is one arrow-press from
 * random. Live video needs no theme on disk, so it is the only card when there are no themes.
 */
final class ThemePickerEntries {

    /** What a card does when chosen. */
    enum Kind {
        /** Apply a random theme (re-rolled at choose time; the card previews one). */
        RANDOM,
        /** Pick a video for Home through the system document picker. */
        LIVE_VIDEO,
        /** Set this card's discovered video file on Home. */
        LIVE_VIDEO_FILE,
        /** Apply this card's theme. */
        THEME
    }

    /**
     * One discovered video file, as the media library reported it: its row id, its file name
     * and its size, and whether it is the video set on Home now. Enough to show the card and to
     * apply it; nothing is decoded here.
     */
    static final class Video {
        /** The media library row this file stands for. */
        final long id;
        @NonNull final String name;
        final long sizeBytes;
        /** Whether this file is the one set on Home now, matched by size and extension. */
        final boolean current;

        Video(long id, @NonNull String name, long sizeBytes, boolean current) {
            this.id = id;
            this.name = name;
            this.sizeBytes = sizeBytes;
            this.current = current;
        }
    }

    /**
     * One card: its label, what it does, and — for Live video — whether one is set on Home. A
     * {@link Kind#LIVE_VIDEO_FILE} card instead carries its {@link #video}; a theme or random
     * card carries its {@link #theme}.
     */
    static final class Entry {
        @NonNull final String label;
        @NonNull final Kind kind;
        /** The theme this card applies or previews; null unless random or a theme. */
        @Nullable final ThemeStore.Theme theme;
        /** Whether a live video is set on Home now; only meaningful for {@link Kind#LIVE_VIDEO}. */
        final boolean liveVideoSet;
        /** The discovered file this card sets; null unless {@link Kind#LIVE_VIDEO_FILE}. */
        @Nullable final Video video;

        Entry(@NonNull String label, @NonNull Kind kind, @Nullable ThemeStore.Theme theme,
              boolean liveVideoSet, @Nullable Video video) {
            this.label = label;
            this.kind = kind;
            this.theme = theme;
            this.liveVideoSet = liveVideoSet;
            this.video = video;
        }

        boolean isLiveVideo() {
            return kind == Kind.LIVE_VIDEO;
        }

        boolean isLiveVideoFile() {
            return kind == Kind.LIVE_VIDEO_FILE;
        }

        /** Whether this card's file is the video set on Home now. */
        boolean isCurrentLiveVideo() {
            return video != null && video.current;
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
        return build(themes, liveVideoLabel, liveVideoSet,
            Collections.<Video>emptyList(), random);
    }

    /**
     * Every card, in grid order, with the discovered {@code videos} standing between the Live
     * video card and the themes, in their given order.
     */
    @NonNull
    static List<Entry> build(@NonNull List<ThemeStore.Theme> themes,
                             @NonNull String liveVideoLabel, boolean liveVideoSet,
                             @NonNull List<Video> videos, @NonNull Random random) {
        List<Entry> entries = new ArrayList<>();
        if (!themes.isEmpty()) {
            entries.add(new Entry("random", Kind.RANDOM,
                themes.get(random.nextInt(themes.size())), false, null));
        }
        entries.add(new Entry(liveVideoLabel, Kind.LIVE_VIDEO, null, liveVideoSet, null));
        insertVideos(entries, videos);
        for (ThemeStore.Theme theme : themes) {
            entries.add(new Entry(theme.name, Kind.THEME, theme, false, null));
        }
        return entries;
    }

    /**
     * Stand {@code videos} immediately after the Live video card, replacing any video cards
     * already standing there — so a discovery that lands after the dialog opened answers in
     * place instead of doubling, and a list built without videos gains them at their proper
     * place. A list with no Live video card takes them at its end.
     */
    static void insertVideos(@NonNull List<Entry> entries, @NonNull List<Video> videos) {
        int insertAt = entries.size();
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).isLiveVideoFile()) {
                entries.remove(i);
            } else if (entries.get(i).isLiveVideo()) {
                insertAt = i + 1;
            }
        }
        List<Entry> cards = new ArrayList<>();
        for (Video video : videos) {
            cards.add(new Entry(video.name, Kind.LIVE_VIDEO_FILE, null, false, video));
        }
        entries.addAll(Math.min(insertAt, entries.size()), cards);
    }

    /**
     * What choosing {@code pack} reads in the icon-choice list, external packs included by
     * their own labels there: the settings' pack by default, then the built-in styles.
     */
    @NonNull
    static String iconPackChoiceLabel(@NonNull ThemeIconPack pack) {
        switch (pack.kind) {
            case ORIGINAL: return "Original icons";
            case SYSTEM: return "System icons";
            case GLASS: return "Glass icons";
            default: return "Use my current icon pack";
        }
    }

    /**
     * The line under a theme card's name saying what rides along with it: its icon choice
     * when it makes one (an external pack reads plainly as "Icon pack"; its name stands in
     * the choice list that sets it) and each config kind it carries, joined with " · ".
     * Empty when the theme is a bare picture, as most are.
     */
    @NonNull
    static String themeStateLine(@NonNull ThemeStore.Theme theme) {
        List<String> parts = new ArrayList<>();
        switch (theme.iconPack.kind) {
            case ORIGINAL: parts.add(iconPackChoiceLabel(theme.iconPack)); break;
            case SYSTEM: parts.add(iconPackChoiceLabel(theme.iconPack)); break;
            case GLASS: parts.add(iconPackChoiceLabel(theme.iconPack)); break;
            case EXTERNAL: parts.add("Icon pack"); break;
            default: break;
        }
        List<String> kinds = new ArrayList<>();
        for (ThemeConfigs.Payload payload : theme.configs) {
            if (!kinds.contains(payload.kind)) kinds.add(payload.kind);
        }
        for (String kind : kinds) parts.add(kind + " config");
        StringBuilder line = new StringBuilder();
        for (String part : parts) {
            if (line.length() > 0) line.append(" · ");
            line.append(part);
        }
        return line.toString();
    }

    /**
     * The cards a search keeps: every card for a blank query, else those whose label contains
     * the query, case-insensitively. "live" and "video" both keep the Live video card by its
     * label alone, and a video file is found by its name.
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
