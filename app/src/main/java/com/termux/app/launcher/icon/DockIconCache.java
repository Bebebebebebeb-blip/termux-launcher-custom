package com.termux.app.launcher.icon;

import android.app.ActivityManager;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.R;
import com.termux.app.launcher.model.LauncherAppEntry;

/**
 * The rendered-icon subsystem behind the dock and the app drawer: it harmonizes raw launcher
 * artwork into one glass treatment and hands out the <em>same drawable instance</em> for the same
 * (app, pixel size) pair.
 *
 * <p>Sharing one cache across surfaces is the point. Keys carry the pixel size, so a drawer cell
 * and a dock icon of the same size are literally the same object: no size jump between resting and
 * swipe-preview rendering, and a fling does not rebuild bitmaps per frame.
 *
 * <p>Budgeted in bytes rather than entries, because the dock's 48dp icons and the drawer's grid
 * icons live in the cache simultaneously at several sizes; a count-based cap would admit wildly
 * different amounts of pixel data depending on which sizes happen to be live.
 *
 * <p>A theme tint (see {@link #setThemedTint}) is one more treatment the pixels carry, so it is
 * in the key exactly as the icon pack is: a render made under the previous tint is unreachable
 * once the tint moves, and setting the same tint again keeps a warm cache.</p>
 *
 * <p>Hot path: {@link #icon} allocates nothing on a hit beyond the key string.
 *
 * <p>Threads: {@link #peek} is for the main thread, which binds what is already held and nothing
 * else; {@link #icon} may run on the icon thread, which is where a miss is rendered (see
 * {@link AsyncIconBinder}). The cache is an {@link LruCache} and synchronised on its own, and a
 * render that started before an invalidation or an icon-pack switch is dropped instead of stored,
 * so the worker can never put back what the main thread just threw away.
 */
public final class DockIconCache {

    /**
     * Bumped whenever the render pipeline changes shape, so stale keys (and stale render
     * signatures upstream) never resurrect artwork from an older treatment.
     */
    public static final int RENDER_PIPELINE_VERSION = 4;

    private static final int SHADOW_COLOR = 0x47000000;
    /** Smallest icon budget we will hand out, even on a memory-starved device. */
    private static final int MIN_BYTES = 8 * 1024 * 1024;
    /**
     * Ceiling regardless of how generous the heap is. Sized against a real catalogue rather than a
     * round number: at xxhdpi a 48dp entry costs ~166KB (display plus retained clean artwork), so
     * the old 16MB ceiling held ~96 entries — fewer apps than one drawer screenful cycle, which
     * turned every fling into a continuous re-render (4 bitmaps and a mask blur per cell, on the
     * UI thread). 32MB holds ~190 entries, enough that a scroll revisits before eviction.
     */
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    /** Fraction of the per-app heap the rendered-icon cache may hold (1/8th). */
    private static final int HEAP_DIVISOR = 8;

    /** Supplies the stand-in artwork for an entry that carries no icon of its own. */
    public interface DefaultIconSource {
        @Nullable Drawable defaultIcon();
    }

    /**
     * Where an entry's raw artwork comes from. Catalogue entries carry identity rather than pixels,
     * so the artwork is fetched at render time — see {@link LauncherIconStore}.
     */
    public interface ArtworkSource {
        @Nullable Drawable artwork(@NonNull LauncherAppEntry entry);

        /** {@link #artwork}, saying whether it is a stand-in not to be kept. By default never. */
        @NonNull
        default LauncherIconStore.Artwork artworkDetailed(@NonNull LauncherAppEntry entry) {
            return LauncherIconStore.Artwork.kept(artwork(entry));
        }
    }

