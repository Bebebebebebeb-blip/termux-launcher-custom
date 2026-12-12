package com.termux.app.launcher.icon;

import androidx.annotation.NonNull;

/**
 * What "themed icons" does to one piece of artwork, decided on plain values so the rules unit
 * test on the JVM.
 *
 * <p>An app that ships a monochrome layer in its adaptive icon (the layer Android 13 themed icons
 * are drawn from) drew a glyph meant to be tinted as a whole, so that layer is drawn solid in the
 * theme colour. Every other icon has no such layer to draw, and tinting its composited pixels by
 * their luminance ({@link #tintColorMatrix}) is the fallback that keeps it recognisable while
 * putting it in the theme's colour. Turning the feature off is a mode of its own, so a key built
 * from {@link #cacheToken} never has to guess whether a tint meant "off".
 *
 * <p>The tint colour itself is not decided here: the caller resolves the theme's primary role in
 * its own themed context, which is the one colour that already follows both the wallpaper scheme
 * and the launcher's own scheme, and hands it in.
 */
public final class ThemedIconPolicy {

    /** How one icon is rendered when the theme treatment is in force. */
    public enum Mode {
        /** The artwork as it ships; no tint is applied. */
        OFF,
        /** The app's own monochrome layer, drawn solid in the tint colour. */
        MONOCHROME_LAYER,
        /** The composited artwork, mapped through {@link ThemedIconPolicy#tintColorMatrix}. */
        TINTED
    }

    /**
     * Luminance weights, the same thirds the dock's grayscale filter uses, so an icon tinted here
     * and an icon grayed there start from the same reading of its brightness.
     */
    private static final float LUMINANCE_WEIGHT = 0.33f;

    private ThemedIconPolicy() {}

    /** The mode for artwork whose monochrome layer is present exactly when {@code hasMonochromeLayer}. */
    @NonNull
    public static Mode modeFor(boolean themedIconsEnabled, boolean hasMonochromeLayer) {
        if (!themedIconsEnabled) return Mode.OFF;
        return hasMonochromeLayer ? Mode.MONOCHROME_LAYER : Mode.TINTED;
    }

    /**
     * The token a render is keyed under for one tint, empty when the feature is off. Alpha is
     * masked out: the tint is applied as an opaque colour, so an alpha-only change from the
     * theme must not read as a new treatment and throw away a warm cache.
     */
    @NonNull
    public static String cacheToken(boolean themedIconsEnabled, int tintColor) {
        if (!themedIconsEnabled) return "";
        return "themed:" + Integer.toHexString(tintColor & 0xFFFFFF);
    }

    /**
     * The colour matrix that maps a pixel to the tint colour at its own luminance: each output
     * channel is the pixel's luminance scaled by that channel of the tint, alpha untouched. A
     * mid-grey pixel lands near the tint darkened by its grey value, white lands on the tint
     * itself, and black stays black, so shading inside the icon survives the mapping.
     */
    @NonNull
    public static float[] tintColorMatrix(int tintColor) {
        float red = ((tintColor >> 16) & 0xFF) / 255f;
        float green = ((tintColor >> 8) & 0xFF) / 255f;
        float blue = (tintColor & 0xFF) / 255f;
        float w = LUMINANCE_WEIGHT;
        return new float[] {
            w * red, w * red, w * red, 0f, 0f,
            w * green, w * green, w * green, 0f, 0f,
            w * blue, w * blue, w * blue, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        };
    }
}
