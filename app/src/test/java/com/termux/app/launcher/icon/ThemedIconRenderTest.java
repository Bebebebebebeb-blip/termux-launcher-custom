package com.termux.app.launcher.icon;

import android.app.Application;
import android.content.res.Resources;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import com.termux.app.chrome.MaterialYouSurface;
import com.termux.app.launcher.model.AppRef;
import com.termux.app.launcher.model.LauncherAppEntry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * The themed render itself, on real pixels: native graphics mode and API 33, the first release
 * whose adaptive icons carry a monochrome layer. The centre pixel is what is asserted on,
 * because the inset footprint and the contact shadow both leave it to the icon alone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.TIRAMISU}, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThemedIconRenderTest {

    private static final int TINT = 0xFF6750A4;
    private static final int SIZE_PX = 96;

    private Resources resources;
    private Drawable defaultIcon;

    @Before
    public void setUp() {
        resources = RuntimeEnvironment.getApplication().getResources();
        defaultIcon = new ColorDrawable(0xFF334455);
    }

    private DockIconCache cache() {
        return new DockIconCache(resources, 0, () -> defaultIcon);
    }

    private static LauncherAppEntry entry(String id, Drawable icon) {
        return new LauncherAppEntry(new AppRef("com.example." + id, "Main"), id, icon);
    }

    private static int centrePixel(Drawable rendered) {
        return ((RenderedIconDrawable) rendered).cleanArtwork
            .getPixel(SIZE_PX / 2, SIZE_PX / 2);
    }

    @Test
    public void aTintedComposite_landsInTheTintColourAtItsOwnLuminance() {
        DockIconCache cache = cache();
        cache.setThemedTint(true, TINT);

        int pixel = centrePixel(cache.icon(entry("a", new ColorDrawable(0xFF00FF00)), SIZE_PX));

        int red = (pixel >> 16) & 0xFF;
        int green = (pixel >> 8) & 0xFF;
        int blue = pixel & 0xFF;
        assertNotEquals("a tinted render is not the green it was fed", 0xFF00FF00, pixel);
        assertTrue("the tint's blue carries a mid-green pixel", blue > green);
        assertTrue("and further than the tint's red does", blue > red);
        assertTrue("the green itself is spent on luminance", green < 100);
    }

    /**
     * Material You without a monochrome layer is the original artwork, not the tint: the mode
     * forces its treatment on with the themed-icons preference off (the decision the dock
     * consumes, {@link MaterialYouSurface#iconTintApplies}), but a plain green icon comes back
     * green-dominant where glass's tinted composite turns blue-dominant
     * ({@link #aTintedComposite_landsInTheTintColourAtItsOwnLuminance}).
     */
    @Test
    public void materialYouMode_withoutAMonochromeLayer_keepsTheOriginalArtwork() {
        DockIconCache cache = cache();
        cache.setThemedTint(MaterialYouSurface.iconTintApplies(false, true), TINT, true, true);

        int pixel = centrePixel(cache.icon(entry("a", new ColorDrawable(0xFF00FF00)), SIZE_PX));

        int green = (pixel >> 8) & 0xFF;
        int blue = pixel & 0xFF;
        assertTrue("no filter in Material You without a layer: green stays dominant",
            green > blue);
    }

    /**
     * Material You with a monochrome layer draws that layer solid in the tint — the system
     * palette's accent, handed in here — with the preference off: the shipped glyph, recoloured
     * whole, and neither the blue plate nor the red foreground of the composite.
     */
    @Test
    public void materialYouMode_withAMonochromeLayer_drawsItSolidInTheSystemTint() {
        Drawable monochrome = new ColorDrawable(0xFFFFFFFF);
        Drawable adaptive = new AdaptiveIconDrawable(
            new ColorDrawable(0xFF0000FF), new ColorDrawable(0xFFFF0000)) {
            @Override public Drawable getMonochrome() {
                return monochrome;
            }
        };
        DockIconCache cache = cache();
        cache.setThemedTint(MaterialYouSurface.iconTintApplies(false, true), TINT, true, true);

        int pixel = centrePixel(cache.icon(entry("a", adaptive), SIZE_PX));

        assertEquals("the glyph is the tint, not the blue plate or the red foreground",
            TINT, pixel);
    }

    /** The tint is render-time only: the raw artwork handed in keeps its own pixels. */
    @Test
    public void aMaterialYouRender_leavesTheRawArtworkUntouched() {
        android.graphics.Bitmap raw = android.graphics.Bitmap.createBitmap(
            8, 8, android.graphics.Bitmap.Config.ARGB_8888);
        raw.eraseColor(0xFF00FF00);
        Drawable source = new android.graphics.drawable.BitmapDrawable(resources, raw);
        DockIconCache cache = cache();
        cache.setThemedTint(MaterialYouSurface.iconTintApplies(false, true), TINT, true, true);

        Drawable rendered = cache.icon(entry("a", source), SIZE_PX);

        int green = (centrePixel(rendered) >> 8) & 0xFF;
        int blue = centrePixel(rendered) & 0xFF;
        assertTrue("rendered from the original artwork, untinted", green > blue);
        assertEquals("the store's pixels are the green they were fed", 0xFF00FF00,
            raw.getPixel(4, 4));
    }

    @Test
    public void anUntintedRenderOfTheSameIcon_staysGreen() {
        int pixel = centrePixel(cache().icon(entry("a", new ColorDrawable(0xFF00FF00)), SIZE_PX));

        int green = (pixel >> 8) & 0xFF;
        int blue = pixel & 0xFF;
        assertTrue("without a tint the saturation nudge leaves green dominant", green > blue);
    }

    @Test
    public void aMonochromeLayer_isDrawnSolidInTheTint_backgroundAndForegroundGone() {
        Drawable monochrome = new ColorDrawable(0xFFFFFFFF);
        Drawable adaptive = new AdaptiveIconDrawable(
            new ColorDrawable(0xFF0000FF), new ColorDrawable(0xFFFF0000)) {
            @Override public Drawable getMonochrome() {
                return monochrome;
            }
        };
        DockIconCache cache = cache();
        cache.setThemedTint(true, TINT);

        int pixel = centrePixel(cache.icon(entry("a", adaptive), SIZE_PX));

        assertEquals("the glyph is the tint, not the blue plate or the red foreground",
            TINT, pixel);
    }

    /** A monochrome treatment promised to an icon that ships none falls back to the tint. */
    @Test
    public void aMissingMonochromeLayer_fallsBackToTheTintedComposite() {
        Drawable rendered = cache().normalize(new ColorDrawable(0xFF00FF00), SIZE_PX, true,
            DockIconCache.Badge.NONE, ThemedIconPolicy.Mode.MONOCHROME_LAYER, TINT);

        int pixel = centrePixel(rendered);
        int blue = pixel & 0xFF;
        int green = (pixel >> 8) & 0xFF;
        assertTrue("the fallback tints like TINTED mode", blue > green);
    }

    @Test
    public void monochromeLayer_answersNullForEverythingThatShipsNone() {
        assertNull(DockIconCache.monochromeLayer(null));
        assertNull(DockIconCache.monochromeLayer(new ColorDrawable(0xFF00FF00)));
        assertNull(DockIconCache.monochromeLayer(new AdaptiveIconDrawable(
            new ColorDrawable(0xFF0000FF), new ColorDrawable(0xFFFF0000))));

        Drawable monochrome = new ColorDrawable(0xFFFFFFFF);
        Drawable adaptive = new AdaptiveIconDrawable(
            new ColorDrawable(0xFF0000FF), new ColorDrawable(0xFFFF0000)) {
            @Override public Drawable getMonochrome() {
                return monochrome;
            }
        };
        assertSame(monochrome, DockIconCache.monochromeLayer(adaptive));
    }

    @Test
    public void ownGlyphLayer_answersTheForegroundOnlyForOurOwnAdaptiveIcon() {
        Drawable foreground = new ColorDrawable(0xFFFF0000);
        Drawable adaptive = new AdaptiveIconDrawable(new ColorDrawable(0xFF0000FF), foreground);

        assertSame(foreground,
            DockIconCache.ownGlyphLayer("com.termux", "com.termux", adaptive));
        assertNull("another app's foreground is not a monochrome layer",
            DockIconCache.ownGlyphLayer("com.example.app", "com.termux", adaptive));
        assertNull(DockIconCache.ownGlyphLayer("com.termux", "com.termux", foreground));
        assertNull(DockIconCache.ownGlyphLayer("com.termux", "com.termux", null));
    }

    /**
     * The launcher's own entry in Material You: where the platform exposes no monochrome layer
     * (below API 33), its vector foreground glyph is drawn solid in the tint like a shipped
     * layer, instead of staying full-colour while every other glyph recolours.
     */
    @Test
    public void ownIcon_takesTheMonochromeTreatmentInMaterialYou() {
        DockIconCache cache = cache();
        cache.setThemedTint(true, TINT, true, false);
        Drawable icon = new AdaptiveIconDrawable(new ColorDrawable(0xFF0000FF),
            new ColorDrawable(0xFFFF0000));
        LauncherAppEntry own = new LauncherAppEntry(
            new AppRef(resources.getResourcePackageName(com.termux.R.color.termux_primary),
                "Main"), "own", icon);

        Drawable rendered = cache.icon(own, SIZE_PX);

        assertEquals("the glyph is solid tint, not the red foreground",
            TINT, centrePixel(rendered));
    }
}
