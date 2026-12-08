package com.liskovsoft.smartyoutubetv2.common.misc;

import android.os.SystemClock;
import android.util.Log;

/**
 * DumbTube: measures the phases between the click on a video and the first frame.<br/>
 * Read them with: adb logcat -s DumbStart
 */
public final class DumbTiming {
    private static final String TAG = "DumbStart";
    private static long sStartMs;
    private static boolean sIsFirstFrameLogged = true;

    private DumbTiming() {
    }

    public static void start(String videoId) {
        sStartMs = SystemClock.elapsedRealtime();
        sIsFirstFrameLogged = false;
        Log.i(TAG, "---- video " + videoId);
    }

    public static void mark(String phase) {
        if (sStartMs == 0 || sIsFirstFrameLogged) {
            return;
        }

        Log.i(TAG, String.format("+%5d ms  %s", SystemClock.elapsedRealtime() - sStartMs, phase));
    }

    public static void firstFrame() {
        if (!sIsFirstFrameLogged) {
            mark("PRIMO FOTOGRAMMA");
            sIsFirstFrameLogged = true;
        }
    }
}
