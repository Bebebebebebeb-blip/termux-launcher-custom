package com.termux.app.chrome;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.Locale;

/**
 * Whether a wallpaper source file is a still picture or a live (video) wallpaper.
 *
 * <p>Pure extension policy, kept separate from any decoding: the set path
 * ({@code WallpaperSlots.applyPhotoNow} and {@code POST /v1/wallpaper}) decides from this alone
 * whether the file also becomes the live layer's video, while its first frame becomes the poster
 * every still-picture reader already knows. Extensions are the platform-retriever-safe set;
 * anything else reads as a picture and fails later exactly as a corrupt picture does.</p>
 */
public enum WallpaperKind {
    PICTURE,
    VIDEO;

    /** The kind of {@code file} by name; a null name, or no known video extension, is a picture. */
    @NonNull
    public static WallpaperKind ofFile(@Nullable File file) {
        return file != null && isVideoExtension(extensionOf(file.getName()))
            ? VIDEO : PICTURE;
    }

    /** Whether {@code file} names a video this launcher can play as a live wallpaper. */
    public static boolean isVideoFile(@Nullable File file) {
        return ofFile(file) == VIDEO;
    }

    /** Whether {@code extension} (with or without the dot, any case) names a playable video. */
    public static boolean isVideoExtension(@Nullable String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        switch (ext.toLowerCase(Locale.ROOT)) {
            case "mp4":
            case "webm":
            case "mov":
            case "m4v":
            case "3gp":
                return true;
            default:
                return false;
        }
    }

    /** {@code name}'s extension with the dot, lower-cased; empty when the name has none. */
    @NonNull
    public static String extensionOf(@Nullable String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot).toLowerCase(Locale.ROOT);
    }
}
