package com.termux.app.statusbar;

import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Where the clock stands along the bar, alone and beside the media row or the pinned cards.
 *
 * <p>Alone, the widget centres inside its own bounds, so a centred clock is only centred on the
 * bar if the cell is — and the cell used to run from the place icon to the gutter, putting
 * "centre" 26dp toward the trailing edge. Shared, the clock used to stand at the leading edge
 * whatever the alignment said.</p>
 */
public class TopPaneSlotRowTest {

    private static final String LEFT = TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_LEFT;
    private static final String CENTER = TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_CENTER;
    private static final String RIGHT = TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_RIGHT;

    private static final int WIDTH = 1080;
    private static final int LEADING = 192; // 64dp at 3x
    private static final int GUTTER = 36;   // 12dp at 3x
    private static final int GAP = 36;      // 12dp at 3x
    private static final int CLOCK = 400;

    // ---- Alone ----------------------------------------------------------------

    @Test
    public void aloneLeftRunsFromThePlaceIconToTheGutter() {
        TopPaneSlotRow row = TopPaneSlotRow.alone(WIDTH, LEADING, GUTTER, LEFT);
        assertEquals(LEADING, row.clockStart);
        assertEquals(WIDTH - GUTTER, row.clockEnd);
        assertEquals("nothing shares the slot", 0, row.sideWidth());
    }

    @Test
    public void aloneRightRunsFromThePlaceIconToTheGutter() {
        TopPaneSlotRow row = TopPaneSlotRow.alone(WIDTH, LEADING, GUTTER, RIGHT);
        assertEquals(LEADING, row.clockStart);
        assertEquals(WIDTH - GUTTER, row.clockEnd);
    }

    @Test
    public void aloneCentreIsSymmetricAboutTheBar() {
        TopPaneSlotRow row = TopPaneSlotRow.alone(WIDTH, LEADING, GUTTER, CENTER);
        assertEquals("the cell's centre must be the bar's centre",
            WIDTH / 2f, (row.clockStart + row.clockEnd) / 2f, .5f);
        assertEquals("the cell keeps clear of the place icon", LEADING, row.clockStart);
    }

    @Test
    public void aloneCentreFollowsWiderLeadingIcons() {
        int wider = LEADING + 120;
        TopPaneSlotRow row = TopPaneSlotRow.alone(WIDTH, wider, GUTTER, CENTER);
        assertEquals(wider, row.clockStart);
        assertEquals(WIDTH - wider, row.clockEnd);
    }

