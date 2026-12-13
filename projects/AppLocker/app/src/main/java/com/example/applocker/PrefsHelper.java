package com.example.applocker;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Thin wrapper kept for compatibility with screens that call PrefsHelper directly.
 * Shares the exact same SharedPreferences file/keys as AppPrefs so data stays in sync
 * no matter which helper a given screen uses.
 */
public class PrefsHelper {
    private static final String PREFS_NAME = "app_locker_prefs";
    private static final String KEY_PIN = "lock_pin";
    private static final String KEY_BLOCKED = "blocked_apps";

    public static void savePin(Context context, String pin) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_PIN, pin).apply();
    }

    public static String getPin(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_PIN, "1234");
    }

    public static void saveBlockedApps(Context context, Set<String> packages) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putStringSet(KEY_BLOCKED, packages).apply();
    }

    public static Set<String> getBlockedApps(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return new HashSet<>(prefs.getStringSet(KEY_BLOCKED, new HashSet<String>()));
    }
}
