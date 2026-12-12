package com.termux.app.chrome.wallpaper;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The live video picker must offer the device's whole shared storage, not only the media roots:
 * the primary "Internal storage" root is an advanced root the picker hides unless asked.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LiveVideoDocumentTest {

    private Intent pickerIntent() {
        Context context = ApplicationProvider.getApplicationContext();
        return new LiveVideoDocument().createIntent(context, LiveVideoDocument.mimeTypes());
    }

    @Test
    public void opensADocumentAnyProviderCanServe() {
        Intent intent = pickerIntent();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.getAction());
        assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE));
    }

    @Test
    public void asksThePickerToShowInternalStorage() {
        Intent intent = pickerIntent();
        assertTrue(intent.getBooleanExtra(LiveVideoDocument.EXTRA_SHOW_ADVANCED, false));
        assertTrue(intent.getBooleanExtra(LiveVideoDocument.EXTRA_SHOW_ADVANCED_LEGACY, false));
        assertEquals("android.provider.extra.SHOW_ADVANCED", LiveVideoDocument.EXTRA_SHOW_ADVANCED);
    }

    @Test
    public void offersVideos() {
        Intent intent = pickerIntent();
        assertArrayEquals(new String[] {"video/*"},
            intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES));
        assertArrayEquals(new String[] {"video/*"}, LiveVideoDocument.mimeTypes());
    }

    @Test
    public void mimeTypesIsADefensiveCopy() {
        String[] types = LiveVideoDocument.mimeTypes();
        assertNotSame(types, LiveVideoDocument.mimeTypes());
        types[0] = "image/*";
        assertEquals("video/*", LiveVideoDocument.mimeTypes()[0]);
    }
}
