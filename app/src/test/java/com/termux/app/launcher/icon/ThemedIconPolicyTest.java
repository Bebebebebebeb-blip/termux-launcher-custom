package com.termux.app.launcher.icon;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * The themed-icon treatment rules on plain values: which mode an icon gets, what token a render
 * is keyed under, and what the tint matrix does to a pixel. No Android types, so no runner.
 */
public class ThemedIconPolicyTest {

    private static final int TINT = 0xFF6750A4;
    private static final float EPSILON = 0.001f;

    @Test
    public void offRendersTheArtworkAsItShips_whateverTheIconCarries() {
        assertEquals(ThemedIconPolicy.Mode.OFF,
            ThemedIconPolicy.modeFor(false, true));
        assertEquals(ThemedIconPolicy.Mode.OFF,
            ThemedIconPolicy.modeFor(false, false));
    }

    @Test
    public void onAnIconWithAMonochromeLayer_drawThatLayer() {
        assertEquals(ThemedIconPolicy.Mode.MONOCHROME_LAYER,
            ThemedIconPolicy.modeFor(true, true));
    }

    @Test
    public void onAnIconWithoutOne_tintTheCompositeInstead() {
        assertEquals(ThemedIconPolicy.Mode.TINTED,
            ThemedIconPolicy.modeFor(true, false));
    }

    @Test
    public void offIsTheEmptyToken_soUntintedKeysKeepTheirShape() {
        assertEquals("", ThemedIconPolicy.cacheToken(false, TINT));
        assertEquals("", ThemedIconPolicy.cacheToken(false, 0));
    }

    @Test
    public void theTokenNamesTheTint_andMovesWithIt() {
        assertEquals(ThemedIconPolicy.cacheToken(true, TINT),
            ThemedIconPolicy.cacheToken(true, TINT));
        assertNotEquals(ThemedIconPolicy.cacheToken(true, TINT),
            ThemedIconPolicy.cacheToken(true, 0xFF00696D));
        assertNotEquals(ThemedIconPolicy.cacheToken(true, TINT),
            ThemedIconPolicy.cacheToken(false, TINT));
    }

    /** An alpha-only change in the resolved colour is not a new treatment. */
    @Test
    public void theTokenIgnoresTheTintAlpha() {
        assertEquals(ThemedIconPolicy.cacheToken(true, 0xFF6750A4),
            ThemedIconPolicy.cacheToken(true, 0x006750A4));
    }

    @Test
    public void theMatrixIsAFullColourMatrixWithAlphaUntouched() {
        float[] matrix = ThemedIconPolicy.tintColorMatrix(TINT);

        assertEquals(20, matrix.length);
        assertEquals(0f, matrix[3], EPSILON);
        assertEquals(0f, matrix[4], EPSILON);
        assertEquals(1f, matrix[18], EPSILON);
        assertEquals(0f, matrix[19], EPSILON);
    }

    /** White lands on the tint itself, scaled by the three luminance weights. */
    @Test
    public void whiteMapsToTheTint() {
        int[] out = apply(ThemedIconPolicy.tintColorMatrix(TINT), 0xFFFFFFFF);

        assertEquals(0xFF, out[3]);
        assertEquals(0x66, out[0]);
        assertEquals(0x4F, out[1]);
        assertEquals(0xA2, out[2]);
    }

    @Test
    public void blackStaysBlackAndShadingSurvives() {
        float[] matrix = ThemedIconPolicy.tintColorMatrix(TINT);

        int[] black = apply(matrix, 0xFF000000);
        assertEquals(0, black[0]);
        assertEquals(0, black[1]);
        assertEquals(0, black[2]);

        int[] midGrey = apply(matrix, 0xFF808080);
        assertTrue(midGrey[0] > 0 && midGrey[0] < 0x66);
        assertTrue(midGrey[2] > midGrey[0]);
    }

    /** The tint's own alpha never reaches the matrix; only its colour does. */
    @Test
    public void theMatrixIgnoresTheTintAlpha() {
        float[] opaque = ThemedIconPolicy.tintColorMatrix(0xFF6750A4);
        float[] transparent = ThemedIconPolicy.tintColorMatrix(0x006750A4);

        for (int i = 0; i < opaque.length; i++) {
            assertEquals("index " + i, opaque[i], transparent[i], EPSILON);
        }
    }

    /** Applies a colour matrix to one pixel the way the canvas would, clamped to a byte. */
    private static int[] apply(float[] matrix, int pixel) {
        float r = (pixel >> 16) & 0xFF;
        float g = (pixel >> 8) & 0xFF;
        float b = pixel & 0xFF;
        float a = (pixel >> 24) & 0xFF;
        float[] in = {r, g, b, a, 1f};
        int[] out = new int[4];
        for (int row = 0; row < 4; row++) {
            float value = 0f;
            for (int col = 0; col < 5; col++) value += matrix[row * 5 + col] * in[col];
            out[row] = Math.max(0, Math.min(255, Math.round(value)));
        }
        return out;
    }
}
