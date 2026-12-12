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
 * and is surfaced by searching "live" or "video" alike. Discovered live videos stand between
 * the Live video card and the themes, are found by their file names, and the one set on Home
 * carries its mark; with none discovered, the cards stand exactly as they did before.
 */
public class ThemePickerEntriesTest {

    private static final ThemeStore.Theme RAIN =
        new ThemeStore.Theme("rain", new File("/themes/rain.png"));
    private static final ThemeStore.Theme SUNSET =
        new ThemeStore.Theme("sunset", new File("/themes/sunset.png"));

    private static final ThemePickerEntries.Video RAIN_VIDEO =
        new ThemePickerEntries.Video(11, "boykisser-rain.mp4", 12_000_000, true);
    private static final ThemePickerEntries.Video TETO_VIDEO = new ThemePickerEntries.Video(12,
        "Teto Miku Halloween devils animation meme (h264 1280x960).mp4", 8_000_000, false);

    private static List<ThemePickerEntries.Entry> build(List<ThemeStore.Theme> themes,
                                                        boolean liveVideoSet) {
        return ThemePickerEntries.build(themes, "Live video", liveVideoSet, new Random(42));
    }

    private static List<ThemePickerEntries.Entry> build(List<ThemeStore.Theme> themes,
                                                        boolean liveVideoSet,
                                                        List<ThemePickerEntries.Video> videos) {
        return ThemePickerEntries.build(themes, "Live video", liveVideoSet, videos,
            new Random(42));
    }

