package com.termux.app.wall;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.app.terminal.PaneGlassBackdropView;
import com.termux.app.terminal.PaneSurfaceStyle;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * The Widgets page's frame line. On glass it is the slab's lit rim; with the glass off but the
 * border preference on it is the terminal's plain stroke, drawn on the page itself so it moves
 * with the page and gives the border drag that pages the wall the same line to find here as on
 * the terminal. With neither, the page wears nothing.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class WidgetPaneFrameBorderTest {

    @org.junit.Before
    public void useLegacyGlassForTheseAssertions() {
        com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.build(org.robolectric.RuntimeEnvironment.getApplication(), false).setSurfaceRenderingMode(
            com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP.SURFACE_RENDERING_GLASS);
    }

    @org.junit.After
    public void restoreFlatDefault() {
        com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.build(org.robolectric.RuntimeEnvironment.getApplication(), false).setSurfaceRenderingMode(
            com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
    }

    private static final int WIDTH = 600;
    private static final int HEIGHT = 800;

    private static WidgetPaneFrame page(Activity activity) {
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        WidgetPaneFrame page = (WidgetPaneFrame) LayoutInflater.from(activity)
            .inflate(R.layout.view_widget_pane, null);
        page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, WIDTH, HEIGHT);
        return page;
    }

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    @Test
    public void theBorderPreferenceDressesThePageWithAPlainLineWithoutGlass() {
        WidgetPaneFrame page = page(activity());
        page.applyStyle(new Style(false, true));
        assertNotNull("the plain stroke", page.getForeground());
        PaneGlassBackdropView glass = page.findViewById(R.id.widget_pane_glass);
        assertEquals("no slab without the glass", View.GONE, glass.getVisibility());
    }

    @Test
    public void withNeitherTheGlassNorTheBorderThePageWearsNothing() {
        WidgetPaneFrame page = page(activity());
        page.applyStyle(new Style(true, true));
        assertNotNull(page.getForeground());
        page.applyStyle(new Style(false, false));
        assertNull(page.getForeground());
    }

    @Test
    public void theLineGoesWhenThePreferenceIsSwitchedOff() {
        WidgetPaneFrame page = page(activity());
        page.applyStyle(new Style(false, true));
        assertNotNull(page.getForeground());
        page.applyStyle(new Style(false, false));
        assertNull(page.getForeground());
    }

    @Test
    public void theSlabIsUndimmedWhileThePageIsThePinnedDesktop() {
        // The Pane dim belongs to the little floating panes. While this page stands behind
        // them as their desktop its slab draws with no dim veil at all — and a re-dress,
        // which restates the wall page's shipped default, must not bring it back.
        WidgetPaneFrame page = page(activity());
        page.applyStyle(new Style(true, true));
        assertEquals(PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, page.backdropDimAlpha());

        page.setBackdropUndimmed(true);
        assertEquals(0, page.backdropDimAlpha());
        page.applyStyle(new Style(true, true));
        assertEquals("still undimmed after a re-dress", 0, page.backdropDimAlpha());

        page.setBackdropUndimmed(false);
        assertEquals(PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, page.backdropDimAlpha());
    }

    /**
     * While the live video plays, this page's slab shows it through instead of its frosted
     * poster — the terminal panes' passthrough, on the wall page's own dim: veiled at the
     * shipped 88 as a place, unveiled while pinned as the free windows' desktop. A still
     * wallpaper keeps the frost in both states, exactly as before. The stand-in video is
     * (42, 30, 50) under a tint of 0, so the passthrough pixels are the veil's alone.
     * Native graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void theVideoShowsThroughTheSlabWhileItPlays() {
        WidgetPaneFrame page = page(activity());
        Bitmap poster = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        poster.eraseColor(0xFFFF0000);
        PosterStyle style = new PosterStyle(poster);
        page.applyStyle(style);
        // The slab starts GONE in view_widget_pane.xml, so the harness's first layout left it
        // unsized; a window lays a newly shown child out before drawing it, and this manual
        // harness must do the same or the slab draws nothing at all.
        page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, WIDTH, HEIGHT);
        PaneGlassBackdropView glass = page.findViewById(R.id.widget_pane_glass);
        assertEquals("the slab was laid out by the dress", WIDTH, glass.getWidth());

        assertEquals("still: the frosted poster stands", 0xFFFF0000, drawOver(glass));
        assertFalse(page.videoPassthrough());

        page.setVideoPassthrough(true);
        assertTrue(page.videoPassthrough());
        int veiled = drawOver(glass);
        int[] video = {42, 30, 50};
        int[] channels = {android.graphics.Color.red(veiled), android.graphics.Color.green(veiled),
            android.graphics.Color.blue(veiled)};
        for (int i = 0; i < 3; i++) {
            int expected = Math.round(video[i] * (255 - PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA)
                / 255f);
            assertTrue("the video survives at the wall page's dim (channel " + i + ", expected ~"
                + expected + ")", Math.abs(channels[i] - expected) <= 2);
        }

        page.applyStyle(style);
        assertTrue("a re-dress keeps the passthrough", page.videoPassthrough());
        assertEquals("and the video still shows through", veiled, drawOver(glass));

        page.setBackdropUndimmed(true);
        assertEquals("pinned, no veil stands over the video", 0xFF2A1E32, drawOver(glass));

        page.setVideoPassthrough(false);
        assertEquals("the video gone, the frost stands again — pinned or not",
            0xFFFF0000, drawOver(glass));

        page.setBackdropUndimmed(false);
        assertEquals(PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, page.backdropDimAlpha());
    }

    /**
     * Material You dresses the Home page from the flat canvas while a still stands — but an
     * opaque fill over a playing video hides the picture the passthrough exists to show (seen
     * on pong: the page as a black sheet, the video only below it). Live, the page stands down
     * from the canvas and dresses as glass does, the slab showing the video through; when the
     * video stops the canvas returns. Native graphics: the live pixel is drawn.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void materialYouLetsTheLiveVideoShowThroughTheHomePage() {
        Activity activity = activity();
        TermuxAppSharedPreferences preferences =
            TermuxAppSharedPreferences.build(activity, false);
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        try {
            WidgetPaneFrame page = page(activity);
            Bitmap poster = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
            poster.eraseColor(0xFFFF0000);
            page.applyStyle(new PosterStyle(poster));
            PaneGlassBackdropView glass = page.findViewById(R.id.widget_pane_glass);
            assertEquals("still in Material You: the flat canvas, no slab",
                View.GONE, glass.getVisibility());
            assertNotNull("still: the canvas fill stands", page.getBackground());

            page.setVideoPassthrough(true);
            page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
            page.layout(0, 0, WIDTH, HEIGHT);
            assertEquals("live in Material You: the slab shows", View.VISIBLE,
                glass.getVisibility());
            assertNull("live: no opaque canvas over the video", page.getBackground());
            assertEquals("the slab was laid out by the dress", WIDTH, glass.getWidth());
            int veiled = drawOver(glass);
            int[] video = {42, 30, 50};
            int[] channels = {android.graphics.Color.red(veiled),
                android.graphics.Color.green(veiled), android.graphics.Color.blue(veiled)};
            for (int i = 0; i < 3; i++) {
                int expected = Math.round(video[i]
                    * (255 - PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA) / 255f);
                assertTrue("the video survives at the wall page's dim (channel " + i
                    + ", expected ~" + expected + ")",
                    Math.abs(channels[i] - expected) <= 2);
            }

            page.setVideoPassthrough(false);
            assertEquals("the video gone, the canvas returns", View.GONE,
                glass.getVisibility());
            assertNotNull("still again: the canvas fill stands", page.getBackground());
        } finally {
            preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        }
    }

    /**
     * HyprYou carries Material You's live-video stand-down: the page keeps its glass slab
     * while a still stands (no flat canvas, ever), and while the video plays the slab
     * shows it through, exactly as in Material You live. Native graphics: pixels are drawn.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void hyprYouLetsTheLiveVideoShowThroughTheHomePage() {
        Activity activity = activity();
        TermuxAppSharedPreferences preferences =
            TermuxAppSharedPreferences.build(activity, false);
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        try {
            WidgetPaneFrame page = page(activity);
            Bitmap poster = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
            poster.eraseColor(0xFFFF0000);
            page.applyStyle(new PosterStyle(poster));
            page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
            page.layout(0, 0, WIDTH, HEIGHT);
            PaneGlassBackdropView glass = page.findViewById(R.id.widget_pane_glass);
            assertEquals("still in HyprYou: the glass slab, not a canvas",
                View.VISIBLE, glass.getVisibility());
            assertNull("still: no opaque fill stands", page.getBackground());
            assertEquals("still: the frosted poster stands", 0xFFFF0000, drawOver(glass));

            page.setVideoPassthrough(true);
            page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
            page.layout(0, 0, WIDTH, HEIGHT);
            assertEquals("live in HyprYou: the slab shows", View.VISIBLE,
                glass.getVisibility());
            assertNull("live: no opaque canvas over the video", page.getBackground());
            int veiled = drawOver(glass);
            int[] video = {42, 30, 50};
            int[] channels = {android.graphics.Color.red(veiled),
                android.graphics.Color.green(veiled), android.graphics.Color.blue(veiled)};
            for (int i = 0; i < 3; i++) {
                int expected = Math.round(video[i]
                    * (255 - PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA) / 255f);
                assertTrue("the video survives at the wall page's dim (channel " + i
                    + ", expected ~" + expected + ")",
                    Math.abs(channels[i] - expected) <= 2);
            }

            page.setVideoPassthrough(false);
            assertEquals("the video gone, the frosted poster stands again",
                0xFFFF0000, drawOver(glass));
        } finally {
            preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        }
    }

    /** Draws the slab over a stand-in video frame and reads its centre pixel back. */
    private static int drawOver(PaneGlassBackdropView glass) {
        Bitmap video = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint();
        paint.setColor(0xFF2A1E32);   // (42, 30, 50)
        new Canvas(video).drawRect(0, 0, WIDTH, HEIGHT, paint);
        glass.draw(new Canvas(video));
        return video.getPixel(WIDTH / 2, HEIGHT / 2);
    }

    /** A style with nothing but the two switches and a radius. */
    private static final class Style implements PaneSurfaceStyle {
        private final boolean mGlass;
        private final boolean mBorder;

        Style(boolean glass, boolean border) {
            mGlass = glass;
            mBorder = border;
        }

        @Override public boolean isPaneGlassActive() { return mGlass; }
        @Override public boolean paneBorderEnabled() { return mBorder; }
        @Override @Nullable public Bitmap paneGlassBlurFrame() { return null; }
        @Override @NonNull public Rect paneGlassBlurFrameRect() { return new Rect(); }
        @Override @Nullable public android.graphics.ColorFilter paneGlassFrostFilter() {
            return null;
        }
        @Override public int paneGlassTintColor() { return 0x40000000; }
        @Override @Nullable public android.graphics.drawable.Drawable paneGlassGrainLayer() {
            return null;
        }
        @Override public int paneGlassGrainStrength() { return 0; }
        @Override public float paneGlassCornerRadiusPx() { return 24f; }
        @Override public int paneGapDp() { return 4; }
    }

    /** Glass over a poster frame, with no tint: what stands between the video and the eye is the veil alone. */
    private static final class PosterStyle implements PaneSurfaceStyle {
        private final Bitmap mPoster;

        PosterStyle(@NonNull Bitmap poster) { mPoster = poster; }

        @Override public boolean isPaneGlassActive() { return true; }
        @Override public boolean paneBorderEnabled() { return true; }
        @Override @Nullable public Bitmap paneGlassBlurFrame() { return mPoster; }
        @Override @NonNull public Rect paneGlassBlurFrameRect() {
            return new Rect(0, 0, WIDTH, HEIGHT);
        }
        @Override @Nullable public android.graphics.ColorFilter paneGlassFrostFilter() {
            return null;
        }
        @Override public int paneGlassTintColor() { return 0; }
        @Override @Nullable public android.graphics.drawable.Drawable paneGlassGrainLayer() {
            return null;
        }
        @Override public int paneGlassGrainStrength() { return 0; }
        @Override public float paneGlassCornerRadiusPx() { return 0f; }
        @Override public int paneGapDp() { return 4; }
    }
}
