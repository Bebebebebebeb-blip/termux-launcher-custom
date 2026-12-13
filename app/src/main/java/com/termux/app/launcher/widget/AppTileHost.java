package com.termux.app.launcher.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.app.chrome.HyprYouSurface;
import com.termux.app.chrome.MaterialYouSurface;
import com.termux.app.launcher.data.LauncherAppDataProvider;
import com.termux.app.launcher.icon.AsyncIconBinder;
import com.termux.app.launcher.icon.DockIconCache;
import com.termux.app.launcher.icon.LauncherIconStore;
import com.termux.app.launcher.model.LauncherAppEntry;
import com.termux.app.launcher.widget.builtin.BuiltinWidgetHost;
import com.termux.app.launcher.widget.builtin.BuiltinWidgetStyle;
import com.termux.app.material.M3;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The app-icon tiles' side of the widgets page, beside {@code BuiltinWidgetHost}: it makes the
 * views the grid shows, keeps them across renders, resolves each tile's app through the
 * launcher catalogue and binds its rendered icon off the main thread into a budgeted cache —
 * never synchronously on the grid's render path, and never through a store that bypasses the
 * budgets the dock and drawer already live under.
 *
 * <p>A tile whose app the catalogue no longer holds stays on the wall as a dimmed placeholder
 * under its placed label (see {@link AppTileModel}: decide missing here, drop nothing). It
 * comes back to life on its own if the app returns, because every render re-resolves it.</p>
 */
public final class AppTileHost implements WidgetGridView.TileFactory {
    public interface Listener {
        /** A tile was tapped: launch its app (the pane owns the launch seam and its notices). */
        void onTileTapped(int appWidgetId);
    }

    private final Context context;
    private final BuiltinWidgetHost.StyleSource styleSource;
    private final Listener listener;
    private final DockIconCache iconCache;
    private final AsyncIconBinder iconBinder;
    private final Map<Integer, AppTileView> views = new HashMap<>();
    private final Map<Integer, LauncherWidgetRecord> records = new HashMap<>();
    @Nullable private BuiltinWidgetStyle style;
    private boolean catalogueWarmRequested;

    public AppTileHost(@NonNull Context context,
                       @NonNull BuiltinWidgetHost.StyleSource styleSource,
                       @NonNull Listener listener) {
        this.context = context;
        this.styleSource = styleSource;
        this.listener = listener;
        iconCache = new DockIconCache(context.getResources(),
            DockIconCache.memoryClassMb(context),
            () -> {
                try {
                    return context.getPackageManager().getDefaultActivityIcon();
                } catch (RuntimeException ignored) {
                    return null;
                }
            },
            new DockIconCache.ArtworkSource() {
                @Nullable @Override
                public Drawable artwork(@NonNull LauncherAppEntry entry) {
                    return artworkDetailed(entry).drawable;
                }

                @NonNull @Override
                public LauncherIconStore.Artwork artworkDetailed(
                        @NonNull LauncherAppEntry entry) {
                    return LauncherAppDataProvider.getInstance(context).icons()
                        .artworkDetailed(entry);
                }
            });
        iconBinder = new AsyncIconBinder(
            new AsyncIconBinder.Renderer() {
                @Override @Nullable
                public Drawable peek(@NonNull LauncherAppEntry entry, int sizePx) {
                    return iconCache.peek(entry, sizePx);
                }

                @Override @Nullable
                public Drawable render(@NonNull LauncherAppEntry entry, int sizePx) {
                    return iconCache.icon(entry, sizePx);
                }
            },
            AsyncIconBinder.sharedWorker(),
            AsyncIconBinder.mainThreadExecutor(),
            () -> ColorUtils.setAlphaComponent(M3.onSurface(context), 0x1F));
        refreshThemedIconTint();
    }

    /** The current style, resolved once and kept until {@link #onStyleChanged()}. */
    @NonNull public BuiltinWidgetStyle style() {
        if (style == null) {
            style = BuiltinWidgetStyle.resolve(context, styleSource.direction(),
                styleSource.glass(), null);
        }
        return style;
    }

    /**
     * The theme, the Look or the direction setting changed: every live tile is restyled, and
     * the icon tint re-resolves with them — the preferences reload that carries a Material You
     * flip or a themed-icons toggle is this same door.
     */
    public void onStyleChanged() {
        style = null;
        BuiltinWidgetStyle next = style();
        for (AppTileView view : views.values()) view.applyStyle(next);
        refreshThemedIconTint();
    }

