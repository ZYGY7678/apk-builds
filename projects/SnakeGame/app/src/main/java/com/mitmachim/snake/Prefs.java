package com.mitmachim.snake;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

public class Prefs {
    /** גדלי מפה: מספר הריבועים בכל צלע */
    public static final int[] SIZES = {10, 15, 20, 25, 30};
    /** זמן בין צעדים (מילישניות) לכל אחת משמונה המהירויות */
    public static final int[] SPEED_MS = {320, 270, 225, 185, 150, 120, 95, 75};
    public static final int MAX_SCORES = 10;

    private static final String FILE = "snake_prefs";

    public static class Score {
        public final int score;
        public final int speed;
        public final int size;

        public Score(int score, int speed, int size) {
            this.score = score;
            this.speed = speed;
            this.size = size;
        }
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- מהירות (1..8) ----
    public static int getSpeed(Context c) {
        int v = sp(c).getInt("speed", 3);
        if (v < 1) v = 1;
        if (v > SPEED_MS.length) v = SPEED_MS.length;
        return v;
    }

    public static void setSpeed(Context c, int v) {
        sp(c).edit().putInt("speed", v).apply();
    }

    // ---- צלילים ----
    public static boolean isSoundOn(Context c) {
        return sp(c).getBoolean("sound", true);
    }

    public static void setSoundOn(Context c, boolean on) {
        sp(c).edit().putBoolean("sound", on).apply();
    }

    // ---- גודל מפה (אינדקס בתוך SIZES) ----
    public static int getSizeIndex(Context c) {
        int v = sp(c).getInt("size", 1);
        if (v < 0) v = 0;
        if (v >= SIZES.length) v = SIZES.length - 1;
        return v;
    }

    public static void setSizeIndex(Context c, int v) {
        sp(c).edit().putInt("size", v).apply();
    }

    // ---- משחק שמור ----
    public static String getSavedGame(Context c) {
        return sp(c).getString("saved", null);
    }

    public static boolean hasSavedGame(Context c) {
        return getSavedGame(c) != null;
    }

    public static void setSavedGame(Context c, String s) {
        SharedPreferences.Editor e = sp(c).edit();
        if (s == null) e.remove("saved");
        else e.putString("saved", s);
        e.apply();
    }

    // ---- טבלת שיאים ----
    public static List<Score> getScores(Context c) {
        List<Score> list = new ArrayList<Score>();
        String s = sp(c).getString("scores", "");
        if (s == null || s.length() == 0) return list;
        String[] rows = s.split(";");
        for (int i = 0; i < rows.length; i++) {
            try {
                String[] f = rows[i].split(",");
                list.add(new Score(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2])));
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    private static void saveScores(Context c, List<Score> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(';');
            Score s = list.get(i);
            sb.append(s.score).append(',').append(s.speed).append(',').append(s.size);
        }
        sp(c).edit().putString("scores", sb.toString()).apply();
    }

    /** מוסיף תוצאה לטבלה. מחזיר את המקום (1..10) או -1 אם לא נכנסה. */
    public static int addScore(Context c, int score, int speed, int size) {
        List<Score> list = getScores(c);
        int pos = 0;
        while (pos < list.size() && list.get(pos).score >= score) pos++;
        if (pos >= MAX_SCORES) return -1;
        list.add(pos, new Score(score, speed, size));
        while (list.size() > MAX_SCORES) list.remove(list.size() - 1);
        saveScores(c, list);
        return pos + 1;
    }

    public static int getBest(Context c) {
        List<Score> list = getScores(c);
        return list.isEmpty() ? 0 : list.get(0).score;
    }
}