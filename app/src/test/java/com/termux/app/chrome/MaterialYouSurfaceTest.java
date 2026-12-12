package com.termux.app.chrome;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;

import com.termux.app.material.M3;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.SurfaceSlot;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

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
        surfaces = new FakeChromeSurfaces(context);
        surfaces.prefs = preferences;
        glass = new GlassSurfaceFactory(surfaces);
    }

    @Test
    public void glassIsTheDefaultAndTheFallbackForAnythingUnknown() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS, preferences.getSurfaceRenderingMode());
        assertFalse(MaterialYouSurface.isMaterialYou(preferences));
        assertFalse(MaterialYouSurface.isMaterialYou(null));

        preferences.setSurfaceRenderingMode("from-a-newer-build");
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS, preferences.getSurfaceRenderingMode());
        assertFalse(MaterialYouSurface.isMaterialYou(preferences));

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        assertTrue(MaterialYouSurface.isMaterialYou(preferences));
    }

    @Test
    public void theDockInGlassModeStillBuildsTheGlassStack() {
        assertTrue(glass.dockSurface(0.5f, 0f, 1f, false) instanceof LayerDrawable);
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
}
