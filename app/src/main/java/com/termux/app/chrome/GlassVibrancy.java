package com.termux.app.chrome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

/**
 * Vibrancy: the saturation of the blurred frame every glass surface samples. The Tint amount's
 * frame tint ({@link GlassFrameTint}) is baked in the same pass, after it.
 * It is baked into each frame once, when {@link WallpaperBlurCache} blurs it, so it costs nothing
 * per frame; a change of it re-bakes the frames as a wallpaper change does. Radius 0, the
 * wallpaper as the wall shows it, never takes it: the bare wallpaper is the user's picture.
 *
 * <p>It brightens what the gathered light then multiplies, and that light is still held under
 * the headroom the brightened sample has left ({@link GlassRefraction#heldK}), so a vivid frame's
 * edge cannot clip either. The ink check samples the same baked frame, so what it measures is
 * what the glass shows.</p>
 */
public final class GlassVibrancy {

    private GlassVibrancy() {}

    /** A stored percentage held to the control's range, 70 to 150; 100 is today's frame. */
    public static int clampPercent(int percent) {
        return Math.max(TERMUX_APP.MIN_SURFACE_GLASS_VIBRANCY,
            Math.min(TERMUX_APP.MAX_SURFACE_GLASS_VIBRANCY, percent));
    }

    /** The saturation a stored percentage bakes in: 0.7x to 1.5x, 1 at 100. */
    public static float saturation(int percent) {
        return clampPercent(percent) / 100f;
    }

    /** Whether a frame blurred at {@code blurRadiusDp} under {@code percent} is baked at all. */
    public static boolean bakes(int blurRadiusDp, int percent) {
        return blurRadiusDp > 0 && clampPercent(percent) != 100;
    }

    /**
     * How much of the boost a black pixel still takes: the vibrancy-darkness share (HyprYou's
     * {@code blur.vibrancy_darkness} 0.5). A dark pixel is boosted at half strength, a white one
     * at full, so shadows under glass deepen instead of souring into acid colour.
     */
    static final float DARKNESS = 0.5f;

    /**
     * The saturation actually applied to a pixel of luminance {@code luminance01} (0 black,
     * 1 white): the asked boost eased by {@link #DARKNESS} at black and whole at white.
     * At 100% (no boost) every pixel stays 1.
     */
    static float effectiveSaturation(float saturation, float luminance01) {
        float lum = Math.max(0f, Math.min(1f, luminance01));
        return 1f + (saturation - 1f) * (DARKNESS + (1f - DARKNESS) * lum);
    }

    /** One pixel at {@code saturation}, darkness-aware; alpha untouched. Pure, so it tests. */
    static int vibrancyPixel(int argb, float saturation) {
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        float grey = 0.2126f * r + 0.7152f * g + 0.0722f * b;
        float s = effectiveSaturation(saturation, grey / 255f);
        int outR = clampChannel(grey + s * (r - grey));
        int outG = clampChannel(grey + s * (g - grey));
        int outB = clampChannel(grey + s * (b - grey));
        return (argb & 0xFF000000) | (outR << 16) | (outG << 8) | outB;
    }

    private static int clampChannel(float v) {
        int iv = Math.round(v);
        return iv < 0 ? 0 : (iv > 255 ? 255 : iv);
    }

    /**
     * {@code frame} at {@code percent}'s saturation and then {@code frameTint}'s hue shift
     * ({@link GlassFrameTint}), in one pass, as a new bitmap; {@code frame} is recycled. Null when
     * the copy cannot be made, which the cache treats as a frame that failed to blur. The
     * saturation pass is per-pixel (darkness-aware, above) — the frames are the downscaled
     * capture, baked once on the worker, so the loop is paid once per radius, never per draw.
     */
    @Nullable
    static Bitmap baked(@NonNull Bitmap frame, int percent, int frameTint) {
        Bitmap out = null;
        try {
            int width = frame.getWidth();
            int height = frame.getHeight();
            float saturation = saturation(percent);
            out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[width * height];
            frame.getPixels(pixels, 0, width, 0, 0, width, height);
            if (saturation != 1f) {
                for (int i = 0; i < pixels.length; i++)
                    pixels[i] = vibrancyPixel(pixels[i], saturation);
            }
            out.setPixels(pixels, 0, width, 0, 0, width, height);
            if (frameTint != GlassFrameTint.NONE) {
                Bitmap tinted = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
                paint.setColorFilter(new ColorMatrixColorFilter(
                    new ColorMatrix(GlassFrameTint.matrix(frameTint))));
                new Canvas(tinted).drawBitmap(out, 0f, 0f, paint);
                out.recycle();
                out = tinted;
            }
            return out;
        } catch (Throwable t) {
            if (out != null) out.recycle();
            return null;
        } finally {
            frame.recycle();
        }
    }
}
