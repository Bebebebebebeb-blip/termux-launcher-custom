package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Free windows' pure rules: a window is only ever asked to change arrangement when it has panes
 * to arrange, the toggle always asks for the opposite arrangement, and a freshly freed pane
 * always lands wholly inside the host it will be clamped against.
 */
public class FreeWindowPolicyTest {

    @Test
    public void oppositeSwapsTheTwoArrangements() {
        assertEquals(FreeWindowPolicy.Mode.FREE,
            FreeWindowPolicy.opposite(FreeWindowPolicy.Mode.TILED));
        assertEquals(FreeWindowPolicy.Mode.TILED,
            FreeWindowPolicy.opposite(FreeWindowPolicy.Mode.FREE));
    }

    @Test
    public void reconcileOnlyAsksAWindowWithPanesToChangeArrangement() {
        assertEquals(FreeWindowPolicy.Reconcile.ENTER_FREE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.FREE, false, 1));
        assertEquals(FreeWindowPolicy.Reconcile.ENTER_FREE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.FREE, false, 4));
        assertEquals(FreeWindowPolicy.Reconcile.EXIT_FREE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.TILED, true, 2));
        assertEquals(FreeWindowPolicy.Reconcile.NONE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.FREE, true, 2));
        assertEquals(FreeWindowPolicy.Reconcile.NONE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.TILED, false, 2));
        // No panes, nothing to convert — in either direction, whatever the mode.
        assertEquals(FreeWindowPolicy.Reconcile.NONE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.FREE, false, 0));
        assertEquals(FreeWindowPolicy.Reconcile.NONE,
            FreeWindowPolicy.reconcile(FreeWindowPolicy.Mode.TILED, true, 0));
    }

    @Test
    public void cascadeAlwaysLandsWhollyOnScreenAndCycles() {
        for (int index = -1; index < 12; index++) {
            float[] frac = FreeWindowPolicy.cascadeFrac(index);
            assertEquals(4, frac.length);
            assertTrue("left on screen", frac[0] >= 0f);
            assertTrue("top on screen", frac[1] >= 0f);
            assertTrue("right on screen", frac[0] + frac[2] <= 1f);
            assertTrue("bottom on screen", frac[1] + frac[3] <= 1f);
            assertTrue("a usable window", frac[2] > .5f && frac[3] > .5f);
        }
        float[] first = FreeWindowPolicy.cascadeFrac(0);
        float[] fifth = FreeWindowPolicy.cascadeFrac(4);
        assertEquals(first[0], fifth[0], 0f);
        assertEquals(first[1], fifth[1], 0f);
        assertTrue("successive panes cascade", FreeWindowPolicy.cascadeFrac(1)[0] > first[0]);
    }
}
