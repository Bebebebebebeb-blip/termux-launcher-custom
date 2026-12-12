package com.termux.app.chrome;

import android.content.Context;
import android.graphics.Rect;
import android.media.MediaPlayer;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.shared.logger.Logger;

import java.io.File;

/**
 * The moving wallpaper layer: a {@link SurfaceView} playing the stored Home video on a loop,
 * behind the chrome and behind the poster backdrop.
 *
 * <p>The video is decoded straight onto its surface — no frame is ever copied into a bitmap on
 * the way — and cropped to cover this view, so it meets the screen the way a still wallpaper
 * does. The poster backdrop above it carries the dim, and before the first frame is ready it
 * carries the picture too: this layer only counts as live once the player has prepared, and a
 * decode failure hides the layer outright, leaving the poster standing. Playback follows the
 * host activity ({@link #onHostResume()}, {@link #onHostPause()}, {@link #onHostStop()}) and the
 * reduced-motion setting; nothing plays or decodes while nobody is looking at the launcher.</p>
 */
public final class LiveWallpaperView extends FrameLayout implements SurfaceHolder.Callback {

    private static final String LOG_TAG = "LiveWallpaperView";

    @NonNull private final SurfaceView mSurface;

    @Nullable private Runnable mOnLiveStateChangedListener;
    @Nullable private File mVideoFile;
    @Nullable private String mVideoSignature;
    @Nullable private MediaPlayer mPlayer;

    private boolean mSurfaceReady;
    private boolean mPrepared;
    private boolean mFailed;
    private boolean mHostResumed;
    private boolean mReducedMotion;
    private boolean mLastNotifiedActive;

    private int mVideoWidth;
    private int mVideoHeight;
    private int mSurfaceWidth;
    private int mSurfaceHeight;

    public LiveWallpaperView(@NonNull Context context) {
        super(context);
        mSurface = new SurfaceView(context);
        init();
    }

