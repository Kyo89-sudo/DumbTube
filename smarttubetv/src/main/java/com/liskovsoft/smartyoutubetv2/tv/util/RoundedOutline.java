package com.liskovsoft.smartyoutubetv2.tv.util;

import android.annotation.TargetApi;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;

/**
 * DumbTube: rounded corners for cards. Loaded only on API 21+.
 */
@TargetApi(21)
public class RoundedOutline extends ViewOutlineProvider {
    private final float mRadiusPx;

    public RoundedOutline(float radiusPx) {
        mRadiusPx = radiusPx;
    }

    @Override
    public void getOutline(View view, Outline outline) {
        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mRadiusPx);
    }

    public static void apply(View view, float radiusDp) {
        float radiusPx = radiusDp * view.getResources().getDisplayMetrics().density;
        view.setOutlineProvider(new RoundedOutline(radiusPx));
        view.setClipToOutline(true);
    }
}
