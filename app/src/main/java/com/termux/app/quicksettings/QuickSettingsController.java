package com.termux.app.quicksettings;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.termux.R;
import com.termux.app.chrome.MaterialYouSurface;
import com.termux.app.material.M3;

/**
 * Quick settings: the surface a round button trailing the compact top row opens, so the toggles a
 * phone reaches for without thinking are reachable without leaving the terminal.
 *
 * <p>It is chrome, not an app screen, and it follows the rule every in-activity surface here
 * follows: it is a view inside the activity and never asks for input focus, because a Dialog
 * window would take focus and summon the system IME — the very thing embedded-keyboard mode
 * suppresses. {@link com.termux.app.chrome.OverlayRegistry} owns its Back, HOME, rotation and
 * {@code onStop} through the one derived chain, so this class only has to say what "open" and
 * "shut" mean.
 *
 * <p>The shade uses a flat scrim and an opaque surface, never wallpaper frost or live blur. It is
 * the last child of the content root on purpose: a shade is over everything — the terminal, the
 * dock, the drawer and the other planes — or it is not a shade.
 *
 * <p>The content itself is {@link QuickSettingsView}; this class owns only the plane.
 */
public final class QuickSettingsController {

    /**
     * What the surface needs from the activity: its views, the system inset, the handoff that
     * leaves it alone on screen, and the launcher's own preferences that the tiles read and write.
     */
    public interface Host extends QuickSettingsView.Host {
        @NonNull Context context();

        @Nullable <T extends View> T findView(int viewId);

        /** The status bar's inset, so the card lands below it rather than under it. */
        int statusBarInsetTopPx();

        /** Closes whatever else is up, so this plane is the one on screen. */
        void yieldCompetingPlanes();
    }

    @NonNull private final Host mHost;

    @Nullable private View mHostView;
    @Nullable private View mScrimLayer;
    @Nullable private View mScrim;
    @Nullable private FrameLayout mStack;
    @Nullable private FrameLayout mCard;
    @Nullable private QuickSettingsView mContent;

    private boolean mOpen;
    private boolean mSwallowCloseKeyUp;
    private long mMotionGeneration;

    private static final long ENTER_MS = 320L;
    private static final long EXIT_MS = 220L;
    private static final float SCRIM_ALPHA = 0.45f;
    private static final float SHADE_WIDTH_DP = 380f;
    private static final float SHADE_MARGIN_DP = 8f;
    private static final float SHADE_TRAVEL_EXTRA_DP = 24f;
    private static final float SHADE_CORNER_LARGE_DP = 28f;
    private static final float SHADE_CORNER_SMALL_DP = 8f;

    public QuickSettingsController(@NonNull Host host) {
        mHost = host;
    }

    public boolean isOpen() {
        return mOpen;
    }

    /** Brings the surface up. Does nothing if it is already up or its views are not in the tree. */
    public void show() {
        if (mOpen || !bind()) return;
        cancelMotion();
        dropCard();
        long generation = ++mMotionGeneration;
        // One modal plane at a time: the palette, the sheet and the drawer stand down first.
        mHost.yieldCompetingPlanes();
        dressBackdrop();
        buildCard();
        if (mContent != null) {
            mContent.setCloseListener(v -> collapse());
            // Read the system now that the tiles are on screen, not when the class was loaded.
            mContent.refresh();
        }
        mHostView.setVisibility(View.VISIBLE);
        mScrimLayer.setVisibility(View.VISIBLE);
        mScrim.setAlpha(0f);
        mOpen = true;
        mCard.post(() -> {
            if (!mOpen || generation != mMotionGeneration || mCard == null) return;
            mCard.setTranslationX(shadeTravelDistance());
            mCard.animate().translationX(0f).setDuration(ENTER_MS)
                .setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
            mScrim.animate().alpha(1f).setDuration(ENTER_MS)
                .setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
        });
    }

    /** Slides the surface away, then releases its views while it is shut. */
    public void collapse() {
        if (!mOpen) return;
        mOpen = false;
        long generation = ++mMotionGeneration;
        if (mCard == null || mScrimLayer == null || mScrim == null || mHostView == null) {
            dismissImmediately();
            return;
        }
        float distance = shadeTravelDistance();
        mCard.animate().translationX(distance).setDuration(EXIT_MS)
            .setInterpolator(new PathInterpolator(0.3f, 0f, 0.8f, 0.15f))
            .withEndAction(() -> {
                if (generation != mMotionGeneration || mOpen) return;
                finishDismiss();
            }).start();
        mScrim.animate().alpha(0f).setDuration(EXIT_MS)
            .setInterpolator(new PathInterpolator(0.3f, 0f, 0.8f, 0.15f)).start();
    }

    /**
     * The surface with no motion, for a lifecycle event that has no frame to animate in:
     * {@code onStop}, HOME, rotation.
     */
    public void dismissImmediately() {
        ++mMotionGeneration;
        mOpen = false;
        cancelMotion();
        finishDismiss();
    }

    /** A Back press aimed at this surface. */
    public boolean onBack() {
        if (!mOpen) return false;
        collapse();
        return true;
    }

