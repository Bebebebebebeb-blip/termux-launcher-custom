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
 *
 * <p>Two further decisions live here because they are mode decisions, not paint: the dynamic
 * icon tint ({@link #iconTintApplies} / {@link #iconTintAttr}), which the dock's rendered-icon
 * cache consumes, and the M3 Expressive shape and motion tokens ({@link
 * #expressiveCornerRadiusDp}, the {@code EMPHASIZED_*} / {@code DURATION_*} constants), which
 * are named and tested but not yet consumed — see their javadoc for why no seam takes them yet.</p>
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

    // ------------------------------------------------------------------ dynamic icon tint

    /**
     * Whether rendered app icons take the theme tint. In glass mode this is the stored
     * themed-icons preference, exactly as shipped. In Material You mode the tint is part of
     * the mode itself — opting into the mode is opting into palette-following icons — so the
     * preference no longer decides it: the mode forces the tint on, and the preference is
     * simply not consulted until glass is chosen again.
     */
    public static boolean iconTintApplies(boolean themedIconsEnabled, boolean materialYou) {
        return themedIconsEnabled || materialYou;
    }

    /**
     * The role the icon tint resolves from. Glass keeps the shipped {@code colorPrimary};
     * Material You takes {@code colorOnSurfaceVariant} — the on-colour paired with the dock's
     * {@code surfaceContainer} fill, one step quieter than the {@code colorOnSurface} the dock's
     * labels take, so glyphs sit under the words they stand beside. Like every role here it
     * resolves through the view's theme, so it follows the wallpaper palette, the terminal
     * scheme when it drives chrome, and the static baseline alike, with no scheme bypass.
     *
     * <p>The tint is render-time only: {@code DockIconCache} maps the raw artwork through it (a
     * monochrome layer drawn solid, anything else through the luminance tint matrix) and the
     * raw artwork in the icon store is never written. The cache token already keys renders by
     * the resolved colour, so a mode switch or a palette move re-renders through the same
     * bounded cache and nothing else needs invalidating by hand.</p>
     */
    @AttrRes
    public static int iconTintAttr(boolean materialYou) {
        return materialYou ? com.google.android.material.R.attr.colorOnSurfaceVariant
            : androidx.appcompat.R.attr.colorPrimary;
    }

    // ------------------------------------------------------------- Expressive shape tokens

    /** {@code md.sys.shape.corner.large}: the canvas slab's expressive corner. */
    public static final int SHAPE_LARGE_DP = 16;
    /** {@code md.sys.shape.corner.extra-large}: the large floating containers' expressive corner. */
    public static final int SHAPE_EXTRA_LARGE_DP = 28;

    /**
     * The M3 Expressive corner a surface takes in Material You mode, per slot, in dp. The
     * Docked/Floating split is the decided rule and is deliberately not unified: Docked rests
     * square (every dp of radius is new encroachment on a flush plank), so its token is 0,
     * while under Floating the dock and status surfaces are already cards and take the
     * extra-large expressive corner. The keyboard capsule is a card in both styles; the canvas
     * slab takes the large corner. Chips and pills take the full shape instead — a dp token
     * cannot say that, and their existing half-height capsule cap already does.
     *
     * <p><strong>Named, not yet consumed (Phase 1b).</strong> No seam takes these yet, honestly:
     * the dock's clip is its host's outline, not this fill's, and Layout owns the shipped radii
     * (the stored {@code -1} follow-the-style sentinel and {@code PaneShape}'s clamps), so
     * wiring a token in today would either do nothing visible or silently override a corner
     * the user set — both bugs the design doc (§4) already names. Consumption is a Phase-1b
     * decision (floor under the user's radius, or replacement where the user followed Style),
     * owed with a device check; until then the tokens are the tested statement of intent.</p>
     */
    public static int expressiveCornerRadiusDp(@NonNull SurfaceSlot slot, boolean floatingDock) {
        switch (slot) {
            case KEYBOARD:
                return SHAPE_EXTRA_LARGE_DP;
            case CANVAS:
                return SHAPE_LARGE_DP;
            case STATUS:
                return floatingDock ? SHAPE_EXTRA_LARGE_DP : 0;
            case DOCK:
            default:
                return floatingDock ? SHAPE_EXTRA_LARGE_DP : 0;
        }
    }

    // ------------------------------------------------------------- Expressive motion tokens

    /**
     * {@code md.sys.motion.easing.emphasized} — cubic-bezier(0.2, 0, 0, 1), the on-screen
     * travel curve (m3.material.io, easing-and-duration tokens &amp; specs, fetched 2026-12-12).
     * Control points, ready for a {@code PathInterpolator} at the consuming seam.
     */
    public static final float EMPHASIZED_X1 = 0.2f;
    public static final float EMPHASIZED_Y1 = 0f;
    public static final float EMPHASIZED_X2 = 0f;
    public static final float EMPHASIZED_Y2 = 1f;
    /** {@code md.sys.motion.easing.emphasized.decelerate} — cubic-bezier(0.05, 0.7, 0.1, 1): entering. */
    public static final float EMPHASIZED_DECELERATE_X1 = 0.05f;
    public static final float EMPHASIZED_DECELERATE_Y1 = 0.7f;
    public static final float EMPHASIZED_DECELERATE_X2 = 0.1f;
    public static final float EMPHASIZED_DECELERATE_Y2 = 1f;
    /** {@code md.sys.motion.easing.emphasized.accelerate} — cubic-bezier(0.3, 0, 0.8, 0.15): leaving for good. */
    public static final float EMPHASIZED_ACCELERATE_X1 = 0.3f;
    public static final float EMPHASIZED_ACCELERATE_Y1 = 0f;
    public static final float EMPHASIZED_ACCELERATE_X2 = 0.8f;
    public static final float EMPHASIZED_ACCELERATE_Y2 = 0.15f;
    /** {@code md.sys.motion.duration.medium2}: a medium-area transition. */
    public static final int DURATION_MEDIUM2_MS = 300;
    /** {@code md.sys.motion.duration.medium4}: medium area, emphasizing the landing. */
    public static final int DURATION_MEDIUM4_MS = 400;
    /** {@code md.sys.motion.duration.long2}: a large expressive transition. */
    public static final int DURATION_LONG2_MS = 500;

    /**
     * <strong>Named, not yet consumed (Phase 1b).</strong> Material You mode has no animation
     * of its own today — switching modes is an instant repaint, and the motion that exists
     * (pane travel, fold, arrivals) is the shared glass vocabulary in {@code Motion}, which
     * this mode must not silently re-curve. Inventing a transition here would be decoration
     * without a seam. When a Material You transition earns one (a mode-switch crossfade, a
     * migrating surface's first entrance), it takes these tokens; until then they are the
     * tested statement of which curve and durations it will use. Note M3's expressive update
     * now points at a spring physics system; the easing/duration system above remains the
     * transition vocabulary and is what these tokens record.
     */
}
