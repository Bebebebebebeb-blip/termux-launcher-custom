package com.termux.app.surfaces;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

/**
 * Carries a store on the retired Material You rendering mode over to HyprYou, which took its
 * place in the Appearance toggle (Liquid Glass | HyprYou). The Material You mode itself stays
 * in the code, unreachable from the UI; this only rewrites the one stored value, once, at
 * start-up — an install that was on Material You lands on HyprYou with nothing to do.
 *
 * <p>The mapping lives here, at the start-up seam, and nowhere else: the preferences getter
 * still reads a stored {@code material_you} as Material You, so a test (or any reader in a
 * process that has not run this) driving that value directly keeps seeing the mode it named.
 * The application calls {@link #runAtStartUp} with the preferences it builds before anything
 * reads a surface value, alongside {@link GlassControlsMigration}.
 */
public final class RenderingModeMigration {

    private RenderingModeMigration() {}

    /** The mode a stored rendering-mode value stands for after the migration. */
    @Nullable
    static String migratedMode(@Nullable String stored) {
        return TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU.equals(stored)
            ? TERMUX_APP.SURFACE_RENDERING_HYPR_YOU : stored;
    }

    /** Rewrites a stored Material You mode to HyprYou; every other store is left untouched. */
    public static void runAtStartUp(@NonNull TermuxAppSharedPreferences prefs) {
        String stored = prefs.getSurfaceRenderingMode();
        String migrated = migratedMode(stored);
        if (migrated != null && !migrated.equals(stored))
            prefs.setSurfaceRenderingMode(migrated);
    }
}
