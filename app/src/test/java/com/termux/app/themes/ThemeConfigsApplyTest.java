package com.termux.app.themes;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A theme's configs landing on apply, at the {@link ThemeConfigs#apply} seam over temp
 * folders: payloads mirror to their mapped targets with their own bytes, re-applying the
 * same theme changes nothing, A&ndash;B&ndash;A restores each theme's bytes, a theme with no
 * configs touches nothing, and a payload path escaping its target (or an unknown kind, or a
 * symlinked payload out of the theme folder) is refused without writing outside.
 */
public class ThemeConfigsApplyTest {

    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private File themeFolder(String name, String fastfetchConfig) throws Exception {
        File folder = temp.newFolder(name);
        if (fastfetchConfig != null) {
            File dir = new File(folder, "configs/fastfetch");
            assertTrue(dir.mkdirs());
            Files.write(new File(dir, "config.jsonc").toPath(),
                fastfetchConfig.getBytes(StandardCharsets.UTF_8));
        }
        return folder;
    }

    private ThemeStore.Theme themeIn(File folder) {
        return new ThemeStore.Theme(folder.getName(), new File(folder, "wallpaper.png"),
            folder, ThemeIconPack.NONE, ThemeConfigs.listIn(folder));
    }

    private static byte[] read(File file) throws Exception {
        return Files.readAllBytes(file.toPath());
    }

    @Test
    public void applyWritesThePayloadBytesToTheMappedTarget() throws Exception {
        File folder = themeFolder("rain", "// rain\n");
        File root = temp.newFolder("home-a");
        ThemeConfigs.Result result =
            ThemeConfigs.apply(themeIn(folder), root);
        assertEquals(1, result.written);
        assertEquals(0, result.unchanged);
        assertTrue(result.failures.toString(), result.isClean());
        File target = new File(root, ".config/fastfetch/config.jsonc");
        assertArrayEquals("// rain\n".getBytes(StandardCharsets.UTF_8), read(target));
    }

    @Test
    public void nestedPayloadsMirrorUnderTheTargetDirectory() throws Exception {
        File folder = themeFolder("rain", "main");
        File nested = new File(folder, "configs/fastfetch/themes");
        assertTrue(nested.mkdirs());
        Files.write(new File(nested, "dawn.jsonc").toPath(),
            "dawn".getBytes(StandardCharsets.UTF_8));
        File root = temp.newFolder("home-b");
        ThemeConfigs.Result result = ThemeConfigs.apply(themeIn(folder), root);
        assertEquals(2, result.written);
        assertArrayEquals("dawn".getBytes(StandardCharsets.UTF_8),
            read(new File(root, ".config/fastfetch/themes/dawn.jsonc")));
    }

    @Test
    public void reapplyingTheSameBytesWritesNothing() throws Exception {
        File folder = themeFolder("rain", "same");
        File root = temp.newFolder("home-c");
        ThemeStore.Theme theme = themeIn(folder);
        assertEquals(1, ThemeConfigs.apply(theme, root).written);
        ThemeConfigs.Result again = ThemeConfigs.apply(theme, root);
        assertEquals(0, again.written);
        assertEquals(1, again.unchanged);
    }

    @Test
    public void configLessThemeIsANoOp() throws Exception {
        File folder = themeFolder("plain", null);
        File root = temp.newFolder("home-d");
        ThemeConfigs.Result result = ThemeConfigs.apply(themeIn(folder), root);
        assertEquals(0, result.written);
        assertEquals(0, result.unchanged);
        assertTrue(result.isClean());
        assertFalse(new File(root, ".config/fastfetch/config.jsonc").exists());
    }

    @Test
    public void switchingAThenBThenARestoresEachThemesBytes() throws Exception {
        File a = themeFolder("theme-a", "bytes of A");
        File b = themeFolder("theme-b", "bytes of B");
        File root = temp.newFolder("home-e");
        File target = new File(root, ".config/fastfetch/config.jsonc");

        ThemeConfigs.apply(themeIn(a), root);
        assertArrayEquals("bytes of A".getBytes(StandardCharsets.UTF_8), read(target));
        ThemeConfigs.apply(themeIn(b), root);
        assertArrayEquals("bytes of B".getBytes(StandardCharsets.UTF_8), read(target));
        ThemeConfigs.apply(themeIn(a), root);
        assertArrayEquals("bytes of A".getBytes(StandardCharsets.UTF_8), read(target));
    }