    @NonNull private final Resources resources;
    /** This package's own name, so the launcher's own icon can take the monochrome treatment. */
    @NonNull private final String ownPackageName;
    @NonNull private final DefaultIconSource defaultIconSource;
    @Nullable private final ArtworkSource artworkSource;
    @NonNull private final LruCache<String, Drawable> cache;
    /** Which icon packs produced the artwork behind the current renders. See {@link #renderKey}. */
    @NonNull private volatile String iconPackIdentity = "";
    /**
     * The theme tint the current renders were made under, as a {@link ThemedIconPolicy} token;
     * empty while themed icons are off. See {@link #setThemedTint}.
     */
    @NonNull private volatile String themedToken = "";
    /** The opaque tint colour behind {@link #themedToken}; meaningless while it is empty. */
    private volatile int themedTintColor;
    /**
     * Whether the current treatment is Material You's, in which only a shipped monochrome layer
     * is recoloured and everything else keeps its original artwork. Encoded in {@link #themedToken}
     * as well, so a render begun under one mode cannot be stored under the other.
     */
    private volatile boolean themedMaterialYou;
    /**
     * Bumped by every {@link #invalidateAll()}. A render on the worker notes it before starting and
     * stores its result only if it has not moved, so a render begun under the old treatment cannot
     * land after the eviction that was meant to remove it.
     */
    private volatile int epoch;

    public DockIconCache(@NonNull Resources resources, int memoryClassMb,
                         @NonNull DefaultIconSource defaultIconSource) {
        this(resources, memoryClassMb, defaultIconSource, null);
    }

    public DockIconCache(@NonNull Resources resources, int memoryClassMb,
                         @NonNull DefaultIconSource defaultIconSource,
                         @Nullable ArtworkSource artworkSource) {
        this.resources = resources;
        // The cache is handed only Resources, never a Context: the package name is read off
        // our own resource table (the table's package is this app's, on every edition).
        String own = "";
        try {
            own = resources.getResourcePackageName(R.color.termux_primary);
        } catch (RuntimeException ignored) {
        }
        this.ownPackageName = own != null ? own : "";
        this.defaultIconSource = defaultIconSource;
        this.artworkSource = artworkSource;
        this.cache = new LruCache<String, Drawable>(resolveBudgetBytes(memoryClassMb)) {
            @Override
            protected int sizeOf(String key, Drawable value) {
                return entrySize(value);
            }
        };
    }

    /** Per-app heap ceiling in MB, or a conservative stand-in when the service is unavailable. */
    public static int memoryClassMb(@Nullable Context context) {
        try {
            ActivityManager activityManager = context == null
                ? null : (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (activityManager != null) {
                return activityManager.getMemoryClass();
            }
        } catch (Throwable ignored) {
            // Fall through to the floor below; an unusable service is not a reason to render nothing.
        }
        return 0;
    }

    /** One eighth of the per-app heap, clamped into [8MB, 32MB]. */
    public static int resolveBudgetBytes(int memoryClassMb) {
        return HeapBudget.of(memoryClassMb, HEAP_DIVISOR, MIN_BYTES, MAX_BYTES);
    }

    /**
     * Byte cost of one cached icon. A {@link RenderedIconDrawable} retains its clean pre-shadow
     * artwork at the same dimensions as the display bitmap, so it is charged twice. Anything without
     * a bitmap (a placeholder, a vector) still costs 1 so that occupancy tracks entries and
     * {@link #invalidateAll()} returns to zero.
     */
    public static int entrySize(@Nullable Drawable value) {
        if (!(value instanceof BitmapDrawable)) return 1;
        Bitmap bitmap = ((BitmapDrawable) value).getBitmap();
        if (bitmap == null) return 1;
        boolean hasCleanArtwork = value instanceof RenderedIconDrawable;
        long bytes = (long) bitmap.getAllocationByteCount() * (1 + (hasCleanArtwork ? 1 : 0));
        if (bytes < 1L) return 1;
        return bytes > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) bytes;
    }

    /** Read-only budget shared by dock and drawer rendered icons. */
    public int budgetBytes() {
        return cache.maxSize();
    }

    /**
     * Tells the cache which icon packs the artwork it is handed comes from, and drops everything
     * rendered under a different answer.
     *
     * <p>The key used to record only <em>that</em> artwork came from a pack, never which one, so
     * two packs produced byte-identical keys for the same app and correctness rested entirely on
     * someone remembering to invalidate. With the identity in the key a stale render is
     * unreachable even when every invalidation call is missed.
     *
     * @return true when the identity actually moved, and the cache was therefore dropped.
     */
    public boolean setIconPackIdentity(@Nullable String identity) {
        String next = identity == null ? "" : identity;
        if (iconPackIdentity.equals(next)) return false;
        iconPackIdentity = next;
        invalidateAll();
        return true;
    }

