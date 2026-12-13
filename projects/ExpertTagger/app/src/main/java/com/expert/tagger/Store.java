package com.expert.tagger;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Html;

import org.json.JSONObject;

final class Store {
    static final String BASE = "https://mitmachim.top";
    static final long TTL = 24L * 60 * 60 * 1000;   // רענון פעם ביום
    private static final String KEY = "cache";

    private Store() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("tagger", Context.MODE_PRIVATE);
    }

    static JSONObject get(Context c) {
        try {
            String s = sp(c).getString(KEY, null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static void put(Context c, String json) {
        sp(c).edit().putString(KEY, json).apply();
    }

    static boolean stale(Context c) {
        JSONObject o = get(c);
        return o == null || System.currentTimeMillis() - o.optLong("t") > TTL;
    }

    @SuppressWarnings("deprecation")
    static String clean(String s) {
        return s == null ? "" : Html.fromHtml(s).toString();
    }

    static String norm(String s) {
        return clean(s).toLowerCase().replaceAll("[^\\p{L}\\p{N}]+", "");
    }
}