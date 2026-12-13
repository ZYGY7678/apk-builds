package com.simple.contacts;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** כל ההגדרות של האפליקציה (תצוגה, מסך שיחה, צלילים) במקום אחד. */
final class Prefs {
    private Prefs() {}

    // ---- מפתחות ----
    static final String DISPLAY_SIZE = "display_size";
    static final String DISPLAY_FONT = "display_font";
    static final String DISPLAY_BOLD = "display_bold";
    static final String DISPLAY_COLOR = "display_color";
    static final String DISPLAY_BG = "display_bg";
    static final String DISPLAY_RADIUS = "display_radius";
    static final String DISPLAY_BORDER = "display_border";
    static final String DISPLAY_ALIGN = "display_align";
    static final String DISPLAY_HINT = "display_hint";
    static final String THEME = "call_theme";
    static final String AVATAR_SHAPE = "avatar_shape";
    static final String AVATAR_SIZE = "avatar_size";
    static final String RINGS = "rings";
    static final String SHOW_NUMBER = "show_number";
    static final String NAME_SIZE = "name_size";
    static final String BTN_SIZE = "btn_size";
    static final String KEEP_ON = "keep_on";
    static final String KEY_TONE = "key_tone";
    static final String SEND_DTMF = "send_dtmf";
    static final String BIG_TIMER = "big_timer";
    static final String DECOR = "decor";
    static final String LIST_SIZE = "list_size";

    // ---- ערכי ברירת מחדל ----
    static int def(String key) {
        if (DISPLAY_SIZE.equals(key)) return 34;
        if (DISPLAY_FONT.equals(key)) return 0;
        if (DISPLAY_COLOR.equals(key)) return 0xFFFFFFFF;
        if (DISPLAY_BG.equals(key)) return 0x33FFFFFF;
        if (DISPLAY_RADIUS.equals(key)) return 16;
        if (DISPLAY_ALIGN.equals(key)) return 1;
        if (THEME.equals(key)) return 0;
        if (AVATAR_SIZE.equals(key)) return 110;
        if (NAME_SIZE.equals(key)) return 28;
        if (BTN_SIZE.equals(key)) return 1;
        if (LIST_SIZE.equals(key)) return 22;
        if (DISPLAY_BOLD.equals(key) || DISPLAY_BORDER.equals(key) || DISPLAY_HINT.equals(key)
                || RINGS.equals(key) || SHOW_NUMBER.equals(key) || KEEP_ON.equals(key)
                || KEY_TONE.equals(key) || SEND_DTMF.equals(key) || BIG_TIMER.equals(key)
                || DECOR.equals(key)) {
            return (DISPLAY_BOLD.equals(key) || DISPLAY_BORDER.equals(key)) ? 0 : 1;
        }
        return 0;   // AVATAR_SHAPE: 0 = עיגול
    }

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int get(Context c, String key) {
        return sp(c).getInt(key, def(key));
    }

    static boolean on(Context c, String key) {
        return get(c, key) != 0;
    }

    static void set(Context c, String key, int value) {
        sp(c).edit().putInt(key, value).apply();
    }

    static void reset(Context c) {
        sp(c).edit().clear().apply();
    }

    // ---- אפשרויות לבחירה ----
    static final String[] FONT_NAMES = { "רגיל", "סריף", "מונוספייס", "דק", "מכווץ" };

    static Typeface typeface(int font, boolean bold) {
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        switch (font) {
            case 1: return Typeface.create(Typeface.SERIF, style);
            case 2: return Typeface.create(Typeface.MONOSPACE, style);
            case 3: return Typeface.create("sans-serif-light", style);
            case 4: return Typeface.create("sans-serif-condensed", style);
            default: return Typeface.create(Typeface.SANS_SERIF, style);
        }
    }

    static final String[] COLOR_NAMES = { "לבן", "צהוב", "תכלת", "ירוק", "כתום", "ורוד", "אדום", "שחור" };
    static final int[] COLOR_VALUES = {
            0xFFFFFFFF, 0xFFFFE082, 0xFF80DEEA, 0xFF69F0AE, 0xFFFFB74D, 0xFFFF80AB, 0xFFFF5252, 0xFF000000 };

    static final String[] BG_NAMES = { "זכוכית (שקוף למחצה)", "ללא רקע", "כהה שקוף", "שחור", "לבן",
            "כחול כהה", "ירוק כהה", "סגול כהה" };
    static final int[] BG_VALUES = {
            0x33FFFFFF, 0x00000000, 0x66000000, 0xFF000000, 0xFFFFFFFF,
            0xFF0D2A4A, 0xFF0F3D2E, 0xFF2A1B54 };

