package com.keyplayer.app.util;

import android.content.Context;

/** המרת dp לפיקסלים. מאותחל פעם אחת ב-MainActivity.onCreate. */
public final class Dp {
    private static float density = 1f;

    private Dp() {}

    public static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    public static int px(float dp) {
        return Math.round(dp * density);
    }
}