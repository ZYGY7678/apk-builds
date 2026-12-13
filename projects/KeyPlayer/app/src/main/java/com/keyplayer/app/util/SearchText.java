package com.keyplayer.app.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * שלב 12: נרמול טקסט לחיפוש (עברית ואנגלית). אותיות קטנות, בלי ניקוד/טעמים/דיאקריטיקה, בלי גרש וגרשיים,
 * אותיות סופיות הופכות לרגילות (כדי שהקלדת חלק מילה תתאים), כל תו שאינו אות/ספרה הופך לרווח יחיד.
 */
public final class SearchText {
    private SearchText() {}

    public static String norm(String s) {
        if (s == null || s.length() == 0) return "";
        String d = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(d.length());
        boolean space = true;   // true גם בהתחלה: בלי רווח פותח
        for (int i = 0; i < d.length(); i++) {
            char ch = d.charAt(i);
            int type = Character.getType(ch);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;   // ניקוד, טעמי מקרא, דיאקריטיקה
            }
            if (ch == '\'' || ch == '`' || ch == '"' || ch == '\u2018' || ch == '\u2019'
                    || ch == '\u05F3' || ch == '\u05F4') {
                continue;   // גרש וגרשיים: לא מפרידים מילה
            }
            if (Character.isLetterOrDigit(ch)) {
                sb.append(fold(Character.toLowerCase(ch)));
                space = false;
            } else if (!space) {
                sb.append(' ');
                space = true;
            }
        }
        int n = sb.length();
        if (n > 0 && sb.charAt(n - 1) == ' ') sb.setLength(n - 1);
        return sb.toString();
    }

    private static char fold(char c) {
        switch (c) {
            case '\u05DA': return '\u05DB';   // ך > כ
            case '\u05DD': return '\u05DE';   // ם > מ
            case '\u05DF': return '\u05E0';   // ן > נ
            case '\u05E3': return '\u05E4';   // ף > פ
            case '\u05E5': return '\u05E6';   // ץ > צ
            default: return c;
        }
    }

    /** true אם המילה (כבר מנורמלת) היא An / A / The. */
    public static boolean isArticle(String token) {
        return "the".equals(token) || "a".equals(token) || "an".equals(token);
    }

    /** מסיר An / A / The מתחילת טקסט מנורמל ("the beatles" > "beatles"). אם זו המילה היחידה, משאיר. */
    public static String stripArticle(String normalized) {
        int sp = normalized.indexOf(' ');
        if (sp <= 0) return normalized;
        return isArticle(normalized.substring(0, sp)) ? normalized.substring(sp + 1) : normalized;
    }

    /** מפצל שאילתה מנורמלת למילים. */
    public static String[] tokens(String normalized) {
        if (normalized.length() == 0) return new String[0];
        return normalized.split(" ");
    }

    /** לוג מקומי (לא בשימוש בקוד, נשאר להשוואות בדיקה): אותיות קטנות לפי שפת המערכת. */
    static String lower(String s) { return s.toLowerCase(Locale.getDefault()); }
}