    public LiveWallpaperView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mSurface = new SurfaceView(context);
        init();
    }

    private void init() {
        // The cover crop runs past this view's edges under the transparent system bars, like the
        // backdrop's frame does; the no-clip chain above carries it there.
        setClipChildren(false);
        setVisibility(GONE);
        mSurface.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        mSurface.getHolder().addCallback(this);
        addView(mSurface, new LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Told on the main thread whenever {@link #isLiveActive()} changes value. */
    public void setOnLiveStateChangedListener(@Nullable Runnable listener) {
        mOnLiveStateChangedListener = listener;
    }

    /** Reduced motion: the video keeps its frame but does not move. */
    public void setReducedMotionEnabled(boolean enabled) {
        if (mReducedMotion == enabled) return;
        mReducedMotion = enabled;
        updatePlayback();
    }

    /**
     * Points the layer at {@code file} (null takes it away). The same file, at the same size and
     * mtime, is not reloaded: a refresh on every arrival must not restart the loop.
     */
    public void setVideoFile(@Nullable File file) {
        String signature = file == null ? null : signatureOf(file);
        if (signature == null ? mVideoSignature == null : signature.equals(mVideoSignature)) {
            if (file == null || mFailed) {
                setVisibility(GONE);
            } else {
                setVisibility(VISIBLE);
            }
            updatePlayback();
            return;
        }
        releasePlayer();
        mVideoFile = file != null && file.isFile() && file.length() > 0 ? file : null;
        mVideoSignature = mVideoFile == null ? null : signature;
        mFailed = false;
        mVideoWidth = 0;
        mVideoHeight = 0;
        setVisibility(mVideoFile == null ? GONE : VISIBLE);
        notifyIfActiveChanged();
        updatePlayback();
    }

    /**
     * True while a prepared, moving video is on the surface: the poster backdrop should stand
     * down. Under reduced motion the player holds its frame and the poster — the same first
     * frame, already drawn by the still pipeline — carries the wall instead.
     */
    public boolean isLiveActive() {
        return mPlayer != null && mPrepared && !mFailed && mVideoFile != null && !mReducedMotion;
    }

    /** The host came to the front: play, if there is something to play. */
    public void onHostResume() {
        mHostResumed = true;
        updatePlayback();
    }

    /** The host is being covered: hold the frame, stop decoding. */
    public void onHostPause() {
        mHostResumed = false;
        updatePlayback();
    }

    /** The host went away entirely: give the decoder back until the next arrival. */
    public void onHostStop() {
        mHostResumed = false;
        releasePlayerSilently();
    }

    /** Releases the player for good (the host is going away). */
    public void release() {
        mHostResumed = false;
        releasePlayerSilently();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updatePlayback();
    }

    @Override
    protected void onDetachedFromWindow() {
        mHostResumed = false;
        releasePlayerSilently();
        super.onDetachedFromWindow();
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        mSurfaceReady = true;
        if (mPlayer != null) {
            try {
                mPlayer.setSurface(holder.getSurface());
            } catch (RuntimeException e) {
                failPlayer("setting the playback surface failed: " + e.getMessage());
                return;
            }
        }
        updatePlayback();
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        layoutSurfaceChild();
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        mSurfaceReady = false;
        releasePlayerSilently();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutSurfaceChild();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        layoutSurfaceChild();
    }

    /**
     * Sizes the surface view to the video's cover crop of this view. Only a size change touches
     * the layout params; the offset is a translation, so laying out never asks for another layout.
     */
    private void layoutSurfaceChild() {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;
        Rect cover = coverRect(width, height, mVideoWidth, mVideoHeight);
        if (cover.width() != mSurfaceWidth || cover.height() != mSurfaceHeight) {
            mSurfaceWidth = cover.width();
            mSurfaceHeight = cover.height();
            mSurface.setLayoutParams(new LayoutParams(cover.width(), cover.height()));
        }
        mSurface.setTranslationX(cover.left);
        mSurface.setTranslationY(cover.top);
    }

    /** The rect the video fills when it covers the container, cropped equally on both sides. */
    @VisibleForTesting
    @NonNull
    static Rect coverRect(int containerWidth, int containerHeight, int videoWidth, int videoHeight) {
        if (containerWidth <= 0 || containerHeight <= 0) return new Rect();
        if (videoWidth <= 0 || videoHeight <= 0) {
            return new Rect(0, 0, containerWidth, containerHeight);
        }
        float scale = Math.max((float) containerWidth / videoWidth,
            (float) containerHeight / videoHeight);
        int width = Math.max(containerWidth, (int) Math.ceil(videoWidth * scale));
        int height = Math.max(containerHeight, (int) Math.ceil(videoHeight * scale));
        return new Rect((containerWidth - width) / 2, (containerHeight - height) / 2,
            (containerWidth - width) / 2 + width, (containerHeight - height) / 2 + height);
    }

    private void updatePlayback() {
        if (mVideoFile == null || mFailed) {
            notifyIfActiveChanged();
            return;
        }
        if (mPlayer == null) {
            createPlayerIfNeeded();
            notifyIfActiveChanged();
            return;
        }
        if (!mPrepared) {
            notifyIfActiveChanged();
            return;
        }
        try {
            boolean shouldPlay = mHostResumed && mSurfaceReady && !mReducedMotion;
            if (shouldPlay) {
                if (!mPlayer.isPlaying()) mPlayer.start();
            } else if (mPlayer.isPlaying()) {
                mPlayer.pause();
            }
        } catch (RuntimeException e) {
            failPlayer("playback failed: " + e.getMessage());
            return;
        }
        notifyIfActiveChanged();
    }

    private void createPlayerIfNeeded() {
        if (mPlayer != null || mVideoFile == null || !mSurfaceReady || mFailed) return;
        MediaPlayer player = null;
        try {
            player = new MediaPlayer();
            player.setSurface(mSurface.getHolder().getSurface());
            player.setDataSource(mVideoFile.getAbsolutePath());
            player.setLooping(true);
            player.setVolume(0f, 0f);
            player.setOnPreparedListener(mp -> {
                mPrepared = true;
                mVideoWidth = Math.max(0, mp.getVideoWidth());
                mVideoHeight = Math.max(0, mp.getVideoHeight());
                layoutSurfaceChild();
                setVisibility(VISIBLE);
                updatePlayback();
            });
            player.setOnVideoSizeChangedListener((mp, width, height) -> {
                mVideoWidth = Math.max(0, width);
                mVideoHeight = Math.max(0, height);
                layoutSurfaceChild();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                failPlayer("the video could not be played (error " + what + ", " + extra + ")");
                return true;
            });
            mPlayer = player;
            player.prepareAsync();
        } catch (Exception | OutOfMemoryError e) {
            if (player != null) {
                try {
                    player.release();
                } catch (RuntimeException ignored) {
                }
                if (mPlayer == player) mPlayer = null;
            }
            failPlayer("preparing the live wallpaper failed: " + e.getMessage());
        }
    }

    /** A failed decode is final for this file: hide the layer and let the poster stand. */
    private void failPlayer(@NonNull String message) {
        Logger.logWarn(LOG_TAG, "Live wallpaper: " + message);
        mFailed = true;
        releasePlayer();
        setVisibility(GONE);
        notifyIfActiveChanged();
    }

    /**
     * Releases without telling the listener: the host is stopping, detaching or losing its
     * surface, so a backdrop pass now would only dress a window nobody is looking at. The next
     * arrival refreshes the backdrop itself, and a prepared player tells the listener then.
     */
    private void releasePlayerSilently() {
        releasePlayer();
        mLastNotifiedActive = isLiveActive();
    }

    private void releasePlayer() {
        if (mPlayer != null) {
            try {
                mPlayer.release();
            } catch (RuntimeException ignored) {
            }
            mPlayer = null;
        }
        mPrepared = false;
    }

    private void notifyIfActiveChanged() {
        boolean active = isLiveActive();
        if (active == mLastNotifiedActive) return;
        mLastNotifiedActive = active;
        Runnable listener = mOnLiveStateChangedListener;
        if (listener != null) listener.run();
    }

    @NonNull
    private static String signatureOf(@NonNull File file) {
        return file.getAbsolutePath() + '\n' + file.length() + '\n' + file.lastModified();
    }
}