    @Test
    public void aConfigLessThemeAfterAConfigThemeLeavesTheFilesInPlace() throws Exception {
        File a = themeFolder("theme-a", "bytes of A");
        File plain = themeFolder("plain", null);
        File root = temp.newFolder("home-f");
        File target = new File(root, ".config/fastfetch/config.jsonc");
        ThemeConfigs.apply(themeIn(a), root);
        ThemeConfigs.Result result = ThemeConfigs.apply(themeIn(plain), root);
        assertEquals(0, result.written);
        assertArrayEquals("bytes of A".getBytes(StandardCharsets.UTF_8), read(target));
    }

    @Test
    public void escapingAndAbsolutePayloadPathsAreRefused() throws Exception {
        File folder = themeFolder("rain", "ok");
        File root = temp.newFolder("home-g");
        File evilSource = new File(folder, "configs/fastfetch/config.jsonc");
        List<ThemeConfigs.Payload> payloads = Arrays.asList(
            new ThemeConfigs.Payload("fastfetch", evilSource, "../evil.txt"),
            new ThemeConfigs.Payload("fastfetch", evilSource, "../../evil.txt"),
            new ThemeConfigs.Payload("fastfetch", evilSource, "/tmp/evil.txt"),
            new ThemeConfigs.Payload("fastfetch", evilSource, "sub/../../evil.txt"));
        for (ThemeConfigs.Payload payload : payloads) {
            assertTrue(payload.relativePath,
                ThemeConfigs.targetFor(root, payload) == null);
        }
        ThemeConfigs.Result result = ThemeConfigs.apply(folder, root, payloads);
        assertEquals(0, result.written);
        assertEquals(4, result.failures.size());
        assertFalse(new File(root, "evil.txt").exists());
        assertFalse(new File(root.getParentFile(), "evil.txt").exists());
        assertFalse(new File(root, ".config/evil.txt").exists());
    }

    @Test
    public void anUnmappedKindIsRefused() throws Exception {
        File folder = themeFolder("rain", "ok");
        File root = temp.newFolder("home-h");
        ThemeConfigs.Payload payload = new ThemeConfigs.Payload("nvim",
            new File(folder, "configs/fastfetch/config.jsonc"), "init.vim");
        assertTrue(ThemeConfigs.targetFor(root, payload) == null);
        ThemeConfigs.Result result =
            ThemeConfigs.apply(folder, root, Collections.singletonList(payload));
        assertEquals(1, result.failures.size());
        assertFalse(new File(root, ".config/nvim/init.vim").exists());
    }

    @Test
    public void aPayloadOutsideTheThemeFolderIsRefused() throws Exception {
        File folder = themeFolder("rain", "ok");
        File outside = temp.newFile("outside.txt");
        Files.write(outside.toPath(), "outside".getBytes(StandardCharsets.UTF_8));
        File root = temp.newFolder("home-i");
        ThemeConfigs.Payload payload =
            new ThemeConfigs.Payload("fastfetch", outside, "config.jsonc");
        ThemeConfigs.Result result =
            ThemeConfigs.apply(folder, root, Collections.singletonList(payload));
        assertEquals(0, result.written);
        assertEquals(1, result.failures.size());
        assertFalse(new File(root, ".config/fastfetch/config.jsonc").exists());
    }

    @Test
    public void aSymlinkedPayloadPointingOutOfTheThemeIsRefused() throws Exception {
        File folder = themeFolder("rain", null);
        File outside = temp.newFile("outside-secret.txt");
        Files.write(outside.toPath(), "secret".getBytes(StandardCharsets.UTF_8));
        File link = new File(folder, "configs/fastfetch/config.jsonc");
        assertTrue(link.getParentFile().mkdirs());
        boolean linked;
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath());
            linked = link.isFile();
        } catch (Exception e) {
            linked = false;
        }
        assumeTrue("symlinks unavailable here", linked);

        File root = temp.newFolder("home-j");
        ThemeConfigs.Result result =
            ThemeConfigs.apply(folder, root, ThemeConfigs.listIn(folder));
        assertEquals(0, result.written);
        assertEquals(1, result.failures.size());
        assertFalse(new File(root, ".config/fastfetch/config.jsonc").exists());
    }

    @Test
    public void oneBadPayloadDoesNotBlockItsFellows() throws Exception {
        File folder = themeFolder("rain", "good");
        File root = temp.newFolder("home-k");
        ThemeConfigs.Payload good = ThemeConfigs.listIn(folder).get(0);
        ThemeConfigs.Payload bad = new ThemeConfigs.Payload("fastfetch",
            good.source, "../evil.txt");
        ThemeConfigs.Result result =
            ThemeConfigs.apply(folder, root, Arrays.asList(bad, good));
        assertEquals(1, result.written);
        assertEquals(Collections.singletonList("fastfetch/../evil.txt"), result.failures);
        assertArrayEquals("good".getBytes(StandardCharsets.UTF_8),
            read(new File(root, ".config/fastfetch/config.jsonc")));
    }
}
