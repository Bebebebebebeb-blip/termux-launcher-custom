package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * The frost's anchor. A pane is transformed constantly — the plank tilts it under a finger and the
 * FLIP movement animates its translation — and anchoring the wallpaper frost to a transformed
 * position baked those offsets in: the frost jumped when the pane was touched and stayed shifted
 * after the spring settled, while a strip of the pane showed sharp wallpaper. The one transform
 * the frost does follow is the wall page's slide, reported apart from the anchor, so a page
 * travelling over the wallpaper shows the wallpaper it is over.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.P})
public class PaneGlassBackdropViewTest {

    @Test
    public void theFrostAnchorIgnoresThePlanksTransformsOnTheWayUp() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        FrameLayout paneFrame = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        paneFrame.addView(backdrop);
        root.addView(paneFrame);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 1080, 2000);
        paneFrame.layout(40, 100, 1040, 1900);
        backdrop.layout(0, 0, 1000, 1800);

        int[] settled = new int[2];
        backdrop.layoutOriginOnScreen(settled);

        // Exactly what a press does: the plank tips and slides the pane frame.
        paneFrame.setTranslationX(24f);
        paneFrame.setTranslationY(-8f);
        paneFrame.setRotationY(1.1f);
        paneFrame.setScaleX(0.99f);
        int[] pressed = new int[2];
        backdrop.layoutOriginOnScreen(pressed);

        assertEquals("frost anchor moved with the tilt", settled[0], pressed[0]);
        assertEquals("frost anchor moved with the tilt", settled[1], pressed[1]);
    }

    /**
     * A place sliding across the wall is the page's translation, and the frost has to stay glued
     * to the wallpaper while the page travels over it: the slide is handed back beside the anchor,
     * which itself stays where the layout put it. A tilt inside the page is still not a slide.
     */
    @Test
    public void theFrostAnchorReportsTheWallPagesSlideApartFromItself() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        com.termux.app.wall.PaneWallLayout wall = new com.termux.app.wall.PaneWallLayout(activity);
        FrameLayout page = new FrameLayout(activity);
        FrameLayout paneFrame = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        paneFrame.addView(backdrop);
        page.addView(paneFrame);
        wall.addView(page);
        activity.setContentView(wall);
        wall.layout(0, 0, 1080, 2000);
        page.layout(0, 0, 1080, 2000);
        paneFrame.layout(40, 100, 1040, 1900);
        backdrop.layout(0, 0, 1000, 1800);

        int[] rest = new int[2];
        assertEquals("nothing sliding at rest", 0f, backdrop.layoutOriginOnScreen(rest), 0f);

        page.setTranslationX(-324f);          // the wall mid-slide
        paneFrame.setTranslationX(24f);        // and the plank tipping the pane inside it
        int[] sliding = new int[2];
        float slide = backdrop.layoutOriginOnScreen(sliding);

        assertEquals("the anchor stays where the layout put it", rest[0], sliding[0]);
        assertEquals(rest[1], sliding[1]);
        assertEquals("only the page's slide is reported, never the tilt", -324f, slide, 0f);
    }

    /**
     * Every chrome apply re-dresses every pane, twice a frame. A re-dress with the glass the pane
     * is already wearing has to cost nothing: no shader, no invalidate, and the matrix it has.
     */
    @Test
    public void aReDressWithTheSameGlassChangesNothing() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 40, 60);
        ColorFilter frost = new ColorMatrixColorFilter(new ColorMatrix());

        assertTrue("the first dress is a dress",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, frost));
        assertFalse("the same glass again is not",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, frost));
        assertFalse("and a fresh rect holding the same bounds is still the same glass",
            backdrop.setGlass(frame, new Rect(0, 0, 40, 60), 0x40FF0000, null, 0, 12f, frost));
    }

    /** Everything a real change can move: each one has to reach the pane. */
    @Test
    public void everyRealChangeReDresses() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 40, 60);
        Drawable grain = new ColorDrawable(0x11FFFFFF);
        backdrop.setGlass(frame, frameRect, 0x40FF0000, grain, 30, 12f, null);

        // A freshly blurred wallpaper frame is a new bitmap, which is why identity is enough.
        assertTrue("a new blur frame",
            backdrop.setGlass(Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888), frameRect,
                0x40FF0000, grain, 30, 12f, null));
        assertTrue("a wallpaper alignment change moves the frame's rect",
            backdrop.setGlass(frame, new Rect(0, 8, 40, 68), 0x40FF0000, grain, 30, 12f, null));
        assertTrue("a new tint",
            backdrop.setGlass(frame, frameRect, 0x4000FF00, grain, 30, 12f, null));
        // The grain layer is built fresh per call, so only its strength can tell the two apart.
        assertTrue("a moved grain slider",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, new ColorDrawable(0x22FFFFFF), 45,
                12f, null));
        assertTrue("grain switched off",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, null));
        assertTrue("a new corner radius",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, grain, 30, 20f, null));
        assertTrue("a new frost filter",
            backdrop.setGlass(frame, frameRect, 0x40FF0000, grain, 30, 12f,
                new ColorMatrixColorFilter(new ColorMatrix())));
    }

    /** The anchor still has to follow a real layout move, or the frost stops tracking the pane. */
    @Test
    public void theFrostAnchorFollowsALayoutMove() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        FrameLayout paneFrame = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        paneFrame.addView(backdrop);
        root.addView(paneFrame);
        activity.setContentView(root);
        root.layout(0, 0, 1080, 2000);
        paneFrame.layout(0, 0, 540, 1800);
        backdrop.layout(0, 0, 540, 1800);
        int[] before = new int[2];
        backdrop.layoutOriginOnScreen(before);

        paneFrame.layout(540, 0, 1080, 1800);
        int[] after = new int[2];
        backdrop.layoutOriginOnScreen(after);

        assertEquals(540, after[0] - before[0]);
        assertEquals(0, after[1] - before[1]);
    }

    // ------------------------------------------------------------- retained + crossfaded frame

    /**
     * A miss while a fresh blur is in flight — a radius the editor just settled on, a source the
     * cache is still re-capturing — is not a reason for the pane to go tint-only.
     */
    /**
     * The edge's clearer frame is held as handed, restated for free, dropped by null, and never
     * kept once recycled — and it rides through a re-dress of the frost untouched.
     */
    @Test
    public void theClearFrameIsHeldUntilItIsTakenAway() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Bitmap clear = Bitmap.createBitmap(160, 240, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 160, 240);
        backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, null);
        assertNull("none until one is handed in", backdrop.heldClearFrame());

        backdrop.setClearFrame(clear);
        assertSame(clear, backdrop.heldClearFrame());
        backdrop.setClearFrame(clear);
        assertSame(clear, backdrop.heldClearFrame());
        backdrop.setGlass(Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888), frameRect,
            0x40FF0000, null, 0, 12f, null);
        assertSame("a new frost keeps the clear frame", clear, backdrop.heldClearFrame());

        backdrop.setClearFrame(null);
        assertNull(backdrop.heldClearFrame());
        Bitmap recycled = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        recycled.recycle();
        backdrop.setClearFrame(recycled);
        assertNull("a recycled frame is no frame", backdrop.heldClearFrame());
    }

    @Test
    public void aNullFrameKeepsWhateverThePaneWasAlreadyDrawing() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 40, 60);
        backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, null);

        backdrop.setGlass(null, frameRect, 0x40FF0000, null, 0, 12f, null);

        assertSame("the pane keeps drawing the frame it already had", frame, backdrop.heldFrame());
    }

    @Test
    public void aCrossfadedSwapKeepsTheOldFrameAliveWhileItFades() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Bitmap replacement = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 40, 60);
        backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, null, false);

        backdrop.setGlass(replacement, frameRect, 0x40FF0000, null, 0, 12f, null, true);

        assertSame("the target frame is up right away", replacement, backdrop.heldFrame());
        assertSame("the previous frame is held so the cache cannot recycle it mid-fade",
            frame, backdrop.fadingFrame());
    }

    @Test
    public void aSwapWithoutCrossfadeNeverKeepsAPreviousFrame() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Bitmap replacement = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Rect frameRect = new Rect(0, 0, 40, 60);
        backdrop.setGlass(frame, frameRect, 0x40FF0000, null, 0, 12f, null, false);

        backdrop.setGlass(replacement, frameRect, 0x40FF0000, null, 0, 12f, null, false);

        assertNull("a rotation or a radius change lands outright, nothing to fade from",
            backdrop.fadingFrame());
    }

    @Test
    public void aCrossfadeIsNeverOfferedAcrossAMovedFrameRect() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        Bitmap replacement = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        backdrop.setGlass(frame, new Rect(0, 0, 40, 60), 0x40FF0000, null, 0, 12f, null, false);

        backdrop.setGlass(replacement, new Rect(0, 8, 40, 68), 0x40FF0000, null, 0, 12f, null, true);

        assertNull("the pixels would land in the wrong place, so this still swaps outright",
            backdrop.fadingFrame());
    }

    private static FrameLayout movingPane(Activity activity, PaneGlassBackdropView backdrop) {
        FrameLayout root = new FrameLayout(activity);
        FrameLayout paneFrame = new FrameLayout(activity);
        backdrop.setId(com.termux.R.id.terminal_pane_glass);
        paneFrame.addView(backdrop);
        root.addView(paneFrame);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 1080, 2000);
        paneFrame.layout(40, 100, 1040, 1900);
        backdrop.layout(0, 0, 1000, 1800);
        return paneFrame;
    }

    /** A FLIP move in flight: the glass aims at the pane's on-screen position, then at layout. */
    @Test
    public void aMovingPaneAimsAtItsOnScreenPositionAndSettlesAtLayout() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        FrameLayout paneFrame = movingPane(activity, backdrop);
        int[] layout = new int[2];
        backdrop.layoutOriginOnScreen(layout);

        paneFrame.setTranslationX(-300f);
        paneFrame.setTranslationY(120f);
        PaneGlassMotion.publish(paneFrame);
        int[] moving = new int[2];
        backdrop.layoutOriginOnScreen(moving);
        assertEquals(layout[0] - 300, moving[0]);
        assertEquals(layout[1] + 120, moving[1]);

        paneFrame.setTranslationX(0f);
        paneFrame.setTranslationY(0f);
        PaneGlassMotion.publish(paneFrame);
        int[] landed = new int[2];
        backdrop.layoutOriginOnScreen(landed);
        assertEquals(layout[0], landed[0]);
        assertEquals(layout[1], landed[1]);
    }

    /** The plank's press moves and tips the same frame but never publishes, so it stays out. */
    @Test
    public void aPressWithoutAPublishedMotionStillIgnoresRotationAndScale() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        FrameLayout paneFrame = movingPane(activity, backdrop);
        int[] layout = new int[2];
        backdrop.layoutOriginOnScreen(layout);
        paneFrame.setTranslationX(24f);
        paneFrame.setRotationY(1.1f);
        paneFrame.setScaleX(0.98f);
        int[] pressed = new int[2];
        backdrop.layoutOriginOnScreen(pressed);
        assertEquals(layout[0], pressed[0]);
        assertEquals(layout[1], pressed[1]);
    }

    /** A cancelled animation withdraws its motion, so the aim falls back to the layout. */
    @Test
    public void cancellingTheAnimationWithdrawsTheMotion() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        FrameLayout paneFrame = movingPane(activity, backdrop);
        int[] layout = new int[2];
        backdrop.layoutOriginOnScreen(layout);

        paneFrame.setTranslationX(-300f);
        android.view.ViewPropertyAnimator animator =
            paneFrame.animate().translationX(0f).setDuration(340L);
        PaneGlassMotion.follow(paneFrame, animator);
        animator.start();
        PaneGlassMotion.publish(paneFrame);
        int[] moving = new int[2];
        backdrop.layoutOriginOnScreen(moving);
        assertEquals(layout[0] - 300, moving[0]);

        animator.cancel();
        paneFrame.setTranslationX(-150f);   // a later owner (the plank) moves it; not ours
        int[] after = new int[2];
        backdrop.layoutOriginOnScreen(after);
        assertEquals(layout[0], after[0]);
        assertEquals(layout[1], after[1]);
    }

    /**
     * Over a live wallpaper the slab lets the video through: the poster's frosted frame goes,
     * the tint (transparent here) with it, and only the veil stays — floored, because the
     * measured veil was taken over the poster, and a busy moving picture must not starve the
     * ink of contrast. Native graphics: the assertion is on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void liveVideoPassthroughSkipsThePosterFrameAndFloorsTheVeil() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);

        Bitmap poster = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        android.graphics.Paint red = new android.graphics.Paint();
        red.setColor(0xFFFF0000);
        new Canvas(poster).drawRect(0, 0, 100, 100, red);
        backdrop.setGlass(poster, new Rect(0, 0, 100, 100), android.graphics.Color.TRANSPARENT,
            null, 0, 0f, null);

        Bitmap frosted = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(frosted));
        assertEquals("the poster frost covers the pane", 0xFFFF0000, frosted.getPixel(50, 50));

        assertTrue("starting the passthrough is a change", backdrop.setVideoPassthrough(true));
        assertFalse("and restating it is not", backdrop.setVideoPassthrough(true));
        assertTrue(backdrop.videoPassthrough());

        Bitmap live = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(live));
        int pixel = live.getPixel(50, 50);
        assertEquals("only the floored veil stands over the video", 88,
            android.graphics.Color.alpha(pixel));
        assertEquals(0, android.graphics.Color.red(pixel));
        assertEquals(0, android.graphics.Color.green(pixel));
        assertEquals(0, android.graphics.Color.blue(pixel));

        // The user's Pane dim stands in for that floor: the default is the floor itself, 0
        // removes the veil over the video altogether, and the strongest dim darkens outright.
        assertEquals("the untuned dim is the old floor", 88, backdrop.paneDimAlpha());
        assertTrue("lowering the dim is a change", backdrop.setPaneDimAlpha(0));
        assertFalse("restating it is not", backdrop.setPaneDimAlpha(0));
        Bitmap undimmed = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(undimmed));
        assertEquals("no veil at all over the video", 0,
            android.graphics.Color.alpha(undimmed.getPixel(50, 50)));
        assertTrue("the strongest dim is a change", backdrop.setPaneDimAlpha(255));
        Bitmap darkened = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(darkened));
        assertEquals("the strongest dim stands over the video", 255,
            android.graphics.Color.alpha(darkened.getPixel(50, 50)));
        assertTrue("back to the default is a change", backdrop.setPaneDimAlpha(88));
        Bitmap floored = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(floored));
        assertEquals("and the floor is back", 88,
            android.graphics.Color.alpha(floored.getPixel(50, 50)));

        assertTrue("stopping the passthrough is a change", backdrop.setVideoPassthrough(false));
        Bitmap frostedAgain = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(frostedAgain));
        assertEquals("the frost is back", 0xFFFF0000, frostedAgain.getPixel(50, 50));
    }

    /**
     * The slab cuts its own corners at its own radius, whatever its host does with clipping: a
     * tiling pane's frame carries clipChildren=false and only a float's wrapper clips, so the
     * square frame/tint/grain rects used to escape past the rim arc at every corner. Native
     * graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void theBackdropCutsItsOwnCornersAtItsRadius() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 200, 120);
        backdrop.layout(0, 0, 200, 120);

        Bitmap poster = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888);
        android.graphics.Paint red = new android.graphics.Paint();
        red.setColor(0xFFFF0000);
        new Canvas(poster).drawRect(0, 0, 200, 120, red);
        backdrop.setGlass(poster, new Rect(0, 0, 200, 120), android.graphics.Color.TRANSPARENT,
            null, 0, 30f, null);

        Bitmap drawn = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(drawn));
        assertEquals("the top-left corner is cut", 0,
            android.graphics.Color.alpha(drawn.getPixel(0, 0)));
        assertEquals("the top-right corner is cut", 0,
            android.graphics.Color.alpha(drawn.getPixel(199, 0)));
        assertEquals("the bottom-left corner is cut", 0,
            android.graphics.Color.alpha(drawn.getPixel(0, 119)));
        assertEquals("the bottom-right corner is cut", 0,
            android.graphics.Color.alpha(drawn.getPixel(199, 119)));
        assertEquals("the centre is painted", 0xFFFF0000, drawn.getPixel(100, 60));
        assertEquals("the top straight edge is painted to the view's edge", 0xFFFF0000,
            drawn.getPixel(100, 0));
        assertEquals("the left straight edge is painted to the view's edge", 0xFFFF0000,
            drawn.getPixel(0, 60));

        // A square slab (radius 0) keeps its corners: the clip is the radius's, not a habit.
        backdrop.setGlass(poster, new Rect(0, 0, 200, 120), android.graphics.Color.TRANSPARENT,
            null, 0, 0f, null);
        Bitmap square = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(square));
        assertEquals("radius 0 leaves the corner standing", 0xFFFF0000, square.getPixel(0, 0));
    }

    /**
     * The real tiling seam, which the isolation test above never exercised: it dressed the
     * backdrop after layout, with the radius already in hand. A pane frame is dressed through
     * {@link PaneGlass#apply} when it is inflated — before its first layout, at size 0 — and
     * the activity's style-key memo then never re-dresses it, because no style answer moved.
     * Capping the radius against the frame's size at that moment stored 0 for the pane's
     * whole life, so the own-clip above never engaged and the square frost corners stood
     * past the rim arc in tiling, focused and unfocused alike. Dressed before layout, laid
     * out after, drawn through a clipChildren=false frame: the corners are cut at the rim's
     * radius, clipToShape or not. Native graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void aPaneDressedBeforeLayoutCutsItsCornersAtTheRimsRadius() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Bitmap poster = Bitmap.createBitmap(410, 120, Bitmap.Config.ARGB_8888);
        android.graphics.Paint red = new android.graphics.Paint();
        red.setColor(0xFFFF0000);
        new Canvas(poster).drawRect(0, 0, 410, 120, red);
        PaneSurfaceStyle style = new PaneSurfaceStyle() {
            @Override public boolean isPaneGlassActive() { return true; }
            @Override public Bitmap paneGlassBlurFrame() { return poster; }
            @Override public Rect paneGlassBlurFrameRect() { return new Rect(0, 0, 410, 120); }
            @Override public ColorFilter paneGlassFrostFilter() { return null; }
            @Override public int paneGlassTintColor() { return android.graphics.Color.TRANSPARENT; }
            @Override public Drawable paneGlassGrainLayer() { return null; }
            @Override public int paneGlassGrainStrength() { return 0; }
            @Override public float paneGlassCornerRadiusPx() { return 30f; }
            @Override public int paneGapDp() { return 10; }
        };

        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        // Two tiling panes side by side, as view_terminal_pane.xml inflates them: the frame
        // does not clip its children, one clips to its outline (glass) and one does not.
        PaneContentFrame[] frames = new PaneContentFrame[2];
        boolean[] clipToShape = {true, false};
        for (int i = 0; i < frames.length; i++) {
            PaneContentFrame frame = new PaneContentFrame(activity);
            frame.setClipChildren(false);
            PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
            frame.addView(backdrop);
            root.addView(frame);
            frames[i] = frame;
            // Dressed now — inflated, never laid out, width 0 — exactly as paneFrameFor does.
            assertEquals(0, frame.getWidth());
            assertTrue(PaneGlass.apply(style, frame, backdrop, 30f, true));
            frame.setPaneShape(30f, clipToShape[i]);
        }
        root.measure(0, 0);
        root.layout(0, 0, 410, 120);
        frames[0].layout(0, 0, 200, 120);
        frames[1].layout(210, 0, 410, 120);
        for (PaneContentFrame frame : frames)
            frame.getChildAt(0).layout(0, 0, 200, 120);

        Bitmap drawn = Bitmap.createBitmap(410, 120, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(drawn));
        int[][] corners = {{0, 0}, {199, 0}, {0, 119}, {199, 119}};
        for (int f = 0; f < frames.length; f++) {
            int originX = f * 210;
            for (int[] corner : corners) {
                assertEquals("pane " + f + " corner (" + corner[0] + "," + corner[1]
                        + ") is cut past its rim arc", 0,
                    android.graphics.Color.alpha(
                        drawn.getPixel(originX + corner[0], corner[1])));
            }
            assertEquals("pane " + f + " centre is painted", 0xFFFF0000,
                drawn.getPixel(originX + 100, 60));
            assertEquals("pane " + f + " top straight edge reaches the frame edge", 0xFFFF0000,
                drawn.getPixel(originX + 100, 0));
        }
    }

    /**
     * Over the pinned desktop behind the free windows the slab lets the desktop itself show
     * through, exactly as over live video: the frost and the grain stand down, and the Pane
     * dim's veil is drawn over the desktop — at 0 nothing at all of the slab stands there.
     * Tiled is untouched: with no desktop behind it, a dim of 0 keeps the frost it always
     * kept. Native graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void paneDimZeroOverThePinnedDesktopSkipsFrostGrainAndVeil() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);

        Bitmap poster = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        android.graphics.Paint red = new android.graphics.Paint();
        red.setColor(0xFFFF0000);
        new Canvas(poster).drawRect(0, 0, 100, 100, red);
        backdrop.setGlass(poster, new Rect(0, 0, 100, 100), android.graphics.Color.TRANSPARENT,
            new ColorDrawable(0xFF00FF00), 30, 0f, null);

        Bitmap frosted = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(frosted));
        assertEquals("tiled, the frost under its grain covers the pane", 0xFF00FF00,
            frosted.getPixel(50, 50));

        assertTrue("standing the desktop behind the slab is a change",
            backdrop.setDesktopBehindPassthrough(true));
        assertFalse("and restating it is not", backdrop.setDesktopBehindPassthrough(true));
        assertTrue(backdrop.desktopBehindPassthrough());
        assertFalse("the video's own passthrough stays out of it", backdrop.videoPassthrough());

        assertEquals("at the default dim only the floored veil stands over the desktop",
            PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        assertTrue("lowering the dim is a change", backdrop.setPaneDimAlpha(0));
        assertEquals("at no dim: no veil, no frost and no grain over the desktop", 0,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        assertTrue("the strongest dim is a change", backdrop.setPaneDimAlpha(255));
        assertEquals("and it darkens only the slab, over the desktop showing through it", 255,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        assertTrue("back to no dim is a change", backdrop.setPaneDimAlpha(0));
        assertEquals("and the desktop is clear through the slab again", 0,
            android.graphics.Color.alpha(drawnPixel(backdrop)));

        assertTrue("taking the desktop away is a change",
            backdrop.setDesktopBehindPassthrough(false));
        assertEquals("tiled again, a dim of 0 keeps the frost and grain it always kept",
            0xFF00FF00, drawnPixel(backdrop));
    }

    /** A style answering one measured veil, for the still-wallpaper dim below. */
    private static final class MeasuredVeilStyle implements PaneSurfaceStyle {
        private final int mVeil;
        private final int mDimAlpha;

        MeasuredVeilStyle(int veil) {
            this(veil, PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA);
        }

        MeasuredVeilStyle(int veil, int dimAlpha) {
            mVeil = veil;
            mDimAlpha = dimAlpha;
        }

        @Override public boolean isPaneGlassActive() { return true; }
        @Override public android.graphics.Bitmap paneGlassBlurFrame() { return null; }
        @Override public Rect paneGlassBlurFrameRect() { return new Rect(); }
        @Override public ColorFilter paneGlassFrostFilter() { return null; }
        @Override public int paneGlassTintColor() { return android.graphics.Color.TRANSPARENT; }
        @Override public int paneGlassVeil(Rect rootRect) { return mVeil; }
        @Override public int paneGlassDimAlpha() { return mDimAlpha; }
        @Override public Drawable paneGlassGrainLayer() { return null; }
        @Override public int paneGlassGrainStrength() { return 0; }
        @Override public float paneGlassCornerRadiusPx() { return 0f; }
        @Override public int paneGapDp() { return 0; }
    }

    /**
     * Over a still wallpaper the measure is exact, so the Pane dim may only add to it: at and
     * below the default the measured veil stands untouched, above it the excess darkens the
     * pane up to opaque, and back at the default the measured veil is all there is again.
     * Native graphics: the assertion is on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void paneDimOverAStillOnlyAddsAboveTheDefault() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);
        backdrop.setGlass(null, new Rect(0, 0, 100, 100), android.graphics.Color.TRANSPARENT,
            null, 0, 0f, null);
        backdrop.setVeilSource(new MeasuredVeilStyle(0x40000000));

        assertEquals("the measured veil at the default dim", 0x40,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(0);
        assertEquals("and at no dim: the measure is never lowered", 0x40,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(255);
        assertEquals("the strongest dim darkens a still outright", 255,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(88);
        assertEquals("back at the default the measured veil stands alone", 0x40,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
    }

    /**
     * Over live video a Pane dim of 0 means no dimming at all — not even the measured veil,
     * which was taken over the poster and would otherwise stand at its full alpha. Any dim
     * above 0 keeps the old rule. Over a still the opposite holds (the test above): the
     * measured veil is a floor the slider cannot lower, even at 0. Native graphics: the
     * assertion is on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void paneDimZeroOverLiveVideoRemovesEvenTheMeasuredVeil() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);
        backdrop.setGlass(null, new Rect(0, 0, 100, 100), android.graphics.Color.TRANSPARENT,
            null, 0, 0f, null);
        backdrop.setVeilSource(new MeasuredVeilStyle(0xC0000000));
        backdrop.setVideoPassthrough(true);

        assertEquals("at the default dim the measured veil stands over the video", 0xC0,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(0);
        assertEquals("at no dim there is no veil at all, measured or otherwise", 0,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(1);
        assertEquals("any dim above 0 brings the measured veil back", 0xC0,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
        backdrop.setPaneDimAlpha(255);
        assertEquals("and a dim stronger than the measure stands in its place", 255,
            android.graphics.Color.alpha(drawnPixel(backdrop)));
    }

    /**
     * The whole slab stack at the prefs that buried a live wallpaper: Terminal Opacity at
     * 57 (a tint of alpha 145 over a dark surface), Pane dim at 44, over a dark video frame.
     * With the backdrop's wall dim left out from under the pane (pinned in
     * WallpaperBackdropViewTest), the frame's colours survive the slab recognisably: the
     * blue-dominant cast of the source is still the cast on screen, at roughly the tint and
     * veil's combined transmission — not the few percent the stacked wall dim left behind.
     * Native graphics: the assertion is on drawn pixels over a stand-in video frame.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void atTheDevicePrefsTheVideoFrameSurvivesTheSlab() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        root.addView(backdrop);
        activity.setContentView(root);
        root.measure(0, 0);
        root.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);
        int tint = (145 << 24) | (18 << 16) | (18 << 8) | 22;
        backdrop.setGlass(null, new Rect(0, 0, 100, 100), tint, null, 0, 0f, null);
        backdrop.setVideoPassthrough(true);
        assertTrue(backdrop.setPaneDimAlpha(44));

        Bitmap video = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        android.graphics.Paint paint = new android.graphics.Paint();
        paint.setColor(0xFF2A1E32);   // (42, 30, 50)
        new Canvas(video).drawRect(0, 0, 100, 100, paint);
        backdrop.draw(new Canvas(video));
        int pixel = video.getPixel(50, 50);

        // Tint at 145/255 over the frame, then the veil (black at 44/255) over that.
        int[] source = {42, 30, 50};
        int[] tintRgb = {18, 18, 22};
        int[] actual = {android.graphics.Color.red(pixel), android.graphics.Color.green(pixel),
            android.graphics.Color.blue(pixel)};
        for (int i = 0; i < 3; i++) {
            int expected = Math.round(
                (tintRgb[i] * 145f / 255f + source[i] * 110f / 255f) * 211f / 255f);
            assertTrue("channel " + i + " survives at the slab's own transmission (expected ~"
                + expected + ")", Math.abs(actual[i] - expected) <= 2);
        }
        assertTrue("the frame's blue cast is still the cast on screen",
            actual[2] > actual[0] && actual[0] > actual[1]);
        assertEquals(255, android.graphics.Color.alpha(pixel));
    }

    /**
     * The Pane dim is a pane slab's own: dressing a terminal pane hands it the setting, while
     * dressing a wall page hands it the shipped default only — never the user's setting, at
     * the strongest setting any more than at the default. (The Widgets page pinned as the
     * free windows' desktop zeroes its slab through its own owner; that seam is pinned in
     * WidgetPaneFrameBorderTest.) Native graphics: the final assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void paneDimDressesOnlyTerminalPanesNotWallPages() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        FrameLayout frame = new FrameLayout(activity);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        frame.addView(backdrop);
        root.addView(frame);
        activity.setContentView(root);
        root.layout(0, 0, 100, 100);
        frame.layout(0, 0, 100, 100);
        backdrop.layout(0, 0, 100, 100);

        MeasuredVeilStyle strongest = new MeasuredVeilStyle(0x40000000, 255);
        assertTrue(PaneGlass.apply(strongest, frame, backdrop, 0f, true));
        assertEquals("a terminal pane wears the setting", 255, backdrop.paneDimAlpha());
        backdrop.setVideoPassthrough(true);
        assertEquals("and veils the video through it", 255,
            android.graphics.Color.alpha(drawnPixel(backdrop)));

        assertTrue(PaneGlass.apply(strongest, frame, backdrop, 0f, false));
        assertEquals("a wall page wears none of the setting, only the shipped default",
            PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, backdrop.paneDimAlpha());
        assertEquals("and over the video its veil is that default, not the strongest setting",
            PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA,
            android.graphics.Color.alpha(drawnPixel(backdrop)));

        // Tiled terminal panes are unchanged: still dressed with the setting itself.
        MeasuredVeilStyle starting = new MeasuredVeilStyle(0x40000000,
            PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA);
        assertTrue(PaneGlass.apply(starting, frame, backdrop, 0f, true));
        assertEquals(PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, backdrop.paneDimAlpha());
        MeasuredVeilStyle cleared = new MeasuredVeilStyle(0x40000000, 0);
        assertTrue(PaneGlass.apply(cleared, frame, backdrop, 0f, true));
        assertEquals("a dim of 0 still means no veil on the pane itself", 0,
            backdrop.paneDimAlpha());
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void materialYouFlatSlabDrawsTheFillAndItsHairlineAndIsIdempotent() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        backdrop.layout(0, 0, 100, 100);
        assertTrue(backdrop.setFlatSlab(0xFF102030, 0xFF00FF00, 4f, 0f));
        assertTrue("it is the flat canvas", backdrop.flatSlab());
        assertFalse("the same slab again re-dresses nothing",
            backdrop.setFlatSlab(0xFF102030, 0xFF00FF00, 4f, 0f));

        Bitmap out = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(out));
        assertEquals("the opaque canvas fill", 0xFF102030, out.getPixel(50, 50));
        assertEquals("the hairline sits concentric one stroke in", 0xFF00FF00,
            out.getPixel(2, 50));
        assertEquals("inside the hairline the fill runs on", 0xFF102030, out.getPixel(5, 50));
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void materialYouFlatSlabReleasesTheSampledGlassAndStandsDownOverLiveVideo() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        backdrop.setGlass(frame, new Rect(0, 0, 40, 60), 0x40FF0000, null, 0, 12f, null);
        assertSame("glass holds its frame", frame, backdrop.heldFrame());
        backdrop.setVisibility(android.view.View.VISIBLE);

        assertTrue(backdrop.setFlatSlab(0xFF102030, 0x80FFFFFF, 2f, 12f));
        assertNull("the flat canvas holds no wallpaper frame", backdrop.heldFrame());
        assertNull("nor a crossfade frame", backdrop.fadingFrame());
        assertFalse("and draws no edge for the border to yield to", backdrop.drawsEdge());

        backdrop.layout(0, 0, 100, 100);
        backdrop.setVideoPassthrough(true);
        backdrop.setPaneDimAlpha(64);
        Bitmap out = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(out));
        int pixel = out.getPixel(50, 50);
        assertEquals("over live video only the dim veil survives", 64,
            android.graphics.Color.alpha(pixel));

        backdrop.setVideoPassthrough(false);
        out = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(out));
        assertEquals("back on a still the opaque canvas returns", 0xFF102030,
            out.getPixel(50, 50));
    }

    @Test
    public void releaseGlassResourcesLetsHeldFramesGo() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        Bitmap frame = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888);
        backdrop.setGlass(frame, new Rect(0, 0, 40, 60), 0x40FF0000, null, 0, 12f, null);
        assertSame(frame, backdrop.heldFrame());
        backdrop.releaseGlassResources();
        assertNull(backdrop.heldFrame());
        assertNull(backdrop.fadingFrame());
        backdrop.releaseGlassResources();
        assertNull("releasing twice stays empty", backdrop.heldFrame());
    }

    private static int drawnPixel(PaneGlassBackdropView backdrop) {
        Bitmap still = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        backdrop.draw(new Canvas(still));
        return still.getPixel(50, 50);
    }
}