    static final String[] ALIGN_NAMES = { "שמאל", "מרכז", "ימין" };

    // ---- ערכות נושא למסך שיחה ----
    static final class Theme {
        final String name;
        final int top, bottom, accent;
        Theme(String name, int top, int bottom, int accent) {
            this.name = name; this.top = top; this.bottom = bottom; this.accent = accent;
        }
    }

    static final Theme[] THEMES = {
            new Theme("אוקיינוס", 0xFF081B33, 0xFF1B6A8A, 0xFF4FC3F7),
            new Theme("לילה סגול", 0xFF0D0B1E, 0xFF3A1F73, 0xFFB388FF),
            new Theme("שקיעה", 0xFF2B1055, 0xFFC2476A, 0xFFFFB74D),
            new Theme("יער", 0xFF07201A, 0xFF1F6B55, 0xFF69F0AE),
            new Theme("שחור מלא (AMOLED)", 0xFF000000, 0xFF0B0B0B, 0xFFFFD54F),
            new Theme("ורוד", 0xFF33082A, 0xFFB23A6F, 0xFFFF80AB),
            new Theme("פחם", 0xFF14181F, 0xFF2D3748, 0xFF90CAF9)
    };

    static Theme theme(Context c) {
        int t = get(c, THEME);
        return THEMES[t < 0 || t >= THEMES.length ? 0 : t];
    }

    // ---- עיצוב ההצג ----
    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static int displaySize(Context c, int len) {
        int base = get(c, DISPLAY_SIZE);
        return len > 16 ? Math.max(14, base * 65 / 100) : len > 11 ? base * 82 / 100 : base;
    }

    /** גופן וגודל בלבד (לחייגן הרגיל, שהצבעים בו קבועים). */
    static void styleDisplayFont(Context c, TextView tv) {
        tv.setTypeface(typeface(get(c, DISPLAY_FONT), on(c, DISPLAY_BOLD)));
    }

    /** כל עיצוב ההצג במסך השיחה. */
    static void styleDisplay(Context c, TextView tv) {
        styleDisplayFont(c, tv);
        tv.setTextColor(get(c, DISPLAY_COLOR));
        int hint = (get(c, DISPLAY_COLOR) & 0x00FFFFFF) | 0x66000000;
        tv.setHintTextColor(hint);
        int align = get(c, DISPLAY_ALIGN);
        tv.setGravity(Gravity.CENTER_VERTICAL | (align == 0 ? Gravity.LEFT : align == 2 ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(get(c, DISPLAY_BG));
        bg.setCornerRadius(dp(c, get(c, DISPLAY_RADIUS)));
        if (on(c, DISPLAY_BORDER)) bg.setStroke(dp(c, 2), theme(c).accent);
        tv.setBackground(bg);
        int pad = dp(c, 12);
        tv.setPadding(pad, dp(c, 8), pad, dp(c, 8));
        tv.setHint(on(c, DISPLAY_HINT) ? c.getString(R.string.display_hint) : "");
    }

    // ---- כפתורים ----
    static GradientDrawable shape(int color, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) d.setStroke(strokePx, strokeColor);
        return d;
    }

    /** כפתור "זכוכית": שקוף למחצה; בלחיצה/פוקוס/בחירה מתמלא בצבע הנושא. */
    static StateListDrawable glass(Context c, Theme t, float radiusDp) {
        float r = dp(c, radiusDp);
        int s3 = dp(c, 3);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[] { android.R.attr.state_pressed },
                shape((t.accent & 0x00FFFFFF) | 0xCC000000, r, s3, 0xFFFFFFFF));
        sl.addState(new int[] { android.R.attr.state_focused },
                shape((t.accent & 0x00FFFFFF) | 0x55000000, r, s3, t.accent));
        sl.addState(new int[] { android.R.attr.state_selected },
                shape(t.accent, r, s3, t.accent));
        sl.addState(new int[] {}, shape(0x26FFFFFF, r, s3, 0x33FFFFFF));
        return sl;
    }

    /** כפתור צבעוני מלא (ניתוק/מענה) עם מסגרת בולטת בפוקוס. */
    static StateListDrawable solid(Context c, int color, int dark, float radiusDp) {
        float r = dp(c, radiusDp);
        int s3 = dp(c, 3);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[] { android.R.attr.state_pressed }, shape(dark, r, s3, 0xFFFFFFFF));
        sl.addState(new int[] { android.R.attr.state_focused }, shape(color, r, s3, 0xFFFFFFFF));
        sl.addState(new int[] {}, shape(color, r, s3, color));
        return sl;
    }
}