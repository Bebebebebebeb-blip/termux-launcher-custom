package com.termux.app.statusbar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;

/**
 * Where the clock and whatever shares the widget slot with it stand along the bar, in px from the
 * slot's start. This is the one place the clock alignment turns into a position; the slot measures
 * and lays out what it answers. Pure, so it tests on the JVM. {@link TopPaneSlotBudget} is the
 * same slot's other axis: how tall the cards and the media row are and where they stand.
 *
 * <p>The run is the bar less the place icon's leading cell and the trailing gutter. The widget
 * paints its face inside its own bounds at the same alignment, so these bounds decide where the
 * face lands.</p>
 *
 * <ul>
 *   <li><b>Alone</b>, Left and Right give the clock the whole run and the widget sets the face
 *   against the edge asked for. Centre mirrors the leading cell on the trailing side, so the face
 *   lands on the bar's own centre line however wide the place icons grow.</li>
 *   <li><b>Shared</b> with the media row or pinned cards, the clock is as wide as its face and the
 *   side content takes the rest of the run, on the far side of the clock. Left keeps the clock
 *   after the place icon and the content after it, which is where every card and media fix was
 *   made. Right sets the clock against the gutter and the content before it. Centre stands where
 *   Left does: pulled to the middle it left the media row too little room for its album art,
 *   so a centred clock steps aside for whatever shares the bar.</li>
 *   <li><b>A centred pill</b> ({@link #centeredPill}) is HyprYou's expanded clock: the pill —
 *   the face grown by its padding on both sides — stands on the run's centre line, alone or
 *   with the side content after it. Shared, the centre is clamped so the side content keeps at
 *   least {@code minSideWidth}: on a run too narrow for both, the pill stands as near the centre
 *   as that minimum allows and the media row keeps its room. The returned coordinates stay in
 *   the slot's own (pre-padding) space, so the pill's left edge is {@code clockStart} and its
 *   right edge is {@code clockEnd} grown by the padding twice over.</li>
 * </ul>
 */
public final class TopPaneSlotRow {

    public final int clockStart;
    public final int clockEnd;
    /** The run the media row or the pinned cards take; empty ({@code sideStart == sideEnd}) alone. */
    public final int sideStart;
    public final int sideEnd;

    private TopPaneSlotRow(int clockStart, int clockEnd, int sideStart, int sideEnd) {
        this.clockStart = clockStart;
        this.clockEnd = Math.max(clockStart, clockEnd);
        this.sideStart = sideStart;
        this.sideEnd = Math.max(sideStart, sideEnd);
    }

    public int clockWidth() {
        return clockEnd - clockStart;
    }

    public int sideWidth() {
        return sideEnd - sideStart;
    }

    /** The clock with the slot to itself: its cell, which the face aligns itself inside. */
    @NonNull
    public static TopPaneSlotRow alone(int width, int leadingCell, int gutter,
                                       @Nullable String alignment) {
        int start = leadingCell;
        int end = width - gutter;
        if (isCenter(alignment)) {
            int inset = Math.max(leadingCell, gutter);
            start = inset;
            end = width - inset;
        }
        return new TopPaneSlotRow(start, end, start, start);
    }

    /**
     * The clock beside the media row or pinned cards.
     *
     * @param clockWidth the width the face paints at the slot's fit, already capped to the run
     */
    @NonNull
    public static TopPaneSlotRow shared(int width, int leadingCell, int gutter, int gap,
                                        int clockWidth, @Nullable String alignment) {
        int runStart = leadingCell;
        int runEnd = width - gutter;
        int clock = Math.max(0, Math.min(clockWidth, runEnd - runStart));
        if (isRight(alignment)) {
            int clockStart = runEnd - clock;
            return new TopPaneSlotRow(clockStart, runEnd, runStart, clockStart - gap);
        }
        // Left, and Centre with it: the clock after the place icon, the content after it.
        return new TopPaneSlotRow(runStart, runStart + clock, runStart + clock + gap, runEnd);
    }

    /**
     * HyprYou's expanded clock pill, centred on the run between {@code runStart} and
     * {@code runEnd} — the slot hands it the bar less its two gutters, with no place-icon cell
     * to keep clear, because the expanded HyprYou bar carries no place marks.
     *
     * @param clockFaceWidth the face itself, already capped to the run by the slot
     * @param pillPadPx the pill's padding on one side; the pill is the face grown by twice this
     * @param minSideWidth the least run the media row or pinned cards keep after the pill;
     *                     {@code 0} stands the pill alone, with no side run
     */
    @NonNull
    public static TopPaneSlotRow centeredPill(int runStart, int runEnd, int gap,
                                              int clockFaceWidth, int pillPadPx,
                                              int minSideWidth) {
        int runWidth = Math.max(0, runEnd - runStart);
        int pad = Math.max(0, pillPadPx);
        int face = Math.max(0, Math.min(clockFaceWidth, Math.max(0, runWidth - 2 * pad)));
        int pillWidth = face + 2 * pad;
        // The pill's centre on the run's centre line, then pulled back only as far as the side
        // content's minimum run forces it: on a narrow bar the pill stands at the run's start
        // and the side content takes what is left of it, centred as near the middle as the
        // media's room allows.
        int desiredLeft = runStart + (runWidth - pillWidth) / 2;
        int latestLeft = runEnd - Math.max(0, minSideWidth) - Math.max(0, gap) - pillWidth;
        int pillLeft = Math.max(runStart, Math.min(desiredLeft, Math.max(runStart, latestLeft)));
        int clockStart = pillLeft;
        int clockEnd = clockStart + face;
        if (minSideWidth <= 0) {
            return new TopPaneSlotRow(clockStart, clockEnd, clockStart, clockStart);
        }
        // Pre-padding coordinates, as shared() leaves them: the slot grows the trailing edge by
        // the padding twice over, which puts the side content one gap past the pill itself.
        return new TopPaneSlotRow(clockStart, clockEnd, clockEnd + Math.max(0, gap), runEnd);
    }

    private static boolean isCenter(@Nullable String alignment) {
        return TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_CENTER.equals(alignment);
    }

    private static boolean isRight(@Nullable String alignment) {
        return TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_RIGHT.equals(alignment);
    }
}
