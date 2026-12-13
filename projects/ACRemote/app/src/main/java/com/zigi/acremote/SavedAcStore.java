package com.zigi.acremote;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores AC codes discovered via scanning (name + frequency + raw pattern)
 * in SharedPreferences, so they survive app restarts.
 */
public class SavedAcStore {

    private static final String PREFS = "saved_acs";
    private static final String KEY_NAMES = "names";

    public static class SavedAc {
        public String name;
        public int freq;
        public int[] pattern;
    }

    public static void save(Context ctx, String name, int freq, int[] pattern) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        List<String> names = getNames(ctx);
        if (!names.contains(name)) {
            names.add(name);
            editor.putString(KEY_NAMES, joinNames(names));
        }

        editor.putInt("freq_" + name, freq);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pattern.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(pattern[i]);
        }
        editor.putString("pattern_" + name, sb.toString());
        editor.apply();
    }

    public static List<String> getNames(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = prefs.getString(KEY_NAMES, "");
        List<String> names = new ArrayList<>();
        if (raw != null && raw.length() > 0) {
            for (String n : raw.split("\\|")) {
                if (n.length() > 0) names.add(n);
            }
        }
        return names;
    }

    public static SavedAc load(Context ctx, String name) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String patternStr = prefs.getString("pattern_" + name, null);
        if (patternStr == null) return null;

        SavedAc ac = new SavedAc();
        ac.name = name;
        ac.freq = prefs.getInt("freq_" + name, 38000);

        String[] parts = patternStr.split(",");
        int[] pattern = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            pattern[i] = Integer.parseInt(parts[i].trim());
        }
        ac.pattern = pattern;
        return ac;
    }

    private static String joinNames(List<String> names) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append("|");
            sb.append(names.get(i));
        }
        return sb.toString();
    }
}
