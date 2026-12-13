package com.tab4u.pdf;

import android.content.Context;
import android.content.SharedPreferences;

/** זוכר (גם בין הרצות) איזו שיטה הצליחה, כדי לא לבדוק הכול מחדש בכל שיר. */
final class Memo {
    private Memo() { }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("ytmemo", 0);
    }

    static int get(Context c, String k, int def) {
        return sp(c).getInt(k, def);
    }

    /** הצלחה: שומר את השיטה ומאפס את מונה הכשלונות. */
    static void put(Context c, String k, int v) {
        sp(c).edit().putInt(k, v).putInt(k + "_fail", 0).apply();
    }

    /** כשלון של שיטה שכבר הוכחה. אחרי 3 כשלונות ברצף — שוכח ובודק הכול מחדש. */
    static void fail(Context c, String k, int resetTo) {
        SharedPreferences s = sp(c);
        int f = s.getInt(k + "_fail", 0) + 1;
        SharedPreferences.Editor e = s.edit();
        if (f >= 3) e.putInt(k, resetTo).putInt(k + "_fail", 0);
        else e.putInt(k + "_fail", f);
        e.apply();
    }
}