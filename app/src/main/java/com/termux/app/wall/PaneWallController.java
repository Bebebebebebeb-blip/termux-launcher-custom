package com.termux.app.wall;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.terminal.PaneSurfaceStyle;

/**
 * Owns the pane wall: which places this install has, which one is showing, and every way in and
 * out of them. The activity hands it the layout and the three answers it cannot work out for
 * itself; nothing else needs to know the wall exists.
 */
public final class PaneWallController implements PaneWallLayout.Listener {

    /** What the wall asks the activity. */
    public interface Host {
        /** Honour the system's reduce-motion setting for the page slide. */
        boolean reducedMotion();
        /** The terminal-only use case: no home surfaces, so no Widgets page. */
        boolean isTerminalOnly();
        /** The widgets feature is switched on. */
        boolean isWidgetsEnabled();
        /** The embedded display is built into this edition and switched on. */
        boolean isDisplayEnabled();
        /** A page came to rest on screen. */
        default void onWallPageSettled(@NonNull PaneWallPage page) { }
        /** The wall committed to a different page, before the slide finishes. */
        default void onWallPageChanged(@NonNull PaneWallPage page) { }
        /** The wall moved: signed distance from the current page's rest, for the place switch. */
        default void onWallOffsetChanged(float offsetPx) { }
        /** The Terminal page just went fully off screen, or just came back; see
         *  {@link PaneWallLayout.Listener#onTerminalOffScreenChanged}. */
        default void onTerminalOffScreenChanged(boolean offScreen) { }
        /**
         * How much of the pages' outlines the slide leaves showing changed
         * ({@link PaneWallPolicy#outlineAlpha}). The wall's own pages take it themselves; the
         * terminal's panes draw their rims through their controller, which the host owns.
         */
        default void onWallOutlineAlphaChanged(float alpha) { }
        /**
         * Whether the pages a border drag pulls tip like planks ({@link PlankTilt}): Fancier
         * Glass on, with the phone animating. Asked as the drag claims the finger.
         */
        default boolean isPlankTiltEnabled() { return false; }
        /**
         * A vertical swipe off the page's bottom border asked for the keyboard: {@code open} up,
         * closed down. On every place and in every mode, and it turns a keyboard switched off
         * back on, as the keyboard key does: it is the one way back that is always there. Only
         * for a swipe the keyboard could not follow ({@link #onKeyboardRevealBegin}).
         */
        default void onBorderKeyboardSwipe(boolean open) { }
        /**
         * The keyboard swipe was claimed, going up ({@code opening}) or down, and the keyboard is
         * to follow the finger: the keyboard's height in px the finger drives it over, or 0 where
         * it cannot follow, and the swipe then asks through {@link #onBorderKeyboardSwipe} on
         * release. See {@link PaneWallLayout.Listener#onKeyboardRevealBegin}.
         */
        default int onKeyboardRevealBegin(boolean opening) { return 0; }
        /** How much of the keyboard a swipe it follows shows this frame, 0 down to 1 up. */
        default void onKeyboardRevealProgress(float reveal) { }
        /** The keyboard a swipe carried came to rest, up ({@code open}) or down. */
        default void onKeyboardRevealEnd(boolean open) { }
        /**
         * Whether a vertical swipe off the page's top border drives the status bar's fold: where
         * the bar stands along the top, can unfold, and is not put away. Asked on every frame the
         * wall draws its grabbers; see {@link PaneWallLayout.Listener#isBorderStatusSwipeEnabled}.
         */
        default boolean isBorderStatusSwipeEnabled() { return false; }
        /**
         * A swipe off the top border asked for the bar unfolded ({@code expand}) or folded, for a
         * swipe the fold did not follow ({@link #onStatusFoldBegin} answered 0, or reduced motion).
         */
        default void onBorderStatusSwipe(boolean expand) { }
        /**
         * The status bar swipe was claimed, going down ({@code expanding}) or up: the fold's whole
         * way in px for the finger to drive, or 0 where it cannot follow. See
         * {@link PaneWallLayout.Listener#onStatusFoldBegin}.
         */
        default int onStatusFoldBegin(boolean expanding) { return 0; }
        /** The finger has the bar {@code towardOpenPx} from the form it had, positive opening. */
        default void onStatusFoldProgress(float towardOpenPx) { }
        /** The fold's finger let go or lost it: land the bar unfolded ({@code expanded}) or folded. */
        default void onStatusFoldEnd(boolean expanded, float towardOpenVelocityPxPerSec) { }
        /**
         * A page sunk under a held border ({@link PageSink}) is drawn at {@code scale} about its
         * centre; 1 once it is back up. The terminal's frame line is drawn outside its page and
         * has to follow by hand.
         */
        default void onPageSinkChanged(@NonNull PaneWallPage page, float scale) { }
        /**
         * A page tipped, or its dim changed, on a frame the wall did not otherwise report; see
         * {@link PaneWallLayout.Listener#onPagePoseChanged}. The wall's own pages have re-aimed
         * their glass already; the terminal's slabs are the host's.
         */
        default void onPagePoseChanged() { }
        /**
         * The Widgets page moved or resized while the live video plays through its slab (the
         * keyboard, a place resize): the host re-dresses the wallpaper backdrop, whose
         * dim-only layer leaves the page's rect undimmed while the video plays (see
         * {@link PaneWallController#liveVideoRect(@NonNull Rect)}). Fires only while the
         * passthrough stands; a slide reaches the same place through the wall's offset,
         * which re-dresses the panes' holes already.
         */
        default void onLiveVideoPageLayoutChanged() { }
    }

