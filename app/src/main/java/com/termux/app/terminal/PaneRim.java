package com.termux.app.terminal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;

/**
 * One frame's border, rendered from what {@link PaneBorderStyle} decided: the shared glass rim,
 * the focus colour, or the attention glow. Held by whoever owns the frame — one instance per
 * frame — and re-applied on every render; it reuses the live drawable when nothing has changed
 * and fades a new one in when the kind does.
 *
 * <p>Shared by the terminal panes and by the pane wall's non-terminal pages. It decides nothing
 * about which border a frame wears: a page supplies the decision, a radius and its style.
 */
public final class PaneRim {

    /** The plain stroke's width: the shared rim's hairline, the line a corner tab lines up against. */
    public static final float STOCK_STROKE_DP = 1f;

    /** {@link #STOCK_STROKE_DP} in pixels. */
    public static float stockStrokePx(float density) {
        return STOCK_STROKE_DP * density;
    }

    /**
     * Whether a page with no glass still wears the plain line: the border preference is on
     * ({@link PaneSurfaceStyle#paneBorderEnabled}), so every place's frame draws its line.
     */
    public static boolean plainBorderWanted(@Nullable PaneSurfaceStyle style) {
        return style != null && style.paneBorderEnabled();
    }

    /**
     * The theme's border colours: the Material active colour for focus, and for attention the
     * error role, the same colour the window bar's bell and blocked chip wear.
     */
    @NonNull
    public static PaneBorderStyle.Palette palette(@NonNull Context context) {
        int focus = MaterialColors.getColor(context,
            androidx.appcompat.R.attr.colorPrimary,
            ContextCompat.getColor(context, R.color.termux_primary));
        int attention = MaterialColors.getColor(context,
            androidx.appcompat.R.attr.colorError,
            ContextCompat.getColor(context, R.color.termux_error));
        PaneBorderColours.Roles roles = new PaneBorderColours.Roles(
            lineColour(context),
            focus,
            MaterialColors.getColor(context, com.google.android.material.R.attr.colorSecondary, 0),
            MaterialColors.getColor(context, com.google.android.material.R.attr.colorTertiary, 0));
        com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences prefs =
            com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.build(
                context, false);
        if (prefs == null) return new PaneBorderStyle.Palette(focus, attention);
        return PaneBorderColours.palette(
            PaneBorderColours.ColourChoice.fromId(prefs.getTerminalPaneBorderColour(),
                prefs.getTerminalPaneBorderCustom(), PaneBorderColours.Mode.OUTLINE),
            PaneBorderColours.ColourChoice.fromId(prefs.getTerminalPaneFocusColour(),
                prefs.getTerminalPaneFocusCustom(), PaneBorderColours.Mode.PRIMARY),
            prefs.getTerminalPaneGlow(),
            PaneBorderColours.ColourChoice.fromId(prefs.getTerminalPaneGlowColour(),
                prefs.getTerminalPaneGlowCustom(), PaneBorderColours.Mode.SAME_AS_BORDER),
            roles, attention);
    }

    /** How long a border of a new kind fades in. */
    private static final long FADE_MS = 160L;

    private Drawable mDrawable;
    private PaneBorderStyle.Kind mKind;
    private int mColour;
    private boolean mGlow;
    private int mGlowColour;
    private boolean mGlass;
    /** True while this border was built for Material You: see {@link #apply}. */
    private boolean mMaterialYou;
    private boolean mGradientRim;
    private boolean mDocked;
    private boolean mOpeningLine;
    /** Liquid's stock stroke geometry rather than the concentric line; see {@link #stroke}. */
    private boolean mStockGeometry;
    /** The slab whose own edge the resting rim yields to, or null; see {@link #slabEdgeOf}. */
    @Nullable private SlabEdge mSlab;
    private float mRadiusPx;
    private ValueAnimator mAnimator;
    /** The alpha the kind asks for, before the wall's travel takes its share. */
    private int mBaseAlpha = 255;
    /**
     * How much of the rim the wall's travel leaves showing, 1 at rest: a page mid-slide draws
     * no outline, so two frames are never seen side by side (PaneWallPolicy#outlineAlpha).
     */
    private float mTravelAlpha = 1f;

