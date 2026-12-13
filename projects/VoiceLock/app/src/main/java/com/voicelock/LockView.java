package com.voicelock;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextClock;
import android.widget.TextView;

public class LockView extends FrameLayout {
    public interface Callback { boolean onPin(String pin); }

    private static final String HINT = "אמור \"פתח\" או הקלד קוד";

    private final Callback cb;
    private final int pinLen;
    private final TextView status, dots;
    private final ProgressBar level;
    private final StringBuilder cur = new StringBuilder();
    private final Handler h = new Handler();
    private int wrong = 0;
    private long blockedUntil = 0;

    public LockView(Context c, int pinLen, Callback cb) {
        super(c);
        this.cb = cb;
        this.pinLen = pinLen;
        setBackgroundColor(0xFF101418);
        setFocusableInTouchMode(true);
        setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int unit = Math.max(22, Math.min(110, Math.min(dm.widthPixels, dm.heightPixels) / 7));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(unit / 2, unit / 4, unit / 2, unit / 4);
        addView(col, new FrameLayout.LayoutParams(-1, -1));

        TextClock clock = new TextClock(c);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 1.1f);
        clock.setGravity(Gravity.CENTER);
        col.addView(clock, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(c);
        status.setText(HINT);
        status.setTextColor(0xFFB0BEC5);
        status.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 0.4f);
        status.setGravity(Gravity.CENTER);
        col.addView(status, new LinearLayout.LayoutParams(-1, -2));

        level = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        level.setMax(100);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(6, unit / 5));
        lp.setMargins(0, unit / 6, 0, unit / 6);
        col.addView(level, lp);

        dots = new TextView(c);
        dots.setTextColor(Color.WHITE);
        dots.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 0.5f);
        dots.setGravity(Gravity.CENTER);
        col.addView(dots, new LinearLayout.LayoutParams(-1, -2));

        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", "✓"}};
        for (String[] r : rows) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (final String k : r) {
                Button b = new Button(c);
                b.setText(k);
                b.setFocusable(false);
                b.setMinHeight(0);
                b.setMinimumHeight(0);
                b.setMinWidth(0);
                b.setMinimumWidth(0);
                b.setPadding(0, 0, 0, 0);
                b.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 0.45f);
                b.setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) {
                        if ("⌫".equals(k)) back();
                        else if ("✓".equals(k)) submit();
                        else add(k);
                    }
                });
                row.addView(b, new LinearLayout.LayoutParams(0, unit, 1f));
            }
            col.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        refresh();
    }

    public void setStatus(String s) { status.setText(s); }
    public void setLevel(int p) { level.setProgress(p); }

    private void refresh() {
        StringBuilder sb = new StringBuilder();
        int total = pinLen > 0 ? pinLen : cur.length();
        for (int i = 0; i < total; i++) sb.append(i < cur.length() ? "●" : "○").append(' ');
        dots.setText(sb.toString().trim());
    }

    private boolean blocked() { return System.currentTimeMillis() < blockedUntil; }

    private void add(String d) {
        if (blocked()) return;
        if (cur.length() < 8) cur.append(d);
        refresh();
        if (pinLen > 0 && cur.length() == pinLen) submit();
    }

    private void back() {
        if (cur.length() > 0) cur.setLength(cur.length() - 1);
        refresh();
    }

    private void submit() {
        if (cur.length() == 0 || blocked()) return;
        String p = cur.toString();
        cur.setLength(0);
        refresh();
        if (!cb.onPin(p)) {
            wrong++;
            if (wrong >= 5) {
                wrong = 0;
                blockedUntil = System.currentTimeMillis() + 30000;
                status.setText("נחסם ל-30 שניות");
                h.postDelayed(new Runnable() {
                    @Override public void run() { status.setText(HINT); }
                }, 30000);
            } else {
                status.setText("קוד שגוי");
            }
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            int k = e.getKeyCode();
            if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) add(String.valueOf(k - KeyEvent.KEYCODE_0));
            else if (k >= KeyEvent.KEYCODE_NUMPAD_0 && k <= KeyEvent.KEYCODE_NUMPAD_9)
                add(String.valueOf(k - KeyEvent.KEYCODE_NUMPAD_0));
            else if (k == KeyEvent.KEYCODE_DEL || k == KeyEvent.KEYCODE_CLEAR) back();
            else if (k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_DPAD_CENTER
                    || k == KeyEvent.KEYCODE_POUND) submit();
        }
        return true;   // swallow every key while locked
    }
}