    /** The identity the current renders were keyed under. */
    @NonNull
    public String iconPackIdentity() {
        return iconPackIdentity;
    }

    /**
     * Tells the cache to render themed icons in {@code tintColor} — or to stop, when
     * {@code enabled} is false — and drops everything rendered under a different tint.
     *
     * <p>The tint is resolved by the caller in its own themed context (the theme's primary
     * role), so this cache never reads a palette itself: whichever source is driving the theme
     * — wallpaper colours or the launcher's own scheme — is the one the icons follow. A tint
     * restated unchanged keeps the warm cache, which is what a caller that re-resolves on every
     * styling sync relies on to stay free.
     *
     * @return true when the tint actually moved, and the cache was therefore dropped.
     */
    public boolean setThemedTint(boolean enabled, int tintColor) {
        return setThemedTint(enabled, tintColor, false, false);
    }

    /**
     * {@link #setThemedTint(boolean, int)} under a named rendering mode and tint source. In
     * Material You mode only an icon's shipped monochrome layer is recoloured (solid in
     * {@code tintColor}) and every other icon keeps its original artwork, so the mode is part of
     * what a render is keyed under — a glass tint restated at the same colour under Material You
     * is a different treatment and drops the cache. {@code systemTint} says the colour came from
     * the system palette rather than the launcher's scheme tint, so a source flip drops the cache
     * even when both resolve to the same colour; a palette move changes the colour itself and so
     * drops it too. Glass callers keep the two-argument form and its shipped token.
     *
     * @return true when the treatment actually moved, and the cache was therefore dropped.
     */
    public boolean setThemedTint(boolean enabled, int tintColor, boolean materialYou,
                                 boolean systemTint) {
        String next = ThemedIconPolicy.cacheToken(enabled, materialYou, tintColor, systemTint);
        if (themedToken.equals(next)) {
            // Same token: an alpha-only difference in the resolved colour is not a new
            // treatment, so the warm cache stands and only the held colour is refreshed.
            themedTintColor = tintColor;
            themedMaterialYou = materialYou;
            return false;
        }
        themedToken = next;
        themedTintColor = tintColor;
        themedMaterialYou = materialYou;
        invalidateAll();
        return true;
    }

    /** The tint token the current renders were keyed under; empty while themed icons are off. */
    @NonNull
    public String themedToken() {
        return themedToken;
    }

    /**
     * The cache key for one render. Pure, so the identity rules can be tested without a cache:
     * the pipeline version, the badge and the pack treatment all change what the pixels look
     * like, and {@code iconPackIdentity} says which pack produced them.
     *
     * <p>{@code entry.iconPackArtwork} stays in the key beside the identity rather than being
     * replaced by it: it is not "which pack" but "was this app's artwork treated at all", and it
     * still selects the saturation nudge in {@link #normalize}. The same app can be untreated in
     * the drawer and treated on a pinned page under one pack configuration.
     */
    @NonNull
    public static String renderKey(@NonNull LauncherAppEntry entry, int sizePx,
                                   @NonNull Badge badge, @Nullable String iconPackIdentity) {
        return renderKey(entry, sizePx, badge, iconPackIdentity, "");
    }

    /**
     * {@link #renderKey(LauncherAppEntry, int, Badge, String)} with the theme tint in the key:
     * the tint changes what the pixels look like exactly as the pack and the badge do, so a
     * render made under one tint must never be served under another.
     */
    @NonNull
    public static String renderKey(@NonNull LauncherAppEntry entry, int sizePx,
                                   @NonNull Badge badge, @Nullable String iconPackIdentity,
                                   @Nullable String themedToken) {
        String themed = themedToken == null ? "" : themedToken;
        return "glass" + RENDER_PIPELINE_VERSION
            + (badge == Badge.CLONE ? "c" : badge == Badge.LINUX ? "x" : "")
            + (entry.iconPackArtwork ? "p" : "")
            + "[" + (iconPackIdentity == null ? "" : iconPackIdentity) + "]"
            + (themed.isEmpty() ? "" : "<" + themed + ">")
            + entry.appRef.stableId() + "@" + sizePx;
    }

