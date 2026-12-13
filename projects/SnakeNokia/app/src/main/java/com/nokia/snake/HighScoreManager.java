package com.nokia.snake;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

public class HighScoreManager {

    private static final String PREFS = "snake_scores";
    private static final int MAX_SCORES = 10;

    public static class Entry {
        public String name;
        public int score;

        public Entry(String name, int score) {
            this.name = name;
            this.score = score;
        }
    }

    public static List<Entry> getScores(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int count = prefs.getInt("count", 0);
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = prefs.getString("name_" + i, "???");
            int score = prefs.getInt("score_" + i, 0);
            list.add(new Entry(name, score));
        }
        return list;
    }

    public static boolean isHighScore(Context ctx, int score) {
        List<Entry> list = getScores(ctx);
        if (list.size() < MAX_SCORES) return score > 0;
        return score > list.get(list.size() - 1).score;
    }

    public static void addScore(Context ctx, String name, int score) {
        List<Entry> list = getScores(ctx);
        list.add(new Entry(name, score));
        // Sort descending
        for (int i = 0; i < list.size() - 1; i++) {
            for (int j = i + 1; j < list.size(); j++) {
                if (list.get(j).score > list.get(i).score) {
                    Entry tmp = list.get(i);
                    list.set(i, list.get(j));
                    list.set(j, tmp);
                }
            }
        }
        // Keep only top 10
        while (list.size() > MAX_SCORES) {
            list.remove(list.size() - 1);
        }
        saveScores(ctx, list);
    }

    public static void clearScores(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static void saveScores(Context ctx, List<Entry> list) {
        SharedPreferences.Editor ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        ed.putInt("count", list.size());
        for (int i = 0; i < list.size(); i++) {
            ed.putString("name_" + i, list.get(i).name);
            ed.putInt("score_" + i, list.get(i).score);
        }
        ed.apply();
    }
}
