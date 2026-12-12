package com.termux.app.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.List;

/**
 * Which media-library rows become theme-picker video cards, and which of them is marked as the
 * video set on Home — at the pure seam {@link LiveVideoLibrary} exposes, without a provider to
 * query. The query itself (permission, newest-first bound) and the posters are the device's to
 * prove; see {@code project-docs/device-checks.md}.
 */
public class LiveVideoLibraryTest {

    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    /** A stored Home video of {@code sizeBytes} bytes under the name the store keeps. */
    private File storedHome(long sizeBytes) throws Exception {
        File file = new File(temporary.getRoot(), "home.mp4");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(new byte[(int) sizeBytes]);
        }
        return file;
    }

    private static ThemePickerEntries.Video video(long id, String name, long sizeBytes) {
        return new ThemePickerEntries.Video(id, name, sizeBytes, false);
    }

    @Test
    public void aUsableRowBecomesAVideo() {
        ThemePickerEntries.Video video = LiveVideoLibrary.fromRow(11, "boykisser-rain.mp4",
            12_000_000, "video/mp4");
        assertNotNull(video);
        assertEquals(11, video.id);
        assertEquals("boykisser-rain.mp4", video.name);
        assertEquals(12_000_000, video.sizeBytes);
        assertFalse(video.current);
    }

    @Test
    public void rowsNamingNothingSettableAreSkipped() {
        assertNull(LiveVideoLibrary.fromRow(0, "clip.mp4", 12_000_000, "video/mp4"));
        assertNull(LiveVideoLibrary.fromRow(1, null, 12_000_000, "video/mp4"));
        assertNull(LiveVideoLibrary.fromRow(1, "  ", 12_000_000, "video/mp4"));
        assertNull(LiveVideoLibrary.fromRow(1, "clip.mp4", 0, "video/mp4"));
        assertNull(LiveVideoLibrary.fromRow(1, "clip.mp4", 1024, "video/mp4"));
        // A container the live pipeline refuses (by name and by type) gets no card.
        assertNull(LiveVideoLibrary.fromRow(1, "clip.mkv", 12_000_000, "video/x-matroska"));
        assertNull(LiveVideoLibrary.fromRow(1, "clip.avi", 12_000_000, "video/x-msvideo"));
    }

    @Test
    public void theUniqueSizeAndExtensionMatchIsMarkedCurrent() throws Exception {
        List<ThemePickerEntries.Video> videos = Arrays.asList(
            video(11, "boykisser-rain.mp4", 5),
            video(12, "teto.mp4", 9));
        List<ThemePickerEntries.Video> marked =
            LiveVideoLibrary.markCurrent(videos, storedHome(5));
        assertTrue(marked.get(0).current);
        assertFalse(marked.get(1).current);
        // The rows themselves are untouched; marking returns a marked copy.
        assertFalse(videos.get(0).current);
    }

    @Test
    public void noStoredVideoMarksNothing() {
        List<ThemePickerEntries.Video> videos =
            Arrays.asList(video(11, "boykisser-rain.mp4", 5));
        for (ThemePickerEntries.Video video : LiveVideoLibrary.markCurrent(videos, null)) {
            assertFalse(video.current);
        }
    }

    @Test
    public void anAmbiguousMatchMarksNothing() throws Exception {
        List<ThemePickerEntries.Video> videos = Arrays.asList(
            video(11, "boykisser-rain.mp4", 5),
            video(12, "boykisser-rain (1).mp4", 5));
        for (ThemePickerEntries.Video video :
                LiveVideoLibrary.markCurrent(videos, storedHome(5))) {
            assertFalse(video.current);
        }
    }

    @Test
    public void aSizeMatchUnderAnotherExtensionMarksNothing() throws Exception {
        List<ThemePickerEntries.Video> videos =
            Arrays.asList(video(11, "boykisser-rain.webm", 5));
        for (ThemePickerEntries.Video video :
                LiveVideoLibrary.markCurrent(videos, storedHome(5))) {
            assertFalse(video.current);
        }
    }
}
