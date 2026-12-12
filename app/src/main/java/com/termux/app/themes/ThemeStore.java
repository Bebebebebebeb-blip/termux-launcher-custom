package com.termux.app.themes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The themes on disk. A theme is a folder {@code ~/.termux/themes/NAME/} holding a picture named
 * {@code wallpaper.png|jpg|jpeg|webp} (or, failing that, the first picture in it), and for
 * convenience every loose picture in {@code ~/themes} counts as a theme of its own. A folder
 * alone is a theme: {@code video.mp4} never becomes one, picture-only as ever.
 *
 * <p>Two things may ride along in a folder theme. {@code icon-pack.txt} holds the one token of
 * {@link ThemeIconPack} naming the icons its theme carries; no file means
 * {@link ThemeIconPack#NONE}, today's behaviour, so existing themes read exactly as they did.
 * {@code configs/<kind>/...} holds payload files {@link ThemeConfigs} writes on apply. A loose
 * picture has no folder to carry either in, so it reads as a bare theme: no icon choice, no
 * configs, and applying one changes nothing beyond the wallpaper.
 */
public final class ThemeStore {

    /** The file in a theme folder holding its {@link ThemeIconPack} token. */
    static final String ICON_PACK_FILE_NAME = "icon-pack.txt";

    /** One theme: its name, the wallpaper it applies, and what its folder carries with it. */
    public static final class Theme {
        @NonNull public final String name;
        @NonNull public final File wallpaper;
        /** The theme's own folder, or null for a loose picture, which carries nothing. */
        @Nullable public final File directory;
        /** The icon choice in {@link #directory}, {@link ThemeIconPack#NONE} when it has none. */
        @NonNull public volatile ThemeIconPack iconPack;
        /** The config payloads in {@link #directory}, in {@link ThemeConfigs#listIn} order. */
        @NonNull public final List<ThemeConfigs.Payload> configs;

        Theme(@NonNull String name, @NonNull File wallpaper) {
            this(name, wallpaper, null, ThemeIconPack.NONE,
                Collections.<ThemeConfigs.Payload>emptyList());
        }

        Theme(@NonNull String name, @NonNull File wallpaper, @Nullable File directory,
              @NonNull ThemeIconPack iconPack,
              @NonNull List<ThemeConfigs.Payload> configs) {
            this.name = name;
            this.wallpaper = wallpaper;
            this.directory = directory;
            this.iconPack = iconPack;
            this.configs = Collections.unmodifiableList(new ArrayList<>(configs));
        }
    }

    private static final String[] PICTURE_NAMES = {
        "wallpaper.png", "wallpaper.jpg", "wallpaper.jpeg", "wallpaper.webp"
    };

    private ThemeStore() {}

    /** {@code ~/.termux/themes}, where themes saved by the launcher live. */
    @NonNull
    public static File themesDir() {
        return new File(new File(TermuxConstants.TERMUX_HOME_DIR_PATH), ".termux/themes");
    }

    /** Every theme found, folders first and then loose pictures, each group sorted by name. */
    @NonNull
    public static List<Theme> list() {
        return listIn(themesDir(),
            new File(new File(TermuxConstants.TERMUX_HOME_DIR_PATH), "themes"));
    }

    /**
     * Every theme under the given roots: the folder themes of {@code themesDir}, then the loose
     * pictures of {@code looseDir}, each group sorted by name. Folder themes carry their
     * {@code icon-pack.txt} choice and their {@code configs/...} payloads with them.
     */
    @NonNull
    static List<Theme> listIn(@NonNull File themesDir, @NonNull File looseDir) {
        List<Theme> themes = new ArrayList<>();
        File[] folders = themesDir.listFiles(File::isDirectory);
        if (folders != null) {
            Arrays.sort(folders);
            for (File folder : folders) {
                File picture = pictureIn(folder);
                if (picture != null) {
                    themes.add(new Theme(folder.getName(), picture, folder,
                        readIconPack(folder), ThemeConfigs.listIn(folder)));
                }
            }
        }
        File[] loose = looseDir.listFiles(file -> file.isFile() && isPicture(file.getName()));
        if (loose != null) {
            Arrays.sort(loose);
            for (File file : loose) themes.add(new Theme(stripExtension(file.getName()), file));
        }
        return themes;
    }

    /** The icon choice {@code themeDir} stores, {@link ThemeIconPack#NONE} when it stores none. */
    @NonNull
    static ThemeIconPack readIconPack(@NonNull File themeDir) {
        File file = new File(themeDir, ICON_PACK_FILE_NAME);
        if (!file.isFile()) return ThemeIconPack.NONE;
        try {
            return ThemeIconPack.parse(
                new String(Files.readAllBytes(file.toPath()), "UTF-8"));
        } catch (IOException | RuntimeException e) {
            return ThemeIconPack.NONE;
        }
    }

    /**
     * Stores {@code choice} in {@code themeDir}'s {@code icon-pack.txt} (temp file, then rename
     * in the same folder, so a picker reading it never sees half a token). False when the
     * folder cannot be written; the theme then keeps whatever it had.
     */
    static boolean writeIconPack(@NonNull File themeDir, @NonNull ThemeIconPack choice) {
        File target = new File(themeDir, ICON_PACK_FILE_NAME);
        File temp = null;
        try {
            if (!themeDir.isDirectory() && !themeDir.mkdirs()) return false;
            temp = File.createTempFile(".theme-", ".tmp", themeDir);
            try (OutputStream out = Files.newOutputStream(temp.toPath())) {
                out.write((choice.serialize() + "\n").getBytes("UTF-8"));
            }
            try {
                Files.move(temp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            if (temp != null) temp.delete();
        }
    }

    /**
     * Stores {@code choice} on {@code theme} and in its folder, so the picker card that shows
     * the theme and a re-list both read it. A loose picture has nowhere to store it and keeps
     * {@link ThemeIconPack#NONE}. Returns whether the choice is now stored on the theme.
     */
    static boolean setIconPack(@NonNull Theme theme, @NonNull ThemeIconPack choice) {
        if (theme.directory == null) return false;
        if (!writeIconPack(theme.directory, choice)) return false;
        theme.iconPack = choice;
        return true;
    }

    @Nullable
    private static File pictureIn(@NonNull File folder) {
        for (String name : PICTURE_NAMES) {
            File candidate = new File(folder, name);
            if (candidate.isFile()) return candidate;
        }
        File[] files = folder.listFiles(file -> file.isFile() && isPicture(file.getName()));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files);
        return files[0];
    }

    private static boolean isPicture(@NonNull String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".jpg")
            || lower.endsWith(".jpeg") || lower.endsWith(".webp");
    }

    @NonNull
    private static String stripExtension(@NonNull String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
