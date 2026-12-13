package com.termux.app.statusbar;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.termux.R;

/**
 * The part of the status row that belongs to the place on screen — the badge and the chips. It
 * slides with the pane wall and dissolves at the bar's edges, so a place's row leaves through the
 * lens and the next one arrives through it, while the clock and the stat widgets hold still.
 */
public final class PlaceContentStrip extends LinearLayout {

    /**
     * How far the row's content starts from the bar's edge: just past the visible half of the
     * icon peeking there. Portrait width is scarce, so the two sit close.
     */
    public static final float LENS_WIDTH_DP = 10f;

    /** What a column keeps clear under its chips, before the readings below them. */
    public static final float COLUMN_FOOT_DP = 8f;

    /** Whether the sessions badge should stand at the strip's centre; see {@link #setSessionsCentered(boolean)}. */
    private boolean mSessionsCentered;

    public PlaceContentStrip(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setClipChildren(true);
        setClipToPadding(false);
        setFadingEdgeLength(Math.round(LENS_WIDTH_DP * getResources().getDisplayMetrics().density));
        setHorizontalFadingEdgeEnabled(true);
    }

    /**
     * Whether the strip stacks its content down a column rather than along a row. The dissolve
     * follows: the strip always fades at the two ends the places arrive and leave through.
     */
    public void setVertical(boolean vertical) {
        setOrientation(vertical ? VERTICAL : HORIZONTAL);
        setHorizontalFadingEdgeEnabled(!vertical);
        setVerticalFadingEdgeEnabled(vertical);
        // Centring is a row's reading: a column keeps the badge at its top, spacer gone.
        applySessionsCentering();
    }

    /**
     * Stands the sessions badge at the centre of the strip — HyprYou's bar puts its clock
     * module there, and the badge is this bar's counterpart. The strip's first child is a
     * weightless spacer that takes a matching weight beside the window bar's own, so the badge
     * sits between two equal shares; off, the spacer is gone and the badge leads the row as it
     * always did. Effective only along a row: {@link #setVertical(boolean)} re-applies the
     * desired state, so turning the bar keeps whichever reading the mode asks for.
     *
     * <p>The badge's own start margin is the activity's to write (its edge inset); centring
     * zeroes it so nothing but the two shares decides where the badge stands.
     */
    public void setSessionsCentered(boolean centered) {
        mSessionsCentered = centered;
        applySessionsCentering();
    }

    /** Whether centring was asked for, whatever the strip's current orientation makes of it. */
    public boolean isSessionsCentered() {
        return mSessionsCentered;
    }

    private void applySessionsCentering() {
        boolean effective = mSessionsCentered && getOrientation() == HORIZONTAL;
        View spacer = findViewById(R.id.terminal_sessions_center_spacer);
        if (spacer != null) {
            int targetVisibility = effective ? VISIBLE : GONE;
            if (spacer.getVisibility() != targetVisibility) spacer.setVisibility(targetVisibility);
            ViewGroup.LayoutParams params = spacer.getLayoutParams();
            if (params instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams linear = (LinearLayout.LayoutParams) params;
                float targetWeight = effective ? 1f : 0f;
                if (linear.weight != targetWeight) {
                    linear.weight = targetWeight;
                    spacer.setLayoutParams(linear);
                }
            }
        }
        if (!effective) return;
        View sessions = findViewById(R.id.terminal_sessions_indicator);
        if (sessions == null) return;
        ViewGroup.LayoutParams params = sessions.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
            if (margins.getMarginStart() != 0) {
                margins.setMarginStart(0);
                sessions.setLayoutParams(margins);
            }
        }
    }

    /**
     * The end facing the readings feathers only while the place slides, growing over the first
     * fade-length of travel. At rest that edge belongs to the window chips, which feather there
     * themselves exactly when they run past it and not otherwise; a second, constant fade on top
     * dimmed the last chip of a row that fit.
     */
    @Override protected float getLeftFadingEdgeStrength() {
        return isRtl() ? travelStrength() : 1f;
    }

    @Override protected float getRightFadingEdgeStrength() {
        return isRtl() ? 1f : travelStrength();
    }

    @Override public void setTranslationX(float translationX) {
        float before = travelStrength();
        super.setTranslationX(translationX);
        // The fade is drawn with the strip's own content, which a translation alone does not
        // redraw; only the first fade-length of travel changes it.
        if (travelStrength() != before) invalidate();
    }

    private float travelStrength() {
        int length = getHorizontalFadingEdgeLength();
        if (length <= 0) return 1f;
        return Math.min(1f, Math.abs(getTranslationX()) / length);
    }

    private boolean isRtl() {
        return getLayoutDirection() == LAYOUT_DIRECTION_RTL;
    }

    @Override protected float getTopFadingEdgeStrength() { return 1f; }

    @Override protected float getBottomFadingEdgeStrength() { return 1f; }
}
