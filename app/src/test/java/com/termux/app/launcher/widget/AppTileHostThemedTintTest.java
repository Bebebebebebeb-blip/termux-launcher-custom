package com.termux.app.launcher.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.os.Build;

import com.termux.app.launcher.widget.builtin.BuiltinWidgetHost;
import com.termux.app.launcher.widget.builtin.BuiltinWidgetStyle;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants.TERMUX_APP;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The Home tiles bind through a cache of their own, apart from the dock's — so the dock's
 * themed-tint refresh never reached them, and on pong the tiles kept their original artwork
 * in Material You while the dock monochromised. The host re-resolves the same treatment at
 * its own seam: the mode forces it on in Material You and HyprYou, the preference decides in
 * glass, and
 * the cache token names the treatment so a flip drops the warm renders.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
public class AppTileHostThemedTintTest {

    private Context context;
    private TermuxAppSharedPreferences preferences;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication().getApplicationContext();
        preferences = TermuxAppSharedPreferences.build(context, false);
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        preferences.setAppLauncherThemedIconsEnabled(false);
    }

    @After
    public void tearDown() {
        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        preferences.setAppLauncherThemedIconsEnabled(false);
    }

    private AppTileHost host() {
        BuiltinWidgetHost.StyleSource source = new BuiltinWidgetHost.StyleSource() {
            @Override public BuiltinWidgetStyle.Direction direction() {
                return BuiltinWidgetStyle.Direction.PANE;
            }

            @Override public boolean glass() { return false; }
        };
        return new AppTileHost(context, source, id -> {});
    }

    @Test
    public void materialYouForcesTheTintOnTheTilesCache() {
        AppTileHost host = host();
        assertEquals("glass with the preference off: no treatment", "", host.themedTintToken());

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_MATERIAL_YOU);
        host.onStyleChanged();
        assertTrue("Material You tokens the tiles like the dock's: " + host.themedTintToken(),
            host.themedTintToken().startsWith("themed-my"));

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        host.onStyleChanged();
        assertEquals("back in glass with the preference off, no treatment", "",
            host.themedTintToken());
    }

    @Test
    public void hyprYouForcesTheTintOnTheTilesCache() {
        AppTileHost host = host();
        assertEquals("glass with the preference off: no treatment", "", host.themedTintToken());

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_HYPR_YOU);
        host.onStyleChanged();
        assertTrue("HyprYou tokens the tiles like the dock's: " + host.themedTintToken(),
            host.themedTintToken().startsWith("themed-my"));

        preferences.setSurfaceRenderingMode(TERMUX_APP.SURFACE_RENDERING_GLASS);
        host.onStyleChanged();
        assertEquals("back in glass with the preference off, no treatment", "",
            host.themedTintToken());
    }

    @Test
    public void glassTintFollowsTheThemedIconsPreference() {
        preferences.setAppLauncherThemedIconsEnabled(true);
        AppTileHost host = host();
        assertTrue("glass token: " + host.themedTintToken(),
            host.themedTintToken().startsWith("themed:"));
        assertFalse(host.themedTintToken().startsWith("themed-my:"));

        preferences.setAppLauncherThemedIconsEnabled(false);
        host.refreshThemedIconTint();
        assertEquals("", host.themedTintToken());
    }
}
