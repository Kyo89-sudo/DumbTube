package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * DumbTube: one-time flags in their own preferences file.<br/>
 * Kept out of SmartTube's positional pref strings, so an upstream setting added at the same index can't collide.
 */
public final class DumbFlags {
    private static final String PREFS_NAME = "dumbtube_flags";
    public static final String BUFFER_FIXED = "buffer_fixed";
    public static final String SIDEBAR_APPLIED = "sidebar_applied";

    private DumbFlags() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isSet(Context context, String flag) {
        return prefs(context).getBoolean(flag, false);
    }

    public static void set(Context context, String flag) {
        prefs(context).edit().putBoolean(flag, true).apply();
    }
}
