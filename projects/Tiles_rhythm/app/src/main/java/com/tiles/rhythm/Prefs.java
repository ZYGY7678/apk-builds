package com.tiles.rhythm;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tiles", Context.MODE_PRIVATE);
    }

    public static int best(Context c, String id) {
        return sp(c).getInt("best_" + id, 0);
    }

    public static int stars(Context c, String id) {
        return sp(c).getInt("stars_" + id, 0);
    }

    public static void save(Context c, String id, int score, int stars) {
        SharedPreferences p = sp(c);
        SharedPreferences.Editor e = p.edit();
        if (score > p.getInt("best_" + id, 0)) e.putInt("best_" + id, score);
        if (stars > p.getInt("stars_" + id, 0)) e.putInt("stars_" + id, stars);
        e.commit();
    }
}