    @Test
    public void unknownAndNullFallBackToLeft() {
        TopPaneSlotRow left = TopPaneSlotRow.alone(WIDTH, LEADING, GUTTER, LEFT);
        for (String alignment : new String[] {null, "middle"}) {
            TopPaneSlotRow alone = TopPaneSlotRow.alone(WIDTH, LEADING, GUTTER, alignment);
            assertEquals(left.clockStart, alone.clockStart);
            assertEquals(left.clockEnd, alone.clockEnd);
            TopPaneSlotRow shared = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, CLOCK,
                alignment);
            assertEquals(LEADING, shared.clockStart);
        }
    }

    @Test
    public void aBarNarrowerThanItsInsetsYieldsAnEmptyCellNotANegativeOne() {
        TopPaneSlotRow row = TopPaneSlotRow.alone(300, LEADING, GUTTER, CENTER);
        assertEquals(0, row.clockWidth());
    }

    // ---- Shared ---------------------------------------------------------------

    @Test
    public void sharedLeftIsTheLayoutTheMediaAndCardFixesWereMadeAgainst() {
        TopPaneSlotRow row = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, CLOCK,
            LEFT);
        assertEquals(LEADING, row.clockStart);
        assertEquals(LEADING + CLOCK, row.clockEnd);
        assertEquals(LEADING + CLOCK + GAP, row.sideStart);
        assertEquals("the side content still ends at the gutter, where the media row's "
            + "end inset is measured from", WIDTH - GUTTER, row.sideEnd);
    }

    @Test
    public void sharedRightSetsTheClockAgainstTheGutterAndTheContentBeforeIt() {
        TopPaneSlotRow row = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, CLOCK,
            RIGHT);
        assertEquals(WIDTH - GUTTER, row.clockEnd);
        assertEquals(CLOCK, row.clockWidth());
        assertEquals(LEADING, row.sideStart);
        assertEquals(row.clockStart - GAP, row.sideEnd);
    }

    @Test
    public void sharedCentreStandsWhereLeftDoesSoTheContentKeepsItsRoom() {
        TopPaneSlotRow left = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, CLOCK, LEFT);
        TopPaneSlotRow centre = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, CLOCK, CENTER);
        assertEquals(left.clockStart, centre.clockStart);
        assertEquals(left.clockEnd, centre.clockEnd);
        assertEquals(left.sideStart, centre.sideStart);
        assertEquals(left.sideEnd, centre.sideEnd);
    }

    @Test
    public void sharedClockWiderThanTheRunIsCappedAndLeavesNoNegativeRun() {
        TopPaneSlotRow row = TopPaneSlotRow.shared(WIDTH, LEADING, GUTTER, GAP, WIDTH * 2,
            RIGHT);
        assertEquals(WIDTH - GUTTER - LEADING, row.clockWidth());
        assertEquals(0, row.sideWidth());
    }

    // ---- HyprYou's centred pill -------------------------------------------------

    private static final int PAD = 30;        // 10dp at 3x, one side of the pill
    private static final int RUN_END = WIDTH - GUTTER;

    private static float pillCentre(TopPaneSlotRow row) {
        return (row.clockStart + row.clockEnd + 2 * PAD) / 2f;
    }

    @Test
    public void centeredPillAloneStandsOnTheRunCentreLine() {
        TopPaneSlotRow row = TopPaneSlotRow.centeredPill(GUTTER, RUN_END, GAP, CLOCK, PAD, 0);
        assertEquals(CLOCK, row.clockWidth());
        assertEquals(WIDTH / 2f, pillCentre(row), .5f);
        assertEquals("nothing shares the slot alone", 0, row.sideWidth());
    }

    @Test
    public void centeredPillBesideMediaCentresWhenTheRunCanHoldBoth() {
        int width = 2560;
        int face = 600;
        TopPaneSlotRow row = TopPaneSlotRow.centeredPill(GUTTER, width - GUTTER, GAP, face,
            PAD, 360);
        assertEquals(width / 2f, pillCentre(row), .5f);
        assertEquals("the side content starts one gap past the pill itself",
            row.clockEnd + 2 * PAD + GAP, row.sideStart + 2 * PAD);
        assertEquals(width - GUTTER, row.sideEnd);
        assertTrue("and keeps far more than its minimum run",
            row.sideEnd - (row.sideStart + 2 * PAD) > 360);
    }

    @Test
    public void centeredPillOnANarrowRunKeepsTheMediaMinimumRun() {
        TopPaneSlotRow row = TopPaneSlotRow.centeredPill(GUTTER, RUN_END, GAP, CLOCK, PAD, 360);
        assertEquals("the media row keeps its least run after the pill",
            360, row.sideEnd - (row.sideStart + 2 * PAD));
        assertTrue("the pill stands as near the centre as that allows",
            pillCentre(row) < WIDTH / 2f);
        assertEquals(CLOCK, row.clockWidth());
    }

    @Test
    public void centeredPillWiderThanItsRunIsCappedInsideIt() {
        TopPaneSlotRow row = TopPaneSlotRow.centeredPill(GUTTER, RUN_END, GAP, WIDTH * 2,
            PAD, 360);
        assertEquals(GUTTER, row.clockStart);
        assertTrue(row.clockEnd + 2 * PAD <= RUN_END);
        assertTrue(row.clockWidth() >= 0);
    }
}