    /** Saved-instance-state key for the page the wall is showing. */
    public static final String ARG_PAGE = "pane_wall_page";

    @NonNull private final PaneWallLayout mWall;
    @NonNull private final Host mHost;
    @Nullable private WidgetPaneFrame mWidgetsPage;
    @Nullable private com.termux.app.x11.X11PaneFrame mDisplayPage;
    @Nullable private PaneSurfaceStyle mStyle;
    /**
     * Whether the live wallpaper video currently shows through the Widgets page's slab.
     * Remembered here so a page built while the video runs comes up in the same mode, as
     * the terminal controller remembers it for its panes; pushed to the page at the same
     * moments the activity pushes it there.
     */
    private boolean mLiveVideoPassthrough;
    /** How much of the pages' outlines the last frame left showing; 1 at rest. */
    private float mOutlineAlpha = 1f;

    public PaneWallController(@NonNull PaneWallLayout wall, @NonNull Host host) {
        mWall = wall;
        mHost = host;
        mWall.setListener(this);
        mWall.setReducedMotion(host.reducedMotion());
        refreshPages();
    }

    @NonNull
    public PaneWallLayout wall() {
        return mWall;
    }

    /** The terminal's pane host is the wall's middle page. */
    public void attachTerminalPage(@NonNull View paneHost) {
        mWall.setPageView(PaneWallPage.TERMINAL, paneHost);
    }

    /** Re-read the preferences that decide which places exist. */
    public void refreshPages() {
        mWall.setReducedMotion(mHost.reducedMotion());
        mWall.setPages(PaneWallPolicy.availablePages(mHost.isTerminalOnly(),
            mHost.isWidgetsEnabled(), mHost.isDisplayEnabled()));
        // Terminal-only has no home surfaces at all — no desktop behind free windows either,
        // the fallback free windows keep everywhere else: wallpaper only, and no Widgets page
        // is ever built for it. A pin left standing from before the switch comes off here.
        if (mHost.isTerminalOnly()) mWall.setDesktopPinned(false);
        // A place coming or going can end a pin (no Widgets page, no desktop): the page's
        // slab follows the pin that is actually in force now — and the video's passthrough
        // with it, both restated because a place dressed while either stood must agree.
        if (mWidgetsPage != null) {
            mWidgetsPage.setBackdropUndimmed(mWall.isDesktopPinned());
            mWidgetsPage.setVideoPassthrough(mLiveVideoPassthrough);
        }
    }

