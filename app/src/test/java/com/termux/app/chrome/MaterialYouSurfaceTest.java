package com.termux.app.chrome;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.animation.Interpolator;

import com.termux.app.material.M3;
import com.termux.app.terminal.Motion;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.SurfaceSlot;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The Material You mode beside Liquid Glass: glass is the default and the fallback for
 * anything unknown, and the dock — the one surface the prototype migrates — takes one opaque
 * tonal fill instead of the glass stack.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class MaterialYouSurfaceTest {

    private Context context;
    private TermuxAppSharedPreferences preferences;
    private FakeChromeSurfaces surfaces;
    private GlassSurfaceFactory glass;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication().getApplicationContext();
        SharedPreferences store = context.getSharedPreferences("material-you-test",
            Context.MODE_PRIVATE);
        store.edit().clear().commit();
        preferences = new TermuxAppSharedPreferences(context, store, null);
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        surfaces = new FakeChromeSurfaces(context);
        surfaces.prefs = preferences;
        glass = new GlassSurfaceFactory(surfaces);
    }

    @Test
    public void glassIsNotMaterialYouAndUnknownFallsBackToExpressive() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS, preferences.getSurfaceRenderingMode());
        assertFalse(MaterialYouSurface.isMaterialYou(preferences));
        assertFalse(MaterialYouSurface.isMaterialYou(null));

        preferences.setSurfaceRenderingMode("from-a-newer-build");
        assertEquals(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU,
            preferences.getSurfaceRenderingMode());
        assertTrue(MaterialYouSurface.isMaterialYou(preferences));

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        assertTrue(MaterialYouSurface.isMaterialYou(preferences));
    }

    /**
     * The panel-glass policy behind the theme picker and the notice pill: Liquid Glass over
     * the wallpaper with a blur to frost from, and nothing else — Material You, an opaque
     * window and a blur radius of 0 all keep the dress those surfaces always wore.
     */
    @Test
    public void glassPanelsApplyOnlyInGlassOverTheWallpaperWithBlur() {
        assertTrue(MaterialYouSurface.glassPanelApplies(false, true, 12));
        assertFalse("Material You keeps its own dress",
            MaterialYouSurface.glassPanelApplies(true, true, 12));
        assertFalse("off the wallpaper there is no frame to sample",
            MaterialYouSurface.glassPanelApplies(false, false, 12));
        assertFalse("no blur, no glass panel",
            MaterialYouSurface.glassPanelApplies(false, true, 0));
        assertFalse(MaterialYouSurface.glassPanelApplies(false, true, -1));
    }

    /**
     * The widget-card policy: translucent glass cards belong to glass mode over a glass page.
     * In Material You the cards stay opaque tonal even with the panes glassy and the live
     * video showing through the Home page behind them.
     */
    @Test
    public void widgetCardsTakeGlassOnlyOutsideMaterialYou() {
        assertTrue(MaterialYouSurface.widgetGlassApplies(true, false));
        assertFalse("Material You cards stay opaque",
            MaterialYouSurface.widgetGlassApplies(true, true));
        assertFalse("no glass panes, no glass cards",
            MaterialYouSurface.widgetGlassApplies(false, false));
        assertFalse(MaterialYouSurface.widgetGlassApplies(false, true));
    }

    @Test
    public void theDockInGlassModeStillBuildsTheGlassStack() {
        assertTrue(glass.dockSurface(0.5f, 0f, 1f, false) instanceof LayerDrawable);
    }

    /**
     * The status strip in Material You mode: one opaque {@code surfaceContainerLow} fill where
     * glass builds its layered stack, and the behind-status extension continues the same fill
     * so no seam shows under the system bar. In glass mode both stay the stack they always were.
     */
    @Test
    public void theStatusStripInMaterialYouModeIsOneOpaqueTonalFill() {
        // Glass first: the layered stack, bit-for-bit the shipped builder.
        assertTrue(glass.statusBarSurface(0.5f, 0f, 1f, ChromeEdgeRule.ALL, null, false)
            instanceof LayerDrawable);
        assertTrue(glass.statusBarExtensionSurface(0.5f, 0f, 1f, null)
            instanceof LayerDrawable);

        surfaces.rounded = true;
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);

        GradientDrawable status = (GradientDrawable) glass.statusBarSurface(
            0.1f, 0f, 1f, ChromeEdgeRule.ALL, null, false);
        assertEquals(M3.surfaceContainerLow(context), status.getColor().getDefaultColor());
        assertEquals(255, android.graphics.Color.alpha(status.getColor().getDefaultColor()));

        // Tonal elevation replaces the light model: the glass arguments no longer matter.
        GradientDrawable other = (GradientDrawable) glass.statusBarSurface(
            0.9f, 0.4f, 0.8f, ChromeEdgeRule.ALL, null, false);
        assertEquals(status.getColor().getDefaultColor(), other.getColor().getDefaultColor());

        // The extension is the same fill continued, square and hairline-free.
        GradientDrawable extension =
            (GradientDrawable) glass.statusBarExtensionSurface(0.9f, 0.4f, 0.8f, null);
        assertEquals(M3.surfaceContainerLow(context), extension.getColor().getDefaultColor());
    }

    /**
     * A bar keeping only some edges wears its hairline along those edges alone: two layers
     * (fill, then the stroke carried off the flush edges), the fill underneath unchanged.
     */
    @Test
    public void aPartialEdgeStatusInMaterialYouModeLayersFillAndHairline() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);

        LayerDrawable partial = (LayerDrawable) glass.statusBarSurface(
            0.5f, 0f, 1f, ChromeEdgeRule.BOTTOM, null, false);
        assertEquals(2, partial.getNumberOfLayers());
        GradientDrawable fill = (GradientDrawable) partial.getDrawable(0);
        assertEquals(M3.surfaceContainerLow(context), fill.getColor().getDefaultColor());
    }

    /** The canvas slab a wall page stands in: the lowest container role, one opaque fill. */
    @Test
    public void theCanvasInMaterialYouModeIsTheLowestContainerRole() {
        GradientDrawable canvas = (GradientDrawable) MaterialYouSurface.canvas(
            context, 1, 0xFF808080, 16f);
        assertEquals(M3.surfaceContainerLowest(context), canvas.getColor().getDefaultColor());
        assertEquals(255, android.graphics.Color.alpha(canvas.getColor().getDefaultColor()));
    }

    /**
     * Per-corner radii follow the kept edges: a corner rounds where either edge meeting at it
     * is kept, so a docked bar's inner-edge corners round while its screen-flush corners stay
     * square — the silhouette the glass bar already wears.
     */
    @Test
    public void cornerRadiiRoundWhereAnEdgeIsKept() {
        float[] all = MaterialYouSurface.cornerRadii(24f, ChromeEdgeRule.ALL);
        assertEquals(8, all.length);
        for (float radius : all) assertEquals(24f, radius, 0f);

        // Bottom only: the two bottom corners round, the top corners stay flush.
        float[] bottom = MaterialYouSurface.cornerRadii(24f, ChromeEdgeRule.BOTTOM);
        assertEquals(0f, bottom[0], 0f);
        assertEquals(0f, bottom[2], 0f);
        assertEquals(24f, bottom[4], 0f);
        assertEquals(24f, bottom[6], 0f);

        // Docked at rest resolves to no radius at all, on any edge.
        float[] docked = MaterialYouSurface.cornerRadii(0f, ChromeEdgeRule.ALL);
        for (float radius : docked) assertEquals(0f, radius, 0f);
    }

    @Test
    public void theDockInMaterialYouModeIsOneOpaqueTonalFill() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);

        GradientDrawable dock = (GradientDrawable) glass.dockSurface(0.1f, 0f, 1f, false);
        assertEquals(M3.surfaceContainer(context), dock.getColor().getDefaultColor());
        assertEquals(255, android.graphics.Color.alpha(dock.getColor().getDefaultColor()));

        // Tonal elevation replaces the light model: the glass arguments no longer matter.
        GradientDrawable other = (GradientDrawable) glass.dockSurface(0.9f, 0.4f, 0.8f, true, 80);
        assertEquals(dock.getColor().getDefaultColor(), other.getColor().getDefaultColor());
    }

    /**
     * The dynamic icon tint decision: glass leaves the themed-icons preference in charge,
     * Material You forces the tint on — the mode is the opt-in — and the tint role follows
     * the mode (the dock fill's on-colour in Material You, {@code colorPrimary} in glass).
     */
    @Test
    public void materialYouForcesTheIconTint_glassLeavesThePreferenceInCharge() {
        assertFalse(MaterialYouSurface.iconTintApplies(false, false));
        assertTrue(MaterialYouSurface.iconTintApplies(true, false));
        assertTrue(MaterialYouSurface.iconTintApplies(false, true));
        assertTrue(MaterialYouSurface.iconTintApplies(true, true));

        assertEquals(com.google.android.material.R.attr.colorOnSurfaceVariant,
            MaterialYouSurface.iconTintAttr(true));
        assertEquals(androidx.appcompat.R.attr.colorPrimary,
            MaterialYouSurface.iconTintAttr(false));
    }

    /**
     * The system pairing a Material You monochrome glyph takes: the dynamic scheme's primary
     * tones from the wallpaper palette — tone 40 by day, tone 80 by night — one resource a
     * polarity, so a night flip is a different colour and re-keys the rendered cache.
     */
    @Test
    public void theSystemGlyphTint_isThePrimaryPairingForThePolarity() {
        assertEquals(android.R.color.system_accent1_600,
            MaterialYouSurface.systemAccentColorResId(false));
        assertEquals(android.R.color.system_accent1_200,
            MaterialYouSurface.systemAccentColorResId(true));
    }

    /**
     * Below API 31 there is no system palette to read, and this suite runs on API 28: the
     * resolver answers 0 (the caller's cue to fall back to the scheme tint) without touching a
     * resource that does not exist there, rather than failing the refresh that asks.
     */
    @Test
    public void theSystemGlyphTint_isUnavailableBelowApi31() {
        assertEquals(0, MaterialYouSurface.systemIconTintColor(context));
    }

    /**
     * Expressive shape tokens per slot, with the Docked/Floating rule kept un-unified: Docked
     * rests square so its token is 0, Floating's cards take the extra-large corner, the
     * keyboard capsule one in both styles, the canvas slab the large one.
     */
    @Test
    public void expressiveCornersKeepDockedSquareAndRoundFloating() {
        assertEquals(0, MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.DOCK, false));
        assertEquals(MaterialYouSurface.SHAPE_EXTRA_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.DOCK, true));
        assertEquals(0, MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.STATUS, false));
        assertEquals(MaterialYouSurface.SHAPE_EXTRA_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.STATUS, true));
        assertEquals(MaterialYouSurface.SHAPE_EXTRA_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.KEYBOARD, false));
        assertEquals(MaterialYouSurface.SHAPE_EXTRA_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.KEYBOARD, true));
        assertEquals(MaterialYouSurface.SHAPE_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.CANVAS, false));
        assertEquals(MaterialYouSurface.SHAPE_LARGE_DP,
            MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.CANVAS, true));
        assertTrue(MaterialYouSurface.SHAPE_EXTRA_LARGE_DP > MaterialYouSurface.SHAPE_LARGE_DP);
    }

    /** The emphasized motion tokens are the published md.sys.motion values, in duration order. */
    @Test
    public void theEmphasizedMotionTokensAreThePublishedOnes() {
        assertEquals(0.2f, MaterialYouSurface.EMPHASIZED_X1, 0f);
        assertEquals(0f, MaterialYouSurface.EMPHASIZED_Y1, 0f);
        assertEquals(0f, MaterialYouSurface.EMPHASIZED_X2, 0f);
        assertEquals(1f, MaterialYouSurface.EMPHASIZED_Y2, 0f);
        assertEquals(0.05f, MaterialYouSurface.EMPHASIZED_DECELERATE_X1, 0f);
        assertEquals(0.7f, MaterialYouSurface.EMPHASIZED_DECELERATE_Y1, 0f);
        assertEquals(0.1f, MaterialYouSurface.EMPHASIZED_DECELERATE_X2, 0f);
        assertEquals(1f, MaterialYouSurface.EMPHASIZED_DECELERATE_Y2, 0f);
        assertEquals(0.3f, MaterialYouSurface.EMPHASIZED_ACCELERATE_X1, 0f);
        assertEquals(0f, MaterialYouSurface.EMPHASIZED_ACCELERATE_Y1, 0f);
        assertEquals(0.8f, MaterialYouSurface.EMPHASIZED_ACCELERATE_X2, 0f);
        assertEquals(0.15f, MaterialYouSurface.EMPHASIZED_ACCELERATE_Y2, 0f);
        assertEquals(300, MaterialYouSurface.DURATION_MEDIUM2_MS);
        assertEquals(400, MaterialYouSurface.DURATION_MEDIUM4_MS);
        assertEquals(500, MaterialYouSurface.DURATION_LONG2_MS);
        assertTrue(MaterialYouSurface.DURATION_MEDIUM2_MS
            < MaterialYouSurface.DURATION_MEDIUM4_MS);
        assertTrue(MaterialYouSurface.DURATION_MEDIUM4_MS
            < MaterialYouSurface.DURATION_LONG2_MS);
    }

    @Test
    public void eachSurfaceNamesItsOwnContainerRole() {
        assertEquals(com.google.android.material.R.attr.colorSurfaceContainer,
            MaterialYouSurface.roleAttrFor(SurfaceSlot.DOCK));
        assertEquals(com.google.android.material.R.attr.colorSurfaceContainerHigh,
            MaterialYouSurface.roleAttrFor(SurfaceSlot.KEYBOARD));
        assertEquals(com.google.android.material.R.attr.colorSurfaceContainerLow,
            MaterialYouSurface.roleAttrFor(SurfaceSlot.STATUS));
        assertEquals(com.google.android.material.R.attr.colorSurfaceContainerLowest,
            MaterialYouSurface.roleAttrFor(SurfaceSlot.CANVAS));
    }

    // ------------------------------------------------------- Phase 1b consumption: shapes

    /**
     * The capsule floor in Material You mode: the extra-large token under the resolved radius,
     * never over a larger one the user dialled in, and the half-height cap still on top — so a
     * stock Floating card rounds to 28dp while a short one stays a capsule, not a circle.
     */
    @Test
    public void materialYouFloorsTheFloatingCapsuleAtTheExtraLargeCorner() {
        float density = 2f;
        float extraLargePx = MaterialYouSurface.SHAPE_EXTRA_LARGE_DP * density;

        // A stock resolved radius (24dp) rises to the token; a smaller one does too.
        assertEquals(extraLargePx, MaterialYouSurface.expressiveCapsuleRadiusPx(
            24f * density, 400, density, true), 0f);
        assertEquals(extraLargePx, MaterialYouSurface.expressiveCapsuleRadiusPx(
            10f * density, 400, density, true), 0f);
        // A radius past the token is the user's and stays.
        assertEquals(40f * density, MaterialYouSurface.expressiveCapsuleRadiusPx(
            40f * density, 400, density, true), 0f);
        // The cap answers last: a 40px-tall card never rounds past half its height.
        assertEquals(20f, MaterialYouSurface.expressiveCapsuleRadiusPx(
            24f * density, 40, density, true), 0f);
        // No floor without a density to scale it by, and nothing rounds at zero height.
        assertEquals(48f, MaterialYouSurface.expressiveCapsuleRadiusPx(
            48f, 400, 0f, true), 0f);
        assertEquals(0f, MaterialYouSurface.expressiveCapsuleRadiusPx(
            24f * density, 0, density, true), 0f);
    }

    /**
     * The reverse state, exact: in glass mode the helper is the resolvers' own arithmetic,
     * {@code min(max(0, resolved), height / 2)}, for every combination — flipping back to
     * Liquid glass restores the shipped radius bit-for-bit, floor included.
     */
    @Test
    public void glassKeepsTheResolvedCapsuleRadiusExactly() {
        float[] resolved = {-5f, 0f, 20f, 48f, 96f};
        int[] heights = {0, 40, 400, Integer.MAX_VALUE};
        for (float radius : resolved)
            for (int height : heights) {
                float expected = Math.min(Math.max(0f, radius), Math.max(0, height) / 2f);
                assertEquals("resolved " + radius + " at height " + height, expected,
                    MaterialYouSurface.expressiveCapsuleRadiusPx(radius, height, 2f, false), 0f);
            }
        // Docked never reaches a capsule resolver; its token staying 0 is the guard that the
        // floor cannot leak onto a flush plank (pinned with the tokens above).
        assertEquals(0, MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.DOCK, false));
        assertEquals(0, MaterialYouSurface.expressiveCornerRadiusDp(SurfaceSlot.STATUS, false));
    }

    // ------------------------------------------------------- Phase 1b consumption: motion

    /** Glass keeps the caller's duration; Material You takes the caller's role duration. */
    @Test
    public void motionDurationsFollowTheMode_glassKeepsTheCallersExactly() {
        assertEquals(240L, MaterialYouSurface.motionDurationMs(preferences, 240L, 300L));
        assertEquals(240L, MaterialYouSurface.motionDurationMs(null, 240L, 300L));
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        assertEquals(300L, MaterialYouSurface.motionDurationMs(preferences, 240L, 300L));
        assertEquals(400L, MaterialYouSurface.motionDurationMs(preferences, 260L,
            MaterialYouSurface.DURATION_MEDIUM4_MS));
    }

    /**
     * The interpolator selection: glass (and null preferences) play the shared settle curve
     * sample-for-sample, both directions; Material You plays the emphasized curves, entering
     * fast off the line and leaving fast off the end. Sampled under native graphics, where
     * {@code PathInterpolator}'s path measure has real metrics.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void motionInterpolatorsFollowTheMode_glassPlaysSettleExactly() {
        float[] samples = {0.25f, 0.5f, 0.75f};
        Interpolator settle = Motion.settle();
        for (boolean entering : new boolean[] {true, false}) {
            Interpolator glass = MaterialYouSurface.motionInterpolator(preferences, entering);
            for (float t : samples)
                assertEquals("glass entering=" + entering + " at " + t,
                    settle.getInterpolation(t), glass.getInterpolation(t), 1e-4f);
        }
        assertEquals(settle.getInterpolation(0.5f),
            MaterialYouSurface.motionInterpolator(preferences).getInterpolation(0.5f), 1e-4f);
        assertEquals(settle.getInterpolation(0.5f),
            MaterialYouSurface.motionInterpolator(null, true).getInterpolation(0.5f), 1e-4f);

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        Interpolator emphasized = MaterialYouSurface.motionInterpolator(preferences);
        Interpolator decelerate = MaterialYouSurface.motionInterpolator(preferences, true);
        Interpolator accelerate = MaterialYouSurface.motionInterpolator(preferences, false);
        for (Interpolator curve : new Interpolator[] {emphasized, decelerate, accelerate}) {
            assertEquals(0f, curve.getInterpolation(0f), 0f);
            assertEquals(1f, curve.getInterpolation(1f), 0f);
        }
        assertTrue("entering leaves fastest", decelerate.getInterpolation(0.5f)
            > settle.getInterpolation(0.5f) + 0.02f);
        assertTrue("leaving holds back longest", accelerate.getInterpolation(0.5f)
            < settle.getInterpolation(0.5f) - 0.02f);
        assertTrue("emphasized travel is its own curve", Math.abs(
            emphasized.getInterpolation(0.25f) - settle.getInterpolation(0.25f)) > 0.02f);
    }
}
