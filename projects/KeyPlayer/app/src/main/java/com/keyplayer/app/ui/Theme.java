package com.keyplayer.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.TextView;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.util.Dp;

/**
 * צבעי האפליקציה (לילה: רקע שחור, טקסט לבן, הדגשה ירוק מנטה. יום: הפוך).
 * חייבים לקרוא ל-load() לפני בניית כל View. החלפת מצב: setNight() ואז recreate().
 */
public final class Theme {
    public static boolean night = true;
    public static int bg, surface, text, dim, accent, focusFill, scrim, onAccent;

    private Theme() {}

    public static void load(Context c) {
        night = Prefs.isNight(c);
        apply();
    }

    public static void setNight(Context c, boolean value) {
        Prefs.setNight(c, value);
        night = value;
        apply();
    }

    private static void apply() {
        if (night) {
            bg = 0xFF000000;
            surface = 0xFF161616;
            text = 0xFFFFFFFF;
            dim = 0xFF9A9A9A;
            accent = 0xFF3DDC97;
            focusFill = 0xFF0F3A29;
            scrim = 0xB3000000;
            onAccent = 0xFF000000;
        } else {
            bg = 0xFFFFFFFF;
            surface = 0xFFF0F0F0;
            text = 0xFF111111;
            dim = 0xFF666666;
            accent = 0xFF00935C;
            focusFill = 0xFFCFF1E1;
            scrim = 0x80000000;
            onAccent = 0xFFFFFFFF;
        }
    }

    public static GradientDrawable round(int fill, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Dp.px(radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable d = round(fill, radiusDp);
        d.setStroke(Dp.px(strokeDp), stroke);
        return d;
    }

    /**
     * רקע אחיד לכל רכיב שניתן לפוקוס: במצב פוקוס (או selected) מסגרת ירוקה וצבע רקע.
     * כל מסך בהמשך חייב להשתמש בזה כדי שהפוקוס ייראה זהה בכל מקום.
     */
    public static StateListDrawable focusBackground() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                roundStroke(focusFill, accent, 2, 10));
        s.addState(new int[]{android.R.attr.state_selected},
                roundStroke(focusFill, accent, 2, 10));
        s.addState(new int[]{}, round(surface, 10));
        return s;
    }

    /** שורה סטנדרטית שניתנת לפוקוס. */
    public static void styleRow(TextView row) {
        row.setFocusable(true);
        row.setTextColor(text);
        row.setTextSize(15);
        row.setMinHeight(Dp.px(40));
        row.setPadding(Dp.px(12), Dp.px(6), Dp.px(12), Dp.px(6));
        row.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        row.setBackground(focusBackground());
    }
}