package com.keyplayer.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** עטיפה פשוטה ל-SharedPreferences. כאן יתווספו שאר ההגדרות בהמשך. */
public final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("keyplayer", Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- ממשק (שלב 1)

    public static boolean isNight(Context c) {
        return sp(c).getBoolean("night", true);
    }

    public static void setNight(Context c, boolean night) {
        sp(c).edit().putBoolean("night", night).apply();
    }

    // ---------------------------------------------------------------- סריקת ספרייה (שלב 2)

    /** סריקה אוטומטית בפתיחה ובשינוי של MediaStore. */
    public static boolean autoScan(Context c) {
        return sp(c).getBoolean("scan_auto", true);
    }

    public static void setAutoScan(Context c, boolean v) {
        sp(c).edit().putBoolean("scan_auto", v).apply();
    }

    /** תיקיות לסריקה. רשימה ריקה = כל האחסון. */
    public static List<String> scanIncludes(Context c) {
        return getList(c, "scan_include");
    }

    public static void setScanIncludes(Context c, List<String> v) {
        putList(c, "scan_include", v);
    }

    /** תיקיות מוחרגות (גוברות על תיקיות לסריקה). */
    public static List<String> scanExcludes(Context c) {
        return getList(c, "scan_exclude");
    }

    public static void setScanExcludes(Context c, List<String> v) {
        putList(c, "scan_exclude", v);
    }

    /** "אל תכלול קבצים קטנים". */
    public static boolean skipSmall(Context c) {
        return sp(c).getBoolean("scan_skip_small", false);
    }

    public static void setSkipSmall(Context c, boolean v) {
        sp(c).edit().putBoolean("scan_skip_small", v).apply();
    }

    /** גודל מינימלי בקילובייט (כשהסינון פעיל). 0 = בלי הגבלה. */
    public static int minSizeKb(Context c) {
        return sp(c).getInt("scan_min_kb", 100);
    }

    public static void setMinSizeKb(Context c, int v) {
        sp(c).edit().putInt("scan_min_kb", v).apply();
    }

    /** משך מינימלי בשניות (כשהסינון פעיל). 0 = בלי הגבלה. */
    public static int minDurationSec(Context c) {
        return sp(c).getInt("scan_min_sec", 30);
    }

    public static void setMinDurationSec(Context c, int v) {
        sp(c).edit().putInt("scan_min_sec", v).apply();
    }

    /** כלול גם קבצי שמע ש-MediaStore לא סימן כמוזיקה (הקלטות, רינגטונים...). */
    public static boolean allAudio(Context c) {
        return sp(c).getBoolean("scan_all_audio", false);
    }

    public static void setAllAudio(Context c, boolean v) {
        sp(c).edit().putBoolean("scan_all_audio", v).apply();
    }

    public static long lastScanTime(Context c) {
        return sp(c).getLong("scan_last_time", 0L);
    }

    public static String lastScanSummary(Context c) {
        return sp(c).getString("scan_last_summary", "");
    }

    public static void setLastScan(Context c, long time, String summary) {
        sp(c).edit().putLong("scan_last_time", time).putString("scan_last_summary", summary).apply();
    }

    // ---------------------------------------------------------------- עזרים

    private static List<String> getList(Context c, String key) {
        String s = sp(c).getString(key, "");
        ArrayList<String> out = new ArrayList<String>();
        if (s == null || s.length() == 0) return out;
        for (String part : s.split("\n")) {
            if (part.length() > 0) out.add(part);
        }
        return out;
    }

    private static void putList(Context c, String key, List<String> v) {
        StringBuilder sb = new StringBuilder();
        for (String s : v) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        sp(c).edit().putString(key, sb.toString()).apply();
    }
}