package com.termux.app.terminal;

/**
 * The shape a pane may actually wear, given how big it is.
 *
 * <p>A pane's corner radius is one number for the whole window — the surface editor's radius, or
 * the 10dp glass default — and it is chosen against a full-height pane. Split a window four or five
 * times and a pane is a few text rows tall, at which point that same radius is half the pane: the
 * outline clip turns the slab into a lozenge, the lit rim's four arcs meet in the middle with no
 * straight edge between them, and the cells behind the clip lose their corners. Capping the radius
 * at a third of the shorter side keeps at least a third of every edge straight, which is what makes
 * a two-row pane read as a small rectangle rather than as a pill.
 *
 * <p>Pure arithmetic, so the cap can be asserted without a view tree or a live split.
 */
public final class PaneShape {

    private PaneShape() {}

    /** Fraction of the shorter side a corner arc may claim. */
    private static final float MAX_RADIUS_SHARE = 1f / 3f;

    /**
     * How far in from a square corner a corner arc of radius r reaches, as a share of r.
     *
     * <p>The arc's furthest point from the corner it replaces lies on the 45° diagonal, at
     * r·(1 − 1/√2) ≈ 0.293r along both axes.
     */
    private static final float ARC_DEPTH_SHARE = 1f - (float) (1d / Math.sqrt(2d));

    /**
     * The radius to draw a pane of this size with.
     *
     * @return {@code requestedPx} for any pane big enough to wear it, the capped radius for a pane
     *     that is not, and 0 for a pane with no size yet (nothing to round).
     */
    public static float radiusForBounds(float requestedPx, int widthPx, int heightPx) {
        if (requestedPx <= 0f || widthPx <= 0 || heightPx <= 0)
            return 0f;
        float cap = Math.min(widthPx, heightPx) * MAX_RADIUS_SHARE;
        return Math.min(requestedPx, cap);
    }

    /**
     * The clearance a rounded corner of this radius owes whatever is drawn inside it.
     *
     * <p>Content held this far off every edge has its own four corners land exactly on the arc, so
     * nothing behind the clip is cut — and no more than that is spent, which matters when the
     * clearance is paid for in terminal columns and rows. Rounded up, so it is never a sub-pixel
     * short of the arc it has to clear.
     *
     * @return 0 for a square corner, which owes its content nothing.
     */
    public static int contentInsetPx(float radiusPx) {
        if (radiusPx <= 0f)
            return 0;
        return (int) Math.ceil(radiusPx * ARC_DEPTH_SHARE);
    }

    /** The clearance a pane of this size owes, at the radius it can actually wear. */
    public static int contentInsetForBounds(float requestedRadiusPx, int widthPx, int heightPx) {
        return contentInsetPx(radiusForBounds(requestedRadiusPx, widthPx, heightPx));
    }

    /**
     * The radius content held {@code insetPx} off every edge turns at, concentric with a pane
     * wearing {@code radiusPx}: inset plus this radius makes the pane's radius on both axes, so
     * the content arc shares the outline's centre and runs parallel to it. 0 once the inset
     * reaches the radius, where no concentric arc is left to turn at.
     */
    public static float contentRadiusPx(float radiusPx, int insetPx) {
        return Math.max(0f, radiusPx - Math.max(0, insetPx));
    }

    // --- rim stroke geometry -------------------------------------------------------------

    /**
     * How far in from the pane's edge a rim stroke's centreline sits: half its width, so the
     * stroke painted on that centreline just reaches the edge it belongs to and no further.
     *
     * <p>Both of a rim's edges are then concentric with the pane's own corner: the centreline
     * rectangle is inset {@link #rimCentreInsetPx} at radius {@link #rimCentreRadiusPx}, and its
     * inner edge — the one everything behind the rim is clipped at — is the full stroke in at
     * {@link #rimInnerRadiusPx}. Centre inset plus centre radius, inner inset plus inner radius,
     * each make the pane's radius: the arc centres coincide, and the inner arc runs parallel to
     * the outer one at exactly one stroke-width's distance, along the straight edges and around
     * the corner alike. A stroke drawn any other way — its corner radius copied unadjusted onto
     * the inset rect, or the window's radius worn uncapped on a small pane — puts the inner arc's
     * centre elsewhere and the gap beside the fill wanders, widest on the corner's diagonal,
     * which is the one place the eye checks a border against its fill.
     */
    public static float rimCentreInsetPx(float strokePx) {
        return Math.max(0f, strokePx) / 2f;
    }

    /** The radius the rim stroke's centreline turns at, for a pane wearing {@code radiusPx}. */
    public static float rimCentreRadiusPx(float radiusPx, float strokePx) {
        return Math.max(0f, radiusPx - rimCentreInsetPx(strokePx));
    }

    /** How far in from the pane's edge the rim stroke's inner edge sits: the full stroke. */
    public static float rimInnerInsetPx(float strokePx) {
        return Math.max(0f, strokePx);
    }

    /**
     * The radius the rim stroke's inner edge turns at. This is the arc everything behind the rim
     * — the padding-fill band and the grid it clips — must stop at, so fill and stroke meet along
     * one edge instead of the fill showing past the stroke or falling short of it.
     */
    public static float rimInnerRadiusPx(float radiusPx, float strokePx) {
        return Math.max(0f, radiusPx - rimInnerInsetPx(strokePx));
    }

    /**
     * The margin one edge takes when the content along it already starts {@code headroomPx} in
     * from the content box's own edge, so that the content sits the same {@code sideInsetPx} off
     * this edge as off the others.
     *
     * <p>A terminal's first row of cells does not start at its view's top: the renderer sets it
     * {@code mFontLineSpacingAndAscent} down. That headroom is clearance the top edge already has,
     * so the margin only makes up the rest of the inset — the first cell's corner then lands at
     * ({@code sideInsetPx}, {@code sideInsetPx}), the 45° point {@link #contentInsetPx} clears,
     * exactly where the last row's corner lands against the bottom arc. Never below 0: headroom
     * past the inset is simply not clearance this edge has to add.
     *
     * @return the edge's own margin, before the headroom
     */
    public static int topInsetPx(int sideInsetPx, int headroomPx) {
        return Math.max(0, sideInsetPx - Math.max(0, headroomPx));
    }

    // --- expressive wavy border (Material You floating panes) ---------------------------

    /**
     * The wavelength to actually draw a wavy border with: the perimeter divided into a whole
     * number of waves nearest the requested wavelength, so the wave closes seamlessly where
     * it started instead of meeting itself at a different phase.
     *
     * @return the fitted wavelength, or 0 for a perimeter or request that cannot wave.
     */
    public static float wavyWavelengthPx(float perimeterPx, float requestedPx) {
        if (perimeterPx <= 0f || requestedPx <= 0f)
            return 0f;
        int waves = Math.max(1, Math.round(perimeterPx / requestedPx));
        return perimeterPx / waves;
    }

    /**
     * How far a wavy border stands off its straight edge at {@code arcLengthPx} along the
     * perimeter: a sine swing reaching the amplitude a quarter-wave along, crossing zero at
     * the seam and every half-wave. Pure, so the swing can be asserted without a canvas.
     */
    public static float wavyOffsetPx(float arcLengthPx, float wavelengthPx, float amplitudePx) {
        if (wavelengthPx <= 0f || amplitudePx == 0f)
            return 0f;
        return amplitudePx * (float) Math.sin(2d * Math.PI * arcLengthPx / wavelengthPx);
    }
}
