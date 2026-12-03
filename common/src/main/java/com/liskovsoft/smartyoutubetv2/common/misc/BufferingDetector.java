package com.liskovsoft.smartyoutubetv2.common.misc;

import androidx.annotation.NonNull;

import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

public class BufferingDetector {
    private static final long BUFFERING_WINDOW_MS = 60_000;
    // Start of playback: keep a long threshold (PoToken attestation, slow client start)
    private static final long BUFFERING_DURATION_MS = 20_000;
    // DumbTube: once the video has played, react much faster to a mid-video stall
    private static final long BUFFERING_DURATION_PLAYING_MS = 8_000;
    
    private long mBeginTimeMs;
    private long mStartTimeMs;
    private long mTotalDurationMs;
    private final Runnable mOnLongBuffering = this::onLongBuffering;
    private final OnLongBuffering mCallback;
    private boolean mIsPlayable;

    public interface OnLongBuffering {
        void onLongBuffering();
    }

    public BufferingDetector(@NonNull OnLongBuffering callback) {
        mCallback = callback;
    }

    public void onStartBuffering() {
        long currentTimeMs = System.currentTimeMillis();
        if (currentTimeMs - mBeginTimeMs > BUFFERING_WINDOW_MS) {
            mBeginTimeMs = currentTimeMs;
            mTotalDurationMs = 0;
        }
        mStartTimeMs = currentTimeMs;
        long thresholdMs = mIsPlayable ? BUFFERING_DURATION_PLAYING_MS : BUFFERING_DURATION_MS;
        Utils.postDelayed(mOnLongBuffering, Math.max(0, thresholdMs - mTotalDurationMs));
    }

    public void onStopBuffering() {
        Utils.removeCallbacks(mOnLongBuffering);
        if (mStartTimeMs > 0) {
            long stopTimeMs = System.currentTimeMillis();
            mTotalDurationMs += (stopTimeMs - mStartTimeMs);
            mStartTimeMs = 0;
        }
        mIsPlayable = true;
    }

    public void start() {
        mIsPlayable = false;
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

    private void onLongBuffering() {
        reset();
        mCallback.onLongBuffering();
    }
}
