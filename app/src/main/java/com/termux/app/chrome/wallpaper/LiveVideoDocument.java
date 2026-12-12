package com.termux.app.chrome.wallpaper;

import android.content.Context;
import android.content.Intent;

import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

/**
 * Picks one video through the system document picker, with the device's whole shared storage
 * on offer rather than only the media roots: the primary "Internal storage" root is an
 * advanced root ({@code DocumentsContract.Root.FLAG_ADVANCED}) that the picker hides unless
 * the caller asks for it, so downloads and app folders would be unreachable.
 * {@link #EXTRA_SHOW_ADVANCED} (a hidden {@code DocumentsContract} extra every file
 * manager-style app sends) asks for it; both spellings it has had are sent.
 *
 * <p>No persistable grant is requested: the caller copies the video into its own files
 * inside the result callback, so nothing reads the content URI again afterwards.
 * {@link Intent#CATEGORY_OPENABLE} keeps virtual documents (ones that cannot be opened as a
 * byte stream) out of the list, since the copy step needs the bytes. Mirrors
 * {@code OpenFontDocument}, for the same reasons.
 */
public final class LiveVideoDocument extends ActivityResultContracts.OpenDocument {

    /** {@code DocumentsContract.EXTRA_SHOW_ADVANCED} as current releases name it. */
    static final String EXTRA_SHOW_ADVANCED = "android.provider.extra.SHOW_ADVANCED";
    /** The name the same extra had in earlier releases, which some picker builds still read. */
    static final String EXTRA_SHOW_ADVANCED_LEGACY = "android.content.extra.SHOW_ADVANCED";

    /** The types to launch this contract with: any video a provider can serve. */
    private static final String[] VIDEO_MIME_TYPES = {"video/*"};

    /** The types to launch this contract with. */
    @NonNull
    public static String[] mimeTypes() {
        return VIDEO_MIME_TYPES.clone();
    }

    @NonNull
    @Override
    public Intent createIntent(@NonNull Context context, @NonNull String[] input) {
        Intent intent = super.createIntent(context, input);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(EXTRA_SHOW_ADVANCED, true);
        intent.putExtra(EXTRA_SHOW_ADVANCED_LEGACY, true);
        return intent;
    }
}
