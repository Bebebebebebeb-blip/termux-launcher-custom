package com.termux.app.chrome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** When the self-drawn wallpaper shows, what it keeps, and when it gets out of the way. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class WallpaperBackdropViewTest {

    private static final Rect PORTRAIT = new Rect(0, 0, 100, 200);
    private static final Rect LANDSCAPE = new Rect(0, 0, 200, 100);
    private static final int DIM = 0x80000000;

    private WallpaperBackdropView backdrop;

    @Before
    public void setUp() {
        backdrop = new WallpaperBackdropView((Application) RuntimeEnvironment.getApplication());
        layout(backdrop, PORTRAIT.width(), PORTRAIT.height());
    }

    private static void layout(@androidx.annotation.NonNull View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static Bitmap frame(@androidx.annotation.NonNull Rect rect) {
        return Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888);
    }

    @Test
    public void startsOutOfTheWayWithNothingToShow() {
        assertEquals(View.INVISIBLE, backdrop.getVisibility());
        assertNull(backdrop.heldFrame());
        assertFalse(backdrop.isOpaque());
    }

    @Test
    public void aFrameShowsOpaqueAndIsHeldForTheCache() {
        Bitmap wallpaper = frame(PORTRAIT);
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertSame(wallpaper, backdrop.heldFrame());
        assertTrue(backdrop.isOpaque());
    }

    @Test
    public void noFrameYetLeavesTheSystemWallpaperShowing() {
        backdrop.showFrame(null, PORTRAIT, DIM);
        assertEquals(View.INVISIBLE, backdrop.getVisibility());
        assertNull(backdrop.heldFrame());
    }

    @Test
    public void aPendingFrameKeepsTheOneAlreadyUpWhileTheGeometryHolds() {
        Bitmap wallpaper = frame(PORTRAIT);
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);
        backdrop.showFrame(null, PORTRAIT, DIM);
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertSame(wallpaper, backdrop.heldFrame());
    }

    @Test
    public void aMovedFrameRectDropsTheHeldFrameRatherThanShowItShifted() {
        backdrop.showFrame(frame(PORTRAIT), PORTRAIT, DIM);
        layout(backdrop, LANDSCAPE.width(), LANDSCAPE.height());
        backdrop.showFrame(null, LANDSCAPE, DIM);
        assertEquals(View.INVISIBLE, backdrop.getVisibility());
        assertNull(backdrop.heldFrame());
    }

    @Test
    public void aRecycledFrameIsNeverDrawn() {
        Bitmap wallpaper = frame(PORTRAIT);
        wallpaper.recycle();
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);
        assertEquals(View.INVISIBLE, backdrop.getVisibility());
        assertNull(backdrop.heldFrame());
    }

    @Test
    public void dimOnlyHoldsNoFrameWhileALiveWallpaperPlaysUnderneath() {
        backdrop.showFrame(frame(PORTRAIT), PORTRAIT, DIM);
        backdrop.showDimOnly(PORTRAIT, DIM);
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertNull("the live layer below is the picture, so no poster frame is held",
            backdrop.heldFrame());
        assertFalse(backdrop.isOpaque());

        // A poster frame after the video goes away stands again as before.
        Bitmap poster = frame(PORTRAIT);
        backdrop.showFrame(poster, PORTRAIT, DIM);
        assertSame(poster, backdrop.heldFrame());
        assertTrue(backdrop.isOpaque());
    }

    /**
     * While a live video plays, the panes showing it through their own slab are left out of
     * the backdrop's dim: the slab's tint and veil are the dim there, exactly as a still
     * slab's frame substitutes its own picture. The dim still covers everything else, an
     * overlap of two holes stays undimmed, and the poster coming back (or the backdrop
     * hiding) takes the holes with it. Native graphics: the assertions are on drawn pixels
     * over a stand-in video frame.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void dimOnlyLeavesExcludedPanesUndimmedOverTheVideo() {
        List<Rect> holes = new ArrayList<>(Arrays.asList(new Rect(25, 50, 75, 150)));
        backdrop.showDimOnly(PORTRAIT, 0xDE000000, holes);   // the wall dim at 87%
        holes.get(0).setEmpty();   // the caller's scratch may move on; the backdrop copied it
        assertEquals(1, backdrop.dimOnlyExclusionCount());

        Bitmap video = frame(PORTRAIT);
        android.graphics.Paint paint = new android.graphics.Paint();
        paint.setColor(0xFF2A1E32);   // a dark frame's stand-in: (42, 30, 50)
        new android.graphics.Canvas(video).drawRect(0, 0, PORTRAIT.width(), PORTRAIT.height(), paint);
        backdrop.draw(new android.graphics.Canvas(video));

        int inside = video.getPixel(50, 100);
        assertEquals("inside the pane the video is undimmed by the backdrop",
            0xFF2A1E32, inside);
        int outside = video.getPixel(10, 10);
        assertEquals("outside the pane the wall dim still stands at full strength",
            255, Color.alpha(outside));
        assertTrue("outside is dimmed to a thirteenth of itself",
            Math.abs(Color.red(outside) - 42 * 33 / 255) <= 2
                && Math.abs(Color.green(outside) - 30 * 33 / 255) <= 2
                && Math.abs(Color.blue(outside) - 50 * 33 / 255) <= 2);

        // Two holes overlapping (stacked free panes) stay undimmed in the overlap too.
        backdrop.showDimOnly(PORTRAIT, 0xDE000000,
            Arrays.asList(new Rect(0, 50, 60, 150), new Rect(40, 50, 100, 150)));
        Bitmap again = frame(PORTRAIT);
        new android.graphics.Canvas(again).drawRect(0, 0, PORTRAIT.width(), PORTRAIT.height(), paint);
        backdrop.draw(new android.graphics.Canvas(again));
        assertEquals("the overlap of two holes is undimmed as well", 0xFF2A1E32,
            again.getPixel(50, 100));

        // The poster back: its dim covers the whole frame again, holes gone.
        backdrop.showFrame(frame(PORTRAIT), PORTRAIT, DIM);
        assertEquals("a poster frame carries no holes", 0, backdrop.dimOnlyExclusionCount());
        backdrop.showDimOnly(PORTRAIT, DIM, Arrays.asList(new Rect(25, 50, 75, 150)));
        backdrop.hide();
        assertEquals("hiding takes the holes with it", 0, backdrop.dimOnlyExclusionCount());
    }

    @Test
    public void hidingLetsGoOfTheFrameSoTheCacheCanRecycleIt() {
        backdrop.showFrame(frame(PORTRAIT), PORTRAIT, DIM);
        backdrop.hide();
        assertEquals(View.INVISIBLE, backdrop.getVisibility());
        assertNull(backdrop.heldFrame());
        assertFalse(backdrop.isOpaque());
    }

    @Test
    public void aFrameThatDoesNotCoverTheViewIsNotClaimedOpaque() {
        Rect halfHeight = new Rect(0, 0, PORTRAIT.width(), PORTRAIT.height() / 2);
        backdrop.showFrame(frame(halfHeight), halfHeight, Color.TRANSPARENT);
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertFalse(backdrop.isOpaque());
    }

    /**
     * A managed wallpaper's frame is wider than the screen by the parallax's whole travel and
     * anchored at the screen's left edge, so it covers the view at every offset the pan reaches.
     */
    @Test
    public void aWideParallaxFrameStillCoversTheViewAndFollowsTheOffset() {
        Rect wide = new Rect(0, 0, PORTRAIT.width() * 3 / 2, PORTRAIT.height());
        WallpaperParallax parallax = new WallpaperParallax();
        backdrop.setParallax(parallax);
        backdrop.showFrame(frame(wide), wide, DIM);
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        assertTrue(backdrop.isOpaque());
        assertTrue("an offset the pan can reach is accepted", parallax.setOffsetPx(50f));
        assertFalse("and the same offset again is not a move", parallax.setOffsetPx(50f));
        assertTrue(backdrop.isOpaque());
    }

    // ------------------------------------------------------------- crossfade

    @Test
    public void aCrossfadedSwapKeepsTheOldFrameAliveWhileItFades() {
        Bitmap wallpaper = frame(PORTRAIT);
        Bitmap replacement = frame(PORTRAIT);
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);

        backdrop.showFrame(replacement, PORTRAIT, DIM, true);

        assertSame("the target frame is up right away for the next obtain() to compare against",
            replacement, backdrop.heldFrame());
        assertSame("the previous frame is still held so the cache cannot recycle it mid-fade",
            wallpaper, backdrop.fadingFrame());
    }

    @Test
    public void aSwapWithoutCrossfadeNeverKeepsAPreviousFrame() {
        Bitmap wallpaper = frame(PORTRAIT);
        Bitmap replacement = frame(PORTRAIT);
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);

        backdrop.showFrame(replacement, PORTRAIT, DIM, false);

        assertSame(replacement, backdrop.heldFrame());
        assertNull("a rotation or a radius change lands outright, nothing to fade from",
            backdrop.fadingFrame());
    }

    @Test
    public void aCrossfadeIsNeverOfferedAcrossAMovedFrameRect() {
        Bitmap wallpaper = frame(PORTRAIT);
        backdrop.showFrame(wallpaper, PORTRAIT, DIM);
        layout(backdrop, LANDSCAPE.width(), LANDSCAPE.height());

        backdrop.showFrame(frame(LANDSCAPE), LANDSCAPE, DIM, true);

        assertNull("the pixels would land in the wrong place, so this still swaps outright",
            backdrop.fadingFrame());
    }

    @Test
    public void theFirstFrameEverShownNeverFadesFromAnything() {
        backdrop.showFrame(frame(PORTRAIT), PORTRAIT, DIM, true);
        assertNull(backdrop.fadingFrame());
    }

    @Test
    public void destRectIsTheFrameRectMinusTheLaidOutOrigin() {
        Rect dest = new Rect();
        // The decor's rect reaches under the status bar; the view sits below it at (10, 30). The
        // origin is the laid-out one, so a root the editor has scaled to 0.76 changes nothing.
        WallpaperBackdropView.destFor(new Rect(0, 0, 100, 200), 10, 30, dest);
        assertEquals(new Rect(-10, -30, 90, 170), dest);
    }
}
