package com.termux.app.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Themes on disk, at the {@link ThemeStore#listIn} seam over temp folders: a folder theme
 * carries its icon-pack choice and its config payloads, a loose picture carries neither, a
 * folder with no picture (a {@code video.mp4} alone included) is still no theme at all, and
 * old folders with no {@code icon-pack.txt} read as {@link ThemeIconPack#NONE}.
 */
public class ThemeStoreTest {

    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private File themesRoot() {
        return rootNamed("themes-root");
    }

    private File looseRoot() {
        return rootNamed("loose-root");
    }

    /** One root per test, however many times a test asks: {@code newFolder} refuses a repeat. */
    private File rootNamed(String name) {
        File root = new File(temp.getRoot(), name);
        if (!root.exists()) root.mkdirs();
        return root;
    }

    private File folderTheme(File root, String name) throws Exception {
        File folder = new File(root, name);
        assertTrue(folder.mkdirs());
        Files.write(new File(folder, "wallpaper.png").toPath(), new byte[] {1});
        return folder;
    }

    private static ThemeStore.Theme byName(List<ThemeStore.Theme> themes, String name) {
        for (ThemeStore.Theme theme : themes) {
            if (theme.name.equals(name)) return theme;
        }
        return null;
    }

    private static List<String> names(List<ThemeStore.Theme> themes) {
        List<String> names = new ArrayList<>();
        for (ThemeStore.Theme theme : themes) names.add(theme.name);
        return names;
    }

    @Test
    public void aFolderThemeWithoutAPackFileReadsAsNoneWithNoConfigs() throws Exception {
        File root = themesRoot();
        folderTheme(root, "rain");
        List<ThemeStore.Theme> themes = ThemeStore.listIn(root, looseRoot());
        ThemeStore.Theme rain = byName(themes, "rain");
        assertNotNull(rain);
        assertEquals(ThemeIconPack.NONE, rain.iconPack);
        assertTrue(rain.configs.isEmpty());
        assertNotNull(rain.directory);
    }

    @Test
    public void thePackChoiceRoundTripsThroughTheFolder() throws Exception {
        File root = themesRoot();
        File folder = folderTheme(root, "rain");
        assertTrue(ThemeStore.writeIconPack(folder, ThemeIconPack.SYSTEM));
        assertTrue(new File(folder, "icon-pack.txt").isFile());

        ThemeStore.Theme rain = byName(ThemeStore.listIn(root, looseRoot()), "rain");
        assertEquals(ThemeIconPack.SYSTEM, rain.iconPack);

        ThemeIconPack external = ThemeIconPack.external("com.donnnno.arcticons");
        assertTrue(ThemeStore.setIconPack(rain, external));
        assertEquals(external, rain.iconPack);
        ThemeStore.Theme reread = byName(ThemeStore.listIn(root, looseRoot()), "rain");
        assertEquals(external, reread.iconPack);
    }

    @Test
    public void anUnrecognisedPackFileReadsAsNone() throws Exception {
        File root = themesRoot();
        File folder = folderTheme(root, "rain");
        Files.write(new File(folder, "icon-pack.txt").toPath(),
            "from-the-future\n".getBytes(StandardCharsets.UTF_8));
        ThemeStore.Theme rain = byName(ThemeStore.listIn(root, looseRoot()), "rain");
        assertEquals(ThemeIconPack.NONE, rain.iconPack);
    }

    @Test
    public void aLoosePictureCarriesNoPackAndStoresNone() throws Exception {
        File root = themesRoot();
        File loose = looseRoot();
        Files.write(new File(loose, "sunset.jpg").toPath(), new byte[] {1});
        ThemeStore.Theme sunset = byName(ThemeStore.listIn(root, loose), "sunset");
        assertNotNull(sunset);
        assertNull(sunset.directory);
        assertEquals(ThemeIconPack.NONE, sunset.iconPack);
        assertTrue(sunset.configs.isEmpty());
        assertFalse(ThemeStore.setIconPack(sunset, ThemeIconPack.GLASS));
        assertEquals(ThemeIconPack.NONE, sunset.iconPack);
    }

    @Test
    public void aFolderWithOnlyAVideoIsStillNoTheme() throws Exception {
        File root = themesRoot();
        File folder = new File(root, "clip");
        assertTrue(folder.mkdirs());
        Files.write(new File(folder, "video.mp4").toPath(), new byte[] {1});
        assertTrue(ThemeStore.listIn(root, looseRoot()).isEmpty());
    }

    @Test
    public void configsAreListedByKindInPathOrderAndUnknownKindsAreNotCarried()
            throws Exception {
        File root = themesRoot();
        File folder = folderTheme(root, "rain");
        File fastfetch = new File(folder, "configs/fastfetch");
        assertTrue(new File(fastfetch, "themes").mkdirs());
        Files.write(new File(fastfetch, "config.jsonc").toPath(),
            "a".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(fastfetch, "themes/dawn.jsonc").toPath(),
            "b".getBytes(StandardCharsets.UTF_8));
        File nvim = new File(folder, "configs/nvim");
        assertTrue(nvim.mkdirs());
        Files.write(new File(nvim, "init.vim").toPath(),
            "c".getBytes(StandardCharsets.UTF_8));

        ThemeStore.Theme rain = byName(ThemeStore.listIn(root, looseRoot()), "rain");
        assertEquals(2, rain.configs.size());
        assertEquals("fastfetch", rain.configs.get(0).kind);
        assertEquals("config.jsonc", rain.configs.get(0).relativePath);
        assertEquals("themes/dawn.jsonc", rain.configs.get(1).relativePath);
        assertEquals("dawn.jsonc", rain.configs.get(1).fileName());
    }

    @Test
    public void foldersStillStandBeforeLoosePicturesSorted() throws Exception {
        File root = themesRoot();
        folderTheme(root, "zeta");
        folderTheme(root, "alpha");
        File loose = looseRoot();
        Files.write(new File(loose, "mid.png").toPath(), new byte[] {1});
        assertEquals(Arrays.asList("alpha", "zeta", "mid"),
            names(ThemeStore.listIn(root, loose)));
    }
}
