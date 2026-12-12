package com.termux.app.layouteditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.termux.app.place.Element;
import com.termux.app.place.PlaceLayout;
import com.termux.app.place.PlaceLayout.Edge;
import com.termux.app.place.PlaceOrientation;
import com.termux.app.place.Slot;

import org.junit.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Elements list as decisions, without a window or a store: which rows it offers, the
 * orientation each row acts on, the shown state the resolved layout gives it, and what a toggle
 * writes so a bar comes back where it was put away from.
 */
public class LayoutElementsTest {

    /** A layout with the pinned apps put away from the top edge and everything else standing. */
    private static PlaceLayout layoutWithAppsPutAwayFromTop() {
        Map<Element, Slot> slots = new EnumMap<>(Element.class);
        slots.put(Element.STATUS, Slot.on(Edge.TOP, Element.STATUS));
        slots.put(Element.APPS, new Slot(true, Edge.TOP, 2, false));
        slots.put(Element.AZ, Slot.on(Edge.BOTTOM, Element.AZ));
        slots.put(Element.EXTRA_KEYS, Slot.on(Edge.BOTTOM, Element.EXTRA_KEYS));
        return new PlaceLayout(slots, PlaceLayout.KeyboardMode.RESIZE,
            PlaceLayout.KeyboardForm.DOCKED, 4, 6);
    }

    @Test
    public void theListOffersEveryHideableElementOnceInOrder() {
        List<LayoutElements.Row> rows = LayoutElements.rows(layoutWithAppsPutAwayFromTop(),
            PlaceOrientation.PORTRAIT);

        assertEquals(4, rows.size());
        assertEquals(Element.STATUS, rows.get(0).element);
        assertEquals(Element.APPS, rows.get(1).element);
        assertEquals(Element.AZ, rows.get(2).element);
        assertEquals(Element.EXTRA_KEYS, rows.get(3).element);
    }

    @Test
    public void eachRowNamesTheOrientationItActsOn() {
        List<LayoutElements.Row> portrait = LayoutElements.rows(layoutWithAppsPutAwayFromTop(),
            PlaceOrientation.PORTRAIT);
        List<LayoutElements.Row> landscape = LayoutElements.rows(layoutWithAppsPutAwayFromTop(),
            PlaceOrientation.LANDSCAPE);

        for (LayoutElements.Row row : portrait)
            assertEquals(PlaceOrientation.PORTRAIT, row.orientation);
        for (LayoutElements.Row row : landscape)
            assertEquals(PlaceOrientation.LANDSCAPE, row.orientation);
    }

    @Test
    public void aRowSaysWhetherTheResolvedLayoutShowsItsElement() {
        List<LayoutElements.Row> rows = LayoutElements.rows(layoutWithAppsPutAwayFromTop(),
            PlaceOrientation.PORTRAIT);

        assertTrue(LayoutElements.rowOf(rows, Element.STATUS).shown);
        assertFalse("the pinned apps are put away in this layout",
            LayoutElements.rowOf(rows, Element.APPS).shown);
        assertTrue(LayoutElements.rowOf(rows, Element.AZ).shown);
        assertTrue(LayoutElements.rowOf(rows, Element.EXTRA_KEYS).shown);
        assertEquals(Edge.TOP, LayoutElements.rowOf(rows, Element.APPS).slot.edge);
    }

    @Test
    public void togglingAShownBarHidesItKeepingItsEdgeAndPlace() {
        Slot standing = new Slot(false, Edge.LEFT, 1, false);

        Slot toggled = LayoutElements.toggledSlot(standing, true);

        assertTrue(toggled.hidden);
        assertEquals(Edge.LEFT, toggled.edge);
        assertEquals(1, toggled.order);
    }

    @Test
    public void togglingAHiddenBarBringsItBackWhereItWasPutAwayFrom() {
        Slot putAway = new Slot(true, Edge.TOP, 2, false);

        Slot toggled = LayoutElements.toggledSlot(putAway, false);

        assertFalse(toggled.hidden);
        assertEquals("back on the top edge, not folded to the bottom", Edge.TOP, toggled.edge);
        assertEquals(2, toggled.order);
    }

    @Test
    public void togglingKeepsTheUnderKeyboardStanding() {
        Slot under = new Slot(false, Edge.BOTTOM, 0, true);

        Slot hidden = LayoutElements.toggledSlot(under, true);
        Slot back = LayoutElements.toggledSlot(hidden, false);

        assertTrue(hidden.underKeyboard);
        assertEquals(under, back);
    }

    @Test
    public void aRowForAnElementNotInTheLayoutIsAbsent() {
        List<LayoutElements.Row> rows = LayoutElements.rows(layoutWithAppsPutAwayFromTop(),
            PlaceOrientation.PORTRAIT);

        assertEquals(Element.APPS, LayoutElements.rowOf(rows, Element.APPS).element);
        assertNull("every element is offered, so only a foreign list has none",
            LayoutElements.rowOf(java.util.Collections.emptyList(), Element.APPS));
    }
}
