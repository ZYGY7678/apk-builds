package com.keyplayer.app.service;

import android.content.Context;
import android.content.SharedPreferences;

/** שלב 15: זכירת מיקום לשירים ארוכים (פודקאסטים, הרצאות, מיקסים), לפי מזהה שיר. קובץ העדפות נפרד. */
final class LongPos {
    private LongPos() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("keyplayer_longpos", Context.MODE_PRIVATE);
    }

    static int get(Context c, long songId) {
        return sp(c).getInt("p" + songId, 0);
    }

    static void put(Context c, long songId, int posMs) {
        sp(c).edit().putInt("p" + songId, posMs).apply();
    }

    static void clear(Context c, long songId) {
        SharedPreferences s = sp(c);
        if (s.contains("p" + songId)) s.edit().remove("p" + songId).apply();
    }
}