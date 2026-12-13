package com.keyplayer.app.util;

import android.content.Context;

import com.keyplayer.app.data.Prefs;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Locale;

/**
 * שלב 15: השוואת שמות למיון, עם שתי הגדרות:
 *  - התעלמות ממילים בתחילת השם ("The Beatles" ממוין תחת B). המילה נשמטת רק כשאחריה רווח/מפריד ועוד טקסט.
 *  - מיון אלפא-נומרי: רצפי ספרות מושווים כמספרים ("שיר 2" לפני "שיר 10").
 * ההגדרות נטענות ל-static ב-load() (נקרא ב-MainActivity, במנוע ובשינוי הגדרה).
 */
public final class SortKey {
    private SortKey() {}

    private static volatile boolean ignoreOn;
    private static volatile boolean natural;
    private static volatile String[] words = new String[0];

    public static void load(Context c) {
        ignoreOn = Prefs.sortIgnoreOn(c);
        natural = Prefs.sortNatural(c);
        ArrayList<String> out = new ArrayList<String>();
        String raw = Prefs.sortIgnoreWords(c);
        if (raw != null) {
            for (String p : raw.split("[,;\\n]")) {
                String t = p.trim().toLowerCase(Locale.ROOT);
                if (t.length() > 0) out.add(t);
            }
        }
        words = out.toArray(new String[out.size()]);
    }

    private static boolean isSep(char ch) {
        return ch == ' ' || ch == '\u00A0' || ch == '_' || ch == '-' || ch == '.' || ch == '\u05BE';
    }

    /** מסיר מילה מתחילת המחרוזת אם היא ברשימה (ורק אם נשאר אחריה טקסט). */
    static String strip(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (!ignoreOn) return t;
        String low = t.toLowerCase(Locale.ROOT);
        for (String w : words) {
            int n = w.length();
            if (low.length() > n + 1 && low.startsWith(w) && isSep(low.charAt(n))) {
                String rest = t.substring(n + 1).trim();
                if (rest.length() > 0) return rest;
            }
        }
        return t;
    }

    public static int compare(Collator col, String a, String b) {
        String x = strip(a);
        String y = strip(b);
        if (!natural) return col.compare(x, y);
        return naturalCompare(col, x, y);
    }

    private static String trimZeros(String d) {
        int i = 0;
        while (i < d.length() - 1 && d.charAt(i) == '0') i++;
        return d.substring(i);
    }

    private static int naturalCompare(Collator col, String x, String y) {
        int i = 0, j = 0;
        int n = x.length(), m = y.length();
        while (i < n && j < m) {
            boolean dx = Character.isDigit(x.charAt(i));
            boolean dy = Character.isDigit(y.charAt(j));
            if (dx && dy) {
                int i2 = i;
                while (i2 < n && Character.isDigit(x.charAt(i2))) i2++;
                int j2 = j;
                while (j2 < m && Character.isDigit(y.charAt(j2))) j2++;
                String nx = trimZeros(x.substring(i, i2));
                String ny = trimZeros(y.substring(j, j2));
                if (nx.length() != ny.length()) return nx.length() < ny.length() ? -1 : 1;
                int c = nx.compareTo(ny);
                if (c != 0) return c < 0 ? -1 : 1;
                i = i2;
                j = j2;
            } else if (dx != dy) {
                return dx ? -1 : 1;
            } else {
                int i2 = i;
                while (i2 < n && !Character.isDigit(x.charAt(i2))) i2++;
                int j2 = j;
                while (j2 < m && !Character.isDigit(y.charAt(j2))) j2++;
                int c = col.compare(x.substring(i, i2), y.substring(j, j2));
                if (c != 0) return c;
                i = i2;
                j = j2;
            }
        }
        int left = n - i;
        int right = m - j;
        return left == right ? 0 : (left < right ? -1 : 1);
    }
}