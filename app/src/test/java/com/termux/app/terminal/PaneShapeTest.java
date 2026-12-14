package com.termux.app.terminal;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The cap only ever engages on a pane too small to wear the window's radius, which is what makes it
 * safe to apply everywhere a pane's shape is drawn.
 */
public class PaneShapeTest {

    private static final float EPS = 0.001f;

    @Test
    public void fullSizePane_keepsTheRequestedRadius() {
        // 20dp radius at 2.625 density on a half-screen pane: nowhere near the cap.
        assertEquals(52.5f, PaneShape.radiusForBounds(52.5f, 1080, 1100), EPS);
    }

    @Test
    public void paneShorterThanThreeRadii_getsTheCappedRadius() {
        // Five splits deep: a pane 90px tall would have been given a 52.5px arc at every corner,
        // leaving no straight edge between them.
        float radius = PaneShape.radiusForBounds(52.5f, 1080, 90);
        assertEquals(30f, radius, EPS);
        assertTrue("every edge must keep at least a third of its length straight",
            2f * radius <= 90f * (2f / 3f) + EPS);
    }

    @Test
    public void narrowPane_capsOnTheShorterSide() {
        assertEquals(20f, PaneShape.radiusForBounds(52.5f, 60, 1400), EPS);
    }

    @Test
    public void unmeasuredOrSquarePane_roundsNothing() {
        assertEquals(0f, PaneShape.radiusForBounds(52.5f, 0, 0), EPS);
        assertEquals(0f, PaneShape.radiusForBounds(52.5f, 1080, 0), EPS);
        assertEquals(0f, PaneShape.radiusForBounds(0f, 1080, 1400), EPS);
    }

    @Test
    public void clearanceCoversTheArc_atEveryRadius() {
        // The content box's own corner must land on or inside the arc: with the box held `inset`
        // off both edges, its corner sits (r - inset) from the arc's centre on each axis.
        for (float radius = 1f; radius <= 200f; radius += 0.5f) {
            int inset = PaneShape.contentInsetPx(radius);
            double toCentre = Math.hypot(radius - inset, radius - inset);
            assertTrue("clearance " + inset + " leaves the corner outside a " + radius + "px arc",
                toCentre <= radius + EPS);
        }
    }

    @Test
    public void clearanceIsMinimal_soNoColumnIsSpentTwice() {
        // One pixel less would put the corner back under the arc.
        for (float radius = 1f; radius <= 200f; radius += 0.5f) {
            int inset = PaneShape.contentInsetPx(radius);
            if (inset == 0) continue;
            double toCentre = Math.hypot(radius - (inset - 1), radius - (inset - 1));
            assertTrue("clearance " + inset + " is larger than a " + radius + "px arc needs",
                toCentre > radius);
        }
    }

    @Test
    public void squareCornerClearsNothing() {
        assertEquals(0, PaneShape.contentInsetPx(0f));
        assertEquals(0, PaneShape.contentInsetPx(-4f));
        assertEquals(0, PaneShape.contentInsetForBounds(52.5f, 0, 0));
    }

    @Test
    public void clearanceFollowsTheRadiusAPaneCanActuallyWear() {
        // The pane is capped to a 30px arc, so it owes the clearance for 30px, not for 52.5px.
        assertEquals(PaneShape.contentInsetPx(30f), PaneShape.contentInsetForBounds(52.5f, 1080, 90));
    }

    @Test
    public void contentArcIsConcentricWithTheOutline() {
        // Content held the arc's clearance in turns at the radius less that clearance: inset
        // plus content radius makes the pane's radius, so both arcs share a centre and the
        // frost band between them keeps one width around the corner.
        for (float radius = 1f; radius <= 200f; radius += 0.5f) {
            int inset = PaneShape.contentInsetPx(radius);
            assertEquals(radius, inset + PaneShape.contentRadiusPx(radius, inset), EPS);
        }
        // An inset that reaches the radius leaves no arc to turn at, never a negative one.
        assertEquals(0f, PaneShape.contentRadiusPx(30f, 30), EPS);
        assertEquals(0f, PaneShape.contentRadiusPx(30f, 41), EPS);
        assertEquals(30f, PaneShape.contentRadiusPx(30f, -3), EPS);
    }

    @Test
    public void topClearanceSpendsTheHeadroomTheGridAlreadyLeaves() {
        // The 24dp default at 2.625 density: the sides owe 19px, and with the first row of cells
        // starting 7px down its own view the top owes 12px — the first cell then sits the same
        // 19px off the top as the last row's cells sit off the bottom.
        int side = PaneShape.contentInsetPx(63f);
        assertEquals(19, side);
        assertEquals(12, PaneShape.topInsetPx(side, 7));
        assertEquals(side, PaneShape.topInsetPx(side, 7) + 7);
        // With no headroom the top is the symmetric inset itself.
        assertEquals(19, PaneShape.topInsetPx(side, 0));
    }

