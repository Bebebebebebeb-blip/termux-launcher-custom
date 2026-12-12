package com.termux.app.chrome;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.material.M3;
import com.termux.app.theme.SchemeTone;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.SurfaceSlot;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

/**
 * The Material You rendering mode, beside Liquid Glass: the same surfaces dressed from the
 * Material colour roles instead of the shared blurred frame, the light model and the
 * refraction program. This is an additional mode, so glass keeps today's behaviour exactly
 * wherever this mode has not (yet) taken a surface over — see
 * {@code project-docs/active/material-you-expansion.md} for the per-surface plan.
 *
 * <p>Elevation here is tonal, not optical: each surface takes the container role one step up
 * the M3 ladder from what it stands on, with an {@code outlineVariant} hairline where the
 * glass wore its rim. No backdrop is sampled, so nothing here asks the blur cache for a
 * frame; a surface still on glass keeps asking, which is why capture stays alive until the
 * last glass surface in the mode is migrated.</p>
 *
 * <p>Only the dock is built today (the prototype seam in {@link GlassSurfaceFactory#dockSurface});
 * {@link #roleAttrFor} already names every slot's role so the later surfaces join by filling
 * their builder in, not by inventing a second mapping.</p>
 */
public final class MaterialYouSurface {

    private MaterialYouSurface() {}

    /** Whether the stored rendering mode is Material You; null preferences are glass. */
    public static boolean isMaterialYou(@Nullable TermuxAppSharedPreferences preferences) {
        return preferences != null
            && TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU.equals(preferences.getSurfaceRenderingMode());
    }

    /**
     * The container role a surface takes in Material You mode: one tonal step up from the
     * ground it stands on. The dock stands on the wallpaper ({@code surfaceContainer}); the
     * keyboard capsule stands on the dock ({@code surfaceContainerHigh}); the status strip
     * stands on the pane ({@code surfaceContainerLow}); the canvas slab is the frame the
     * pane stands in ({@code surfaceContainerLowest}).
     */
    @AttrRes
    public static int roleAttrFor(@NonNull SurfaceSlot slot) {
        switch (slot) {
            case KEYBOARD:
                return com.google.android.material.R.attr.colorSurfaceContainerHigh;
            case STATUS:
                return com.google.android.material.R.attr.colorSurfaceContainerLow;
            case CANVAS:
                return com.google.android.material.R.attr.colorSurfaceContainerLowest;
            case DOCK:
            default:
                return com.google.android.material.R.attr.colorSurfaceContainer;
        }
    }

    /**
     * The dock in Material You mode: one opaque {@code surfaceContainer} fill with an
     * {@code outlineVariant} hairline, no frost, no grain, no light model. Square by design —
     * the dock's host already owns the capsule outline and clips to it (Docked flush, Floating
     * rounded), exactly as the glass tint layer left the shape to its host.
     *
     * <p>Resolved through {@link M3}, so the fill follows the same palette the rest of the
     * chrome reads: the wallpaper's dynamic colours, or the terminal scheme's roles when
     * {@link com.termux.app.theme.LauncherSchemeTheme#isSchemeChromeActive} holds. The
     * caller's glass {@code fallback} is only for a theme with no such role at all.</p>
     */
    @NonNull
    public static Drawable dock(@NonNull Context context, int strokeWidthPx, int outlineColor) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(M3.surfaceContainer(context));
        fill.setDither(true);
        fill.setStroke(Math.max(1, strokeWidthPx), SchemeTone.withAlpha(outlineColor, 0.5f));
        return fill;
    }
}
