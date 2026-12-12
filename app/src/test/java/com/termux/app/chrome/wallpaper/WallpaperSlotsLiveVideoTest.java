package com.termux.app.chrome.wallpaper;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;

/** The staged copy behind a Live video pick: streamed, whitelisted, and gone when it fails. */
public class WallpaperSlotsLiveVideoTest {

    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    private static byte[] bytes(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) b[i] = (byte) (i * 31 + 7);
        return b;
    }

    private static void assertDirEmpty(File dir) {
        String[] left = dir.list();
        assertTrue(dir.getAbsolutePath() + " holds nothing: " + Arrays.toString(left),
            left == null || left.length == 0);
    }

    @Test
    public void thePickIsStreamedToAFreshFileUnderTheVideoExtension() throws IOException {
        byte[] data = bytes(200_000); // past the 8 KiB copy buffer: more than one chunk
        File dir = new File(tmp.getRoot(), "cache");
        File staged = WallpaperSlots.stagedLiveVideoPick(dir, new ByteArrayInputStream(data), ".mp4", 42);
        assertEquals("live-video-pick-42.mp4", staged.getName());
        assertArrayEquals(data, Files.readAllBytes(staged.toPath()));
    }

    @Test
    public void aStampAlreadyTakenMovesToTheNext() throws IOException {
        File dir = tmp.newFolder();
        File taken = new File(dir, "live-video-pick-7.webm");
        assertTrue(taken.createNewFile());
        File staged = WallpaperSlots.stagedLiveVideoPick(dir, new ByteArrayInputStream(bytes(3)), ".webm", 7);
        assertEquals("live-video-pick-8.webm", staged.getName());
        assertEquals(0, taken.length());
    }

    @Test
    public void anUnknownExtensionIsRefusedBeforeAnyByteIsCopied() throws IOException {
        File dir = tmp.newFolder();
        try {
            WallpaperSlots.stagedLiveVideoPick(dir, new ByteArrayInputStream(bytes(3)), ".png", 1);
            fail("a picture extension stages no video");
        } catch (IOException expected) {
            // refused
        }
        assertDirEmpty(dir);
    }

    @Test
    public void anEmptyPickLeavesNothingBehind() throws IOException {
        File dir = tmp.newFolder();
        try {
            WallpaperSlots.stagedLiveVideoPick(dir, new ByteArrayInputStream(new byte[0]), ".mp4", 1);
            fail("an empty pick is no video");
        } catch (IOException expected) {
            // refused
        }
        assertDirEmpty(dir);
    }

    @Test
    public void aStreamThatDiesMidCopyDeletesThePartialFile() throws IOException {
        File dir = tmp.newFolder();
        InputStream dying = new InputStream() {
            private int left = 9000;

            @Override public int read(byte[] b, int off, int len) throws IOException {
                if (left <= 0) throw new IOException("gone");
                int n = Math.min(len, left);
                Arrays.fill(b, off, off + n, (byte) 1);
                left -= n;
                return n;
            }

            @Override public int read() throws IOException {
                throw new IOException("gone");
            }
        };
        try {
            WallpaperSlots.stagedLiveVideoPick(dir, dying, ".mp4", 1);
            fail("a dying stream stages nothing");
        } catch (IOException expected) {
            // the partial file went with it
        }
        assertDirEmpty(dir);
    }
}
