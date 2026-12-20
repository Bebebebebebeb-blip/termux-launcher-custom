package com.termux.app.quicksettings;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;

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
 * <p>The backdrop is the shared plane every other modal surface wears: a wallpaper frost when one
 * can be had (the live blur cannot see through the window over the system wallpaper and would
 * render grey mud), the live blur otherwise. The card on top of it is dressed by the host from the
 * same kit as the dock and the sheets, so it follows the mode instead of drifting from it.
 */
public final class QuickSettingsController {

    /**
     * What the surface needs from the activity: its views, the frost and glass kit every chrome
     * surface shares, and the handoff that leaves it alone on screen.
     */
    public interface Host {
        @NonNull Context context();

        @Nullable <T extends View> T findView(int viewId);

        /** Wallpaper frost for the plane's glass; true when the live blur should rest. */
        boolean applyWallpaperFrost(@NonNull ImageView frost);

        /** Glass for a quick settings card, in the same kit as the dock and the sheets. */
        @NonNull Drawable surface();

        /** The status bar's inset, so the card lands below it rather than under it. */
        int statusBarInsetTopPx();

        /** Closes whatever else is up, so this plane is the one on screen. */
        void yieldCompetingPlanes();
    }

    @NonNull private final Host mHost;

    @Nullable private View mHostView;
    @Nullable private View mGlass;
    @Nullable private FrameLayout mStack;
    @Nullable private FrameLayout mCard;

    private boolean mOpen;

    public QuickSettingsController(@NonNull Host host) {
        mHost = host;
    }

    public boolean isOpen() {
        return mOpen;
    }

    /** Brings the surface up. Does nothing if it is already up or its views are not in the tree. */
    public void show() {
        if (mOpen || !bind()) return;
        // One modal plane at a time: the palette, the sheet and the drawer stand down first.
        mHost.yieldCompetingPlanes();
        dressBackdrop();
        buildCard();
        mHostView.setVisibility(View.VISIBLE);
        mGlass.setVisibility(View.VISIBLE);
        mOpen = true;
    }

    /** Puts the surface down. The card is dropped, so nothing is retained while it is shut. */
    public void collapse() {
        if (!mOpen) return;
        if (mHostView != null) mHostView.setVisibility(View.INVISIBLE);
        if (mGlass != null) mGlass.setVisibility(View.INVISIBLE);
        dropCard();
        mOpen = false;
    }

    /**
     * The surface with no motion, for a lifecycle event that has no frame to animate in:
     * {@code onStop}, HOME, rotation.
     */
    public void dismissImmediately() {
        collapse();
    }

    /** A Back press aimed at this surface. */
    public boolean onBack() {
        if (!mOpen) return false;
        collapse();
        return true;
    }

    /** Re-resolves the card's dress after a theme, wallpaper-colour or configuration change. */
    public void refreshAppearance() {
        if (mCard != null) mCard.setBackground(mHost.surface());
    }

    private boolean bind() {
        if (mHostView != null) return true;
        mHostView = mHost.findView(R.id.quick_settings_host);
        mGlass = mHost.findView(R.id.quick_settings_glass);
        mStack = mHost.findView(R.id.quick_settings_stack);
        if (mHostView == null || mGlass == null || mStack == null) return false;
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
     * Picks the backdrop for this open: over the system wallpaper a pre-blurred frost, otherwise
     * the live blur reading real window content. The two never both run.
     */
    private void dressBackdrop() {
        ImageView frost = mHost.findView(R.id.quick_settings_wallpaper_backdrop);
        View blur = mHost.findView(R.id.quick_settings_blur);
        boolean frosted = frost != null && mHost.applyWallpaperFrost(frost);
        if (frost != null) frost.setVisibility(frosted ? View.VISIBLE : View.GONE);
        if (blur != null) blur.setVisibility(frosted ? View.GONE : View.VISIBLE);
    }

    private void buildCard() {
        Context context = mHost.context();
        FrameLayout card = new FrameLayout(context);
        card.setBackground(mHost.surface());

        TextView title = new TextView(context);
        title.setText(R.string.quick_settings_title);
        title.setTextColor(com.google.android.material.color.MaterialColors.getColor(
            context, com.termux.shared.R.attr.termuxColorOnSurface, android.graphics.Color.WHITE));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        int pad = Math.round(dp(context, 18f));
        int padTop = Math.round(dp(context, 14f));
        title.setPadding(pad, padTop, pad, 0);
        title.setGravity(Gravity.START);
        card.addView(title, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        int marginH = Math.round(dp(context, 16f));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP);
        params.leftMargin = marginH;
        params.rightMargin = marginH;
        params.topMargin = mHost.statusBarInsetTopPx() + Math.round(dp(context, 8f));
        mStack.addView(card, params);
        mCard = card;
    }

    private void dropCard() {
        if (mCard != null && mStack != null) mStack.removeView(mCard);
        mCard = null;
    }

    private static float dp(@NonNull Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }
}
