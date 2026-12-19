package com.termux.app.terminal;

import androidx.annotation.NonNull;

/**
 * Free windows' pure rules: what a window must do to reach the arrangement it is toggled to, and
 * where a freshly freed pane lands.
 *
 * <p>Two arrangements share one set of panes. In <b>tiled</b> the panes live in the window's
 * split tree, exactly as they always have. In <b>free</b> every pane is a floating window of
 * the kind {@code pane.toggle_float} already creates — dragged by its handle, resized at its
 * corner, clamped on screen by {@code TerminalPaneController.clampFloatFractions} — and the split
 * tree is kept aside as a snapshot so returning to tiled restores the geometry the user had, rather
 * than recomputing a fresh one. The arrangement is per window and never persisted as a mode:
 * a window is free exactly while it carries its snapshot, and shows again as it was left.
 * Nothing here knows about leaves, views or sessions; the controller applies the answers.
 */
public final class FreeWindowPolicy {

    /** Which arrangement the panes of a window are in. */
    public enum Mode {
        TILED,
        FREE
    }

    /** What bringing one window in line with the mode asks of it. */
    public enum Reconcile {
        /** Already in step; nothing to do. */
        NONE,
        /** Detach the window's panes into free windows, keeping its split tree as a snapshot. */
        ENTER_FREE,
        /** Rebuild the window's split tree from the snapshot taken on entering free mode. */
        EXIT_FREE
    }

    private FreeWindowPolicy() {}

    /** The other arrangement: the one a toggle on the window on screen asks for. */
    @NonNull
    public static Mode opposite(@NonNull Mode mode) {
        return mode == Mode.FREE ? Mode.TILED : Mode.FREE;
    }

    /**
     * What one window must do to reach {@code mode}. A window is free exactly while it carries the
     * snapshot its tiled tree was kept as, so the same question answers the same way however the
     * window got there. An empty window is never converted: there is nothing to free, and
     * converting it would only manufacture the one arrangement (no panes at all) nothing
     * downstream expects.
     */
    @NonNull
    public static Reconcile reconcile(@NonNull Mode mode, boolean windowFree, int leafCount) {
        if (leafCount <= 0) return Reconcile.NONE;
        if (mode == Mode.FREE && !windowFree) return Reconcile.ENTER_FREE;
        if (mode == Mode.TILED && windowFree) return Reconcile.EXIT_FREE;
        return Reconcile.NONE;
    }

    /**
     * Where the {@code index}-th freshly freed pane lands, as host fractions
     * {@code {left, top, width, height}}: a window a little over half the screen, cascaded so
     * panes freed together do not stack exactly on each other and every fourth one starts again
     * where the first did. Fractions rather than pixels, so a rotation or a keyboard resize keeps
     * the pane proportionally where it was put (the clamp in the controller owns the pixels).
     */
    @NonNull
    public static float[] cascadeFrac(int index) {
        int step = ((index % 4) + 4) % 4;
        float offset = .05f * step;
        return new float[] {.14f + offset, .1f + offset, .62f, .55f};
    }
}
