package com.termux.app.layouteditor;

import com.termux.app.place.LayoutVariant;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.termux.app.fragments.settings.MiniatureDragPolicy.Bar;
import com.termux.app.place.EdgeStackPolicy;
import com.termux.app.place.PlaceLayout;
import com.termux.app.place.PlaceLayout.Edge;
import com.termux.app.place.PlaceLayout.KeyboardForm;
import com.termux.app.place.PlaceLayout.KeyboardMode;
import com.termux.app.place.PlaceLayout.RowPlacement;
import com.termux.app.place.PlaceLayoutStore;
import com.termux.app.place.PlaceOrientation;
import com.termux.app.wall.PaneWallPage;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Layout editor's decisions, without a window: which orientation the canvas shows and which
 * one a drop writes, what a drop, a handle, a tray chip or a type chip does to the live place,
 * when the session is dirty, and what the revert puts back.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class LayoutEditorPlanTest {

    private static final PlaceOrientation PORTRAIT = PlaceOrientation.PORTRAIT;
    private static final PlaceOrientation LANDSCAPE = PlaceOrientation.LANDSCAPE;

    private SharedPreferences prefs;
    private PlaceLayoutStore places;

    @Before
    public void setUp() {
        Application app = RuntimeEnvironment.getApplication();
        prefs = app.getSharedPreferences("layout-editor-plan-test", Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        places = new PlaceLayoutStore(new TermuxAppSharedPreferences(app, prefs, null));
    }

    private LayoutEditorPlan enterOnTerminalInPortrait() {
        return LayoutEditorPlan.enter(places, PaneWallPage.TERMINAL, PORTRAIT);
    }

    @Test
    public void theEditorOpensOnThePhonesOwnOrientationAndTheLivePlaceFollows() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertEquals(PaneWallPage.TERMINAL, plan.place());
        assertEquals(PORTRAIT, plan.shownOrientation());
        assertEquals(PORTRAIT, plan.deviceOrientation());
        assertTrue("what is shown is what the phone is in", plan.liveFollows());
    }

    @Test
    public void theToggleMovesWhatIsShownAndWhatADropWritesButNotThePhone() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.showOrientation(LANDSCAPE);
        assertEquals(LANDSCAPE, plan.shownOrientation());
        assertEquals("the phone did not turn", PORTRAIT, plan.deviceOrientation());
        assertFalse("so the live place stays where it is", plan.liveFollows());

        // The layout canvas draws the orientation on the toggle, whatever the phone is in.
        assertEquals(places.resolve(LANDSCAPE), plan.shownLayout());
    }

    @Test
    public void aDropInTheShownOrientationWritesThatOrientationAlone() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.STATUS_BAR, Edge.BOTTOM));
        assertEquals("bottom", prefs.getString("layout.portrait.status_bar", null));
        assertNull("landscape untouched",
            prefs.getString("layout.landscape.status_bar", null));

        plan.showOrientation(LANDSCAPE);
        assertEquals("the phone is still in portrait, so only the layout canvas moves",
            LayoutEditorPlan.Drop.MINIATURE, plan.drop(Bar.APPS_ROW, Edge.RIGHT));
        assertEquals("right", prefs.getString("layout.landscape.apps_row", null));
        assertNull("portrait untouched", prefs.getString("layout.portrait.apps_row", null));
    }

    @Test
    public void aDropInTheTrayHidesTheBarForTheShownOrientation() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.EXTRA_KEYS, null));
        assertEquals("hidden", prefs.getString("layout.portrait.extra_keys", null));
        assertEquals(RowPlacement.HIDDEN, places.extraKeys(PORTRAIT));
    }

    @Test
    public void theStatusBarDroppedInTheTrayIsHiddenAndTheRevertBringsItBack() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        // Every bar stands on every edge, and every bar may be put away — the status bar too,
        // since the wall's paging is the border drag and nothing rides the bar's swipe.
        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.STATUS_BAR, null));
        assertEquals("hidden", prefs.getString("layout.portrait.status_bar", null));
        assertTrue(places.resolve(PORTRAIT).slot(
            com.termux.app.place.Element.STATUS).hidden);
        assertFalse("the other orientation keeps its bar",
            places.resolve(LANDSCAPE).slot(com.termux.app.place.Element.STATUS).hidden);
        assertTrue("a hidden status bar is something to lose", plan.isDirty());

        plan.revert();
        assertFalse(places.resolve(PORTRAIT).slot(
            com.termux.app.place.Element.STATUS).hidden);
        assertFalse(plan.isDirty());

        assertEquals("a row on the top edge is a placement like any other",
            LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.APPS_ROW, Edge.TOP));
        assertEquals("top", prefs.getString("layout.portrait.apps_row", null));
    }

    /** What stands along the bottom of the Terminal in portrait, outermost first. */
    private List<String> bottomStack() {
        List<String> names = new ArrayList<>();
        for (com.termux.app.place.Element element : EdgeStackPolicy.stack(
            places.resolve(PORTRAIT), Edge.BOTTOM))
            names.add(element.name());
        return names;
    }

    @Test
    public void aReOrderIsAnUnsavedChangeAndTheRevertPutsTheStackBack() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        assertEquals("the bottom as it ships, outermost first",
            Arrays.asList("EXTRA_KEYS", "AZ", "APPS"), bottomStack());
        assertFalse(plan.isDirty());

        // The pinned apps dropped against the screen edge: same edge, new position.
        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.APPS_ROW, Edge.BOTTOM, 0));
        assertEquals(Arrays.asList("APPS", "EXTRA_KEYS", "AZ"), bottomStack());
        assertTrue("moving a bar within its edge is a change like any other", plan.isDirty());

        plan.revert();
        assertFalse(plan.isDirty());
        assertEquals("the stack is back the way the editor found it",
            Arrays.asList("EXTRA_KEYS", "AZ", "APPS"), bottomStack());
    }

    @Test
    public void aBarDroppedBackIntoItsOwnGapChangesNothing() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        // The extra keys are already the outermost band of the bottom.
        plan.drop(Bar.EXTRA_KEYS, Edge.BOTTOM, 0);
        assertFalse("it landed where it already stood", plan.isDirty());
    }

    @Test
    public void turningThePhoneMovesBothWhatIsShownAndWhatTheLivePlaceFollows() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        plan.showOrientation(LANDSCAPE);
        assertFalse(plan.liveFollows());

        // The editor shows what the user is looking at, so a rotation takes the layout canvas with it.
        plan.onDeviceOrientationChanged(LANDSCAPE);
        assertEquals(LANDSCAPE, plan.deviceOrientation());
        assertEquals(LANDSCAPE, plan.shownOrientation());
        assertTrue(plan.liveFollows());
        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.STATUS_BAR, Edge.LEFT));
        assertEquals("left", prefs.getString("layout.landscape.status_bar", null));
    }

    @Test
    public void aSessionIsDirtyOnceABarHasMovedAndCleanAgainAfterTheRevert() {
        places.setStatusBarEdge(PORTRAIT, Edge.TOP);
        places.setAppsRow(LANDSCAPE, RowPlacement.BOTTOM);
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        assertFalse("nothing moved yet", plan.isDirty());

        plan.drop(Bar.STATUS_BAR, Edge.BOTTOM);
        assertTrue(plan.isDirty());

        plan.showOrientation(LANDSCAPE);
        plan.drop(Bar.APPS_ROW, Edge.LEFT);
        assertTrue(plan.isDirty());

        plan.revert();
        assertFalse("every bar is back where the editor found it", plan.isDirty());
        assertEquals(Edge.TOP, places.statusBarEdge(PORTRAIT));
        assertEquals(RowPlacement.BOTTOM, places.appsRow(LANDSCAPE));
    }

    @Test
    public void aDropThatChangesNothingIsNotAnUnsavedChange() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        Edge resting = places.statusBarEdge(PORTRAIT);

        plan.drop(Bar.STATUS_BAR, resting);
        assertFalse("the bar landed where it already stood", plan.isDirty());
    }

    @Test
    public void theRevertLeavesTheSessionOpenOnWhatItWasShowing() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        plan.showOrientation(LANDSCAPE);
        plan.drop(Bar.EXTRA_KEYS, null);

        plan.revert();
        assertEquals("the toggle does not move", LANDSCAPE, plan.shownOrientation());
        assertFalse(plan.isDirty());
    }

    @Test
    public void aSecondDoorMovesTheEditorToThatPlaceAndDiscardStillCoversTheFirst() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        plan.drop(Bar.EXTRA_KEYS, null);

        plan.showPlace(PaneWallPage.WIDGETS);
        assertEquals(PaneWallPage.WIDGETS, plan.place());
        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.STATUS_BAR, Edge.BOTTOM));
        assertEquals("bottom", prefs.getString("layout.portrait.status_bar", null));

        plan.revert();
        assertFalse(plan.isDirty());
        assertEquals("the place the editor opened on is back too",
            RowPlacement.BOTTOM, places.extraKeys(PORTRAIT));
    }

    // ----------------------------------------------------------------------- the notice slot

    @Test
    public void theSideStatusNoticeIsSilentWhileTheStatusBarStandsOnTopOrBottom() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        assertFalse("the shipped default is the top edge", plan.warnsSideStatusBar());

        plan.drop(Bar.STATUS_BAR, Edge.BOTTOM);
        assertFalse(plan.warnsSideStatusBar());
    }

    @Test
    public void theSideStatusNoticeFiresOnceTheStatusBarStandsOnASide() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.drop(Bar.STATUS_BAR, Edge.LEFT);
        assertTrue(plan.warnsSideStatusBar());

        plan.showOrientation(LANDSCAPE);
        assertFalse("the other orientation is untouched", plan.warnsSideStatusBar());

        plan.drop(Bar.STATUS_BAR, Edge.RIGHT);
        assertTrue(plan.warnsSideStatusBar());
    }

    // ------------------------------------------------------- the handles, the tray, the chips

    /**
     * The keyboard's switch is one value for both orientations, so putting the keyboard away in
     * the tray lands on the live place whichever orientation the canvas shows.
     */
    @Test
    public void theKeyboardPutAwayFollowsLiveOnEitherOrientation() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        plan.showOrientation(LANDSCAPE);

        assertEquals("shared by both orientations",
            LayoutEditorPlan.Drop.LIVE, plan.setKeyboardShown(false));
        assertFalse(places.isKeyboardShown());
        assertTrue("as unsaved as a moved bar", plan.isDirty());
        assertTrue(plan.trayItems().contains(LayoutEditorPlan.TrayItem.KEYBOARD));

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.restore(LayoutEditorPlan.TrayItem.KEYBOARD));
        assertTrue(places.isKeyboardShown());
        assertFalse(plan.trayItems().contains(LayoutEditorPlan.TrayItem.KEYBOARD));
        assertFalse(plan.isDirty());
    }

    /** A tray chip brings a hidden bar back to the edge it was put away from. */
    @Test
    public void aTrayChipBringsABarBackToTheEdgeItLeft() {
        places.setSlot(PORTRAIT, com.termux.app.place.Element.EXTRA_KEYS,
            com.termux.app.place.Slot.on(Edge.TOP, com.termux.app.place.Element.EXTRA_KEYS));
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.drop(Bar.EXTRA_KEYS, null));
        assertTrue(plan.trayItems().contains(LayoutEditorPlan.TrayItem.EXTRA_KEYS));

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.restore(LayoutEditorPlan.TrayItem.EXTRA_KEYS));
        assertFalse(plan.trayItems().contains(LayoutEditorPlan.TrayItem.EXTRA_KEYS));
        assertEquals("back on the top edge, not folded to the bottom", Edge.TOP,
            plan.shownLayout().slot(com.termux.app.place.Element.EXTRA_KEYS).edge);
        assertFalse("the bar is where it started", plan.isDirty());
        assertEquals("a chip for a bar on the phone does nothing", LayoutEditorPlan.Drop.NONE,
            plan.restore(LayoutEditorPlan.TrayItem.STATUS_BAR));
    }

    /** The Elements list shows every bar in the shown orientation, and a tap hides or shows it there alone. */
    @Test
    public void anElementsTapHidesAndShowsABarInTheShownOrientationAlone() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        List<LayoutElements.Row> rows = plan.elements();
        assertEquals(4, rows.size());
        for (LayoutElements.Row row : rows) {
            assertEquals(PORTRAIT, row.orientation);
            assertTrue(row.element + " stands to start", row.shown);
        }
        assertEquals(LayoutElements.rowOf(rows, com.termux.app.place.Element.APPS),
            LayoutElements.rowOf(plan.elements(), com.termux.app.place.Element.APPS));

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.toggleElement(com.termux.app.place.Element.APPS));
        assertTrue(places.resolve(PORTRAIT).slot(com.termux.app.place.Element.APPS).hidden);
        assertFalse("landscape keeps its pinned apps",
            places.resolve(LANDSCAPE).slot(com.termux.app.place.Element.APPS).hidden);
        assertTrue("putting a bar away from the list is an unsaved change", plan.isDirty());
        assertTrue("the tray sees the same state",
            plan.trayItems().contains(LayoutEditorPlan.TrayItem.PINNED_APPS));
        assertFalse(LayoutElements.rowOf(plan.elements(),
            com.termux.app.place.Element.APPS).shown);

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.toggleElement(com.termux.app.place.Element.APPS));
        assertFalse(places.resolve(PORTRAIT).slot(com.termux.app.place.Element.APPS).hidden);
        assertFalse("shown again, the list is clean", plan.isDirty());

        plan.showOrientation(LANDSCAPE);
        assertEquals("the other orientation is read when the toggle turns to it",
            LANDSCAPE, LayoutElements.rowOf(plan.elements(),
                com.termux.app.place.Element.APPS).orientation);
        assertEquals(LayoutEditorPlan.Drop.MINIATURE,
            plan.toggleElement(com.termux.app.place.Element.APPS));
        assertTrue(places.resolve(LANDSCAPE).slot(com.termux.app.place.Element.APPS).hidden);
        assertFalse("portrait untouched by the landscape tap",
            places.resolve(PORTRAIT).slot(com.termux.app.place.Element.APPS).hidden);
        assertTrue(plan.isDirty());

        plan.revert();
        assertFalse(plan.isDirty());
        assertFalse(places.resolve(LANDSCAPE).slot(com.termux.app.place.Element.APPS).hidden);
    }

    /** A bar put away from the list comes back to the edge it left, like a tray chip. */
    @Test
    public void anElementsTapBringsABarBackToTheEdgeItLeft() {
        places.setSlot(PORTRAIT, com.termux.app.place.Element.EXTRA_KEYS,
            com.termux.app.place.Slot.on(Edge.TOP, com.termux.app.place.Element.EXTRA_KEYS));
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.toggleElement(com.termux.app.place.Element.EXTRA_KEYS);
        assertTrue(places.resolve(PORTRAIT)
            .slot(com.termux.app.place.Element.EXTRA_KEYS).hidden);

        plan.toggleElement(com.termux.app.place.Element.EXTRA_KEYS);
        assertEquals("back on the top edge", Edge.TOP,
            plan.shownLayout().slot(com.termux.app.place.Element.EXTRA_KEYS).edge);
        assertFalse(plan.isDirty());
    }

    /** The A–Z index toggles on its own, with the pinned apps put away or standing. */
    @Test
    public void theAzIndexTogglesWithThePinnedAppsEitherWay() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.toggleElement(com.termux.app.place.Element.APPS);
        assertTrue("the index stands alone without the pinned apps",
            LayoutElements.rowOf(plan.elements(), com.termux.app.place.Element.AZ).shown);

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.toggleElement(com.termux.app.place.Element.AZ));
        assertFalse(LayoutElements.rowOf(plan.elements(),
            com.termux.app.place.Element.AZ).shown);
        assertTrue(places.slot(PORTRAIT, com.termux.app.place.Element.AZ).hidden);

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.toggleElement(com.termux.app.place.Element.AZ));
        assertTrue(LayoutElements.rowOf(plan.elements(),
            com.termux.app.place.Element.AZ).shown);
    }

    /**
     * The list reads the resolved layout: with the terminal toolbar switch off the extra keys
     * show as hidden even though their slot stands somewhere, and showing them from the list
     * turns the toolbar back on, as placing them does.
     */
    @Test
    public void theListReadsTheExtraKeysThroughTheToolbarSwitch() {
        android.app.Application app = RuntimeEnvironment.getApplication();
        TermuxAppSharedPreferences preferences =
            new TermuxAppSharedPreferences(app, prefs, null);
        preferences.setShowTerminalToolbar(false);
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertFalse("resolved hidden while the toolbar is off",
            LayoutElements.rowOf(plan.elements(),
                com.termux.app.place.Element.EXTRA_KEYS).shown);
        assertFalse("its own slot still stands",
            places.slot(PORTRAIT, com.termux.app.place.Element.EXTRA_KEYS).hidden);

        assertEquals(LayoutEditorPlan.Drop.LIVE,
            plan.toggleElement(com.termux.app.place.Element.EXTRA_KEYS));
        assertTrue("showing the keys turns the toolbar back on",
            preferences.shouldShowTerminalToolbar());
        assertTrue(LayoutElements.rowOf(plan.elements(),
            com.termux.app.place.Element.EXTRA_KEYS).shown);
    }

    /** A type chip writes the orientation on the toggle alone. */
    @Test
    public void aTypeChipWritesTheOrientationOnTheToggleAlone() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        assertEquals(LayoutEditorPlan.Drop.LIVE, plan.setKeyboardForm(KeyboardForm.FLOATING));
        assertEquals(KeyboardForm.FLOATING, places.keyboardForm(PORTRAIT));
        assertNull("landscape untouched",
            prefs.getString("layout.landscape.keyboard_form", null));
        assertEquals("the chip already checked writes nothing", LayoutEditorPlan.Drop.NONE,
            plan.setKeyboardForm(KeyboardForm.FLOATING));

        plan.showOrientation(LANDSCAPE);
        assertEquals("read again for the orientation now shown",
            KeyboardForm.DOCKED, plan.keyboardForm());
        assertEquals(LayoutEditorPlan.Drop.MINIATURE, plan.setKeyboardForm(KeyboardForm.SPLIT));
        assertEquals(KeyboardForm.SPLIT, places.keyboardForm(LANDSCAPE));
        assertEquals("portrait keeps what it was given",
            KeyboardForm.FLOATING, places.keyboardForm(PORTRAIT));
    }

    /** The grid's corner handle writes both counts, for the orientation on the toggle. */
    @Test
    public void theGridHandleWritesTheOrientationOnTheToggleAlone() {
        LayoutEditorPlan plan = LayoutEditorPlan.enter(places, PaneWallPage.WIDGETS, LANDSCAPE);

        plan.setWidgetGrid(6, 3);
        assertEquals(6, places.widgetColumns(LANDSCAPE));
        assertEquals(3, places.widgetRows(LANDSCAPE));
        assertNull("portrait untouched",
            prefs.getString("layout.portrait.widget_columns", null));
        assertTrue(plan.isDirty());
    }

    @Test
    public void aSizeHandleWritesTheOrientationOnTheToggleAlone() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.setKeyboardHeightScale(TERMUX_APP.MAX_IN_APP_KEYBOARD_HEIGHT_SCALE);
        assertEquals(TERMUX_APP.MAX_IN_APP_KEYBOARD_HEIGHT_SCALE,
            places.keyboardHeightScale(PORTRAIT), 0.001f);
        assertNull("landscape untouched",
            prefs.getString("layout.landscape.keyboard_height", null));

        plan.showOrientation(LANDSCAPE);
        assertEquals(LayoutEditorPlan.Drop.MINIATURE, plan.setDockHeightScale(
            TERMUX_APP.MIN_APP_LAUNCHER_BAR_HEIGHT));
        assertEquals(TERMUX_APP.MIN_APP_LAUNCHER_BAR_HEIGHT,
            places.dockHeightScale(LANDSCAPE), 0.001f);
        assertNull("portrait's dock untouched",
            prefs.getString("layout.portrait.dock_height", null));

        plan.setKeyboardChinDp(24);
        assertEquals(24, places.keyboardChinDp(LANDSCAPE));
        assertEquals(24, plan.keyboardChinDp());
    }

    @Test
    public void aSizeThatMovesIsAnUnsavedChangeAndTheRevertPutsAllThreeBack() {
        places.setDockHeightScale(PORTRAIT, 1.5f);
        places.setKeyboardHeightScale(PORTRAIT, 1.2f);
        places.setKeyboardChinDp(PORTRAIT, 12);
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        assertFalse("nothing dragged yet", plan.isDirty());

        plan.setDockHeightScale(TERMUX_APP.MIN_APP_LAUNCHER_BAR_HEIGHT);
        assertTrue("a size is as unsaved as a moved bar", plan.isDirty());
        plan.setKeyboardHeightScale(TERMUX_APP.MAX_IN_APP_KEYBOARD_HEIGHT_SCALE);
        plan.setKeyboardChinDp(48);

        plan.revert();
        assertFalse(plan.isDirty());
        assertEquals(1.5f, places.dockHeightScale(PORTRAIT), 0.001f);
        assertEquals(1.2f, places.keyboardHeightScale(PORTRAIT), 0.001f);
        assertEquals(12, places.keyboardChinDp(PORTRAIT));
    }

    @Test
    public void aSizeDraggedBackToWhereItStoodIsNotAnUnsavedChange() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();

        plan.setKeyboardChinDp(plan.keyboardChinDp());
        assertFalse("the handle landed where it already stood", plan.isDirty());
    }

    @Test
    public void theOtherOrientationIsSaidOnlyWhileTheToggleHasLeftTheOneThePhoneIsIn() {
        LayoutEditorPlan plan = enterOnTerminalInPortrait();
        assertFalse("the editor opens on what the phone is in", plan.warnsOtherOrientation());

        plan.showOrientation(LANDSCAPE);
        assertFalse(plan.liveFollows());
        assertTrue("the toggle has left the phone's own orientation",
            plan.warnsOtherOrientation());

        plan.onDeviceOrientationChanged(LANDSCAPE);
        assertTrue(plan.liveFollows());
        assertFalse("the phone turned to the orientation on the toggle",
            plan.warnsOtherOrientation());
    }

    @Test
    public void anEditorOpenedInMinimalModeEditsTheMinimalLayout() {
        places.setAppsRow(PORTRAIT, RowPlacement.BOTTOM);
        places.setMinimal(true);
        LayoutEditorPlan plan = LayoutEditorPlan.enter(places, PaneWallPage.TERMINAL, PORTRAIT);
        assertEquals(LayoutVariant.MINIMAL, plan.variant());
        // The layout canvas draws the minimal layout: the seed, with everything put away.
        assertTrue(plan.shownLayout().slot(com.termux.app.place.Element.APPS).hidden);
        assertFalse(plan.isDirty());

        places.forVariant(LayoutVariant.MINIMAL).setAppsRow(PORTRAIT, RowPlacement.BOTTOM);
        assertTrue(plan.isDirty());
        assertFalse(plan.shownLayout().slot(com.termux.app.place.Element.APPS).hidden);
        // Toggling minimal mode under the open editor does not move what it edits.
        places.setMinimal(false);
        assertFalse(plan.shownLayout().slot(com.termux.app.place.Element.APPS).hidden);

        plan.revert();
        assertFalse(plan.isDirty());
        assertTrue(plan.shownLayout().slot(com.termux.app.place.Element.APPS).hidden);
        // The normal layout was never in it.
        assertFalse(places.forVariant(LayoutVariant.NORMAL).resolve(PORTRAIT)
            .slot(com.termux.app.place.Element.APPS).hidden);
    }

    @Test
    public void anEditorOpenedOutsideMinimalModeEditsTheNormalLayoutAndLeavesMinimalBe() {
        LayoutEditorPlan plan = LayoutEditorPlan.enter(places, PaneWallPage.TERMINAL, PORTRAIT);
        assertEquals(LayoutVariant.NORMAL, plan.variant());
        places.forVariant(LayoutVariant.MINIMAL).setAppsRow(PORTRAIT, RowPlacement.BOTTOM);
        assertFalse("the minimal layout is not this session's to lose", plan.isDirty());
    }
}
