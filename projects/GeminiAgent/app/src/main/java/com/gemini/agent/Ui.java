package com.gemini.agent;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colors and small view/drawable builders shared by the app and the floating overlay. */
public class Ui {

    public static final int BG = 0xFF0D1016;
    public static final int SURFACE = 0xFF171B24;
    public static final int SURFACE2 = 0xFF1F2530;
    public static final int STROKE = 0xFF2A3140;
    public static final int TEXT = 0xFFE8EAED;
    public static final int TEXT2 = 0xFF9AA3B2;
    public static final int BLUE = 0xFF4C8DF6;
    public static final int PURPLE = 0xFF9B72F2;
    public static final int PINK = 0xFFD96570;
    public static final int GREEN = 0xFF6FCF97;
    public static final int YELLOW = 0xFFF2C94C;
    public static final int RED = 0xFFEB5757;

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable shape(Context c, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable stroke(Context c, int fill, int strokeColor, float radiusDp) {
        GradientDrawable g = shape(c, fill, radiusDp);
        g.setStroke(Math.max(1, dp(c, 1)), strokeColor);
        return g;
    }

    public static GradientDrawable gradient(Context c, float radiusDp, int... colors) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    /** A drawable with an individual radius per physical corner (top-left, top-right, bottom-right, bottom-left). */
    public static GradientDrawable bubble(Context c, int[] gradientColors, int fill, int strokeColor,
                                          float tl, float tr, float br, float bl) {
        GradientDrawable g = gradientColors != null
                ? new GradientDrawable(GradientDrawable.Orientation.TL_BR, gradientColors)
                : new GradientDrawable();
        if (gradientColors == null) g.setColor(fill);
        if (strokeColor != 0) g.setStroke(Math.max(1, dp(c, 1)), strokeColor);
        float a = dp(c, tl), b = dp(c, tr), d = dp(c, br), e = dp(c, bl);
        g.setCornerRadii(new float[]{a, a, b, b, d, d, e, e});
        return g;
    }

    public static Drawable ripple(Context c, Drawable content, float radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(c, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** A rounded clickable "button" made from a TextView (avoids the default Material button look). */
    public static TextView pill(Context c, String s, int textColor, int fill, int strokeColor) {
        TextView t = text(c, s, 13, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 9), dp(c, 16), dp(c, 9));
        GradientDrawable bg = strokeColor != 0 ? stroke(c, fill, strokeColor, 20) : shape(c, fill, 20);
        t.setBackground(ripple(c, bg, 20));
        t.setClickable(true);
        return t;
    }

    public static View dot(Context c, int color, float sizeDp) {
        View v = new View(c);
        v.setBackground(shape(c, color, sizeDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static LinearLayout.LayoutParams lp(Context c, int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    public static void pulse(View v) {
        AlphaAnimation a = new AlphaAnimation(1f, 0.25f);
        a.setDuration(800);
        a.setRepeatMode(Animation.REVERSE);
        a.setRepeatCount(Animation.INFINITE);
        v.startAnimation(a);
    }
}
