package com.simple.contacts;

import java.util.HashMap;

final class Throttle {
    private static final HashMap<String, Long> LAST = new HashMap<String, Long>();

    private Throttle() {
    }

    static synchronized boolean ok(String key, long ms) {
        long now = System.currentTimeMillis();
        Long last = LAST.get(key);
        if (last != null && now - last.longValue() < ms) {
            return false;
        }
        LAST.put(key, Long.valueOf(now));
        return true;
    }
}