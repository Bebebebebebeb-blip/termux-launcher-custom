package com.termux.app.layouteditor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.place.Element;
import com.termux.app.place.PlaceLayout;
import com.termux.app.place.PlaceOrientation;
import com.termux.app.place.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Layout editor's Elements list shows, as decisions rather than views: every element a
 * user may put away, whether the resolved layout for one orientation currently shows it, and the
 * slot a toggle writes. Pure, so the list, the orientation it acts on and the toggle-restore
 * round-trip are testable without a window; {@link LayoutEditorPlan} applies a row's answer and
 * {@link LayoutEditorController} draws it.
 *
 * <p>Shown means shown by the resolved layout, not by the raw slot: the terminal toolbar switch
 * folds into {@code resolve} and can put the extra keys away while their slot still stands
 * somewhere, and the list must say what is on screen. A toggle therefore starts from the raw
 * slot and flips its hidden flag alone: hiding writes the restore edge in the store, and showing
 * writes the slot back with the edge and stack position, under-keyboard standing and all, that the
 * store kept while it was put away. For the extra keys, showing also turns the toolbar switch back
 * on, which {@code PlaceLayoutStore.setSlot} already does when a shown slot is placed.
 */
public final class LayoutElements {

    /** One row of the list: an element, the orientation it acts on, and whether it shows there. */
    public static final class Row {
        @NonNull public final Element element;
        @NonNull public final PlaceOrientation orientation;
        /** Whether the resolved layout for {@link #orientation} shows the element now. */
        public final boolean shown;
        /** The element's effective slot in that layout (its edge comes back with it when shown). */
        @NonNull public final Slot slot;

        Row(@NonNull Element element, @NonNull PlaceOrientation orientation,
            boolean shown, @NonNull Slot slot) {
            this.element = element;
            this.orientation = orientation;
            this.shown = shown;
            this.slot = slot;
        }

        @Override
        public boolean equals(@Nullable Object other) {
            if (this == other) return true;
            if (!(other instanceof Row)) return false;
            Row that = (Row) other;
            return element == that.element && orientation == that.orientation
                && shown == that.shown && slot.equals(that.slot);
        }

        @Override
        public int hashCode() {
            int result = element.hashCode();
            result = 31 * result + orientation.hashCode();
            result = 31 * result + (shown ? 1 : 0);
            result = 31 * result + slot.hashCode();
            return result;
        }

        @NonNull @Override public String toString() {
            return "Row{" + element + " " + (shown ? "shown" : "hidden") + " in " + orientation
                + " " + slot + "}";
        }
    }

    private LayoutElements() {
    }

    /**
     * The list for {@code orientation}: every hideable element, in {@link Element} order, with the
     * shown state {@code layout} (the resolved layout for that orientation) gives it. An element
     * that may not be put away has no row, so the list never offers a toggle that does nothing.
     */
    @NonNull
    public static List<Row> rows(@NonNull PlaceLayout layout,
                                 @NonNull PlaceOrientation orientation) {
        List<Row> rows = new ArrayList<>(Element.values().length);
        for (Element element : Element.values()) {
            if (!element.hideAllowed())
                continue;
            Slot slot = layout.slot(element);
            rows.add(new Row(element, orientation, !slot.hidden, slot));
        }
        return rows;
    }

    /**
     * The row for {@code element} in {@code rows}, or null where the list holds none for it.
     */
    @Nullable
    public static Row rowOf(@NonNull List<Row> rows, @NonNull Element element) {
        for (Row row : rows) {
            if (row.element == element)
                return row;
        }
        return null;
    }

    /**
     * What a tap on a row writes: the raw slot with its hidden flag flipped from what the
     * resolved layout shows. Edge, stack order and under-keyboard standing ride along unchanged,
     * so a bar brought back lands where it was put away from, exactly as a hidden tile brings it
     * back. ({@code PlaceLayoutStore.slot} reads a hidden bar's edge from its restore key, so the
     * raw slot already names the edge to return to.)
     */
    @NonNull
    public static Slot toggledSlot(@NonNull Slot raw, boolean shown) {
        return raw.withHidden(shown);
    }
}
