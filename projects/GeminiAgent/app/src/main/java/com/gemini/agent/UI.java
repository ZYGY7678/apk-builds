package com.gemini.agent;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** Colors and drawable helpers for the dark, rounded look. */
public class UI {
    public static final int BG = 0xFF0E1015;
    public static final int SURFACE = 0xFF171A21;
    public static final int SURFACE2 = 0xFF1F232C;
    public static final int STROKE = 0xFF2B303B;
    public static final int TEXT = 0xFFE8EAF0;
    public static final int TEXT2 = 0xFF9AA3B5;
    public static final int A1 = 0xFF7C5CFF;
    public static final int A2 = 0xFF3D8BFF;
    public static final int GREEN = 0xFF3DDC97;
    public static final int RED = 0xFFFF5C6C;
    public static final int AMBER = 0xFFFFB84D;

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable rect(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable rect(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable g = rect(c, color, radiusDp);
        g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    public static GradientDrawable gradient(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{A1, A2});
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    public static GradientDrawable gradientOval() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{A1, A2});
        g.setShape(GradientDrawable.OVAL);
        return g;
    }

    /** Bubble with per-corner radii (absolute left/right): topLeft, topRight, bottomRight, bottomLeft. */
    public static GradientDrawable bubble(Context c, int color, int strokeColor, boolean useGradient,
                                          float tl, float tr, float br, float bl) {
        GradientDrawable g;
        if (useGradient) {
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{A1, A2});
        } else {
            g = new GradientDrawable();
            g.setColor(color);
        }
        float a = dp(c, tl), b = dp(c, tr), d = dp(c, br), e = dp(c, bl);
        g.setCornerRadii(new float[]{a, a, b, b, d, d, e, e});
        if (strokeColor != 0) g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    public static Drawable ripple(Drawable content, Drawable mask) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    /** A pill-shaped tappable label. */
    public static TextView pill(Context c, String s, int bgColor, int textColor) {
        TextView t = text(c, s, 13.5f, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(ripple(rect(c, bgColor, 18), rect(c, 0xFFFFFFFF, 18)));
        t.setClickable(true);
        return t;
    }
}