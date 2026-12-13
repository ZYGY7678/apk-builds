package com.gemini.agent;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;

/** Holds up to 5 Gemini API keys, rotates between them, and parks keys that hit their quota. */
public class KeyPool {
    public static final int COUNT = 5;
    private static final long[] cool = new long[COUNT];
    private static final String[] keys = new String[COUNT];
    private static int cursor = 0;

    static {
        Arrays.fill(keys, "");
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("agent", Context.MODE_PRIVATE);
    }

    public static synchronized void load(Context c) {
        SharedPreferences p = prefs(c);
        for (int i = 0; i < COUNT; i++) {
            keys[i] = p.getString("key" + i, "").replaceAll("\\s", "");
        }
    }

    public static synchronized void reset() {
        Arrays.fill(cool, 0L);
        cursor = 0;
    }

    public static synchronized int activeCount() {
        int n = 0;
        for (int i = 0; i < COUNT; i++) if (keys[i].length() > 0) n++;
        return n;
    }

    /** Next usable key index (round-robin), or -1 if all are cooling down / empty. */
    public static synchronized int next() {
        long now = System.currentTimeMillis();
        for (int t = 0; t < COUNT; t++) {
            int i = (cursor + t) % COUNT;
            if (keys[i].length() > 0 && cool[i] <= now) {
                cursor = (i + 1) % COUNT;
                return i;
            }
        }
        return -1;
    }

    public static synchronized String key(int i) { return keys[i]; }

    public static synchronized void cooldown(int i, long ms) {
        cool[i] = System.currentTimeMillis() + ms;
    }

    /** Milliseconds until the earliest key is usable again, or -1 if there are no keys at all. */
    public static synchronized long waitMs() {
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < COUNT; i++) {
            if (keys[i].length() > 0) best = Math.min(best, cool[i] - now);
        }
        if (best == Long.MAX_VALUE) return -1;
        return Math.max(best, 0);
    }
}