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
     * The terminal view is held inside the rim-inner arc even when no padding-fill band is
     * painted (padding fill off, or a plain shell's transparent edges): the view's own square
     * background corners — the top ones above all, where the margin is the short one — reach
     * past that arc, and painting them there put a square tip in the corner triangle outside
     * the rim, one layer above the backdrop. Inside the arc the view's corners are its own:
     * the bottom ones lie inside the rim-inner arc and stay square and painted. Native
     * graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void theTerminalViewStaysInsideTheRimArcEvenWithNoBandPainted() {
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
        // The bottom corners lie inside the rim arc ((9, 890) is ~29px from the pane's arc
        // centre (30, 870), inside the 30px radius), so the view's own square corners stay
        // painted there: the rim arc is the outer bound, not a shape the pane is cut to
        // inside it.
        assertEquals("the terminal's bottom-left corner stays square inside the rim arc",
            0xFFFF0000,
            drawn.getPixel(terminal.getLeft(), terminal.getBottom() - 1));
        assertEquals("the terminal's bottom-right corner stays square inside the rim arc",
            0xFFFF0000,
            drawn.getPixel(terminal.getRight() - 1, terminal.getBottom() - 1));
        assertEquals("the terminal's middle is painted", 0xFFFF0000,
            drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2));
    }

    /**
     * The full tiling stack in HyprYou, where the backing behind a pane is transparent: a glass
     * backdrop dressed through {@link PaneGlass#apply} before layout over a green poster, a
     * padding-fill band over red edge colours, then a terminal whose cells carry their own red
     * background. The final HyprYou model («сама панелька не должна быть прозрачной» — the pane
     * itself must not be transparent): INSIDE the rim the pane is opaque — slab and band paint
     * behind and around the terminal, under default-background cells too — while OUTSIDE the
     * rim arc nothing paints: the slab's own clip and the band's rim-inner clip bound both
     * layers at the arc, so the corner triangles stay transparent and the wallpaper behind
     * shows directly. The pane is not cut either: the grid's corner cells stay square at their
     * own content-bounds corners inside the rim arc, and the rim stroke still paints its arc.
     * The same stack drawn unfocused (rim alpha halved, as a dimmed unfocused pane's is) keeps
     * the slab behind the text: focus dims the rim, never the face. No dim anywhere in HyprYou
     * is the root ground's business, pinned in {@code TerminalSurfacePolicyTest}. Native
     * graphics: the assertions are on drawn pixels.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void hyprYouPaneIsOpaqueInsideTheRimAndClearOutsideIt() {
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
        // As production dresses it: padding fill per preference, here on, so the band paints
        // the frame margins with the terminal's edge colours over the slab.
        terminal.setPaddingFillEnabled(true);
        terminal.setTerminalSizeUpdatesPaused(true);
        frame.addView(backdrop);
        frame.addView(terminal, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setPaneContent(terminal);
        root.addView(frame);
        // Dressed now — inflated, never laid out — exactly as a real pane is.
        assertEquals(0, frame.getWidth());
        // The pane wears its slab: dressed visible, as Liquid's panes are.
        assertTrue(PaneGlass.apply(style, frame, backdrop, RADIUS_PX, true));
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        // A tiling pane's frame: shaped, but it does not clip to its outline.
        frame.setPaneShape(RADIUS_PX, false);
        frame.measure(View.MeasureSpec.makeMeasureSpec(FRAME_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        backdrop.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        // The pane's rim, as the frame's foreground stroke: the slab dressing leaves the rim
        // arc itself painted over the slab.
        Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(4f);
        rimPaint.setColor(0xFF0000FF);
        Drawable rim = new Drawable() {
            @Override public void draw(Canvas canvas) {
                canvas.drawRoundRect(2f, 2f, getBounds().width() - 2f,
                    getBounds().height() - 2f, 28f, 28f, rimPaint);
            }
            @Override public void setAlpha(int alpha) { rimPaint.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter colorFilter) {
                rimPaint.setColorFilter(colorFilter);
            }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
        rim.setBounds(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        frame.setForeground(rim);

        // Row 35 alone is default-background, as a shell prompt's rows are — behind it the
        // backing must paint nothing either, or a slab would veil the wallpaper under the
        // text while the margins stayed clear. Every other row carries its own background,
        // as a full-screen program's would, so the corner and middle pins below keep reading
        // explicit cells. The grid is larger than the view, so no centring slack intervenes
        // between the cells and the frame-held margins.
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
            if (row == 0) red.append("\u001b[41m");
            else if (row == 35) red.append("\u001b[0m");
            else if (row == 36) red.append("\u001b[41m");
            for (int c = 0; c < 80; c++) red.append(' ');
            if (row < 79) red.append("\r\n");
        }
        byte[] bytes = red.toString().getBytes(StandardCharsets.UTF_8);
        emulator.append(bytes, bytes.length);
        terminal.setEmulatorForTest(emulator);
        // As TermuxActivity dresses the terminal in wallpaper mode: no view background and no
        // frame overlay of its own, so what shows behind a default cell is only ever the
        // frame's own layers.
        terminal.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        terminal.setTransparentFrameOverlayColor(android.graphics.Color.TRANSPARENT);

        Bitmap drawn = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(drawn));

        int gridLeft = terminal.getLeft() + Math.round(terminal.getHorizontalContentOffset());
        int firstRowTop = terminal.getTop() + Math.round(terminal.getPaddingRowTop(0));
        // The first cell's own top-left corner: inside the rim-inner arc, so it is the
        // pane's own square corner and keeps the cell's colour — the grid is not cut to
        // any inner arc. Asserted a few pixels inside the cell rather than on its exact
        // corner: in this geometry the corner lands ~29.7px from the arc centre, under
        // the test rim's stroke (band 26-30px), which as the frame's foreground paints
        // over the exact corner pixel. The offset points are still outside the old
        // content arc (radius 21), so a content-arc cut would clear them too.
        assertTrue("the first cell's corner stays square",
            isCellRed(drawn.getPixel(gridLeft + 4, firstRowTop + 4)));
        // The last row's bottom corners against the view's bottom edge, where the grid
        // runs past the view: square and painted there too, inside the rim arc (offset
        // inside the cell for the same rim-stroke reason as above).
        assertTrue("the bottom-left cell stays square",
            isCellRed(drawn.getPixel(terminal.getLeft() + 4, terminal.getBottom() - 5)));
        assertTrue("the bottom-right cell stays square",
            isCellRed(drawn.getPixel(terminal.getRight() - 5, terminal.getBottom() - 5)));
        // A point on the old content arc's own diagonal, inside the rim arc, keeps the
        // cell's colour.
        int inset = PaneShape.contentInsetPx(RADIUS_PX);
        int innerRadius = (int) (RADIUS_PX - inset);
        int diagonal = (int) (innerRadius / Math.sqrt(2d)) - 2;
        int insideX = (int) RADIUS_PX - diagonal;
        int insideY = FRAME_HEIGHT - (int) RADIUS_PX + diagonal;
        assertTrue("a cell inside the rim arc keeps its colour",
            isCellRed(drawn.getPixel(insideX, insideY)));
        assertTrue("the middle keeps the cell colour",
            isCellRed(drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2)));
        // The backing behind the pane paints nothing in the corner triangles outside the
        // rim arc: backdrop, band and terminal are all transparent there, at every corner
        // and just outside the arc's diagonal.
        assertEquals("the frame's top-left tip is transparent outside the rim arc", 0,
            android.graphics.Color.alpha(drawn.getPixel(0, 0)));
        assertEquals("just outside the top-left arc is transparent", 0,
            android.graphics.Color.alpha(drawn.getPixel(10, 4)));
        assertEquals("the frame's top-right tip is transparent outside the rim arc", 0,
            android.graphics.Color.alpha(drawn.getPixel(FRAME_WIDTH - 1, 0)));
        assertEquals("the frame's bottom-left tip is transparent outside the rim arc", 0,
            android.graphics.Color.alpha(drawn.getPixel(0, FRAME_HEIGHT - 1)));
        assertEquals("the frame's bottom-right tip is transparent outside the rim arc", 0,
            android.graphics.Color.alpha(
                drawn.getPixel(FRAME_WIDTH - 1, FRAME_HEIGHT - 1)));
        // Inside the rim arc the pane face is opaque: slab under band fills the margins
        // between the rim and the terminal — the bare slab's green where the band paints
        // nothing, the band's red edge colour where it extends a red cell. Either way the
        // pixel is opaque face, never clear wallpaper. Pixel (5, H/2) is the left margin
        // strip at mid-height, inside the rim stroke's inner edge; (W/2, H-7) is the bottom
        // margin below the terminal, above the rim stroke.
        assertTrue("the left margin strip wears the opaque face in HyprYou",
            isOpaqueFace(drawn.getPixel(5, FRAME_HEIGHT / 2)));
        assertTrue("the bottom margin wears the opaque face in HyprYou",
            isOpaqueFace(drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT - 7)));
        // Behind a default-background cell the slab paints too: the pane's face is opaque
        // under the text, not only in the margins — wallpaper never shows through the pane
        // rect. Row 35 is the feed's one default-background row.
        int defaultRowTop = terminal.getTop() + Math.round(terminal.getPaddingRowTop(35));
        assertEquals("behind a default-background cell the slab paints in HyprYou", 0xFF00FF00,
            drawn.getPixel(FRAME_WIDTH / 2, defaultRowTop + 2));
        // The rim itself paints over the slab: its stroke along the left edge (x=2, the
        // stroke's centreline) is full-strength blue.
        assertEquals("the rim stroke still paints its arc", 0xFF0000FF,
            drawn.getPixel(2, FRAME_HEIGHT / 4));

        // Unfocused mirror: the rim dims (its drawable alpha halves, as a dimmed unfocused
        // pane's does) but the face does not — the slab still fills behind the text and the
        // corner triangles outside the arc stay clear.
        rim.setAlpha(128);
        Bitmap unfocused = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(unfocused));
        assertEquals("behind a default cell the slab still paints unfocused", 0xFF00FF00,
            unfocused.getPixel(FRAME_WIDTH / 2, defaultRowTop + 2));
        assertEquals("the tip stays clear outside the arc unfocused", 0,
            android.graphics.Color.alpha(unfocused.getPixel(0, 0)));
        int rimPixel = unfocused.getPixel(2, FRAME_HEIGHT / 4);
        assertTrue("the unfocused rim paints dimmer over the slab",
            android.graphics.Color.blue(rimPixel) > 60
                && android.graphics.Color.blue(rimPixel) < 200);
    }

    /**
     * The mirror image in Liquid Glass, whose backing is the full stock slab: dressed through
     * the same {@link PaneGlass#apply}, the backdrop stays visible and fills both the margin
     * and the area behind the terminal with the poster, exactly as the HyprYou pane's face
     * does inside its rim. Native graphics: pixels again.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void liquidSlabStillPaintsBehindTheTerminal() {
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
        terminal.setPaddingFillEnabled(true);
        terminal.setTerminalSizeUpdatesPaused(true);
        terminal.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        terminal.setTransparentFrameOverlayColor(android.graphics.Color.TRANSPARENT);
        frame.addView(backdrop);
        frame.addView(terminal, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setPaneContent(terminal);
        root.addView(frame);
        assertTrue("Liquid dresses a slab", PaneGlass.apply(style, frame, backdrop, RADIUS_PX, true));
        assertEquals(View.VISIBLE, backdrop.getVisibility());
        frame.setPaneShape(RADIUS_PX, false);
        frame.measure(View.MeasureSpec.makeMeasureSpec(FRAME_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        backdrop.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT);

        Bitmap drawn = Bitmap.createBitmap(FRAME_WIDTH, FRAME_HEIGHT, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(drawn));
        assertEquals("the Liquid slab fills the margin", 0xFF00FF00,
            drawn.getPixel(5, FRAME_HEIGHT / 2));
        assertEquals("the Liquid slab fills behind the terminal", 0xFF00FF00,
            drawn.getPixel(FRAME_WIDTH / 2, FRAME_HEIGHT / 2));
    }

    /** The opaque pane face at a margin point: the slab's poster green, or the band's red
     *  edge colour painted over it — both opaque, neither clear. */
    private static boolean isOpaqueFace(int pixel) {
        return pixel == 0xFF00FF00 || isCellRed(pixel);
    }

    private static boolean isCellRed(int pixel) {
        return android.graphics.Color.alpha(pixel) == 0xFF
            && android.graphics.Color.red(pixel) > 120
            && android.graphics.Color.green(pixel) < 100
            && android.graphics.Color.blue(pixel) < 100;
    }
}
