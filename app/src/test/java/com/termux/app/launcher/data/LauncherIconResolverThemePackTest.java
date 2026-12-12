package com.termux.app.launcher.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;

import android.app.Application;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import com.termux.app.launcher.model.AppRef;
import com.termux.app.themes.ThemeIconPack;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

/**
 * The resolver honouring the active theme's icon choice, at the preference seam its apply
 * writes: no token (or an unreadable one) resolves as today, the settings' pack standing; a
 * built-in theme style stands over the settings' pack with the artwork itself (never a pack's
 * stand-in); an external theme pack is the choice the resolver reports and keys its caches
 * under. The pure effective-pack rules live in {@code ThemeIconPackTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P, application = Application.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class LauncherIconResolverThemePackTest {

    private static final AppRef REF = new AppRef("com.example.app", "com.example.app.Main");

    private Context context;
    private TermuxAppSharedPreferences prefs;
    private LauncherIconResolver resolver;
    private final Drawable systemIcon = new ColorDrawable(0xFF336699);

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        prefs = TermuxAppSharedPreferences.build(context, false);
        assertNotNull(prefs);
        prefs.setActiveThemeIconPackToken("");
        prefs.setAppLauncherIconPackPackage("");
        resolver = new LauncherIconResolver(context, new IconPackRepository(context),
            prefs, ref -> systemIcon);
    }

    @Test public void noActiveThemeChoiceReadsAsNone() {
        assertEquals(ThemeIconPack.NONE, resolver.activeThemeIconPack());
        assertEquals("none", resolver.themeIconPackToken());
    }

    @Test public void anUnreadableTokenReadsAsNone() {
        prefs.setActiveThemeIconPackToken("from-the-future");
        assertEquals(ThemeIconPack.NONE, resolver.activeThemeIconPack());
    }

    @Test public void theActiveThemeTokenIsTheChoiceAndItsCacheKey() {
        prefs.setActiveThemeIconPackToken("pack:com.example.icons");
        assertEquals(ThemeIconPack.external("com.example.icons"),
            resolver.activeThemeIconPack());
        assertEquals("pack:com.example.icons", resolver.themeIconPackToken());

        prefs.setActiveThemeIconPackToken("system");
        assertEquals(ThemeIconPack.SYSTEM, resolver.activeThemeIconPack());
        assertEquals("system", resolver.themeIconPackToken());
    }

    @Test public void aBuiltInThemeStyleSuppressesTheSettingsPack() {
        prefs.setAppLauncherIconPackPackage("pack.settings");
        prefs.setActiveThemeIconPackToken("original");
        LauncherIconResolver.ResolvedIcon resolved =
            resolver.resolveDetailed(REF, null, systemIcon);
        assertSame("the artwork itself, no pack over it", systemIcon, resolved.drawable);
        assertFalse(resolved.iconPackArtwork);
        assertFalse("no pack is being parsed for a stand-in", resolved.provisional);
    }

    @Test public void noThemeChoiceKeepsTheSettingsResolution() {
        prefs.setAppLauncherIconPackPackage("");
        LauncherIconResolver.ResolvedIcon resolved =
            resolver.resolveDetailed(REF, null, systemIcon);
        assertSame(systemIcon, resolved.drawable);
        assertFalse(resolved.iconPackArtwork);
        assertFalse(resolved.provisional);
    }
}
