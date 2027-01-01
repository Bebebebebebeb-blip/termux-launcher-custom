package com.termux.app.surfaces;

import static org.junit.Assert.assertEquals;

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
 * Both TermYou looks are flat Material You: neither owns a glass recipe, so switching between
 * Light and Expressive writes no blur, opacity, grain, corner or margin value. Driven through
 * the real editor listener, the way {@link GlassDragPreviewTest} drives the sliders.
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
    public void switchingBetweenTheTwoFlatLooksWritesNoGlassRecipe() {
        preferences.setSurfaceBaseValue(SurfaceProperty.BLUR, 33);
        preferences.setSurfaceBaseValue(SurfaceProperty.OPACITY, 60);
        preferences.setTerminalCornerRadius(9);
        preferences.setTerminalPaneGap(4);

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_LIGHT);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU_LIGHT,
            preferences.getSurfaceRenderingMode());

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_EXPRESSIVE);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU,
            preferences.getSurfaceRenderingMode());

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_LIGHT);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();

        assertEquals(33, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(60, preferences.getSurfaceBaseValue(SurfaceProperty.OPACITY));
        assertEquals(9, preferences.getTerminalCornerRadius());
        assertEquals(4, preferences.getTerminalPaneGap());
    }

    @Test
    public void reenteringTheCurrentModeWritesNothing() {
        preferences.setSurfaceBaseValue(SurfaceProperty.BLUR, 33);
        preferences.setTerminalCornerRadius(9);

        listener().onRenderingMode(AppearanceEditorPanel.RENDERING_EXPRESSIVE);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();

        assertEquals(33, preferences.getSurfaceBaseValue(SurfaceProperty.BLUR));
        assertEquals(9, preferences.getTerminalCornerRadius());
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
