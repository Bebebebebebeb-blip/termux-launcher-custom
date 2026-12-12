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
