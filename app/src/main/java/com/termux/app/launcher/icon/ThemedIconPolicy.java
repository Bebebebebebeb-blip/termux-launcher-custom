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
 * <p>Material You mode narrows that rule: only the shipped monochrome layer is recoloured (in the
 * system palette's accent, resolved by the caller), and an icon without one keeps its original
 * artwork — no luminance filter is laid over somebody else's pixels merely for being in the mode.
 * Glass mode keeps the shipped behaviour exactly: the themed-icons preference decides, and icons
 * without a layer take the tinted composite.
 *
 * <p>The tint colour itself is not decided here: the caller resolves it (the theme's primary role
 * in glass, the system accent or the launcher's Material You scheme tint in Material You mode)
 * and hands it in, together with which of those it was, so a key can tell a source change from
 * a colour change even when both resolve to the same colour.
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

    /**
     * The mode for artwork whose monochrome layer is present exactly when
     * {@code hasMonochromeLayer}, in glass mode: the shipped rule, kept as its own entry point so
     * existing callers and keys are untouched.
     */
    @NonNull
    public static Mode modeFor(boolean themedIconsEnabled, boolean hasMonochromeLayer) {
        return modeFor(themedIconsEnabled, false, hasMonochromeLayer);
    }

    /**
     * The mode for one icon under the rendering mode in force. Material You forces the treatment
     * on (the mode is the opt-in, so {@code themedIconsEnabled} no longer decides it) but only
     * recolours the layer an app actually shipped for it: an icon without one is {@link Mode#OFF},
     * its original artwork, never the {@link Mode#TINTED} luminance filter. Glass keeps the
     * shipped rule — the preference decides, and an icon without a layer is tinted.
     */
    @NonNull
    public static Mode modeFor(boolean themedIconsEnabled, boolean materialYou,
                               boolean hasMonochromeLayer) {
        if (materialYou) return hasMonochromeLayer ? Mode.MONOCHROME_LAYER : Mode.OFF;
        if (!themedIconsEnabled) return Mode.OFF;
        return hasMonochromeLayer ? Mode.MONOCHROME_LAYER : Mode.TINTED;
    }

    /**
     * The token a glass render is keyed under for one tint, empty when the feature is off. Alpha
     * is masked out: the tint is applied as an opaque colour, so an alpha-only change from the
     * theme must not read as a new treatment and throw away a warm cache.
     */
    @NonNull
    public static String cacheToken(boolean themedIconsEnabled, int tintColor) {
        return cacheToken(themedIconsEnabled, false, tintColor, false);
    }

    /**
     * The token a render is keyed under, naming the treatment as well as the colour. Material
     * You is in the token because the mode changes what the same colour does to an icon without
     * a monochrome layer (tinted composite in glass, original artwork in Material You), and the
     * tint's source is in it because a wallpaper-palette colour and a scheme colour can coincide
     * in value while meaning different futures: restating the old source's colour under the new
     * one must still drop the warm cache. The treatment applies when the preference is on or the
     * mode forces it (see {@link #modeFor}); alpha is masked out as in the glass token.
     */
    @NonNull
    public static String cacheToken(boolean themedIconsEnabled, boolean materialYou,
                                    int tintColor, boolean systemTint) {
        if (!themedIconsEnabled && !materialYou) return "";
        String prefix = materialYou
            ? (systemTint ? "themed-my-system:" : "themed-my:")
            : "themed:";
        String hex = Integer.toHexString(tintColor & 0xFFFFFF);
        return prefix + "000000".substring(hex.length()) + hex;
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
