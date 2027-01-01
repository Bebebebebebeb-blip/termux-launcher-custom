package com.termux.app.chrome;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import com.termux.app.material.M3;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * HyprYou, the third rendering mode beside Liquid Glass and Material You: a mode of its
 * own (unknown values still read as glass), moving on Hyprland's curves at layers times,
 * with the desktop recipe pinned as constants (see HyprYouSurface for the mapping).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class HyprYouSurfaceTest {

    private Context context;
    private TermuxAppSharedPreferences preferences;
    private GlassSurfaceFactory glass;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication().getApplicationContext();
        SharedPreferences store = context.getSharedPreferences("hypryou-test",
            Context.MODE_PRIVATE);
        store.edit().clear().commit();
        preferences = new TermuxAppSharedPreferences(context, store, null);
        FakeChromeSurfaces surfaces = new FakeChromeSurfaces(context);
        surfaces.prefs = preferences;
        glass = new GlassSurfaceFactory(surfaces);
    }

    @Test
    public void hyprYouIsTheDefaultAndMaterialYouIsItsOwnMode() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU, preferences.getSurfaceRenderingMode());
        assertTrue(HyprYouSurface.isHyprYou(preferences));
        assertFalse(HyprYouSurface.isHyprYou(null));

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        assertTrue(HyprYouSurface.isHyprYou(preferences));
        assertFalse("HyprYou is glass machinery, not Material You",
            MaterialYouSurface.isMaterialYou(preferences));

        preferences.setSurfaceRenderingMode("from-a-newer-build");
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS, preferences.getSurfaceRenderingMode());
        assertTrue("legacy glass values dress as HyprYou", HyprYouSurface.isHyprYou(preferences));
    }

    @Test
    public void theGlassMotionPrefAcceptsHyprYou() {
        preferences.setSurfaceGlassMotion(TERMUX_APP.GLASS_MOTION_HYPR_YOU);
        assertEquals(TERMUX_APP.GLASS_MOTION_HYPR_YOU, preferences.getSurfaceGlassMotion());
        assertSame(GlassMotion.HYPRYOU, GlassMotion.of(preferences));
    }

    @Test
    public void revealsTakeHyprYousCurvesAndLayersTimes() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        // Entering is md3_decel, leaving md3_accel — the points GlassMotion.HYPRYOU carries,
        // sampled against a fresh PathInterpolator so a drift in either place shows here.
        assertSamples(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f),
            MaterialYouSurface.motionInterpolator(preferences, true));
        assertSamples(new PathInterpolator(0.3f, 0f, 0.8f, 0.15f),
            MaterialYouSurface.motionInterpolator(preferences, false));
        assertSamples(new PathInterpolator(0.2f, 0f, 0f, 1f),
            MaterialYouSurface.motionInterpolator(preferences));

        // Editor reveals are layer animations: speed 3 either way, whatever the caller
        // named for glass and Material You.
        assertEquals(HyprYouSurface.REVEAL_MS,
            MaterialYouSurface.motionDurationMs(preferences, 170L, 400L));
        assertEquals(333L, MaterialYouSurface.motionDurationMs(preferences, 110L, 300L));

        // Glass and Material You keep their own times untouched.
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        assertEquals(170L, MaterialYouSurface.motionDurationMs(preferences, 170L, 400L));
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        assertEquals(400L, MaterialYouSurface.motionDurationMs(preferences, 170L, 400L));
    }

    @Test
    public void theRecipeIsHyprYousDefaults() {
        // blur size 4 x 3 passes compounded, noise 0.05, the 0.85 shell floor,
        // vibrancy 0.3, rounding 16, gaps_out 12.
        assertEquals(7, HyprYouSurface.BLUR_DP);
        assertEquals(5, HyprYouSurface.GRAIN_PERCENT);
        assertEquals(85, HyprYouSurface.OPACITY_PERCENT);
        assertEquals(130, HyprYouSurface.VIBRANCY_PERCENT);
        assertEquals(16, HyprYouSurface.CORNERS_DP);
        assertEquals(12, HyprYouSurface.MARGIN_DP);
        // shadow range 10 / color 0x3F000000 / offset (0, 2), elevation-written.
        assertEquals(10, HyprYouSurface.SHADOW_RANGE_DP);
        assertEquals(2, HyprYouSurface.SHADOW_OFFSET_Y_DP);
        assertEquals(0x3F000000, HyprYouSurface.SHADOW_COLOR);
        assertEquals(7, HyprYouSurface.SHADOW_ELEVATION_DP);
        // layers at speed 2 is the slowest HyprYou animation (1000/2 ms).
        assertEquals(500L, HyprYouSurface.LAYERS_MS);
    }

    /**
     * The top strip is HyprYou's bar window: one flat MD3 {@code colorBackground} fill, no
     * frost and no rim, on the strip and on the extension behind the system bar alike.
     */
    @Test
    public void theStatusStripIsTheFlatMd3BarInHyprYou() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        GradientDrawable bar = (GradientDrawable) glass.statusBarSurface(1f, 0f, 1f);
        assertEquals(M3.background(context), bar.getColor().getDefaultColor());
        GradientDrawable extension =
            (GradientDrawable) glass.statusBarExtensionSurface(1f, 0f, 1f, null);
        assertEquals(M3.background(context), extension.getColor().getDefaultColor());
    }

    private static void assertSamples(Interpolator expected, Interpolator actual) {
        for (float t : new float[] {0f, 0.25f, 0.5f, 0.75f, 1f}) {
            assertEquals("t=" + t, expected.getInterpolation(t),
                actual.getInterpolation(t), 1e-4f);
        }
    }
}
