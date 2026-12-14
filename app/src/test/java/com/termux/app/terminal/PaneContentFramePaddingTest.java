package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalOutput;
import com.termux.view.TerminalView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.nio.charset.StandardCharsets;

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
        // The bottom corners are cut too: (9, 890) is ~29px from the pane's arc centre
        // (30, 870), inside the 30px rim radius but outside the concentric content arc
        // (radius 30 - 9 = 21 about the same centre) that the grid now ends at — the
        // layout's clearance puts the corner cell on the outline's arc, not inside the
        // content arc, and leaving it standing was the square inner edge the frost band
        // around the terminal wore in tiling.
        assertEquals("the terminal's bottom-left corner is cut at the content arc", 0,
            android.graphics.Color.alpha(
                drawn.getPixel(terminal.getLeft(), terminal.getBottom() - 1)));
        assertEquals("the terminal's bottom-right corner is cut at the content arc", 0,
            android.graphics.Color.alpha(
                drawn.getPixel(terminal.getRight() - 1, terminal.getBottom() - 1)));
        assertEquals("the terminal's middle is painted", 0xFFFF0000,
            drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2));
    }

    /**
     * The full tiling stack: a glass backdrop dressed through {@link PaneGlass#apply} before
     * layout, then a terminal whose cells carry their own red background. The grid's corner
     * cells sit the arc's clearance in from the frame's edges, which lands them inside the
     * rim-inner arc but outside the concentric arc through the content box's own corner — so
     * the rim clip alone left their square corners standing in the frost band around the
     * terminal, the visible square corners in HyprYou tiling. The cells must end at the
     * content arc, with the backdrop's green showing in the cut triangles. Native graphics:
     * the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void theGridsCornerCellsEndAtTheContentArcNotTheRimArc() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Bitmap poster = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        Paint green = new Paint();
        green.setColor(0xFF00FF00);
        new Canvas(poster).drawRect(0, 0, FRAME_WIDTH, FRAME_HEIGHT, green);
        PaneSurfaceStyle style = new PaneSurfaceStyle() {
            @Override public boolean isPaneGlassActive() { return true; }
            @Override public Bitmap paneGlassBlurFrame() { return poster; }
            @Override public Rect paneGlassBlurFrameRect() {
                return new Rect(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
            }
            @Override public ColorFilter paneGlassFrostFilter() { return null; }
            @Override public int paneGlassTintColor() { return android.graphics.Color.TRANSPARENT; }
            @Override public Drawable paneGlassGrainLayer() { return null; }
            @Override public int paneGlassGrainStrength() { return 0; }
            @Override public float paneGlassCornerRadiusPx() { return RADIUS_PX; }
            @Override public int paneGapDp() { return 10; }
        };

        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        PaneContentFrame frame = new PaneContentFrame(activity);
        frame.setClipChildren(false);
        PaneGlassBackdropView backdrop = new PaneGlassBackdropView(activity);
        TerminalView terminal = new TerminalView(activity, null);
        terminal.setTextSize(18);
        terminal.setPaddingFillEnabled(false);
        terminal.setTerminalSizeUpdatesPaused(true);
        frame.addView(backdrop);
        frame.addView(terminal, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setPaneContent(terminal);
        root.addView(frame);
        // Dressed now — inflated, never laid out — exactly as a real pane is.
        assertEquals(0, frame.getWidth());
        assertTrue(PaneGlass.apply(style, frame, backdrop, RADIUS_PX, true));
        // A tiling pane's frame: shaped, but it does not clip to its outline.
        frame.setPaneShape(RADIUS_PX, false);
        frame.measure(View.MeasureSpec.makeMeasureSpec(FRAME_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        backdrop.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);

        // Every cell carries its own background, as a full-screen program's would: the grid is
        // larger than the view, so no centring slack intervenes between the cells and the
        // frame-held margins.
        TerminalEmulator emulator = new TerminalEmulator(new TerminalOutput() {
            @Override public void write(byte[] data, int offset, int count) { }
            @Override public void titleChanged(String oldTitle, String newTitle) { }
            @Override public void onCopyTextToClipboard(String text) { }
            @Override public void onPasteTextFromClipboard() { }
            @Override public void onBell() { }
            @Override public void onColorsChanged() { }
        }, false, 80, 80, 10, 20, 200, null);
        StringBuilder red = new StringBuilder();
        for (int row = 0; row < 80; row++) {
            red.append("\u001b[41m");
            for (int c = 0; c < 80; c++) red.append(' ');
            if (row < 79) red.append("\r\n");
        }
        byte[] bytes = red.toString().getBytes(StandardCharsets.UTF_8);
        emulator.append(bytes, bytes.length);
        terminal.setEmulatorForTest(emulator);

        Bitmap drawn = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(drawn));

        int gridLeft = terminal.getLeft() + Math.round(terminal.getHorizontalContentOffset());
        int firstRowTop = terminal.getTop() + Math.round(terminal.getPaddingRowTop(0));
        // The first cell's own top-left corner: inside the rim-inner arc, outside the
        // concentric content arc. The backdrop shows there, not the cell's red.
        assertEquals("the first cell's corner ends at the content arc", 0xFF00FF00,
            drawn.getPixel(gridLeft, firstRowTop));
        // The last row's bottom-left corner against the view's bottom edge, where the grid
        // runs past the view: the cell background ends at the content arc there too.
        assertEquals("the bottom-left cell ends at the content arc", 0xFF00FF00,
            drawn.getPixel(terminal.getLeft(), terminal.getBottom() - 1));
        assertEquals("the bottom-right cell ends at the content arc", 0xFF00FF00,
            drawn.getPixel(terminal.getRight() - 1, terminal.getBottom() - 1));
        // A point on the content arc's own diagonal, inside it, keeps the cell's colour.
        int inset = PaneShape.contentInsetPx(RADIUS_PX);
        int contentRadius = (int) (RADIUS_PX - inset);
        int diagonal = (int) (contentRadius / Math.sqrt(2d)) - 2;
        int insideX = (int) RADIUS_PX - diagonal;
        int insideY = FRAME_HEIGHT - (int) RADIUS_PX + diagonal;
        assertTrue("a cell inside the content arc keeps its colour",
            isCellRed(drawn.getPixel(insideX, insideY)));
        assertTrue("the middle keeps the cell colour",
            isCellRed(drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2)));
        assertEquals("the frame's own corner stays cut at the rim arc", 0,
            android.graphics.Color.alpha(drawn.getPixel(0, 0)));
    }

    private static boolean isCellRed(int pixel) {
        return android.graphics.Color.alpha(pixel) == 0xFF
            && android.graphics.Color.red(pixel) > 120
            && android.graphics.Color.green(pixel) < 100
            && android.graphics.Color.blue(pixel) < 100;
    }
}