    /** The mark an entry earns from what it is: a profile clone, a Linux app, or neither. */
    @NonNull
    public static Badge badgeFor(@NonNull LauncherAppEntry entry) {
        if (entry.appRef.clonedProfile) return Badge.CLONE;
        return com.termux.app.x11.X11Apps.isLinuxApp(entry.appRef) ? Badge.LINUX : Badge.NONE;
    }

    /**
     * The harmonized icon for {@code entry} at {@code sizePx}, from cache when possible.
     *
     * <p>Returns the raw artwork untouched when the size is not yet known ({@code sizePx <= 0}) or
     * when rendering could not produce a bitmap, so a caller always has something to draw.
     */
    @Nullable
    public Drawable icon(@NonNull LauncherAppEntry entry, int sizePx) {
        if (sizePx <= 0) {
            return rawArtwork(entry);
        }
        int startEpoch = epoch;
        String identity = iconPackIdentity;
        String token = themedToken;
        boolean materialYou = themedMaterialYou;
        int tint = themedTintColor;
        Badge badge = badgeFor(entry);
        String key = renderKey(entry, sizePx, badge, identity, token);
        Drawable cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        LauncherIconStore.Artwork artwork = rawArtworkDetailed(entry);
        Drawable raw = artwork.drawable;
        // The mode is named beside the token it was snapshotted with: in Material You an icon
        // without a monochrome layer is OFF (its original artwork), where glass tints it.
        Drawable monoLayer = monochromeLayerFor(entry, raw);
        ThemedIconPolicy.Mode themedMode = ThemedIconPolicy.modeFor(
            !token.isEmpty(), materialYou, monoLayer != null);
        Drawable built = normalize(raw, sizePx, !entry.iconPackArtwork, badge, themedMode, tint,
            monoLayer);
        // A stand-in is rendered for now and never kept: the pack it waits for redraws it.
        if (built != null && !artwork.provisional
            && startEpoch == epoch && identity.equals(iconPackIdentity)
            && token.equals(themedToken)) {
            cache.put(key, built);
        }
        return built != null ? built : raw;
    }

    /**
     * The rendered icon for {@code entry} at {@code sizePx} if it is already held, and null
     * otherwise. Never loads or renders, so it is what the main thread asks while binding a cell:
     * a hit binds now, a miss goes to the worker through {@link #icon}.
     */
    @Nullable
    public Drawable peek(@NonNull LauncherAppEntry entry, int sizePx) {
        if (sizePx <= 0) return null;
        return cache.get(renderKey(entry, sizePx, badgeFor(entry), iconPackIdentity, themedToken));
    }

    /**
     * The untreated artwork for an entry: its own if it carries one, then the store's, then the
     * system default — so a caller always has something to draw.
     */
    @Nullable
    public Drawable rawArtwork(@NonNull LauncherAppEntry entry) {
        return rawArtworkDetailed(entry).drawable;
    }

    @NonNull
    private LauncherIconStore.Artwork rawArtworkDetailed(@NonNull LauncherAppEntry entry) {
        if (entry.icon != null) return LauncherIconStore.Artwork.kept(entry.icon);
        LauncherIconStore.Artwork stored = artworkSource == null
            ? LauncherIconStore.Artwork.kept(null) : artworkSource.artworkDetailed(entry);
        if (stored.drawable != null) return stored;
        Drawable fallback = defaultIconSource.defaultIcon();
        return stored.provisional ? LauncherIconStore.Artwork.standIn(fallback)
            : LauncherIconStore.Artwork.kept(fallback);
    }

    /** Drops every rendered icon; the next bind re-renders at the current treatment. */
    public void invalidateAll() {
        epoch++;
        cache.evictAll();
    }

    /** Bytes currently held. */
    @VisibleForTesting
    public int sizeBytes() {
        return cache.size();
    }

