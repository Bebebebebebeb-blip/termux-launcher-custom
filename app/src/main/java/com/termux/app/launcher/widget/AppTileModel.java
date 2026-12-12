package com.termux.app.launcher.widget;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.launcher.model.AppRef;
import com.termux.app.launcher.model.LauncherAppEntry;

/**
 * What one app-icon tile shows, decided without a view: the app it names, the label to draw
 * (the app's live label while it is there, the placed label once it is not), and whether the
 * app is missing — the graceful-placeholder case, where the tile stays on the wall saying what
 * it was instead of vanishing or launching anything. Tap and removal behave as for any tile;
 * nothing is auto-deleted.
 *
 * <p>Pure and Android-free apart from the record's bundle label, so the stable-id round trip
 * and the label fallback are unit-testable with hand-built entries.</p>
 */
public final class AppTileModel {
    /** The tile's app, or null when its stored ref does not parse (never placed by this build). */
    @Nullable public final AppRef ref;
    /** The catalogue-stable id the tile was placed under, verbatim. */
    @NonNull public final String stableId;
    /** The label to draw: never null, never empty while anything better is unknown. */
    @NonNull public final String label;
    /** True when no catalogue entry answers to the tile's ref: placehold, launch nothing. */
    public final boolean missingApp;

    private AppTileModel(@Nullable AppRef ref, @NonNull String stableId,
                         @NonNull String label, boolean missingApp) {
        this.ref = ref; this.stableId = stableId; this.label = label;
        this.missingApp = missingApp;
    }

    /**
     * The model for {@code record} against the catalogue entry it resolves to, or null when
     * {@code record} is not an app-icon tile at all.
     */
    @Nullable
    public static AppTileModel fromRecord(@NonNull LauncherWidgetRecord record,
                                          @Nullable LauncherAppEntry entry) {
        if (!record.isAppTile()) return null;
        String stableId = record.appTileRef;
        AppRef ref = parseRef(stableId);
        String label = entry != null && entry.label != null && !entry.label.isEmpty()
            ? entry.label : fallbackLabel(record.tileLabel(), ref, stableId);
        return new AppTileModel(ref, stableId, label, entry == null);
    }

    /** Placed label first, then the package the ref names, then the ref itself. */
    @NonNull
    static String fallbackLabel(@Nullable String placedLabel, @Nullable AppRef ref,
                                @NonNull String stableId) {
        if (placedLabel != null && !placedLabel.isEmpty()) return placedLabel;
        if (ref != null && !ref.packageName.isEmpty()) return ref.packageName;
        return stableId;
    }

    /**
     * The inverse of {@link AppRef#stableId()}: {@code package/activity} with an optional
     * {@code #user=<id>} or {@code #userSerial=<serial>} (a cloned profile) suffix. Null for
     * anything that does not have that shape. The profile label is not part of a stable id and
     * comes back empty; resolution keys on the stable id, so nothing needs it.
     */
    @Nullable
    public static AppRef parseRef(@Nullable String stableId) {
        if (stableId == null || stableId.isEmpty()) return null;
        String base = stableId;
        int userId = -1;
        long userSerial = -1L;
        boolean cloned = false;
        int hash = stableId.lastIndexOf('#');
        if (hash >= 0) {
            String suffix = stableId.substring(hash + 1);
            base = stableId.substring(0, hash);
            try {
                if (suffix.startsWith("userSerial=")) {
                    userSerial = Long.parseLong(suffix.substring("userSerial=".length()));
                    cloned = userSerial >= 0;
                } else if (suffix.startsWith("user=")) {
                    userId = Integer.parseInt(suffix.substring("user=".length()));
                } else {
                    return null;
                }
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        int slash = base.indexOf('/');
        if (slash <= 0 || slash == base.length() - 1) return null;
        return new AppRef(base.substring(0, slash), base.substring(slash + 1),
            userId, userSerial, cloned, "");
    }
}
