package com.termux.app.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.os.Build;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Adapter;
import android.widget.EditText;
import android.widget.GridView;

import com.termux.app.terminal.TerminalHost;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The theme picker with its Live video card, driven through the real dialog: the card is in
 * the grid, searching "live" (or "video") leaves it standing, and Enter on it dismisses the
 * dialog and fires the host's live-video callback — the hand-off the host turns into the
 * system document picker. No themes are planted on disk: Live video needs none, so the grid
 * is asserted by what it contains, not by an exact count. Native graphics, so the dialog's
 * text views measure as they do on a phone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.S}, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThemePickerDialogTest {

    /** A {@link TerminalHost} that only records what it was called, by method name. */
    private static TerminalHost recordingHost(List<String> calls) {
        return (TerminalHost) Proxy.newProxyInstance(
            TerminalHost.class.getClassLoader(),
            new Class<?>[] {TerminalHost.class},
            (proxy, method, args) -> {
                calls.add(method.getName());
                Class<?> result = method.getReturnType();
                if (result == boolean.class) return false;
                if (result == int.class) return 0;
                if (result == long.class) return 0L;
                if (result == float.class) return 0f;
                if (result == double.class) return 0d;
                return null;
            });
    }

    private static View find(View root, Class<?> type) {
        if (type.isInstance(root)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static List<ThemePickerEntries.Entry> entries(GridView grid) {
        Adapter adapter = grid.getAdapter();
        assertNotNull(adapter);
        List<ThemePickerEntries.Entry> entries = new ArrayList<>();
        for (int i = 0; i < adapter.getCount(); i++) {
            entries.add((ThemePickerEntries.Entry) adapter.getItem(i));
        }
        return entries;
    }

    private static ThemePickerEntries.Entry liveVideo(List<ThemePickerEntries.Entry> entries) {
        for (ThemePickerEntries.Entry entry : entries) {
            if (entry.isLiveVideo()) return entry;
        }
        return null;
    }

    private static final class Fixture {
        final Activity activity =
            Robolectric.buildActivity(Activity.class).setup().get();
        final List<String> hostCalls = new ArrayList<>();
        final Dialog dialog;
        final EditText search;
        final GridView grid;

        Fixture() {
            ThemePickerDialog.show(activity, recordingHost(hostCalls));
            dialog = ShadowDialog.getLatestDialog();
            assertNotNull("the dialog showed", dialog);
            assertTrue(dialog.isShowing());
            View decor = dialog.getWindow().getDecorView();
            search = (EditText) find(decor, EditText.class);
            grid = (GridView) find(decor, GridView.class);
            assertNotNull("the search field stands", search);
            assertNotNull("the card grid stands", grid);
        }
    }

    /**
     * Off the launcher activity there is no shared wallpaper frame to frost the panel from,
     * so it keeps its opaque fill and no outline clip — the fallback the Liquid Glass panel
     * seam answers everywhere it cannot build (Material You included).
     */
    @Test
    public void thePanelKeepsItsOpaqueFillWhenNoGlassFrameIsOffered() {
        Fixture fixture = new Fixture();
        View panel = (View) fixture.grid.getParent().getParent();
        assertTrue("the panel stands on its plain fill",
            panel.getBackground() instanceof android.graphics.drawable.GradientDrawable);
        assertFalse("and nothing clips it to an outline", panel.getClipToOutline());
    }

    @Test
    public void theGridHoldsALiveVideoCard() {
        Fixture fixture = new Fixture();
        ThemePickerEntries.Entry live = liveVideo(entries(fixture.grid));
        assertNotNull("a Live video card stands in the grid", live);
        assertEquals("Live video", live.label);
    }

    @Test
    public void searchingLiveOrVideoStillSurfacesTheLiveVideoCard() {
        Fixture fixture = new Fixture();
        for (String query : new String[] {"live", "video"}) {
            fixture.search.setText(query);
            assertNotNull("\"" + query + "\" keeps the Live video card",
                liveVideo(entries(fixture.grid)));
        }
    }

    @Test
    public void enterOnTheLiveVideoCardDismissesAndAsksTheHostForThePicker() {
        Fixture fixture = new Fixture();
        fixture.search.setText("live");
        assertNotNull(liveVideo(entries(fixture.grid)));
        assertTrue(fixture.search.dispatchKeyEvent(
            new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)));
        assertEquals("the host was asked for the video picker, once",
            Collections.singletonList("pickLiveVideoForThemePicker"),
            fixture.hostCalls);
        assertFalse("the dialog dismissed itself", fixture.dialog.isShowing());
    }
}