    /**
     * Whether animators are honoured at all. Cached read of the same setting the system exposes;
     * a {@code Settings.Global} lookup here would hit the content resolver on every focus change,
     * which is every tap on a pane.
     */
    public static boolean animationsEnabled() {
        try {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                || ValueAnimator.areAnimatorsEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    /**
     * Put the decided border on {@code frame}.
     *
     * @param glass whether the pane is a glass slab (the focus colour then uses the lit rim)
     * @param radiusPx the pane's radius as the surface asks for it; every drawable caps it
     *                 against the frame's live bounds on each draw ({@link PaneShape})
     * @param style where the shared rim and the pulse preference come from; null in a bare test
     * @return true while the frame carries a border
     */
    public boolean apply(@NonNull FrameLayout frame, boolean glass, float radiusPx,
                         @NonNull PaneBorderStyle.Decision decision,
                         @Nullable PaneSurfaceStyle style) {
        float radius = Math.max(0f, radiusPx);
        boolean gradientRim = style != null && style.paneGlassRimWanted();
        SlabEdge slab = glass && style != null ? slabEdgeOf(frame) : null;
        boolean pulses = animationsEnabled() && (style == null || style.paneAttentionPulses());
        boolean docked = style != null && style.paneDocked();
        boolean openingLine = style != null && style.paneOpeningLine();
        boolean stockGeometry = style != null && style.paneRimStockGeometry();
        // The style is the surface's own answer for this frame (the pane host's in the app);
        // fall back to the stored mode only for a bare caller with no style to ask.
        boolean materialYou = style != null
            ? style.paneCanvasMaterialYou() : materialYouMode(frame.getContext());

        boolean reusable = mDrawable != null && frame.getForeground() == mDrawable
            && mKind == decision.kind && mColour == decision.colour && mGlass == glass
            && mMaterialYou == materialYou
            && mGlow == decision.glow && mGlowColour == decision.glowColour
            && mRadiusPx == radius && mGradientRim == gradientRim && mDocked == docked
            && mOpeningLine == openingLine && mStockGeometry == stockGeometry && mSlab == slab;
        if (reusable) {
            if (mDrawable instanceof PaneAttentionGlow)
                ((PaneAttentionGlow) mDrawable).setPulsing(pulses);
            return true;
        }

        boolean kindChanged = mDrawable != null && mKind != decision.kind;
        cancel();
        releaseDrawable();
        mKind = decision.kind;
        mColour = decision.colour;
        mGlow = decision.glow;
        mGlowColour = decision.glowColour;
        mGlass = glass;
        mMaterialYou = materialYou;
        mGradientRim = gradientRim;
        mDocked = docked;
        mOpeningLine = openingLine;
        mStockGeometry = stockGeometry;
        mSlab = slab;
        mRadiusPx = radius;
        float density = frame.getResources().getDisplayMetrics().density;
        switch (decision.kind) {
            case ATTENTION: {
                PaneAttentionGlow glow = new PaneAttentionGlow(density, radius, decision.colour);
                glow.setPulsing(pulses);
                mDrawable = glow;
                break;
            }
            case FOCUS:
                // Docked, the focused pane wears the active colour along its own edges of the
                // divider and nowhere else; the opening has no border of its own.
                if (docked) {
                    mDrawable = new PaneDividerEdges(frame, decision.colour, density);
                    break;
                }
                mDrawable = glass && !materialYou
                    ? new com.termux.app.GlassRimDrawable(density, radius, decision.colour)
                    : stroke(radius, decision.colour, density, stockGeometry);
                break;
            default:
                // The Docked insert wears the opening's line rather than the glass's rim: a
                // SharedRim with no style to build from is that line. Over a glass slab the rim
                // yields to the slab's own edge whenever its program draws one.
                if (docked) {
                    mDrawable = new PaneDividerEdges(frame, decision.colour != PaneBorderStyle.NO_COLOUR
                        ? decision.colour : lineColour(frame.getContext()), density);
                } else {
                    mDrawable = new SharedRim(frame.getContext(), openingLine ? null : style, radius,
                        density, openingLine ? null : slab, decision.colour, stockGeometry);
                }
                break;
        }
        // A steady glow rides over the rim and the focus border; the attention border has its own.
        if (decision.glow && decision.kind != PaneBorderStyle.Kind.ATTENTION && !docked) {
            PaneAttentionGlow steady = new PaneAttentionGlow(density, radius, decision.glowColour);
            steady.setPulsing(false);
            mDrawable = new Layered(mDrawable, steady);
        }
        frame.setForeground(mDrawable);
        setBaseAlpha(255);
        if (kindChanged && animationsEnabled()) fadeIn();
        return true;
    }

    /**
     * A pane's glass slab as its border sees it: whether the slab's program draws the outline right
     * now, and a way to hear when that changes. {@link PaneGlassBackdropView} is the one in the
     * app; the border asks the slab, never the look, so a slab drawn plain keeps its line.
     */
    public interface SlabEdge {
        /** True while the slab's own program draws its outline, the gathered light. */
        boolean drawsEdge();

        /** Run once {@link #drawsEdge} has changed; null for no one. One listener per slab. */
        void setOnEdgeChanged(@Nullable Runnable onEdgeChanged);
    }

    /**
     * The glass slab standing in {@code frame}: a direct child, or one level down, that answers
     * {@link SlabEdge}; null for a frame with none. Read on a border's build, never per draw.
     */
    @Nullable
    static SlabEdge slabEdgeOf(@NonNull android.view.ViewGroup frame) {
        for (int i = 0; i < frame.getChildCount(); i++) {
            android.view.View child = frame.getChildAt(i);
            if (child instanceof SlabEdge) return (SlabEdge) child;
        }
        for (int i = 0; i < frame.getChildCount(); i++) {
            android.view.View child = frame.getChildAt(i);
            if (!(child instanceof android.view.ViewGroup)) continue;
            android.view.ViewGroup group = (android.view.ViewGroup) child;
            for (int j = 0; j < group.getChildCount(); j++)
                if (group.getChildAt(j) instanceof SlabEdge) return (SlabEdge) group.getChildAt(j);
        }
        return null;
    }

    /**
     * The Docked opening's line at {@code radiusPx}: the plain line, {@link #STOCK_STROKE_DP} in
     * {@link #lineColour}, round the insert's own corners. What the lone pane's host draws when
     * the pane itself wears no border; a pane's own frame gets it through {@link #apply}.
     */
    @NonNull
    public static Drawable openingLine(@NonNull Context context, float radiusPx) {
        return stroke(Math.max(0f, radiusPx), lineColour(context),
            context.getResources().getDisplayMetrics().density, stockGeometryFor(context));
    }

    /**
     * Whether {@code context}'s rendering mode is Liquid Glass, whose plain line is the stock
     * {@code GradientDrawable} geometry: the mode read straight from preferences, since the
     * opening line is drawn by hosts that may hold no {@link PaneSurfaceStyle}. No preferences
     * to read is the default mode, which is Liquid. HyprYou — and the legacy Material You it
     * migrated from, which the getter still answers for a not-yet-migrated store — is not.
     */
    private static boolean stockGeometryFor(@NonNull Context context) {
        TermuxAppSharedPreferences preferences =
            TermuxAppSharedPreferences.build(context, false);
        return preferences == null
            || TermuxPreferenceConstants.TERMUX_APP.SURFACE_RENDERING_GLASS.equals(
                preferences.getSurfaceRenderingMode());
    }

    /** Whether Material You mode is the stored rendering mode; null preferences are glass. */
    private static boolean materialYouMode(@NonNull Context context) {
        return com.termux.app.chrome.MaterialYouSurface.isMaterialYou(
            TermuxAppSharedPreferences.build(context, false));
    }

    /**
     * The plain line's colour: the theme's outline role (so light, dark, black and the scheme's
     * chrome each resolve their own) at the divider's strength. Also the Docked opening's line.
     * In Material You mode the role is {@code outlineVariant}, the same hairline the canvas slab
     * wears, so the border and the slab edge cannot disagree.
     */
    static int lineColour(@NonNull Context context) {
        if (materialYouMode(context))
            return com.termux.app.chrome.MaterialYouSurface.hairlineColor(context);
        return ColorUtils.setAlphaComponent(MaterialColors.getColor(context,
            com.google.android.material.R.attr.colorOutline,
            ContextCompat.getColor(context, R.color.termux_outline_variant)), 150);
    }

    /**
     * The Material You pane hairline at {@code radiusPx}: the plain {@code outlineVariant} stroke
     * at the shared hairline colour, cut by {@link #stroke} so it stays concentric with the flat
     * canvas slab's fill arc exactly as the plain border does in the other modes. No gathered
     * light, no gradient rim.
     */
    @NonNull
    public static Drawable hairline(@NonNull Context context, float radiusPx) {
        return stroke(Math.max(0f, radiusPx), lineColour(context),
            context.getResources().getDisplayMetrics().density, false);
    }

    /**
     * The plain line at {@code radius}: Liquid's stock {@code GradientDrawable} stroke when
     * {@code stockGeometry} (the rect inset half the stroke width, the corner radius copied
     * unreduced, the width rounded to whole pixels — exactly as Liquid shipped it), else the
     * concentric {@link PlainStroke} HyprYou and Material You wear.
     */
    private static Drawable stroke(float radius, int colour, float density,
                                   boolean stockGeometry) {
        if (!stockGeometry) return new PlainStroke(radius, colour, stockStrokePx(density));
        GradientDrawable stroke = new GradientDrawable();
        stroke.setColor(Color.TRANSPARENT);
        stroke.setCornerRadius(radius);
        stroke.setStroke(Math.max(1, Math.round(stockStrokePx(density))), colour);
        return stroke;
    }

    /**
     * The plain line: one stroke centred half its width inside the bounds, at the radius
     * {@link PaneShape#rimCentreRadiusPx} gives that centreline. Its inner edge is therefore the
     * full stroke in at {@link PaneShape#rimInnerRadiusPx} — concentric with the pane's own
     * corner, exactly where {@code PaneContentFrame} clips the fill behind the terminal, at the
     * same float width the frame was told ({@link #stockStrokePx}), never a rounded one. The
     * radius is re-capped against the live bounds on every draw, so a small pane wears the arc
     * its outline wears rather than the window's.
     *
     * <p>This replaces a {@code GradientDrawable} stroke, which copied the corner radius onto
     * the rect it insets by half the stroke width without reducing it — the inner arc's centre
     * sat half a stroke-width further into the corner than the outline's, so the band between
     * stroke and fill was widest on the corner's diagonal — and which took only a whole-pixel
     * width, so at any density but 1 the line drawn was not the width the frame clipped at.
     * Liquid Glass still draws that stock stroke ({@link #stroke}); this concentric line is
     * HyprYou's and Material You's, where meeting the fill's clip arc is the look.
     */
    private static final class PlainStroke extends Drawable {
        private final float mRequestedRadiusPx;
        private final float mStrokePx;
        private final int mColour;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mRect = new RectF();
        /** The alpha {@link #setAlpha} last asked for; the colour's own alpha is kept inside it. */
        private int mAlpha = 255;

        PlainStroke(float radiusPx, int colour, float strokePx) {
            mRequestedRadiusPx = Math.max(0f, radiusPx);
            mColour = colour;
            mStrokePx = Math.max(0f, strokePx);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(mStrokePx);
            applyColour();
        }

        /** The colour at the alpha asked for: a fade dims the line without flattening its own alpha. */
        private void applyColour() {
            int alpha = Math.round(Color.alpha(mColour) * (mAlpha / 255f));
            mPaint.setColor((alpha << 24) | (mColour & 0x00FFFFFF));
        }

        private float radiusFor(@NonNull Rect bounds) {
            return PaneShape.radiusForBounds(mRequestedRadiusPx, bounds.width(), bounds.height());
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty() || mStrokePx <= 0f) return;
            float inset = PaneShape.rimCentreInsetPx(mStrokePx);
            mRect.set(bounds.left + inset, bounds.top + inset,
                bounds.right - inset, bounds.bottom - inset);
            float radius = PaneShape.rimCentreRadiusPx(radiusFor(bounds), mStrokePx);
            canvas.drawRoundRect(mRect, radius, radius, mPaint);
        }

        @Override
        public void getOutline(@NonNull Outline outline) {
            Rect bounds = getBounds();
            outline.setRoundRect(bounds, radiusFor(bounds));
        }

        @Override
        public void setAlpha(int alpha) {
            int clamped = Math.max(0, Math.min(255, alpha));
            if (mAlpha == clamped) return;
            mAlpha = clamped;
            applyColour();
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return mAlpha;
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * How much of the border the wall's slide leaves showing, 0 to 1. Composed with the kind's
     * alpha rather than written over it, so a fade under way keeps its course and the border comes
     * back at settle at exactly the strength it had.
     */
    public void setTravelAlpha(float alpha) {
        float clamped = Float.isNaN(alpha) ? 1f : Math.max(0f, Math.min(1f, alpha));
        if (mTravelAlpha == clamped) return;
        mTravelAlpha = clamped;
        if (mDrawable != null) mDrawable.setAlpha(Math.round(mBaseAlpha * mTravelAlpha));
    }

    private void setBaseAlpha(int alpha) {
        mBaseAlpha = alpha;
        if (mDrawable != null) mDrawable.setAlpha(Math.round(alpha * mTravelAlpha));
    }

    /** Take the border off {@code frame} and stop any fade or pulse. */
    public void clear(@NonNull FrameLayout frame) {
        cancel();
        releaseDrawable();
        frame.setForeground(null);
    }

    /** Stop any fade, leaving the border where it is. */
    public void cancel() {
        if (mAnimator == null) return;
        ValueAnimator superseded = mAnimator;
        mAnimator = null;
        superseded.cancel();
    }

    private void releaseDrawable() {
        if (mDrawable instanceof PaneAttentionGlow) ((PaneAttentionGlow) mDrawable).release();
        if (mDrawable instanceof Layered) ((Layered) mDrawable).release();
        if (mSlab != null && (mDrawable instanceof SharedRim
            || mDrawable instanceof Layered && ((Layered) mDrawable).mBase instanceof SharedRim))
            mSlab.setOnEdgeChanged(null);
        mDrawable = null;
        mKind = null;
    }

    /** The one short fade a border of a new kind gets, so focus and attention do not pop. */
    private void fadeIn() {
        setBaseAlpha(0);
        ValueAnimator animator = ValueAnimator.ofInt(0, 255);
        animator.setDuration(FADE_MS);
        animator.setInterpolator(PaneMotionOverlayView.standardInterpolator());
        animator.addUpdateListener(a -> setBaseAlpha((int) a.getAnimatedValue()));
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (mAnimator != animation) return; // superseded
                mAnimator = null;
                setBaseAlpha(255);
            }
        });
        mAnimator = animator;
        animator.start();
    }

