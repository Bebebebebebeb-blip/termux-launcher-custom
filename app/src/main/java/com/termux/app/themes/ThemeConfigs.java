package com.termux.app.themes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.theme.templates.ThemeTemplatePaths;
import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The config files a theme carries, and the writing of them on apply.
 *
 * <p>A theme folder may hold {@code configs/<kind>/...} payloads. Only kinds named in
 * {@link #TARGET_DIRS} are carried: the map is also the whole list of what a theme may write,
 * so an unmapped kind's folder is neither listed nor applied rather than written somewhere
 * guessed. A payload's path under its kind folder mirrors under the kind's target directory:
 * {@code configs/fastfetch/config.jsonc} lands at {@code .config/fastfetch/config.jsonc} under
 * the config root, which is the home directory — where fastfetch reads it. Adding a kind is
 * one map entry.
 *
 * <p>Applying is the reverse state per theme: a theme's own payloads are the only bytes it
 * ever writes, so A&ndash;B&ndash;A restores each theme's files by re-applying it, and a theme
 * with no payloads touches nothing (a config-less theme picked after a config theme leaves
 * the earlier theme's files in place, deliberately — nothing here knows how to unwrite them).
 * This class stays off Android's logging so it tests on the JVM; the caller logs the returned
 * failures and carries on, since a config write must never break the theme apply itself.
 */
public final class ThemeConfigs {

    /** One payload: its kind, the file on disk and its folder-relative path ('/' separated). */
    public static final class Payload {
        @NonNull public final String kind;
        @NonNull public final File source;
        @NonNull public final String relativePath;

        Payload(@NonNull String kind, @NonNull File source, @NonNull String relativePath) {
            this.kind = kind;
            this.source = source;
            this.relativePath = relativePath;
        }

        /** The file name shown for this payload in a theme row. */
        @NonNull
        public String fileName() {
            int slash = relativePath.lastIndexOf('/');
            return slash >= 0 ? relativePath.substring(slash + 1) : relativePath;
        }
    }

    /** What an apply did, payload by payload; the caller logs {@link #failures} and moves on. */
    public static final class Result {
        /** Payloads whose bytes were written to their target. */
        public int written;
        /** Payloads already holding the wanted bytes on disk, left alone. */
        public int unchanged;
        /** {@code kind/relativePath} of every payload not applied, in payload order. */
        @NonNull public final List<String> failures = new ArrayList<>();

        public boolean isClean() {
            return failures.isEmpty();
        }
    }

    /**
     * A payload bigger than this is not a config a theme should carry. Over the limit it is
     * refused (and reported) rather than streamed, so an apply never holds a whole payload in
     * memory for nothing.
     */
    static final long MAX_PAYLOAD_BYTES = 4L * 1024 * 1024;

    /** Kind to target directory, relative to {@link #configRoot()}; fastfetch first and only. */
    private static final Map<String, String> TARGET_DIRS;

    static {
        Map<String, String> targets = new LinkedHashMap<>();
        targets.put("fastfetch", ".config/fastfetch");
        TARGET_DIRS = Collections.unmodifiableMap(targets);
    }

    private ThemeConfigs() {}

    /** Where mapped target directories sit: the Termux home, {@code ~/.config} included. */
    @NonNull
    public static File configRoot() {
        return TermuxConstants.TERMUX_HOME_DIR;
    }

    /** The kinds a theme may carry, in map order. */
    @NonNull
    public static List<String> kinds() {
        return new ArrayList<>(TARGET_DIRS.keySet());
    }

    /** The mapped target directory for {@code kind}, relative to {@link #configRoot()}; null if unmapped. */
    @Nullable
    public static String targetDirFor(@Nullable String kind) {
        return kind == null ? null : TARGET_DIRS.get(kind);
    }

    /**
     * Every payload {@code themeDir} carries, in kind-map order then by relative path. A null
     * or unreadable theme folder carries none. Symlinked folders inside a kind folder are
     * walked once each (by canonical path), and a payload whose canonical source escapes the
     * theme folder is refused at apply, not hidden here.
     */
    @NonNull
    public static List<Payload> listIn(@Nullable File themeDir) {
        List<Payload> payloads = new ArrayList<>();
        if (themeDir == null) return payloads;
        for (String kind : TARGET_DIRS.keySet()) {
            File kindDir = new File(new File(themeDir, "configs"), kind);
            List<File> files = new ArrayList<>();
            collectFiles(kindDir, kindDir, files, new HashSet<String>());
            Collections.sort(files, (left, right) ->
                relativePath(kindDir, left).compareTo(relativePath(kindDir, right)));
            for (File file : files) {
                payloads.add(new Payload(kind, file, relativePath(kindDir, file)));
            }
        }
        return payloads;
    }

    private static void collectFiles(@NonNull File root, @NonNull File dir,
                                     @NonNull List<File> out, @NonNull Set<String> seenDirs) {
        File[] children = dir.listFiles();
        if (children == null) return;
        try {
            if (!seenDirs.add(dir.getCanonicalPath())) return;
        } catch (IOException ignored) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectFiles(root, child, out, seenDirs);
            } else if (child.isFile()) {
                out.add(child);
            }
        }
    }

    @NonNull
    private static String relativePath(@NonNull File root, @NonNull File file) {
        String rootPath = root.getAbsolutePath();
        String path = file.getAbsolutePath();
        String relative = path.startsWith(rootPath + File.separator)
            ? path.substring(rootPath.length() + 1) : file.getName();
        return relative.replace(File.separatorChar, '/');
    }

    /**
     * Whether a payload path may be mirrored: a non-empty relative path of ordinary segments.
     * Absolute paths, backslashes and empty, {@code .} or {@code ..} segments never pass, so
     * no crafted payload can name its way out of its target directory.
     */
    static boolean isSafeRelativePath(@Nullable String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) return false;
        if (relativePath.charAt(0) == '/' || relativePath.charAt(0) == '\\') return false;
        if (relativePath.indexOf('\\') >= 0 || relativePath.indexOf('\0') >= 0) return false;
        for (String segment : relativePath.split("/", -1)) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) return false;
        }
        return true;
    }

    /**
     * Where {@code payload} would be written under {@code root}: its kind's target directory
     * plus its relative path, or null when the kind is unmapped, the path is unsafe, or the
     * resolved (canonical) target escapes the root — a symlinked folder in the way counts as
     * an escape, since canonical paths never lie about where the bytes would land.
     */
    @Nullable
    public static File targetFor(@NonNull File root, @NonNull Payload payload) {
        String targetDir = TARGET_DIRS.get(payload.kind);
        if (targetDir == null || !isSafeRelativePath(payload.relativePath)) return null;
        try {
            File rootCanonical = root.getCanonicalFile();
            File target = new File(new File(rootCanonical, targetDir), payload.relativePath)
                .getCanonicalFile();
            String rootPath = rootCanonical.getPath();
            String targetPath = target.getPath();
            if (!targetPath.equals(rootPath)
                && !targetPath.startsWith(rootPath.endsWith("/") ? rootPath : rootPath + "/")) {
                return null;
            }
            return target;
        } catch (IOException e) {
            return null;
        }
    }

    /** Applies every payload {@code themeDir} carries under {@code configRoot}. */
    @NonNull
    public static Result apply(@Nullable File themeDir, @NonNull File configRoot) {
        return apply(themeDir, configRoot, listIn(themeDir));
    }

    /** Applies {@code theme}'s payloads under {@code configRoot}; a theme with none is a no-op. */
    @NonNull
    public static Result apply(@NonNull ThemeStore.Theme theme, @NonNull File configRoot) {
        return apply(theme.directory, configRoot, theme.configs);
    }

    /**
     * Writes each payload to its target under {@code configRoot}, temp file then rename in the
     * target folder, so a target is never seen half-written. A payload already holding the
     * wanted bytes is left as it is (tools watch these files by modification time). Every
     * failure is collected and the rest still apply: one bad payload never blocks its fellows,
     * and the caller carries on with the theme either way.
     */
    @NonNull
    public static Result apply(@Nullable File themeDir, @NonNull File configRoot,
                               @NonNull List<Payload> payloads) {
        Result result = new Result();
        if (payloads.isEmpty()) return result;
        File configsCanonical = null;
        if (themeDir != null) {
            try {
                configsCanonical = new File(themeDir.getCanonicalFile(), "configs");
            } catch (IOException ignored) {
                configsCanonical = null;
            }
        }
        for (Payload payload : payloads) {
            String label = payload.kind + "/" + payload.relativePath;
            try {
                if (!isSafeRelativePath(payload.relativePath)
                    || !TARGET_DIRS.containsKey(payload.kind)
                    || !isUnder(payload.source, configsCanonical)
                    || !payload.source.isFile()
                    || payload.source.length() > MAX_PAYLOAD_BYTES) {
                    result.failures.add(label);
                    continue;
                }
                File target = targetFor(configRoot, payload);
                if (target == null) {
                    result.failures.add(label);
                    continue;
                }
                byte[] wanted = Files.readAllBytes(payload.source.toPath());
                if (ThemeTemplatePaths.sameOnDisk(target, wanted)) {
                    result.unchanged++;
                    continue;
                }
                writeAtomically(target, wanted);
                result.written++;
            } catch (Exception e) {
                result.failures.add(label);
            }
        }
        return result;
    }

    private static boolean isUnder(@NonNull File file, @Nullable File dir) {
        if (dir == null) return false;
        try {
            String dirPath = dir.getCanonicalPath();
            String path = file.getCanonicalFile().getPath();
            return path.startsWith(dirPath.endsWith("/") ? dirPath : dirPath + "/");
        } catch (IOException e) {
            return false;
        }
    }

    private static void writeAtomically(@NonNull File target, @NonNull byte[] wanted)
            throws IOException {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IOException("cannot create target folder for " + target.getAbsolutePath());
        }
        File temp = File.createTempFile(".theme-", ".tmp", parent);
        boolean placed = false;
        try {
            try (OutputStream out = Files.newOutputStream(temp.toPath())) {
                out.write(wanted);
            }
            try {
                Files.move(temp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            placed = true;
        } finally {
            if (!placed) temp.delete();
        }
    }
}
