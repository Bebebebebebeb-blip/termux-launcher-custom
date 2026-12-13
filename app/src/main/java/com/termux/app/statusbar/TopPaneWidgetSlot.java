package com.termux.app.statusbar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.R;
import com.termux.app.chrome.HyprYouSurface;
import com.termux.app.material.M3;
import com.termux.app.terminal.TerminalClockWidget;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;

import java.util.List;

/**
 * The widget slot above the status row. It owns the {@code slotMode} state machine: pinned
 * notifications outrank media, media outranks the clock at full size, and the clock compresses
 * through its grid forms rather than the pane ever changing height.
 *
 * <p>Everything is fed by {@link TopPaneFeed}, which is empty unless the notification listener has
 * been granted access — so without that permission the slot simply stays on the full clock.
 */
public final class TopPaneWidgetSlot extends ViewGroup implements TopPaneFeed.Observer {

    private static final float GUTTER_DP = 12f;
    private static final float GAP_DP = 12f;
    /** The least run the media strip or the pinned cards keep beside a compact clock. */
    private static final float SIDE_MIN_DP = 120f;
    /**
     * Air the clock keeps off the slot's top and bottom edge when it fits itself to the slot. The
     * fit grows the face to whatever is left, so this sets the face's size: the docked slot's
     * 65dp leaves 49dp, which holds the 51.5dp Flip column at about 0.95, its size since the fit
     * came in. The cards and media keep their own, smaller air (TopPaneSlotBudget.AIR_DP).
     */
    private static final float CLOCK_AIR_DP = 8f;
    /**
     * HyprYou's clock pill: the bar applet's own side padding ({@code 0.625rem}), so the face
     * stands inside its pill by the desktop's measure, and the pill's radius — the fully-round
     * 24dp the sessions chip and the stat pills wear in this mode, clamped to half the pill's
     * height at draw time. The pill keeps {@link #HYPRYOU_PILL_AIR_DP} less air off the slot's
     * edges than the clock's own fit air, so the pill is the clock's height budget grown by that
     * much on each side.
     */
    private static final float HYPRYOU_PILL_PAD_DP = 10f;
    private static final float HYPRYOU_PILL_RADIUS_DP = 24f;
    private static final float HYPRYOU_PILL_AIR_DP = 4f;
    private static final long MEDIA_TRANSITION_MS = 180L;
    private static final long PINNED_TRANSITION_MS = 200L;

    private static final Interpolator INTERPOLATOR = new PathInterpolator(.16f, 1f, .3f, 1f);

    private final Rect mClockBounds = new Rect();
    private final Rect mNotificationBounds = new Rect();
    private final Rect mMediaBounds = new Rect();

    @Nullable private TerminalClockWidget mClock;
    @Nullable private PinnedNotificationsView mNotifications;
    @Nullable private MediaWidgetView mMedia;
    @Nullable private PinnedNotificationIconCache mIcons;
    @Nullable private ViewPropertyAnimator mClockFade;

    private TopPaneSlotMode mMode = TopPaneSlotMode.CLOCK_ONLY;
    /** Whether the clock currently fits itself as a sharer of the slot; flips mid-fade. */
    private boolean mClockShared;
    @Nullable private Runnable mModeListener;
    @Nullable private HomeAnchorListener mHomeAnchorListener;

    /** Where the bar's home place icon belongs: on the clock's time line, at the band's height. */
    public interface HomeAnchorListener {
        void onHomeAnchor(float centerYPx, float sizePx);
    }
    private int mPinnedCount;
    @Nullable private String mClockAlignment;
    /** HyprYou mode as last resolved; the clock pill, tight alone bounds and forced-left read it. */
    private boolean mHyprYouMode;
    private int mHyprYouPillColor;
    private final Paint mHyprYouPillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mHyprYouPillRect = new RectF();
    private final Rect mHyprYouPillBounds = new Rect();
    /** Whether the media row may claim the slot; off, the slot acts as if nothing played. */
    private boolean mMediaEnabled = true;

    public TopPaneWidgetSlot(Context context) {
        this(context, null);
    }

    public TopPaneWidgetSlot(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(true);
        setClipToPadding(true);
        setWillNotDraw(false);
    }

    private final android.graphics.Paint mRuleExtensionPaint = new android.graphics.Paint();