    @Test
    public void topClearanceLandsTheFirstCellWhereTheLastRowsCellsLand() {
        // Whatever the headroom, the first cell's corner — the side inset across, the margin plus
        // the headroom down — sits on or inside the arc, at the same inset as the other edges.
        for (float radius = 1f; radius <= 200f; radius += 0.5f) {
            int side = PaneShape.contentInsetPx(radius);
            for (int headroom = 0; headroom <= 40; headroom += 3) {
                int top = PaneShape.topInsetPx(side, headroom);
                int cellTop = top + headroom;
                assertTrue("top " + top + " with " + headroom + " headroom leaves the first cell"
                    + " outside a " + radius + "px arc",
                    Math.hypot(radius - side, radius - Math.min(cellTop, side)) <= radius + EPS);
                assertTrue("never more than the symmetric inset", top <= side);
                assertEquals("even with the sides, unless the headroom alone is past them",
                    Math.max(side, headroom), cellTop);
            }
        }
    }

    @Test
    public void headroomPastTheInsetOwesNothing() {
        assertEquals(0, PaneShape.topInsetPx(19, 19));
        assertEquals(0, PaneShape.topInsetPx(19, 40));
        assertEquals(0, PaneShape.topInsetPx(0, 0));
        assertEquals(5, PaneShape.topInsetPx(5, -3));
    }

    @Test
    public void capIsMonotonic_soAResizeNeverJumpsTheShape() {
        float previous = 0f;
        for (int height = 1; height <= 400; height += 7) {
            float radius = PaneShape.radiusForBounds(52.5f, 1080, height);
            assertTrue("radius must not shrink as the pane grows", radius >= previous - EPS);
            previous = radius;
        }
    }

    @Test
    public void rimStrokeEdgesAreConcentricWithTheOutline() {
        // The stroke's centreline is half its width in, at the radius less half its width; its
        // inner edge — where the fill behind it is clipped — is the full width in, at the radius
        // less the full width. Each inset plus its radius makes the pane's radius, so the inner
        // arc turns about the outline's own centre and runs parallel to it one stroke-width
        // away, on the corner's diagonal exactly as on a straight edge.
        for (float radius = 8f; radius <= 200f; radius += 7.5f) {
            for (float stroke = 0.5f; stroke <= 6f; stroke += 0.5f) {
                assertEquals(radius,
                    PaneShape.rimCentreInsetPx(stroke) + PaneShape.rimCentreRadiusPx(radius, stroke),
                    EPS);
                assertEquals(radius,
                    PaneShape.rimInnerInsetPx(stroke) + PaneShape.rimInnerRadiusPx(radius, stroke),
                    EPS);
                // Centre to inner edge is half the stroke width on both axes — the centreline
                // sits half a width in, the inner edge a full width — and inset plus radius
                // makes the pane's radius on both, which is what "parallel" means for two arcs
                // sharing a centre.
                assertEquals(stroke / 2f,
                    PaneShape.rimInnerInsetPx(stroke) - PaneShape.rimCentreInsetPx(stroke), EPS);
                assertEquals(stroke / 2f,
                    PaneShape.rimCentreRadiusPx(radius, stroke)
                        - PaneShape.rimInnerRadiusPx(radius, stroke), EPS);
                assertEquals(radius - stroke, PaneShape.rimInnerRadiusPx(radius, stroke), EPS);
            }
        }
    }

    @Test
    public void rimStrokeGeometryClampsDegenerateCorners() {
        // A stroke wider than the radius it turns leaves both arcs square rather than negative,
        // and a negative stroke is no stroke at all.
        assertEquals(0f, PaneShape.rimCentreInsetPx(-4f), EPS);
        assertEquals(0f, PaneShape.rimCentreRadiusPx(1f, 4f), EPS);
        assertEquals(0f, PaneShape.rimInnerRadiusPx(1f, 4f), EPS);
        assertEquals(10f, PaneShape.rimInnerRadiusPx(10f, -2f), EPS);
        assertEquals(0f, PaneShape.rimInnerInsetPx(-2f), EPS);
    }

    @Test
    public void wavyWavelengthFitsWholeWavesToThePerimeter() {
        // 1000px at a 28px request: 36 whole waves, so the border closes on its own phase.
        assertEquals(1000f / 36f, PaneShape.wavyWavelengthPx(1000f, 28f), EPS);
        // A request wider than the perimeter still waves once, never zero times.
        assertEquals(100f, PaneShape.wavyWavelengthPx(100f, 280f), EPS);
        assertEquals(0f, PaneShape.wavyWavelengthPx(0f, 28f), EPS);
        assertEquals(0f, PaneShape.wavyWavelengthPx(100f, 0f), EPS);
        assertEquals(0f, PaneShape.wavyWavelengthPx(-100f, 28f), EPS);
    }

    @Test
    public void wavyOffsetSwingsFromZeroToTheAmplitudeAndBack() {
        float wavelength = 100f;
        float amplitude = 5f;
        assertEquals(0f, PaneShape.wavyOffsetPx(0f, wavelength, amplitude), EPS);
        assertEquals(amplitude, PaneShape.wavyOffsetPx(25f, wavelength, amplitude), EPS);
        assertEquals(0f, PaneShape.wavyOffsetPx(50f, wavelength, amplitude), EPS);
        assertEquals(-amplitude, PaneShape.wavyOffsetPx(75f, wavelength, amplitude), EPS);
        assertEquals(0f, PaneShape.wavyOffsetPx(100f, wavelength, amplitude), EPS);
        // No wavelength or no amplitude, no wave: the straight edge stands.
        assertEquals(0f, PaneShape.wavyOffsetPx(25f, 0f, amplitude), EPS);
        assertEquals(0f, PaneShape.wavyOffsetPx(25f, wavelength, 0f), EPS);
    }
}
