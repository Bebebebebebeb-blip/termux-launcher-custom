package com.termux.app.surfaces;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.termux.app.chrome.HyprYouSurface;
import com.termux.app.chrome.MaterialYouSurface;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The retired Material You rendering mode's start-up migration: a store holding
 * {@code material_you} is rewritten to {@code hypr_you} once, at the application's start-up
 * seam, and nothing else moves. The mapping is not in the preferences getter — a stored
 * {@code material_you} still reads as Material You until the migration runs.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class RenderingModeMigrationTest {

    private Context context;
    private TermuxAppSharedPreferences preferences;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication().getApplicationContext();
        SharedPreferences store = context.getSharedPreferences("rendering-mode-migration-test",
            Context.MODE_PRIVATE);
        store.edit().clear().commit();
        preferences = new TermuxAppSharedPreferences(context, store, null);
    }

    @Test
    public void onlyMaterialYouIsRemapped() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            RenderingModeMigration.migratedMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU));
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            RenderingModeMigration.migratedMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU));
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS,
            RenderingModeMigration.migratedMode(TERMUX_APP.SURFACE_RENDERING_GLASS));
        assertEquals("from-a-newer-build",
            RenderingModeMigration.migratedMode("from-a-newer-build"));
        assertNull(RenderingModeMigration.migratedMode(null));
    }

    @Test
    public void aMaterialYouStoreIsRewrittenToHyprYouAtStartUp() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        // Before the migration the stored value still reads as Material You, as tests that
        // drive it directly expect: the mapping is the migration's, not the getter's.
        assertTrue(MaterialYouSurface.isMaterialYou(preferences));

        RenderingModeMigration.runAtStartUp(preferences);

        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            preferences.getSurfaceRenderingMode());
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            preferences.getSharedPreferences().getString(
                TERMUX_APP.KEY_SURFACE_RENDERING_MODE, null));
        assertTrue(HyprYouSurface.isHyprYou(preferences));
    }

    @Test
    public void anyOtherStoreIsLeftAlone() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        RenderingModeMigration.runAtStartUp(preferences);
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS,
            preferences.getSurfaceRenderingMode());

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        RenderingModeMigration.runAtStartUp(preferences);
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            preferences.getSurfaceRenderingMode());
    }
}