    /**
     * Stand the Widgets page behind the terminal as the free windows' desktop, or take it
     * back off. Only in force with a Widgets page built and on the wall; without one there
     * is no desktop to show and this answers false — free windows then keep the look they
     * have today. The page need not be one of the wall's places: with the Widgets place
     * switched off the page is still built (lazily, by the activity) to stand as the desktop
     * only, never paged to. Terminal-only is the one refusal: no home surfaces, so no
     * desktop and no page built for one. While pinned the page's slab carries no Pane dim
     * (see {@link WidgetPaneFrame#setBackdropUndimmed}); the floating panes' own slabs are
     * dressed by the terminal controller and keep theirs.
     *
     * @return whether the desktop is pinned now
     */
    public boolean setDesktopPinned(boolean pinned) {
        boolean effective = pinned && hasWidgetsPage() && !mHost.isTerminalOnly();
        boolean pinnedNow = mWall.setDesktopPinned(effective);
        if (mWidgetsPage != null) {
            mWidgetsPage.setBackdropUndimmed(pinnedNow);
            // The pin decides the veil over what shows through the slab (none while
            // pinned, the shipped dim as a place); the video's passthrough itself stands
            // either way, restated so the slab agrees with the pin it is dressed under.
            mWidgetsPage.setVideoPassthrough(mLiveVideoPassthrough);
        }
        return pinnedNow;
    }

    /**
     * The live wallpaper started or stopped: the Widgets page's slab flips between its
     * frosted poster and letting the video through, as the terminal panes' slabs do
     * ({@link com.termux.app.terminal.TerminalPaneController#setLiveVideoPassthrough}).
     * A page built later reads the remembered flag in {@link #attachWidgetsPage}. The
     * veil over the video stays the page's own dim: the shipped wall-page default while
     * the page is a place, none while it stands pinned as the free windows' desktop.
     * The pin changes only that veil; the frost stands down here for the video alone,
     * so a still wallpaper's pinned desktop keeps its frosted slab exactly as it did.
     *
     * <p>Restated unconditionally, never short-circuited on the remembered flag: this runs at
     * the head of every backdrop pass, and a slab re-dressed or re-shown since the last one
     * (a look switch dressing the page, a slab coming back from {@code GONE}) must agree with
     * the video even when the flag itself never moved. The slab's own setter is a cheap compare,
     * so a repeat costs nothing and a still wallpaper is untouched.
     */
    public void setLiveVideoPassthrough(boolean passthrough) {
        mLiveVideoPassthrough = passthrough;
        if (mWidgetsPage != null) mWidgetsPage.setVideoPassthrough(passthrough);
    }

    /**
     * The Widgets page's rect in the wallpaper backdrop's dim-only layer while the video
     * plays through its slab: the whole frame, the page being a place of its own. As a
     * place (or sliding in) the wall dim is left out from under the slab and stands only
     * in the margins around the frame; pinned behind the free windows the wall's ground
     * carries no dim at all, so the hole changes nothing there — the desktop shows
     * through the slab at its tint alone, as the panes' desktop passthrough already
     * leaves it.
     *
     * @return true when {@code out} was filled
     */
    public boolean liveVideoRect(@NonNull Rect out) {
        return mWidgetsPage != null && mWidgetsPage.liveVideoRect(out);
    }

    /** Whether the Widgets page stands pinned behind the terminal now. */
    public boolean isDesktopPinned() {
        return mWall.isDesktopPinned();
    }

