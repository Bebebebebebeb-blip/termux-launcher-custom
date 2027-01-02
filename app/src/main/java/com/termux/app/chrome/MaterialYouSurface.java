package com.termux.app.chrome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import com.termux.app.material.M3;
import com.termux.app.terminal.Motion;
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
 * <p>The dock, the status strip and the canvas slab are built here (the seams in
 * {@link GlassSurfaceFactory#dockSurface} and {@link GlassSurfaceFactory#statusBarSurface});
 * {@link #roleAttrFor} names every slot's role so the later surfaces join by filling their
 * builder in, not by inventing a second mapping.</p>
 *
 * <p>Two further decisions live here because they are mode decisions, not paint: the dynamic
 * icon tint ({@link #iconTintApplies} / {@link #iconTintAttr} / {@link #systemIconTintColor}),
 * which the dock's rendered-icon cache consumes, and the M3 Expressive shape and motion tokens
 * ({@link
 * #expressiveCornerRadiusDp}, the {@code EMPHASIZED_*} / {@code DURATION_*} constants), which
 * Phase 1b now consumes at the capsule and editor-motion seams named in their javadoc — and
 * only there, so glass keeps its shipped geometry and curves everywhere else.</p>
 */
public final class MaterialYouSurface {

    private MaterialYouSurface() {}

    /**
     * Whether the stored rendering mode is one of TermYou's two flat Material You looks.
     * Both take opaque colour roles, flat panes and no blur; null preferences are legacy glass.
     */
    public static boolean isMaterialYou(@Nullable TermuxAppSharedPreferences preferences) {
        if (preferences == null) return false;
        String mode = preferences.getSurfaceRenderingMode();
        return TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU.equals(mode)
            || TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU_LIGHT.equals(mode);
    }

    /** The bolder of the two flat looks: capsule shapes, larger corners, emphasized motion. */
    public static boolean isExpressive(@Nullable TermuxAppSharedPreferences preferences) {
        return preferences != null
            && TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU.equals(preferences.getSurfaceRenderingMode());
    }

    /**
     * Whether a plain panel surface (one with no frost of its own — the theme picker, a notice
     * pill) takes the Liquid Glass panel background in {@code TermuxActivity}: glass mode over
     * the wallpaper, with a blur radius to frost it from. Material You never takes it — those
     * surfaces keep the dress they always wore there, now and when the mode's own restyling
     * reaches them — and neither does a still, opaque window or a blur radius of 0, where there
     * is no wallpaper frame to sample. Pure mode policy: the frame itself is asked for at build
     * time by the one seam that owns the blur cache.
     */
    public static boolean glassPanelApplies(boolean materialYou, boolean wallpaperPassthrough,
                                            int blurRadiusDp) {
        return !materialYou && wallpaperPassthrough && blurRadiusDp > 0;
    }

    /**
     * Whether the built-in widget cards — and the app tiles sharing their style source — take
     * the translucent glass card. Material You never does: its cards stay the opaque tonal
     * containers even where the Home page itself stands down from the canvas to let a live
     * video show through behind them (seen on the tablet: the video bleeding through the
     * widgets in Material You, where every surface is a flat opaque fill). Pure mode policy.
     */
    public static boolean widgetGlassApplies(boolean paneGlassActive, boolean materialYou) {
        return paneGlassActive && !materialYou;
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
    /**
     * Panel tone for the flat looks: a five-step tonal ladder from the darkest canvas to the
     * brightest container, chosen by the Appearance editor's "Panel tone" control next to the
     * Light / Expressive toggle. Light stays on its calm container step; Expressive follows the
     * stored tone. Pure role lookup — no alpha, no blur, no hard-coded colour.
     */
    @ColorInt
    public static int panelFill(@NonNull Context context, int tone) {
        if (tone <= 20) return M3.surfaceContainerLowest(context);
        if (tone <= 40) return M3.surfaceContainerLow(context);
        if (tone <= 60) return M3.surfaceContainer(context);
        if (tone <= 80) return M3.surfaceContainerHigh(context);
        return M3.surfaceContainerHighest(context);
    }

    /** The panel fill for the mode currently in force. */
    @ColorInt
    public static int panelFill(@NonNull Context context) {
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(context, false);
        if (!isExpressive(prefs)) return M3.surfaceContainerLow(context);
        return panelFill(context, prefs.getMaterialYouPanelTone());
    }

    /** The role's lighter companion one step up, for elevated chips over the panel. */
    @ColorInt
    public static int panelChipFill(@NonNull Context context) {
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(context, false);
        if (!isExpressive(prefs)) return M3.surfaceContainer(context);
        return panelFill(context, Math.min(100, prefs.getMaterialYouPanelTone() + 25));
    }

    @NonNull
    public static Drawable dock(@NonNull Context context, int strokeWidthPx, int outlineColor) {
        return dock(context, strokeWidthPx, outlineColor, 0f, ChromeEdgeRule.ALL);
    }

    /**
     * The dock in Material You mode at {@code cornerRadiusPx} keeping {@code strokeEdges}: the
     * same {@code surfaceContainer} fill, with the hairline running only along the edges the glass
     * rim kept — the docked plank's screen edges stay square and stroke-free, the floating capsule
     * wears the whole hairline. The corner radii follow {@link #cornerRadii} exactly as the status
     * strip does.
     */
    @NonNull
    public static Drawable dock(@NonNull Context context, int strokeWidthPx, int outlineColor,
                                float cornerRadiusPx, int strokeEdges) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(panelFill(context));
        fill.setDither(true);
        fill.setCornerRadii(cornerRadii(cornerRadiusPx, strokeEdges));
        int edges = strokeEdges & ChromeEdgeRule.ALL;
        if (edges == ChromeEdgeRule.NONE || strokeWidthPx <= 0) return fill;
        GradientDrawable hairline = new GradientDrawable();
        hairline.setColor(Color.TRANSPARENT);
        hairline.setCornerRadii(cornerRadii(cornerRadiusPx, strokeEdges));
        hairline.setStroke(Math.max(1, strokeWidthPx), SchemeTone.withAlpha(outlineColor, 0.5f));
        if (edges == ChromeEdgeRule.ALL) {
            fill.setStroke(Math.max(1, strokeWidthPx), SchemeTone.withAlpha(outlineColor, 0.5f));
            return fill;
        }
        int reachPx = Math.round(Math.max(0f, cornerRadiusPx)
            + context.getResources().getDisplayMetrics().density * 2f);
        return new LayerDrawable(new Drawable[] {
            fill, new OpenEdgeDrawable(hairline, ChromeEdgeRule.ALL & ~edges, reachPx)});
    }

    /**
     * The status strip in Material You mode: one opaque {@code surfaceContainerLow} fill (the
     * {@link SurfaceSlot#STATUS} role) with the same hairline the dock wears. Square where the
     * strip is flush and rounded only where {@code cornerRadiusPx} and {@code strokeEdges} say
     * the surface actually leaves the edge — a docked bar's outer corners stay square, exactly
     * as the glass rim's edge rule left them. The stroke, when only some edges keep it, runs
     * along those edges alone (see {@link OpenEdgeDrawable}), so no line crosses the seam where
     * the behind-status extension continues the slab.
     */
    @NonNull
    public static Drawable status(@NonNull Context context, int strokeWidthPx, int outlineColor,
                                  float cornerRadiusPx, int strokeEdges) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(panelFill(context));
        fill.setDither(true);
        fill.setCornerRadii(cornerRadii(cornerRadiusPx, strokeEdges));
        int edges = strokeEdges & ChromeEdgeRule.ALL;
        if (edges == ChromeEdgeRule.NONE || strokeWidthPx <= 0) return fill;
        GradientDrawable hairline = new GradientDrawable();
        hairline.setColor(Color.TRANSPARENT);
        hairline.setCornerRadii(cornerRadii(cornerRadiusPx, strokeEdges));
        hairline.setStroke(Math.max(1, strokeWidthPx),
            SchemeTone.withAlpha(outlineColor, 0.5f));
        if (edges == ChromeEdgeRule.ALL) {
            fill.setStroke(Math.max(1, strokeWidthPx),
                SchemeTone.withAlpha(outlineColor, 0.5f));
            return fill;
        }
        int reachPx = Math.round(Math.max(0f, cornerRadiusPx) + context.getResources()
            .getDisplayMetrics().density * 2f);
        return new LayerDrawable(new Drawable[] {
            fill, new OpenEdgeDrawable(hairline, ChromeEdgeRule.ALL & ~edges, reachPx)});
    }

    /**
     * A wall page's frame in Material You mode: one opaque {@code surfaceContainerLowest} fill
     * (the {@link SurfaceSlot#CANVAS} role — the ground the pane stands in), hairline included,
     * cut at the radius the pane itself is cut at. No frost is sampled behind it, so it is the
     * flat counterpart of the glass slab the page wears in glass mode. Callers stand down from
     * this fill while a live video plays, so the video shows through instead of under an
     * opaque sheet.
     */
    @NonNull
    public static Drawable canvas(@NonNull Context context, int strokeWidthPx, int outlineColor,
                                  float cornerRadiusPx) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(panelFill(context));
        fill.setDither(true);
        fill.setCornerRadius(Math.max(0f, cornerRadiusPx));
        if (strokeWidthPx > 0)
            fill.setStroke(Math.max(1, strokeWidthPx),
                SchemeTone.withAlpha(outlineColor, 0.5f));
        return fill;
    }

    /**
     * A pane slab's flat fill in Material You mode: {@code surfaceContainerLowest}, the canvas
     * role behind the terminal. One opaque colour — no frost is sampled and the terminal's own
     * background paints over it.
     */
    @ColorInt
    public static int paneFill(@NonNull Context context) {
        return panelFill(context);
    }

    /** The stroke colour a pane slab's hairline carries in Material You mode: {@code outlineVariant}. */
    @ColorInt
    public static int paneStrokeColor(@NonNull Context context) {
        return M3.outlineVariant(context);
    }

    /**
     * The hairline colour every Material You surface strokes with: {@code outlineVariant} at half
     * strength — the one value the dock, status strip, canvas slab and pane border all share, so
     * a fill and its line cannot disagree about the role or the alpha.
     */
    @ColorInt
    public static int hairlineColor(@NonNull Context context) {
        return SchemeTone.withAlpha(M3.outlineVariant(context), 0.5f);
    }

    /** The hairline width in pixels, one rounded dp at least one pixel. */
    public static float paneStrokeWidthPx(@NonNull Context context) {
        return Math.max(1f, Math.round(context.getResources().getDisplayMetrics().density));
    }

    /**
     * Per-corner radii for a surface keeping {@code strokeEdges}: a corner rounds where either
     * edge meeting at it is kept, so a docked bar's inner-edge corners round while its outer
     * corners run square into the screen — the same silhouette the glass bar wears. Order is
     * top-left, top-right, bottom-right, bottom-left (x and y per corner).
     */
    @NonNull
    static float[] cornerRadii(float cornerRadiusPx, int strokeEdges) {
        float radius = Math.max(0f, cornerRadiusPx);
        int edges = strokeEdges & ChromeEdgeRule.ALL;
        float topLeft = (edges & (ChromeEdgeRule.LEFT | ChromeEdgeRule.TOP)) != 0
            ? radius : 0f;
        float topRight = (edges & (ChromeEdgeRule.TOP | ChromeEdgeRule.RIGHT)) != 0
            ? radius : 0f;
        float bottomRight = (edges & (ChromeEdgeRule.RIGHT | ChromeEdgeRule.BOTTOM)) != 0
            ? radius : 0f;
        float bottomLeft = (edges & (ChromeEdgeRule.BOTTOM | ChromeEdgeRule.LEFT)) != 0
            ? radius : 0f;
        return new float[] {topLeft, topLeft, topRight, topRight,
            bottomRight, bottomRight, bottomLeft, bottomLeft};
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
     * The role the icon tint resolves from when it is not the system palette's own colour (see
     * {@link #systemIconTintColor}). Glass keeps the shipped {@code colorPrimary}; Material You
     * takes {@code colorOnSurfaceVariant} — the on-colour paired with the dock's
     * {@code surfaceContainer} fill, one step quieter than the {@code colorOnSurface} the dock's
     * labels take, so glyphs sit under the words they stand beside. Like every role here it
     * resolves through the view's theme, so it follows the wallpaper palette, the terminal
     * scheme when it drives chrome, and the static baseline alike, with no scheme bypass. In
     * Material You this is the fallback tint: below API 31 there is no system palette to read,
     * and a scheme driving chrome is never bypassed for the wallpaper's.
     *
     * <p>The tint is render-time only: {@code DockIconCache} maps the raw artwork through it (a
     * monochrome layer drawn solid in Material You, anything without one left as its original
     * artwork there; in glass, anything else through the luminance tint matrix) and the raw
     * artwork in the icon store is never written. The cache token already keys renders by the
     * resolved colour — and by the mode and source that produced it — so a mode switch, a source
     * flip or a palette move re-renders through the same bounded cache and nothing else needs
     * invalidating by hand.</p>
     */
    @AttrRes
    public static int iconTintAttr(boolean materialYou) {
        return materialYou ? com.google.android.material.R.attr.colorOnSurfaceVariant
            : androidx.appcompat.R.attr.colorPrimary;
    }

    /**
     * The system palette colour a Material You monochrome glyph is drawn solid in, or 0 when
     * there is none to read and the caller falls back to {@link #iconTintAttr}'s scheme tint.
     *
     * <p>The pairing is the dynamic scheme's own primary: {@code system_accent1_600} (tone 40)
     * by day, {@code system_accent1_200} (tone 80) by night — the colours the framework's
     * primary role takes from the wallpaper palette in each polarity, so glyphs sit at primary
     * strength on the dock's tonal fill rather than at the on-colours' near-neutral tones. The
     * resources are read from this context (night included), never from a theme attribute, which
     * is exactly why the scheme gate comes first: while a terminal scheme drives the chrome
     * ({@link com.termux.app.theme.LauncherSchemeTheme#isSchemeChromeActive}) the wallpaper
     * palette is not the palette in force and reading it would bypass the scheme, so this
     * answers 0 and the glyphs follow the scheme tint like the dock they stand on. Below API 31
     * there is no system palette at all, and a resource that will not resolve (an OEM build, a
     * sandbox) answers 0 the same way. An accent is never transparent black, so 0 cannot be
     * mistaken for a colour.
     */
    @ColorInt
    public static int systemIconTintColor(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0;
        if (com.termux.app.theme.LauncherSchemeTheme.isSchemeChromeActive(context)) return 0;
        int resId = systemAccentColorResId(isNight(context));
        if (resId == 0) return 0;
        try {
            return ContextCompat.getColor(context, resId);
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    /** The system accent resource for the primary pairing above, per polarity. */
    @VisibleForTesting
    static int systemAccentColorResId(boolean night) {
        return night ? android.R.color.system_accent1_200
            : android.R.color.system_accent1_600;
    }

    private static boolean isNight(@NonNull Context context) {
        return (context.getResources().getConfiguration().uiMode
            & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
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
     * <p><strong>Consumed (Phase 1b) at the capsule seams only.</strong> The dock's clip is its
     * host's outline, not this fill's, so the token reaches the visible radius through the
     * host's existing resolvers ({@code TermuxActivity}'s capsule radius, the status capsule
     * and the keyboard host's clip), each calling {@link #expressiveCapsuleRadiusPx}: in
     * Material You mode the resolved Floating radius gains the extra-large token as a floor —
     * a larger radius the user dialled in still wins, a smaller one is raised to the token —
     * and the half-height cap still applies on top, so a short card stays a capsule and never
     * a circle. Docked never reaches a capsule resolver, so its rest geometry is untouched by
     * construction. The canvas token is deliberately not consumed: pane radii run through
     * {@code PaneShape} and {@code layoutCornersPx()}, whose clearance inset is paid for in
     * terminal columns and rows, and flooring them at 28dp would apply the wrong token (the
     * canvas slab's is the large corner) to the terminal's own corners. Shipped Layout
     * defaults are not edited: the floor lives in the mode branch only, and flipping back to
     * glass restores the resolved radius bit-for-bit.</p>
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

    /**
     * The radius a Floating capsule actually draws with, in Material You mode: the resolved
     * radius with the extra-large token as a floor, capped at half the surface height exactly
     * as the glass resolvers cap it. In glass mode this is the resolver's own arithmetic
     * ({@code min(max(0, resolved), height / 2)}), so the return trip restores the shipped
     * radius bit-for-bit; a radius the user dialled in past the token is kept in both modes.
     * Pure arithmetic, read at build time by the consuming host — never per frame.
     */
    public static float expressiveCapsuleRadiusPx(float resolvedRadiusPx, int surfaceHeightPx,
                                                  float density, boolean materialYou) {
        float resolved = Math.max(0f, resolvedRadiusPx);
        if (materialYou)
            resolved = Math.max(resolved, SHAPE_EXTRA_LARGE_DP * Math.max(0f, density));
        return Math.min(resolved, Math.max(0, surfaceHeightPx) / 2f);
    }

    // ------------------------------------------------------------- Expressive motion tokens
    // Consumed (Phase 1b) at existing editor animators only: the Appearance editor's frame,
    // panel and overlay reveals call motionInterpolator/motionDurationMs at animator start, so
    // Material You mode re-curves and re-times those reveals with the emphasized curves and
    // role durations below while glass keeps the shared Motion vocabulary exactly — the
    // helpers return Motion.settle() and the caller's own duration in glass mode, and null
    // preferences are glass. Nothing here animates on its own: no new animator, no looping
    // motion, no per-frame work is added, and sites whose motion is physics or geometry, not
    // an interpolator (the keyboard reveal gate, dock lift, finger-driven page settles), are
    // left alone — their curves are not ours to swap. Note M3's expressive update now points
    // at a spring physics system; the easing/duration system below remains the transition
    // vocabulary and is what these tokens record.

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
     * The interpolator an existing animator plays in the mode in force when it starts.
     * Material You takes the emphasized travel curve; glass (and null preferences) takes the
     * shared {@link Motion#settle()} curve, so a site that swaps in this call keeps its glass
     * motion bit-for-bit. Below API 21 there is no {@code PathInterpolator} and both modes
     * share {@code Motion}'s decelerate fallback, exactly as glass always has. HyprYou takes
     * its own travel curve ({@code md3_standard}) — the third mode branches here so every
     * call site that already asks this helper moves on HyprYou's curves without editing.
     */
    @NonNull
    public static Interpolator motionInterpolator(@Nullable TermuxAppSharedPreferences preferences) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP)
            return Motion.settle();
        if (HyprYouSurface.isHyprYou(preferences))
            return HyprYouSurface.travelInterpolator();
        if (!isExpressive(preferences))
            return Motion.settle();
        return new PathInterpolator(EMPHASIZED_X1, EMPHASIZED_Y1, EMPHASIZED_X2, EMPHASIZED_Y2);
    }

    /**
     * {@link #motionInterpolator(TermuxAppSharedPreferences)} for a one-way reveal: entering
     * takes the emphasized decelerate curve, leaving for good the emphasized accelerate one.
     * Reversible travel (a sheet growing and shrinking on one clock) uses the general
     * emphasized curve above instead. HyprYou takes {@code md3_decel} in and {@code
     * md3_accel} out — the same points as the emphasized pair, because HyprYou's table is
     * MD3's own — but through its own seam, so the two modes' tokens stay named apart.
     */
    @NonNull
    public static Interpolator motionInterpolator(@Nullable TermuxAppSharedPreferences preferences,
                                                  boolean entering) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP)
            return Motion.settle();
        if (HyprYouSurface.isHyprYou(preferences))
            return HyprYouSurface.motionInterpolator(entering);
        if (!isExpressive(preferences))
            return Motion.settle();
        return entering
            ? new PathInterpolator(EMPHASIZED_DECELERATE_X1, EMPHASIZED_DECELERATE_Y1,
                EMPHASIZED_DECELERATE_X2, EMPHASIZED_DECELERATE_Y2)
            : new PathInterpolator(EMPHASIZED_ACCELERATE_X1, EMPHASIZED_ACCELERATE_Y1,
                EMPHASIZED_ACCELERATE_X2, EMPHASIZED_ACCELERATE_Y2);
    }

    /**
     * The duration an existing animator runs in the mode in force when it starts: the caller's
     * own glass duration in glass mode, the caller's Material You role duration in Material
     * You mode. The caller names both, so each site keeps the exact times it always ran in
     * glass — including a glass-motion profile's arrival times — and this mode only ever
     * swaps in its own. HyprYou times its reveals at its layers speed (3 → {@link
     * HyprYouSurface#REVEAL_MS}): every site asking here animates a layer, never a window,
     * so the popin's own times stay in {@link GlassMotion#HYPRYOU} where they belong.
     */
    public static long motionDurationMs(@Nullable TermuxAppSharedPreferences preferences,
                                        long glassMs, long materialYouMs) {
        if (HyprYouSurface.isHyprYou(preferences)) return HyprYouSurface.REVEAL_MS;
        return isExpressive(preferences) ? materialYouMs : glassMs;
    }
}