    /**
     * HyprYou's clock pill, drawn behind the clock itself: a flat fully-round
     * {@code surfaceContainer} pill hugging the clock's tight bounds by the applet padding on
     * each side, as the desktop's bar applets stand. The slot draws it rather than the widget
     * wearing a background, because the widget paints its face from its own edges — an inset
     * here would move the face, not pad it. Other modes draw nothing here.
     */
    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (!mHyprYouMode) return;
        TerminalClockWidget clock = mClock;
        if (clock == null || clock.getVisibility() != VISIBLE || clock.getAlpha() <= 0f) return;
        updateHyprYouPillBounds();
        if (mHyprYouPillRect.isEmpty()) return;
        mHyprYouPillPaint.setStyle(Paint.Style.FILL);
        mHyprYouPillPaint.setColor(mHyprYouPillColor);
        mHyprYouPillPaint.setAlpha(Math.round(255f * clock.getAlpha()));
        float radius = Math.min(dp(HYPRYOU_PILL_RADIUS_DP), mHyprYouPillRect.height() / 2f);
        canvas.drawRoundRect(mHyprYouPillRect, radius, radius, mHyprYouPillPaint);
    }

    /** The pill the clock stands in: its bounds grown by the applet padding, air off the slot. */
    private void updateHyprYouPillBounds() {
        int pad = Math.round(dp(HYPRYOU_PILL_PAD_DP));
        int air = Math.round(dp(Math.max(0f, CLOCK_AIR_DP - HYPRYOU_PILL_AIR_DP)));
        float translateX = mClock != null ? mClock.getTranslationX() : 0f;
        float translateY = mClock != null ? mClock.getTranslationY() : 0f;
        mHyprYouPillRect.set(mClockBounds.left - pad + translateX,
            mClockBounds.top + air + translateY,
            mClockBounds.right + pad + translateX,
            mClockBounds.bottom - air + translateY);
        if (mHyprYouPillRect.right <= mHyprYouPillRect.left
            || mHyprYouPillRect.bottom <= mHyprYouPillRect.top) {
            mHyprYouPillRect.setEmpty();
            mHyprYouPillBounds.setEmpty();
            return;
        }
        mHyprYouPillBounds.set((int) Math.floor(mHyprYouPillRect.left),
            (int) Math.floor(mHyprYouPillRect.top),
            (int) Math.ceil(mHyprYouPillRect.right),
            (int) Math.ceil(mHyprYouPillRect.bottom));
    }

    /** The HyprYou pill's bounds, or empty in any other mode; see {@link #onDraw(Canvas)}. */
    @VisibleForTesting
    @NonNull Rect hyprYouPillBounds() {
        if (!mHyprYouMode) return new Rect();
        updateHyprYouPillBounds();
        return new Rect(mHyprYouPillBounds);
    }

    /**
     * The clock's own date hairline stops at its view edges, one gutter short of the pane. These
     * two segments carry it to the slot's edges so the line reads as spanning the whole plane.
     * HyprYou suppresses them: the pill ends the line, and an extension would leak out of it.
     */
    @Override
    protected void dispatchDraw(@NonNull android.graphics.Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mHyprYouMode) return;
        TerminalClockWidget clock = mClock;
        if (clock == null || clock.getVisibility() != VISIBLE || clock.getAlpha() <= 0f) return;
        float ruleY = clock.fullRuleCenterYPx();
        if (ruleY < 0f) return;
        float y = clock.getTop() + clock.getTranslationY() + ruleY;
        float half = clock.fullRuleHalfThicknessPx();
        int color = clock.fullRuleColor();
        mRuleExtensionPaint.setColor(color);
        mRuleExtensionPaint.setAlpha(Math.round(android.graphics.Color.alpha(color)
            * clock.getAlpha()));
        float left = clock.getLeft() + clock.getTranslationX();
        float right = left + clock.getWidth();
        if (left > 0f) canvas.drawRect(0f, y - half, left, y + half, mRuleExtensionPaint);
        if (right < getWidth()) {
            canvas.drawRect(right, y - half, getWidth(), y + half, mRuleExtensionPaint);
        }
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mClock = findViewById(R.id.terminal_clock_widget);
        mNotifications = findViewById(R.id.terminal_pinned_notifications);
        mMedia = findViewById(R.id.terminal_media_widget);
        mIcons = new PinnedNotificationIconCache(getContext());
        if (mNotifications != null) {
            mNotifications.setVisibility(GONE);
            mNotifications.setListener(this::dismissPinned);
            mNotifications.setOpenListener(this::openPinned);
            mNotifications.setMuteListener(this::muteRule);
        }
        if (mMedia != null) mMedia.setVisibility(GONE);
        resolveHyprYouMode();
        applyEffectiveClockAlignment();
        applyFeed(false);
    }

    /**
     * Re-reads the rendering mode where the slot dresses itself, as the clock and the sessions
     * chip do. Resolved at {@link #onFinishInflate}, on attach, on theme and on every alignment
     * pass — the bar re-inks the clock directly on a mode switch, so the alignment pass that
     * follows it is the slot's own chance to catch up. A flip re-applies the clock's alignment
     * and asks for layout, since the pill's tight bounds replace the alone full-run cell.
     *
     * @return whether the mode flipped since it was last resolved.
     */
    private boolean resolveHyprYouMode() {
        boolean hyprYou = HyprYouSurface.isHyprYou(
            TermuxAppSharedPreferences.build(getContext(), false));
        boolean changed = hyprYou != mHyprYouMode;
        mHyprYouMode = hyprYou;
        if (mHyprYouMode) mHyprYouPillColor = M3.surfaceContainer(getContext());
        if (changed) {
            applyEffectiveClockAlignment();
            requestLayout();
            invalidate();
        }
        return changed;
    }

    /**
     * The alignment the widget paints its face at: HyprYou paints left inside its tight cell,
     * and the slot centres the cell — the pill, not the widget, takes the centre line.
     */
    @Nullable private String effectiveClockAlignment() {
        return mHyprYouMode
            ? TermuxPreferenceConstants.TERMUX_APP.TOP_PANE_CLOCK_ALIGNMENT_LEFT
            : mClockAlignment;
    }

    /** Keeps the widget painting where the slot places it, whatever mode resolved last. */
    private void applyEffectiveClockAlignment() {
        if (mClock != null) mClock.setAlignment(effectiveClockAlignment());
    }

    /**
     * The clock alignment decides where the clock stands, alone or beside the media row and the
     * pinned cards; {@link TopPaneSlotRow} says where. In HyprYou the widget's own painting is
     * forced left inside its tight cell and the slot centres the pill — this slot shows only
     * in the expanded bar, where HyprYou carries no place marks to keep clear — and the stored
     * alignment stands again when the mode leaves.
     */
    public void setClockAlignment(@Nullable String alignment) {
        boolean modeChanged = resolveHyprYouMode();
        if (alignment == null ? mClockAlignment == null : alignment.equals(mClockAlignment)) {
            if (modeChanged) applyEffectiveClockAlignment();
            return;
        }
        mClockAlignment = alignment;
        applyEffectiveClockAlignment();
        requestLayout();
    }

    /**
     * The Status bar settings' Media switch. Off, the slot behaves exactly as with nothing
     * playing: the clock alone, or beside the pinned cards.
     */
    public void setMediaEnabled(boolean enabled) {
        if (mMediaEnabled == enabled) return;
        mMediaEnabled = enabled;
        applyFeed(isAttachedToWindow());
    }

    @NonNull
    public TopPaneSlotMode getSlotMode() {
        return mMode;
    }

    /** Told whenever the slot's mode changes: the bar's place icons keep clear of the cards. */
    public void setModeListener(@Nullable Runnable listener) {
        mModeListener = listener;
    }

    /** Told after every layout where the home icon should sit; see {@link HomeAnchorListener}. */
    public void setHomeAnchorListener(@Nullable HomeAnchorListener listener) {
        mHomeAnchorListener = listener;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resolveHyprYouMode();
        TopPaneFeed.addObserver(this);
        applyFeed(false);
        TopPaneFeed.requestMediaResync();
    }

    /**
     * The bar coming back on screen (the launcher started or returned to) has the listener read
     * the media sessions again, so a player whose change was missed shows as soon as the bar does.
     */
    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) TopPaneFeed.requestMediaResync();
    }

    @Override
    protected void onDetachedFromWindow() {
        TopPaneFeed.removeObserver(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onTopPaneFeedChanged() {
        applyFeed(true);
    }

    /** A card's dismissal, after its undo ran out: every notification folded into it goes. */
    private void dismissPinned(@NonNull PinnedNotification notification) {
        TopPaneFeed.dismissPinnedAll(notification.keys, notification.clearOnDismiss);
    }

    /** "Mute this rule": the card's rule stops matching, so the rebuild takes the card away. */
    private void muteRule(@NonNull PinnedNotification notification) {
        TopPaneFeed.muteRule(getContext(), notification.matchedRuleId);
    }

    private void openPinned(@NonNull PinnedNotification notification) {
        TopPaneFeed.openPinned(notification.key);
    }

    private void applyFeed(boolean animate) {
        if (mClock == null) return;
        // Reduced motion: every mode change lands at once, clock form and cards alike.
        if (animate && com.termux.app.ReducedMotion.isEnabled(getContext())) animate = false;
        List<PinnedNotification> pinned = TopPaneFeed.getPinned();
        TopPaneMediaState media = mMediaEnabled ? TopPaneFeed.getMedia() : null;
        TopPaneSlotMode mode = TopPaneSlotMode.derive(pinned.size(), media != null);
        // Every match is handed over: two fill the slot and the rest are a swipe away, so the
        // count here is what matched, not what fits.
        int pinnedCount = mode.showsNotifications() ? pinned.size() : 0;

        // Content is only refreshed while the view is claiming the slot: a view on its way out keeps
        // its last frame so the fade has something to fade.
        if (mNotifications != null && mode.showsNotifications()) {
            mNotifications.setItems(pinned);
            mNotifications.setCompactCard(mode == TopPaneSlotMode.NOTIFICATIONS_AND_MEDIA
                || pinnedCount >= TopPaneSlotMode.VISIBLE_PINNED);
        } else if (mNotifications != null) {
            // The cards are leaving the slot because nothing is pinned any more: an undo whose
            // notification went meanwhile has nothing left to dismiss, so it is dropped.
            mNotifications.dropPendingMissingFrom(pinned);
        }
        if (mMedia != null && mode.showsMedia() && media != null) {
            mMedia.setForm(mode == TopPaneSlotMode.NOTIFICATIONS_AND_MEDIA
                ? MediaWidgetView.Form.STRIP : MediaWidgetView.Form.FULL);
            mMedia.setState(media, mIcons == null ? null : mIcons.get(media.packageName));
        }

        boolean modeChanged = mode != mMode || pinnedCount != mPinnedCount;
        boolean cardsChanged = (mode == TopPaneSlotMode.CLOCK_ONLY) != (mMode == TopPaneSlotMode.CLOCK_ONLY);
        mMode = mode;
        mPinnedCount = pinnedCount;
        if (cardsChanged && mModeListener != null) mModeListener.run();
        applyClockForm(mode.clockForm(pinnedCount), mode != TopPaneSlotMode.CLOCK_ONLY, animate);
        applyChildVisibility(mNotifications, mode.showsNotifications(), animate,
            PINNED_TRANSITION_MS, 0f, 6f);
        applyChildVisibility(mMedia, mode.showsMedia(), animate, MEDIA_TRANSITION_MS, 8f, 0f);
        if (modeChanged) requestLayout();
    }

    /** Re-resolves the clock's colour roles; the bar calls it whenever it re-inks. */
    public void onThemeChanged() {
        resolveHyprYouMode();
        if (mClock != null) mClock.onThemeChanged();
        applyEffectiveClockAlignment();
        invalidate();
    }

    private void applyClockForm(@NonNull TopPaneClockForm form, boolean shared, boolean animate) {
        TerminalClockWidget clock = mClock;
        if (clock == null || (clock.getForm() == form && mClockShared == shared)) return;
        if (mClockFade != null) {
            mClockFade.cancel();
            mClockFade = null;
        }
        if (!animate) {
            clock.setAlpha(1f);
            clock.setForm(form);
            mClockShared = shared;
            requestLayout();
            return;
        }
        // The update listeners keep the slot's hairline extensions tracking the clock's alpha.
        mClockFade = clock.animate().alpha(0f).setDuration(MEDIA_TRANSITION_MS / 2)
            .setInterpolator(INTERPOLATOR)
            .setUpdateListener(animation -> invalidate())
            .withEndAction(() -> {
                clock.setForm(form);
                mClockShared = shared;
                requestLayout();
                mClockFade = clock.animate().alpha(1f).setDuration(MEDIA_TRANSITION_MS / 2)
                    .setInterpolator(INTERPOLATOR)
                    .setUpdateListener(animation -> invalidate());
                mClockFade.start();
            });
        mClockFade.start();
    }

    /**
     * Enter and exit keep the leaving view laid out at its last bounds until the fade finishes, so a
     * mode change never snaps content out from under the animation.
     */
    private void applyChildVisibility(@Nullable View view, boolean visible, boolean animate,
                                      long duration, float slideXDp, float slideYDp) {
        if (view == null) return;
        boolean shown = view.getVisibility() == VISIBLE;
        if (visible == shown && (!visible || view.getAlpha() >= 1f)) {
            if (visible) {
                view.setTranslationX(0f);
                view.setTranslationY(0f);
            }
            return;
        }
        view.animate().cancel();
        if (visible) {
            view.setVisibility(VISIBLE);
            if (!animate) {
                view.setAlpha(1f);
                view.setTranslationX(0f);
                view.setTranslationY(0f);
                return;
            }
            view.setAlpha(0f);
            view.setTranslationX(dp(slideXDp));
            view.setTranslationY(dp(slideYDp));
            view.animate().alpha(1f).translationX(0f).translationY(0f).setDuration(duration)
                .setInterpolator(INTERPOLATOR).start();
            return;
        }
        if (!animate) {
            view.setVisibility(GONE);
            view.setAlpha(1f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            return;
        }
        view.animate().alpha(0f).translationX(dp(slideXDp)).translationY(dp(slideYDp))
            .setDuration(duration).setInterpolator(INTERPOLATOR)
            .withEndAction(() -> {
                view.setVisibility(GONE);
                view.setAlpha(1f);
                view.setTranslationX(0f);
                view.setTranslationY(0f);
            }).start();
    }

    // ---- Layout -----------------------------------------------------------

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        if (mClock == null) return;

        int gutter = Math.round(dp(GUTTER_DP));
        int gap = Math.round(dp(GAP_DP));
        // The bar's home place icon sits beside the clock, whatever the clock's alignment; the
        // clock and everything else lay out after it. The neighbours peek past the edges behind
        // the content and take no room. HyprYou's expanded bar carries no place marks at all,
        // so nothing is kept clear for one: the run starts at the gutter, symmetric with its
        // trailing edge, which is what lets the pill centre on the bar itself. This slot shows
        // only expanded (gone compact), so HyprYou here is always the expanded case.
        int contentStart = mHyprYouMode ? gutter
            : StatusBarLensView.leadingCellWidthPx(getContext());
        int available = Math.max(0, width - gutter - contentStart);

        int clockHeight = height;
        float heightBudget = Math.max(1f, height - 2f * dp(CLOCK_AIR_DP));
        // Where the clock stands, and what is left beside it, follow the alignment in one place.
        // HyprYou centres its pill on the run: the tight fit width the shared path already
        // measures (alone, the full-run cell would stretch the pill across the pane), capped
        // short by the pill padding on both sides so the pill itself ends where the run ends.
        String alignment = effectiveClockAlignment();
        int pillPad = mHyprYouMode ? Math.round(dp(HYPRYOU_PILL_PAD_DP)) : 0;
        TopPaneSlotRow row;
        if (mMode == TopPaneSlotMode.CLOCK_ONLY && !mHyprYouMode) {
            row = TopPaneSlotRow.alone(width, contentStart, gutter, alignment);
            mClock.setFitBudget(row.clockWidth(), heightBudget, mClockShared);
        } else if (mMode == TopPaneSlotMode.CLOCK_ONLY) {
            int cap = Math.max(0, available - 2 * pillPad);
            mClock.setFitBudget(cap, heightBudget, mClockShared);
            int clockWidth = Math.min(cap,
                (int) Math.ceil(mClock.fitWidthPx(cap, heightBudget, mClockShared)));
            row = TopPaneSlotRow.centeredPill(contentStart, width - gutter, gap, clockWidth,
                pillPad, 0);
        } else {
            // The clock scales as one entity to the room it is given: the full band minus the
            // air, and the run the strip or cards beside it leave, which is just over half of
            // the pane at the least.
            int sideMin = Math.round(dp(SIDE_MIN_DP));
            int cap = Math.max(Math.round(available * .55f), available - sideMin - gap);
            cap = Math.max(0, cap - 2 * pillPad);
            mClock.setFitBudget(cap, heightBudget, mClockShared);
            int clockWidth = Math.min(cap,
                (int) Math.ceil(mClock.fitWidthPx(cap, heightBudget, mClockShared)));
            // HyprYou centres the pill on the run, clamped so the side content keeps its least
            // run after it; every other mode stands where it always stood.
            row = mHyprYouMode
                ? TopPaneSlotRow.centeredPill(contentStart, width - gutter, gap, clockWidth,
                    pillPad, sideMin)
                : TopPaneSlotRow.shared(width, contentStart, gutter, gap, clockWidth,
                    alignment);
        }
        mClock.measure(MeasureSpec.makeMeasureSpec(row.clockWidth(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(clockHeight, MeasureSpec.EXACTLY));
        // The pill's left padding stands the clock off the run's start; the pill drawn in
        // onDraw grows back over it by the same amount on each side.
        mClockBounds.set(row.clockStart + pillPad, (height - clockHeight) / 2,
            row.clockEnd + pillPad, (height - clockHeight) / 2 + clockHeight);

        mNotificationBounds.setEmpty();
        mMediaBounds.setEmpty();
        if (mMode == TopPaneSlotMode.CLOCK_ONLY) return;

        // HyprYou's pill stands between the clock and whatever shares the slot: the side
        // content keeps its gap off the pill's trailing edge, not the clock's.
        int contentLeft = row.sideStart + 2 * pillPad;
        int contentRight = row.sideEnd;
        int contentWidth = Math.max(0, contentRight - contentLeft);

        // The column keeps its air off the bar's edge and off the row; see TopPaneSlotBudget.
        TopPaneSlotBudget.Column column = TopPaneSlotBudget.layout(mMode, mPinnedCount, height,
            getResources().getDisplayMetrics().density);
        if (column.cardsHeight > 0) {
            mNotificationBounds.set(contentLeft, column.cardsTop, contentRight,
                column.cardsTop + column.cardsHeight);
        }
        if (column.mediaHeight > 0) {
            int mediaTop = column.mediaTop;
            if (mMode == TopPaneSlotMode.MEDIA) {
                // The art and the transport stand on the digits' line beside a full face, not
                // on the slot's centre, which the date row under the digits pulls lower.
                float band = mClock.fullBandCenterYPx(clockHeight);
                mediaTop = TopPaneSlotBudget.anchoredTop(height, column.mediaHeight,
                    band >= 0f ? mClockBounds.top + band : -1f,
                    getResources().getDisplayMetrics().density);
            }
            mMediaBounds.set(contentLeft, mediaTop, contentRight,
                mediaTop + column.mediaHeight);
        }
        if (contentWidth <= 0) {
            mNotificationBounds.setEmpty();
            mMediaBounds.setEmpty();
            return;
        }
        if (mNotifications != null && !mNotificationBounds.isEmpty()) {
            measureExact(mNotifications, mNotificationBounds);
        }
        if (mMedia != null && !mMediaBounds.isEmpty()) {
            // The slot and the lens span the same bar, so this is the media's distance to the
            // neighbour mark peeking past the bar's end.
            mMedia.setBarEndRoomPx(width - mMediaBounds.right);
            measureExact(mMedia, mMediaBounds);
        }
    }

    private void measureExact(@NonNull View view, @NonNull Rect bounds) {
        view.measure(MeasureSpec.makeMeasureSpec(bounds.width(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(bounds.height(), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (mClock != null) {
            mClock.layout(mClockBounds.left, mClockBounds.top, mClockBounds.right, mClockBounds.bottom);
            if (mHomeAnchorListener != null) {
                // On the time's own line at the digits' height while the clock shows its full
                // face; a compact face beside cards has no band, so the icon centres on it.
                float band = mClock.fullBandCenterYPx();
                float bandHeight = mClock.fullBandHeightPx();
                float centerY = band >= 0f ? mClock.getTop() + band : mClockBounds.exactCenterY();
                float size = bandHeight > 0f ? Math.min(bandHeight, dp(36f)) : dp(28f);
                mHomeAnchorListener.onHomeAnchor(centerY, size);
            }
        }
        if (mNotifications != null && !mNotificationBounds.isEmpty()) {
            mNotifications.layout(mNotificationBounds.left, mNotificationBounds.top,
                mNotificationBounds.right, mNotificationBounds.bottom);
        }
        if (mMedia != null && !mMediaBounds.isEmpty()) {
            mMedia.layout(mMediaBounds.left, mMediaBounds.top, mMediaBounds.right, mMediaBounds.bottom);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