    /**
     * The rim every other surface wears, cut at this pane's radius capped for its live bounds.
     * The style builds it (hairline or gradient, per preset); with no style it is the
     * outline-colour hairline, which is also the Docked opening's line ({@link #openingLine}).
     * Over a slab whose program draws the edge ({@link SlabEdge#drawsEdge}) it draws nothing, asked
     * on every draw and redrawn when the slab says it changed: the frame still carries its border,
     * so the decision and its reuse read as for any rim, and a slab that goes plain gets it back.
     */
    private static final class SharedRim extends Drawable {
        private final PaneSurfaceStyle mStyle;
        private final float mRequestedRadiusPx;
        private final float mDensity;
        private final int mFallbackColour;
        /** The border colour tinting whatever rim is drawn, or NO_COLOUR for the rim's own. */
        private final int mTint;
        /** The slab whose own edge this rim yields to, or null for none. */
        @Nullable private final SlabEdge mSlab;
        /** Whether the fallback line is Liquid's stock stroke; see {@link #stroke}. */
        private final boolean mStockGeometry;
        private Drawable mInner;
        private float mInnerRadiusPx = -1f;
        private int mAlpha = 255;

        SharedRim(@NonNull Context context, @Nullable PaneSurfaceStyle style, float radiusPx,
                  float density, @Nullable SlabEdge slab, int tint, boolean stockGeometry) {
            mStyle = style;
            mTint = tint;
            mRequestedRadiusPx = radiusPx;
            mDensity = density;
            mFallbackColour = tint != PaneBorderStyle.NO_COLOUR ? tint : lineColour(context);
            mSlab = slab;
            mStockGeometry = stockGeometry;
            if (slab != null) slab.setOnEdgeChanged(this::invalidateSelf);
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            float radius = PaneShape.radiusForBounds(mRequestedRadiusPx, bounds.width(),
                bounds.height());
            if (mInner == null || radius != mInnerRadiusPx) {
                Drawable built = mStyle == null ? null : mStyle.paneRimDrawable(radius);
                mInner = built != null ? built
                    : stroke(radius, mFallbackColour, mDensity, mStockGeometry);
                if (built != null && mTint != PaneBorderStyle.NO_COLOUR) {
                    mInner.setColorFilter(new android.graphics.PorterDuffColorFilter(mTint,
                        android.graphics.PorterDuff.Mode.SRC_IN));
                }
                mInnerRadiusPx = radius;
                mInner.setAlpha(mAlpha);
            }
            mInner.setBounds(bounds);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (mSlab != null && mSlab.drawsEdge()) return;
            if (mInner != null) mInner.draw(canvas);
        }

        @Override public void setAlpha(int alpha) {
            mAlpha = alpha;
            if (mInner != null) mInner.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) {
            if (mInner != null) mInner.setColorFilter(colorFilter);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** A border and a steady glow over it, one drawable so the frame's alpha reaches both. */
    private static final class Layered extends Drawable {
        final Drawable mBase;
        private final PaneAttentionGlow mGlow;

        Layered(@NonNull Drawable base, @NonNull PaneAttentionGlow glow) {
            mBase = base;
            mGlow = glow;
        }

        void release() {
            mGlow.release();
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            mBase.setBounds(bounds);
            mGlow.setBounds(bounds);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            mGlow.draw(canvas);
            mBase.draw(canvas);
        }

        @Override public void setAlpha(int alpha) {
            mBase.setAlpha(alpha);
            mGlow.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mBase.setColorFilter(colorFilter);
            mGlow.setColorFilter(colorFilter);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
