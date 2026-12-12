package com.termux.app.themes;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import com.termux.app.chrome.LiveWallpaperFiles;
import com.termux.app.chrome.WallpaperKind;
import com.termux.app.chrome.wallpaper.WallpaperPickerLogic;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.logger.Logger;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The videos the theme picker offers beside its Live video card: the newest rows of the media
 * library's video collection, read off the main thread while the dialog is already up.
 *
 * <p>The whole video library rather than named folders, behind two bounds. The library is
 * already indexed by the system, so one query replaces a walk of shared storage, and a video
 * the user downloaded lands in it wherever they keep it — a meme in Downloads is indexed beside
 * a camera clip in DCIM, and naming folders would miss whichever of the two it was not. The
 * bounds are the grid's: at most {@link #MAX_VIDEOS} cards, newest first, found by scanning at
 * most {@link #MAX_SCAN} rows past the ones too small or too foreign to set on Home. Anything
 * farther down the library stays reachable through the document-picker card, which is also the
 * whole of what stands here when the library cannot be read: no storage permission, or a store
 * that fails, means no video cards and the dialog exactly as it was.
 */
final class LiveVideoLibrary {

    private static final String LOG_TAG = "LiveVideoLibrary";

    /** The most video cards the picker shows. */
    static final int MAX_VIDEOS = 12;

    /** The most library rows one discovery examines looking for them. */
    static final int MAX_SCAN = 100;

    /** Rows smaller than this are not wallpapers: a truncated download or a thumbnail stub. */
    static final long MIN_SIZE_BYTES = 64 * 1024;

    private LiveVideoLibrary() {}

    /**
     * The newest usable videos in the media library, newest first. Blocking (a provider query):
     * call it off the main thread. Never asks for the storage permission — without the grant the
     * launcher already holds, there are no video cards.
     */
    @WorkerThread
    @NonNull
    static List<ThemePickerEntries.Video> discover(@NonNull Context context) {
        try {
            if (!PermissionUtils.checkPermission(context,
                    Manifest.permission.READ_EXTERNAL_STORAGE)) {
                return Collections.emptyList();
            }
            List<ThemePickerEntries.Video> videos =
                query(context.getContentResolver(), Build.VERSION.SDK_INT);
            return markCurrent(videos, currentFileOrNull(context));
        } catch (RuntimeException e) {
            Logger.logWarn(LOG_TAG, "Listing the media library's videos failed: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    /** The stored Home video, read the cheap way the state lines read it; null when none. */
    @Nullable
    private static File currentFileOrNull(@NonNull Context context) {
        try {
            return LiveWallpaperFiles.currentFile(context);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Newest first, pending rows (still being written) excluded where the store knows them. */
    @WorkerThread
    @NonNull
    private static List<ThemePickerEntries.Video> query(@NonNull ContentResolver resolver,
                                                        int sdk) {
        String[] projection = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE,
        };
        String selection = sdk >= Build.VERSION_CODES.Q
            ? MediaStore.MediaColumns.IS_PENDING + " = 0" : null;
        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";
        List<ThemePickerEntries.Video> videos = new ArrayList<>();
        Cursor cursor = null;
        try {
            cursor = resolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection,
                selection, null, sortOrder);
            if (cursor == null) return videos;
            int scanned = 0;
            while (videos.size() < MAX_VIDEOS && scanned < MAX_SCAN && cursor.moveToNext()) {
                scanned++;
                ThemePickerEntries.Video video = fromRow(cursor.getLong(0),
                    cursor.isNull(1) ? null : cursor.getString(1),
                    cursor.isNull(2) ? 0 : cursor.getLong(2),
                    cursor.isNull(3) ? null : cursor.getString(3));
                if (video != null) videos.add(video);
            }
        } catch (RuntimeException e) {
            Logger.logWarn(LOG_TAG, "Reading the media library's videos failed: " + e.getMessage());
        } finally {
            if (cursor != null) cursor.close();
        }
        return videos;
    }

    /**
     * One library row as a video card, or null when the row names nothing that could be set on
     * Home: no id or name, a file too small to be a wallpaper, or a name and type the live-video
     * pipeline would refuse at pick time — refused here instead, so no card promises a set the
     * pipeline cannot make.
     */
    @Nullable
    static ThemePickerEntries.Video fromRow(long id, @Nullable String name, long sizeBytes,
                                            @Nullable String mimeType) {
        if (id <= 0 || name == null || name.trim().isEmpty()) return null;
        if (sizeBytes < MIN_SIZE_BYTES) return null;
        if (WallpaperPickerLogic.liveVideoExtension(name, mimeType) == null) return null;
        return new ThemePickerEntries.Video(id, name.trim(), sizeBytes, false);
    }

    /**
     * {@code videos} with the one that is set on Home now marked, when exactly one can be it.
     * The stored copy keeps its source's bytes and extension under the name {@code home.<ext>},
     * so size and extension are all that survives of the source to match on; two files matching
     * both mark neither, rather than naming the wrong one set.
     */
    @NonNull
    static List<ThemePickerEntries.Video> markCurrent(
            @NonNull List<ThemePickerEntries.Video> videos, @Nullable File currentFile) {
        if (currentFile == null) return videos;
        long size = currentFile.length();
        String extension = WallpaperKind.extensionOf(currentFile.getName());
        int match = -1;
        int matches = 0;
        for (int i = 0; i < videos.size(); i++) {
            ThemePickerEntries.Video video = videos.get(i);
            if (video.sizeBytes == size
                    && extension.equals(WallpaperKind.extensionOf(video.name))) {
                match = i;
                matches++;
            }
        }
        if (matches != 1) return videos;
        List<ThemePickerEntries.Video> marked = new ArrayList<>(videos);
        ThemePickerEntries.Video video = marked.get(match);
        marked.set(match, new ThemePickerEntries.Video(video.id, video.name, video.sizeBytes, true));
        return marked;
    }
}
