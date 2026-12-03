package com.liskovsoft.smartyoutubetv2.common.misc;

import androidx.annotation.NonNull;

import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

/**
 * Detects a stall: too much buffering accumulated within a time window.
 * <br/>
 * DumbTube changes:
 * <ul>
 *     <li>three thresholds: start of playback (long, PoToken attestation), after a seek (medium), mid-video (short)</li>
 *     <li>FIX: pausing during the initial load no longer marks the video as playable</li>
 *     <li>FIX: a repeated buffering event no longer restarts the timer (time already spent buffering was lost)</li>
 * </ul>
 */
public class BufferingDetector {
    private static final long BUFFERING_WINDOW_MS = 60_000;
    // Start of playback: keep a long threshold (PoToken attestation, slow client start)
    private static final long BUFFERING_DURATION_MS = 20_000;
    // After a seek the player has to refill the buffer from scratch
    private static final long BUFFERING_DURATION_SEEK_MS = 14_000;
    // Mid-video: react fast
    private static final long BUFFERING_DURATION_PLAYING_MS = 8_000;

    private long mBeginTimeMs;
    private long mStartTimeMs;
    private long mTotalDurationMs;
    private final Runnable mOnLongBuffering = this::onLongBuffering;
    private final OnLongBuffering mCallback;
    private boolean mIsPlayable;
    private boolean mIsAfterSeek;

    public interface OnLongBuffering {
        void onLongBuffering();
    }

    public BufferingDetector(@NonNull OnLongBuffering callback) {
        mCallback = callback;
    }

    public void onStartBuffering() {
        if (isBuffering()) {
            // FIX: already counting, keep the running timer
            return;
        }

        long currentTimeMs = System.currentTimeMillis();
        if (currentTimeMs - mBeginTimeMs > BUFFERING_WINDOW_MS) {
            mBeginTimeMs = currentTimeMs;
            mTotalDurationMs = 0;
        }
        mStartTimeMs = currentTimeMs;
        Utils.postDelayed(mOnLongBuffering, Math.max(0, getThresholdMs() - mTotalDurationMs));
    }

    /**
     * Called after a seek. Resets the stats and starts counting with the 'seek' threshold.
     */
    public void onSeek() {
        reset();
        mIsAfterSeek = true;
        onStartBuffering();
    }

    /**
     * Playback is running
     */
    public void onPlaying() {
        stopCounting();
        mIsPlayable = true;
        mIsAfterSeek = false;
    }

    /**
     * Playback paused by the user (doesn't mean the video was playable)
     */
    public void onPaused() {
        stopCounting();
    }

    /**
     * Kept for compatibility
     */
    public void onStopBuffering() {
        onPlaying();
    }

    public void start() {
        mIsPlayable = false;
        mIsAfterSeek = false;
        reset();
    }

    /**
     * Reset buffering stats
     */
    public void reset() {
        mBeginTimeMs = mStartTimeMs = mTotalDurationMs = 0;
        Utils.removeCallbacks(mOnLongBuffering);
    }

    public boolean isPlayable() {
        return mIsPlayable;
    }

    public boolean isBuffering() {
        return mStartTimeMs > 0;
    }

    private long getThresholdMs() {
        if (!mIsPlayable) {
            return BUFFERING_DURATION_MS;
        }

        return mIsAfterSeek ? BUFFERING_DURATION_SEEK_MS : BUFFERING_DURATION_PLAYING_MS;
    }

    private void stopCounting() {
        Utils.removeCallbacks(mOnLongBuffering);
        if (mStartTimeMs > 0) {
            long stopTimeMs = System.currentTimeMillis();
            mTotalDurationMs += (stopTimeMs - mStartTimeMs);
            mStartTimeMs = 0;
        }
    }

    private void onLongBuffering() {
        reset();
        mCallback.onLongBuffering();
    }
}
