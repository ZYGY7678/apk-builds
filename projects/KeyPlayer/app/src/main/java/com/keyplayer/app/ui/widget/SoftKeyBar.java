package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;

/**
 * פס המקשים הרכים: שמאל / מרכז (OK) / ימין. תמיד ממוקם פיזית (LTR),
 * כדי שהתווית תהיה מעל המקש הפיזי הנכון.
 */
public class SoftKeyBar extends LinearLayout {
    private final TextView left, center, right;

    public SoftKeyBar(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setBackgroundColor(Theme.surface);
        left = label(c, Gravity.LEFT | Gravity.CENTER_VERTICAL, Theme.text);
        center = label(c, Gravity.CENTER, Theme.accent);
        right = label(c, Gravity.RIGHT | Gravity.CENTER_VERTICAL, Theme.text);
        addView(left, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        addView(center, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        addView(right, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
    }

    private TextView label(Context c, int gravity, int color) {
        TextView t = new TextView(c);
        t.setTextSize(12);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setSingleLine(true);
        t.setPadding(Dp.px(10), 0, Dp.px(10), 0);
        return t;
    }

    public void set(String l, String c, String r) {
        left.setText(l == null ? "" : l);
        center.setText(c == null ? "" : c);
        right.setText(r == null ? "" : r);
    }
}