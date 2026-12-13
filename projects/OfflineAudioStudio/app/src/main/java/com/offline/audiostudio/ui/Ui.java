package com.offline.audiostudio.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** עזרי ממשק: צבעים, כפתורים, שורות מחוון – עיצוב כהה אחיד. */
public final class Ui {
    public static final int BG = 0xFF101318;
    public static final int PANEL = 0xFF1A1F27;
    public static final int PANEL2 = 0xFF242B36;
    public static final int TEXT = 0xFFE8ECF2;
    public static final int DIM = 0xFF8C96A5;
    public static final int ACCENT = 0xFF2EC4B6;
    public static final int ORANGE = 0xFFFF9F43;
    public static final int RED = 0xFFE5484D;
    public static final int[] STEM_COLORS = {0xFFFF9F43, 0xFF4DA3FF, 0xFFB57BFF, 0xFF2EC4B6};

    private Ui() { }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    /** גודל טקסט בסיסי לפי רוחב המסך – מסכים קטנים מקבלים טקסט קטן יותר. */
    public static float baseText(Context c) {
        int w = c.getResources().getConfiguration().smallestScreenWidthDp;
        if (w < 300) return 12f;
        if (w < 360) return 13f;
        if (w >= 600) return 16f;
        return 14f;
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static TextView text(Context c, String s, float sizeSp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        return t;
    }

    public static TextView title(Context c, String s) {
        TextView t = text(c, s, baseText(c) + 1, ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 8), 0, dp(c, 4));
        return t;
    }

    public static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseText(c));
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        int ph = dp(c, 10), pv = dp(c, 6);
        b.setPadding(ph, pv, ph, pv);
        setButtonBg(b, false);
        if (Build.VERSION.SDK_INT >= 21) b.setStateListAnimator(null);
        return b;
    }

    public static void setButtonBg(View b, boolean active) {
        Context c = b.getContext();
        float r = dp(c, 8);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, round(active ? 0xFF4FE0D2 : 0xFF3A4454, r));
        sl.addState(new int[]{-android.R.attr.state_enabled}, round(0xFF1C2129, r));
        sl.addState(new int[]{}, round(active ? ACCENT : PANEL2, r));
        b.setBackgroundDrawable(sl);
        if (b instanceof TextView) ((TextView) b).setTextColor(active ? 0xFF0B1F1D : TEXT);
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams weight(float w) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
        return p;
    }

    public static LinearLayout.LayoutParams wrapMargins(Context c, int m) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        int v = dp(c, m);
        p.setMargins(v, v, v, v);
        return p;
    }

    public static LinearLayout.LayoutParams weightMargins(Context c, float w, int m) {
        LinearLayout.LayoutParams p = weight(w);
        int v = dp(c, m);
        p.setMargins(v, v, v, v);
        return p;
    }

    /** שורה עם כפתורים שמתחלקים שווה ברוחב (נשברת לשתי שורות במסכים צרים). */
    public static LinearLayout buttonGrid(Context c, Button... buttons) {
        LinearLayout col = column(c);
        int perRow = c.getResources().getConfiguration().screenWidthDp < 340 && buttons.length > 2 ? 2 : buttons.length;
        if (buttons.length > 4 && perRow > 3) perRow = 3;
        LinearLayout r = null;
        for (int i = 0; i < buttons.length; i++) {
            if (i % perRow == 0) { r = row(c); col.addView(r); }
            r.addView(buttons[i], weightMargins(c, 1, 3));
        }
        return col;
    }

    public interface SliderListener {
        void onChange(int value, boolean fromUser);
        void onRelease(int value);
    }

    public static final class Slider {
        public final LinearLayout view;
        public final SeekBar bar;
        public final TextView value;
        public final TextView label;
        final int min;

        Slider(LinearLayout v, SeekBar b, TextView val, TextView lab, int min) {
            view = v; bar = b; value = val; label = lab; this.min = min;
        }

        public void set(int v) { bar.setProgress(v - min); }
        public int get() { return bar.getProgress() + min; }
    }

    /** תווית + מחוון + ערך. */
    public static Slider slider(final Context c, String label, final int min, int max, int init,
                                final ValueFormatter fmt, final SliderListener l) {
        LinearLayout col = column(c);
        col.setPadding(0, dp(c, 4), 0, dp(c, 2));
        LinearLayout top = row(c);
        TextView lab = text(c, label, baseText(c), TEXT);
        final TextView val = text(c, fmt.format(init), baseText(c), ACCENT);
        top.addView(lab, weight(1));
        top.addView(val);
        col.addView(top);
        final SeekBar sb = new SeekBar(c);
        sb.setMax(max - min);
        sb.setProgress(init - min);
        int p = dp(c, 6);
        sb.setPadding(p * 2, p, p * 2, p);
        col.addView(sb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 36)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                val.setText(fmt.format(progress + min));
                if (l != null) l.onChange(progress + min, fromUser);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { if (l != null) l.onRelease(s.getProgress() + min); }
        });
        return new Slider(col, sb, val, lab, min);
    }

    public interface ValueFormatter { String format(int v); }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0xFF2A313C);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        p.setMargins(0, dp(c, 8), 0, dp(c, 8));
        v.setLayoutParams(p);
        return v;
    }

    public static String time(long frames) {
        long ms = frames * 1000L / 44100;
        long m = ms / 60000, s = (ms / 1000) % 60, t = (ms / 100) % 10;
        return m + ":" + (s < 10 ? "0" : "") + s + "." + t;
    }

    public static int dim(int color) { return Color.argb(110, Color.red(color), Color.green(color), Color.blue(color)); }
}
