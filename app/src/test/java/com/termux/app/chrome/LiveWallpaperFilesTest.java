package com.termux.app.chrome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.os.Build;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.file.Files;

/** The stored Home video's file half: one video at a time, replaced whole, cleared whole. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class LiveWallpaperFilesTest {

    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private Application app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        LiveWallpaperFiles.clear(app);
    }

    private File source(String name, byte... bytes) throws Exception {
        File file = temporary.newFile(name);
        Files.write(file.toPath(), bytes);
        return file;
    }

    @Test
    public void store_keepsOneVideoWithTheSourceExtension() throws Exception {
        File video = source("clip.WEBM", new byte[]{1, 2, 3});
        assertTrue(LiveWallpaperFiles.store(app, video));

        File stored = LiveWallpaperFiles.currentFile(app);
        assertNotNull(stored);
        assertEquals("home.webm", stored.getName());
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(stored.toPath()));
        // The user's file is copied, never moved.
        assertTrue(video.isFile());
    }

    @Test
    public void store_replacesTheEarlierVideoAndClearTakesItAway() throws Exception {
        assertTrue(LiveWallpaperFiles.store(app, source("first.mp4", new byte[]{1})));
        assertTrue(LiveWallpaperFiles.store(app, source("second.mov", new byte[]{2, 2})));

        File stored = LiveWallpaperFiles.currentFile(app);
        assertNotNull(stored);
        assertEquals("home.mov", stored.getName());
        assertArrayEquals(new byte[]{2, 2}, Files.readAllBytes(stored.toPath()));

        LiveWallpaperFiles.clear(app);
        assertNull(LiveWallpaperFiles.currentFile(app));
    }

    @Test
    public void store_refusesAMissingOrEmptySource() throws Exception {
        assertFalse(LiveWallpaperFiles.store(app, new File(temporary.getRoot(), "missing.mp4")));
        assertFalse(LiveWallpaperFiles.store(app, source("empty.mp4")));
        assertNull(LiveWallpaperFiles.currentFile(app));
    }
}