    /** Closes on Back or hardware Escape without forwarding the matching release to the terminal. */
    public boolean onKeyDown(int keyCode, @NonNull KeyEvent event) {
        if (!mOpen || (keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_ESCAPE)
            || event.getAction() != KeyEvent.ACTION_DOWN) return false;
        mSwallowCloseKeyUp = true;
        collapse();
        return true;
    }

    public boolean swallowsKeyUp() {
        boolean swallow = mSwallowCloseKeyUp || mOpen;
        mSwallowCloseKeyUp = false;
        return swallow;
    }

    /** Re-reads every tile after a theme, wallpaper or configuration change. */
    public void refreshAppearance() {
        if (mCard != null) mCard.setBackground(flatShadeBackground(mHost.context()));
        if (mScrim != null) mScrim.setBackgroundColor(scrimColor(mHost.context()));
        if (mContent != null) mContent.refresh();
    }

    private boolean bind() {
        if (mHostView != null) return true;
        mHostView = mHost.findView(R.id.quick_settings_host);
        mScrimLayer = mHost.findView(R.id.quick_settings_scrim_layer);
        mScrim = mHost.findView(R.id.quick_settings_scrim);
        mStack = mHost.findView(R.id.quick_settings_stack);
        if (mHostView == null || mScrimLayer == null || mScrim == null || mStack == null) return false;
        // A modal plane: a tap the card does not take is spent here rather than falling through to
        // the terminal, and it puts the surface down — the way out a shade always has. Touch
        // dispatch runs child-first, so the card and everything behind it still get their own.
        mHostView.setOnTouchListener((view, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) collapse();
            return true;
        });
        return true;
    }

    /**
     * Builds a flat backdrop for the shade: no wallpaper frost, no live blur, no glass sampling.
     */
    private void dressBackdrop() {
        View scrim = mHost.findView(R.id.quick_settings_scrim);
        // The shade is an opaque surface over a flat scrim; no wallpaper frame or blur is sampled.
        if (scrim != null) {
            scrim.setVisibility(View.VISIBLE);
            scrim.setAlpha(0f);
            scrim.setBackgroundColor(scrimColor(mHost.context()));
            scrim.setClickable(true);
            scrim.setOnClickListener(v -> collapse());
        }
    }

    private void buildCard() {
        Context context = mHost.context();
        FrameLayout card = new FrameLayout(context);
        card.setBackground(flatShadeBackground(context));
        card.setClipToOutline(true);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        mContent = new QuickSettingsView(context, mHost);
        scroll.addView(mContent, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        card.addView(scroll, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        int margin = Math.round(dp(context, SHADE_MARGIN_DP));
        int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
        int shadeWidth = Math.min(Math.round(dp(context, SHADE_WIDTH_DP)),
            Math.max(0, screenWidth - margin * 2));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            shadeWidth, FrameLayout.LayoutParams.MATCH_PARENT,
            android.view.Gravity.TOP | android.view.Gravity.END);
        params.leftMargin = margin;
        params.rightMargin = margin;
        params.topMargin = mHost.statusBarInsetTopPx() + margin;
        params.bottomMargin = margin;
        mStack.addView(card, params);
        mCard = card;
    }

    private int scrimColor(@NonNull Context context) {
        return ColorUtils.setAlphaComponent(M3.scrim(context), Math.round(255f * SCRIM_ALPHA));
    }

    @NonNull private GradientDrawable flatShadeBackground(@NonNull Context context) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadii(new float[] {
            dp(context, SHADE_CORNER_LARGE_DP), dp(context, SHADE_CORNER_LARGE_DP),
            dp(context, SHADE_CORNER_LARGE_DP), dp(context, SHADE_CORNER_LARGE_DP),
            dp(context, SHADE_CORNER_SMALL_DP), dp(context, SHADE_CORNER_SMALL_DP),
            dp(context, SHADE_CORNER_LARGE_DP), dp(context, SHADE_CORNER_LARGE_DP)});
        background.setColor(M3.background(context));
        background.setStroke(Math.max(1, Math.round(dp(context, 1f))),
            MaterialYouSurface.hairlineColor(context));
        return background;
    }

    private float shadeTravelDistance() {
        if (mCard == null)
            return dp(mHost.context(), SHADE_WIDTH_DP + SHADE_TRAVEL_EXTRA_DP);
        float width = Math.max(mCard.getWidth(), dp(mHost.context(), SHADE_WIDTH_DP));
        return width + dp(mHost.context(), SHADE_TRAVEL_EXTRA_DP);
    }

    private void cancelMotion() {
        if (mCard != null) mCard.animate().cancel();
        if (mScrim != null) mScrim.animate().cancel();
    }

    private void finishDismiss() {
        if (mHostView != null) mHostView.setVisibility(View.INVISIBLE);
        if (mScrimLayer != null) mScrimLayer.setVisibility(View.INVISIBLE);
        if (mScrim != null) {
            mScrim.setAlpha(0f);
            mScrim.setVisibility(View.GONE);
        }
        dropCard();
    }

    private void dropCard() {
        if (mCard != null && mStack != null) mStack.removeView(mCard);
        mCard = null;
        mContent = null;
    }

    private static float dp(@NonNull Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }
}
