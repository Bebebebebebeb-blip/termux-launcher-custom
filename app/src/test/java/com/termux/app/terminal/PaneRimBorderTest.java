package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.app.GlassRimRenderer;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * What a frame's border is made of. A lone pane wears the shared rim, so none of its pixels may
 * be the Material active colour; the focused pane of a split wears exactly that colour; a pane
 * asking for the user wears the attention colour. Under Docked the insert's line is the
 * opening's: the theme's outline role at the divider's strength, round the insert's corners.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.P})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PaneRimBorderTest {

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

    private static final int SIZE = 200;
    private static final float RADIUS = 24f;

    private static Activity activity() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        return activity;
    }

    private static Bitmap draw(FrameLayout frame) {
        return draw(frame, SIZE, SIZE);
    }

    private static Bitmap draw(FrameLayout frame, int width, int height) {
        Drawable border = frame.getForeground();
        assertNotNull(border);
        border.setBounds(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        border.draw(new Canvas(bitmap));
        return bitmap;
    }

    /** Whether any drawn pixel carries this colour's RGB. */
    private static boolean hasColour(Bitmap bitmap, int colour) {
        int rgb = colour & 0xFFFFFF;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int p = bitmap.getPixel(x, y);
                if ((p >>> 24) > 0 && (p & 0xFFFFFF) == rgb) return true;
            }
        }
        return false;
    }

    @Test
    public void aLonePaneFrameNoLongerUsesTheActiveColour() {
        Activity activity = activity();
        PaneBorderStyle.Palette palette = PaneRim.palette(activity);
        for (boolean glass : new boolean[] {false, true}) {
            FrameLayout frame = new FrameLayout(activity);
            new PaneRim().apply(frame, glass, RADIUS,
                PaneBorderStyle.decide(1, true, false, palette), null);
            assertFalse("glass=" + glass, hasColour(draw(frame), palette.focus));
        }
    }

    @Test
    public void theFocusedPaneOfASplitWearsTheActiveColour() {
        Activity activity = activity();
        PaneBorderStyle.Palette palette = PaneRim.palette(activity);
        // Plain only: the lit glass rim shades its tint, so its pixels are not exact.
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, RADIUS,
            PaneBorderStyle.decide(2, true, false, palette), null);
        assertTrue(hasColour(draw(frame), palette.focus));
    }

    @Test
    public void aPaneAskingForAttentionWearsTheAttentionColour() {
        Activity activity = activity();
        PaneBorderStyle.Palette palette = PaneRim.palette(activity);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, RADIUS,
            PaneBorderStyle.decide(1, true, true, palette), null);
        assertTrue(hasColour(draw(frame), palette.attention));
        assertFalse(palette.attention == palette.focus);
    }

    /** A colour no theme role resolves to, standing in for the glass's gradient rim. */
    private static final int GLASS_RIM = 0xFFFF00FF;

    /** The line's expected colour: the theme's own outline role at the divider's alpha. */
    private static int outlineLine(Activity activity) {
        return MaterialColors.getColor(activity,
            com.google.android.material.R.attr.colorOutline, Color.MAGENTA);
    }

    private static void assertIsTheLine(Bitmap bitmap, Activity activity, String where) {
        int outline = outlineLine(activity);
        // The middle of the top edge, well clear of the arcs: the line's own pixel.
        int p = bitmap.getPixel(SIZE / 2, 0);
        assertEquals(where + ": the divider's strength", PaneRim.lineColour(activity) >>> 24,
            Color.alpha(p), 2);
        assertEquals(where + ": red", Color.red(outline), Color.red(p), 3);
        assertEquals(where + ": green", Color.green(outline), Color.green(p), 3);
        assertEquals(where + ": blue", Color.blue(outline), Color.blue(p), 3);
        // The screen-side corner pixel lies outside the arc: the line follows the corner.
        assertEquals(where + ": the corner is round", 0, Color.alpha(bitmap.getPixel(0, 0)));
        assertFalse(where + ": no glass rim", hasColour(bitmap, GLASS_RIM));
    }

    @Test
    public void theDockedInsertWearsTheOpeningLineInTheOutlineRole() {
        Activity activity = activity();
        assertTrue("an outline, not white", (outlineLine(activity) & 0xFFFFFF) != 0xFFFFFF);
        for (boolean glass : new boolean[] {false, true}) {
            FrameLayout frame = new FrameLayout(activity);
            new PaneRim().apply(frame, glass, RADIUS, PaneBorderStyle.lone(), new Style(true));
            assertIsTheLine(draw(frame), activity, "glass=" + glass);
        }
    }

    @Test
    public void theLoneHostLineIsTheSameLine() {
        Activity activity = activity();
        Drawable line = PaneRim.openingLine(activity, RADIUS);
        line.setBounds(0, 0, SIZE, SIZE);
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        line.draw(new Canvas(bitmap));
        assertIsTheLine(bitmap, activity, "host");
    }

    @Test
    public void theLineResolvesPerTheme() {
        int nightOutline;
        RuntimeEnvironment.setQualifiers("+night");
        try {
            Activity night = activity();
            nightOutline = outlineLine(night);
            FrameLayout frame = new FrameLayout(night);
            new PaneRim().apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(true));
            assertIsTheLine(draw(frame), night, "night");
        } finally {
            RuntimeEnvironment.setQualifiers("+notnight");
        }
        assertTrue("light and dark resolve their own outline",
            outlineLine(activity()) != nightOutline);
    }

    @Test
    public void floatingCardsKeepTheGlassRim() {
        Activity activity = activity();
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(false));
        assertTrue(hasColour(draw(frame), GLASS_RIM));
    }

    @Test
    public void aStyleFlipAtTheSameCornersChangesTheLine() {
        Activity activity = activity();
        FrameLayout frame = new FrameLayout(activity);
        PaneRim rim = new PaneRim();
        rim.apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(true));
        Drawable docked = frame.getForeground();
        rim.apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(false));
        assertTrue("Floating brings the glass rim back", hasColour(draw(frame), GLASS_RIM));
        assertNotSame(docked, frame.getForeground());
        rim.apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(true));
        assertFalse("and Docked takes it away again", hasColour(draw(frame), GLASS_RIM));
    }

    @Test
    public void theStyleKeyTellsTheTwoStylesApart() {
        assertFalse(PaneStyleKey.of(new Style(true)).equals(PaneStyleKey.of(new Style(false))));
        assertEquals(PaneStyleKey.of(new Style(true)), PaneStyleKey.of(new Style(true)));
    }

    /** A pane's slab as the border sees it, its program's edge switched by the test. */
    private static final class FakeSlab extends android.view.View implements PaneRim.SlabEdge {
        boolean edge;
        @Nullable Runnable told;

        FakeSlab(@NonNull android.content.Context context, boolean edge) {
            super(context);
            this.edge = edge;
        }

        @Override public boolean drawsEdge() { return edge; }
        @Override public void setOnEdgeChanged(@Nullable Runnable onEdgeChanged) { told = onEdgeChanged; }

        void flip(boolean drawsEdge) {
            edge = drawsEdge;
            if (told != null) told.run();
        }
    }

    /** A glass pane's frame holding {@code slab}, as the pane leaf nests it. */
    private static FrameLayout frameWith(@NonNull Activity activity, @Nullable FakeSlab slab) {
        FrameLayout frame = new FrameLayout(activity);
        if (slab != null) frame.addView(slab);
        return frame;
    }

    @Test
    public void aSlabWhoseProgramDrawsTheEdgeWearsNoRimOverIt() {
        // Floating panes wore the gradient rim over the program's gathered light: two edges. The
        // resting border asks the slab itself, so it yields only while that slab draws its edge.
        Activity activity = activity();
        FakeSlab slab = new FakeSlab(activity, true);
        FrameLayout frame = frameWith(activity, slab);
        new PaneRim().apply(frame, true, RADIUS, PaneBorderStyle.lone(), new Style(false));
        Bitmap drawn = draw(frame);
        assertFalse(hasColour(drawn, GLASS_RIM));
        assertFalse("not the fallback line either", hasColour(drawn, outlineLine(activity)));
        assertNotNull("the slab is listened to", slab.told);

        // The slab goes plain (its frame lost, the program refused, the look gone): the rim
        // comes back on the next draw, and the border is told to redraw.
        boolean[] invalidated = {false};
        frame.getForeground().setCallback(new Drawable.Callback() {
            @Override public void invalidateDrawable(@NonNull Drawable who) { invalidated[0] = true; }
            @Override public void scheduleDrawable(@NonNull Drawable who, @NonNull Runnable what, long when) {}
            @Override public void unscheduleDrawable(@NonNull Drawable who, @NonNull Runnable what) {}
        });
        slab.flip(false);
        assertTrue(invalidated[0]);
        assertTrue(hasColour(draw(frame), GLASS_RIM));
        slab.flip(true);
        assertFalse(hasColour(draw(frame), GLASS_RIM));

        // A slab that never drew its edge keeps the rim from the first draw.
        FrameLayout plainSlab = frameWith(activity, new FakeSlab(activity, false));
        new PaneRim().apply(plainSlab, true, RADIUS, PaneBorderStyle.lone(), new Style(false));
        assertTrue(hasColour(draw(plainSlab), GLASS_RIM));

        // A frame that is not glass has no program under it and keeps its line, slab or none.
        FrameLayout plain = frameWith(activity, new FakeSlab(activity, true));
        new PaneRim().apply(plain, false, RADIUS, PaneBorderStyle.lone(), new Style(false));
        assertTrue(hasColour(draw(plain), GLASS_RIM));
    }

    @Test
    public void theOpeningLineAndTheDockedEdgesNeverYieldToTheSlab() {
        Activity activity = activity();
        // The Docked insert's opening line is the insert's, not the glass's rim, and stays.
        FrameLayout opening = frameWith(activity, new FakeSlab(activity, true));
        new PaneRim().apply(opening, true, RADIUS, PaneBorderStyle.lone(), new Style(true));
        assertIsTheLine(draw(opening), activity, "opening line");
        // A docked pane (paneDocked) wears its divider edges, not the shared rim, whatever the
        // slab does.
        Style docked = new Style(false, true);
        FrameLayout dockedFrame = frameWith(activity, new FakeSlab(activity, true));
        new PaneRim().apply(dockedFrame, true, RADIUS, PaneBorderStyle.lone(), docked);
        assertTrue(dockedFrame.getForeground() instanceof PaneDividerEdges);
        assertEquals("the shared rim was never asked for", 0, docked.rimsBuilt);
    }

    @Test
    public void theFocusedPaneStillWearsTheActiveColourOverARefractingSlab() {
        Activity activity = activity();
        PaneBorderStyle.Palette palette = PaneRim.palette(activity);
        FakeSlab slab = new FakeSlab(activity, true);
        FrameLayout frame = frameWith(activity, slab);
        new PaneRim().apply(frame, true, RADIUS,
            PaneBorderStyle.decide(2, true, false, palette), new Style(false));
        assertTrue("focus draws its own border, never yielding to the slab",
            frame.getForeground() instanceof com.termux.app.GlassRimDrawable);
        assertTrue(PaneRim.slabEdgeOf(frame) == slab);
        assertTrue(PaneRim.slabEdgeOf(new FrameLayout(activity)) == null);
    }

    /** A glass style whose shared rim is {@link #GLASS_RIM}, Docked or Floating. */
    private static final class Style implements PaneSurfaceStyle {
        private final boolean mOpeningLine;
        private final boolean mDocked;
        private final boolean mStockGeometry;
        /** How many times the shared rim was asked for. */
        int rimsBuilt;
        /** When true the shared rim answers null, leaving PaneRim its fallback line. */
        boolean nullRim;

        /** @param openingLine the Docked insert, whose edge is the opening's line */
        Style(boolean openingLine) {
            this(openingLine, false);
        }

        /** @param docked the retired divider style ({@link PaneSurfaceStyle#paneDocked}) */
        Style(boolean openingLine, boolean docked) {
            this(openingLine, docked, false);
        }

        /** @param stockGeometry Liquid's stock stroke geometry ({@link PaneSurfaceStyle#paneRimStockGeometry}) */
        Style(boolean openingLine, boolean docked, boolean stockGeometry) {
            mOpeningLine = openingLine;
            mDocked = docked;
            mStockGeometry = stockGeometry;
        }

        boolean materialYou;
        @Override public boolean paneCanvasMaterialYou() { return materialYou; }
        @Override public boolean paneOpeningLine() { return mOpeningLine; }
        @Override public boolean paneDocked() { return mDocked; }
        @Override public boolean paneRimStockGeometry() { return mStockGeometry; }
        @Override @Nullable public Drawable paneRimDrawable(float radiusPx) {
            if (nullRim) return null;
            rimsBuilt++;
            GradientDrawable rim = new GradientDrawable();
            rim.setColor(Color.TRANSPARENT);
            rim.setCornerRadius(radiusPx);
            rim.setStroke(1, GLASS_RIM);
            return rim;
        }
        @Override public boolean isPaneGlassActive() { return true; }
        @Override @Nullable public Bitmap paneGlassBlurFrame() { return null; }
        @Override @NonNull public Rect paneGlassBlurFrameRect() { return new Rect(); }
        @Override @Nullable public android.graphics.ColorFilter paneGlassFrostFilter() {
            return null;
        }
        @Override public int paneGlassTintColor() { return 0x40000000; }
        @Override @Nullable public Drawable paneGlassGrainLayer() { return null; }
        @Override public int paneGlassGrainStrength() { return 0; }
        @Override public float paneGlassCornerRadiusPx() { return RADIUS; }
        @Override public int paneGapDp() { return 4; }
    }

    // --- the stroke is concentric with the fill's clip arc ---------------------------------
    //
    // The fill behind a pane is clipped at the rim's inner edge (PaneContentFrame, through
    // PaneShape.rimInnerRadiusPx). For the stroke to meet that fill everywhere, its inner arc
    // must turn about the outline's own centre: one stroke-width in from the outline on a
    // straight edge, and one stroke-width in along the corner's diagonal too. These tests draw
    // each border kind at a density that makes the stroke wide enough to measure, and read the
    // edges back off the pixels — sub-pixel, from the anti-aliased alphas — at the top straight
    // and on the 45° diagonal. A stroke whose radius was copied unadjusted onto its inset rect
    // (the old GradientDrawable line) turns about a centre half a stroke-width further into the
    // corner, which puts both diagonal crossings measurably past where the outline puts them.

    /** How far, in px, a measured edge may sit from the geometry it claims. */
    private static final float EDGE_TOLERANCE = 0.6f;

    /** An activity whose 1dp is {@code density} px, so a border stroke is wide enough to scan. */
    private static Activity denseActivity(float density) {
        Activity activity = activity();
        activity.getResources().getDisplayMetrics().density = density;
        return activity;
    }

    /** The sub-pixel position where an alpha profile crosses half its plateau, or NaN if never. */
    private static float halfCrossing(int[] profile, boolean rising, String where) {
        int plateau = 0;
        for (int alpha : profile) plateau = Math.max(plateau, alpha);
        assertTrue(where + ": something was drawn", plateau > 0);
        float half = plateau / 2f;
        for (int i = 1; i < profile.length; i++) {
            boolean before = rising ? profile[i - 1] < half : profile[i - 1] >= half;
            boolean after = rising ? profile[i] >= half : profile[i] < half;
            if (before && after) {
                float at = (i - 1) + (half - profile[i - 1]) / (float) (profile[i] - profile[i - 1]);
                return at + 0.5f; // sample i is the pixel whose centre sits at i + 0.5
            }
        }
        return Float.NaN;
    }

    /**
     * Asserts a drawn stroke of width {@code stroke} around a {@code radius} corner is
     * concentric with the outline: inner edge one stroke in on the straight, and both diagonal
     * crossings exactly where arcs about the corner's own centre (radius in from both edges)
     * put them.
     */
    private static void assertStrokeIsConcentric(Bitmap bitmap, float radius, float stroke,
                                                 String where) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] straight = new int[height];
        for (int y = 0; y < height; y++)
            straight[y] = Color.alpha(bitmap.getPixel(width / 2, y));
        int[] diagonal = new int[Math.min(width, height)];
        for (int i = 0; i < diagonal.length; i++)
            diagonal[i] = Color.alpha(bitmap.getPixel(i, i));

        float straightInner = halfCrossing(straight, false, where + " straight");
        assertEquals(where + ": the inner edge stands one stroke in on a straight edge",
            stroke, straightInner, EDGE_TOLERANCE);

        float outerAxis = halfCrossing(diagonal, true, where + " diagonal outer");
        float innerAxis = halfCrossing(diagonal, false, where + " diagonal inner");
        double expectOuter = radius * (1d - 1d / Math.sqrt(2d));
        double expectInner = radius - (radius - stroke) / Math.sqrt(2d);
        assertEquals(where + ": the outer arc turns about the outline's centre",
            expectOuter, outerAxis, EDGE_TOLERANCE);
        assertEquals(where + ": the inner arc turns about the outline's centre",
            expectInner, innerAxis, EDGE_TOLERANCE);
        assertEquals(where + ": the gap on the diagonal is the gap on the straight",
            stroke, (innerAxis - outerAxis) * Math.sqrt(2d), EDGE_TOLERANCE * 1.5f);
    }

    @Test
    public void thePlainFocusStrokeIsConcentricWithTheOutline() {
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(2, true, false, palette), null);
        assertStrokeIsConcentric(draw(frame, 240, 240), 64f, PaneRim.stockStrokePx(8f),
            "plain focus");
    }

    @Test
    public void theGlassFocusStrokeIsConcentricWithTheOutline() {
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, true, 64f,
            PaneBorderStyle.decide(2, true, false, palette), null);
        assertStrokeIsConcentric(draw(frame, 240, 240), 64f, GlassRimRenderer.strokePx(8f),
            "glass focus");
    }

    @Test
    public void theUnfocusedFallbackStrokeIsConcentricWithTheOutline() {
        // A lone pane with no style to build its rim from wears the plain line as the shared
        // rim's fallback; that line must meet the fill's clip the same way the focus stroke does.
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(1, true, false, palette), null);
        assertStrokeIsConcentric(draw(frame, 240, 240), 64f, PaneRim.stockStrokePx(8f),
            "unfocused fallback");
    }

    @Test
    public void thePlainStrokeCapsWithTheOutlineOnASmallPane() {
        // A pane a few rows tall wears a third of its height as radius, not the window's: the
        // stroke must turn on that capped arc, or its corners leave the outline's behind.
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(2, true, false, palette), null);
        float capped = PaneShape.radiusForBounds(64f, 160, 48);
        assertStrokeIsConcentric(draw(frame, 160, 48), capped, PaneRim.stockStrokePx(8f),
            "small pane");
    }

    /**
     * The stock stroke's diagonal crossings, measured the same way as the concentric ones: the
     * radius copied unreduced onto the half-stroke inset rect puts both arcs measurably past
     * where the outline's own centre puts them, and the diagonal gap wider than the straight's.
     */
    private static void assertStrokeIsNotConcentric(Bitmap bitmap, float radius, float stroke,
                                                    String where) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] diagonal = new int[Math.min(width, height)];
        for (int i = 0; i < diagonal.length; i++)
            diagonal[i] = Color.alpha(bitmap.getPixel(i, i));

        float outerAxis = halfCrossing(diagonal, true, where + " diagonal outer");
        float innerAxis = halfCrossing(diagonal, false, where + " diagonal inner");
        double expectOuter = radius * (1d - 1d / Math.sqrt(2d));
        double expectInner = radius - (radius - stroke) / Math.sqrt(2d);
        assertTrue(where + ": the outer arc does not turn about the outline's centre ("
                + outerAxis + " vs " + expectOuter + ")",
            Math.abs(outerAxis - expectOuter) > 2 * EDGE_TOLERANCE);
        assertTrue(where + ": the inner arc does not turn about the outline's centre ("
                + innerAxis + " vs " + expectInner + ")",
            Math.abs(innerAxis - expectInner) > 2 * EDGE_TOLERANCE);
    }

    @Test
    public void liquidPlainFocusStrokeIsTheStockStrokeNotTheConcentricOne() {
        // Liquid Glass shipped the GradientDrawable stroke: copied radius, whole-pixel width.
        // The concentric line is HyprYou/Material You's, so the same pane under a stock style
        // must not come out concentric — and must be that GradientDrawable, exactly as shipped.
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(2, true, false, palette), new Style(false, false, true));
        assertTrue("Liquid's plain focus stroke is the stock GradientDrawable",
            frame.getForeground() instanceof GradientDrawable);
        assertStrokeIsNotConcentric(draw(frame, 240, 240), 64f, PaneRim.stockStrokePx(8f),
            "liquid plain focus");
    }

    @Test
    public void liquidSharedRimFallbackIsTheStockStrokeToo() {
        // No shared rim to build from: the fallback line carries the mode's geometry as well,
        // or a Liquid pane resting under no rim factory would change its corners with the mode.
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        Style liquid = new Style(false, false, true);
        liquid.nullRim = true;
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(1, true, false, palette), liquid);
        assertStrokeIsNotConcentric(draw(frame, 240, 240), 64f, PaneRim.stockStrokePx(8f),
            "liquid fallback");
    }

    @Test
    public void theConcentricModesKeepTheConcentricStroke() {
        Activity activity = denseActivity(8f);
        PaneBorderStyle.Palette palette = new PaneBorderStyle.Palette(0xFF00FF00, 0xFFFF0000);
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, false, 64f,
            PaneBorderStyle.decide(2, true, false, palette), new Style(false, false, false));
        assertFalse("not the stock GradientDrawable",
            frame.getForeground() instanceof GradientDrawable);
        assertStrokeIsConcentric(draw(frame, 240, 240), 64f, PaneRim.stockStrokePx(8f),
            "concentric plain focus");
    }

    @Test
    public void theStyleKeyTellsStockGeometryApart() {
        assertFalse(PaneStyleKey.of(new Style(false, false, true))
            .equals(PaneStyleKey.of(new Style(false, false, false))));
    }

    @Test
    public void theOpeningLineFollowsTheRenderingMode() {
        // The host line holds no style, so it reads the mode itself: Liquid's stock stroke
        // under glass, the concentric line under HyprYou and under the legacy Material You a
        // not-yet-migrated store still answers.
        Activity activity = activity();
        com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences prefs =
            com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.build(
                activity, false);
        assertNotNull("preferences to set the mode on", prefs);
        String previous = prefs.getSurfaceRenderingMode();
        try {
            prefs.setSurfaceRenderingMode(
                com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants
                    .TERMUX_APP.SURFACE_RENDERING_GLASS);
            assertTrue("glass: the stock GradientDrawable line",
                PaneRim.openingLine(activity, RADIUS) instanceof GradientDrawable);

            prefs.setSurfaceRenderingMode(
                com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants
                    .TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
            assertFalse("hypr_you: the concentric line",
                PaneRim.openingLine(activity, RADIUS) instanceof GradientDrawable);

            prefs.setSurfaceRenderingMode(
                com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants
                    .TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
            assertFalse("material_you: the concentric line",
                PaneRim.openingLine(activity, RADIUS) instanceof GradientDrawable);
        } finally {
            prefs.setSurfaceRenderingMode(previous);
        }
    }

    @Test
    public void materialYouFocusUsesThePlainConcentricStrokeNotTheGlassRim() {
        Activity activity = activity();
        PaneBorderStyle.Palette palette = PaneRim.palette(activity);
        Style style = new Style(false);
        style.materialYou = true;
        FrameLayout frame = new FrameLayout(activity);
        new PaneRim().apply(frame, true, RADIUS,
            PaneBorderStyle.decide(2, true, false, palette), style);
        assertFalse("no gathered-light rim in Material You",
            frame.getForeground() instanceof com.termux.app.GlassRimDrawable);
        assertTrue(hasColour(draw(frame), palette.focus));
        assertFalse("and no glass rim pixels", hasColour(draw(frame), GLASS_RIM));
    }

    @Test
    public void materialYouHairlineCarriesTheSharedHalfStrengthOutlineVariant() {
        Activity activity = activity();
        int expected = com.termux.app.chrome.MaterialYouSurface.hairlineColor(activity);
        Drawable line = PaneRim.hairline(activity, RADIUS);
        line.setBounds(0, 0, SIZE, SIZE);
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        line.draw(new Canvas(bitmap));
        int pixel = bitmap.getPixel(SIZE / 2, 0);
        assertEquals("the hairline's alpha is the shared hairline alpha",
            Color.alpha(expected), Color.alpha(pixel), 2);
        assertEquals("red", Color.red(expected), Color.red(pixel), 3);
        assertEquals("green", Color.green(expected), Color.green(pixel), 3);
        assertEquals("blue", Color.blue(expected), Color.blue(pixel), 3);
        assertTrue("a hairline, not solid text ink", Color.alpha(pixel) < 200);
    }

    @Test
    public void materialYouLineColourIsTheHairlineRole() {
        Activity activity = activity();
        com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences prefs =
            com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.build(
                activity, false);
        assertNotNull(prefs);
        String previous = prefs.getSurfaceRenderingMode();
        try {
            prefs.setSurfaceRenderingMode(
                com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants
                    .TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
            assertEquals(com.termux.app.chrome.MaterialYouSurface.hairlineColor(activity),
                PaneRim.lineColour(activity));
            assertTrue("still the exact role colour beside the hairline",
                com.termux.app.chrome.MaterialYouSurface.hairlineColor(activity)
                    == PaneRim.lineColour(activity));
        } finally {
            prefs.setSurfaceRenderingMode(previous);
        }
    }

    @Test
    public void clearingTheBorderTakesTheForegroundOff() {
        Activity activity = activity();
        FrameLayout frame = new FrameLayout(activity);
        PaneRim rim = new PaneRim();
        rim.apply(frame, false, RADIUS, PaneBorderStyle.lone(), null);
        assertNotNull(frame.getForeground());
        rim.clear(frame);
        assertEquals(null, frame.getForeground());
    }
}
