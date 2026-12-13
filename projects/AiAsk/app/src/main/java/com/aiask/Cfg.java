package com.aiask;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public final class Cfg {
    public static final int MODE_BROWSERS = 0;
    public static final int MODE_ALL = 1;
    public static final int MODE_SELECTED = 2;
    public static final int SIZE_MIN = 32;
    public static final int SIZE_MAX = 96;
    public static final int SIZE_DEF = 52;

    private Cfg() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("p", 0);
    }

    public static int size(Context c) {
        int s = sp(c).getInt("fab_size", SIZE_DEF);
        return Math.max(SIZE_MIN, Math.min(SIZE_MAX, s));
    }

    public static void setSize(Context c, int s) {
        sp(c).edit().putInt("fab_size", s).apply();
    }

    public static int mode(Context c) {
        return sp(c).getInt("fab_mode", MODE_BROWSERS);
    }

    public static void setMode(Context c, int m) {
        sp(c).edit().putInt("fab_mode", m).apply();
    }

    public static Set<String> apps(Context c) {
        Set<String> out = new HashSet<String>();
        String s = sp(c).getString("fab_apps", "");
        if (s.length() > 0) {
            for (String p : s.split(",")) {
                if (p.length() > 0) out.add(p);
            }
        }
        return out;
    }

    public static void setApps(Context c, Set<String> apps) {
        StringBuilder sb = new StringBuilder();
        for (String p : apps) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p);
        }
        sp(c).edit().putString("fab_apps", sb.toString()).apply();
    }
}