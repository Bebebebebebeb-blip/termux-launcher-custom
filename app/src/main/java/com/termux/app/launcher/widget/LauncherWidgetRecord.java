package com.termux.app.launcher.widget;

import android.content.ComponentName;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Immutable durable identity and lifecycle state for one widget on the wall: a launcher-owned
 * app-widget ID bound to another app's provider, one of the launcher's own built-in widgets, or
 * an app-icon tile (a shortcut to a launchable app, placed like a widget).
 *
 * <p>A built-in widget has no platform ID. It is keyed by a negative number the repository hands
 * out ({@link LauncherWidgetRepository#allocateBuiltinId()}), so every map, outline and drag that
 * is keyed by {@link #appWidgetId} works unchanged, and its {@link #provider} is the synthetic
 * {@link #builtinProvider(String)} so the provider-equality rules keep holding. {@link #builtinKind}
 * names which built-in it is.</p>
 *
 * <p>An app-icon tile is the same idea for a launchable app: negative key, synthetic provider,
 * and {@link #appTileRef} naming the app by its catalogue-stable id. It has no provider process
 * and no platform ID, so nothing ever binds, sizes or reconciles it against the app-widget host;
 * the grid draws it and a tap launches it through the launcher's own launch seam. The label the
 * app carried when the tile was placed is kept in the options bundle ({@link #TILE_LABEL_KEY})
 * so a tile whose app has since been removed still says what it was.</p>
 */
public final class LauncherWidgetRecord {
    public enum State { ACTIVE, PROVIDER_MISSING, DELETING }

    /** The package a built-in widget's synthetic provider names; never a real package. */
    public static final String BUILTIN_PROVIDER_PACKAGE = "com.termux.launcher.builtin";
    /** The package an app-icon tile's synthetic provider names; never a real package. */
    public static final String APP_TILE_PROVIDER_PACKAGE = "com.termux.launcher.apptile";
    /** Options-bundle key holding the label an app-icon tile was placed under. */
    public static final String TILE_LABEL_KEY = "tileLabel";

    public final int appWidgetId;
    @NonNull public final ComponentName provider;
    /** The built-in widget this record is, or null for an app widget bound to a provider. */
    @Nullable public final String builtinKind;
    /**
     * The app an app-icon tile launches, by catalogue-stable id (see
     * {@code com.termux.app.launcher.model.AppRef#stableId()}), or null for anything else.
     */
    @Nullable public final String appTileRef;
    public final long profileSerial;
    @NonNull public final State state;
    @NonNull public final WidgetCellRect cell;
    /** Zero-based pane page this widget lives on. Collision rules are per page. */
    public final int page;
    @NonNull private final Bundle sizeOptions;
    @Nullable public final String lastRenderFailure;

    public LauncherWidgetRecord(int appWidgetId, @NonNull ComponentName provider,
                                long profileSerial, @NonNull State state,
                                @Nullable Bundle sizeOptions,
                                @Nullable String lastRenderFailure) {
        this(appWidgetId, provider, profileSerial, state, new WidgetCellRect(0, 0, 1, 1),
            sizeOptions, lastRenderFailure);
    }

    public LauncherWidgetRecord(int appWidgetId, @NonNull ComponentName provider,
                                long profileSerial, @NonNull State state,
                                @NonNull WidgetCellRect cell, @Nullable Bundle sizeOptions,
                                @Nullable String lastRenderFailure) {
        this(appWidgetId, provider, profileSerial, state, cell, 0, sizeOptions, lastRenderFailure);
    }

    public LauncherWidgetRecord(int appWidgetId, @NonNull ComponentName provider,
                                long profileSerial, @NonNull State state,
                                @NonNull WidgetCellRect cell, int page,
                                @Nullable Bundle sizeOptions,
                                @Nullable String lastRenderFailure) {
        this(appWidgetId, provider, null, null, profileSerial, state, cell, page, sizeOptions,
            lastRenderFailure);
    }

    private LauncherWidgetRecord(int appWidgetId, @NonNull ComponentName provider,
                                 @Nullable String builtinKind,
                                 @Nullable String appTileRef,
                                 long profileSerial, @NonNull State state,
                                 @NonNull WidgetCellRect cell, int page,
                                 @Nullable Bundle sizeOptions,
                                 @Nullable String lastRenderFailure) {
        if (builtinKind == null && appTileRef == null && appWidgetId <= 0) {
            throw new IllegalArgumentException("appWidgetId must be positive");
        }
        if ((builtinKind != null || appTileRef != null) && appWidgetId >= 0) {
            throw new IllegalArgumentException("a built-in widget's id must be negative");
        }
        if (builtinKind != null && appTileRef != null) {
            throw new IllegalArgumentException("a record is a built-in or a tile, never both");
        }
        if (appTileRef != null && appTileRef.isEmpty()) {
            throw new IllegalArgumentException("an app-icon tile must name its app");
        }
        if (page < 0) throw new IllegalArgumentException("page must not be negative");
        this.appWidgetId = appWidgetId;
        this.provider = provider;
        this.builtinKind = builtinKind;
        this.appTileRef = appTileRef;
        this.profileSerial = profileSerial;
        this.state = state;
        this.cell = cell;
        this.page = page;
        this.sizeOptions = sizeOptions == null ? new Bundle() : new Bundle(sizeOptions);
        this.lastRenderFailure = lastRenderFailure;
    }

    /**
     * A built-in widget of {@code kind}, keyed by {@code id} (negative, from the repository). Its
     * options bundle is the widget's own configuration, never pushed to the platform.
     */
    @NonNull
    public static LauncherWidgetRecord builtin(int id, @NonNull String kind,
                                               @NonNull WidgetCellRect cell, int page,
                                               @Nullable Bundle config) {
        return new LauncherWidgetRecord(id, builtinProvider(kind), kind, null, 0L, State.ACTIVE,
            cell, page, config, null);
    }

    /** The synthetic provider a built-in widget of {@code kind} is recorded under. */
    @NonNull public static ComponentName builtinProvider(@NonNull String kind) {
        return new ComponentName(BUILTIN_PROVIDER_PACKAGE, kind);
    }

    /**
     * An app-icon tile for the app named by {@code ref} (a catalogue-stable id), keyed by
     * {@code id} (negative, from the repository). {@code label} — the name the app carried when
     * the tile was placed — rides in the options bundle, which for a tile is its own
     * configuration and is never pushed to a provider.
     */
    @NonNull
    public static LauncherWidgetRecord appTile(int id, @NonNull String ref,
                                               @Nullable String label,
                                               @NonNull WidgetCellRect cell, int page) {
        Bundle config = new Bundle();
        if (label != null && !label.isEmpty()) config.putString(TILE_LABEL_KEY, label);
        return new LauncherWidgetRecord(id, appTileProvider(), null, ref, 0L, State.ACTIVE, cell,
            page, config, null);
    }

    /** The synthetic provider every app-icon tile is recorded under. */
    @NonNull public static ComponentName appTileProvider() {
        return new ComponentName(APP_TILE_PROVIDER_PACKAGE, "AppTile");
    }

    /** True for one of the launcher's own widgets; false for an app widget with a platform ID. */
    public boolean isBuiltin() { return builtinKind != null; }

    /** True for an app-icon tile; false for a widget bound to a provider, built-in or not. */
    public boolean isAppTile() { return appTileRef != null; }

    /**
     * The label an app-icon tile was placed under, or null for anything else (and for a tile
     * placed without one). The tile's stand-in name when its app is no longer there.
     */
    @Nullable public String tileLabel() { return sizeOptions.getString(TILE_LABEL_KEY); }

    /** Returns a defensive copy so repository snapshots stay immutable to callers. */
    @NonNull public Bundle sizeOptions() { return new Bundle(sizeOptions); }

    @NonNull
    public LauncherWidgetRecord withState(@NonNull State value) {
        return new LauncherWidgetRecord(appWidgetId, provider, builtinKind, appTileRef, profileSerial, value,
            cell, page, sizeOptions, lastRenderFailure);
    }

    @NonNull
    public LauncherWidgetRecord withSizeOptions(@NonNull Bundle value) {
        return new LauncherWidgetRecord(appWidgetId, provider, builtinKind, appTileRef, profileSerial, state,
            cell, page, value, lastRenderFailure);
    }

    @NonNull
    public LauncherWidgetRecord withRenderFailure(@Nullable String value) {
        return new LauncherWidgetRecord(appWidgetId, provider, builtinKind, appTileRef, profileSerial, state,
            cell, page, sizeOptions, value);
    }

    @NonNull public LauncherWidgetRecord withCell(@NonNull WidgetCellRect value) {
        return new LauncherWidgetRecord(appWidgetId, provider, builtinKind, appTileRef, profileSerial, state,
            value, page, sizeOptions, lastRenderFailure);
    }

    @NonNull public LauncherWidgetRecord withPage(int value) {
        return new LauncherWidgetRecord(appWidgetId, provider, builtinKind, appTileRef, profileSerial, state,
            cell, value, sizeOptions, lastRenderFailure);
    }
}