    @VisibleForTesting
    public int evictionCount() {
        return cache.evictionCount();
    }

    /**
     * Renders {@code src} into the launcher's glass treatment at {@code sizePx}: a fixed inset
     * footprint, an optional saturation nudge, an optional clone badge, and a silhouette contact
     * shadow. The result retains its clean pre-shadow artwork for contour extraction.
     */
    @Nullable
    public Drawable normalize(@Nullable Drawable src, int sizePx, boolean tuneSaturation,
                              boolean cloneBadge) {
        return normalize(src, sizePx, tuneSaturation, cloneBadge ? Badge.CLONE : Badge.NONE);
    }

    /** The small mark in an icon's corner that says what kind of app this is. */
    public enum Badge {
        NONE,
        /** A work or clone profile's copy of an app. */
        CLONE,
        /** A Linux app that runs on the display. */
        LINUX
    }

    @Nullable
    public Drawable normalize(@Nullable Drawable src, int sizePx, boolean tuneSaturation,
                              @NonNull Badge badge) {
        return normalize(src, sizePx, tuneSaturation, badge, ThemedIconPolicy.Mode.OFF, 0);
    }

    /**
     * {@link #normalize(Drawable, int, boolean, Badge)} under a theme treatment: a monochrome
     * layer is drawn instead of the composited icon and then filled solid with {@code tintColor},
     * and any other icon is mapped through the tint matrix. A themed render takes no saturation
     * nudge — the tint matrix already spends the colour the nudge was tuning.
     */
    @Nullable
    public Drawable normalize(@Nullable Drawable src, int sizePx, boolean tuneSaturation,
                              @NonNull Badge badge, @NonNull ThemedIconPolicy.Mode themedMode,
                              int tintColor) {
        return normalize(src, sizePx, tuneSaturation, badge, themedMode, tintColor,
            monochromeLayer(src));
    }

