package com.termux.app.launcher.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.termux.app.launcher.data.LauncherAppDataProvider;
import com.termux.app.launcher.icon.AsyncIconBinder;
import com.termux.app.launcher.icon.DockIconCache;
import com.termux.app.launcher.icon.LauncherIconStore;
import com.termux.app.launcher.model.LauncherAppEntry;
import com.termux.app.launcher.widget.builtin.BuiltinWidgetHost;
import com.termux.app.launcher.widget.builtin.BuiltinWidgetStyle;
import com.termux.app.material.M3;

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
    }

    /** The current style, resolved once and kept until {@link #onStyleChanged()}. */
    @NonNull public BuiltinWidgetStyle style() {
        if (style == null) {
            style = BuiltinWidgetStyle.resolve(context, styleSource.direction(),
                styleSource.glass(), null);
        }
        return style;
    }

    /** The theme, the Look or the direction setting changed: every live tile is restyled. */
    public void onStyleChanged() {
        style = null;
        BuiltinWidgetStyle next = style();
        for (AppTileView view : views.values()) view.applyStyle(next);
    }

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
