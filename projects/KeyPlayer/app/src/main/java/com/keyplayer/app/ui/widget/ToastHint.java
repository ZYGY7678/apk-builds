package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;

/** הודעה קצרה שנעלמת לבד (חיווי לפעולות, במקום Toast של המערכת). */
public class ToastHint extends TextView {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hide = new Runnable() {
        @Override public void run() { setVisibility(View.GONE); }
    };

    public ToastHint(Context c) {
        super(c);
        setTextColor(Theme.onAccent);
        setTextSize(13);
        setGravity(Gravity.CENTER);
        setPadding(Dp.px(14), Dp.px(7), Dp.px(14), Dp.px(7));
        setBackground(Theme.round(Theme.accent, 16));
        setVisibility(View.GONE);
    }

    public void show(String message) {
        setText(message);
        setVisibility(View.VISIBLE);
        bringToFront();
        handler.removeCallbacks(hide);
        handler.postDelayed(hide, 1600);
    }
}