    /**
     * Re-resolves the rendered-icon tint for this host's own cache and hands it over. The
     * tiles bind through a cache of their own (see the class doc), so the dock's tint refresh
     * never reached them: on pong every Home tile kept its original artwork in Material You
     * while the dock monochromised. The resolution is the dock's own, taken again at this seam
     * rather than shared — keep the two in step: in Material You and HyprYou the mode forces
     * the treatment on and only a shipped monochrome layer is recoloured, in the system
     * palette's accent where one resolves and in the scheme tint otherwise; in glass the
     * themed-icons preference decides, as shipped.
     *
     * <p>When the token moves the cache drops its warm renders (the raw artwork in the store
     * did not change) and every live tile rebinds through the new treatment; tiles off screen
     * render on their next bind as before. Called at construction — so the first bind already
     * wears the treatment — and from {@link #onStyleChanged()}.</p>
     */
    public void refreshThemedIconTint() {
        TermuxAppSharedPreferences preferences =
            TermuxAppSharedPreferences.build(context, false);
        // The monochrome render mode: Material You's, carried to HyprYou.
        boolean monochromeIcons = MaterialYouSurface.isMaterialYou(preferences)
            || HyprYouSurface.isHyprYou(preferences);
        boolean tintApplies = MaterialYouSurface.iconTintApplies(
            preferences.isAppLauncherThemedIconsEnabled(), monochromeIcons);
        int tint = 0;
        boolean systemTint = false;
        if (tintApplies) {
            if (monochromeIcons) {
                tint = MaterialYouSurface.systemIconTintColor(context);
                systemTint = tint != 0;
            }
            if (!systemTint) {
                tint = MaterialColors.getColor(context,
                    MaterialYouSurface.iconTintAttr(monochromeIcons),
                    ContextCompat.getColor(context, monochromeIcons
                        ? R.color.termux_on_surface_variant : R.color.termux_primary));
            }
        }
        if (!iconCache.setThemedTint(tintApplies, tint, monochromeIcons, systemTint)) return;
        for (Map.Entry<Integer, LauncherWidgetRecord> live
                : new HashMap<>(records).entrySet()) {
            AppTileView view = views.get(live.getKey());
            if (view != null) bind(view, live.getValue());
        }
    }

    /** The tint token the tile cache currently renders under, for tests. */
    @VisibleForTesting String themedTintToken() { return iconCache.themedToken(); }

    /** The pane is back in front: icons parked while it was away may land again. */
    public void onStart() { iconBinder.resumeAll(); }

    /** The pane is going away: nothing renders for tiles it can no longer show. */
    public void onStop() { iconBinder.cancelAll(); }

    // ----- grid factory ---------------------------------------------------------------------

    @Override public android.view.View viewFor(@NonNull LauncherWidgetRecord record) {
        AppTileView view = views.get(record.appWidgetId);
        if (view == null) {
            view = new AppTileView(context);
            final int tileId = record.appWidgetId;
            view.setOnClickListener(v -> listener.onTileTapped(tileId));
            views.put(record.appWidgetId, view);
        }
        records.put(record.appWidgetId, record);
        view.applyStyle(style());
        bind(view, record);
        return view;
    }

    /** Binds one tile's icon and label from the catalogue as it stands right now. */
    private void bind(@NonNull AppTileView view, @NonNull LauncherWidgetRecord record) {
        LauncherAppDataProvider provider = LauncherAppDataProvider.getInstance(context);
        LauncherAppEntry entry = resolveEntry(provider, record);
        AppTileModel model = AppTileModel.fromRecord(record, entry);
        if (model == null) return;
        view.bind(model);
        if (entry == null) {
            // Not in the catalogue: either it is gone, or the catalogue has not loaded yet.
            // The first render of a cold start must not brand a live tile missing, so warm the
            // catalogue once and let its callback rebind every live tile for real.
            AsyncIconBinder.cancel(view.icon());
            view.icon().setImageDrawable(defaultIcon());
            warmCatalogue(provider);
            return;
        }
        int sizePx = Math.round(44f * context.getResources().getDisplayMetrics().density);
        iconBinder.bind(view.icon(), entry, sizePx, entry.icon);
    }

    @Nullable private LauncherAppEntry resolveEntry(@NonNull LauncherAppDataProvider provider,
                                                    @NonNull LauncherWidgetRecord record) {
        AppTileModel model = AppTileModel.fromRecord(record, null);
        if (model == null || model.ref == null) return null;
        LauncherAppEntry entry = provider.findByRef(model.ref);
        if (entry == null) entry = provider.findDefaultByPackage(model.ref.packageName);
        return entry;
    }

    private void warmCatalogue(@NonNull LauncherAppDataProvider provider) {
        if (catalogueWarmRequested || provider.hasLoadedApps()) return;
        catalogueWarmRequested = true;
        provider.warmAsync(() -> {
            catalogueWarmRequested = false;
            for (Map.Entry<Integer, LauncherWidgetRecord> live
                    : new HashMap<>(records).entrySet()) {
                AppTileView view = views.get(live.getKey());
                if (view != null) bind(view, live.getValue());
            }
        });
    }

    @Nullable private Drawable defaultIcon() {
        try {
            return context.getPackageManager().getDefaultActivityIcon();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @Override public void release(int appWidgetId) {
        // Kept: the cell left this page, not the wall (the built-ins keep theirs the same way).
        // Only the in-flight icon request is dropped; the next render rebinds.
        AppTileView view = views.get(appWidgetId);
        if (view != null) AsyncIconBinder.cancel(view.icon());
    }

    /** Drops the views of tiles that are no longer anywhere on the wall. */
    public void retainOnly(@NonNull Set<Integer> appWidgetIds) {
        views.keySet().retainAll(appWidgetIds);
        records.keySet().retainAll(appWidgetIds);
    }

    // ----- lifecycle ------------------------------------------------------------------------

    public void destroy() {
        iconBinder.cancelAll();
        views.clear();
        records.clear();
    }

    /** The live view for {@code appWidgetId}, when it is on the page now. */
    @Nullable public AppTileView viewOf(int appWidgetId) { return views.get(appWidgetId); }
}