    /** Build the wall's Widgets page: the app-widget grid, dressed as a pane. */
    @Nullable
    public WidgetPaneFrame attachWidgetsPage(@NonNull LayoutInflater inflater) {
        if (mWidgetsPage != null) return mWidgetsPage;
        WidgetPaneFrame frame = (WidgetPaneFrame) inflater.inflate(
            com.termux.R.layout.view_widget_pane, mWall, false);
        mWall.addView(frame, 0);
        mWidgetsPage = frame;
        mWall.setPageView(PaneWallPage.WIDGETS, frame);
        frame.setVideoPassthrough(mLiveVideoPassthrough);
        // The keyboard and a place resize move this page by laying it out again; while
        // the video plays through its slab, the backdrop's undimmed hole moves with it
        // (a slide, which only translates, is caught by the wall's offset pass).
        frame.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((l != ol || t != ot || r != or || b != ob) && mLiveVideoPassthrough)
                mHost.onLiveVideoPageLayoutChanged();
        });
        applyStyle(mStyle);
        return frame;
    }

    @Nullable
    public WidgetPaneFrame widgetsPage() {
        return mWidgetsPage;
    }

    /** True once the widget grid has been moved onto the wall. */
    public boolean hasWidgetsPage() {
        return mWidgetsPage != null;
    }

    /**
     * Put the embedded display on the wall as its Display page. Inflated here rather than in the
     * layout file so an install that never turns the display on never builds its surface.
     */
    @Nullable
    public com.termux.app.x11.X11PaneFrame attachDisplayPage(@NonNull LayoutInflater inflater) {
        if (mDisplayPage != null) return mDisplayPage;
        com.termux.app.x11.X11PaneFrame frame = (com.termux.app.x11.X11PaneFrame) inflater.inflate(
            com.termux.R.layout.view_x11_pane, mWall, false);
        mWall.addView(frame);
        mDisplayPage = frame;
        mWall.setPageView(PaneWallPage.DISPLAY, frame);
        applyStyle(mStyle);
        return frame;
    }

    @Nullable
    public com.termux.app.x11.X11PaneFrame displayPage() {
        return mDisplayPage;
    }

    /**
     * Take the Display place off the wall: the page's view goes, and the X view's native context
     * goes with it when the view leaves the window. The wall is told about its places first, so
     * one resting on the Display page hands over to the terminal while the page is still there.
     */
    public void detachDisplayPage() {
        com.termux.app.x11.X11PaneFrame page = mDisplayPage;
        if (page == null) return;
        mDisplayPage = null;
        refreshPages();
        mWall.setPageView(PaneWallPage.DISPLAY, null);
        mWall.removeView(page);
    }

    /**
     * Dress every non-terminal page from the surface style. The terminal pages dress themselves
     * through {@code TerminalPaneController}; this is the same pass for the rest of the wall, and
     * it runs on the same triggers — a wallpaper change, a blur change, an editor slider tick.
     *
     * <p>A dress can show or hide the Widgets slab without laying the page out — a look switch
     * bringing glass back over a playing video is the standing example — so while the
     * passthrough stands the host is told afterwards, exactly as
     * {@code TerminalPaneController.applyPaneGlass} tells it, and the backdrop's dim-only hole
     * is re-cut around the slab as dressed now. The backdrop pass that ran before this dress
     * cut its holes around the slab as it stood then; without this the hole lags the dress.
     * Silent while no video stands, so a still wallpaper pays nothing for the hook.
     */
    public void applyStyle(@Nullable PaneSurfaceStyle style) {
        mStyle = style;
        // The grabber wears the rims' accent; a re-dress is where a scheme change arrives.
        mWall.refreshGrabberColor();
        if (mWidgetsPage != null) mWidgetsPage.applyStyle(style);
        if (mDisplayPage != null) mDisplayPage.applyStyle(style);
        if (mLiveVideoPassthrough && mWidgetsPage != null)
            mHost.onLiveVideoPageLayoutChanged();
    }

    /** The places this install has, in spatial order. */
    @NonNull
    public java.util.List<PaneWallPage> pages() {
        return mWall.pages();
    }

    @NonNull
    public PaneWallPage currentPage() {
        return mWall.currentPage();
    }

    public boolean isTerminalShowing() {
        return !mWall.isMoving() && terminalHasPixels();
    }

    /**
     * Whether any part of the terminal place can be on screen: it is the page at rest, or the wall
     * is moving and the terminal may be sliding into or out of the frame.
     *
     * <p>Not the negation of {@link #isTerminalShowing()}. That one asks whether the terminal is
     * the place the user is on; this one asks whether its pixels can be seen. A drag towards the
     * terminal shows it long before the wall commits to it, so anything that stops painting while
     * the terminal is away has to start again the moment the wall moves at all.
     */
    public boolean isTerminalOnScreen() {
        return mWall.isMoving() || terminalHasPixels();
    }

    private boolean mDisagreementLogged;

    /**
     * Whether the terminal page has pixels on screen, asked of the page view. The wall's record
     * of its current page is what it means to show; the pixels are what it shows. They part when a
     * slide is cut short, and that is logged once per episode so the path that cut it can be found.
     */
    private boolean terminalHasPixels() {
        boolean pixels = mWall.isPageOnScreen(PaneWallPage.TERMINAL);
        boolean record = mWall.currentPage() == PaneWallPage.TERMINAL;
        if (mWall.isMoving() || pixels == record) {
            mDisagreementLogged = false;
        } else if (!mDisagreementLogged) {
            mDisagreementLogged = true;
            android.util.Log.w("TermuxWall", "record and pixels disagree: " + describeState());
        }
        return pixels;
    }

    /** The wall's state in one line, for the log. */
    @NonNull
    public String describeState() {
        View terminal = mWall.pageView(PaneWallPage.TERMINAL);
        return "page=" + mWall.currentPage() + " moving=" + mWall.isMoving()
            + " dragging=" + mWall.isDragging() + " offset=" + mWall.offsetPx()
            + " width=" + mWall.getWidth()
            + " terminalX=" + (terminal == null ? "none" : String.valueOf(terminal.getTranslationX()))
            + " terminalVisibility=" + (terminal == null ? "none" : String.valueOf(terminal.getVisibility()));
    }

    /** The terminal page slides in from {@code fromPx} beside its place; see PaneWallLayout#nudgePage. */
    public void nudgeTerminalPage(float fromPx, long durationMs,
                                  @Nullable android.view.animation.Interpolator interpolator,
                                  @Nullable Runnable onEnd) {
        mWall.nudgePage(PaneWallPage.TERMINAL, fromPx, durationMs, interpolator, onEnd);
    }

    /** Navigate by the {@code page=} argument of {@code wall.go}: a name, or left/right. */
    public boolean goTo(@Nullable String name) {
        PaneWallPage page = PaneWallPolicy.parsePage(mWall.pages(), mWall.currentPage(), name);
        return page != null && mWall.goTo(page, true);
    }

    public boolean goTo(@NonNull PaneWallPage page, boolean animate) {
        return mWall.goTo(page, animate);
    }

    /**
     * Back to the terminal, without animation where the caller is already changing everything —
     * the Home key, and entering the surface editor.
     */
    public void returnToTerminal(boolean animate) {
        mWall.goTo(PaneWallPolicy.homePage(), animate);
    }

    /** Hold the wall still while another surface owns the gesture. */
    public void setGesturesEnabled(boolean enabled) {
        mWall.setGesturesEnabled(enabled);
    }

    // ---- Saved state -----------------------------------------------------------------------

    /**
     * Activity recreation (rotation, theme) keeps the page. Process death does not: a cold start
     * is always the terminal, because that is the home screen.
     */
    public void onSaveInstanceState(@NonNull Bundle state) {
        state.putString(ARG_PAGE, mWall.currentPage().name());
    }

    public void restoreInstanceState(@Nullable Bundle state) {
        if (state == null) return;
        String name = state.getString(ARG_PAGE);
        if (name == null) return;
        try {
            mWall.goTo(PaneWallPage.valueOf(name), false);
        } catch (IllegalArgumentException ignored) {
            // A page that no longer exists leaves the wall on the terminal.
        }
    }

    // ---- PaneWallLayout.Listener -----------------------------------------------------------

    @Override
    public void onWallPageChanged(@NonNull PaneWallPage page) {
        mHost.onWallPageChanged(page);
    }

    @Override
    public void onWallPageSettled(@NonNull PaneWallPage page) {
        mHost.onWallPageSettled(page);
    }

    @Override
    public void onWallOffsetChanged(float offsetPx) {
        reaimPages();
        syncOutlineAlpha(offsetPx);
        mHost.onWallOffsetChanged(offsetPx);
    }

    /**
     * The pages' outlines fade out over the first stretch of a slide and back in over the last,
     * so one edge shows while two pages share the screen. Written only when the number moves,
     * which is a few frames at either end; a page pressed into a line's outer edge keeps its
     * outline, since it is alone on screen.
     */
    private void syncOutlineAlpha(float offsetPx) {
        float alpha = PaneWallPolicy.blendsPlaces(mWall.pages(), mWall.currentPage(), offsetPx)
            ? PaneWallPolicy.outlineAlpha(offsetPx, mWall.getWidth()) : 1f;
        if (alpha == mOutlineAlpha) return;
        mOutlineAlpha = alpha;
        if (mWidgetsPage != null) mWidgetsPage.setOutlineTravelAlpha(alpha);
        if (mDisplayPage != null) mDisplayPage.setOutlineTravelAlpha(alpha);
        mHost.onWallOutlineAlphaChanged(alpha);
    }

    @Override
    public void onTerminalOffScreenChanged(boolean offScreen) {
        mHost.onTerminalOffScreenChanged(offScreen);
    }

    @Override
    public boolean isBorderKeyboardSwipeEnabled() {
        return true;
    }

    @Override
    public void onBorderKeyboardSwipe(boolean open) {
        mHost.onBorderKeyboardSwipe(open);
    }

    @Override
    public int onKeyboardRevealBegin(boolean opening) {
        return mHost.onKeyboardRevealBegin(opening);
    }

    @Override
    public void onKeyboardRevealProgress(float reveal) {
        mHost.onKeyboardRevealProgress(reveal);
    }

    @Override
    public void onKeyboardRevealEnd(boolean open) {
        mHost.onKeyboardRevealEnd(open);
    }

    @Override
    public boolean isBorderStatusSwipeEnabled() {
        return mHost.isBorderStatusSwipeEnabled();
    }

    @Override
    public void onBorderStatusSwipe(boolean expand) {
        mHost.onBorderStatusSwipe(expand);
    }

    @Override
    public int onStatusFoldBegin(boolean expanding) {
        return mHost.onStatusFoldBegin(expanding);
    }

    @Override
    public void onStatusFoldProgress(float towardOpenPx) {
        mHost.onStatusFoldProgress(towardOpenPx);
    }

    @Override
    public void onStatusFoldEnd(boolean expanded, float towardOpenVelocityPxPerSec) {
        mHost.onStatusFoldEnd(expanded, towardOpenVelocityPxPerSec);
    }

    @Override
    public void onPageSinkChanged(@NonNull PaneWallPage page, float scale) {
        reaimPages();
        mHost.onPageSinkChanged(page, scale);
    }

    @Override
    public void onPagePoseChanged() {
        reaimPages();
        mHost.onPagePoseChanged();
    }

    /**
     * The pages' glass is aimed at the wallpaper in screen space, past the transforms the wall
     * puts on its pages — the slide, the sink, the plank's tilt — and a transform never redraws
     * a child: each page re-aims its slab for this frame. Only on the frames the wall moves.
     */
    private void reaimPages() {
        if (mWidgetsPage != null) mWidgetsPage.onWallMoved();
        if (mDisplayPage != null) mDisplayPage.onWallMoved();
    }

    @Override
    public boolean isPlankTiltEnabled(@NonNull PaneWallPage page) {
        // Every place, the Display too: its picture is a SurfaceView a rotation leaves flat, so the
        // wall tips it only while a still copy stands in for the surface (SurfacePage), and slides
        // it flat until then.
        return mHost.isPlankTiltEnabled();
    }
}
