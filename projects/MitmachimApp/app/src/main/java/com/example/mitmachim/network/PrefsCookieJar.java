package com.example.mitmachim.network;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

/**
 * Minimal persistent CookieJar. NodeBB's login session (and the express.sid
 * cookie in particular) is what keeps the user "logged in" between app
 * launches — the same mechanism a browser uses, just persisted manually
 * here instead of relying on a browser's own cookie store.
 */
public class PrefsCookieJar implements CookieJar {

    private static final String PREFS_NAME = "mitmachim_cookies";
    private final SharedPreferences prefs;

    public PrefsCookieJar(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
        Set<String> serialized = new HashSet<>();
        for (Cookie cookie : cookies) {
            serialized.add(cookie.toString());
        }
        prefs.edit().putStringSet(url.host(), serialized).apply();
    }

    @Override
    public List<Cookie> loadForRequest(HttpUrl url) {
        Set<String> serialized = prefs.getStringSet(url.host(), null);
        List<Cookie> cookies = new ArrayList<>();
        if (serialized == null) return cookies;
        for (String raw : serialized) {
            Cookie cookie = Cookie.parse(url, raw);
            if (cookie != null) cookies.add(cookie);
        }
        return cookies;
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
