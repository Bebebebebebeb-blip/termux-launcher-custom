package com.termux.app.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A theme's icon-pack token, at the pure seam: what {@code icon-pack.txt} may hold, what an
 * unreadable token falls back to, and which pack is in force over the settings' choice.
 */
public class ThemeIconPackTest {

    @Test
    public void absentOrBlankMeansNone() {
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.parse(null));
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.parse(""));
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.parse("  \n"));
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.parse("none"));
    }

    @Test
    public void builtInStylesRoundTrip() {
        assertEquals(ThemeIconPack.ORIGINAL, ThemeIconPack.parse("original"));
        assertEquals(ThemeIconPack.SYSTEM, ThemeIconPack.parse(" system \n"));
        assertEquals(ThemeIconPack.GLASS, ThemeIconPack.parse("glass"));
        assertEquals("original", ThemeIconPack.ORIGINAL.serialize());
        assertEquals("system", ThemeIconPack.SYSTEM.serialize());
        assertEquals("glass", ThemeIconPack.GLASS.serialize());
        assertEquals(ThemeIconPack.NONE.serialize(),
            ThemeIconPack.parse(ThemeIconPack.NONE.serialize()).serialize());
    }

    @Test
    public void externalPackRoundTripsWithOrWithoutThePrefix() {
        ThemeIconPack pack = ThemeIconPack.external("com.donnnno.arcticons");
        assertTrue(pack.isExternal());
        assertEquals("com.donnnno.arcticons", pack.externalPackage());
        assertEquals("pack:com.donnnno.arcticons", pack.serialize());
        assertEquals(pack, ThemeIconPack.parse("pack:com.donnnno.arcticons"));
        assertEquals(pack, ThemeIconPack.parse("com.donnnno.arcticons"));
    }

    @Test
    public void unrecognisedTokensFallBackToNone() {
        for (String token : new String[] {"mine", "original2", "PACK:com.example.icons"}) {
            assertEquals(token, ThemeIconPack.NONE, ThemeIconPack.parse(token));
        }
    }

    @Test
    public void malformedPackNamesFallBackToNone() {
        for (String token : new String[] {
                "pack:", "pack:../evil", "pack:not a package", "pack:nodot",
                "pack:com.example.icons/extra", "pack:.com.example", "pack:com..example"}) {
            assertEquals(token, ThemeIconPack.NONE, ThemeIconPack.parse(token));
        }
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.external(null));
        assertEquals(ThemeIconPack.NONE, ThemeIconPack.external(""));
    }

    @Test
    public void noneFollowsTheSettingsPack() {
        assertEquals("pack.alpha",
            ThemeIconPack.NONE.effectiveExternalPackage("pack.alpha"));
        assertNull(ThemeIconPack.NONE.effectiveExternalPackage(null));
        assertFalse(ThemeIconPack.NONE.overridesGlobalPack());
    }

    @Test
    public void aBuiltInStyleOverridesTheSettingsPackWithNoPack() {
        for (ThemeIconPack style : new ThemeIconPack[] {
                ThemeIconPack.ORIGINAL, ThemeIconPack.SYSTEM, ThemeIconPack.GLASS}) {
            assertTrue(style.overridesGlobalPack());
            assertFalse(style.isExternal());
            assertNull(style.externalPackage());
            assertNull(style + " in force over a settings pack",
                style.effectiveExternalPackage("pack.alpha"));
        }
    }

    @Test
    public void anExternalThemePackReplacesTheSettingsPack() {
        ThemeIconPack pack = ThemeIconPack.external("pack.theme");
        assertTrue(pack.overridesGlobalPack());
        assertEquals("pack.theme", pack.effectiveExternalPackage("pack.alpha"));
        assertEquals("pack.theme", pack.effectiveExternalPackage(null));
    }

    @Test
    public void everyKindKeysItsCacheUnderItsOwnToken() {
        assertEquals("none", ThemeIconPack.NONE.cacheToken());
        assertEquals("system", ThemeIconPack.SYSTEM.cacheToken());
        assertEquals("pack:pack.theme",
            ThemeIconPack.external("pack.theme").cacheToken());
    }
}
