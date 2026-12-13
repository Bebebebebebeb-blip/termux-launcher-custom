package com.termux.app.terminal;

import android.app.Application;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The hint panel's corners, against the terminal corner it hangs inside. The panel never sits
 * flush in that corner — the terminal frame insets it by the margin on every side — so its
 * terminal-side arcs parallel the terminal's own at that inset (the radius less the inset),
 * capped at half its own height, and its leading top corner takes the free radius rather than
 * the square corner that used to show the background's edge against the window.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class,
    qualifiers = "w411dp-h918dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TerminalHintPanelViewDressTest {

    private Context mContext;
    private float mDensity;
    private TerminalHintPanelView mPanel;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mDensity = mContext.getResources().getDisplayMetrics().density;
        mPanel = new TerminalHintPanelView(mContext);
        mPanel.setLayoutParams(TerminalHintPanelView.buildHostLayoutParams());
        // A 12dp frame inset and a 40dp terminal radius: the concentric top arc is 28dp.
        int inset = Math.round(12 * mDensity);
        mPanel.setTerminalFrame(inset, inset, inset, 40 * mDensity);
    }

    @Test
    public void compactStripCornersParallelTheTerminalArcAtItsInset() {
        mPanel.show(content(), false);
        measurePanel(false);

        float[] radii = cornerRadii();
        float free = 8 * mDensity;
        float top = 28 * mDensity;
        assertEquals("the leading top corner is rounded, never the old square edge",
            free, radii[0], 1f);
        assertEquals("the trailing top corner parallels the terminal's arc at the inset",
            top, radii[2], 1f);
        assertEquals("the free corners keep their own radius", free, radii[4], 1f);
        assertEquals(free, radii[6], 1f);
        assertTrue("no corner takes the terminal's radius whole", radii[2] < 40 * mDensity);
    }

    @Test
    public void wideTableMeetsBothTopCornersAtTheSameInsetArc() {
        mPanel.show(content(), true);
        measurePanel(true);

        float[] radii = cornerRadii();
        float top = 28 * mDensity;
        assertEquals(top, radii[0], 1f);
        assertEquals(top, radii[2], 1f);
        assertEquals(8 * mDensity, radii[4], 1f);
        assertEquals(8 * mDensity, radii[6], 1f);
    }

    @Test
    public void topCornersCapAtHalfThePanelHeight() {
        // A squat strip under a very round terminal: half its height is the cap, whatever the
        // inset arc would be — past it a corner stops being a corner and the shape malforms.
        float inset = 12 * mDensity;
        mPanel.setTerminalFrame(Math.round(inset), Math.round(inset), Math.round(inset),
            40 * mDensity);
        View squat = new View(mContext);
        squat.setMinimumWidth(Math.round(120 * mDensity));
        squat.setMinimumHeight(Math.round(20 * mDensity));
        mPanel.show(squat, false);
        // Lay the panel out at an exact squat height (the 20dp content plus its padding, as an
        // AT_MOST pass measures it), then re-dress at that height: a terminal-frame change
        // re-cuts the dress, which is what the size-change re-cut does on device during a real
        // layout pass. The nudged radius keeps the inset arc above the cap so the cap binds.
        int heightPx = Math.round(38 * mDensity);
        mPanel.measure(
            View.MeasureSpec.makeMeasureSpec(Math.round(300 * mDensity), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        mPanel.layout(0, 0, mPanel.getMeasuredWidth(), heightPx);
        mPanel.setTerminalFrame(Math.round(inset), Math.round(inset), Math.round(inset),
            41 * mDensity);

        float[] radii = cornerRadii();
        assertTrue("the panel stands at the squat height it was laid out at",
            mPanel.getHeight() == heightPx);
        assertEquals("the top arc stops at half the panel's height",
            heightPx / 2f, radii[2], 1f);
        assertTrue(radii[0] > 0f);
    }

    @Test
    public void surfaceTopRadiusFloorsAtFreeAndCapsAtHalfHeight() {
        float density = mDensity;
        assertEquals(4 * density,
            TerminalHintSurface.topCornerRadiusPx(0f, Math.round(12 * density), 4 * density, 0),
            0.01f);
        assertEquals(40 * density - Math.round(12 * density),
            TerminalHintSurface.topCornerRadiusPx(40 * density, Math.round(12 * density),
                8 * density, 0),
            0.01f);
        assertEquals(10f,
            TerminalHintSurface.topCornerRadiusPx(40 * density, Math.round(12 * density),
                8 * density, 20),
            0.01f);
    }

    private View content() {
        View content = new View(mContext);
        content.setMinimumWidth(Math.round(200 * mDensity));
        content.setMinimumHeight(Math.round(100 * mDensity));
        return content;
    }

    private void measurePanel(boolean wide) {
        int widthSpec = View.MeasureSpec.makeMeasureSpec(
            Math.round(1000 * mDensity), wide
                ? View.MeasureSpec.EXACTLY : View.MeasureSpec.AT_MOST);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(
            Math.round(400 * mDensity), View.MeasureSpec.AT_MOST);
        mPanel.measure(widthSpec, heightSpec);
        mPanel.layout(0, 0, mPanel.getMeasuredWidth(), mPanel.getMeasuredHeight());
    }

    private float[] cornerRadii() {
        assertTrue(mPanel.getBackground() instanceof GradientDrawable);
        float[] radii = ((GradientDrawable) mPanel.getBackground()).getCornerRadii();
        assertNotNull(radii);
        assertEquals(8, radii.length);
        return radii;
    }
}
