package com.termux.app.themes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The icon pack one theme asks for, stored in the theme folder as the single token of
 * {@code icon-pack.txt} (see {@link ThemeStore}). Pure values only, so the round-trip and the
 * resolution rules unit test on the JVM.
 *
 * <p>Four kinds: {@link Kind#NONE} — no file, or an unreadable one — means today's behaviour
 * (whatever icon pack the settings name, or the system's icons when they name none), and is
 * what every theme created before this existed reads as, so nothing changes for an existing
 * theme until its folder gains the file. {@link Kind#EXTERNAL} names an installed ADW-style
 * pack by package, resolved through the icon pack repository like the settings' global pack.
 * The other three are built-in styles, named here as tokens only: {@link Kind#ORIGINAL} (the
 * artwork as it ships, no pack), {@link Kind#SYSTEM} (icons that follow the system colours)
 * and {@link Kind#GLASS} (icons tinted by the glass look). How the two tinted styles render is
 * the icon-mode rendering's business; this class owns only the choice and the token it is
 * keyed under, so a rendering cache can tell the styles apart before that rendering exists.
 * Each built-in style still overrides the settings' global pack while its theme is active:
 * asking for original icons means no pack's artwork, whichever pack the settings name.
 */
public final class ThemeIconPack {

    /** What a theme's icon choice is. */
    public enum Kind {
        /** Follow the settings' icon pack (or the system's icons); the default for every theme. */
        NONE,
        /** The built-in original artwork, with no pack over it. */
        ORIGINAL,
        /** The built-in style that follows the system colours. */
        SYSTEM,
        /** The built-in style tinted by the look's glass. */
        GLASS,
        /** An installed icon pack, named by {@link #externalPackage()}. */
        EXTERNAL
    }

    /** The stored token for {@link Kind#NONE}. */
    public static final String TOKEN_NONE = "none";
    /** The stored token for {@link Kind#ORIGINAL}. */
    public static final String TOKEN_ORIGINAL = "original";
    /** The stored token for {@link Kind#SYSTEM}. */
    public static final String TOKEN_SYSTEM = "system";
    /** The stored token for {@link Kind#GLASS}. */
    public static final String TOKEN_GLASS = "glass";
    /** The prefix an {@link Kind#EXTERNAL} token carries before its package name. */
    public static final String TOKEN_EXTERNAL_PREFIX = "pack:";

    /** A package name worth handing to the pack repository: dotted segments, nothing else. */
    private static final Pattern PACKAGE_NAME =
        Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");

    @NonNull public static final ThemeIconPack NONE = new ThemeIconPack(Kind.NONE, null);
    @NonNull public static final ThemeIconPack ORIGINAL = new ThemeIconPack(Kind.ORIGINAL, null);
    @NonNull public static final ThemeIconPack SYSTEM = new ThemeIconPack(Kind.SYSTEM, null);
    @NonNull public static final ThemeIconPack GLASS = new ThemeIconPack(Kind.GLASS, null);

    @NonNull public final Kind kind;
    @Nullable private final String externalPackage;

    private ThemeIconPack(@NonNull Kind kind, @Nullable String externalPackage) {
        this.kind = kind;
        this.externalPackage = externalPackage;
    }

    /** An external pack choice, or {@link #NONE} when {@code packageName} names no pack. */
    @NonNull
    public static ThemeIconPack external(@Nullable String packageName) {
        String trimmed = packageName == null ? "" : packageName.trim();
        if (!PACKAGE_NAME.matcher(trimmed).matches()) return NONE;
        return new ThemeIconPack(Kind.EXTERNAL, trimmed);
    }

    /**
     * The choice a stored token names: blank, {@code none} and anything unrecognised read as
     * {@link #NONE}, so a token written by a newer build, or edited by hand into nonsense,
     * falls back to today's behaviour instead of breaking the theme. A bare package name is
     * accepted beside the {@code pack:} prefix, since that is what a hand-written file holds.
     */
    @NonNull
    public static ThemeIconPack parse(@Nullable String token) {
        if (token == null) return NONE;
        String trimmed = token.trim();
        if (trimmed.isEmpty() || TOKEN_NONE.equals(trimmed)) return NONE;
        if (TOKEN_ORIGINAL.equals(trimmed)) return ORIGINAL;
        if (TOKEN_SYSTEM.equals(trimmed)) return SYSTEM;
        if (TOKEN_GLASS.equals(trimmed)) return GLASS;
        String pack = trimmed.startsWith(TOKEN_EXTERNAL_PREFIX)
            ? trimmed.substring(TOKEN_EXTERNAL_PREFIX.length()) : trimmed;
        return external(pack);
    }

    /** The token stored in {@code icon-pack.txt} and in the active-theme preference. */
    @NonNull
    public String serialize() {
        switch (kind) {
            case ORIGINAL: return TOKEN_ORIGINAL;
            case SYSTEM: return TOKEN_SYSTEM;
            case GLASS: return TOKEN_GLASS;
            case EXTERNAL: return TOKEN_EXTERNAL_PREFIX + externalPackage;
            default: return TOKEN_NONE;
        }
    }

    /** The external pack's package, or null for every built-in choice. */
    @Nullable
    public String externalPackage() {
        return externalPackage;
    }

    public boolean isExternal() {
        return kind == Kind.EXTERNAL;
    }

    /** Whether this choice replaces the settings' pack while its theme is active. */
    public boolean overridesGlobalPack() {
        return kind != Kind.NONE;
    }

    /**
     * The external pack in force over a settings choice: this theme's pack when it names one,
     * no pack when it names a built-in style, and the settings' pack when it names nothing.
     * The resolver asks this one question, so every surface drawing through it agrees.
     */
    @Nullable
    public String effectiveExternalPackage(@Nullable String settingsPackage) {
        if (kind == Kind.NONE) return settingsPackage;
        return externalPackage;
    }

    /**
     * The token a treated-artwork cache is keyed under for this choice: the stored token, so
     * switching themes (or editing this choice) reads as a different pack configuration to
     * every cache that keys on the active choice, built-in styles included.
     */
    @NonNull
    public String cacheToken() {
        return serialize();
    }

    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) return true;
        if (!(other instanceof ThemeIconPack)) return false;
        ThemeIconPack that = (ThemeIconPack) other;
        return kind == that.kind && Objects.equals(externalPackage, that.externalPackage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, externalPackage);
    }

    @Override
    @NonNull
    public String toString() {
        return serialize();
    }
}
