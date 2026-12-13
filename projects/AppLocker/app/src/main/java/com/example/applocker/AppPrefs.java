package com.example.applocker;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class AppPrefs {
    private static final String PREFS_NAME = "app_locker_prefs";
    private static final String KEY_BLOCKED = "blocked_apps";
    private static final String KEY_PIN = "lock_pin";

    public static Set<String> getBlockedApps(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return new HashSet<>(prefs.getStringSet(KEY_BLOCKED, new HashSet<String>()));
    }

    public static void setBlockedApps(Context context, Set<String> apps) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putStringSet(KEY_BLOCKED, apps).apply();
    }

    public static void addBlockedApp(Context context, String packageName) {
        Set<String> apps = getBlockedApps(context);
        apps.add(packageName);
        setBlockedApps(context, apps);
    }

    public static void removeBlockedApp(Context context, String packageName) {
        Set<String> apps = getBlockedApps(context);
        apps.remove(packageName);
        setBlockedApps(context, apps);
    }

    public static String getPin(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_PIN, "1234"); // ברירת מחדל, יש לשנות באפליקציה
    }

    public static void setPin(Context context, String pin) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_PIN, pin).apply();
    }
}
