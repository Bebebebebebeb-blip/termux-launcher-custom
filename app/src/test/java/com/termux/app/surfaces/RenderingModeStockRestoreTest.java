package com.termux.app.surfaces;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.termux.R;
import com.termux.app.place.Element;
import com.termux.app.place.PlaceLayout;
import com.termux.app.place.Slot;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.SurfaceProperty;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences.SurfaceSlot;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Proxy;
import java.util.EnumMap;
import java.util.Map;

/**
 * The rendering-mode switch writes the entered glass recipe whole between the modes that
 * share it: HyprYou pins its desktop recipe into the shared sliders on entry, and Liquid
 * Glass restores the stock recipe when coming from HyprYou — otherwise the HyprYou values
 * keep dressing every glass surface (flat panes, HyprYou binds, 16dp corners) under the
 * Liquid name. Material You owns no recipe: entering and leaving it writes no glass values.
 * Driven through the real editor listener, the way {@link GlassDragPreviewTest} drives the
 * sliders.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P)
public class RenderingModeStockRestoreTest {

    private Activity activity;
    private TermuxAppSharedPreferences preferences;
    private SurfaceEditorController controller;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        Context themed = new ContextThemeWrapper(activity,
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        SharedPreferences store = activity.getSharedPreferences("rendering-mode-stock",
            Context.MODE_PRIVATE);
        store.edit().clear().commit();
        preferences = new TermuxAppSharedPreferences(activity, store, null);

        FrameLayout activityRoot = new FrameLayout(themed);
        activityRoot.setId(R.id.activity_termux_root_view);
        FrameLayout root = new FrameLayout(themed);
        root.setId(R.id.terminal_root_container);
        FrameLayout overlay = new FrameLayout(themed);
        overlay.setId(R.id.surface_tuning_gesture_overlay);
        int[] groups = {R.id.surface_tuning_wallpaper_gesture_group,
            R.id.surface_tuning_canvas_gesture_group, R.id.surface_tuning_status_gesture_group,
            R.id.surface_tuning_dock_gesture_group, R.id.surface_tuning_keyboard_gesture_group};
        for (int id : groups) {
            View group = new View(themed);
            group.setId(id);
            overlay.addView(group, new FrameLayout.LayoutParams(100, 100));
        }
        root.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        activityRoot.addView(root, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        activity.setContentView(activityRoot, new ViewGroup.LayoutParams(1080, 2000));

        controller = new SurfaceEditorController(host(themed));
        controller.present(EditorMode.LOOK, null, null, 0f, 0f, null);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
    }

    @Test
    public void hyprYouPinsItsRecipeAndLiquidRestoresTheStockOne() {
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_HYPR_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertHyprYouPin();

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_GLASS);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertLiquidStock();

        // And back: re-entering HyprYou pins its recipe again, whole.
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_HYPR_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertHyprYouPin();
    }

    @Test
    public void aDetachedTerminalBlurDoesNotSurviveTheLiquidEntry() {
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_HYPR_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        // A tweak made while in HyprYou, detached onto the terminal's own blur.
        preferences.detachSurfaceValue(SurfaceSlot.CANVAS, SurfaceProperty.BLUR, 4);
        assertEquals(4, preferences.getTerminalGlassBlurRadius());
        assertFalse(preferences.isSurfaceInheriting(SurfaceSlot.CANVAS, SurfaceProperty.BLUR));

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_GLASS);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();

        assertTrue(preferences.isSurfaceInheriting(SurfaceSlot.CANVAS, SurfaceProperty.BLUR));
        assertEquals(17, preferences.getTerminalGlassBlurRadius());
    }

    @Test
    public void materialYouWritesNoGlassRecipeAndLeavingItLeavesGlassValuesUntouched() {
        preferences.setSurfaceBaseValue(SurfaceProperty.BLUR, 33);
        preferences.setTerminalCornerRadius(9);

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_MATERIAL_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU,
            preferences.getSurfaceRenderingMode());
        assertEquals(33, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(9, preferences.getTerminalCornerRadius());

        // Leaving Material You for glass does not restore a stock recipe: the shared sliders
        // keep whatever glass values they were left holding.
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_GLASS);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS,
            preferences.getSurfaceRenderingMode());
        assertEquals(33, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(9, preferences.getTerminalCornerRadius());
    }

    @Test
    public void hyprYouThroughMaterialYouLeavesItsRecipeUntilItReachesGlass() {
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_HYPR_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_MATERIAL_YOU);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(7, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));

        // Material You's exit to Glass leaves the stored glass values untouched (which here
        // are still HyprYou's); it is HyprYou -> Glass directly that restores the Liquid stock.
        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_GLASS);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(7, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(16, preferences.getTerminalCornerRadius());
    }

    @Test
    public void reenteringTheCurrentModeWritesNothing() {
        preferences.setSurfaceBaseValue(SurfaceProperty.BLUR, 33);
        preferences.setTerminalCornerRadius(9);

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_GLASS);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();

        assertEquals(33, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(9, preferences.getTerminalCornerRadius());
    }

    private void assertHyprYouPin() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU,
            preferences.getSurfaceRenderingMode());
        assertEquals(7, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(85, preferences.getSurfaceBaseValue(SurfaceProperty.OPACITY));
        assertEquals(5, preferences.getSurfaceBaseValue(SurfaceProperty.GRAIN));
        assertEquals(0, preferences.getFancierGlassBendDp());
        assertEquals(0, preferences.getFancierGlassSpecularPercent());
        assertEquals(0, preferences.getFancierGlassDispersionPercent());
        assertEquals(0, preferences.getFancierGlassClarityPercent());
        assertEquals(TERMUX_APP.GLASS_MOTION_HYPR_YOU, preferences.getSurfaceGlassMotion());
        assertEquals(130, preferences.getSurfaceGlassVibrancy());
        assertEquals(16, preferences.getSurfaceBaseValue(SurfaceProperty.CORNER_RADIUS));
        assertEquals(16, preferences.getTerminalCornerRadius());
        assertEquals(12, preferences.getSurfaceBaseValue(SurfaceProperty.SIDE_GAP));
        assertEquals(12, preferences.getTerminalPaneGap());
    }

    private void assertLiquidStock() {
        assertEquals(TERMUX_APP.SURFACE_RENDERING_GLASS,
            preferences.getSurfaceRenderingMode());
        // The stock Liquid recipe: Glass 55 (blur 17, grain 5) at opacity 32, Clear's
        // bend bent nearly clear, the bold chromatic edge, classic motion restored.
        assertEquals(17, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(32, preferences.getSurfaceBaseValue(SurfaceProperty.OPACITY));
        assertEquals(5, preferences.getSurfaceBaseValue(SurfaceProperty.GRAIN));
        assertEquals(27, preferences.getFancierGlassBendDp());
        assertEquals(18, preferences.getFancierGlassEdgeWidthDp());
        assertEquals(18, preferences.getFancierGlassEdgeLightPercent());
        assertEquals(35, preferences.getFancierGlassSpecularPercent());
        assertEquals(70, preferences.getFancierGlassDispersionPercent());
        assertEquals(90, preferences.getFancierGlassClarityPercent());
        assertEquals(TERMUX_APP.GLASS_MOTION_CLASSIC, preferences.getSurfaceGlassMotion());
        assertEquals(130, preferences.getSurfaceGlassVibrancy());
        // Square panes, stock margin pair.
        assertEquals(0, preferences.getSurfaceBaseValue(SurfaceProperty.CORNER_RADIUS));
        assertEquals(0, preferences.getTerminalCornerRadius());
        assertEquals(TERMUX_APP.DEFAULT_SURFACE_BASE_SIDE_GAP,
            preferences.getSurfaceBaseValue(SurfaceProperty.SIDE_GAP));
        assertEquals(1, preferences.getTerminalPaneGap());
    }

    private AppearanceEditorPanel.Listener listener() {
        Object panel = ReflectionHelpers.getField(controller, "mPanel");
        return ReflectionHelpers.getField(panel, "mListener");
    }

    private SurfaceEditorController.Host host(Context themed) {
        PlaceLayout place = place();
        return (SurfaceEditorController.Host) Proxy.newProxyInstance(
            SurfaceEditorController.Host.class.getClassLoader(),
            new Class<?>[] {SurfaceEditorController.Host.class},
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "context": return themed;
                    case "findView": return activity.findViewById((Integer) args[0]);
                    case "preferences": return preferences;
                    case "placeLayout": return place;
                    case "isInAppKeyboardShown": return true;
                    case "editorPaintsWallpaper": return false;
                    case "hashCode": return System.identityHashCode(proxy);
                    case "equals": return proxy == args[0];
                    case "toString": return "host";
                    default: break;
                }
                Class<?> type = method.getReturnType();
                if (type == boolean.class) return false;
                if (type == int.class) return 0;
                if (type == float.class) return 0f;
                if (type == long.class) return 0L;
                return null;
            });
    }

    private static PlaceLayout place() {
        Map<Element, Slot> slots = new EnumMap<>(Element.class);
        slots.put(Element.STATUS, Slot.on(PlaceLayout.Edge.TOP, Element.STATUS));
        slots.put(Element.APPS, new Slot(false, PlaceLayout.Edge.BOTTOM, 0));
        slots.put(Element.AZ, Slot.hiddenFrom(PlaceLayout.Edge.BOTTOM, 1));
        slots.put(Element.EXTRA_KEYS, Slot.hiddenFrom(PlaceLayout.Edge.BOTTOM, 2));
        return new PlaceLayout(slots, PlaceLayout.KeyboardMode.RESIZE,
            PlaceLayout.KeyboardForm.DOCKED, 4, 4);
    }
}
