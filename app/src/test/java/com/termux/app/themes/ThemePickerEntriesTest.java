package com.termux.app.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The theme picker's card list and search, at the pure seam the dialog renders: Live video
 * stands second, after random and before the themes, is the only card when no theme exists,
 * and is surfaced by searching "live" or "video" alike.
 */
public class ThemePickerEntriesTest {

    private static final ThemeStore.Theme RAIN =
        new ThemeStore.Theme("rain", new File("/themes/rain.png"));
    private static final ThemeStore.Theme SUNSET =
        new ThemeStore.Theme("sunset", new File("/themes/sunset.png"));

    private static List<ThemePickerEntries.Entry> build(List<ThemeStore.Theme> themes,
                                                        boolean liveVideoSet) {
        return ThemePickerEntries.build(themes, "Live video", liveVideoSet, new Random(42));
    }

    private static List<ThemePickerEntries.Entry> build() {
        return build(Arrays.asList(RAIN, SUNSET), false);
    }

    private static List<String> labels(List<ThemePickerEntries.Entry> entries) {
        List<String> labels = new ArrayList<>();
        for (ThemePickerEntries.Entry entry : entries) labels.add(entry.label);
        return labels;
    }

    private static ThemePickerEntries.Entry liveVideo(List<ThemePickerEntries.Entry> entries) {
        for (ThemePickerEntries.Entry entry : entries) {
            if (entry.isLiveVideo()) return entry;
        }
        return null;
    }

    @Test
    public void liveVideoStandsSecondAfterRandomBeforeTheThemes() {
        List<ThemePickerEntries.Entry> entries = build();
        assertEquals(Arrays.asList("random", "Live video", "rain", "sunset"), labels(entries));
        assertEquals(ThemePickerEntries.Kind.RANDOM, entries.get(0).kind);
        assertEquals(ThemePickerEntries.Kind.LIVE_VIDEO, entries.get(1).kind);
        assertEquals(ThemePickerEntries.Kind.THEME, entries.get(2).kind);
        assertEquals(ThemePickerEntries.Kind.THEME, entries.get(3).kind);
        assertEquals(RAIN, entries.get(2).theme);
        assertEquals(SUNSET, entries.get(3).theme);
        // Random previews a real theme, as its card always has.
        assertTrue(entries.get(0).theme == RAIN || entries.get(0).theme == SUNSET);
    }

    @Test
    public void liveVideoNeedsNoThemeOnDisk() {
        List<ThemePickerEntries.Entry> entries =
            build(Collections.<ThemeStore.Theme>emptyList(), false);
        assertEquals(Collections.singletonList("Live video"), labels(entries));
        assertEquals(ThemePickerEntries.Kind.LIVE_VIDEO, entries.get(0).kind);
        assertNull(entries.get(0).theme);
    }

    @Test
    public void theLiveVideoEntryCarriesWhetherOneIsSetOnHome() {
        ThemePickerEntries.Entry unset = liveVideo(build());
        assertTrue(unset != null);
        assertFalse(unset.liveVideoSet);
        ThemePickerEntries.Entry set = liveVideo(build(Arrays.asList(RAIN), true));
        assertTrue(set != null);
        assertTrue(set.liveVideoSet);
    }

    @Test
    public void searchingLiveOrVideoSurfacesTheLiveVideoCard() {
        List<ThemePickerEntries.Entry> all = build();
        for (String query : new String[] {"live", "video", "LIVE", "Vid", " live "}) {
            List<ThemePickerEntries.Entry> kept = ThemePickerEntries.filter(all, query);
            assertEquals("one card kept for \"" + query + "\"", 1, kept.size());
            assertTrue("Live video kept for \"" + query + "\"", kept.get(0).isLiveVideo());
        }
    }

    @Test
    public void searchingAThemeNameKeepsOnlyThatTheme() {
        List<ThemePickerEntries.Entry> kept =
            ThemePickerEntries.filter(build(), "rain");
        assertEquals(Collections.singletonList("rain"), labels(kept));
        assertFalse(kept.get(0).isLiveVideo());
    }

    @Test
    public void aBlankOrAbsentQueryKeepsEveryCard() {
        List<ThemePickerEntries.Entry> all = build();
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, "")));
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, "  ")));
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, null)));
    }
}
