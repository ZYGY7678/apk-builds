package com.simple.contacts;

/** המרת טקסט (עברית/אנגלית) לספרות לפי מקשי הטלפון (Nokia עם מקשים עבריים). */
final class T9 {
    private T9() {}

    // מקש 2: דהו | 3: אבג | 4: מנםן | 5: יכךל | 6: זחט | 7: רשת | 8: צקץ | 9: סעפף
    private static final String[] HE = {
            "", "", "דהו", "אבג", "מנםן", "יכךל", "זחט", "רשת", "צקץ", "סעפף" };
    private static final String[] EN = {
            "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz" };

    static char digit(char ch) {
        if (ch >= '0' && ch <= '9') return ch;
        ch = Character.toLowerCase(ch);
        for (int d = 2; d <= 9; d++) {
            if (HE[d].indexOf(ch) >= 0 || EN[d].indexOf(ch) >= 0) return (char) ('0' + d);
        }
        return 0;
    }

    /** מחזיר את הספרות של מילה אחת (תווים לא מוכרים מדולגים). */
    static String word(String w) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            char d = digit(w.charAt(i));
            if (d != 0) sb.append(d);
        }
        return sb.toString();
    }

    /** מפצל שם למילים ומחזיר את הספרות של כל מילה. */
    static String[] words(String name) {
        if (name == null) return new String[0];
        String[] parts = name.trim().split("[^\\p{L}\\p{N}]+");
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        for (String p : parts) {
            String w = word(p);
            if (w.length() > 0) out.add(w);
        }
        return out.toArray(new String[out.size()]);
    }
}