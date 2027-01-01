package com.termux.app.wall;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.terminal.PaneGlassBackdropView;
import com.termux.app.terminal.PaneSurfaceStyle;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

/**
 * The controller's three jobs: which places exist (and following the preferences when that
 * changes), keeping the page across an activity recreate, and building the side pages only when
 * they are asked for.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P)
public class PaneWallControllerTest {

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

    private static final class Host implements PaneWallController.Host {
        boolean terminalOnly;
        boolean widgets = true;
        boolean display = true;
        Boolean terminalOffScreen;
        int livePageMoves;

        @Override public boolean reducedMotion() { return true; }
        @Override public boolean isTerminalOnly() { return terminalOnly; }
        @Override public boolean isWidgetsEnabled() { return widgets; }
        @Override public boolean isDisplayEnabled() { return display; }
        @Override public void onTerminalOffScreenChanged(boolean offScreen) {
            terminalOffScreen = offScreen;
        }
        @Override public void onLiveVideoPageLayoutChanged() { livePageMoves++; }
    }

    private Activity activity;
    private PaneWallLayout wall;
    private Host host;
    private PaneWallController controller;

    @Before public void build() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        wall = new PaneWallLayout(activity);
        View terminal = new FrameLayout(activity);
        wall.addView(terminal);
        host = new Host();
        controller = new PaneWallController(wall, host);
        controller.attachTerminalPage(terminal);
        wall.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        wall.layout(0, 0, 1080, 1800);
    }

    @Test public void theWallsTerminalOffScreenSignalReachesTheHost() {
        // The first layout reports where the terminal stands, so a cold start restored onto
        // another place hides it before anything moves.
        assertEquals("the first layout reports the terminal on screen", Boolean.FALSE,
            host.terminalOffScreen);
        controller.goTo(PaneWallPage.WIDGETS, false);
        assertEquals(Boolean.TRUE, host.terminalOffScreen);
        controller.goTo(PaneWallPage.TERMINAL, false);
        assertEquals(Boolean.FALSE, host.terminalOffScreen);
    }

    @Test public void thePlacesFollowThePreferences() {
        assertEquals(Arrays.asList(PaneWallPage.WIDGETS, PaneWallPage.TERMINAL, PaneWallPage.DISPLAY),
            controller.pages());

        host.display = false;
        controller.refreshPages();
        assertEquals(Arrays.asList(PaneWallPage.WIDGETS, PaneWallPage.TERMINAL), controller.pages());

        host.terminalOnly = true;
        controller.refreshPages();
        assertEquals(Collections.singletonList(PaneWallPage.TERMINAL), controller.pages());
    }

    @Test public void aPlaceSwitchedOffWhileShowingHandsTheWallBackToTheTerminal() {
        assertTrue(controller.goTo(PaneWallPage.DISPLAY, false));
        assertEquals(PaneWallPage.DISPLAY, controller.currentPage());

        host.display = false;
        controller.refreshPages();

        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());
        assertTrue(controller.isTerminalShowing());
    }

    @Test public void thePageSurvivesARecreateThroughSavedState() {
        controller.goTo(PaneWallPage.WIDGETS, false);
        Bundle state = new Bundle();
        controller.onSaveInstanceState(state);

        PaneWallLayout again = new PaneWallLayout(activity);
        again.addView(new FrameLayout(activity));
        PaneWallController recreated = new PaneWallController(again, host);
        recreated.attachTerminalPage(again.getChildAt(0));
        recreated.restoreInstanceState(state);

        assertEquals(PaneWallPage.WIDGETS, recreated.currentPage());
    }

    @Test public void restoreToleratesNothingAndNonsense() {
        controller.restoreInstanceState(null);
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());

        controller.restoreInstanceState(new Bundle());
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());

        Bundle stale = new Bundle();
        stale.putString(PaneWallController.ARG_PAGE, "GONE_IN_THIS_VERSION");
        controller.restoreInstanceState(stale);
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());

        // A page this install no longer has stays where it is: the terminal.
        host.display = false;
        controller.refreshPages();
        Bundle display = new Bundle();
        display.putString(PaneWallController.ARG_PAGE, PaneWallPage.DISPLAY.name());
        controller.restoreInstanceState(display);
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());
    }

    @Test public void theSidePagesAreBuiltOnlyWhenAskedForAndOnlyOnce() {
        assertFalse(controller.hasWidgetsPage());
        assertNull(controller.displayPage());
        assertNull("registered on the wall only once built", wall.pageView(PaneWallPage.WIDGETS));

        LayoutInflater inflater = LayoutInflater.from(activity);
        controller.attachWidgetsPage(inflater);
        assertTrue(controller.hasWidgetsPage());
        View widgets = wall.pageView(PaneWallPage.WIDGETS);
        assertNotNull(widgets);
        assertEquals("added as the leftmost child", widgets, wall.getChildAt(0));

        controller.attachWidgetsPage(inflater);
        assertSame("a second call does not rebuild the grid", widgets,
            wall.pageView(PaneWallPage.WIDGETS));
        assertEquals(2, wall.getChildCount());
    }

    @Test public void theDesktopPinsOnlyOnceTheWidgetsPageIsBuilt() {
        // No Widgets page built yet: nothing to pin behind the terminal.
        assertFalse(controller.setDesktopPinned(true));
        assertFalse(controller.isDesktopPinned());

        controller.attachWidgetsPage(LayoutInflater.from(activity));
        assertTrue(controller.setDesktopPinned(true));
        assertTrue(controller.isDesktopPinned());
        View widgets = wall.pageView(PaneWallPage.WIDGETS);
        assertEquals(0f, widgets.getTranslationX(), 0.01f);
        assertEquals(View.VISIBLE, widgets.getVisibility());
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());

        // Every way of paging is refused while pinned, names included.
        assertFalse(controller.goTo(PaneWallPage.WIDGETS, false));
        assertFalse(controller.goTo("widgets"));
        assertFalse(controller.goTo("display"));
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());

        // Unpinning puts the page back a width away and paging works again.
        assertFalse(controller.setDesktopPinned(false));
        assertEquals(-1080f, widgets.getTranslationX(), 0.01f);
        assertEquals(View.INVISIBLE, widgets.getVisibility());
        assertTrue(controller.goTo(PaneWallPage.WIDGETS, false));
        assertEquals(PaneWallPage.WIDGETS, controller.currentPage());
    }

    /**
     * The desktop-only page: the Widgets place is switched off, so the page is built (by the
     * activity, lazily) only to stand behind the free windows. It pins without ever becoming
     * a place: not in {@link #pages()}, unreachable by paging, and GONE again the moment it
     * unpins — while its slab still carries no Pane dim for exactly as long as it stands.
     */
    @Test public void theDesktopPinsWithoutTheWidgetsPlace() {
        host.widgets = false;
        controller.refreshPages();
        assertFalse(controller.pages().contains(PaneWallPage.WIDGETS));

        controller.attachWidgetsPage(LayoutInflater.from(activity));
        assertTrue(controller.setDesktopPinned(true));
        assertTrue(controller.isDesktopPinned());
        assertFalse("still not a place", controller.pages().contains(PaneWallPage.WIDGETS));
        View widgets = wall.pageView(PaneWallPage.WIDGETS);
        assertEquals(View.VISIBLE, widgets.getVisibility());
        assertEquals(0, controller.widgetsPage().backdropDimAlpha());
        assertFalse(controller.goTo(PaneWallPage.WIDGETS, false));
        assertFalse(controller.goTo("widgets"));

        assertFalse(controller.setDesktopPinned(false));
        assertFalse(controller.isDesktopPinned());
        assertEquals("unpinned, a page that is no place parks GONE",
            View.GONE, widgets.getVisibility());
        assertEquals("and its slab wears the shipped dim again",
            com.termux.app.terminal.PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA,
            controller.widgetsPage().backdropDimAlpha());
    }

    /**
     * Terminal-only is the one refusal: no home surfaces, so no desktop behind free windows
     * and no pin even with a page built — and switching to terminal-only while pinned takes
     * the pin off with the places.
     */
    @Test public void terminalOnlyNeverPinsTheDesktop() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        assertTrue(controller.setDesktopPinned(true));

        // Display off too: its place also survives terminal-only (availablePages keeps it),
        // and this test's singleton assertion is about the terminal being all that is left.
        host.display = false;
        host.terminalOnly = true;
        controller.refreshPages();
        assertFalse("the mode switch takes the pin off", controller.isDesktopPinned());
        assertFalse(controller.setDesktopPinned(true));
        assertFalse(controller.isDesktopPinned());
        assertEquals(Collections.singletonList(PaneWallPage.TERMINAL), controller.pages());
    }

    @Test public void pinningFromTheWidgetsPageHandsTheWallToTheTerminal() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        assertTrue(controller.goTo(PaneWallPage.WIDGETS, false));

        assertTrue(controller.setDesktopPinned(true));
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());
        assertTrue(controller.isTerminalShowing());
    }

    @Test public void thePinnedDesktopsSlabCarriesNoPaneDim() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        WidgetPaneFrame page = controller.widgetsPage();
        assertEquals("a wall page's slab wears the shipped default dim",
            com.termux.app.terminal.PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA,
            page.backdropDimAlpha());

        assertTrue(controller.setDesktopPinned(true));
        assertEquals("pinned as the free windows' desktop, its slab is undimmed",
            0, page.backdropDimAlpha());
        // A re-dress (a wallpaper change, a slider tick) restates the default in its pass;
        // the pin has to survive it.
        controller.applyStyle(null);
        assertEquals(0, page.backdropDimAlpha());

        assertFalse(controller.setDesktopPinned(false));
        assertEquals("unpinned, the slab is a place's own again",
            com.termux.app.terminal.PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA,
            page.backdropDimAlpha());
    }

    /**
     * The live video's passthrough reaches the Widgets page's slab at the same moments it
     * reaches the terminal panes' — start and stop — and survives the passes that re-dress
     * the page (a dress, a pin, a places refresh): the pin decides only the veil over what
     * shows through, never whether the video shows.
     */
    @Test public void theVideoPassthroughReachesTheWidgetsSlabAndStandsEveryRestate() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        WidgetPaneFrame page = controller.widgetsPage();
        assertFalse("a still wallpaper, no passthrough", page.videoPassthrough());

        controller.setLiveVideoPassthrough(true);
        assertTrue(page.videoPassthrough());

        controller.applyStyle(null);
        assertTrue("a re-dress must not bring the frost back", page.videoPassthrough());

        assertTrue(controller.setDesktopPinned(true));
        assertTrue("pinned, the passthrough stands", page.videoPassthrough());
        assertEquals("and the pin still takes the veil off", 0, page.backdropDimAlpha());

        assertFalse(controller.setDesktopPinned(false));
        assertTrue("unpinned again, still standing", page.videoPassthrough());
        assertEquals(PaneGlassBackdropView.DEFAULT_PANE_DIM_ALPHA, page.backdropDimAlpha());

        controller.refreshPages();
        assertTrue("a places refresh restates it", page.videoPassthrough());

        controller.setLiveVideoPassthrough(false);
        assertFalse("the video gone, the frost stands again", page.videoPassthrough());
    }

    /** A page built while the video is already playing comes up showing it through. */
    @Test public void aPageBuiltWhileTheVideoPlaysComesUpInPassthrough() {
        controller.setLiveVideoPassthrough(true);
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        assertTrue(controller.widgetsPage().videoPassthrough());
    }

    /**
     * The page's rect joins the backdrop's dim exclusions only while its slab is showing
     * the video through: as its own place, or pinned behind the terminal — never while a
     * still stands, and never while the page is away.
     */
    @Test public void theWidgetsRectJoinsTheExclusionsOnlyWhileShowingTheVideo() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        WidgetPaneFrame page = controller.widgetsPage();
        page.applyStyle(new GlassStyle());
        controller.goTo(PaneWallPage.WIDGETS, false);
        relayoutWall(1080, 1800);

        Rect out = new Rect();
        assertFalse("a still wallpaper leaves the dim standing", controller.liveVideoRect(out));

        controller.setLiveVideoPassthrough(true);
        assertTrue(controller.liveVideoRect(out));
        assertTrue("the hole is the page's own bounds",
            out.width() > 0 && out.height() > 0 && out.left >= 0 && out.top >= 0
                && out.right <= 1080 && out.bottom <= 1800);

        controller.goTo(PaneWallPage.TERMINAL, false);
        assertFalse("paged away, the page holes nothing", controller.liveVideoRect(out));

        assertTrue(controller.setDesktopPinned(true));
        assertTrue("pinned behind the terminal, it holes again", controller.liveVideoRect(out));

        controller.setLiveVideoPassthrough(false);
        assertFalse("the video gone, the dim covers the page again",
            controller.liveVideoRect(out));
    }

    /**
     * A Widgets page laid out afresh while the video plays through it tells the host, so
     * the backdrop's undimmed hole follows it — silently while no video stands.
     */
    @Test public void aMovingWidgetsPageTellsTheHostWhileTheVideoPlays() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        controller.goTo(PaneWallPage.WIDGETS, false);
        relayoutWall(1080, 1800);

        relayoutWall(1200, 1800);
        assertEquals("silent while no video stands", 0, host.livePageMoves);

        controller.setLiveVideoPassthrough(true);
        relayoutWall(1080, 1800);
        assertTrue("laying the page out at a new size tells the host", host.livePageMoves > 0);

        int settled = host.livePageMoves;
        controller.setLiveVideoPassthrough(false);
        relayoutWall(1200, 1800);
        assertEquals("and telling stops with the passthrough", settled, host.livePageMoves);
    }

    /**
     * The look-switch regression: dressing the Widgets page while a live video plays through
     * its slab (glass coming back over the video) must tell the host, so the backdrop's
     * dim-only hole is re-cut around the slab as dressed — the backdrop pass that ran before
     * the dress cut its holes around the slab as it stood then. The page's own slab keeps the
     * video through the dress, and a backdrop pass with the flag unmoved restates the
     * passthrough to the slab again. Silent while no video stands.
     */
    @Test public void dressingTheWidgetsPageOverALiveVideoRetellsTheHostAndRestatesTheVideo() {
        controller.attachWidgetsPage(LayoutInflater.from(activity));
        WidgetPaneFrame page = controller.widgetsPage();
        controller.goTo(PaneWallPage.WIDGETS, false);
        relayoutWall(1080, 1800);

        controller.applyStyle(new GlassStyle());
        int settled = host.livePageMoves;
        assertEquals("silent while no video stands", 0, settled);

        controller.setLiveVideoPassthrough(true);
        assertTrue(page.videoPassthrough());

        int before = host.livePageMoves;
        controller.applyStyle(new GlassStyle());
        assertTrue("dressing over the video retells the host, so the hole follows the dress",
            host.livePageMoves > before);
        assertTrue("and the slab still lets the video through", page.videoPassthrough());

        // A slab re-fed since the flag was pushed (a fresh backdrop, a re-dress) is re-told
        // by the next backdrop pass even though the flag never moved.
        page.setVideoPassthrough(false);
        controller.setLiveVideoPassthrough(true);
        assertTrue("a backdrop pass restates the passthrough unconditionally",
            page.videoPassthrough());

        controller.setLiveVideoPassthrough(false);
        before = host.livePageMoves;
        controller.applyStyle(new GlassStyle());
        assertEquals("and telling stops with the passthrough", before, host.livePageMoves);
    }

    private void relayoutWall(int width, int height) {
        wall.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        wall.layout(0, 0, width, height);
    }

    /** Glass on, with nothing behind it but the switches: the slab shows, undressed. */
    private static final class GlassStyle implements PaneSurfaceStyle {
        @Override public boolean isPaneGlassActive() { return true; }
        @Override public boolean paneBorderEnabled() { return false; }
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

    @Test public void wallGoParsesNamesAndDirections() {
        assertTrue(controller.goTo("display"));
        assertEquals(PaneWallPage.DISPLAY, controller.currentPage());
        assertTrue(controller.goTo("left"));
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());
        assertTrue(controller.goTo("left"));
        assertEquals(PaneWallPage.WIDGETS, controller.currentPage());
        // Three places form a ring: left of the leftmost is the rightmost.
        assertTrue(controller.goTo("left"));
        assertEquals(PaneWallPage.DISPLAY, controller.currentPage());
        assertFalse(controller.goTo("nowhere"));
        controller.returnToTerminal(false);
        assertEquals(PaneWallPage.TERMINAL, controller.currentPage());
    }

    @Test public void aTerminalLeftOnScreenByACutSlideCountsAsShowingWhateverTheRecordSays() {
        View widgets = new FrameLayout(activity);
        wall.addView(widgets);
        wall.setPageView(PaneWallPage.WIDGETS, widgets);
        wall.layout(0, 0, 1080, 1800);
        wall.setReducedMotion(false);
        assertTrue(controller.goTo(PaneWallPage.WIDGETS, true));
        wall.onDetachedFromWindow();
        assertEquals(PaneWallPage.WIDGETS, controller.currentPage());
        assertFalse(wall.isMoving());

        assertTrue(controller.isTerminalShowing());
        assertTrue(controller.isTerminalOnScreen());
        assertTrue(controller.describeState().contains("page=WIDGETS"));

        wall.requestLayout();
        wall.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        wall.layout(0, 0, 1080, 1800);
        assertFalse(controller.isTerminalShowing());
        assertFalse(controller.isTerminalOnScreen());
    }
}