    private static List<ThemePickerEntries.Video> videos() {
        return Arrays.asList(RAIN_VIDEO, TETO_VIDEO);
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

    private static ThemePickerEntries.Entry videoFile(List<ThemePickerEntries.Entry> entries,
                                                      long id) {
        for (ThemePickerEntries.Entry entry : entries) {
            if (entry.isLiveVideoFile() && entry.video != null && entry.video.id == id) {
                return entry;
            }
        }
        return null;
    }

    @Test
    public void videosStandAfterTheLiveVideoCardBeforeTheThemes() {
        List<ThemePickerEntries.Entry> entries =
            build(Arrays.asList(RAIN, SUNSET), true, videos());
        assertEquals(Arrays.asList("random", "Live video", "boykisser-rain.mp4",
                "Teto Miku Halloween devils animation meme (h264 1280x960).mp4", "rain",
                "sunset"),
            labels(entries));
        assertEquals(ThemePickerEntries.Kind.LIVE_VIDEO_FILE, entries.get(2).kind);
        assertEquals(ThemePickerEntries.Kind.LIVE_VIDEO_FILE, entries.get(3).kind);
        assertEquals(RAIN_VIDEO, entries.get(2).video);
        assertEquals(TETO_VIDEO, entries.get(3).video);
        assertNull(entries.get(2).theme);
        // The chooser card is still second, and still the one that is not a file.
        assertTrue(entries.get(1).isLiveVideo());
        assertFalse(entries.get(1).isLiveVideoFile());
    }

    @Test
    public void videosNeedNoThemeOnDiskEither() {
        List<ThemePickerEntries.Entry> entries = build(
            Collections.<ThemeStore.Theme>emptyList(), true, videos());
        assertEquals(Arrays.asList("Live video", "boykisser-rain.mp4",
                "Teto Miku Halloween devils animation meme (h264 1280x960).mp4"),
            labels(entries));
    }

    @Test
    public void noVideosLeavesTheCardsAsTheyWere() {
        List<ThemePickerEntries.Entry> entries = build(Arrays.asList(RAIN, SUNSET), false,
            Collections.<ThemePickerEntries.Video>emptyList());
        assertEquals(labels(build()), labels(entries));
        for (ThemePickerEntries.Entry entry : entries) {
            assertFalse(entry.isLiveVideoFile());
        }
    }

    @Test
    public void theSetVideoCarriesItsMarkAndNoOtherDoes() {
        List<ThemePickerEntries.Entry> entries =
            build(Arrays.asList(RAIN), true, videos());
        ThemePickerEntries.Entry rain = videoFile(entries, 11);
        ThemePickerEntries.Entry teto = videoFile(entries, 12);
        assertTrue(rain != null);
        assertTrue(teto != null);
        assertTrue(rain.isCurrentLiveVideo());
        assertFalse(teto.isCurrentLiveVideo());
        assertFalse(liveVideo(entries).isCurrentLiveVideo());
    }

    @Test
    public void searchingAVideoNameFindsThatVideo() {
        List<ThemePickerEntries.Entry> all =
            build(Arrays.asList(RAIN, SUNSET), true, videos());
        assertEquals(Collections.singletonList("boykisser-rain.mp4"),
            labels(ThemePickerEntries.filter(all, "boykisser")));
        assertEquals(Collections.singletonList(
                "Teto Miku Halloween devils animation meme (h264 1280x960).mp4"),
            labels(ThemePickerEntries.filter(all, "TETO")));
    }

    @Test
    public void searchingLiveOrVideoStillSurfacesOnlyTheChooserCard() {
        List<ThemePickerEntries.Entry> all =
            build(Arrays.asList(RAIN, SUNSET), true, videos());
        for (String query : new String[] {"live", "video"}) {
            List<ThemePickerEntries.Entry> kept = ThemePickerEntries.filter(all, query);
            assertEquals("one card kept for \"" + query + "\"", 1, kept.size());
            assertTrue(kept.get(0).isLiveVideo());
        }
    }

    @Test
    public void insertedVideosReplaceInsteadOfDoubling() {
        List<ThemePickerEntries.Entry> entries = build();
        ThemePickerEntries.insertVideos(entries, videos());
        ThemePickerEntries.insertVideos(entries,
            Collections.singletonList(TETO_VIDEO));
        assertEquals(Arrays.asList("random", "Live video",
                "Teto Miku Halloween devils animation meme (h264 1280x960).mp4", "rain",
                "sunset"),
            labels(entries));
    }

    private static ThemeStore.Theme packed(String name, ThemeIconPack pack,
                                           ThemeConfigs.Payload... configs) {
        return new ThemeStore.Theme(name, new File("/themes/" + name + ".png"),
            new File("/themes/" + name), pack, Arrays.asList(configs));
    }

    private static ThemeConfigs.Payload fastfetchConfig() {
        return new ThemeConfigs.Payload("fastfetch",
            new File("/themes/rain/configs/fastfetch/config.jsonc"), "config.jsonc");
    }

    @Test
    public void aBareThemesStateLineIsEmpty() {
        assertEquals("", ThemePickerEntries.themeStateLine(RAIN));
        assertEquals("", ThemePickerEntries.themeStateLine(
            packed("plain", ThemeIconPack.NONE)));
    }

    @Test
    public void theStateLineNamesWhatTheThemeCarries() {
        assertEquals("Glass icons · fastfetch config",
            ThemePickerEntries.themeStateLine(
                packed("rain", ThemeIconPack.GLASS, fastfetchConfig())));
        assertEquals("Original icons", ThemePickerEntries.themeStateLine(
            packed("rain", ThemeIconPack.ORIGINAL)));
        assertEquals("System icons", ThemePickerEntries.themeStateLine(
            packed("rain", ThemeIconPack.SYSTEM)));
        assertEquals("Icon pack", ThemePickerEntries.themeStateLine(
            packed("rain", ThemeIconPack.external("pack.theme"))));
        assertEquals("fastfetch config", ThemePickerEntries.themeStateLine(
            packed("rain", ThemeIconPack.NONE, fastfetchConfig())));
    }

    @Test
    public void theChoiceListNamesTheDefaultAndTheStyles() {
        assertEquals("Use my current icon pack",
            ThemePickerEntries.iconPackChoiceLabel(ThemeIconPack.NONE));
        assertEquals("Original icons",
            ThemePickerEntries.iconPackChoiceLabel(ThemeIconPack.ORIGINAL));
        assertEquals("System icons",
            ThemePickerEntries.iconPackChoiceLabel(ThemeIconPack.SYSTEM));
        assertEquals("Glass icons",
            ThemePickerEntries.iconPackChoiceLabel(ThemeIconPack.GLASS));
    }

    @Test
    public void aBlankOrAbsentQueryKeepsEveryCard() {
        List<ThemePickerEntries.Entry> all = build();
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, "")));
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, "  ")));
        assertEquals(labels(all), labels(ThemePickerEntries.filter(all, null)));
    }
}
