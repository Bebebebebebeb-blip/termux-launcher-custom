package com.termux.app.statusbar;

import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;

import androidx.test.core.app.ApplicationProvider;

import com.termux.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * HyprYou stands the sessions badge at the centre of the status row: the strip's weightless
 * spacer takes a matching weight beside the window bar's own, and the badge's edge inset goes
 * while centred. Off, the spacer is gone and the badge leads the row again. The stand-ins are
 * fixed-size views, so the geometry on prove is the strip's weighting, nothing about text.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class,
    qualifiers = "w411dp-h918dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlaceContentStripSessionsCenteredTest {

    private static final int STRIP_WIDTH_PX = 1000;
    private static final int STRIP_HEIGHT_PX = 64;

    private Context mContext;
    private PlaceContentStrip mStrip;
    private View mSpacer;
    private View mSessions;
    private View mWindowBar;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();

        mStrip = new PlaceContentStrip(mContext, null);
        mStrip.setPadding(0, 0, 0, 0);

        mSpacer = new View(mContext);
        mSpacer.setId(R.id.terminal_sessions_center_spacer);
        mSpacer.setVisibility(View.GONE);
        mStrip.addView(mSpacer, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, 0f));

        mSessions = new View(mContext);
        mSessions.setId(R.id.terminal_sessions_indicator);
        LinearLayout.LayoutParams sessionsParams = new LinearLayout.LayoutParams(
            STRIP_WIDTH_PX / 10, LinearLayout.LayoutParams.MATCH_PARENT);
        // The badge stands a tenth of the strip wide, kept off its start by the edge inset.
        sessionsParams.setMarginStart(STRIP_WIDTH_PX / 20);
        mStrip.addView(mSessions, sessionsParams);

        mWindowBar = new View(mContext);
        mStrip.addView(mWindowBar, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        layoutStrip();
    }

    @Test
    public void centredSessionsStandsAtTheStripCentre() {
        layoutStrip();
        assertEquals("the badge leads the row past its edge inset",
            STRIP_WIDTH_PX / 20, mSessions.getLeft());
        assertEquals(View.GONE, mSpacer.getVisibility());

        mStrip.setSessionsCentered(true);
        layoutStrip();

        assertTrue(mStrip.isSessionsCentered());
        assertEquals("the spacer joins the row", View.VISIBLE, mSpacer.getVisibility());
        LinearLayout.LayoutParams spacerParams = (LinearLayout.LayoutParams) mSpacer.getLayoutParams();
        assertEquals(1f, spacerParams.weight, 0.01f);
        assertEquals("centring zeroes the badge's start margin",
            0, ((LinearLayout.LayoutParams) mSessions.getLayoutParams()).getMarginStart());
        assertEquals("the badge stands between the spacer and the window bar",
            mSpacer.getRight(), mSessions.getLeft());
        assertEquals("and its centre is the strip's centre",
            STRIP_WIDTH_PX / 2f, mSessions.getLeft() + mSessions.getWidth() / 2f, 1f);
        assertEquals("the window bar keeps the other half",
            mWindowBar.getRight(), STRIP_WIDTH_PX);
    }

    @Test
    public void uncentredSessionsLeadsTheRowAgain() {
        mStrip.setSessionsCentered(true);
        layoutStrip();
        mStrip.setSessionsCentered(false);
        layoutStrip();

        assertFalse(mStrip.isSessionsCentered());
        assertEquals(View.GONE, mSpacer.getVisibility());
        assertEquals(0f,
            ((LinearLayout.LayoutParams) mSpacer.getLayoutParams()).weight, 0.01f);
        assertEquals("the window bar follows the badge immediately",
            mSessions.getRight(), mWindowBar.getLeft());
    }

    @Test
    public void centringIsARowReadingAColumnKeepsTheBadgeAtItsTop() {
        mStrip.setSessionsCentered(true);
        layoutStrip();
        assertEquals(View.VISIBLE, mSpacer.getVisibility());

        mStrip.setVertical(true);
        layoutStrip();
        assertEquals("the spacer leaves a column", View.GONE, mSpacer.getVisibility());

        mStrip.setVertical(false);
        layoutStrip();
        assertEquals("and returns with the row", View.VISIBLE, mSpacer.getVisibility());
        assertEquals(STRIP_WIDTH_PX / 2f, mSessions.getLeft() + mSessions.getWidth() / 2f, 1f);
    }

    private void layoutStrip() {
        mStrip.measure(
            View.MeasureSpec.makeMeasureSpec(STRIP_WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(STRIP_HEIGHT_PX, View.MeasureSpec.EXACTLY));
        mStrip.layout(0, 0, STRIP_WIDTH_PX, STRIP_HEIGHT_PX);
    }
}
