package com.guard.deviceadmin;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;

public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("guard", Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context c) { return sp(c).getBoolean("enabled", true); }
    public static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    public static long pausedUntil(Context c) { return sp(c).getLong("pausedUntil", 0); }
    public static void pauseFor(Context c, long ms) {
        sp(c).edit().putLong("pausedUntil", System.currentTimeMillis() + ms).apply();
    }
    public static void clearPause(Context c) { sp(c).edit().putLong("pausedUntil", 0).apply(); }

    /** True when the guard should actively kick the user out. */
    public static boolean isActive(Context c) {
        return isEnabled(c) && System.currentTimeMillis() >= pausedUntil(c);
    }

    public static boolean hasPassword(Context c) { return sp(c).getString("hash", null) != null; }

    public static boolean check(Context c, String pw) {
        String salt = sp(c).getString("salt", null), hash = sp(c).getString("hash", null);
        if (salt == null || hash == null) return false;
        return hash.equals(hash(salt, pw));
    }

    public static void setPassword(Context c, String pw) {
        byte[] s = new byte[16];
        new SecureRandom().nextBytes(s);
        String salt = Base64.encodeToString(s, Base64.NO_WRAP);
        sp(c).edit().putString("salt", salt).putString("hash", hash(salt, pw)).apply();
    }

    private static String hash(String salt, String pw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return Base64.encodeToString(md.digest((salt + pw).getBytes("UTF-8")), Base64.NO_WRAP);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}