package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The free-window mode's pure rules: how the persisted mode reads back, what a window must do to
 * match it, and where a freshly freed pane lands.
 *
 * <p>Two arrangements share one set of panes. In <b>tiled</b> mode the panes live in the window's
 * split tree, exactly as they always have. In <b>free</b> mode every pane is a floating window of
 * the kind {@code pane.toggle_float} already creates — dragged by its handle, resized at its
 * corner, clamped on screen by {@code TerminalPaneController.clampFloatFractions} — and the split
 * tree is kept aside as a snapshot so returning to tiled restores the geometry the user had, rather
 * than recomputing a fresh one. Nothing here knows about leaves, views or sessions; the controller
 * applies the answers.
 *
 * <p>Fail-safe first: anything unrecognised in the stored mode reads back as tiled, so a corrupt or
 * hand-edited preference can never strand the home screen in a mode its panes cannot render.
 */
public final class FreeWindowPolicy {

    /** Stored value for the shipped arrangement: panes in a split tree. */
    public static final String STORED_TILED = "tiled";
    /** Stored value for free windows: every pane a movable, resizable floating window. */
    public static final String STORED_FREE = "free";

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

    /** The mode a stored preference names; null or anything unknown is tiled, today's behaviour. */
    @NonNull
    public static Mode modeFromStored(@Nullable String stored) {
        return STORED_FREE.equals(stored) ? Mode.FREE : Mode.TILED;
    }

    /** The stored spelling of {@code mode}, for the preference the next start reads back. */
    @NonNull
    public static String storedFor(@NonNull Mode mode) {
        return mode == Mode.FREE ? STORED_FREE : STORED_TILED;
    }

    /** The other arrangement: the one a mode-switch keypress asks for. */
    @NonNull
    public static Mode opposite(@NonNull Mode mode) {
        return mode == Mode.FREE ? Mode.TILED : Mode.FREE;
    }

    /**
     * What one window must do to match {@code mode}. A window is free exactly while it carries the
     * snapshot its tiled tree was kept as, so the same question answers the same way however the
     * window got there — toggled directly, or shown later while the mode had already changed. An
     * empty window is never converted: there is nothing to free, and converting it would only
     * manufacture the one arrangement (no panes at all) nothing downstream expects.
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
