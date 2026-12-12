package com.termux.app.chrome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import com.termux.shared.logger.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The live wallpaper's own files: the Home video the launcher plays behind its chrome, and the
 * poster that stands in for it before the first frame and whenever playback cannot run.
 *
 * <p>The video is a copy, kept as {@code wallpaper/live/home.<ext>} with the source's extension:
 * the source may live anywhere the user keeps it, and a wallpaper set must not move or hold the
 * user's file hostage. The poster never replaces the still pipeline — it is extracted once, at
 * set time, and handed to that pipeline as an ordinary picture, so the glass, the exact copy and
 * the lock screen all keep working from a frame while the moving frames play underneath.</p>
 *
 * <p>Blocking file and decoder work: every method here is for a worker thread, except
 * {@link #currentFile}, which is one directory scan of known names and runs on arrival.</p>
 */
public final class LiveWallpaperFiles {

    private static final String LOG_TAG = "LiveWallpaperFiles";

    /** The longest side of a poster, in pixels: enough for the lock screen and the glass crops. */
    private static final int MAX_POSTER_DIMENSION = 2560;

    /** The extensions a stored Home video may carry, in the order {@link #currentFile} asks. */
    private static final String[] EXTENSIONS = {".mp4", ".webm", ".mov", ".m4v", ".3gp"};

    private LiveWallpaperFiles() {}

    /** The directory holding the Home video. */
    @NonNull
    private static File directory(@NonNull Context context) {
        return new File(new File(context.getFilesDir(), "wallpaper"), "live");
    }

    /** The stored Home video, or null when no live wallpaper is set. */
    @Nullable
    public static File currentFile(@NonNull Context context) {
        File dir = directory(context);
        if (!dir.isDirectory()) return null;
        for (String ext : EXTENSIONS) {
            File candidate = new File(dir, "home" + ext);
            if (candidate.isFile() && candidate.length() > 0) return candidate;
        }
        return null;
    }

    /**
     * Copies {@code source} in as the Home video, replacing any video stored before. The copy is
     * staged beside its target and renamed over it, so a reader never sees half a file.
     *
     * @return true when the copy is in place and readable as a non-empty file
     */
    @WorkerThread
    public static boolean store(@NonNull Context context, @NonNull File source) {
        if (!source.isFile() || source.length() == 0) return false;
        String ext = WallpaperKind.extensionOf(source.getName());
        if (!WallpaperKind.isVideoExtension(ext)) ext = ".mp4";
        File dir = directory(context);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Logger.logError(LOG_TAG, "Could not create the live wallpaper directory");
            return false;
        }
        File target = new File(dir, "home" + ext);
        File staged = new File(dir, "home" + ext + ".tmp");
        try {
            copy(source, staged);
            if (!replace(staged, target)) return false;
        } catch (IOException e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Storing the live wallpaper failed", e);
            return false;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            staged.delete();
        }
        clearOtherExtensions(dir, target);
        return target.isFile() && target.length() > 0;
    }

    /** Removes the stored Home video, if any. A set picture is a still again from here on. */
    @WorkerThread
    public static void clear(@NonNull Context context) {
        File dir = directory(context);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            String name = file.getName();
            if (name.startsWith("home.") || name.equals("poster.jpg")) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    /**
     * Extracts the video's first frame as a JPEG temp file in the cache directory, with the
     * video's rotation applied and the longest side capped at {@link #MAX_POSTER_DIMENSION}. The
     * caller deletes the file once the ordinary picture pipeline has taken its copy.
     *
     * @return the poster file, or null when Android cannot read a frame from the video
     */
    @WorkerThread
    @Nullable
    public static File extractPosterToTemp(@NonNull Context context, @NonNull File video) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        Bitmap frame = null;
        Bitmap oriented = null;
        Bitmap poster = null;
        File out = null;
        try {
            retriever.setDataSource(video.getAbsolutePath());
            frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame == null) frame = retriever.getFrameAtTime();
            if (frame == null) return null;
            oriented = rotated(frame, rotationDegrees(retriever));
            poster = capped(oriented);
            out = File.createTempFile("live-wallpaper-poster-", ".jpg", context.getCacheDir());
            boolean encoded;
            try (OutputStream stream = new FileOutputStream(out, false)) {
                encoded = poster.compress(Bitmap.CompressFormat.JPEG, 92, stream);
                stream.flush();
            }
            if (!encoded || !out.isFile() || out.length() == 0) {
                //noinspection ResultOfMethodCallIgnored
                out.delete();
                return null;
            }
            return out;
        } catch (Exception | OutOfMemoryError e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Reading the live wallpaper's first frame failed", e);
            if (out != null) {
                //noinspection ResultOfMethodCallIgnored
                out.delete();
            }
            return null;
        } finally {
            recycleDistinct(poster, oriented, frame);
            try {
                retriever.release();
            } catch (IOException | RuntimeException ignored) {
            }
        }
    }

    /**
     * The first frame of the video at {@code uri}, scaled so its longest side is at most
     * {@code maxSidePx} with the video's rotation applied — a card thumbnail, not a poster: the
     * caller owns the returned bitmap. Where the platform can scale while decoding it is asked
     * to; either way the frame is capped here before it is handed back, and every intermediate
     * frame is recycled.
     *
     * @return the thumbnail, or null when Android cannot read a frame from the video
     */
    @WorkerThread
    @Nullable
    public static Bitmap firstFrameThumbnail(@NonNull Context context, @NonNull Uri uri,
                                             int maxSidePx) {
        int maxSide = Math.max(1, maxSidePx);
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        Bitmap frame = null;
        Bitmap oriented = null;
        try {
            retriever.setDataSource(context.getApplicationContext(), uri);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxSide, maxSide);
            }
            if (frame == null) {
                frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            }
            if (frame == null) return null;
            oriented = rotated(frame, rotationDegrees(retriever));
            Bitmap thumbnail = capped(oriented, maxSide);
            recycleIfDistinct(frame, thumbnail);
            recycleIfDistinct(oriented, thumbnail);
            return thumbnail;
        } catch (Exception | OutOfMemoryError e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Reading the video's first frame failed", e);
            recycleIfDistinct(frame, null);
            recycleIfDistinct(oriented, null);
            return null;
        } finally {
            try {
                retriever.release();
            } catch (IOException | RuntimeException ignored) {
            }
        }
    }

    /** The video's display size in pixels (rotation applied), or null when unreadable. */
    @WorkerThread
    @Nullable
    public static Rect videoBounds(@NonNull File video) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(video.getAbsolutePath());
            int width = metadataInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            int height = metadataInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            if (width <= 0 || height <= 0) return null;
            int rotation = rotationDegrees(retriever);
            if (rotation == 90 || rotation == 270) {
                int swap = width;
                width = height;
                height = swap;
            }
            return new Rect(0, 0, width, height);
        } catch (Exception | OutOfMemoryError e) {
            Logger.logWarn(LOG_TAG, "Reading the live wallpaper's size failed: " + e.getMessage());
            return null;
        } finally {
            try {
                retriever.release();
            } catch (IOException | RuntimeException ignored) {
            }
        }
    }

    private static int rotationDegrees(@NonNull MediaMetadataRetriever retriever) {
        int degrees = metadataInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
        degrees %= 360;
        if (degrees < 0) degrees += 360;
        return degrees;
    }

    private static int metadataInt(@NonNull MediaMetadataRetriever retriever, int key) {
        try {
            String value = retriever.extractMetadata(key);
            return value == null ? 0 : Integer.parseInt(value.trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @NonNull
    private static Bitmap rotated(@NonNull Bitmap frame, int degrees) {
        if (degrees == 0) return frame;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(frame, 0, 0, frame.getWidth(), frame.getHeight(), matrix, true);
    }

    @NonNull
    private static Bitmap capped(@NonNull Bitmap source) {
        return capped(source, MAX_POSTER_DIMENSION);
    }

    @NonNull
    private static Bitmap capped(@NonNull Bitmap source, int maxSidePx) {
        int longest = Math.max(source.getWidth(), source.getHeight());
        if (longest <= maxSidePx || longest <= 0) return source;
        float scale = (float) maxSidePx / longest;
        int width = Math.max(1, Math.round(source.getWidth() * scale));
        int height = Math.max(1, Math.round(source.getHeight() * scale));
        return Bitmap.createScaledBitmap(source, width, height, true);
    }

    private static void recycleIfDistinct(@Nullable Bitmap bitmap, @Nullable Bitmap keep) {
        if (bitmap != null && bitmap != keep && !bitmap.isRecycled()) bitmap.recycle();
    }

    private static void recycleDistinct(@Nullable Bitmap... bitmaps) {
        for (int i = 0; i < bitmaps.length; i++) {
            Bitmap bitmap = bitmaps[i];
            if (bitmap == null) continue;
            boolean duplicate = false;
            for (int j = 0; j < i; j++) {
                if (bitmaps[j] == bitmap) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate && !bitmap.isRecycled()) bitmap.recycle();
        }
    }

    private static void clearOtherExtensions(@NonNull File dir, @NonNull File kept) {
        for (String ext : EXTENSIONS) {
            File other = new File(dir, "home" + ext);
            if (!other.equals(kept)) {
                //noinspection ResultOfMethodCallIgnored
                other.delete();
            }
        }
    }

    /** Renames {@code staged} over {@code target}, replacing an earlier video of the same name. */
    private static boolean replace(@NonNull File staged, @NonNull File target) throws IOException {
        if (target.isFile() && staged.getAbsolutePath().equals(target.getAbsolutePath())) return true;
        if (staged.renameTo(target)) return true;
        //noinspection ResultOfMethodCallIgnored
        target.delete();
        if (staged.renameTo(target)) return true;
        copy(staged, target);
        return target.isFile() && target.length() == staged.length();
    }

    private static void copy(@NonNull File from, @NonNull File to) throws IOException {
        try (InputStream in = new FileInputStream(from);
             OutputStream out = new FileOutputStream(to, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            out.flush();
        }
    }
}
