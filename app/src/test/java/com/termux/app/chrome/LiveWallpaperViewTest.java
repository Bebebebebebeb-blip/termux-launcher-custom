package com.termux.app.chrome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.app.Application;
import android.graphics.Rect;
import android.os.Build;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** The cover crop the video is laid out to, and the layer's rest state with nothing to play. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class LiveWallpaperViewTest {

    @Test
    public void aLandscapeVideoCoversAPortraitScreenCroppedEqually() {
        // Scale 200/100 = 2: the video stands 400x200 on a 100x200 screen.
        assertEquals(new Rect(-150, 0, 250, 200),
            LiveWallpaperView.coverRect(100, 200, 200, 100));
    }

    @Test
    public void aPortraitVideoCoversAPortraitScreenCroppedEqually() {
        // Scale 100/50 = 2 exactly: no crop left at all.
        assertEquals(new Rect(0, 0, 100, 200),
            LiveWallpaperView.coverRect(100, 200, 50, 100));
    }

    @Test
    public void anUnknownVideoSizeFillsTheScreen() {
        assertEquals(new Rect(0, 0, 100, 200),
            LiveWallpaperView.coverRect(100, 200, 0, 0));
        assertEquals(new Rect(), LiveWallpaperView.coverRect(0, 0, 200, 100));
    }

    @Test
    public void withNoVideoSetTheLayerIsGoneAndNotLive() {
        LiveWallpaperView view = new LiveWallpaperView(RuntimeEnvironment.getApplication());
        assertEquals(View.GONE, view.getVisibility());
        assertFalse(view.isLiveActive());
        view.setVideoFile(null);
        assertEquals(View.GONE, view.getVisibility());
        assertFalse(view.isLiveActive());
    }
}
