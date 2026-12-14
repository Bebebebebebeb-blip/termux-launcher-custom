package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

import com.termux.view.TerminalView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * The pane's content sits the same distance off every edge of its frame: the arc's clearance on
 * all four sides for any content, and for a terminal the top's margin makes up only what the
 * renderer's own headroom above the first row has not already paid — so the first cell is as far
 * off the top as the last row's cells are off the bottom, in normal and minimal mode alike (the
 * frame does not know which it is in, which is the point).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.P})
public class PaneContentFramePaddingTest {

    private static final int FRAME_WIDTH = 600;
    private static final int FRAME_HEIGHT = 900;
    private static final float RADIUS_PX = 30f;

    private static PaneContentFrame frameAround(View content) {
        Context context = RuntimeEnvironment.getApplication();
        PaneContentFrame frame = new PaneContentFrame(context);
        frame.addView(content, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setPaneContent(content);
        frame.setPaneShape(RADIUS_PX, true);
        frame.measure(View.MeasureSpec.makeMeasureSpec(FRAME_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        return frame;
    }

    @Test
    public void plainContentSitsTheArcsClearanceOffEveryEdge() {
        View content = new View(RuntimeEnvironment.getApplication());
        PaneContentFrame frame = frameAround(content);
        int inset = PaneShape.contentInsetForBounds(RADIUS_PX, FRAME_WIDTH, FRAME_HEIGHT);
        assertTrue(inset > 0);
        assertEquals(inset, content.getLeft());
        assertEquals(inset, content.getTop());
        assertEquals(inset, FRAME_WIDTH - content.getRight());
        assertEquals(inset, FRAME_HEIGHT - content.getBottom());
    }

    @Test
    public void aTerminalsFirstCellSitsAsFarOffTheTopAsItsLastRowOffTheBottom() {
        TerminalView terminal = new TerminalView(RuntimeEnvironment.getApplication(), null);
        terminal.setTextSize(30);
        PaneContentFrame frame = frameAround(terminal);
        int inset = PaneShape.contentInsetForBounds(RADIUS_PX, FRAME_WIDTH, FRAME_HEIGHT);
        int headroom = terminal.getFirstRowTopPx();
        assertEquals(inset, terminal.getLeft());
        assertEquals(inset, FRAME_WIDTH - terminal.getRight());
        assertEquals(inset, FRAME_HEIGHT - terminal.getBottom());
        // The top margin plus the renderer's own headroom is the same band as the other edges.
        assertEquals(inset, terminal.getTop() + Math.min(headroom, inset));
        assertTrue("the top margin never exceeds the sides", terminal.getTop() <= inset);
    }

    /**
     * The terminal is held to the rim-inner arc even when no padding-fill band is painted
     * (padding fill off, or a plain shell's transparent edges): its own square background
     * corners — the top one above all, where the margin is the short one — used to reach
     * past the rim arc unclipped, the same square corner one layer above the backdrop.
     * Native graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void theTerminalIsClippedToTheArcEvenWithNoBandPainted() {
        Context context = RuntimeEnvironment.getApplication();
        TerminalView terminal = new TerminalView(context, null);
        terminal.setTextSize(30);
        terminal.setPaddingFillEnabled(false);
        terminal.setBackgroundColor(0xFFFF0000);
        PaneContentFrame frame = new PaneContentFrame(context);
        frame.addView(terminal, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setPaneContent(terminal);
        // A tiling pane's frame: shaped, but it does not clip to its outline.
        frame.setPaneShape(RADIUS_PX, false);
        frame.measure(View.MeasureSpec.makeMeasureSpec(FRAME_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);

        Bitmap drawn = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(drawn));
        // The terminal's own top-left square corner lies outside the rim-inner arc (the arc
        // centre is one radius in from both edges; the corner sits the margin in from the
        // left and less than that from the top): clipped, nothing of it is drawn there.
        assertEquals("the terminal's top-left corner is cut at the arc", 0,
            android.graphics.Color.alpha(drawn.getPixel(terminal.getLeft(), terminal.getTop())));
        assertEquals("the terminal's top-right corner is cut at the arc", 0,
            android.graphics.Color.alpha(
                drawn.getPixel(terminal.getRight() - 1, terminal.getTop())));
        // The bottom margin is the full arc clearance (only the top's is short, by the
        // renderer's headroom), so the terminal's bottom corners land on the rim-inner
        // arc itself — (9, 890) here is ~29px from the arc centre (30, 870), inside the
        // 30px radius — and are painted, not cut: nothing of the terminal pokes past
        // the arc down there, and the clip must not eat a corner that lands on it.
        assertEquals("the terminal's bottom-left corner lands on the arc and is painted",
            0xFFFF0000, drawn.getPixel(terminal.getLeft(), terminal.getBottom() - 1));
        assertEquals("the terminal's bottom-right corner lands on the arc and is painted",
            0xFFFF0000, drawn.getPixel(terminal.getRight() - 1, terminal.getBottom() - 1));
        assertEquals("the terminal's middle is painted", 0xFFFF0000,
            drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2));
    }
}
