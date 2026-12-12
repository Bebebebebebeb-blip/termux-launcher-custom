package com.termux.app.wall;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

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

    private static final class Host implements PaneWallController.Host {
        boolean terminalOnly;
        boolean widgets = true;
        boolean display = true;
        Boolean terminalOffScreen;

        @Override public boolean reducedMotion() { return true; }
        @Override public boolean isTerminalOnly() { return terminalOnly; }
        @Override public boolean isWidgetsEnabled() { return widgets; }
        @Override public boolean isDisplayEnabled() { return display; }
        @Override public void onTerminalOffScreenChanged(boolean offScreen) {
            terminalOffScreen = offScreen;
        }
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
