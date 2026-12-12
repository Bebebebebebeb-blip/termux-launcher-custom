package com.termux.app.chrome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;

/** Which wallpaper files take the live path and which stay pictures. No device, no decoder. */
public class WallpaperKindTest {

    @Test
    public void knownVideoExtensionsAreLiveWhateverTheirCase() {
        for (String name : new String[]{"a.mp4", "a.MP4", "a.webm", "a.mov", "a.m4v", "a.3gp"}) {
            assertEquals(name, WallpaperKind.VIDEO, WallpaperKind.ofFile(new File(name)));
            assertTrue(name, WallpaperKind.isVideoFile(new File(name)));
        }
    }

    @Test
    public void picturesAndUnknownNamesStayPictures() {
        for (String name : new String[]{"a.png", "a.jpg", "a.gif", "a.mp4.png", "noext", "a."}) {
            assertEquals(name, WallpaperKind.PICTURE, WallpaperKind.ofFile(new File(name)));
            assertFalse(name, WallpaperKind.isVideoFile(new File(name)));
        }
        assertEquals(WallpaperKind.PICTURE, WallpaperKind.ofFile(null));
        assertFalse(WallpaperKind.isVideoFile(null));
    }

    @Test
    public void extensionOfReadsTheLastDotLowerCased() {
        assertEquals(".mp4", WallpaperKind.extensionOf("Clip.MP4"));
        assertEquals(".png", WallpaperKind.extensionOf("archive.tar.png"));
        assertEquals("", WallpaperKind.extensionOf("noext"));
        assertEquals("", WallpaperKind.extensionOf("trailing."));
        assertEquals("", WallpaperKind.extensionOf(null));
    }

    @Test
    public void isVideoExtensionAcceptsTheDotOrNot() {
        assertTrue(WallpaperKind.isVideoExtension(".webm"));
        assertTrue(WallpaperKind.isVideoExtension("WEBM"));
        assertFalse(WallpaperKind.isVideoExtension(".png"));
        assertFalse(WallpaperKind.isVideoExtension(null));
    }
}
