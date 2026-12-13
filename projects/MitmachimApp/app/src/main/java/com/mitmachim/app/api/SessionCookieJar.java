package com.mitmachim.app.api;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

/**
 * Keeps the NodeBB session cookie (and csrf token cookie) alive between
 * requests, exactly like a browser would. Swap for a persisted version
 * (SharedPreferences) later if "stay logged in" is needed across app restarts.
 */
public class SessionCookieJar implements CookieJar {
    private final Map<String, List<Cookie>> store = new HashMap<>();

    @Override
    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
        store.put(url.host(), cookies);
    }

    @Override
    public List<Cookie> loadForRequest(HttpUrl url) {
        List<Cookie> cookies = store.get(url.host());
        return cookies != null ? cookies : new ArrayList<Cookie>();
    }
}
