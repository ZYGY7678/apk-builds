package com.tzintuk.auto;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tz", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static boolean answerAll(Context c) { return sp(c).getBoolean("all", false); }
    static String numbers(Context c) { return sp(c).getString("numbers", ""); }
    static int d1(Context c) { return sp(c).getInt("d1", 1500); }
    static int d2(Context c) { return sp(c).getInt("d2", 1000); }

    static String digits(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    static String last9(String d) {
        return d.length() > 9 ? d.substring(d.length() - 9) : d;
    }

    static void setName(Context c, String num, String name) {
        String d = last9(digits(num));
        if (d.length() == 0 || name == null) return;
        sp(c).edit().putString("n_" + d, name).commit();
    }

    static String nameFor(Context c, String num) {
        String d = last9(digits(num));
        String n = d.length() == 0 ? null : sp(c).getString("n_" + d, null);
        return n != null ? n : num;
    }

    static boolean matches(Context c, String incoming) {
        if (answerAll(c)) return true;
        String in = digits(incoming);
        if (in.length() == 0) return false;
        for (String line : numbers(c).split("[\\n,;]")) {
            String n = digits(line);
            if (n.length() == 0) continue;
            int k = Math.min(9, Math.min(n.length(), in.length()));
            if (in.substring(in.length() - k).equals(n.substring(n.length() - k))) return true;
        }
        return false;
    }
}