    /** {@link #normalize(Drawable, int, boolean, Badge, ThemedIconPolicy.Mode, int)} over a
     *  monochrome layer the caller resolved for this entry (the launcher's own icon, below
     *  API 33, has none to read from the artwork — see {@link #monochromeLayerFor}). */
    private Drawable normalize(@Nullable Drawable src, int sizePx, boolean tuneSaturation,
                               @NonNull Badge badge, @NonNull ThemedIconPolicy.Mode themedMode,
                               int tintColor, @Nullable Drawable monochrome) {
        if (src == null || sizePx <= 0) {
            return src;
        }
        Bitmap cleanArtwork = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas artworkCanvas = new Canvas(cleanArtwork);

        // Keep the prior unification footprint as the normalization baseline for every source,
        // including icon-pack artwork. The native silhouette is never reshaped.
        float inset = sizePx * 0.035f;
        int left = Math.round(inset);
        int top = Math.round(inset);
        int right = Math.round(sizePx - inset);
        int bottom = Math.round(sizePx - inset);
        Rect iconRect = new Rect(left, top, Math.max(left + 1, right), Math.max(top + 1, bottom));

        // The artwork to draw: the monochrome layer when the treatment asks for it and the icon
        // ships one, the composited icon otherwise. An icon promised a layer it does not have
        // falls back to the tinted composite rather than to nothing — the glass answer for a
        // direct caller; the Material You caller in {@link #icon} never promises one, because
        // there an icon without a layer keeps its original artwork instead.
        ThemedIconPolicy.Mode effectiveMode = themedMode;
        Drawable themedSource = src;
        if (effectiveMode == ThemedIconPolicy.Mode.MONOCHROME_LAYER) {
            if (monochrome != null) themedSource = monochrome;
            else effectiveMode = ThemedIconPolicy.Mode.TINTED;
        }

        // Render the source at the footprint size so we can derive a silhouette shadow that follows
        // its native shape (adaptive icons draw their own masked bg+fg here, so shape is preserved).
        // Drawn from a copy where one is cheap: the source is the store's shared artwork, which the
        // main thread may be drawing at its own bounds while this runs on the worker.
        Drawable drawable = drawingCopy(themedSource);
        Bitmap iconBmp = Bitmap.createBitmap(iconRect.width(), iconRect.height(), Bitmap.Config.ARGB_8888);
        Canvas iconCanvas = new Canvas(iconBmp);
        Rect oldBounds = new Rect(drawable.getBounds());
        drawable.setBounds(0, 0, iconBmp.getWidth(), iconBmp.getHeight());
        drawable.draw(iconCanvas);
        drawable.setBounds(oldBounds);

        // Saturation nudge toward the glass vibrancy (match, not grey), then draw the icon. A
        // themed render spends its colour on the tint instead: the composited fallback through
        // the tint matrix, the monochrome layer through the solid fill below.
        Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (effectiveMode == ThemedIconPolicy.Mode.TINTED) {
            iconPaint.setColorFilter(
                new ColorMatrixColorFilter(ThemedIconPolicy.tintColorMatrix(tintColor)));
        } else if (effectiveMode == ThemedIconPolicy.Mode.OFF && tuneSaturation) {
            ColorMatrix saturate = new ColorMatrix();
            saturate.setSaturation(0.92f);
            iconPaint.setColorFilter(new ColorMatrixColorFilter(saturate));
        }
        artworkCanvas.drawBitmap(iconBmp, null, iconRect, iconPaint);
        iconBmp.recycle();
        if (effectiveMode == ThemedIconPolicy.Mode.MONOCHROME_LAYER) {
            drawSolidTint(artworkCanvas, sizePx, tintColor);
        }
        if (badge == Badge.CLONE) drawCloneBadge(artworkCanvas, sizePx);
        else if (badge == Badge.LINUX) drawLinuxBadge(artworkCanvas, sizePx);

        Bitmap display = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas displayCanvas = new Canvas(display);
        drawIconShadow(displayCanvas, cleanArtwork);
        displayCanvas.drawBitmap(cleanArtwork, 0f, 0f,
            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return new RenderedIconDrawable(resources, display, cleanArtwork);
    }

    /**
     * The monochrome layer an adaptive icon ships for themed treatment, or null when it ships
     * none. That layer exists only from API 33 and only on icons that declare one, so every
     * other drawable — and every icon on an older release — answers null and the caller falls
     * back to tinting the composited artwork.
     */
    @Nullable
    @VisibleForTesting
    static Drawable monochromeLayer(@Nullable Drawable source) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && source instanceof AdaptiveIconDrawable) {
            return ((AdaptiveIconDrawable) source).getMonochrome();
        }
        return null;
    }

    /**
     * The monochrome layer to render {@code entry} from: the layer its artwork ships where the
     * platform exposes one, else — for this launcher's own icon only — its adaptive foreground.
     * Our icon ships a monochrome layer too (the v33 adaptive icon), but below API 33 nothing
     * reads it, and on the Android 12 tablet the launcher's own entry stayed full-colour in
     * Material You while every shipped glyph recoloured. Its foreground is a vector glyph made
     * to be tinted as one shape, so it stands in for the layer there; every other app keeps
     * the shipped rule exactly.
     */
    @Nullable
    private Drawable monochromeLayerFor(@NonNull LauncherAppEntry entry,
                                        @Nullable Drawable source) {
        Drawable shipped = monochromeLayer(source);
        if (shipped != null) return shipped;
        return ownGlyphLayer(entry.appRef.packageName, ownPackageName, source);
    }

    /** {@link #monochromeLayerFor}'s fallback, pure so the own-package rule tests on the JVM. */
    @Nullable
    @VisibleForTesting
    static Drawable ownGlyphLayer(@NonNull String entryPackage, @NonNull String ownPackage,
                                  @Nullable Drawable source) {
        if (!ownPackage.equals(entryPackage) || !(source instanceof AdaptiveIconDrawable))
            return null;
        return ((AdaptiveIconDrawable) source).getForeground();
    }

    /**
     * Fills what the monochrome layer drew with solid tint, keeping its alpha: the glyph was
     * drawn to be coloured as one shape, so its shading — usually none — is not preserved the
     * way the tinted composite preserves it.
     */
    private void drawSolidTint(@NonNull Canvas canvas, int sizePx, int tintColor) {
        Paint paint = new Paint();
        paint.setColor(0xFF000000 | (tintColor & 0xFFFFFF));
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawRect(0f, 0f, sizePx, sizePx, paint);
    }

    /**
     * A second instance over the same pixels, so drawing it at other bounds cannot disturb the
     * original; the original itself when the drawable cannot make one.
     */
    @NonNull
    private Drawable drawingCopy(@NonNull Drawable src) {
        Drawable.ConstantState state = src.getConstantState();
        if (state == null) return src;
        try {
            Drawable copy = state.newDrawable(resources);
            return copy != null ? copy : src;
        } catch (RuntimeException e) {
            return src;
        }
    }

    /** Small, neutral double-tile badge that remains legible over both bright and dark icons. */
    private void drawCloneBadge(@NonNull Canvas canvas, int sizePx) {
        float radius = Math.max(dp(6f), sizePx * 0.19f);
        float cx = sizePx - radius - Math.max(dp(1f), sizePx * 0.025f);
        float cy = sizePx - radius - Math.max(dp(1f), sizePx * 0.025f);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xF2FFFFFF);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1f), sizePx * 0.025f));
        paint.setColor(0x70000000);
        canvas.drawCircle(cx, cy, radius - (paint.getStrokeWidth() * 0.5f), paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xD9202020);
        float tile = radius * 0.82f;
        float corner = tile * 0.22f;
        canvas.drawRoundRect(cx - tile * 0.58f, cy - tile * 0.58f,
            cx + tile * 0.22f, cy + tile * 0.22f, corner, corner, paint);
        paint.setColor(0xFF5B6CFF);
        canvas.drawRoundRect(cx - tile * 0.20f, cy - tile * 0.20f,
            cx + tile * 0.60f, cy + tile * 0.60f, corner, corner, paint);
    }

    /**
     * The same disc as the clone badge carrying a prompt — a chevron and a cursor — so a Linux
     * app reads as one at a glance, in the drawer, the dock and the suggestions alike.
     */
    private void drawLinuxBadge(@NonNull Canvas canvas, int sizePx) {
        float radius = Math.max(dp(6f), sizePx * 0.19f);
        float cx = sizePx - radius - Math.max(dp(1f), sizePx * 0.025f);
        float cy = sizePx - radius - Math.max(dp(1f), sizePx * 0.025f);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xF2FFFFFF);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1f), sizePx * 0.025f));
        paint.setColor(0x70000000);
        canvas.drawCircle(cx, cy, radius - (paint.getStrokeWidth() * 0.5f), paint);

        // The chevron: two strokes meeting at the right, set left of centre.
        float stroke = Math.max(dp(1.25f), radius * 0.2f);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(0xD9202020);
        float half = radius * 0.34f;
        float chevronLeft = cx - radius * 0.52f;
        float chevronRight = cx - radius * 0.06f;
        Path chevron = new Path();
        chevron.moveTo(chevronLeft, cy - half);
        chevron.lineTo(chevronRight, cy);
        chevron.lineTo(chevronLeft, cy + half);
        canvas.drawPath(chevron, paint);
        // The cursor: a short bar on the baseline, in the badge accent.
        paint.setColor(0xFF5B6CFF);
        canvas.drawLine(cx + radius * 0.14f, cy + half, cx + radius * 0.56f, cy + half, paint);
    }

    /** Subtle silhouette contact shadow: 3dp feather, 1dp down, 28% black. */
    private void drawIconShadow(@NonNull Canvas canvas, @NonNull Bitmap cleanArtwork) {
        Bitmap alpha = cleanArtwork.extractAlpha();
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(SHADOW_COLOR);
        shadowPaint.setMaskFilter(new BlurMaskFilter(Math.max(1f, dp(3f)), BlurMaskFilter.Blur.NORMAL));
        canvas.drawBitmap(alpha, 0f, dp(1f), shadowPaint);
        alpha.recycle();
    }

    private float dp(float value) {
        return value * resources.getDisplayMetrics().density;
    }
}
