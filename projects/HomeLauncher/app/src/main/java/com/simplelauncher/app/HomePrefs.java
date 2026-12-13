package com.simplelauncher.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Stores which home-screen squares are enabled (and their order) using
 * local SharedPreferences on the device only — never synced anywhere.
 */
public class HomePrefs {

    private static final String PREFS = "home_prefs";
    private static final String KEY_ENABLED = "enabled_widgets";

    private static final String[] DEFAULT_ENABLED = {
            "music", "folder", "apps", "settings",
            "disc", "record", "bluetooth", "about"
    };

    public static List<String> getEnabledIds(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_ENABLED, null);
        if (saved == null || saved.trim().isEmpty()) {
            return new ArrayList<>(Arrays.asList(DEFAULT_ENABLED));
        }
        return new ArrayList<>(Arrays.asList(saved.split(",")));
    }

    public static void setEnabledIds(Context context, List<String> ids) {
        LinkedHashSet<String> unique = new LinkedHashSet<>(ids);
        StringBuilder sb = new StringBuilder();
        for (String id : unique) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_ENABLED, sb.toString()).apply();
    }

    public static boolean isEnabled(Context context, String id) {
        return getEnabledIds(context).contains(id);
    }

    public static void setEnabled(Context context, String id, boolean enabled) {
        List<String> current = getEnabledIds(context);
        if (enabled && !current.contains(id)) {
            current.add(id);
        } else if (!enabled) {
            current.remove(id);
        }
        setEnabledIds(context, current);
    }
}
